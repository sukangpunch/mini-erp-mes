---
name: open-issue
description: |
  작업을 대화로 구체화한 뒤 GitHub 이슈를 열고, 연결된 작업 브랜치를 만들어 체크아웃한다.
  Trigger: "이슈 열어줘", "이거 작업 시작하자", "새 작업 시작하자", "기능/버그/문서 이슈 만들어줘"
  Do NOT use for: 커밋과 푸시(→ commit-push), PR 생성(→ open-pr), 구현
  Boundary: 이슈 생성과 브랜치 생성, 체크아웃까지만 한다. 계획과 구현은 범위 밖이다.
allowed-tools: Read, Grep, Glob, Bash, Write
---

# 작업 발의 (이슈 + 브랜치)

"무엇을"과 "왜"를 담은 이슈를 열고 그 이슈의 작업 브랜치를 만든다. "어떻게"는 다루지 않는다.
규격은 `.claude/spec/git-convention.md`, 본문 쓰는 법은 `.claude/spec/issue-pr-writing.md`에 있다.

## Phase 1: 작업 구체화

1. `$ARGUMENTS`가 비어 있으면 어떤 작업인지 묻는다.
2. 아래가 정해질 때까지 사용자와 대화로 좁힌다. 이미 대화에서 정해진 것은 다시 묻지 않는다.
   - 종류: feat, fix, refactor, hotfix, docs, test, cicd, chore 중 하나
   - 파트: core, agent, simulator, web, infra, docs, harness, contract 중 해당하는 것
   - 제목: 결과를 말하는 명사형 한 구절
   - 설명: 왜 필요한지 1~3문장
   - 작업 항목: "끝났다"고 말할 수 있는 크기의 체크리스트 3~7개
   - 단계: 계획서의 어느 단계(0~6)에 속하는가
3. `docs/plan/progress.md`와 `docs/plan/mini-erp-project.md`의 단계별 계획을 보고 단계와 완료 기준이 맞는지 확인한다.

## Phase 2: 본문 작성

1. `.claude/spec/git-convention.md`에서 타입, 파트, 제목 규칙, 표기 규칙을 Read로 확인한다.
2. `.github/ISSUE_TEMPLATE/issue-template.md`의 섹션 구조를 그대로 따른다.
3. `.claude/spec/issue-pr-writing.md`대로 쓴다.
   - 맨 위: `>` 한 줄 요약
   - 1. 설명: 왜만 2~3줄. 해결 방법은 쓰지 않는다
   - 2. 작업: `- [ ] {작업명}` 체크리스트
   - 3. 관련 파트: 해당하는 것만 `- [x]`
4. 제목은 `{type}({part}): {제목}` 형식이다. 이슈 번호는 붙이지 않는다.
5. 가이드 끝의 자가 점검을 확인한다.
6. 본문을 스크래치 파일에 Write한다.
7. 제목, 본문, 라벨, 마일스톤, 브랜치 이름을 사용자에게 보여 주고 확인받는다. 승인 전에는 만들지 않는다.

## Phase 3: 이슈 생성

1. 라벨과 마일스톤이 저장소에 있는지 확인한다 (`gh label list`, `gh api repos/{owner}/{repo}/milestones`). 없으면 사용자에게 알린다.
2. 이슈를 만든다.
   ```bash
   gh issue create --title "{type}({part}): {제목}" --body-file {본문파일} \
     --label "{type}" --label "{part}" --milestone "{단계}" --assignee @me
   ```
3. 출력된 URL에서 이슈 번호를 얻는다.

## Phase 4: 브랜치 생성

1. 이름은 `{종류}/{이슈번호}-{slug}`이고 slug는 영문 kebab-case다.
2. 작업 트리에 커밋하지 않은 변경이 있으면 그대로 들고 간다. 지우거나 stash하지 않는다.
3. 최신 `main`에서 분기한다.
   ```bash
   git fetch origin main
   git checkout -b {종류}/{이슈번호}-{slug} origin/main
   ```
   - 로컬 변경 때문에 체크아웃이 거부되면 멈추고 사용자에게 알린다.
4. 원격에 올리고 upstream을 같은 이름의 원격 브랜치로 잡는다.
   ```bash
   git push -u origin HEAD
   ```

## Phase 5: 보고

이슈 URL, 제목, 라벨, 마일스톤, 브랜치 이름을 알린다. 실제로 일어난 일만 적는다.
