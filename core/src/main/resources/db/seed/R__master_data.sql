-- R__master_data.sql
-- 가상 공장의 기준정보와 근무 달력. 모두 생성 데이터다.
-- 원본은 docs/domain/master-data.md 이고, 설비와 금형과 사이클 타임과 BOM 이 시뮬레이터의 simulator/data/factory.yaml 과
-- 같은지는 MasterSeedTest 가 본다.
--
-- 스키마(db/migration)와 다른 폴더에 두어 실제로 띄울 때만 넣는다. 테스트의 DB 는 비워 두고 픽스처로 채운다(config/application.yml).
-- 이름이 R__ 로 시작하는 파일은 Flyway 가 스키마 파일을 모두 적용한 뒤에 돌리고, 내용이 바뀔 때마다 다시 돌린다.
-- 그래서 이미 있으면 고치고 없으면 넣는다. 두 번 돌려도 줄이 늘지 않는다.
-- 지운 줄은 다시 돌려도 지워지지 않는다. 지울 것은 따로 정한다.
--
-- 시퀀스로 번호를 받는 표는 문서의 순서대로 한 줄씩 넣는다. 여러 줄을 한 MERGE 로 넣으면 Oracle 이 줄을 처리하는 순서를
-- 보장하지 않아 사출 1라인이 5번이 되는 식으로 번호가 섞인다. DB 를 직접 볼 때 헷갈리지 않게 하려는 것이다.
-- 이 표들은 MERGE 를 쓰지 않고 고쳐 본 뒤 없을 때만 넣는다. MERGE 는 이미 있는 줄에도 시퀀스를 하나씩 써서,
-- 파일을 고칠 때마다 번호가 건너뛴다. 번호가 없는 표(BOM, 금형-설비, 달력, 불량 유형, 재주문 기준)는 MERGE 로 넣는다.
-- 파일 전체가 PL/SQL 블록 하나라 끝의 / 로 끝난다.
BEGIN
    -- ───────────── 품목 (38) ─────────────
    -- 완제품 16, 성형품 16, 원자재 6
    FOR r IN (
        SELECT * FROM (VALUES
            (1, 'F-SM1-LH', '윈드실드 사이드 몰딩 V1 LH', 'FINISHED', 'EA'),
            (2, 'F-SM1-RH', '윈드실드 사이드 몰딩 V1 RH', 'FINISHED', 'EA'),
            (3, 'F-SM2-LH', '윈드실드 사이드 몰딩 V2 LH', 'FINISHED', 'EA'),
            (4, 'F-SM2-RH', '윈드실드 사이드 몰딩 V2 RH', 'FINISHED', 'EA'),
            (5, 'F-WA1-LH', '휠아치 몰딩 V1 LH', 'FINISHED', 'EA'),
            (6, 'F-WA1-RH', '휠아치 몰딩 V1 RH', 'FINISHED', 'EA'),
            (7, 'F-RC1-LH', '루프랙 커버 V1 LH', 'FINISHED', 'EA'),
            (8, 'F-RC1-RH', '루프랙 커버 V1 RH', 'FINISHED', 'EA'),
            (9, 'F-RC2-LH', '루프랙 커버 V2 LH', 'FINISHED', 'EA'),
            (10, 'F-RC2-RH', '루프랙 커버 V2 RH', 'FINISHED', 'EA'),
            (11, 'F-BM1-LH', '벨트라인 몰딩 V1 LH', 'FINISHED', 'EA'),
            (12, 'F-BM1-RH', '벨트라인 몰딩 V1 RH', 'FINISHED', 'EA'),
            (13, 'F-PC2-LH', '필러 커버 V2 LH', 'FINISHED', 'EA'),
            (14, 'F-PC2-RH', '필러 커버 V2 RH', 'FINISHED', 'EA'),
            (15, 'F-GM1', '그릴 몰딩 V1', 'FINISHED', 'EA'),
            (16, 'F-GM2', '그릴 몰딩 V2', 'FINISHED', 'EA'),
            (17, 'S-SM1-LH', '윈드실드 사이드 몰딩 V1 LH 성형품', 'SEMI', 'EA'),
            (18, 'S-SM1-RH', '윈드실드 사이드 몰딩 V1 RH 성형품', 'SEMI', 'EA'),
            (19, 'S-SM2-LH', '윈드실드 사이드 몰딩 V2 LH 성형품', 'SEMI', 'EA'),
            (20, 'S-SM2-RH', '윈드실드 사이드 몰딩 V2 RH 성형품', 'SEMI', 'EA'),
            (21, 'S-WA1-LH', '휠아치 몰딩 V1 LH 성형품', 'SEMI', 'EA'),
            (22, 'S-WA1-RH', '휠아치 몰딩 V1 RH 성형품', 'SEMI', 'EA'),
            (23, 'S-RC1-LH', '루프랙 커버 V1 LH 성형품', 'SEMI', 'EA'),
            (24, 'S-RC1-RH', '루프랙 커버 V1 RH 성형품', 'SEMI', 'EA'),
            (25, 'S-RC2-LH', '루프랙 커버 V2 LH 성형품', 'SEMI', 'EA'),
            (26, 'S-RC2-RH', '루프랙 커버 V2 RH 성형품', 'SEMI', 'EA'),
            (27, 'S-BM1-LH', '벨트라인 몰딩 V1 LH 성형품', 'SEMI', 'EA'),
            (28, 'S-BM1-RH', '벨트라인 몰딩 V1 RH 성형품', 'SEMI', 'EA'),
            (29, 'S-PC2-LH', '필러 커버 V2 LH 성형품', 'SEMI', 'EA'),
            (30, 'S-PC2-RH', '필러 커버 V2 RH 성형품', 'SEMI', 'EA'),
            (31, 'S-GM1', '그릴 몰딩 V1 성형품', 'SEMI', 'EA'),
            (32, 'S-GM2', '그릴 몰딩 V2 성형품', 'SEMI', 'EA'),
            (33, 'R-PP', '수지 PP', 'RAW', 'KG'),
            (34, 'R-ASA', '수지 ASA', 'RAW', 'KG'),
            (35, 'R-MB-BK', '마스터배치 흑색', 'RAW', 'KG'),
            (36, 'R-MB-GY', '마스터배치 회색', 'RAW', 'KG'),
            (37, 'R-CLIP-A', '고정 클립 A', 'RAW', 'EA'),
            (38, 'R-CLIP-B', '고정 클립 B', 'RAW', 'EA')
        ) v (ord, item_code, item_name, item_type, unit)
        ORDER BY ord
    ) LOOP
        UPDATE item SET item_name = r.item_name, item_type = r.item_type, unit = r.unit
        WHERE item_code = r.item_code;
        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO item (item_id, item_code, item_name, item_type, unit)
            VALUES (seq_item.NEXTVAL, r.item_code, r.item_name, r.item_type, r.unit);
        END IF;
    END LOOP;

    -- ───────────── BOM ─────────────
    -- 성형품 하나에 드는 수지와 마스터배치(kg), 완제품 하나에 드는 성형품과 클립(개)
    MERGE INTO bom t
    USING (
        SELECT p.item_id AS parent_item_id, c.item_id AS child_item_id, v.qty_per
        FROM (VALUES
            ('S-SM1-LH', 'R-ASA', 0.450),
            ('S-SM1-LH', 'R-MB-BK', 0.009),
            ('S-SM1-RH', 'R-ASA', 0.450),
            ('S-SM1-RH', 'R-MB-BK', 0.009),
            ('S-SM2-LH', 'R-ASA', 0.450),
            ('S-SM2-LH', 'R-MB-BK', 0.009),
            ('S-SM2-RH', 'R-ASA', 0.450),
            ('S-SM2-RH', 'R-MB-BK', 0.009),
            ('S-WA1-LH', 'R-PP', 0.500),
            ('S-WA1-LH', 'R-MB-GY', 0.010),
            ('S-WA1-RH', 'R-PP', 0.500),
            ('S-WA1-RH', 'R-MB-GY', 0.010),
            ('S-RC1-LH', 'R-ASA', 0.600),
            ('S-RC1-LH', 'R-MB-BK', 0.012),
            ('S-RC1-RH', 'R-ASA', 0.600),
            ('S-RC1-RH', 'R-MB-BK', 0.012),
            ('S-RC2-LH', 'R-ASA', 0.600),
            ('S-RC2-LH', 'R-MB-BK', 0.012),
            ('S-RC2-RH', 'R-ASA', 0.600),
            ('S-RC2-RH', 'R-MB-BK', 0.012),
            ('S-BM1-LH', 'R-PP', 0.300),
            ('S-BM1-LH', 'R-MB-BK', 0.006),
            ('S-BM1-RH', 'R-PP', 0.300),
            ('S-BM1-RH', 'R-MB-BK', 0.006),
            ('S-PC2-LH', 'R-PP', 0.250),
            ('S-PC2-LH', 'R-MB-BK', 0.005),
            ('S-PC2-RH', 'R-PP', 0.250),
            ('S-PC2-RH', 'R-MB-BK', 0.005),
            ('S-GM1', 'R-ASA', 0.200),
            ('S-GM1', 'R-MB-GY', 0.004),
            ('S-GM2', 'R-ASA', 0.200),
            ('S-GM2', 'R-MB-GY', 0.004),
            ('F-SM1-LH', 'S-SM1-LH', 1),
            ('F-SM1-LH', 'R-CLIP-A', 6),
            ('F-SM1-RH', 'S-SM1-RH', 1),
            ('F-SM1-RH', 'R-CLIP-A', 6),
            ('F-SM2-LH', 'S-SM2-LH', 1),
            ('F-SM2-LH', 'R-CLIP-A', 6),
            ('F-SM2-RH', 'S-SM2-RH', 1),
            ('F-SM2-RH', 'R-CLIP-A', 6),
            ('F-WA1-LH', 'S-WA1-LH', 1),
            ('F-WA1-LH', 'R-CLIP-B', 4),
            ('F-WA1-RH', 'S-WA1-RH', 1),
            ('F-WA1-RH', 'R-CLIP-B', 4),
            ('F-RC1-LH', 'S-RC1-LH', 1),
            ('F-RC1-LH', 'R-CLIP-B', 4),
            ('F-RC1-RH', 'S-RC1-RH', 1),
            ('F-RC1-RH', 'R-CLIP-B', 4),
            ('F-RC2-LH', 'S-RC2-LH', 1),
            ('F-RC2-LH', 'R-CLIP-B', 4),
            ('F-RC2-RH', 'S-RC2-RH', 1),
            ('F-RC2-RH', 'R-CLIP-B', 4),
            ('F-BM1-LH', 'S-BM1-LH', 1),
            ('F-BM1-LH', 'R-CLIP-A', 5),
            ('F-BM1-RH', 'S-BM1-RH', 1),
            ('F-BM1-RH', 'R-CLIP-A', 5),
            ('F-PC2-LH', 'S-PC2-LH', 1),
            ('F-PC2-LH', 'R-CLIP-A', 3),
            ('F-PC2-RH', 'S-PC2-RH', 1),
            ('F-PC2-RH', 'R-CLIP-A', 3),
            ('F-GM1', 'S-GM1', 1),
            ('F-GM1', 'R-CLIP-A', 2),
            ('F-GM2', 'S-GM2', 1),
            ('F-GM2', 'R-CLIP-A', 2)
        ) v (parent_code, child_code, qty_per)
        JOIN item p ON p.item_code = v.parent_code
        JOIN item c ON c.item_code = v.child_code
    ) s
    ON (t.parent_item_id = s.parent_item_id AND t.child_item_id = s.child_item_id)
    WHEN MATCHED THEN UPDATE SET t.qty_per = s.qty_per
    WHEN NOT MATCHED THEN INSERT (parent_item_id, child_item_id, qty_per)
        VALUES (s.parent_item_id, s.child_item_id, s.qty_per);

    -- ───────────── 라인 (5) ─────────────
    -- 이름이 유일 제약은 아니지만 이 파일에서는 이름으로 같은 라인을 찾는다
    FOR r IN (
        SELECT * FROM (VALUES
            (1, '사출 1라인', 'INJECTION'),
            (2, '사출 2라인', 'INJECTION'),
            (3, '사출 3라인', 'INJECTION'),
            (4, '조립 1라인', 'ASSEMBLY'),
            (5, '조립 2라인', 'ASSEMBLY')
        ) v (ord, line_name, line_type)
        ORDER BY ord
    ) LOOP
        UPDATE line SET line_type = r.line_type
        WHERE line_name = r.line_name;
        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO line (line_id, line_name, line_type)
            VALUES (seq_line.NEXTVAL, r.line_name, r.line_type);
        END IF;
    END LOOP;

    -- ───────────── 설비 (20) ─────────────
    -- 설비 코드는 MQTT 토픽의 이름이라 시뮬레이터와 같아야 한다
    FOR r IN (
        SELECT v.ord, v.equipment_code, v.equipment_name, l.line_id, v.tonnage
        FROM (VALUES
            (1, 'eq01', '사출기 01', '사출 1라인', 850),
            (2, 'eq02', '사출기 02', '사출 1라인', 850),
            (3, 'eq03', '사출기 03', '사출 1라인', 650),
            (4, 'eq04', '사출기 04', '사출 1라인', 650),
            (5, 'eq05', '사출기 05', '사출 1라인', 650),
            (6, 'eq06', '사출기 06', '사출 2라인', 650),
            (7, 'eq07', '사출기 07', '사출 2라인', 650),
            (8, 'eq08', '사출기 08', '사출 2라인', 650),
            (9, 'eq09', '사출기 09', '사출 2라인', 450),
            (10, 'eq10', '사출기 10', '사출 2라인', 450),
            (11, 'eq11', '사출기 11', '사출 3라인', 350),
            (12, 'eq12', '사출기 12', '사출 3라인', 350),
            (13, 'eq13', '사출기 13', '사출 3라인', 350),
            (14, 'eq14', '사출기 14', '사출 3라인', 350),
            (15, 'as01', '조립기 01', '조립 1라인', NULL),
            (16, 'as02', '조립기 02', '조립 1라인', NULL),
            (17, 'as03', '조립기 03', '조립 1라인', NULL),
            (18, 'as04', '조립기 04', '조립 2라인', NULL),
            (19, 'as05', '조립기 05', '조립 2라인', NULL),
            (20, 'as06', '조립기 06', '조립 2라인', NULL)
        ) v (ord, equipment_code, equipment_name, line_name, tonnage)
        -- 라인 이름에는 유일 제약이 없다. 같은 이름이 둘이면 먼저 있던 것에 붙인다
        JOIN (SELECT line_name, MIN(line_id) AS line_id FROM line GROUP BY line_name) l ON l.line_name = v.line_name
        ORDER BY v.ord
    ) LOOP
        UPDATE equipment SET equipment_name = r.equipment_name, line_id = r.line_id, tonnage = r.tonnage
        WHERE equipment_code = r.equipment_code;
        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name, tonnage)
            VALUES (seq_equipment.NEXTVAL, r.line_id, r.equipment_code, r.equipment_name, r.tonnage);
        END IF;
    END LOOP;

    -- ───────────── 금형과 받침대 (16 + 16) ─────────────
    -- 예상 수율은 실제 불량률보다 조금 나쁘게 잡은 값이다(master-data.md). 받침대는 한 사이클에 하나를 조립하고 수율이 1이다
    FOR r IN (
        SELECT v.ord, v.mold_code, v.mold_type, i.item_id, v.cavity_count, v.expected_yield
        FROM (VALUES
            (1, 'M-SM1-LH', 'INJECTION_MOLD', 'S-SM1-LH', 1, 0.97),
            (2, 'M-SM1-RH', 'INJECTION_MOLD', 'S-SM1-RH', 1, 0.97),
            (3, 'M-SM2-LH', 'INJECTION_MOLD', 'S-SM2-LH', 1, 0.97),
            (4, 'M-SM2-RH', 'INJECTION_MOLD', 'S-SM2-RH', 1, 0.97),
            (5, 'M-WA1-LH', 'INJECTION_MOLD', 'S-WA1-LH', 1, 0.98),
            (6, 'M-WA1-RH', 'INJECTION_MOLD', 'S-WA1-RH', 1, 0.98),
            (7, 'M-RC1-LH', 'INJECTION_MOLD', 'S-RC1-LH', 1, 0.97),
            (8, 'M-RC1-RH', 'INJECTION_MOLD', 'S-RC1-RH', 1, 0.97),
            (9, 'M-RC2-LH', 'INJECTION_MOLD', 'S-RC2-LH', 1, 0.98),
            (10, 'M-RC2-RH', 'INJECTION_MOLD', 'S-RC2-RH', 1, 0.98),
            (11, 'M-BM1-LH', 'INJECTION_MOLD', 'S-BM1-LH', 2, 0.98),
            (12, 'M-BM1-RH', 'INJECTION_MOLD', 'S-BM1-RH', 2, 0.98),
            (13, 'M-PC2-LH', 'INJECTION_MOLD', 'S-PC2-LH', 2, 0.98),
            (14, 'M-PC2-RH', 'INJECTION_MOLD', 'S-PC2-RH', 2, 0.98),
            (15, 'M-GM1', 'INJECTION_MOLD', 'S-GM1', 4, 0.98),
            (16, 'M-GM2', 'INJECTION_MOLD', 'S-GM2', 4, 0.98),
            (17, 'J-F-SM1-LH', 'ASSEMBLY_JIG', 'F-SM1-LH', 1, 1),
            (18, 'J-F-SM1-RH', 'ASSEMBLY_JIG', 'F-SM1-RH', 1, 1),
            (19, 'J-F-RC1-LH', 'ASSEMBLY_JIG', 'F-RC1-LH', 1, 1),
            (20, 'J-F-RC1-RH', 'ASSEMBLY_JIG', 'F-RC1-RH', 1, 1),
            (21, 'J-F-BM1-LH', 'ASSEMBLY_JIG', 'F-BM1-LH', 1, 1),
            (22, 'J-F-BM1-RH', 'ASSEMBLY_JIG', 'F-BM1-RH', 1, 1),
            (23, 'J-F-WA1-LH', 'ASSEMBLY_JIG', 'F-WA1-LH', 1, 1),
            (24, 'J-F-WA1-RH', 'ASSEMBLY_JIG', 'F-WA1-RH', 1, 1),
            (25, 'J-F-GM1', 'ASSEMBLY_JIG', 'F-GM1', 1, 1),
            (26, 'J-F-SM2-LH', 'ASSEMBLY_JIG', 'F-SM2-LH', 1, 1),
            (27, 'J-F-SM2-RH', 'ASSEMBLY_JIG', 'F-SM2-RH', 1, 1),
            (28, 'J-F-RC2-LH', 'ASSEMBLY_JIG', 'F-RC2-LH', 1, 1),
            (29, 'J-F-RC2-RH', 'ASSEMBLY_JIG', 'F-RC2-RH', 1, 1),
            (30, 'J-F-PC2-LH', 'ASSEMBLY_JIG', 'F-PC2-LH', 1, 1),
            (31, 'J-F-PC2-RH', 'ASSEMBLY_JIG', 'F-PC2-RH', 1, 1),
            (32, 'J-F-GM2', 'ASSEMBLY_JIG', 'F-GM2', 1, 1)
        ) v (ord, mold_code, mold_type, item_code, cavity_count, expected_yield)
        JOIN item i ON i.item_code = v.item_code
        ORDER BY v.ord
    ) LOOP
        UPDATE mold SET mold_type = r.mold_type, item_id = r.item_id,
            cavity_count = r.cavity_count, expected_yield = r.expected_yield
        WHERE mold_code = r.mold_code;
        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO mold (mold_id, mold_code, mold_type, status, item_id, cavity_count, expected_yield)
            VALUES (seq_mold.NEXTVAL, r.mold_code, r.mold_type, 'AVAILABLE', r.item_id, r.cavity_count, r.expected_yield);
        END IF;
    END LOOP;

    -- ───────────── 금형-설비 ─────────────
    -- 주 설비와 보조 설비. 보조 설비에서는 사이클 타임이 10% 길다(master-data.md, behavior.yaml 의 backup_cycle_factor)
    MERGE INTO mold_equipment t
    USING (
        SELECT m.mold_id, e.equipment_id, v.std_cycle_time_sec
        FROM (VALUES
            ('M-SM1-LH', 'eq01', 55.00),
            ('M-SM1-LH', 'eq03', 60.50),
            ('M-SM1-RH', 'eq02', 55.00),
            ('M-SM1-RH', 'eq03', 60.50),
            ('M-SM2-LH', 'eq03', 57.00),
            ('M-SM2-LH', 'eq05', 62.70),
            ('M-SM2-RH', 'eq04', 57.00),
            ('M-SM2-RH', 'eq05', 62.70),
            ('M-WA1-LH', 'eq05', 50.00),
            ('M-WA1-RH', 'eq05', 50.00),
            ('M-RC1-LH', 'eq06', 60.00),
            ('M-RC1-LH', 'eq08', 66.00),
            ('M-RC1-RH', 'eq07', 60.00),
            ('M-RC1-RH', 'eq08', 66.00),
            ('M-RC2-LH', 'eq08', 62.00),
            ('M-RC2-RH', 'eq08', 62.00),
            ('M-BM1-LH', 'eq09', 45.00),
            ('M-BM1-LH', 'eq10', 49.50),
            ('M-BM1-RH', 'eq10', 45.00),
            ('M-BM1-RH', 'eq09', 49.50),
            ('M-PC2-LH', 'eq11', 35.00),
            ('M-PC2-RH', 'eq11', 35.00),
            ('M-GM1', 'eq12', 30.00),
            ('M-GM2', 'eq12', 30.00),
            ('J-F-SM1-LH', 'as01', 35.00),
            ('J-F-SM1-LH', 'as04', 38.50),
            ('J-F-SM1-RH', 'as02', 35.00),
            ('J-F-SM1-RH', 'as04', 38.50),
            ('J-F-RC1-LH', 'as01', 32.00),
            ('J-F-RC1-LH', 'as05', 35.20),
            ('J-F-RC1-RH', 'as02', 32.00),
            ('J-F-RC1-RH', 'as05', 35.20),
            ('J-F-BM1-LH', 'as03', 30.00),
            ('J-F-BM1-LH', 'as05', 33.00),
            ('J-F-BM1-RH', 'as03', 30.00),
            ('J-F-BM1-RH', 'as05', 33.00),
            ('J-F-WA1-LH', 'as03', 30.00),
            ('J-F-WA1-RH', 'as03', 30.00),
            ('J-F-GM1', 'as03', 25.00),
            ('J-F-SM2-LH', 'as04', 35.00),
            ('J-F-SM2-LH', 'as01', 38.50),
            ('J-F-SM2-RH', 'as05', 35.00),
            ('J-F-SM2-RH', 'as01', 38.50),
            ('J-F-RC2-LH', 'as04', 32.00),
            ('J-F-RC2-RH', 'as05', 32.00),
            ('J-F-PC2-LH', 'as06', 28.00),
            ('J-F-PC2-RH', 'as06', 28.00),
            ('J-F-GM2', 'as06', 25.00)
        ) v (mold_code, equipment_code, std_cycle_time_sec)
        JOIN mold m ON m.mold_code = v.mold_code
        JOIN equipment e ON e.equipment_code = v.equipment_code
    ) s
    ON (t.mold_id = s.mold_id AND t.equipment_id = s.equipment_id)
    WHEN MATCHED THEN UPDATE SET t.std_cycle_time_sec = s.std_cycle_time_sec
    WHEN NOT MATCHED THEN INSERT (mold_id, equipment_id, std_cycle_time_sec)
        VALUES (s.mold_id, s.equipment_id, s.std_cycle_time_sec);

    -- ───────────── 교대 (2) ─────────────
    -- 주야 2교대(2026-12-01에 사용자가 정함)
    FOR r IN (
        SELECT * FROM (VALUES
            (1, '주간', '06:00', '18:00'),
            (2, '야간', '18:00', '06:00')
        ) v (ord, shift_name, start_time, end_time)
        ORDER BY ord
    ) LOOP
        UPDATE shift SET start_time = r.start_time, end_time = r.end_time
        WHERE shift_name = r.shift_name;
        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO shift (shift_id, shift_name, start_time, end_time)
            VALUES (seq_shift.NEXTVAL, r.shift_name, r.start_time, r.end_time);
        END IF;
    END LOOP;

    -- ───────────── 근무 달력 ─────────────
    -- 매일 일한다(주 7일, 2026-12-01에 사용자가 정함). 달력에 없는 날은 근무일이 아니므로 게임 시계보다 앞까지 넣어 둔다.
    -- 2025-01-01 ~ 2056-12-31. 배속 288 에서 시계가 2026-12 에 시작하면 약 30년, 실제 약 38일을 버틴다(2026-12-05에 사용자가 정함).
    -- 끝에 가까워지면 끝 날짜를 늘린다. 이미 있는 날은 고치지 않아 나중에 쉬는 날로 바꾼 것을 덮지 않는다
    MERGE INTO work_calendar t
    USING (
        SELECT DATE '2025-01-01' + LEVEL - 1 AS work_date
        FROM dual
        CONNECT BY LEVEL <= DATE '2057-01-01' - DATE '2025-01-01'
    ) s
    ON (t.work_date = s.work_date)
    WHEN NOT MATCHED THEN INSERT (work_date, is_working_day)
        VALUES (s.work_date, TRUE);

    -- ───────────── 고객 (2), 공급사 (3) ─────────────
    -- 이름은 모두 지어낸 것이다
    FOR r IN (
        SELECT * FROM (VALUES (1, 'A사'), (2, 'B사')) v (ord, customer_name)
        ORDER BY ord
    ) LOOP
        INSERT INTO customer (customer_id, customer_name)
        SELECT seq_customer.NEXTVAL, r.customer_name FROM dual
        WHERE NOT EXISTS (SELECT 1 FROM customer c WHERE c.customer_name = r.customer_name);
    END LOOP;

    FOR r IN (
        SELECT * FROM (VALUES (1, '한빛수지'), (2, '대성컬러'), (3, '세진부품')) v (ord, supplier_name)
        ORDER BY ord
    ) LOOP
        INSERT INTO supplier (supplier_id, supplier_name)
        SELECT seq_supplier.NEXTVAL, r.supplier_name FROM dual
        WHERE NOT EXISTS (SELECT 1 FROM supplier s WHERE s.supplier_name = r.supplier_name);
    END LOOP;

    -- ───────────── 불량 유형 (6) ─────────────
    -- 코드는 시뮬레이터가 검사 결과에 쓰는 것과 같다. 초기허용불량만 셋업 직후에 버린 것이다
    MERGE INTO defect_type t
    USING (
        SELECT * FROM (VALUES
            ('SHORT_SHOT', '미성형', FALSE),
            ('SILVER_STREAK', '은줄', FALSE),
            ('BURR', '버', FALSE),
            ('SINK_MARK', '싱크마크', FALSE),
            ('WELD_LINE', '웰드라인', FALSE),
            ('STARTUP_SCRAP', '초기허용불량', TRUE)
        ) v (defect_type_code, defect_type_name, is_startup_scrap)
    ) s
    ON (t.defect_type_code = s.defect_type_code)
    WHEN MATCHED THEN UPDATE SET t.defect_type_name = s.defect_type_name, t.is_startup_scrap = s.is_startup_scrap
    WHEN NOT MATCHED THEN INSERT (defect_type_code, defect_type_name, is_startup_scrap)
        VALUES (s.defect_type_code, s.defect_type_name, s.is_startup_scrap);

    -- ───────────── 재주문 기준 (원자재 6) ─────────────
    -- 재주문점 = 납기 동안 쓰는 양 + 2일치(수지 7일치, 마스터배치 9일치, 클립 5일치), 한 번에 2주치를 주문한다(master-data.md).
    -- 하루 쓰는 양은 월 평균 수주 × BOM ÷ 30 으로 Claude 가 계산해 올림한 값이다. 수율과 재고는 넣지 않았다.
    -- 예: 수지 ASA 는 한 달 102,350kg 이라 하루 3,411.7kg, 재주문점 7일치 23,882kg, 한 번에 2주치 47,764kg
    MERGE INTO item_replenishment t
    USING (
        SELECT i.item_id, sp.supplier_id, v.reorder_point, v.reorder_qty, v.lead_time_days
        FROM (VALUES
            ('R-ASA', '한빛수지', 23882, 47764, 5),
            ('R-PP', '한빛수지', 7782, 15564, 5),
            ('R-MB-BK', '대성컬러', 759, 1180, 7),
            ('R-MB-GY', '대성컬러', 56, 87, 7),
            ('R-CLIP-A', '세진부품', 192000, 537600, 3),
            ('R-CLIP-B', '세진부품', 62667, 175467, 3)
        ) v (item_code, supplier_name, reorder_point, reorder_qty, lead_time_days)
        JOIN item i ON i.item_code = v.item_code
        -- 공급사 이름에는 유일 제약이 없다. 같은 이름이 둘이면 먼저 있던 것으로 정해 원자재마다 한 줄이 되게 한다
        JOIN (SELECT supplier_name, MIN(supplier_id) AS supplier_id FROM supplier GROUP BY supplier_name) sp
            ON sp.supplier_name = v.supplier_name
    ) s
    ON (t.item_id = s.item_id)
    WHEN MATCHED THEN UPDATE SET t.supplier_id = s.supplier_id, t.reorder_point = s.reorder_point,
        t.reorder_qty = s.reorder_qty, t.lead_time_days = s.lead_time_days
    WHEN NOT MATCHED THEN INSERT (item_id, supplier_id, reorder_point, reorder_qty, lead_time_days)
        VALUES (s.item_id, s.supplier_id, s.reorder_point, s.reorder_qty, s.lead_time_days);
END;
/
