#!/bin/bash
# 서버가 쓸 계정과 비밀번호를 SSM Parameter Store 에 넣는다. 내 컴퓨터에서 한 번 돌린다.
# 비밀번호는 무작위로 새로 만들어 바로 넣고 화면에 찍지 않는다(2026-12-05에 사용자가 정함). 로컬의 infra/.env 와는 다르다.
# 이미 있는 칸은 그대로 둔다. 꺼내 보려면: aws ssm get-parameter --with-decryption --name /mini-erp-mes/ORACLE_PASSWORD
# Terraform 이 만들지 않는 것은 비밀번호가 상태 파일에 남지 않게 하려는 것이다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"

put() {
  local name="$1" type="$2" value="$3"
  if aws ssm get-parameter --region "$REGION" --name "/$PROJECT/$name" >/dev/null 2>&1; then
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
