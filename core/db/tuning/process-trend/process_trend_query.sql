-- CycleLogMapper.xml 의 findProcessTrend 에서 설비로 보는 갈래. 매퍼를 고치면 여기도 맞춘다
SELECT /*+ GATHER_PLAN_STATISTICS */ /* tuning:process_trend */
       TO_TIMESTAMP(:from_s, 'YYYY-MM-DD HH24:MI:SS') + NUMTODSINTERVAL(b.bucket_no * :bucket_hours, 'HOUR') AS bucket_start,
       COUNT(*) AS cycle_count,
       ROUND(AVG(b.cycle_time_sec), 2) AS cycle_time_sec_avg, MIN(b.cycle_time_sec) AS cycle_time_sec_min, MAX(b.cycle_time_sec) AS cycle_time_sec_max,
       ROUND(AVG(b.barrel_temp), 2) AS barrel_temp_avg, MIN(b.barrel_temp) AS barrel_temp_min, MAX(b.barrel_temp) AS barrel_temp_max,
       ROUND(AVG(b.mold_temp), 2) AS mold_temp_avg, MIN(b.mold_temp) AS mold_temp_min, MAX(b.mold_temp) AS mold_temp_max,
       ROUND(AVG(b.hopper_temp), 2) AS hopper_temp_avg, MIN(b.hopper_temp) AS hopper_temp_min, MAX(b.hopper_temp) AS hopper_temp_max,
       ROUND(AVG(b.injection_pressure), 2) AS injection_pressure_avg, MIN(b.injection_pressure) AS injection_pressure_min,
       MAX(b.injection_pressure) AS injection_pressure_max,
       ROUND(AVG(b.injection_speed), 2) AS injection_speed_avg, MIN(b.injection_speed) AS injection_speed_min, MAX(b.injection_speed) AS injection_speed_max,
       ROUND(AVG(b.filling_time_sec), 2) AS filling_time_sec_avg, MIN(b.filling_time_sec) AS filling_time_sec_min,
       MAX(b.filling_time_sec) AS filling_time_sec_max,
       ROUND(AVG(b.cushion), 2) AS cushion_avg, MIN(b.cushion) AS cushion_min, MAX(b.cushion) AS cushion_max
FROM (
    SELECT FLOOR(
               (EXTRACT(DAY FROM (cl.occurred_at - TO_TIMESTAMP(:from_s, 'YYYY-MM-DD HH24:MI:SS'))) * 24
                + EXTRACT(HOUR FROM (cl.occurred_at - TO_TIMESTAMP(:from_s, 'YYYY-MM-DD HH24:MI:SS'))))
               / :bucket_hours
           ) AS bucket_no,
           cl.cycle_time_sec, cl.barrel_temp, cl.mold_temp, cl.hopper_temp,
           cl.injection_pressure, cl.injection_speed, cl.filling_time_sec, cl.cushion
    FROM cycle_log cl
    WHERE cl.occurred_at >= TO_TIMESTAMP(:from_s, 'YYYY-MM-DD HH24:MI:SS')
      AND TO_TIMESTAMP(:to_s, 'YYYY-MM-DD HH24:MI:SS') > cl.occurred_at
      AND cl.equipment_id = :equipment_id
) b
GROUP BY ROLLUP(b.bucket_no)
ORDER BY b.bucket_no NULLS LAST;
