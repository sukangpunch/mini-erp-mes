-- V15__document_search.sql
-- 문서 검색(#215). 에이전트가 근거로 찾는 법령과 생성 사내 문서, 그 조각과 좌표.
-- 칸은 2026-12-27에 사용자가 초안을 검토해 정함. 벡터 인덱스는 실행계획과 시간을 잰 뒤에 만든다

-- 문서 번호와 조각 번호. 애플리케이션이 먼저 받는다
CREATE SEQUENCE seq_document;
CREATE SEQUENCE seq_document_chunk;

-- 검색할 문서 하나. 거르는 이름표(설비, 금형, 불량 유형)는 문서에 두고 조각이 물려받는다.
-- 법령은 지금 시행 중인 판만 둔다. 개정되면 같은 줄을 고치고 조각을 다시 만든다
CREATE TABLE document (
    document_id      NUMBER(19)         NOT NULL,
    document_code    VARCHAR2(100 CHAR) NOT NULL,
    document_type    VARCHAR2(20 CHAR)  NOT NULL,
    title            VARCHAR2(200 CHAR) NOT NULL,
    -- 원문을 여는 주소. 법령은 국가법령정보센터, 생성 문서는 GitHub 의 원문 파일
    source_url       VARCHAR2(500 CHAR) NOT NULL,
    -- 법령은 시행일, 사내 문서는 개정일
    effective_date   DATE               NOT NULL,
    -- 문서 종류에 따라 하나만 차거나 모두 빈다
    equipment_id     NUMBER(19),
    mold_id          NUMBER(19),
    defect_type_code VARCHAR2(30 CHAR),
    -- 원문의 SHA-256(16진수). 바뀐 문서만 다시 조각내고 임베딩한다
    content_hash     VARCHAR2(64 CHAR)  NOT NULL,
    -- 조각의 좌표를 만든 모델. 질문의 모델과 다르면 검색하지 않는다
    embedding_model  VARCHAR2(100 CHAR) NOT NULL,
    CONSTRAINT pk_document PRIMARY KEY (document_id),
    CONSTRAINT uk_document_document_code UNIQUE (document_code),
    -- 설비 매뉴얼은 설비마다, 작업표준서는 금형마다, 불량 조치 가이드는 유형마다 하나다.
    -- 빈 칸은 유일 검사에서 빠지므로 법령과 사내 절차는 여럿이어도 된다. 이 유일 인덱스가 외래키의 인덱스를 겸한다
    CONSTRAINT uk_document_equipment_id UNIQUE (equipment_id),
    CONSTRAINT uk_document_mold_id UNIQUE (mold_id),
    CONSTRAINT uk_document_defect_type_code UNIQUE (defect_type_code),
    CONSTRAINT fk_document_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_document_mold FOREIGN KEY (mold_id) REFERENCES mold (mold_id),
    CONSTRAINT fk_document_defect_type FOREIGN KEY (defect_type_code) REFERENCES defect_type (defect_type_code),
    CONSTRAINT ck_document_document_type CHECK (
        document_type IN ('LAW', 'EQUIPMENT_MANUAL', 'WORK_STANDARD', 'DEFECT_GUIDE', 'PROCEDURE')
    ),
    CONSTRAINT ck_document_effective_date CHECK (effective_date = TRUNC(effective_date)),
    -- 문서 종류와 이름표의 짝
    CONSTRAINT ck_document_label CHECK (
        (document_type = 'EQUIPMENT_MANUAL'
            AND equipment_id IS NOT NULL AND mold_id IS NULL AND defect_type_code IS NULL)
        OR (document_type = 'WORK_STANDARD'
            AND equipment_id IS NULL AND mold_id IS NOT NULL AND defect_type_code IS NULL)
        OR (document_type = 'DEFECT_GUIDE'
            AND equipment_id IS NULL AND mold_id IS NULL AND defect_type_code IS NOT NULL)
        OR (document_type IN ('LAW', 'PROCEDURE')
            AND equipment_id IS NULL AND mold_id IS NULL AND defect_type_code IS NULL)
    )
);

-- 문서를 자른 조각 하나. 검색은 이 줄을 VECTOR_DISTANCE 로 줄 세운다.
-- 문서를 바꿔 끼울 때는 프로그램이 조각을 먼저 지운다(ON DELETE CASCADE 를 걸지 않음)
CREATE TABLE document_chunk (
    chunk_id       NUMBER(19)          NOT NULL,
    document_id    NUMBER(19)          NOT NULL,
    -- 문서 안의 순서. 앞뒤 조각을 이어 읽을 때 쓴다
    chunk_no       NUMBER(5)           NOT NULL,
    -- 출처로 보여 줄 자리. 예: 제32조(보호구의 지급 등)
    section_label  VARCHAR2(200 CHAR)  NOT NULL,
    -- VARCHAR2 는 4000 바이트(한글 약 1300 자)에서 막혀 CLOB 으로 둔다
    content        CLOB                NOT NULL,
    -- bge-m3 의 좌표. 숫자 1024 개
    embedding      VECTOR(1024, FLOAT32) NOT NULL,
    CONSTRAINT pk_document_chunk PRIMARY KEY (chunk_id),
    -- 이 유일 인덱스가 외래키의 인덱스를 겸한다
    CONSTRAINT uk_document_chunk_document_id_chunk_no UNIQUE (document_id, chunk_no),
    CONSTRAINT fk_document_chunk_document FOREIGN KEY (document_id) REFERENCES document (document_id),
    CONSTRAINT ck_document_chunk_chunk_no CHECK (chunk_no >= 1)
);
