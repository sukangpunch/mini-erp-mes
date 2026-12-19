# infra

로컬과 서버에서 전체를 띄우는 구성. Docker Compose, Terraform(Oracle Cloud), 서버의 시작 스크립트.

이 파일과 `infra/.claude/`는 infra를 다룰 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다. 훅과 권한은 루트의 `.claude/settings.json`에 있다.

## 구성

| 경로 | 하는 일 |
| --- | --- |
| `docker-compose.yml` | Oracle, RabbitMQ, core, 시뮬레이터의 공통. 두 클라우드가 같이 쓴다 |
| `docker-compose.prod.yml` | 서버에서 덧붙임. 비밀값의 이름과 GHCR의 이미지 이름. 서버에 필요한 값의 목록 |
| `docker-compose.local.yml` | 로컬에서 덧붙임. 값을 바로 적고 커밋하지 않는다. 만드는 법은 `README.md` |
| `ci/check-secret-names.sh` | CI에서 돈다. 서버용 Compose, 금고를 채우는 스크립트, core의 서버 설정이 같은 이름을 쓰는지 본다 |
| `rabbitmq/` | 브로커의 플러그인과 설정. core의 테스트도 같은 파일을 쓴다 |
| `server/up.sh` | 서버에서 돈다. 그 클라우드의 금고에서 `.env`를 만들고 이미지를 받아 띄운다. 두 클라우드가 같이 쓴다 |
| `oci/` | **지금 쓰는 클라우드.** Oracle Cloud의 Terraform(`terraform/`), Vault에서 `.env` 만들기(`server/`), 내 컴퓨터의 스크립트(`scripts/`) |
| `aws/` | 보관한 클라우드. AWS의 Terraform, SSM에서 `.env` 만들기, 스크립트. 다시 쓸 수 있게 두고 CI가 계속 검사한다 |

클라우드에 묶인 것(Terraform, 금고를 읽는 법, 서버에 닿는 법)은 `{클라우드}/`에, 클라우드와 상관없는 것(Compose, 띄우는 순서, 볼륨을 지우는 규칙)은 `infra/` 바로 아래에 둔다. 두 클라우드의 스크립트는 이름과 쓰는 법을 같게 둔다(2026-12-16에 사용자가 정함).

## 서버의 구성 (Oracle Cloud)

AWS 때의 구성은 `docs/plan/mini-erp-project.md`의 배포 인프라 표와 `aws/README.md`에 있다.

