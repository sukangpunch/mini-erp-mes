---
description: MyBatis 매퍼 인터페이스와 XML, Oracle SQL을 쓰는 규칙
paths:
  - "src/main/kotlin/**/mapper/**/*.kt"
  - "src/main/resources/mapper/**/*.xml"
---

# 매퍼와 SQL

글자로 볼 수 있는 규칙은 `MapperSqlRuleUnitTest`가 XML을 읽어 검사한다. `${}`, `<selectKey>`, `SELECT *`, `(+)`, DB의 시계를 읽는 함수(`SYSDATE` 등), 번호를 받는 조회의 `flushCache`, 넣는 문장 안의 `NEXTVAL`. 그 밖의 것(조인의 모양, 줄 바꿈, 조회하는 칸과 생성자의 인자)은 보지 못한다. 규칙을 고치면 그 테스트도 함께 고친다.

## 매퍼

- 인터페이스는 `{업무}/mapper/{Name}Mapper.kt`, SQL은 `resources/mapper/{모듈}/{업무}/{Name}Mapper.xml`(공통의 업무는 `resources/mapper/{업무}/`)에 둔다. XML의 `namespace`는 인터페이스의 전체 이름이다.
- SQL은 전부 XML에 쓴다. `@Select` 같은 애노테이션에 SQL을 쓰지 않는다. 실행계획을 볼 SQL이 한곳에 모여 있어야 하기 때문이다.
- 메서드 이름은 `find`, `count`, `exists`, `insert`, `update`, `delete`, `merge`로 시작한다.

## 값 넣기

- 값은 반드시 `#{}`로 넣는다. `${}`는 SQL에 글자를 그대로 이어 붙이므로 쓰지 않는다.
- 정렬 칸처럼 `#{}`로 넣을 수 없는 자리는 Kotlin에서 허용 목록의 enum으로 바꾼 뒤 `<choose>`로 고른다.
- 부를 때마다 달라지는 값(번호, 날짜, 수량)을 SQL 글자에 직접 적지 않는다. 바인드 변수를 써야 Oracle이 같은 SQL의 실행계획을 다시 쓴다.
- 그 조회가 언제나 같은 값으로 찾는 상태와 종류(`'OPEN'`, `'AVAILABLE'`, `TRUE`)는 글자로 적는다(2026-11-29에 사용자가 정함). 값이 바뀌지 않아 SQL이 하나뿐이고, SQL만 읽어도 무엇을 찾는지 보인다. 부르는 쪽이 상태를 골라 넘기는 조회(`updateLineStatus`)는 바인드 변수다.

## SQL 쓰는 법

- 예약어는 대문자, 테이블과 칸은 소문자 snake_case.
- `SELECT *`를 쓰지 않는다. 칸을 적는다.
- 최상위 절(`SELECT`, `FROM`, `WHERE`, `GROUP BY`, `HAVING`, `ORDER BY`)마다 줄을 바꾼다.
- 조인은 `JOIN ... ON`으로 쓴다. Oracle의 `(+)` 표기를 쓰지 않는다.
- 테이블 별칭은 짧은 약어로 붙이고 한 파일 안에서 같게 쓴다.
- 페이지 나누기는 `OFFSET ... ROWS FETCH NEXT ... ROWS ONLY`로 쓰고, 정렬 기준에 유일한 칸을 넣는다.
- `<`가 들어가는 문장은 SQL 전체를 `<![CDATA[ ]]>`로 한 번 감싼다(2026-11-29에 사용자가 정함). 조건의 가운데를 감싸면 SQL이 지저분해진다. 여는 표시는 태그 바로 뒤에, 닫는 표시는 닫는 태그 바로 앞에 둔다(`findOpenLinesDueBy`). `>`만 있는 문장은 감싸지 않는다. XML에서 `>`는 그대로 써도 된다. `<foreach>`나 `<if>`가 있는 문장은 전체를 감쌀 수 없으므로(감싼 안의 태그는 글자로 읽힌다) `<`가 든 조건만 감싼다. `&lt;`는 쓰지 않는다.
- 뜻이 한눈에 보이지 않는 SQL에는 위에 한국어 주석으로 무엇을 구하는지 적는다.

## 번호와 넣기

