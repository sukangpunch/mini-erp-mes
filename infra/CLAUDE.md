# infra

로컬과 서버에서 전체를 띄우는 구성. Docker Compose, Terraform(AWS), 서버의 시작 스크립트.

이 파일과 `infra/.claude/`는 infra를 다룰 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다. 훅과 권한은 루트의 `.claude/settings.json`에 있다.

## 구성

| 경로 | 하는 일 |
| --- | --- |
| `docker-compose.yml` | Oracle, RabbitMQ, core, 시뮬레이터. 로컬은 빌드하고 서버는 GHCR의 이미지를 받는다 |
| `rabbitmq/` | 브로커의 플러그인과 설정. core의 테스트도 같은 파일을 쓴다 |
| `terraform/` | AWS의 VPC, 보안그룹, 서버 한 대, IAM 역할, 예산 알림 |
| `server/start.sh` | 서버에서 돈다. 금고에서 `.env`를 만들고 이미지를 받아 띄운다 |
| `scripts/` | 내 컴퓨터에서 돈다. 비밀번호 넣기, 이미지 올리기, 배포 |

## 서버의 구성

| 무엇 | 정한 것 |
| --- | --- |
| 서버 | 한 대에 Compose로 전체. 커지면 DB부터 나눈다. RDS for Oracle은 서울에 19c만 있어 23ai를 쓰는 스키마가 돌지 않는다 |
| 서버 종류 | ARM, t4g.large(8GB). 맥에서 만든 이미지와 계열이 같고 옮길 곳(Oracle Cloud 무료 서버)도 ARM이다 |
| 접속 | SSM Session Manager. 들어오는 포트를 열지 않는다 |
| 켜 두는 시간 | 늘 켜 둔다. 게임 시계는 서버를 꺼도 흐르므로 꺼도 근무 달력이 아껴지지 않는다 |
| 네트워크 | 이 프로젝트만의 VPC와 공개 서브넷 하나. NAT는 두지 않는다 |
| Terraform 상태 파일 | 내 컴퓨터(`infra/terraform/`, 커밋하지 않음). 이미지 자동 배포를 붙일 때 S3로 옮긴다 |
| 이미지 | 맥에서 ARM으로 빌드해 GHCR에 공개로 올린다. 서버는 받기만 한다 |
| 비밀번호 | 무작위로 새로 만들어 SSM Parameter Store에 넣고, 서버가 켜질 때 IAM 역할로 읽어 `.env`를 만든다. Terraform은 비밀번호를 만들지 않는다 |
| 검사 | `terraform fmt`, `validate`, TFLint(AWS 규칙 포함), `docker compose config`, `bash -n`. CI는 `.github/workflows/ci-infra.yml` |

(위 표는 2026-12-05에 사용자가 정함)

## 나중에 정할 것

| 무엇 | 지금 | 언제 다시 정하나 |
| --- | --- | --- |
| Oracle 데이터를 지키는 구조 | 서버를 새로 만들면 사라져도 됨. 배포할 때마다 볼륨까지 지우고 처음부터 띄움(시뮬레이터가 상태를 이어 가기 전까지) | 클라우드를 옮길 때, 또는 에이전트를 붙인 뒤 |
| 운영체제의 보안 업데이트 | 하지 않음. 후보는 서버가 스스로 하기, 한 달에 한 번 이미지를 바꿔 갈아 끼우기 | 위와 함께 |
| 배포 | 맥에서 `push-images.sh`와 `deploy.sh`를 손으로 돌림. 하는 일은 CD와 같음 | GitHub Actions의 CD 파일로 옮김. 그때 OIDC 역할, ARM 러너, CI 통과 뒤에만 배포하는 묶음을 더함 |

(위 표는 2026-12-05에 사용자가 정함)

## 명령

```bash
cd infra
docker compose up -d --build --wait                         # 로컬에서 전체
docker compose stop                                          # 멈춤. 데이터는 남는다

cd terraform
terraform fmt -recursive && terraform validate               # 서식과 문법
tflint --init && tflint                                      # 규칙 (설정은 .tflint.hcl)
```

서버를 처음 만들 때는 순서가 있다. 서버는 켜지자마자 금고의 칸과 공개된 이미지를 찾으므로 그 둘을 먼저 준비한다.

```bash
# 저장소의 맨 위에서
infra/scripts/create-secrets.sh                              # 1. 서버의 비밀번호를 금고에 (처음 한 번)
infra/scripts/push-images.sh                                 # 2. 이미지를 GHCR 에 올리고 서버가 받을 이름을 적음
                                                             # 3. 새 GHCR 패키지는 비공개라 GitHub 에서 공개로 바꿈
terraform -chdir=infra/terraform plan -out=tfplan            # 4. 바뀔 것을 본다
terraform -chdir=infra/terraform apply tfplan                # 5. 사용자가 승인한 뒤에만

infra/scripts/push-images.sh && infra/scripts/deploy.sh      # 다시 배포. 같은 브랜치에서 돌려 이미지와 설정의 커밋을 맞춘다
infra/scripts/factory.sh status|start|stop                     # 서버의 공장(게임 시계)을 보고 켜고 멈춤. 배포 뒤에는 멈춘 채로 뜬다
infra/scripts/tunnel.sh                                      # 서버의 core 를 내 컴퓨터의 18080 으로 이음. 공장 화면을 볼 때
aws ssm start-session --region "$(terraform -chdir=infra/terraform output -raw region)" \
  --target "$(terraform -chdir=infra/terraform output -raw instance_id)"   # 서버에 들어감
```

## 규칙의 위치

`infra/.claude/rules/`의 파일은 해당 경로의 파일을 다룰 때 읽힌다.

| 파일 | 내용 | 대상 경로 |
| --- | --- | --- |
| `terraform.md` | 버전, 파일 나누기, 이름과 태그, 비밀값, 데이터를 지키는 법, 검사 | `terraform/**` |
| `compose.md` | 포트, 이미지 버전, 환경 변수, 상태 검사 | `docker-compose.yml`, `rabbitmq/**` |
| `scripts.md` | 셸 스크립트 | `server/**`, `scripts/**` |

## 지킬 것

- `terraform apply`와 `destroy`는 실행할 때마다 사용자에게 묻는다. 묻기 전에 `plan`의 결과(만들고, 바꾸고, 지우는 것의 수와 목록)를 보여 준다.
- `.env`, `*.tfvars`, `*.tfstate`를 읽거나 화면에 찍지 않는다. 비밀번호를 꺼내 보는 것은 사용자가 직접 한다.
- 들어오는 포트를 열거나, 브로커나 DB를 밖에 드러내는 변경은 먼저 묻는다. 브로커는 외부에 노출하지 않는다(루트 규칙).
- 비용이 늘어나는 리소스(NAT, 로드 밸런서, 더 큰 서버, 고정 IP)를 더하기 전에 월 비용을 적어 묻는다.
- 서버를 새로 만드는 변경(`plan`에 `must be replaced`)은 Oracle 데이터가 사라지므로 먼저 묻는다.
- 계정에 이미 있는 다른 리소스(다른 VPC 등)는 건드리지 않는다.