| 무엇 | 정한 것 |
| --- | --- |
| 서버 | 세 대(app, db, agent). 한 대에 무료 한도를 다 주는 자리를 잡지 못해 작은 서버로 나눴다 (2026-12-16에 사용자가 정함. 2026-12-05의 "한 대에 Compose로 전체"에서 바꿈). 지금은 app 한 대에 Compose로 전체를 띄우고 db와 agent는 비어 있다. 서버마다 무엇을 띄울지는 따로 정한다. 관리형 Oracle 대신 컨테이너의 Oracle Free(23ai)를 쓴다 |
| 클라우드 | Oracle Cloud. 홈 리전 오사카(`ap-osaka-1`). AWS 계정을 쓸 수 없게 되어 옮겼다 (2026-12-16에 사용자가 정함) |
| 서버 종류 | 무료 ARM(VM.Standard.A1.Flex). 빌드하는 ARM 이미지와 계열이 같다. 유료(Pay As You Go) 계정의 무료 한도(OCPU 4, 메모리 24GB, 부트 볼륨 200GB) 안에서 나눈다 (2026-12-16에 사용자가 정함). app 2 OCPU/12GB, db와 agent 1 OCPU/6GB, 부트 볼륨 각 50GB. 크기와 장애 도메인은 Terraform의 `servers` 변수에 있다 (2026-12-16에 사용자가 정함. app 은 2026-12-18에 2/12로 키움) |
| 접속 | 들어가기와 터널은 OCI Bastion 세션, 배포와 공장 켜기, 멈추기는 Run Command. 인터넷에서 들어오는 포트를 열지 않고 서버의 22번은 서브넷 안(Bastion)에게만 연다 (2026-12-16에 사용자가 정함) |
| 켜 두는 시간 | 늘 켜 둔다. 게임 시계는 서버를 꺼도 흐르므로 꺼도 근무 달력이 아껴지지 않는다. 유료 계정이라 오래 놀아도 회수되지 않는다 |
| 네트워크 | 이 프로젝트만의 구획, VCN과 공개 서브넷 하나. NAT는 두지 않는다 |
| Terraform 상태 파일 | 내 컴퓨터의 클라우드마다의 폴더(`infra/oci/terraform/`, `infra/aws/terraform/`, 커밋하지 않음). 이미지 자동 배포를 붙일 때 Object Storage로 옮긴다 |
| 이미지 | GitHub Actions(`.github/workflows/cd.yml`)가 원격 저장소의 커밋으로 ARM 이미지를 빌드해 GHCR에 공개로 올린다. main에 머지될 때와 브랜치를 골라 손으로 돌릴 때 빌드한다. 내 맥에서는 빌드해 올리지 않는다. 깃에 올리지 않은 파일이 공개 이미지에 섞이지 않게 하려는 것이다 (2026-12-17에 사용자가 정함. 2026-12-05의 "맥에서 빌드"에서 바꿈). 서버는 받기만 한다 |
| 비밀번호 | 무작위로 새로 만들어 OCI Vault에 비밀로 넣고, 서버가 켜질 때와 배포할 때 자기 신분증(instance principal)으로 읽어 `.env`를 만든다. Terraform은 금고만 만들고 비밀번호는 만들지 않는다 (2026-12-16에 사용자가 정함) |
| 예산 알림 | 월 1달러. 무료 한도 안이면 0원이라 넘으면 무엇인가 한도를 벗어난 것이다 (2026-12-16에 사용자가 정함) |
| 검사 | `terraform fmt`, `validate`, TFLint, `docker compose config`, `bash -n`. CI는 `.github/workflows/ci-infra.yml` |

(위 표에서 날짜가 따로 적히지 않은 줄은 2026-12-05에 사용자가 정함)

## 나중에 정할 것

| 무엇 | 지금 | 언제 다시 정하나 |
| --- | --- | --- |
| Oracle 데이터를 지키는 구조 | 서버를 새로 만들면 사라져도 됨. 배포할 때마다 볼륨까지 지우고 처음부터 띄움(시뮬레이터가 상태를 이어 가기 전까지). 클라우드를 옮길 때(2026-12-16) 다시 정하지 않고 그대로 둠 | 에이전트를 붙인 뒤 |
| 운영체제의 보안 업데이트 | 하지 않음. 후보는 서버가 스스로 하기, 한 달에 한 번 이미지를 바꿔 갈아 끼우기 | 위와 함께 |
| 배포 | 이미지는 Actions가 만들고(2026-12-17에 옮김), 맥에서 `deploy.sh`를 손으로 돌려 금고에 이미지 이름을 적고 띄움 | 배포도 GitHub Actions로 옮김. 그때 배포용 OCI 권한, CI 통과 뒤에만 배포하는 묶음을 더함 |

(위 표는 2026-12-05에 사용자가 정함. 배포 줄의 "지금"은 2026-12-17에 사용자가 정함)

## 명령

```bash
cd infra
docker compose up -d --build --wait                         # 로컬에서 전체
docker compose stop                                          # 멈춤. 데이터는 남는다

cd oci/terraform                                             # 보관한 쪽은 aws/terraform
terraform fmt -recursive && terraform validate               # 서식과 문법
tflint --init && tflint                                      # 규칙 (설정은 그 폴더의 .tflint.hcl)
```

