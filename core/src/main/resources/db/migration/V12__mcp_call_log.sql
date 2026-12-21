-- V12__mcp_call_log.sql
-- MCP 호출 감사 로그(#189). 조회와 변경을 가리지 않고 모든 호출을 한 줄씩 남긴다.
-- 변경안을 가리키는 change_request_id 는 변경안 테이블을 만들 때(#190) 외래키와 함께 더한다(2026-12-21에 사용자가 정함)

-- 기록 번호. 애플리케이션이 먼저 받는다
CREATE SEQUENCE seq_mcp_call_log;

-- 호출 하나. 결과는 통째로 담지 않고 넘긴 값과 결과 코드만 남긴다
CREATE TABLE mcp_call_log (
    mcp_call_log_id NUMBER(19)         NOT NULL,
    tool_name       VARCHAR2(100 CHAR) NOT NULL,
    user_id         NUMBER(19)         NOT NULL,
    -- 게임 시각
    called_at       TIMESTAMP(3)       NOT NULL,
    -- 넘긴 값. VARCHAR2 는 4000바이트(한글 약 1300자)에서 잘려 CLOB 로 둔다
    arguments_json  CLOB               NOT NULL,
    -- OK 또는 오류 코드. 오류 코드가 늘 때마다 스키마를 고치지 않으려고 검사 제약을 두지 않는다
    result_code     VARCHAR2(50 CHAR)  NOT NULL,
    CONSTRAINT pk_mcp_call_log PRIMARY KEY (mcp_call_log_id),
    CONSTRAINT fk_mcp_call_log_app_user FOREIGN KEY (user_id) REFERENCES app_user (user_id),
    CONSTRAINT ck_mcp_call_log_arguments_json CHECK (arguments_json IS JSON)
);

-- 외래키의 인덱스. 구간 조회용 인덱스는 실행계획을 잰 뒤에 더한다
CREATE INDEX ix_mcp_call_log_user_id ON mcp_call_log (user_id);
