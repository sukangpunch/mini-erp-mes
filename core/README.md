# core

코어 서비스. Spring Boot + MyBatis.

- 마스터, 수주, 생산오더, 작업지시, 생산실적, 재고, 출하 API
- MQTT 수집기 (설비 사이클 로그 적재)
- 배치: 수주 생성, 계획, 출하·입고, 일마감
- MCP 서버 (조회 도구, 변경 도구, 호출 감사 로그)
- 화면으로 보내는 SSE
- DB 스키마: `src/main/resources/db/migration/`의 Flyway SQL. core가 뜰 때 적용된다
- 일괄 적재(SQL*Loader 제어 파일)와 튜닝 실험 SQL: `db/`

DB에 닿는 것은 core뿐입니다. agent, simulator, web은 DB에 직접 접속하지 않습니다.
