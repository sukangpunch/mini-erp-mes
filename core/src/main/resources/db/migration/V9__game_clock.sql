-- V9__game_clock.sql
-- 게임 시계를 바꾼 기록과, 시각에 깨어나는 일을 어디까지 했는지의 기록. 이유는 docs/design/erd-decisions.md 의 "게임 시계와 시각에 깨어나는 일"에 있다.

CREATE SEQUENCE seq_game_clock_change;

-- 게임 시계를 바꿀 때마다 한 줄씩 쌓는다. 지금의 시계는 마지막 줄이다. 고치거나 지우지 않는다
CREATE TABLE game_clock_change (
    game_clock_change_id NUMBER(19)        NOT NULL,
    change_type          VARCHAR2(10 CHAR) NOT NULL,
    base_real            TIMESTAMP(3)      NOT NULL,
    base_game            TIMESTAMP(3)      NOT NULL,
    speed                NUMBER(12)        NOT NULL,
    CONSTRAINT pk_game_clock_change PRIMARY KEY (game_clock_change_id),
    -- 처음 시작, 과거에서 따라잡으며 시작, 배속 변경, 멈춤, 다시 감
    CONSTRAINT ck_game_clock_change_change_type CHECK (change_type IN ('START', 'CATCH_UP', 'SPEED', 'PAUSE', 'RESUME')),
    -- 멈춘 줄에도 다시 갈 때의 배속을 적으므로 0 이 없다
    CONSTRAINT ck_game_clock_change_speed CHECK (speed >= 1)
);

CREATE SEQUENCE seq_scheduled_job_run;

-- 경계마다 한 번씩 도는 일의 기록. (일, 경계)가 유일해 같은 경계를 두 번 처리하지 않는다
CREATE TABLE scheduled_job_run (
    scheduled_job_run_id NUMBER(19)         NOT NULL,
    job_type             VARCHAR2(20 CHAR)  NOT NULL,
    due_at               TIMESTAMP(3)       NOT NULL,
    status               VARCHAR2(10 CHAR)  NOT NULL,
    attempt_count        NUMBER(5)          NOT NULL,
    started_at           TIMESTAMP(3)       NOT NULL,
    finished_at          TIMESTAMP(3),
    message              VARCHAR2(400 CHAR),
    CONSTRAINT pk_scheduled_job_run PRIMARY KEY (scheduled_job_run_id),
    CONSTRAINT uk_scheduled_job_run_job_type_due_at UNIQUE (job_type, due_at),
    -- 계획, 교대 마감, 출하. 매분 실적은 처음부터 다시 세므로 적지 않는다
    CONSTRAINT ck_scheduled_job_run_job_type CHECK (job_type IN ('PLAN', 'SHIFT_CLOSE', 'SHIPMENT')),
    CONSTRAINT ck_scheduled_job_run_status CHECK (status IN ('RUNNING', 'DONE', 'FAILED')),
    CONSTRAINT ck_scheduled_job_run_attempt_count CHECK (attempt_count >= 1),
    -- 도는 중에는 끝난 시각이 없고, 끝났거나 실패했으면 있다
    CONSTRAINT ck_scheduled_job_run_finished_at CHECK (
        (status = 'RUNNING' AND finished_at IS NULL)
        OR (status IN ('DONE', 'FAILED') AND finished_at IS NOT NULL)
    )
);
