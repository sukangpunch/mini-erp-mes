# 제조 AX·AI 에이전트 채용 공고와 ERP·MES 신입 개발자 기대 수준 (2023~2026)

조사일: 2026-11-24. 읽는 법은 다음과 같다.

- **[원문]**: 공고나 게시글 페이지를 직접 열어 확인한 것. 다만 페이지를 요약 도구로 읽었기 때문에 문장은 원문 그대로가 아니라 요약일 수 있다. 인용할 때는 URL에서 다시 확인해야 한다.
- **[검색요약]**: 검색 결과의 요약에서만 본 것. 페이지를 열지 못했거나 열었는데 본문이 잘린 경우다. 신뢰도가 낮다.
- **[의견]**: 개인(멘토, 현직자 표기 답변자)의 의견. 답변자의 소속 표기는 사이트가 보여 주는 것이고 검증되지 않았다.
- 공고 대부분은 게시일이 페이지에 없었다. "시기" 칸에는 조사일 기준 상태(진행 중, 마감)를 적었다.

## A-1. 어떤 회사가 제조 AI, 제조 AX, 산업용 AI 에이전트, ERP/MES에 붙는 LLM 기능 직무를 뽑는가

### Takeaway
원문을 확인한 공고 기준으로 제조 AI 전문 회사(인터엑스, 마키나락스, 비스텔리젼스 계열)와 대기업 지주사·계열사(서브원, 이름이 가려진 대기업 지주사)가 "AI Agent Engineer" 이름으로 뽑고 있고, 업무는 사내·고객사 시스템(ERP, MES, PLM, 레거시 DB)에 에이전트를 붙이는 일이다. 삼성SDS, 포스코DX, 현대오토에버, SK AX, 더존비즈온, 영림원, 업스테이지의 해당 직무 공고 원문은 이번 조사에서 확인하지 못했다.

### Cited Findings

원문을 확인한 공고 표 (7건):

