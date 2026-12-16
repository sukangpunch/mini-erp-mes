#!/bin/bash
# 내 컴퓨터에서 서버의 공장을 켜고 멈춘다. 게임 시계만 멈추고 core 와 시뮬레이터는 켜 둔다(CLK-09, 2026-12-05에 사용자가 정함).
#   infra/aws/scripts/factory.sh status   # 지금 게임 시각과 멈췄는지
#   infra/aws/scripts/factory.sh start    # 켠다. 이미 흐르면 그대로
#   infra/aws/scripts/factory.sh stop     # 멈춘다. 이미 멈췄으면 그대로
# 배포한 뒤의 서버는 멈춘 채로 뜬다. core 의 포트를 열지 않으므로 SSM 으로 서버 안에서 core 를 부른다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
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
TF="$ROOT/infra/aws/terraform"
INSTANCE="$(terraform -chdir="$TF" output -raw instance_id)"
REGION="$(terraform -chdir="$TF" output -raw region)"

command_id="$(aws ssm send-command --region "$REGION" --instance-ids "$INSTANCE" \
  --document-name AWS-RunShellScript --comment "$PROJECT factory $ACTION" \
  --parameters "commands=[\"$request\"],executionTimeout=[\"60\"]" \
  --query 'Command.CommandId' --output text)"

# 보낸 직후에는 아직 기록이 없어 잠깐 실패한다. 몇 초면 끝나므로 2초씩 열 번까지만 묻는다
status=Pending
for _ in $(seq 1 10); do
  sleep 2
  status="$(aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
    --query Status --output text 2>/dev/null || echo Pending)"
  case "$status" in
    Pending|InProgress|Delayed) ;;
    *) break ;;
  esac
done

case "$status" in
  Pending|InProgress|Delayed)
    # 서버가 아직 받지 않았거나 도는 중이다. 결과를 모르는 채로 멈췄다고 말하지 않는다
    echo "아직 끝나지 않았다. 나중에 다시 본다: aws ssm get-command-invocation --region $REGION --command-id $command_id --instance-id $INSTANCE" >&2
    exit 1
    ;;
esac

aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
  --query '[StandardOutputContent,StandardErrorContent]' --output text || true
echo "결과: $status"
[ "$status" = "Success" ]
