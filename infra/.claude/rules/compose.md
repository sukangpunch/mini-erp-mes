---
description: infra의 Docker Compose와 RabbitMQ 설정을 쓰거나 고칠 때의 규칙
paths:
  - "docker-compose.yml"
  - "rabbitmq/**"
---

# Compose

- 로컬과 서버가 같은 `docker-compose.yml`을 쓴다. 다른 것은 `.env`뿐이다(서버는 `infra/server/up.sh`가 그 클라우드의 금고에서 만든다).
- 포트는 호스트의 `127.0.0.1`에만 연다. 서버에서는 보안그룹도 막고 있지만 두 겹으로 막는다. 브로커는 외부에 노출하지 않는다(루트 규칙).
- 이미지는 정확한 버전으로 고정한다(`rabbitmq:4.4.1-management`). `latest`를 쓰지 않는다. core의 테스트가 같은 이미지를 쓰면 함께 올린다(`TestcontainersConfiguration`, `BrokerContainerConfiguration`).
- 우리가 만드는 이미지(core, 시뮬레이터)는 `image: ${CORE_IMAGE:-…:local}`처럼 쓴다. 로컬은 빌드하고, 서버는 `.env`의 이름으로 GHCR에서 받는다.
- 환경 변수의 이름은 `.env.example`과 core, 시뮬레이터가 읽는 이름과 같게 둔다. 비밀번호에는 기본값을 두지 않고 `${VAR:?설명}`으로 없으면 멈추게 한다.
- 서비스마다 `healthcheck`와 `restart: unless-stopped`를 둔다. 시뮬레이터는 내놓는 포트가 없어 지금은 상태 검사가 없다. 다른 서비스를 기다릴 때는 `depends_on`의 `condition: service_healthy`를 쓴다.
- 데이터는 이름 있는 볼륨에 둔다. `docker compose down -v`와 `docker volume rm`은 데이터를 지우므로 실행 전에 묻는다.
- 서버의 배포(`server/up.sh`)는 볼륨까지 지우고 처음부터 띄운다. 시뮬레이터가 이어 갈 상태를 저장하기 전에는 다시 뜬 시뮬레이터의 순번이 앞 실행과 겹쳐 수집기가 새 사건을 버리기 때문이다(2026-12-05에 사용자가 정함). 상태를 이어 가게 되면 이 줄을 다시 정한다.
- 고친 뒤에는 `docker compose config --quiet`를 통과시킨다.
