-- 재고 이동의 종류에 정정을 더한다. 실적을 마감해 재고에 넣은 뒤에 늦게 온 사이클이나 불량 기록이 있으면
-- 처음의 생산 입고는 그대로 두고 차이만큼 정정을 남긴다(시나리오 RES-08). 테이블과 칸은 늘지 않는다

-- 종류: 정정을 더한다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_movement_type;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_movement_type
    CHECK (movement_type IN ('RECEIPT', 'CHARGE', 'PRODUCTION', 'CONSUMPTION', 'SHIPMENT', 'ADJUSTMENT'));

-- 부호: 정정은 늘릴 수도 줄일 수도 있다. 0 인 이동은 여전히 없다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_qty;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_qty CHECK (
    (movement_type IN ('RECEIPT', 'PRODUCTION') AND qty > 0)
    OR (movement_type IN ('CHARGE', 'CONSUMPTION', 'SHIPMENT') AND qty < 0)
    OR (movement_type = 'ADJUSTMENT' AND qty <> 0)
);

-- 원인: 정정은 어느 작업지시의 생산 입고를 고친 것인지를 적는다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_cause;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_cause CHECK (
    (movement_type = 'RECEIPT' AND purchase_order_id IS NOT NULL AND charge_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
    OR (movement_type = 'CHARGE' AND charge_id IS NOT NULL AND purchase_order_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
    OR (movement_type IN ('PRODUCTION', 'CONSUMPTION', 'ADJUSTMENT') AND work_order_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND shipment_id IS NULL)
    OR (movement_type = 'SHIPMENT' AND shipment_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND work_order_id IS NULL)
);
