#!/bin/bash
# 서버에서 root 로 돈다. infra/server/up.sh oci 가 부른다.
# OCI Vault 의 비밀을 .env 의 줄(이름=값)로 표준 출력에 낸다. 비밀의 이름이 변수 이름이다(2026-12-16에 사용자가 정함).
# 서버 자신의 신분증(instance principal)으로 읽어 서버에 API 키를 두지 않는다. 비밀값이 나오므로 부르는 쪽이 파일로만 받는다.
# 어느 금고를 읽을지는 서버를 처음 켤 때 user_data 가 적은 /etc/{프로젝트}/server.env 에 있다
set -euo pipefail

PROJECT="${PROJECT:-mini-erp-mes}"
# shellcheck disable=SC1090
. "/etc/$PROJECT/server.env"

oci_cli() { oci --auth instance_principal --region "$OCI_REGION" "$@"; }

names="$(oci_cli vault secret list --compartment-id "$OCI_COMPARTMENT_ID" --vault-id "$OCI_VAULT_ID" \
  --lifecycle-state ACTIVE --all --query 'data[]."secret-name"' --raw-output | tr -d '[]", ' | grep -v '^$')"
for name in $names; do
  value="$(oci_cli secrets secret-bundle get-secret-bundle-by-name --vault-id "$OCI_VAULT_ID" --secret-name "$name" \
    --query 'data."secret-bundle-content".content' --raw-output | base64 -d)"
  printf '%s=%s\n' "$name" "$value"
done
