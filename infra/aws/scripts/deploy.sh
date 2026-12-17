#!/bin/bash
# 내 컴퓨터에서 돈다. 원격 저장소의 한 커밋을 서버에 띄운다. 이미지는 GitHub Actions(.github/workflows/images.yml)가 그 커밋으로 만들어 둔 것이다(#193).
# 쓰는 법과 하는 일은 infra/oci/scripts/deploy.sh 와 같다. 금고가 SSM 이고 명령을 SSM 으로 보낸다
#   infra/aws/scripts/deploy.sh          # 원격에 있는 지금 브랜치의 끝 커밋
#   infra/aws/scripts/deploy.sh <브랜치>  # 다른 브랜치의 끝 커밋. main 이 아니면 먼저 `gh workflow run images.yml --ref <브랜치>`
# 볼륨까지 지우고 띄우므로 서버의 DB 와 게임 시계가 처음부터 다시 시작한다(2026-12-05에 사용자가 정함)
# 끝날 때까지 기다리고, 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
OWNER="${GHCR_OWNER:-sukangpunch}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
REF="${1:-$(git -C "$ROOT" rev-parse --abbrev-ref HEAD)}"
TF="$ROOT/infra/aws/terraform"
INSTANCE="$(terraform -chdir="$TF" output -raw instance_id)"
# 서버를 만든 리전을 Terraform 에서 읽는다. 환경 변수의 리전과 어긋나면 서버를 찾지 못한다
REGION="$(terraform -chdir="$TF" output -raw region)"

# 로컬이 아니라 원격의 브랜치 끝을 쓴다. 이미지는 원격의 커밋으로만 만들어진다
git -C "$ROOT" fetch --quiet origin "$REF"
COMMIT="$(git -C "$ROOT" rev-parse FETCH_HEAD)"
TAG="${COMMIT:0:7}"

# 둘 다 있는지 먼저 본다. 하나만 바뀌면 서버가 다른 커밋의 core 와 시뮬레이터를 함께 띄운다
for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  if ! docker manifest inspect "$image" >/dev/null 2>&1; then
    echo "GHCR 에 $image 이 없다. Actions 의 images 가 끝났는지 보고, main 이 아니면 gh workflow run images.yml --ref $REF 로 만든다" >&2
    exit 1
  fi
done
for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  variable="$(echo "$part" | tr '[:lower:]' '[:upper:]')_IMAGE"
  aws ssm put-parameter --region "$REGION" --name "/$PROJECT/$variable" --type String --value "$image" --overwrite >/dev/null
  echo "적음: $image → /$PROJECT/$variable"
done

command_id="$(aws ssm send-command --region "$REGION" --instance-ids "$INSTANCE" \
  --document-name AWS-RunShellScript --comment "$PROJECT deploy $COMMIT" \
  --parameters "commands=[\"PROJECT=$PROJECT AWS_REGION=$REGION /opt/$PROJECT/infra/server/up.sh aws $COMMIT\"],executionTimeout=[\"1200\"]" \
  --query 'Command.CommandId' --output text)"
echo "보냄: $command_id ($INSTANCE, $REGION, $COMMIT)"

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
