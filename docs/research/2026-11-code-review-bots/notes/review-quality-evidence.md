# AI 코드 리뷰 도구의 리뷰 품질 근거 (2026년 11월 기준)

조사일: 2026-11-24. 표기 규칙: **[1차]** = 원문을 직접 읽고 확인한 수치, **[2차]** = 검색 요약이나 다른 글이 인용한 수치로 원문을 직접 확인하지 못함. 벤치마크마다 **벤더 벤치마크**(비교 대상 도구를 파는 회사가 발표)인지 **독립**인지 표시했다.

읽기 전에 알아야 할 것 세 가지.
- 벤치마크마다 지표가 다르다(catch rate = recall만, F1, F2, resolution rate, signal ratio). 서로 다른 벤치마크의 숫자를 나란히 비교하면 안 된다.
- 거의 모든 벤더 벤치마크에서 발표한 회사의 도구가 1위다.
- Martian 리더보드 원본(codereview.withmartian.com)과 GitHub ReviewBench 리더보드 원본, The New Stack 기사(HTTP 403)는 직접 읽지 못했다. 이 둘의 수치는 벤더 글이나 검색 요약을 거친 것이다.

## 1. 어떤 공개 벤치마크가 있는가 (주체, 데이터셋, 방법, 결과, 편향)

### Takeaway
2026년 11월 기준 공개 벤치마크는 10개 이상이지만 대부분 벤더가 자기 도구를 1위로 발표한 것이고, 비교적 중립적인 것은 Martian Code Review Bench(리뷰 도구를 팔지 않는 회사)와 학술 벤치마크(SWR-Bench, SWE-PRBench, CR-Bench, AACR-Bench)뿐이다. 같은 도구가 벤치마크에 따라 크게 달라진다(Greptile: 자체 82% recall, Augment 재측정 45%, Macroscope 24%, Martian offline 51%).

### Cited Findings

**A. Greptile AI Code Review Benchmark — 벤더 벤치마크 (Greptile), 2025년 7월 실행**
- [1차] 데이터셋: 오픈소스 5개 저장소(Sentry/Python, Cal.com/TypeScript, Grafana/Go, Keycloak/Java, Discourse/Ruby)에서 버그 수정 PR 10개씩, 총 50개 버그. 버그를 도입한 커밋을 새 PR로 다시 만들어 도구별 fork에서 실행. 기본 설정, 호스팅 플랜. 줄 단위 코멘트가 버그와 영향을 설명해야 catch로 인정 — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)
- [1차] 전체 catch rate: Greptile 82%, Cursor Bugbot 58%, GitHub Copilot 54%, CodeRabbit 44%, Graphite 6% — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)
- [1차] 심각도별(Critical/High/Medium/Low): Greptile 58/100/89/87%, Bugbot 58/64/56/53%, Copilot 50/57/78/87%, CodeRabbit 33/36/56/53%, Graphite 17/0/11/0% — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)
- [1차] 약점: "false positives, style suggestions, and unrelated comments did not affect the catch rate"라고 명시. 즉 precision과 노이즈를 전혀 재지 않는다. PR당 버그 1개만 채점. 도구 버전 미기재. 페이지를 읽은 요약 모델이 표 사이의 불일치(예: Copilot 합계 26/50 = 52%인데 54%로 표기)를 지적했는데, 이 지적은 내가 원자료로 재계산해 확인한 것은 아니다 — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)

