#!/bin/bash
# 서버에서 infra/server/start.sh 를 돌려 새 이미지와 설정으로 다시 띄운다. SSM 으로 보내므로 포트가 필요 없다.
#   infra/scripts/deploy.sh          # 서버가 받아 둔 브랜치 그대로
#   infra/scripts/deploy.sh main     # 저장소를 main 으로 바꿔서
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
REF="${1:-}"
INSTANCE="$(terraform -chdir="$ROOT/infra/terraform" output -raw instance_id)"

command_id="$(aws ssm send-command --region "$REGION" --instance-ids "$INSTANCE" \
  --document-name AWS-RunShellScript --comment "$PROJECT deploy" \
  --parameters "commands=[\"/opt/$PROJECT/infra/server/start.sh $REF\"],executionTimeout=[\"1200\"]" \
  --query 'Command.CommandId' --output text)"
echo "보냄: $command_id ($INSTANCE)"

aws ssm wait command-executed --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" || true
aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
  --query '[Status,StandardOutputContent,StandardErrorContent]' --output text
