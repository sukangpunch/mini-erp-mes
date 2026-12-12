-- 공정값 추이(#178) 튜닝용 대량 데이터. 튜닝 전용 Oracle 에 스키마(Flyway 의 V 파일)와 기준정보(R 파일)를 넣은 뒤에 돌린다.
-- 설비마다 작업일마다 작업지시 하나, 06시부터 40초마다 사이클 하나(하루 2,160번)를 60 작업일 동안 넣는다.
-- 설비 20대면 약 260만 줄, 파티션 60여 개다. 값은 시드를 고정한 난수지만 행 순서가 보장되지 않아, 다시 돌리면 같은 사이클의 값이 달라질 수 있다. 줄 수와 분포는 같다.
WHENEVER SQLERROR EXIT FAILURE
SET TIMING ON
SET VERIFY OFF

DEFINE first_day = "DATE '2026-10-01'"
DEFINE days = 60
DEFINE cycles_per_day = 2160

MERGE INTO work_calendar t
USING (SELECT &first_day + LEVEL - 1 AS work_date FROM dual CONNECT BY LEVEL <= &days + 1) s
ON (t.work_date = s.work_date)
WHEN NOT MATCHED THEN INSERT (work_date, is_working_day) VALUES (s.work_date, TRUE);

-- 작업지시가 가리킬 수주 줄과 생산오더 하나. 튜닝에는 어느 품목인지 상관없다
INSERT INTO sales_order (sales_order_id, order_no, customer_id, ordered_at)
SELECT seq_sales_order.NEXTVAL, 'SO-TUNING', c.customer_id, TIMESTAMP '2026-09-30 09:00:00'
FROM (SELECT MIN(customer_id) AS customer_id FROM customer) c;

INSERT INTO sales_order_line (sales_order_line_id, sales_order_id, line_no, item_id, order_qty, due_date, status)
SELECT seq_sales_order_line.NEXTVAL, so.sales_order_id, 1, m.item_id, 1000000, DATE '2026-12-31', 'PLANNED'
FROM sales_order so
CROSS JOIN (SELECT MIN(item_id) AS item_id FROM mold) m
WHERE so.order_no = 'SO-TUNING';

INSERT INTO production_order (production_order_id, production_order_no, sales_order_line_id, parent_production_order_id,
                              item_id, required_qty, planned_qty, due_date, status)
SELECT seq_production_order.NEXTVAL, 'PO-TUNING', sol.sales_order_line_id, NULL, sol.item_id, 1000000, 1000000, DATE '2026-12-31', 'IN_PROGRESS'
FROM sales_order_line sol
JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
WHERE so.order_no = 'SO-TUNING';

-- 설비마다 올릴 수 있는 금형 가운데 번호가 가장 작은 것으로 작업일마다 작업지시 하나
INSERT INTO work_order (work_order_id, work_order_no, production_order_id, equipment_id, mold_id, work_date, seq_no,
                        planned_qty, planned_start_at, planned_end_at, status)
SELECT seq_work_order.NEXTVAL, 'WO-TUNING-' || me.equipment_id || '-' || TO_CHAR(d.work_date, 'YYYYMMDD'),
       po.production_order_id, me.equipment_id, me.mold_id, d.work_date, 1,
       &cycles_per_day, CAST(d.work_date AS TIMESTAMP) + INTERVAL '6' HOUR, CAST(d.work_date AS TIMESTAMP) + INTERVAL '30' HOUR, 'CLOSED'
FROM (SELECT equipment_id, MIN(mold_id) AS mold_id FROM mold_equipment GROUP BY equipment_id) me
CROSS JOIN (SELECT &first_day + LEVEL - 1 AS work_date FROM dual CONNECT BY LEVEL <= &days) d
CROSS JOIN (SELECT production_order_id FROM production_order WHERE production_order_no = 'PO-TUNING') po;

COMMIT;

EXEC DBMS_RANDOM.SEED(178)

-- 조립 라인의 설비는 사이클 타임만 있고 공정값은 비어 있다(PTR-05)
INSERT /*+ APPEND */ INTO cycle_log (equipment_id, cycle_seq, work_order_id, occurred_at, cycle_time_sec,
                                     barrel_temp, mold_temp, hopper_temp, injection_pressure, injection_speed, filling_time_sec, cushion)
SELECT wo.equipment_id,
       (wo.work_date - &first_day) * &cycles_per_day + n.n,
       wo.work_order_id,
       wo.planned_start_at + NUMTODSINTERVAL((n.n - 1) * 40 + ROUND(DBMS_RANDOM.VALUE(0, 30), 3), 'SECOND'),
       ROUND(DBMS_RANDOM.NORMAL * 0.8 + 40, 2),
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 2 + 230, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 1.5 + 60, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 1 + 80, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 3 + 120, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 1 + 55, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 0.05 + 1.5, 2) END,
       CASE WHEN l.line_type = 'INJECTION' THEN ROUND(DBMS_RANDOM.NORMAL * 0.3 + 8, 2) END
FROM work_order wo
JOIN equipment e ON e.equipment_id = wo.equipment_id
JOIN line l ON l.line_id = e.line_id
CROSS JOIN (SELECT LEVEL AS n FROM dual CONNECT BY LEVEL <= &cycles_per_day) n
WHERE wo.work_order_no LIKE 'WO-TUNING-%';

COMMIT;

-- 실행계획이 실제 줄 수를 알도록 통계를 모은다
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'CYCLE_LOG')
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'WORK_ORDER')

SELECT COUNT(*) AS cycle_rows FROM cycle_log;
SELECT COUNT(*) AS partitions FROM user_tab_partitions WHERE table_name = 'CYCLE_LOG';
EXIT
