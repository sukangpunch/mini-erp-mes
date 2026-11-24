-- V3__execution.sql
-- 생산 실행 5개: 설비 상태 기록, 사이클 로그, 계측값 1분 요약, 불량 기록, 생산실적.
-- 원본은 docs/design/erd.dbml 의 execution 묶음이다.

-- ───────────── 설비 상태 기록 ─────────────

CREATE SEQUENCE seq_equipment_status_log;

-- 설비가 언제부터 언제까지 어떤 상태였는가. 시간가동률의 근거
CREATE TABLE equipment_status_log (
    equipment_status_log_id NUMBER(19)         NOT NULL,
    equipment_id            NUMBER(19)         NOT NULL,
    -- 설비마다 올라가는 상태 보고 번호
    status_seq              NUMBER(19)         NOT NULL,
    status                  VARCHAR2(20 CHAR)  NOT NULL,
    started_at              TIMESTAMP(3)       NOT NULL,
    -- 지금 상태면 비어 있다
    ended_at                TIMESTAMP(3),
    -- 작업 중에 일어난 상태면 채운다
    work_order_id           NUMBER(19),
    -- 정지 사유
    reason                  VARCHAR2(200 CHAR),
    CONSTRAINT pk_equipment_status_log PRIMARY KEY (equipment_status_log_id),
    -- 같은 상태 메시지가 두 번 와도 한 번만 적힌다. 설비 쪽 외래 키의 인덱스도 겸한다
    CONSTRAINT uk_equipment_status_log_status_seq UNIQUE (equipment_id, status_seq),
    CONSTRAINT fk_equipment_status_log_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_equipment_status_log_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    -- 가동, 대기, 셋업, 고장, 비가동(야간과 휴일)
    CONSTRAINT ck_equipment_status_log_status CHECK (status IN ('RUNNING', 'IDLE', 'SETUP', 'DOWN', 'OFF')),
    CONSTRAINT ck_equipment_status_log_ended_at CHECK (ended_at >= started_at)
);

CREATE INDEX ix_equipment_status_log_work_order_id ON equipment_status_log (work_order_id);

-- ───────────── 사이클 로그 ─────────────

-- 설비가 사이클마다 보내는 원시 기록. 가장 많이 쌓인다(수백만 줄). 불량 여부와 자재 LOT 는 담지 않는다.
-- 최소 구성으로 시작한다: 칸, 기본 키, 외래 키, 파티션. 인덱스는 기본 키의 것 하나뿐이고,
-- 나머지(work_order_id 의 인덱스, 조회용 인덱스, 지역 인덱스로 바꿀지)는 재 본 뒤 새 파일로 추가한다.
CREATE TABLE cycle_log (
    equipment_id       NUMBER(19)   NOT NULL,
    -- 설비마다 계속 올라가는 번호. 작업지시가 바뀌어도 0 으로 돌아가지 않는다
    cycle_seq          NUMBER(19)   NOT NULL,
    work_order_id      NUMBER(19)   NOT NULL,
    occurred_at        TIMESTAMP(3) NOT NULL,
    cycle_time_sec     NUMBER(8,2)  NOT NULL,
    -- 이하 공정값. 조립 설비의 줄은 비어 있다
    barrel_temp        NUMBER(8,2),
    mold_temp          NUMBER(8,2),
    hopper_temp        NUMBER(8,2),
    injection_pressure NUMBER(8,2),
    injection_speed    NUMBER(8,2),
    filling_time_sec   NUMBER(8,2),
    cushion            NUMBER(8,2),
    -- 같은 사이클 메시지가 두 번 와도 한 번만 적힌다. 파티션 키(occurred_at)가 들어 있지 않으므로
    -- 이 인덱스는 파티션마다 나뉘지 않고 테이블 전체에 하나(전역)로 만들어진다
    CONSTRAINT pk_cycle_log PRIMARY KEY (equipment_id, cycle_seq),
    CONSTRAINT fk_cycle_log_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_cycle_log_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    CONSTRAINT ck_cycle_log_cycle_time_sec CHECK (cycle_time_sec > 0)
)
-- occurred_at 의 값으로 나눈다
PARTITION BY RANGE (occurred_at)
-- 하루마다 새 파티션을 Oracle 이 줄이 처음 들어올 때 만든다
INTERVAL (NUMTODSINTERVAL(1, 'DAY'))
(
    -- 기준이 되는 첫 파티션. 이 시각부터 하루 단위로 끊긴다. 이보다 앞선 줄은 모두 여기에 들어간다
    PARTITION p_before_2026 VALUES LESS THAN (TIMESTAMP '2026-01-01 00:00:00')
);

