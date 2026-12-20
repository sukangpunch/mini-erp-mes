# infra

## 로컬 실행

설정은 공통(`docker-compose.yml`, 커밋함)에 환경마다의 파일을 덧붙입니다. 서버용(`docker-compose.prod.yml`)은 값의 이름만 두고 커밋하며, 로컬용(`docker-compose.local.yml`)은 값을 바로 적고 커밋하지 않습니다. core도 같습니다(`application-prod.yml`과 `application-local.yml`). 처음 한 번 두 파일을 만듭니다.

`infra/docker-compose.local.yml`은 아래처럼 씁니다. 서버용과 달리 `image:` 줄이 없어 내 컴퓨터에서 빌드합니다. core의 비밀값은 `application-local.yml`에 바로 적으므로 Compose에는 프로필 한 줄만 둡니다.

```yaml
services:
  oracle:
    environment:
      ORACLE_PASSWORD: 로컬값
      APP_USER_PASSWORD: 로컬값
  rabbitmq:
    environment:
      RABBITMQ_DEFAULT_USER: 로컬값
      RABBITMQ_DEFAULT_PASS: 로컬값
  core:
    environment:
      SPRING_PROFILES_ACTIVE: local
  simulator:
    environment:
      RABBITMQ_USER: 로컬값        # rabbitmq 와 같은 값
      RABBITMQ_PASSWORD: 로컬값
```

Oracle(`oradata`)과 RabbitMQ(`rabbitmq-data`)는 볼륨이 비어 있는 첫 기동에만 비밀번호를 정합니다. 이미 띄운 볼륨이 있으면 그때의 비밀번호를 적어야 하고, 바꾸려면 볼륨까지 지우고(`docker compose down -v`) 다시 띄웁니다. 이때 DB의 데이터와 대기열도 모두 사라집니다.

```bash
cd infra
cp ../core/src/main/resources/application-prod.yml ../core/src/main/resources/application-local.yml
#   ${…} 자리에 위와 같은 값을 바로 적는다. JWT 키 쌍은 infra/oci/scripts/create-secrets.sh 의 openssl 두 줄로 만든다
echo 'COMPOSE_FILE=docker-compose.yml:docker-compose.local.yml' >> .env   # docker compose 가 두 파일을 함께 읽는다
docker compose up -d --build --wait
```