| # | 회사 | 직무명 | 시기 | 대상 | 직무 내용 | 자격 요건 | 우대 사항 | 요구 기술 스택 | 구분 | 출처 |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 인터엑스 | [창원] AI Agent Engineer | 게시일 없음, 상시채용(2026-11 조회 시 진행 중) | 경력 3년 이상 | 제조업 표준 온톨로지 기반으로 플랜트·조선 특화 온톨로지와 지식그래프 구축, RAG+GraphRAG 하이브리드 검색 구현과 평가 기준에 따른 반복 측정, 고객사 레거시 DB 메타정보 정리와 Schema Linking을 하는 SQL Agent 개발, 문서 파서와 수집 파이프라인, 수요기업별 에이전트 개발, 현업 방문 동행 | Python·SQL 실무와 Git·Docker 경력 3년 이상, 관련 전공, LLM 에이전트를 서비스나 과제에 적용한 경험, (온톨로지·지식그래프 / Text-to-SQL / 비정형 문서 파싱 파이프라인 / REST API) 중 하나 이상, 에이전트 프레임워크 사용 경험(MCP, LangChain, LangGraph 등), 창원 상주 가능 | 없음 | Python, SQL, Git, Docker, MCP, LangChain, LangGraph | [원문] | [원티드 389513](https://www.wanted.co.kr/wd/389513) |
| 2 | 마키나락스 | AI Agent Application Engineer (도면 AI 제품 DrawX) | 게시일 없음, 마감(채용 완료 표시) | 경력 5년 이상(상단 표기). 자격 요건 본문은 "LLM/VLM 프로젝트 1년 이상, 석사 연구 기간 제외" | LangGraph 등을 쓴 에이전트 워크플로 설계·구현, 도면 이미지·기술 문서·DB를 다루는 LLM/VLM 시스템, 공통 도구·메모리 추상화, Vector DB·하이브리드 검색 설계 | LLM/VLM 프로젝트 1년 이상, 복잡한 업무 요구를 워크플로로 구현한 경험, 다양한 데이터 처리 경험, 직접 만든 에이전트 로직이 실제 제품에 탑재된 경험 | CAD(DWG, DXF) 파싱, 이미지 속 표·심볼 추출, 복잡한 문서용 RAG 설계, 기획부터 개발까지 주도한 경험 | LangGraph, Vector DB, Hybrid Search, PyTorch | [원문] | [데모데이 12618](https://demoday.co.kr/recruits/12618) |
| 3 | 마키나락스 | Forward Deployed Software Engineer | 게시일 없음, 마감 | 경력 2년 이상 "또는 그에 준하는 역량" | AI 모델과 에이전트를 쓰는 애플리케이션의 백엔드 구현, REST API와 DB 스키마 설계, Kubernetes 배포·운영 지원 | 관련 경력 2년 이상 또는 준하는 역량, LLM/VLM 서비스 개발에 관심, CS 기초와 Git, REST API·DB 설계, Docker/Kubernetes 적응력 | AI 에이전트 활용 경험, Python 숙련, 코드 리뷰 협업, OIDC/OAuth2와 Keycloak, CI/CD | Python, Golang, Kubernetes, Keycloak, GitHub/Gitea | [원문] | [리멤버 313591](https://career.rememberapp.co.kr/job/posting/313591) |
| 4 | 비스텔리젼스(미국 관계사 Aidentyx의 한국 사무소) | AI Agent Engineer | 게시일 없음, 마감 | 경력 5~10년(상단). 본문은 "Python 기반 백엔드·데이터·AI 개발 4년 이상 또는 준하는 역량" | 반도체와 제조업의 데이터 조회·분석을 수행하는 AI 에이전트 구축 | LLM/에이전트 애플리케이션 프로젝트 경험, LangGraph/LangChain 실무, 도구 호출·구조화된 출력·상태 관리 구현, REST API 연동과 예외 처리, FastAPI·Pydantic·비동기, 상용·오픈소스 LLM 사용, 고객사 보안 규정 준수 | 없음 | Python, C/C++, Java, LangGraph, LangChain, FastAPI, Vector DB, RDBMS, Linux/Windows | [원문] | [원티드 385886](https://www.wanted.co.kr/wd/385886) |
| 5 | 이름 비공개 "대기업 지주사"(헤드헌팅사 맨파워써치 게시) | AI Agent Engineer 경력채용 | 게시일 없음, 채용 시 마감 | 경력 10~20년 | 그룹 에이전트 플랫폼 핵심 엔진, 멀티 에이전트 오케스트레이션, MCP 서버 개발과 사내 시스템·DB·API 도구 연동, 자회사 에이전트 개발 지원 | LangChain/LangGraph 에이전트 실무, MCP 이해와 서버 구현 경험, RAG와 Vector DB, 엔터프라이즈 배포·운영, 사내 시스템(ERP, MES, PLM 등) 연동 개발 경험 | Agent Loop/Runtime/Middleware 실무, AI SaaS 운영 아키텍처와 비용·성능 최적화, 자율형 에이전트 이해, 공개 GitHub | LangChain, LangGraph, MCP, RAG, Vector DB | [원문] | [리멤버 322003](https://career.rememberapp.co.kr/job/posting/322003) |
| 6 | 서브원 (제조사는 아님. 구매 대행 업종. ERP 연계 에이전트 사례로 포함) | AI Agent Engineer | 마감 2026-11-30 | 경력 5~12년 | 현업 문제 분석부터 PoC, 배포, 운영까지. 사내 시스템(MCP, API, DB, ERP)과 지식(RAG, Vector DB)을 에이전트에 연계. 가드레일, 인증·인가, Human-in-the-loop 구현. Tracing, Monitoring, Evaluation 체계 도입 | Python 또는 TypeScript 백엔드, LLM API(OpenAI, Anthropic, Gemini) 서비스 개발, 에이전트 프레임워크나 SDK로 동작하는 에이전트 구현, Function Calling, RAG·임베딩·벡터 검색, 외부 시스템 연동 | 없음 | Python/TypeScript, MCP, RAG, Vector DB, LLM API | [원문] | [원티드 397964](https://www.wanted.co.kr/wd/397964) |
| 7 | 브레인크루 (제조 아님. 신입을 뽑는 에이전트 직무의 예로 포함) | Agent Engineer (Product Team) | 게시일 없음, 상시채용 | 신입 | 고객 요구를 에이전트 설계로 옮기고 실행 흐름·도구·상태·실패 처리를 설계. 품질·비용·지연을 관찰하고 개선. 실패 사례를 평가 기준과 테스트 케이스로 정리 | Python 기반 LLM 애플리케이션이나 에이전트를 설계·구현·운영한 경험, LangChain·LangGraph·DeepAgents로 멀티에이전트나 RAG를 구축한 경험(개인 프로젝트 포함), LangSmith·Langfuse로 트레이싱·평가·개선을 돌린 경험, 코딩 에이전트(Claude Code, Codex) 활용 | 없음 | Python, LangChain, LangGraph, DeepAgents, LangSmith, Langfuse | [원문] | [원티드 378558](https://www.wanted.co.kr/wd/378558) |

원문을 확인하지 못했거나 직무가 인접한 것:

- 인터엑스는 "데이터 수집부터 제조 특화 AI 모델, AI Agent, 피지컬 AI까지" 다루는 자율제조 기업으로 소개되고, 반도체 PCB 공정의 디지털 트윈과 AI 에이전트를 결합한 생산계획 최적화 직무 공고가 있다 [검색요약] — [원티드 인터엑스 공고 검색 결과 중 하나, 예: 377852](https://www.wanted.co.kr/wd/377852) (어느 공고인지 특정 못 함)
- 인터엑스 "AX PM_반도체 도메인(선임~본부장급)": 경력 5년 이상, 반도체 제조 현장이나 제조 IT 프로젝트 경험 5년 이상, 현장 요구와 숙련공 노하우를 AI 과제로 구체화. 개발 직무가 아니라 PM이다 [원문] — [원티드 395031](https://www.wanted.co.kr/wd/395031)
- 인터엑스 "2026년 전문연구요원 대규모 채용" 공고가 있다. 제목만 확인했고 직무와 요건은 본문이 잘려 확인 못 함 [검색요약] — [인디스워크 377690](https://inthiswork.com/?p=377690)
- 마키나락스 창원 AI 엔지니어링 리드: LLM, RAG, AI 에이전트 기반 산업용 애플리케이션 구축 경력과 제조 현장 AI 프로젝트 경험을 요구하는 10년 이상 팀장급 [검색요약] — [리멤버 320584](https://career.rememberapp.co.kr/job/posting/320584)
- 제조업 IT 시스템(MES, SCM, PLM, ERP, QMS) 개발·운영 경험과 RAG 구축 경험(문서 전처리, 임베딩, 검색 품질 평가)을 요구하는 공고, 경력 3~7년을 명시한 공고, "학사+1년 이상 또는 석사"를 요구하는 공고가 검색 요약에 나왔다. 어느 공고인지 특정하지 못했다 [검색요약] — 후보 URL: [원티드 327837](https://www.wanted.co.kr/wd/327837), [원티드 332017](https://www.wanted.co.kr/wd/332017), [원티드 363614](https://www.wanted.co.kr/wd/363614), [리멤버 289555](https://career.rememberapp.co.kr/job/posting/289555)
- LG CNS는 2025년 상반기 신입 공채에서 AI, 클라우드 아키텍처, 클라우드 AM, DX 엔지니어, ERP, 스마트 팩토리, 스마트 물류, 디지털 마케팅 8개 분야를 모집했다 [검색요약, 보도자료] — [LG 보도자료](https://www.lg.co.kr/media/release/28734), [한국경제 2025-03-13](https://www.hankyung.com/article/202503131253i)
- LG CNS는 2025년 하반기 신입 전형에 AI 코딩 테스트와 AI 기획 평가를 넣어 전 직무 공통으로 AI 활용 역량을 본다고 보도됐다. 같은 기사에서 삼성SDS, LG CNS, 포스코DX, CJ올리브네트웍스, 현대오토에버가 하반기 신입 채용을 진행 중이며 공통점은 "AI 네이티브" 인재 선발이라고 했다 [검색요약, 기사] — [다음 뉴스(매일경제)](https://v.daum.net/v/Hfpck2Ocy7)

### Inferences
- 직무명은 회사 종류와 관계없이 "AI Agent Engineer"로 모이고 있다. 제조 전문 회사는 고객사 현장 상주(창원)나 고객사 보안 규정 준수를 조건에 넣는다. 표의 1번과 4번에 근거한다.
- 대기업 IT 계열사는 신입을 "AI"나 "스마트 팩토리" 같은 넓은 분야로 뽑고, 에이전트 직무를 따로 떼어 신입으로 뽑는 공고는 이번 조사에서 보이지 않았다. 계열사 신입은 공채 분야로 들어간 뒤 배치되는 구조로 보인다(추정).

### Gaps
- 삼성SDS, 포스코DX, 현대오토에버, SK AX, 더존비즈온, 영림원소프트랩, 업스테이지의 제조 AI·에이전트 직무 공고 원문: 확인 못 함. 각 회사 채용 페이지를 직접 열지 못했다.
- 사람인, 잡코리아의 공고 원문: 확인 못 함. 검색 결과에 목록 페이지만 나왔다.
- 공고 게시일: 원티드, 리멤버 페이지에 표시되지 않아 대부분 확인 못 함.
- 2023~2024년 공고: 확인 못 함. 확인한 공고는 조사일(2026-11) 기준 진행 중이거나 최근 마감된 것이어서 2025~2026년 것으로 보이지만 게시 연도를 특정할 수 없다.

## A-2. 요구 기술 스택이 몇 개의 공고에 나오는가

### Takeaway
원문을 확인한 7건 기준으로 LangGraph, RAG, Python이 각 5건으로 가장 많고 LangChain과 Vector DB가 4건, MCP가 3건이다. AWS Bedrock이나 Azure OpenAI를 이름으로 적은 공고와 Spring을 적은 공고는 0건이다. 표본이 7건이고 그중 2건은 제조 회사가 아니므로 비율로 일반화하면 안 된다.

### Cited Findings

집계 대상은 A-1 표의 1~7번이다. 자격 요건, 우대 사항, 직무 내용, 기술 스택 칸 어디든 이름이 나오면 셌다.

| 항목 | 나온 공고 수 (7건 중) | 해당 공고 번호 | 비고 |
|---|---|---|---|
| Python | 5 | 1, 3, 4, 6, 7 | 6번은 "Python 또는 TypeScript". 3번은 우대와 스택 칸 |
| LangGraph | 5 | 1, 2, 4, 5, 7 | |
| RAG | 5 | 1, 2, 5, 6, 7 | 1번은 GraphRAG 포함 |
| LangChain | 4 | 1, 4, 5, 7 | |
| 벡터 DB | 4 | 2, 4, 5, 6 | |
| MCP | 3 | 1, 5, 6 | 5번은 "MCP 서버 구현 경험"을 자격 요건으로 둠 |
| 에이전트·검색 평가 | 3 | 1, 6, 7 | 1번 "평가 기준에 따라 반복 측정", 6번 "Evaluation 체계", 7번 "실패 사례를 평가 기준과 테스트 케이스로 정리" |
| LLM 관측 (Langfuse, LangSmith 이름 명시) | 1 | 7 | 6번은 도구 이름 없이 "Tracing, Monitoring"만 적음 |
| FastAPI | 1 | 4 | Pydantic, 비동기 처리와 함께 |
| Java 병행 | 1 | 4 | 스택 칸에 "Python, C/C++, Java". Spring은 0건 |
| AWS Bedrock / Azure OpenAI | 0 | 없음 | 6번은 "OpenAI, Anthropic, Google Gemini 등 LLM API", 5번은 "AI SaaS(Claude, ChatGPT 등)"라고만 적음 |
| 제조 도메인 지식 또는 제조·업무 시스템 연동 | 5 | 1, 2, 4, 5, 6 | 1번 제조 온톨로지와 고객사 레거시 DB, 2번 CAD 도면(우대), 4번 반도체·제조 데이터, 5번 ERP·MES·PLM 연동 경험(자격 요건), 6번 ERP 연계 |
| SQL / RDBMS / DB 설계 | 3 | 1, 3, 4 | 1번 "Python, SQL 실무"와 Text-to-SQL, 3번 DB 스키마 설계, 4번 RDBMS |
| Human-in-the-loop, 인증·인가, 가드레일 | 1 | 6 | |
| Docker / Kubernetes | 2 | 1, 3 | |

출처는 A-1 표와 같다: [1](https://www.wanted.co.kr/wd/389513), [2](https://demoday.co.kr/recruits/12618), [3](https://career.rememberapp.co.kr/job/posting/313591), [4](https://www.wanted.co.kr/wd/385886), [5](https://career.rememberapp.co.kr/job/posting/322003), [6](https://www.wanted.co.kr/wd/397964), [7](https://www.wanted.co.kr/wd/378558)

### Inferences
- 클라우드 LLM 서비스 이름(Bedrock, Azure OpenAI)은 공고에서 요구 조건으로 쓰이지 않는다. 공고는 프레임워크(LangGraph, LangChain)와 패턴(RAG, 도구 호출, MCP)을 적는다.
- 제조 맥락의 에이전트 공고에서 반복되는 과제는 "기존 업무 시스템과 DB에 에이전트를 안전하게 붙이는 것"이다. 1번의 SQL Agent와 Schema Linking, 5번의 MCP 서버와 ERP·MES·PLM 연동, 6번의 인증·인가와 Human-in-the-loop가 같은 방향이다.
- Java/Spring과 Python을 함께 요구하는 공고는 거의 없다. 에이전트 직무는 Python 쪽, ERP·MES 개발 직무는 Java나 C# 쪽으로 공고가 나뉘어 있다(B-4 참조).

### Gaps
- 표본이 7건이라 "몇 %의 공고가 요구한다"는 식의 수치는 낼 수 없다.
- 요약 도구로 읽었기 때문에 공고 본문에 있지만 요약에서 빠진 기술 이름이 있을 수 있다. 0건으로 적은 항목(Bedrock, Azure OpenAI, Spring)은 "요약에 나오지 않았다"는 뜻이다.

## A-3. 이런 직무에서 신입이나 주니어를 실제로 뽑는가

### Takeaway
제조 맥락의 에이전트 공고 중 신입을 명시한 것은 찾지 못했다. 확인한 것 중 가장 낮은 요건은 마키나락스의 "2년 이상 또는 그에 준하는 역량"과 인터엑스의 "3년 이상"이고, 나머지는 5년 이상이다. 신입을 명시한 에이전트 공고는 제조가 아닌 회사(브레인크루) 1건이었고 개인 프로젝트를 경험으로 인정한다고 적었다.

### Cited Findings
- 인터엑스 창원 AI Agent Engineer는 경력 3년 이상 [원문] — [원티드 389513](https://www.wanted.co.kr/wd/389513)
- 마키나락스 Forward Deployed Software Engineer는 "2년 이상의 관련 경력 또는 그에 준하는 역량" [원문] — [리멤버 313591](https://career.rememberapp.co.kr/job/posting/313591)
- 마키나락스 AI Agent Application Engineer는 상단 표기 5년 이상, 본문 요건은 LLM/VLM 프로젝트 1년 이상(석사 연구 기간 제외) [원문] — [데모데이 12618](https://demoday.co.kr/recruits/12618)
- 비스텔리젼스(Aidentyx)는 5~10년, 서브원은 5~12년, 대기업 지주사는 10~20년 [원문] — [원티드 385886](https://www.wanted.co.kr/wd/385886), [원티드 397964](https://www.wanted.co.kr/wd/397964), [리멤버 322003](https://career.rememberapp.co.kr/job/posting/322003)
- 브레인크루 Agent Engineer는 대상이 "신입"이고, 멀티에이전트나 RAG 구축 경험에 "개인 프로젝트 포함"이라고 적었으며 LangSmith·Langfuse로 트레이싱·평가·개선을 돌린 경험을 요구한다 [원문] — [원티드 378558](https://www.wanted.co.kr/wd/378558)
- 인터엑스는 2026년 전문연구요원을 "대규모"로 채용한다는 공고를 냈다. 내용은 확인 못 함 [검색요약] — [인디스워크 377690](https://inthiswork.com/?p=377690)
- LG CNS는 신입 공채에 AI와 스마트 팩토리 분야를 두고 있다 [검색요약] — [LG 보도자료](https://www.lg.co.kr/media/release/28734)

### Inferences
- 제조 AI 전문 회사의 에이전트 직무는 사실상 경력 채용이다. 신입이 들어가는 길은 (1) 대기업 IT 계열사 공채의 AI·스마트팩토리 분야, (2) 전문연구요원(석사 이상이 대상인 제도이므로 학사 신입에게는 해당하지 않을 가능성이 크다. 이 부분은 제도에 대한 일반 지식에 따른 추정이고 공고에서 확인한 것이 아니다), (3) "그에 준하는 역량"을 문구로 둔 공고에 프로젝트로 지원하는 것, 이 세 가지로 보인다.
- 신입을 받는 에이전트 공고가 요구한 것은 프레임워크 사용 여부보다 트레이싱·평가·개선을 돌려 본 경험과 실패 처리 설계였다. 표본이 1건이므로 경향이라고 말할 수는 없다.

### Gaps
- 제조 AI 직무의 신입·경력 채용 비율을 낸 조사 자료: 찾지 못함.
- 전문연구요원 공고의 대상 학위와 직무: 확인 못 함.

## B-1. ERP, MES 신입 개발자가 입사 후 실제로 하는 일

### Takeaway
Q&A 사이트의 현직자 표기 답변들은 한결같이 신입이 화면 수정, 이력 조회, 로그 확인·분석, 인터페이스 테스트, 기존 시스템 유지보수와 데이터 정합성 검증부터 시작한다고 말한다. 대기업 계열 MES 운영(SM)은 모니터링, 서비스 요청 처리, 장애 처리가 주 업무라는 답변이 있다. 모두 개인 의견이고, 현직자가 쓴 블로그 회고는 찾지 못했다.

### Cited Findings
- 신입은 "화면 수정, 로그 확인, 간단한 개발"을 주로 맡고, 문제 발생 시 추적이 가능한지를 중요하게 본다 [의견, 2026-05] — [코멘토 627057](https://comento.kr/job-questions/%EB%AA%A8%EB%93%A0%ED%9A%8C%EC%82%AC/%EB%AA%A8%EB%93%A0%EC%A7%81%EB%AC%B4/mes_%EC%A7%81%EB%AC%B4%EC%97%90%20%EB%8C%80%ED%95%B4%20%EA%B6%81%EA%B8%88%ED%95%9C%20%EC%A0%90%EC%9D%B4%20%EC%9E%88%EC%8A%B5%EB%8B%88%EB%8B%A4-627057)
- 신입은 화면 개발, 이력 조회, 알람 로직 수정, 인터페이스 테스트부터 시작하고 점차 설비 연동과 공정 로직으로 넓어진다. 설비 상태값과 생산 이력을 이벤트 기반으로 수집해 DB와 메시지 큐로 처리하는 구조가 많다 [의견, 2026-05] — [코멘토 627057](https://comento.kr/job-questions/%EB%AA%A8%EB%93%A0%ED%9A%8C%EC%82%AC/%EB%AA%A8%EB%93%A0%EC%A7%81%EB%AC%B4/mes_%EC%A7%81%EB%AC%B4%EC%97%90%20%EB%8C%80%ED%95%B4%20%EA%B6%81%EA%B8%88%ED%95%9C%20%EC%A0%90%EC%9D%B4%20%EC%9E%88%EC%8A%B5%EB%8B%88%EB%8B%A4-627057)
- 신입은 기존 시스템 유지보수나 데이터 정합성 검증부터 시작해 점차 핵심 로직 개발에 참여한다(삼성전자 소속 표기 답변자) [의견, 2026-05] — 같은 글
- 신입은 화면 개발, API 개발, 데이터 연동, 유지보수부터 투입된다. 설비 가동·정지·알람 이벤트는 메시지 큐나 DB 트리거로 처리한다(현대트랜시스 소속 표기 답변자) [의견, 2026-05] — 같은 글
- 설비 모니터링 화면, 알람, 생산 이력 추적 기능의 비중이 크다. PLC와 SCADA는 직접 제어 로직을 짜기보다 통신 구조, 태그 개념, OPC·Modbus 같은 연동 방식을 이해하는 수준이 필요하다 [의견, 2026-05] — 같은 글
- LG CNS 스마트팩토리 직무에 관한 답변: 업무 성격이 SM이므로 "시스템 모니터링 및 예방 업무, 서비스 요청서 처리 업무, 장애 처리 업무를 주로" 하고, 유닉스·리눅스·윈도우 서버와 WAS, DB 지식이 필요하다(두산에너빌리티 소속 표기 답변자. LG CNS 재직자가 아님) [의견, 2024-12] — [코멘토 571297](https://comento.kr/job-questions/lgcns/모든직무/lg_cns_스마트팩토리_직무_윈폼_wpf_aspnet_core-571297)
- 현대오토에버 MES 직무에 관한 답변: MES는 제조업 전산의 최전방이고 장애가 나면 설비가 멈추므로 안정적 운영이 최우선 가치일 수 있다(현대오토에버 소속 표기 답변자). "MES 시스템을 관리하고 유지보수 할 확률이 높습니다"(한전KDN 소속 표기 답변자) [의견, 2020년 자료이므로 참고용] — [코멘토 189223](https://comento.kr/job-questions/%ED%98%84%EB%8C%80%EC%98%A4%ED%86%A0%EC%97%90%EB%B2%84/it%EC%8B%9C%EC%8A%A4%ED%85%9C/mes_it%EC%8B%9C%EC%8A%A4%ED%85%9C-189223)
- 중소 MES 공고 예: 티지나래 "MES 개발"은 주요 업무가 "시스템(MES, ERP) 유지보수 및 최적화 작업", "연동프로그램 유지보수 및 개선"이다(경력 2~7년 대상) [원문, 2025-07 마감] — [점핏 51238847](https://jumpit.saramin.co.kr/position/51238847)

### Inferences
- 신입의 첫 업무는 새 기능 개발이 아니라 운영 중인 시스템을 읽고 고치는 일이다. 로그를 따라가 원인을 찾는 일과 데이터가 맞는지 대조하는 일이 초기에 맡는 일로 반복해 언급된다.
- 쿼리 작성과 튜닝, 프로시저 작성, 문서 작성의 비중을 직접 서술한 자료는 얻지 못했다. "이력 조회", "데이터 정합성 검증"이 SQL 작업이라는 것은 추정이다.

### Gaps
- 현직자의 블로그 회고(velog, tistory, brunch): MES·ERP 신입에 해당하는 글을 찾지 못함.
- 한국네트웍스 "MES 시스템 운영" 직무 인터뷰: 제목만 확인, 본문 확인 못 함 — [인디스워크 150394](https://inthiswork.com/archives/150394)
- 잡플래닛, 블라인드, OKKY, 커리어리의 글: 확인 못 함(검색 결과에 나오지 않음).
- 현장 대응(공장 출장, 야간 장애 호출)의 빈도: 확인 못 함.

## B-2. 회사가 신입에게 기대하는 수준과 면접에서 묻는 것

### Takeaway
ERP·MES 직무의 실제 면접 질문을 담은 자료는 찾지 못했다. 확인한 것은 멘토 답변 수준이며, 신입에게는 도메인 지식보다 CS 기초와 기술 역량을 본다는 의견이 다수이고, 프로젝트에 대해 꼬리질문이 3~4개 이어진다는 의견이 있다.

### Cited Findings
- "도메인 지식은 경력직에게 중요하고, 신입에게는 탄탄한 CS 지식과 기술 역량이 중요하다"(BNK시스템 자바 개발자 표기) [의견, 2026-06] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)
- 도메인은 생산 관리 용어를 이해하는 수준이면 충분하다는 의견과, AI 활용이 늘면서 도메인 지식의 중요성이 커졌다는 의견이 같은 글에 함께 있다 [의견, 2026-05~06] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)
- 프로젝트에 대해 꼬리질문이 3~4개 정도 이어질 수 있으니 대비하라(카카오 자바 개발자 표기) [의견, 2026-06] — 같은 글
- MES 직무에서 중요한 사고방식으로 안정성, 예외 처리, 로그 관리, 장애 원인을 빠르게 파악하는 것, 공장 전체 흐름을 끊기지 않게 유지하는 시스템 관점이 꼽혔다 [의견, 2026-05] — [코멘토 627057](https://comento.kr/job-questions/%EB%AA%A8%EB%93%A0%ED%9A%8C%EC%82%AC/%EB%AA%A8%EB%93%A0%EC%A7%81%EB%AC%B4/mes_%EC%A7%81%EB%AC%B4%EC%97%90%20%EB%8C%80%ED%95%B4%20%EA%B6%81%EA%B8%88%ED%95%9C%20%EC%A0%90%EC%9D%B4%20%EC%9E%88%EC%8A%B5%EB%8B%88%EB%8B%A4-627057)
- 현대오토에버 MES 직무에 필요한 역량으로 자재·생산관리에 대한 이해와 프로그래밍 역량, 유사 시스템 구축 경험이 언급됐다 [의견, 2020년 자료이므로 참고용] — [코멘토 189223](https://comento.kr/job-questions/%ED%98%84%EB%8C%80%EC%98%A4%ED%86%A0%EC%97%90%EB%B2%84/it%EC%8B%9C%EC%8A%A4%ED%85%9C/mes_it%EC%8B%9C%EC%8A%A4%ED%85%9C-189223)
- 한 MES 공고는 전형에서 "본인이 쓴 자소서의 프로젝트 경험 및 MES 기초 개념에 대한 면접 평가"를 한다고 적었다. 어느 공고인지 특정 못 함 [검색요약] — 후보: [캐치 576512](https://www.catch.co.kr/NCS/RecruitInfoDetails/576512)
- 일반 SQL 면접 자료는 DELETE·TRUNCATE·DROP의 차이, 정규화, 서브쿼리, 저장 프로시저의 목적, 트랜잭션의 시작·커밋·롤백을 다룬다. ERP·MES 직무용 자료가 아니라 일반 자료다 [검색요약] — [DataCamp](https://www.datacamp.com/ko/blog/top-sql-interview-questions-and-answers-for-beginners-and-intermediate-practitioners), [Guru99 T-SQL](https://www.guru99.com/ko/t-sql-interview-questions.html)

### Inferences
- 면접은 지원자가 만든 프로젝트를 파고드는 방식일 가능성이 높다. 꼬리질문 의견과 "자소서의 프로젝트 경험" 평가 문구가 같은 방향이다.
- 실행계획, 조인과 집계, 프로시저를 면접에서 묻는지는 이번 조사로 확인하지 못했다.

### Gaps
- ERP·MES 신입 면접의 실제 질문 목록(SQL 조인·집계, 실행계획, 프로시저, Java 기본기): 확인 못 함.
- 코멘토에 HD현대중공업 SAP ERP 개발·운영, 하나머티리얼즈 ERP 개발·유지보수 관련 질문 글이 있으나 본문을 열지 못했다 — [코멘토 570004](https://comento.kr/job-questions/hd현대중공업/생산관리/hd현대중공업_sap_erp_개발운영_직무-570004), [코멘토 412271](https://comento.kr/job-questions/하나머티리얼즈/it/하나머티리얼즈_erp_개발_및_유지보수_직무_질문입니다-412271)
- 채용 담당자 인터뷰, 채용 설명회 자료: 찾지 못함.

## B-3. 포트폴리오에서 무엇을 보여 주면 유리한가

### Takeaway
MES나 ERP를 직접 만든 포트폴리오를 채용 측이 평가한 자료는 찾지 못했다. 멘토 답변에서는 공정·생산 관련 미니프로젝트를 권하고, 혼자 만들고 있는 Lot Trace 시스템을 기술 역량을 보여 주는 수단으로 쓰라는 조언이 있었다.

### Cited Findings
- C#/.NET을 독학하며 Lot Trace 시스템을 혼자 구현하고 있다는 질문자에게, WPF/WinForms UI 제어, TCP/IP 소켓 통신, 멀티스레딩의 기본 개념을 그 프로젝트에 적용해 보라는 조언이 있었다 [의견, 2026-05] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)
- 대외활동이 많지 않으니 공정·생산 관련 미니프로젝트를 추천한다. 수상 여부보다 주제 선정 과정과 배운 점을 말하라 [의견, 2026-05] — 같은 글
- 현대오토에버 MES 직무에는 "유사한 시스템 구축 경험이 가장 좋다"는 답변이 있었다 [의견, 2020년 자료이므로 참고용] — [코멘토 189223](https://comento.kr/job-questions/%ED%98%84%EB%8C%80%EC%98%A4%ED%86%A0%EC%97%90%EB%B2%84/it%EC%8B%9C%EC%8A%A4%ED%85%9C/mes_it%EC%8B%9C%EC%8A%A4%ED%85%9C-189223)
- 에이전트 직무 쪽에서는 신입 공고가 멀티에이전트·RAG 구축 경험에 "개인 프로젝트 포함"이라고 적었고, 트레이싱·평가·개선 사이클을 운영한 경험과 실패 사례를 평가 기준과 테스트 케이스로 정리하는 일을 요구했다 [원문] — [원티드 378558](https://www.wanted.co.kr/wd/378558)
- 제조 에이전트 공고가 요구한 경험 항목: 평가 기준에 따라 검색 구조를 반복 측정하며 개선, 레거시 DB에 붙는 SQL Agent, MCP 서버 구현과 ERP·MES·PLM 연동, 인증·인가와 Human-in-the-loop [원문] — [원티드 389513](https://www.wanted.co.kr/wd/389513), [리멤버 322003](https://career.rememberapp.co.kr/job/posting/322003), [원티드 397964](https://www.wanted.co.kr/wd/397964)
- ERP·SCM 경험은 대량 데이터 처리, 복잡한 업무 로직, 안정적 트랜잭션 관리 역량으로 설명할 수 있다는 답변이 있었다(이직 상담 맥락) [의견, 2026-03] — [코멘토 622781](https://comento.kr/job-questions/%EB%AA%A8%EB%93%A0%ED%9A%8C%EC%82%AC/%EB%AA%A8%EB%93%A0%EC%A7%81%EB%AC%B4/%EC%9D%B4%EC%A7%81%EC%A7%88%EB%AC%B8_%EC%A4%91%EA%B2%ACerpscm%20vs%20%EC%A4%91%EC%86%8Cnet%EB%B0%B1%EC%97%94%EB%93%9C-622781)

### Inferences
- 제조 맥락의 포트폴리오에서 반복해 언급되는 주제는 추적(Lot Trace, 이력 조회), 설비 데이터 수집과 모니터링, 예외 처리와 로그다. B-1의 신입 업무 서술과 겹친다.
- MES에 에이전트를 붙인 포트폴리오는 A-2에서 본 공고 요건(업무 시스템 연동, MCP, 승인 절차, 평가)과 항목이 겹친다. 다만 그 공고들은 대부분 경력 대상이므로 신입 채용에서 그대로 통한다는 근거는 없다.

### Gaps
- "MES/ERP를 직접 만든 포트폴리오"를 채용 측이 어떻게 평가하는지에 관한 자료: 찾지 못함.
- 채용 담당자나 면접관이 쓴 포트폴리오 평가 기준: 찾지 못함.

## B-4. Java/Spring과 C#/.NET, MyBatis와 JPA, Oracle과 MSSQL의 비중, Kotlin 사례

### Takeaway
비중을 조사한 자료나 현직자의 정리된 서술은 찾지 못했다. 단편으로 보면 중소 MES·ERP 공고에는 C#, ASP.NET, MSSQL(일부는 Delphi, PowerBuilder)이 나오고, MES 지망생 대상 Q&A는 C#/.NET, WPF/WinForms를 전제로 한다. MyBatis와 JPA, Oracle의 비중과 Kotlin 사례는 확인하지 못했다.

### Cited Findings
- 티지나래 MES 개발 공고의 기술 스택은 "C#, ASP.NET, MSSQL"이다 [원문, 2025-07 마감] — [점핏 51238847](https://jumpit.saramin.co.kr/position/51238847)
- 한 MES 개발 신입 공고는 RDB, 델파이, 파워빌더 경험자를 우대한다 [검색요약, 게시 연도 확인 못 함] — [rndjob 공고](https://www.rndjob.or.kr/info/eview01.asp?gno=00164218&page=6)
- 잡코리아의 MES 공고 중에는 Java와 C#을 함께 적은 공고가 있다 [검색요약] — [잡코리아 MES 개발 검색](https://www.jobkorea.co.kr/Search/?stext=mes+%EA%B0%9C%EB%B0%9C)
- MES 지망생의 질문과 답변은 C#/.NET, WPF/WinForms, TCP/IP 소켓 통신, 멀티스레딩을 기초 기술로 다룬다 [의견, 2026-05] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)
- LG CNS MES에 대해 "윈폼, WPF, ASP.NET Core 중 무엇을 많이 쓰는가"라는 질문이 있었으나 답변은 그 질문에 답하지 않았고, 서버는 리눅스 기반 x86과 CentOS가 많이 쓰이는 것으로 안다는 답만 있었다 [의견, 2024-12] — [코멘토 571297](https://comento.kr/job-questions/lgcns/모든직무/lg_cns_스마트팩토리_직무_윈폼_wpf_aspnet_core-571297)
- 이카운트는 개발본부 신입 채용에서 TypeScript 기반 ERP 서버 개발을 주요 업무로 적었다 [검색요약, 본문 확인 못 함] — [인디스워크 401703](https://inthiswork.com/?p=401703)
- 제조 에이전트 공고 중 1건(비스텔리젼스)이 스택 칸에 Python, C/C++, Java를 함께 적었다 [원문] — [원티드 385886](https://www.wanted.co.kr/wd/385886)

### Inferences
- 확인한 단편만으로 보면 중소 MES는 C#과 MSSQL 쪽 사례가 눈에 띈다. Java/Spring과 Oracle이 어느 층(대기업 계열사, 대형 구축 사업)에서 쓰이는지는 이번 자료로 말할 수 없다.

### Gaps
- Java/Spring 대 C#/.NET, MyBatis 대 JPA, Oracle 대 MSSQL의 비중에 관한 조사 자료나 현직자 서술: 찾지 못함.
- ERP·MES 분야의 Kotlin 사용 사례: 찾지 못함.
- 대기업 IT 계열사(삼성SDS, LG CNS, 포스코DX, 현대오토에버)의 MES·ERP 스택: 확인 못 함.

## B-5. 정보처리기사, SQLD, ERP정보관리사의 실제 효용

### Takeaway
정보처리기사는 MES 공고의 우대 사항에 실제로 나온 사례가 1건 있다. SQLD는 "이력서 한 줄" 수준이라는 개인 의견(2021년)만 찾았고, ERP정보관리사에 관한 서술은 찾지 못했다.

### Cited Findings
- 티지나래 MES 개발 공고의 우대 사항에 "정보처리기사 자격증 보유"가 있다 [원문, 2025-07 마감] — [점핏 51238847](https://jumpit.saramin.co.kr/position/51238847)
- 현업 개발자 답변자들이 SQLD의 실무 효과를 이력서 한 줄 수준으로 보고 우대를 기대하기 어렵다고 했다 [의견, 검색요약, 2021년 자료이므로 참고용] — [아하 질문](https://www.a-ha.io/questions/42ee3bb6ab77788b99f3b59b01b5b326)
- 2024년 기준 개발자 채용에서 정보처리기사를 요구하는 회사가 늘었다는 서술과, 정보처리기사의 DB 파트는 SQLD 수준이면 대부분 해결된다는 서술이 있다 [검색요약, 위키 문서라 신뢰도 낮음] — [나무위키](https://namu.wiki/w/%EA%B5%AD%EA%B0%80%EA%B3%B5%EC%9D%B8%20SQL%20%EC%A0%84%EB%AC%B8%EA%B0%80)
- 링커리어의 MES 진로 Q&A(답변 9개)에는 자격증 언급이 없었다 [원문에서 확인한 부재] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)

### Inferences
- 근거가 얇다. 정보처리기사가 중소 MES 공고에서 우대 항목으로 쓰인다는 정도만 말할 수 있다.

### Gaps
- ERP정보관리사의 효용에 관한 서술: 찾지 못함.
- SQLD에 관한 2023년 이후의 현직자 서술: 찾지 못함.
- 자격증 보유와 합격의 관계를 다룬 자료: 찾지 못함.

## B-6. 신입 연봉 수준과 근무 형태

### Takeaway
회사 유형별 신입 연봉을 믿을 만한 출처로 확인하지 못했다. 얻은 수치는 개인 사례 하나(중소 백엔드 7개월 차 약 3,200, 중견 ERP·SCM 이직 시 약 4,100~4,300 예상)뿐이다. 근무 형태는 제조 AI 공고에서 고객사 상주와 지방 근무(창원, 울산)가 요건으로 명시된 사례가 있다.

### Cited Findings
- 중소기업 백엔드 개발자 7개월 차의 연봉이 식대 포함 약 3,200이고, 중견기업(ERP·SCM 직무) 합격 시 약 4,100~4,300을 예상한다는 질문자 본인의 서술(단위는 만원으로 보이나 표기 없음) [의견·개인 사례, 2026-03] — [코멘토 622781](https://comento.kr/job-questions/%EB%AA%A8%EB%93%A0%ED%9A%8C%EC%82%AC/%EB%AA%A8%EB%93%A0%EC%A7%81%EB%AC%B4/%EC%9D%B4%EC%A7%81%EC%A7%88%EB%AC%B8_%EC%A4%91%EA%B2%ACerpscm%20vs%20%EC%A4%91%EC%86%8Cnet%EB%B0%B1%EC%97%94%EB%93%9C-622781)
- 같은 글의 답변: ERP·SCM은 안정적이고 연봉 상승이 빠르지만 도메인이 업무 시스템에 고정되어 서비스형 백엔드로 옮길 때 기술 스택과 트래픽 경험에서 차이가 생기기 쉽다. 초기 1~2년 안에는 전환이 가능하지만 그 이상이면 ERP 특화 경력으로 굳어질 수 있다. ERP 쪽은 도메인 전문가나 컨설턴트로 가는 경우가 많다 [의견, 2026-03] — 같은 글
- "신입, 정규직, 고졸 이상, 연봉 4,080만원 이상, 경기 화성시" 공고가 검색 결과에 있었다. 직무와 회사는 확인 못 함 [검색요약] — [캐치 560561](https://www.catch.co.kr/NCS/RecruitInfoDetails/560561)
- 인터엑스 창원 AI Agent Engineer는 "경상남도 창원 상주 근무 가능"이 자격 요건이고 근무지가 창원 사무실과 창원 지역 고객사 상주다 [원문] — [원티드 389513](https://www.wanted.co.kr/wd/389513)
- 인터엑스의 다른 공고는 근무지가 울산(중구) 또는 서울 가산이고, AX PM 공고는 "국내 거점 출장 및 현장 협업"을 요건으로 둔다 [원문] — [원티드 376815](https://www.wanted.co.kr/wd/376815), [원티드 395031](https://www.wanted.co.kr/wd/395031)
- 티지나래 MES 개발 공고의 근무지는 고객사로 보이는 "(주)잉크테크"(경기 안산) 주소로 적혀 있다 [원문, 2025-07 마감] — [점핏 51238847](https://jumpit.saramin.co.kr/position/51238847)
- 비스텔리젼스 공고는 "고객사 보안 규정을 준수하며 협업하는 태도"를 요건에 넣었다 [원문] — [원티드 385886](https://www.wanted.co.kr/wd/385886)
- MES·생산관리 직무의 지방 공고(충북 청주, 세종, 대구 군위 등)가 검색 결과에 있었고 대부분 경력 조건이었다 [검색요약] — [캐치 576512](https://www.catch.co.kr/NCS/RecruitInfoDetails/576512)
- 2025년 실적: LG CNS와 현대오토에버는 최대 실적, 삼성SDS는 매출 0.7% 성장, 포스코DX는 매출 27% 감소 [검색요약, 기사] — [아이뉴스24](https://www.inews24.com/view/tp/1934229)

### Inferences
- 제조 AI와 MES 직무는 공장이 있는 지역(창원, 울산, 안산, 청주 등)의 고객사에 상주하거나 출장 가는 조건이 붙는 경우가 있다. 티지나래 공고의 근무지가 다른 회사 주소인 것은 파견·상주 형태로 읽히지만 공고에 파견이라고 적혀 있지는 않다(추정).

### Gaps
- 대기업 IT 계열사(삼성SDS, LG CNS, 포스코DX, 현대오토에버), 솔루션 회사(더존비즈온, 영림원), 중소 SI, 제조사 전산실의 신입 초봉: 확인 못 함. 블라인드에 "2026년 대기업·중견기업 초봉 모음" 글이 있으나 본문 수치를 확인하지 못했다 — [블라인드 글](https://www.teamblind.com/kr/post/2026년-대기업-중견기업-초봉-연봉-모음-260601-최종-ylc6v8dv)
- 파견, 출장, 지방 근무의 비중에 관한 현직자 서술이나 조사 자료: 찾지 못함.
- 잡플래닛의 연봉·리뷰 자료: 확인 못 함.

## B-7. 스마트팩토리, MES 개발자 양성 국비 과정의 커리큘럼과 업계 수요 반영 여부

### Takeaway
K-디지털 트레이닝으로 운영된 MES 관련 과정 두 개의 이름과 개요만 검색 요약으로 확인했다. 하나는 자바·파이썬·IoT·카티아를 묶었고, 다른 하나는 MES 개요, 디지털 트윈, SQL 프로그래밍과 ERP-MES 통합 애플리케이션 팀 프로젝트를 둔다. 과정 페이지 원문은 열지 못했고, 커리큘럼이 업계 수요를 반영한다는 근거는 찾지 못했다.

### Cited Findings
- 더조은IT아카데미 "[K-디지털] 기계설계와 스마트팩토리 MES 개발자 양성_by 카티아/자바/파이썬/IOT 활용" 과정이 2023-07-24부터 2024-02-02까지 운영됐고 자바 기초 문법이 포함된다 [검색요약. 기관 페이지는 접속 실패] — [올포영 게시글](https://www.allforyoung.com/posts/31480), [더조은IT아카데미 과정 페이지](https://tjoeunit.co.kr/front/lecture/ncs.asp?lt=1&ci=20&li=6255)
- 한국훼스토 "디지털 트윈 스마트 팩토리 아카데미" 6기: 심화 과정에 MES 개요 및 활용, Digital Twin 구조 및 활용, SQL 프로그래밍이 있고 팀 프로젝트로 ERP-MES 통합 애플리케이션을 개발한다. 5~6명 팀이 계획서부터 개발·설계까지 수행한다. 2026년부터 국민내일배움카드 운영 방식이 바뀌어 자기부담금(10%)이 생길 수 있다는 안내가 있다 [검색요약. 페이지는 403으로 접속 실패] — [Festo 과정 페이지](https://www.festo.com/kr/ko/e/technical-education/digital-twin-smart-factory-academy-id_1766394/)
- 한국생산성본부의 스마트공장 MES 도입 및 운영실무 과정은 2일(14시간)이며 개발 실습이 아니라 도입·운영 중심으로 보인다 [검색요약] — [KPC 과정](https://www.kpc.or.kr/PTWED003_dtil_view.do?ecno=45728)
- 일반 백엔드 K-디지털 트레이닝 과정은 "생성형 AI 활용 백엔드 개발", "Spring AI와 MSA를 활용한 백엔드 개발"처럼 Java/Spring에 AI를 붙이는 방향으로 이름이 붙어 있다. MES 특화 과정은 아니다 [검색요약] — [프로그래머스 생성형 AI 활용 백엔드 2기](https://school.programmers.co.kr/learn/courses/24942/24942-2%EA%B8%B0-k-digital-training-%EC%83%9D%EC%84%B1%ED%98%95-ai-%ED%99%9C%EC%9A%A9-%EB%B0%B1%EC%97%94%EB%93%9C-%EA%B0%9C%EB%B0%9C), [프로그래머스 Spring AI와 MSA 8기](https://school.programmers.co.kr/learn/courses/26210/26210-8%EA%B8%B0-k-digital-training-%EC%8B%AC%ED%99%94-spring-ai%EC%99%80-msa%EB%A5%BC-%ED%99%9C%EC%9A%A9%ED%95%9C-%EB%B0%B1%EC%97%94%EB%93%9C-%EA%B0%9C%EB%B0%9C-c84cbf22-cda0-4f07-a764-45ed2a022569)
- 멘토 답변에서 국비 지원 "스마트공장 핵심인재 양성 교육"과 대한상공회의소·한국표준협회의 단기 과정을 찾아보라는 조언이 있었다 [의견, 2026-05] — [링커리어 6007465](https://community.linkareer.com/mentor-campus/6007465)
- C# WinForms 유료 강의(국비 과정 아님)는 MSSQL 연결과 저장 프로시저 호출을 커리큘럼에 넣고 "0.5년차~3년차"를 대상으로 내세운다 [검색요약] — [인프런 윈폼 강의](https://www.inflearn.com/course/닷넷-윈폼-1?cid=326998)
- 검색에 나온 한 학원 블로그의 "스마트팩토리 K-디지털 훈련 5단계 전략" 글은 취업률과 수강료 표의 출처가 불분명해 근거로 쓰지 않았다 — [코딩취업아카데미 글](https://keduitcenter.co.kr/%EC%8A%A4%EB%A7%88%ED%8A%B8%ED%8C%A9%ED%86%A0%EB%A6%AC-%EC%8B%A4%EB%AC%B4-%EC%A4%80%EB%B9%84-k-%EB%94%94%EC%A7%80%ED%84%B8-%ED%9B%88%EB%A0%A8-5%EB%8B%A8%EA%B3%84-%EC%A0%84%EB%9E%B5/)

### Inferences
- 확인한 국비 MES 과정 두 개는 순수 소프트웨어 과정이 아니라 설계(카티아)나 자동화 장비(Festo)와 묶인 융합 과정이다. 개발 스택으로는 자바, 파이썬, SQL이 이름에 나오고 C#은 과정 이름에서 확인되지 않았다. 반면 중소 MES 공고와 지망생 Q&A에는 C#이 나온다(B-4). 과정과 공고의 스택이 일치한다고 볼 근거는 없다.

### Gaps
- HRD-Net(고용24)의 과정 상세 페이지: 확인 못 함. 과정별 시간 수, 과목별 스택, 수료생 취업처를 확인하지 못했다.
- 커리큘럼이 업계 수요를 반영한다는 근거(기업 참여 설계, 수요 조사 인용): 찾지 못함.
- 스마트제조혁신추진단, 중소벤처기업부, 정보통신산업진흥원의 인력 수요 조사 보고서: 찾지 못함.
- 과정 수료생의 취업률과 취업 직무: 신뢰할 수 있는 자료를 찾지 못함.
