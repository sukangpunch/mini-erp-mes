-- V4__material_and_stock.sql
-- 자재와 재고 6개: 자재 주문, 자재 LOT, 자재 투입, 현재고, 출하, 재고 이동.
-- 원본은 docs/design/erd.dbml 의 material_and_stock 묶음이다.
-- 재고 이동이 출하를 가리키므로 출하를 먼저 만든다.

-- ───────────── 자재 주문 ─────────────

CREATE SEQUENCE seq_purchase_order;

-- 자재 주문. 같은 자재에 ORDERED 상태가 이미 있으면 또 주문하지 않는다(프로그램이 지킨다)
CREATE TABLE purchase_order (
    purchase_order_id NUMBER(19)        NOT NULL,
    item_id           NUMBER(19)        NOT NULL,
    supplier_id       NUMBER(19)        NOT NULL,
    order_qty         NUMBER(12,3)      NOT NULL,
    ordered_at        TIMESTAMP(3)      NOT NULL,
    -- 주문 시각 + 리드타임
    expected_at       TIMESTAMP(3)      NOT NULL,
    received_at       TIMESTAMP(3),
    status            VARCHAR2(20 CHAR) NOT NULL,
    CONSTRAINT pk_purchase_order PRIMARY KEY (purchase_order_id),
    CONSTRAINT fk_purchase_order_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT fk_purchase_order_supplier FOREIGN KEY (supplier_id) REFERENCES supplier (supplier_id),
    -- 주문했고 오는 중, 입고됨
    CONSTRAINT ck_purchase_order_status CHECK (status IN ('ORDERED', 'RECEIVED'))
);

CREATE INDEX ix_purchase_order_item_id ON purchase_order (item_id);
CREATE INDEX ix_purchase_order_supplier_id ON purchase_order (supplier_id);

-- ───────────── 자재 LOT ─────────────

CREATE SEQUENCE seq_material_lot;

-- 한 번에 들어온 자재 묶음. 추적의 단위
CREATE TABLE material_lot (
    lot_id            NUMBER(19)        NOT NULL,
    lot_no            VARCHAR2(30 CHAR) NOT NULL,
    -- 원자재
    item_id           NUMBER(19)        NOT NULL,
    purchase_order_id NUMBER(19)        NOT NULL,
    received_at       TIMESTAMP(3)      NOT NULL,
    received_qty      NUMBER(12,3)      NOT NULL,
    -- 아직 붓지 않고 창고에 남은 양
    remaining_qty     NUMBER(12,3)      NOT NULL,
    CONSTRAINT pk_material_lot PRIMARY KEY (lot_id),
    CONSTRAINT uk_material_lot_lot_no UNIQUE (lot_no),
    CONSTRAINT fk_material_lot_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT fk_material_lot_purchase_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_order (purchase_order_id),
    -- 들어온 것보다 많이 남거나 음수로 남을 수 없다
    CONSTRAINT ck_material_lot_remaining_qty CHECK (remaining_qty >= 0 AND remaining_qty <= received_qty)
);

CREATE INDEX ix_material_lot_item_id ON material_lot (item_id);
CREATE INDEX ix_material_lot_purchase_order_id ON material_lot (purchase_order_id);

-- ───────────── 자재 투입 ─────────────

CREATE SEQUENCE seq_material_charge;

-- 어느 설비에 어느 LOT 를 언제 얼마나 부었는가. 작업지시가 아니라 설비에 붙는다
CREATE TABLE material_charge (
    charge_id    NUMBER(19)   NOT NULL,
    equipment_id NUMBER(19)   NOT NULL,
    -- 설비마다 올라가는 투입 보고 번호
    charge_seq   NUMBER(19)   NOT NULL,
    lot_id       NUMBER(19)   NOT NULL,
    qty          NUMBER(12,3) NOT NULL,
    charged_at   TIMESTAMP(3) NOT NULL,
    CONSTRAINT pk_material_charge PRIMARY KEY (charge_id),
    -- 같은 투입 보고가 두 번 와도 한 번만 적힌다. 설비 쪽 외래 키의 인덱스도 겸한다
    CONSTRAINT uk_material_charge_charge_seq UNIQUE (equipment_id, charge_seq),
    CONSTRAINT fk_material_charge_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_material_charge_material_lot FOREIGN KEY (lot_id) REFERENCES material_lot (lot_id)
);

CREATE INDEX ix_material_charge_lot_id ON material_charge (lot_id);

-- ───────────── 현재고 ─────────────

-- 품목마다 한 줄. 쓸 수 있는 재고 = on_hand_qty - reserved_qty
CREATE TABLE stock_balance (
    item_id      NUMBER(19)   NOT NULL,
    -- 창고에 있는 수
    on_hand_qty  NUMBER(12,3) NOT NULL,
    -- ACTIVE 예약의 합. 예약을 잡고 풀 때 같이 고친다
    reserved_qty NUMBER(12,3) NOT NULL,
    CONSTRAINT pk_stock_balance PRIMARY KEY (item_id),
    CONSTRAINT fk_stock_balance_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    -- 없는 재고를 내보내면 여기서 걸린다. 예약이 현재고를 넘지 않는지는 프로그램이 본다
    CONSTRAINT ck_stock_balance_on_hand_qty CHECK (on_hand_qty >= 0),
    CONSTRAINT ck_stock_balance_reserved_qty CHECK (reserved_qty >= 0)
);

