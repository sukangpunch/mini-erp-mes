# infra

## 로컬 실행

```bash
cd infra
cp .env.example .env      # 비밀번호를 바꾼다
docker compose up -d --build --wait
```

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

## 서버 (AWS)

서울 리전의 서버 한 대(t4g.large, ARM, 8GB)에서 같은 Compose로 넷을 띄웁니다. 들어오는 포트는 없고 SSM Session Manager로 접속합니다. 서버는 이미지를 빌드하지 않고 GHCR에서 받기만 합니다. 정한 것과 이유는 `CLAUDE.md`의 "서버의 구성"에 있습니다.

준비할 것: AWS CLI와 로그인, Terraform 1.15, [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html), GHCR에 올릴 권한(`gh auth refresh -h github.com -s write:packages`).

**처음 띄우기**

```bash
infra/scripts/create-secrets.sh            # 무작위 비밀번호를 SSM Parameter Store에 (처음 한 번)
gh auth token | docker login ghcr.io -u <GitHub 사용자> --password-stdin
infra/scripts/push-images.sh               # 맥에서 ARM 이미지를 빌드해 GHCR에 올림. 태그는 커밋 해시
# GHCR의 새 패키지는 비공개로 만들어진다. apply 전에 GitHub의 패키지 설정에서 둘 다 공개로 바꾼다
# (서버는 켜지자마자 로그인 없이 이미지를 받는다)

cd infra/terraform
cp terraform.tfvars.example terraform.tfvars   # 예산 알림 메일 (선택)
terraform init
terraform plan -out=tfplan
terraform apply tfplan                     # 서버가 켜지며 Docker 설치, 저장소 받기, .env 만들기, 이미지 받기까지 스스로 함 (약 3분)
cd ../..                                   # 아래 명령은 저장소의 맨 위에서 돌린다
```

처음 켤 때 무엇 하나라도 빠지면(금고의 칸, 공개된 이미지) 서버는 떠 있지만 컨테이너가 없습니다. 빠진 것을 채운 뒤 `infra/scripts/deploy.sh`를 돌리면 됩니다.

**다시 배포하기**

```bash
infra/scripts/push-images.sh               # 새 이미지를 올리고 금고의 이미지 이름을 바꿈
infra/scripts/deploy.sh                    # 서버가 지금 브랜치를 받아 .env를 다시 만들고, 볼륨까지 지운 뒤 처음부터 띄움
```

두 명령은 같은 브랜치에서 돌립니다. 그래야 이미지와 서버의 Compose 설정이 같은 커밋에서 나옵니다. 평소에는 main에서 돌립니다.

배포할 때마다 서버의 DB, 게임 시계, 브로커가 처음부터 다시 시작합니다(2026-12-05에 사용자가 정함). 시뮬레이터가 이어 갈 상태를 저장하기 전에는 다시 뜬 시뮬레이터의 순번이 앞 실행과 겹쳐, 수집기가 새 사건을 중복으로 버리기 때문입니다. 배포가 아닌데 시뮬레이터가 혼자 다시 뜨는 경우(엔진이 멈춰 컨테이너가 다시 띄움, 서버를 다시 켬)는 이것으로 막지 못합니다.

**공장을 켜고 멈추기**

배포한 뒤의 공장은 게임 시계가 멈춘 채로 뜹니다. 켜야 흐릅니다(2026-12-05에 사용자가 정함). 멈춰도 core와 시뮬레이터는 켜져 있고 게임 시각만 머뭅니다. 서버 요금은 같습니다.

```bash
infra/scripts/factory.sh status            # 지금 게임 시각과 멈췄는지
infra/scripts/factory.sh start             # 켠다. 이미 흐르면 그대로
infra/scripts/factory.sh stop              # 멈춘다. 이미 멈췄으면 그대로
```

**공장 화면으로 보기**

서버에는 웹을 띄우지 않고 문도 열지 않습니다. SSM 터널로 서버의 core를 내 컴퓨터에 잇고, 로컬의 웹 개발 서버가 그쪽을 보게 합니다(2026-12-06에 사용자가 정함).

처음이면 웹의 의존성부터 받습니다(`web/README.md`의 "띄우기").

```bash
infra/scripts/tunnel.sh                                # 1. 서버의 core 를 http://localhost:18080 으로 이음. 이어 둔 채로 둔다
cd web && CORE_URL=http://localhost:18080 npm run dev  # 2. 다른 창에서. http://localhost:5173/mes 의 공장
```

공장이 무엇을 하는지는 서버의 셸(아래 "들어가기와 보기")에서 `cd /opt/mini-erp-mes/infra && docker compose exec simulator simulator watch`로 봅니다. 설비 20대의 상태, 작업지시, 사이클 수, 정지 사유가 1초마다 다시 그려집니다.

**들어가기와 보기**

```bash
INSTANCE=$(terraform -chdir=infra/terraform output -raw instance_id)
REGION=$(terraform -chdir=infra/terraform output -raw region)    # AWS CLI 의 기본 리전과 다를 수 있다
aws ssm start-session --region "$REGION" --target "$INSTANCE"   # 서버의 셸
aws ssm start-session --region "$REGION" --target "$INSTANCE" \
  --document-name AWS-StartPortForwardingSession \
  --parameters 'portNumber=["8080"],localPortNumber=["8080"]'  # 내 컴퓨터의 localhost:8080 이 서버의 core
```

서버 안에서는 `cd /opt/mini-erp-mes/infra && docker compose ps`로 봅니다. 처음 켤 때의 기록은 `/var/log/cloud-init-output.log`에 있습니다.

**멈추기와 지우기**

```bash
terraform -chdir=infra/terraform destroy   # 서버, VPC, IAM 역할을 모두 지움. 데이터도 사라짐
```

금고의 비밀번호는 Terraform 밖에서 넣었으므로 따로 지웁니다(`aws ssm delete-parameters`). 서버를 꺼 두어도 게임 시계는 흐르므로 끄지 않고 늘 켜 둡니다.

**비용 (서울, 추정)**

| 무엇 | 월 |
| --- | ---: |
| 서버 t4g.large | 약 61달러 |
| 디스크 40GB gp3 | 약 4달러 |
| 공인 IPv4 | 약 3.6달러 |
| 합계 | 약 69달러 |

SSM, Parameter Store(표준), VPC, 인터넷 게이트웨이는 요금이 없습니다. 나가는 데이터는 이미지를 받을 때 정도라 작습니다.

## 앞으로 더할 것

- 에이전트와 Nginx, certbot (HTTPS, 정적 파일, SSE 경로)
- 고정 IP와 도메인(Route53)
- GitHub Actions로 이미지를 올리고 배포하기. 이때 Terraform 상태 파일을 S3로 옮길지 정합니다
- 데이터를 지키는 구조(백업용 S3, 데이터 디스크)와 운영체제 업데이트. 클라우드를 옮길 때나 에이전트를 붙인 뒤 정합니다
