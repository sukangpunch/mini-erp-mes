#!/bin/bash
# 서버에서 root 로 돈다. 처음 켤 때(user_data)와 배포할 때(infra/scripts/deploy.sh) 같은 길로 띄운다.
#   1. 인자로 브랜치를 받으면 저장소를 그 브랜치로 바꾼다
#   2. SSM Parameter Store 의 /{프로젝트}/ 칸을 infra/.env 로 옮긴다. 칸 이름의 마지막 조각이 변수 이름이다
#   3. GHCR 에서 이미지를 받아 띄운다. 서버에서는 빌드하지 않는다(2026-12-05에 사용자가 정함)
#   4. 띄우기 전에 볼륨까지 지운다. 배포할 때마다 DB, 게임 시계, 브로커가 처음부터 시작한다(2026-12-05에 사용자가 정함)
# Oracle Cloud 로 옮기면 2번만 OCI Vault 를 읽게 바꾼다. Compose 는 .env 만 본다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"
REF="${1:-}"
ROOT="/opt/$PROJECT"

cd "$ROOT"
if [ -n "$REF" ]; then
  git fetch --depth 1 origin "$REF"
  git checkout -q -B deploy FETCH_HEAD
fi

cd infra
umask 077
aws ssm get-parameters-by-path --region "$REGION" --path "/$PROJECT/" --with-decryption \
  --query 'Parameters[].[Name,Value]' --output text \
  | while IFS=$'\t' read -r name value; do printf '%s=%s\n' "${name##*/}" "$value"; done > .env.new
mv .env.new .env

# 이미지 이름이 없으면 로컬용 이름(…:local)으로 받으려다 알 수 없는 오류로 멈춘다. 먼저 알아보기 쉽게 멈춘다
for variable in CORE_IMAGE SIMULATOR_IMAGE ORACLE_PASSWORD APP_USER_PASSWORD RABBITMQ_USER RABBITMQ_PASSWORD; do
  if ! grep -q "^$variable=" .env; then
    echo "SSM 의 /$PROJECT/$variable 이 없다. create-secrets.sh 와 push-images.sh 를 먼저 돌린다" >&2
    exit 1
  fi
done

docker compose pull --quiet
# 시뮬레이터는 아직 이어 갈 상태를 저장하지 않아 다시 뜨면 순번을 1부터 다시 매긴다. 앞 실행의 사건이 DB에 남아 있으면
# 수집기가 새 사건을 같은 순번의 중복으로 버리므로 모두 지우고 시작한다. 받은 이미지는 남는다
docker compose down -v --remove-orphans
# 처음에는 Oracle 이 데이터베이스를 만드느라 몇 분 걸린다
docker compose up -d --no-build --wait --wait-timeout 900
docker compose ps
