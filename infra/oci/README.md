# 서버 (Oracle Cloud)

지금 쓰는 곳입니다(2026-12-16부터). 두 클라우드가 함께 쓰는 Compose 와 띄우는 순서(`infra/server/up.sh`)는 `infra/`에 있고, 이 폴더에는 Oracle Cloud 에 묶인 것(Terraform, 금고에서 `.env` 만들기, 서버에 닿는 스크립트)만 있습니다.

오사카 리전(홈 리전)의 무료 ARM 서버 세 대(VM.Standard.A1.Flex)를 씁니다. app 은 OCPU 2, 메모리 12GB이고 db와 agent는 OCPU 1, 메모리 6GB이며 디스크는 각 50GB입니다. 같은 Compose로 넷을 app 한 대에 띄울 곳입니다. 세 대 모두 OCI CLI로 먼저 만들어 Docker와 OCI CLI만 깔려 있고, 아직 아무것도 띄우지 않았습니다. 저장소(`/opt/mini-erp-mes`)도 없어 `deploy.sh`는 그 전에는 돌지 않습니다. 인터넷에서 들어오는 포트는 없습니다. 들어가기와 터널은 OCI Bastion을 거치고, 배포와 공장 켜기, 멈추기는 Run Command로 보냅니다. 서버는 이미지를 빌드하지 않고 GHCR에서 받기만 합니다. 정한 것과 이유는 `infra/CLAUDE.md`의 "서버의 구성"에 있습니다. 2026-12-16에 AWS에서 옮겼습니다.

준비할 것:
- OCI CLI(`brew install oci-cli`)와 API 키. `~/.oci/config`의 `DEFAULT` 프로필로 붙습니다(`oci setup config`, 또는 콘솔의 "API 키 추가"가 보여 주는 설정을 붙여 넣음)
- Terraform 1.15
- SSH 키(`~/.ssh/id_ed25519`). 서버의 opc 계정과 Bastion 세션에 씁니다. 다른 키면 `terraform.tfvars`의 `ssh_public_key_path`와 `SSH_KEY` 환경 변수를 바꿉니다. 이미 떠 있는 서버에는 `apply`로 새 키가 들어가지 않으므로(시작 스크립트와 키는 처음 만들 때만 씀), `run-on-server.sh`로 서버의 `/home/opc/.ssh/authorized_keys`에 새 공개 키를 더합니다
- GHCR에 올릴 권한(`gh auth refresh -h github.com -s write:packages`)

**처음 띄우기**

금고도 Terraform이 만들므로 서버와 금고를 한 번에 만든 뒤 비밀과 이미지를 채우고 배포합니다. 서버가 처음 켜질 때는 금고가 비어 있어 컨테이너 없이 멈춰 있고(cloud-init 기록에 그 까닭이 남음), 마지막의 `deploy.sh`가 띄웁니다.

```bash
cd infra/oci/terraform
cp terraform.tfvars.example terraform.tfvars   # 테넌시 OCID, 예산 알림 메일 (선택)
terraform init
terraform plan -out=tfplan                 # 1. 구획, 네트워크, Bastion, 금고, 권한, 서버
terraform apply tfplan
cd ../../..                                # 아래 명령은 저장소의 맨 위에서 돌린다

infra/oci/scripts/create-secrets.sh            # 2. 무작위 비밀번호를 Vault 에 (처음 한 번)
# 3. 이미지는 GitHub Actions(cd)가 main 의 커밋마다 ARM 으로 빌드해 GHCR 에 올린다. 태그는 커밋의 앞 7자리
# 4. GHCR의 새 패키지는 비공개로 만들어진다. GitHub의 패키지 설정에서 둘 다 공개로 바꾼다(서버는 로그인 없이 받는다)
#    맥에서 먼저 만든 패키지면 같은 설정의 Manage Actions access 에서 이 저장소에 Write 를 준다(없으면 cd 가 올리지 못한다)
infra/oci/scripts/deploy.sh main               # 5. 그 커밋의 이미지를 확인해 이름을 Vault 에 적고, 서버가 .env 를 만들어 띄운다
```

서버마다의 크기, 장애 도메인, 디스크, 처음 켤 때 Compose 를 띄울지(`start_stack`)는 `variables.tf`의 `servers`에 있습니다. 합이 무료 한도(OCPU 4, 메모리 24GB, 부트 볼륨 200GB)를 넘으면 `plan`이 멈춥니다. 처음 켤 때 디스크를 끝까지 늘립니다(`oci-growfs`). 이미지가 15GB를 `/var/oled`에 따로 잡아 두어, 50GB 디스크에서 루트는 약 33GB입니다.

무료 ARM 서버는 자리가 모자라 `Out of host capacity`로 실패할 때가 많습니다. 이때는 서버만 빠지고 나머지는 만들어진 채로 남으므로, 다시 `apply`하면 서버만 다시 요청합니다. 2026-12-16에서 18일 사이에 겪은 것:

- 큰 서버 한 대(4/24, 2/12)는 이틀 내내 잡히지 않았습니다. 1/6은 밤과 새벽에 몇 번 잡혀, 작은 서버 여러 대로 나눴습니다.
- 키우기는 그 서버가 있는 물리 호스트에 자리가 있어야 합니다. 실패하면 서버는 그대로 켜져 있습니다. app 을 1/6에서 2/12로 키우는 데 약 27시간, 230번이 걸렸습니다. 키우면 같은 서버가 재부팅만 합니다.
- 장애 도메인을 바꿔 가며 다시 시도합니다. 오사카는 가용 영역이 하나라 장애 도메인(`FAULT-DOMAIN-1`~`3`)만 바꿀 수 있습니다. 서버를 잡은 뒤에는 그 값을 `servers`에 적습니다. 값이 바뀌면 서버를 새로 만들자고 합니다.
- 디스크(부트 볼륨)는 늘릴 수만 있고 줄일 수 없습니다. 작게 만든 뒤 필요하면 늘립니다.
- 무료 A1은 홈 리전에서만 무료입니다. 다른 리전으로 옮기면 정가를 냅니다.

