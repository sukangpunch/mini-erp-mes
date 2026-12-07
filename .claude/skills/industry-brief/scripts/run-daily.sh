#!/bin/zsh
# 매일 아침 launchd가 부르는 산업 동향 브리핑 실행기.
# 1) 수집 스크립트를 직접 돌리고 2) claude -p로 고르기·읽기·기록·검사·브리핑을 맡기고 3) 알림을 띄운다.
#
# DATA_ROOT: 결과물(docs/research/industry-brief/)이 쌓이는 저장소 위치. 브랜치를 바꿔도 남도록 본 체크아웃을 쓴다.
#            작업용 worktree는 머지 뒤 지워질 수 있으므로 결과물을 두지 않는다.
# SKILL_DIR: 스킬 파일 위치. 본 체크아웃에 스킬이 있으면 그것을, 없으면(머지 전) 이 파일이 있는 곳을 쓴다.

set -u
export PATH="$HOME/.local/bin:/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin"

DATA_ROOT="${INDUSTRY_BRIEF_ROOT:-$HOME/MyGIthub/mini-erp-mes}"
HERE="${0:A:h:h}"
if [[ -f "$DATA_ROOT/.claude/skills/industry-brief/SKILL.md" ]]; then
  SKILL_DIR="$DATA_ROOT/.claude/skills/industry-brief"
else
  SKILL_DIR="$HERE"
fi

TODAY="$(TZ=Asia/Seoul date +%F)"
OUT="$DATA_ROOT/docs/research/industry-brief"
mkdir -p "$OUT/logs"
LOG="$OUT/logs/$TODAY.log"
exec >>"$LOG" 2>&1
echo "== $(date '+%F %T') 시작 (DATA_ROOT=$DATA_ROOT, SKILL_DIR=$SKILL_DIR)"

notify() { osascript -e "display notification \"$1\" with title \"산업 동향 브리핑\"" >/dev/null 2>&1 || true; }

if [[ -f "$OUT/briefs/$TODAY.md" ]]; then
  echo "오늘 브리핑이 이미 있음. 건너뜀"
  exit 0
fi

YAML_RUN=(uv run -q --no-project --with pyyaml==6.0.4 python -I)
if ! "${YAML_RUN[@]}" "$SKILL_DIR/scripts/collect.py" "$DATA_ROOT"; then
  notify "수집 실패. 로그: $LOG"
  exit 1
fi

PROMPT="industry-brief 스킬의 하루 절차 2~6단계를 오늘($TODAY) 치로 수행해.
- 절차와 규칙: $SKILL_DIR/SKILL.md 를 먼저 읽고 그대로 따른다.
- 1단계(수집)는 이미 끝났다. 후보: $OUT/raw/$TODAY.json
- 설정 파일: $SKILL_DIR/sources.yaml, $SKILL_DIR/tags.yaml
- 지원 추천 목록(개인): $OUT/companies.yaml, 추천 기준 자료: $OUT/reference/2026-11-job-postings/report.md
- 검사 명령: ${YAML_RUN[*]} $SKILL_DIR/scripts/check.py $DATA_ROOT
- 결과는 $OUT 아래에만 쓴다. 저장소의 다른 파일은 고치지 않는다. git 명령을 쓰지 않는다.
- 끝나면 마지막 줄에 '완료: 기사 N건 · 추천 후보 M곳' 한 줄만 적는다."

cd "$DATA_ROOT" || exit 1
RESULT="$(claude -p "$PROMPT" \
  --add-dir "$SKILL_DIR" \
  --permission-mode dontAsk \
  --allowedTools "Read" "Glob" "Grep" "Write" "Edit" "WebSearch" "WebFetch" "Bash(uv run:*)")"
CODE=$?
echo "$RESULT"
echo "== $(date '+%F %T') 끝 (claude 종료 코드 $CODE)"

if [[ $CODE -eq 0 && -f "$OUT/briefs/$TODAY.md" ]]; then
  notify "$(echo "$RESULT" | tail -1)"
else
  notify "브리핑을 만들지 못했습니다. 로그: $LOG"
fi
