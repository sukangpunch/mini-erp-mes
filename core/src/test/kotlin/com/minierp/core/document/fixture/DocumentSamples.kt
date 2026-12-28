package com.minierp.core.document.fixture

/** 시나리오의 원문 다섯(docs/domain/scenarios/document-search.md 의 "시나리오에 쓰는 문서"). 조각은 모두 9개다. */
object DocumentSamples {

    val LAW_A = sample(
        "law/LAW-A.md", "LAW-A", "LAW", "시험 안전법", "",
        "## 제1조(목적)\n\n이 법은 근로자의 안전을 지킨다.\n\n## 제2조(방호장치)\n\n사출성형기에는 게이트가드 방호장치를 단다.",
    )
    val MAN_EQ01 = manual("eq01")
    val MAN_EQ02 = manual("eq02")
    val DG_SILVER = sample(
        "defect-guide/DG-SILVER_STREAK.md", "DG-SILVER_STREAK", "DEFECT_GUIDE", "은줄 불량 조치 가이드", "defect_type_code: SILVER_STREAK",
        "## 1. 증상\n\n표면에 은색 줄이 생긴다.\n\n## 2. 원인\n\n수지의 건조가 모자라다.",
    )
    val PRC_4M = sample(
        "procedure/PRC-4M.md", "PRC-4M", "PROCEDURE", "4M 변경점 관리 절차", "",
        "## 1. 목적\n\n사람 기계 자재 방법이 바뀌면 기록한다.",
    )
    val ALL = listOf(LAW_A, MAN_EQ01, MAN_EQ02, DG_SILVER, PRC_4M)

    /** 안전 절만 바뀐 eq01 매뉴얼 */
    val MAN_EQ01_CHANGED = MAN_EQ01.copy(second = MAN_EQ01.second.replace("안전문을 열면 멈춘다.", "안전문을 열면 바로 멈추고 경보가 울린다."))

    private fun manual(equipment: String) = sample(
        "equipment-manual/MAN-$equipment.md", "MAN-$equipment", "EQUIPMENT_MANUAL", "$equipment 사출성형기 설비 관리 기준서", "equipment_code: $equipment",
        "## 1. 개요\n\n$equipment 는 350톤 사출기다.\n\n## 2. 안전\n\n안전문을 열면 멈춘다. 방호장치를 매일 확인한다.",
    )

    /** (경로, 원문) */
    private fun sample(
        path: String,
        code: String,
        type: String,
        title: String,
        label: String,
        body: String,
    ): Pair<String, String> {
        val labelLine = if (label.isEmpty()) "" else "$label\n"
        return path to "---\ndocument_code: $code\ndocument_type: $type\ntitle: $title\neffective_date: 2026-12-01\n" +
            "${labelLine}source_url: https://example.com/$code\n---\n\n# $title\n\n$body\n"
    }
}
