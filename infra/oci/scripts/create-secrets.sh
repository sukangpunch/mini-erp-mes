#!/bin/bash
# 서버가 쓸 계정과 비밀번호를 OCI Vault 에 넣는다(2026-12-16에 사용자가 정함). 내 컴퓨터에서 terraform apply 뒤에 한 번 돌린다.
# 비밀번호는 무작위로 새로 만들어 바로 넣고 화면에 찍지 않는다(2026-12-05에 사용자가 정함). 로컬의 값(infra/docker-compose.local.yml)과는 다르다.
# 이미 있는 비밀은 그대로 둔다. Terraform 이 만들지 않는 것은 비밀번호가 상태 파일에 남지 않게 하려는 것이다.
# 꺼내 보려면: oci secrets secret-bundle get-secret-bundle-by-name --vault-id <vault_id> --secret-name ORACLE_PASSWORD
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TF="$ROOT/infra/oci/terraform"
REGION="$(terraform -chdir="$TF" output -raw region)"
COMPARTMENT="$(terraform -chdir="$TF" output -raw compartment_id)"
VAULT="$(terraform -chdir="$TF" output -raw vault_id)"
KEY="$(terraform -chdir="$TF" output -raw key_id)"

exists() {
  [ -n "$(oci vault secret list --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" \
    --name "$1" --lifecycle-state ACTIVE --query 'data[0].id' --raw-output 2>/dev/null)" ]
}

put() {
  local name="$1" value="$2"
  if exists "$name"; then
    echo "이미 있음: $name"
  else
    oci vault secret create-base64 --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" --key-id "$KEY" \
      --secret-name "$name" --secret-content-content "$(printf '%s' "$value" | base64)" \
      --wait-for-state ACTIVE --wait-for-state FAILED >/dev/null
    echo "넣음: $name"
  fi
}

# 영문과 숫자만 쓴다. .env 와 Oracle 의 비밀번호 규칙에서 따옴표를 고민하지 않게 한다
random_password() {
  LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 24
}

put APP_USER mes
put RABBITMQ_USER mes
put ORACLE_PASSWORD "$(random_password)"
put APP_USER_PASSWORD "$(random_password)"
put RABBITMQ_PASSWORD "$(random_password)"
# 처음 뜰 때 core 가 만드는 관리자 계정(AUTH-06)
put ADMIN_LOGIN_ID admin
put ADMIN_PASSWORD "$(random_password)"

# JWT 키 쌍(AUTH-02). 서명 키(개인 키)는 PKCS#8, 검증 키(공개 키)는 X.509 의 DER 을 base64 한 줄로 넣는다.
# 둘은 짝이어야 하므로 서명 키가 없을 때만 함께 만든다
if exists JWT_PRIVATE_KEY; then
  echo "이미 있음: JWT_PRIVATE_KEY"
  exists JWT_PUBLIC_KEY || { echo "JWT_PRIVATE_KEY 는 있는데 JWT_PUBLIC_KEY 가 없습니다. 둘 다 지우고 다시 돌리세요" >&2; exit 1; }
  echo "이미 있음: JWT_PUBLIC_KEY"
else
  ! exists JWT_PUBLIC_KEY || { echo "JWT_PUBLIC_KEY 는 있는데 JWT_PRIVATE_KEY 가 없습니다. 둘 다 지우고 다시 돌리세요" >&2; exit 1; }
  jwt_private="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -outform DER | base64 | tr -d '\n')"
  jwt_public="$(printf '%s' "$jwt_private" | base64 -d | openssl pkey -inform DER -pubout -outform DER | base64 | tr -d '\n')"
  put JWT_PRIVATE_KEY "$jwt_private"
  put JWT_PUBLIC_KEY "$jwt_public"
fi