로컬의 core 이미지에는 `application-local.yml`이 들어가지만 내 컴퓨터에만 있습니다. 공개 이미지는 GitHub Actions가 원격 저장소에서 빌드하므로 이 파일이 없습니다(#193). 서버에 필요한 값의 목록은 `docker-compose.prod.yml`이고, 그 이름이 금고를 채우는 스크립트, core의 서버 설정과 맞는지는 CI가 `ci/check-secret-names.sh`로 봅니다.

| 서비스 | 이미지 | 접속 |
| --- | --- | --- |
| oracle | `gvenzl/oracle-free:23.26.4` | `localhost:1521/FREEPDB1`, 계정은 `.env`의 `APP_USER` |
| rabbitmq | `rabbitmq:4.4.1-management` | MQTT `localhost:1883`, AMQP `localhost:5672`, 관리 화면 `http://localhost:15672` |
| core | `../core/Dockerfile`로 만듦 | API `http://localhost:8080`, 상태 `/actuator/health` |
| simulator | `../simulator/Dockerfile`로 만듦 | 포트 없음. 찍은 사건은 MQTT로 보내고 정답지만 `simulator-out` 볼륨 |

모든 포트는 호스트의 127.0.0.1에만 엽니다. RabbitMQ는 계정 없이 붙는 MQTT 접속을 받지 않습니다. Oracle 데이터는 `oradata` 볼륨에 남습니다.

core는 Oracle과 RabbitMQ가 준비된 뒤에 뜨고, 처음 뜰 때 Flyway로 스키마를 만든 뒤 게임 시계를 돌립니다. 시뮬레이터는 core가 건 시계를 받을 때까지 기다렸다가 따라 찍습니다. 두 컨테이너의 시간대는 `Asia/Seoul`입니다.

```bash
docker compose logs -f core simulator              # 둘이 함께 도는지
docker compose exec simulator simulator watch     # 설비 20대의 지금을 1초마다 (Ctrl+C로 끝)
curl -s -X POST localhost:8080/api/game-clock/start  # 공장을 켠다. 처음에는 멈춘 채로 뜬다 (stop 으로 멈춤)
# 시뮬레이터가 보낸 사이클 3개를 잠깐 구독해 본다
docker compose exec simulator python -c 'import os; from paho.mqtt.subscribe import simple; [print(m.topic, m.payload.decode()) for m in simple("factory/+/cycle", hostname="rabbitmq", msg_count=3, client_id="peek", auth={"username": os.environ["RABBITMQ_USER"], "password": os.environ["RABBITMQ_PASSWORD"]})]'
```

시뮬레이터는 다시 뜨면 시계의 기준 게임 시각부터 지금까지를 처음부터 다시 찍고, 실행마다 `simulator-out`에 새 폴더를 만듭니다. 이어 갈 상태를 저장하는 것은 아직 없어서(2단계 3번), 다시 뜨면 지난 작업지시를 다시 찍지 못하고 지금 목록의 작업지시를 순번 1부터 다시 찍습니다. 앞 실행과 순번이 겹치고 내용은 다릅니다. 볼륨에는 정답지만 쌓입니다.

게임 시계의 기준은 DB에 남으므로 컨테이너를 다시 띄워도 같은 시계를 씁니다. 내려 둔 동안의 실제 시간도 배속만큼 게임 시간으로 흘러간 것으로 셉니다. 시계를 처음부터 다시 시작하려면 볼륨까지 지워야 합니다(`docker compose down -v`). 데이터가 모두 사라집니다.

## 서버

로컬과 같은 Compose 를 서버에 띄웁니다. Oracle Cloud 의 서버는 세 대이고 Compose 는 app 한 대에 띄울 곳입니다. 아직 아무것도 띄우지 않았습니다. 클라우드에 묶인 것은 클라우드마다 폴더를 나눴습니다(2026-12-16에 사용자가 정함).

| 폴더 | 무엇 | 상태 |
| --- | --- | --- |
| [`oci/`](oci/README.md) | Oracle Cloud. 오사카, 무료 ARM A1 세 대(app 2/12, db와 agent 1/6). Bastion 과 Run Command, Vault | 지금 씀 (2026-12-16부터) |
| [`aws/`](aws/README.md) | AWS. 서울, EC2 t4g.large. SSM 과 Parameter Store | 보관 (2026-12-05부터 쓰다 2026-12-16에 옮김). 다시 쓸 수 있게 둠 |

두 클라우드가 함께 쓰는 것은 여기에 둡니다. `docker-compose.yml`, `rabbitmq/`, 그리고 서버에서 띄우는 순서(`server/up.sh`: 금고에서 `.env` 만들기, 이미지 받기, 볼륨까지 지우고 띄우기)입니다. 클라우드마다 다른 것은 금고에서 `.env` 를 만드는 법(`{클라우드}/server/`)과 Terraform, 내 컴퓨터의 스크립트(`{클라우드}/scripts/`)입니다. 스크립트의 이름은 두 클라우드가 같습니다.

## 앞으로 더할 것

- 에이전트와 Nginx, certbot (HTTPS, 정적 파일, SSE 경로)
- 고정 IP와 도메인
- GitHub Actions로 배포하기. 이미지 빌드는 Actions가 합니다(#193). 이때 Terraform 상태 파일을 Object Storage로 옮길지 정합니다
- 데이터를 지키는 구조(백업, 데이터 디스크)와 운영체제 업데이트. 에이전트를 붙인 뒤 정합니다
