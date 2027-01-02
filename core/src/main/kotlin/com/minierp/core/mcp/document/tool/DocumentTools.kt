package com.minierp.core.mcp.document.tool

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.service.DocumentService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.service.DefectTypeService
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.MoldService
import com.minierp.core.mcp.document.dto.response.DocumentSearchToolResponse
import com.minierp.core.mcp.support.toolCall
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

/**
 * 법령과 사내 문서에서 질문과 가까운 조각을 찾는 MCP 도구. 일은 document 의 공개 창구가 하고, 여기서는 입력을 거르고 모양만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다. 시나리오는 docs/domain/scenarios/document-search.md 다.
 */
@Component
class DocumentTools(
    private val documentService: DocumentService,
    private val equipmentService: EquipmentService,
    private val moldService: MoldService,
    private val defectTypeService: DefectTypeService,
) {

    @McpTool(
        name = "search_documents",
        description = "법령(산업안전보건법, 산업안전보건기준에 관한 규칙, 근로기준법, 하도급법)과 사내 문서(설비 관리 기준서, 작업표준서, " +
            "불량 조치 가이드, 사내 절차)에서 질문과 뜻이 가까운 조각을 찾는다. 법령은 조 하나, 사내 문서는 절 하나가 조각 하나다. " +
            "가까운 순서로 문서 코드, 종류, 제목, 절 이름, 본문, 출처 주소, 시행일, 거리(0 에 가까울수록 가깝다)를 돌려준다. " +
            "설비 관리 기준서와 작업표준서는 절 이름과 본문이 모두 같은 조각을 하나로 접고, 접힌 문서의 코드를 sameSectionIn 에 담는다. " +
            "특정 설비나 금형의 내용이 필요하면 그 코드를 조건으로 다시 찾는다. " +
            "질문에 현장 말(히케, 가다, flash, 2호기 등)이 있으면 문서 말(싱크마크, 금형, 버, eq02)을 덧붙여 찾고 덧붙인 말을 expandedTerms 에 담는다. " +
            "답에는 문서 제목과 절 이름, 출처 주소를 달고, 법령은 해석하지 말고 조문을 그대로 인용한다. 거리가 멀면 근거가 없다고 말한다. " +
            "documentType 을 주면 그 종류만 찾는다. 주지 않으면 사내 문서만 찾고, 법령은 documentType 에 LAW 를 줄 때만 찾는다. " +
            "equipmentCode, moldCode, defectTypeCode 를 주면 다른 설비, 금형, 불량 유형의 문서만 빼고 이름표 없는 사내 절차는 함께 찾는다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun searchDocuments(
        @McpToolParam(description = "찾을 내용. 예: 사출기 안전문을 열고 금형을 청소해도 되나", required = true) query: String,
        @McpToolParam(description = "문서 종류. LAW, EQUIPMENT_MANUAL, WORK_STANDARD, DEFECT_GUIDE, PROCEDURE 가운데 하나", required = false)
        documentType: String?,
        @McpToolParam(description = "설비 코드. 예: eq01", required = false) equipmentCode: String?,
        @McpToolParam(description = "금형 코드(조립은 받침대). 예: M-SD-LH-1", required = false) moldCode: String?,
        @McpToolParam(description = "불량 유형 코드. 예: SILVER_STREAK", required = false) defectTypeCode: String?,
        @McpToolParam(description = "돌려줄 조각의 수. 1~10, 기본 5", required = false) limit: Int?,
    ): DocumentSearchToolResponse = toolCall {
        val errors = mutableListOf<String>()
        if (query.isBlank()) errors += "query 가 비어 있습니다"
        val type = documentType?.let { value ->
            DocumentType.entries.firstOrNull { it.name == value }
                ?: run {
                    errors += "documentType 은 ${DocumentType.entries.joinToString(", ")} 가운데 하나여야 합니다: $value"
                    null
                }
        }
        val size = limit ?: DEFAULT_LIMIT
        if (size !in 1..MAX_LIMIT) errors += "limit 은 1 에서 $MAX_LIMIT 사이여야 합니다: $size"

        // 이름표는 거르는 조건이라 없는 것도 입력의 잘못으로 함께 모은다(DOC-08)
        val equipmentId = equipmentCode?.let { code -> equipmentService.findIdByCode(code).also { if (it == null) errors += "설비 $code 가 없습니다" } }
        val moldId = moldCode?.let { code -> moldService.findIdByCode(code).also { if (it == null) errors += "금형 $code 가 없습니다" } }
        if (defectTypeCode != null && !defectTypeService.exists(defectTypeCode)) errors += "불량 유형 $defectTypeCode 이 없습니다"
        if (errors.isNotEmpty()) throw BusinessException(INVALID_REQUEST, errors)

        DocumentSearchToolResponse.of(query, documentService.search(query, type, equipmentId, moldId, defectTypeCode, size))
    }

    companion object {
        private const val DEFAULT_LIMIT = 5
        private const val MAX_LIMIT = 10
    }
}
