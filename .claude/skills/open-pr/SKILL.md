---
name: open-pr
description: |
  PR을 만든다. 먼저 결정 일지 한 장을 쓰고, PR 템플릿 규격에 맞춰 본문을 써서 gh pr create로 만들면서 assignee, 라벨, 마일스톤을 단다.
  Trigger: "PR 날려줘", "PR 만들어줘", "PR 생성해줘", "PR 올려줘"
  Do NOT use for: 커밋과 푸시(→ commit-push), 이슈와 브랜치 생성(→ open-issue), 코드 리뷰
  Boundary: 결정 일지 작성, PR 생성과 assignee, 라벨, 마일스톤 달기까지 한다. 머지는 사람이 한다.
allowed-tools: Bash(git *), Bash(gh *), Read, Write, Edit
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
5. 이슈의 라벨과 마일스톤을 읽는다 (`gh issue view {번호} --json labels,milestone,title`).

## Phase 2: 결정 일지

PR을 만들기 전에 `docs/journal/`에 일지 한 장을 쓴다. 틀과 규칙은 `.claude/spec/journal.md`에 있고, Read로 읽고 따른다. `docs/journal/`은 `.gitignore`에 들어 있어 일지는 커밋되지 않는다.

1. 이 작업의 일지가 이미 있는지 본다 (`grep -l "이슈와 PR:.*#{이슈번호}" docs/journal/*.md`). 있으면 이 단계를 건너뛴다. 폴더가 없으면 만든다.
2. 이 작업에서 선택이 있었는지 본다. 대화에서 사용자가 되묻거나, 방향을 바꾸거나, 여러 길 중 하나를 고른 곳을 찾는다.
   - 선택이 없는 기계적인 작업이면 그렇게 말하고 일지를 건너뛸지 묻는다. 묻지 않고 건너뛰지 않는다.
3. 초안을 쓴다.
   - "상황", "선택지와 고른 것", "근거"는 대화와 문서에 있는 사실만 적는다.
   - "내가 던진 질문"에는 사용자가 한 말을 그대로 옮긴다. 다듬거나 오타를 고치지 않는다.
   - "AI를 어떻게 썼나"에는 무엇을 맡겼는지, 어디서 제안을 바꾸거나 틀린 것을 잡았는지 적는다. Claude가 틀린 것을 빼지 않는다.
   - 태그는 여섯 가지 중 해당하는 것을 붙인다.
4. 사용자에게 **요약을 먼저 보여 준 뒤에** 질문 하나를 한다. 질문만 던지지 않는다. 무엇을 했는지가 눈앞에 있어야 그때의 생각이 떠오른다.
   - 보여 주는 순서: ① 이번 작업을 두세 줄로 요약 ② 선택한 것과 버린 것을 표로 ③ 사용자가 되묻거나 방향을 바꾼 말을 그대로 인용 ④ 질문
   - 질문: **"이번 작업에서 가장 고민됐거나 생각이 바뀐 지점은?"**
   - 요약은 사실만 적는다. "이 부분을 고민하셨을 것 같다"처럼 답을 짐작해 주거나 예시 답을 붙이지 않는다. 답을 유도하면 사용자의 말이 아니게 된다.
   - 답을 "그때의 생각"에 그대로 옮긴다. 문장을 다듬거나 덧붙이지 않는다.
   - 답하지 않거나 나중에 쓰겠다고 하면 비워 두고 `(비어 있음)`이라고 적는다. 대신 써 넣지 않는다.
5. 일지는 커밋하지 않는다. `git add -f`로 억지로 올리지 않는다.
6. 푸시하지 않은 커밋이 있는지 본다 (`git rev-parse HEAD`와 `git rev-parse origin/{브랜치}` 비교). 있으면 `commit-push`를 먼저 하라고 알리고 멈춘다.

## Phase 3: 제목과 본문 작성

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

## Phase 4: PR 생성

1. 이슈와 같은 라벨과 마일스톤으로 만든다.
   ```bash
   gh pr create --title "{제목}" --body-file {본문파일} --base main --assignee @me \
     --label "{type}" --label "{part}" --milestone "{단계}"
   ```
   - 라벨이나 마일스톤 이름이 틀려 실패하면 `gh label list`로 확인해 고친다.
2. `gh pr view {번호} --json assignees,labels,milestone,url`로 붙었는지 확인한다.

## Phase 5: 보고

PR URL, 제목, base, 라벨, 마일스톤, 일지 파일의 경로를 알린다. 머지는 사람이 squash로 한다는 것을 한 줄 덧붙인다.
