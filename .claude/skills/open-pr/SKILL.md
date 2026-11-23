---
name: open-pr
description: |
  PR을 만든다. PR 템플릿 규격에 맞춰 본문을 쓰고 gh pr create로 만들면서 assignee, 라벨, 마일스톤을 단다.
  Trigger: "PR 날려줘", "PR 만들어줘", "PR 생성해줘", "PR 올려줘"
  Do NOT use for: 커밋과 푸시(→ commit-push), 이슈와 브랜치 생성(→ open-issue), 코드 리뷰
  Boundary: PR 생성과 assignee, 라벨, 마일스톤 달기까지 한다. 머지는 사람이 한다.
allowed-tools: Bash(git *), Bash(gh *), Read, Write
---

# PR 생성

작업 브랜치는 `main`에서 분기해 `main`으로 squash 머지된다. base는 항상 `main`이다.
squash 머지에서는 PR 제목이 `main`의 커밋 제목이 되므로 제목을 커밋 규격대로 쓴다.

## Phase 1: 브랜치와 변경 파악

1. `git branch --show-current`로 브랜치를 확인한다. `main`이면 멈춘다.
2. 브랜치 이름에서 이슈 번호를 얻는다. 없으면 묻는다.
3. `main`을 최신화하고 이 브랜치의 커밋과 변경을 본다.
   ```bash
   git fetch origin main
   git log origin/main..HEAD --oneline
   git diff origin/main...HEAD --stat
   ```
   - 커밋이 없으면 알리고 멈춘다.
4. 이미 열린 PR이 있는지 본다 (`gh pr view --json url,state 2>/dev/null`). 있으면 URL을 알리고 멈춘다.
5. 푸시하지 않은 커밋이 있는지 본다 (`git rev-parse HEAD`와 `git rev-parse origin/{브랜치}` 비교). 있으면 `commit-push`를 먼저 하라고 알리고 멈춘다.
6. 이슈의 라벨과 마일스톤을 읽는다 (`gh issue view {번호} --json labels,milestone,title`).

## Phase 2: 제목과 본문 작성

1. `.github/PULL_REQUEST_TEMPLATE.md`의 섹션 구조를 그대로 따른다. 안내 주석은 지우고 내용으로 채운다.
2. `.claude/spec/git-convention.md`와 `.claude/spec/issue-pr-writing.md`를 Read로 읽고 그대로 쓴다.
   - 맨 위: `>` 한 줄 요약. 놓치면 사고가 나는 조건이 있을 때만 `> [!WARNING]` 하나
   - `## 1. 연관 이슈`: `- close #{이슈번호}`
   - `## 2. 구현 사항`: `### 왜`, `### 무엇을 바꿨나`, `### 어떻게 확인했나`, `### 판단` 순서
   - 합니다체의 완결된 문장으로 쓴다. 커밋 목록을 옮기지 않고 diff를 이해한 뒤 묶음 3~5개로 요약한다
   - "어떻게 확인했나"에는 실제로 돌린 것과 결과만 쓴다. 확인하지 못한 것은 못 했다고 쓴다
   - 가운데점과 긴 대시를 쓰지 않는다
3. 제목은 `{type}({part}): {설명}(#{이슈번호})` 형식이다. 설명은 결과를 말하는 40자 이내 명사형 한 구절이다.
4. 가이드 끝의 자가 점검을 확인한다.
5. 본문을 스크래치 파일에 Write한다.
6. 제목과 본문을 사용자에게 보여 주고 확인받는다. 승인 전에는 만들지 않는다.

## Phase 3: PR 생성

1. 이슈와 같은 라벨과 마일스톤으로 만든다.
   ```bash
   gh pr create --title "{제목}" --body-file {본문파일} --base main --assignee @me \
     --label "{type}" --label "{part}" --milestone "{단계}"
   ```
   - 라벨이나 마일스톤 이름이 틀려 실패하면 `gh label list`로 확인해 고친다.
2. `gh pr view {번호} --json assignees,labels,milestone,url`로 붙었는지 확인한다.

## Phase 4: 보고

PR URL, 제목, base, 라벨, 마일스톤을 알린다. 머지는 사람이 squash로 한다는 것을 한 줄 덧붙인다.
