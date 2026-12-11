# ERP와 MES 모듈 나누기의 구현 계획

이슈 #154. 서버는 core 하나 그대로 두고, core 안의 패키지와 API 주소를 공통, ERP, MES, 흐름 조정으로 나눈다. 업무의 동작은 바뀌지 않는다.

## 정한 것

- 경계: ERP는 생산오더까지, MES는 작업지시부터다(2026-12-07에 사용자가 정함).
- 방향: MES가 ERP를 부르는 한 방향뿐이다. MES는 ERP의 공개 창구를 직접 부르고, 실적과 재고는 지금처럼 한 트랜잭션이다(2026-12-07에 사용자가 정함). 실무의 인터페이스 테이블 연동은 다음 작업 후보로 남긴다.
- API 주소: 업무 자원은 주인 모듈의 접두사(`/api/erp`, `/api/mes`, `/api/master`)를 붙이고, 업무가 아닌 것(로그인, 시계, 스트림)은 붙이지 않는다(2026-12-07에 사용자가 정함).
- 폴더: 공통(`global`, `master`, `gameclock`), `erp`, `mes`, `flow`(2026-12-07에 사용자가 정함).
- 05:00 계획에서 수주 줄마다 ERP와 MES를 번갈아 부르는 일은 `flow`가 맡는다(2026-12-07에 사용자가 정함).

## 목표 트리

```
com.minierp.core/
├── global/        공통: 설정, 오류, 공통 응답
├── master/        공통: 기준정보
├── gameclock/     공통: 게임 시계, 시계가 바뀐 기록, 경계의 일을 돈 기록, "계획이 끝남" 소식
├── erp/
│   ├── salesorder/
│   ├── planning/    생산오더, 계획 잠금, BOM 전개, 늦는 날수
│   ├── stock/
│   └── shipment/
├── mes/
│   ├── scheduling/  금형과 설비 고르기, 지시 수량, 작업일 나누기, 작업지시 만들기
│   ├── workorder/
│   ├── production/
│   ├── quality/
│   ├── collector/
│   ├── dispatch/
│   └── sse/
└── flow/          시각이 되면 ERP와 MES를 부른다: 05:00 계획, 매분 실적, 교대 마감, 출하
```

## 방향 규칙

| 패키지 | import해도 되는 곳 |
| --- | --- |
| `flow` | `erp`, `mes`, 공통 |
| `mes` | 공통, 그리고 `erp`의 공개 창구 |
| `mcp` | 공통, 그리고 `erp`와 `mes`의 공개 창구. 아무도 `mcp`를 import하지 않는다 |
| `erp` | 공통 |
| 공통 | 공통끼리 |

(위 표는 2026-12-07에 사용자가 정함. `mcp` 줄은 2026-12-11에 사용자가 정함)

`erp`의 공개 창구는 `erp`의 서비스와, 서비스가 주고받는 `domain`, `dto.internal`, 오류 코드다. MES는 `erp`의 매퍼, 파사드, 컨트롤러를 쓰지 못한다. 지금 이 창구를 쓰는 곳은 `production`의 두 파사드뿐이고, 쓰는 서비스는 `ProductionOrderService`와 `StockService`다. 창구를 이 넓이로 정한 것은 Claude가 정한 기본값이다.

새 검사 `ModuleDependencyUnitTest`가 이 표를 본다. 지금의 `LayerDependencyUnitTest`는 업무 이름을 `com.minierp.core` 바로 아래에서 읽으므로, `erp`와 `mes` 아래에서는 한 칸 더 내려가 읽게 고친다.

## 조각 넷 (커밋 넷, PR 하나)

### 조각 1. 폴더 옮기기

| 전 | 후 |
| --- | --- |
| `salesorder`, `planning`, `stock`, `shipment` | `erp/` 아래 |
| `workorder`, `production`, `quality`, `collector`, `dispatch`, `sse` | `mes/` 아래 |
| `global`, `master`, `gameclock` | 그대로 |

- `planning`은 이 조각에서 통째로 `erp/planning`에 두고, 조각 2에서 나눈다.
- 테스트는 같은 모양으로 옮긴다. `foundation/`은 그대로다.
- 매퍼 XML은 `mapper/{모듈}/{업무}/`로 옮기고, XML 안의 클래스 이름을 함께 고친다.
- 확인: `./gradlew build` 전체 통과, API 목록 스냅샷 그대로.

### 조각 2. 계획을 셋으로 나누기

