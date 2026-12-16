#!/bin/bash
# 서버에서 infra/server/up.sh aws 를 돌려 저장소, .env, 이미지를 새로 맞추고 다시 띄운다. SSM 으로 보내므로 포트가 필요 없다.
# 볼륨까지 지우고 띄우므로 서버의 DB 와 게임 시계가 처음부터 다시 시작한다(2026-12-05에 사용자가 정함)
#   infra/aws/scripts/deploy.sh          # 서버의 저장소를 지금 로컬의 브랜치로 맞춰서
#   infra/aws/scripts/deploy.sh <브랜치>  # 다른 브랜치로
# push-images.sh 를 돌린 브랜치에서 그대로 돌린다. 그래야 이미지와 Compose 설정이 같은 커밋에서 나온다.
# 끝날 때까지 기다리고, 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
REF="${1:-$(git -C "$ROOT" rev-parse --abbrev-ref HEAD)}"
TF="$ROOT/infra/aws/terraform"
INSTANCE="$(terraform -chdir="$TF" output -raw instance_id)"
# 서버를 만든 리전을 Terraform 에서 읽는다. 환경 변수의 리전과 어긋나면 서버를 찾지 못한다
REGION="$(terraform -chdir="$TF" output -raw region)"

command_id="$(aws ssm send-command --region "$REGION" --instance-ids "$INSTANCE" \
  --document-name AWS-RunShellScript --comment "$PROJECT deploy $REF" \
  --parameters "commands=[\"PROJECT=$PROJECT AWS_REGION=$REGION /opt/$PROJECT/infra/server/up.sh aws $REF\"],executionTimeout=[\"1200\"]" \
  --query 'Command.CommandId' --output text)"
echo "보냄: $command_id ($INSTANCE, $REGION, $REF)"

# AWS CLI 의 기다리기는 약 100초에서 멈추는데, 처음 띄울 때 Oracle 은 몇 분 걸린다. 끝날 때까지 직접 묻는다.
# 조회가 계속 실패하면(권한, 만료된 자격 증명) 끝없이 돌지 않게 여섯 번에서 멈춘다
failures=0
while true; do
  if status="$(aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
    --query Status --output text 2>/tmp/deploy-status.err)"; then
    failures=0
  else
    failures=$((failures + 1))
    # 보낸 직후에는 아직 기록이 없어 잠깐 실패한다
    if [ "$failures" -ge 6 ]; then
      cat /tmp/deploy-status.err >&2
      exit 1
    fi
    status=Pending
  fi
  case "$status" in
    Pending|InProgress|Delayed) sleep 10 ;;
    *) break ;;
  esac
done

aws ssm get-command-invocation --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
  --query '[StandardOutputContent,StandardErrorContent]' --output text
echo "결과: $status"
[ "$status" = "Success" ]
