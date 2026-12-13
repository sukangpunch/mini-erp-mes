-- 실험: 설비와 시각으로 된 로컬 인덱스. 파티션마다 나뉘어 고른 파티션 안에서 그 설비의 줄만 찾는다. 판단 전이라 스키마 파일에는 넣지 않았다
WHENEVER SQLERROR EXIT FAILURE
SET TIMING ON
CREATE INDEX ix_cycle_log_equipment_occurred ON cycle_log (equipment_id, occurred_at) LOCAL;
EXEC DBMS_STATS.GATHER_INDEX_STATS(USER, 'IX_CYCLE_LOG_EQUIPMENT_OCCURRED')
SELECT SUM(bytes) / 1024 / 1024 AS index_mb FROM user_segments WHERE segment_name = 'IX_CYCLE_LOG_EQUIPMENT_OCCURRED';
SELECT SUM(bytes) / 1024 / 1024 AS table_mb FROM user_segments WHERE segment_name = 'CYCLE_LOG';
EXIT
