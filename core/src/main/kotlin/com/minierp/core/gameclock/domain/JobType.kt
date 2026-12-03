package com.minierp.core.gameclock.domain

/** 경계마다 한 번씩 깨어나는 일. 값은 스키마의 검사 제약(ck_scheduled_job_run_job_type)과 같다. 같은 시각이면 이 순서로 돈다(CLK-06). */
enum class JobType {
    /** 매일 05:00 (CLK-04) */
    PLAN,

    /** 교대가 끝날 때. 06:00 에는 끝난 작업일의 작업지시도 마감한다(CLK-05) */
    SHIFT_CLOSE,

    /** 교대 마감 뒤. 만든 것이 재고에 들어온 뒤에 보낸다(CLK-06-2) */
    SHIPMENT,
}
