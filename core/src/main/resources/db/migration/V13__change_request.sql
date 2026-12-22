-- V13__change_request.sql
-- 작업지시 변경안(#190). 칸은 2026-12-16에, 타입과 제약은 2026-12-22에 사용자가 정함.
-- 호출 기록이 변경 도구가 다룬 변경안을 가리키게 한다(#189에서 미룬 칸)

-- 변경안 번호. 애플리케이션이 먼저 받는다
CREATE SEQUENCE seq_change_request;

-- 에이전트가 올린 작업지시 변경안 하나. 등록됨 → 승인됨 → 실행됨, 또는 거절됨, 실행 실패로 끝난다(APV-01~03)
CREATE TABLE change_request (
    change_request_id  NUMBER(19)          NOT NULL,
    work_order_id      NUMBER(19)          NOT NULL,
    status             VARCHAR2(20 CHAR)   NOT NULL,
    -- 옮겨 갈 설비와 작업일
    to_equipment_id    NUMBER(19)          NOT NULL,
    to_work_date       DATE                NOT NULL,
    -- 등록할 때의 자리. 작업지시가 바뀐 뒤에도 무엇에서 옮겼는지 남긴다
    from_equipment_id  NUMBER(19)          NOT NULL,
    from_work_date     DATE                NOT NULL,
    from_start_at      TIMESTAMP(3)        NOT NULL,
    from_end_at        TIMESTAMP(3)        NOT NULL,
    -- 승인 때 보여 준 시작과 끝. 실행할 때 다시 계산해 견준다(APV-03)
    preview_start_at   TIMESTAMP(3)        NOT NULL,
    preview_end_at     TIMESTAMP(3)        NOT NULL,
    -- 승인 때 보여 주기만 한 영향(기다리게 되는 조립, 납기)
    preview_json       CLOB                NOT NULL,
    reason             VARCHAR2(1000 CHAR) NOT NULL,
    -- 시각은 모두 게임 시각이다
    proposed_by        NUMBER(19)          NOT NULL,
    proposed_at        TIMESTAMP(3)        NOT NULL,
    decided_by         NUMBER(19),
    decided_at         TIMESTAMP(3),
    executed_at        TIMESTAMP(3),
    failure_reason     VARCHAR2(1000 CHAR),
    CONSTRAINT pk_change_request PRIMARY KEY (change_request_id),
    CONSTRAINT fk_change_request_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    CONSTRAINT fk_change_request_equipment_to FOREIGN KEY (to_equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_change_request_equipment_from FOREIGN KEY (from_equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_change_request_work_calendar FOREIGN KEY (to_work_date) REFERENCES work_calendar (work_date),
    CONSTRAINT fk_change_request_app_user_proposed FOREIGN KEY (proposed_by) REFERENCES app_user (user_id),
    CONSTRAINT fk_change_request_app_user_decided FOREIGN KEY (decided_by) REFERENCES app_user (user_id),
    CONSTRAINT ck_change_request_status CHECK (status IN ('PROPOSED', 'APPROVED', 'REJECTED', 'EXECUTED', 'FAILED')),
    CONSTRAINT ck_change_request_preview_json CHECK (preview_json IS JSON),
    -- 등록됨이면 승인이나 거절의 기록이 없고, 그 밖에는 있다
    CONSTRAINT ck_change_request_decided CHECK (
        (status = 'PROPOSED' AND decided_by IS NULL AND decided_at IS NULL)
        OR (status != 'PROPOSED' AND decided_by IS NOT NULL AND decided_at IS NOT NULL)
    ),
    -- 실행을 시도한 시각은 실행됨과 실행 실패에만 있다
    CONSTRAINT ck_change_request_executed_at CHECK (
        (status IN ('EXECUTED', 'FAILED') AND executed_at IS NOT NULL)
        OR (status NOT IN ('EXECUTED', 'FAILED') AND executed_at IS NULL)
    ),
    -- 실패의 까닭은 실행 실패에만 있다
    CONSTRAINT ck_change_request_failure_reason CHECK (
        (status = 'FAILED' AND failure_reason IS NOT NULL)
        OR (status != 'FAILED' AND failure_reason IS NULL)
    )
);

-- 변경안은 한 번에 하나만 기다린다(APV-09). 등록됨이나 승인됨인 줄만 1 이 되고 나머지는 NULL 이라 인덱스에 들어가지 않는다.
-- 동시에 두 번 등록해도 하나만 들어간다
CREATE UNIQUE INDEX uk_change_request_pending ON change_request (
    CASE WHEN status IN ('PROPOSED', 'APPROVED') THEN 1 END
);

-- 외래키의 인덱스
CREATE INDEX ix_change_request_work_order_id ON change_request (work_order_id);
CREATE INDEX ix_change_request_to_equipment_id ON change_request (to_equipment_id);
CREATE INDEX ix_change_request_from_equipment_id ON change_request (from_equipment_id);
CREATE INDEX ix_change_request_to_work_date ON change_request (to_work_date);
CREATE INDEX ix_change_request_proposed_by ON change_request (proposed_by);
CREATE INDEX ix_change_request_decided_by ON change_request (decided_by);

-- 변경 도구가 다룬 변경안. 조회 도구와 미리보기는 비어 있다
ALTER TABLE mcp_call_log ADD (
    change_request_id NUMBER(19),
    CONSTRAINT fk_mcp_call_log_change_request FOREIGN KEY (change_request_id) REFERENCES change_request (change_request_id)
);

CREATE INDEX ix_mcp_call_log_change_request_id ON mcp_call_log (change_request_id);
