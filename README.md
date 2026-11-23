# mini-erp-mes

가상의 자동차 외장 플라스틱 부품(몰딩·커버) 협력사(사출성형 + 조립)를 대상으로 한 미니 ERP/MES와 운영 에이전트입니다. 수주부터 출하까지의 흐름을 구현하고, 24시간 돌아가는 가상 공장 위에서 에이전트가 MCP 도구로 조회와 변경을 수행합니다.

모든 데이터는 시뮬레이터가 생성한 가상 데이터입니다.

## 구조

| 디렉터리 | 내용 |
| --- | --- |
| [core](core) | 코어 서비스, MQTT 수집기, 배치, MCP 서버 (Spring Boot + MyBatis) |
| [agent](agent) | 운영 에이전트와 평가 (FastAPI + LangGraph) |
| [simulator](simulator) | 공장 시뮬레이터 (Python) |
| [web](web) | 공장 배치도, 현황판, 승인 화면 (React) |
| [infra](infra) | Docker Compose, Terraform, Nginx |
| [db](db) | DDL, 마이그레이션, 적재 스크립트 |
| [docs](docs) | 계획, 아키텍처, ERD, 기록 |

## 문서

- [프로젝트 계획](docs/mini-erp-project.md)
