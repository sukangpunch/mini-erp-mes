package com.minierp.core.gameclock.domain

/** 경계 일의 상태. 값은 스키마의 검사 제약(ck_scheduled_job_run_status)과 같다. */
enum class JobRunStatus {
    RUNNING,
    DONE,

    /** 다음에 깨어날 때 같은 경계를 다시 돈다(CLK-08) */
    FAILED,
}
