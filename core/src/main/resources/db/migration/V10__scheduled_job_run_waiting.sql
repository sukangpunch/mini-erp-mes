-- V10__scheduled_job_run_waiting.sql
-- 경계의 일(계획, 출하)을 해 둔 뒤 사람의 확인을 기다리는 상태를 더한다 (CNF-01, CNF-02, 2026-12-08에 사용자가 정함)

-- 기다리는 줄은 일을 마친 뒤이므로 끝난 시각이 있다. 확인하면 DONE 이 된다
ALTER TABLE scheduled_job_run DROP CONSTRAINT ck_scheduled_job_run_finished_at;
ALTER TABLE scheduled_job_run DROP CONSTRAINT ck_scheduled_job_run_status;

-- 도는 중, 끝남, 실패, 확인 기다림
ALTER TABLE scheduled_job_run ADD CONSTRAINT ck_scheduled_job_run_status CHECK (status IN ('RUNNING', 'DONE', 'FAILED', 'WAITING'));

-- 도는 중에는 끝난 시각이 없고, 끝났거나 실패했거나 확인을 기다리면 있다
ALTER TABLE scheduled_job_run ADD CONSTRAINT ck_scheduled_job_run_finished_at CHECK (
    (status = 'RUNNING' AND finished_at IS NULL)
    OR (status IN ('DONE', 'FAILED', 'WAITING') AND finished_at IS NOT NULL)
);
