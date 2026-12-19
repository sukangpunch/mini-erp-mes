#!/bin/bash
# 내 컴퓨터에서 서버에 명령 하나를 보내고 끝날 때까지 기다린다. OCI 의 Run Command 로 보내므로 서버에 문을 열지 않는다(2026-12-16에 사용자가 정함).
# deploy.sh 와 factory.sh 가 부른다. 직접 쓸 때:
#   infra/oci/scripts/run-on-server.sh 60 "sudo docker compose -f /opt/mini-erp-mes/infra/docker-compose.yml ps"
#   SERVER=db infra/oci/scripts/run-on-server.sh 60 "df -h /"     # 다른 서버로. 기본은 Compose 를 띄우는 app
# 서버에서는 ocarun 계정으로 돈다. root 가 필요하면 sudo 를 붙인다(user_data 가 허락해 둠).
# 결과는 끝의 1KB 만 돌아온다(Run Command 의 글자 출력 한도). 서버에서 실패하면 0 이 아닌 값으로 끝난다
set -euo pipefail

TIMEOUT="${1:?쓰는 법: $0 <초> <명령>}"
COMMAND="${2:?쓰는 법: $0 <초> <명령>}"
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TF="$ROOT/infra/oci/terraform"
SERVER="${SERVER:-app}"
INSTANCE="$(terraform -chdir="$TF" output -json instance_ids | python3 -I -c 'import json,sys; m=json.load(sys.stdin); k=sys.argv[1]; print(m[k]) if k in m else sys.exit("서버 " + k + " 가 없다. 있는 것: " + ", ".join(m))' "$SERVER")"
COMPARTMENT="$(terraform -chdir="$TF" output -raw compartment_id)"
# 서버를 만든 리전을 Terraform 에서 읽는다. 다른 리전으로 보내면 서버를 찾지 못한다
REGION="$(terraform -chdir="$TF" output -raw region)"

content="$(python3 -I -c 'import json,sys; print(json.dumps({"source": {"sourceType": "TEXT", "text": sys.argv[1]}, "output": {"outputType": "TEXT"}}))' "$COMMAND")"
command_id="$(oci instance-agent command create --region "$REGION" --compartment-id "$COMPARTMENT" \
  --target "{\"instanceId\": \"$INSTANCE\"}" --content "$content" \
  --timeout-in-seconds "$TIMEOUT" --display-name "$(echo "$COMMAND" | head -c 60)" \
  --query 'data.id' --raw-output)"
echo "보냄: $command_id ($INSTANCE, $REGION)"

# 보낸 직후에는 서버의 에이전트가 아직 받지 않아 기록이 없다. 조회가 계속 실패하면(권한, 만료된 키) 여섯 번에서 멈춘다
failures=0
deadline=$((SECONDS + TIMEOUT + 120))
state=ACCEPTED
while [ "$SECONDS" -lt "$deadline" ]; do
  if state="$(oci instance-agent command-execution get --region "$REGION" --command-id "$command_id" \
    --instance-id "$INSTANCE" --query 'data."lifecycle-state"' --raw-output 2>/tmp/run-on-server.err)"; then
    failures=0
  else
    failures=$((failures + 1))
    if [ "$failures" -ge 6 ]; then
      cat /tmp/run-on-server.err >&2
      exit 1
    fi
    state=ACCEPTED
  fi
  case "$state" in
    ACCEPTED|IN_PROGRESS) sleep 5 ;;
    *) break ;;
  esac
done

case "$state" in
  ACCEPTED|IN_PROGRESS)
    # 결과를 모르는 채로 끝났다고 말하지 않는다
    echo "아직 끝나지 않았다. 나중에 다시 본다: oci instance-agent command-execution get --region $REGION --command-id $command_id --instance-id $INSTANCE" >&2
    exit 1
    ;;
esac

result="$(oci instance-agent command-execution get --region "$REGION" --command-id "$command_id" --instance-id "$INSTANCE" \
  --query 'data.content' 2>/dev/null || true)"
printf '%s' "$result" | python3 -I -c 'import json,sys; print(json.load(sys.stdin).get("text") or "")' 2>/dev/null || true
# SUCCEEDED 는 에이전트가 명령을 끝까지 돌렸다는 뜻이다. 명령 자체의 성공은 종료 코드로 본다
exit_code="$(printf '%s' "$result" | python3 -I -c 'import json,sys; print(json.load(sys.stdin).get("exit-code"))' 2>/dev/null || echo None)"
echo "결과: $state, 종료 코드 $exit_code"
[ "$state" = "SUCCEEDED" ] && [ "$exit_code" = "0" ]
