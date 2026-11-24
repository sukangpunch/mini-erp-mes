# 기존 AI PR 리뷰 봇 비교 (2026년 11월 기준)

조사일: 2026-11-24. 대상: CodeRabbit, GitHub Copilot code review, Qodo(구 Qodo Merge / PR-Agent / CodiumAI)와 오픈소스 PR-Agent, Sourcery, Ellipsis, 그 밖의 전용 봇(Greptile, cubic, Kodus, Bito, Macroscope).

표기 규칙
- **[공식]**: 벤더의 가격 페이지, 문서, 변경 기록을 2026-11-24에 직접 열어 확인한 내용. 페이지에 게시일이 없으면 "조회일 2026-11-24"로 본다.
- **[공식·검색 요약]**: 공식 도메인의 글이지만 본문을 직접 열지 않고 검색 결과 요약으로만 본 내용. 확정 근거로 쓰기 전에 원문 확인이 필요하다.
- **[2차]**: 블로그, 가격 추적 사이트, 비교 글. 경쟁사가 쓴 비교 글(cubic, Kodus 블로그)이 많아 수치가 서로 어긋난다.
- **[벤더 주장]**: 벤더가 자기 제품에 대해 한 말로, 독립 검증이 없는 것.
- 가격, 설정 파일 이름, 제품명은 원문 그대로 적었다.

---

## 1. 플랜, 가격, 한도 (비공개 저장소 하나를 쓰는 1인 개발자 기준)과 2026년 가격 변경

### Takeaway
2026년에 "비공개 저장소 PR 리뷰를 무기한 무료로" 주는 곳은 거의 사라졌다. CodeRabbit Free는 PR에서 요약만 하고(리뷰는 CLI와 IDE에서만), Qodo는 상시 무료 플랜을 없앴으며, Copilot은 6월 1일부터 리뷰마다 AI Credits와 Actions 분을 함께 쓴다. 공식 페이지로 확인한 무료 선택지는 Greptile Starter(1인, 월 50 credits)와 Kodus Community(자기 API 키 사용)이고, 유료 최저가는 Copilot Pro $10, Sourcery Pro $12~15, Bito Team $12~15, CodeRabbit Essentials $24~30이다.

### Cited Findings

