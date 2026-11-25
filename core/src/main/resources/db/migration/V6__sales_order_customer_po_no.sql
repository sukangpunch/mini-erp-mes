-- V6__sales_order_customer_po_no.sql
-- 수주의 번호를 둘로 나눈다. order_no 는 우리 쪽 수주번호(core 가 매긴다), customer_po_no 는 고객 발주번호다.
-- 이유는 docs/design/erd-decisions.md 의 "수주의 번호는 둘이다"에 있다.

-- 고객이 자기 주문에 붙인 번호. 전화 주문처럼 없으면 비어 있다. 고객마다 모양이 달라 넉넉히 잡는다
ALTER TABLE sales_order ADD (customer_po_no VARCHAR2(50 CHAR));

-- 같은 고객의 같은 발주번호는 한 번만 들어간다. 발주번호가 있는 줄에만 적용한다.
-- (customer_id, customer_po_no) 에 그냥 유일 제약을 걸면 Oracle 은 발주번호가 비어 있는 줄끼리도
-- 고객이 같으면 중복으로 본다. 그래서 발주번호가 없을 때는 두 값이 모두 NULL 이 되는 식으로 인덱스를 만든다.
-- 모든 칸이 NULL 인 줄은 인덱스에 들어가지 않으므로 검사 대상에서 빠진다.
CREATE UNIQUE INDEX uk_sales_order_customer_po_no ON sales_order (
    CASE WHEN customer_po_no IS NOT NULL THEN customer_id END,
    customer_po_no
);
