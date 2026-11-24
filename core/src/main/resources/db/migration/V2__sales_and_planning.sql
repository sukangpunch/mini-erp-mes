-- V2__sales_and_planning.sql
-- 수주와 계획 5개: 수주, 수주 줄, 재고 예약, 생산오더, 작업지시.
-- 원본은 docs/design/erd.dbml 의 sales_and_planning 묶음이다.

-- ───────────── 수주 ─────────────

CREATE SEQUENCE seq_sales_order;

-- 주문서의 머리. 누가 언제 주문했는가
CREATE TABLE sales_order (
    sales_order_id NUMBER(19)        NOT NULL,
    order_no       VARCHAR2(30 CHAR) NOT NULL,
    customer_id    NUMBER(19)        NOT NULL,
    ordered_at     TIMESTAMP(3)      NOT NULL,
    CONSTRAINT pk_sales_order PRIMARY KEY (sales_order_id),
    CONSTRAINT uk_sales_order_order_no UNIQUE (order_no),
    CONSTRAINT fk_sales_order_customer FOREIGN KEY (customer_id) REFERENCES customer (customer_id)
);

CREATE INDEX ix_sales_order_customer_id ON sales_order (customer_id);

-- ───────────── 수주 줄 ─────────────

CREATE SEQUENCE seq_sales_order_line;

-- 주문서의 줄. 무엇을 몇 개 언제까지
CREATE TABLE sales_order_line (
    sales_order_line_id NUMBER(19)        NOT NULL,
    sales_order_id      NUMBER(19)        NOT NULL,
    line_no             NUMBER(5)         NOT NULL,
    -- 완제품
    item_id             NUMBER(19)        NOT NULL,
    order_qty           NUMBER(12)        NOT NULL,
    due_date            DATE              NOT NULL,
    status              VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT pk_sales_order_line PRIMARY KEY (sales_order_line_id),
    -- 한 주문서 안에서 줄 번호는 겹치지 않는다. 수주 쪽 외래 키의 인덱스도 겸한다
    CONSTRAINT uk_sales_order_line_line_no UNIQUE (sales_order_id, line_no),
    CONSTRAINT fk_sales_order_line_sales_order FOREIGN KEY (sales_order_id) REFERENCES sales_order (sales_order_id),
    CONSTRAINT fk_sales_order_line_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    -- 접수됨, 예약과 생산오더가 만들어짐, 전량 출하됨, 취소됨
    CONSTRAINT ck_sales_order_line_status CHECK (status IN ('OPEN', 'PLANNED', 'SHIPPED', 'CANCELLED'))
);

CREATE INDEX ix_sales_order_line_item_id ON sales_order_line (item_id);

-- ───────────── 재고 예약 ─────────────

CREATE SEQUENCE seq_stock_reservation;

-- 창고의 재고 일부를 이 수주 줄 몫으로 잡아 둔 것. 쓸 수 있는 재고 = 현재고 - ACTIVE 예약의 합
CREATE TABLE stock_reservation (
    reservation_id      NUMBER(19)        NOT NULL,
    sales_order_line_id NUMBER(19)        NOT NULL,
    item_id             NUMBER(19)        NOT NULL,
    source              VARCHAR2(20 CHAR) NOT NULL,
    qty                 NUMBER(12)        NOT NULL,
    status              VARCHAR2(20 CHAR) NOT NULL,
    reserved_at         TIMESTAMP(3)      NOT NULL,
    -- 출하되거나 풀린 시각
    closed_at           TIMESTAMP(3),
    CONSTRAINT pk_stock_reservation PRIMARY KEY (reservation_id),
    CONSTRAINT fk_stock_reservation_sales_order_line FOREIGN KEY (sales_order_line_id) REFERENCES sales_order_line (sales_order_line_id),
    CONSTRAINT fk_stock_reservation_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    -- 계획할 때 창고에 있던 재고를 잡은 것, 이 줄을 위해 생산한 것이 입고될 때 잡은 것
    CONSTRAINT ck_stock_reservation_source CHECK (source IN ('FROM_STOCK', 'FROM_PRODUCTION')),
    -- 잡아 둠, 출하되어 사라짐, 취소 등으로 풀림
    CONSTRAINT ck_stock_reservation_status CHECK (status IN ('ACTIVE', 'CONSUMED', 'RELEASED'))
);

CREATE INDEX ix_stock_reservation_sales_order_line_id ON stock_reservation (sales_order_line_id);
CREATE INDEX ix_stock_reservation_item_id ON stock_reservation (item_id);

