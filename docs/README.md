# docs

문서를 "어떤 질문에 답하는가"로 나눴습니다.

| 폴더 | 답하는 질문 |
| --- | --- |
| [plan](plan) | 무엇을 언제 할 것인가 |
| [domain](domain) | 공장이 어떻게 돌아가는가 |
| [design](design) | 어떻게 만들 것인가 |
| [data](data) | 데이터를 어떻게 만들 것인가 |
| [records](records) | 해 보니 어땠는가 |
| [research](research) | 바깥은 어떤가 |

온톨로지와 계층 사이 계약은 여기가 아니라 저장소 루트의 [`ontology/`](../ontology)에 있습니다. 읽는 문서가 아니라 모든 파트가 따르는 원본이기 때문입니다.

## plan

- [프로젝트 계획](plan/mini-erp-project.md): 목표, 범위, 단계, 결정
- [진행 상황](plan/progress.md): 현재 단계와 완료 기준 충족 여부, 다음 할 일

## domain

- [배경](domain/background.md): 왜 이 프로젝트를 했는가. 문장마다 출처와 단서를 적음
- [ERP, MES, SAP란 무엇인가](domain/erp-mes-sap.md): 세 가지의 뜻과 관계, 이 프로젝트와의 대응. 출처를 각주로 적음
- [공장 흐름](domain/factory-flow.md): 주문 하나를 수주부터 출하까지 따라가기, 업무 규칙
- [도메인 용어집](domain/glossary.md): 사출성형 ERP/MES 용어. 줄마다 근거와 출처를 적음

## design

- [아키텍처 그림](design/architecture/mini-erp-mes-architecture.png) ([HTML](design/architecture/mini-erp-mes-architecture.html))
- [논리 ERD](design/erd.dbml) ([그림](design/erd.svg)): 테이블 28개
- [ERD 설계 이유](design/erd-decisions.md): 선택마다 이유, 다른 길, 치르는 것
- [픽셀 공장 화면 시안](design/mockups/pixel-factory.html): 가짜 데이터로 움직이는 화면 시안. 브라우저로 엽니다

## data

- [공개 데이터 참고 기록: KAMP 사출성형](data/data-reference-kamp.md): 시뮬레이터가 따를 분포의 근거

앞으로 데이터 생성 규칙과 가정, 사건 목록이 들어옵니다.

## records

- [기록을 남기는 방법](records/README.md)

쿼리 튜닝, 수집기 검증, 부하 시험, 에이전트 평가의 결과가 쌓이는 곳입니다. 아직 기록은 없습니다.

## research

프로젝트 밖을 조사한 자료입니다. 조사한 시점의 단면이므로 폴더 이름에 연월을 붙입니다.

- [스마트팩토리와 ERP, MES 배경 근거 (2026-11)](research/2026-11-smart-factory-background/report.md): 배경으로 세우려던 주장을 문장 단위로 나눠 자료가 받치는 만큼을 가린 보고서. 갈래별 노트는 [notes](research/2026-11-smart-factory-background/notes)
- [ERP, MES, SAP 도메인 조사 노트 (2026-11)](research/2026-11-erp-mes-sap-domain/notes): 도메인 문서의 바탕. 항목마다 출처의 성격과 원문을 확인했는지를 적음
- [신입 ERP, MES 채용 공고 조사 (2026-11)](research/2026-11-job-postings/report.md): 공고 약 140건의 요구 기술과 자격, 스택 선택에 대한 판정. 표본이 2026년 하반기와 특정 회사에 치우쳐 있음. 갈래별 원본 노트는 [notes](research/2026-11-job-postings/notes)
