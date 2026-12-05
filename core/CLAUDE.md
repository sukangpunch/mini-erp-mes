# core

코어 서비스. 이 파일과 `core/.claude/`는 core에서 코드를 쓸 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 계층 사이의 계약, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다.

## 스택

- Kotlin 2.3.21(JVM 21), Spring Boot 4.1.3, Gradle 9.9.2(래퍼). 코루틴은 2단계의 SSE와 계측값 요약에만 쓴다(2026-11-25에 사용자가 정함). 테스트에서 kotest-property의 `checkAll`(suspend 함수)을 `runBlocking`으로 감싸는 것은 예외다
- MyBatis 스타터 4.1.0. JPA, Spring Data, JdbcTemplate을 쓰지 않는다
- Oracle AI Database 26ai Free (`gvenzl/oracle-free:23.26.4`), Flyway
- 테스트: JUnit, AssertJ, MockK 1.14.12(단위 테스트의 목, 2026-11-26에 사용자가 정함), ArchUnit 1.5.1(계층과 패키지의 규칙 검사), Testcontainers(Oracle), kotest-property 6.2.7(속성 기반 테스트, 2026-11-30에 사용자가 정함)

버전을 올릴 때는 `README.md`의 버전 표와 `build.gradle`을 함께 고친다. Kotlin 플러그인의 버전은 Spring Boot가 관리하는 `kotlin-stdlib`의 버전과 맞춘다(`./gradlew dependencyManagement`로 확인). MyBatis 스타터는 Spring Boot의 버전 관리 밖이므로 Spring Boot를 올리기 전에 맞는 스타터가 나왔는지 확인한다.

## 명령

`core/`에서 실행한다. Docker가 떠 있어야 한다.

```bash
./gradlew build                       # 컴파일과 전체 테스트
./gradlew test --tests '*SalesOrder*' # 일부 테스트
./gradlew bootRun                     # 로컬 실행. 먼저 infra의 Oracle을 띄우고 환경 변수를 넣는다 (README.md)
```

작업을 마쳤다고 말하기 전에 `./gradlew build`를 통과시킨다. 같은 명령을 core가 바뀐 PR마다 GitHub Actions가 돌린다(`.github/workflows/ci-core.yml`). 로컬에서 통과한 것을 대신하지 않는다. 테이블이나 계약을 건드렸으면 저장소 루트에서 정합성 검사도 돌린다.

## 규칙의 위치

`core/.claude/rules/`의 파일은 해당 경로의 파일을 다룰 때 읽힌다.

| 파일 | 내용 | 대상 경로 |
| --- | --- | --- |
| `project-structure.md` | 패키지를 어떻게 나누고 무엇을 어디에 두는가 | `src/main/kotlin/**` |
| `code-convention.md` | 계층, 예외, DTO, 이름, 서식, 주석, Kotlin | `src/main/kotlin/**` |
| `mapper-sql.md` | 매퍼 인터페이스와 XML, SQL 쓰는 법 | 매퍼 Kotlin 파일, `src/main/resources/mapper/**` |
| `migration.md` | Flyway 스키마 파일, 기준정보와 근무 달력 파일 | `src/main/resources/db/migration/**`, `src/main/resources/db/seed/**` |
| `test-convention.md` | 테스트 | `src/test/kotlin/**` |

`core/.claude/skills/add-migration`은 스키마 파일을 추가하는 절차다.

## 작업 분담에서 core에 해당하는 것

- 집계 쿼리와 튜닝, 수집기의 멱등성 설계, MCP 도구의 권한과 승인 설계는 사용자가 직접 한다. 이 영역의 SQL과 설계를 먼저 써 주지 않는다. 사용자가 쓴 것을 검토하고 빠진 경우를 짚는다.
- 조회용 인덱스와 힌트는 실행계획과 전후 시간을 잰 기록(`docs/records/tuning/`)이 있을 때만 추가한다(2026-11-23에 사용자가 정함).
- 두 번째 이후의 CRUD와 매퍼, DTO, 테스트 뼈대는 위임받아 쓴다.

## 아직 정하지 않은 것

지금은 없다. 생기면 여기에 적고, 정하기 전에는 추측으로 정하지 말고 사용자에게 묻는다. 정하면 해당 규칙 파일에 적고 여기서 지운다.
