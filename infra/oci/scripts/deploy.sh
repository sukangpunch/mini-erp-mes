#!/bin/bash
# 내 컴퓨터에서 돈다. 원격 저장소의 한 커밋을 서버에 띄운다. 이미지는 GitHub Actions(.github/workflows/cd.yml)가 그 커밋으로 만들어 둔 것이다(#193).
#   infra/oci/scripts/deploy.sh          # 원격에 있는 지금 브랜치의 끝 커밋
#   infra/oci/scripts/deploy.sh <브랜치>  # 다른 브랜치의 끝 커밋. main 이 아니면 먼저 `gh workflow run cd.yml --ref <브랜치>`
#   1. 그 커밋의 core 와 시뮬레이터 이미지가 GHCR 에 둘 다 있는지, 금고에 서버가 쓸 값이 다 있는지 본다. 없으면 멈춘다
#   2. 서버가 받을 이미지 이름을 Vault 에 적는다. 태그는 커밋의 앞 7자리(2026-12-05에 사용자가 정함)
#   3. 서버에서 infra/server/up.sh oci <커밋> 을 Run Command 로 돌린다. 이미지와 Compose 설정이 같은 커밋에서 나온다
# 볼륨까지 지우고 띄우므로 서버의 DB 와 게임 시계가 처음부터 다시 시작한다(2026-12-05에 사용자가 정함)
# 되돌릴 때는 앞의 커밋이 있는 브랜치로 돌린다. 처음 띄울 때 Oracle 은 몇 분 걸리므로 20분까지 기다린다. 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
OWNER="${GHCR_OWNER:-sukangpunch}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
REF="${1:-$(git -C "$ROOT" rev-parse --abbrev-ref HEAD)}"
# 특정 커밋을 꺼내 둔 상태(detached HEAD)면 이름이 HEAD 가 되고, 원격의 HEAD(main)를 엉뚱하게 띄운다
if [ "$REF" = "HEAD" ]; then
  echo "지금 브랜치가 아니라 커밋을 꺼내 둔 상태다. 띄울 브랜치 이름을 인자로 준다" >&2
  exit 1
fi
TF="$ROOT/infra/oci/terraform"
REGION="$(terraform -chdir="$TF" output -raw region)"
COMPARTMENT="$(terraform -chdir="$TF" output -raw compartment_id)"
VAULT="$(terraform -chdir="$TF" output -raw vault_id)"
KEY="$(terraform -chdir="$TF" output -raw key_id)"

# 로컬이 아니라 원격의 브랜치 끝을 쓴다. 이미지는 원격의 커밋으로만 만들어진다
git -C "$ROOT" fetch --quiet origin "$REF"
COMMIT="$(git -C "$ROOT" rev-parse FETCH_HEAD)"
TAG="${COMMIT:0:7}"
# 서버에 필요한 값의 목록은 docker-compose.prod.yml 의 ${이름:?} 다(#191). 이미지 이름은 아래에서 이 스크립트가 적는다
# 로컬의 파일이 아니라 띄울 커밋의 파일을 본다. 서버는 그 커밋의 것을 쓴다
NEEDED="$(git -C "$ROOT" show "$COMMIT:infra/docker-compose.prod.yml" | grep -o '\${[A-Z_]*:?' | sed 's/^\${//; s/:?$//' | grep -v '_IMAGE$' | sort -u)"

# 둘 다 있는지 먼저 본다. 하나만 바뀌면 서버가 다른 커밋의 core 와 시뮬레이터를 함께 띄운다
for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  # 오류를 버리지 않는다. 로그인 만료, 비공개 패키지, 네트워크도 실패로 끝나므로 원인을 보여 준다
  if ! error="$(docker manifest inspect "$image" 2>&1 >/dev/null)"; then
    echo "GHCR 에서 $image 을 찾지 못했다: $error" >&2
    echo "없으면 Actions 의 cd 가 끝났는지 보고, main 이 아니면 gh workflow run cd.yml --ref $REF 로 만든다" >&2
    exit 1
  fi
done

# 띄운 뒤에 서버에서 멈추면 그 사이 서버가 비어 있으므로 먼저 본다. 이름만 보고 값은 꺼내지 않는다
present="$(oci vault secret list --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" \
  --lifecycle-state ACTIVE --all --query 'data[]."secret-name"' --output json | jq -r '.[]')"
missing=""
for name in $NEEDED; do
  grep -qx "$name" <<<"$present" || missing="$missing $name"
done
if [ -n "$missing" ]; then
  echo "금고에 없다:$missing. infra/oci/scripts/create-secrets.sh 를 먼저 돌린다" >&2
  exit 1
fi

for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  variable="$(echo "$part" | tr '[:lower:]' '[:upper:]')_IMAGE"
  content="$(printf '%s' "$image" | base64)"
  # 비밀이 있으면 새 버전을 더하고, 없으면 만든다. 서버는 늘 지금 버전을 읽는다
  secret="$(oci vault secret list --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" \
    --name "$variable" --lifecycle-state ACTIVE --query 'data[0].id' --raw-output 2>/dev/null || true)"
  if [ -n "$secret" ]; then
    oci vault secret update-base64 --region "$REGION" --secret-id "$secret" --secret-content-content "$content" \
      --wait-for-state ACTIVE --wait-for-state FAILED >/dev/null
  else
    oci vault secret create-base64 --region "$REGION" --compartment-id "$COMPARTMENT" --vault-id "$VAULT" --key-id "$KEY" \
      --secret-name "$variable" --secret-content-content "$content" \
      --wait-for-state ACTIVE --wait-for-state FAILED >/dev/null
  fi
  echo "적음: $image → Vault 의 $variable"
done

# 돌아오는 결과는 끝의 1KB 뿐이라 서버의 기록 파일에 다 남기고 끝만 돌려받는다. 실패하면 그 종료 코드로 끝난다
# Compose 는 app 서버에만 있다. 셸에 남은 SERVER 가 대상을 바꾸지 않게 고정한다
SERVER=app exec "$ROOT/infra/oci/scripts/run-on-server.sh" 1200 \
  "sudo PROJECT=$PROJECT /opt/$PROJECT/infra/server/up.sh oci $COMMIT > /tmp/deploy.log 2>&1; code=\$?; tail -c 900 /tmp/deploy.log; exit \$code"