| 지금 `planning`에 있는 것 | 가는 곳 | 까닭 |
| --- | --- | --- |
| `PlanningFacade`, `LinePlanningFacade`, 결과 DTO 셋 | `flow` | 수주 줄마다 ERP와 MES를 번갈아 부른다 |
| 생산오더(도메인, 매퍼, 서비스), 계획 잠금, `NewProductionOrderDto`, `LatenessCalculator` | `erp/planning` | 생산오더와 납기는 ERP의 일이다 |
| `MoldEquipmentSelector`, `OrderQtyCalculator`, `WorkDaySplitter`, 금형과 설비의 DTO 셋 | `mes/scheduling` | 금형, 설비, 작업일을 고르는 것은 MES의 일이다 |

- `mes/scheduling`에 `SchedulingFacade`를 새로 둔다. 지금 `LinePlanningFacade` 안의 비공개 함수(금형과 설비 고르기, 작업지시 만들기)를 옮겨 온 것이다.
- `flow`의 `LinePlanningFacade`는 ERP(재고 예약, 생산오더) → MES(금형과 설비, 지시 수량) → ERP(성형품 전개, 예약, 생산오더) → MES(사출과 조립의 작업지시) 순서로 부른다. 수주 줄 하나가 한 트랜잭션인 것은 그대로다.
- 오류 코드를 나눈다. 금형, 설비, 달력의 자리가 없는 것은 MES의 `SchedulingErrorCode`로 옮기고 코드 이름의 머리를 `SCHEDULING_`으로 바꾼다. 건너뛴 줄의 이유로만 쓰이고 API로 나가지 않는다. 이름을 바꾸는 것은 Claude가 정한 기본값이다.

### 조각 3. 시계를 둘로 나누고 방향을 검사

| 지금 `gameclock`에 있는 것 | 가는 곳 |
| --- | --- |
| `ScheduledJobFacade`, `GameClockScheduler`, `WakeResultDto` | `flow` |
| 시계, 시계의 API, 바뀐 기록, 경계의 일을 돈 기록, 경계 계산, `PlanFinishedEvent` | `gameclock` 그대로 |

- `PlanFinishedEvent`는 공통에 둔다. `flow`가 내고 `mes/dispatch`가 듣는다. `flow`에 두면 MES가 `flow`를 import하게 되어 방향이 거꾸로 된다.
- `ModuleDependencyUnitTest`를 더한다.

### 조각 4. API 주소와 문서

| 전 | 후 |
| --- | --- |
| `/api/sales-orders` | `/api/erp/sales-orders` |
| `/api/work-orders` | `/api/mes/work-orders` |
| `/api/items` | `/api/master/items` |
| `/api/customers` | `/api/master/customers` |
| `/api/game-clock`, `/api/stream` | 그대로 |

- 계약 변경이라 core, 웹(`endpoints.ts`와 테스트), `ontology/contracts.md`, `ontology/ontology.yaml`을 한 커밋에서 고친다.
- 규칙 문서: `core/.claude/rules/`의 패키지 구조, 테스트 폴더, 매퍼 XML 위치. 루트 `CLAUDE.md`의 설계 규칙에 모듈과 방향을 더한다. 사용자가 정한 줄을 바꾸는 곳은 문장을 보여 주고 묻는다.
- 용어집에 `scheduling`(일정 계획)과 `flow`(흐름 조정)를 더한다. 문서 사이트의 아키텍처 쪽에 최종 흐름 그림을 Mermaid로 남긴다.

## 확인

- 조각마다 `./gradlew build` 전체 통과. 업무 테스트는 고치지 않고 위치와 import만 바뀐다. 동작이 그대로라는 근거다.
- 웹의 검사와 테스트 통과.
- 머지 뒤 서버에 올려 게임 하루(실제 24분)를 돌리고 수주 → 계획 → 실적 → 출하가 이어지는지 본다.

## 조각마다의 질문과 답

