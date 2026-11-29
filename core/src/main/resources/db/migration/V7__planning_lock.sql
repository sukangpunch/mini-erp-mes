-- V7__planning_lock.sql
-- 계획을 한 번에 하나만 돌게 하는 열쇠. 이유는 docs/design/erd-decisions.md 의 "계획을 한 번에 하나만 돌게 하는 잠금용 테이블"에 있다.

-- 값을 담는 테이블이 아니라 잠글 대상이다. 계획이 시작할 때 이 줄을 SELECT ... FOR UPDATE NOWAIT 로 잠근다
CREATE TABLE planning_lock (
    lock_name VARCHAR2(30 CHAR) NOT NULL,
    CONSTRAINT pk_planning_lock PRIMARY KEY (lock_name)
);

-- 열쇠는 하나뿐이다. 프로그램은 이 줄을 넣거나 지우지 않는다
INSERT INTO planning_lock (lock_name) VALUES ('PLANNING');
