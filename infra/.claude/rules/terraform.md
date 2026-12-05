---
description: infra의 Terraform 코드를 쓰거나 고칠 때의 규칙 (버전, 파일, 이름, 비밀값, 데이터, 검사)
paths:
  - "terraform/**"
---

# Terraform

## 버전

- Terraform과 provider의 버전을 고정한다. Terraform은 `~> 1.15.8`, provider는 정확한 버전이다. 올릴 때는 공식 릴리스에서 확인하고 `versions.tf`의 주석에 확인한 날을 적는다.
- `.terraform.lock.hcl`은 커밋한다. 다른 컴퓨터와 CI가 같은 provider를 받게 한다.
- CI(`ci-infra.yml`)의 Terraform과 TFLint의 버전을 함께 고친다.

## 파일

한 폴더에 관심사마다 파일 하나다. 모듈과 환경 폴더는 쓰지 않는다. 환경이 하나(서버 한 대)라서다(2026-12-05에 사용자가 정함). 환경이 둘이 되면 모듈로 나눈다.

| 파일 | 내용 |
| --- | --- |
| `versions.tf` | Terraform과 provider의 버전, provider 설정과 공통 태그 |
| `variables.tf` | 변수. 모두 `description`과 `type`을 단다 |
| `network.tf` | VPC, 서브넷, 게이트웨이, 라우팅, 보안그룹 |
| `iam.tf` | 서버의 IAM 역할과 정책 |
| `server.tf` | EC2 |
| `budget.tf` | 예산 알림 |
| `outputs.tf` | 출력. 모두 `description`을 단다 |
| `user_data.sh.tftpl` | 서버를 처음 켤 때의 스크립트 |

새 리소스가 이 중 어디에도 맞지 않으면 관심사의 이름으로 파일을 더한다(`dns.tf`, `backup.tf`).

## 이름과 태그

- 리소스의 Terraform 이름은 snake_case이고, 그 종류에 하나뿐이면 `main`이나 역할(`server`, `public`)로 짓는다.
- AWS에 보이는 이름은 `${var.project}` 또는 `${var.project}-{역할}`이다.
- 공통 태그(`Project`, `ManagedBy`)는 provider의 `default_tags`가 단다. 리소스에는 `Name`만 단다.
- 주석은 한국어로 쓰고, 코드만 봐서는 알 수 없는 이유를 적는다. AWS에 보이는 설명(`description`)은 AWS가 받는 글자 때문에 영어로 쓴다.

## 비밀값

- 비밀번호와 토큰은 Terraform이 만들지 않는다. 상태 파일과 `user_data`에 그대로 남는다. `infra/scripts/create-secrets.sh`가 SSM Parameter Store에 넣고 서버가 읽는다(2026-12-05에 사용자가 정함).
- `terraform.tfvars`에는 메일 주소처럼 저장소에 올리지 않을 값만 둔다. 커밋하지 않고, 예시는 `terraform.tfvars.example`로 남긴다.
- IAM 정책은 필요한 것만 연다. 파라미터는 `/${var.project}/*`만 읽고, KMS 복호화는 SSM을 거칠 때만 허용한다.

## 데이터

- Oracle 데이터는 서버의 디스크에 있어 서버를 새로 만들면 사라진다. 지금은 사라져도 된다. 클라우드를 옮길 때나 에이전트를 붙인 뒤 데이터를 지키는 구조를 다시 정한다(2026-12-05에 사용자가 정함).
- 서버의 이미지(`ami_id`)는 변수로 고정한다. 최신을 따라가게 하면 새 이미지가 나올 때마다 서버를 새로 만들자고 한다.
- `plan`에 `must be replaced`가 보이면, 데이터가 사라진다는 것을 알리고 적용하기 전에 묻는다.
- 운영체제의 보안 업데이트는 지금 하지 않는다. 들어오는 포트가 없어 위험이 작다. 어떻게 할지는 데이터를 지키는 구조와 함께 다시 정한다(2026-12-05에 사용자가 정함). 후보는 서버가 스스로 업데이트하는 것과, 한 달에 한 번쯤 `ami_id`를 바꿔 갈아 끼우는 것이다. Amazon Linux 2023의 새 이미지는 한 달에 7~8번 나온다(2026-09~12에 센 것).

## 검사

- 고친 뒤에는 `terraform fmt -recursive`, `terraform validate`, `tflint`를 통과시킨다. CI도 같은 것을 돌린다(2026-12-05에 사용자가 정함).
- TFLint의 규칙은 `.tflint.hcl`에 있고 VS Code의 TFLint 확장도 같은 파일을 본다. 규칙을 끌 때는 그 자리에 이유를 적는다.
- `plan`은 `-out`으로 저장하고, `apply`는 그 파일로 한다. 보여 드린 계획과 실제로 바뀌는 것이 같게 한다.
