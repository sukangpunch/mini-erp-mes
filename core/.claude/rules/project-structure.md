---
description: core의 패키지 구조. 새 파일을 만들거나 위치를 정할 때 참조
paths:
  - "src/main/kotlin/**/*.kt"
---

# 패키지 구조

패키지는 계층이 아니라 업무 단위로 나눈다. 기준 패키지는 `com.minierp.core`다.

```
com.minierp.core/
├── global/        # 설정, 예외, 공통 응답, 유틸
├── master/        # 기준정보: 품목, BOM, 라인, 설비, 금형, 교대, 달력, 고객, 공급사, 불량 유형
├── salesorder/    # 수주 (머리와 줄)
├── planning/      # 계획 배치: 예약, 생산오더, 작업지시 생성
├── workorder/     # 작업지시의 조회와 상태 변경
├── production/    # 사이클 로그, 설비 상태, 계측값 요약, 생산실적 재집계
├── quality/       # 불량 기록
├── material/      # 발주, 자재 LOT, 자재 투입
├── stock/         # 현재고, 이동 이력, 예약
└── shipment/      # 출하
```

이 목록은 시작점이다. 패키지는 그 업무의 코드를 처음 쓸 때 만든다. 빈 패키지를 미리 만들지 않는다. 이후 단계에서 `collector/`(MQTT 수집), `sse/`, `mcp/`, `change/`(변경안과 승인), `auth/`가 더해진다.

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

- `facade/`: 여러 업무의 Service를 한 흐름으로 엮을 때
- `batch/`, `scheduler/`: 배치와 주기 실행
- `listener/`: 대기열이나 이벤트를 받는 쪽
- `policy/`, `support/`: 업무 규칙이나 계산을 따로 떼어 낼 때

## 매퍼 XML의 위치

Kotlin 패키지와 같은 업무 이름의 폴더에 둔다.

```
src/main/resources/mapper/{업무}/{Name}Mapper.xml
```
