#!/bin/bash
# core 와 시뮬레이터 이미지를 내 맥에서 ARM 으로 빌드해 GHCR 에 올리고, 서버가 받을 이미지 이름을 SSM 에 적는다.
# 서버는 받기만 한다(2026-12-05에 사용자가 정함). 이미지 자동 배포를 붙이면 GitHub Actions 가 이 일을 맡는다.
#   infra/aws/scripts/push-images.sh   # 태그는 지금 커밋의 짧은 해시(2026-12-05에 사용자가 정함)
# 이름표가 곧 커밋이라 서버에서 도는 것이 어느 코드인지 안다. 되돌릴 때는 앞의 해시로 SSM 의 이름을 바꾸고 deploy.sh 를 돌린다.
# 먼저 GHCR 에 로그인한다: gh auth token | docker login ghcr.io -u <GitHub 사용자> --password-stdin
# (토큰에 write:packages 가 있어야 한다: gh auth refresh -h github.com -s write:packages)
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"
OWNER="${GHCR_OWNER:-sukangpunch}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"

# 커밋하지 않은 변경으로 빌드하면 이름표(커밋)와 내용이 어긋난다
if [ -n "$(git -C "$ROOT" status --porcelain -- core simulator)" ]; then
  echo "core 나 simulator 에 커밋하지 않은 변경이 있어 멈춘다. 커밋한 뒤 다시 돌린다" >&2
  exit 1
fi
# 원격에 없는 커밋이면 이름표로 코드를 찾을 수 없다
git -C "$ROOT" fetch --quiet origin
if [ -z "$(git -C "$ROOT" branch -r --contains HEAD)" ]; then
  echo "지금 커밋이 원격에 없어 멈춘다. 푸시한 뒤 다시 돌린다" >&2
  exit 1
fi
TAG="$(git -C "$ROOT" rev-parse --short HEAD)"

# 둘 다 올린 뒤에 이름을 바꾼다. 하나만 바뀌면 서버가 다른 커밋의 core 와 시뮬레이터를 함께 띄운다
for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  docker build --platform linux/arm64 -t "$image" "$ROOT/$part"
  docker push "$image"
done
for part in core simulator; do
  image="ghcr.io/$OWNER/$PROJECT-$part:$TAG"
  variable="$(echo "$part" | tr '[:lower:]' '[:upper:]')_IMAGE"
  aws ssm put-parameter --region "$REGION" --name "/$PROJECT/$variable" --type String --value "$image" --overwrite >/dev/null
  echo "올림: $image → /$PROJECT/$variable"
done
