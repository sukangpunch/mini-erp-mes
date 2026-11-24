# 같은 모델이 쓰고 검토할 때의 한계, 그리고 Claude Code로 혼자 개발하는 사람의 PR 리뷰 구성 (2026년 11월 기준)

조사일: 2026-11-24. 출처 표기 규칙: **[연구]** = 학회 논문·프리프린트, **[공식]** = 벤더 공식 문서, **[벤더 자료]** = 리뷰 도구를 파는 회사의 블로그·자체 실험(이해 상충 있음), **[실무자]** = 개인 블로그·HN 댓글 등 일화. 검색 요약으로만 확인하고 본문을 직접 읽지 못한 항목은 "(검색 요약만 확인)"이라고 적었다.

## (A-1) 자기 검토의 한계와 교차 모델 검토에 관한 연구: 무엇이 측정되었나

### Takeaway
"다른 벤더 모델을 두 번째 검토자로 붙이면 잡는 결함의 종류가 달라져 합산 검출률이 올라간다"는 근거는 여러 개 있지만 대부분 소규모 프리프린트·단일 조직 사례·벤더 실험이다. 가장 통제된 실험(arXiv 2610.01471)은 "최상위 타사 모델 1회 검토"가 "같은 모델의 새 세션 검토"보다 F1에서 유의하게 낫지 않았다고 보고하며, 이득은 **서로 다른 검토자 두 개를 합칠 때**(56.7% 대 42.7%) 나타났다. 즉 근거는 "교체"가 아니라 "추가"를 지지한다.

### Cited Findings

