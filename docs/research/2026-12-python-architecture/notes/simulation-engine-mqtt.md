# Python 이산 사건 시뮬레이터의 구조와 MQTT 입출력 붙이기 (2026-12 조사)

조사일: 2026-12-02. 버전은 같은 날 PyPI JSON API(`https://pypi.org/pypi/<이름>/json`)로 확인했다. 출처마다 [공식 문서] / [논문·잘 알려진 프로젝트] / [커뮤니티 글]로 표시한다.

현재 코드의 기준점(저장소에서 직접 읽음): `simulator/src/simulator/`는 평평한 모듈 9개, 합계 약 1,320줄(`machine.py` 481, `engine.py` 319가 가장 큼). `rng.py`는 `SeedSequence(seed).spawn(count)`로 설비마다 `Generator(PCG64(child))`를 만들고 `bit_generator.state`를 16진 글자로 JSON에 담는다. `engine.py`는 힙 없이 매번 가장 이른 일을 찾고 같은 시각은 (시각, 종류 순서, 설비 순번)으로 줄 세운다. `sinks.py`에는 `Sink` Protocol(`write(messages, answers)`)과 메모리·JSONL 구현이 있다.

## 1. 기존 시뮬레이션 라이브러리는 모델, 엔진, 난수, 출력을 어떻게 나누는가

### Takeaway
SimPy는 생성기(generator) 기반 프로세스 + `Environment`(시계와 사건 대기열)로 나누고, Mesa 3.x는 `Model`이 난수(`rng`, numpy Generator)와 사건 일정(`schedule_event`, `run_until`)을 함께 쥐는 구조다. 생성기 기반 프로세스는 pickle할 수 없어 SimPy 시뮬레이션을 중간에 저장하거나 복제할 수 없고, 대안은 상태를 명시적 속성으로 두고 직접 저장하는 것이다.