-- ───────────── 출하 ─────────────

CREATE SEQUENCE seq_shipment;

-- 고객에게 보낸 기록. 수주 줄 하나를 여러 번에 나눠 보낼 수 있다
CREATE TABLE shipment (
    shipment_id         NUMBER(19)        NOT NULL,
    shipment_no         VARCHAR2(30 CHAR) NOT NULL,
    sales_order_line_id NUMBER(19)        NOT NULL,
    qty                 NUMBER(12)        NOT NULL,
    shipped_at          TIMESTAMP(3)      NOT NULL,
    CONSTRAINT pk_shipment PRIMARY KEY (shipment_id),
    CONSTRAINT uk_shipment_shipment_no UNIQUE (shipment_no),
    CONSTRAINT fk_shipment_sales_order_line FOREIGN KEY (sales_order_line_id) REFERENCES sales_order_line (sales_order_line_id)
);

CREATE INDEX ix_shipment_sales_order_line_id ON shipment (sales_order_line_id);

-- ───────────── 재고 이동 ─────────────

CREATE SEQUENCE seq_stock_movement;

-- 재고를 바꾼 사건 하나. 이 줄을 쓸 때 stock_balance 를 같은 트랜잭션에서 고친다
CREATE TABLE stock_movement (
    movement_id       NUMBER(19)        NOT NULL,
    item_id           NUMBER(19)        NOT NULL,
    -- 원자재의 이동이면 채운다
    lot_id            NUMBER(19),
    movement_type     VARCHAR2(20 CHAR) NOT NULL,
    -- 늘면 +, 줄면 -
    qty               NUMBER(12,3)      NOT NULL,
    occurred_at       TIMESTAMP(3)      NOT NULL,
    -- 아래 넷은 이동의 원인이다. 종류에 맞는 하나만 채운다
    purchase_order_id NUMBER(19),
    charge_id         NUMBER(19),
    work_order_id     NUMBER(19),
    shipment_id       NUMBER(19),
    CONSTRAINT pk_stock_movement PRIMARY KEY (movement_id),
    CONSTRAINT fk_stock_movement_item FOREIGN KEY (item_id) REFERENCES item (item_id),
    CONSTRAINT fk_stock_movement_material_lot FOREIGN KEY (lot_id) REFERENCES material_lot (lot_id),
    CONSTRAINT fk_stock_movement_purchase_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_order (purchase_order_id),
    CONSTRAINT fk_stock_movement_material_charge FOREIGN KEY (charge_id) REFERENCES material_charge (charge_id),
    CONSTRAINT fk_stock_movement_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (work_order_id),
    CONSTRAINT fk_stock_movement_shipment FOREIGN KEY (shipment_id) REFERENCES shipment (shipment_id),
    -- 자재 입고(+), 자재 투입(-), 생산 입고(+), 조립이 성형품을 씀(-), 출하(-)
    CONSTRAINT ck_stock_movement_movement_type CHECK (movement_type IN ('RECEIPT', 'CHARGE', 'PRODUCTION', 'CONSUMPTION', 'SHIPMENT')),
    -- 종류와 부호가 맞아야 한다. 0 인 이동은 없다
    CONSTRAINT ck_stock_movement_qty CHECK (
        (movement_type IN ('RECEIPT', 'PRODUCTION') AND qty > 0)
        OR (movement_type IN ('CHARGE', 'CONSUMPTION', 'SHIPMENT') AND qty < 0)
    ),
    -- 종류에 맞는 원인 하나만 채워져 있어야 한다
    CONSTRAINT ck_stock_movement_cause CHECK (
        (movement_type = 'RECEIPT' AND purchase_order_id IS NOT NULL AND charge_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
        OR (movement_type = 'CHARGE' AND charge_id IS NOT NULL AND purchase_order_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
        OR (movement_type IN ('PRODUCTION', 'CONSUMPTION') AND work_order_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND shipment_id IS NULL)
        OR (movement_type = 'SHIPMENT' AND shipment_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND work_order_id IS NULL)
    )
);

CREATE INDEX ix_stock_movement_item_id ON stock_movement (item_id);
CREATE INDEX ix_stock_movement_lot_id ON stock_movement (lot_id);
CREATE INDEX ix_stock_movement_purchase_order_id ON stock_movement (purchase_order_id);
CREATE INDEX ix_stock_movement_charge_id ON stock_movement (charge_id);
CREATE INDEX ix_stock_movement_work_order_id ON stock_movement (work_order_id);
CREATE INDEX ix_stock_movement_shipment_id ON stock_movement (shipment_id);
