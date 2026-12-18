#!/bin/bash
# CI 에서 돈다(.github/workflows/ci-infra.yml). 내 컴퓨터에서도 그대로 돌릴 수 있다. docker compose 와 jq 가 필요하다.
# 서버에 필요한 값의 이름이 세 곳에서 맞는지 본다(#191, 2026-12-17에 사용자가 정함). 값은 읽지 않고 이름만 본다.
#   1. docker-compose.prod.yml 의 ${이름:?} 를 모두 누군가 금고에 넣는가: 두 클라우드의 create-secrets.sh, 이미지 이름은 deploy.sh
#   2. application-prod.yml 의 ${이름} 을 모두 서버의 Compose 가 core 에 넘기는가
# 하나라도 어긋나면 빠진 이름을 찍고 0 이 아닌 값으로 끝난다. 검사를 시험할 때는 APP_PROD 로 다른 파일을 줄 수 있다
set -euo pipefail

cd "$(dirname "$0")/.."
APP_PROD="${APP_PROD:-../core/src/main/resources/application-prod.yml}"
failed=0

needed="$(grep -o '\${[A-Z_]*:?' docker-compose.prod.yml | sed 's/^\${//; s/:?$//' | sort -u)"

for cloud in oci aws; do
  # 금고에 넣는 것은 줄의 첫머리가 "put 이름" 이다. 이미지 이름은 deploy.sh 가 core 와 simulator 를 돌며
  # variable="{부분을 대문자로}_IMAGE" 로 만들어 적는다. 그 두 줄이 있을 때만 넣는 것으로 본다
  made="$( (grep -oE '^ *put [A-Z_]+' "$cloud/scripts/create-secrets.sh" | sed 's/^ *put //'
            if grep -q '^for part in core simulator; do$' "$cloud/scripts/deploy.sh" \
              && grep -q 'variable="$(echo "$part" | tr .\[:lower:\]. .\[:upper:\].)_IMAGE"' "$cloud/scripts/deploy.sh"; then
              printf 'CORE_IMAGE\nSIMULATOR_IMAGE\n'
            fi) | sort -u)"
  for name in $needed; do
    if ! grep -qx "$name" <<<"$made"; then
      echo "docker-compose.prod.yml 의 $name 을 $cloud 의 create-secrets.sh 나 deploy.sh 가 금고에 넣지 않는다" >&2
      failed=1
    fi
  done
done

passed="$(docker compose -f docker-compose.yml -f docker-compose.prod.yml config --no-interpolate --format json \
  | jq -r '.services.core.environment | if type == "array" then map(split("=")[0]) else keys end | .[]' | sort -u)"
for name in $(grep -o '\${[A-Z_]*' "$APP_PROD" | sed 's/^\${//' | sort -u); do
  if ! grep -qx "$name" <<<"$passed"; then
    echo "application-prod.yml 의 $name 을 서버의 Compose 가 core 에 넘기지 않는다" >&2
    failed=1
  fi
done

if [ "$failed" -eq 0 ]; then echo "서버의 값 이름이 맞다: $(echo $needed)"; fi
exit "$failed"
