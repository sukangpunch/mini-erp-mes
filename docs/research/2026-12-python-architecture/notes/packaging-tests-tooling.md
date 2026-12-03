# 파이썬 프로젝트의 물리 구성, 테스트 배치, 구조를 지키는 도구 (2026-12 기준)

조사일: 2026-12-02. 출처 표시: **[공식]** 공식 문서·PEP·PyPI·공식 저장소, **[저자]** 잘 알려진 저자의 글, **[커뮤니티]** 메일링 리스트·블로그 등. **[로컬]**은 이 저장소의 파일이나 이 컴퓨터에서 직접 실행해 본 결과다. 버전 숫자는 PyPI JSON API(`https://pypi.org/pypi/<이름>/json`)에서 2026-12-02에 읽었다.

참고용 현재 상태 [로컬]: `simulator/`는 `src/simulator/`에 모듈 9개(총 1,320줄, `machine.py` 481줄, `engine.py` 319줄이 가장 큼), `tests/`에 `conftest.py`, `helpers.py`, 테스트 파일 5개가 있다. `tests/`에는 `__init__.py`가 없고 테스트 파일들이 `from helpers import kst`로 도우미를 가져온다. 빌드 백엔드는 `uv_build>=0.11,<0.12`, 이 컴퓨터의 uv는 0.11.32(2026-07-23 빌드)다. 모듈 사이 import 방향은 현재 순환이 없다: `gametime`, `rng`, `messages`, `master`(외부 `yaml`만)가 잎이고, `orders → gametime, master`, `sinks → gametime, messages`, `machine → rng, gametime, master, messages`, `engine → rng, gametime, machine, master, messages, orders`, `cli → engine, gametime, master, orders, sinks` 순이다(`grep "^from\|^import"`로 확인. 파일: `simulator/src/simulator/*.py`).

## 1. src 레이아웃과 flat 레이아웃, 모듈과 패키지, `__init__.py`

### Takeaway
PyPA는 두 레이아웃을 장단점과 함께 나란히 설명할 뿐 하나를 강제하지 않지만, pytest는 src 레이아웃을 "강하게" 권하고, uv는 v0.12부터 앱이든 라이브러리든 `uv init`의 기본을 src 레이아웃 + 빌드 백엔드로 바꿨다. `__init__.py`가 있는 디렉터리는 "일반 패키지"이고, 그 파일은 패키지를 import할 때 실행되는 코드다(Kotlin 패키지에는 없는 개념).

