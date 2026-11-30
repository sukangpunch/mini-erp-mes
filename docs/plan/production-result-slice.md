# 실적 조각의 구현 계획

첫 번째 수직 흐름의 3번 조각(#75)을 어떻게 만들지를 적은 문서입니다. 무엇이 맞는 동작인지는 시나리오(`docs/domain/scenarios/production-result.md`, 39개)에 있고, 이 문서는 그것을 어떤 순서로, 어떤 클래스로, 어떤 테스트부터 만드는지를 정합니다. 2026-11-30에 Claude가 썼습니다.

구현하다가 이 계획과 달라지는 곳이 생기면 이 문서를 같은 PR에서 고칩니다.

## PR 셋으로 나눠 올린다

PR마다 이슈를 따로 열고, 묶음 이슈 #75는 마지막 PR에서 닫습니다.

| PR | 만드는 것 | 다루는 시나리오 | 끝났을 때 되는 것 |
| --- | --- | --- | --- |
| 1 | 실적을 다시 계산한다 | `RES-01`, `RES-02`, `RES-03` | 작업지시의 사이클과 불량을 교대별로 세어 실적을 적는다. 첫 사이클이 세어지면 작업지시가 도는 중, 생산오더가 진행 중이 된다. 재고는 아직 바뀌지 않는다 |
| 2 | 끝남과 마감 | `RES-04`, `RES-05`, `RES-06`, `RES-07`, `RES-09`, `RES-10-1`, `RES-10-2` | 작업지시가 끝나거나 교대가 끝나면 실적을 마감하고, 양품만큼 재고에 넣고, 그 수주 줄 몫으로 예약한다. 모자란 것이 드러난다 |
| 3 | 마감 뒤의 정정 | `RES-08`, `RES-10-3` | 마감한 뒤에 늦게 온 기록이 있으면 실적을 다시 계산하고 정정 기록으로 재고와 예약을 맞춘다. 스키마가 바뀐다 |

- PR 1이 끝난 `main`에는 실적만 계산되고 재고에 들어가지 않는 반쯤 된 것이 들어갑니다. 실적을 다시 계산하는 일은 API나 배치로 열려 있지 않아 밖에서 부를 수 없습니다.
- 스키마 변경을 PR 3으로 미룬 까닭: 정정이 필요한 것은 마감 뒤에 온 기록뿐입니다. PR 2까지는 생산 입고가 항상 +라서 지금의 스키마로 됩니다.

## 입구와 흐름

입구는 코드 안의 메서드 둘입니다. API로 열지 않습니다.

| 입구 | 하는 일 | 누가 부르나 |
| --- | --- | --- |
| 진행 중인 작업지시를 모두 다시 계산한다 | 설비에 내려갔거나 도는 중이고 작업일이 오늘까지인 작업지시를 하나씩 다시 계산한다 | 지금은 테스트. 2단계에서 1분마다 도는 배치 |
| 작업지시 하나를 다시 계산한다 | 그 작업지시의 실적을 다시 세고, 끝났으면 마감한다. 이미 끝난 작업지시도 받는다 | 지금은 테스트. 2단계에서 수집기가 끝난 작업지시의 기록을 늦게 받았을 때 |

작업지시 하나를 다시 계산하는 순서입니다.

1. 그 작업지시의 줄을 잠근다. 배치와 수집기가 같은 작업지시를 동시에 다시 계산하지 못하게 한다 (기다린다)
2. 사이클을 교대별로 세고 불량을 교대별로 더한다
3. 교대마다 만든 수량, 불량, 양품을 계산해 실적을 넣거나 고친다
4. 첫 사이클이 있으면 작업지시를 도는 중으로, 생산오더를 진행 중으로 바꾼다
5. 작업지시가 끝났는지 본다. 만든 수량이 지시한 수량 이상이거나 작업일이 끝났으면 끝난 것이다 (PR 2)
6. 끝난 교대의 실적과 끝난 작업지시의 실적을 마감한다. 마감하는 실적의 양품만큼 생산 입고를 적고 재고를 늘린다 (PR 2)
7. 그 수주 줄 몫의 예약을 맞춘다. 생산오더의 필요 수량과 마감된 양품의 합 가운데 작은 쪽이 예약되어 있어야 한다 (PR 2)
8. 이미 마감된 실적의 양품이 달라졌으면 차이만큼 정정을 적고 재고를 맞춘다 (PR 3)
9. 생산오더가 끝났는지 본다. 작업지시가 모두 끝났고 양품의 합이 필요 수량 이상이면 끝난 것이다 (PR 2)

- 작업지시 하나가 한 트랜잭션입니다. 실적, 상태, 이동 기록, 재고, 예약이 함께 커밋되거나 함께 되돌아갑니다.
- 작업지시 하나가 실패해도 다른 작업지시는 계속 다시 계산합니다. 계획의 입구가 수주 줄마다 하는 것과 같은 모양입니다.

## 클래스를 두는 곳

| 업무 | 맡는 것 | 테이블 | 클래스 (PR) |
| --- | --- | --- | --- |
| `production` (새로) | 입구, 작업지시 하나를 다시 계산하는 흐름, 실적 | `cycle_log`, `production_result` | `ProductionResultFacade`와 `WorkOrderResultFacade` (1), `CycleLogService`와 `CycleLogMapper` (1), `ProductionResultService`와 `ProductionResultMapper` (1), 계산 클래스 (1, 2) |
| `quality` (새로) | 불량 기록을 교대별로 더한다 | `defect_record` | `DefectRecordService`, `DefectRecordMapper` (1) |
| `workorder` (더함) | 다시 계산할 작업지시를 읽고, 잠그고, 상태를 바꾼다 | `work_order` | `WorkOrderService`와 `WorkOrderMapper`에 메서드를 더한다 (1, 2) |
| `planning` (더함) | 생산오더를 읽고 상태를 바꾼다. 모자란 수량을 계산한다 | `production_order` | `ProductionOrderService`와 `ProductionOrderMapper`에 메서드를 더한다 (1, 2) |
| `stock` (더함) | 생산 입고와 정정을 적고 재고를 고친다. 생산해서 잡은 예약을 맞춘다 | `stock_movement`, `stock_balance`, `stock_reservation` | `StockService`와 `StockMapper`에 메서드를 더한다 (2, 3) |
| `master` (더함) | 금형의 칸 수, 교대 | `mold`, `shift` | `MoldService`에 메서드를 더한다 (1). 교대는 조회의 조인에서 읽는다 |

- `WorkOrderResultFacade`를 따로 두는 까닭은 계획의 `LinePlanningFacade`와 같습니다. 작업지시 하나를 한 트랜잭션으로 묶으려면 입구와 다른 클래스여야 `@Transactional`이 걸립니다.
- 계산은 `production/policy/`에 둡니다. 만든 수량과 양품의 계산, 작업지시가 끝났는지의 판정, 교대가 끝났는지의 판정입니다. DB 없이 값만 받아 값을 돌려줍니다.

## 실적을 세는 조회

집계 쿼리는 사용자가 직접 하는 영역입니다. 2026-11-30에 누가 쓸지를 물었고 사용자가 "나"(Claude가 첫 판을 쓰고 설명한다. 튜닝은 사용자가 직접 한다)를 골랐습니다. 지금은 테스트 데이터가 수십 줄이라 어떤 조회든 빠르고, 좋은 조회인지는 과거 데이터를 넣은 뒤에야 잴 수 있기 때문입니다.

| 조회 | 구하는 것 | 나중에 느려질 만한 곳 |
| --- | --- | --- |
| 사이클을 교대별로 센다 | 작업지시 하나의, 그 작업일 안의 사이클 수를 교대마다 | 사이클 로그는 수백만 줄이다. 시각의 범위로 파티션을 좁히지만 작업지시로 찾는 인덱스가 없다. 시각에서 시와 분을 뽑아 교대와 견주는 조인도 인덱스를 타지 못한다 |
| 불량을 교대별로 더한다 | 작업지시 하나의 불량 수량의 합을 교대마다 | 작업지시의 인덱스가 있어 범위는 좁다 |

- 조회용 인덱스와 힌트는 넣지 않습니다. 실행계획과 전후 시간을 재서 기록한 뒤에만 넣는다는 규칙이 있습니다. 1단계의 5번 작업(과거 데이터 적재와 튜닝)에서 사용자가 이 조회를 재고 고칩니다.
- 사이클을 세는 조회에는 사이클이 찍힌 시각의 범위를 반드시 넣습니다. 범위는 그 작업지시의 작업일(06시 ~ 다음 날 06시)입니다.
- PR마다 조회가 무엇을 구하는지와 왜 그렇게 썼는지를 본문에 적습니다.

## 트랜잭션과 동시성

- 작업지시 하나가 한 묶음입니다. 입구에는 트랜잭션을 걸지 않고, `WorkOrderResultFacade`의 메서드에 `@Transactional`을 붙입니다.
- 다시 계산을 시작할 때 그 작업지시의 줄을 잠급니다(`SELECT ... FOR UPDATE`). 같은 작업지시를 두 곳에서 동시에 다시 계산하면 뒤의 것이 기다렸다가, 앞의 것이 고친 뒤의 상태에서 다시 계산합니다. 계획의 잠금과 달리 기다립니다. 뒤의 것이 물러나면 늦게 온 기록이 반영되지 않은 채로 남습니다.
- 재고를 줄이는 정정이 재고를 0 아래로 내리게 되면 업무 예외로 알리고 그 작업지시의 묶음을 되돌립니다. 시나리오의 "규칙에 없어서 물어야 하는 것"에 임시로 정한 것이고 4번 조각에서 다시 묻습니다.

## 정정 이동 종류의 스키마 초안 (PR 3)

ERD와 스키마는 사용자가 직접 하는 영역입니다. 초안을 보이고 확인받은 뒤에 넣습니다.

재고 이동의 종류에 `ADJUSTMENT`(정정)를 더합니다. 검사 제약 셋을 지우고 다시 겁니다.

```sql
-- V8__stock_movement_adjustment.sql

-- 종류: 정정을 더한다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_movement_type;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_movement_type
    CHECK (movement_type IN ('RECEIPT', 'CHARGE', 'PRODUCTION', 'CONSUMPTION', 'SHIPMENT', 'ADJUSTMENT'));

-- 부호: 정정은 늘릴 수도 줄일 수도 있다. 0 인 이동은 여전히 없다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_qty;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_qty CHECK (
    (movement_type IN ('RECEIPT', 'PRODUCTION') AND qty > 0)
    OR (movement_type IN ('CHARGE', 'CONSUMPTION', 'SHIPMENT') AND qty < 0)
    OR (movement_type = 'ADJUSTMENT' AND qty <> 0)
);

-- 원인: 정정은 어느 작업지시의 생산 입고를 고친 것인지를 적는다
ALTER TABLE stock_movement DROP CONSTRAINT ck_stock_movement_cause;
ALTER TABLE stock_movement ADD CONSTRAINT ck_stock_movement_cause CHECK (
    (movement_type = 'RECEIPT' AND purchase_order_id IS NOT NULL AND charge_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
    OR (movement_type = 'CHARGE' AND charge_id IS NOT NULL AND purchase_order_id IS NULL AND work_order_id IS NULL AND shipment_id IS NULL)
    OR (movement_type IN ('PRODUCTION', 'CONSUMPTION', 'ADJUSTMENT') AND work_order_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND shipment_id IS NULL)
    OR (movement_type = 'SHIPMENT' AND shipment_id IS NOT NULL AND purchase_order_id IS NULL AND charge_id IS NULL AND work_order_id IS NULL)
);
```

- 테이블과 칸은 늘지 않습니다. 이미 있는 칸에 넣을 수 있는 값이 하나 늘어납니다.
- 함께 고치는 문서: ERD의 이동 종류 목록에 한 줄, ERD 결정 문서에 한 문단, 용어집의 재고 이동 줄.
- 정정의 원인을 작업지시로만 받게 한 까닭: 지금 정정이 필요한 것은 마감 뒤에 온 생산 기록뿐입니다. 재고 실사 같은 다른 정정이 생기면 그때 넓힙니다.
- 머지된 스키마 파일은 고치지 않으므로 새 번호의 파일로 넣습니다. 제약을 지우고 다시 거는 사이에는 테이블에 줄이 없어(1단계에는 실제 데이터가 없습니다) 문제가 없습니다.

## 테스트를 쓰는 순서

계획 조각과 같습니다. 바깥에서 안으로, 층마다 테스트를 먼저 씁니다.

1. 입구의 통합 테스트 `ProductionResultFacadeTest`에 그 PR의 시나리오를 옮긴다. 실패하는 것을 확인하고 먼저 커밋한다
2. 안쪽으로 내려가며 클래스마다 그 층의 테스트를 먼저 쓴다. 매퍼는 통합, 서비스와 파사드는 단위, 계산은 단위
3. 입구의 통합 테스트가 통과하면 그 시나리오가 끝난다

- 입구의 통합 테스트는 계획의 것처럼 실제로 커밋하고 끝난 뒤에 지웁니다. 작업지시마다 따로 커밋하는 것을 보려면 롤백으로 감쌀 수 없습니다.
- 준비 데이터: 계획을 실제로 실행해 작업지시를 만든 뒤, 사이클 기록과 불량 기록을 fixture로 직접 넣습니다(`productionFixture.사이클(작업지시, 30개, 07:00부터)`, `qualityFixture.불량(작업지시, "SILVER_STREAK", 2개, 07:10)` 같은 모양). 교대 둘과 불량 유형도 fixture가 넣습니다.
- 시각: 멈춘 시계는 2026-11-23 월요일 09시입니다. 작업지시는 그다음 날부터라서, "지금"이 화요일 07:39나 수요일 06:00이어야 하는 시나리오는 입구의 메서드가 "지금"을 인자로 받게 해서 테스트가 시각을 넘깁니다. 인자 없이 부르면 주입받은 시계의 지금을 씁니다.
- PR 3에는 `WorkOrderResultFacadeConcurrencyTest`를 둡니다. 같은 작업지시를 여러 곳에서 동시에 다시 계산해도 재고와 이동 기록이 한 번만 바뀌는 것을 봅니다.

## 묻지 않고 정한 것

시나리오 문서에 적은 것 말고, 구현 계획을 세우면서 Claude가 정한 것입니다. 바꾸려면 말씀해 주세요.

- **끝난 작업지시는 누가 부를 때만 다시 계산합니다.** 늦게 온 기록을 받는 기한은 없지만(`RES-08`), 끝난 작업지시를 주기적으로 전부 다시 계산하지는 않습니다. 날이 갈수록 대상이 늘기 때문입니다. 2단계에서 수집기가 끝난 작업지시의 기록을 받으면 그 작업지시 하나를 다시 계산하게 합니다. 그 전까지는 테스트가 직접 부릅니다.
- **교대의 경계는 교대 테이블에서 읽습니다.** 조회가 사이클의 시각을 교대 테이블의 시작과 끝에 견줍니다. 하루의 경계(06시)는 계획 때 정한 대로 코드의 `WorkDay`가 기준입니다.
- **작업일 밖의 사이클은 세지 않습니다.** 그 작업지시의 번호가 적혀 있어도 찍힌 시각이 작업일(06시 ~ 다음 날 06시) 밖이면 세지 않습니다. 작업지시는 작업일이 끝나면 끝나기 때문입니다(`RES-05`).
- **불량이 속하는 교대를 조금 고칩니다.** 시나리오에는 "발견한 시각의 교대"라고 적었습니다. 그런데 그 작업지시가 그 교대에 찍은 것이 없으면(07:39에 끝난 작업의 불량을 18:05에 발견) 만든 것이 0개인 실적에 불량만 적히고 양품에서 빠지지 않습니다. 그래서 그 작업지시가 발견한 시각의 교대에 찍은 것이 없으면 마지막으로 찍은 교대의 실적에 넣습니다. 이 PR에서 시나리오의 그 문장을 함께 고칩니다.

## 하지 않는 것

- API로 열지 않습니다. 실적의 조회 API와 화면도 만들지 않습니다.
- 1분마다 다시 계산하는 배치와 교대의 끝에 맞춘 마감은 2단계에서 만듭니다.
- 설비의 메시지를 받아 사이클 기록과 불량 기록으로 적는 수집기는 2단계입니다. 중복을 거르는 것(같은 사이클이 두 번 오면 한 번만 적힌다)은 그 일이고, 이 조각은 이미 적힌 기록에서 세기만 합니다.
- 조립이 성형품을 쓰는 것과 출하는 4번 조각입니다.
- 모자란 수량을 위한 추가 작업지시는 만들지 않습니다(`RES-09`).
- 조회용 인덱스와 힌트를 넣지 않습니다.

## 문서에서 함께 고칠 것

- `docs/domain/scenarios/production-result.md`의 `RES-02`에서 불량이 속하는 교대의 문장 (이 PR)
- `docs/design/erd.dbml`, `docs/design/erd-decisions.md`, `docs/domain/glossary.md`에 정정 이동 종류 (PR 3)
- `docs/plan/progress.md`의 4번 줄 (PR마다)
- 스키마의 교대 테이블에 붙은 주석("주간 06:00~14:00, 오후 14:00~22:00")은 옛 가동 시간입니다. 머지된 스키마 파일이라 고치지 않습니다
