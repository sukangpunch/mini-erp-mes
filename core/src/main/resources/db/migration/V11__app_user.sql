-- V11__app_user.sql
-- 로그인하는 사람(APV-08). 역할 칸은 두지 않는다(APV-07)

-- 사용자 번호. 애플리케이션이 먼저 받는다
CREATE SEQUENCE seq_app_user;

-- 사용자. 로그인 아이디는 겹치지 않는다
CREATE TABLE app_user (
    user_id       NUMBER(19)         NOT NULL,
    login_id      VARCHAR2(50 CHAR)  NOT NULL,
    -- BCrypt 값은 60자다. 방식을 바꿀 여지를 두어 넉넉히 잡는다
    password_hash VARCHAR2(100 CHAR) NOT NULL,
    display_name  VARCHAR2(50 CHAR)  NOT NULL,
    CONSTRAINT pk_app_user PRIMARY KEY (user_id),
    CONSTRAINT uk_app_user_login_id UNIQUE (login_id)
);
