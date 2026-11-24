# 코딩 에이전트 벤더와 리뷰 전문 스타트업의 코드 리뷰 기능 (2026-11 기준)

조사일: 2026-11-24. 출처 표기: **[공식]** = 벤더 문서·가격표·블로그, **[2차]** = 독립 글·커뮤니티·집계 사이트. 벤더가 스스로 낸 성능 수치는 "벤더 주장"으로 적었다.
주의: 공식 페이지는 WebFetch(작은 모델이 요약)로 읽었다. Claude Code 문서 5건은 원문이 그대로 반환되어 신뢰도가 높고, 나머지(Cursor, Greptile, Graphite, Devin, OpenAI, Google)는 요약본이라 숫자는 결정 전에 원문을 한 번 더 확인하는 것이 안전하다. 공식 문서 대부분은 페이지에 날짜가 없어 "2026-11-24에 읽은 현재 버전"으로 취급했다.

## 1. Claude Code: `/code-review`(로컬), ultrareview(클라우드), GitHub Action, 관리형 Code Review

### Takeaway
Anthropic의 리뷰 수단은 네 가지로 갈린다. 로컬 `/code-review`는 모든 플랜에서 플랜 사용량으로 돌고, `/code-review ultra`(ultrareview)는 무료 3회 뒤 회당 약 $5~$25의 usage credits, 관리형 "Code Review"(PR 자동 리뷰 앱)는 Team·Enterprise 전용이라 개인(Pro/Max)은 쓸 수 없다. 혼자 쓰는 private 저장소에서 PR에 자동 코멘트를 받으려면 `anthropics/claude-code-action`에 구독 OAuth 토큰(`CLAUDE_CODE_OAUTH_TOKEN`)을 넣는 방법이 추가 과금 없는 경로다.

### Cited Findings

