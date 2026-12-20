#!/bin/bash
# 내 컴퓨터에서 서버에 들어간다. OCI Bastion 에 세션을 열고 그것을 거쳐 서버의 opc 계정으로 SSH 한다(2026-12-16에 사용자가 정함).
# 서버의 22번은 Bastion 에게만 열려 있어 인터넷에서 바로 들어올 수 없다.
#   infra/oci/scripts/ssh.sh                          # 서버의 셸
#   SERVER=db infra/oci/scripts/ssh.sh                # 다른 서버로. 기본은 Compose 를 띄우는 app
#   infra/oci/scripts/ssh.sh -N -L 18080:127.0.0.1:8080   # 셸 없이 포트만 잇기 (tunnel.sh 가 쓴다)
# 열쇠는 SSH_KEY(기본 ~/.ssh/id_ed25519)이고, 그 공개 키가 Terraform 의 ssh_public_key_path 와 같아야 한다.
# 세션은 처음 열 때 1분쯤 걸리고 3시간 뒤 닫힌다. 끝나면 세션을 지운다
set -euo pipefail

KEY="${SSH_KEY:-$HOME/.ssh/id_ed25519}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TF="$ROOT/infra/oci/terraform"
BASTION="$(terraform -chdir="$TF" output -raw bastion_id)"
SERVER="${SERVER:-app}"
TARGET_IP="$(terraform -chdir="$TF" output -json private_ips | python3 -I -c 'import json,sys; m=json.load(sys.stdin); k=sys.argv[1]; print(m[k]) if k in m else sys.exit("서버 " + k + " 가 없다. 있는 것: " + ", ".join(m))' "$SERVER")"
REGION="$(terraform -chdir="$TF" output -raw region)"

echo "Bastion 세션을 엽니다 ($TARGET_IP:22, $REGION). 1분쯤 걸립니다" >&2
session="$(oci bastion session create-port-forwarding --region "$REGION" --bastion-id "$BASTION" \
  --target-private-ip "$TARGET_IP" --target-port 22 --ssh-public-key-file "$KEY.pub" \
  --session-ttl 10800 --display-name "$(whoami)-$(date +%H%M%S)" \
  --wait-for-state SUCCEEDED --wait-for-state FAILED --query 'data.resources[0].identifier' --raw-output)"
trap 'oci bastion session delete --region "$REGION" --session-id "$session" --force >/dev/null 2>&1 || true' EXIT

state="$(oci bastion session get --region "$REGION" --session-id "$session" --query 'data."lifecycle-state"' --raw-output)"
if [ "$state" != "ACTIVE" ]; then
  echo "세션이 열리지 않았다: $state" >&2
  exit 1
fi

ssh -i "$KEY" -o StrictHostKeyChecking=accept-new \
  -o ProxyCommand="ssh -i $KEY -o StrictHostKeyChecking=accept-new -W %h:%p -p 22 $session@host.bastion.$REGION.oci.oraclecloud.com" \
  "$@" "opc@$TARGET_IP"