| # | 조각 | 드린 질문 | 사용자의 답 (그대로) | 더한 것 |
| --- | --- | --- | --- | --- |
| 1 | 2 | 완제품 100개 주문, 완제품 재고 30, 성형품 재고 20, 조립 수율 0.95, 사출 수율 0.9일 때 `flow`가 ERP와 MES를 어떤 순서로 부르는가 | "ERP 를 부르면서 수주를 넣음, erp 가 mes에게 작업 명령하는데 완제품 30개 빼고, 성형품 20개 빼서 70개, 50개 생산 계획을 짜는데, 여기서 예상 수율을 기반으로 7x개, 5x개 생산 요청을 보냄" | 수주는 낮에 이미 들어와 있다. 업무의 뜻으로는 ERP가 MES에 명령하지만 코드에서는 `flow`가 둘을 부르고 ERP는 MES를 모른다. 조립이 74개를 시도하므로 성형품은 74 − 20 = 54, 사출 지시는 60이다. 74는 MES가 받침대를 골라야 나오므로 번갈아 불러야 한다. 열 차례의 표를 보여 줌 |
| 2 | 2 | (사이에 받은 물음) | "근데 지금보면 주문이 들어오면 공장이 비어있어도 다음날 오전 6시 까지 기다려야 하는데 이게 맞나?" | 지금은 맞다(하루 한 번 05:00 계획, 작업은 그날 06:00부터). 실무도 밤의 MRP이고 급한 주문은 예외로 다룬다. 이번에는 바꾸지 않고, 계획 확정 작업의 인터뷰에 "지금 계획 돌리기"를 갈림길로 넣는다 |
| 3 | 2 | (사이에 받은 물음) | "근무 달력에 자리가 없다는건, 다른 작업들이 꽉차서 설비가 안빈다는 뜻이야?", "달력이 끝나면 내년 달력을 만들면 되는거아니야? 지금 달력을 어떻게 관리하길래" | 설비가 차면 실패하지 않고 뒤로 밀린다. 달력은 2056년까지 넣어 두어 이 실패는 안전장치일 뿐이다. 질문의 예를 "사출 금형이 모두 정비 중"으로 바꿈 |
| 4 | 2 | 6번(사출 금형 고르기)에서 실패하면 A 주문에서 해 둔 예약과 조립 생산오더, 그리고 다음 B 주문은 어떻게 되나 (① 남음, 이어감 ② 되돌림, 이어감 ③ 되돌림, 그날 계획 멈춤) | "3" | 답은 ②다. 줄 하나가 한 트랜잭션이라 A는 통째로 되돌아가고, 업무 오류는 그 줄만 건너뛴 이유로 남기고 B로 간다. 계획 전체가 멈추는 것은 DB가 끊기는 것 같은 업무 오류가 아닌 실패뿐이다 |
| 5 | 2 | 05:00에 수주 줄 A, B, C를 차례로 계획하는데 B가 조립 생산오더까지 만든 뒤 사출 금형이 모두 정비 중이라 실패했다. 끝난 뒤 DB에서 A의 예약과 생산오더, B의 예약 10과 조립 생산오더 40, C는 각각 어떻게 되어 있나 | "1. 이건 잘되었으니 클리어 2. B 는 취소 3. C도 취소 같은 트랜잭션이기 떄문" | 1, 2는 맞다. 트랜잭션은 계획 전체가 아니라 수주 줄마다 하나라서 C는 이어서 계획되고, B는 건너뛴 줄에 까닭과 함께 남고 줄은 OPEN으로 다음 날 다시 계획된다. 계획 전체가 멈추는 것은 DB가 끊기는 것 같은 업무 오류가 아닌 실패뿐이다 |
| 6 | 2 | (사이에 받은 물음) | "아아 수주별로 하나의 트랜잭션 작업이 도는구나?" | 수주(머리)가 아니라 수주 줄마다다. 같은 수주 안에서도 줄 하나만 실패할 수 있다. 품목마다 금형, 설비, 재고가 달라 막히는 곳도 품목마다 다르기 때문이다. 확인 뒤 조각 2를 승인받음 |
| 7 | 3 | 다섯 줄의 import 가운데 방향 검사가 막는 것은? (1 flow가 SchedulingFacade, 2 mes가 erp의 StockService, 3 erp가 mes의 WorkOrderService, 4 PlanFinishedEvent를 flow로 옮긴 뒤 mes의 dispatch가 그것을, 5 mes가 erp의 StockMapper) | "2. erp 의 클래스를 mes 가 의존하게 됌 3. 동일 5. mes 가 erp 의 의존성을 의존하게됌" | 정답은 3, 4, 5다. 2는 정한 방향(MES → ERP)이고 서비스는 공개 창구라 통과한다. 갈리는 것은 엮였는지가 아니라 화살표의 방향이다. 4는 MES가 flow를 알게 되어 고리가 생기므로 막히고, 그래서 PlanFinishedEvent를 공통에 둔다. 5는 매퍼가 공개 창구가 아니라 재고 이동과 현재고를 함께 고치는 ERP의 규칙을 건너뛸 수 있어 막힌다. 설명 뒤 조각 3을 승인받음 |
| 8 | 4 | core만 새 주소로 바꿔 올리고 웹은 옛 주소 그대로면 수주 넣기, 수주 목록, 작업지시 목록, 공장 화면, 켜기와 멈추기는 각각 어떻게 되나 | "1 실패 2 실패 3.실패 4 실패 5.성공" | 4는 성공이다. 스트림은 업무 자원이 아닌 통로라 주소를 바꾸지 않는다(12-07의 규칙). 주소가 바뀌는 1, 2, 3은 어긋나는 순간 404로 깨지므로 core, 웹, 온톨로지를 한 커밋에서 고친다. 옛 주소를 넘겨 주는 길은 남기지 않는다(묻지 않고 정한 것). 확인 뒤 조각 4를 승인받음 |
