package com.minierp.core.document.policy

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.DEFECT_GUIDE
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.domain.DocumentType.PROCEDURE
import com.minierp.core.document.domain.DocumentType.WORK_STANDARD
import com.minierp.core.document.dto.internal.DocumentParseResultDto
import com.minierp.core.document.dto.internal.DocumentSectionDto
import com.minierp.core.document.dto.internal.DocumentSourceDto
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.HexFormat

/**
 * 공통 모양의 원문(DOC-01)을 읽는다. 형식을 바꾸는 일(PDF, 법령 XML)은 core/db/document-sources/ 의 스크립트가 끝내고 온다.
 * 틀린 곳은 첫 것에서 멈추지 않고 모두 모은다(DOC-11). 이름표가 기준정보에 있는지는 파사드가 본다.
 */
object DocumentSourceParser {

    private const val FENCE = "---"
    private const val SECTION = "## "
    private const val DOCUMENT_CODE = "document_code"
    private const val DOCUMENT_TYPE = "document_type"
    private const val TITLE = "title"
    private const val EFFECTIVE_DATE = "effective_date"
    private const val SOURCE_URL = "source_url"
    private const val EQUIPMENT_CODE = "equipment_code"
    private const val MOLD_CODE = "mold_code"
    private const val DEFECT_TYPE_CODE = "defect_type_code"
    private val REQUIRED = listOf(DOCUMENT_CODE, DOCUMENT_TYPE, TITLE, EFFECTIVE_DATE, SOURCE_URL)
    private val LABELS = listOf(EQUIPMENT_CODE, MOLD_CODE, DEFECT_TYPE_CODE)

    // 스키마의 칸 길이(V15). 절 이름은 조각의 section_label(200)이고 나뉠 때 붙는 " (12/34)" 의 자리를 남긴다
    private val MAX_LENGTHS = mapOf(DOCUMENT_CODE to 100, TITLE to 200, SOURCE_URL to 500)
    private const val MAX_SECTION_LABEL = 190
    private const val LABEL_PREVIEW = 20

    fun parse(
        path: String,
        text: String,
    ): DocumentParseResultDto {
        val lines = text.lines()
        val end = lines.drop(1).indexOf(FENCE) + 1
        if (lines.firstOrNull() != FENCE || end == 0) return DocumentParseResultDto(null, listOf("$path: 앞머리(--- 사이)가 없습니다"))

        val fields = frontFields(lines.subList(1, end))
        val errors = mutableListOf<String>()
        val type = readType(fields, errors)
        val effectiveDate = readEffectiveDate(fields, errors)
        REQUIRED.filter { fields[it].isNullOrBlank() }.forEach { errors += "$it 이 없습니다" }
        // 칸보다 긴 값은 DB 에서 ORA 오류(500)로 깨지므로 여기서 다른 틀린 곳과 함께 알린다(DOC-11)
        MAX_LENGTHS.filter { (field, max) -> (fields[field]?.length ?: 0) > max }
            .forEach { (field, max) -> errors += "$field 의 길이는 ${max}자를 넘을 수 없습니다" }
        errors.sortBy { message -> REQUIRED.indexOfFirst { message.startsWith(it) } }
        if (type != null) errors += labelErrors(type, fields)
        val sections = sections(lines.drop(end + 1))
        if (sections.isEmpty()) errors += "## 절이 없습니다"
        sections.filter { it.label.length > MAX_SECTION_LABEL }
            .forEach { errors += "## 절 이름은 ${MAX_SECTION_LABEL}자를 넘을 수 없습니다: ${it.label.take(LABEL_PREVIEW)}…" }
        if (errors.isNotEmpty() || type == null || effectiveDate == null) return DocumentParseResultDto(null, errors.map { "$path: $it" })

        return DocumentParseResultDto(
            DocumentSourceDto(
                documentCode = fields.getValue(DOCUMENT_CODE),
                documentType = type,
                title = fields.getValue(TITLE),
                sourceUrl = fields.getValue(SOURCE_URL),
                effectiveDate = effectiveDate,
                equipmentCode = fields[EQUIPMENT_CODE],
                moldCode = fields[MOLD_CODE],
                defectTypeCode = fields[DEFECT_TYPE_CODE],
                sections = sections,
                contentHash = sha256(text),
            ),
            emptyList(),
        )
    }

    private fun frontFields(lines: List<String>): Map<String, String> =
        lines.mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) null else line.substring(0, colon).trim() to line.substring(colon + 1).trim()
        }.filter { it.second.isNotEmpty() }.toMap()

    private fun readType(
        fields: Map<String, String>,
        errors: MutableList<String>,
    ): DocumentType? {
        val value = fields[DOCUMENT_TYPE] ?: return null
        return DocumentType.entries.firstOrNull { it.name == value }
            ?: null.also { errors += "$DOCUMENT_TYPE 은 ${DocumentType.entries.joinToString(", ")} 가운데 하나여야 합니다: $value" }
    }

    private fun readEffectiveDate(
        fields: Map<String, String>,
        errors: MutableList<String>,
    ): LocalDate? {
        val value = fields[EFFECTIVE_DATE] ?: return null
        return try {
            LocalDate.parse(value)
        } catch (e: DateTimeParseException) {
            null.also { errors += "$EFFECTIVE_DATE 는 2026-12-01 모양이어야 합니다: $value" }
        }
    }

    // 종류마다 붙는 이름표는 하나이거나 없다. 스키마의 ck_document_label 과 같다
    private fun labelErrors(
        type: DocumentType,
        fields: Map<String, String>,
    ): List<String> {
        val expected = when (type) {
            EQUIPMENT_MANUAL -> EQUIPMENT_CODE
            WORK_STANDARD -> MOLD_CODE
            DEFECT_GUIDE -> DEFECT_TYPE_CODE
            LAW, PROCEDURE -> null
        }
        val extra = LABELS.filter { it != expected && fields.containsKey(it) }
        val errors = mutableListOf<String>()
        if (extra.isNotEmpty()) {
            errors += if (expected == null) {
                "$type 에는 이름표가 붙지 않습니다: ${extra.joinToString(", ")}"
            } else {
                "$type 에는 $expected 만 붙습니다: ${extra.joinToString(", ")}"
            }
        }
        if (expected != null && !fields.containsKey(expected)) errors += "$type 에는 $expected 가 있어야 합니다"
        return errors
    }

    // 첫 절 앞의 안내와 제목은 버린다. 본문이 빈 절은 조각으로 쓸 것이 없어 뺀다
    private fun sections(lines: List<String>): List<DocumentSectionDto> {
        val sections = mutableListOf<DocumentSectionDto>()
        var label: String? = null
        val body = mutableListOf<String>()
        for (line in lines + SECTION) {
            if (!line.startsWith(SECTION)) {
                if (label != null) body += line
                continue
            }
            val text = body.joinToString("\n").trim()
            if (label != null && text.isNotEmpty()) sections += DocumentSectionDto(label, text)
            label = line.removePrefix(SECTION).trim()
            body.clear()
        }
        return sections
    }

    private fun sha256(text: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))
}