서버를 처음 만들 때는 순서가 있다. 금고도 Terraform이 만들므로 먼저 전부 만들고, 비어 있는 금고와 이미지를 채운 뒤 배포한다. 처음 켜진 서버는 금고가 비어 컨테이너 없이 기다린다. 자세한 것은 `oci/README.md`의 "처음 띄우기".

```bash
# 저장소의 맨 위에서
terraform -chdir=infra/oci/terraform plan -out=tfplan            # 1. 바뀔 것을 본다
terraform -chdir=infra/oci/terraform apply tfplan                #    사용자가 승인한 뒤에만
infra/oci/scripts/create-secrets.sh                              # 2. 서버의 비밀번호를 금고에 (처음 한 번)
                                                             # 3. 이미지는 Actions(cd)가 main 의 커밋마다 만들어 GHCR 에 올림
                                                             # 4. 새 GHCR 패키지는 비공개라 GitHub 에서 공개로 바꿈
infra/oci/scripts/deploy.sh main                                 # 5. 그 커밋의 이미지를 확인해 금고에 이름을 적고 띄움

infra/oci/scripts/deploy.sh <브랜치>                              # 다시 배포. 원격의 그 브랜치 끝 커밋. main 이 아니면 먼저 gh workflow run cd.yml --ref <브랜치>
infra/oci/scripts/factory.sh status|start|stop                   # 서버의 공장(게임 시계)을 보고 켜고 멈춤. 배포 뒤에는 멈춘 채로 뜬다
infra/oci/scripts/tunnel.sh                                      # 서버의 core 를 내 컴퓨터의 18080 으로 이음. 공장 화면을 볼 때
infra/oci/scripts/ssh.sh                                         # Bastion 을 거쳐 서버에 들어감
infra/oci/scripts/run-on-server.sh <초> "<명령>"                  # 서버에 명령 하나를 Run Command 로 보냄
# 두 스크립트는 기본으로 app 서버에 닿는다. 다른 서버는 SERVER=db 나 SERVER=agent 를 앞에 붙인다
```

## 규칙의 위치

`infra/.claude/rules/`의 파일은 해당 경로의 파일을 다룰 때 읽힌다.

| 파일 | 내용 | 대상 경로 |
| --- | --- | --- |
| `terraform.md` | 버전, 파일 나누기, 이름과 태그, 비밀값, 데이터를 지키는 법, 검사 | `*/terraform/**` |
| `compose.md` | 공통과 덧붙이는 파일, 포트, 이미지 버전, 환경 변수, 상태 검사 | `docker-compose.yml`, `docker-compose.prod.yml`, `rabbitmq/**` |
| `scripts.md` | 셸 스크립트 | `server/**`, `*/server/**`, `*/scripts/**` |

## 지킬 것

- `terraform apply`와 `destroy`는 실행할 때마다 사용자에게 묻는다. 묻기 전에 `plan`의 결과(만들고, 바꾸고, 지우는 것의 수와 목록)를 보여 준다.
- `.env`, `*.tfvars`, `*.tfstate`를 읽거나 화면에 찍지 않는다. 비밀번호를 꺼내 보는 것은 사용자가 직접 한다.
- 들어오는 포트를 열거나, 브로커나 DB를 밖에 드러내는 변경은 먼저 묻는다. 브로커는 외부에 노출하지 않는다(루트 규칙).
- 비용이 생기는 리소스(NAT, 유료 로드 밸런서, 무료 한도를 넘는 서버, 유료 금고)를 더하기 전에 월 비용을 적어 묻는다.
- 서버를 새로 만드는 변경(`plan`에 `must be replaced`)은 Oracle 데이터가 사라지므로 먼저 묻는다.
- 계정에 이미 있는 다른 리소스는 건드리지 않는다. 이 프로젝트의 것은 모두 `mini-erp-mes` 구획 안에 둔다. 테넌시에 두어야 하는 것(구획, 동적 그룹, 정책, 예산)만 밖에 있다.
- 무료 한도(Always Free)를 넘는 리소스나 크기는 더하기 전에 묻는다.
