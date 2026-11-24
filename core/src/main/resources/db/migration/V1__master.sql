-- V1__master.sql
-- 기준정보 12개: 품목, BOM, 라인, 설비, 금형, 금형-설비, 교대, 근무 달력, 고객, 공급사, 불량 유형, 자재 보충 설정.
-- 원본은 docs/design/erd.dbml 의 master 묶음이다.
-- 테이블마다 시퀀스 → 테이블 → 외래 키의 인덱스 순서로 적는다.

-- ───────────── 품목 ─────────────

-- 품목 번호를 뽑는 시퀀스
CREATE SEQUENCE seq_item;

-- 사고, 만들고, 파는 모든 물건
CREATE TABLE item (
    item_id   NUMBER(19)         NOT NULL,
    item_code VARCHAR2(30 CHAR)  NOT NULL,
    item_name VARCHAR2(100 CHAR) NOT NULL,
    item_type VARCHAR2(10 CHAR)  NOT NULL,
    unit      VARCHAR2(2 CHAR)   NOT NULL,
    CONSTRAINT pk_item PRIMARY KEY (item_id),
    CONSTRAINT uk_item_item_code UNIQUE (item_code),
    -- 원자재, 반제품(성형품), 완제품(조립품)
    CONSTRAINT ck_item_item_type CHECK (item_type IN ('RAW', 'SEMI', 'FINISHED')),
    -- 개수로 세는 것과 무게로 다는 것
    CONSTRAINT ck_item_unit CHECK (unit IN ('EA', 'KG'))
);

-- ───────────── BOM ─────────────

-- 상위 품목 1개에 하위 품목이 얼마나 들어가는가
CREATE TABLE bom (
    parent_item_id NUMBER(19)   NOT NULL,
    child_item_id  NUMBER(19)   NOT NULL,
    qty_per        NUMBER(12,3) NOT NULL,
    CONSTRAINT pk_bom PRIMARY KEY (parent_item_id, child_item_id),
    CONSTRAINT fk_bom_item_parent FOREIGN KEY (parent_item_id) REFERENCES item (item_id),
    CONSTRAINT fk_bom_item_child FOREIGN KEY (child_item_id) REFERENCES item (item_id),
    CONSTRAINT ck_bom_qty_per CHECK (qty_per > 0)
);

-- 하위 품목 쪽 외래 키의 인덱스. 상위 품목 쪽은 기본 키의 앞 칸이라 따로 만들지 않는다
CREATE INDEX ix_bom_child_item_id ON bom (child_item_id);

-- ───────────── 라인 ─────────────

CREATE SEQUENCE seq_line;

-- 사출 라인과 조립 라인
CREATE TABLE line (
    line_id   NUMBER(19)         NOT NULL,
    line_name VARCHAR2(100 CHAR) NOT NULL,
    line_type VARCHAR2(10 CHAR)  NOT NULL,
    CONSTRAINT pk_line PRIMARY KEY (line_id),
    CONSTRAINT ck_line_line_type CHECK (line_type IN ('INJECTION', 'ASSEMBLY'))
);

-- ───────────── 설비 ─────────────

CREATE SEQUENCE seq_equipment;

-- 사출기와 조립기. equipment_code 는 MQTT 토픽에 쓰는 이름이다
CREATE TABLE equipment (
    equipment_id   NUMBER(19)         NOT NULL,
    line_id        NUMBER(19)         NOT NULL,
    equipment_code VARCHAR2(30 CHAR)  NOT NULL,
    equipment_name VARCHAR2(100 CHAR) NOT NULL,
    -- 형체력(톤). 조립 설비는 비어 있다
    tonnage        NUMBER(5),
    CONSTRAINT pk_equipment PRIMARY KEY (equipment_id),
    CONSTRAINT uk_equipment_equipment_code UNIQUE (equipment_code),
    CONSTRAINT fk_equipment_line FOREIGN KEY (line_id) REFERENCES line (line_id)
);

CREATE INDEX ix_equipment_line_id ON equipment (line_id);

-- ───────────── 금형 ─────────────

CREATE SEQUENCE seq_mold;

-- 금형과 조립용 받침대(지그). 품목 하나에 금형이 여러 벌일 수 있다
CREATE TABLE mold (
    mold_id        NUMBER(19)        NOT NULL,
    mold_code      VARCHAR2(30 CHAR) NOT NULL,
    mold_type      VARCHAR2(20 CHAR) NOT NULL,
    status         VARCHAR2(20 CHAR) NOT NULL,
    item_id        NUMBER(19)        NOT NULL,
    -- 한 사이클에 나오는 개수. 조립은 1
    cavity_count   NUMBER(12)        NOT NULL,
    -- 예상 수율. 지시 수량 = 필요 수량 / 수율
    expected_yield NUMBER(5,4)       NOT NULL,
    CONSTRAINT pk_mold PRIMARY KEY (mold_id),
    CONSTRAINT uk_mold_mold_code UNIQUE (mold_code),
    CONSTRAINT fk_mold_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT ck_mold_mold_type CHECK (mold_type IN ('INJECTION_MOLD', 'ASSEMBLY_JIG')),
    -- 정비 중인 금형은 작업지시에 쓸 수 없다
    CONSTRAINT ck_mold_status CHECK (status IN ('AVAILABLE', 'MAINTENANCE')),
    CONSTRAINT ck_mold_cavity_count CHECK (cavity_count >= 1),
    -- 0 이면 지시 수량을 나눌 수 없고, 1 을 넘는 수율은 없다
    CONSTRAINT ck_mold_expected_yield CHECK (expected_yield > 0 AND expected_yield <= 1)
);

