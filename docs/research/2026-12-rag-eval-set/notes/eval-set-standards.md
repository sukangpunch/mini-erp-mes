# RAG 검색 평가셋(gold set)의 표준 규격과 만드는 법

조사일: 2026-12-29. 1차 출처(논문 본문, 공식 문서, 데이터셋 카드)를 우선했다. 논문 PDF는 내려받아 본문에서 숫자를 직접 확인했다(BEIR, MultiHop-RAG, RGB). CRAG는 arXiv HTML 본문에서 확인했다.

## 1. 공개 벤치마크는 질문과 정답 표시를 어떻게 짜는가

### Takeaway
공개 벤치마크의 질문 수는 수백(RGB 600+400, Allganize 300)에서 수천(CRAG 4,409, MultiHop-RAG 2,556)까지다. 공통적으로 질문을 **유형 분류**(단순/조건/비교/집계/멀티홉/거짓 전제/답 없음)로 나누고 그 **비율을 공개**한다. 정답 표시는 대부분 이진(관련/무관)이고, 질문 하나에 관련 문서가 1개 남짓(MS MARCO 1.1, NQ 1.2)이다. 멀티홉 계열만 질문당 2~4개 증거를 요구한다.

### Cited Findings

**BEIR (2021)**
- 18개 공개 데이터셋, 10개 검색 시스템을 zero-shot으로 비교한다 — [BEIR arXiv:2104.08663](https://arxiv.org/abs/2104.08663)
- 표 1(본문)의 관련성 표시 방식과 질문당 관련 문서 수(Avg. D/Q): MS MARCO 이진·6,980 질문·코퍼스 8,841,823·1.1 / NQ 이진·3,452·2,681,468·1.2 / HotpotQA 이진·7,405·5,233,329·2.0 / FiQA-2018 이진·648·57,638·2.6 / SciFact 이진·300·5,183·1.1 / TREC-COVID 3단계·50·171,332·493.5 / NFCorpus 3단계·323·3,633·38.2 / ArguAna 이진·1,406·8,674·1.0 / Quora 이진·10,000·522,931·1.6 / DBPedia 3단계·400 / Touché-2020 3단계·49 — [BEIR 본문 PDF](https://arxiv.org/pdf/2104.08663)
- 대부분은 이진(관련/무관) 표시이고 일부만 세분된 등급 표시를 가진다 — [BEIR PDF](https://arxiv.org/pdf/2104.08663)
- MS MARCO는 "대부분의 질문에 관련 문서가 1개만 표시돼 있고 표시는 이진" — [BEIR PDF 부록](https://arxiv.org/pdf/2104.08663)
- HotpotQA의 Avg. D/Q가 정확히 2.0인 것은 질문마다 두 문단(bridge)이 필요한 멀티홉 구조 때문이다(표에서 읽은 숫자) — [BEIR PDF](https://arxiv.org/pdf/2104.08663)

**CRAG (Meta, 2024)**
- 4,409 QA 쌍(웹 질문 2,425 + KG 질문 1,984). 도메인: Finance 1,039, Sports 833, Music 624, Movie 1,125, Open 788 — [CRAG arXiv HTML](https://arxiv.org/html/2406.04744)
- 질문 유형 8종과 비율: Simple 1,205(27%), Simple w. Condition 689(16%), Set 403(9%), Comparison 536(12%), Aggregation 489(11%), Multi-hop 382(9%), Post-processing-heavy 180(4%), False Premise 525(12%) — [CRAG](https://arxiv.org/html/2406.04744)
- 시간에 따른 변화 정도(dynamism)로도 나눈다: Real-time 10%, Fast-changing 13%, Slow-changing 23%, Static 54%. KG 질문은 인기도로 head 661 / torso 658 / tail 665 — [CRAG](https://arxiv.org/html/2406.04744)
- 질문마다 웹 페이지 최대 5개(Task 1) 또는 50개(Task 3)를 함께 준다. 50개 전부의 웹 recall 추정 85%, 상위 5개 약 69% — [CRAG](https://arxiv.org/html/2406.04744)
- 채점: perfect 1, acceptable 0.5, missing 0, incorrect −1. 틀린 답(환각)을 "모름"보다 무겁게 깎는다. 거짓 전제 질문은 정답이 "invalid question"이고 정확히 그렇게 답해야 정답 처리 — [CRAG](https://arxiv.org/html/2406.04744)
- 분할: validation 30%, public test 30%, private 40% — [CRAG](https://arxiv.org/html/2406.04744)

**RGB (2023)**
- 네 능력을 각각의 시험대(testbed)로 나눈다: noise robustness, negative rejection, information integration, counterfactual robustness — [RGB arXiv:2309.01431](https://arxiv.org/abs/2309.01431)
- 만드는 법: 최신 뉴스로 ChatGPT가 사건·질문·답을 만들고, Google API로 페이지 10개를 받아 300토큰 조각으로 자른 뒤 dense 검색으로 상위 30개를 고르고, 답을 담은 조각을 positive, 아닌 조각을 negative로 나눈다 — [RGB PDF](https://arxiv.org/pdf/2309.01431)
- 크기: 기본 질문 600개 + 정보 통합용 200개 + 반사실용 200개, 영어와 중국어 반반 — [RGB PDF](https://arxiv.org/pdf/2309.01431)
- negative rejection 시험대는 외부 문서를 **전부 negative로** 채운다. 노이즈 비율은 0/0.2/0.4/0.6/0.8로 바꾼다. ChatGPT 정확도는 영어 96.33(0) → 76.00(0.8) — [RGB PDF](https://arxiv.org/pdf/2309.01431)
- 최고 거절률은 영어 45%, 중국어 43.33%에 그쳤다 — [RGB PDF](https://arxiv.org/pdf/2309.01431)

**MultiHop-RAG (2024)**
- 2,556 질문: Inference 816(31.92%), Comparison 856(33.49%), Temporal 583(22.81%), Null 301(11.78%). 약 88%가 답이 있는 질문 — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 질문당 필요한 증거 수: 0개(Null) 11.78%, 2개 42.18%, 3개 30.48%, 4개 15.56% — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 코퍼스: 뉴스 609건, 평균 2,046토큰(1,024토큰 이상만 남김). 기사에서 사실 문장을 뽑아 GPT-4로 주장(claim)으로 바꾸고, 다른 기사와 키워드가 겹치는 증거만 남겨 다리(bridge)로 멀티홉 질문을 만든다 — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 질문 첫 단어 분포: "does" 약 27%, "what" 약 15%, "which" 비슷, "who" 14% — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 최고 성적도 Hits@10 0.7467, Hits@4 0.6625(voyage-02 + bge-reranker-large) — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)

**TechQA (IBM, 2019)**
- 실제 IBM 개발자 포럼 사용자 질문. train 600 / dev 310 / evaluation 490, 코퍼스 Technote 801,998건 — [TechQA arXiv:1911.02984](https://arxiv.org/abs/1911.02984)

**Anthropic Contextual Retrieval (2024)**
- 지표는 1 − recall@20(상위 20개 조각에 관련 문서가 못 들어온 비율). 도메인: 코드베이스, 소설, ArXiv 논문, 과학 논문. 기준 실패율 5.7% → contextual embeddings 3.7%(−35%) → +contextual BM25 2.9%(−49%) → +rerank 1.9%(−67%). top-k 5·10·20을 시험해 20이 가장 좋았다 — [Anthropic](https://www.anthropic.com/news/contextual-retrieval)

**RAGAS 합성 평가셋**
- 현행(0.2+): 문서를 지식 그래프(노드 = 조각, 추출기로 개체 등 추출, 관계는 공유 개체의 Jaccard 유사도 등)로 만든 뒤, 시나리오(사용할 노드, 질문 길이 short/medium/long, 질문 말투 web search/chat 등, persona)를 조합해 query·reference contexts·reference answer를 만든다. 질문을 single-hop/multi-hop × specific/abstract로 나눈다 — [Ragas docs](https://docs.ragas.io/en/stable/concepts/test_data_generation/rag/)
- 옛 버전(v0.1.x): Evol-Instruct에서 착안해 simple 질문을 reasoning, conditioning, multi-context로 진화시킨다. 예제 분포 `{simple: 0.5, reasoning: 0.25, multi_context: 0.25}` — [Ragas v0.1.21 getting started](https://docs.ragas.io/en/v0.1.21/getstarted/testset_generation.html), [Ragas v0.1.21 concepts](https://docs.ragas.io/en/v0.1.21/concepts/testset_generation.html)

**Microsoft Azure Architecture Center(RAG 준비 단계)**
- 평가셋 한 줄의 구성: Query(실제 사용자가 낼 법한 질문), Context(그 질문을 다루는 문서의 실제 문장, **쪽 번호와 원문을 함께**), Answer — [Microsoft Learn: preparation phase](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)
- 합성 질문 절차: 평가용 일회성 청킹(실제 솔루션의 청킹 방식을 쓰지 말 것) → 조각마다 보통 질문 2개 생성 → **SME가 검증** — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)
- 문서가 다루지 않는 질문(unaddressed queries)도 모아, "모른다고 말한다" 또는 "모른다 + 찾을 곳 링크"를 기대 동작으로 정한다 — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)
- 문서 분류·형식마다 **최소 2개**의 시험 문서를 두고, 특정 분류를 과대·과소 대표하지 말 것. 실제 고객 질문(헬프데스크, FAQ, 티켓)이 있으면 그것을 먼저 쓸 것. 질문·답 묶음은 주기적으로 원문과 다시 대조할 것 — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)

### Inferences
- 공개 벤치마크 거의 모두가 "답 없음/거짓 전제" 몫을 따로 둔다: CRAG 12%(False Premise), MultiHop-RAG 11.78%(Null), RGB는 시험대 하나 전체. 대략 10~15%가 관행적 비율로 보인다.
- 정답 표시는 "질문 → 관련 문서 ID 목록(이진)"이 기본형이고 등급 표시는 TREC 계열에서만 흔하다. 작은 사내 평가셋은 이진 + 필요한 경우 "필수/보조" 구분 정도로 충분해 보인다.
- Microsoft가 "평가용 청킹을 실제 청킹과 다르게 하라"고 한 것은 gold를 청크 ID에 묶으면 청킹을 바꿀 때 gold가 깨진다는 문제와 같은 맥락이다. gold는 쪽·원문 문장 같은 청킹에 독립적인 위치로 적는 편이 안전하다.

### Gaps
- LangSmith, LlamaIndex의 평가 데이터셋 지침 원문은 이번에 직접 읽지 못했다(도구 호출 한도). OpenAI의 RAG 평가셋 지침도 확인하지 못했다.
- Natural Questions 원 논문의 long/short answer 표시 방식, MTEB 검색 과제의 세부 규격은 BEIR 표 외에는 직접 확인하지 않았다.
- TechQA의 답 없음 비율은 초록에 없어 확인하지 못했다.

## 2. 한국어 RAG 벤치마크

### Takeaway
한국어 RAG 평가셋으로 가장 구체적인 것은 Allganize의 300문항(5개 도메인 × 60, 근거 쪽 번호와 근거 형태 표시)이다. 이 평가셋은 정답을 **문서 파일명 + 쪽 번호** 단위로 적고, 근거가 문단/표/이미지 중 무엇인지 표시한다. 검색 전용으로는 Ko-StrategyQA(번역 멀티홉)와 AutoRAGRetrieval이 Korean MTEB 계열에서 쓰인다.

### Cited Findings
- Allganize RAG-Evaluation-Dataset-KO: 300문항, 도메인마다 60(finance 10개 PDF 301쪽, public 12개 258쪽, medical 20개 276쪽, law 12개 291쪽, commerce 9개 211쪽; 합 63개 PDF 약 1,337쪽) — [HF 데이터셋 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO)
- 근거 형태(문단/표/이미지): finance 30/10/20, public 40/15/5, medical 45/5/10, law 40/15/5, commerce 38/5/17 — [HF 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO)
- 칸: domain, question, target_answer, target_file_name, target_page_no, context_type. 질문은 "사용자가 물을 법한 것"을 문서 쪽에서 썼다 — [HF 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO)
- 채점: LLM 평가기 4개(유사도 2, MLflow 정답성 1, claude3-opus 기반 정답성 1)의 투표로 O/X. finance에서 사람 채점과 약 8% 불일치. 최고 0.847(254/300), 최저 0.157 — [HF 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO)
- Ko-StrategyQA: MTEB의 text-to-text 검색 과제, dev 9,843 샘플, 영어 StrategyQA 기반 — [mteb/Ko-StrategyQA](https://huggingface.co/datasets/mteb/Ko-StrategyQA/blob/main/README.md). DeepL로 번역한 한국어 멀티홉 평가셋 — [RAGchain docs](https://nomadamas.gitbook.io/ragchain-docs/ragchain-structure/benchmark/dataset-evaluator/ko-strategy-qa)
- KURE(고려대)의 한국어 MTEB 기반 평가는 Ko-StrategyQA, AutoRAGRetrieval, MIRACLRetrieval 등 8개 검색 과제를 쓴다 — [deepwiki: KURE](https://deepwiki.com/nlpai-lab/KURE)
- NanoMTEB-Korean의 AutoRAG 과제는 숫자, 제목, 정책 조건, 도메인 용어가 든 보고서형 조각에서 근거를 찾는 시험이며 **BM25에 유리**하다고 적혀 있다 — [NanoMTEB-Korean/autorag](https://hakari-bench-leaderboard.hf.space/docs/benchmark-tasks/NanoMTEB-Korean/autorag)
- AutoRAG의 qa.parquet 규격: qid, query, retrieval_gt, generation_gt 필수. retrieval_gt는 문서 ID의 2차원 리스트로, 지표가 and/or 조건을 지원한다(안쪽 리스트는 하나의 요구를 채우는 대안들). 1차원 리스트는 'and'로 해석. 모든 ID는 코퍼스의 doc_id에 있어야 한다 — [AutoRAG Dataset Format](https://marker-inc-korea.github.io/AutoRAG/data_creation/data_format.html)

### Inferences
- Allganize의 "파일명 + 쪽 번호" 표시는 청킹과 독립적인 gold 표기의 실례다. 법령처럼 구조가 있는 문서라면 "법령명 + 조·항"이 같은 역할을 할 수 있다.
- AutoRAG의 2차원 retrieval_gt(바깥 = AND, 안 = OR)는 "필수 증거 여러 개 + 각 증거의 대체 조각"을 표현하는 실무 규격으로 쓸 만하다.

### Gaps
- KorQuAD의 규격, 한국어 법률 QA 데이터셋, AI Hub의 제조 분야 QA 데이터셋은 이번 조사에서 1차 출처를 확인하지 못했다.
- AutoRAG의 한국어 평가셋 만들기 지침(권장 질문 수 등)은 공식 문서 주소(docs.auto-rag.com)가 응답하지 않아 확인하지 못했다.

## 3. 정답(gold) 표시: 단일/복수, 등급, 필수/보조, 청크 경계, 표시 단위

### Takeaway
표시 단위는 벤치마크마다 다르다(BEIR는 문서/문단, Allganize는 쪽, MultiHop-RAG는 증거 문장, Anthropic은 조각). 질문당 관련 문서는 대부분 1~2개이고, 등급 표시는 TREC 계열에만 있다. 가장 큰 함정은 **판정되지 않은 문서(hole)를 무관으로 치는 것**이다.

### Cited Findings
- BEIR 표 1: 이진 표시 데이터셋(MS MARCO, NQ, HotpotQA, FiQA, SciFact 등)과 3단계 표시 데이터셋(TREC-COVID, NFCorpus, DBPedia, Touché, Robust04, Signal-1M)이 섞여 있다 — [BEIR PDF](https://arxiv.org/pdf/2104.08663)
- 모든 (질문, 문서) 쌍을 사람이 판정할 수 없으므로, 기존 검색기로 후보 풀을 만들어 판정하고 **나머지는 무관으로 가정**한다. 이것이 선택 편향의 원인이다 — [BEIR §6](https://arxiv.org/pdf/2104.08663)
- TREC-COVID에서 상위 10개 중 판정되지 않은 비율(Hole@10): BM25 6.4%, docT5query 2.8%, ANCE 14.4%, TAS-B 31.8%, DPR 30.6%. 빈 판정 980쌍을 사람이 채우자 ANCE nDCG@10이 0.654 → 0.735, docT5query는 0.713 → 0.714 — [BEIR §6, 표 4](https://arxiv.org/pdf/2104.08663)
- MultiHop-RAG는 질문마다 증거 2~4개를 모두 정답으로 두고, Hit@K를 "증거 중 상위 K에 들어온 비율"로 정의한다(= 증거 단위 recall) — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- RGB는 "답을 담은 조각 = positive"로 정의해 자동으로 gold를 나눈다 — [RGB PDF](https://arxiv.org/pdf/2309.01431)
- Microsoft는 Context에 쪽과 원문을 함께 적으라고 한다 — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)
- AutoRAG는 2차원 리스트로 AND(필수 증거들)/OR(대체 조각들)를 표현한다 — [AutoRAG Dataset Format](https://marker-inc-korea.github.io/AutoRAG/data_creation/data_format.html)

### Inferences
- 작은 사내 평가셋에서는 "필수(required)" 증거와 "보조(supporting)" 증거를 나누고, 같은 내용이 두 조각에 걸치면(청크 경계) 둘을 OR로 묶는 AutoRAG식 표기가 경계 문제를 흡수한다.
- 검색 결과에 gold에 없는 조각이 올라오면 바로 오답으로 치지 말고, 사람이 보고 gold에 추가할지 정하는 절차(BEIR의 hole 채우기)를 두는 게 맞다. 특히 dense 검색을 평가할 때 그렇다.
- gold를 청크 ID로만 적으면 청킹을 바꿀 때마다 다시 표시해야 한다. 문서 ID + 위치(쪽, 조항, 문장)로 적고 평가 때 청크로 매핑하는 편이 낫다(Microsoft와 Allganize의 표기에서 추론).

### Gaps
- "primary/required vs supporting" 구분을 명시적 표준으로 정한 공개 벤치마크는 찾지 못했다(HotpotQA의 supporting facts가 가장 가까우나 원 논문을 이번에 직접 확인하지 않았다).

## 4. 작은 사내 평가셋의 크기와 구성, 질문 말투

### Takeaway
작은 평가셋의 "권장 질문 수"를 숫자로 제시한 1차 출처는 이번 조사에서 찾지 못했다. 대신 구성 원칙은 일관된다: 문서 분류·형식별로 고르게, 질문 유형을 표시하고 실제 사용 비율에 맞추며, 답 없음 질문을 포함하고, 사람(SME)이 검증한다. 단순 프롬프트로 만든 합성 질문은 약 95%가 단순 사실형으로 쏠린다.

### Cited Findings
- 단일 프롬프트로 Llama-3-70b가 만든 질문의 약 95%가 fact_single이었다. RAGAS의 simple·reasoning 진화도 fact_single이 과대 — ["Know Your RAG" arXiv:2411.19710](https://arxiv.org/html/2411.19710v1)
- 분류 체계: fact_single / summary / reasoning / unanswerable. 공개 데이터셋도 분포가 크게 다르다(NewsQA fact_single 83.0%, SQuAD2 68.2%, PubMedQA reasoning 53.9%, HotpotQA unanswerable 53.4%) — [Know Your RAG](https://arxiv.org/html/2411.19710v1)
- 라벨에 따라 최적 검색 설정이 다르고, 최고·최저 라벨 사이 상대 recall 차이는 4.8%(NaturalQ)~42%(NewsQA). reasoning 질문의 recall이 대체로 가장 낮다. 그래서 라벨 없는 합산 점수 하나에 의존하지 말고 라벨별로 보라고 권한다 — [Know Your RAG](https://arxiv.org/html/2411.19710v1)
- 권고: 평가셋의 라벨 비율을 실제 예상 사용에 맞출 것, 라벨별로 생성할 것, 필요한 것보다 많이 만들고 독립성·구체성·근거성으로 걸러낼 것 — [Know Your RAG](https://arxiv.org/html/2411.19710v1)
- Microsoft: 분류·형식마다 최소 2개 문서, 대표성 유지, 실제 사용자 질문 우선, SME 품질 관문 — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase)
- Allganize: 도메인별 같은 수(60)로 층화하고 근거 형태(문단/표/이미지)를 표시 — [HF 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO)
- 답 없음 비율 참고값: CRAG False Premise 12% — [CRAG](https://arxiv.org/html/2406.04744); MultiHop-RAG Null 11.78% — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 질문 말투: RAGAS는 질문 길이(short/medium/long)와 말투(web search/chat)를 시나리오 변수로 둔다 — [Ragas docs](https://docs.ragas.io/en/stable/concepts/test_data_generation/rag/). MultiHop-RAG는 의문사 분포를 공개한다 — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- 어휘 겹침 편향: 후보를 BM25 같은 어휘 검색으로 모아 만든 데이터셋은 어휘 일치가 없는 결과를 자동으로 무관 처리해 dense 검색에 불리하다 — [BEIR §6](https://arxiv.org/pdf/2104.08663). 한국어 AutoRAG 검색 과제도 BM25 유리로 표시돼 있다 — [NanoMTEB-Korean/autorag](https://hakari-bench-leaderboard.hf.space/docs/benchmark-tasks/NanoMTEB-Korean/autorag)

### Inferences
- 문서 문장을 그대로 베낀 질문은 어휘 검색(BM25)과 임베딩 모두의 점수를 부풀린다. 현장 말투(약어, 구어, 문서에 없는 표현)로 바꾼 질문을 일부러 섞고, "원문 그대로" 질문과 "바꿔 쓴" 질문의 점수를 나눠 보고하는 것이 BEIR 편향 분석의 취지에 맞다.
- 20~50문항 규모라면 유형별 칸이 5문항 남짓으로 작아 유형별 점수의 변동이 크다. 합산 점수와 함께 유형별 개수와 실패 사례를 같이 적는 것이 단일 점수 보고의 함정을 피하는 길이다(근거: Know Your RAG의 라벨별 차이).
- 답 없음 10~15%는 공개 벤치마크의 관행에서 나온 참고값이다. 검색 평가(Hit@k)에서는 답 없음 질문을 분모에서 빼고, 생성/거절 평가에서 따로 센다(MultiHop-RAG가 Null을 생성 품질 평가용이라고 밝힌 것과 일치).

### Gaps
- "20~50 / 50~100 / 100+ 문항" 같은 규모별 권장치를 제시한 공식 문서(LangSmith, LlamaIndex, OpenAI, Pinecone, Weaviate, Databricks)는 이번에 확인하지 못했다. 보고서에서 숫자를 쓸 경우 출처 없는 추정임을 밝혀야 한다.
- 문서 문장 그대로의 질문과 바꿔 쓴 질문의 점수 차이를 정량으로 잰 1차 자료는 찾지 못했다.

## 5. 검색 지표의 계산(Hit@k/Recall@k, MRR, nDCG)

### Takeaway
BEIR는 이진·등급 표시 모두에 쓸 수 있다는 이유로 nDCG@10 하나를 쓴다. 멀티홉·RAG 벤치마크는 Hit@K(증거 recall), MRR@K, MAP@K를 함께 쓴다. Anthropic은 recall@20의 실패율(1 − recall@20)을 쓴다.

### Cited Findings
- BEIR: Precision/Recall은 순위를 보지 않고, MRR·MAP은 이진 지표라 등급 표시를 평가하지 못한다. nDCG@k가 둘 다에 맞아 TREC 공식 도구(pytrec_eval)로 nDCG@10을 계산한다 — [BEIR §3.3](https://arxiv.org/pdf/2104.08663)
- MultiHop-RAG의 정의: MAP@K = 질문별 상위 K 평균 정밀도의 평균, MRR@K = 첫 관련 조각 순위의 역수 평균, Hit@K = 증거 중 상위 K 안에 들어온 비율 — [MultiHop-RAG PDF](https://arxiv.org/pdf/2401.15391)
- Anthropic: 1 − recall@20, 도메인 평균 — [Anthropic](https://www.anthropic.com/news/contextual-retrieval)
- AutoRAG: 2차원 retrieval_gt로 and/or 조건을 지원하는 지표 — [AutoRAG Dataset Format](https://marker-inc-korea.github.io/AutoRAG/data_creation/data_format.html)

### Inferences
- "Hit@k"라는 이름이 출처마다 뜻이 다르다. MultiHop-RAG의 Hit@K는 증거 비율(사실상 Recall@K)이고, 흔히 쓰는 Hit@k는 "관련 하나라도 상위 k에 있으면 1"이다. 기록에는 어느 정의인지 식으로 적어야 한다.
- gold가 질문당 1개면 Hit@k = Recall@k이고 MRR이 순위 정보를 보탠다. 증거가 여러 개(필수 AND)면 Recall@k(전부 들어왔는지)와 Hit@k(하나라도)를 나눠 보고하는 것이 맞다.

### Gaps
- LangSmith, LlamaIndex의 검색 평가기(hit_rate, mrr 등) 구현 정의는 이번에 원문으로 확인하지 못했다.

## 6. 흔한 함정

### Takeaway
1차 출처들이 공통으로 짚는 함정은 (1) 후보 풀·어휘 편향으로 생긴 판정 구멍, (2) 합성 질문의 유형 쏠림, (3) 합산 점수 하나만 보고, (4) 사람 검증 없이 LLM 생성·채점을 믿는 것이다.

### Cited Findings
- 판정 구멍과 어휘 편향: dense 검색기의 상위 10개 중 최대 31.8%가 판정되지 않은 문서였고, 채우면 점수가 크게 오른다 — [BEIR §6](https://arxiv.org/pdf/2104.08663)
- 합성 질문 쏠림: 단순 프롬프트로 약 95% fact_single — [Know Your RAG](https://arxiv.org/html/2411.19710v1)
- 단일 점수: 라벨별 최적 설정이 다르고 상대 recall 차이가 최대 42% — [Know Your RAG](https://arxiv.org/html/2411.19710v1)
- 사람 검증: Microsoft는 SME 검증을 필수 단계로 둔다 — [Microsoft Learn](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-preparation-phase). Allganize의 LLM 투표 채점도 사람과 약 8% 어긋났다 — [HF 카드](https://huggingface.co/datasets/allganize/RAG-Evaluation-Dataset-KO). CRAG 자동 채점은 사람과 F1 94.7%(ChatGPT)~98.9%(Llama 3) 일치 — [CRAG](https://arxiv.org/html/2406.04744)
- 지시 따르기 실패: RGB에서 정확 일치 거절률(Rej)과 ChatGPT 판정 거절률(Rej*)이 달라, 모델이 지정 문구를 엄격히 따르지 않음을 보였다 — [RGB PDF](https://arxiv.org/pdf/2309.01431)

### Inferences
- 같은 LLM이 질문을 만들고 답도 채점하면 그 모델의 말투·어휘에 맞춘 질문이 유리해질 수 있다(데이터 누수). 이를 정량으로 보인 1차 자료는 이번에 찾지 못했으므로 추론으로만 둔다.

### Gaps
- LLM 생성 질문의 데이터 누수를 정량화한 연구는 확인하지 못했다.