### Cited Findings
- flat 레이아웃은 설정 파일과 import 패키지가 모두 프로젝트 최상위에 있고, src 레이아웃은 import할 코드를 보통 `src/`라는 하위 디렉터리로 옮긴다 — [공식] [PyPA, src layout vs flat layout](https://packaging.python.org/en/latest/discussions/src-layout-vs-flat-layout/)
- src의 장점: 파이썬은 현재 작업 디렉터리를 import 경로 맨 앞에 두므로 flat에서는 로컬 패키지가 설치된 같은 이름의 패키지를 가린다. "The src layout helps prevent accidental usage of the in-development copy of the code." 또 editable 설치가 import되면 안 되는 파일(README, noxfile 등)을 import 가능하게 만드는 일을 막는다 — [공식] 같은 쪽
- src의 단점: 코드를 실행하려면 먼저 설치(개발 중에는 editable 설치)해야 한다. CLI를 소스 트리에서 바로 돌릴 수 없다 — [공식] 같은 쪽
- flat의 단점: 일부 import가 editable 설치에서는 되고 일반 설치에서는 실패할 수 있다 — [공식] 같은 쪽
- pytest는 src 레이아웃을 "strongly" 권하며, 특히 기본 import 모드인 `prepend`와 함께 쓸 때 "prevents a lot of common pitfalls"라고 한다. editable 설치를 하지 않으면 `pythonpath = ["src"]` 설정이나 `PYTHONPATH=src`로 경로를 더해야 한다 — [공식] [pytest, Good Integration Practices](https://docs.pytest.org/en/stable/explanation/goodpractices.html)
- uv 문서(main 브랜치): "In both cases, uv prefers to define a build system and place source files in a dedicated `src/<project_name>/` directory." 그리고 "Prior to v0.12, uv did not define a build system for applications by default." — [공식] [uv, Creating projects](https://docs.astral.sh/uv/concepts/projects/init/) (원문 [init.md](https://raw.githubusercontent.com/astral-sh/uv/main/docs/concepts/projects/init.md))
- uv ≥0.12의 `uv init example-app`(기본 = `--app`): `.python-version`, `README.md`, `pyproject.toml`, `src/example_app/__init__.py`를 만들고 `[project.scripts] example-app = "example_app:main"`와 `[build-system] build-backend = "uv_build"`를 넣는다. `--lib`은 여기에 `py.typed`를 더하고 scripts 항목이 없다. `--no-package`는 `main.py`와 빌드 시스템 없는 `pyproject.toml`을, `--bare`는 `pyproject.toml`만 만든다. "Libraries always require a packaged project." — [공식] 같은 쪽
- 문서의 예시가 요구하는 백엔드는 `uv_build>=0.13.12,<0.14`이고, PyPI의 uv 최신은 0.13.12(2026-12-01)다 — [공식] 같은 쪽; [PyPI uv](https://pypi.org/project/uv/)
- 이 컴퓨터의 uv 0.11.32에서 직접 실행하면 `uv init a`는 `main.py` + 빌드 시스템 없음, `uv init --package b`는 `src/b/__init__.py` + `[project.scripts] b = "b:main"` + `uv_build`, `uv init --lib c`는 `src/c/__init__.py` + `src/c/py.typed` + `uv_build`를 만들었다. 즉 0.11에서는 `--package`를 줘야 지금 simulator와 같은 모양이 나온다 — [로컬] scratchpad에서 실행
- src 레이아웃은 라이브러리에 특히 가치가 있다: "It ensures that the library is isolated from any `python` invocations in the project root" — [공식] [uv, Creating projects](https://docs.astral.sh/uv/concepts/projects/init/)
- 일반 패키지: "A regular package is typically implemented as a directory containing an `__init__.py` file." "When a regular package is imported, this `__init__.py` file is implicitly executed, and the objects it defines are bound to names in the package's namespace." — [공식] [Python Language Reference, The import system §5.2.1](https://docs.python.org/3/reference/import.html)
- 네임스페이스 패키지(PEP 420): "A namespace package is a composite of various portions, where each portion contributes a subpackage to the parent package." "With namespace packages, there is no `parent/__init__.py` file." — [공식] 같은 쪽 §5.2.2
- 패키지는 `__path__` 속성을 가진 모듈이다: "any module that contains a `__path__` attribute is considered a package." — [공식] 같은 쪽 §5.2
- Ruff의 INP001(implicit-namespace-package)은 `__init__.py`가 없는 패키지를 잡는다. 이유: 네임스페이스 패키지는 덜 쓰이므로 `__init__.py`가 없는 것은 대개 실수라는 것 — [공식] [Ruff INP001](https://docs.astral.sh/ruff/rules/implicit-namespace-package/) (로컬에서 `ruff rule INP001`로 본문 확인)
- PEP 8: 모듈은 공개 API를 `__all__`로 선언해야 하고("modules should explicitly declare the names in their public API using the `__all__` attribute"), `__all__`이 있어도 내부 이름은 밑줄 하나로 시작해야 한다. 와일드카드 import(`from m import *`)는 피한다 — [공식] [PEP 8](https://peps.python.org/pep-0008/)
- Hynek Schlawack(2015, 2021 갱신): 처음엔 src가 불필요하다고 봤지만, flat에서는 "your tests do not run against the package as it will be installed by its users"라는 버그 보고를 겪고 생각을 바꿨다. src는 빠진 템플릿, 하위 패키지 같은 패키징 실수를 테스트에서 드러낸다 — [저자] [Hynek, Testing & Packaging](https://hynek.me/articles/testing-packaging/)
- Ionel Cristian Mărieș(2014, 2019 갱신): 설치된 코드와 프로젝트 디렉터리의 코드는 다르게 import되므로 src가 테스트를 설치본에 대해 돌게 강제한다. flat의 editable 설치에서는 "setup.py and other test or configuration scripts will unwittingly become importable." — [저자] [Ionel, Packaging a python library](https://blog.ionelmc.ro/2014/05/25/python-packaging/)

### Inferences
- simulator는 이미 src 레이아웃 + `uv_build` + `[project.scripts]`라서, uv ≥0.12의 기본 `uv init`(앱)이 만드는 모양과 같다. agent도 `uv init agent`(uv ≥0.12) 또는 `uv init --package agent`(uv 0.11)로 같은 모양을 얻는다. 단 simulator의 `uv_build>=0.11,<0.12` 상한은 uv를 0.12+로 올리면 함께 손봐야 할 수 있다(빌드 백엔드 상한과 uv CLI 버전의 관계는 확인하지 못함 → Gaps).
- 이 둘은 PyPI에 올릴 라이브러리가 아니라 앱이다. src의 "설치본을 테스트한다"는 이점은 배포 산출물이 없는 앱에선 약해지지만, "현재 디렉터리의 다른 파일이 우연히 import되는 것을 막는다"는 이점과 uv·pytest의 기본값과 맞는다는 점은 그대로 남는다.
- `__init__.py`는 import 시 실행되므로, 여기에 무거운 import나 재수출을 많이 넣으면 `simulator.gametime` 하나만 import해도 패키지 전체가 로드되고 순환 import의 고리가 되기 쉽다. 그래서 흔한 관례는 "비워 두거나, 공개 API만 얇게 재수출 + `__all__`"이다(이 관례 자체의 공식 문장은 찾지 못함 → Gaps).
- Kotlin 대응: 파이썬 모듈(`.py` 파일 하나)은 그 자체가 이름공간이자 런타임 객체이고, 패키지는 디렉터리다. Kotlin의 `package` 선언은 디렉터리와 느슨하게만 묶이고 초기화 코드가 없지만, 파이썬 패키지는 디렉터리 = 이름이고 `__init__.py`가 초기화 코드다. `__init__.py`의 재수출 + `__all__`은 Java의 `package-info.java`보다는 "패키지의 공개 표면(facade)"에 가깝다. src 레이아웃은 Gradle의 `src/main/kotlin` ↔ `src/test/kotlin` 분리와 "테스트가 컴파일된 클래스패스(설치본)를 본다"는 점에서 비슷하다.

### Gaps
- PyPA 쪽에 마지막 수정일이 표시되지 않아 문서의 최신성을 날짜로 확인하지 못했다.
- `__init__.py`에 "무엇을 넣지 말아야 하는가"(무거운 import, 부작용 코드)를 공식 문서가 직접 말하는 문장은 찾지 못했다. 위 내용은 import 참조 문서의 "import 시 실행된다"에서 끌어낸 추론이다.
- `uv_build` 백엔드의 버전 상한(`<0.12`)과 uv CLI 0.12+ 사이의 호환 여부는 확인하지 못했다.
- PEP 420 원문과 파이썬 튜토리얼의 `__all__` 절은 직접 읽지 않았다(import 참조 문서와 PEP 8로 대신함).

## 2. import 규칙: 절대/상대 import, 순환 import, `TYPE_CHECKING`, 밑줄 이름

### Takeaway
PEP 8은 절대 import를 권하고 명시적 상대 import도 허용한다. Ruff의 TID252 기본값은 "부모 방향 상대 import(`from .. import`)만 금지"다. 순환 import는 "모듈 B가 아직 초기화 중인 모듈 A에서 이름을 꺼내려 할 때" 터지며, 표준 처방은 의존 방향을 한쪽으로 정리하는 것이고, 타입 힌트용 import는 `TYPE_CHECKING` 블록으로 뺀다. 파이썬 3.14부터 주석(annotation)이 지연 평가되어 이 처방이 더 쉬워졌다.

### Cited Findings
- PEP 8: import는 표준 라이브러리 → 서드파티 → 로컬 순으로 묶는다. "Absolute imports are recommended, as they are usually more readable and tend to be better behaved", "explicit relative imports are an acceptable alternative to absolute imports". 표준 라이브러리는 항상 절대 import — [공식] [PEP 8](https://peps.python.org/pep-0008/)
- Ruff TID252(relative-imports, flake8-tidy-imports 유래): 옵션 `lint.flake8-tidy-imports.ban-relative-imports`는 `"parents"`(기본값, 부모 모듈 이상으로 올라가는 상대 import만 금지)나 `"all"`(모든 상대 import 금지). 자동 수정은 "unsafe"로 표시된다(Ruff가 파일 위치로 추정한 경로와 런타임 패키지가 다를 수 있어서) — [공식] [Ruff TID252](https://docs.astral.sh/ruff/rules/relative-imports/), [Ruff 설정 ban-relative-imports](https://docs.astral.sh/ruff/settings/#lint_flake8-tidy-imports_ban-relative-imports) (로컬 `ruff 0.17.6 rule/config`로 확인)
- Ruff TID251(banned-api): `banned-api`에 `"모듈.이름".msg = "..."`로 특정 모듈/멤버 import를 금지한다. "this rule is only meant to flag accidental uses, and can be circumvented via `eval` or `importlib`" — [공식] [Ruff TID251](https://docs.astral.sh/ruff/rules/banned-api/)
- Ruff PLC0415(import-outside-top-level): 함수 안 import를 잡는다. 함수 안 import는 보통 "to avoid a circular dependency, to defer a costly module load, or to avoid loading a dependency" 때문이라고 설명한다. TID253(banned-module-level-imports)는 반대로 특정 무거운 모듈을 모듈 최상위에서 import하지 못하게 한다 — [공식] [Ruff PLC0415](https://docs.astral.sh/ruff/rules/import-outside-top-level/), [Ruff TID253](https://docs.astral.sh/ruff/rules/banned-module-level-imports/)
- 파이썬 FAQ의 순환 import 설명: `foo`가 `bar`를 import하고 `bar`가 `from foo import foo_var`를 하면, `foo`의 전역이 아직 비어 있어 실패한다. "Circular imports are fine where both modules use the "import <module>" form of import. They fail when the 2nd module wants to grab a name out of the first ("from module import name") and the import is at the top level." 처방 세 가지: (1) Guido — `from m import`를 피하고 `m.name`으로 참조, 코드를 함수 안에 둔다, (2) Jim Roskind — 모듈 안 순서를 정의 → import → 실행 코드로, (3) Matthias Urlichs — "restructuring your code so that the recursive import is not necessary in the first place." 함수 안으로 import를 옮기는 것은 순환을 피하거나 초기화 시간을 줄일 필요가 있을 때만 — [공식] [Python Programming FAQ](https://docs.python.org/3/faq/programming.html)
- Ruff TC001(typing-only-first-party-import): 타입 주석에만 쓰이는 1st-party import를 `if TYPE_CHECKING:` 블록으로 옮기라고 한다. 이유로 런타임 비용과 함께 "For first-party imports, they can also contribute to import cycles"를 든다. TC004는 반대로 런타임에 필요한데 `TYPE_CHECKING` 블록에만 있는 import를 잡는다(`NameError`) — [공식] [Ruff TC001](https://docs.astral.sh/ruff/rules/typing-only-first-party-import/), [Ruff TC004](https://docs.astral.sh/ruff/rules/runtime-import-in-type-checking-block/)
- TC001 설명에 "On Python 3.15 and later, lazy imports are also exempt"라는 문장과 `lazy` import 구문 언급이 있다(3.15의 지연 import) — [공식] 같은 쪽
- 파이썬 3.14(PEP 649/749): "annotations on functions, classes, and modules are no longer evaluated eagerly", "It is no longer necessary to enclose annotations in strings if they contain forward references." 단 `from __future__ import annotations`를 쓰면 예전 방식(문자열화)이 적용된다. `annotationlib.get_annotations(..., format=Format.VALUE)`로 평가하면 정의되지 않은 이름은 `NameError` — [공식] [What's New in Python 3.14](https://docs.python.org/3/whatsnew/3.14.html)
- PEP 8: "internal interfaces (packages, modules, classes, functions, attributes or other names) should still be prefixed with a single leading underscore" — [공식] [PEP 8](https://peps.python.org/pep-0008/)
- import-linter의 "private modules" 계약은 밑줄로 시작하는 모듈을 부모 패키지 바깥에서 import하지 못하게 한다(밑줄 관례를 검사로 바꿈) — [공식] [import-linter 문서](https://import-linter.readthedocs.io/en/stable/)

### Inferences
- simulator는 이미 절대 import만 쓰고(`from simulator.gametime import ...`), 의존 방향이 잎(`gametime`, `rng`, `messages`, `master`) → 중간(`orders`, `machine`, `sinks`) → `engine` → `cli`로 한 방향이다. 이 방향을 문서나 검사로 굳히면 Kotlin의 계층 규칙과 같은 효과를 낸다.
- 파이썬 3.14에서는 주석이 지연 평가되므로, `if TYPE_CHECKING:`으로 가져온 타입을 따옴표 없이 주석에 써도 정의 시점에 터지지 않는다. 다만 dataclass 등 런타임에 주석을 평가하는 라이브러리(Pydantic, FastAPI)는 실제 값이 필요하므로, agent(FastAPI)에서는 `TYPE_CHECKING`으로 뺀 타입이 런타임에 필요한지 따져야 한다(TC001 설명의 `runtime-evaluated-base-classes` 옵션이 이 경우를 위한 것).
- 순환을 없애는 "타입을 잎 모듈로 옮긴다"는 처방은 FAQ의 Urlichs 처방(구조를 바꿔 재귀 import가 필요 없게)의 구체적 형태다. Kotlin에서는 같은 모듈 안 순환 참조가 컴파일 문제가 아니지만 파이썬에서는 import 시점의 실행 순서 문제라는 점이 가장 큰 차이다.
- 밑줄 이름은 언어가 막지 않는 관례일 뿐이다(Kotlin의 `internal`/`private`과 달리 강제되지 않음). 강제하려면 import-linter의 private modules 계약 같은 도구가 필요하다.

### Gaps
- PEP 328 원문은 읽지 않았다(PEP 8과 Ruff 문서가 인용한 범위로 대신함).
- 파이썬 3.15의 지연 import(`lazy` 구문, PEP 번호)는 Ruff 문서의 언급만 봤고 PEP 원문과 확정 여부를 확인하지 못했다. 이 프로젝트는 3.14 고정이라 직접 영향은 없다.
- 3.14 What's New의 PEP 649 이식 안내 절(`TYPE_CHECKING`과의 관계)은 페이지가 길어 직접 읽지 못했다.

## 3. 평평한 모듈 묶음을 하위 패키지로 나눌 때

### Takeaway
몇 개의 모듈이나 몇 줄에서 나눠야 한다는 공식 기준이나 합의된 숫자는 찾지 못했다. 찾은 의견들은 "크기보다 독립적으로 쓸 수 있는 개념의 경계가 있을 때 나눈다"로 모이고, 숫자(1,000줄, 3,000줄 등)는 개인 의견으로 서로 다르다.

### Cited Findings
- 2010 python-dev 토론: 큰 모듈을 나누는 것은 나뉜 조각을 독립적으로 쓸 수 있을 때만 도움이 되며, 그런 이점 없이 나누면 하나의 큰 이름공간을 여러 파일에 흩을 뿐이라는 의견. 같은 토론에서 핵심 개발자가 `decimal` 모듈을 한 파일로 두자고 요청함 — [커뮤니티] [python-dev, On breaking modules into packages](https://mail.python.org/pipermail/python-dev/2010-October/104920.html), [같은 스레드](https://www.python.org/pipermail/python-dev/2010-October/104897.html)
- 2016 python-list: 500줄 미만의 패키지는 모듈 하나로 펴기 쉽다는 판단, 그리고 몇천 줄짜리 모듈을 "그저 나누기 위해" 여러 모듈로 쪼개는 것에 대한 비판 — [커뮤니티] [python-list, Best Practices for Internal Package Structure](https://www.python.org/pipermail/python-list/2016-April/857226.html)
- 2010 python-list: "1,000줄을 거의 넘기지 않는다"는 의견과 "3000줄은 내가 원하는 것보다 많다"는 의견이 함께 나옴 — [커뮤니티] [python-list, how big should a single module grow?](https://www.python.org/pipermail/python-list/2010-July/731869.html)
- 최상위 패키지를 import해도 하위 패키지나 하위 모듈이 자동으로 로드되지 않는다(하위 패키지는 이름공간 정리 수단) — [저자/책] [The Quick Python Book 4판 18장 미리보기](https://www.manning.com/preview/the-quick-python-book-fourth-edition/chapter-18)
- import-linter의 layers 계약은 `containers` 옵션으로 "각 컨테이너가 자기 계층 구조를 갖는" 하위 패키지 구조를 검사할 수 있다(하위 패키지로 나눈 뒤 규칙을 거는 방법) — [공식] [import-linter, Layers](https://import-linter.readthedocs.io/en/stable/contract_types/layers/)

### Inferences
- simulator(9개 모듈, 1,320줄, 가장 큰 파일 481줄)는 위 커뮤니티 의견의 어느 숫자 기준으로도 "크다"에 들지 않는다. 나눌지의 판단 근거는 줄 수보다 "같이 바뀌는 것끼리 묶이는가", "외부(core와의 MQTT 계약, 정답지)와 맞닿는 부분과 내부 상태 머신이 분리되는가" 같은 경계가 될 것이다.
- 하위 패키지로 나누면 import 경로가 길어지고 `__init__.py`가 늘어난다. 나누지 않고도 import-linter의 layers 계약으로 평평한 모듈 사이의 방향(예: `cli` > `engine` > `machine` > `gametime`)을 검사할 수 있으므로, "나누기"와 "방향 강제"는 별개의 결정으로 다룰 수 있다.

### Gaps
- 하위 패키지 분할에 대한 공식 문서(PyPA, 파이썬 문서)의 기준은 찾지 못했다. 위 숫자들은 모두 개인 의견이며 출처마다 다르다.
- Hynek이나 다른 저자의 "애플리케이션 내부 구조" 글은 이번에 찾지 못했다.

## 4. uv 프로젝트와 uv 워크스페이스

### Takeaway
uv 워크스페이스는 여러 패키지가 잠금 파일 하나(`uv.lock`)와 `requires-python` 하나를 공유하는 구조이고, 공식 문서는 "멤버의 요구 사항이 충돌하면 맞지 않는다"고 명시한다. 서로 import하지 않는 독립 파트라면 각자 프로젝트로 두고, 필요하면 `path` 의존으로 잇는 방법이 공식 대안이다.

### Cited Findings
- 워크스페이스는 "a collection of one or more packages, called workspace members, that are managed together"이고, 각 멤버는 자기 `pyproject.toml`을 갖지만 "the workspace shares a single lockfile, ensuring that the workspace operates with a consistent set of dependencies." — [공식] [uv, Workspaces](https://docs.astral.sh/uv/concepts/projects/workspaces/)
- 루트 `pyproject.toml`의 `[tool.uv.workspace]`에 `members`(필수)와 `exclude`(선택)를 glob으로 적는다. 루트도 멤버다. 멤버끼리의 의존은 `tool.uv.sources`에 `workspace = true`로 적는다 — [공식] 같은 쪽
- 쓸 때: 서로 엮인 패키지(핵심 라이브러리 + CLI, 라이브러리 + 플러그인). 쓰지 않을 때: "Workspaces are not suited for cases in which members have conflicting requirements." — [공식] 같은 쪽
- 워크스페이스는 "enforce a single `requires-python` for the entire workspace"(모든 멤버 값의 교집합) — [공식] 같은 쪽
- 대안: 각 패키지를 독립 프로젝트로 두고 `tool.uv.sources`의 `path`로 잇는다. 해석(resolution)과 가상환경을 더 세밀하게 다룰 수 있지만 `uv run --package`는 못 쓴다 — [공식] 같은 쪽
- 저장소 루트에는 현재 `pyproject.toml`이 없고 `agent/`에는 `README.md`만 있다 — [로컬]

### Inferences
- simulator는 numpy·pyyaml만, agent는 FastAPI·LangGraph·AWS SDK 등을 쓸 예정이고 두 파트는 서로 import하지 않는다(MQTT/MCP로만 core와 통신). 이런 경우 워크스페이스의 이점(멤버 간 import, 한 번의 잠금)은 작고, 단점(한쪽의 의존성 올림이 다른 쪽 잠금에 영향, `requires-python` 공유)이 생긴다. 공식 문서 기준으로는 "독립 프로젝트 두 개"가 더 자연스러워 보인다.
- 두 파트가 공유 코드(예: 메시지 형식의 타입)를 갖고 싶어질 때가 워크스페이스나 `path` 의존을 다시 볼 시점이다. 다만 이 저장소의 규칙상 계약은 `ontology/contracts.md`와 양쪽 동시 수정으로 관리하므로, 공유 파이썬 패키지는 계약을 코드로 묶는 또 하나의 선택지가 된다.
- Kotlin 대응: 워크스페이스 ≈ Gradle 멀티 프로젝트 빌드(`settings.gradle.kts`의 `include`) + 하나의 의존성 잠금, 멤버 간 `workspace = true` ≈ `implementation(project(":lib"))`. 독립 프로젝트 ≈ 저장소만 같은 별개의 Gradle 빌드 두 개.

### Gaps
- 워크스페이스에서 멤버마다 다른 의존성 그룹(dev)과 CI 캐시를 어떻게 나누는지의 실무 사례는 조사하지 않았다.

## 5. 테스트 배치: pytest, conftest, 마커, Hypothesis 프로필

### Takeaway
pytest는 테스트를 `src/` 밖의 `tests/`에 두는 것을 기본 배치로 설명하고, 새 프로젝트에 `importlib` import 모드를 권하지만 기본값은 계속 `prepend`다. `importlib` 모드에서는 테스트 모듈끼리 import할 수 없어서 지금 simulator의 `from helpers import kst` 방식과 충돌한다. 느린 테스트는 마커로 등록해 `-m "not slow"`로 빼는 것이 공식 예시이고, Hypothesis는 `CI` 환경 변수가 있으면 `ci` 프로필을 자동으로 켠다.

### Cited Findings
- 테스트를 애플리케이션 코드 밖(`src/` 옆의 `tests/`)에 두면 설치본(`pip install .`)이나 editable 설치로 테스트할 수 있다. 패키지 안에 두는 배치(`mypkg/tests/`)도 가능하며 `pytest --pyargs mypkg`로 돌린다 — [공식] [pytest, Good Integration Practices](https://docs.pytest.org/en/stable/explanation/goodpractices.html)
- import 모드: `prepend`(기본) — 각 모듈의 디렉터리를 `sys.path` 앞에 넣는다. `append` — 뒤에 넣는다. `importlib` — "uses more fine control mechanisms provided by importlib to import test modules, without changing sys.path"(6.0에서 추가) — [공식] [pytest, import mechanisms and sys.path](https://docs.pytest.org/en/stable/explanation/pythonpath.html)
- goodpractices는 `importlib`을 새 프로젝트에 권한다. 그러나 pythonpath 문서는 `importlib`을 기본으로 만들 계획을 접었고 "the default will remain prepend for the foreseeable future"라고 한다. pytest 9.0.0 변경 기록에도 import 모드 기본값 변경은 없다 — [공식] [goodpractices](https://docs.pytest.org/en/stable/explanation/goodpractices.html), [pythonpath](https://docs.pytest.org/en/stable/explanation/pythonpath.html), [changelog](https://docs.pytest.org/en/stable/changelog.html)
- `prepend` 모드에서 `__init__.py`가 없는 테스트 디렉터리: 테스트 파일의 디렉터리를 `sys.path`에 넣고 파일을 최상위 모듈로 import하므로 테스트 파일 이름이 전체에서 유일해야 한다. `__init__.py`를 넣으면 `tests.core.test_core`처럼 전체 이름이 생기고 같은 파일 이름이 허용되지만, 저장소 루트가 `sys.path`에 들어가 설치하지 않은 패키지가 import될 수 있다(그래서 src 레이아웃과 함께 쓰라는 것) — [공식] 같은 두 쪽
- `importlib` 모드에서는 "test modules can't import each other"이므로 공유 테스트 도구는 애플리케이션 코드 쪽에 두고, 픽스처는 `conftest.py`에 두라고 한다 — [공식] [pytest, pythonpath](https://docs.pytest.org/en/stable/explanation/pythonpath.html)
- `conftest.py`는 "a means of providing fixtures for an entire directory." 하위 디렉터리마다 자기 `conftest.py`를 둘 수 있고 위쪽 것에 더해진다. 테스트는 위로만 찾는다: "Tests are allowed to search upward ... but can never go down." 가까운 것이 먼 것을 덮어쓴다. 픽스처 범위는 `function`, `class`, `module`, `package`, `session` — [공식] [pytest, Fixtures reference](https://docs.pytest.org/en/stable/reference/fixtures.html)
- 마커 등록과 제외: `markers = ["slow: marks tests as slow (deselect with '-m \"not slow\"')"]`. 등록하지 않은 마커는 경고이고 `--strict-markers`(또는 `strict_markers = true`)면 오류 — [공식] [pytest, How to mark](https://docs.pytest.org/en/stable/how-to/mark.html)
- pytest 9.0.0(2025-11-05): `strict = true`가 `strict_config`, `strict_markers`, `strict_parametrization_ids`, `strict_xfail`을 한꺼번에 켠다(새 엄격 옵션이 계속 더해지므로 pytest 버전을 고정할 때만 권장). `pyproject.toml`의 `[tool.pytest]` 표를 TOML 자료형 그대로 읽는다(`[tool.pytest.ini_options]`도 되지만 둘을 함께 쓸 수 없음). `subtests` 픽스처 추가(실험적) — [공식] [pytest changelog](https://docs.pytest.org/en/stable/changelog.html)
- pytest 9.1.0(2026-06-13): `pytest.register_fixture()`, `--max-warnings`, 3.15 지원. 9.2.0(2026-10-27): `parametrize` 인자를 키워드 전용으로(호환 깨짐), assertion rewrite 캐시를 소스 해시 기반으로 — [공식] 같은 쪽. PyPI 최신은 9.2.0(2026-10-27) — [공식] [PyPI pytest](https://pypi.org/project/pytest/)
- Hypothesis 프로필: `settings.register_profile(name, parent=None, **kwargs)`, `settings.load_profile(name)`, `settings.get_profile(name)`. "By default, the default profile is active." "If the CI environment variable is set to any value, the ci profile is active by default." 벤더별 CI 환경 변수도 자동 감지 — [공식] [Hypothesis API reference](https://hypothesis.readthedocs.io/en/latest/reference/api.html)
- 내장 `default` 프로필: `max_examples=100`, `derandomize=False`, `deadline=200ms`, 예제 DB는 `.hypothesis/examples`. 내장 `ci` 프로필: `derandomize=True`, `deadline=None`, `database=None`, `print_blob=True`, `suppress_health_check=[HealthCheck.too_slow]`. CI에서 더 많이 돌리려면 `settings.register_profile("ci", settings.get_profile("ci"), max_examples=1000)`처럼 다시 등록한다 — [공식] 같은 쪽
- Hypothesis 최신 6.170.27(2026-11-30) — [공식] [PyPI hypothesis](https://pypi.org/project/hypothesis/)
- 현재 simulator: `tests/test_properties.py`에 `PROPERTY = settings(max_examples=20, deadline=None, suppress_health_check=[HealthCheck.too_slow])`가 파일 안에 박혀 있고, 마커는 쓰지 않으며, `pyproject.toml`은 `[tool.pytest.ini_options] testpaths=["tests"], addopts="-q"`다 — [로컬] `simulator/tests/test_properties.py`, `simulator/pyproject.toml`

### Inferences
- 지금 simulator는 `prepend` 모드 + `tests/`에 `__init__.py` 없음 → pytest가 `tests/`를 `sys.path`에 넣기 때문에 `from helpers import kst`가 동작한다. `importlib` 모드로 바꾸면 이 import가 깨진다. 선택지는 (a) `prepend` 유지, (b) `tests/`를 패키지로 만들고(`__init__.py`) `from tests.helpers import ...`, (c) 도우미를 `conftest.py`의 픽스처로 옮김 중 하나다. pytest 문서는 (c)와 "공유 도구는 애플리케이션 코드 쪽"을 권한다.
- 30일짜리 통계 시험처럼 느린 테스트는 (1) 마커(`@pytest.mark.slow` + `-m "not slow"`)로 빼거나 (2) 디렉터리(`tests/unit`, `tests/statistics`)로 나눠 경로로 고를 수 있다. 공식 문서가 예시로 보여 주는 것은 마커 쪽이다. 디렉터리 분리는 `conftest.py`를 디렉터리별로 둘 수 있다는 이점이 있고, 둘을 함께 써도 된다(디렉터리별 `conftest.py`에서 `pytest_collection_modifyitems`로 마커를 자동으로 붙이는 방식은 흔하지만 이번에 공식 예시를 확인하지는 않음).
- 파일에 박힌 Hypothesis 설정은 프로필로 옮기면 로컬(빠름)과 CI(많이, 결정적)를 나눌 수 있다. 내장 `ci` 프로필이 이미 `derandomize=True`라서 CI의 재현성이 기본으로 확보된다. 이 프로젝트의 "시드 고정, 재현 가능" 원칙과 맞물린다.
- Kotlin 대응: `conftest.py` ≈ JUnit 5 Extension + Spring의 `@TestConfiguration`을 디렉터리 단위로 자동 적용하는 것(상속 없이 이름으로 주입). 픽스처 범위 `session` ≈ Spring 테스트 컨텍스트 캐시. 마커 + `-m` ≈ JUnit `@Tag("slow")` + Gradle `useJUnitPlatform { excludeTags("slow") }`. Hypothesis 프로필 ≈ jqwik/Kotest 속성 테스트의 전역 설정(tries 수 등).

### Gaps
- `HYPOTHESIS_PROFILE` 같은 환경 변수나 pytest의 `--hypothesis-profile` 옵션은 읽은 API 쪽에 나오지 않았다(페이지 뒤쪽 3만 자는 읽지 못함). 존재한다고 기억하지만 이번에 공식 문서로 확인하지 못했다.
- 단위/통합/속성 테스트를 디렉터리로 나누는 것과 마커로 나누는 것을 비교한 공식 권고는 찾지 못했다.

## 6. 구조를 지키는 도구(ArchUnit의 파이썬 대응), Ruff 규칙, 타입 검사기

### Takeaway
파이썬에서 ArchUnit에 가장 가까운 도구는 import-linter(2.17, 2026-11-18)이고, `pyproject.toml`에 계층·금지·독립·순환 금지 계약을 적는 방식이다. tach는 별이 가장 많지만 Beta 분류이고 10월 이후 릴리스가 없으며, pytestarch는 ArchUnit처럼 pytest 테스트 코드로 규칙을 쓰고, deply는 클래스 단위 계층을 YAML/`pyproject`로 정의한다. 타입 검사기는 2026-12-01에 Astral의 ty가 1.0(안정)을 냈고, Pyrefly(1.5.1)도 안정 상태이며, mypy(2.4.1)와 pyright가 기존 선택지다.

### Cited Findings
**import-linter**
- 버전 2.17(2026-11-18), `requires_python >=3.11`. 최근 릴리스: 2.16(11-06), 2.15(09-04), 2.14(08-28), 2.13(07-03), 2.12(06-23) — [공식] [PyPI import-linter](https://pypi.org/project/import-linter/). GitHub 별 1,281, 최근 푸시 2026-12-01 — [공식] [seddonym/import-linter](https://github.com/seddonym/import-linter)
- import 그래프는 grimp(3.20, 2026-11-13)로 만든다 — [공식] [PyPI grimp](https://pypi.org/project/grimp/)
- 계약 종류: forbidden(한 묶음이 다른 묶음을 import 금지), protected(허용 목록만 직접 import), layers(계층), independence(서로 의존 금지), private modules(밑줄 모듈을 부모 밖에서 import 금지), acyclic siblings(형제 사이 순환 금지), 사용자 정의 계약. CLI는 `lint-imports`, 브라우저 UI도 있다 — [공식] [import-linter 문서](https://import-linter.readthedocs.io/en/stable/)
- 설정: `[tool.importlinter] root_package = "mypackage"`(여러 개면 `root_packages`), 선택 옵션 `include_external_packages`, `exclude_type_checking_imports`. 계약은 `[[tool.importlinter.contracts]] name=..., type=...`. 설정 파일은 현재 디렉터리의 `setup.cfg`, `.importlinter`, `pyproject.toml` 순으로 찾는다 — [공식] [import-linter, Configure](https://import-linter.readthedocs.io/en/stable/get_started/configure/)
- layers 계약: "higher layers may depend on lower layers, but not the other way around." 간접 import(다른 모듈을 거친 사슬)도 검사한다. `|`로 묶은 형제는 서로 독립, `:`로 묶으면 서로 의존 허용(한 줄에 섞으면 안 됨). `containers`로 하위 패키지마다 같은 계층 구조를 적용, `exhaustive = true`면 선언되지 않은 모듈이 있을 때 실패(containers가 있을 때만) — [공식] [import-linter, Layers](https://import-linter.readthedocs.io/en/stable/contract_types/layers/)
  ```toml
  [[tool.importlinter.contracts]]
  type = "layers"
  layers = ["mypackage.high", "mypackage.medium", "mypackage.low"]
  ```
- acyclic siblings: "forbids dependency cycles between siblings." `ancestors`(필수), `depth`(기본 10), `skip_descendants`, `ignore_imports` — [공식] [import-linter, Acyclic siblings](https://import-linter.readthedocs.io/en/stable/contract_types/acyclic_siblings/)

**tach**
- 0.35.3(2026-10-06), PyPI 분류 "Development Status :: 4 - Beta", 첫 릴리스 2024-04-29. Rust로 작성. 선언된 의존만 import, 모듈 간 호출은 공개 인터페이스로, 의존 그래프 순환 금지를 강제하고 `tach.toml`의 `depends_on`으로 설정. `tach show --web`으로 그래프 시각화 — [공식] [PyPI tach](https://pypi.org/project/tach/), [gauge-sh/tach](https://github.com/gauge-sh/tach)
- GitHub 별 2,883, 보관(archived) 아님, 최근 커밋 2026-10-29(문서·CI 수정), 마지막 버전 커밋 2026-10-06. README에 유지보수 중단 공지는 없다 — [공식] 같은 저장소(`gh api`로 확인)

**pytestarch**
- 5.1.1(2026-11-08), 요약 "Test framework for software architecture based on imports between modules", ArchUnit에서 영감. 별 180 — [공식] [PyPI pytestarch](https://pypi.org/project/pytestarch/), [zyskarch/pytestarch](https://github.com/zyskarch/pytestarch)
- 규칙을 pytest 테스트 코드로 쓴다: `Rule().modules_that().are_named("project.src.moduleB").should_not().be_imported_by_modules_that().are_sub_modules_of("project.src.moduleA")`, 그리고 `rule.assert_applies(evaluable)` — [공식] 같은 저장소 README

**deply**
- 1.3.3(2026-11-17), 별 173. 클래스 단위로 계층을 정의하고 규칙을 건다. 설정은 `deply.yaml` 또는 v1.3.2부터 `[tool.deply]`(pyproject). `deply init --preset fastapi` 같은 프리셋(`layered`, `django`, `fastapi`, `flask`) 제공, Mermaid로 시각화 — [공식] [PyPI deply](https://pypi.org/project/deply/), [Vashkatsi/deply README](https://github.com/Vashkatsi/deply)

**Ruff(구조 관련)**
- Ruff 0.17.6(2026-11-19)이 최신이고 simulator가 고정한 버전과 같다 — [공식] [PyPI ruff](https://pypi.org/project/ruff/)
- 구조에 닿는 규칙: TID251(금지 API), TID252(상대 import, 기본 `"parents"`), TID253(모듈 최상위 import 금지 목록), PLC0415(함수 안 import), TC001~TC004(타입 전용 import를 `TYPE_CHECKING`으로), INP001(`__init__.py` 없는 패키지) — 각 출처는 2번 절과 1번 절 참조. simulator의 현재 `select`는 `["E", "F", "I", "B", "UP"]`라 이 규칙들은 모두 꺼져 있다 — [로컬] `simulator/pyproject.toml`
- TID251은 "accidental uses"를 잡는 용도이며 `importlib`로 우회 가능하다 — [공식] [Ruff TID251](https://docs.astral.sh/ruff/rules/banned-api/)

**타입 검사기**
- ty 1.0.0(2026-12-01): "This is the first stable release of ty ... We're now ready to recommend ty for production use to all users." 릴리스 노트 주장: 18개 벤치마크 중 16개에서 가장 빠름(Pyrefly보다 1.46배, Zuban보다 3.56배), 타입 명세 적합성 시험(conformance suite) 통과율 95%(Beta 때 29%) 대 mypy 57%. Pydantic·Django·attrs·pytest 내장 지원, `--fix`, `--add-ignore`, 진단 기준선(baseline, preview) — [공식] [ty 1.0.0 릴리스](https://github.com/astral-sh/ty/releases/tag/1.0.0), [Astral 블로그 ty 1.0 (2026-12-01)](https://astral.sh/blog/ty-1.0)
- 블로그: 적합성 시험은 "an imperfect proxy for real-world correctness". 주석 없는 함수의 반환 타입 추론은 선택(기본은 Unknown으로 취급). "gradual and set-theoretic typing" 접근. Pyright·Pyrefly의 적합성 숫자는 제시하지 않음 — [공식, 제작사 주장] [Astral 블로그](https://astral.sh/blog/ty-1.0)
- ty는 2025-12-16에 Beta로 공개되었고 0.0.x 버전을 이어 오다 1.0이 되었다(조사 시점에 1.0은 나온 지 하루) — [커뮤니티] [Simon Willison, 2025-12-16](https://simonwillison.net/2025/Dec/16/ty/); [공식] [PyPI ty](https://pypi.org/project/ty/)
- Pyrefly(Meta) 1.5.1(2026-11-30), "Production/Stable", 첫 릴리스 2025-02-19 — [공식] [PyPI pyrefly](https://pypi.org/project/pyrefly/), [pyrefly 1.0.0 릴리스](https://github.com/facebook/pyrefly/releases/tag/1.0.0)
- mypy 2.4.1(2026-10-28), pyright 1.1.414(2026-09-10, PyPI 래퍼), basedpyright 1.40.2(2026-10-04) — [공식] [PyPI mypy](https://pypi.org/project/mypy/), [PyPI pyright](https://pypi.org/project/pyright/), [PyPI basedpyright](https://pypi.org/project/basedpyright/)

### Inferences
- 성숙도와 쓰임새: import-linter는 2.x에서 꾸준히 릴리스되고 계약 종류가 가장 넓으며 `pyproject.toml` 하나로 끝나서, "ArchUnit처럼 계층 규칙을 CI에서 깬다"는 목적에 가장 직접적이다. pytestarch는 문법이 ArchUnit과 가장 닮아 Kotlin 개발자에게 읽기 쉽지만 사용자 수(별)가 작다. tach는 모듈 경계+공개 인터페이스까지 다루는 대신 Beta이고 최근 기능 개발이 뜸하다. deply는 클래스 단위라 FastAPI 앱(agent)의 계층(router/service/repository)에 맞지만 역시 작다. 별 수는 채택의 대략적 대리 지표일 뿐이다.
- simulator처럼 평평한 모듈 9개라면 import-linter의 layers 계약 하나(`cli` > `engine` > `machine | orders | sinks` > `master | gametime | rng | messages` 식)로 현재의 의존 방향을 그대로 굳힐 수 있다(실제 층 배치는 결정 사항이므로 여기선 예시일 뿐). Ruff TID252(`"all"`)와 함께 쓰면 "절대 import만, 한 방향만"을 기계로 검사하게 된다.
- 타입 검사기 고르기의 트레이드오프: ty는 같은 회사의 uv·ruff와 묶여 설치·설정이 단순하고 빠르지만 1.0이 나온 지 하루라서 실전 사례가 적고, 수치는 제작사 자체 측정이다. mypy는 가장 오래되고 자료가 많지만 적합성 수치가 낮다(ty 측 수치). Pyright/basedpyright는 VS Code(Pylance)와 같은 엔진이다. 작은 프로젝트라면 "에디터에서 보는 검사기와 CI의 검사기를 같게" 맞추는 것이 실무적 기준이 될 수 있다. 이 저장소의 "버전을 공식 문서로 확인하고 고정" 규칙과 맞추려면 어느 것이든 정확한 버전을 `dev` 그룹에 고정한다.
- Kotlin 대응: import-linter/pytestarch ≈ ArchUnit(또는 Konsist), Ruff TID251 ≈ Detekt의 `ForbiddenImport`, 타입 검사기 ≈ 컴파일러의 타입 검사(파이썬은 런타임이 타입을 보지 않으므로 별도 도구가 필요하다는 점이 가장 큰 차이).

### Gaps
- tach의 유지보수 상태: 2025년쯤 제작사(Gauge)가 방향을 바꿨다는 기억이 있으나 README와 저장소에서 공지를 찾지 못했다. 확인된 사실은 "보관되지 않음, Beta, 2026-10 이후 릴리스 없음"뿐이다.
- 각 도구의 실제 채택 규모(다운로드 수, 사용 기업)는 조사하지 않았다.
- ty와 Pyright/Pyrefly의 적합성 비교 숫자는 독립 출처로 확인하지 못했다. "Astral이 OpenAI에 합류" 관련 헤드라인을 검색 결과에서 봤으나 원문을 읽지 않아 확인하지 못했다(블로그에 OpenAI 내부 이전 사례가 언급됨).
- import-linter의 forbidden/independence 계약의 TOML 예시는 직접 읽지 않았다(layers와 acyclic siblings만 확인).

## 7. Kotlin/Gradle/Spring 개념과의 대응표

### Takeaway
대부분의 개념에 Kotlin 쪽 짝이 있지만, 파이썬은 "import가 곧 코드 실행"이고 "접근 제어가 관례"라는 두 가지가 근본적으로 다르다. 그래서 Kotlin에서 컴파일러가 해 주던 것(순환 감지 불필요, `internal` 강제, 타입 검사)을 파이썬에서는 별도 도구(import-linter, Ruff, 타입 검사기)로 채운다.

### Cited Findings
- 패키지 import 시 `__init__.py`가 실행된다 — [공식] [The import system](https://docs.python.org/3/reference/import.html)
- 순환 import는 import 시점의 실행 순서 때문에 실패한다 — [공식] [Programming FAQ](https://docs.python.org/3/faq/programming.html)
- 밑줄은 관례이며 PEP 8이 권하는 표시일 뿐이다 — [공식] [PEP 8](https://peps.python.org/pep-0008/)
- pytestarch는 ArchUnit에서 영감을 받았다고 스스로 밝힌다 — [공식] [pytestarch README](https://github.com/zyskarch/pytestarch)
- 워크스페이스는 잠금 파일 하나를 공유한다 — [공식] [uv Workspaces](https://docs.astral.sh/uv/concepts/projects/workspaces/)

### Inferences
아래 대응은 위 출처들을 바탕으로 한 정리이며, 대응이 정확하지 않은 곳은 "차이"에 적었다.

| 파이썬 | Kotlin/Gradle/Spring | 차이 |
| --- | --- | --- |
| 모듈(`.py` 파일) | Kotlin 파일(최상위 선언) | 파이썬 모듈은 런타임 객체이고 import 시 위에서 아래로 실행된다 |
| 패키지(디렉터리 + `__init__.py`) | `package` | Kotlin은 디렉터리와 느슨, 초기화 코드 없음 |
| `__init__.py`의 재수출 + `__all__` | 패키지의 공개 facade, `package-info.java` | 파이썬은 import 시 실행되어 비용·순환의 원인이 될 수 있다 |
| `_name`, `_module` | `private`/`internal` | 파이썬은 강제되지 않음(import-linter private modules로 강제 가능) |
| `pyproject.toml` | `build.gradle.kts` | 빌드 백엔드(`uv_build`)를 따로 고른다 |
| `uv.lock` | Gradle dependency locking / version catalog | 워크스페이스면 하나를 공유 |
| uv 워크스페이스 | Gradle 멀티 프로젝트(`include`) | `requires-python`도 하나로 묶인다 |
| editable 설치 | IDE/Gradle이 `project(":x")` 출력 디렉터리를 클래스패스에 올림 | src 레이아웃이면 설치 없이는 import 불가 |
| `src/` 와 `tests/` 분리 | `src/main/kotlin`, `src/test/kotlin` | 파이썬 테스트는 설치본이나 `sys.path` 조작으로 코드를 본다 |
| `conftest.py` + 픽스처 | JUnit 5 Extension, `@TestConfiguration`, 테스트 기반 클래스 | 디렉터리 단위로 자동 적용, 이름으로 주입 |
| 픽스처 `scope="session"` | Spring 테스트 컨텍스트 캐시 | |
| `@pytest.mark.slow` + `-m "not slow"` | `@Tag("slow")` + Gradle `excludeTags` | |
| Hypothesis 프로필 | jqwik/Kotest 속성 테스트 전역 설정 | `CI` 환경 변수로 자동 전환 |
| import-linter / pytestarch | ArchUnit / Konsist | import 그래프만 본다(호출·상속은 안 봄. deply는 클래스 단위) |
| Ruff TID251/TID252 | Detekt `ForbiddenImport` 등 | |
| ty / mypy / pyright / Pyrefly | Kotlin 컴파일러의 타입 검사 | 파이썬 런타임은 타입을 검사하지 않는다 |

### Gaps
- 위 표는 공식 대응 문서가 아니라 정리한 비교다. 특히 "import-linter는 import 그래프만 본다"는 그 도구의 설명(import 사이의 제약)에서 끌어낸 것이며, 호출 관계 검사를 하지 않는다는 공식 문장을 따로 확인하지는 않았다.