**[연구] 자기 선호 편향 (LLM-as-a-judge)**
- Wataoka, Takahashi, Ri, "Self-Preference Bias in LLM-as-a-Judge" (arXiv:2410.21819, 2024-10, NeurIPS 2024 Safe Generative AI Workshop): 자기 선호를 정량화하는 지표를 제안했고 GPT-4가 뚜렷한 자기 선호를 보였다. 원인으로 perplexity를 지목한다. 심사 모델은 자기가 썼는지와 무관하게 perplexity가 낮은(자기에게 익숙한) 글에 사람보다 높은 점수를 준다. (검색 요약만 확인) — [arXiv 2410.21819](https://arxiv.org/abs/2410.21819v1)
- Chen et al., "Beyond the Surface: Measuring Self-Preference in LLM Judgments" (arXiv:2506.02592, 2025-06): 기존 측정이 편향과 실제 응답 품질을 섞는다고 지적하고, gold judgment를 기준으로 한 DBG 점수를 제안했다. (검색 요약만 확인) — [arXiv 2506.02592](https://arxiv.org/abs/2506.02592v1)
- arXiv:2601.22548 (2026-01): 자기 선호 측정치가 교란 요인으로 부풀려진다고 주장한다. 심사 모델이 스스로 틀린 문제에서 평가받기 때문에 편향처럼 보이는 부분이 있다는 것이다. (검색 요약만 확인) — [arXiv 2601.22548](https://arxiv.org/pdf/2601.22548)
- Yang et al., "Quantifying and Mitigating Self-Preference Bias of LLM Judges" (arXiv:2604.22891, 2026-04): 품질을 알아보면서도 자기 출력을 편드는 모델을 "Machiavellian Judges"라 부르고, 평가를 여러 차원으로 쪼개는 방법으로 편향을 평균 31.5% 줄였다고 보고한다. (검색 요약만 확인) — [arXiv 2604.22891](https://arxiv.org/abs/2604.22891)
- arXiv:2604.06996 (2026-04): 객관적 루브릭을 줘도 심사 모델이 자기 출력이나 **같은 모델 계열**의 출력을 편든다고 보고한다. (검색 요약만 확인) — [arXiv 2604.06996](https://arxiv.org/pdf/2604.06996.pdf)

**[연구] 같은 회사 모델 사이의 상관된 오류**
- Kim, Garg, Peng, Garg, "Correlated Errors in Large Language Models" (arXiv:2506.07962, ICML 2025): 350개 이상의 모델을 세 데이터셋에서 평가했다. 한 리더보드에서 두 모델이 둘 다 틀렸을 때 **같은 오답을 고른 비율이 60%**였다. 같은 제공사, 같은 아키텍처, 비슷한 크기의 모델 쌍일수록 오류 상관이 높았고, 이를 통제해도 개별 정확도가 높은 모델끼리 오류 상관이 더 높았다. LLM-as-judge에서는 심사 모델이 자기보다 덜 정확한 모델의 정확도를 부풀리고 특히 같은 제공사·아키텍처 모델이 득을 본다. — [arXiv 2506.07962](https://arxiv.org/abs/2506.07962v1), [PMLR v267](https://proceedings.mlr.press/v267/kim25e.html)

**[연구] 코드 판정자로서의 LLM**
- Crupi et al., "On the Effectiveness of LLM-as-a-judge for Code Generation and Summarization" (arXiv:2507.16587, 2025-07, IEEE TSE 게재 승인): 8개 LLM이 Java 메서드 1,405개와 Python 함수 1,281개의 정확성을 판정했다. 가장 좋았던 GPT-4-turbo도 코드 정확성을 "자주 잘못 판정"했고, 수백억 파라미터급 작은 모델은 과제를 감당하지 못했다. — [arXiv 2507.16587](https://arxiv.org/abs/2507.16587)
- arXiv:2508.12358 (2025-08): 코드가 명세를 지키는지 검증시키는 과제에서, 프롬프트를 자세하게 쓸수록 과도한 결함 지적 쪽으로 편향이 생길 수 있다고 보고한다. (검색 요약만 확인) — [arXiv 2508.12358](https://arxiv.org/html/2508.12358v1)

**[연구] 교차 모델 검토를 직접 다룬 실험**
- Tae-Eun Song, "When Does a Second Model Help? Cross-Model Review in LLM Verification" (arXiv:2610.01471, 2026-10-01 제출, 10-06 개정, 단독 저자 프리프린트): 산출물 30개, 심어 둔 오류 150개, 검토 조건 10개, 검토 세션 900회, 개발사 2곳의 검토 모델 3개로 통제 실험을 했다. — [arXiv 2610.01471](https://arxiv.org/abs/2610.01471)
  - 최상위 타사 모델 검토는 "같은 모델의 새 세션 검토(CCR)"와 F1에서 유의한 차이가 없었다. 저자는 이것이 "동등함을 입증하지는 않는다"고 적었다.
  - 두 검토자가 찾은 오류는 일부만 겹쳤다(Jaccard 41.2%).
  - 검토 호출 2회 예산에서, CCR 1회 + 타사 모델 1회는 심은 오류의 **56.7%**를 찾았고 CCR 2회는 **42.7%**였다(Holm 보정 p=.006). 다만 최상위 타사 모델 2회보다 유의하게 낫지는 않아서 "모델이 달라서"와 "검토자가 더 유능해서"가 분리되지 않았다.
  - **가벼운(하위 등급) 타사 모델**은 같은 모델 검토보다 점수가 높지 않았다.
  - 선행 연구 인용: 외부 피드백 없는 같은 맥락 안의 자기 교정은 정확도를 떨어뜨린다. (검색 요약만 확인) — [arXiv 2610.01471 PDF](https://arxiv.org/pdf/2610.01471)
- Tony Stone, "A Single LLM Is an Incomplete Code Reviewer" (Zenodo, 2026-06-03, 독립 연구자 프리프린트): 한 팀의 코드·혼합 산출물 18개, 확정 이슈 154개, 5개 제공사의 모델 버전 8개. 단일 모델의 코드 재현율은 최대 약 64%였고 보통은 절반 정도였다. 확정 결함의 **56.5%(154개 중 87개)는 정확히 한 모델만** 찾았다. 계열 간 겹침은 낮았고(Jaccard 중앙값 약 0.37), 가장 큰 증가는 다른 제공사 모델을 두 번째로 추가할 때(커버리지 33.6% → 57.1%)였으며 그 뒤로는 체감했다. 저자 스스로 "단일 조직 사례 연구이며 방향성일 뿐 보편 벤치마크가 아니다"라고 한정한다. 같은 제공사 모델을 추가했을 때의 증가폭은 보고하지 않았다. — [Zenodo 20519585](https://zenodo.org/records/20519585)

**[벤더 자료] Greptile "Model Inversion" (2026-07-21)**
- Claude Code가 쓴 PR 500개와 Codex가 쓴 PR 500개에서 각 도구의 `/review`를 PR당 3회 돌려 P0/P1 버그 재현율을 비교했다. Claude 작성 PR: Opus 4.7(같은 모델) 약 53.7% 대 GPT 5.5(교차) 약 62.0%. Codex 작성 PR: GPT 5.5(같은 모델) 약 50.5% 대 Opus 4.7(교차) 약 60.0%. 한계: 작성자 판별과 정답 버그가 휴리스틱과 LLM 판정에 의존하고, 분산·유의성 검정이 없으며, Greptile은 이 결과를 근거로 자사 기능을 판다. 수치와 막대의 대응은 본문 서술에서 추론한 것이다. — [Greptile blog](https://greptile.com/blog/model-inversion)

### Inferences
- 세 갈래의 근거(같은 제공사 모델의 오류 상관, 계열 편향, 교차 검토 실험)가 같은 방향을 가리킨다. 같은 계열 검토자를 여러 번 돌리는 것보다 계열이 다른 검토자를 하나 섞는 편이 "서로 다른 결함"을 더 찾는다.
- 그러나 효과 크기는 과장하기 어렵다. 통제 실험에서 1회 검토끼리 비교하면 타사 모델이 같은 모델의 새 세션보다 낫다는 증거가 없고, 약한 타사 모델은 도움이 되지 않았다. "다른 벤더"라는 이름보다 **검토자의 능력과 독립성**이 중요하다는 해석이 자료와 맞는다.
- 자기 선호 편향 문헌은 주로 글·답안 채점을 다루며 코드 리뷰의 결함 검출로 그대로 옮겨진다는 보장은 없다. 또 2025~2026년 논문들은 측정된 편향의 일부가 교란(품질, 정답 여부)이라고 반박한다.

### Gaps
- 동료 심사를 거친 대규모 연구 중 "같은 모델 새 세션 대 다른 벤더 모델"을 실제 PR의 실제 결함으로 비교한 것은 찾지 못했다. 직접 근거는 단독 저자 프리프린트 2편과 벤더 실험 1건이다.
- arXiv 2507.16587 본문에 있다는 "자기가 생성한 코드에 대한 판정 편향" 분석 결과는 초록에 없어 수치를 확인하지 못했다.
- CodeRabbit, Copilot, Bugbot 같은 제품이 내부적으로 어떤 모델을 쓰는지에 따라 "다른 벤더"의 의미가 달라지는데(제품이 Claude 계열을 쓰면 독립성이 줄어든다), 제품별 사용 모델은 이 조사에서 확인하지 않았다.

## (A-2) 같은 모델이라도 새 컨텍스트면 나아지는가, 벤더는 무엇을 권하는가

### Takeaway
Anthropic 공식 문서는 "작성 과정을 보지 않은 검토자"를 명시적으로 권하고 `/code-review`가 바로 그 방식(대화를 보지 못한 새 서브에이전트)이라고 설명한다. 동시에 "같은 모델이라 더 똑똑한 답이 나오는 것은 아니다"라고 한계도 적는다. 다른 벤더 모델을 쓰라는 공식 권고는 Anthropic·OpenAI 어느 쪽 문서에서도 찾지 못했다.

### Cited Findings

**[공식] Anthropic, Claude Code "Best practices" (2026-11 열람)**
- "By someone who didn't write the code: in the terminal, `/code-review` reviews the diff in a fresh subagent that never saw your conversation. It isn't swayed by the reasoning that produced the code." — [Best practices](https://code.claude.com/docs/en/best-practices)
- 서브에이전트의 한계: "And by default it's the same model (or a smaller one) on the same task. You get parallelism or a fresh pair of eyes out of it, but not a smarter answer." 그리고 표에서 "A fresh reviewer does help, because it hasn't seen your reasoning, which is a different thing from delegating." — [Best practices](https://code.claude.com/docs/en/best-practices)
- 두 번째 세션도 독립 검토자로 쓸 수 있다: "A second session is also the easiest independent reviewer you can get." 한 세션이 쓰고 다른 세션이 작성 과정을 보지 않은 채 검토한 뒤 결과를 첫 세션에 붙여 넣는다. — [Best practices](https://code.claude.com/docs/en/best-practices)
- 과잉 설계 경고: 스펙 대비 검토 프롬프트에서 `skip style`을 빼지 말라고 하며 "A reviewer that's asked to find problems will always find *something*. If you fix every finding, you end up with extra abstraction layers and tests for cases that can't happen." — [Best practices](https://code.claude.com/docs/en/best-practices)
- 읽기 전용 검토자: `.claude/agents/reviewer.md`에 `tools: Read, Grep, Glob`만 주면 수정할 수 없는 검토자가 되고 이 제한은 프롬프트가 아니라 Claude Code가 강제한다. — [Best practices](https://code.claude.com/docs/en/best-practices)
- `gh`가 설치되어 로그인되어 있으면 Claude가 별도 설명 없이 PR을 열고 리뷰 댓글을 읽는다. — [Best practices](https://code.claude.com/docs/en/best-practices)

**[공식] Anthropic, `/code-review`와 관리형 Code Review**
- `/code-review`는 터미널 세션에서 자체 컨텍스트 창을 가진 백그라운드 서브에이전트로 돈다. 모든 플랜에서 쓸 수 있고 세션 사용량으로 계산된다. `CLAUDE.md`는 따르고 `REVIEW.md`는 읽지 않는다. `--fix`는 발견 사항을 작업 트리에 적용하고 `--comment`는 GitHub PR에 인라인 댓글로 올린다. `low` 노력 수준은 확신이 높은 것만 보고해 오탐이 줄고 `medium`~`max`는 범위를 넓힌다. — [Review locally with /code-review](https://code.claude.com/docs/en/code-review-local)
- 관리형 Code Review(GitHub PR 자동 리뷰)는 여러 에이전트가 병렬로 찾고, 검증 단계가 오탐을 걸러 내고, 심각도로 정렬해 인라인 댓글을 단다. 기본은 정확성(운영을 깨뜨릴 버그)에 집중하고 서식이나 테스트 커버리지 부족은 다루지 않는다. **Team·Enterprise 플랜 전용**이다. 코드를 빌드하거나 실행하지 않고 읽기만 한다. 공식 문서 스스로 "may miss bugs"라고 적는다. — [Code Review](https://code.claude.com/docs/en/code-review)

**[공식] OpenAI Codex 리뷰**
- PR 댓글에 `@codex review`를 쓰면 리뷰가 달리고, 자동 리뷰도 켤 수 있다. GitHub에서는 P0·P1 이슈만 표시한다. 저장소의 `AGENTS.md`에 있는 "Review guidelines" 절을 따르고 하위 디렉터리 `AGENTS.md`로 서비스별 규칙을 둘 수 있다. `@codex review for security regressions`처럼 1회성 초점을 줄 수 있다. — [Codex code review in GitHub](https://developers.openai.com/codex/integrations/github), [Custom Code Review rules for Codex (2026-07)](https://developers.openai.com/blog/custom-code-review-rules-for-codex)
- OpenAI는 2026년 3월 말 Claude Code 안에서 Codex 리뷰를 돌리는 오픈소스 플러그인 `codex-plugin-cc`(Apache 2.0)를 공개했다고 여러 가이드가 전한다. (2차 자료의 검색 요약만 확인, OpenAI 저장소는 직접 열람하지 않음) — [smartscope.blog 정리](https://smartscope.blog/en/blog/claude-code-codex-review-loop-automation-2026/), [devtools.shingoirie.com](https://devtools.shingoirie.com/blog/en/claude-code-codex-review-setup/)

**[연구] 새 세션의 효과에 대한 간접 근거**
- arXiv 2610.01471에서 기준선 자체가 "같은 모델의 새 세션 검토(CCR)"였고, 최상위 타사 모델 1회 검토가 이를 유의하게 넘지 못했다. 다만 이 논문은 "같은 대화 안에서의 자기 검토 대 새 세션"을 따로 분리한 결과를 보고하지 않는다. — [arXiv 2610.01471](https://arxiv.org/abs/2610.01471)

### Inferences
- 문제는 두 층으로 나뉜다. (1) 작성 과정의 추론에 끌려가는 것은 새 컨텍스트로 줄일 수 있고 Anthropic이 공식적으로 그렇게 설계했다. (2) 모델 계열이 공유하는 맹점은 새 컨텍스트로 없어지지 않는다(Kim et al.의 같은 제공사 오류 상관). 교차 벤더 검토가 겨냥하는 것은 (2)뿐이다.
- 혼자 개발하는 Pro·Max 사용자에게 관리형 Code Review는 선택지가 아니다(Team·Enterprise 전용). Claude 쪽 선택지는 로컬 `/code-review`, 직접 만든 검토 서브에이전트, API 키로 돌리는 GitHub Actions, ultrareview다.

### Gaps
- "같은 대화 안의 자기 검토" 대 "같은 모델 새 세션"의 결함 검출률을 직접 비교한 수치는 찾지 못했다.
- Anthropic이 2026년 10월에 낸 "Claude Code 팀의 코드 리뷰 방식" 글 원문은 열람하지 못했다(InfoQ 기사와 반응 글로만 존재를 확인). — [InfoQ 2026-10](https://infoq.com/news/2026/10/anthropic-code-review)

## (A-3) 실무자 보고: 두 번째 모델이 놓친 버그를 잡았다는 사례와, 소음이라는 반론

### Takeaway
"Claude가 통과시킨 변경에서 다른 모델이 실제 버그를 찾았다"는 보고는 구체적인 예와 함께 여럿 있다. 같은 보고들이 오탐 약 25%, 지연, 사람의 판정 필요를 함께 적는다. 대규모 실측(CodeRabbit 리뷰 31,073건)에서는 개발자가 반응한 리뷰의 56.3%가 거절되었다.

### Cited Findings

**긍정 보고 [실무자]**
- paddo.dev "Claude reviewing Claude" (2026-10-27): 9월 20일~10월 27일 동안 Claude가 이미 통과시킨 변경에 두 번째 모델(Codex, Grok, Gemini) 리뷰를 51회 돌렸다. 45회에서 Claude의 확인을 통과한 버그가 하나 이상 나왔고 29회에서 심각한 버그가 나왔다. 예: Stripe 타임아웃 뒤 환불 이중 계산, 인증 없는 로컬 제어 서버, 다른 사용자의 파일이 노출되는 경로 탐색. **두 번째 모델 지적의 약 4분의 1은 틀렸다.** 저자가 밝힌 한계: Claude 리뷰는 medium 노력으로 돌렸고, 리뷰 사이에 커밋이 끼어든 경우가 있고, 큰 PR 하나가 심각한 발견 29건 중 12건을 차지한다. 저자 표현은 "a signal, not a benchmark". 권고: 호스트 모델이 지적을 코드와 대조해 검증하고, 리뷰 회차를 3회로 제한한다. — [paddo.dev](https://paddo.dev/blog/claude-reviewing-claude)
- Zack Proser, "I Make Codex Review Every Diff Claude Writes" (2026-06-24): Claude Code `Stop` 훅이 `origin/main`과의 diff를 `codex exec --json`에 60초 타임아웃으로 넘긴다. 25줄 미만이고 위험 경로(auth, billing, migrations, `infra/`, `.sql`)를 건드리지 않으면 건너뛴다. 검토자는 diff, 변경 파일 전문, 작업 설명만 받고 작성 대화는 받지 않는다. 잡은 유형: 핸들러 아래로 내려간 인증 검사, backfill 전에 drop하는 마이그레이션, 새 분기를 지워도 통과하는 테스트, 끼워 넣은 리팩터링. 지연은 큰 diff에서 10~30초. 오탐이 있어서 "모든 block은 구체적 실패 양상을 대야 한다"는 규칙을 넣었고, Codex가 틀린 예(앞에서 non-null로 타입이 정해진 값에 대한 null 검사 요구)도 든다. 저자는 Codex가 더 똑똑해서가 아니라 코드를 "차갑게" 읽기 때문이라고 설명한다. 금액은 언급하지 않는다. — [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)
- HN 스레드 "what are people using for automated code review these days?" (2026-10 중순 추정, 조사일 기준 37일 전): walthamstow "Using a different lab's model to review the code to the one that wrote it." a3nz3g는 같은 회사 모델의 새 세션도 도움이 된다며 새 Claude Code 세션과 Codex 세션을 병렬로 돌리고 "a solid spec is the key for the models to review against"라고 한다. eivindmeyer는 적대적 리뷰 주기가 효과가 있었지만 스킬의 지시가 아니라 "mechanically enforced"되어야 했다고 한다. tepmoc은 Claude Code 기본 리뷰가 "pretty mid"라고 평한다. — [HN item 50123907](https://news.ycombinator.com/item?id=50123907)

**반론과 소음 [연구]·[실무자]**
- Lin, Liang, Thongtanunam, Tantithamthavorn, "Is Agentic Code Review Helpful? Mining Developers' Feedback to CodeRabbit Reviews in the Wild" (arXiv:2607.03316, 2026-07): GitHub 저장소 239개, PR 10,191개, 개발자 반응이 달린 CodeRabbit 리뷰 31,073건(2023-09~2025-09). **수용 36.4%, 토론 7.3%, 거절 56.3%.** 거절 사유의 58.0%는 무효한 제안(오탐 43.3%, 범위 밖 10.0%, 중복 4.7%)이고 42.0%는 타당하지만 코딩 관행과 맞지 않는 것(의도한 설계 절충 23.7%, 개발자 선호 18.3%)이었다. 수용률은 한 달에 약 0.5%p씩 올랐다. 반응이 없는 리뷰는 표본에서 빠졌다. — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316.md)
- DEV 글 "Best AI code reviewer in 2026: we ran 4 in parallel for 3 weeks" (2026-05-12, 저자는 평가 대상 중 하나인 Sentry Seer를 만드는 Sentry 소속, 이해 상충 공개됨): PHP/React 코드베이스 하나에서 CodeRabbit, Sentry Seer, Cursor Bugbot, Greptile을 기본 설정으로 동시에 돌려 PR 146개, 지적 679건을 모았다. 지적된 위치 617곳 중 **93.4%는 한 도구만** 짚었고 네 도구가 모두 짚은 곳은 없었다. 오탐률은 CodeRabbit 2.3%, Bugbot 4.8%, Greptile 0%로 집계했으나 "Fixed in" 답글을 유효로 간주한 추정치이며 N=1이다. 첫 지적까지 평균 시간은 CodeRabbit 9.5분(P95 41.3분), Seer 3.7분, Bugbot 6.1분, Greptile 4.9분. — [DEV, v.j.k.](https://dev.to/_vjk/best-ai-code-reviewer-in-2026-we-ran-4-in-parallel-for-3-weeks-146-prs-679-findings-1c0f)
- 두 수치의 충돌: 위 DEV 글의 CodeRabbit 오탐률 2.3%와 arXiv 2607.03316의 거절률 56.3%(그중 오탐 43.3%)는 크게 다르다. 전자는 한 팀의 답글 기반 추정이고 후자는 239개 저장소의 대규모 표본이다. — [DEV](https://dev.to/_vjk/best-ai-code-reviewer-in-2026-we-ran-4-in-parallel-for-3-weeks-146-prs-679-findings-1c0f); 상충: [arXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316.md)
- 일반론 [벤더 자료]: AI 리뷰 도입이 실패하는 주된 이유는 놓친 버그가 아니라 사람들이 봇을 건너뛰게 만드는 댓글 양이라는 서술이 있다. Google 내부 기준으로 "유효 오탐 10%"를 넘으면 분석기를 끈다는 인용도 있다. (검색 요약만 확인, Augment Code는 리뷰 도구 판매사) — [Augment Code guide](https://www.augmentcode.com/guides/ai-code-review-accuracy)
- DEV 댓글 [실무자]: 두 모델을 경쟁시켜도 모호한 스펙에서 오는 공통 오류는 잡지 못하므로 스펙에서 도출한 테스트가 낫다는 반론. — [DEV, runoff 글](https://dev.to/angelalexzhangt/i-stopped-letting-ai-review-its-own-code-5c56)

### Inferences
- 긍정 보고와 소음 보고는 서로 모순되지 않는다. 두 번째 검토자는 실제 버그를 찾지만 지적의 4분의 1에서 절반 이상은 버릴 것이고, 버릴지 말지를 판정하는 단계(호스트 모델의 코드 대조 또는 사람)가 없으면 이득이 비용으로 바뀐다.
- 긍정 보고의 저자들은 대개 워크플로를 만든 당사자이고 실패한 구성은 글로 남지 않는다. 발표 편향을 감안해야 한다.

### Gaps
- "교차 벤더 리뷰를 써 봤는데 소음뿐이어서 그만뒀다"는 구체적 수치가 있는 1인 개발자 보고는 찾지 못했다.
- Reddit(r/ClaudeAI, r/ClaudeCode, r/ExperiencedDevs)의 글은 이번 검색에 잡히지 않아 반영하지 못했다.

## (B-1) Claude Code를 쓰는 1인 개발자가 2026년에 보고하는 리뷰 구성과 비용·지연·소음

### Takeaway
보고되는 구성은 크게 네 가지다: (1) 푸시 전 로컬 `/code-review`, (2) 로컬에서 Codex를 두 번째 검토자로 호출(`codex exec`, 플러그인, Stop 훅), (3) CodeRabbit CLI를 에이전트 루프 안에서 실행, (4) PR에 붙는 봇(`@codex review`, Copilot, CodeRabbit, Bugbot, 자체 GitHub Actions). 비용은 "이미 내는 구독에 얹는 것"이 가장 싸고, PR 봇은 2026년 중반 이후 대부분 사용량 과금으로 바뀌었다.

### Cited Findings

**구성별 사실**
- 로컬 `/code-review` [공식]: 모든 플랜, 세션 사용량에 포함, 별도 요금 없음. 새 컨텍스트 서브에이전트. PR 번호를 대상으로 줄 수 있고(`/code-review 1234`) `--comment`로 PR에 인라인 댓글을 올린다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- 관리형 Claude Code Review [공식]: Team·Enterprise 전용. 정액이 아니라 토큰 사용량으로 과금되며 플랜 포함 사용량과 별도인 usage credits로 청구된다. 비용은 리뷰 수준(Quick/Standard/Deep), 변경 크기, 주변 코드 복잡도, 검증할 후보 수에 따라 달라진다. 실행 시점은 "PR 생성 시 1회", "푸시마다", "수동(`@claude review`)" 중에서 고르고 "푸시마다"는 비용이 푸시 수만큼 곱해진다. 월 지출 한도를 걸 수 있다. — [Code Review costs](https://code.claude.com/docs/en/code-review-costs.md)
- 관리형 리뷰의 체감 비용 [실무자]: HN에서 rileymichael이 "$15-25 per review"를 "absurd"라 하고 커밋마다 리뷰가 돌아 PR당 100달러를 넘기기 쉽다고 한다. 이 금액은 공식 문서에는 없다(공식은 "no flat per-review price"). — [HN 50123907](https://news.ycombinator.com/item?id=50123907); 공식 문서와 대조: [Code Review costs](https://code.claude.com/docs/en/code-review-costs.md)
- Codex를 검토자로 [실무자]: 흐름은 "테스트·로컬 검사 → Codex가 diff 검토 → 사람이 유효한 지적 확인 → Claude Code가 수정 → 필요하면 재검토 → 사람이 PR 승인"으로 여러 글이 같다. 1인 개발자는 팀이 없어 리뷰 자체가 없으니 Codex에 리뷰를, Claude Code에 구현을 맡긴다는 설명이 있다. (검색 요약만 확인) — [knightli.com 2026-07-10](https://knightli.com/en/2026/07/10/claude-code-codex-code-review-workflow/), [devtools.shingoirie.com](https://devtools.shingoirie.com/blog/en/claude-code-codex-review-setup/)
- Codex 비용 [실무자]: HN의 NorthSouthNorth는 자체 호스팅 러너에서 Codex를 돌리며 이미 구독 중이면 "basically free"라고 한다. 설정에 반나절이 걸렸다고 한다. — [HN 50123907](https://news.ycombinator.com/item?id=50123907)
- CodeRabbit CLI + Claude Code [공식]: 플러그인 설치는 `/plugin install coderabbit@claude-plugins-official`, 실행은 `/coderabbit:code-review`(옵션 `--committed`, `--uncommitted`, `--include-untracked`, `--base <branch>`). 내부적으로 `coderabbit review --agent`(NDJSON 출력)를 돈다. 공식 문서의 예시 프롬프트는 구현 후 CodeRabbit으로 리뷰하고 발견된 문제를 고치라는 것이다. **"CodeRabbit reviews may take 7 to 30+ minutes depending on the scope of changes."** 줄이려면 `--uncommitted`, 작은 브랜치를 권한다. `-c CLAUDE.md`로 컨텍스트 파일을 넘기는 기능은 Essentials 이상 유료 플랜. 명시적인 루프 종료 규칙은 문서에 없다. — [CodeRabbit: Claude Code integration](https://docs.coderabbit.ai/cli/claude-code-integration.md)
- CodeRabbit 요금 [공식·2차]: 공식 문서의 플랜 이름은 Essentials(전 Pro), Team(전 Pro+), Advanced이고 구독하지 않으면 한도가 낮은 Free로 내려간다. 무료 플랜도 공개·비공개 저장소를 지원한다고 공식 가격 페이지가 적는다. 무료 한도는 출처마다 다르다(공식 페이지: 개발자당 시간당 파일 100개, 리뷰 9회 / DEV 글: 파일 200개, PR 리뷰 4회). 가격은 2차 자료에서 월 24~30달러(구 Pro)로 인용되나 현재 공식 가격은 확인하지 못했다. (검색 요약만 확인) — [CodeRabbit plans](https://docs.coderabbit.ai/management/plans.md), [CodeRabbit pricing docs](https://docs.coderabbit.ai/about/pricing), [rate limits](https://docs.coderabbit.ai/management/rate-limits.md)
- GitHub Copilot code review [공식·2차]: 2026-06-01부터 사용량 과금으로 바뀌어 토큰은 GitHub AI Credits로, 에이전트 인프라는 GitHub Actions 분으로 이중 청구된다. 모델은 자동 선택되고 공개되지 않아 리뷰당 비용이 고정되지 않는다. 2차 자료가 전하는 GitHub 추정치는 리뷰당 Lite 0.05~1달러, Balanced 0.25~5달러(Actions 분 제외)인데 GitHub 문서에서 직접 확인하지 못했다. (검색 요약만 확인) — [GitHub changelog 2026-04-27](https://github.blog/changelog/2026-04-27-github-copilot-code-review-will-start-consuming-github-actions-minutes-on-june-1-2026/), [Copilot models and pricing](https://docs.github.com/en/copilot/reference/copilot-billing/models-and-pricing), [Codacy 블로그](https://blog.codacy.com/github-copilot-code-review-used-to-be-included-from-june-1st-you-pay-twice)
- Cursor Bugbot [공식·2차]: 좌석당 월 40달러(월 PR 200개 상한) 정액에서 2026년 6월 초 갱신분부터 사용량 과금으로 전환. 실행당 평균 비용은 출처에 따라 1.25달러 또는 1.50으로 엇갈린다. HN에서 tills13은 작은 팀에 Bugbot이 월 1,000달러 들었고 싼 모델로 만든 자체 GitHub Actions는 100달러 정도일 것이라고 한다. (가격은 검색 요약만 확인) — [Cursor: May 2026 Bugbot changes](https://cursor.com/blog/may-2026-bugbot-changes), [Legacy Bugbot pricing](https://cursor.com/docs/bugbot/legacy-pricing.md), [HN 50123907](https://news.ycombinator.com/item?id=50123907)
- 자체 GitHub Actions 리뷰어 [실무자]: HN의 여러 댓글이 헤드리스 에이전트 + 리뷰 프롬프트 + 제한된 권한으로 CI에 직접 만든다고 한다. — [HN 50123907](https://news.ycombinator.com/item?id=50123907)

**지연 요약**
- Codex Stop 훅: 큰 diff에서 10~30초. — [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)
- CodeRabbit CLI: 7~30분 이상(공식). — [CodeRabbit docs](https://docs.coderabbit.ai/cli/claude-code-integration.md)
- PR 봇의 첫 지적까지 평균: CodeRabbit 9.5분, Bugbot 6.1분, Greptile 4.9분, Seer 3.7분(한 팀의 측정). — [DEV, v.j.k.](https://dev.to/_vjk/best-ai-code-reviewer-in-2026-we-ran-4-in-parallel-for-3-weeks-146-prs-679-findings-1c0f)

### Inferences
- 1인 개발자에게 추가 비용이 가장 낮은 교차 벤더 구성은 이미 가진 ChatGPT 구독의 Codex를 로컬에서 호출하는 것 또는 PR에 `@codex review`를 다는 것, 다음이 CodeRabbit 무료 플랜이다. 사용량 과금 봇(Copilot, Bugbot, 관리형 Claude Code Review)은 "푸시마다" 설정과 자동 수정 루프가 겹치면 비용이 곱해진다.
- CodeRabbit CLI는 지연이 7~30분 이상이라 에이전트 루프 안에서 매 변경마다 돌리기에는 느리다. PR 전 1회에 맞는다.

### Gaps
- 1인 개발자가 한 달에 실제로 쓴 금액을 구성별로 비교한 자료는 찾지 못했다.
- 2026년 11월 현재 CodeRabbit·Copilot·Bugbot의 정확한 공식 단가는 페이지를 직접 열람하지 못해 확정하지 못했다. 위 금액은 2차 자료 기준이며 서로 어긋난다.
- Copilot code review를 Claude Code 작성 코드의 검토자로 쓴 1인 개발자의 구체적 경험담은 찾지 못했다.

## (B-2) 비공개 GitHub 모노레포, squash 머지, 사람 검토자 없음: 워크플로 세부

### Takeaway
보고된 관행은 "PR 전에 로컬에서 한 번, PR에서 독립 검토자 한 번"의 두 겹이고, 봇 댓글을 에이전트가 읽고 고치는 루프에는 회차 상한과 "지적을 코드와 대조해 검증한 뒤에만 수정"이라는 두 가지 안전장치를 건다. 모든 지적을 따르면 과잉 설계가 된다는 경고는 Anthropic 공식 문서에 있다.

### Cited Findings
- PR 전 검토 [공식]: `/code-review`는 인자가 없으면 업스트림보다 앞선 커밋과 커밋하지 않은 변경을 검토한다. 업스트림이 없으면 `main`과 비교한다. — [code-review-local](https://code.claude.com/docs/en/code-review-local)
- 스펙 대비 검토 [공식]: 버그 사냥 대신 계획과 대조하려면 "use a subagent to review ... against SPEC.md, check every requirement is implemented and the listed edge cases have tests, report gaps that affect correctness and skip style"처럼 직접 쓴다. — [Best practices](https://code.claude.com/docs/en/best-practices)
- 봇 댓글 읽기 [공식]: `gh`가 로그인되어 있으면 Claude가 PR을 열고 리뷰 댓글을 읽는다. — [Best practices](https://code.claude.com/docs/en/best-practices)
- 루프 상한 [실무자·커뮤니티 스킬]: 자동화 글들은 "VERDICT: APPROVED가 나오거나 최대 5회"로 묶는다. 커뮤니티 `review-fix-loop` 스킬은 5회 반복 뒤에는 남은 지적이 있어도 종료하고 막힌 지적을 파일·줄·설명과 함께 나열한다. paddo.dev는 3회를 권한다. (앞의 두 건은 검색 요약만 확인) — [smartscope.blog](https://smartscope.blog/en/blog/claude-code-codex-review-loop-automation-2026/), [skills.sh review-fix-loop](https://skills.sh/jem-open/jem-agent-skills/review-fix-loop), [paddo.dev](https://paddo.dev/blog/claude-reviewing-claude)
- 검증 후 수정 [실무자]: paddo.dev는 호스트 모델이 각 지적을 코드와 대조한 뒤에만 조치하게 한다(지적의 약 25%가 틀렸기 때문). Zack Proser는 의견이 갈리면 두 판정을 평균 내지 않고 해당 줄을 직접 본다. — [paddo.dev](https://paddo.dev/blog/claude-reviewing-claude), [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)
- 차단 기준 좁히기 [실무자]: 정확성과 보안 지적만 차단하고 범위·스타일은 댓글로만 남긴다. 모든 차단은 구체적 실패 양상을 대야 한다. 작은 diff는 위험 경로(migrations, `.sql`, `infra/`, auth)를 건드릴 때만 검토한다. — [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)
- 과잉 설계 위험 [공식]: 문제를 찾으라고 시킨 검토자는 항상 뭔가를 찾고, 전부 고치면 불필요한 추상화 계층과 일어날 수 없는 경우의 테스트가 생긴다. — [Best practices](https://code.claude.com/docs/en/best-practices)
- 과잉 설계 위험 [연구]: CodeRabbit 리뷰 거절 사유의 42.0%가 "타당하지만 의도한 설계 절충이거나 개발자 선호와 다름"이었다. 봇이 맞는 말을 해도 따르지 않는 것이 옳은 경우가 거절의 큰 몫이다. — [arXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316.md)
- 푸시마다 리뷰의 비용 [공식·실무자]: 관리형 Code Review의 "After every push"는 비용이 푸시 수만큼 곱해진다. 자동 수정 루프는 푸시를 만든다. — [Code Review costs](https://code.claude.com/docs/en/code-review-costs.md), [HN 50123907](https://news.ycombinator.com/item?id=50123907)
- 저장소 규칙 전달 [공식]: Codex는 `AGENTS.md`의 "Review guidelines"를, 로컬 `/code-review`는 `CLAUDE.md`를, 관리형 Claude Code Review는 `REVIEW.md`(기본 브랜치의 것만, PR 변경분의 것은 읽지 않음)를 따른다. CodeRabbit은 답글로 가르친 저장소별 관례를 "Learning"으로 저장한다. — [Codex GitHub integration](https://developers.openai.com/codex/integrations/github), [code-review-local](https://code.claude.com/docs/en/code-review-local), [Code Review](https://code.claude.com/docs/en/code-review), [CodeRabbit knowledge base](https://docs.coderabbit.ai/knowledge-base.md)

### Inferences
- 모노레포에서 설계 규칙을 `CLAUDE.md`에만 적어 두면 Codex나 CodeRabbit 같은 타사 검토자는 그 규칙을 모른다. 타사 검토자를 붙이려면 `AGENTS.md`의 "Review guidelines"나 `.coderabbit.yaml`에 같은 규칙을 한 번 더 두어야 하고, 두 파일이 어긋날 위험이 생긴다.
- squash 머지에서는 PR 안의 수정 커밋 수가 이력에 남지 않으므로 리뷰 루프가 이력을 더럽히지는 않는다. 비용은 푸시 횟수에 비례하는 봇 과금과 지연이다. (이 추론을 직접 뒷받침하는 출처는 없다.)
- 사람 검토자가 없으면 "어느 지적을 버릴지" 정하는 사람이 작성자 본인뿐이다. 자동 수정 루프를 끝까지 돌리는 것보다, 봇 지적을 목록으로 받아 사람이 고를 것만 승인하는 구성이 위 보고들의 공통분모다.

### Gaps
- squash 머지나 모노레포 경로 필터(파트별로 다른 검토 규칙)에 특화된 리뷰 봇 설정 경험담은 찾지 못했다.
- 자동 수정 루프가 수렴하지 않거나 회귀를 만든 사례의 수치는 찾지 못했다. 회차 상한을 두는 관행이 그 위험을 간접적으로 보여 줄 뿐이다.

## (B-3) 혼합 스택(Java Spring Boot + MyBatis + Oracle SQL/Flyway, Python FastAPI/LangGraph, React, Terraform)에서의 검토자 선택과 정적 분석기

### Takeaway
이 질문은 근거가 가장 얇다. SQL 마이그레이션과 Terraform에 대해 어느 LLM 리뷰어가 낫다는 비교 자료는 찾지 못했다. 확인된 것은 일반 원칙(알려진 패턴은 결정적 도구, 의도와 여러 파일에 걸친 논리는 LLM)과 실무자 한 명이 마이그레이션·인프라 경로를 항상 검토 대상으로 둔다는 것, 그리고 SQLFluff의 Oracle 지원이 제한적이라는 2차 자료다.

### Cited Findings
- 결정적 도구와 LLM의 역할 분담 [벤더 자료]: SAST는 패턴 규칙과 source-to-sink 오염 추적이며 매번 같은 결과를 내고 커밋마다 돌릴 만큼 싸다. LLM 리뷰어는 호출 코드, 데이터 모델, 업무 규칙 같은 맥락으로 의도를 판단하지만 같은 코드에서 실행마다 결과가 달라지고 존재하지 않는 경로의 취약점을 지적할 수 있다. (검색 요약만 확인, Endor Labs·Qodo는 판매사) — [Endor Labs](https://www.endorlabs.com/learn/ai-code-review-vs-sast), [Qodo](https://www.qodo.ai/?p=22505)
- CodeRabbit은 리뷰 중 저장소를 메모리에 복제해 정적 분석·보안 분석 도구를 함께 돌린다고 자사 문서가 밝힌다. (검색 요약만 확인) — [CodeRabbit trust center](https://coderabbit.ai/coderabbit-trust-center)
- 마이그레이션·인프라는 고위험 경로 [실무자]: Zack Proser의 훅은 diff가 작아도 migrations, `.sql`, `infra/`를 건드리면 반드시 Codex 검토를 거치게 한다. 잡은 유형으로 "backfill 전에 drop하는 마이그레이션" 같은 되돌릴 수 없는 단계를 든다. — [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)
- 관리형 Claude Code Review와 로컬 리뷰는 코드를 빌드하거나 실행하지 않고 읽기만 한다. SQL이 실제 DB에서 도는지는 검증하지 않는다. — [Code Review](https://code.claude.com/docs/en/code-review)
- SQLFluff의 Oracle 지원 [2차 자료]: 2.x~3.x 문서는 Oracle 방언에 PL/SQL이 포함되지 않는다고 했고 최신 베타 문서는 포함한다고 해 시기에 따라 다르다. Bytebase 블로그(2026-09)는 SQLFluff를 스타일 린터로 규정하고 Oracle 전용 규칙이 하나뿐이며 버그 탐지에는 쓸모가 적다고 평한다(Bytebase는 SQL 리뷰 도구 판매사). PL/SQL 패키지 본문의 `RETURNING ... INTO`에서 파싱 오류가 난다는 미해결 이슈가 있다. (검색 요약만 확인) — [SQLFluff Oracle dialect (beta docs)](https://docs.beta.sqlfluff.com/en/latest/reference/dialects/oracle), [SQLFluff 2.3.0 dialects](https://docs.sqlfluff.com/en/2.3.0/_sources/dialects.rst.txt), [Bytebase: Top Oracle SQL Review Tools 2026](https://www.bytebase.com/blog/top-oracle-sql-review-tools/)
- LLM 대 정적 분석기 벤치마크는 결과가 엇갈린다 [연구]: 2026년 Turku 대학 학위논문은 LLM 방식이 코드 스멜·취약점 탐지에서 SonarQube를 앞섰다고 보고하고(한계 명시), arXiv 2508.04448은 LLM을 SonarQube, CodeQL, Snyk Code와 비교한다. (검색 요약만 확인, 수치 미확인) — [Turku thesis](https://www.utupub.fi/bitstreams/ceb27d77-dabf-4b5e-8c52-71dfaa83623e/download), [arXiv 2508.04448](https://arxiv.org/html/2508.04448v1)

### Inferences
- Oracle SQL과 Flyway 마이그레이션의 가장 확실한 검사는 LLM도 SQLFluff도 아니고 **실제 Oracle에 마이그레이션을 적용해 보는 CI**(빈 스키마에 전체 적용)일 가능성이 높다. 리뷰어는 코드를 실행하지 않고, SQLFluff의 Oracle 지원은 스타일 위주이기 때문이다. 이를 직접 비교한 출처는 없다.
- MyBatis 매퍼 XML 안의 SQL은 Java 정적 분석기와 SQL 린터 양쪽의 사각지대일 가능성이 있고, 스키마와 매퍼가 맞는지는 통합 테스트가 맡는 편이 자연스럽다. 출처 없는 추론이다.
- LLM 검토자가 정적 분석기보다 나을 영역은 "되돌릴 수 없는 마이그레이션 순서", "프로젝트 고유 설계 규칙 위반"처럼 규칙으로 쓰기 어려운 것이다. 이는 Zack Proser의 사례 하나에 기댄 추론이다.

### Gaps
- SpotBugs, Error Prone, tflint, Checkov, Trivy가 각각 무엇을 잡고 LLM 리뷰어와 어떻게 겹치는지에 대한 출처는 이번 조사에서 확보하지 못했다(검색이 결과를 돌려주지 않았다). 이 도구들을 권하는 문장은 출처 없이 보고서에 넣으면 안 된다.
- Flyway 자체의 코드 분석 기능, MyBatis 매퍼 SQL을 검사하는 도구, Oracle 전용 SQL 리뷰 도구의 세부는 확인하지 못했다.
- Java/MyBatis/Oracle, LangGraph, Terraform 각각에 대해 CodeRabbit·Codex·Copilot·Bugbot의 리뷰 품질을 비교한 자료는 찾지 못했다. 찾은 다중 도구 비교는 PHP/React 코드베이스 하나다.

## 비공개 저장소를 제3자 리뷰 서비스에 보낼 때의 개인정보·보존 (간략)

### Takeaway
확인한 범위에서 CodeRabbit은 고객 코드를 학습에 쓰지 않는다고 명시하고 저장을 끌 수 있다. GitHub Copilot은 2026-04-24부터 Free·Pro·Pro+ 사용자의 상호작용 데이터를 기본으로 학습에 쓰며 설정에서 거부해야 한다. 어떤 서비스든 저장소 내용이 그 회사와 그 회사의 모델 제공사로 전송된다.

### Cited Findings
- CodeRabbit [공식]: 데이터 보존 설정과 무관하게 고객 코드를 모델 학습에 쓰지 않는다. 보존 설정은 지식 베이스(learnings, 이슈·PR 맥락)의 저장 여부만 좌우한다. `.coderabbit.yaml`의 `knowledge_base.opt_out: true`는 저장된 지식 베이스를 즉시, 되돌릴 수 없게 지운다. 캐시는 `reviews.disable_cache`로 끌 수 있고 고객별 키로 암호화된다. 리뷰 때 저장소를 메모리에 복제하고 리뷰 뒤 버린다. 제3자 모델 제공사와는 zero data retention 계약을 맺었다. 약관(2026-04-20 개정)은 저장 거부가 가능하다고 적는다. (검색 요약만 확인) — [CodeRabbit knowledge base](https://docs.coderabbit.ai/knowledge-base.md), [caching](https://docs.coderabbit.ai/reference/caching.md), [trust center](https://coderabbit.ai/coderabbit-trust-center), [Terms of Service](https://coderabbit.ai/terms-of-service)
- GitHub Copilot [공식·2차]: 2026-03-25 공지에 따르면 저장된(at rest) 비공개 저장소 내용은 학습에 쓰지 않지만, Copilot 사용 중 생기는 상호작용 데이터(프롬프트, 제안, 코드 조각)는 2026-04-24부터 Free·Pro·Pro+ 사용자에 대해 거부하지 않으면 학습에 쓰인다. Business·Enterprise는 제외된다. 2차 보도는 거부해도 이미 학습에 쓰인 데이터의 제거는 보장되지 않는다고 전한다. (검색 요약만 확인) — [GitHub changelog 2026-03-25](https://github.blog/changelog/2026-03-25-updates-to-our-privacy-statement-and-terms-of-service-how-we-use-your-data/), [The Register 2026-03-26](https://www.theregister.com/2026/03/26/github_ai_training_policy_changes/)
- Anthropic [공식]: 관리형 Code Review는 Anthropic 인프라에서 돌고 저장소 접근은 읽기 전용이다. Zero Data Retention을 켠 조직에서는 쓸 수 없다. ultrareview는 커밋하지 않은 `.env`, `*.tfvars` 같은 민감 파일에 대해 로컬 저장소 업로드 규칙을 따른다. — [Code Review](https://code.claude.com/docs/en/code-review), [code-review-local](https://code.claude.com/docs/en/code-review-local)
- 로컬에서 Codex나 CodeRabbit CLI를 호출해도 diff와 파일 내용은 해당 벤더로 전송된다. Zack Proser의 훅은 diff와 변경 파일 전문을 Codex에 넘긴다. — [zackproser.com](https://zackproser.com/blog/codex-reviews-claudes-diffs)

### Inferences
- 이미 Claude Code로 저장소를 Anthropic에 보내고 있는 사람에게 두 번째 벤더를 붙이는 것은 코드를 받는 회사가 하나 늘어나는 것이다. 개인 Copilot 플랜은 학습 거부 설정을 직접 꺼야 한다는 점에서 기본값이 가장 불리하다.

### Gaps
- Copilot code review에서 생긴 데이터가 "상호작용 데이터"에 포함되는지에 대한 GitHub의 명시적 1차 문서는 찾지 못했다(비공식 DEV 글만 포함된다고 주장).
- OpenAI Codex(ChatGPT 구독 경유)의 코드 보존·학습 정책과 Cursor Bugbot의 정책은 조사하지 못했다.
- GitHub의 2026년 4월 정책이 11월 현재까지 바뀌지 않았는지 확인하지 못했다.
