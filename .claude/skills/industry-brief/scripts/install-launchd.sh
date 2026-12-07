#!/bin/zsh
# 매일 정한 시각에 run-daily.sh를 부르는 launchd 작업을 설치한다(사용자 단위, 관리자 권한 불필요).
# 쓰는 법: install-launchd.sh [시 분]   기본 8시 0분
# 지우기:   launchctl bootout gui/$(id -u)/com.mini-erp-mes.industry-brief && rm ~/Library/LaunchAgents/com.mini-erp-mes.industry-brief.plist
#
# StartCalendarInterval은 그 시각에 맥이 잠자기였으면 깨어날 때 한 번 실행한다(man launchd.plist).
# 전원이 꺼져 있었으면 그날은 건너뛴다. 그날 직접 "오늘 브리핑"이라고 부르면 된다.

set -eu
HOUR="${1:-8}"
MINUTE="${2:-0}"
if [[ ! "$HOUR" =~ '^[0-9]+$' || ! "$MINUTE" =~ '^[0-9]+$' ]] || (( HOUR > 23 || MINUTE > 59 )); then
  echo "시는 0~23, 분은 0~59의 숫자로 준다: $0 8 0" >&2
  exit 1
fi
LABEL="com.mini-erp-mes.industry-brief"
RUNNER="${0:A:h}/run-daily.sh"
PLIST="$HOME/Library/LaunchAgents/$LABEL.plist"

chmod +x "$RUNNER"
mkdir -p "$HOME/Library/LaunchAgents"
NEW="$(mktemp)"
cat >"$NEW" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>Label</key><string>$LABEL</string>
  <key>ProgramArguments</key>
  <array><string>/bin/zsh</string><string>$RUNNER</string></array>
  <key>StartCalendarInterval</key>
  <dict><key>Hour</key><integer>$HOUR</integer><key>Minute</key><integer>$MINUTE</integer></dict>
  <key>StandardOutPath</key><string>/tmp/$LABEL.out</string>
  <key>StandardErrorPath</key><string>/tmp/$LABEL.err</string>
</dict>
</plist>
EOF

plutil -lint "$NEW" >/dev/null  # 새 plist가 맞는지 본 뒤에 기존 예약을 내린다
mv "$NEW" "$PLIST"
launchctl bootout "gui/$(id -u)/$LABEL" 2>/dev/null || true
launchctl bootstrap "gui/$(id -u)" "$PLIST"
echo "설치함: 매일 ${HOUR}시 ${MINUTE}분 → $RUNNER"
echo "지금 한 번 돌려 보기: launchctl kickstart gui/$(id -u)/$LABEL"