**B. Augment Code 벤치마크 — 벤더 벤치마크 (Augment), 2025-12-11 게시, 2026-06-18 수정**
- [1차] 데이터셋: Greptile과 같은 5개 저장소 50개 PR. 공개 데이터셋(ai-code-review-evaluation)을 Augment가 "불완전하다"며 golden comment를 확장·수정. 지표는 precision/recall/F-score — [Augment blog](https://www.augmentcode.com/blog/we-benchmarked-7-ai-code-review-tools-on-real-world-prs-here-are-the-results)
- [1차] 결과(precision / recall / F): Augment Code Review 65/55/59%, Cursor Bugbot 60/41/49%, Greptile 45/45/45%, Codex Code Review 68/29/41%, CodeRabbit 36/43/39%, Claude Code 23/51/31%, GitHub Copilot 20/34/25% — [Augment blog](https://www.augmentcode.com/blog/we-benchmarked-7-ai-code-review-tools-on-real-world-prs-here-are-the-results)
- [1차] 약점: 정답지를 벤더가 고쳤다. 코멘트와 정답의 매칭 방법(사람인지 LLM인지) 미기재. 다른 도구의 모델 버전·설정 미기재. 50 PR, 신뢰구간 없음. 2026년 6월에 무엇을 고쳤는지 미기재. "Claude Code"가 어떤 구성(로컬 명령, GitHub Action, managed)인지 밝히지 않음 — [Augment blog](https://www.augmentcode.com/blog/we-benchmarked-7-ai-code-review-tools-on-real-world-prs-here-are-the-results)

**C. Macroscope 벤치마크 — 벤더 벤치마크 (Macroscope), 2025-08-25~09-14 실행, 2025-09-17 게시**
- [1차] 데이터셋: 45개 오픈소스 저장소의 self-contained runtime 버그 118개, 8개 언어(Go, Java, JavaScript, Kotlin, Python, Rust, Swift, TypeScript). 버그 도입 커밋을 PR로 재현, 기본 설정. LLM이 코멘트와 버그를 매칭하고 저자들이 수작업 확인 — [Macroscope blog (HN reader 미러)](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark)
- [1차] detection rate: Macroscope 48.31% (57/118), CodeRabbit 45.76% (54/118), Cursor Bugbot 42.37% (50/118), Greptile 23.61% (17/72), Graphite Diamond 18.26% (21/115) — [Macroscope blog](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark)
- [1차] PR당 평균 코멘트 수: CodeRabbit 10.84 (그중 runtime 관련 4.69), Greptile 3.08 (1.61), Macroscope 2.55, Cursor Bugbot 0.91, Graphite Diamond 0.62 — [Macroscope blog](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark)
- [1차] 약점: precision/false positive 미측정(코멘트 양만 제시). Greptile은 중간에 접근이 끊겨 72개만 평가. Macroscope는 이 벤치마크 결과로 자기 파이프라인을 개선했다. Copilot, Claude, Codex 미포함 — [Macroscope blog](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark)

**D. Qodo Code Review Benchmark 1.0 — 벤더 벤치마크 (Qodo), 2026년 초**
- [1차] 데이터셋: 실제 머지된 PR 100개에 580개 이슈(버그 + best practice 위반)를 주입, 8개 저장소, 7개 언어(TypeScript, Python, JavaScript, C, C#, Rust, Swift — Java 없음). LLM-as-judge로 채점. 데이터셋은 공개(HuggingFace Qodo/PR-Review-Bench) — [Qodo 연구원의 dev.to 글](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9), [Qodo benchmark page](https://qodo.ai/ai-code-review-benchmark/)
- [1차] 2026-03-12 결과(precision / recall / F1): Qodo Extended 79/71/74.7%, Qodo Default 79/60/68.2%, Claude Code Review(Anthropic managed, 기본 설정) 79/52/62.7%. 나머지 도구의 수치는 글에 없음 — [dev.to (Qodo Research)](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)
- [2차] 처음 발표 때 Qodo의 F1은 60.1%(recall 56.7%)였다 — [DeepSource blog](https://deepsource.com/blog/ai-code-review-benchmarks), [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)
- [1차] 약점: 주입 버그는 실제 발생 버그 분포와 다를 수 있다. 벤치마크 페이지 본문에는 도구별 수치가 없고 그림뿐이다. 경쟁 도구 설정 미기재. 세 구성의 precision이 모두 79%로 같다 — [Qodo benchmark page](https://qodo.ai/ai-code-review-benchmark/), [dev.to (Qodo Research)](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)
- [2차] DeepSource의 비판: 버그를 LLM이 만들었고 채점도 LLM이라 재현이 어렵다 — [DeepSource blog](https://deepsource.com/blog/ai-code-review-benchmarks) (DeepSource도 경쟁 벤더임. 데이터셋 공개 여부에 대해서는 Qodo 쪽 글과 서술이 엇갈린다)

**E. Martian Code Review Bench — 독립에 가장 가까움 (Martian은 리뷰 도구를 팔지 않는다고 밝힘), 2026년 2~3월 공개, 계속 갱신**
- [2차] 방법: offline(같은 PR 50개에서 정답지와 비교)과 online(공개 GitHub PR에서 봇의 제안과 그 뒤 개발자의 실제 수정 비교) 두 트랙. online에서 precision = 제안 중 개발자가 실제로 고친 비율, recall = 리뷰 뒤 수정 중 봇이 미리 짚은 비율. 데이터·judge 프롬프트·파이프라인 공개 — [Greptile의 Martian 소개 글](https://www.greptile.com/content-library/greptile-martian-code-review-benchmark)
- [1차, 벤더가 옮긴 스냅숏] online, 2026-07-30 (precision / recall / F1): Greptile 76.2/50.6/60.8%, ChatGPT Codex Connector 73.3/50.0/59.4%, Cubic 72.6/49.3/58.7%, Devin 73.6/48.6/58.6%, CodeRabbit 64.9/51.6/57.5%. PR 수 미기재 — [Greptile content library](https://www.greptile.com/content-library/greptile-martian-code-review-benchmark)
- [2차] online, 2026-10-06경: Cubic 1위 F1 64.9%, 다음이 Greptile, CodeRabbit, GitHub Copilot 4위 60.9%. 날짜 없는 다른 스냅숏은 Cubic 65.4%, Claude 5위 60.7% — [The New Stack (원문 403으로 미확인)](https://thenewstack.io/github-reviewbench-code-review/), [canagentswork](https://canagentswork.com/benchmarks/martian-code-review-bench/)
- [1차, 벤더가 옮긴 표] offline (50 PR, 버그 158개, 5개 저장소 = Cal.com/Discourse/Grafana/Keycloak/Sentry), F2 / recall / precision: Unblocked 66.2/68.4/58.7 (자체 실행, Martian 미검증), Qodo Deep 65.1/64.6/67.1, Cubic 64.9/65.8/61.5, Augment 64.0/65.2/59.5, GitHub Copilot 58.0/66.5/38.5, Greptile 51.2/51.3/50.9, CodeRabbit 51.1/59.5/32.6, Cursor Bugbot 48.6/46.8/56.9, Claude Code 47.7/48.1/46.3, Devin 44.8/41.1/69.1. 채점한 이슈 수: CodeRabbit 288, Copilot 273, Unblocked 184, Claude Code 164, Bugbot 130, Devin 94 — [Unblocked benchmark page](https://getunblocked.com/benchmarks/code-review/index.md)
- [2차] 벤더들이 서로 다른 시점의 스냅숏으로 각자 1위를 주장: Qodo(F1 64.3%), Greptile(60.8%), CodeRabbit(51.2%, 10개 중 1위), CodeAnt(51.7%, 17개 중 3위) — [Qodo blog](https://www.qodo.ai/blog/qodo-ranked-1-ai-code-review-tool-in-martians-code-review-benchmark), [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)
- [1차] 약점: offline의 precision은 "정답지와 일치"이지 "코멘트가 옳다"가 아니다(정답지에 없는 실제 결함은 모든 도구에 감점). 공개 저장소라 학습 데이터 오염 가능. F2는 recall을 두 배로 친다 — [Unblocked benchmark page](https://getunblocked.com/benchmarks/code-review/index.md)
- [2차] Atlas 조사는 Martian을 "vendor-controlled dataset and harness"로 분류하고 online 신호가 조작 가능하다고 적었다. 독립성 평가가 출처마다 다르다 — [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)

**F. GitHub ReviewBench — 벤더 벤치마크 (GitHub/Microsoft), 2026-10-05 공개, research preview**
- [1차] 데이터셋: 187개 공개 저장소의 PR 219개, 19개 언어. 정답은 사람 리뷰어 코멘트, 후속 커밋에서 추론한 이슈, 정적 분석, 여러 LLM 후보를 합쳐 검증. 데이터셋을 만들지 않은 시니어 엔지니어의 재라벨 일치율 96.6%. judge는 Claude Sonnet 5. grounded(정답지만)와 augmented(정답지 밖 발견도 judge가 인정) 지표를 구분 — [GitHub blog](https://github.blog/ai-and-ml/github-copilot/reviewbench-an-open-benchmark-for-ai-code-review/)
- [2차] Copilot code review(Balanced 구성)가 grounded F1 40.1%로 자체 리더보드 1위. 다른 도구의 수치는 확인하지 못함 — [The New Stack (원문 미확인)](https://thenewstack.io/github-reviewbench-code-review/)
- [1차] GitHub 글 자체에는 리더보드 수치가 없고, 다중 모델 앙상블 실험의 online A/B 결과만 있다: precision(addressed rate) +8.0%, recall +13.6%, 코멘트 양 +61%, critical 코멘트 +262%, 리뷰당 비용 −8.0% — [GitHub blog](https://github.blog/ai-and-ml/github-copilot/reviewbench-an-open-benchmark-for-ai-code-review/)

**G. 그 밖의 벤더 벤치마크 (모두 2차, DeepSource/Atlas 정리에서 인용)**
- Propel(벤더): Augment 데이터셋으로 자사 F1 64%, Greptile 45%, Cursor Bugbot 49%. Entelligence(벤더): 버그 67개, 자사 F1 47.2%. Bito(벤더): 65개 이슈에서 69.5%. CodeRabbit, Devin, Cursor Bugbot은 2026년 2월 시점에 자체 벤치마크를 내지 않았다고 서술 — [DeepSource blog, 2026-02-26](https://deepsource.com/blog/ai-code-review-benchmarks), [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)
- Tenki(벤더): 버그 도입 PR 50개, 버그 122개, 7개 도구, LLM judge 3명. 자사가 1위 — [Tenki benchmark](https://tenki.cloud/benchmarks/code-reviewer.md) (검색 요약만 확인)
- Signal65 연구(2026-03-30): **CodeRabbit이 의뢰·후원**. 6개 저장소의 버그 도입 PR, 5개 도구. CodeRabbit precision 95.88%, 6개 중 5개 저장소에서 critical 버그 탐지 1위라고 발표. 요약 페이지에는 다른 도구 이름과 수치가 없다 — [Signal65](https://signal65.com/research/ai/evaluating-ai-code-review-tools-a-real-world-bug-detection-study/)
- DeepSource(벤더): OpenSSF의 실제 CVE 165건(보안 전용), judge는 Claude Opus 4.5 — [DeepSource blog](https://deepsource.com/blog/ai-code-review-benchmarks)
- Cursor(벤더)의 공개 저장소 resolution rate 비교는 3번 항목 참조.

**H. 학술 벤치마크 (독립, 제품이 아니라 모델·에이전트 구조를 평가)**
- [1차] SWE-PRBench (arXiv 2603.26130, 2026-03, 독립 연구자 1인, preprint): 65개 저장소의 머지된 PR 350개, 사람 리뷰 코멘트가 정답. 8개 모델의 detection rate 21~31%(Claude Haiku 4.5 30.6%, Sonnet 4.6 29.7%, GPT-4o 22.0%). hallucination 비율(FPR) Sonnet 4.6 22.7%, GPT-4o 19.3%, Haiku 4.5 34.6%, Llama 3.3 41.7%. Python 69%, 실제 평가는 100 PR 표본 — [arXiv 2603.26130](https://arxiv.org/html/2603.26130v1)
- [1차] CR-Bench (arXiv 2603.11078, 2026-03, Nutanix): SWE-Bench를 변환한 결함 PR 584개(검증본 174개, Python). GPT-5.2 single-shot: recall 27.01%, precision 3.56%, usefulness 83.63%, SNR 5.11. Reflexion 에이전트: recall 32.76%, precision 5.10%, usefulness 66.10%, SNR 1.95 — [arXiv 2603.11078](https://arxiv.org/html/2603.11078v1)
- [2차] SWR-Bench (arXiv 2509.01494, FSE 2026): 수작업 검증 PR 1,000개(Python 12개 저장소). 최고 F1 19.38%(PR-Review + Gemini 2.5 Pro), 범위 4.87~19.38% — [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html), [arXiv 2509.01494](https://arxiv.org/html/2509.01494v1)
- [2차] AACR-Bench (arXiv 2601.19494, 2026-01): 저장소 수준, 다언어. PR 코멘트만으로 만든 정답지는 결함 커버리지가 낮다고 주장 — [arXiv 2601.19494](https://www.arxiv.org/pdf/2601.19494)
- [2차] "Bigger Isn't Always Better" (arXiv 2606.15689): Martian 벤치마크(50 PR, golden comment 136개)에서 Haiku 4.5 단독이 precision 32.6%, recall 41.2%, F1 36.4% — [arXiv 2606.15689](https://arxiv.org/pdf/2606.15689)

### Inferences
- Greptile, Augment, Propel, Entelligence, Martian offline은 모두 같은 5개 저장소(Sentry, Cal.com, Grafana, Keycloak, Discourse)의 50 PR에서 나왔다. "여러 벤치마크"처럼 보여도 표본은 사실상 하나이고, 차이는 정답지와 채점 규칙에서 생긴다. 공개된 지 1년이 넘어 도구들이 이 세트에 맞춰졌을 가능성도 있다.
- 벤치마크를 가로질러 반복되는 패턴만 믿을 만하다. (1) CodeRabbit은 recall이 중상위이고 코멘트 양이 가장 많으며 precision이 낮다(Augment 36%, Martian offline 32.6%, Macroscope PR당 10.84개). (2) Cursor Bugbot과 Devin은 코멘트가 적고 precision이 높은 편이다. (3) GitHub Copilot은 2025년 측정에서는 최하위권(Augment F 25%)이었으나 2026년 Martian에서는 recall 66.5%로 올라왔고 precision은 여전히 낮다(38.5%). (4) Graphite는 측정된 두 곳 모두에서 recall이 가장 낮다(6%, 18%).
- 순수 모델을 diff에 한 번 돌린 학술 결과(recall 20~30%대, F1 20% 미만)와 제품 벤치마크(recall 40~70%)의 차이는 제품의 파이프라인 효과일 수도 있고, 제품 벤치마크의 정답지가 쉬운 탓일 수도 있다. 자료만으로는 구분할 수 없다.

### Gaps
- Martian과 ReviewBench의 공식 리더보드 전체 표를 직접 확인하지 못했다(사이트가 텍스트로 읽히지 않음, The New Stack 403). 11월 현재 순위는 미확인.
- Claude Code의 로컬 `/code-review`와 GitHub Action을 따로 측정한 벤치마크는 찾지 못했다. Augment와 Martian의 "Claude Code"가 어느 구성인지 불명확하다. Anthropic managed Code Review를 잰 것은 Qodo(벤더) 한 곳뿐이다.
- Sourcery, Ellipsis는 어느 벤치마크에도 수치가 없다. Graphite는 2025년 측정 두 건뿐이다.
- OpenAI Codex review는 Augment(2025-12), Martian online(2026-07), Cursor의 resolution rate 표에만 나온다.

## 2. 2026년의 독립(비벤더) 비교가 있는가

### Takeaway
독립 근거는 있지만 적고, 대부분 "어느 도구가 더 낫다"가 아니라 "AI 리뷰 코멘트가 실제로 얼마나 받아들여지는가"를 잰 학술 연구다. 여러 상용 도구를 같은 코드에서 독립적으로 나란히 비교한 것은 개인·소규모 팀의 블로그 수준(N=1)뿐이다.

### Cited Findings
- [1차] MSR 2026 논문 "From Industry Claims to Empirical Reality" (arXiv 2604.03196, 2026-04): AIDev 데이터셋 PR 19,450개 중 3,109개 분석. code review agent만 리뷰한 PR의 머지율 45.20%, 사람만 리뷰한 PR 68.37%(23.17%p 차이). 닫힌 CRA-only PR 98개 중 60.2%가 signal 비율 0~30%. 13개 CRA 중 12개의 평균 signal 비율이 60% 미만 — [arXiv 2604.03196](https://arxiv.org/abs/2604.03196)
- [2차] 같은 논문에서 Copilot의 signal 비율이 13개 중 최저인 19.79% — [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)
- [1차] "Is Agentic Code Review Helpful?" (arXiv 2607.03316, 2026-07, Melbourne·Monash 대학): CodeRabbit 리뷰 코멘트 중 개발자가 명시적으로 답한 31,073건(PR 10,191개, 저장소 239개, 2023-09~2025-09). Accepted 36.4%, Discussed 7.3%, Rejected 56.3%. 수락률은 월 약 0.5%씩 상승 — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)
- [1차] "Go Home Copilot, You're Drunk" (arXiv 2607.21997, 2026-07): Copilot, Cursor, Codex, Devin, Claude가 남긴 리뷰 코멘트 54,791건(Python 저장소 342개). resolution rate가 에이전트마다 크게 다르고, 미해결의 주된 이유는 "틀린 제안"과 "의도된 설계". inline 코드 제안이 있으면 해결될 가능성이 가장 높고, 길고 복잡한 코멘트는 덜 반영된다. 초록에는 도구별 수치가 없다 — [arXiv 2607.21997](https://arxiv.org/abs/2607.21997)
- [1차] "Human-AI Synergy in Agentic Code Review" (arXiv 2603.15911, 2026-03, v3 2026-10): 300개 프로젝트의 리뷰 대화 278,790건. AI 에이전트의 제안은 사람의 제안보다 유의하게 덜 채택되고, 채택되지 않은 것의 절반 이상이 틀렸거나 개발자가 다른 방식으로 고친 것. 채택되면 사람 제안보다 복잡도와 코드 크기가 더 늘어난다 — [arXiv 2603.15911](https://arxiv.org/abs/2603.15911)
- [2차] 위 논문의 채택률 수치는 AI 16.6% 대 사람 56.5% — [검색 요약, arXiv 2603.15911](https://arxiv.org/html/2603.15911v1)
- [2차] Sun et al. (arXiv 2508.18771): AI 리뷰 GitHub Action 16종, 저장소 178개, 코멘트 22,000건 이상. hunk 단위로 코멘트하는 도구가 파일 단위 도구보다 실제 코드 변경으로 이어질 가능성이 높다 — [arXiv 2508.18771](https://arxiv.org/html/2508.18771v2)
- [1차] 실무자 병행 비교(dev.to, 2026-05-12, 작성자는 Sentry 직원이고 비교 대상에 Sentry Seer가 있음): PHP + React 백엔드 SaaS 저장소 하나에서 3.5주, 머지된 PR 146개, finding 679건. CodeRabbit 281건(PR당 3.4, false positive 2.3%), Greptile 120건(PR당 2.2, 반박된 것 0건), Cursor Bugbot 128건(PR당 2.6, false positive 4.8%), Sentry Seer 약 150건. 지적된 617개 위치 중 93.4%는 한 도구만 지적했고 네 도구가 모두 지적한 곳은 0 — [dev.to](https://dev.to/_vjk/best-ai-code-reviewer-in-2026-we-ran-4-in-parallel-for-3-weeks-146-prs-679-findings-1c0f)
- [1차] Django 프로젝트(2026-03-16)는 저장소의 자동 리뷰를 껐다. "automated and unreviewed content posted directly to pull requests or tickets is generally not helpful", 자동 리뷰가 "add noise and increase the review burden on maintainers". 글은 도구 이름을 밝히지 않는다 — [Django Forum](https://forum.djangoproject.com/t/disabled-automated-reviews-in-the-django-repo/44531)
- [2차] Angie Jones의 글: 자기 프로젝트에 Copilot code review를 켰더니 공동 메인테이너들이 너무 시끄럽고 대부분 가치가 낮다며 꺼 달라고 했고, 이후 지침 파일로 조정 — [dev.to](https://dev.to/techgirl1908/how-i-taught-github-copilot-code-review-to-think-like-a-maintainer-3l2c)
- [1차] GitHub changelog(2026-08-07): GitHub Code Quality가 더 이상 Copilot을 리뷰어로 자동 추가하지 않음. Copilot code review 자체는 바뀌지 않았다고 명시 — [GitHub changelog](https://github.blog/changelog/2026-08-07-github-code-quality-no-longer-adds-copilot-as-a-reviewer)

### Inferences
- 독립 학술 연구들의 방향은 일치한다: 공개 저장소에서 AI 리뷰 코멘트는 사람 코멘트보다 훨씬 덜 반영되고, 반영되지 않는 주된 이유는 틀린 지적과 프로젝트 맥락 부족이다.
- dev.to 병행 비교의 false positive 2~5%는 "개발자가 '해당 없음'이라고 답한 것"만 센 것이라 실제보다 낮게 나온다. 같은 CodeRabbit에 대해 학술 연구는 답글이 달린 코멘트의 56.3%가 거절됐다고 한다. 정의가 달라서 생긴 차이로 보이며, 한쪽이 틀렸다고 할 수는 없다.
- 네 도구의 지적이 93.4% 겹치지 않았다는 결과는, 각 도구가 서로 다른 부분집합을 잡는다는 뜻이고 recall 순위 하나로 도구를 고르기 어렵다는 근거다. 다만 저장소 하나의 결과다.

### Gaps
- 리뷰 도구를 팔지 않는 주체가 2026년에 여러 상용 도구를 통제된 조건으로 나란히 비교하고 사람이 채점한 연구는 찾지 못했다.
- 대형 오픈소스 프로젝트가 CodeRabbit을 이름을 들어 도입했다가 제거했다고 공식 발표한 2026년 사례는 찾지 못했다. Django 글은 도구명이 없다.
- Hacker News·Reddit 스레드 원문은 직접 확인하지 못했다. HN에서의 CodeRabbit 노이즈 불만은 경쟁사(DeepSource) 정리 글을 통한 2차 인용뿐이다 — [DeepSource resources](https://deepsource.com/resources/ai-code-review-tools)
- 개발자 설문(예: 신뢰도 조사)에서 리뷰 도구별 만족도를 비교한 자료는 찾지 못했다.

## 3. 노이즈에 대한 실무 보고와 수락률·해결률 데이터

### Takeaway
공개 저장소 기준으로 AI 리뷰 코멘트가 반영되는 비율은 측정 방식에 따라 약 17~78%로 넓게 퍼져 있고, 높은 수치는 모두 벤더가 자기 제품에 대해 발표한 것이다. 독립 연구에서 가장 큰 거절 사유는 false positive다.

### Cited Findings
- [1차] Cursor 발표(벤더, 2026-04-08), 공개 저장소에서 LLM judge가 "머지 시점까지 코멘트가 반영됐는가"를 판정한 resolution rate: Cursor Bugbot 78.13% (PR 50,310개), Greptile 63.49% (11,419), CodeRabbit 48.96% (33,487), GitHub Copilot 46.69% (24,336), Codex 45.07% (19,384), Gemini Code Assist 30.93% (21,031). 기간과 다른 제품의 설정은 미기재 — [Cursor blog](https://cursor.com/blog/bugbot-learning)
- [2차] Bugbot resolution rate 추이(벤더): 출시 때 52% → 2026-01 70% 이상 → 2026-02 76% → 2026-04 약 78% — [Cursor: building bugbot](https://cursor.com/blog/building-bugbot), [Cursor: bugbot autofix](https://cursor.com/blog/bugbot-autofix)
- [1차] CodeRabbit 거절 사유(독립, arXiv 2607.03316): 거절의 58.0%가 "invalid"(false positive 43.3%, 범위 밖 10.0%, 중복 4.7%), 42.0%가 코딩 관행과의 불일치(의도된 설계 23.7%, 개발자 선호 18.3%). 기능 결함 지적의 거절률 56.5%. 네이밍·시각 표현·테스트 제안은 수락률 60.0~87.5%이지만 드물다 — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)
- [1차] Anthropic 발표(벤더 내부 사용 수치, 2026-03-09): managed Code Review 도입 뒤 실질적 리뷰 코멘트를 받는 PR이 16% → 54%. 1,000줄 초과 PR의 84%에서 finding이 나오고 평균 7.5건, 50줄 미만 PR은 31%에서 평균 0.5건. 엔지니어가 틀렸다고 표시한 finding은 1% 미만. 리뷰당 평균 약 20분, 보통 $15~25 — [Claude blog](https://claude.com/blog/code-review)
- [1차] Martian offline의 precision(정답지와 일치하는 코멘트 비율): Devin 69.1%, Qodo Deep 67.1%, Cubic 61.5%, Bugbot 56.9%, Greptile 50.9%, Claude Code 46.3%, Copilot 38.5%, CodeRabbit 32.6% — [Unblocked benchmark page](https://getunblocked.com/benchmarks/code-review/index.md)
- [1차] Martian online(2026-07-30)의 precision(제안 중 개발자가 실제로 고친 비율): Greptile 76.2%, Devin 73.6%, Codex 73.3%, Cubic 72.6%, CodeRabbit 64.9% — [Greptile content library](https://www.greptile.com/content-library/greptile-martian-code-review-benchmark)
- [2차] 선행 연구 인용: 사람 코멘트는 60%가 반영되는데 CRA 코멘트는 0.9~19.2%(Gan et al. 2025). LLM 생성 코멘트의 약 60~70%가 미해결(Goldman et al.). 두 원 논문은 직접 확인하지 못함 — [arXiv 2604.03196](https://arxiv.org/html/2604.03196v1)
- [2차] 비교 기준선: Microsoft 2015년 연구에서 사람이 쓴 리뷰 코멘트 150만 건 중 약 1/3이 유용하지 않았다 — [Atlas scoreboard](https://laoujin.github.io/Atlas/research/2026-06-09-ai-assisted-code-review-in-2026-landscape-tools-evidence-and-limits/evaluation-rubrics-and-benchmarks/views/scoreboard.html)
- [2차] G2 리뷰: 소규모 팀이 CodeRabbit의 빈도를 낮춰도 피드백이 너무 많아 PR 리뷰의 노이즈가 됐다고 평가 — [G2](https://www.g2.com/products/coderabbit/reviews)
- [2차] 개인 블로그 테스트들의 CodeRabbit false positive 수치는 서로 맞지 않는다(PR당 3.2건, 2.3%, 27%. Copilot 35%). 방법이 불투명해 신뢰도가 낮다 — [dev.to 글 1](https://dev.to/jim_l_efc70c3a738e9f4baa7/i-tested-4-ai-code-review-tools-on-real-pull-requests-heres-what-they-actually-caught-4h3d), [dev.to 글 2](https://dev.to/hopkins_jesse_cdb68cfa22c/i-tested-8-ai-code-review-tools-in-2026-only-2-caught-real-bugs-2dig)

### Inferences
- Cursor의 resolution rate 표에서 CodeRabbit(49%), Copilot(47%), Codex(45%)는 서로 차이가 거의 없고 Bugbot만 크게 높다. 발표자가 Cursor이고, "반영되지 않음 = false positive"라는 해석도 Cursor의 것이라 순위는 조심해서 봐야 한다. 그래도 CodeRabbit의 49%는 독립 연구의 수락률 36.4%(답글이 달린 것만)와 크게 어긋나지 않는다.
- Anthropic의 "틀린 finding 1% 미만"은 자사 엔지니어가 자사 코드에서 표시한 비율이다. 외부에서 잰 Claude Code의 precision은 23%(Augment), 46.3%(Martian offline), 79%(Qodo)로 흩어져 있어, 이 1% 수치를 일반적인 precision으로 읽으면 안 된다. 구성이 서로 다를 가능성도 크다.
- 코멘트 양과 precision은 대체로 반대로 움직인다. PR당 코멘트가 가장 많은 CodeRabbit과 Copilot이 Martian offline에서 precision이 가장 낮다.

### Gaps
- 비공개(사내) 저장소에서 도구별 수락률을 독립적으로 잰 자료는 없다. 모든 대규모 데이터가 공개 저장소다.
- Copilot code review의 공식 addressed rate 절대값은 GitHub이 공개하지 않았다(앙상블 실험의 상대 변화만 공개).
- Qodo Merge, Graphite, Sourcery, Ellipsis, Devin Review의 실사용 수락률 데이터는 찾지 못했다(Devin은 Martian online precision 73.6%만 있음).
- 환각(존재하지 않는 코드·API를 근거로 한 지적)만 따로 센 도구별 수치는 없다. SWE-PRBench의 FABRICATED 비율은 모델 단위다.

## 4. 결함 유형별 강점과 Java/SQL 코드베이스 근거

### Takeaway
결함 유형별로 도구를 비교한 믿을 만한 공개 자료는 거의 없고, Java는 Keycloak 한 저장소(PR 10개)와 Macroscope의 한 줄이 전부다. SQL, 데이터 마이그레이션, 동시성 버그를 도구별로 잰 자료는 찾지 못했다.

### Cited Findings
- [1차] Java(Keycloak, 버그 10개, Greptile 벤더 벤치마크, 2025-07): Greptile 8, Cursor Bugbot 6, CodeRabbit 5, GitHub Copilot 4, Graphite 0 — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)
- [1차] Macroscope 벤치마크의 Java detection rate는 Macroscope 56%만 공개. 다른 도구의 Java 수치와 Java 표본 수는 없다. 다른 언어: Go에서 Macroscope 86%, JavaScript에서 CodeRabbit 59%, TypeScript에서 CodeRabbit과 Bugbot 36% — [Macroscope blog](https://hn.jakechampion.name/reader/https://blog.macroscope.com/blog/code-review-benchmark)
- [1차] Martian offline 세트에는 Keycloak(Java) 버그 25개가 들어 있지만, 내가 본 표에는 도구별 Java 분해가 없다. Unblocked는 자사만 모든 프로젝트에서 64% 이상이고 다른 도구는 적어도 한 프로젝트에서 60% 아래라고 주장 — [Unblocked benchmark page](https://getunblocked.com/benchmarks/code-review/index.md)
- [1차] Qodo 벤치마크 1.0의 언어에는 Java가 없다 — [dev.to (Qodo Research)](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)
- [1차] 심각도별(Greptile 벤더 벤치마크): critical 버그에서 Greptile과 Bugbot 58%, Copilot 50%, CodeRabbit 33%. Copilot은 low 87%, medium 78%로 가벼운 버그에서 더 강했다 — [Greptile benchmarks](https://www.greptile.com/benchmarks.md)
- [1차] CR-Bench(모델 단위): recall은 Performance Efficiency와 Reliability 결함에서 높고 Usability와 Functional Suitability에서 낮다. high severity가 low보다 recall이 높다. 메모리 버그는 모든 에이전트가 recall 0 — [arXiv 2603.11078](https://arxiv.org/html/2603.11078v1)
- [1차] SWE-PRBench(모델 단위): 난이도 유형은 Direct 232, Contextual 75, Latent 43개. diff 밖 맥락이 필요한 Contextual 유형의 탐지가 맥락을 더 주자 오히려 떨어졌다(Sonnet 4.6: 0.22 → 0.10) — [arXiv 2603.26130](https://arxiv.org/html/2603.26130v1)
- [1차] CodeRabbit 실사용(독립): 코멘트의 75.9%가 기능 관련, 24.1%가 evolvability 관련. 기능 지적은 "invalid"로 거절되는 비율이 더 높고(35.1% 대 25.1%), evolvability 지적은 관행 불일치로 거절되는 비율이 더 높다(31.6% 대 21.1%) — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)
- [1차] ReviewBench는 finding마다 심각도와 범주(Correctness, Security, Reliability, Maintainability, Testing 등)를 붙여 범주별로 볼 수 있게 했지만, 공지 글에는 범주별·언어별 결과가 없다 — [GitHub blog](https://github.blog/ai-and-ml/github-copilot/reviewbench-an-open-benchmark-for-ai-code-review/)
- [2차] 보안 전용으로는 DeepSource(벤더)의 CVE 165건 벤치마크가 있다 — [DeepSource blog](https://deepsource.com/blog/ai-code-review-benchmarks)

### Inferences
- Java에 대한 도구 간 비교 근거는 Keycloak PR 10개가 전부다. 버그 하나가 10%p이므로 CodeRabbit 5와 Copilot 4의 차이는 의미가 없다. Java(Spring, MyBatis)와 Oracle SQL 코드베이스에서 어느 도구가 낫다고 말할 공개 근거는 없다고 봐야 한다.
- 모든 주요 데이터셋이 Python·TypeScript·Go 중심의 웹 애플리케이션 저장소다. SQL 마이그레이션, 저장 프로시저, 매퍼 XML 같은 것은 표본에 거의 없을 것이다(직접 확인하지는 못함).
- Macroscope가 "self-contained runtime bug"만 골랐다는 점, Greptile이 PR당 버그 1개만 채점했다는 점을 보면, 여러 파일에 걸친 설계 문제나 아키텍처 위반은 현재 벤치마크가 거의 재지 못한다.

### Gaps
- 동시성, SQL·데이터 마이그레이션, cross-file·아키텍처 결함에 대한 도구별 수치: 찾지 못함.
- Java/SQL 전용 벤치마크: 찾지 못함. ReviewBench(19개 언어) 사이트에서 언어별로 볼 수 있을 가능성이 있으나 확인하지 못함.
- 보안 결함에 대해 여러 리뷰 봇을 독립적으로 비교한 자료: 찾지 못함.

## 5. 2026년 추세: 저장소를 탐색하는 "agentic" 리뷰어가 diff-only보다 측정상 나은가

### Takeaway
근거가 엇갈린다. 벤더 자료와 리더보드 상위권은 agentic·"deep" 모드가 recall을 올린다고 보여 주지만, 통제된 학술 실험 두 건은 맥락이나 반복 단계를 더하면 recall은 조금 오르거나 오히려 떨어지고 노이즈가 늘어난다고 보고한다. "agentic이 일반적으로 낫다"는 독립적 통제 실험은 찾지 못했다.

### Cited Findings
- [1차] SWE-PRBench(독립, 2026-03): diff만(config A) → 실행 맥락 추가(B) → 테스트 시그니처 추가(C)로 갈수록 8개 모델 모두 점수가 떨어졌다(Sonnet 4.6 composite 0.190 → 0.135 → 0.122). 저자는 attention dilution으로 해석. 단, 이는 맥락을 프롬프트에 미리 넣어 주는 방식이고 에이전트가 스스로 탐색하는 방식은 아니다 — [arXiv 2603.26130](https://arxiv.org/html/2603.26130v1)
- [1차] CR-Bench(Nutanix, 2026-03): Reflexion 에이전트는 single-shot보다 recall이 올랐지만(GPT-5.2: 27.01% → 32.76%) SNR이 떨어졌다(5.11 → 1.95). 작은 모델에서는 더 심하다(GPT-5-mini SNR 2.89 → 0.91). 두 에이전트 모두 PR diff와 설명만 본다 — [arXiv 2603.11078](https://arxiv.org/html/2603.11078v1)
- [1차] Qodo(벤더): Extended 모드는 precision 79%를 유지한 채 recall을 60% → 71%로 올렸다고 발표 — [dev.to (Qodo Research)](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)
- [1차] GitHub(벤더): 여러 모델 실행을 합친 앙상블 리뷰의 online A/B에서 recall +13.6%, precision +8.0%, 코멘트 양 +61% — [GitHub blog](https://github.blog/ai-and-ml/github-copilot/reviewbench-an-open-benchmark-for-ai-code-review/)
- [1차] Anthropic(벤더): managed Code Review는 여러 에이전트를 병렬로 돌리고 검증 단계에서 false positive를 거른 뒤 심각도로 정렬한다. PR 크기에 따라 에이전트 수를 조절한다. 리뷰당 약 20분, $15~25 — [Claude blog](https://claude.com/blog/code-review)
- [1차] 같은 Qodo 벤치마크에서 그 multi-agent 구성의 Claude Code Review는 recall 52%, precision 79% — [dev.to (Qodo Research)](https://dev.to/nnennandukwe/we-benchmarked-claudes-code-review-tool-heres-what-the-data-shows-35b9)
- [2차] Cursor(벤더)는 약 40번의 실험으로 Bugbot resolution rate를 52%에서 70% 이상으로 올렸다고 발표. 가장 큰 상승이 완전 agentic 구조로의 전환에서 왔다는 설명은 제3자 요약에서만 확인했다 — [Cursor: building bugbot](https://cursor.com/blog/building-bugbot), [Habr 요약](https://habr.com/ru/post/985670)
- [1차] Martian offline 상위 네 개(Unblocked Deep, Qodo Deep extended v2, Cubic v2, Augment)는 recall 64.6~68.4%, 하위권(Bugbot 46.8%, Claude Code 48.1%, Devin 41.1%)과 약 20%p 차이 — [Unblocked benchmark page](https://getunblocked.com/benchmarks/code-review/index.md)
- [1차] 독립 연구는 CodeRabbit 같은 agentic 리뷰의 핵심 한계로 프로젝트 맥락 부족을 든다. 다만 수락률은 25개월 동안 약 12.5% 올랐고 invalid 거절은 줄었다 — [alphaXiv 2607.03316](https://www.alphaxiv.org/abs/2607.03316)

### Inferences
- 2026년에 주요 제품은 사실상 모두 저장소 탐색이나 multi-agent 구조를 쓴다고 스스로 밝히고 있어서, "agentic 대 diff-only"를 제품 수준에서 가르는 비교 자체가 성립하기 어렵다. 남은 차이는 깊이(deep/extended 모드)와 검증 단계의 유무다.
- 일관되게 보이는 것은 trade-off다. 단계를 더하거나 모델을 여러 번 돌리면 recall이 오르고, 검증·필터 단계를 따로 두지 않으면 코멘트 양과 노이즈도 같이 오른다(CR-Bench, GitHub의 +61%). recall과 precision을 함께 올렸다는 주장(Qodo Extended, GitHub 앙상블)은 모두 벤더 자료다.
- Martian offline에서 Anthropic의 Claude Code(47.7 F2)와 Cursor Bugbot(48.6)이 하위권인 것은, 범용 에이전트를 리뷰에 쓰는 것과 리뷰 전용으로 조율한 파이프라인의 차이일 수 있다. 다만 평가된 버전과 구성이 불명확해 단정할 수 없다.

### Gaps
- 같은 모델로 "diff만 본 리뷰"와 "저장소를 탐색하고 코드를 실행한 리뷰"를 통제해 비교한 독립 실험은 찾지 못했다. SWE-PRBench는 정적 맥락 주입이고, CR-Bench의 Reflexion은 저장소 탐색이 없다.
- 코드를 실제로 실행하거나 테스트를 돌려 지적을 검증하는 리뷰어가 false positive를 얼마나 줄이는지에 대한 공개 수치는 벤더 주장 외에는 없다.
- 리뷰당 비용과 시간을 품질과 함께 잰 독립 비교는 없다. Anthropic의 $15~25와 20분은 자사 발표다.
