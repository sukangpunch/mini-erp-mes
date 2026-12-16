#!/bin/bash
# 서버의 core(127.0.0.1:8080)를 내 컴퓨터의 포트로 잇는다. SSM 으로 이으므로 서버에 문을 열지 않는다(SCR-05, 2026-12-06에 사용자가 정함)
#   infra/aws/scripts/tunnel.sh          # 내 컴퓨터의 18080 으로
#   infra/aws/scripts/tunnel.sh 19090    # 다른 포트로
# 이어 둔 채로 다른 창에서 웹을 띄운다: cd web && CORE_URL=http://localhost:18080 npm run dev
# 로컬의 core 가 쓰는 8080 과 겹치지 않게 기본 포트를 18080 으로 둔다. Ctrl+C 로 끊는다.
# AWS CLI 와 함께 session-manager-plugin 이 깔려 있어야 한다
set -euo pipefail

LOCAL_PORT="${1:-18080}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TF="$ROOT/infra/aws/terraform"
INSTANCE="$(terraform -chdir="$TF" output -raw instance_id)"
# 서버를 만든 리전을 Terraform 에서 읽는다. 환경 변수의 리전과 어긋나면 서버를 찾지 못한다
REGION="$(terraform -chdir="$TF" output -raw region)"

echo "서버의 core 를 http://localhost:$LOCAL_PORT 로 잇습니다 ($INSTANCE, $REGION)"
exec aws ssm start-session --region "$REGION" --target "$INSTANCE" \
  --document-name AWS-StartPortForwardingSession \
  --parameters "portNumber=8080,localPortNumber=$LOCAL_PORT"
