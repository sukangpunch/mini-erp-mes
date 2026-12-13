-- 공정값 추이(#178)의 SQL 을 튜닝 전용 Oracle 에서 돌려 실행계획과 시간을 본다. 01_load.sql 뒤에 돌린다.
-- 매퍼의 findProcessTrend 와 같은 SQL 이다. sqlplus 는 TIMESTAMP 바인드를 못 만들어 글자 바인드를 TO_TIMESTAMP 로 바꾼다.
-- 쓰는 법: @02_measure.sql 설비코드 시작작업일 작업일수 칸시간 SQL파일 표시
--   예: @02_measure.sql eq05 2026-11-20 7 1 process_trend_query.sql tuning:process_trend
SET VERIFY OFF
SET FEEDBACK OFF
SET LINESIZE 220
SET PAGESIZE 200

VARIABLE equipment_id NUMBER
VARIABLE from_s VARCHAR2(19)
VARIABLE to_s VARCHAR2(19)
VARIABLE bucket_hours NUMBER

BEGIN
    SELECT equipment_id INTO :equipment_id FROM equipment WHERE equipment_code = '&1';
    :from_s := '&2 06:00:00';
    :to_s := TO_CHAR(TO_DATE('&2', 'YYYY-MM-DD') + &3, 'YYYY-MM-DD') || ' 06:00:00';
    :bucket_hours := &4;
END;
/

-- 같은 SQL 을 다섯 번 돌려 버퍼 캐시가 데워진 뒤의 시간을 본다. 첫 번은 디스크에서 읽는다
SET TIMING ON
SET AUTOTRACE TRACEONLY STATISTICS
@&5
@&5
@&5
@&5
@&5
SET AUTOTRACE OFF
SET TIMING OFF

-- 마지막 한 번의 실제 실행계획. Pstart, Pstop 이 읽은 파티션, A-Rows 가 실제 줄 수, Buffers 가 읽은 블록이다
-- AUTOTRACE 가 따로 SQL 을 돌리므로 직전 커서가 아니라 sql_id 로 찾는다. sql_text 는 앞 1000자뿐이라 앞머리의 표시로 찾는다
COLUMN sql_id NEW_VALUE trend_sql_id NOPRINT
SELECT sql_id
FROM v$sql
WHERE sql_text LIKE '%&6 */%'
  AND sql_text NOT LIKE '%v$sql%'
ORDER BY last_active_time DESC
FETCH FIRST 1 ROWS ONLY;
SELECT plan_table_output
FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR('&trend_sql_id', NULL, 'ALLSTATS LAST +PARTITION +PREDICATE'));
EXIT
