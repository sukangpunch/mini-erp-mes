---
description: core의 Kotlin 코드를 쓰거나 고칠 때의 규칙 (계층, 예외, DTO, 이름, 서식, 주석)
paths:
  - "src/main/kotlin/**/*.kt"
---

# 코드 규칙

## 계층

Controller → Facade → Service → Mapper 순서로만 의존한다. 거꾸로 참조하지 않는다.

- **Controller**: 요청을 받아 넘기고 응답을 돌려준다. 업무 로직을 넣지 않는다. 경로는 `ontology/contracts.md`의 API 목록을 따른다. 목록에 없는 API를 만들 때는 루트의 `contract-change` 절차를 먼저 따른다.
- **Service**: 업무 하나의 로직을 맡는다. 다른 업무의 Service를 직접 부르지 않는다. 다른 업무의 Mapper도 주입하지 않는다.
- **Facade**: 여러 업무의 Service를 엮는다. Service 하나만 부르면 되는 경우에는 만들지 않는다.
- **Mapper**: SQL만 맡는다. 규칙은 `mapper-sql.md`.

## 트랜잭션

- 조회 메서드에는 `@Transactional(readOnly = true)`, 변경 메서드에는 `@Transactional`을 붙인다.
- 경계를 정하는 질문은 하나다. "A는 커밋됐는데 B가 실패한 상태가 남아도 괜찮은가?" 괜찮지 않으면 같은 트랜잭션이다.
- 루트의 설계 규칙이 같은 트랜잭션이라고 정한 것은 반드시 지킨다. 재고 이동과 현재고 수정, 완제품 입고와 그 수주 줄의 예약이 그렇다.
- 여러 Service에 걸친 쓰기를 한 트랜잭션으로 묶을 때는 Facade에서 `TransactionTemplate`으로 쓰기 구간만 감싼다.

## 예외

- 업무 오류는 `global`의 공통 예외 하나와 오류 코드 enum으로 던진다. 오류 코드는 HTTP 상태, 코드 문자열, 한국어 메시지를 가진다.
- 오류 코드는 업무별로 묶어 두고, 같은 뜻의 코드를 새로 만들지 않는다.
- DB 제약 위반을 일부러 기대하는 곳(수집기의 중복 거르기)이 아니면 예외를 삼키지 않는다.

## DTO와 도메인 타입

- 요청, 응답, 내부 전달용 타입과 조회 결과는 `data class`로 쓰고 칸은 `val`로 둔다. 파일 하나에 타입 하나.
- 조회 결과는 MyBatis가 생성자를 불러 만든다. 칸 이름(밑줄을 낙타 표기로 바꾼 것)과 생성자 인자의 이름이 같아야 한다. 빈 생성자를 만들어 넣는 `no-arg` 플러그인과 `var`는 쓰지 않는다. 동작은 `DataClassMappingIntegrationTest`가 확인한다.
- 조회 결과로 받는 data class에는 인자의 기본값과 보조 생성자를 두지 않는다. 기본값이 있으면 Kotlin이 생성자를 하나 더 만들어 MyBatis가 어느 것을 부를지 정하지 못하고 실패한다.
- DB에서 비어 있을 수 있는 칸은 `?`가 붙은 타입으로 받는다. `NOT NULL`인 칸을 `?`로 받지 않는다.
- 요청에만 검증 애노테이션을 붙인다.
- 응답은 `companion object`의 팩토리(`of`, `from`)로 만든다.
- 내부 전달용 타입의 이름은 `Dto`로 끝낸다.
- 수량, 순번, 식별자는 `Long`, 비율과 무게처럼 소수가 있는 값은 `BigDecimal`로 받는다. `Double`로 돈이나 수량을 계산하지 않는다.
- 날짜만 있는 칸(`DATE`)은 `LocalDate`, 시각(`TIMESTAMP(3)`)은 `LocalDateTime`, 참과 거짓(`BOOLEAN`)은 `Boolean`으로 받는다.
- 결과가 없을 수 있는 집계(`SUM`, `AVG`, `MAX`)는 `?`가 붙은 타입으로 받는다.
- DB의 상태와 종류 값은 같은 이름의 enum으로 받는다. 값은 스키마의 검사 제약과 같은 영어 대문자다.

## 이름

- 클래스는 PascalCase, 메서드와 변수는 camelCase. 메서드는 동사로 시작한다.
- 조회용 Map 변수는 `{키}To{값}`으로 짓는다 (`equipmentIdToStatus`).
- 사이클 수와 생산 수량을 같은 이름으로 부르지 않는다. `cycleCount`와 `producedQty`, `goodQty`, `defectQty`를 구분한다.

## 서식

- 함수와 생성자의 파라미터가 2개 이상이면 파라미터마다 줄을 바꾸고 끝에 쉼표를 붙이며 닫는 괄호를 단독 줄에 둔다.
- 들여쓰기는 공백 4칸이다.
- 의존성은 생성자로 주입한다. `lateinit var`와 `@Autowired` 필드는 테스트에서만 쓴다. 생성자의 인자는 Facade, Service, Mapper, 그 밖의 컴포넌트, 프레임워크 객체 순서로 묶고 종류가 바뀌는 곳에만 빈 줄을 둔다.
- 메서드 본문에서 단계가 바뀌면 빈 줄로 나눈다.
- private 메서드는 그것을 쓰는 메서드 바로 아래에 호출 순서대로 둔다.
- 매직넘버와 매직스트링은 `companion object`의 `private const val`로 올린다.

## Kotlin

- `!!`를 쓰지 않는다. 없을 수 있는 값은 `?:`로 업무 예외를 던지거나 기본값을 준다.
- `@Service`, `@Configuration`, `@Transactional`이 붙은 클래스는 `kotlin-spring` 플러그인이 `open`으로 만든다. 직접 `open`을 붙이지 않는다.
- 상태와 종류는 `enum class`로 쓰고, 상태에 따라 갈리는 로직은 `when`으로 쓴다. `else`를 두지 않아 값이 늘면 컴파일이 깨지게 한다.
- 코루틴은 쓰지 않는다. 요청 처리는 Spring MVC와 블로킹 JDBC다.

## 주석

- 주석은 한국어로 쓰고, 코드만 봐서는 알 수 없는 이유를 적는다. 코드가 하는 일을 되풀이하지 않는다.
- 업무 규칙에서 나온 코드에는 그 규칙을 한 줄로 적는다. 예: `// 지시 수량 = 필요 수량 ÷ 금형의 예상 수율`
