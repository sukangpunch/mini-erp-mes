#!/bin/bash
# 서버에서 infra/server/start.sh 를 돌려 저장소, .env, 이미지를 새로 맞추고 다시 띄운다. SSM 으로 보내므로 포트가 필요 없다.
#   infra/scripts/deploy.sh          # 서버의 저장소를 main 으로 맞춰서
#   infra/scripts/deploy.sh <브랜치>  # 머지 전의 브랜치로 시험할 때
# 끝날 때까지 기다리고, 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
REF="${1:-main}"
INSTANCE="$(terraform -chdir="$ROOT/infra/terraform" output -raw instance_id)"

command_id="$(aws ssm send-command --region "$REGION" --instance-ids "$INSTANCE" \
  --document-name AWS-RunShellScript --comment "$PROJECT deploy $REF" \
  --parameters "commands=[\"/opt/$PROJECT/infra/server/start.sh $REF\"],executionTimeout=[\"1200\"]" \
  --query 'Command.CommandId' --output text)"
echo "보냄: $command_id ($INSTANCE, $REF)"

# AWS CLI 의 기다리기는 약 100초에서 멈추는데, 처음 띄울 때 Oracle 은 몇 분 걸린다. 끝날 때까지 직접 묻는다
while true; do
  status="$(aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
    --query Status --output text 2>/dev/null || echo Pending)"
  case "$status" in
    Pending|InProgress|Delayed) sleep 10 ;;
    *) break ;;
  esac
done

aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
  --query '[StandardOutputContent,StandardErrorContent]' --output text
echo "결과: $status"
[ "$status" = "Success" ]
