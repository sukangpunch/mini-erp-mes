# CodeRabbit은 남기고 다른 계열 검토자를 더하라

2026년 11월 기준으로 CodeRabbit을 다른 봇으로 **바꿀 근거는 없고, 검토자를 한 겹 더할 근거는 있다.** 어느 도구가 Java·MyBatis·Oracle SQL 코드에서 CodeRabbit보다 낫다고 말해 주는 공개 자료는 Keycloak PR 10개짜리 벤더 벤치마크 하나뿐이고, 여러 벤치마크의 순위는 발표한 회사에 따라 뒤바뀐다. 반대로 CodeRabbit은 폴더별 `CLAUDE.md`와 `.claude/rules/`를 설정 없이 폴더 범위로 읽는다고 공식 문서에 적은 유일한 봇이고, Java·SQL·Terraform·Docker 린터를 함께 돌리며 한국어 댓글을 지원한다. 약점은 일관되게 측정된다. 댓글이 가장 많고 정밀도가 낮으며, 독립 연구에서 개발자가 답한 댓글의 56.3%가 거절됐다. 그래서 추천은 세 겹이다. PR을 올리기 전에 Claude Code의 로컬 `/code-review`(추가 비용 없음)를 돌리고, PR에서는 CodeRabbit을 `quiet` 프로필로 조여 쓰고, 마이그레이션·승인·수집기처럼 위험한 PR에만 OpenAI Codex 리뷰를 수동으로 부른다. 교차 모델 연구는 "교체"가 아니라 "추가"일 때만 검출률이 오른다고 보고하며(56.7% 대 42.7%), 그 근거도 단독 저자 프리프린트와 벤더 실험 수준이라 효과를 크게 기대하면 안 된다. Anthropic의 관리형 Code Review는 Team·Enterprise 전용이라 1인 개발자의 선택지가 아니다.

출처 표기: **[공식]**은 벤더 문서·가격표·변경 기록에서 확인한 것, **[학술]**은 논문과 프리프린트, **[2차]**는 블로그·집계 사이트·커뮤니티, **[벤더 벤치마크]**는 비교 대상 도구를 파는 회사가 낸 수치다. 공식 페이지 일부는 요약 모델을 거쳐 읽었으므로(Claude Code 문서와 CodeRabbit·GitHub 문서는 원문 확인, Cursor·Greptile·Graphite·Devin·OpenAI는 요약본) 결제 전에 숫자를 원문으로 한 번 더 확인해야 한다. 조사일은 2026-11-24다.

## 2026년에 거의 모든 봇이 사용량 과금으로 옮겨 갔다