**CodeRabbit**
- [공식] 유료 플랜은 사용자당 월 Essentials $30(연간 결제 $24), Team $60($48), Advanced $90($72), Enterprise 문의. 연간 결제 20% 할인. — [CodeRabbit Pricing](https://www.coderabbit.ai/pricing) (조회 2026-11-24)
- [공식] 개발자당 시간당 PR 리뷰 한도: Essentials 5, Team 8, Advanced 10, Enterprise 12 (Fair Usage Policy 적용). 연결 저장소(linked repositories): Essentials 1, Team 5, Advanced 10, Enterprise 20. — [CodeRabbit Pricing](https://www.coderabbit.ai/pricing)
- [공식] 한도를 넘긴 리뷰는 사용량 과금으로 이어 갈 수 있다: "Continued reviews cost $0.25 per reviewed file". 관리자가 Automatic / On demand / Off와 월 지출 상한을 정한다. CodeRabbit Agent는 에이전트 분당 $0.40, Deep Scan은 스캔별 변동 가격. — [CodeRabbit Pricing](https://www.coderabbit.ai/pricing)
- [공식] Free 플랜은 공개·비공개 저장소 무제한, 카드 불필요. 단 PR에서는 "PR summarization only"이고 코드 리뷰는 VS Code 확장과 CLI에서만 된다. Free 한도: PR 요약 시간당 1건, IDE 리뷰 시간당 3건, CLI 리뷰 시간당 3건, 리뷰당 파일 150개, 채팅 없음, linked repositories 0, knowledge repositories 0. — [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md) (조회 2026-11-24)
- [공식] 유료 플랜의 리뷰당 파일 상한: Essentials 150, Team/Advanced/Enterprise 300. 한도는 개발자 단위, 롤링 윈도로 초기화. — [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md)
- [공식] 새 조직은 14일 Advanced 체험으로 시작한다(시간당 리뷰 10건, PR당 파일 300개, 채팅 시간당 50건). 구독하지 않으면 Free로 돌아간다. — [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md)
- [공식] 공개 저장소는 무료 리뷰: "receive free reviews forever for public repositories." 가격 페이지의 플랜 표에는 Free 카드가 없다. — [CodeRabbit Pricing](https://www.coderabbit.ai/pricing)
- [2차] 2026년 변경 이력(가격 추적 사이트): 5월에 플랜 추가, 8월에 한도에 Fair Usage Policy 문구 추가, 9월 1일에 Pro / Pro Plus가 Essentials / Team으로 이름이 바뀌고 Advanced와 Cloud Coding Agent 추가 상품이 생김, 에이전트 초과 요금이 분당 $0.50에서 $0.40으로 인하. — [PricingSaaS: CodeRabbit 2026D244](https://pricingsaas.com/companies/coderabbit/diffs/2026D244), [PricingSaaS 기사](https://pricingsaas.com/news/article/coderabbit-cuts-agent-overage-pricing-20-as-ai-coding-tools-race-to-scale-usage), [Costbench 2026-05](https://costbench.com/changelog/coderabbit-plan-added-2026-05/)
- [2차, 서로 충돌] "CodeRabbit이 무료 플랜을 없앴다"는 주장([PricingSaaS](https://pricingsaas.com/companies/coderabbit))과 "가격 페이지에서 카드만 빠졌을 뿐 조건은 그대로"라는 정정([agentdeals.dev](https://agentdeals.dev/vendor/coderabbit-ai))이 있다. 공식 문서에는 Free 플랜이 남아 있으므로 후자가 공식 문서와 맞는다 — [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md).

**GitHub Copilot code review**
- [공식] 개인 플랜 가격과 월 AI Credits: Copilot Pro $10(1,500 = 기본 1,000 + flex 500), Pro+ $39(7,000), Max $100(20,000), Business 좌석당 $19(사용자당 1,900), Enterprise 좌석당 $39(3,900). — [GitHub Docs: Plans for GitHub Copilot](https://docs.github.com/en/copilot/get-started/plans) (조회 2026-11-24)
- [공식] Copilot Free에는 PR 리뷰가 없다. 표에는 "Only 'Review selection' in VS Code"로 적혀 있고, 개념 문서도 "the Copilot Free plan, which does not include Copilot code review"라고 쓴다. Student, Pro, Pro+, Max에는 포함. — [GitHub Docs: Plans](https://docs.github.com/en/copilot/get-started/plans), [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)
- [공식] "1 AI credit = $0.01 USD". 리뷰 1건의 예상 비용(Actions 분 제외): Lite $0.05~$1(평균 약 $0.25), Balanced $0.25~$5(평균 약 $1.50), Max $1.50~$25(평균 약 $10). PR 크기와 저장소 커스텀 지시문이 클수록 비용이 오른다. Adaptive는 설정한 상한 안에서 단계를 고른다. — [GitHub Docs: Models and pricing](https://docs.github.com/en/copilot/reference/copilot-billing/models-and-pricing) (조회 2026-11-24)
- [공식] 2026-06-01부터 리뷰 1건이 두 갈래로 과금된다. AI Credits(사용량 기반 과금으로 전환)와 GitHub Actions 분이다. 비공개 저장소에서는 플랜에 포함된 Actions 분에서 빠지고 초과분은 표준 요금이다. 공개 저장소는 그대로 무료다. 대상은 Copilot Pro, Pro+, Business, Enterprise. 그 전에는 premium request(PRU) 한도만 썼다. — [GitHub Changelog 2026-04-27](https://github.blog/changelog/2026-04-27-github-copilot-code-review-will-start-consuming-github-actions-minutes-on-june-1-2026/)
- [공식·검색 요약] premium request 모델은 토큰 기반 AI Credits로 대체됐다. 연간 결제로 legacy 과금에 남은 Pro/Pro+ 사용자에게는 2026-06-01부터 code review 모델 배수 13이 적용된다(리뷰 1건 = premium request 13개). — [GitHub Docs: premium requests (legacy)](https://docs.github.com/en/copilot/reference/copilot-billing/request-based-billing-legacy/github-copilot-premium-requests), [GitHub Changelog 2026-06-01](https://github.blog/changelog/2026-06-01-updates-to-github-copilot-billing-and-plans/)
- [공식] self-hosted runner를 쓰면 Actions 분을 쓰지 않는다. larger runner는 분당 요금이 더 높다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)

**Qodo (구 Qodo Merge)**
- [공식] 상시 무료 플랜 없음: "We don't offer a permanent free tier." 체험은 14일 $0, 카드 불필요, "Unlimited reviews and credits". 끝나면 플랜을 고를 때까지 리뷰가 멈춘다("Reviews pause"). — [Qodo Pricing](https://www.qodo.ai/pricing/) (조회 2026-11-24)
- [공식] Pro Team은 "$30 /mo"에 "~14PR reviews 2,000 credits", "$.015 per credit, pooled across the team", "No rate limits". 크레딧은 월 주기 끝에 소멸하고, 초과분은 설정한 상한까지 같은 단가로 과금된다. 저장소·사용자·리뷰 수 제한 없음. Enterprise는 Custom. — [Qodo Pricing](https://www.qodo.ai/pricing/)
- [공식] 오픈소스 프로젝트는 Qodo for Open Source 프로그램에 신청해 무료로 쓸 수 있다. — [Qodo Pricing](https://www.qodo.ai/pricing/)
- [공식] 오픈소스 PR-Agent는 2026-04-23에 커뮤니티로 넘어갔다. 저장소가 qodo-ai/pr-agent에서 The-PR-Agent 조직으로 옮겨 갔고, 라이선스는 AGPL v3에서 Apache 2.0으로 돌아갔다. 첫 외부 메인테이너는 Naor Peled. — [Qodo Blog 2026-04-23](https://www.qodo.ai/blog/qodo-is-handing-pr-agent-over-to-the-community/)
- [공식] PR-Agent README는 스스로를 "community-maintained legacy project of Qodo"라 부르고 Qodo의 호스팅 제품과 별개라고 적는다. 실행 비용은 직접 넣는 LLM API 키 사용료뿐이다(OpenAI, Anthropic Claude, Google Gemini, DeepSeek, Mistral 등 LiteLLM 경유). — [The-PR-Agent/pr-agent README](https://raw.githubusercontent.com/The-PR-Agent/pr-agent/main/README.md) (조회 2026-11-24)

**Sourcery**
- [공식] Open Source: 무료, 공개 저장소만. Pro: 개발자당 월 $12(연간) / $15(월간), 비공개 저장소 리뷰 포함. Team: $24(연간) / $30(월간), 보안 스캔 포함. Enterprise: Custom(self-hosted, BYO LLM keys). — [Sourcery Pricing](https://www.sourcery.ai/pricing) (조회 2026-11-24)
- [공식] 설치하면 조직 전체가 14일 Team 체험을 받는다: "Install Sourcery and your whole organization gets 14 days of Team, with no card needed." 좌석은 지정한 개발자만 과금. 숫자로 된 리뷰 한도는 없고 "higher review limits"라고만 적혀 있다. — [Sourcery Pricing](https://www.sourcery.ai/pricing)

**Ellipsis**
- [공식] 좌석 요금이 없는 사용량 과금으로 바뀌었다: "Agents cost tokens + 10%. No per-seat or idle fees." 토큰은 원가, 플랫폼 수수료 10%, 컴퓨트 $0.142 / vCPU-hour와 $0.024 / GB-hour. 자기 AWS VPC에 배포하는 선택지가 있다. 지원 패키지는 선택 사항으로 월 $5,000 / $10,000 / $15,000. 페이지에 무료 플랜과 체험 조건은 적혀 있지 않다. — [Ellipsis Pricing](https://www.ellipsis.dev/pricing) (조회 2026-11-24)

**그 밖의 전용 봇**
- [공식] Greptile: Starter(Free)는 "Best for individual developers", 활성 개발자 1명, 월 50 free credits, "Unlimited repositories". Pro는 좌석 요금 없이 credit당 $1, 14일 체험. 실행당 credits: Base review 1, Plus review 3, Apex review 10, TREX run 3. 오픈소스는 OSI 라이선스의 비상업 프로젝트에 무료. — [Greptile Pricing](https://www.greptile.com/pricing) (조회 2026-11-24)
- [공식] cubic: Team $40, Pro $99, Max $200(개발자당 월, 월간 결제). 개발자당 리뷰 줄 수 40,000 / 80,000 / 160,000. 연간 -20%. 가격 페이지에 무료 플랜과 체험은 보이지 않는다. — [cubic Pricing](https://www.cubic.dev/pricing) (조회 2026-11-24)
- [2차, 공식과 충돌] cubic에 무료 Starter(조직당 월 PR 리뷰 20건)와 14일 체험이 있고 공개 저장소는 무료라는 서술이 cubic 자사 블로그에 있다. 위 가격 페이지 내용과 맞지 않는다. — [cubic Blog: AI code review pricing](https://www.cubic.dev/blog/ai-code-review-pricing)
- [공식] Kodus: Community 무료(self-hosted 또는 Kodus 호스팅, 자기 API 키로 "Unlimited PRs using your own API key", Kody Rules 10개, 플러그인 3개). Teams는 개발자당 월 $10(연간 $8) + 토큰. Teams 체험은 "14-day trial • up to 35 PR reviews"이고 체험 중에는 토큰 포함. — [Kodus Pricing](https://kodus.io/en/pricing/) (조회 2026-11-24)
- [2차] Kodus 라이선스는 AGPLv3라는 서술. — [Kodus Blog: Cubic alternatives](https://kodus.io/en/cubic-alternatives/)
- [공식] Bito AI Code Review Agent: Team "$12 $15", Professional "$20 $25"(좌석당 월, 두 숫자 중 어느 쪽이 연간인지 페이지에 표시 없음). "5K lines/seat/month included, $5 per 1K after". Professional은 14일 무료 체험, 카드 불필요. 무료 플랜은 페이지에 없다. — [Bito Pricing](https://bito.ai/pricing/) (조회 2026-11-24)
- [2차] Macroscope는 사용량 과금으로 리뷰당 약 $0.95(중앙값 $0.50), 시작 크레딧 $100, 오픈소스 무료라는 서술. 공식 가격 페이지 본문은 열지 못했다. — [dev.to 비교 글](https://dev.to/lewiska/best-ai-code-review-tools-april-2026-edition-4pp8) 등 검색 요약
- [2차] Cursor Bugbot은 2026년 6월에 PR 리뷰당 약 $1.00~$1.50의 사용량 과금으로 바뀌었다는 서술과 사용자당 월 $40라는 서술이 함께 있다. GitHub 전용. — [morphllm 비교](https://www.morphllm.com/comparisons/greptile-vs-cursor-review), [toolquestor](https://toolquestor.com/vs/greptile-vs-bugbot)
- [2차] Graphite는 Starter $20, Team $40(사용자당 월)이라는 서술. — [dev.to: Graphite](https://dev.to/heraldofsolace/stacking-up-graphite-in-the-world-of-code-review-tools-5fbn)

### Inferences
- 1인, 비공개 저장소 1개 기준 월 고정비(월간 결제)를 낮은 순으로 놓으면: Greptile Starter $0(Base 리뷰 약 50건분) → Kodus Community $0 + LLM 토큰 → PR-Agent $0 + LLM 토큰 → Copilot Pro $10 → Sourcery Pro $15 → Bito Team $12 또는 $15 → CodeRabbit Essentials $30 = Qodo Pro Team $30 → cubic Team $40.
- Copilot Pro의 1,500 credits는 $15어치다. 리뷰만 한다면 Balanced 평균($1.50) 기준 월 약 10건, Lite 평균($0.25) 기준 약 60건이다. 같은 한도를 채팅과 에이전트도 쓰므로 실제로는 더 적다. 비공개 저장소에서는 Actions 분도 따로 빠진다.
- Qodo Pro Team의 "~14PR reviews"는 리뷰 1건에 약 143 credits(약 $2.1)를 쓴다는 뜻이다. PR 수가 적은 1인 개발자에게는 건당 단가가 높은 편이다.
- CodeRabbit Free로도 비공개 저장소에서 CLI/IDE 리뷰는 시간당 3건씩 받을 수 있다. PR에 줄 단위 댓글이 붙는 리뷰는 Essentials부터다.
- CodeRabbit Essentials의 linked repositories 1개 제한은 저장소 하나짜리 모노레포에는 걸림돌이 되지 않을 것으로 보인다(추정. 이 항목이 리뷰 대상 저장소 수가 아니라 교차 참조 저장소 수를 뜻한다고 읽었다).

### Gaps
- Copilot 리뷰 1건이 쓰는 Actions 분의 전형적인 값은 공식 글에 없다. 개인 계정의 비공개 저장소 무료 Actions 분 수도 이번 조사에서 공식 페이지로 확인하지 않았다.
- Copilot Free의 AI Credits 한도 숫자, Business/Enterprise의 code review 포함 표기는 페이지가 길어 확인하지 못했다.
- Sourcery Pro의 숫자 리뷰 한도는 공개돼 있지 않다.
- Ellipsis의 무료 사용분, 체험, 지출 상한 조건은 가격 페이지 본문에서 확인하지 못했다(FAQ 답변이 추출되지 않음).
- Macroscope, Cursor Bugbot, Graphite의 현재 가격은 공식 페이지로 확인하지 못했다. cubic 무료 플랜 존재 여부는 공식 가격 페이지와 자사 블로그가 어긋난다.
- Korbit, Baz는 조사하지 못했다. 현재 유지 여부도 확인하지 못했다.
- CodeRabbit의 2026년 변경 이력은 가격 추적 사이트에만 근거한다. 공식 changelog로 날짜를 확인하지 못했다.

---

## 2. 2025~2026년에 나온 주요 기능과 변화

### Takeaway
큰 흐름은 세 가지다. 리뷰가 저장소 전체를 탐색하는 에이전트 방식이 됐고, 과금이 좌석제에서 사용량·크레딧으로 옮겨 갔으며, 봇들이 AGENTS.md와 CLAUDE.md 같은 코딩 에이전트 규칙 파일을 리뷰 기준으로 읽기 시작했다. PR-Agent는 Qodo의 손을 떠나 커뮤니티 프로젝트가 됐고, Ellipsis는 리뷰 봇에서 범용 에이전트 플랫폼 과금으로 바뀌었다.

### Cited Findings
- [공식] Copilot code review는 에이전트 방식이다. 저장소 전체를 분석하는 "full project context gathering", 관련 공개 저장소의 기본 브랜치를 찾는 cross-repository context(public preview), 제안을 Copilot cloud agent에 넘겨 수정 PR을 새로 만드는 기능(public preview)이 있다. Actions를 쓸 수 없거나 워크플로가 실패하면 리뷰는 나오지만 이 기능들은 빠진다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)
- [공식] Copilot code review에는 GitHub MCP server와 Playwright MCP server가 기본으로 켜져 있고, MCP로 이슈 트래커나 문서에서 맥락을 가져올 수 있다. 리뷰 강도는 Lite / Balanced / Max / Adaptive. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review), [GitHub Docs: Models and pricing](https://docs.github.com/en/copilot/reference/copilot-billing/models-and-pricing)
- [공식] Copilot 과금 변화: 2026-06-01부터 AI Credits + Actions 분. 2026-04-27 발표. — [GitHub Changelog 2026-04-27](https://github.blog/changelog/2026-04-27-github-copilot-code-review-will-start-consuming-github-actions-minutes-on-june-1-2026/), [GitHub Blog: usage-based billing](https://github.blog/news-insights/company-news/github-copilot-is-moving-to-usage-based-billing/)
- [공식] CodeRabbit은 PR 리뷰 외에 IDE(VS Code 확장) 리뷰와 CLI 리뷰를 플랜별 한도로 제공하고, CodeRabbit Agent(분당 과금), Deep Scan, Security Scan을 별도 과금 상품으로 둔다. — [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md), [CodeRabbit Pricing](https://www.coderabbit.ai/pricing)
- [공식] CodeRabbit 설정에는 V2와 V3가 있고 GitHub Cloud 저장소는 V3를 선택할 수 있다. 리뷰 프로필에 `quiet`이 있다(중요한 것만 줄 댓글, 나머지는 요약에 묶음). — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)
- [공식] PR-Agent 커뮤니티 이관(2026-04-23), Apache 2.0 복귀. — [Qodo Blog](https://www.qodo.ai/blog/qodo-is-handing-pr-agent-over-to-the-community/)
- [2차] PR-Agent는 이관 뒤에도 릴리스가 이어진다. 마켓플레이스 목록에 2026-07-26 v0.41.0과 v0.42.0이 보인다(목록 사이에 최신 버전 표기가 어긋남). — [GitHub Marketplace: The PR Agent](https://github.com/marketplace/actions/the-pr-agent)
- [공식·검색 요약] Qodo는 호스팅 제품을 "Qodo 3.0"으로 발표했고 cross-repo review, mined rules, skill governance, Rules 탭(Beta)을 내놓았다. — [Qodo: Qodo 3.0](https://www.qodo.ai/?p=22542), [Qodo: Cross-repo review, mined rules](https://www.qodo.ai/?p=19431)
- [2차] Qodo Merge(Qodo 1.0)는 Qodo(2.0)라는 리뷰 플랫폼으로 이름과 구성이 바뀌었다는 서술. — [Real Python: Qodo AI](https://realpython.com/ref/ai-coding-tools/qodo-ai/)
- [공식] Sourcery는 리뷰 외에 야간 저장소 보안 스캔(Team, 50개 저장소), 저위험 PR 자동 승인, Jira 연동을 판다. — [Sourcery Pricing](https://www.sourcery.ai/pricing)
- [공식] Greptile은 리뷰를 Base / Plus / Apex 세 단계와 TREX run으로 나눠 크레딧을 다르게 받는다. — [Greptile Pricing](https://www.greptile.com/pricing)
- [공식] Macroscope는 Code Review 외에 Murmur(beta, 클라우드 에이전트 오케스트레이션)와 Status를 내놓았다. — [Macroscope](https://macroscope.com/pricing)

### Inferences
- Copilot code review가 Actions 러너 위에서 돌게 되면서, 리뷰 품질 기능(전체 저장소 탐색)이 Actions 사용 가능 여부에 묶였다. Actions 분이 바닥나면 리뷰가 얕아진다.
- Ellipsis의 가격 페이지는 "에이전트"와 컴퓨트 단가만 말한다. 2024~2025년의 좌석제 PR 리뷰 봇과는 다른 상품으로 보인다(추정. PR 리뷰 기능의 현재 상태는 문서로 확인하지 못함).

### Gaps
- CodeRabbit CLI와 IDE 리뷰의 정확한 출시일, CodeRabbit Agent의 기능 범위는 공식 changelog로 확인하지 못했다.
- Copilot code review가 에이전트 방식으로 정식 전환된 날짜는 이번 조사에서 확인하지 못했다.
- Futurum의 PR-Agent 이관 기사 날짜(2026-10-06)와 Qodo 블로그 날짜(2026-04-23)가 다르다. Qodo 블로그가 1차 출처다 — [Futurum](https://futurumgroup.com/insights/qodo-hands-pr-agent-to-the-community-will-open-governance-accelerate-ai-code-review/).
- Sourcery, Bito, Kodus의 2026년 기능 변경 기록은 조사하지 못했다.

---

## 3. 저장소 규칙을 읽는 방법 (설정 파일, CLAUDE.md / AGENTS.md)

### Takeaway
CodeRabbit은 `CLAUDE.md`, `.claude/rules/`, `AGENTS.md`, Cursor 규칙을 기본값으로 자동으로 읽고, 하위 폴더의 파일은 그 폴더 아래에만 적용한다. Qodo도 `CLAUDE.md`와 `AGENTS.md`를 규칙 원본으로 읽는다. Copilot code review는 `.github/copilot-instructions.md`, 경로별 `*.instructions.md`, 루트 `AGENTS.md`를 읽지만 code review 문서에 `CLAUDE.md`는 나오지 않는다.

### Cited Findings

**CodeRabbit**
- [공식] code guidelines 기본 패턴(자동, `enabled` 기본값 true): `**/AGENTS.md`, `**/.cursorrules`, `.github/copilot-instructions.md`, `.github/instructions/*.instructions.md`, `**/CLAUDE.md`, `**/.claude/rules/**/*.md`, `**/GEMINI.md`, `**/.cursor/rules/*`, `**/.windsurfrules`, `**/.clinerules/*`, `**/.rules/*`, `**/AGENT.md`, `.agents/skills/<name>/SKILL.md`(같은 경로의 `.claude/`, `.codex/`, `.cursor/`, `.gemini/`, `.github/` 포함). — [CodeRabbit Docs: Code guidelines](https://docs.coderabbit.ai/knowledge-base/code-guidelines) (조회 2026-11-24)
- [공식] 파일 이름은 대소문자를 구분한다(`claude.md`는 안 맞음). 가이드라인 파일은 자기 디렉터리와 하위에만 적용된다. 예: `src/frontend/CLAUDE.md`는 `src/frontend/` 아래에만. 중첩된 `.claude/rules/`는 `.claude/`가 있는 디렉터리 기준으로 해석한다. Agent Skills는 저장소 루트의 것만 읽는다. — [CodeRabbit Docs: Code guidelines](https://docs.coderabbit.ai/knowledge-base/code-guidelines)
- [공식] `.coderabbit.yaml`은 저장소 루트에 둔다. 주요 키: `language`, `tone_instructions`(250자 이하), `reviews.profile`(`quiet` / `chill` / `assertive`, 기본 `chill`), `reviews.path_filters`(glob, `!`로 제외), `reviews.path_instructions`(`path` glob + `instructions` 20,000자 이하), `knowledge_base.code_guidelines.filePatterns`(기본 패턴에 추가. `{files, applyTo}` 형태와 다른 저장소 `repo:path` 참조 가능), `knowledge_base.learnings.scope`(기본 `auto`), `inheritance`(기본 false). — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration) (조회 2026-11-24)
- [공식] learnings(PR 댓글로 가르친 내용의 기억)는 비공개 저장소에서 기본으로 조직 단위로 쓰인다. `approval_delay`로 관리자 승인 대기 일수(0~30)를 둘 수 있다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)

**GitHub Copilot code review**
- [공식] 읽는 파일: `.github/copilot-instructions.md`(저장소 전체), `.github/instructions/` 아래의 `NAME.instructions.md`(하위 폴더 포함, frontmatter의 `applyTo` glob), 저장소 루트의 `AGENTS.md`, agent skills(`.github/skills/...`). — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)
- [공식] frontmatter의 `excludeAgent`에 `"code-review"` 또는 `"cloud-agent"`를 적어 한쪽에서만 빼도록 할 수 있다. "path-specific custom instructions are only supported for Copilot cloud agent and Copilot code review." — [GitHub Docs: Add repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions) (조회 2026-11-24)
- [공식] 지시문과 skills는 base가 아니라 head 브랜치에서 읽는다. — [GitHub Docs: Add repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions)
- [공식] code review 개념 문서에는 `CLAUDE.md`가 언급되지 않는다. 지시문 문서는 `AGENTS.md`, `CLAUDE.md`, `GEMINI.md`를 "agent instructions"로 설명하지만 code review의 입력으로 명시하지는 않는다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review), [GitHub Docs: Add repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions)

**Qodo / PR-Agent**
- [공식] Qodo가 규칙 원본으로 지원하는 파일 이름: `AGENTS.md`, `CLAUDE.md`, `GEMINI.md`, `copilot-instructions.md`, `RULE.md`, `.cursorrules`, `best_practices.md`, `pr_compliance_checklist.yaml`. "Supported file names include:"라고 적혀 있어 전부가 아닐 수 있다. — [Qodo Docs: without rule system](https://docs.qodo.ai/governance/rule-enforcement/without-rule-system.md) (조회 2026-11-24)
- [공식·검색 요약] 루트의 `best_practices.md`를 어기면 "Organization best practice" 꼬리표가 붙은 제안이 나온다. 조직 공용 파일(중앙 설정 저장소)과 저장소 파일을 함께 쓸 수 있다. — [Qodo Docs: best practices](https://docs.qodo.ai/governance/rule-enforcement/without-rule-system/best-practices)
- [벤더 주장·검색 요약] 하위 폴더의 규칙 파일은 그 폴더 아래에만 적용되고, `AGENTS.md`와 `CLAUDE.md`의 내용을 Rules 탭(Beta)으로 가져온다. — [Qodo Blog: static AI rule files](https://www.qodo.ai/blog/why-static-ai-rule-files-like-agents-md-are-failing-and-what-actually-works/)
- [공식] 오픈소스 PR-Agent는 GitHub Action(`the-pr-agent/pr-agent@main`), CLI(`pip install "pr-agent[github]"`), Docker, webhook으로 돌린다. 명령은 PR 댓글의 `/review`, `/describe`, `/ask`, `/similar_issue`. 동작은 `pr_agent/settings/configuration.toml`을 기준으로 바꾼다. — [The-PR-Agent/pr-agent README](https://raw.githubusercontent.com/The-PR-Agent/pr-agent/main/README.md)

**Sourcery**
- [공식·검색 요약] 리뷰 규칙은 웹 대시보드의 Review Settings → Review rules 탭에서 자연어로 쓰고 규칙마다 경로 패턴을 건다. 모든 플랜에서 쓸 수 있다. `.sourcery.yaml`의 `rules:`(pattern / replacement)는 예전 리팩터링 규칙으로 리뷰 규칙과 별개다. — [Sourcery Docs: Write review rules](https://docs.sourcery.ai/reviews/review-rules/)

**Kodus**
- [공식] 규칙은 Kody Rules로 관리하고 Community 플랜은 10개까지다. — [Kodus Pricing](https://kodus.io/en/pricing/)

### Inferences
- `CLAUDE.md`와 폴더별 `.claude/rules/`를 이미 쓰는 저장소는 CodeRabbit에서 추가 설정 없이 규칙이 적용될 가능성이 가장 높다. 문서가 중첩 `CLAUDE.md`의 폴더 범위 적용을 명시한 곳은 CodeRabbit뿐이다.
- Copilot code review에 같은 규칙을 먹이려면 `.github/copilot-instructions.md`나 `.github/instructions/*.instructions.md`로 옮기거나 루트 `AGENTS.md`를 둬야 한다. 규칙 원본이 두 벌이 되는 부담이 생긴다.
- Sourcery는 규칙이 저장소 파일이 아니라 대시보드에 있으므로, 규칙 변경이 PR 이력에 남지 않는다.

### Gaps
- Copilot code review가 실제로 `CLAUDE.md`를 읽는지는 공식 문서로 확정하지 못했다. 지시문 지원 표(별도 reference 페이지)를 열지 못했다.
- Copilot 지시문의 글자 수 제한(과거 4,000자로 알려짐)은 현재 문서에서 확인되지 않았다.
- PR-Agent의 `.pr_agent.toml`, `extra_instructions`, 응답 언어 설정은 README에 없어서 이번 조사에서 확인하지 못했다. 이 항목들은 2025년 이전 지식으로만 알고 있는 내용이라 적지 않았다.
- Qodo의 규칙 파일 위치 요건과 `.pr_agent.toml` 사용 여부는 연 페이지에 없었다.
- CodeRabbit code guidelines가 Free와 Essentials 플랜에서도 켜지는지는 문서에 플랜 조건이 없어 확정하지 못했다.
- Greptile, cubic, Bito, Macroscope, Ellipsis의 규칙 파일 처리는 조사하지 못했다.

---

## 4. 모노레포, 언어 지원, 내장 린터 (Java/Spring/MyBatis, Oracle SQL/Flyway, Python, React/TypeScript, Terraform)

### Takeaway
문서로 확인되는 내장 정적 분석 묶음은 CodeRabbit이 가장 넓다(Java는 PMD와 Infer, SQL은 SQLFluff와 Squawk, Python은 Ruff 등, TypeScript/React는 ESLint 등, Terraform은 TFLint 등). 모노레포는 CodeRabbit(`path_filters`, `path_instructions`, 폴더별 가이드라인 파일)과 Copilot(`applyTo` glob)이 경로 단위 규칙을 공식 지원한다. MyBatis XML 매퍼와 Oracle 방언을 명시적으로 다루는 도구는 찾지 못했다.

### Cited Findings
- [공식] CodeRabbit 통합 도구: Java → Infer, PMD. SQL → SQLFluff, Squawk. Python → Ruff, Pylint, Flake8. JavaScript/TypeScript/React → ESLint, Biome, oxlint, React Doctor. Terraform → TFLint, Checkov, Trivy. Docker → Hadolint, Checkov, Trivy. YAML → YAMLlint, Checkov. Markdown → markdownlint, LanguageTool, Vale. 비밀값 → Betterleaks, TruffleHog. 범용 → Semgrep, ast-grep, OpenGrep. Shell → ShellCheck. Kotlin → detekt. 도구는 저장소의 언어와 파일을 보고 자동으로 고른다. 목록에 Checkstyle과 Gitleaks는 없다. — [CodeRabbit Docs: Tools list](https://docs.coderabbit.ai/tools/list) (조회 2026-11-24)
- [공식] CodeRabbit의 경로 단위 제어: `reviews.path_filters`(리뷰 대상 포함·제외, sparse-checkout에도 적용), `reviews.path_instructions`(경로 glob별 지시문), 폴더별 `CLAUDE.md` / `AGENTS.md`의 범위 적용. 리뷰당 파일 상한은 path filter로 제외한 뒤에 센다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration), [CodeRabbit Docs: Code guidelines](https://docs.coderabbit.ai/knowledge-base/code-guidelines), [CodeRabbit Docs: Plans](https://docs.coderabbit.ai/management/plans.md)
- [공식] CodeRabbit 문서는 디렉터리별 `.coderabbit.yaml`(모노레포용 중첩 설정)을 설명하지 않는다. 설정 파일은 루트 하나다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)
- [공식] Copilot code review는 "reviews code written in any language". 리뷰에서 빠지는 파일: 의존성 관리 파일(`package.json`, `Gemfile.lock` 등), 로그 파일, SVG. 경로별 지시문은 `applyTo` glob으로 건다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review), [GitHub Docs: Add repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions)
- [공식] Copilot code review 문서는 리뷰가 돌리는 도구로 CodeQL이나 ESLint를 이름으로 들지 않는다. CodeQL은 별도 기능인 GitHub Code Quality에서만 나온다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)
- [공식·검색 요약] Sourcery 리뷰 규칙은 규칙마다 경로 패턴으로 범위를 정한다. — [Sourcery Docs: Write review rules](https://docs.sourcery.ai/reviews/review-rules/)
- [공식] PR-Agent는 모델을 직접 고르는 구조라 언어 제한을 README에 두지 않는다(LLM 의존). — [The-PR-Agent/pr-agent README](https://raw.githubusercontent.com/The-PR-Agent/pr-agent/main/README.md)

### Inferences
- SQLFluff에는 Oracle 방언이 있지만 CodeRabbit이 방언을 자동 감지하는지, Flyway의 `V__*.sql` 파일을 어떻게 다루는지는 문서에 없다. Squawk는 PostgreSQL 마이그레이션 린터라 Oracle DDL에는 맞지 않을 가능성이 높다(일반 지식에 근거한 추정. 이번 조사에서 확인한 출처 없음).
- MyBatis XML 매퍼(`<select>` 안의 Oracle SQL)는 어느 도구 목록에도 전용 분석기가 없다. LLM이 XML 안의 SQL을 읽고 판단하는 수준일 것이다(추정).
- 계층 사이 계약(예: 스키마 변경과 매퍼를 같은 PR에서 고쳤는지)처럼 여러 폴더에 걸친 규칙은 린터가 아니라 가이드라인 파일과 `path_instructions`로 전달해야 하고, 지켜지는 정도는 모델 판단에 달려 있다(추정).

### Gaps
- 각 봇이 MyBatis XML, Oracle 전용 문법(인터벌 파티션, `VARCHAR2(n CHAR)`, VECTOR 타입), Flyway 규칙을 얼마나 정확히 리뷰하는지 다룬 독립 평가는 찾지 못했다.
- CodeRabbit의 도구가 어느 플랜부터 돌아가는지는 도구 목록 페이지에 없다.
- Qodo, Sourcery, Greptile, cubic, Bito, Kodus의 언어별 지원 표와 내장 분석기는 조사하지 못했다. Sourcery가 과거 Python 중심이었다는 점은 2025년 이전 지식이라 현재 상태를 확인하지 못했다.

---

## 5. 리뷰 댓글 언어 (한국어)

### Takeaway
CodeRabbit과 Sourcery는 리뷰 언어를 설정으로 바꿀 수 있다고 문서에 나온다. CodeRabbit은 `language: ko-KR`을 지원한다. Copilot code review는 공식 문서에 댓글 언어 설정이 없다.

### Cited Findings
- [공식] CodeRabbit `language` 기본값은 `en-US`이고 `ko-KR`과 `ko`를 지원한다. `tone_instructions`(250자 이하)로 말투를 따로 정할 수 있다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)
- [공식·검색 요약] Sourcery는 기본이 영어이고 설정의 General 탭 드롭다운에서 다른 언어를 고를 수 있다. 요약, reviewer's guide, 줄 댓글에 모두 적용되고 바꾼 뒤의 리뷰부터 반영된다. `.sourcery.yaml` 키는 확인되지 않았다. — [Sourcery Docs: Code reviews](https://docs.sourcery.ai/reviews/)
- [공식] Copilot code review 개념 문서는 댓글 언어를 다루지 않는다. "reviews code written in any language"는 프로그래밍 언어 이야기다. — [GitHub Docs: About Copilot code review](https://docs.github.com/en/copilot/concepts/agents/code-review)

### Inferences
- Copilot code review는 `.github/copilot-instructions.md`에 "한국어로 리뷰하라"고 적는 방법이 유일한 통로로 보이지만, 지켜진다는 공식 보장은 찾지 못했다(추정).
- PR-Agent와 Kodus는 자기 모델과 프롬프트를 쓰는 구조라 한국어 출력이 가능할 것으로 보이나, 설정 키 이름은 이번에 확인하지 못했다(추정).

### Gaps
- Sourcery 드롭다운에 한국어가 들어 있는지 목록을 직접 확인하지 못했다.
- Qodo, Greptile, cubic, Bito, Kodus, Macroscope, Ellipsis의 댓글 언어 설정은 조사하지 못했다.
- 한국어 리뷰의 품질(용어, 어색함)을 다룬 2026년 독립 평가는 찾지 못했다.

---

## 6. 알려진 불만: 소음과 오탐, 장황함, 속도, 장애, 개인정보·데이터 보존

### Takeaway
가장 믿을 만한 근거는 2026년 7월 arXiv 논문이다. 개발자가 답글을 단 CodeRabbit 댓글 31,073개 중 56.3%가 거절됐고, 거절의 43.3%가 오탐이었다. 장애 추적 사이트는 2026년 CodeRabbit 장애를 76건으로 집계한다. Reddit과 Hacker News의 2026년 원문 글타래는 이번 조사에서 찾지 못했다.

### Cited Findings
- [학술, 2026-07-23] "Is Agentic Code Review Helpful? Mining Developers' Feedback to CodeRabbit Reviews in the Wild" (Lin, Liang, Tantithamthavorn, Thongtanunam). 데이터: 239개 GitHub 저장소, PR 10,191개, 개발자 답글이 달린 CodeRabbit 댓글 31,073개, 기간 2023년 9월~2025년 9월. 수용 36.4%, 토론 유발 7.3%, 거절 56.3%. 수용률은 월 약 0.5%씩 올랐다(통계적으로 유의). — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)
- [학술] 같은 논문: 거절 사유의 58.0%는 무효 제안(오탐 43.3%, 범위 밖 10.0%, 중복 4.7%), 42.0%는 프로젝트 관행과의 불일치(의도한 설계 절충 23.7%, 개발자 선호 18.3%). 댓글의 75.9%가 기능 관련이었고 기능 관련 댓글이 무효로 거절되는 경우가 더 많았다. — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)
- [2차] IsDown은 2026년 1월 이후 CodeRabbit 장애를 76건으로 집계한다. 대부분은 Reviews 구성 요소의 몇 분짜리 장애이고, 2026-03-08과 2026-04-23에는 App과 Reviews가 모두 접근 불가였던 큰 장애가 기록돼 있다. 자동 생성 항목이라 건수는 대략값이다. — [IsDown: CodeRabbit outage history](https://isdown.app/status/coderabbit/outage-history)
- [2차, 의견 글] CodeRabbit은 평균 리뷰 시간 206초, 테스트에서 오탐 2건으로 소음은 적지만 잡아야 할 문제의 다수를 놓친다(탐지율 44%)는 주장. 한 필자의 글이고 인용한 논쟁의 원문 링크가 없다. — [Byteiota](https://byteiota.com/?p=8572)
- [공식] CodeRabbit `reviews.profile: assertive`는 문서 스스로 "more feedback, which may feel nitpicky"라고 적는다. 소음을 줄이는 쪽은 `quiet`이다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)
- [공식] CodeRabbit 데이터 보존: `knowledge_base.opt_out`(기본 false)을 켜면 데이터 보존이 필요한 knowledge base 기능이 꺼지고 learnings가 새로 쌓이지 않는다. 저장소나 중앙 YAML에서 켜면 다음 기본 브랜치 머지 뒤 저장된 learnings가 영구 삭제된다. UI에서만 바꾼 경우에는 삭제되지 않는다. — [CodeRabbit Docs: Configuration reference](https://docs.coderabbit.ai/reference/configuration)
- [공식] Copilot code review는 PR 크기와 커스텀 지시문 분량에 따라 건당 비용이 달라져 예측하기 어렵다(Balanced $0.25~$5, Max $1.50~$25). — [GitHub Docs: Models and pricing](https://docs.github.com/en/copilot/reference/copilot-billing/models-and-pricing)
- [2차] Copilot의 사용량 과금 전환과 개인 플랜 변경에 대한 커뮤니티 논의가 GitHub Community에 있다(본문은 열지 않음). — [GitHub Community Discussion #192963](https://github.com/orgs/community/discussions/192963), [The New Stack](https://thenewstack.io/github-copilot-usage-billing/)
- [2차] Cursor Bugbot은 사용량 과금에서 5,000줄 PR 한 건이 $4를 넘을 수 있다는 지적. — [morphllm 비교](https://www.morphllm.com/comparisons/greptile-vs-cursor-review)
- [공식] 자기 인프라에서 돌려 코드가 밖으로 나가지 않게 하는 선택지: Ellipsis의 AWS VPC 배포("No credentials, code, or LLM calls leave it"), Sourcery Enterprise의 self-hosted, Kodus Community의 self-hosted, PR-Agent의 자체 실행, Bito Professional의 self-hosted 추가 상품($5/seat/month). — [Ellipsis Pricing](https://www.ellipsis.dev/pricing), [Sourcery Pricing](https://www.sourcery.ai/pricing), [Kodus Pricing](https://kodus.io/en/pricing/), [The-PR-Agent/pr-agent README](https://raw.githubusercontent.com/The-PR-Agent/pr-agent/main/README.md), [Bito Pricing](https://bito.ai/pricing/)

### Inferences
- 논문의 데이터는 2025년 9월까지라 2026년의 CodeRabbit 품질을 그대로 말해 주지는 않는다. 다만 "거절의 42%가 프로젝트 관행 불일치"라는 결과는 저장소 규칙 파일을 잘 먹이는 것이 소음을 줄이는 주된 수단임을 시사한다.
- 논문은 개발자가 명시적으로 답글을 단 댓글만 표본으로 삼았다. 답글 없이 조용히 반영하거나 무시한 댓글은 빠져 있어 실제 수용률은 이 수치와 다를 수 있다.
- CodeRabbit learnings가 비공개 저장소에서 기본으로 조직 단위로 저장된다는 점은 데이터 보존에 민감한 사용자가 확인해야 할 기본값이다.

### Gaps
- Reddit과 Hacker News의 2026년 글타래를 직접 확인하지 못했다. 커뮤니티 정서(장황함, 느린 리뷰)에 대한 1차 인용이 없다.
- 각 벤더의 개인정보 처리 방침(코드 보존 기간, 모델 학습 사용 여부, SOC 2)은 정책 페이지를 열지 못했다. CodeRabbit의 "코드를 학습에 쓰지 않는다"류의 문구도 이번에 확인하지 않았다.
- Copilot code review, Qodo, Sourcery, Greptile의 오탐률이나 수용률을 다룬 독립 연구는 찾지 못했다. 벤더 간 벤치마크 수치(예: Greptile precision 66.2%)는 출처가 비교 블로그라 신뢰도가 낮다 — [morphllm 비교](https://www.morphllm.com/comparisons/greptile-vs-cursor-review).
- CodeRabbit 공식 상태 페이지로 장애 건수를 교차 확인하지 못했다.
- 리뷰 소요 시간에 대한 벤더별 실측 자료는 Byteiota의 206초 한 건뿐이다.