### Cited Findings
- 버전(2026-12-02 PyPI): SimPy 4.1.2 (2026-05-24 업로드, Python>=3.8), Mesa 3.5.4 (2026-11-26, >=3.12), salabim 26.0.9 (2026-11-03, >=3.7), ciw 3.2.7 (2025-12-05), desimpy 0.48.0 (2024-11-26, 2년 가까이 새 릴리스 없음) — [PyPI simpy](https://pypi.org/project/simpy/), [PyPI mesa](https://pypi.org/project/Mesa/), [PyPI salabim](https://pypi.org/project/salabim/), [PyPI ciw](https://pypi.org/project/ciw/), [PyPI desimpy](https://pypi.org/project/desimpy/) [공식 배포처]
- Mesa 3.x `Model` 생성자는 `rng`를 받고 "Accepts any value accepted by numpy.random.default_rng()"라고 적는다. `self.random`은 "a seeded python.random number generator", `self.rng`는 "a seeded numpy.random.Generator"다. 이 쪽(latest)에는 `seed` 매개변수가 보이지 않는다 — [Mesa Model API](https://mesa.readthedocs.io/latest/apis/model.html) [공식 문서]
- Mesa 3.x `Model`에는 이산 사건 일정 API가 있다: `schedule_event(function, *, at, after, priority)`("Schedule a one-off event"), `schedule_recurring(...)`(멈춤·재개·취소 가능한 `EventGenerator` 반환), `run_for(duration)`, `run_until(end_time)`("If model.time is larger than end_time, the method returns directly") — [Mesa Model API](https://mesa.readthedocs.io/latest/apis/model.html) [공식 문서]
- Mesa의 `Model.agents`는 모든 에이전트를 담은 `AgentSet`이고 "Do not modify this AgentSet directly"라고 경고한다 — [Mesa Model API](https://mesa.readthedocs.io/latest/apis/model.html) [공식 문서]
- SimPy 메일링 리스트(2021-03-17)에서 시뮬레이션 저장을 묻자 "Python generators are not pickle-able"라는 답이 나왔고, 유일한 대안으로 시드를 고정해 처음부터 다시 돌리는 방법과 짧은 실행 여러 개로 나누는 방법이 제시됐다. 메인테이너의 답은 없었다 — [python-simpy: Saving the Simulation for Running It Later](https://groups.google.com/g/python-simpy/c/0xkrvORZyio) [커뮤니티 글]
- 다른 SimPy 포럼 글에서도 Environment나 Process를 복사하는 것은 생성기에 기대므로 불가능하다고 하고, 프로세스 상태를 인스턴스 속성으로 두고 직접 되살리는 방법이 제안됐다 — [python-simpy: Environment Snapshotting](https://groups.google.com/g/python-simpy/c/2BUnpxDWbO4) [커뮤니티 글]
- SerializableSimpy는 SimPy API를 생성기가 아닌 코루틴 객체로 다시 구현해 상태를 직렬화할 수 있게 한 별도 프로젝트이고, README에 `pickle.dump(env, f)`가 생성기 때문에 `TypeError`로 실패하는 예를 싣는다 — [PyPI serializable-simpy](https://pypi.org/project/serializable-simpy/) [커뮤니티 프로젝트]

### Inferences
- 현재 엔진(생성기 없이 설비마다 상태 머신 + "다음 일 시각"을 계산)은 SimPy 방식이 아니라 Mesa의 `schedule_event`/`run_until`과 비슷한 모양이고, SimPy가 구조적으로 못하는 스냅숏·복원을 할 수 있는 쪽을 이미 택한 것이다. `advance_to(until)`는 Mesa의 `run_until`과 의미가 같다.
- SimPy로 옮기면 코드가 짧아질 수는 있지만 "차례를 어떻게 잘라도, 스냅숏을 거쳐도 같은 출력"이라는 요구는 생성기의 pickle 불가 때문에 다시 맞추기 어렵다.
- Mesa는 에이전트 기반(공간, 다수 에이전트, 데이터 수집) 쪽에 무게가 있어 설비 20대의 결정적 상태 머신에는 넘치는 의존성이다. 참고할 것은 난수를 모델이 하나 쥐는 방식과 `run_until` 의미 정도다.

### Gaps
- salabim, ciw, desimpy의 구조(난수 처리, 스냅숏 가능 여부)는 공식 문서를 열어 보지 못해 버전 외의 사실은 없다. ciw가 `ciw.seed()`로 전역 시드를 쓴다는 것은 기억이고 이번에 확인하지 않았다.
- Mesa의 `DataCollector`와 3.x에서 `seed`가 폐기됐는지의 정확한 버전은 이번에 읽은 쪽에 나오지 않았다.
- SimPy 4.1.2가 직렬화 관련으로 바뀐 것이 있는지 변경 기록을 확인하지 않았다(포럼 글은 2021년).

## 2. 공개된 공장·제조 시뮬레이터 저장소는 어떻게 나뉘는가

### Takeaway
Python 제조 시뮬레이터 공개 저장소는 대부분 SimPy 위에 올린 개인·교육용이고, 라이브러리 수준으로 정리된 것은 FactorySimPy 정도다. FactorySimPy는 `nodes/`(설비 등 능동 개체), `edges/`(버퍼·컨베이어), `base/`, `helper/`, `utils/`로 나누며 MQTT 같은 외부 입출력 계층은 README에 드러나지 않는다.

### Cited Findings
- FactorySimPy(MIT, 별 19개, 커밋 340개): `src/factorysimpy/` 아래 `nodes/`(Source, Machine, Sink, Splitter, Combiner), `edges/`(Buffer, 슬롯·연속 컨베이어, Fleet), `base/`(SimPy 자원 확장), `helper/`(Item 등), `utils/`. "accelerated" 모드와 실시간 모드를 둬 디지털 트윈·제어에 쓸 수 있다고 하지만 외부 인터페이스 설명은 없다. SimPy >= 4.1.1 기반. 논문 인용은 README에 없다 — [GitHub FactorySimPy](https://github.com/FactorySimPy/FactorySimPy) [소규모 공개 프로젝트]
- 검색에서 나온 다른 SimPy 기반 저장소: FactorySim(Electron+React+Python/SimPy, MQTT로 실시간 센서 데이터를 받는다고 소개), executable-line-digital-twin(SimPy+Flask, ISA-95 계층, MQTT 재생은 계획만), Simulation-engine(SimPy 루프에서 IoT 형태 사건 흐름 생성), factory-twin(SimPy+FastAPI+Three.js), production-line-simulation-simpy(고장·버퍼·예지보전). 모두 저장소 설명만 확인했고 코드는 열어 보지 않았다 — [FactorySim](https://github.com/adrisandeoca-coder/FactorySim), [executable-line-digital-twin](https://github.com/Vinay-Saw/executable-line-digital-twin), [Simulation-engine](https://github.com/010Ankushsharma/Simulation-engine), [factory-twin](https://github.com/Hashir7979/-factory-twin), [production-line-simulation-simpy](https://github.com/Muat01/production-line-simulation-simpy) [커뮤니티 프로젝트, 장난감에 가까움]

### Inferences
- 공개 사례 대부분이 "SimPy 엔진 + 웹 UI" 한 덩어리이고, 결정성·스냅숏·차례 방식 시계를 요구하는 사례는 찾지 못했다. 이 프로젝트의 요구(core가 시계를 쥐고 구간 단위로 진행, 같은 시드면 같은 출력)는 공개 장난감 저장소보다 엄격하므로 그 폴더 구조를 그대로 따를 근거는 약하다.
- FactorySimPy의 나눔은 "도메인 개체 종류"(설비/운반) 기준이다. 이 프로젝트에서 대응시키면 `machine.py`, `orders.py`가 도메인이고 `engine.py`, `gametime.py`, `rng.py`가 실행 기반이다.

### Gaps
- Winter Simulation Conference 등 학술 논문에서 시뮬레이션 소프트웨어 구조(모델/엔진/입출력 분리)를 다룬 것을 이번 조사 예산 안에서 찾아 읽지 못했다.
- 위 저장소들의 실제 폴더 구조, MQTT 코드, 테스트 유무는 확인하지 않았다(검색 결과의 설명만).

## 3. 재현성: numpy 난수, 개체별 난수 흐름, 상태 저장, 공통 난수

### Takeaway
numpy는 `SeedSequence.spawn` 또는 `Generator.spawn`으로 독립 흐름을 나누라고 권하고, 한 단계만 spawn하면 모든 상태가 서로 다름을 보장한다. 다만 같은 출력은 "같은 numpy 빌드, 같은 호출 순서와 같은 인자"에서만 보장되며, `rng.random()` 5번과 `rng.random(5)`도 같다고 보장하지 않는다. 시뮬레이션 문헌의 공통 난수(CRN)도 "난수가 쓰이는 결정마다 자기 흐름"을 두어 동기화를 지키라고 한다.

### Cited Findings
- numpy 권장: "NumPy allows you to spawn new (with very high probability) independent BitGenerator and Generator instances via their spawn() method." 예시로 `SeedSequence(12345).spawn(10)`과 더 간단한 `default_rng(12345).spawn(10)`을 든다. 자식이 손자를 다시 spawn할 수 있다 — [numpy: Parallel random number generation](https://numpy.org/doc/stable/reference/random/parallel.html) [공식 문서]
- 충돌 확률은 대략 n² · 2⁻¹²⁸이고, 각주에 "if one only does one level of spawning, it is guaranteed that all states will be unique"라고 적는다 — [numpy: Parallel](https://numpy.org/doc/stable/reference/random/parallel.html) [공식 문서]
- `root_seed + worker_id`처럼 시드에 작은 정수를 더하는 방식은 "UNSAFE! Do not do this!"로 명시돼 있다. 대신 `default_rng([worker_id, root_seed])`처럼 ID를 시드 앞에 붙이라고 하고, ID는 "unique and deterministically created"여야 한다 — [numpy: Parallel](https://numpy.org/doc/stable/reference/random/parallel.html) [공식 문서]
- 호환 정책: "If you create a Generator with the same BitGenerator, with the same seed, perform the same sequence of method calls with the same arguments, on the same build of numpy, in the same environment, on the same machine, you should get the same stream of numbers. Note that these conditions are very strict." — [numpy: Compatibility policy](https://numpy.org/doc/stable/reference/random/compatibility.html) [공식 문서]
- 같은 쪽: "Calling rng.random() 5 times is not guaranteed to give the same numbers as rng.random(5)." 흐름을 깨는 변경은 X.Y 릴리스에서만 기능으로 들어오지만 정확성 수정은 버그 수정 릴리스에도 들어올 수 있다. `default_rng`의 기본 BitGenerator는 예고 후 바뀔 수 있다. BitGenerator 클래스 자체는 Generator 메서드보다 강한 버전 간 호환을 약속한다 — [numpy: Compatibility policy](https://numpy.org/doc/stable/reference/random/compatibility.html) [공식 문서]
- PCG64의 주기 2¹²⁸, `jumped()` 간격 약 2¹²⁷. `jumped`로 나눈 흐름은 이미 쓴 구간으로 다시 뛰지 않게 주의해야 한다 — [numpy: Parallel](https://numpy.org/doc/stable/reference/random/parallel.html) [공식 문서]
- numpy 2.5.5가 최신(2026-11-15 업로드, Python>=3.12)이다 — [PyPI numpy](https://pypi.org/project/numpy/) [공식 배포처]
- 공통 난수: 두 실행에서 한쪽이 난수를 하나 더 쓰면 그 뒤의 모든 추첨이 어긋날 수 있으므로 시드 하나를 같이 쓰는 것으로는 부족하고, "결정"마다 자기 흐름을 둔다(Starsim, Klein 외) — [arXiv 2409.02086](https://arxiv.org/html/2409.02086v2) [논문]
- CRN은 한 구성에서 어떤 목적에 쓰인 난수가 다른 구성에서도 같은 목적에 쓰이게 하는 동기화를 요구한다 — [Wikipedia: Variance reduction](https://en.wikipedia.org/wiki/Variance_reduction) [백과]; 병렬 환경에서 동기화된 CRN에는 난수원마다 별도 흐름이 필요하다 — [GERAD G-2015-35](https://www.gerad.ca/papers/G-2015-35.pdf) [논문]; CRN의 형식적 지침은 Glasserman & Yao(1992, Management Science) — [Columbia PDF](https://business.columbia.edu/sites/default/files-efs/pubfiles/4261/glasserman_yao_guidelines.pdf) [논문]

### Inferences
- 현재 `rng.spawn`은 numpy 권장(한 단계 spawn, 명시적 `PCG64`)과 일치한다. `default_rng`를 쓰지 않고 `PCG64`를 박아 둔 것은 "기본 BitGenerator가 바뀔 수 있다"는 정책에 대한 방어가 된다.
- 차례 자르기에 무관한 출력을 지키려면 "구간 길이에 따라 한 번에 뽑는 개수가 달라지는" 벡터 추첨(`rng.random(n)` 같은 것)을 피해야 한다. 정책이 `random()` 5번과 `random(5)`의 동일성을 보장하지 않기 때문이다. 사건 하나마다 스칼라 하나를 뽑는 지금 방식이 이 조건에 맞는다.
- 설비마다 "사건용/계측값용" 흐름을 나눈 것은 CRN 문헌의 "결정마다 흐름" 원칙의 축소판이다. 사건 주입 버튼이 eq07의 흐름만 움직이고 eq01은 그대로인 성질이 CRN의 동기화에 해당한다.
- 스냅숏에 numpy 버전과 BitGenerator 이름을 함께 적어 두면 다른 빌드에서 복원했을 때 어긋남을 감지할 수 있다(정책이 "같은 빌드"를 조건으로 하므로). 현재 `SNAPSHOT_VERSION`은 스냅숏 형식 버전이지 numpy 버전이 아니다.
- 단, MQTT를 붙이면 "입력"(retained 작업지시가 언제 도착했는가)이 결정성의 새 변수가 된다. 작업지시 적용 시각을 게임 시각으로 고정하지 않으면 같은 시드에서도 출력이 달라질 수 있다.

### Gaps
- `bit_generator.state` dict의 JSON 왕복을 numpy 문서 쪽에서 직접 인용하지 못했다(가져온 요약 모델이 API 문서에서 보충한 설명이라 출처로 쓰지 않음). 현재 코드가 이미 왕복 테스트를 하는지는 이번에 보지 않았다.
- `Generator.spawn`이 추가된 numpy 버전은 확인하지 않았다.

## 4. Python MQTT 클라이언트 비교와 RabbitMQ MQTT 플러그인의 특징

### Takeaway
paho-mqtt 2.x는 동기 코드에 붙이기 쉬운 스레드 모델(`loop_start`가 네트워크 스레드를 띄움)이고 QoS 1 발행은 `wait_for_publish()`로 PUBACK까지 기다릴 수 있다. aiomqtt는 asyncio 전용이고 GitHub에서는 v3(paho 대신 sans-io `mqtt5` 라이브러리)를 알리지만 PyPI의 안정판은 2.5.1이다. RabbitMQ MQTT 플러그인은 QoS 2를 지원하지 않고, retained 메시지를 와일드카드 구독에 보내지 않으며, QoS 0은 과부하 때 의도적으로 버린다.

### Cited Findings
- 버전(2026-12-02 PyPI): paho-mqtt 2.2.0(2026-11-04 업로드, Python>=3.9), aiomqtt 2.5.1(2026-03-05, >=3.8,<4.0), gmqtt 0.10.0(2026-11-11, >=3.5), amqtt 0.12.2(2026-11-13) — [PyPI paho-mqtt](https://pypi.org/project/paho-mqtt/), [PyPI aiomqtt](https://pypi.org/project/aiomqtt/), [PyPI gmqtt](https://pypi.org/project/gmqtt/), [PyPI amqtt](https://pypi.org/project/amqtt/) [공식 배포처]
- paho-mqtt 변경 기록: v2.0.0(2024-02-10) "BREAKING Added callback_api_version. This break ALL users of paho-mqtt Client class", "Fix wait_for_publish that could hang with QoS == 0 message on reconnection..."; v2.1.0(2024-04-29) "Fix loop_stop() not stopping thread when called from callback (Closes #809)"; v2.2.0은 "Drop support for Python 3.7 and 3.8", 다음 릴리스에서 3.9·3.10을 뺄 예정. 문서의 v2.2.0 날짜는 "xx"로 비어 있어 PyPI 업로드일(2026-11-04)과 표기가 어긋난다 — [paho changelog](https://eclipse.dev/paho/files/paho.mqtt.python/html/changelog.html) [공식 문서]
- paho `Client`: 기본값은 VERSION1이지만 "it's recommended to migrate to the latest version (CallbackAPIVersion.VERSION2)". `loop_start()`는 `loop_forever`를 백그라운드 스레드로 돌리고, `loop_stop()`은 그 스레드가 끝날 때까지 막는다. `loop_read/loop_write/loop_misc`를 `loop_start()`와 섞으면 안 된다 — [paho Client 문서](https://eclipse.dev/paho/files/paho.mqtt.python/html/client.html) [공식 문서]
- paho `publish()`는 `MQTTMessageInfo`를 돌려주고 `wait_for_publish(timeout)`으로 완료까지 막을 수 있다. QoS 1·2에서 `on_publish`는 "the appropriate handshakes have completed" 뒤에 불린다. 문서는 `publish()`가 성공을 돌려줘도 "does not always mean that the message has been sent"라고 경고한다 — [paho Client 문서](https://eclipse.dev/paho/files/paho.mqtt.python/html/client.html) [공식 문서]
- paho: `max_inflight_messages` 기본 20(QoS>0이 동시에 진행 중일 수 있는 수), `max_queued_messages` 0은 무제한, 연결 중에는 못 바꾼다. MQTT 3.1.1은 `clean_session`, MQTT 5는 `connect(clean_start=...)`. 클라이언트는 "will never discard its own outgoing messages on disconnect"이고 "Calling connect() or reconnect() will cause the messages to be resent". `reconnect_delay_set(min, max)`는 지수 백오프 — [paho Client 문서](https://eclipse.dev/paho/files/paho.mqtt.python/html/client.html) [공식 문서]
- paho 문서에는 콜백이 어느 스레드에서 도는지, 스레드 안전성 보장, 콜백 안에서 `publish()`를 부르는 것에 대한 명시적 문장이 없다 — [paho Client 문서](https://eclipse.dev/paho/files/paho.mqtt.python/html/client.html) [공식 문서]. 과거 변경 기록에 송신 패킷 대기열을 스레드 안전하게 바꾸고 mid 생성을 스레드 안전하게 고친 항목이 있다 — [paho changelog](https://eclipse.dev/paho/files/paho.mqtt.python/html/changelog.html) [공식 문서]
- `loop_start()` 뒤 `publish(qos=2)` + `wait_for_publish()`가 돌아오지 않는다는 paho-dev 보고가 있으나 해결 답은 확인하지 못했다 — [paho-dev msg04414](https://www.eclipse.org/lists/paho-dev/msg04414.html) [커뮤니티 글]
- aiomqtt GitHub README: v3가 "switches the underlying protocol library from paho-mqtt to the sans-io mqtt5 library", "pure asyncio (no more threads)", "Automatic reconnection"을 내세우지만 설치 명령은 `aiomqtt==3.0.0-alpha.1`(사전 공개판)이다. 사용은 `async with aiomqtt.Client(...)`, `await client.publish(...)`, `async for message in client.messages()` — [GitHub empicano/aiomqtt](https://github.com/empicano/aiomqtt) [잘 알려진 프로젝트, 별 582]. PyPI의 최신 안정판은 2.5.1이다 — [PyPI aiomqtt](https://pypi.org/project/aiomqtt/)
- RabbitMQ MQTT 플러그인: MQTT 3.1, 3.1.1, 5.0 지원. QoS 0·1 지원. QoS 2는 지원하지 않으며 3.1.1 클라이언트의 QoS 2 발행은 QoS 1로 내리고, MQTT 5 클라이언트는 reason code 155 "QoS not supported"로 끊는다 — [RabbitMQ MQTT Plugin](https://www.rabbitmq.com/docs/mqtt) [공식 문서]
- RabbitMQ retained: ETS(메모리)와 DETS(디스크, 기본값, vhost당 2GB 한도) 저장소. 노드 로컬이라 클러스터의 다른 노드 구독자는 받지 못한다. `+`나 `#`가 든 구독에는 "no retained messages are sent" — [RabbitMQ MQTT Plugin](https://www.rabbitmq.com/docs/mqtt) [공식 문서]
- RabbitMQ 세션·대기열: 플러그인이 만드는 대기열은 3.12부터 durable. 세션 만료 상한 기본 86400초(`mqtt.max_session_expiry_interval_seconds`). 클린 세션이 아닌 짧은 클라이언트는 대기열을 남길 수 있다. 연결과 함께 끝나는 QoS 0 구독에는 실제 대기열이 아닌 "MQTT QoS 0 queue type"을 쓴다. 구독 대기열 이름은 `mqtt-subscription-<client ID>qos[0|1]` — [RabbitMQ MQTT Plugin](https://www.rabbitmq.com/docs/mqtt) [공식 문서]
- RabbitMQ 토픽: `/`는 `.`로, `+`는 `*`로 바뀌고 점이 든 토픽은 "won't work as expected and are to be avoided". 연결 프로세스 우편함이 `mqtt.mailbox_soft_limit`(기본 200)을 넘고 소켓이 막히면 "RabbitMQ intentionally drops QoS 0 messages". 공유 구독 미지원. 겹치는 구독이 QoS가 다르면 중복 전달될 수 있다 — [RabbitMQ MQTT Plugin](https://www.rabbitmq.com/docs/mqtt) [공식 문서]

### Inferences
- 엔진은 CPU 위주 동기 코드이고 한 차례(구간)마다 메시지 묶음을 돌려주므로, paho의 `loop_start()` 스레드에 네트워크를 맡기고 주 스레드는 엔진을 돌린 뒤 발행하는 구조가 기존 코드를 asyncio로 바꾸지 않고 붙는 길이다. aiomqtt를 쓰면 바깥 껍질 전체가 asyncio가 되고, CPU 작업이 이벤트 루프를 막지 않게 하는 처리가 따로 필요해진다.
- "구간 끝냄" 보고 전에 그 구간의 사건(QoS 1)이 브로커에 닿았음을 보장하려면 각 `MQTTMessageInfo`의 `wait_for_publish()`를 모두 기다리는 방식이 쓰인다. `max_inflight_messages` 기본 20이 한 구간의 처리량 상한에 영향을 준다.
- 작업지시 retained 구독은 설비별 정확한 토픽으로 해야 한다(와일드카드 구독에는 retained가 오지 않음). 이것은 CLAUDE.md의 기존 규칙과 일치하며, 설비 20대면 구독 20개다.
- 계측값을 QoS 0으로 보내면 RabbitMQ가 과부하 때 의도적으로 버리므로, 계측값이 재현 검증 대상이면 브로커 쪽 손실과 시뮬레이터 결정성을 따로 봐야 한다.
- paho 콜백(`on_message`)은 네트워크 스레드에서 불린다고 보는 것이 일반적이지만 문서에 명시가 없으므로, 받은 작업지시를 `queue.Queue` 같은 스레드 안전 통로로 엔진 스레드에 넘기고 엔진은 차례 경계에서만 읽는 설계가 안전한 쪽이다(문서 근거 없음, 설계 추론).

### Gaps
- gmqtt의 구조와 유지 상태는 버전 외에 확인하지 못했다.
- paho 2.2.0의 정확한 공개일은 문서("2026-11-xx")와 PyPI(2026-11-04)가 어긋난다. PyPI 날짜가 실제 업로드다.
- RabbitMQ 플러그인이 MQTT 5를 지원하기 시작한 버전(3.13으로 알려져 있음)은 이번에 읽은 쪽에 명시돼 있지 않아 확인하지 못했다. RabbitMQ 4.x의 현재 버전도 이번에 확인하지 않았다.
- aiomqtt 2.x에서 `await client.publish()`가 QoS 1의 PUBACK까지 기다리는지는 문서를 열지 못해(문서 주소가 404·DNS 실패) 확인하지 못했다.

## 5. 엔진을 순수하게 두고 입출력을 붙이는 방식, 그리고 시험

### Takeaway
sans-I/O는 "어떤 네트워크 I/O나 비동기 흐름 제어도 하지 않고" 입력을 받아 사건/출력을 동기적으로 돌려주는 구현이며, 소켓을 흉내 내지 않고 입력과 출력만으로 시험할 수 있어 비결정성이 없다는 것이 장점으로 꼽힌다. aiomqtt v3 자체가 sans-io 프로토콜 라이브러리 위로 옮겨 간 것이 이 방식의 실제 사례다. MQTT 어댑터 시험에는 testcontainers-python의 `RabbitMqContainer`와 `MosquittoContainer`가 있다.

### Cited Findings
- sans-I/O 구현은 "contains no code that does any form of network I/O or any form of asynchronous flow control"이고 "does not block or wait for any form of I/O"이며 함수는 동기적으로 결과를 돌려준다 — [sans-io: Writing I/O-Free Protocol Implementations](https://sans-io.readthedocs.io/how-to-sans-io.html) [커뮤니티 공식 안내]
- 같은 쪽: 출력은 내부 버퍼에 쌓아 호출자가 비우게 하거나 사건이 생길 때 바로 돌려준다. 시험은 바이트를 넣고 나오는 바이트를 확인하며 소켓을 흉내 내지 않으므로 "there is no risk of non-determinism in the tests", 빠르고 병렬로 돌릴 수 있고 공개 API만으로 높은 분기 커버리지를 낼 수 있다. 다만 이 쪽은 타이머·시간·스레드는 다루지 않는다 — [sans-io how-to](https://sans-io.readthedocs.io/how-to-sans-io.html)
- aiomqtt v3는 paho-mqtt를 버리고 "sans-io mqtt5 library"를 유일한 의존성으로 쓴다 — [GitHub empicano/aiomqtt](https://github.com/empicano/aiomqtt)
- testcontainers-python 4.15.0(2026-07-24 업로드, Python>=3.10)에는 커뮤니티 모듈로 `RabbitMqContainer`와 `MosquittoContainer`가 있다. 플러그인 활성화나 포트 설정은 모듈 목록 쪽에 없다 — [testcontainers-python modules](https://testcontainers-python.readthedocs.io/en/latest/modules/index.html), [PyPI testcontainers](https://pypi.org/project/testcontainers/) [공식 문서]

### Inferences
- 현재 엔진은 이미 sans-I/O 모양이다: `advance_to(until)`가 입력(시각, 작업지시)을 받아 메시지 목록(`Turn`)을 동기적으로 돌려주고 소켓·스레드·현실 시간을 모른다. 남은 결정은 "작업지시를 엔진에 넣는 입구"를 같은 모양(예: 차례 시작 전에 메서드로 넣기)으로 만들지와 MQTT 어댑터를 어디에 둘지다.
- `Sink` Protocol은 출력 쪽 포트에 해당한다. MQTT 발행기를 또 하나의 Sink로 붙이면 엔진 코드는 바뀌지 않는다. 입력 쪽(retained 작업지시, core의 "구간 시작" 알림)에 대응하는 Source/포트는 아직 없다.
- 시험은 두 층으로 나뉜다: (1) 엔진은 메모리 Sink와 가짜 입력으로 속성 기반 시험(차례 자르기·스냅숏 무관성), (2) MQTT 어댑터는 컨테이너 브로커로 통합 시험. 운영 브로커가 RabbitMQ이고 retained의 와일드카드 제한, QoS 2 처리 등이 Mosquitto와 다르므로 Mosquitto로만 시험하면 RabbitMQ 고유 동작을 놓친다. `RabbitMqContainer`에 MQTT 플러그인을 켜는 설정이 필요할 수 있다(미확인).
- "functional core, imperative shell"과 ports/adapters는 이번 조사에서 1차 출처를 읽지 않았으므로 용어 소개로만 쓰고 근거로 삼지 않는다.

### Gaps
- 시뮬레이션 엔진에 sans-I/O나 ports/adapters를 적용한 공개 사례, 또는 Winter Simulation Conference의 소프트웨어 구조 논문은 찾지 못했다.
- testcontainers의 `RabbitMqContainer`가 MQTT 플러그인(1883 포트)을 켜는 방법을 문서로 확인하지 못했다.
- 평평한 모듈(약 1,300~1,500줄)을 언제 하위 패키지(`engine/`, `model/`, `io/`)로 나눌지에 대한 권위 있는 지침은 찾지 못했다. 근거로 쓸 수 있는 것은 FactorySimPy가 `nodes/`, `edges/`, `base/`, `helper/`, `utils/`로 나눈 사례 하나뿐이다([GitHub FactorySimPy](https://github.com/FactorySimPy/FactorySimPy)). 판단 기준(예: 입출력 의존성이 생기는 모듈을 엔진과 다른 패키지로 떼어 import 방향을 강제할지)은 근거 없는 설계 판단으로 남는다. 참고로 paho/aiomqtt 의존성이 생기면 "엔진 패키지는 MQTT 라이브러리를 import하지 않는다"는 경계를 패키지 분리나 ruff·import-linter 같은 검사로 강제할 수 있다는 것도 이번에 확인하지 않은 일반론이다.