2025년 글에 나오는 가격과 명령은 대부분 지금과 다르다. Copilot code review는 2026-06-01부터 리뷰 한 건에 AI Credits와 GitHub Actions 분을 함께 쓴다 [공식] ([GitHub Changelog](https://github.blog/changelog/2026-04-27-github-copilot-code-review-will-start-consuming-github-actions-minutes-on-june-1-2026/)). Cursor Bugbot은 좌석당 월 $40에서 실행당 평균 $1.00~$1.50의 사용량 과금으로 바뀌었다 [공식, 평균값은 벤더 수치] ([Cursor blog](https://cursor.com/blog/may-2026-bugbot-changes)). Devin Review는 무료 preview를 끝내고 14일 체험 뒤 사용량 과금이 됐고 [공식] ([Cognition blog](https://cognition.com/blog/new-self-serve-plans-for-devin)), Greptile은 좌석제에서 크레딧제로 갔으며 [공식] ([Greptile pricing](https://www.greptile.com/pricing)), Qodo는 상시 무료 플랜을 없앴다 [공식] ([Qodo Pricing](https://www.qodo.ai/pricing/)). 오픈소스 PR-Agent는 2026-04-23에 Qodo의 손을 떠나 커뮤니티 프로젝트가 됐고 라이선스는 Apache 2.0으로 돌아갔다 [공식] ([Qodo Blog](https://www.qodo.ai/blog/qodo-is-handing-pr-agent-over-to-the-community/)). Graphite는 Cursor에 인수됐다 [2차] ([TechCrunch](https://techcrunch.com/2025/12/19/cursor-continues-acquisition-spree-with-graphite-deal)). 사용량 과금 제품의 공통점은 "푸시마다 리뷰"가 비용을 푸시 횟수만큼 곱한다는 것이다. Claude 관리형 리뷰 문서도 같은 경고를 적는다 [공식] ([Code Review costs](https://code.claude.com/docs/en/code-review-costs.md)).

### Claude Code의 리뷰 수단은 넷이고, 1인이 쓸 수 있는 것은 셋이다

로컬 `/code-review`는 모든 플랜에서 세션 사용량으로 돌며 별도 요금이 없다. 대화를 보지 못한 백그라운드 서브에이전트가 diff를 검토하고, PR 번호를 대상으로 줄 수 있으며, `--comment`로 PR에 인라인 댓글을 올린다. `low`는 확신이 높은 발견만 보고해 오탐이 적다 [공식] ([code-review-local](https://code.claude.com/docs/en/code-review-local)). ultrareview(`/code-review ultra`)는 research preview로, 클라우드에서 리뷰어 여러 개가 병렬로 돌고 5~15분이 걸린다. Pro·Max에 계정당 무료 3회(갱신 없음)가 있고 그 뒤로는 회당 보통 $5~$25가 usage credits에서 나간다 [공식] ([ultrareview](https://code.claude.com/docs/en/ultrareview)). GitHub Action(`anthropics/claude-code-action`)은 `CLAUDE_CODE_OAUTH_TOKEN`을 넣으면 API 과금 대신 구독 사용량으로 돌고, v2.1.229부터 `--comment`로 PR에 인라인 댓글을 남긴다 [공식] ([github-actions](https://code.claude.com/docs/en/github-actions)). 네 번째인 **관리형 Code Review는 Team·Enterprise 플랜 전용**이고 토큰 사용량으로 따로 청구된다 [공식] ([code-review](https://code.claude.com/docs/en/code-review), [Code Review costs](https://code.claude.com/docs/en/code-review-costs.md)). 리뷰당 $15~$25라는 수치는 Anthropic이 2026년 3월 preview 때 낸 것이고 [공식 블로그] ([Claude blog](https://claude.com/blog/code-review)), 현재 문서에는 건당 단가가 없다. 2026-10-15 GA라는 날짜는 2차 출처로만 확인했다 [2차] ([Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)).

### 1인·비공개 저장소 기준 가격과 한도

| 도구 | 1인·비공개 저장소 최소 비용 | 한도와 과금 방식 | 근거 |
| --- | --- | --- | --- |
| CodeRabbit | Free $0(PR에서는 요약만, 리뷰는 CLI·IDE 시간당 3건), Essentials 월 $30(연간 $24) | Essentials는 시간당 PR 리뷰 5건, 리뷰당 파일 150개, 초과분은 파일당 $0.25 | [공식] ([Pricing](https://www.coderabbit.ai/pricing), [Plans](https://docs.coderabbit.ai/management/plans.md)) |
| GitHub Copilot code review | Pro 월 $10(Free에는 PR 리뷰 없음) | 월 1,500 AI Credits($15어치). 리뷰 1건 평균 Lite 약 $0.25, Balanced 약 $1.50, Max 약 $10. 비공개 저장소는 Actions 분도 차감 | [공식] ([Plans](https://docs.github.com/en/copilot/get-started/plans), [Models and pricing](https://docs.github.com/en/copilot/reference/copilot-billing/models-and-pricing)) |
| Claude Code `/code-review`(로컬) | 기존 구독에 포함 | 세션 사용량으로 계산 | [공식] ([code-review-local](https://code.claude.com/docs/en/code-review-local)) |
| Claude ultrareview | 무료 3회, 이후 회당 $5~$25 | 변경 파일 500개, 8,000줄 한도 | [공식] ([ultrareview](https://code.claude.com/docs/en/ultrareview)) |
| Claude Code GitHub Action | 구독 사용량 + Actions 분 | 공식 건당 수치 없음 | [공식] ([github-actions](https://code.claude.com/docs/en/github-actions)) |
| Claude 관리형 Code Review | 1인 플랜 불가 | Team·Enterprise 전용, 토큰 과금 | [공식] ([code-review](https://code.claude.com/docs/en/code-review)) |
| OpenAI Codex review | ChatGPT Plus 월 $20(Plus 이상이라는 것은 2차 출처) | 리뷰 횟수 한도와 건당 단가 미공개 | [공식] ([Codex pricing](https://learn.chatgpt.com/docs/pricing)), [2차] ([Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)) |
| Cursor Bugbot | Cursor Premium 월 $30 이상 + 실행당 평균 $1.00~$1.50 | 포함 사용량에서 차감. 기본이 푸시마다 리뷰 | [공식] ([Cursor pricing](https://cursor.com/pricing), [Bugbot docs](https://cursor.com/docs/bugbot)) |
| Greptile | Starter $0 | 개발자 1명, 월 50 크레딧(Base 리뷰 1, Plus 3, Apex 10). Pro는 크레딧당 $1 | [공식] ([Greptile pricing](https://www.greptile.com/pricing)) |
| Graphite | Hobby $0("limited AI Reviews", 수치 미공개), Team 월 $40 | 리뷰 커스터마이즈는 Team 기능 | [공식] ([Graphite pricing](https://graphite.com/pricing)) |
| Qodo | Pro Team 월 $30 | 2,000 크레딧으로 PR 리뷰 약 14건. 상시 무료 없음 | [공식] ([Qodo Pricing](https://www.qodo.ai/pricing/)) |
| PR-Agent(오픈소스) | $0 + 직접 넣는 LLM API 키 사용료 | 커뮤니티 유지 "legacy project" | [공식] ([README](https://raw.githubusercontent.com/The-PR-Agent/pr-agent/main/README.md)) |
| Sourcery | Pro 월 $15(연간 $12) | 숫자 한도 미공개 | [공식] ([Sourcery Pricing](https://www.sourcery.ai/pricing)) |
| Ellipsis | 토큰 원가 + 10% + 컴퓨트 | 좌석 요금 없는 에이전트 플랫폼 과금. 무료·체험 조건 미확인 | [공식] ([Ellipsis Pricing](https://www.ellipsis.dev/pricing)) |
| Devin Review | 14일 체험 뒤 사용량 과금 | 건당 정가 미공개. $0.25~$0.75라는 보도는 검색 요약으로만 확인 | [공식] ([Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)), [2차] ([AlphaSignal](https://alphasignal.ai/news/cognition-slashes-devin-review-2-0-costs-by-82-per-pull-request)) |

표에서 읽을 것은 두 가지다. 첫째, **CodeRabbit Free로는 PR에 줄 단위 리뷰가 붙지 않는다.** 지금 PR 댓글을 받고 있다면 Essentials 이상을 쓰고 있거나 14일 Advanced 체험 중이라는 뜻이다 [공식] ([Plans](https://docs.coderabbit.ai/management/plans.md)). 둘째, 값이 싸 보이는 선택지는 한도가 얕다. Copilot Pro의 1,500 크레딧은 Balanced 평균 단가로 나누면 월 10건 정도이고 채팅과 에이전트가 같은 한도를 쓴다(공식 단가로 계산한 값). Qodo는 리뷰 한 건에 약 $2.1을 쓰는 셈이다(공식 수치로 계산한 값).

## 벤치마크 순위는 발표한 회사가 정하고, 독립 근거는 소음을 가리킨다

공개 벤치마크는 10개가 넘지만 거의 모두 발표한 회사의 도구가 1위다. 더 큰 문제는 표본이다. Greptile, Augment, Martian offline 트랙은 같은 5개 저장소(Sentry, Cal.com, Grafana, Keycloak, Discourse)의 PR 50개를 쓴다 ([Greptile](https://www.greptile.com/benchmarks.md), [Augment](https://www.augmentcode.com/blog/we-benchmarked-7-ai-code-review-tools-on-real-world-prs-here-are-the-results), [Unblocked](https://getunblocked.com/benchmarks/code-review/index.md)). 벤치마크가 여러 개처럼 보여도 표본은 사실상 하나이고, 차이는 정답지와 채점 규칙에서 나온다. 같은 도구가 벤치마크마다 얼마나 달라지는지는 Greptile의 재현율이 보여 준다. 자체 발표 82%, Augment 재측정 45%, Macroscope 측정 24%, Martian offline 51%다.

| 벤치마크 | 주체와 성격 | CodeRabbit | 함께 볼 수치 | 한계 |
| --- | --- | --- | --- | --- |
| [Greptile](https://www.greptile.com/benchmarks.md) (2025-07) | 벤더 벤치마크 | 검출률 44% | Greptile 82, Bugbot 58, Copilot 54, Graphite 6 | 오탐과 소음을 재지 않는다고 명시 |
| [Augment](https://www.augmentcode.com/blog/we-benchmarked-7-ai-code-review-tools-on-real-world-prs-here-are-the-results) (2025-12) | 벤더 벤치마크 | 정밀도 36 / 재현율 43 | Codex 68/29, Bugbot 60/41, Claude Code 23/51, Copilot 20/34 | 정답지를 벤더가 수정. "Claude Code"의 구성 미기재 |
| [Macroscope](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark) (2025-09) | 벤더 벤치마크 | 검출률 45.76%, PR당 댓글 10.84개 | Bugbot 42.37%(0.91개), Graphite 18.26% | 정밀도 미측정 |
| [Martian offline](https://getunblocked.com/benchmarks/code-review/index.md) | 리뷰 도구를 팔지 않는 회사. 표는 벤더가 옮긴 것 | 재현율 59.5 / 정밀도 32.6 | Copilot 66.5/38.5, Claude Code 48.1/46.3, Bugbot 46.8/56.9, Devin 41.1/69.1 | 정밀도는 "정답지와 일치"이지 "옳다"가 아님 |
| [Martian online](https://www.greptile.com/content-library/greptile-martian-code-review-benchmark) (2026-07-30) | 위와 같음. 벤더가 옮긴 스냅숏 | 정밀도 64.9 / 재현율 51.6 | Greptile 76.2/50.6, Codex 73.3/50.0, Devin 73.6/48.6 | PR 수 미기재 |
| [Cursor](https://cursor.com/blog/bugbot-learning) (2026-04) | 벤더 벤치마크 | 해결률 48.96% | Bugbot 78.13, Greptile 63.49, Copilot 46.69, Codex 45.07 | LLM 판정, 기간과 설정 미기재 |

Martian의 독립성도 평가가 갈린다. 한 조사는 Martian을 "vendor-controlled dataset and harness"로 분류했다 [2차] ([Atlas](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)). Martian과 GitHub ReviewBench의 공식 리더보드 원본은 이번 조사에서 직접 읽지 못했고, 위 수치는 벤더 글을 거친 것이다. CodeRabbit이 의뢰한 Signal65 연구의 "정밀도 95.88%"는 다른 도구의 이름과 수치가 요약에 없어 비교 근거로 쓸 수 없다 [벤더 의뢰] ([Signal65](https://signal65.com/research/ai/evaluating-ai-code-review-tools-a-real-world-bug-detection-study/)).

순위는 믿기 어렵지만 벤치마크를 가로질러 반복되는 패턴은 믿을 만하다. **CodeRabbit은 재현율이 중상위이고 댓글이 가장 많으며 정밀도가 낮다.** Bugbot, Devin, Codex는 댓글이 적고 정밀도가 높은 편이다. Codex는 GitHub에서 P0·P1 이슈만 올린다고 공식 문서가 적는다 [공식] ([Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)). Copilot은 2025년 측정에서 최하위권이었다가 2026년 Martian에서 재현율이 올라왔으나 정밀도는 여전히 낮다. Graphite는 측정된 두 곳 모두에서 재현율이 가장 낮다. Sourcery와 Ellipsis는 어느 벤치마크에도 수치가 없다.

### 독립 연구가 말하는 것은 수용률과 거절 사유다

가장 무게 있는 독립 근거는 CodeRabbit을 직접 다룬 2026년 7월 논문이다. 239개 저장소, PR 10,191개에서 개발자가 답글을 단 CodeRabbit 댓글 31,073건 가운데 **수용 36.4%, 거절 56.3%**였다. 거절의 58.0%는 무효한 제안(오탐 43.3%)이고 **42.0%는 타당하지만 프로젝트 관행과 맞지 않는 것**(의도한 설계 절충 23.7%, 개발자 선호 18.3%)이었다 [학술] ([arXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)). 두 가지를 감안해야 한다. 데이터가 2025년 9월까지이고, 답글이 없는 댓글은 표본에서 빠졌다. 수용률은 월 약 0.5%p씩 올랐다. 그래도 거절의 42%가 관행 불일치라는 결과는 이 저장소에 직접 쓸모가 있다. 규칙 파일을 잘 먹이는 것이 소음을 줄이는 주된 수단이라는 뜻이기 때문이다.

다른 독립 연구도 방향이 같다. MSR 2026 논문은 코드 리뷰 에이전트 13개 중 12개의 평균 signal 비율이 60% 미만이라고 보고했다 [학술] ([arXiv 2604.03196](https://arxiv.org/abs/2604.03196)). 300개 프로젝트의 리뷰 대화 278,790건을 본 연구는 AI 제안이 사람 제안보다 유의하게 덜 채택되고, 채택되면 코드 복잡도와 크기가 더 늘어난다고 보고했다 [학술] ([arXiv 2603.15911](https://arxiv.org/abs/2603.15911)). Django 프로젝트는 2026년 3월 자동 리뷰를 껐다(도구 이름은 밝히지 않았다) [2차] ([Django Forum](https://forum.djangoproject.com/t/disabled-automated-reviews-in-the-django-repo/44531)). 반대쪽 수치도 있다. Anthropic은 자사 엔지니어가 틀렸다고 표시한 finding이 1% 미만이라고 발표했는데 [벤더 내부 수치] ([Claude blog](https://claude.com/blog/code-review)), 외부에서 잰 Claude Code의 정밀도는 23%(Augment), 46.3%(Martian offline), 79%(Qodo)로 흩어져 있다. 1%를 일반적인 정밀도로 읽으면 안 된다.

실무자 병행 비교 한 건은 도구 선택의 기준을 바꾼다. PHP·React 저장소 하나에서 CodeRabbit, Bugbot, Greptile, Sentry Seer를 3.5주 동안 함께 돌렸더니 지적된 위치 617곳 중 **93.4%는 한 도구만 짚었고 네 도구가 모두 짚은 곳은 없었다** [2차, 작성자는 Sentry 소속] ([dev.to](https://dev.to/_vjk/best-ai-code-reviewer-in-2026-we-ran-4-in-parallel-for-3-weeks-146-prs-679-findings-1c0f)). 저장소 하나의 결과지만, 재현율 순위 하나로 도구를 고르는 것보다 서로 다른 검토자를 겹치는 쪽이 낫다는 근거가 된다.

### 저장소를 탐색하는 리뷰어가 낫다는 독립 근거는 없다

2026년에는 주요 제품이 모두 저장소 탐색이나 다중 에이전트 구조를 쓴다고 밝히므로 "agentic 대 diff-only"로 제품을 가르기 어렵다. 통제된 학술 실험 두 건은 벤더 주장과 반대 방향이다. SWE-PRBench에서는 맥락을 더 넣어 줄수록 8개 모델 모두 점수가 떨어졌고 [학술] ([arXiv 2603.26130](https://arxiv.org/html/2603.26130v1)), CR-Bench에서는 반복 단계를 둔 에이전트가 재현율은 올렸지만(27.01% → 32.76%) 신호 대 잡음비는 떨어졌다(5.11 → 1.95) [학술] ([arXiv 2603.11078](https://arxiv.org/html/2603.11078v1)). 재현율과 정밀도를 함께 올렸다는 주장은 모두 벤더 자료다. 단계를 더하면 재현율이 오르고, 검증 단계가 없으면 소음도 같이 오른다고 보는 것이 자료와 맞는다.

## 폴더별 CLAUDE.md를 그대로 읽는 봇은 CodeRabbit과 Devin뿐이다

이 저장소는 루트 `CLAUDE.md`와 폴더별 `CLAUDE.md`, `.claude/rules/`에 설계 규칙을 둔다. 리뷰 봇이 이 파일을 읽지 못하면 규칙을 두 벌로 관리해야 하고, 위 논문이 보여 준 "관행 불일치" 거절이 늘어난다.

CodeRabbit의 code guidelines 기능은 기본값으로 켜져 있고 `**/CLAUDE.md`, `**/.claude/rules/**/*.md`, `**/AGENTS.md`를 기본 패턴으로 읽는다. 가이드라인 파일은 자기 디렉터리와 그 아래에만 적용된다(예: `src/frontend/CLAUDE.md`는 `src/frontend/` 아래에만). 파일 이름은 대소문자를 구분한다 [공식] ([Code guidelines](https://docs.coderabbit.ai/knowledge-base/code-guidelines)). 여기에 루트 `.coderabbit.yaml`의 `reviews.path_instructions`(경로 glob별 지시문)와 `reviews.path_filters`(리뷰 대상 제외)를 더할 수 있다. 디렉터리별 `.coderabbit.yaml`은 문서에 없고 설정 파일은 루트 하나다 [공식] ([Configuration reference](https://docs.coderabbit.ai/reference/configuration)). 다만 이 기능이 Essentials 플랜에서도 켜지는지는 문서에 플랜 조건이 없어 확정하지 못했다.

Devin Review도 `CLAUDE.md`, `AGENTS.md`, `.coderabbit.yaml`, `greptile.json`을 읽고 디렉터리별 `REVIEW.md`를 지원한다 [공식] ([Devin Review docs](https://docs.devin.ai/work-with-devin/devin-review)). Qodo는 `CLAUDE.md`와 `AGENTS.md`를 규칙 원본으로 지원한다고 적는다 [공식] ([Qodo Docs](https://docs.qodo.ai/governance/rule-enforcement/without-rule-system.md)). 나머지는 자기 파일을 요구한다. Codex는 변경 파일에 가장 가까운 `AGENTS.md`의 리뷰 규칙 절을 적용하고 중첩 파일로 서비스별 규칙을 둔다 [공식] ([Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)). 절 이름은 현재 문서가 `## Code Review Rules`, 이전 문서가 "Review guidelines"로 적어 서로 다르다 ([이전 문서](https://developers.openai.com/codex/integrations/github)). Bugbot은 `.cursor/BUGBOT.md`와 하위 디렉터리의 `BUGBOT.md`만 읽고 `.cursor/rules`조차 적용하지 않는다 [공식] ([Bugbot docs](https://cursor.com/docs/bugbot)). Copilot code review는 `.github/copilot-instructions.md`, `applyTo` glob이 붙은 `.github/instructions/*.instructions.md`, 루트 `AGENTS.md`를 읽으며, code review 문서에 `CLAUDE.md`는 나오지 않는다 [공식] ([About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review), [Add repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions)). Sourcery는 규칙을 저장소 파일이 아니라 웹 대시보드에 둔다 [공식, 검색 요약] ([Sourcery Docs](https://docs.sourcery.ai/reviews/review-rules/)). Greptile과 Graphite의 규칙 주입 방식은 문서를 열지 못해 확인하지 못했다.

Claude 계열 안에서도 읽는 파일이 다르다. 로컬 `/code-review`는 `CLAUDE.md`를 따르고 `REVIEW.md`는 읽지 않는다 [공식] ([code-review-local](https://code.claude.com/docs/en/code-review-local)). `REVIEW.md`와 하위 디렉터리 규칙은 관리형 Code Review의 기능이고, 하위 `REVIEW.md`는 기본 브랜치가 보호돼 있을 때만 적용된다 [공식] ([code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)). 1인 플랜에서는 `REVIEW.md`를 만들어도 효과가 없다.

### Java와 Oracle SQL에서 어느 봇이 낫다는 공개 근거는 없다

Java 비교 근거는 Greptile 벤더 벤치마크의 Keycloak PR 10개가 전부다(Greptile 8, Bugbot 6, CodeRabbit 5, Copilot 4, Graphite 0) [벤더 벤치마크] ([Greptile benchmarks](https://www.greptile.com/benchmarks.md)). 버그 하나가 10%p이므로 CodeRabbit 5와 Copilot 4의 차이에는 의미가 없다. Qodo 벤치마크에는 Java가 없다 ([dev.to, Qodo Research](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)). SQL 마이그레이션, MyBatis 매퍼 XML, Oracle 방언, Terraform, 동시성 결함을 도구별로 잰 자료는 찾지 못했다. 벤더별 "지원 언어" 공식 목록도 없다. Copilot만 "reviews code written in any language"라고 적는다 [공식] ([About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)).

문서로 확인되는 차이는 내장 정적 분석이다. CodeRabbit은 Java에 PMD와 Infer, SQL에 SQLFluff와 Squawk, Python에 Ruff, TypeScript·React에 ESLint와 Biome, Terraform에 TFLint·Checkov·Trivy, Docker에 Hadolint를 자동으로 고른다 [공식] ([Tools list](https://docs.coderabbit.ai/tools/list)). 다른 봇의 문서에서는 이런 목록을 찾지 못했고, Copilot code review 문서는 리뷰가 돌리는 린터를 이름으로 들지 않는다. 다만 SQL 쪽은 기대를 낮춰야 한다. SQLFluff의 Oracle 지원이 스타일 위주이고 Oracle 전용 규칙이 하나뿐이라는 평이 있다 [2차, SQL 리뷰 도구 판매사, 검색 요약만 확인] ([Bytebase](https://www.bytebase.com/blog/top-oracle-sql-review-tools/)). CodeRabbit이 Oracle 방언을 감지하는지, Flyway 파일을 어떻게 다루는지는 문서에 없다.

리뷰어가 코드를 실행하지 않는다는 점이 더 중요하다. Claude 관리형 Code Review는 빌드도 실행도 하지 않고 읽기만 한다고 공식 문서가 적는다 [공식] ([code-review](https://code.claude.com/docs/en/code-review)). 인터벌 파티션, `VARCHAR2(n CHAR)`, 매퍼와 스키마의 정합성 같은 것은 어떤 봇에게든 "규칙 파일에 적어 둔 만큼만" 보인다. Anthropic의 `REVIEW.md` 예시가 `migrations/` 변경을 Important로 올리는 규칙을 보여 주는 것처럼 [공식] ([code-review-customize](https://code.claude.com/docs/en/code-review-customize.md)), 마이그레이션 검토는 도구 선택보다 규칙 작성에 달려 있다. Oracle SQL이 실제로 도는지는 봇이 아니라 실제 Oracle에 Flyway를 적용하는 CI와 통합 테스트가 확인해야 한다. 이 문장은 출처가 있는 사실이 아니라 위 사실들에서 끌어낸 추론이다.

한국어 댓글은 CodeRabbit이 `language: ko-KR`로 지원한다 [공식] ([Configuration reference](https://docs.coderabbit.ai/reference/configuration)). Copilot code review 문서에는 댓글 언어 설정이 없다.

## 새 컨텍스트는 추론의 끌림을 줄이고, 다른 계열은 공유 맹점을 줄인다

"코드를 쓴 모델이 리뷰하면 안 된다"는 말에는 서로 다른 문제 두 개가 섞여 있다. 첫째는 작성 과정의 추론에 끌려가는 것이다. 이것은 새 컨텍스트로 줄일 수 있고 Anthropic이 그렇게 설계했다. 공식 문서는 `/code-review`가 "a fresh subagent that never saw your conversation"에서 돈다고 설명하고, 같은 문서에서 한계도 적는다. "by default it's the same model (or a smaller one) on the same task. You get parallelism or a fresh pair of eyes out of it, but not a smarter answer." [공식] ([Best practices](https://code.claude.com/docs/en/best-practices)). 둘째는 모델 계열이 공유하는 맹점이고, 이것은 새 컨텍스트로 없어지지 않는다. 350개 이상의 모델을 평가한 ICML 2025 논문에서 두 모델이 함께 틀렸을 때 같은 오답을 고른 비율이 60%였고, 같은 제공사·같은 아키텍처일수록 오류 상관이 높았다 [학술] ([arXiv 2506.07962](https://arxiv.org/abs/2506.07962v1)). 자기 선호 편향 논문들도 있지만 주로 글 채점을 다루고, 2026년 논문은 측정된 편향의 일부가 교란이라고 반박한다 [학술, 검색 요약만 확인] ([arXiv 2410.21819](https://arxiv.org/abs/2410.21819v1), [arXiv 2601.22548](https://arxiv.org/pdf/2601.22548)). 코드 결함 검출에 그대로 옮겨진다는 보장은 없다.

교차 모델 검토를 직접 잰 근거는 세 건이고 모두 약하다. 가장 통제된 실험(단독 저자 프리프린트, 심은 오류 150개, 검토 세션 900회)에서 **최상위 타사 모델 1회 검토는 같은 모델의 새 세션 검토보다 F1에서 유의하게 낫지 않았다.** 이득은 둘을 합칠 때 나왔다. 같은 모델 새 세션 1회 + 타사 모델 1회는 오류의 56.7%를 찾았고 같은 모델 새 세션 2회는 42.7%였다(p=.006). 가벼운 타사 모델은 도움이 되지 않았다 [학술, 프리프린트] ([arXiv 2610.01471](https://arxiv.org/abs/2610.01471)). 한 팀의 산출물 18개를 다룬 사례 연구에서는 확정 결함 154개 중 56.5%를 정확히 한 모델만 찾았고, 다른 제공사 모델을 두 번째로 더할 때 커버리지가 33.6%에서 57.1%로 올랐다. 저자 스스로 방향성일 뿐이라고 한정한다 [학술, 프리프린트] ([Zenodo](https://zenodo.org/records/20519585)). Greptile은 Claude가 쓴 PR에서 같은 모델 리뷰 약 53.7% 대 교차 리뷰 약 62.0%를 보고했지만, 유의성 검정이 없고 이 결과로 자사 기능을 판다 [벤더 실험] ([Greptile blog](https://greptile.com/blog/model-inversion)).

실무자 보고는 같은 방향이면서 비용도 함께 적는다. 한 개발자는 Claude가 통과시킨 변경에 다른 모델 리뷰를 51회 돌려 45회에서 버그를 하나 이상 찾았는데, **두 번째 모델 지적의 약 4분의 1은 틀렸다**고 적었다. 저자의 표현은 "a signal, not a benchmark"다 [2차] ([paddo.dev](https://paddo.dev/blog/claude-reviewing-claude)). 다른 개발자는 Claude Code의 Stop 훅으로 Codex에 diff를 넘기되 마이그레이션, `.sql`, `infra/`, 인증 경로는 diff가 작아도 반드시 검토하게 하고, "모든 차단은 구체적 실패 양상을 대야 한다"는 규칙을 넣었다 [2차] ([zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)). 이런 글은 워크플로를 만든 당사자가 쓴 것이고 실패한 구성은 글로 남지 않는다는 점을 감안해야 한다. 다른 벤더 모델을 쓰라는 공식 권고는 Anthropic과 OpenAI 어느 쪽 문서에서도 찾지 못했다.

결론은 분명하다. 근거는 **검토자를 바꾸는 것이 아니라 계열이 다르고 능력이 충분한 검토자를 하나 더하는 것**을 지지한다. 그리고 더한 검토자의 지적 가운데 4분의 1에서 절반은 버려야 하므로, 버릴지 판정하는 단계가 없으면 이득이 비용으로 바뀐다. Anthropic 문서도 같은 경고를 한다. "A reviewer that's asked to find problems will always find *something*. If you fix every finding, you end up with extra abstraction layers and tests for cases that can't happen." [공식] ([Best practices](https://code.claude.com/docs/en/best-practices)).

## 이 저장소에는 세 겹 구성이 맞다

추천의 전제는 두 가지다. Claude Code를 Pro나 Max 구독으로 쓰고 있고, CodeRabbit은 PR에 줄 단위 댓글이 붙는 유료 플랜(Essentials)이라는 것이다. 어느 쪽이든 사실과 다르면 아래 "전제가 다를 때"를 본다.

**첫째 겹, PR을 올리기 전 로컬 `/code-review`.** 추가 비용이 없고, 폴더별 `CLAUDE.md`를 그대로 따르며, 작성 대화를 보지 못한 서브에이전트가 검토하므로 추론의 끌림을 걸러 낸다 [공식] ([code-review-local](https://code.claude.com/docs/en/code-review-local)). 버그 사냥과 별개로, 이슈나 계획 문서와 대조하는 스펙 검토를 서브에이전트에 따로 시키는 방법도 공식 문서가 권한다 [공식] ([Best practices](https://code.claude.com/docs/en/best-practices)). 무료 3회인 ultrareview는 스키마처럼 크고 되돌리기 어려운 PR을 위해 남겨 둔다 [공식] ([ultrareview](https://code.claude.com/docs/en/ultrareview)).

**둘째 겹, PR에서 CodeRabbit을 조여서 유지.** 유지하는 이유는 성능 순위가 아니라 적합도다. 폴더별 `CLAUDE.md`와 `.claude/rules/`를 폴더 범위로 자동 적용한다고 문서에 적은 봇이고, 이 스택의 린터를 함께 돌리며, 한국어를 지원한다. Essentials의 시간당 5건, 리뷰당 파일 150개 한도는 1인 작업에 걸리지 않는다. 약점인 소음은 설정으로 다룬다. `reviews.profile`을 `quiet`으로 두면 중요한 것만 줄 댓글로 남고 나머지는 요약에 묶인다. `language: ko-KR`, 생성 파일과 잠금 파일을 빼는 `path_filters`, Flyway 마이그레이션 경로와 매퍼 XML 경로에 대한 `path_instructions`를 더한다 [공식] ([Configuration reference](https://docs.coderabbit.ai/reference/configuration)). 틀린 지적에 답글로 이유를 남기면 learnings로 저장된다는 점도 쓸 수 있다 [공식] ([Configuration reference](https://docs.coderabbit.ai/reference/configuration)).

**셋째 겹, 위험한 PR에만 Codex를 수동으로.** ChatGPT Plus 이상을 이미 쓰고 있다면 PR에 `@codex review`를 달아 호출한다. `@codex review for issues in the database migration`처럼 초점을 줄 수 있고 P0·P1만 올리므로 소음이 적다 [공식] ([Codex GitHub 문서](https://learn.chatgpt.com/docs/third-party/github.md)). 계열이 확실히 다른 검토자는 이 구성에서 Codex뿐이다. 대상은 되돌릴 수 없는 변경과 이 프로젝트가 속성 기반 테스트로 지키려는 영역, 즉 Flyway 마이그레이션, 승인 검사, 수집기 멱등성, Terraform이다. 자동 리뷰를 켜지 않는 이유는 리뷰 횟수 한도가 공개돼 있지 않고 [2차] ([Codersera](https://codersera.com/blog/ai-code-review-bots-comparison-2026/)), 모든 PR에 검토자 둘을 붙이면 판정할 댓글만 늘기 때문이다. 대가는 규칙 파일이다. Codex는 `CLAUDE.md`를 읽지 않으므로 `AGENTS.md`에 리뷰 규칙을 한 번 더 적어야 하고 두 파일이 어긋날 위험이 생긴다. 이 저장소는 이미 문서 정합성 검사를 두고 있으니 `AGENTS.md`의 리뷰 규칙도 그 검사에 넣는 것을 검토할 만하다(이 문장은 제안이며 출처가 없다). ChatGPT 구독이 없다면 리뷰 한도가 미공개인 상태에서 월 $20를 새로 내야 하므로, 이 겹은 건너뛰고 앞의 두 겹으로 시작하는 편이 맞다.

**운영 규칙 세 가지.** 봇은 "푸시마다"가 아니라 PR당 한 번이나 수동으로 돌린다. 사용량 과금 봇에서는 비용이, 정액 봇에서는 판정할 댓글이 푸시 수만큼 늘기 때문이다. 봇 지적은 Claude Code가 코드와 대조해 검증한 뒤에만 고치고, 정확성과 보안 지적만 차단 사유로 삼는다. 자동 수정 루프는 3회로 묶는다 [2차] ([paddo.dev](https://paddo.dev/blog/claude-reviewing-claude), [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)). 사람 검토자가 없는 저장소에서는 어느 지적을 버릴지 정하는 사람이 작성자 본인뿐이고, 거절된 CodeRabbit 댓글의 42%가 "맞는 말이지만 따르지 않는 것이 옳았던" 경우였다는 점이 이 규칙의 근거다 [학술] ([arXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)).

### 고르지 않은 것과 이유

Copilot code review는 `CLAUDE.md`를 읽는다는 공식 확인이 없고, 정밀도가 측정마다 낮으며, 과금이 두 갈래다. 개인 플랜은 2026-04-24부터 상호작용 데이터가 기본으로 학습에 쓰여 직접 거부해야 한다 [공식·2차, 검색 요약만 확인] ([GitHub changelog](https://github.blog/changelog/2026-03-25-updates-to-our-privacy-statement-and-terms-of-service-how-we-use-your-data/), [The Register](https://www.theregister.com/2026/03/26/github_ai_training_policy_changes/)). Bugbot은 Cursor Premium에 가입해야 하고 규칙을 `BUGBOT.md`로 따로 관리해야 하며, 푸시마다 리뷰가 기본이다. Claude Code GitHub Action은 PR 자동 댓글을 추가 지출 없이 얻는 경로지만 작성자와 같은 계열이라 로컬 `/code-review`와 겹치고, 구독 한도를 얼마나 쓰는지 공식 수치가 없다. Graphite는 측정된 재현율이 가장 낮고 장점인 stacked PR은 혼자 squash 머지하는 흐름에서 쓸 일이 적다. Qodo는 월 $30에 약 14건이라 건당 단가가 높다. Sourcery는 규칙이 대시보드에 있어 변경이 PR 이력에 남지 않고 품질 수치가 없다. Ellipsis는 가격 페이지가 에이전트와 컴퓨트 단가만 말해 PR 리뷰 봇으로서의 현재 상태를 확인하지 못했다. Devin Review는 `CLAUDE.md`를 읽고 정밀도가 높게 측정됐지만 건당 정가가 공개돼 있지 않다.

### 전제가 다를 때

CodeRabbit이 Free 플랜이라면 PR에는 요약만 달리고 있는 것이다. 이때는 월 $24~$30를 내고 Essentials로 갈지 정해야 한다. 내지 않기로 한다면 로컬 `/code-review <PR번호> --comment`로 PR에 인라인 댓글을 올리고 [공식] ([code-review-local](https://code.claude.com/docs/en/code-review-local)), 계열이 다른 검토자는 Codex(구독이 있을 때)나 Greptile Starter(월 50 크레딧)로 채운다. Greptile은 규칙 파일을 읽는 방식과 Starter의 비공개 저장소 조건을 확인하지 못했으므로 써 보고 판단해야 한다. 비용을 줄이려고 CodeRabbit을 끊고 Claude 계열만 남기는 구성은 권하지 않는다. 검토자가 모두 작성자와 같은 계열이 되기 때문이다.

### 확인하지 못한 것

추천을 뒤집을 수 있는 미확인 사항은 다음과 같다. CodeRabbit이 내부에서 어떤 모델을 쓰는지 확인하지 않았다. Claude 계열을 쓴다면 "다른 검토자"로서의 독립성이 줄고, 그만큼 Codex 겹의 가치가 커진다. CodeRabbit code guidelines와 내장 린터가 Essentials에서 모두 동작하는지, SQLFluff가 Oracle 방언으로 도는지도 문서에 없다. Codex의 플랜별 리뷰 한도, 리뷰에 쓰는 모델, ChatGPT 구독 경유 코드의 보존·학습 정책은 공식 문서에서 찾지 못했다. 개인 계정 비공개 저장소의 무료 GitHub Actions 분, Claude Team 플랜의 최소 좌석과 가격, Cursor 개인 플랜 개편 날짜와 Premium의 포함 사용량도 미확인이다. Martian과 ReviewBench의 11월 현재 순위는 원본 리더보드를 읽지 못했다. Reddit과 일부 Hacker News 글타래, 벤더별 개인정보 처리 방침 원문(CodeRabbit의 "학습에 쓰지 않는다"는 문구 포함)은 검색 요약으로만 봤다. Korbit, Baz, Google Gemini Code Assist 개인용 앱의 현재 상태는 조사하지 못했다. 마지막으로 MyBatis XML, Oracle SQL, Flyway, LangGraph, Terraform에서의 리뷰 품질은 어느 도구에 대해서도 공개 자료가 없다.

## Conclusion

공개 자료는 "어느 봇이 가장 좋은가"에 답하지 못하지만 "무엇이 결과를 좌우하는가"에는 답한다. 거절된 댓글의 42%가 프로젝트 관행과의 불일치였고, 네 도구의 지적이 93% 겹치지 않았으며, 교차 검토의 이득은 추가할 때만 나타났다. 세 결과를 함께 놓으면 도구 교체보다 규칙 파일의 품질, 검토자의 다양성, 지적을 버리는 절차가 더 큰 변수다. 이 저장소가 이미 `CLAUDE.md`와 `.claude/rules/`에 설계 규칙을 적어 둔 것은 어떤 봇을 쓰든 가장 큰 자산이고, 그 자산을 추가 작업 없이 쓰는 봇이 지금 쓰고 있는 CodeRabbit이다.

가장 믿을 만한 비교는 이 저장소에서 직접 만드는 것이다. 한 달 동안 PR마다 각 검토자의 지적을 수용, 거절(오탐), 거절(의도한 설계)로 나눠 적으면 Java·MyBatis·Oracle 코드에 대한 수용률이 나오고, 그것은 어떤 공개 벤치마크에도 없는 숫자다. 시장이 반년 사이에 가격 체계를 통째로 바꾼 만큼 이 구성도 고정값이 아니다. Codex의 리뷰 한도가 공개되거나 Claude 관리형 Code Review가 개인 플랜으로 내려오면 다시 따져 볼 일이다.