-- ───────────── 계측값 1분 요약 ─────────────

-- 설비가 2초마다 보내는 계측값을 1분 단위로 간추린 것. 원래 값은 저장하지 않는다
CREATE TABLE equipment_telemetry_1m (
    equipment_id           NUMBER(19)   NOT NULL,
    -- 1분의 시작 시각
    bucket_at              TIMESTAMP(3) NOT NULL,
    -- 그 1분에 받은 계측값의 수. 적으면 통신이 끊겼거나 값이 버려진 것
    sample_count           NUMBER(12)   NOT NULL,
    barrel_temp_avg        NUMBER(8,2),
    barrel_temp_min        NUMBER(8,2),
    barrel_temp_max        NUMBER(8,2),
    mold_temp_avg          NUMBER(8,2),
    mold_temp_min          NUMBER(8,2),
    mold_temp_max          NUMBER(8,2),
    injection_pressure_avg NUMBER(8,2),
    injection_pressure_min NUMBER(8,2),
    injection_pressure_max NUMBER(8,2),
    CONSTRAINT pk_equipment_telemetry_1m PRIMARY KEY (equipment_id, bucket_at),
    CONSTRAINT fk_equipment_telemetry_1m_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id)
);

-- ───────────── 불량 기록 ─────────────

CREATE SEQUENCE seq_defect_record;

-- 검사에서 발견한 불량. 언제, 어느 작업지시에서, 어떤 유형이, 몇 개
CREATE TABLE defect_record (
    defect_record_id NUMBER(19)        NOT NULL,
    equipment_id     NUMBER(19)        NOT NULL,
    -- 설비마다 올라가는 검사 보고 번호
    inspection_seq   NUMBER(19)        NOT NULL,
    work_order_id    NUMBER(19)        NOT NULL,
    defect_type_code VARCHAR2(30 CHAR) NOT NULL,
    qty              NUMBER(12)        NOT NULL,
    detected_at      TIMESTAMP(3)      NOT NULL,
    CONSTRAINT pk_defect_record PRIMARY KEY (defect_record_id),
    -- 검사 보고 하나에 유형이 여러 개 올 수 있어 유형까지가 유일하다. 같은 보고가 두 번 와도 한 번만 적힌다
    CONSTRAINT uk_defect_record_inspection_seq UNIQUE (equipment_id, inspection_seq, defect_type_code),
    CONSTRAINT fk_defect_record_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_defect_record_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    CONSTRAINT fk_defect_record_defect_type FOREIGN KEY (defect_type_code) REFERENCES defect_type (defect_type_code)
);

CREATE INDEX ix_defect_record_work_order_id ON defect_record (work_order_id);
CREATE INDEX ix_defect_record_defect_type_code ON defect_record (defect_type_code);

-- ───────────── 생산실적 ─────────────

-- 작업지시와 교대 단위의 집계. 사이클 로그와 불량 기록에서 다시 계산한 결과이고, 마감되면 재고에 반영된다
CREATE TABLE production_result (
    work_order_id NUMBER(19)        NOT NULL,
    shift_id      NUMBER(19)        NOT NULL,
    cycle_count   NUMBER(12)        NOT NULL,
    -- 사이클 수 x 금형의 칸 수
    produced_qty  NUMBER(12)        NOT NULL,
    -- 그 구간의 불량 기록 합
    defect_qty    NUMBER(12)        NOT NULL,
    -- 만든 수량 - 불량 수량
    good_qty      NUMBER(12)        NOT NULL,
    status        VARCHAR2(20 CHAR) NOT NULL,
    closed_at     TIMESTAMP(3),
    CONSTRAINT pk_production_result PRIMARY KEY (work_order_id, shift_id),
    CONSTRAINT fk_production_result_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    CONSTRAINT fk_production_result_shift FOREIGN KEY (shift_id) REFERENCES shift (shift_id),
    -- 1분마다 다시 계산되는 중, 마감되어 재고에 반영됨
    CONSTRAINT ck_production_result_status CHECK (status IN ('OPEN', 'CLOSED'))
);

-- 교대 쪽 외래 키의 인덱스. 작업지시 쪽은 기본 키의 앞 칸이다
CREATE INDEX ix_production_result_shift_id ON production_result (shift_id);
