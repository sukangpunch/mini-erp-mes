# 서버 (AWS, 보관)

2026-12-05부터 쓰던 곳입니다. AWS 계정을 쓸 수 없게 되어 2026-12-16에 Oracle Cloud(`infra/oci/`)로 옮겼고, 다시 쓸 수 있게 그대로 둡니다(2026-12-16에 사용자가 정함). CI 가 이 폴더의 Terraform 과 스크립트도 계속 검사합니다. 상태 파일(커밋하지 않음)은 AWS 때의 것이 이 폴더의 `terraform/`에 있습니다.

서울 리전의 서버 한 대(t4g.large, ARM, 8GB)에서 같은 Compose로 넷을 띄웁니다. 들어오는 포트는 없고 SSM Session Manager로 접속합니다. 서버는 이미지를 빌드하지 않고 GHCR에서 받기만 합니다. AWS 때 정한 것과 이유는 `docs/plan/mini-erp-project.md`의 배포 인프라 표("AWS 때")에 있습니다.

준비할 것: AWS CLI와 로그인, Terraform 1.15, [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html), GHCR에 올릴 권한(`gh auth refresh -h github.com -s write:packages`).

**처음 띄우기**

```bash
infra/aws/scripts/create-secrets.sh            # 무작위 비밀번호를 SSM Parameter Store에 (처음 한 번)
gh auth token | docker login ghcr.io -u <GitHub 사용자> --password-stdin
infra/aws/scripts/push-images.sh               # 맥에서 ARM 이미지를 빌드해 GHCR에 올림. 태그는 커밋 해시
# GHCR의 새 패키지는 비공개로 만들어진다. apply 전에 GitHub의 패키지 설정에서 둘 다 공개로 바꾼다
# (서버는 켜지자마자 로그인 없이 이미지를 받는다)

cd infra/aws/terraform
cp terraform.tfvars.example terraform.tfvars   # 예산 알림 메일 (선택)
terraform init
terraform plan -out=tfplan
terraform apply tfplan                     # 서버가 켜지며 Docker 설치, 저장소 받기, .env 만들기, 이미지 받기까지 스스로 함 (약 3분)
cd ../../..                                # 아래 명령은 저장소의 맨 위에서 돌린다
```

처음 켤 때 무엇 하나라도 빠지면(금고의 칸, 공개된 이미지) 서버는 떠 있지만 컨테이너가 없습니다. 빠진 것을 채운 뒤 `infra/aws/scripts/deploy.sh`를 돌리면 됩니다.

**다시 배포하기**

```bash
infra/aws/scripts/push-images.sh               # 새 이미지를 올리고 금고의 이미지 이름을 바꿈
infra/aws/scripts/deploy.sh                    # 서버가 지금 브랜치를 받아 .env를 다시 만들고, 볼륨까지 지운 뒤 처음부터 띄움
```

두 명령은 같은 브랜치에서 돌립니다. 그래야 이미지와 서버의 Compose 설정이 같은 커밋에서 나옵니다. 평소에는 main에서 돌립니다.

배포할 때마다 서버의 DB, 게임 시계, 브로커가 처음부터 다시 시작합니다(2026-12-05에 사용자가 정함). 시뮬레이터가 이어 갈 상태를 저장하기 전에는 다시 뜬 시뮬레이터의 순번이 앞 실행과 겹쳐, 수집기가 새 사건을 중복으로 버리기 때문입니다. 배포가 아닌데 시뮬레이터가 혼자 다시 뜨는 경우(엔진이 멈춰 컨테이너가 다시 띄움, 서버를 다시 켬)는 이것으로 막지 못합니다.

**공장을 켜고 멈추기**

배포한 뒤의 공장은 게임 시계가 멈춘 채로 뜹니다. 켜야 흐릅니다(2026-12-05에 사용자가 정함). 멈춰도 core와 시뮬레이터는 켜져 있고 게임 시각만 머뭅니다. 서버 요금은 같습니다.

```bash
infra/aws/scripts/factory.sh status            # 지금 게임 시각과 멈췄는지
infra/aws/scripts/factory.sh start             # 켠다. 이미 흐르면 그대로
infra/aws/scripts/factory.sh stop              # 멈춘다. 이미 멈췄으면 그대로
```

**공장 화면으로 보기**

서버에는 웹을 띄우지 않고 문도 열지 않습니다. SSM 터널로 서버의 core를 내 컴퓨터에 잇고, 로컬의 웹 개발 서버가 그쪽을 보게 합니다(2026-12-06에 사용자가 정함).

처음이면 웹의 의존성부터 받습니다(`web/README.md`의 "띄우기").

```bash
infra/aws/scripts/tunnel.sh                                # 1. 서버의 core 를 http://localhost:18080 으로 이음. 이어 둔 채로 둔다
cd web && CORE_URL=http://localhost:18080 npm run dev  # 2. 다른 창에서. http://localhost:5173/mes 의 공장
```

공장이 무엇을 하는지는 서버의 셸(아래 "들어가기와 보기")에서 `cd /opt/mini-erp-mes/infra && docker compose exec simulator simulator watch`로 봅니다. 설비 20대의 상태, 작업지시, 사이클 수, 정지 사유가 1초마다 다시 그려집니다.

**들어가기와 보기**

```bash
INSTANCE=$(terraform -chdir=infra/aws/terraform output -raw instance_id)
REGION=$(terraform -chdir=infra/aws/terraform output -raw region)    # AWS CLI 의 기본 리전과 다를 수 있다
aws ssm start-session --region "$REGION" --target "$INSTANCE"   # 서버의 셸
aws ssm start-session --region "$REGION" --target "$INSTANCE" \
  --document-name AWS-StartPortForwardingSession \
  --parameters 'portNumber=["8080"],localPortNumber=["8080"]'  # 내 컴퓨터의 localhost:8080 이 서버의 core
```

서버 안에서는 `cd /opt/mini-erp-mes/infra && docker compose ps`로 봅니다. 처음 켤 때의 기록은 `/var/log/cloud-init-output.log`에 있습니다.

**멈추기와 지우기**

```bash
terraform -chdir=infra/aws/terraform destroy   # 서버, VPC, IAM 역할을 모두 지움. 데이터도 사라짐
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