-- ───────────── 생산오더 ─────────────

CREATE SEQUENCE seq_production_order;

-- 무엇을 몇 개 만들 것인가. 수주 줄 하나에 완제품용 1건과 반제품용 1건이 생긴다
CREATE TABLE production_order (
    production_order_id        NUMBER(19)        NOT NULL,
    production_order_no        VARCHAR2(30 CHAR) NOT NULL,
    sales_order_line_id        NUMBER(19)        NOT NULL,
    -- 성형품 생산오더는 그것을 쓰는 조립 생산오더를 가리킨다. 완제품 생산오더는 비어 있다
    parent_production_order_id NUMBER(19),
    item_id                    NUMBER(19)        NOT NULL,
    -- 필요한 양품 수량
    required_qty               NUMBER(12)        NOT NULL,
    -- 지시 수량 = 필요 수량 / 금형의 예상 수율
    planned_qty                NUMBER(12)        NOT NULL,
    due_date                   DATE              NOT NULL,
    status                     VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT pk_production_order PRIMARY KEY (production_order_id),
    CONSTRAINT uk_production_order_production_order_no UNIQUE (production_order_no),
    CONSTRAINT fk_production_order_sales_order_line FOREIGN KEY (sales_order_line_id) REFERENCES sales_order_line (sales_order_line_id),
    CONSTRAINT fk_production_order_production_order FOREIGN KEY (parent_production_order_id) REFERENCES production_order (production_order_id),
    CONSTRAINT fk_production_order_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT ck_production_order_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX ix_production_order_sales_order_line_id ON production_order (sales_order_line_id);
CREATE INDEX ix_production_order_parent_production_order_id ON production_order (parent_production_order_id);
CREATE INDEX ix_production_order_item_id ON production_order (item_id);

-- ───────────── 작업지시 ─────────────

CREATE SEQUENCE seq_work_order;

-- 어느 설비에서 어느 금형으로 어느 날 몇 개. 하루 단위이고 밤을 넘기지 않는다
CREATE TABLE work_order (
    work_order_id       NUMBER(19)        NOT NULL,
    work_order_no       VARCHAR2(30 CHAR) NOT NULL,
    production_order_id NUMBER(19)        NOT NULL,
    equipment_id        NUMBER(19)        NOT NULL,
    mold_id             NUMBER(19)        NOT NULL,
    work_date           DATE              NOT NULL,
    -- 그 설비의 그날 몇 번째 작업인가
    seq_no              NUMBER(5)         NOT NULL,
    planned_qty         NUMBER(12)        NOT NULL,
    planned_start_at    TIMESTAMP(3)      NOT NULL,
    -- 계획 수량 / 칸 수 x 표준 사이클 타임으로 계산한 예정 종료 시각. 겹침 검사에 쓴다
    planned_end_at      TIMESTAMP(3)      NOT NULL,
    status              VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT pk_work_order PRIMARY KEY (work_order_id),
    CONSTRAINT uk_work_order_work_order_no UNIQUE (work_order_no),
    -- 한 설비의 하루 안에서 순번은 겹치지 않는다
    CONSTRAINT uk_work_order_seq_no UNIQUE (equipment_id, work_date, seq_no),
    CONSTRAINT fk_work_order_production_order FOREIGN KEY (production_order_id) REFERENCES production_order (production_order_id),
    -- 올릴 수 없는 (금형, 설비) 조합이 적히는 것을 막는다. 설비와 금형을 따로 가리키지 않고 조합을 가리킨다
    CONSTRAINT fk_work_order_mold_equipment FOREIGN KEY (mold_id, equipment_id) REFERENCES mold_equipment (mold_id, equipment_id),
    -- 달력에 없는 날에는 작업지시를 만들 수 없다
    CONSTRAINT fk_work_order_work_calendar FOREIGN KEY (work_date) REFERENCES work_calendar (work_date),
    CONSTRAINT ck_work_order_planned_end_at CHECK (planned_end_at > planned_start_at),
    -- 설비에 내려감, 도는 중, 마감됨, 취소됨
    CONSTRAINT ck_work_order_status CHECK (status IN ('RELEASED', 'RUNNING', 'CLOSED', 'CANCELLED'))
);

CREATE INDEX ix_work_order_production_order_id ON work_order (production_order_id);
CREATE INDEX ix_work_order_mold_equipment ON work_order (mold_id, equipment_id);
CREATE INDEX ix_work_order_work_date ON work_order (work_date);