- 줄 번호는 넣기 전에 SEQUENCE에서 먼저 받는다. `<selectKey>`를 쓰지 않고 번호를 받는 조회(`findNext{Name}Id`, `SELECT seq_x.NEXTVAL FROM dual`)를 따로 둔다. `<selectKey>`는 받은 번호를 넘긴 객체에 써넣는데, 칸이 `val`인 data class에는 쓸 수 없다. 받은 번호로 도메인 타입을 만든 뒤 넣는다. 여러 줄의 번호는 `CONNECT BY LEVEL`로 한 번에 받는다(`findNextSalesOrderLineIds`).
- 번호를 받는 조회에는 `flushCache="true"`를 붙인다. MyBatis는 한 트랜잭션 안에서 같은 조회를 같은 인자로 다시 부르면 DB에 가지 않고 앞의 결과를 돌려준다(로컬 캐시). 붙이지 않으면 번호를 두 번 받을 때 같은 번호가 나온다. 사이에 넣기나 고치기가 끼면 캐시가 비워져 드러나지 않으므로 테스트로 확인한다(`SalesOrderMapperTest`의 "부를 때마다 더 큰 번호를 받는다").
- 있으면 고치고 없으면 넣는 경우에는 `MERGE`를 쓴다. 조회한 뒤 넣는 두 단계로 쓰지 않는다.
- 여러 줄을 넣을 때 줄마다 왕복하지 않는다. 수주의 줄처럼 수가 적으면 `INSERT ... SELECT`에 `<foreach>`와 `UNION ALL`로 문장 하나로 넣는다(`SalesOrderMapper.insertSalesOrderLines`). 번호는 미리 받아 둔 것을 쓴다. 문장 안에서 `NEXTVAL`을 부르지 않는다. `INSERT ALL`이나 `UNION ALL` 안에서는 시퀀스가 기대와 다르게 오르거나 쓸 수 없다. 사이클 로그처럼 많은 줄을 넣는 방법(배치 실행기 등)은 재서 고른다.

## 큰 테이블

- `cycle_log`를 읽는 SQL의 `WHERE`에는 `occurred_at` 범위를 반드시 넣는다. 없으면 모든 파티션을 읽는다. 기본 키(설비, 순번)로 한 줄을 찾을 때만 뺀다. 기본 키의 인덱스는 파티션 기준(`occurred_at`)을 갖지 않아 테이블 전체에 하나(전역)이므로 파티션을 훑지 않는다(수집기의 `findCycleLog`).
- 사이클 로그를 통째로 애플리케이션으로 가져와 Kotlin에서 세지 않는다. 집계는 DB에서 한다.
- 힌트(`/*+ ... */`)와 조회용 인덱스는 실행계획과 전후 시간을 잰 기록이 `docs/records/tuning/`에 있을 때만 넣는다. 넣은 곳에는 그 기록의 파일 이름을 주석으로 적는다(2026-11-23에 사용자가 정함).

## 결과 받기

- DB의 `order_no`는 data class의 생성자 인자 `orderNo`로 받는다(`map-underscore-to-camel-case`와 `arg-name-based-constructor-auto-mapping`). 이름이 맞으면 `resultMap`을 따로 만들지 않는다. `SELECT`의 칸 순서는 생성자와 달라도 된다. 인자에 맞는 칸이 빠지면 실패한다. 반대로 생성자에 없는 칸을 더 조회하면 오류 없이 그 값이 버려지므로, 조회하는 칸과 인자가 같은지는 직접 맞춰 본다.
- 매퍼 메서드의 인자가 둘 이상이면 인자 이름이 그대로 `#{이름}`이 된다(`javaParameters`). `@Param`을 붙이지 않는다.
- 줄이 없을 수 있는 단건 조회는 돌려주는 타입에 `?`를 붙인다.
- 머리와 줄은 따로 조회한다(`findHeadByOrderNo`, `findLinesByOrderNo`). 조인 한 번으로 가져와 `resultMap`의 `<collection>`으로 묶으면 MyBatis가 목록을 나중에 채워 넣어야 해서 `val`만 있는 data class로 받을 수 없다. 줄 수가 많아 두 번의 조회가 문제가 되면 재서 다시 정한다.
