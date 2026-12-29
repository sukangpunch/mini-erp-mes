# 제조 현장의 문서 검색 RAG와 문서 질의응답: 누가 무엇을 묻는가

표기 규칙: **[원문]**은 출처에 적힌 질문을 그대로 옮긴 것, **[요약]**은 출처의 설명을 풀어 쓴 것이다. 출처 제목은 원어 그대로 둔다. 조사일 2026-12-29.

## 1. 공개된 사례 연구: 누가 만들었고 어떤 문서를 넣었나

### Takeaway
실제 공장에 배포되어 사용 숫자까지 공개된 사례는 Bosch의 정비 챗봇(SuSi-RAG, 8개월, 10,664건)과 Georgia-Pacific의 운전원 챗봇(ChatGP) 정도다. 나머지는 벤더 마케팅이나 연구 시제품이다. 넣는 문서는 거의 같다. 정비 이력과 고장 기록, SOP·작업표준, 설비 매뉴얼, 트러블슈팅 표, 안전 법규다. 사출 성형에 특화된 공개 사례는 KAIST의 IM-Chat 하나이고, 한국 협력사(tier-1/2)가 RAG를 도입한 공개 사례는 찾지 못했다.

### Cited Findings

**Bosch, SuSi-RAG (정비, 실제 생산 라인, 독일)**
- Bosch Renningen 연구소와 Freie Universität Berlin 등이 만들었다. 한 생산 라인에서 8개월 넘게 돌았고 2026년 4월 기준으로 8,034개 세션에서 질문과 답 10,664건을 처리했다. 사용자가 529건에 표시를 했고, 그중 정비 전문가가 400건을 오답으로 확인했다(확인된 오류율 3.75%). 표시하지 않은 답은 검증하지 않았으므로 96.25%는 정확도의 상한이다. — [SuSi-RAG: A Hybrid Graph RAG for Equipment Maintenance (arXiv 2611.30588)](https://arxiv.org/pdf/2611.30588)
- 넣은 문서는 정비 이벤트 기록(정비 이력)과 정비 절차 지침이다. 지식 그래프의 노드는 정비 이벤트, 스테이션, 오류 코드, 고장 원인 등이다. 전문가가 정한 엔티티 가중치는 현상 설명 0.40, 부품 0.15, 오류 코드 0.15, 스테이션 0.10, 공정 0.10, 라인 0.10이다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- 같은 팀의 앞선 연구는 한 라인의 주요 스테이션 5곳에서 정비 이벤트 문서 49건을 모아 Graph RAG용 지식 그래프를 만들었다. — [Knowledge Graph Construction towards a Graph RAG-Enhanced Intelligent Maintenance Chatbot (CEUR-WS Vol-4064)](https://ceur-ws.org/Vol-4064/SKGi-paper3.pdf). FactoryLLM 논문의 관련 연구 요약에서 확인했다: [FactoryLLM (arXiv 2606.14119)](https://arxiv.org/html/2606.14119v1)
- 앞서 Bosch에 배포했던 벡터 RAG는 검색 정확도 61.5%, 생성 정확도 44.9%에 그쳤다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)

**Georgia-Pacific, ChatGP (펄프·제지, 미국, AWS Bedrock)**
- 운전원(machine operator)과 정비 기술자(maintenance technician)를 위한 "질문의 중앙 정보원"으로 만들었다. Amazon Bedrock 위의 Anthropic Claude를 쓰고, IoT 설비 데이터를 함께 써서 설비의 현재 상태, 최근 성능 추이, 가능한 원인을 언급한다. — [AWS case study: Georgia-Pacific Optimizes Operator Efficiency](https://aws.amazon.com/solutions/case-studies/georgia-pacific-optimizes-operator-efficiency-case-study)
- SAS 쪽 설명에 따르면 SOP, 트러블슈팅, 모델 출력, 경보, 예지 정비를 한 포털에 모은다. — [SAS Customer Story: Georgia-Pacific](https://www.sas.com/en_ae/customers/georgia-pacific.html)
- 배포 규모는 출처마다 다르다. ABI Research는 공장 100곳, ZenML 요약은 140곳 이상, SAS는 150곳 이상이라고 쓴다. — [ABI Research](https://www.abiresearch.com/market-research/insight/7784365-georgia-pacific-shows-how-ai-and-generativ?hsLang=en); [ZenML LLMOps DB](https://www.zenml.io/llmops-database/scaling-generative-ai-for-manufacturing-operations-with-rag-and-multi-model-architecture); [SAS](https://www.sas.com/en_ae/customers/georgia-pacific.html)
- 성과("트러블슈팅 시간을 몇 시간에서 몇 초로", "연간 수백만 달러 절감")는 벤더가 스스로 밝힌 추정치다. — [AWS case study](https://aws.amazon.com/solutions/case-studies/georgia-pacific-optimizes-operator-efficiency-case-study)

**세제 공장의 지식 공유 도구 (유럽 연구, 사용자 평가)**
- 넣은 문서는 공장 매뉴얼(설비 운전, 안전 절차, 품질 보증; PDF·Word·CSV), 운전원이 5-why로 쓴 문제 분석 보고서("yellow tag"), SOP, 단일 포인트 교육자료(SPL), IO 문서다. 야간에는 라인 하나를 운전원 한 명이 맡아 도움을 받기 어려워서 이 도구가 가장 쓸모 있다고 한다. 관리자 4명과 운전원 5명이 평가했다. — [Knowledge sharing in manufacturing using LLM-powered tools: user study and model benchmarking (arXiv 2401.05200)](https://arxiv.org/html/2401.05200v2), [Frontiers in AI 2024](https://pmc.ncbi.nlm.nih.gov/articles/PMC11004332/)

**KAIST IM-Chat (사출 성형, 한국)**
- KAIST 기계공학과 유승화 교수 연구실의 연구다. LLM, RAG, 도구 호출을 쓰는 다중 에이전트로, 작업자의 자연어 질문에 답하면서 필요하면 공정 조건을 추론하는 확산 모델을 부른다. 다국어를 지원해 외국인 작업자도 쓸 수 있다. 보도일은 2025-12-22이고 Journal of Manufacturing Systems에 실렸다. — [헬로티 기사](https://www.hellot.net/news/article.html?no=108408)
- 넣은 지식은 결함 유형별로 올리거나 내릴 공정 변수와 그 우선순위를 적은 **트러블슈팅 표**, 227쪽짜리 **제조 매뉴얼**, 인터넷 검색, 그리고 ABS 화장품 용기 캡 공장에서 6개월 동안 모은 데이터로 학습한 확산 모델이다. 데이터에는 환경값, 운전원이 입력하는 설정값 43개(실제로 운전원이 주로 조정하는 것은 10개), 비전 검사로 잡은 버(burr), 쇼트, 웰드라인이 들어 있다. — [IM-Chat (arXiv 2507.15268v2 PDF)](https://arxiv.org/pdf/2507.15268v2)
- 한국 사출 업계의 다국어 환경을 고려해 한국어, 영어, 베트남어, 태국어로 검증했다. 입력은 모두 영어로 번역한 뒤 처리한다. — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)

**사출 불량 진단 QA (중국)**
- LLM과 RAG로 사출 불량 진단 QA 시스템을 만들었다. 검색 전에 질문이 사출에 관한 것인지 텍스트 분류기로 가려서, 도메인 질문일 때만 지식베이스를 검색한다. 다루는 결함은 플래시, 쇼트, 은줄(silver streak) 등이다. 초록만 확인했다. — [Huang et al., A Knowledge-enhanced LLM Intelligent System for Injection-molding Defect Diagnosis (广东工业大学学报)](https://xbzrb.gdut.edu.cn/en/article/doi/10.12052/gdutxb)

**Siemens Industrial Copilot**
- 운전원, 서비스 기술자, 정비 엔지니어가 자연어로 설비 데이터를 묻고 오류 해결 안내를 받게 하는 것이 목표다. 설비 오류 코드를 자연어로 풀어 주고, 정비, 오류 처리, 교대 인수인계를 돕는다고 한다. 공개 자료는 대부분 마케팅 자료다. — [Siemens Industrial Copilot](https://www.siemens.com/global/en/products/services/industrial-copilot.html); [Siemens Insights: generative AI industrial copilot](https://www.siemens.com/en-us/company/insights/generative-ai-industrial-copilot/); [Microsoft Source EMEA: Siemens & thyssenkrupp](https://news.microsoft.com/source/emea/features/how-ai-is-helping-siemens-and-thyssenkrupp-bridge-skilling-gaps-in-manufacturing/)

**POSCO (한국 대기업)**
- 포스코홀딩스는 포스코와 함께 설비 전기 문서 3만 쪽 이상으로 벡터 DB를 만들고, 자체 RAG와 Gemini로 설비 전기 지식 검색 Q&A를 구축했다. — [CIO Korea: 포스코홀딩스 구글 제미나이 1.5 모델 기반 뉴스∙지식…](https://www.cio.com/article/3538228/%ed%8f%ac%ec%8a%a4%ec%bd%94%ed%99%80%eb%94%a9%ec%8a%a4-%ea%b5%ac%ea%b8%80-%ec%a0%9c%eb%af%b8%eb%82%98%ec%9d%b4-1-5-%eb%aa%a8%eb%8d%b8-%ea%b8%b0%eb%b0%98-%eb%89%b4%ec%8a%a4%e2%88%99%ec%a7%80%ec%8b%9d.html)
- 2026년 5월 "설비관리GPT 2.0"을 내놓았다. 설비 콘텐츠 5만 건 이상을 학습했고 정비와 설비 장애 대응에 쓴다. 광양제철소는 12만 5천 건을 더 넣을 계획이다. RAG를 쓰는지는 기사에 없다. — [아시아경제(영문): POSCO Introduces Facility Management GPT 2.0](https://www.asiae.co.kr/en/article/2026052111420897864)

**현대차그룹**
- 충돌시험 자료를 찾는 시간이 AI 도입 뒤 약 90% 줄었다고 보도됐다. 설계·시험 문서 검색 사례이고, 생산 현장 사례는 아니다. — [세계일보: 현대차, 생산 중단 시간 86%↓…충돌시험 분석 시간 90%↓](https://www.segye.com/view/20261130517701)

**안전 법규 챗봇 (미국 연구)**
- OSHA 29 CFR 1910(잠금·표지 1910.147, 지게차 1910.178, 방호장치 1910.211–219), OSHA 기술 문서, NIOSH 경보, OEM 매뉴얼(Bridgeport 밀링, Haas 선반, UR5e 협동로봇)을 넣었다. 대상은 운전원과 훈련생이다. — [A Multimodal Manufacturing Safety Chatbot (arXiv 2511.11847)](https://arxiv.org/html/2511.11847v1)

### Inferences
- 실제 배포에서 가장 많이 쓰이는 것은 **정비·트러블슈팅**이다. Bosch, Georgia-Pacific, POSCO, Siemens가 모두 정비와 설비 장애를 앞에 둔다. 단순 규정 검색보다 "이 증상이면 다음에 무엇을 하나"를 묻는 쪽이 중심이다.
- 사출 성형의 문서 지식은 결국 **결함 → 조정할 공정 변수와 우선순위** 표(트러블슈팅 표)와 **재료별 권장 조건**(매뉴얼)으로 모인다. IM-Chat과 중국 논문이 둘 다 이 구조를 쓴다.
- 한국 사출 현장에서는 외국인 작업자가 묻는 다국어 질문이 실제 요구로 언급된다(IM-Chat).

### Gaps
- 현대모비스, LG, 삼성, 한국 사출·조립 협력사가 생산 현장에 문서 RAG를 도입했다는 공개 사례는 찾지 못했다. 검색 결과는 POSCO와 대기업 동향뿐이었다.
- Georgia-Pacific의 AWS 블로그 본문은 가져오지 못해 실제 질문 예는 확인하지 못했다.
- Microsoft와 Google Cloud의 제조 RAG 사례는 이번 조사에서 1차 자료로 확인하지 못했다.

## 2. 실제로 어떤 질문을 하는가 (역할별)

### Takeaway
공개된 원문 질문은 대부분 논문의 평가셋 예시이고, 실제 사용 기록을 그대로 공개한 곳은 없다. 그래도 Bosch의 질문(익명화하고 줄임)은 실제 정비 상황에 가장 가깝다. 이 질문들에는 "스테이션 + 현상 + 이미 해 본 조치 + 오류 코드 + 그래서 다음은?"이라는 모양이 있다. 사출 질문은 "결함 X를 줄이려면 변수 Y를 어떻게?"와 "재료 Z의 권장 조건은?" 두 모양이 중심이다.

### Cited Findings

**정비 기술자 / 설비 엔지니어**
- [원문, 논문 표에서 "shortened"로 표시] "Station ST1 is experiencing continuous product welding scrap. Even after replacing the electrodes, the issue persists. What next?" — 복잡한 인과 사슬(C1)의 예. 전문가가 쓴 정답은 용접 위치 관찰 → 셔틀 위치와 실린더 점검 → 그리퍼 G1, G2 원인 확인 → 교체 후 센서 신호 감시다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- [원문, 줄임 표시] "Station ST2 reports continuous test failures; press cannot reset (timeout T1, error E1). How to handle?" — 여러 영역을 합쳐야 하는 질문(C2)의 예. 정답에는 비슷한 스테이션(ST3)과 비교해 설정 범위를 잡으라는 내용이 들어 있다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- [원문] "Station S1 alarmed, component C2: axis stopped. Crash. How to deal with it?" — 현장 말투(짧은 토막 문장, 주어 생략)가 그대로 드러난 예. 시스템은 여기서 스테이션, 현상, 공정, 부품, 오류 코드를 키-값으로 뽑는다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- [원문] "What should I do if the central turntable is overloaded?" (세제 공장 벤치마크) — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2)
- [원문] "At what temperature is relubrication necessary for the OKS 4220 grease?" (세제 공장 벤치마크, 사양값 질문) — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2)
- [요약] Siemens는 설비 오류 코드를 자연어로 풀어 달라는 요청을 대표 용도로 든다. — [Siemens Industrial Copilot](https://www.siemens.com/global/en/products/services/industrial-copilot.html)

**사출 운전원 / 공정 기술자 (IM-Chat 평가셋, 모두 원문)**
- "How should injection speed be adjusted to reduce burr defects?" / 한국어판: "버 결함을 줄이기 위해 사출속도는 어떻게 조정해야 하나요?" — 트러블슈팅 표에서만 답이 나오도록 만든 질문 — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- "What is the recommended Mold temperature range when the material is Acrylonitrile Butadiene Styrene (ABS)?" / 한국어판: "사출하려는 재료가 Acrylonitrile Butadiene Styrene (ABS)일 때, 권장되는 몰드 온도범위는 어떻게 되나요?" (정답: 40~60℃, 매뉴얼) — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- "…does the Injection pressure generated as a good condition in the Diffusion model fall within the allowed range for ABS according to the manual?" (매뉴얼의 ABS 허용 사출압 750~1500 kgf/㎠와 비교하는 질문) — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- "…assuming a short shot defect occurs under these conditions, tell me how the Injection speed should be set based on the reference table." — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- "일본의 주요 사출성형기 제조사는 어디인가요?" (일반 지식, 인터넷 검색 도구) — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- 기사에 실린 질문: "현재 공장 습도가 43.5%일 때 적정 사출 압력은?" — [헬로티](https://www.hellot.net/news/article.html?no=108408)
- 트러블슈팅 표로 미세조정용 질문을 만들 때는 결함 유형마다 10개씩 만들었다. 질문의 모양은 (a) 이 결함에 가장 중요한 변수는? (b) 단계별 조치 절차는? (c) 이 변수를 바꾸면 이 결함이 어떻게 줄어드나? 세 가지다. 매뉴얼 질문은 227쪽에서 LLM이 쪽마다 만들고 사람이 만든 것과 합쳐 1,000건을 만들었다. — [IM-Chat Supplementary Note 7](https://arxiv.org/pdf/2507.15268v2)

**안전 담당 / 운전원 (안전)**
- [원문] "What is a pinch hazard in robot operation?" — [arXiv 2511.11847](https://arxiv.org/html/2511.11847v1)
- [원문] "What are the external connection ports on the robot?" — [arXiv 2511.11847](https://arxiv.org/html/2511.11847v1)

**설비 통합·셋업 엔지니어 (여러 설비에 걸친 질문)**
- [원문, 논문에서 토막으로 인용] "I want to add side-mount lasers to my custom payload because the payload is tall." "Which physical port on the core do they connect to" / "what software parameter handles the data from these specific sensors?" — [FactoryLLM (arXiv 2606.14119)](https://arxiv.org/html/2606.14119v1)

**생산 관리자 / 계획 담당**
- [원문, Siemens 발표 자료] "Can you identify any bottlenecks in the production process?" — 문서 검색보다 데이터 분석에 가까운 질문이다. — [Siemens: Topic 2 Gen AI for Manufacturing (PDF)](https://assets.new.siemens.com/siemens/assets/api/uuid:ec4d7f55-4893-4a52-995b-6464132cdc20/Topic-2-Gen-AI-for-Manufacturing.pdf)

**현장 말투, 약어, 용어**
- 정비 기록은 도메인 은어, 약어, 틀린 문법, 들쭉날쭉한 서식 때문에 LLM이 다루기 어렵다(세제 공장 yellow tag, 항공 정비 기록). — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2); [FactoryLLM 관련 연구 요약(Getz & Tong 2025)](https://arxiv.org/html/2606.14119v1)
- IM-Chat 다국어 표에서 같은 결함을 영어 "burr", 한국어 "버 결함", 태국어 "เสี้ยน (burr)", 베트남어 "bavia"(답에서는 "flash")로 부른다. burr, flash, bavia, 바리가 같은 결함을 가리키는 동의어 문제가 실제 데이터에 나타난다. — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- 한국어 현장 용어: 미성형(쇼트), 바리(플래시), 은줄(실버 스트리크), 플로우마크, 싱크마크가 원인과 대책으로 정리되어 있다. 은줄은 게이트 근처면 수분이나 전단, 충전 끝이면 갇힌 공기를 의심한다는 식의 진단 규칙이 있다. 다만 출처의 상당수는 금형 업체의 마케팅 글이다. — [kidd.co.kr 기사(미성형 대책)](https://kidd.co.kr/news/245205); [zetarmold: silver streaks](https://zetarmold.com/ko/what-are-silver-streaks-in-injection-molding/); [nylonplastic: 사출 성형 결함](https://nylonplastic.com/ko/?p=4109)

### Inferences
- 평가셋에 넣을 실제 같은 질문은 문서 문장을 그대로 옮긴 것보다 **현장 말투**여야 한다. 주어를 빼고 토막으로 쓰며("axis stopped. Crash."), 설비·스테이션 ID와 오류 코드가 들어가고, "이미 X는 해 봤다"는 부정 조건이 붙는다. Bosch 사례에서 키워드 검색이 실패한 이유가 바로 이 부정 조건이었다(이미 해 본 전극 교체 문서를 다시 가져옴).
- 이 프로젝트(자동차 외장 사출+조립)에 옮기면, 질문의 모양은 대략 다음과 같다. 아래 예문은 출처에 없고 Claude가 지어낸 것이다. "3호기 은줄, 건조는 했음. 다음은?", "PP 범퍼 몰딩 금형 온도 권장 범위?", "E-123 알람 뜨고 리셋 안 됨", "끼임 위험 설비 잠금 절차".

### Gaps
- 실제 사용 기록에서 뽑은 원문 질문 목록(쿼리 로그)은 어느 배포 사례도 공개하지 않았다. Bosch도 질문을 "shortened"하고 ST1, E1처럼 익명화했다.
- 한국어 현장 말투(예: "바리 터짐", "쇼트 남", "웰드 심함")로 쓴 실제 질문은 공개 자료에서 찾지 못했다. 웰드라인의 한국어 정의와 대책 자료도 이번 검색으로는 확인하지 못했다.
- 생산 계획 담당자가 문서 검색에 무엇을 묻는지 보여 주는 자료는 찾지 못했다. 계획 쪽 질문은 문서보다 데이터 조회에 가깝다.

## 3. 질문 분류 체계와 빈도

### Takeaway
산업 문서 QA 연구가 쓰는 분류는 대개 다음 축의 조합이다. (1) 사실·사양 조회 (2) 절차 (3) 트러블슈팅·원인 추적(여러 단계) (4) 여러 문서·여러 설비를 엮는 질문 (5) 답할 수 없음·범위 밖. 실제 배포에서 질문 유형별 빈도를 공개한 곳은 없다.

### Cited Findings
- TechManualQA-700: 기술 매뉴얼 20권에서 만든 700쌍을 세 유형에 고르게 나눴다. General(사실 회상), Procedural(여러 단계 안내), Unanswerable(환각 저항)이다. 매뉴얼은 가전, 자동차, 전동공구다. — [Zenodo: TechManualQA-700](https://zenodo.org/records/17410809)
- Agri-Query: 농기계 매뉴얼 한 권으로 답할 수 있는 질문 54개와 답할 수 없는 질문 54개를 만들어 환각을 시험한다. — [Agri-Query (arXiv 2508.18093)](https://arxiv.org/html/2508.18093v2)
- Know Your RAG: 도메인에 상관없이 fact_single, summary, reasoning, unanswerable로 나눈다. — [Know Your RAG (arXiv 2411.19710)](https://arxiv.org/pdf/2411.19710)
- 세제 공장 벤치마크: Simple(본문에 분명히 적힌 사실 하나)과 Difficult(추론이 필요하거나 여러 부분으로 된 질문, 본문에 분명하지 않은 요소에 답이 달림)로 나눈다. — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2)
- 안전 챗봇: 설비별로 UR5 60문항, Haas 51문항, Bridgeport 42문항, 모두 153문항이다. 난이도는 easy(한 절로 답함)와 complex(여러 절이나 여러 문서를 합침)로 나누지만 개수는 밝히지 않았다. — [arXiv 2511.11847](https://arxiv.org/html/2511.11847v1)
- FactoryLLM: 30문항이 고장 진단, 설정 안내, 절차 지시를 다룬다. 모두 여러 설비에 걸치는 질문이라 문서 하나로는 답할 수 없다. — [FactoryLLM (arXiv 2606.14119)](https://arxiv.org/html/2606.14119v1)
- Bosch SuSi-RAG: 실제 정비 질문의 두 가지 어려움을 "복잡한 인과 사슬(C1)"과 "여러 영역의 종합(C2)"으로 정의한다. PoC 26문항은 스테이션 6곳에서 나온 센서, 통신, 모션, 기계, 나사 체결, 소프트웨어 고장을 다룬다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- IM-Chat: 도구(지식원)로 나눈다. 단일 도구 100문항은 트러블슈팅 표, 매뉴얼, 확산 모델, 일반 추론·인터넷을 25문항씩 다루고, 복합 60문항은 확산 모델에 표, 매뉴얼, 인터넷을 하나씩 붙여 20문항씩 다룬다. — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- ManuRAG: 제조 원리 QA 1,515쌍을 계산형, 객관식, 복습형 문제로 나눈다. 현장 질문이 아니라 교과서형 문제다. — [ManuRAG (arXiv 2601.15434)](https://arxiv.org/html/2601.15434v2)
- QA-TOOLBOX: 조립 공정 안내를 위한 질문과 답 20만 쌍 이상을 사양 문서와 시연 영상 내레이션에 근거해 만들었다. — [QA-TOOLBOX (arXiv 2412.02638)](https://arxiv.org/html/2412.02638v1)
- 범위 밖 처리: Bosch는 LLM이 먼저 질문이 정비 문제인지(True/False) 가리고, 중국의 사출 논문은 분류기로 사출 질문인지 가린 뒤에만 검색한다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588); [Huang et al.](https://xbzrb.gdut.edu.cn/en/article/doi/10.12052/gdutxb)

### Inferences
- 이 프로젝트의 평가셋 분류 후보: ① 사양·수치 조회(재료별 권장 온도, 법령의 수치 기준) ② 절차(금형 교체, 잠금·표지) ③ 결함 → 조치(트러블슈팅 표) ④ 여러 단계 원인 추적("X는 해 봤음, 다음은") ⑤ 여러 문서 종합(매뉴얼 범위와 공정값 비교, 법령과 사내 규정) ⑥ 답할 수 없음·범위 밖. ⑥은 TechManualQA와 Agri-Query처럼 비중을 따로 두는 것이 연구 관행이다.
- 실제 빈도 분포가 없으므로 유형별 비율은 근거로 내세울 수 없다. 균형 배분(TechManualQA)을 따르거나 정한 근거를 기록해야 한다.

### Gaps
- 실제 사용 기록에서 질문 유형별 빈도를 낸 자료는 찾지 못했다. Bosch는 10,664건이라는 양만 공개하고 유형별 분포는 공개하지 않았다.
- IBM TechQA의 분류는 이번에 확인하지 못했다.

## 4. 보고된 실패 유형

### Takeaway
실제 배포와 연구에서 공통으로 보고된 실패는 다섯 가지다. (1) 검색 정밀도 부족: 비슷한 주제의 다른 설비나 문서를 가져온다. (2) 이미 해 본 조치를 다시 권한다. (3) 지식 공백: 특정 라인·스테이션의 이력이 아직 들어오지 않았다. (4) 낡거나 구체적이지 않은 내용. (5) 은어·약어·지저분한 서식. "구판 문서를 가져왔다"나 "거의 같은 문서가 섞였다"를 수치로 보고한 1차 자료는 찾지 못했다.

### Cited Findings
- 여러 설비에 걸친 질문에서 주제는 비슷하지만 관련 없는 조각이 섞여 들어왔다. Context precision은 0.46~0.51, 0.20 아래인 질문이 6개, faithfulness가 0.50 아래인 질문이 7개였다. — [FactoryLLM (arXiv 2606.14119)](https://arxiv.org/html/2606.14119v1)
- 키워드 검색은 이미 해 보고 실패한 조치(전극 교체)의 문서를 가져온다. 인과 사슬(용접 불량 → 위치 어긋남 → 그리퍼 → 실린더)을 따라가지 못한다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- 운영 중 감시하는 두 지표가 있다. "Knowledge Gaps"는 이력이 아직 들어오지 않은 구역-라인-스테이션 조합이고, "Error Mapping Issues"는 지식 그래프에서 관련 과거 정비 사례를 찾지 못한 질문이다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- 범용 벡터 RAG(Azure AI Search + 재정렬)의 Top-1 검색 정확도는 61.5%(16/26), Top-3는 92.3%였다. 맞는 문서가 1위에 오지 않으면 현장 사용자의 부담이 커진다. — [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- 사용자 평가에서 나온 말(원문): 시스템이 도움이 되는 것은 "if it is updated and specific"(P9), 일부 질문은 "too specific to have a reliable answer"(P7), "faster and easier to ask an expert colleague working near me"(P8). 문제 이력에 없는 문제면 시간만 버린다는 우려(P3)와 부적절한 답이 안전을 위협할 수 있다는 경고(P1)도 나왔다. — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2)
- 원본 PDF(IO, SPL)를 열어 직접 확인하고 싶다는 요구(P3). 출처 링크의 필요성은 Bosch도 요구사항 R2(투명성: 답을 원문에 연결)로 둔다. — [arXiv 2401.05200](https://arxiv.org/html/2401.05200v2); [SuSi-RAG](https://arxiv.org/pdf/2611.30588)
- IM-Chat에서 GPT-3.5-turbo는 도구를 자주 잘못 골라 점수가 낮았다(검색원 선택 실패). — [IM-Chat](https://arxiv.org/pdf/2507.15268v2)
- 기술 어휘에서는 코사인 유사도 점수를 믿기 어렵다(통신 분야 RAGAS 연구, FactoryLLM이 인용). — [FactoryLLM](https://arxiv.org/html/2606.14119v1)
- 안전 챗봇의 최고 구성 정확도는 86.66%였고, Graph Eager는 0.50, Vanilla는 0.68이었다. — [arXiv 2511.11847](https://arxiv.org/html/2511.11847v1)

### Inferences
- "다른 설비의 매뉴얼을 가져옴"은 FactoryLLM의 "여러 설비 질문에서 비슷한 주제의 관련 없는 조각"과 Bosch가 스테이션·라인을 엔티티로 따로 둔 설계에서 간접적으로 드러난다. 평가셋에는 설비나 재료만 다르고 문장이 거의 같은 문서 쌍(예: 1호기와 2호기 매뉴얼, PP와 ABS 조건표)을 넣어 이 실패를 일부러 시험할 만하다.
- 법령과 사내 문서는 개정이 잦으므로, 구판과 신판을 같이 넣고 최신판을 인용하는지 보는 문항도 후보다. 다만 이것을 실제 배포의 실패로 보고한 1차 자료는 이번에 찾지 못했다. 근거는 사용자 발언("updated")뿐이다.

### Gaps
- 구판 문서 인용과 거의 같은 문서의 혼동을 수치로 보고한 제조 RAG 배포 사례는 찾지 못했다.
- Bosch의 오답 400건이 어떤 유형인지(검색 실패인지, 생성 실패인지)는 공개되지 않았다.
- 한국 기업 사례의 실패 보고는 찾지 못했다.
