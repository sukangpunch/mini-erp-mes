# core

코어 서비스. Spring Boot + MyBatis.

- 마스터, 수주, 생산오더, 작업지시, 생산실적, 재고, 출하 API
- MQTT 수집기 (설비 사이클 로그 적재)
- 배치: 수주 생성, 계획, 출하·입고, 일마감
- MCP 서버 (조회 도구, 변경 도구, 호출 감사 로그)
- 화면으로 보내는 SSE
- DB 스키마: `src/main/resources/db/migration/`의 Flyway SQL. core가 뜰 때 적용된다
- 기준정보와 근무 달력: `src/main/resources/db/seed/R__master_data.sql`. 스키마 다음에 넣고, 테스트의 DB에는 넣지 않는다
- 일괄 적재(SQL*Loader 제어 파일)와 튜닝 실험 SQL: `db/`

DB에 닿는 것은 core뿐입니다. agent, simulator, web은 DB에 직접 접속하지 않습니다.

지금은 스키마(테이블 28개)와 수주 API가 있습니다. 띄운 뒤 http://localhost:8080/swagger-ui.html 에서 API를 눌러 볼 수 있습니다. core가 가진 API의 목록은 `api-paths.txt`에 있고, 테스트가 실제와 같은지 확인합니다.

## 버전

