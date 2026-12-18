#!/bin/bash
# 서버가 쓸 계정과 비밀번호를 SSM Parameter Store 에 넣는다. 내 컴퓨터에서 한 번 돌린다.
# 비밀번호는 무작위로 새로 만들어 바로 넣고 화면에 찍지 않는다(2026-12-05에 사용자가 정함). 로컬의 값(infra/docker-compose.local.yml)과는 다르다.
# 이미 있는 칸은 그대로 둔다. 꺼내 보려면: aws ssm get-parameter --with-decryption --name /mini-erp-mes/ORACLE_PASSWORD
# Terraform 이 만들지 않는 것은 비밀번호가 상태 파일에 남지 않게 하려는 것이다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"

exists() {
  aws ssm get-parameter --region "$REGION" --name "/$PROJECT/$1" >/dev/null 2>&1
}

put() {
  local name="$1" type="$2" value="$3"
  if exists "$name"; then
    echo "이미 있음: /$PROJECT/$name"
  else
    aws ssm put-parameter --region "$REGION" --name "/$PROJECT/$name" --type "$type" --value "$value" >/dev/null
    echo "넣음: /$PROJECT/$name ($type)"
  fi
}

# 영문과 숫자만 쓴다. .env 와 Oracle 의 비밀번호 규칙에서 따옴표를 고민하지 않게 한다
random_password() {
  LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 24
}

put APP_USER String mes
put RABBITMQ_USER String mes
put ORACLE_PASSWORD SecureString "$(random_password)"
put APP_USER_PASSWORD SecureString "$(random_password)"
put RABBITMQ_PASSWORD SecureString "$(random_password)"
# 처음 뜰 때 core 가 만드는 관리자 계정(AUTH-06)
put ADMIN_LOGIN_ID String admin
put ADMIN_PASSWORD SecureString "$(random_password)"

# JWT 키 쌍(AUTH-02). 서명 키(개인 키)는 PKCS#8, 검증 키(공개 키)는 X.509 의 DER 을 base64 한 줄로 넣는다.
# 둘은 짝이어야 하므로 서명 키가 없을 때만 함께 만든다. 이름과 쓰는 법은 oci/scripts/create-secrets.sh 와 같다
if exists JWT_PRIVATE_KEY; then
  echo "이미 있음: /$PROJECT/JWT_PRIVATE_KEY"
  exists JWT_PUBLIC_KEY || { echo "JWT_PRIVATE_KEY 는 있는데 JWT_PUBLIC_KEY 가 없습니다. 둘 다 지우고 다시 돌리세요" >&2; exit 1; }
  echo "이미 있음: /$PROJECT/JWT_PUBLIC_KEY"
else
  ! exists JWT_PUBLIC_KEY || { echo "JWT_PUBLIC_KEY 는 있는데 JWT_PRIVATE_KEY 가 없습니다. 둘 다 지우고 다시 돌리세요" >&2; exit 1; }
  jwt_private="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -outform DER | base64 | tr -d '\n')"
  jwt_public="$(printf '%s' "$jwt_private" | base64 -d | openssl pkey -inform DER -pubout -outform DER | base64 | tr -d '\n')"
  put JWT_PRIVATE_KEY SecureString "$jwt_private"
  put JWT_PUBLIC_KEY String "$jwt_public"
fi
