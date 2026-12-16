#!/bin/bash
# 서버에서 root 로 돈다. infra/server/up.sh aws 가 부른다.
# SSM Parameter Store 의 /{프로젝트}/ 칸을 .env 의 줄(이름=값)로 표준 출력에 낸다. 칸 이름의 마지막 조각이 변수 이름이다.
# 서버의 IAM 역할로 읽는다(2026-12-05에 사용자가 정함). 비밀값이 나오므로 부르는 쪽이 파일로만 받는다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
REGION="${AWS_REGION:-ap-northeast-2}"

aws ssm get-parameters-by-path --region "$REGION" --path "/$PROJECT/" --with-decryption \
  --query 'Parameters[].[Name,Value]' --output text \
  | while IFS=$'\t' read -r name value; do printf '%s=%s\n' "${name##*/}" "$value"; done