CREATE INDEX ix_mold_item_id ON mold (item_id);

-- ───────────── 금형-설비 ─────────────

-- 어느 금형을 어느 설비에 올릴 수 있는가. 표준 사이클 타임은 이 조합에 붙는다
CREATE TABLE mold_equipment (
    mold_id            NUMBER(19)  NOT NULL,
    equipment_id       NUMBER(19)  NOT NULL,
    std_cycle_time_sec NUMBER(8,2) NOT NULL,
    CONSTRAINT pk_mold_equipment PRIMARY KEY (mold_id, equipment_id),
    CONSTRAINT fk_mold_equipment_mold FOREIGN KEY (mold_id) REFERENCES mold (mold_id),
    CONSTRAINT fk_mold_equipment_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT ck_mold_equipment_std_cycle_time_sec CHECK (std_cycle_time_sec > 0)
);

-- 설비 쪽 외래 키의 인덱스. 금형 쪽은 기본 키의 앞 칸이다
CREATE INDEX ix_mold_equipment_equipment_id ON mold_equipment (equipment_id);

-- ───────────── 교대 ─────────────

CREATE SEQUENCE seq_shift;

-- 주간(06:00~14:00), 오후(14:00~22:00)
CREATE TABLE shift (
    shift_id   NUMBER(19)        NOT NULL,
    shift_name VARCHAR2(30 CHAR) NOT NULL,
    start_time VARCHAR2(5 CHAR)  NOT NULL,
    end_time   VARCHAR2(5 CHAR)  NOT NULL,
    CONSTRAINT pk_shift PRIMARY KEY (shift_id),
    -- 시:분 두 자리씩. '6:00' 이나 '25:00' 을 막는다
    CONSTRAINT ck_shift_start_time CHECK (REGEXP_LIKE(start_time, '^([01][0-9]|2[0-3]):[0-5][0-9]$')),
    CONSTRAINT ck_shift_end_time CHECK (REGEXP_LIKE(end_time, '^([01][0-9]|2[0-3]):[0-5][0-9]$'))
);

-- ───────────── 근무 달력 ─────────────

-- 날짜마다 근무일인지
CREATE TABLE work_calendar (
    work_date      DATE    NOT NULL,
    is_working_day BOOLEAN NOT NULL,
    CONSTRAINT pk_work_calendar PRIMARY KEY (work_date),
    -- Oracle 의 DATE 는 시각까지 담는다. 자정이 아닌 값이 들어오면 같은 날이 두 줄이 되므로 막는다
    CONSTRAINT ck_work_calendar_work_date CHECK (work_date = TRUNC(work_date))
);

-- ───────────── 고객 ─────────────

CREATE SEQUENCE seq_customer;

CREATE TABLE customer (
    customer_id   NUMBER(19)         NOT NULL,
    customer_name VARCHAR2(100 CHAR) NOT NULL,
    CONSTRAINT pk_customer PRIMARY KEY (customer_id)
);

-- ───────────── 공급사 ─────────────

CREATE SEQUENCE seq_supplier;

CREATE TABLE supplier (
    supplier_id   NUMBER(19)         NOT NULL,
    supplier_name VARCHAR2(100 CHAR) NOT NULL,
    CONSTRAINT pk_supplier PRIMARY KEY (supplier_id)
);

-- ───────────── 불량 유형 ─────────────

-- 업무가 정하는 보기라서 검사 제약이 아니라 테이블이다. 코드가 곧 식별자다
CREATE TABLE defect_type (
    defect_type_code VARCHAR2(30 CHAR)  NOT NULL,
    defect_type_name VARCHAR2(100 CHAR) NOT NULL,
    -- 셋업 직후에 버린 것인지. 공정 불량과 구분한다
    is_startup_scrap BOOLEAN            NOT NULL,
    CONSTRAINT pk_defect_type PRIMARY KEY (defect_type_code)
);

-- ───────────── 자재 보충 설정 ─────────────

-- 원자재에만 있다. 재주문점 방식의 설정값이고 품목마다 한 줄이다
CREATE TABLE item_replenishment (
    item_id        NUMBER(19)   NOT NULL,
    supplier_id    NUMBER(19)   NOT NULL,
    -- 쓸 수 있는 재고가 이 아래로 내려가면 주문한다
    reorder_point  NUMBER(12,3) NOT NULL,
    -- 한 번에 주문하는 양
    reorder_qty    NUMBER(12,3) NOT NULL,
    -- 주문에서 도착까지 걸리는 날
    lead_time_days NUMBER(5)    NOT NULL,
    CONSTRAINT pk_item_replenishment PRIMARY KEY (item_id),
    CONSTRAINT fk_item_replenishment_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT fk_item_replenishment_supplier FOREIGN KEY (supplier_id) REFERENCES supplier (supplier_id),
    CONSTRAINT ck_item_replenishment_reorder_qty CHECK (reorder_qty > 0)
);

CREATE INDEX ix_item_replenishment_supplier_id ON item_replenishment (supplier_id);
