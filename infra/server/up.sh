#!/bin/bash
# 서버에서 root 로 돈다. 처음 켤 때(user_data)와 배포할 때(infra/{클라우드}/scripts/deploy.sh) 같은 길로 띄운다.
# 두 클라우드가 함께 쓴다. 다른 것은 .env 를 만드는 법뿐이고 그것은 infra/{클라우드}/server/ 에 있다.
#   infra/server/up.sh oci            # 지금 받아 둔 저장소 그대로
#   infra/server/up.sh oci <커밋>      # 저장소를 그 커밋으로 바꾼 뒤(deploy.sh 가 넘긴다)
#   1. 커밋을 받으면 저장소를 그 커밋으로 바꾸고, 새로 받은 이 스크립트로 다시 시작한다
#   2. 그 클라우드의 금고에서 infra/.env 를 만든다
#   3. GHCR 에서 이미지를 받아 띄운다. 서버에서는 빌드하지 않는다(2026-12-05에 사용자가 정함)
#   4. 띄우기 전에 볼륨까지 지운다. 배포할 때마다 DB, 게임 시계, 브로커가 처음부터 시작한다(2026-12-05에 사용자가 정함)
set -euo pipefail

CLOUD="${1:?쓰는 법: $0 aws|oci [브랜치]}"
REF="${2:-}"
PROJECT="${PROJECT:-mini-erp-mes}"
ROOT="/opt/$PROJECT"
case "$CLOUD" in
  aws) WRITE_ENV="$ROOT/infra/aws/server/env-from-ssm.sh" ;;
  oci) WRITE_ENV="$ROOT/infra/oci/server/env-from-vault.sh" ;;
  *)
    echo "클라우드는 aws 나 oci 다: $CLOUD" >&2
    exit 2
    ;;
esac

cd "$ROOT"
if [ -n "$REF" ]; then
  git fetch --depth 1 origin "$REF"
  git checkout -q -B deploy FETCH_HEAD
  # 이 스크립트도 바뀌었을 수 있다. 읽던 도중의 옛 내용으로 이어 가지 않게 새 것으로 다시 시작한다
  exec "$ROOT/infra/server/up.sh" "$CLOUD"
fi

cd infra
umask 077
"$WRITE_ENV" > .env.new
mv .env.new .env

# 이미지 이름이 없으면 로컬용 이름(…:local)으로 받으려다 알 수 없는 오류로 멈춘다. 먼저 알아보기 쉽게 멈춘다
for variable in CORE_IMAGE SIMULATOR_IMAGE ORACLE_PASSWORD APP_USER_PASSWORD RABBITMQ_USER RABBITMQ_PASSWORD JWT_PRIVATE_KEY JWT_PUBLIC_KEY; do
  if ! grep -q "^$variable=" .env; then
    echo "금고에 $variable 이 없다. infra/$CLOUD/scripts 의 create-secrets.sh 를 먼저 돌리고 deploy.sh 로 띄운다" >&2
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
