package com.minierp.core.document.facade

import com.minierp.core.document.domain.Document
import com.minierp.core.document.dto.internal.DocumentSourceDto
import com.minierp.core.document.dto.internal.DocumentSourceInputDto
import com.minierp.core.document.dto.internal.DocumentSyncPlanDto
import com.minierp.core.document.dto.internal.DocumentSyncResultDto
import com.minierp.core.document.dto.internal.DocumentWriteDto
import com.minierp.core.document.exception.DocumentErrorCode.DOCUMENT_SOURCE_INVALID
import com.minierp.core.document.policy.DocumentChunker
import com.minierp.core.document.policy.DocumentSourceParser
import com.minierp.core.document.service.DocumentService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.service.DefectTypeService
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.MoldService

/**
 * 보내기 스크립트가 보낸 원문 전부로 DB 의 문서를 맞춘다(DOC-02, DOC-03).
 * 원문을 모두 확인한 뒤(DOC-11), 바뀐 문서의 좌표를 트랜잭션 밖에서 먼저 받고(DOC-05), 한 트랜잭션에서 바꿔 넣는다.
 * 좌표를 받는 동안 DB 를 붙잡지 않으려고 파사드에는 트랜잭션을 두지 않는다.
 */
@Facade
class DocumentSyncFacade(
    private val documentService: DocumentService,
    private val equipmentService: EquipmentService,
    private val moldService: MoldService,
    private val defectTypeService: DefectTypeService,
) {

    fun sync(inputs: List<DocumentSourceInputDto>): DocumentSyncResultDto {
        // 빈 목록을 받으면 넣어 둔 문서가 모두 "보내지 않은 문서"로 지워진다
        if (inputs.isEmpty()) throw BusinessException(DOCUMENT_SOURCE_INVALID, listOf("보낸 원문이 없습니다"))
        val labeled = readAll(inputs)

        val cards = documentService.findAll().associateBy { it.documentCode }
        val model = documentService.embeddingModel()
        val changed = labeled.filter { (_, source) -> cards[source.documentCode]?.let { !it.isSame(source, model) } ?: true }
        val sentCodes = labeled.map { it.second.documentCode }.toSet()
        val deleteIds = cards.values.filter { it.documentCode !in sentCodes }.map { it.documentId }

        val writes = prepare(changed.map { it.second }, cards)
        val chunkCount = documentService.apply(DocumentSyncPlanDto(writes, deleteIds))

        return DocumentSyncResultDto(
            created = writes.count { it.existingDocumentId == null },
            replaced = writes.count { it.existingDocumentId != null },
            unchanged = labeled.size - changed.size,
            deleted = deleteIds.size,
            chunkCount = chunkCount,
        )
    }

    // 읽기, 겹침, 기준정보의 순서로 확인하고 틀린 곳을 모두 모아 한 번에 알린다(DOC-11)
    private fun readAll(inputs: List<DocumentSourceInputDto>): List<Pair<String, DocumentSourceDto>> {
        val results = inputs.map { it.path to DocumentSourceParser.parse(it.path, it.content) }
        val errors = results.flatMap { it.second.errors }.toMutableList()
        val parsed = results.mapNotNull { (path, result) -> result.source?.let { path to it } }

        errors += duplicateErrors(parsed)
        errors += parsed.flatMap { (path, source) -> labelErrors(path, source) }
        if (errors.isNotEmpty()) throw BusinessException(DOCUMENT_SOURCE_INVALID, errors)
        return parsed
    }

    // 문서 코드와 이름표는 DB 에서 유일하다. 넣다가 제약에 걸리기 전에 어느 원문끼리 겹치는지 알린다
    private fun duplicateErrors(parsed: List<Pair<String, DocumentSourceDto>>): List<String> {
        val errors = mutableListOf<String>()
        val firstPathOf = mutableMapOf<String, String>()
        for ((path, source) in parsed) {
            val keys = listOfNotNull(
                "document_code ${source.documentCode} 가" to source.documentCode,
                source.equipmentCode?.let { "설비 $it 의 문서가" to "equipment:$it" },
                source.moldCode?.let { "금형 $it 의 문서가" to "mold:$it" },
                source.defectTypeCode?.let { "불량 유형 $it 의 문서가" to "defect:$it" },
            )
            for ((label, key) in keys) {
                val first = firstPathOf.putIfAbsent(key, path) ?: continue
                errors += if (key == source.documentCode) "$path: $label $first 와 겹칩니다" else "$path: $label $first 에도 있습니다"
            }
        }
        return errors
    }

    private fun labelErrors(
        path: String,
        source: DocumentSourceDto,
    ): List<String> = listOfNotNull(
        source.equipmentCode?.takeIf { equipmentService.findIdByCode(it) == null }?.let { "$path: 설비 $it 가 없습니다" },
        source.moldCode?.takeIf { moldService.findIdByCode(it) == null }?.let { "$path: 금형 $it 가 없습니다" },
        source.defectTypeCode?.takeIf { !defectTypeService.exists(it) }?.let { "$path: 불량 유형 $it 가 없습니다" },
    )

    // 지문이 같아도 모델이 바뀌었으면 좌표가 맞지 않아 다시 넣는다(DOC-03)
    private fun Document.isSame(
        source: DocumentSourceDto,
        model: String,
    ) = contentHash == source.contentHash && embeddingModel == model

    // 바뀐 문서를 모두 조각내고 좌표를 한 번에 받는다. 하나라도 못 받으면 여기서 멈춰 DB 는 그대로다(DOC-05)
    private fun prepare(
        changed: List<DocumentSourceDto>,
        cards: Map<String, Document>,
    ): List<DocumentWriteDto> {
        if (changed.isEmpty()) return emptyList()

        val chunksOf = changed.map { DocumentChunker.chunk(it.title, it.sections) }
        val vectors = documentService.embed(chunksOf.flatten().map { it.embedText })
        var offset = 0
        return changed.mapIndexed { index, source ->
            val chunks = chunksOf[index]
            DocumentWriteDto(
                existingDocumentId = cards[source.documentCode]?.documentId,
                source = source,
                equipmentId = source.equipmentCode?.let(equipmentService::findIdByCode),
                moldId = source.moldCode?.let(moldService::findIdByCode),
                chunks = chunks,
                vectors = vectors.subList(offset, offset + chunks.size).also { offset += chunks.size },
            )
        }
    }
}
