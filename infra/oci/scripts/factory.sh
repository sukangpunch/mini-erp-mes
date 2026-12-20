#!/bin/bash
# 내 컴퓨터에서 서버의 공장을 켜고 멈춘다. 게임 시계만 멈추고 core 와 시뮬레이터는 켜 둔다(CLK-09, 2026-12-05에 사용자가 정함).
#   infra/oci/scripts/factory.sh status   # 지금 게임 시각과 멈췄는지
#   infra/oci/scripts/factory.sh start    # 켠다. 이미 흐르면 그대로
#   infra/oci/scripts/factory.sh stop     # 멈춘다. 이미 멈췄으면 그대로
# 배포한 뒤의 서버는 멈춘 채로 뜬다. core 의 포트를 열지 않으므로 Run Command 로 서버 안에서 core 를 부른다
set -euo pipefail

ACTION="${1:-}"
case "$ACTION" in
  status) request="curl -sS --fail-with-body localhost:8080/api/game-clock" ;;
  start|stop) request="curl -sS --fail-with-body -X POST localhost:8080/api/game-clock/$ACTION" ;;
  *)
    echo "쓰는 법: $0 status|start|stop" >&2
    exit 2
    ;;
esac

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
# 공장(core)은 app 서버에만 있다. 셸에 남은 SERVER 가 대상을 바꾸지 않게 고정한다
SERVER=app exec "$ROOT/infra/oci/scripts/run-on-server.sh" 60 "$request"
