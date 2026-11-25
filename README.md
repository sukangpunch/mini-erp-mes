# mini-erp-mes

가상의 자동차 외장 플라스틱 부품(몰딩·커버) 협력사(사출성형 + 조립)를 대상으로 한 미니 ERP/MES와 운영 에이전트입니다. 수주부터 출하까지의 흐름을 구현하고, 24시간 돌아가는 가상 공장 위에서 에이전트가 MCP 도구로 조회와 변경을 수행합니다.

모든 데이터는 시뮬레이터가 생성한 가상 데이터입니다.

## 구조

| 디렉터리 | 내용 |
| --- | --- |
| [core](core) | 코어 서비스, MQTT 수집기, 배치, MCP 서버, DB 스키마 (Spring Boot + MyBatis + Flyway) |
| [agent](agent) | 운영 에이전트와 평가 (FastAPI + LangGraph) |
| [simulator](simulator) | 공장 시뮬레이터 (Python) |
| [web](web) | 픽셀 공장 화면, 현황판, 승인 화면 (React) |
| [infra](infra) | Docker Compose, Terraform, Nginx |
| [docs-site](docs-site) | 서비스 문서 사이트. `docs/`와 `ontology/`의 원본을 모아 공개 저장소의 GitHub Pages로 내보냄 |
| [ontology](ontology) | 온톨로지와 계층 사이 계약의 목록. 모든 파트가 따르는 원본 |
| [docs](docs) | 계획, 도메인, 설계, 데이터 근거, 기록 |

## 문서

- [프로젝트 계획](docs/plan/mini-erp-project.md)
