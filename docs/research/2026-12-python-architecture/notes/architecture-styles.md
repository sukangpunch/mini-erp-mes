# 파이썬의 애플리케이션 아키텍처 스타일과 Spring/Kotlin 대응 (2026-12 기준)

조사 범위: 파이썬 프로젝트가 쓰는 아키텍처 스타일, 각각이 과한 때, 그리고 Spring의 Controller → Facade → Service → Mapper와 업무 단위 패키지에 익숙한 개발자가 (A) 이산 사건 공장 시뮬레이터, (B) FastAPI + LangGraph 운영 에이전트의 초기 구조를 함께 설계할 때 쓸 사실과 트레이드오프. 최종 구조는 정하지 않는다.

출처 표시: **[공식]** 공식 문서, **[저자]** 책이나 널리 알려진 저자, **[커뮤니티]** 커뮤니티 글·블로그·토론. 아래 "추론"의 코드 모양은 출처를 설명하려고 Claude가 쓴 예시이며 출처의 원문이 아니다.

## 1. 계층형(layered) vs 기능별 패키지(package-by-feature, vertical slice)

### Takeaway
파이썬 웹 쪽 커뮤니티 가이드는 "기능(도메인)별 패키지 안에 router/schemas/service 등을 둔다"는 혼합형을 많이 권하고, cosmicpython 책은 작은 예제 하나를 계층(도메인/서비스 계층/어댑터/엔트리포인트)으로 나눈다. 두 방식의 채택률을 수치로 비교한 신뢰할 만한 자료는 찾지 못했다.