**다시 배포하기**

```bash
infra/oci/scripts/deploy.sh main                       # main 의 끝 커밋을 띄움
gh workflow run cd.yml --ref <브랜치>               # 머지 전의 브랜치를 서버에서 시험할 때: 먼저 이미지를 만들고
infra/oci/scripts/deploy.sh <브랜치>                    #   끝난 뒤에 띄움
```

`deploy.sh`는 원격에 있는 그 브랜치의 끝 커밋을 고르고, 그 커밋의 core와 시뮬레이터 이미지가 GHCR에 둘 다 있을 때만 Vault의 이미지 이름을 바꿉니다. 서버도 같은 커밋으로 저장소를 맞추므로 이미지와 Compose 설정이 같은 커밋에서 나옵니다. 이미지는 내 맥에서 만들지 않습니다. 깃에 올리지 않은 파일이 공개 이미지에 섞이지 않게 하려는 것입니다(#193). Run Command는 결과의 끝 1KB만 돌려주므로, 전체 기록은 서버의 `/tmp/deploy.log`에 있습니다.

배포할 때마다 서버의 DB, 게임 시계, 브로커가 처음부터 다시 시작합니다(2026-12-05에 사용자가 정함). 시뮬레이터가 이어 갈 상태를 저장하기 전에는 다시 뜬 시뮬레이터의 순번이 앞 실행과 겹쳐, 수집기가 새 사건을 중복으로 버리기 때문입니다. 배포가 아닌데 시뮬레이터가 혼자 다시 뜨는 경우(엔진이 멈춰 컨테이너가 다시 띄움, 서버를 다시 켬)는 이것으로 막지 못합니다.

**공장을 켜고 멈추기**

배포한 뒤의 공장은 게임 시계가 멈춘 채로 뜹니다. 켜야 흐릅니다(2026-12-05에 사용자가 정함). 멈춰도 core와 시뮬레이터는 켜져 있고 게임 시각만 머뭅니다.

```bash
infra/oci/scripts/factory.sh status            # 지금 게임 시각과 멈췄는지
infra/oci/scripts/factory.sh start             # 켠다. 이미 흐르면 그대로
infra/oci/scripts/factory.sh stop              # 멈춘다. 이미 멈췄으면 그대로
```

**공장 화면으로 보기**

서버에는 웹을 띄우지 않고 문도 열지 않습니다. Bastion을 거친 터널로 서버의 core를 내 컴퓨터에 잇고, 로컬의 웹 개발 서버가 그쪽을 보게 합니다(2026-12-06에 사용자가 정함).

처음이면 웹의 의존성부터 받습니다(`web/README.md`의 "띄우기").

```bash
infra/oci/scripts/tunnel.sh                                # 1. 서버의 core 를 http://localhost:18080 으로 이음. 이어 둔 채로 둔다
cd web && CORE_URL=http://localhost:18080 npm run dev  # 2. 다른 창에서. http://localhost:5173/mes 의 공장
```

공장이 무엇을 하는지는 서버의 셸(아래 "들어가기와 보기")에서 `cd /opt/mini-erp-mes/infra && sudo docker compose exec simulator simulator watch`로 봅니다.

**들어가기와 보기**

```bash
infra/oci/scripts/ssh.sh                       # Bastion 세션을 열고(1분쯤) 서버의 셸로. 나오면 세션을 지운다
infra/oci/scripts/run-on-server.sh 60 "sudo docker compose -f /opt/mini-erp-mes/infra/docker-compose.yml ps"   # 명령 하나만
```

처음 켤 때의 기록은 서버의 `/var/log/cloud-init-output.log`에 있습니다.

**멈추기와 지우기**

```bash
terraform -chdir=infra/oci/terraform destroy   # 서버, 네트워크, Bastion, 권한, 금고를 지움. 데이터도 사라짐
```

금고는 바로 지워지지 않고 7일 넘게 기다린 뒤 지워집니다. 그동안은 같은 이름의 금고를 다시 만들 수 있지만 비밀은 함께 사라집니다. 서버를 꺼 두어도 게임 시계는 흐르므로 끄지 않고 늘 켜 둡니다.

**비용**

| 무엇 | 월 |
| --- | ---: |
| Ampere A1 세 대 (합쳐서 OCPU 4, 메모리 24GB) | 0원 (Always Free) |
| 부트 볼륨 세 개 (합쳐서 150GB) | 0원 (Always Free, 합쳐서 200GB까지) |
| Vault 비밀, SOFTWARE 키, Bastion | 0원 |
| 합계 | 0원 |

무료 한도를 넘으면 1달러 예산 알림이 메일로 옵니다(`budget_email`을 적었을 때). 계정은 유료(Pay As You Go)로 바꿔 두었고, 그 계정의 무료 한도(OCPU 4, 메모리 24GB)는 사용자가 확인했습니다(2026-12-16). 무료 계정만 쓰는 문서의 한도(OCPU 2, 메모리 12GB)와 다릅니다.