| 무엇 | 버전 | 정한 이유 |
| --- | --- | --- |
| Kotlin | 2.3.21 | Spring Boot 4.1.3이 관리하는 `kotlin-stdlib`와 같은 버전. JVM은 21(LTS) |
| Spring Boot | 4.1.3 | MyBatis 스타터가 4.1까지 맞춰 나와 있음. 4.2는 스타터가 나오면 올림 |
| MyBatis 스타터 | 4.1.0 | Spring Boot 4.1에 맞춘 판 (MyBatis 3.5.19) |
| springdoc | 3.2.0 | Spring Boot 4.1.2에 맞춰 나온 판(Maven Central의 POM에서 확인). 3.2.1은 4.2에 맞춘 것이라 쓰지 않음 |
| ArchUnit | 1.5.1 | 계층과 패키지의 규칙을 테스트로 검사. JUnit의 엔진을 따로 붙이지 않고 일반 테스트 안에서 부름. Kotlin 2.3.21과 JDK 21에서 규칙을 일부러 어겨 실패하는 것을 확인함(2026-11-26) |
| MockK | 1.14.12 | 단위 테스트의 목. Kotlin 2.2에 맞춰 나온 판이고, Kotlin 2.3.21과 JDK 21에서 인터페이스와 클래스를 목으로 바꾸는 것을 돌려서 확인함(2026-11-26) |
| kotest-property | 6.2.7 | 속성 기반 테스트. Kotest의 테스트 틀은 쓰지 않고 JUnit 테스트 안에서 `checkAll`만 부름. JUnit의 엔진으로 등록되지 않는 것을 jar에서 확인함. Spring Boot의 버전 관리 밖이라 직접 고정. 끌고 오는 kotlinx-coroutines 1.10.2는 Spring Boot가 관리하는 판과 같음(2026-11-30) |
| HiveMQ MQTT Client | 1.4.2 | 게임 시계와 작업지시 목록을 retained로 거는 MQTT 클라이언트(2026-12-03에 사용자가 정함, `docs/plan/simulator-design.md`의 8번). 2026-11-03에 나온 판. Spring Boot의 버전 관리 밖이라 직접 고정. 끌고 오는 Netty 4.1은 Spring Boot가 4.2로 올리며, 실제 RabbitMQ에 붙어 거는 테스트로 확인함(2026-12-04) |
| Spring AI (MCP 서버) | 2.0.3 | 에이전트가 부르는 MCP 서버를 `spring-ai-starter-mcp-server-webmvc`로 엶. 2.0.3은 Spring Boot 4.1.3에 맞춰 나온 판이고 2.1.0은 4.2.0에 맞춘 것이라 쓰지 않음(Maven Central의 POM에서 확인). 끌고 오는 MCP Java SDK는 2.1.0. Spring Boot의 버전 관리 밖이라 직접 고정. 실제 포트로 MCP 클라이언트가 붙어 도구를 부르는 테스트로 확인함(2026-12-11) |
| AspectJ | 1.9.27 | MCP 도구(`@McpTool`)를 감싸 호출마다 감사 로그를 남김(#189). `spring-boot-starter-aspectj`로 붙이고 버전은 Spring Boot가 정함. 옛 이름 `spring-boot-starter-aop`는 4.1.3에 없음(Maven Central의 POM에서 확인). 실제 포트로 도구를 불러 기록이 남는 테스트로 확인함(2026-12-21) |
| kotlinx-coroutines | 1.10.2 | 공장 화면에 SSE로 흘려보내는 것을 `Flow`로 씀(2026-11-25에 사용자가 정함). Spring MVC가 `Flow`를 SSE로 내보내려면 `kotlinx-coroutines-reactor`가 있어야 함. 버전은 Spring Boot가 정함. 실제 포트로 붙어 받는 테스트로 확인함(2026-12-06) |
| Spring AMQP | 4.1.3 | 수집기가 설비의 사건을 대기열에서 꺼내 받음. `spring-boot-starter-amqp`로 붙이고 버전은 Spring Boot가 정함. 실제 RabbitMQ에 MQTT로 보내 DB에 쌓이는 테스트로 확인함(2026-12-06) |
| Gradle | 9.9.2 | 래퍼로 고정. 따로 설치하지 않음 |
| Oracle | `gvenzl/oracle-free:23.26.4` | `infra/docker-compose.yml`과 테스트가 같은 이미지를 씀 |
| RabbitMQ | `rabbitmq:4.4.1-management` | `infra/docker-compose.yml`과 시계와 작업지시 목록을 거는 테스트, 수집기의 테스트가 같은 이미지와 같은 설정 파일(`infra/rabbitmq/`)을 씀 |

Flyway, Oracle 드라이버, Testcontainers의 버전은 Spring Boot가 정합니다. 2026-11-24에 Spring Initializr와 Maven Central에서 확인했습니다.

## 빌드와 테스트

Docker가 떠 있어야 합니다. 테스트는 Testcontainers로 Oracle을 따로 띄워서 쓰고 끝나면 지웁니다. 시계와 작업지시 목록을 거는 테스트는 RabbitMQ도 따로 띄웁니다. 로컬 DB와 브로커의 데이터를 건드리지 않습니다.

```bash
./gradlew build
```

## 실행

가장 쉬운 길은 `infra/`의 Compose로 Oracle, RabbitMQ와 함께 띄우는 것입니다. 이 폴더의 `Dockerfile`이 jar를 만들어 JRE 21 이미지에서 실행합니다. 테스트는 이미지를 만들 때 돌리지 않습니다.

```bash
(cd ../infra && docker compose up -d --build --wait)
```

코드를 고치며 바로 돌려 보려면 `bootRun`으로 띄웁니다. 이때는 Compose의 core를 멈춥니다(`docker compose stop core`). 두 core가 같은 계정과 이름(`core`)으로 브로커에 붙으면 브로커가 먼저 붙은 쪽을 끊습니다. `infra/`의 Oracle과 RabbitMQ가 떠 있어야 합니다. 브로커가 늦게 떠도 core는 뜨고, 붙을 때까지 1초부터 30초 간격으로 다시 붙습니다. 비밀값은 `local` 설정(`src/main/resources/application-local.yml`, 커밋하지 않음)에서 읽습니다. 만드는 법은 `infra/README.md`에 있습니다. 서버는 같은 칸을 환경 변수의 이름으로만 적은 `application-prod.yml`을 씁니다.

```bash
(cd ../infra && docker compose up -d --wait oracle rabbitmq)
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
curl http://localhost:8080/actuator/health
```

어디에 붙는지는 환경 변수로 바꿀 수 있습니다.

| 환경 변수 | 기본값 | 내용 |
| --- | --- | --- |
| `ORACLE_HOST` | `localhost` | |
| `ORACLE_PORT` | `1521` | |
| `ORACLE_SERVICE` | `FREEPDB1` | |
| `APP_USER` | `mes` | 애플리케이션 계정 |
| `RABBITMQ_HOST` | `localhost` | |
| `RABBITMQ_MQTT_PORT` | `1883` | |
| `RABBITMQ_AMQP_PORT` | `5672` | 수집기가 대기열에서 꺼내 받는 포트 |
| `SPRING_PROFILES_ACTIVE` | 없음 | `local`(내 컴퓨터) 또는 `prod`(서버). 없으면 비밀값이 없어 뜨지 않는다 |