### Cited Findings
- **[커뮤니티]** zhanymkanov의 "FastAPI Best Practices" 저장소는 첫 원칙으로 특정 배치보다 일관성과 예측 가능성을 내세우고, 모놀리스를 `src/` 아래 도메인(기능)별 패키지로 나누어 각 패키지가 자기 router, schemas, models, service 등을 갖는 구조를 보인다. 다만 이번 조사에서는 README 원문이 아니라 2차 요약(미러·블로그)으로 확인했다 — [github.com/zhanymkanov/fastapi-best-practices](https://github.com/zhanymkanov/fastapi-best-practices) (2차 확인: [Medium 요약](https://medium.com/@amirm.lavasani/how-to-structure-your-fastapi-projects-0219a6600a8f), [DEV 요약](https://dev.to/glad_labs/beyond-the-basics-unlocking-fastapis-hidden-potential-with-zhanymkanovfastapi-best-practices-i8c))
- **[저자]** cosmicpython은 책 전체를 계층 패턴으로 엮는다: 저장소(Repository, 2장), 서비스 계층(Service Layer, 4장. 시스템의 진입점과 주요 유스케이스를 담아 Flask API나 CLI 같은 얇은 진입점을 쉽게 만들게 함), 작업 단위(Unit of Work), 도메인 이벤트와 메시지 버스(8~11장), CQRS(12장), 의존성 주입과 부트스트랩(13장). 목표는 "build an architecture for which specific technology choices become minor implementation details" — [cosmicpython 서문](https://www.cosmicpython.com/book/preface.html)
- **[저자]** 같은 책의 에필로그는 엉킨 코드를 풀 때 먼저 유스케이스 목록을 만들고("Raise Purchase Order"처럼 명령형 이름), 유스케이스마다 하나의 함수가 트랜잭션 시작·조회·전제 검사·도메인 갱신·저장을 하게 하라고 권한다. "Each use case should succeed or fail as an atomic unit." 또 "it's better to duplicate some code in a few places than to have use-case functions calling one another in a long chain" — [cosmicpython 에필로그](https://www.cosmicpython.com/book/epilogue_1_how_to_get_there_from_here.html)

### Inferences
- Spring의 "업무 단위 패키지 + 그 안의 Controller/Service/Mapper"는 zhanymkanov식 "도메인 패키지 + 그 안의 router/service"와 모양이 거의 같다. 파이썬으로 옮길 때 낯선 것은 패키지 배치보다 "계층마다 클래스를 하나씩 둔다"는 습관 쪽이다(6절 참조).
- cosmicpython 에필로그의 "유스케이스 함수끼리 긴 사슬로 부르지 말라"는 조언은 Spring의 Facade가 여러 Service를 엮는 구조와 대비된다. 파이썬 쪽 권고는 Facade 층을 따로 두기보다 유스케이스 함수 하나가 조율을 맡는 쪽이다.
- 시뮬레이터(A)는 HTTP 진입점이 없는 엔진이라 웹식 계층(router/service/repository)이 그대로 맞지 않는다. "엔진 / 설비 상태 머신 / 출력(sink)"이 오히려 기능별 묶음에 가깝다. 에이전트(B)는 FastAPI 진입점, LangGraph 그래프, MCP 클라이언트 어댑터가 있어 계층형이 더 자연스럽게 맞을 수 있다. (판단은 사용자 몫)

### Gaps
- 파이썬 프로젝트에서 계층형과 기능별 패키지의 채택 비율을 보여 주는 조사·통계는 찾지 못했다.
- zhanymkanov README의 프로젝트 구조 절을 직접 열어 확인하지 못했다(요약 출처만).

## 2. 육각형(Ports & Adapters)과 Clean Architecture를 파이썬에서 쓰는 법, 그리고 과한 때

### Takeaway
파이썬에서 포트는 `abc.ABC`(명목적)나 `typing.Protocol`(구조적), 또는 아예 덕 타이핑으로 표현한다. cosmicpython 저자들도 실무에서는 ABC를 지우고 덕 타이핑에 기댄 적이 있다고 쓴다. 단순 CRUD나 작은 서비스에는 과하다는 의견이 저자·커뮤니티 모두에 있다.

### Cited Findings
- **[저자]** cosmicpython 2장: 저장소 포트를 `abc.ABC` + `@abc.abstractmethod`로 쓰지만 "We're using abstract base classes in this book for didactic reasons", "In real life, we've sometimes found ourselves deleting ABCs from our production code, because Python makes it too easy to ignore them, and they end up unmaintained and, at worst, misleading.", "In practice we often just rely on Python's duck typing to enable abstractions.", "To a Pythonista, a repository is _any_ object that has `add(_thing_)` and `get(_id_)` methods.", "An alternative to look into is PEP 544 protocols." — [cosmicpython 2장](https://www.cosmicpython.com/book/chapter_02_repository.html)
- **[저자]** 같은 장의 포트 정의: "If you're using an abstract base class, that's the port." ABC가 없으면 포트는 "the duck type that your adapters conform to". 예: `AbstractRepository`가 포트, `SqlAlchemyRepository`와 `FakeRepository`가 어댑터 — [cosmicpython 2장](https://www.cosmicpython.com/book/chapter_02_repository.html)
- **[저자]** 같은 장의 트레이드오프 표. 장점: 저장소와 도메인 사이 인터페이스가 단순, 단위 테스트용 가짜를 만들기 쉬움, 매핑을 직접 쥐어 스키마가 단순. 단점: "Maintaining ORM mappings by hand requires extra work and extra code.", "Any extra layer of indirection always increases maintenance costs", 처음 보는 파이썬 개발자에게 "WTF factor"가 생김. 그리고 "If your app is just a simple CRUD (create-read-update-delete) wrapper around a database, then you don't need a domain model or a repository." — [cosmicpython 2장](https://www.cosmicpython.com/book/chapter_02_repository.html)
- **[공식]** PEP 544(Python 3.8, Final): ABC는 "a class has to be explicitly marked to support them, which is unpythonic"이라 지적하고, Protocol의 구조적 부분 타입은 "matches the runtime semantics of duck typing"이다. Protocol은 명목적 부분 타입을 대체하지 않고 "complement normal classes". 기본적으로 `isinstance()`/`issubclass()`는 Protocol에 대해 실패하며 `@runtime_checkable`로만 켤 수 있고 "instance checks are not 100% reliable statically, this is why this behavior is opt-in". 프로토콜을 명시적으로 상속해도 되지만 "it's _not necessary_ to do so". 이 PEP는 "historical document"로 표시되어 있고 현행 규격은 typing 규격 사이트에 있다 — [PEP 544](https://peps.python.org/pep-0544/)
- **[저자]** Hynek Schlawack(2021-06-22): 인터페이스(추상 데이터 타입)에는 ABC(명목적, 상속이나 `register()`로 명시)와 Protocol(구조적) 두 길이 있고, 파이썬에서는 추상 데이터 타입에 상속이 필요 없다. Protocol은 "소비자가 인터페이스를 정의"할 수 있게 해 주고 구현 쪽을 건드리지 않는다. 사례로 템플릿 메서드 기반 클래스를 `Repository` Protocol에 의존하는 감싸는 클래스 `TrackingRepository`로 바꿔 제어 흐름과 테스트를 단순하게 한다 — [Subclassing in Python Redux](https://hynek.me/articles/python-subclassing-redux/)
- **[저자]** Brandon Rhodes "The Clean Architecture in Python"(PyOhio 2014, 이전 PyCon Ireland 2013): Uncle Bob의 Clean Architecture에서 출발해 "hiding is not enough"(I/O를 도우미 함수에 숨기는 것은 분리가 아님), Martin 인용 "The important thing is that isolated, simple data structures are passed across the boundaries.", 그리고 의존성 주입과 `mock.patch()`를 "awkward", "sad"라고 부른다(주입은 모든 호출 층을 거쳐 실어 날라야 하고, 가짜는 진짜 라이브러리가 아님). 대안은 I/O를 가장자리로 밀고 순수 함수에 데이터만 넘기는 것 — [슬라이드](https://rhodesmill.org/brandon/slides/2014-07-pyohio/clean-architecture), [영상 pyvideo](https://pyvideo.org/pyohio-2014/the-clean-architecture-in-python.html)
- **[커뮤니티]** BlaBlaCar 엔지니어의 "Pragmatic Hexagonal Architecture": 3000줄짜리 마이크로서비스를 "언젠가 DB를 바꿀지도 모른다"는 가정으로 설계하는 것은 아마 과하고, 작은 프로젝트는 나중에 리팩터링하는 비용도 낮다는 취지(원문은 403으로 열지 못해 검색 요약으로만 확인) — [Medium/BlaBlaCar](https://medium.com/blablacar/pragmatic-hexagonal-architecture-f0dbc70b736d)
- **[커뮤니티]** 과하다는 쪽: CRUD 수준의 복잡도에는 이점이 없고 구현보다 인터페이스만 늘어난다, 육각형은 안정된 도메인에 보상하고 탐색 단계에 벌을 준다 — [DEV: when not to use it](https://dev.to/elpic/hexagonal-architecture-in-the-real-world-trade-offs-pitfalls-and-when-not-to-use-it-4a2p), [DEV: When Hexagonal Is Overkill](https://dev.to/gabrielanhaia/when-hexagonal-architecture-is-overkill-2i7d), [DEV: Hexagonal in Python](https://dev.to/szymon6927/hexagonal-architecture-in-python-1b0b). 옹호하는 쪽: 스크립트보다 큰 프로젝트라면 기본값이어야 하고 비용은 "인터페이스 하나와 클래스 하나"뿐이라는 주장 — [DEV: Hexagonal Should Be Your Default](https://dev.to/tacoda/hexagonal-architecture-should-be-your-default-4jdc). (모두 개인 블로그 수준이라 근거의 무게는 낮다)
- **[공식]** AWS Prescriptive Guidance에도 Lambda 위 파이썬 프로젝트를 육각형으로 구조화하는 패턴 문서가 있다(내용은 이번에 열지 않음) — [AWS](https://docs.aws.amazon.com/prescriptive-guidance/latest/patterns/structure-a-python-project-in-hexagonal-architecture-using-aws-lambda.html)

### Inferences
포트/어댑터의 파이썬 모양과 Spring 대응(예시, Claude 작성):

```python
# 포트: 쓰는 쪽(엔진)이 정의. 구현은 이것을 상속하지 않아도 됨 (구조적)
class EventSink(Protocol):
    def emit(self, event: CycleEvent) -> None: ...

# 어댑터 둘
class JsonlSink:                      # 파일
    def __init__(self, path: Path): self._f = path.open("a")
    def emit(self, event): self._f.write(event.to_json() + "\n")

class MqttSink:                       # 나중에 MQTT
    def __init__(self, client, topic_of): ...
    def emit(self, event): self._client.publish(self._topic_of(event), ..., qos=1)
```

```kotlin
// Spring/Kotlin 대응: 명목적. 구현이 인터페이스를 반드시 선언
interface EventSink { fun emit(event: CycleEvent) }
@Component class JsonlSink(...) : EventSink { ... }
```

- 차이의 핵심: Kotlin은 `: EventSink`를 써야 구현이 되지만(명목적), Protocol은 메서드 모양만 맞으면 타입 검사기가 구현으로 인정한다(구조적). 그래서 포트를 "쓰는 쪽 모듈"에 둘 수 있고, 어댑터 모듈이 포트 모듈을 import하지 않아도 된다. 런타임에는 아무것도 검사하지 않으므로 mypy/pyright 같은 타입 검사기가 CI에 있어야 의미가 있다(PEP 544의 opt-in 설명에서 나오는 추론).
- ABC는 인스턴스 생성 시 추상 메서드 미구현을 런타임에 막아 준다는 장점이 있지만, cosmicpython 저자들의 경험대로 방치되기 쉽다. Protocol은 런타임 보장이 없는 대신 상속 관계를 만들지 않는다.
- 이 프로젝트의 두 파트에서 "포트가 진짜로 둘 이상의 구현을 갖는 곳"은 시뮬레이터의 출력(파일 → MQTT), 시계(자체 진행 → core가 주는 차례), 에이전트의 MCP 클라이언트(실제 → 테스트용 가짜) 정도로 보인다. 구현이 하나뿐인 곳에 포트를 미리 두면 위 커뮤니티 비판(인터페이스만 늘어남)에 해당할 수 있다.

### Gaps
- 육각형/Clean을 쓴 실제 대형 오픈소스 파이썬 프로젝트의 자기 아키텍처 문서는 이번 조사에서 확보하지 못했다.
- BlaBlaCar 글 원문은 403으로 열지 못해, 인용이 아닌 검색 요약 수준이다.
- "엔드포인트가 5개 미만이면 과하다" 같은 규칙은 검색 요약에만 보였고 원 출처를 확인하지 못해 싣지 않는다.

## 3. "Architecture Patterns with Python"(Percival & Gregory, cosmicpython)의 권고와 스스로 단 단서

### Takeaway
책은 Repository, Service Layer, Unit of Work, 도메인 이벤트/메시지 버스, CQRS, 부트스트랩을 통한 수동 DI를 권하지만, 단순 CRUD에는 도메인 모델과 저장소가 필요 없다고 명시하고, 코드는 실전용이 아니며, 한꺼번에가 아니라 서비스 계층부터 조금씩 들이라고 한다.

### Cited Findings
- **[저자]** 대상 독자: "been close to some reasonably complex Python applications", "seen some of the pain that comes with trying to manage that complexity". 근거: "as project size grows, the most obvious way of doing things isn't always the way that helps you manage complexity." 마이크로서비스가 아니어도 된다("absolutely applicable in a monolithic architecture") — [서문](https://www.cosmicpython.com/book/preface.html)
- **[저자]** 단순 CRUD 단서: "If your app is just a simple CRUD ... wrapper around a database, then you don't need a domain model or a repository." — [2장](https://www.cosmicpython.com/book/chapter_02_repository.html)
- **[저자]** 에필로그의 단서: "The code we've shown in this book isn't battle-hardened production code.", 복사해 붙이지 말 것, 멱등성은 다루지 않았으니 핸들러를 멱등하게 할 것, 이벤트 스키마는 변하니 문서화·공유 수단이 필요, Redis pub/sub은 신뢰할 수 없음, "The techniques we're presenting in this book are intended to make your life easier." 도입은 조금씩, 서비스 계층부터, 단기 중복은 괜찮음, 완벽주의를 버릴 것(David Seddon: "I didn't need to be a purist or to 'get it right' the first time") — [에필로그](https://www.cosmicpython.com/book/epilogue_1_how_to_get_there_from_here.html)
- **[저자]** 13장 DI: "Dependency injection (DI) is regarded with suspicion in the Python world." 그래도 명시적 의존성의 작은 비용이 테스트 편의로 보상된다고 보고 "Explicit is better than implicit."를 인용한다. `bootstrap.py`를 "a pattern called _Composition Root_ (a bootstrap script to you and me)"로 소개하고, 진입점(Flask, Redis 소비자)은 `bootstrap()`을 한 번 불러 설정된 메시지 버스를 받는다. 기본값은 키워드 인자로 두고 테스트에서 가짜로 바꾼다 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)
- **[저자]** 13장의 주입 방법 비교: 클로저나 `functools.partial`로 핸들러에 UoW를 묶기(클로저는 늦은 바인딩이라 가변 의존성에서 헷갈릴 수 있음), `__init__`으로 의존성을 받고 `__call__`로 일하는 클래스, `inspect.signature`로 매개변수 이름을 맞춰 주입하기, 핸들러마다 람다를 쓰는 "even-more-manual" 방식(작은 규모에서 쓸 만함). 선택은 독자에게 맡긴다 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)
- **[저자]** 13장의 프레임워크 의견: 책의 앱은 DI가 핸들러 한 곳에만 필요해서 수동으로 충분하고, 여러 층에 걸친 의존성 사슬이 생기면 프레임워크가 도움이 될 수 있다. Inject는 "it's _fine_ (although it makes Pylint unhappy)", Punq와 DRY-Python Dependencies도 언급만 한다. `mock.patch`는 "tightly couple us to the implementation"이라 명시적 매개변수를 선호한다. 어댑터 도입 순서 권고: ABC 정의 → 실제 구현 → 단위 테스트용 가짜 → Docker용 "less fake" → 실제 것으로 통합 테스트 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)
- **[저자]** 13장의 다른 단서: 메시지 버스의 `self.queue`는 "not thread-safe", 모듈 전역 버스는 Flask 테스트 클라이언트로 테스트하기 어렵게 만들 수 있어 앱 팩토리를 권함 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)

### Inferences
- 에이전트(B)는 DB에 접근하지 않으므로(프로젝트 설계 규칙) 책의 Repository와 Unit of Work는 그대로 대응하는 대상이 없다. 책에서 옮겨 올 만한 것은 "서비스 계층(유스케이스 함수)", "부트스트랩 = composition root", "가짜 어댑터로 테스트"이고, 저장소 자리에는 MCP 클라이언트 어댑터가 온다.
- 책의 메시지 버스/명령·이벤트 구분은 시뮬레이터(A)의 "사건을 만들어 출력으로 흘리는" 구조와 닮았지만, 책은 그것을 웹 앱의 내부 버스로 다룬다. 시뮬레이터에 그대로 가져오면 Unit of Work 등 필요 없는 부품이 따라올 수 있다.
- 3단계 승인(변경안 등록 → 승인 → 실행)은 core의 MCP 서버가 검사하는 것이 프로젝트 규칙이므로, 에이전트 쪽 구조는 "승인을 판단"하는 계층이 아니라 "등록 도구 호출 → 사람 대기(LangGraph interrupt 등) → 실행 도구 호출"의 흐름을 담는 계층이 된다. 이 부분은 이 조사 범위 밖의 LangGraph 자료로 확인해야 한다.

### Gaps
- 저자들의 강연(Harry Percival, Bob Gregory)에서 "언제 쓰지 말라"를 더 직접 말한 부분은 이번에 확인하지 못했다.
- 책의 4장(서비스 계층)과 6장(UoW) 트레이드오프 표는 직접 열지 않았다.

## 4. Functional core, imperative shell(FCIS)과 sans-I/O, 결정적인 엔진에 적용하기

### Takeaway
두 생각은 같은 방향이다. 판단(로직)은 값만 주고받는 순수한 코드로 두고, 소켓·파일·시계 같은 I/O와 흐름 제어는 바깥 얇은 껍질이 맡는다. 그러면 핵심은 가짜 없이 데이터만으로 결정적으로 테스트되고, 같은 핵심을 동기/비동기나 다른 I/O 방식에 재사용할 수 있다.

### Cited Findings
- **[저자]** Gary Bernhardt "Boundaries"(SCNA 2012): 복잡한 객체 대신 단순한 값을 데이터 보관뿐 아니라 "as the boundaries between components and subsystems"로 쓰는 것, 테스트 더블이 있는/없는 격리 단위 테스트를 다룬다. FCIS 자체는 별도 스크린캐스트 "Functional Core, Imperative Shell"(DAS 시즌 4)이다 — [Boundaries](https://www.destroyallsoftware.com/talks/boundaries), [FCIS 스크린캐스트](https://www.destroyallsoftware.com/screencasts/catalog/functional-core-imperative-shell) (스크린캐스트 설명문은 페이지에서 추출하지 못함)
- **[저자]** Brandon Rhodes(PyOhio 2014)가 파이썬에 FCIS를 옮긴 정리: "Functional core — Many fast unit tests" / "Imperative shell — Few integration tests". 순수 함수는 설정도 mock도 없이 데이터만으로 테스트한다. "The miserable thing about a method is that it implicitly depends upon the state of the whole object". 세금 양식 도구 예: 입력을 먼저 다 읽고, 다 계산하고, 마지막에 PDF를 쓴다. "The biggest advantage of data in a functional programming style is not its immutability ... It is simply the fact that it is data!" — [슬라이드](https://rhodesmill.org/brandon/slides/2014-07-pyohio/clean-architecture)
- **[커뮤니티]** Google Testing Blog(Testing on the Toilet)에 2025-10-20 "Simplify Your Code: Functional Core, Imperative Shell" 글이 있다(라벨상 Arham Jain). 본문은 추출하지 못했다 — [Google Testing Blog](https://testing.googleblog.com/2025/10/simplify-your-code-functional-core.html)
- **[공식/커뮤니티 문서]** sans-I/O(sans-io.readthedocs.io, 파이썬 커뮤니티 문서. Brett Cannon과 Cory Benfield 등이 관여): 정의 "an implementation of a network protocol that contains no code that does any form of network I/O or any form of asynchronous flow control". 테스트는 "no longer needs to pretend to manage sockets", "Either the test passes or it does not", 100% 분기 커버리지가 "much, *much* easier". 핵심이 "divorced entirely from the way I/O is done"이라 blocking/asyncio/curio에 재사용 가능. 반례로 aiohttp가 httplib 파서를 재사용하지 못한 일(파서에 소켓 호출이 박혀 있었음) — [sans-io: how to](https://sans-io.readthedocs.io/how-to-sans-io.html)
- **[공식/커뮤니티 문서]** sans-I/O 구현의 입출력 모양: 바이트를 받는 메서드(예: `receive_bytes`)로 입력을 넣으면 내부 버퍼에 쌓고 의미 있는 "events"로 바꿔 돌려준다. 출력은 내부 버퍼에 쓰고 호출자가 꺼내 가거나(hyper-h2), 이벤트를 넣으면 바이트를 바로 돌려준다(h11). 입력이 스스로 출력을 일으킬 수 있으면 내부 버퍼를 권한다 — [sans-io: how to](https://sans-io.readthedocs.io/how-to-sans-io.html)

### Inferences
FCIS / sans-I/O를 시뮬레이터 엔진에 대입한 모양(예시, Claude 작성):

```python
# 핵심(순수): 시각과 입력 사건을 받아 새 상태와 출력 사건을 돌려준다. I/O 없음, 난수는 시드로 주입
def step(state: FactoryState, until: datetime, rng: Random) -> tuple[FactoryState, list[Event]]:
    ...

# 껍질(명령형): 차례를 받고, step을 부르고, 결과를 내보내고, 끝났다고 알린다
def run_turn(core_clock, sink, state, rng):
    until = core_clock.next_window()          # I/O (나중에 MQTT/AMQP)
    state, events = step(state, until, rng)   # 순수
    for e in events: sink.emit(e)             # I/O
    core_clock.ack(until)                     # I/O
    return state
```

```kotlin
// Spring 쪽 대응: @Service의 순수 계산 함수 + @Scheduled/@RabbitListener 같은 껍질.
// 차이: Spring은 껍질 객체도 빈으로 주입받지만, 파이썬 FCIS는 핵심에 아무것도 주입하지 않는 것이 목표.
```

- sans-I/O의 "바이트 대신 사건(event)을 넣고 받는다"는 모양은 엔진이 "게임 시각 구간 → 사이클/상태 변화/검사/자재 투입 사건 목록"을 돌려주는 형태와 대응한다. 이렇게 하면 같은 엔진을 과거 데이터 생성과 실시간 진행 양쪽에서 쓰고, 출력만 파일/MQTT로 바꾸는 구성이 가능하다(프로젝트 규칙 "과거 데이터와 실시간 데이터는 같은 시뮬레이터 엔진에서 나온다", "같은 길로 흐른다"와 정합).
- Rhodes의 "DI와 mock.patch는 awkward"와 cosmicpython의 "명시적 DI가 테스트에 좋다"는 겉보기에 반대지만, 적용 지점이 다르다. 핵심에는 아무것도 주입하지 않고(FCIS), 껍질의 I/O 어댑터만 주입으로 바꿔 끼운다(cosmicpython)는 식으로 함께 쓸 수 있다.
- 결정성(같은 시드 → 같은 결과)은 핵심이 벽시계(`datetime.now()`)와 전역 난수를 쓰지 않을 때 지켜진다. 시각과 `random.Random(seed)`를 값으로 넘기는 것이 FCIS의 "값이 경계"라는 생각과 맞는다.
- 비용: 상태 머신 20대를 순수 함수로 다루려면 상태를 값(불변 dataclass 등)으로 표현하고 매번 새 값을 돌려주거나, 내부 변경을 허용하되 I/O만 금지하는 느슨한 형태를 고를지 정해야 한다. 출처들은 불변성보다 "데이터라는 점"이 핵심이라고 하므로(Rhodes), 후자도 FCIS의 취지에서 벗어나지 않는다.

### Gaps
- Bernhardt의 FCIS 스크린캐스트와 Google TotT 글의 본문을 추출하지 못해 원문 인용이 없다.
- sans-I/O 문서의 저자 귀속(Brett Cannon, Cory Benfield)은 이번에 페이지에서 확인하지 못했다(일반 지식).

## 5. 컨테이너 없는 DI와 DI 라이브러리

### Takeaway
파이썬 쪽 권위 있는 출처(cosmicpython, Hynek)는 "생성자/매개변수로 넘기고 한 곳(부트스트랩)에서 조립"을 기본으로 보고, 프레임워크는 의존성 사슬이 깊어질 때의 선택지로 둔다. FastAPI의 `Depends`는 요청 단위로 함수 의존성을 풀고 테스트에서 `dependency_overrides`로 바꿔 끼우는 공식 기능이다.

### Cited Findings
- **[저자]** cosmicpython 13장: 수동 DI(부트스트랩 + `functools.partial`/클로저/클래스/람다)로 충분했고, 여러 층의 의존성 사슬에서 프레임워크가 도움이 될 수 있다고 함. Inject "it's _fine_", Punq·Dependencies는 언급만 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)
- **[저자]** Hynek의 svcs 문서: "More formally: svcs is a service locator." 팩토리를 레지스트리에 등록하고 타입으로 꺼내며, 요청이 끝나면 정리한다. 웹 뷰에서 꺼내 서비스 계층에 넘기면 DI, 서비스 계층 안에서 꺼내면 서비스 로케이터이며 저자는 앞쪽을 강하게 선호한다. DI는 데코레이터나 매개변수 검사 마법이 필요 없고 "It means that a piece of code doesn't instantiate its dependencies itself." 선언적 DI 프레임워크를 원하면 incant를 가리킨다. 단점: 빠진 설정은 실행해야 드러난다, 서비스가 한두 개면 "may look over-engineered" — [svcs: Why?](https://svcs.hynek.me/en/stable/why.html)
- **[공식]** FastAPI `Depends`: "a way for your code ... to declare things that it requires to work and use: 'dependencies'". 용도는 공유 로직, DB 연결 공유, 보안·인증·역할 강제. 새 요청마다 의존 함수를 불러 결과를 매개변수에 넣고, 의존성끼리 트리를 이루며, `async def`와 `def` 모두 가능 — [FastAPI Dependencies](https://fastapi.tiangolo.com/tutorial/dependencies/)
- **[공식]** FastAPI 테스트 교체: "`app.dependency_overrides`, it is a simple `dict`", 키는 원래 의존 함수, 값은 대체 함수. 리셋은 `app.dependency_overrides = {}` — [Testing Dependencies with Overrides](https://fastapi.tiangolo.com/advanced/testing-dependencies/)
- **[공식]** dependency-injector: 최신 4.49.1(2026-06-18), Python 3.8~3.14 분류, "Dependency injection framework for Python", FastAPI·Flask·Django·Aiohttp·Sanic 연동 wiring 제공 — [PyPI](https://pypi.org/project/dependency-injector/)
- **[커뮤니티]** dependency-injector는 Cython으로 작성되고 `providers.Singleton(...)` 같은 명시적 provider API와 wiring을 쓴다는 비교 글, Lagom은 async·스레드를 지원하는 자동 배선 DI로 소개됨. 2026-07 비교 글(dependency-injector, injector, punq, rodi)이 있으나 본문은 확인하지 못함 — [pistack 비교(2026-07)](https://www.pistack.xyz/posts/2026-07-03-python-dependency-injection-libraries-dependency-injector-injector-punq-rodi/), [awesome-dependency-injection-in-python](https://awesome.ecosyste.ms/lists/sfermigier%2Fawesome-dependency-injection-in-python)

### Inferences
매개변수로 넘기는 DI와 Spring 대응(예시, Claude 작성):

```python
# bootstrap.py = composition root. Spring의 @Configuration + 컴포넌트 스캔을 손으로 쓴 것
def bootstrap(*, seed: int, sink: EventSink | None = None, clock: Clock | None = None) -> Simulator:
    sink = sink or JsonlSink(Path("out/cycles.jsonl"))
    clock = clock or LocalClock()
    return Simulator(engine=Engine(seed=seed), sink=sink, clock=clock)

# 테스트: @MockBean 대신 가짜를 직접 넘긴다
sim = bootstrap(seed=42, sink=ListSink(), clock=FakeClock(...))

# 함수에 의존성을 미리 묶기: Spring의 빈 주입 대신 partial
handle = functools.partial(handle_proposal, mcp=mcp_client)
```

```python
# FastAPI: Depends는 요청 경계(라우터)에서만 쓰고, 안쪽 유스케이스 함수에는 평범한 인자로 넘기는 모양
def get_mcp() -> McpClient: ...
@router.post("/chat")
async def chat(req: ChatRequest, mcp: Annotated[McpClient, Depends(get_mcp)]):
    return await run_agent(req, mcp=mcp)      # 안쪽은 Depends를 모름
```

- Spring과의 차이: Spring은 컨테이너가 객체 그래프를 만들고 수명(싱글톤/요청 범위)을 관리한다. 컨테이너 없는 파이썬 DI에서는 부트스트랩 함수가 그래프를 만들고, 수명은 "모듈 수준에서 한 번 만듦"(싱글톤 역할) 또는 FastAPI `Depends`/lifespan(요청·앱 범위)이 맡는다.
- Hynek의 svcs 설명대로 "경계에서 꺼내 안쪽에 넘긴다"를 지키면 FastAPI `Depends`도 안쪽 코드에 퍼지지 않는다. 이 규칙은 cosmicpython의 "진입점은 얇게, 부트스트랩은 한 곳"과 같은 방향이다.
- 두 파트 모두 의존성이 몇 개(출력, 시계, MCP 클라이언트, LLM 클라이언트, 설정) 수준이라면, 출처들의 기준(13장: DI가 한 곳에만 필요하면 수동으로 충분, svcs: 서비스가 한두 개면 과해 보임)에 비추어 라이브러리 없이 시작해도 무리가 없어 보인다. 다만 이것은 추론이며 결정은 사용자 몫이다.

### Gaps
- DI 라이브러리별 다운로드 수나 채택률을 비교한 신뢰할 만한 통계는 찾지 못했다.
- punq와 lagom의 현재(2026) 유지 상태와 최신 버전은 확인하지 못했다.
- LangGraph 쪽의 의존성 전달 방식(그래프 config, 런타임 컨텍스트 등)은 이 조사 범위 밖이라 확인하지 않았다.

## 6. Spring/Java와 다른 파이썬 관용구, Java/Kotlin 개발자의 흔한 실수

### Takeaway
파이썬에서는 모듈이 싱글톤 역할을 하고, 메서드 하나짜리 클래스는 함수로, 정적 메서드는 모듈 함수로, getter/setter는 그냥 속성으로 쓴다. 인터페이스는 Protocol이나 덕 타이핑, 코드 공유를 위한 상속은 피하고 조합을 쓴다는 것이 여러 저자의 공통된 의견이다.

### Cited Findings
- **[저자]** Phillip J. Eby "Python Is Not Java"(2004): "The idiomatic translation of a Java static method is usually a module-level function, not a classmethod or staticmethod.", switch형 if 사슬 대신 딕셔너리("a hash table"), "Python objects are not Java beans. Do not write getters and setters.", 비슷한 함수 복제 대신 클로저, XML을 핵심 로직에 쓰지 말 것("a boat anchor"), 긴 점(.) 사슬은 런타임 조회 비용 — [dirtsimple.org](https://dirtsimple.org/2004/12/python-is-not-java.html) (오래된 글이지만 지금도 자주 인용됨)
- **[저자]** Jack Diederich "Stop Writing Classes"(PyCon US 2012, 30분): 클래스는 유용하지만 과용된다, 실제 코드에서 불필요한 클래스·예외·모듈을 걷어내는 리팩터링 예시. 메서드가 하나뿐인 클래스는 함수로 쓰는 편이 낫다는 것이 자주 인용되는 요지 — [PyCon 2012 일정](https://us.pycon.org/2012/schedule/presentation/352/), [영상 pyvideo](https://pyvideo.org/pycon-us-2012/stop-writing-classes.html)
- **[저자]** 반론: Armin Ronacher "Start Writing More Classes"(2013) — 라이브러리 확장성 등에서 클래스가 필요하다는 반박(이번에 본문을 열지 않아 세부는 미확인) — [lucumr.pocoo.org](https://lucumr.pocoo.org/2013/2/13/moar-classes)
- **[저자]** Brandon Rhodes, python-patterns.guide: "Python programmers almost never implement the Singleton Pattern as described in the Gang of Four book." `__new__` 기반 싱글톤은 `Logger()`가 새 인스턴스처럼 보여 오해를 낳고 테스트용 다른 인스턴스를 막는다. 대신 모듈 수준에 객체 하나를 두는 Global Object 패턴(공식 Python FAQ의 권고)을 쓴다 — [Singleton](https://python-patterns.guide/gang-of-four/singleton/), [Global Object](https://python-patterns.guide/python/module-globals/)
- **[저자]** 같은 사이트의 목차: Abstract Factory 절에 "The Pythonic approach: callable factories", Factory Method 절에 "Dodge: use Dependency Injection", 조합 우선 원칙 절에 "the subclass explosion" 문제와 Adapter/Bridge/Decorator 해법 — [python-patterns.guide](https://python-patterns.guide/), [Composition Over Inheritance](https://python-patterns.guide/gang-of-four/composition-over-inheritance/)
- **[저자]** Hynek: 상속을 코드 공유, 인터페이스, 특수화 세 종류로 나누고 섞지 말 것. 코드 공유를 위한 상속은 나쁨("don't make it a central part of your design"), "Subclassing requires knowledge and discipline from you. Composition mechanically forces discipline on you.", 대개 평범한 함수로 충분하고, 데이터의 모양을 먼저 정하고 동작은 그다음 — [Subclassing in Python Redux](https://hynek.me/articles/python-subclassing-redux/)

### Inferences
Spring 습관 → 파이썬에서 흔히 쓰는 대응(출처들의 권고를 표로 묶은 것):

| Spring/Kotlin 습관 | 파이썬 쪽 대응 | 근거 |
| --- | --- | --- |
| `@Service` 싱글톤 빈 | 모듈 수준 함수나 모듈 수준 객체 하나 | Eby, Rhodes(Global Object) |
| 메서드 하나짜리 `XxxService`/`XxxExecutor` 클래스 | 함수 | Diederich, Hynek |
| `interface` + `implements` | `Protocol`(구조적) 또는 덕 타이핑, 필요하면 ABC | PEP 544, Hynek, cosmicpython |
| 추상 기반 클래스로 공통 코드 공유(템플릿 메서드) | 조합(감싸기), 함수 | Hynek, python-patterns.guide |
| getter/setter, DTO 빈 | 공개 속성, `@property`는 필요할 때만, 값 객체는 dataclass 등 | Eby |
| `@Autowired`, `@MockBean` | 생성자/함수 인자, 부트스트랩, 테스트에서 가짜를 직접 넘김 | cosmicpython 13장 |
| switch / if 사슬로 분기 | 딕셔너리 조회(예: 상태 → 처리 함수) | Eby |

- 위 표의 "값 객체는 dataclass 등"은 Eby의 getter/setter 비판과 Rhodes의 "데이터를 경계로" 주장에서 끌어낸 추론이다. dataclasses/attrs/pydantic 각각의 장단점을 비교한 출처는 이번에 확보하지 못했다(Gaps 참조). 일반적으로 알려진 구분으로는 pydantic이 외부 입력 검증(FastAPI 요청/응답 스키마)에 쓰이고, 내부 값에는 표준 라이브러리 dataclass를 쓰는 경우가 많다 — 이 문장은 출처 미확인이다.
- 시뮬레이터의 설비 상태 머신은 Spring식이라면 `State` 인터페이스와 상태별 구현 클래스(State 패턴)로 쓰기 쉬운데, 위 출처들의 관점에서는 "상태 → 전이 함수" 딕셔너리나 `match` 문, enum + 함수로도 충분한지 먼저 따져 볼 만하다.

### Gaps
- dataclasses / attrs / pydantic을 값 객체 용도로 비교한 권위 있는 출처(공식 문서, Hynek의 attrs 관련 글 등)를 이번에 열지 못했다.
- "Java/Kotlin 개발자가 파이썬 아키텍처에서 하는 실수"를 2020년대에 정리한 신뢰할 만한 글은 찾지 못했다. Eby(2004), Diederich(2012)가 여전히 대표 출처다.
- Diederich 강연의 원문 인용은 확보하지 못했다(일정 페이지 요약과 2차 요약만).

## 7. 프로젝트 크기별로 어느 스타일이 맞는가

### Takeaway
출처들은 줄 수나 팀 크기로 명확한 기준을 주지 않는다. 공통된 판단 기준은 "도메인 복잡도"(단순 CRUD인가), "같은 포트에 구현이 둘 이상 생기는가", "테스트에서 바꿔 끼울 것이 있는가"다. 숫자로 나온 것은 커뮤니티 글의 "3000줄 마이크로서비스" 정도다.

### Cited Findings
- **[저자]** cosmicpython: 복잡도가 커질 때를 위한 책이며("as project size grows..."), 단순 CRUD에는 도메인 모델·저장소가 필요 없다 — [서문](https://www.cosmicpython.com/book/preface.html), [2장](https://www.cosmicpython.com/book/chapter_02_repository.html)
- **[저자]** cosmicpython 13장: DI가 한 곳에만 필요하면 수동으로 충분, 어댑터가 둘 이상이 되면 수동 전달이 번거로워져 DI 방식이 보상받음 — [13장](https://www.cosmicpython.com/book/chapter_13_dependency_injection.html)
- **[저자]** svcs: 서비스가 한두 개면 과해 보이지만 그 이상에서는 이점이 빠르게 커진다고 주장 — [svcs: Why?](https://svcs.hynek.me/en/stable/why.html)
- **[커뮤니티]** BlaBlaCar: 3000줄 마이크로서비스를 DB 교체 가능성에 맞춰 설계하는 것은 과함, 작으면 나중 리팩터링 비용도 낮음 — [Medium/BlaBlaCar](https://medium.com/blablacar/pragmatic-hexagonal-architecture-f0dbc70b736d) (원문 미확인, 검색 요약)
- **[커뮤니티]** 육각형은 안정된 도메인에 맞고 탐색 단계에는 불리, CRUD에는 이점 없음 — [DEV](https://dev.to/elpic/hexagonal-architecture-in-the-real-world-trade-offs-pitfalls-and-when-not-to-use-it-4a2p), [DEV](https://dev.to/gabrielanhaia/when-hexagonal-architecture-is-overkill-2i7d)
- **[저자]** 에필로그: 한꺼번에 바꾸지 말고 구체적인 문제 하나부터, 서비스 계층부터 들일 것 — [에필로그](https://www.cosmicpython.com/book/epilogue_1_how_to_get_there_from_here.html)

### Inferences
- 두 파트를 출처의 기준에 대 보면(판단은 사용자 몫):
  - 시뮬레이터(A): 도메인 로직(상태 머신, 시간 진행, 사건 주입)은 CRUD가 아니라 실제 로직이고 결정성이 필요하다. 포트에 구현이 둘 이상 생길 것이 예정된 곳(출력: 파일 → MQTT, 시계: 자체 → core 차례)이 있다. FCIS/sans-I/O가 가장 직접적으로 맞는 후보이고, 출력과 시계 두 곳의 포트가 "구현이 둘"이라는 기준을 충족한다.
  - 에이전트(B): DB가 없고 MCP 도구만 부르므로 cosmicpython의 Repository/UoW는 대상이 없다. FastAPI 진입점 + LangGraph 그래프 + MCP 클라이언트 어댑터 + 부트스트랩 정도의 얇은 구조가 출처들의 "작은 프로젝트" 권고와 맞는다. 테스트에서 MCP 클라이언트와 LLM을 가짜로 바꿔 끼울 필요는 확실하므로, 그 두 곳이 포트 후보다.
- 1인 프로젝트, 파트당 수천 줄 이하로 예상되는 규모에서는 출처들이 공통으로 "필요가 생긴 곳에만 경계를 두고, 나머지는 평범한 모듈과 함수로" 쪽을 가리킨다. 이는 Spring에서 계층마다 클래스와 인터페이스를 먼저 만드는 습관과 가장 크게 어긋나는 지점이다.

### Gaps
- 줄 수·모듈 수·팀 크기별로 스타일을 권하는 정량 기준은 권위 있는 출처에서 찾지 못했다. 위 숫자(3000줄)는 커뮤니티 글 하나의 예시일 뿐이다.
