#!/bin/bash
# 서버가 쓸 계정과 비밀번호를 OCI Vault 에 넣는다(2026-12-16에 사용자가 정함). 내 컴퓨터에서 terraform apply 뒤에 한 번 돌린다.
# 비밀번호는 무작위로 새로 만들어 바로 넣고 화면에 찍지 않는다(2026-12-05에 사용자가 정함). 로컬의 infra/.env 와는 다르다.
# 이미 있는 비밀은 그대로 둔다. Terraform 이 만들지 않는 것은 비밀번호가 상태 파일에 남지 않게 하려는 것이다.
# 꺼내 보려면: oci secrets secret-bundle get-secret-bundle-by-name --vault-id <vault_id> --secret-name ORACLE_PASSWORD
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TF="$ROOT/infra/oci/terraform"
REGION="$(terraform -chdir="$TF" output -raw region)"
COMPARTMENT="$(terraform -chdir="$TF" output -raw compartment_id)"
VAULT="$(terraform -chdir="$TF" output -raw vault_id)"
KEY="$(terraform -chdir="$TF" output -raw key_id)"

put() {
  local name="$1" value="$2"
  if [ -n "$(oci vault secret list --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" \
    --name "$name" --lifecycle-state ACTIVE --query 'data[0].id' --raw-output 2>/dev/null)" ]; then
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
