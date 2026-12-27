-- V14__material_lot_without_receipt.sql
-- 입고 기록 없는 자재 LOT 를 받는다(#212, 시나리오 COL-07). 구매와 입고(#213)가 생기기 전에는 설비의 투입 보고로
-- 처음 본 LOT 를 LOT 번호와 품목만 채워 만든다. #213 에서 입고가 생기면 네 칸을 다시 필수로 막는다

-- 주문, 입고 시각, 입고량, 남은 양을 비울 수 있게 한다
ALTER TABLE material_lot MODIFY (
    purchase_order_id NULL,
    received_at       NULL,
    received_qty      NULL,
    remaining_qty     NULL
);

-- 네 칸은 모두 채우거나 모두 비운다. 주문만 비고 입고량은 적힌 반쯤 채운 줄을 막는다.
-- 남은 양의 검사(ck_material_lot_remaining_qty)는 칸이 비면 통과하므로 그대로 둔다
ALTER TABLE material_lot ADD CONSTRAINT ck_material_lot_receipt CHECK (
    (purchase_order_id IS NULL AND received_at IS NULL AND received_qty IS NULL AND remaining_qty IS NULL)
    OR (purchase_order_id IS NOT NULL AND received_at IS NOT NULL AND received_qty IS NOT NULL AND remaining_qty IS NOT NULL)
);