**로컬 `/code-review`**
- [공식] `/code-review`는 Claude Code 세션에서 실행하는 명령으로 브랜치 변경의 정확성 버그를 찾아 대화에 보고한다. 모델과 effort에 따라 재사용·단순화·효율 정리도 다룬다. `/review`는 별칭이다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] "The command works on any plan." 세션 안에서 돌기 때문에 나머지 세션과 똑같이 플랜 사용량 또는 API 과금으로 계산된다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 문법: `/code-review [low|medium|high|xhigh|max|ultra] [--fix] [--comment] [--max-findings n|all|default] [pr#|branch|path]`. — [commands](https://code.claude.com/docs/en/commands)
- [공식] effort: `low`는 가장 확신하는 발견만 보고(오탐이 적음), `medium`~`max`는 커버리지를 넓힌다. 레벨을 안 적으면 마지막에 직접 입력한 레벨을 재사용한다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 대상: 현재 브랜치+미커밋 변경(기본), `HEAD~15..HEAD` 같은 범위, `main...my-feature`, PR 번호(`/code-review 1234`), 파일·디렉터리 경로(`/code-review src/auth`). — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] `--comment`는 발견을 GitHub PR에 인라인 코멘트로(GitLab MR에는 단일 노트로) 올리고, `--fix`는 작업 트리에 수정을 적용한다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 터미널 세션에서는 자체 컨텍스트를 가진 백그라운드 서브에이전트로 돈다. `-p` 비대화 실행에서는 포그라운드로 돌아 결과가 응답에 포함된다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 규칙 입력: 로컬 리뷰는 `CLAUDE.md`를 따르고 `REVIEW.md`는 읽지 않는다("It doesn't read `REVIEW.md`"). — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 번들 스킬이라 `SKILL.md`가 디스크에 없다. 프로젝트/개인 스킬을 `code-review`라는 이름으로 만들면 번들 대신 실행된다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] 이름 변경: 이 명령은 v2.1.147 이전에는 `/simplify`였다. 현재 `/simplify`는 정리 전용(버그 탐색 안 함, 병렬 에이전트 4개)이다. — [code-review-local](https://code.claude.com/docs/en/code-review-local), [commands](https://code.claude.com/docs/en/commands)

**`/security-review`**
- [공식] 현재 브랜치와 origin 기본 브랜치의 diff를 보안 취약점(인젝션, 인증, 데이터 노출 등) 관점에서 분석한다. `origin` 리모트가 필요하다. 별도 가격 언급은 없다(로컬 명령). — [commands](https://code.claude.com/docs/en/commands)

**ultrareview (`/code-review ultra`)**
- [공식] research preview. 정식 명령은 `/code-review ultra`이고 `/ultrareview`는 별칭이다. — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] Anthropic 인프라의 클라우드 샌드박스에서 리뷰어 에이전트 "fleet"이 병렬로 돌고, 보고되는 모든 발견은 독립적으로 재현·검증된다(벤더 설명). 소요 5~15분. — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] 과금: "bills against usage credits rather than your plan's included usage." Pro·Max·Ultra 플랜에 계정당 1회성 무료 3회(갱신 안 됨), 그 뒤 변경 크기에 따라 보통 회당 $5~$25. 중간에 멈추거나 실패해도 무료 회차는 소모된다. usage credits가 꺼져 있으면 유료 실행이 막힌다. — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] claude.ai 계정 로그인이 필요하다. API 키만, Bedrock·Google Cloud Agent Platform·Microsoft Foundry, ZDR·HIPAA 조직에서는 `/code-review ultra`가 로컬 리뷰로 대체된다. — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] 대상: 현재 브랜치 대 기본 브랜치(미커밋 포함, 저장소 상태를 번들해 업로드) 또는 github.com PR 번호(샌드박스가 PR을 직접 clone). 한도는 기본 변경 파일 500개, 변경 줄 8,000줄. — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] PR 게시: v2.1.227 이상에서 `--post`로 결과를 PR에 "본인 GitHub 계정의 일반 코멘트 1개"로 올릴 수 있다(리뷰/승인이 아님, 기본은 `--no-post`). — [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] 스크립트/CI용 `claude ultrareview [PR|base]` 서브커맨드가 있다(`--json`, `--timeout` 기본 45분, `--post`). Claude가 스스로 ultrareview를 시작하지는 않는다. — [ultrareview](https://code.claude.com/docs/en/ultrareview)

**GitHub Action (`anthropics/claude-code-action`)과 `/install-github-app`**
- [공식] `/install-github-app`은 github.com 저장소에서만 동작한다. Claude GitHub App 설치 → 워크플로 선택(`@claude` 멘션 워크플로, PR 리뷰 워크플로) → 자격증명 선택 → 워크플로 파일을 담은 PR 생성 순서다. 저장소 admin 권한과 `gh` CLI가 필요하다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 인증은 둘 중 하나: `ANTHROPIC_API_KEY`(Console API 키) 또는 `CLAUDE_CODE_OAUTH_TOKEN`(구독 인증, Pro·Max·Ultra·Team·Enterprise, `claude setup-token`으로 생성). 그 밖에 OIDC workload identity federation, Bedrock/Vertex(Agent Platform)/Foundry. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 비용: 실행마다 (1) GitHub Actions 분, (2) 토큰을 쓴다. "If you authenticate with an OAuth token, runs use your Claude subscription instead of API billing." — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 리뷰 워크플로는 `pull_request`의 `opened, synchronize, ready_for_review, reopened`에서 `code-review` 플러그인(`code-review@claude-plugins-official`)을 `/code-review:code-review --comment <repo>/pull/<n>`으로 실행한다. `--comment`가 있어야 PR에 인라인 코멘트(문제 없으면 요약 코멘트 1개)를 남긴다. v2.1.229 이전에는 결과가 워크플로 로그에만 남았다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] draft·closed PR, 사소하거나 자동 생성된 PR, 이미 Claude 코멘트가 있는 PR은 건너뛴다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 모델은 `claude_args`의 `--model`로 지정하고, 없으면 Claude Code 기본 모델이다. `--max-turns`, 워크플로 timeout, concurrency로 비용을 제한하라고 권한다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 저장소 루트 `CLAUDE.md`에 리뷰 기준과 프로젝트 규칙을 적으면 Action이 따른다. 매 실행마다 읽으므로 짧게 유지하라고 한다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] 인터랙티브 모드: `prompt`가 없으면 PR/이슈 코멘트의 `@claude`를 기다린다. write 권한이 있는 사람만 트리거할 수 있다. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [2차] 한 서드파티 가이드는 OAuth 경로가 "공짜가 아니라 Max 사용량을 쓴다", 여러 저장소에서 자동 리뷰를 많이 돌리면 로컬 세션이 제한에 걸릴 수 있다고 적었고, Sonnet 기준 리뷰당 작은 PR $0.05~0.15, 큰 PR $0.15~0.50이라는 비공식 추정을 제시했다(검색 요약으로만 확인, 원문 날짜 미확인). — [claude-code-playbook](https://ao92265.github.io/claude-code-playbook/docs/github-actions/)
- [2차] Pro→Max 업그레이드 뒤 Action이 OAuth 토큰을 서브프로세스에 넘기지 못해 API 키로만 동작했다는 이슈 보고가 있다(검색 요약으로만 확인). — [claude-code-action issue #1281](https://github.com/anthropics/claude-code-action/issues/1281)

**관리형 "Code Review" (Anthropic이 운영하는 GitHub PR 리뷰)**
- [공식] 플랜: "For Team and Enterprise plans". 조직 Owner가 켠다. Pro/Max 개인 플랜은 대상이 아니다. GitHub(Enterprise Server 포함)만 지원. ZDR·HIPAA·CMEK 조직은 불가. — [code-review](https://code.claude.com/docs/en/code-review)
- [공식] 동작: 여러 에이전트가 diff와 주변 코드를 병렬로 읽고(Find) → 검증 단계가 오탐을 걸러내고(Verify) → 중복 제거와 심각도 순위(Rank) → 인라인 코멘트·요약·`Claude Code Review` check run 게시(Post). 코드를 빌드하거나 실행하지 않는다. check run은 실패로 끝나지 않고, 단독으로는 PR을 승인·차단하지 않는다. — [code-review](https://code.claude.com/docs/en/code-review)
- [공식] 트리거: 저장소별 설정 세 가지(PR 생성 시 1회 / 푸시마다 / 수동). 어느 설정이든 write 권한자가 `@claude review`로 시작할 수 있고, `@claude review always`는 그 PR을 푸시마다 리뷰로 전환한다. draft와 fork PR은 자동 리뷰에서 제외. 새로 추가한 저장소의 기본값은 "After every push". — [code-review](https://code.claude.com/docs/en/code-review), [code-review-costs](https://code.claude.com/docs/en/code-review-costs.md)
- [공식] 리뷰 레벨: Quick / Standard(기본) / Deep. 모델은 서비스가 정하고 선택할 수 없다. — [code-review](https://code.claude.com/docs/en/code-review)
- [공식] 과금: 정액 단가 없음. 토큰 사용량 기준으로 usage credits에서 청구되며 플랜 포함 사용량과 별개다. PR 작성자가 아니라 조직에 청구된다. 조직 단위 월 지출 한도를 걸 수 있고, 한도·잔액이 모자라면 리뷰를 건너뛰고 PR에 안내 코멘트를 남긴다. — [code-review-costs](https://code.claude.com/docs/en/code-review-costs.md)
- [공식] 현재 비용 문서에는 리뷰당 평균 금액이 없다. 저장소별 평균 비용은 관리자 화면에서 확인하라고 한다. — [code-review-costs](https://code.claude.com/docs/en/code-review-costs.md)
- [2차] 리뷰당 평균 $15~$25라는 수치가 여러 글에 인용되지만 research preview 시기의 수치다. Codersera(2026-10-26)는 "2026-10-15 GA, 리뷰당 공개 단가 없음, preview 시절 추정치는 GA 이전 것"이라고 정리했고 리뷰 시간 6~10분(preview 때 약 20분)은 벤더 보고 수치라고 적었다. — [Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)
- [공식] 규칙 입력: `CLAUDE.md`(루트 + 변경 파일의 상위 디렉터리들에 있는 것)와 `REVIEW.md`를 읽는다. `REVIEW.md`는 PR 자체가 아니라 base/기본 브랜치에서 읽는다. — [code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)
- [공식] 하위 디렉터리 `REVIEW.md`는 기본 브랜치가 보호되어 있을 때만 적용된다(보호 안 됨 → 루트 파일만, 보호 설정 확인 불가 → 아무것도 안 읽음). `test`, `examples`, `generated`, `vendor`, `node_modules` 등 이름의 디렉터리 아래 `REVIEW.md`는 적용되지 않는다. 하위 파일 합계 150,000바이트 한도. — [code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)
- [공식] 루트 `REVIEW.md`에서 `@파일명`으로 루트의 다른 파일(최대 8개, 합계 150,000바이트)이나 `.claude/skills/<folder>/SKILL.md`(30,000바이트 이하)를 포함할 수 있다. 서비스는 스킬을 실행하지 않고 본문만 읽는다. 심각도 낮추기·경로 제외·Nit 상한은 보호된 기본 브랜치의 루트 파일에서만 효력이 있다. — [code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)
- [공식] 문서의 비교표상 Team/Enterprise가 아닌 사용자의 선택지는 `/code-review`(누구나), ultrareview(claude.ai 로그인), 자체 CI(GitHub Actions/GitLab CI), 직접 만든 서브에이전트·스킬이다. — [code-review](https://code.claude.com/docs/en/code-review)

### Inferences
- 혼자 쓰는 private 저장소(Pro/Max 가정)의 현실적 조합: (a) PR 올리기 전 로컬 `/code-review`(추가 비용 없음), (b) 필요하면 로컬에서 `/code-review <PR#> --comment`로 PR에 인라인 코멘트, (c) 자동화를 원하면 `claude-code-action` + `CLAUDE_CODE_OAUTH_TOKEN`(구독 사용량 + Actions 분), (d) 큰 변경 직전에만 ultrareview(무료 3회 이후 $5~25). 관리형 Code Review는 Team 플랜으로 올려야 하므로 1인에게는 해당이 없다.
- 모노레포 경로별 규칙은 로컬 리뷰·Action에서는 폴더별 `CLAUDE.md`가 맡는다(Action은 Claude Code 그대로이므로 일반 메모리 규칙을 따를 것). 관리형 서비스는 폴더별 `CLAUDE.md`를 명시적으로 지원하고 폴더별 `REVIEW.md`는 브랜치 보호가 전제다.
- 로컬 `/code-review`와 Action의 `code-review` 플러그인은 `REVIEW.md`를 읽지 않으므로, 개인 사용자가 `REVIEW.md`를 만들어도 효과가 없다. 리뷰 규칙은 `CLAUDE.md`에 둬야 한다.
- 문서에 "Ultra" 플랜이 Pro·Max와 나란히 등장한다(ultrareview 무료 회차 표, OAuth 토큰 대상 플랜). 2026년에 생긴 상위 개인 플랜으로 보이나 이 조사에서 가격·출시일은 확인하지 않았다.

### Gaps
- 관리형 Code Review의 GA 날짜(2026-10-15)는 2차 출처로만 확인했다. 공식 Code Review 문서에는 preview/GA 표기가 없다(ultrareview 문서에는 research preview라고 명시).
- Team 플랜의 최소 좌석 수와 가격을 확인하지 못해 "1인이 Team을 사서 관리형 Code Review를 쓰는 비용"은 계산하지 못했다.
- Action으로 PR 리뷰 1건을 돌릴 때의 공식 토큰/달러 수치는 없다. $0.05~0.50은 비공식 추정이고 모델·PR 크기에 따라 크게 달라진다.
- OAuth 토큰으로 Action을 돌릴 때 구독 한도에서 얼마나 차감되는지에 대한 공식 수치는 없다.
- private 저장소의 GitHub Actions 무료 분 한도는 이번에 확인하지 않았다(GitHub 과금 문서 확인 필요).
- `/security-review`가 `CLAUDE.md`를 읽는지, 서브에이전트를 쓰는지는 명령 표의 한 줄 설명만으로는 알 수 없다.

## 2. OpenAI Codex 코드 리뷰

### Takeaway
Codex 리뷰는 GitHub PR에서 `@codex review` 코멘트 또는 저장소별 Automatic review로 실행되고 P0·P1만 올린다. 규칙은 `AGENTS.md`(가장 가까운 파일 우선, 중첩 지원)로 준다. ChatGPT 플랜(2차 출처상 Plus 이상)에 포함되지만 플랜별 리뷰 횟수 한도와 리뷰당 크레딧은 공개돼 있지 않다.

### Cited Findings
- [공식] 설정: GitHub 저장소를 Codex에 연결하고 Codex 설정의 code review에서 저장소를 골라 Automatic review를 켠다. 자동 리뷰 설정에는 저장소 push 또는 admin 권한이 필요하다. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md) (developers.openai.com/codex/integrations/github 에서 308 리다이렉트)
- [공식] 수동: PR에 `@codex review` 코멘트 → 👀 반응 뒤 표준 GitHub 리뷰를 게시. `@codex review for issues in the database migration`처럼 초점을 덧붙일 수 있다. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] GitHub에서는 P0·P1 이슈만 표시한다. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] 규칙: 저장소의 `AGENTS.md`를 찾아 적용한다. 규칙이 지배하는 코드에 가장 가까운 `AGENTS.md`에 `## Code Review Rules` 섹션을 둔다. 저장소 전체 규칙은 루트에, 서비스별 규칙은 중첩 파일(예: `services/experiment_reporting/AGENTS.md`)에 두고, 변경 파일마다 루트 규칙 + 더 구체적인 중첩 규칙이 적용된다. 포맷·린트는 CI에 두라고 권한다. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] 2026-07-20 OpenAI 블로그: Codex Code Review가 `AGENTS.md`의 저장소 맞춤 규칙을 써서 이슈를 잡고 근거 규칙을 가리킬 수 있게 됐다(검색 요약으로 확인). — [Custom Code Review rules for Codex](https://developers.openai.com/blog/custom-code-review-rules-for-codex)
- [공식] 섹션 이름 불일치: 검색에 잡힌 문서 버전은 예시 섹션을 "Review guidelines"로, 현재 문서는 `## Code Review Rules`로 적는다. — [검색 결과의 github 통합 문서](https://developers.openai.com/codex/integrations/github), [현재 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] Security Review(research preview)가 별도로 있다. `@codex security review` 코멘트 또는 "Whenever code review runs" 트리거. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] 가격표: Codex 포함 플랜은 Free $0, Go $8, Plus $20, Pro $100/$200/$500, Business $20/user/월(연간, 2인 이상; 월간 $25), Enterprise·Edu. API 키 옵션은 API 요율. — [Codex pricing](https://learn.chatgpt.com/docs/pricing) (developers.openai.com/codex/pricing 에서 리다이렉트)
- [공식] "Code Review usage applies only when Codex runs reviews through GitHub." GitHub 밖이나 로컬에서 돌린 리뷰는 일반 사용 한도에 포함된다. 리뷰 전용 횟수 한도와 크레딧 단가는 페이지에 없다. 한도에 닿으면 Plus·Pro는 추가 크레딧을 살 수 있다. — [Codex pricing](https://learn.chatgpt.com/docs/pricing)
- [2차] Codersera(2026-10-26): GitHub 리뷰는 Plus, Pro, Business, Enterprise/Edu에서 제공되고 API 키 로그인으로는 불가. GitLab은 베타. "OpenAI publishes no per-review price and no per-plan review quota." — [Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)
- [2차] OpenAI 커뮤니티에 "usage limits for code reviews" 메시지로 GitHub 리뷰가 거절됐는데 사용량 페이지의 한도 표시가 서로 달랐다는 보고가 있다(원문 403으로 열람 실패, 검색 요약만 확인). — [community.openai.com 스레드](https://community.openai.com/t/github-codex-code-review-refused-usage-limits-for-code-reviews-while-codex-usage-pages-show-conflicting-limits/1402074)
- [2차, 벤더 실행 벤치마크] Augment Code가 돌린 테스트에서 precision/recall은 Codex Code Review 68%/29%, Cursor Bugbot 60%/41%, Greptile 45%/45%, Claude Code 23%/51%로 인용된다. 경쟁사가 실행한 시험이고 검색 요약으로만 확인했으며 어느 글이 원출처인지 특정하지 못했다. — [gitautoreview 벤치마크 정리](https://gitautoreview.com/blog/ai-code-review-benchmark-2026)

### Inferences
- 이미 ChatGPT Plus($20)를 쓰고 있다면 Codex 리뷰는 추가 비용 없이 private 저장소 PR에 자동 리뷰를 붙이는 가장 값싼 경로일 가능성이 높다. 다만 한도가 공개돼 있지 않아 예측이 어렵다.
- P0·P1만 올리고 precision이 높다는(위 벤더 벤치마크) 점에서 "코멘트는 적고 정확한" 성향으로 알려져 있다. recall은 낮은 편으로 인용된다. 독립 검증은 찾지 못했다.
- 중첩 `AGENTS.md`가 모노레포 경로별 규칙을 그대로 지원한다. 폴더별 `CLAUDE.md`와 구조가 같아 내용을 맞추기 쉽다.

### Gaps
- Plus/Pro의 GitHub 코드 리뷰 주간 한도 수치를 공식 문서에서 찾지 못했다.
- Free/Go 플랜에서 GitHub 리뷰가 되는지 공식 문서로 확인하지 못했다(2차 출처는 Plus 이상이라고 함).
- 리뷰에 쓰이는 모델명을 공식 문서에서 확인하지 못했다.
- 2026년 Codex 리뷰 품질에 대한 독립적(벤더가 아닌) 정량 평가는 찾지 못했다.

## 3. Cursor Bugbot

### Takeaway
Bugbot은 2026년 5~6월에 월 $40 좌석제에서 사용량 과금으로 바뀌었다(평균 실행당 $1.00~$1.50, 벤더 수치). 개인은 Cursor 플랜의 포함 사용량에서 차감되며, 가격표상 Free·Plus에는 없고 Premium($30/월) 이상에 포함된다. 규칙은 `.cursor/BUGBOT.md`이고 하위 디렉터리 파일이 경로별로 적용된다.

### Cited Findings
- [공식] 2026-05-11 블로그: "$40 per seat per month subscription"에서 Teams·Individual 모두 사용량 과금으로 전환. 좌석 요금 폐지. Teams는 on-demand spend에서, 개인은 included usage에서 청구. 평균 실행 비용 $1.00~$1.50(PR 크기·복잡도에 따라). 기존 고객은 2026-06-08 이후 첫 갱신일부터 적용. — [Cursor blog: May 2026 Bugbot changes](https://cursor.com/blog/may-2026-bugbot-changes)
- [공식] 같은 글: 리뷰 effort를 고를 수 있게 됐다. High effort는 내부 실행에서 버그를 35% 더 찾았고 해결률은 80%로 유지됐다(벤더 주장). — [Cursor blog](https://cursor.com/blog/may-2026-bugbot-changes)
- [공식] 구 요금: 개인 $40/월에 월 200 PR까지, 팀 $40/user/월(검색 요약으로 확인). — [Legacy Bugbot pricing](https://cursor.com/docs/bugbot/legacy-pricing)
- [공식] 트리거: PR 업데이트마다 자동. 수동은 `cursor review` 또는 `bugbot run` 코멘트. 개인은 "멘션 때만" 또는 "PR당 1회"로 줄일 수 있다. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 과금 규칙: 리뷰 1건당 1회, 그 저장소에 Bugbot을 켠 계정에 청구. 개인은 포함 사용량 먼저, 그다음 선불 크레딧 또는 on-demand. 규칙 학습도 Bugbot 사용량을 쓴다. Autofix는 Cloud Agent 사용량으로 따로 청구. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 규칙: 루트 `.cursor/BUGBOT.md`는 항상 포함. 하위 디렉터리의 `BUGBOT.md`는 변경 파일에서 위로 올라가며 만나는 것이 포함된다(예: `backend/.cursor/BUGBOT.md`는 backend 파일 리뷰 때 적용). Cursor 프로젝트 규칙(`.cursor/rules/*.mdc`)은 Bugbot에 적용되지 않는다. 규칙 1개 30,000자, 합계 100,000자 한도. `@cursor remember [fact]`로 학습 규칙 저장, 학습·수동 규칙에는 경로 glob 범위를 줄 수 있다. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 설정 파일 `.cursor/config/bugbot.yaml`(PR base 브랜치에서 읽음, 64KB 초과 무시): 트리거, effort(Low/Default/High/Smart), 요약, autofix 모드. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 한도·제외: 기본 크기 한도를 넘는 PR은 건너뜀(수치 미공개), `linguist-generated` 파일 제외, 자격증명처럼 보이는 파일(`.env`, `*.pem`, `*.tfvars`, Terraform state 등)은 읽지 않음. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 지원 호스트: GitHub(GHES 포함), GitLab, Bitbucket, Azure DevOps. 로컬 사전 리뷰 `/review-bugbot`, `/review`(Cursor 3.7+, CLI). — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] 가격표(2026-11-24 열람, 요약본): 개인 플랜 Free $0, Plus $8, Premium $30, Super $100, Ultra $200. 비교표에서 "AI code reviews via Bugbot"은 Free·Plus 불가, Premium부터 포함. Bugbot 단가는 가격표에 없다. — [Cursor pricing](https://cursor.com/pricing)
- [2차] Codersera(2026-10-26): Bugbot은 Premium 이상과 Teams에 포함, Plus 제외, 리뷰당 사용량 과금. Bugbot Security Review가 2026-09-23 Teams·Enterprise로 출시. — [Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)
- [2차] Cursor 포럼에 새 사용량 과금이 "반복 푸시 워크플로와 파워 유저에게 불리하다"는 불만 스레드가 있다(제목만 확인). — [Cursor forum](https://forum.cursor.com/t/the-new-usage-based-bugbot-pricing-punishes-iterative-workflows-and-power-users/161134)
- [2차] 한 글은 실행당 $1.25, PR당 1회 가정 시 월 50 PR ≈ $62.50, 200 PR ≈ $250로 계산했다(검색 요약으로 확인). — [Activepieces](https://www.activepieces.com/blog/cursor-bugbot-pricing-2026-for-teams-on-a-budget.md)

### Inferences
- 1인 기준: Cursor Premium($30/월)을 이미 쓰지 않는다면 Bugbot만을 위해 가입해야 하고, 리뷰는 포함 사용량을 실행당 약 $1~1.5씩 깎는다. 푸시마다 자동 리뷰가 기본이므로 "PR당 1회"나 "멘션 때만"으로 바꾸지 않으면 비용이 푸시 횟수에 비례한다.
- 경로별 규칙(하위 `BUGBOT.md`)이 브랜치 보호 같은 전제 없이 동작해 모노레포에 맞추기 쉽다. 다만 `.cursor/rules`와 `CLAUDE.md`를 읽지 않으므로 규칙을 `BUGBOT.md`로 따로 관리해야 한다(Markdown 링크로 다른 `.md`를 규칙으로 끌어올 수는 있음).
- `*.tfvars`와 Terraform state를 읽지 않는 것은 Terraform 리뷰에서 값 파일이 검토 대상에서 빠진다는 뜻이다(`.tf` 본문은 해당 없음).

### Gaps
- Cursor 개인 플랜 이름(Plus/Premium/Super)은 이번 열람에서 본 것이고 2026년 상반기 글들의 이름(Hobby/Pro/Pro+/Ultra)과 다르다. 개편 날짜를 확인하지 못했으니 가격표 원문 재확인이 필요하다.
- Premium의 "포함 사용량"이 달러로 얼마인지, Bugbot 실행이 그중 얼마를 쓰는지 가격표 요약에서 확인하지 못했다.
- Bugbot 무료 체험이 지금도 있는지 확인하지 못했다.

## 4. Devin Review (Cognition), Greptile, Graphite Agent

### Takeaway
세 제품 모두 2026년에 가격 체계가 바뀌었다. Devin Review는 무료 preview가 끝나 14일 체험 뒤 사용량 과금, Greptile은 좌석제에서 크레딧제(1인 무료 Starter: 월 50 크레딧), Graphite는 Cursor에 인수돼 AI 리뷰가 좌석 플랜에 묶였다(무료 Hobby는 "limited"). 1인 private 저장소에서 계속 무료로 쓸 수 있는 것은 Greptile Starter와 Graphite Hobby의 제한적 리뷰뿐이다.

### Cited Findings

**Devin Review**
- [공식] 2026-04-14 발표: Devin Review는 "temporary free preview"에서 2주 무료 체험으로 바뀌고 이후 리뷰는 사용량 과금(각 실행의 모델 비용 기준, 리뷰당 정가 미공개). 오픈소스 저장소는 계속 무료. "매 커밋마다" 설정 사용자는 "PR 최초 오픈 시"로 이관. — [Cognition blog: New self-serve plans](https://cognition.com/blog/new-self-serve-plans-for-devin)
- [공식] 같은 발표의 플랜: Free $0, Pro $20/월, Max $200/월, Teams 사용량 과금(최소 $80/월), Enterprise. 구 Core·Team($500/월) 폐지. 셀프서브 초과 사용은 ACU가 아니라 달러로 청구. — [Cognition blog](https://cognition.com/blog/new-self-serve-plans-for-devin)
- [공식] 문서: 첫 리뷰부터 14일 무료 체험, 이후 크레딧 소모. PR마다 크기 표시 XS(≤2.25 ACU)~XL(>18 ACU). PR별 자동 리뷰 지출 한도. 분석 강도 Normal/Ultra. — [Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)
- [공식] 트리거: 자동(PR 생성/ready 시, 1회 또는 푸시마다), `/devin review` 코멘트(GitHub PR, GitLab MR), PR URL의 `github.com`을 `devinreview.com`으로 바꾸기(공개 PR은 계정 없이, private PR은 로그인 필요), Devin의 Review 페이지에 URL 붙여넣기. — [Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)
- [공식] 읽는 규칙 파일: `REVIEW.md`, `AGENTS.md`, `CLAUDE.md`, `CONTRIBUTING.md`, `.cursorrules`, `.windsurfrules`, `.cursor/rules`, `*.rules`, `*.mdc`, `.coderabbit.yaml`, `greptile.json`. `REVIEW.md`는 어느 디렉터리 레벨에나 둘 수 있다. 보안 스캔은 `SECURITY_MODEL.md`, `THREAT_MODEL.md` 등도 읽는다. — [Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)
- [공식] 기능: 관련 변경을 묶어 diff 옆에 설명, Bug Catcher(Bugs/Flags/Security), Auto-Fix(Devin 세션이 발견과 실패한 CI를 수정), Autoapprover(베타). 지원 호스트 GitHub, GitLab, Azure DevOps, Bitbucket. stacked PR은 GitHub.com만. — [Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)
- [2차] Cognition이 "Devin Review 2.0"에서 PR당 비용을 82% 줄였고 일반적인 리뷰가 $0.25~$0.75라는 보도가 있다(검색 요약으로만 확인, 원문 날짜 미확인). — [AlphaSignal](https://alphasignal.ai/news/cognition-slashes-devin-review-2-0-costs-by-82-per-pull-request)

**Greptile**
- [공식] 가격표(2026-11-24 열람, 요약본): Starter 무료 — 활성 개발자 1명, 월 50 무료 크레딧, 저장소 무제한, "Best for individual developers". Pro — 크레딧당 $1, 좌석 요금 없음, 개발자·저장소 무제한, 14일 무료 체험, 선불 크레딧을 조직이 공유. Enterprise — 맞춤(셀프호스팅, SSO, GitLab Self-Managed 등). — [Greptile pricing](https://www.greptile.com/pricing)
- [공식] 크레딧 소모: Base 리뷰 1, Plus 리뷰 3, Apex 리뷰 10, TREX 실행 3. — [Greptile pricing](https://www.greptile.com/pricing)
- [공식] 할인: OSI 라이선스 비상업 오픈소스 무료, 초기 스타트업은 6개월간 월 500 크레딧. — [Greptile pricing](https://www.greptile.com/pricing)
- [2차] 가격 변천: 2026-03-05 Agent v4와 함께 개발자당 $30(리뷰 50건 포함, 초과 건당 $1)의 기본+사용량 모델로 전환, 2026-09-25 Plus·Apex 티어 출시와 크레딧제 도입. 집계 사이트들의 열람 시점이 달라 서로 어긋난다(검색 요약으로 확인). — [Greptile v4 + New Pricing (공식 블로그, 제목만 확인)](https://www.greptile.com/blog/greptile-v4), [Costbench](https://costbench.com/software/ai-code-review/greptile/)
- [2차] 한 리뷰 글은 제목에서 "82% bug catch rate"와 "$1/review trap"을 언급한다(제목만 확인, 수치의 출처는 미확인). — [dev.to Greptile review 2026](https://dev.to/jovan_chan_9500711396d4e6/greptile-review-2026-82-bug-catch-rate-the-1review-trap-and-who-should-pay-30month-4jao)

**Graphite Agent (구 Diamond) / Graphite AI Reviews**
- [2차] Cursor가 2025-12-19 Graphite 인수를 발표했다. Graphite는 당분간 독립 제품·브랜드로 운영하며 Graphite의 AI Reviewer와 Cursor Bugbot의 장점을 합칠 계획이라고 밝혔다. — [TechCrunch 2025-12-19](https://techcrunch.com/2025/12/19/cursor-continues-acquisition-spree-with-graphite-deal), [Graphite blog: Graphite joins Cursor (공식)](https://graphite.com/blog/graphite-joins-cursor)
- [공식] 가격표(2026-11-24 열람, 요약본): Hobby 무료(개인 계정 저장소, stacked PR용 CLI, VS Code 확장, MCP, limited Graphite Chat, limited AI Reviews), Starter $20/user/월(연간 결제, GitHub Organization 저장소 전체, AI 리뷰 limited), Team $40/user/월(연간 결제, AI Reviews 무제한, AI 리뷰 커스터마이즈, 자동화, merge queue), Enterprise 맞춤. 연간 결제는 20% 할인. 페이지 배너에 "Cursor Cloud Agents are now in Graphite". — [Graphite pricing](https://graphite.com/pricing)
- [공식] 문서: AI reviews는 "powered by Graphite Agent"이고 저장소의 PR을 자동 리뷰하며 수동 설정이 필요 없다고 설명한다. 스타일이 아닌 실제 버그에 집중, 코드베이스 전체를 맥락으로 분석, 수정 제안, 팀의 코멘트 반응에서 학습(모두 벤더 설명). — [Graphite AI reviews docs](https://graphite.com/docs/ai-reviews)
- [2차] Graphite Agent는 Diamond의 새 이름이라는 설명이 기업 프로필에 있다(검색 요약으로 확인). — [Contrary Research](https://research.contrary.com/company/graphite)

### Inferences
- 1인 private 저장소 기준 월 비용 순서(PR 30건, 기본 등급 리뷰 가정): Greptile Starter $0(50 크레딧 이내, Base 리뷰만) < Graphite Hobby $0(한도 미공개의 limited) < Devin Review(체험 뒤 건당 과금, 2차 출처 기준 $0.25~0.75) < Graphite Team $40. Greptile에서 Plus/Apex 등급을 쓰면 50 크레딧은 각각 약 16건/5건으로 줄어든다.
- 경로별 규칙: Devin Review는 다른 도구의 규칙 파일(`CLAUDE.md`, `AGENTS.md`, `greptile.json` 등)을 그대로 읽고 디렉터리별 `REVIEW.md`를 지원해 기존 하네스를 재사용하기 가장 쉽다. Graphite는 리뷰 커스터마이즈가 Team 플랜 기능으로 표기돼 있어 무료 플랜에서는 규칙 주입이 제한될 가능성이 높다.
- Graphite의 차별점은 stacked PR 워크플로이고 이는 무료 CLI에 포함된다. 혼자 squash 머지하는 흐름에서는 이점이 크지 않다.
- Graphite는 Cursor 산하가 됐으므로 중장기적으로 Bugbot과 통합될 가능성이 있다(인수 발표의 계획 문구에 근거한 추정).

### Gaps
- Greptile 규칙 주입 방식(`greptile.json`, `.greptile/` 디렉터리, 디렉터리별 scope)과 코드베이스 그래프 인덱싱은 문서 페이지가 로그인 화면만 반환해 공식 확인에 실패했다. Devin 문서가 `greptile.json`을 호환 파일로 나열한다는 간접 증거만 있다.
- Greptile Starter가 private 저장소를 제한하는지, "active developer" 산정 방식은 가격표에 없다.
- Graphite Hobby/Starter의 "limited AI Reviews" 수치, 개인 private 저장소 지원 여부, 경로별 규칙 지원 여부를 확인하지 못했다(Customization 문서 미열람).
- Devin Review의 리뷰당 달러 단가는 공식 문서에 없다. Free/Pro 플랜에서 체험 종료 뒤 리뷰가 어떤 쿼터에서 차감되는지도 불명확하다(문서의 과금 설명이 Enterprise ACU 중심).
- "Devin Review 2.0"과 82% 인하의 공식 출처를 직접 확인하지 못했다.

## 5. Google Gemini / Jules

### Takeaway
Google의 PR 리뷰 기능은 Jules가 아니라 "Gemini Code Assist on GitHub"다. 현재 공식 문서(Google Cloud 문서로 이전됨)는 Google Cloud로 설치하는 enterprise 버전(Preview)만 설명하고, 개인용 무료 버전의 현재 상태는 이번 조사에서 확인하지 못했다. Jules는 자기 PR을 여는 비동기 코딩 에이전트이지 남의 PR 리뷰어가 아니다.

### Cited Findings
- [공식] Gemini Code Assist on GitHub는 PR을 요약하고 심층 리뷰를 생성한다. PR 코멘트에 `/gemini` 태그를 붙여 질문할 수 있다. — [Google Cloud docs: review repo code](https://docs.cloud.google.com/gemini/docs/code-review/review-repo-code) (developers.google.com/gemini-code-assist/docs/review-github-code 에서 301 리다이렉트)
- [공식] enterprise 버전은 Preview이며 Gemini Code Assist Enterprise와 별개 제품이고 Google Cloud를 통해 설치한다. 쿼터는 하루 100+ PR. 저장소별 또는 Google Cloud에서 여러 저장소에 걸쳐 설정과 스타일 가이드를 지정한다. GitHub Enterprise Server/Cloud 지원. — [Google Cloud docs](https://docs.cloud.google.com/gemini/docs/code-review/review-repo-code)
- [공식] `.github/workflows` 디렉터리의 파일에는 요약·제안을 생성하지 않는다. Developer Connect 연결은 항상 `us-east1`에 만들어진다. — [Google Cloud docs](https://docs.cloud.google.com/gemini/docs/code-review/review-repo-code)
- [공식, 검색 요약] 이전 문서 버전은 PR을 열면 초기 리뷰를 제공하고 `/gemini review` 명령으로도 호출할 수 있다고 설명했다. — [developers.google.com 문서(검색 결과)](https://developers.google.com/gemini-code-assist/docs/review-repo-code)
- [2차] Jules는 남의 PR을 리뷰하지 않고 자신의 변경으로 PR을 연다. 가격에 대해서는 "Google AI 구독에 묶여 있다"는 글과 "2026-04 기준 공개 베타 무료"라는 글이 충돌한다. — [dev.to Jules review](https://dev.to/dmaxdev/google-jules-review-the-async-coding-agent-worth-20month-4no), [baeseokjae Jules review 2026](https://baeseokjae.github.io/posts/google-jules-ai-agent-review-2026/)

### Inferences
- 현재 문서가 enterprise 버전만 다루고 Google Cloud 프로젝트 연결을 요구하므로, 1인 private 저장소에 붙이기에는 다른 선택지보다 설정 부담이 크다.

### Gaps
- 개인용(consumer) Gemini Code Assist GitHub 앱이 2026-11에도 무료로 유지되는지, 일일 리뷰 한도, private 저장소 지원 여부를 공식 출처로 확인하지 못했다. 현재 문서 요약에는 consumer 버전 설명이 없었다(폐지된 것인지 요약 누락인지 불명).
- `.gemini/config.yaml`, `styleguide.md` 등 맞춤 파일과 경로 제외 패턴은 이번에 확인하지 못했다.
- enterprise 버전의 가격을 찾지 못했다.

## 6. 공통: 모노레포 경로별 규칙과 스택(Java/Spring/MyBatis XML, Oracle SQL·Flyway, Python, React, Terraform) 대응

### Takeaway
경로별 규칙은 대부분이 "변경 파일에 가장 가까운 규칙 파일" 방식으로 지원한다(Claude: 폴더별 `CLAUDE.md`, Codex: 중첩 `AGENTS.md`, Bugbot: 하위 `BUGBOT.md`, Devin: 디렉터리별 `REVIEW.md`). 언어별 지원 범위를 명시한 공식 문서는 어느 벤더에서도 찾지 못했고, MyBatis XML·Oracle SQL·Flyway에 대한 독립 평가도 찾지 못했다.

### Cited Findings
- [공식] Claude 관리형 Code Review: 루트 `CLAUDE.md` + 변경 파일의 상위 디렉터리 `CLAUDE.md`를 읽는다. 하위 `REVIEW.md`는 보호된 브랜치에서만 적용. — [code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)
- [공식] Claude 로컬 `/code-review`: `CLAUDE.md`를 따른다(`REVIEW.md`는 안 읽음). — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- [공식] Codex: 변경 파일마다 루트 `AGENTS.md` 규칙 + 더 구체적인 중첩 `AGENTS.md` 규칙. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)
- [공식] Bugbot: 변경 파일에서 위로 올라가며 만나는 `BUGBOT.md`를 포함. 학습·수동 규칙에 경로 glob. — [Bugbot docs](https://cursor.com/docs/bugbot)
- [공식] Devin Review: `REVIEW.md`를 어느 디렉터리에나 둘 수 있고 `src/.agents/REVIEW.md`는 `src/`에 적용. Settings에서 추가 컨텍스트 파일 glob 지정. — [Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)
- [공식] 파일 종류에 따른 명시적 제외: Bugbot은 `*.tfvars`·Terraform state·`.env`를 읽지 않고(`.env.example`은 리뷰), Gemini는 `.github/workflows`에 제안하지 않으며, Claude ultrareview는 `.env`·`*.tfvars` 같은 이름의 미커밋 변경에 별도 업로드 규칙을 적용한다. — [Bugbot docs](https://cursor.com/docs/bugbot), [Google Cloud docs](https://docs.cloud.google.com/gemini/docs/code-review/review-repo-code), [ultrareview](https://code.claude.com/docs/en/ultrareview)
- [공식] Claude 관리형 Code Review와 Bugbot은 코드를 빌드·실행하지 않고 diff와 주변 코드를 읽어 판단한다(Claude 문서 명시). — [code-review](https://code.claude.com/docs/en/code-review)
- [공식] Anthropic의 `REVIEW.md` 예시는 "migrations that aren't backward compatible"을 Important로, `migrations/` 변경을 Important로 취급하는 규칙을 보여 준다. 마이그레이션 SQL에 대한 리뷰를 규칙으로 유도할 수 있다는 근거다. — [code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)

### Inferences
- 모든 제품이 범용 LLM으로 diff와 주변 파일을 읽는 방식이라 Java/Spring, Python, React(TypeScript), Terraform HCL처럼 흔한 언어는 무난할 것으로 추정된다. MyBatis 매퍼 XML의 동적 SQL, Oracle 방언(인터벌 파티션, `VARCHAR2(n CHAR)`, 힌트), Flyway 마이그레이션 순서는 도구가 기본으로 아는 영역이 아니므로 규칙 파일에 "무엇을 확인할지"를 적어 주는 것이 품질을 좌우할 것이다. 이는 출처가 있는 사실이 아니라 추정이다.
- 매퍼 XML ↔ Java 인터페이스 ↔ Flyway 스키마처럼 파일을 넘나드는 정합성 검사는 "주변 코드 전체를 읽는" 방식(Claude Code 로컬/Action은 저장소 전체 접근, Greptile·Graphite는 코드베이스 맥락을 내세움)이 diff 중심 방식보다 유리할 것으로 보이나, 이를 직접 비교한 자료는 찾지 못했다.
- 폴더별 `CLAUDE.md`를 이미 운영하는 모노레포라면 Claude 계열(로컬, Action)과 Devin Review는 추가 파일 없이 규칙을 물려받고, Codex는 `AGENTS.md`, Bugbot은 `BUGBOT.md`로 한 번 더 옮겨 적어야 한다.

### Gaps
- 벤더별 "지원 언어" 공식 목록을 찾지 못했다.
- MyBatis XML, Oracle SQL, Flyway, Terraform에 대한 리뷰 품질을 다룬 독립 벤치마크나 사용기를 찾지 못했다.
- Greptile, Graphite의 경로별 규칙 지원은 공식 확인 실패(4절 Gaps 참고).

## 7. 2026년의 주요 변화 (이름 변경, 인수, 가격 변경)

### Takeaway
2026년에는 거의 모든 제품이 정액·무료에서 사용량 과금으로 이동했고, 이름과 명령도 여러 번 바뀌었다. 2025년~2026년 초의 글에 나오는 가격과 명령은 대부분 지금과 다르다.

### Cited Findings
- [공식] Claude Code: 버그 리뷰 명령이 v2.1.147에서 `/simplify` → `/code-review`로 바뀌었고 `/review`는 별칭이 됐다. `/ultrareview`는 `/code-review ultra`의 별칭이 됐다. Action 리뷰 워크플로는 v2.1.229부터 PR에 코멘트를 남긴다(그 전에는 로그에만). — [code-review-local](https://code.claude.com/docs/en/code-review-local), [ultrareview](https://code.claude.com/docs/en/ultrareview), [github-actions](https://code.claude.com/docs/en/github-actions)
- [공식] Claude Code Action: `@beta` → `@v1`. `mode` 입력 삭제, `direct_prompt` → `prompt`, `max_turns`·`model`은 `claude_args`로 이동. — [github-actions](https://code.claude.com/docs/en/github-actions)
- [2차] Claude 관리형 Code Review가 2026-10-15 Team·Enterprise 대상으로 GA됐다. — [Codersera 2026-10-26](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)
- [공식] OpenAI: Codex 문서가 developers.openai.com에서 learn.chatgpt.com으로 리다이렉트된다. 2026-07-20 `AGENTS.md` 맞춤 리뷰 규칙 발표. Security Review(research preview) 추가. — [Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md), [OpenAI blog](https://developers.openai.com/blog/custom-code-review-rules-for-codex)
- [공식] Cursor Bugbot: 2026-05-11 발표, 2026-06-08 이후 갱신분부터 $40/좌석 → 사용량 과금. — [Cursor blog](https://cursor.com/blog/may-2026-bugbot-changes)
- [2차] Cursor: 2026-09-23 Bugbot Security Review 출시(Teams·Enterprise). — [Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)
- [2차/공식] Graphite: 2025-12-19 Cursor가 인수 발표. Diamond → Graphite Agent로 개명, 현재 가격표·문서는 "AI Reviews"로 표기. — [TechCrunch](https://techcrunch.com/2025/12/19/cursor-continues-acquisition-spree-with-graphite-deal), [Graphite pricing](https://graphite.com/pricing), [Graphite docs](https://graphite.com/docs/ai-reviews)
- [공식] Cognition: 2026-04-14 Devin 셀프서브 플랜 개편(Free/Pro $20/Max $200/Teams 최소 $80), Devin Review 무료 preview 종료 → 2주 체험 + 사용량 과금. — [Cognition blog](https://cognition.com/blog/new-self-serve-plans-for-devin)
- [2차] Greptile: 2026-03-05 v4와 함께 $30/개발자(50건 포함)+건당 $1로 변경, 2026-09-25 크레딧제와 Plus·Apex 티어. 현재 공식 가격표는 좌석 요금 없이 크레딧당 $1. — [Costbench](https://costbench.com/software/ai-code-review/greptile/), [Greptile pricing (공식)](https://www.greptile.com/pricing)
- [공식] Google: Gemini Code Assist GitHub 리뷰 문서가 developers.google.com에서 docs.cloud.google.com으로 이전됐고 enterprise 버전(Preview) 중심으로 기술된다. — [Google Cloud docs](https://docs.cloud.google.com/gemini/docs/code-review/review-repo-code)

### Inferences
- 2026-11 기준 1인 private 저장소에서 "추가 지출 없이" PR 리뷰를 얻는 경로는 이미 내고 있는 구독에 달려 있다: Claude Pro/Max → 로컬 `/code-review` 또는 Action+OAuth 토큰, ChatGPT Plus → Codex GitHub 리뷰, 구독 없음 → Greptile Starter(월 50 크레딧).
- 사용량 과금 제품(Bugbot, Devin Review, Greptile Pro, Claude 관리형/ultrareview)은 모두 "푸시마다 리뷰"가 비용을 배수로 만든다. 트리거를 "PR당 1회"나 수동으로 두는 것이 공통된 절약 방법이다(Claude·Cursor·Cognition 문서가 각각 같은 설정을 제공).

### Gaps
- 서비스 종료(shutdown) 사례는 이번 조사 범위의 제품에서 발견하지 못했다. 다만 Gemini consumer 리뷰 앱의 현황은 미확인이다.
- 각 변경의 정확한 날짜 중 2차 출처로만 확인한 것(Claude Code Review GA, Greptile 3월·9월 개편, Bugbot Security Review)은 공식 changelog로 재확인이 필요하다.
