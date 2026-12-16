#!/bin/bash
# 서버에서 infra/server/up.sh oci 를 돌려 저장소, .env, 이미지를 새로 맞추고 다시 띄운다. Run Command 로 보내므로 포트가 필요 없다.
# 볼륨까지 지우고 띄우므로 서버의 DB 와 게임 시계가 처음부터 다시 시작한다(2026-12-05에 사용자가 정함)
#   infra/oci/scripts/deploy.sh          # 서버의 저장소를 지금 로컬의 브랜치로 맞춰서
#   infra/oci/scripts/deploy.sh <브랜치>  # 다른 브랜치로
# push-images.sh 를 돌린 브랜치에서 그대로 돌린다. 그래야 이미지와 Compose 설정이 같은 커밋에서 나온다.
# 처음 띄울 때 Oracle 은 몇 분 걸리므로 20분까지 기다린다. 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
REF="${1:-$(git -C "$ROOT" rev-parse --abbrev-ref HEAD)}"

# 돌아오는 결과는 끝의 1KB 뿐이라 서버의 기록 파일에 다 남기고 끝만 돌려받는다. 실패하면 그 종료 코드로 끝난다
exec "$ROOT/infra/oci/scripts/run-on-server.sh" 1200 \
  "sudo PROJECT=$PROJECT /opt/$PROJECT/infra/server/up.sh oci $REF > /tmp/deploy.log 2>&1; code=\$?; tail -c 900 /tmp/deploy.log; exit \$code"
