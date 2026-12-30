---
description: core의 패키지 구조. 새 파일을 만들거나 위치를 정할 때 참조
paths:
  - "src/main/kotlin/**/*.kt"
---

# 패키지 구조

패키지는 계층이 아니라 업무 단위로 나눈다. 기준 패키지는 `com.minierp.core`다(2026-11-24에 사용자가 정함).

```
com.minierp.core/
├── global/          # 공통: 설정, 예외, 공통 응답, 유틸
├── master/          # 공통: 기준정보. 품목, BOM, 라인, 설비, 금형, 교대, 달력, 고객, 공급사, 불량 유형
├── gameclock/       # 공통: 게임 시계, 시계가 바뀐 기록, 경계의 일을 돈 기록, 모두가 듣는 소식
├── erp/             # 무엇을 언제 얼마나
│   ├── salesorder/  # 수주 (머리와 줄)
│   ├── planning/    # 생산오더, 계획 잠금, 늦는 날수
│   ├── stock/       # 현재고, 이동 이력, 예약
│   ├── material/    # 자재 LOT
│   └── shipment/    # 출하
├── mes/             # 어느 설비가 무엇을
│   ├── scheduling/  # 일정 계획: 금형과 설비 고르기, 지시 수량, 작업지시 만들기
│   ├── workorder/   # 작업지시의 조회와 상태 변경
│   ├── production/  # 사이클 로그, 설비 상태, 생산실적 재집계
│   ├── quality/     # 불량 기록
│   ├── material/    # 자재 투입
│   ├── collector/   # MQTT 수집
│   ├── dispatch/    # 설비에 작업지시 목록과 시계를 내려보냄
│   └── sse/         # 화면에 흘려보냄
├── flow/            # 흐름 조정: ERP와 MES를 번갈아 부른다. 05:00 계획, 경계의 일
├── mcp/             # 에이전트의 창구: MCP 도구. {업무}/tool/{Name}Tools, 공통 장치는 support/, 호출 기록은 calllog/
├── change/          # 에이전트의 변경안과 사람의 승인, 거절. 기다리는 동안 시계를 붙잡는다
├── document/        # 문서 검색: 원문을 읽어 조각내고 임베딩해 넣기, 가까운 조각 찾기
└── auth/            # 로그인: 사용자, JWT 발급, 어느 주소를 막을지의 보안 설정
```

업무는 모듈(`erp`, `mes`) 아래에 두고, 공통(`global`, `master`, `gameclock`)과 `flow`는 바로 아래에 둔다(2026-12-07에 사용자가 정함). 모듈 사이의 방향은 루트 `CLAUDE.md`의 설계 규칙에 있고 `ModuleDependencyUnitTest`가 검사한다.

