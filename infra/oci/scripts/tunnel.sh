#!/bin/bash
# 서버의 core(127.0.0.1:8080)를 내 컴퓨터의 포트로 잇는다. Bastion 을 거치므로 서버에 문을 열지 않는다(SCR-05, 2026-12-06에 사용자가 정함)
#   infra/oci/scripts/tunnel.sh          # 내 컴퓨터의 18080 으로
#   infra/oci/scripts/tunnel.sh 19090    # 다른 포트로
# 이어 둔 채로 다른 창에서 웹을 띄운다: cd web && CORE_URL=http://localhost:18080 npm run dev
# 로컬의 core 가 쓰는 8080 과 겹치지 않게 기본 포트를 18080 으로 둔다. Ctrl+C 로 끊는다. 세션은 3시간 뒤 닫힌다
set -euo pipefail

LOCAL_PORT="${1:-18080}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"

echo "서버의 core 를 http://localhost:$LOCAL_PORT 로 잇습니다" >&2
# core 는 app 서버에만 있다. 셸에 남은 SERVER 가 대상을 바꾸지 않게 고정한다
SERVER=app exec "$ROOT/infra/oci/scripts/ssh.sh" -N -L "$LOCAL_PORT:127.0.0.1:8080"
