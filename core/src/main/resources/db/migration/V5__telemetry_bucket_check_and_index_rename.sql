-- V5__telemetry_bucket_check_and_index_rename.sql
-- 스키마를 머지한 뒤 리뷰에서 나온 지적 두 가지를 반영한다. 머지된 V1~V4 는 고치지 않는다.

-- 계측값 1분 요약은 1분의 시작 시각만 받는다. 초가 붙은 값이 들어오면 같은 1분이 두 줄이 되므로 막는다
ALTER TABLE equipment_telemetry_1m
    ADD CONSTRAINT ck_equipment_telemetry_1m_bucket_at CHECK (bucket_at = TRUNC(bucket_at, 'MI'));

-- 인덱스 이름은 참조 테이블이 아니라 칸의 이름을 따른다 (ix_{테이블}_{칸})
ALTER INDEX ix_work_order_mold_equipment RENAME TO ix_work_order_mold_id_equipment_id;