패키지는 그 업무의 코드를 처음 쓸 때 만든다. 빈 패키지를 미리 만들지 않는다. `mcp/`는 erp와 mes에 섞지 않고 따로 모은다. erp와 mes의 공개 창구만 쓰고 아무도 mcp를 모른다(2026-12-11에 사용자가 정함). 변경 도구는 change의 공개 창구도 쓴다(2026-12-23에 사용자가 정함). `auth/`는 아무도 모른다. 로그인이 필요한 주소는 auth의 보안 설정이 요청이 컨트롤러와 MCP 도구에 닿기 전에 검사하고, 누가 불렀는지는 Spring Security가 넘겨주는 JWT에서 꺼낸다(2026-12-17에 사용자가 정함). `change/`(변경안과 승인)는 erp와 mes의 공개 창구와 공통만 쓰고, mcp 말고는 아무도 change를 모른다(2026-12-23에 사용자가 정함). `document/`(문서 검색)는 공통만 쓰고, mcp 말고는 아무도 document를 모른다(2026-12-28에 사용자가 정함). 자재 LOT는 발주와 입고(#213)가 만들 것이라 `erp/material`에, 투입은 설비의 사건이라 `mes/material`에 둔다. 수집기는 mes → erp의 공개 창구로 처음 보는 LOT를 만든다(#212).

이름은 `ontology/ontology.yaml`의 객체 이름과 `docs/domain/glossary.md`의 영어 이름을 따른다. 새 패키지나 클래스 이름이 용어집에 없으면 용어집부터 고친다.

## 업무 패키지의 안

```
{업무}/
├── controller/    # {Name}Controller
├── service/       # {Name}Service. 조회와 변경을 나눌 때 {Name}QueryService, {Name}CommandService
├── mapper/        # {Name}Mapper (MyBatis 인터페이스)
├── domain/        # 테이블과 같은 칸을 가진 타입(@MirrorsTable), 상태 enum, 업무 규칙을 가진 값
├── exception/     # 그 업무의 오류 코드 enum
└── dto/
    ├── request/
    ├── response/
    └── internal/  # 계층 사이에서만 오가는 타입, 집계 조회의 결과
```

필요할 때만 더하는 하위 패키지:

- `facade/`: 여러 업무의 Service를 한 흐름으로 엮을 때 (2026-11-24에 사용자가 정함)
- `batch/`, `scheduler/`: 배치와 주기 실행 (2026-11-24에 사용자가 정함)
- `listener/`: 대기열이나 이벤트를 받는 쪽 (2026-11-24에 사용자가 정함)
- `policy/`: 업무 규칙이나 계산을 따로 떼어 낼 때 (2026-11-24에 사용자가 정함)
- `support/`: Service나 Facade가 커져 기능별로 떼어 낸 도우미 (2026-12-30에 사용자가 정함. 2026-11-24의 "`policy/`, `support/`: 업무 규칙이나 계산을 따로 떼어 낼 때"에서 나눔)
- `infrastructure/`: core 밖의 서버(임베딩 서버, MQTT 브로커, RabbitMQ)와 통신하거나, 외부 라이브러리가 부르는 자리(JWT 서명, 보안 필터의 처리기, JDBC 타입, 상태 확인)를 맡는 것 (2026-12-30에 사용자가 정함)

둘을 가르는 질문은 "이 클래스를 고칠 일이 바깥(서버, 라이브러리)이 바뀔 때 생기는가"다. AOP로 감싸는 호출 기록(`McpCallAuditAspect`)이나 Spring Security에서 사용자 번호를 꺼내는 한 줄(`Caller`)처럼 라이브러리를 쓰더라도 하는 일이 업무 규칙이면 `support/`에 둔다. 메모리 안에서만 나눠 주는 방송국(`StreamBroadcaster`)도 바깥에 닿지 않아 `support/`다. 바깥과의 약속(인터페이스, `EmbeddingClient`)은 그 구현과 같은 `infrastructure/`에 둔다. `infrastructure/`는 계층의 클래스(컨트롤러, 파사드, 서비스, 매퍼)를 쓰지 않고, `LayerDependencyUnitTest`가 본다(2026-12-30에 사용자가 정함).
- `event/`: 다른 업무에 알리는 스프링 이벤트. 이름은 `Event`로 끝낸다. 알리는 쪽이 듣는 쪽을 모르게 해 업무 사이의 고리를 만들지 않는다(`gameclock`의 시계가 바뀜과 계획이 끝남을 `dispatch`가 듣는다)

`policy/`에는 계산만 둔다. 계산이 주고받는 타입을 계산 옆에 두지 않는다(2026-11-29에 사용자가 짚음).

| 무엇 | 두는 곳 | 예 |
| --- | --- | --- |
| 계산 (값을 받아 값을 돌려주는 것) | `policy/` | `OrderQtyCalculator`, `WorkDaySplitter` |
| 계산이나 계층 사이에서 오가는 값의 묶음 | `dto/internal/`. 이름은 `Dto`로 끝낸다 | `MoldEquipmentCandidateDto`, `WorkOrderSlotDto` |
| 업무 규칙을 가진 값 | 그 규칙이 속한 업무의 `domain/` | 작업일과 근무일은 기준정보라 `master/domain/`의 `WorkDay`, `WorkingDays` |

(위 표는 2026-11-29에 사용자가 짚음)

`LayerDependencyUnitTest`가 본다. `policy`에 `data class`가 있으면 실패하고, `dto`의 타입이 자리에 맞는 말(`Dto`, `Request`, `Response`)로 끝나지 않거나 `Dto`로 끝나는 타입이 `dto/internal` 밖에 있어도 실패한다. 규칙을 가진 값이 `domain`에 있는지는 보지 못한다.

## 매퍼 XML의 위치

Kotlin 패키지와 같은 모양의 폴더에 둔다. 모듈 아래의 업무는 모듈 이름의 폴더 아래에, 공통의 업무는 바로 아래에 둔다.

```
src/main/resources/mapper/{모듈}/{업무}/{Name}Mapper.xml   # erp, mes 의 업무
src/main/resources/mapper/{업무}/{Name}Mapper.xml          # master, gameclock
```
