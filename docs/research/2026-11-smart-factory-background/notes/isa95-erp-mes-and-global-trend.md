# ISA-95 계층 모델과 ERP·MES의 분업, 그리고 Industry 4.0·ERP·MES 시장의 세계 규모와 추세 (2026년 11월 기준)

조사일: 2026-11-25. 출처 유형 표기: 표준·협회, 정부·국제기구, 컨설팅·분석 기관, 학술, 언론, 벤더 문서, 벤더 홍보, 시장조사 업체.

읽는 법: "원문 열람"은 페이지를 직접 열어 확인한 것이고, "검색 요약"은 검색 결과 요약으로만 확인해 원문 문구를 직접 대조하지 못한 것이다. 검색 요약 수치는 인용하기 전에 원문을 다시 확인해야 한다.

열지 못한 출처: WEF 보도자료 2건(2026년 1월, 2026년 6월, 둘 다 HTTP 403), McKinsey "Lighting the way with AI"(시간 초과), Enterprise Times의 Precisely-ASUG 기사(HTTP 403). ISA-95 / IEC 62264 표준 본문은 유료라 열람하지 못했고, ISA 공개 소개 페이지와 OPC Foundation의 요약으로 대신했다.

## (A-1) ISA-95 / IEC 62264와 Purdue 모델은 Level 0~4를 어떻게 정의하는가. Level 3과 Level 4에는 어떤 기능이 속하는가

### Takeaway
ISA-95(국제 표준명 IEC 62264)는 Level 0(물리 공정)부터 Level 4(사업 계획과 물류)까지 다섯 층을 두고, 표준의 초점은 Level 3과 Level 4 사이의 인터페이스다. Level 3의 공식 이름은 MES가 아니라 "Manufacturing Operations Management(MOM)"이고 생산, 보전, 품질(시험실), 재고 이동 네 영역을 포함한다. MES는 그 일부를 구현하는 제품 범주의 이름이다.

### Cited Findings
- ISA-95는 "ANSI/ISA-95 또는 IEC 62264로도 알려져" 있으며, 제조 제어 기능과 사업 기능 사이의 정보 교환을 위한 추상 모델을 만드는 것이 목적이다. 표준은 "주로 Level 3과 Level 4 사이의 인터페이스를 다룬다". (표준·협회, 원문 열람, 열람일 2026-11-25) — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- ISA 페이지의 층 설명: Level 0 물리적 생산 공정(기계와 현장 자산), Level 1 공정의 감지와 조작(센서, 밸브, 스마트 장치), Level 2 감시와 감독 제어(PLC, DCS), Level 3 제조 운영 관리(페이지는 여기에 "manufacturing execution systems (MES)"와 SCADA를 든다), Level 4 사업 계획과 물류(ERP). (표준·협회, 원문 열람) — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- ISA-95의 구성: Part 1 Models and Terminology(ANSI/ISA-95.00.01-2025, IEC 62264-1 Mod), Part 2 Objects and Attributes(2018), Part 3 Activity Models of Manufacturing Operations Management(2013), Part 4 Objects and Attributes for MOM Integration(2018), Part 5 Business-to-Manufacturing Transactions(2018), Part 6 Messaging Service Model(2014), Part 7 Alias Service Model(2017), Part 8 Information Exchange Profiles(2020). Part 4~8의 연도는 페이지 본문이 아니라 링크 주소에서 읽은 것이다. (표준·협회, 원문 열람) — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- OPC Foundation의 ISA-95 요약(OPC 10030 v1.00, 4.2.3절, 발행일 표기 없음)이 옮긴 층별 설명. Level 0: "실제 물리 공정을 정의한다." Level 1: 자동화 시스템의 제어 기능에 붙은 센서와 액추에이터. Level 2: 자동화와 제어 시스템으로 응답 시간은 1초 미만이고 보통 PLC, DCS로 구현한다. (표준·협회, 원문 열람) — [OPC Foundation, OPC 10030 4.2.3 ISA-95](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)
- Level 3은 "보통 일, 교대, 시간, 분, 초 단위의 시간 틀로 움직인다". 배치 제어, 일정 계획, 작업 배분 같은 생산 활동 외에 "보전 기능, 품질 보증과 시험실 기능, 재고 이동 기능"을 포함하고 이를 "통틀어 Manufacturing Operations Management라 부른다". Level 3 시스템에서 실시간은 현장 사건이 일어난 뒤 "몇 초 뒤"에 정보가 있다는 뜻이다. (표준·협회, 원문 열람) — [OPC Foundation, OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)
- Level 4는 "보통 월, 주, 일 단위의 시간 틀로 움직인다". "Business Planning and Logistics"라 부르며 ERP의 물류 시스템이 이 기능을 자동화한다. Level 4에서 실시간은 물류와 자재 정보가 "매일 또는 교대가 끝난 뒤 몇 시간 안에" 있다는 뜻이다. (표준·협회, 원문 열람) — [OPC Foundation, OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)
- ISA-95 Part 3은 MOM을 "제조 시설의 Level 3 안에서 인력, 설비, 자재를 조정하는 활동, 기능, 교환"으로 정의한다고 Siemens가 인용한다. 표준 원문이 아니라 벤더가 옮긴 문구다. (벤더 홍보, 검색 요약) — [Siemens, ISA-95 framework and layers](https://www.siemens.com/en-us/technology/isa-95-framework-layers/)
- MES와 MOM의 용어 차이. Dassault Systèmes(DELMIA) 블로그는 MES가 MOM의 부분집합이고 ISA-95는 MOM이라는 넓은 용어를 쓴다고 설명한다. Control Global의 글은 ISA-95 Part 3의 활동 모델이 기능, 과업, 기능 사이의 데이터 교환을 실제로 기술하지만 "MES"의 정의 중에는 그렇게 하는 것이 없다고 주장한다. (벤더 홍보 / 언론, 검색 요약) — [3DS Blog](https://blog.3ds.com/brands/delmia/what-is-in-an-acronym-an-mes-or-mom-by-any-other-name/); [Control Global, MES vs. MOM vs. MOS vs. POM](https://www.controlglobal.com/home/blog/11363811/mes-vs-mom-vs-mos-vs-pom)
- MESA International은 MES의 범위를 11개 기능으로 정의해 구조를 부여했다고 Wikipedia가 정리한다. (2차 자료, 검색 요약) — [Wikipedia, Manufacturing execution system](https://www.wikipedia.org/wiki/Manufacturing_execution_system)

### Inferences
- "ERP는 Level 4, MES는 Level 3"이라는 말은 표준의 문장이 아니라 줄임말이다. 표준이 정한 것은 기능(활동)의 층이고, 어떤 제품이 어느 층을 맡는지는 구현의 선택이다. 정확히 쓰면 "ERP는 Level 4의 사업 계획·물류 기능을 주로 자동화하고, MES는 Level 3의 MOM 활동 중 주로 생산 운영을 자동화한다"가 된다.
- 두 층을 가르는 실질적 기준은 시간 틀이다. Level 4는 월·주·일, Level 3은 교대·시간·분·초다. 미니 ERP/MES에서 수주·계획은 하루 단위로, 사이클 수집과 1분 재집계는 초·분 단위로 도는 것이 이 구분과 맞는다.
- ISA 소개 페이지는 SCADA를 Level 3 설명에 넣었지만 다른 자료들은 보통 SCADA를 Level 2에 둔다. 층 경계의 배치는 자료마다 조금씩 다르므로 본문에서 SCADA의 위치를 단정하지 않는 편이 안전하다.

### Gaps
- ISA-95 Part 1, Part 3과 IEC 62264-1, -3의 표준 원문은 유료라 열람하지 못했다. 위 정의는 ISA의 공개 소개 페이지와 OPC Foundation의 요약에 기댄 것이다.
- Purdue 모델(Purdue Enterprise Reference Architecture, PERA)의 원전과 ISA-95와의 관계(ISA-95가 Purdue 계층을 받아들였다는 통설)를 직접 뒷받침하는 1차 자료를 찾지 못했다. 이 조사에서는 Purdue 모델에 대한 출처를 확보하지 못했다.
- MESA의 11개 기능 목록(MESA-11)을 MESA 자체 문서에서 확인하지 못했다. mesa.org 자료는 회원용 학습 사이트로 연결되어 열람하지 못했다.
- IEC(iec.ch)의 IEC 62264 소개 페이지는 열람하지 않았다.

## (A-2) 표준이 말하는 Level 4와 Level 3 사이의 정보 교환은 무엇인가

### Takeaway
표준이 묶는 교환 범주는 제품 정의, 생산 능력, 생산 일정, 생산 실적 네 가지로 흔히 요약되고, 그 정보는 자재, 설비, 물리 자산, 인력이라는 네 자원 모델 위에서 기술된다. B2MML은 이 모델을 XML로 구현한 것이다. 다만 이 조사에서는 네 범주를 표준 원문에서 직접 확인하지 못했다.

### Cited Findings
- ISA-95는 "보통 Level 3 시스템 사이 또는 Level 3과 Level 4 시스템 사이의 정보 교환"을 다루며 대상은 ERP, EAM, CMMS, MES, WMS, LIMS, PLC, DCS다. 교환되는 정보의 유형은 자재와 자재 속성, 설비, 물리 자산, 인력과 그 역할·자격 네 가지다. (표준·협회, 원문 열람) — [OPC Foundation, OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)
- Part 5는 Level 4와 Level 3 사이의 트랜잭션(Business-to-Manufacturing Transactions)을, Part 6은 메시징 서비스를, Part 8은 인터페이스에서 쓰는 객체 모델과 동사·명사를 정하는 정보 교환 프로파일을 다룬다. (표준·협회, 원문 열람 및 검색 요약) — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- 기업-제어 사이의 교환을 제품 정의(product definition), 생산 능력(production capability), 생산 일정(production schedule), 생산 실적(production performance) 네 범주로 묶고 B2MML이 XML 메시지로 이를 나른다는 설명이 있다. 출처는 표준이 아니라 슬라이드 자료다. (2차 자료, 검색 요약) — [SlideShare, Practical Applications of ISA-95](https://www.slideshare.net/slideshow/typical-specifications-complete-in-possible-to-compare-different-vendor-solutions-in-isa-95/264890468)
- B2MML은 ISA-95 계열 표준의 XML 구현으로 ISA-95 객체 모델마다 스키마가 있고, ISA-88의 레시피와 배치 생산 기록도 포함한다. (표준·협회 / 학술, 검색 요약) — [OPC Foundation, OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2); [core.ac.uk 논문](https://core.ac.uk/download/78900211.pdf)
- 실제 제품에서 내려가는 정보의 예(SAP 학습 자료). S/4HANA에서 SAP Digital Manufacturing으로: 자재, 작업장과 자원, BOM과 라우팅, 레시피와 생산 버전, 생산오더·공정오더(릴리스 시 전송), 계획오더(반복 생산만), 검사 로트, 작업 지침 같은 문서, 생산 관련 재고 전기. (벤더 문서, 원문 열람) — [SAP Learning, Exploring the Integration of SAP Digital Manufacturing with SAP S/4HANA](https://learning.sap.com/courses/discovering-sap-digital-manufacturing/exploring-the-integration-of-sap-digital-manufacturing-with-sap-s-4hana_b2ffd41c-64b9-4f73-a802-8528562e2cb7)
- 올라가는 정보의 예(같은 자료). 수율, 스크랩, 소요 시간을 담은 공정 또는 오더 확정(confirmation), 구성품 소비(출고)와 완성품 입고 같은 자재 이동, 오더 상태, 공정 중 검사 결과와 배치 특성값. (벤더 문서, 원문 열람) — [SAP Learning](https://learning.sap.com/courses/discovering-sap-digital-manufacturing/exploring-the-integration-of-sap-digital-manufacturing-with-sap-s-4hana_b2ffd41c-64b9-4f73-a802-8528562e2cb7)

### Inferences
- 네 범주를 이 프로젝트의 말로 옮기면 다음과 같다. 제품 정의는 품목, BOM, 금형과 금형-설비의 표준 사이클 타임이다. 생산 능력은 설비와 금형의 가용 시간이다. 생산 일정은 수주 줄 → 생산오더 → 작업지시로 내려가는 흐름이다. 생산 실적은 작업지시·교대 단위의 양품 수량, 자재 LOT 투입(소비), 검사 결과(불량), 재고 이동으로 올라가는 흐름이다.
- Level 3은 초 단위 사건을 다루고 Level 4는 집계된 결과만 받는다는 표준의 시간 틀 구분은, 사이클 로그(원시)와 생산실적(집계)을 다른 테이블로 두고 재고에는 생산실적만 반영하는 설계와 같은 생각이다.

### Gaps
- 네 범주(제품 정의, 생산 능력, 생산 일정, 생산 실적)를 ISA-95 Part 1 또는 Part 2 원문에서 확인하지 못했다. 검색에서 나온 근거는 슬라이드 자료 하나다. 최신 판에서는 범주 이름이 "operations definition / capability / schedule / performance"로 일반화되었다고 알려져 있으나 이 조사에서 출처를 확보하지 못했으므로 본문에 쓰려면 별도 확인이 필요하다.
- 네 범주가 각각 어느 B2MML 스키마 요소에 대응하는지 보여 주는 자료를 찾지 못했다.

## (A-3) 기업은 ERP와 MES를 실제로 어떻게 통합하는가

### Takeaway
SAP의 표준 통합에서는 기준 정보를 ERP에서 만들고 MES로 복제하며, 생산오더는 ERP에서 릴리스할 때 MES로 내려가고, 확정·자재 이동·품질 결과가 ERP로 돌아온다. 통합의 흔한 문제는 이중 입력, 두 시스템의 갱신 주기 차이에서 오는 재고 불일치, 재고의 주인이 누구인지 정하지 않는 것이다. 문제에 대한 근거는 대부분 벤더 글이다.

### Cited Findings
- "기준 정보는 ERP에서 생성·갱신되고 SAP Digital Manufacturing으로 복제된다." 많은 경우 실행에도 S/4HANA의 BOM과 라우팅을 그대로 쓴다. (벤더 문서, 원문 열람) — [SAP Learning](https://learning.sap.com/courses/discovering-sap-digital-manufacturing/exploring-the-integration-of-sap-digital-manufacturing-with-sap-s-4hana_b2ffd41c-64b9-4f73-a802-8528562e2cb7)
- 생산 계획자가 S/4HANA에서 생산오더를 만들고 릴리스할 때 SAP Digital Manufacturing으로 넘긴다. 사전 조건은 자재, BOM, 라우팅(선택), 작업장 같은 기준 정보를 먼저 넘겨 두는 것이다. (벤더 문서, 검색 요약) — [SAP Learning, Creating and Releasing Production Orders](https://learning.sap.com/learning-journeys/executing-processes-for-discrete-industries-in-sap-digital-manufacturing/creating-and-releasing-production-orders_b33ebc0d-b0d6-4c11-bcdd-d7c3a896303d)
- 생산오더의 표준 메시지는 IDoc LOIPRO05이고, 이전 버전인 LOIPRO04를 쓰면 릴리스가 실패하는 사례가 SAP 지식 문서(KBA 3493906)에 있다. 사용자 정의 필드는 표준 Production Order Download XSLT를 복사해 IDoc 필드를 매핑하는 방식으로 넣는다. (벤더 문서, 검색 요약. S/4HANA 릴리스별 적용 범위는 확인하지 못함) — [SAP KBA 3493906](https://userapps.support.sap.com/sap/support/knowledge/en/3493906); [SAP Learning, Modifying Custom Integration Flows](https://learning.sap.com/courses/exploring-customization-in-sap-digital-manufacturing/modifying-custom-integration-flows-and-custom-data-fields)
- S/4HANA Cloud와 SAP Digital Manufacturing Cloud 사이를 SAP Cloud Platform Integration(중개형 통합)으로 잇는 구성이 SAP 블로그에 설명되어 있다. (벤더 문서, 검색 요약) — [SAP Blogs, mediated integration](https://blogs.sap.com/2021/02/05/use-sap-cloud-platform-integration-for-mediated-integration-between-sap-s-4hana-cloud-and-sap-digital-manufacturing-cloud/)
- 품질 결과가 돌아가는 곳은 설정에 따라 다르다. 검사가 S/4HANA에 설정되어 있으면 검사 로트로, 배치 정보가 MES에 설정되어 있으면 배치 기록으로 간다. 복잡한 현장 자재 흐름에는 SAP EWM을 함께 쓸 수 있다. (벤더 문서, 원문 열람) — [SAP Learning](https://learning.sap.com/courses/discovering-sap-digital-manufacturing/exploring-the-integration-of-sap-digital-manufacturing-with-sap-s-4hana_b2ffd41c-64b9-4f73-a802-8528562e2cb7)
- 타사 MES용으로 SAP 인증을 받은 웹 서비스 기반 인터페이스 제품이 판매된다(예: Peritia ProGate). 타사 MES와의 연결이 별도 제품 시장을 이룬다는 뜻이다. (벤더 홍보, 검색 요약) — [SAP partner page, Peritia ProGate](https://www.sap.com/australia/products/scm/partners/peritia-consulting-gmbh-progate-60-interface.html)
- 문제 1, 갱신 주기 차이. MES가 자재 소비를 거의 실시간으로 보고하는데 ERP가 재고를 예약된 배치로 갱신하면 계획자가 가짜 부족이나 과잉을 보게 된다. 미들웨어는 변환, 오류 처리, 모니터링을 맡고 ERP가 멈춘 동안 확정을 쌓아 두어야 한다. (벤더 홍보, 검색 요약) — [SysGenPro, Manufacturing Middleware Integration Best Practices](https://sysgenpro.com/integration/manufacturing-middleware-integration-best-practices-for-connecting-mes-erp-and-supply-chain-platforms)
- 문제 2, 이중 입력. 연결되지 않은 시스템에서는 생산 수량과 재고 조정을 두 번 입력하면서 오류가 생긴다. (벤더 홍보, 검색 요약, 2026-03-30) — [Priority Software, MES integration guide](https://www.priority-software.com/resources/mes-integration-guide-manufacturers/)
- 문제 3, 소유권. 한 벤더 글은 자재 소비는 MES가 갖고 ERP에 보고하며 완제품 재고는 ERP가 갖는 식으로 경계를 문서로 정하라고 권한다. 표준이 아니라 벤더의 권고다. (벤더 홍보, 검색 요약) — [iFactory, MES vs ERP Boundary](https://ifactoryapp.com/blog/mes-vs-erp-boundary-owns-manufacturing-data)
- 자재 마스터와 배치 마스터 메시지가 자재와 배치를 맞추는 핵심 인터페이스이고 문제가 자주 생기는 곳이라는 기고가 있다. 모든 MES·ERP 제품이 B2MML을 지원하는 것은 아니다. (언론 기고, 검색 요약, 2024-05-16) — [Bioprocess Online, How To Unlock Efficiency In MES Integrations](https://www.bioprocessonline.com/doc/how-to-unlock-efficiency-in-mes-integrations-0001)

### Inferences
- 실무에서 흔한 분담은 "기준 정보와 오더의 원본은 ERP, 실행 상세(사이클, 공정값, 검사, LOT 투입)의 원본은 MES, 재고의 장부는 ERP"다. 이 프로젝트가 ERP와 MES를 한 DB와 한 서비스에 두면 이중 입력과 재고 불일치 문제가 구조적으로 사라지는데, 이는 현실의 통합 난점을 생략한 단순화이므로 문서에 밝혀 두는 편이 정직하다.
- 재고 이동을 쓸 때 현재고를 같은 트랜잭션에서 고친다는 규칙은 현실에서 두 시스템이 다른 주기로 갱신해 생기는 불일치를 피하는 장치로 설명할 수 있다.

### Gaps
- SAP ME, SAP MII, SAPMEINT, BAPI, OData의 통합 방식을 SAP 공식 문서(help.sap.com)에서 확인하지 못했다. 검색에서 OData는 타사 블로그 사례에만 나왔고 표준 S/4-DM 통합의 일부로 확인되지 않았다. BAPI에 대한 출처는 확보하지 못했다.
- Siemens Opcenter와 Rockwell(Plex, FactoryTalk)의 ERP 연동 문서는 조사하지 못했다.
- 통합 문제(이중 입력, 불일치, 재고 소유)를 다룬 비벤더 자료(학술 논문, 협회 백서)를 찾지 못했다. 위 근거는 모두 벤더 글이나 기고이므로 "흔히 지적된다" 수준으로만 써야 한다.
- 실제 기업의 통합 사례(회사명, 구성, 결과)는 찾지 못했다.

## (A-4) 엄격한 계층 모델은 도전받고 있는가. ISA-95는 여전히 기준인가

### Takeaway
Unified Namespace(UNS) 지지자들은 피라미드형 계층이 실시간 데이터 흐름을 막는다고 비판하지만, 비판의 대상은 ISA-95의 기능 모델이 아니라 층마다 점대점으로 잇는 구현 방식이다. ISA 쪽 저자들은 표준이 피라미드를 강제하지 않는다고 답하고, UNS의 주제 계층도 ISA-95 Part 2의 설비 계층을 그대로 쓰는 경우가 많다. ISA-95는 2025년에 Part 1이 개정될 만큼 여전히 기준 어휘다.

### Cited Findings
- ISA의 InTech 2021년 10월호 기사(Dennis Brandl, BR&L Consulting / Charlotta Johnsson, Lund University 교수)는 ISA-95가 정의하는 것은 제조 활동이지 필수 아키텍처가 아니라고 주장한다. 피라미드형 구현은 "ISA95 표준이 강제하는 것이 아니"고, Part 3에 정의된 네트워크형 활동 모델로 옮겨 가도 표준 준수를 잃지 않느냐는 물음에 "Absolutely"라고 답한다. (표준·협회 간행물, 원문 열람) — [ISA InTech, Beyond the Pyramid: Using ISA95 for Industry 4.0 and Smart Manufacturing](https://www.isa.org/intech-home/2021/october-2021/features/beyond-the-pyramid-using-isa95-for-industry-4-0-an)
- UNS 벤더 FlowFuse는 자동화 피라미드가 연결 비용이 비쌌던 1990년대에는 맞았지만 지금은 계층 구조가 실시간 운영을 늦춘다고 주장한다. (벤더 홍보, 검색 요약, 2023-08) — [FlowFuse, Why the Automation Pyramid blocks digital transformation](https://flowfuse.com/blog/2023/08/UNS-article)
- CSIA(시스템 통합 업체 협회) 회원이 쓴 Automation World 기고는 UNS가 ISA-95의 모델링 원칙 위에 서 있되 오늘의 개방형 아키텍처에 맞게 조정한 것이라고 설명한다. (언론 기고, 검색 요약) — [Automation World, Beyond ISA-95: How Unified Namespace Solves Manufacturing's Data Silo Problem](https://www.automationworld.com/communication/article/55355934/control-system-integrators-association-csia-beyond-isa-95-how-unified-namespace-solves-manufacturings-data-silo-problem)
- UNS의 계층은 ISA-95 Part 2 또는 RAMI 4.0의 계층 수준을 따를 수 있다. NAMUR Open Architecture(NOA)는 NAMUR 권고 NE 175에 기술되어 있고 기존 피라미드를 유지한 채 공정 제어와 감시·최적화를 분리해 확장한다. UNS 벤더 UMH는 NOA와 UNS가 "같은 동전의 양면"이라고 주장한다. (벤더 홍보, 검색 요약) — [UMH, Unified Namespace versus NAMUR](https://www.umh.app/insight/unified-namespace-versus-namur-differences-and-similarities)
- NOA는 2016년 BASF와 Sanofi 관계자의 발표에서 시작되어 ARC 포럼(2017)에서 소개되었다. (컨설팅·분석 기관, 검색 요약) — [ARC Advisory Group, NAMUR Open Architecture Introduced at ARC's Orlando Forum 2017](https://www.arcweb.com/blog/namur-open-architecture-introduced-arcs-orlando-forum-2017)
- 한 영국 통합 업체의 글은 UNS의 상향식 지지자들이 "전도사 같고 때로 광신적"이라며 더 열린 토론을 요구한다. (벤더 홍보, 검색 요약) — [DMC, Unified Name Space a single source of truth?](https://dmc.co.uk/?p=397)
- ISA-95 Part 1의 현행판은 ANSI/ISA-95.00.01-2025다. 표준이 최근에도 개정되고 있다. (표준·협회, 원문 열람) — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)

### Inferences
- 논쟁을 한 줄로 줄이면 "ISA-95의 어휘와 기능 구분은 남고, 층과 층을 차례로만 잇는 통신 구조가 허브형(발행-구독)으로 바뀌고 있다"다. ISA-95를 버리자는 주장보다 구현 방식을 바꾸자는 주장이 주류로 보인다. 다만 이 판단의 근거 대부분이 UNS 벤더의 글이라는 점을 감안해야 한다.
- 이 프로젝트는 설비가 MQTT로 발행하고 브로커를 거쳐 core가 받는 구조라 통신은 발행-구독형이고, 기능 구분(수주·계획 대 실행·수집)은 ISA-95식이다. "기능 모델은 ISA-95, 전송은 메시지 브로커"라는 요즘의 절충과 같은 방향이라고 설명할 수 있다. 단 설비별 토픽에 retained 메시지를 쓰는 것만으로 UNS라고 부르기는 어렵다.

### Gaps
- UNS, NOA, RAMI 4.0을 중립적으로 비교한 표준 기관이나 학술 자료를 찾지 못했다. 근거가 UNS 벤더 쪽으로 기울어 있다.
- RAMI 4.0의 1차 자료(Plattform Industrie 4.0, DIN SPEC 91345)와 NAMUR NE 175 원문은 열람하지 못했다.
- 클라우드 MES와 IIoT 플랫폼이 계층 모델을 어떻게 바꾸는지에 대한 분석 기관(Gartner, ARC)의 공개 자료는 찾지 못했다. Gartner의 MES Market Guide(2025-05-05, 2026-03-23)가 있으나 유료다.
- UNS를 실제로 채택한 기업의 비율을 보여 주는 조사는 찾지 못했다.

## (B-1) Industry 4.0 / 스마트 제조 도입의 세계 지표 (비벤더 출처)

### Takeaway
WEF Global Lighthouse Network는 2026년 6월 기준 238곳으로 보도되었고, McKinsey는 2018년 당시 제조사의 70% 이상이 "pilot purgatory"에 있었다고 회고한다. 독일에서는 산업 기업의 약 3분의 2에서 70%가량이 Industry 4.0 응용을 쓴다고 Bitkom이 조사했다. 등대공장은 선정된 우수 사례이므로 도입률의 지표가 아니다.

### Cited Findings
- WEF는 2026년 1월 등대공장 23곳을 새로 선정하고 AI 플랫폼(Lumina)과 백서 "Global Lighthouse Network: Rewiring Operations for Resilience and Impact at Scale"을 냈다. (정부·국제기구, 검색 요약. 원문은 HTTP 403으로 열지 못함) — [WEF 보도자료, 2026-01](https://www.weforum.org/press/2026/01/global-lighthouse-network-recognizes-23-new-sites-launches-ai-platform-for-industrial-transformation/)
- WEF는 2026년 6월 16곳을 추가해 네트워크가 238곳이 되었다고 밝혔고 McKinsey도 2026년 7월 글에서 238을 반복한다. (정부·국제기구 / 컨설팅·분석 기관, 검색 요약. 두 원문 모두 열지 못함) — [WEF, New Global Lighthouse Sites Demonstrate How AI Is Rewiring Manufacturing and Supply Chains](https://www.weforum.org/media/new-global-lighthouse-sites-demonstrate-how-ai-is-rewiring-manufacturing-and-supply-chains/); [McKinsey, Lighting the way with AI](https://www.mckinsey.com/featured-insights/week-in-charts/lighting-the-way-with-ai)
- 2025년 9월 WEF는 12곳을 추가해 총 201곳이라고 밝혔다. 201 + 23 + 16은 240이므로 238과 2곳 차이가 난다. 출처들은 이 차이를 설명하지 않는다. (정부·국제기구, 검색 요약) — [WEF, Global Lighthouse Network 2025](https://www.weforum.org/media/global-lighthouse-network-2025-world-economic-forum-recognizes-12-new-sites-driving-holistic-transformation-in-manufacturing/)
- Global Lighthouse Network는 WEF가 McKinsey와 협력해 운영하는 사업이다. (컨설팅·분석 기관, 검색 요약) — [McKinsey, From AI to Impact](https://www.mckinsey.com/capabilities/operations/our-insights/from-ai-to-impact-capabilities-powering-lighthouses-4ir-adoption)
- 한국의 등대공장. POSCO(2019년 7월 보도, 당시 선정된 10곳 중 하나), LS Electric 청주 스마트 공장(2021년 9월 보도, IoT 기반 자동화와 머신러닝 검사), LG전자 창원 LG Smart Park(2022년 3월 보도, 국내 가전 업계 첫 사례). LG전자의 미국 테네시 공장도 2023년 1월 선정되었으나 한국 소재가 아니다. (언론 / 벤더 홍보, 검색 요약) — [Korea Times, POSCO](https://www.koreatimes.co.kr/amp/business/companies/20190703/posco-named-lighthouse-factory-by-wef); [Asia Economy, LS Electric](https://www.asiae.co.kr/en/article/2021092909432318073); [LG 뉴스룸, LG Smart Park](https://www.lg.com/global/newsroom/news/home-appliance-solution/lg-smart-park-named-lighthouse-factory-for-futuristic-manufacturing-technology/); [Asia Economy, LG 테네시](https://www.asiae.co.kr/en/article/2023011510161196949)
- 한국 중소벤처기업부는 WEF와 별도로 "K-스마트 등대공장"을 선정해 3년간 12억 원을 지원하는 사업을 운영했다(2021년 10곳 모집, 2022년 4곳 추가). WEF 등대공장과 다른 제도다. (언론, 검색 요약) — [Asia Economy, 2021-01](https://www.asiae.co.kr/en/article/2021010613022859309); [Asia Economy, 2022-10](https://www.asiae.co.kr/en/article/2022101209425456952)
- McKinsey는 Global Lighthouse Network가 생긴 2018년에 제조사의 70% 이상이 "pilot purgatory"에 있다고 답했다고 회고한다. 2018년 조사에서는 약 85%(다른 McKinsey 글에서는 84%)가 1년 넘게, 28%가 2년 넘게 파일럿 단계에 머물렀다. (컨설팅·분석 기관, 검색 요약) — [McKinsey, Capturing the true value of Industry 4.0](https://www.mckinsey.com/capabilities/operations/our-insights/capturing-the-true-value-of-industry-four-point-zero); [McKinsey, The next horizon for industrial manufacturing](https://www.mckinsey.com/industries/industrials/our-insights/the-next-horizon-for-industrial-manufacturing)
- McKinsey의 이산 제조 보고서는 Industry 4.0에서 규모 있게 가치를 얻는 기업이 약 30%뿐이라고 본다. 원인으로 제한된 자원, 높은 확산 비용, 사업 가치의 불명확, 지나치게 많은 사용 사례를 들고, 함께 쓰도록 설계되지 않은 시스템들에서 데이터를 뽑아 맞추는 어려움을 든다. (컨설팅·분석 기관, 검색 요약, 발행 연도 미확인) — [McKinsey, Capturing value at scale in discrete manufacturing with Industry 4.0](https://www.mckinsey.com/industries/industrials-and-electronics/our-insights/capturing-value-at-scale-in-discrete-manufacturing-with-industry-4-0)
- McKinsey는 한국 제조업의 디지털 전환도 pilot purgatory를 벗어나야 한다는 글을 냈다. 내용은 열람하지 않았다. (컨설팅·분석 기관, 제목만 확인) — [McKinsey, Korean manufacturing's digital transformation must escape 'pilot purgatory'](https://www.mckinsey.com/featured-insights/asia-pacific/korean-manufacturings-digital-transformation-must-escape-pilot-purgatory)
- Deloitte 독일의 "AI in Manufacturing 2026"(제조사 140곳 이상 조사)은 84%가 AI에서 측정 가능한 가치를 얻지만 확산된 사용 사례는 20%뿐이라고 보고한다. AI에 한정된 수치다. (컨설팅·분석 기관, 검색 요약) — [Deloitte Deutschland, AI in Manufacturing](https://www.deloitte.com/de/de/Industries/industrial-construction/research/ai-in-manufacturing)
- 독일 Bitkom(디지털 산업 협회)의 2025년 3월 자료는 독일 산업 기업의 71%가 Industry 4.0 응용을 쓴다고 하는 것으로 보이나 검색 요약의 문장이 잘려 있다. 다른 Bitkom 조사 인용 기사는 65%가 사용하고 25%가 계획 중이라고 한다(연도 불명, 약 550개사). 같은 날 보도자료는 42%가 생산에 AI를 쓴다고 한다. (표준·협회, 검색 요약) — [Bitkom 차트 2025-03-27](https://bitkom.org/sites/main/files/2025-03/250327-bitkom-charts-industrie-4.0.pdf); [Computerwoche](https://www.computerwoche.de/a/so-digital-ist-deutschlands-industrie,3553415); [Silicon Saxony, Bitkom 보도 전재](https://silicon-saxony.de/bitkom-industrie-4-0-schon-42-prozent-der-unternehmen-setzen-ki-in-der-produktion-ein/)
- Bitkom의 2026년 조사(직원 100명 이상 산업 기업 555곳)에서 94%가 Industry 4.0이 중요하다고 답했다. (표준·협회, 검색 요약) — [Bitkom Studienbericht Industrie 4.0 2026](https://www.bitkom.org/sites/main/files/2026-07/09072026-bitkom-studienbericht-industrie-40-2026_0.pdf)

### Inferences
- 238곳이라는 수는 세계 제조 사업장 전체에 견주면 극소수다. 등대공장은 "앞선 곳이 어디까지 갔는가"를 보여 주는 지표이고 "얼마나 퍼졌는가"의 지표가 아니다. 도입률을 말하려면 Bitkom 같은 표본 조사를 써야 하는데 그것도 독일의 직원 100명 이상 기업에 한정된다.
- pilot purgatory의 70%는 2018년 수치를 뒤에 회고한 것이고, 30%만 규모 있게 가치를 얻는다는 수치도 발행 연도를 확인하지 못했다. 2026년 현재의 값으로 쓰면 안 된다.
- McKinsey가 든 확산 실패의 원인(함께 쓰도록 설계되지 않은 시스템들의 데이터를 맞추는 어려움)은 ERP-MES 통합 문제와 같은 뿌리다. 배경 절에서 두 주제를 잇는 고리로 쓸 수 있다.

### Gaps
- WEF 원문을 열지 못해 등대공장의 국가별 분포(중국 비중 포함)와 2026년 현재 한국 소재 등대공장 수를 확인하지 못했다. 검색 요약에는 2023년 아모레퍼시픽 사업장이 네 번째 한국 등대공장이 되었다는 내용이 있었으나 어느 출처에서 나온 것인지 특정하지 못했다. 2024년 이후 한국의 추가 선정 여부도 확인하지 못했다.
- 238곳과 201 + 23 + 16 = 240의 차이를 설명하는 자료가 없다.
- OECD와 UNIDO의 Industry 4.0 도입 지표는 이 조사에서 검색하지 못했다. 근거를 확보하지 못했으므로 해당 기관은 인용하지 않는 편이 맞다.
- Plattform Industrie 4.0 자체의 도입 통계는 찾지 못했다. Bitkom은 플랫폼의 설립 단체 가운데 하나로 알려져 있으나 그 관계의 출처도 이 조사에서 확보하지 못했다.
- BCG의 조사와 Deloitte의 스마트 제조 조사(미국)는 찾지 못했다. 검색에 나온 pilot purgatory 수치 다수(Augury, Kaufman Rossin, HiveMQ)는 벤더나 회계법인의 AI 한정 조사라 제외했다.

## (B-2) 스마트 제조, MES, ERP 시장 규모 추정과 주요 벤더

### Takeaway
시장조사 업체의 추정은 정의에 따라 몇 배씩 다르다. 2025년 MES 시장은 63억 달러(Verdantix, 소프트웨어만)에서 261억 달러(VPA Research)까지 약 4배, ERP는 514억 달러에서 1,359억 달러까지 벌어진다. 이 수치들은 "크고 자라는 시장"이라는 정도만 뒷받침하고 특정 금액의 근거로는 약하다. Gartner의 MES Magic Quadrant는 2023년판 이후 확인되지 않고 2025년과 2026년에는 Market Guide가 나왔다.

### Cited Findings

스마트 제조 (모두 시장조사 업체, 검색 요약. 주장으로 취급)

| 발행처 | 기준 연도 값 | 전망 | 출처 |
| --- | --- | --- | --- |
| Fortune Business Insights | 2024년 3,494.8억 달러, 2025년 3,943.5억 달러 | 2032년 9,989.9억 달러, CAGR 14.2% | [보도자료](https://www.fortunebusinessinsights.com/press-release/global-smart-manufacturing-market-10209) |
| MarketsandMarkets | 2025년 3,331.7억 달러 | 2032년 9,956.7억 달러, CAGR 17.4% | [보고서 요약](https://www.marketsandmarkets.com/ResearchInsight/smart-manufacturing-market.asp?utm_id=PaidPR) |
| MarketsandMarkets (smart factory, 더 좁은 정의) | 2025년 964.7억 달러 | 확인 못함 | [보고서 페이지](https://www.marketsandmarkets.com/Market-Reports/smart-factory-market-1227.html) |
| Grand View Research (2017년 발표) | 해당 없음 | 2025년 3,952억 달러 | [전재 기사](https://iconnect007.com/article/107492/smart-manufacturing-market-size-worth-3952-billion-by-2025/107495/ein) |

MES (모두 시장조사 업체, 검색 요약. 주장으로 취급)

| 발행처 | 기준 연도 값 | 전망 | 출처 |
| --- | --- | --- | --- |
| Verdantix (MES 소프트웨어 지출만) | 2025년 약 63억 달러 | 2031년 114억 달러 | [보고서 페이지](https://www.verdantix.com/venture/report/market-size-and-forecast--manufacturing-execution-system-mes-software-2025-2031-global) |
| MarketsandMarkets | 2025년 159.5억 달러 | 2030년 257.8억 달러, CAGR 10.1% | [보고서 페이지](https://www.marketsandmarkets.com/Market-Reports/manufacturing-execution-systems-market-536.html) |
| Fortune Business Insights | 2025년 165.7억 달러 | 2032년 417.8억 달러, CAGR 14.1% | [보고서 페이지](https://fortunebusinessinsights.com/manufacturing-execution-systems-market-110827) |
| VPA Research | 2025년 260.8억 달러 | 2032년 518억 달러, 성장률 10.3% | [MarketResearch.com](https://www.marketresearch.com/VPA-Research-v4245/Manufacturing-Execution-Systems-Size-Share-40857447) |
| Technavio | 규모 미표기 | 2024~2029년 201.7억 달러 증가, CAGR 16.6% | [보고서 페이지](https://www.technavio.com/report/manufacturing-execution-systems-market-industry-analysis) |
| ABI Research | 규모 미표기 | MES 소프트웨어 지출 2025~2035년 CAGR 6.9% | [차트 데이터](https://www.abiresearch.com/news-resources/chart-data//manufacturing-execution-systems-mes-market-value?hsLang=en) |

- 같은 2025년을 두고 MES 추정이 63억 달러에서 261억 달러까지 약 4.1배 벌어지고, 성장률도 6.9%에서 16.6%까지 다르다. Verdantix는 소프트웨어 지출만, 다른 곳은 서비스와 하드웨어를 포함한 넓은 범위를 재는 것으로 보인다. (위 표의 출처들)
- MarketsandMarkets의 페이지 주소 일부는 같은 159.5억/257.8억 달러 수치를 AI 교육, 영상 제작 같은 무관한 주제의 제목으로 보여 주었고, 지역별 페이지의 수치가 전체 수치와 맞지 않았다. 검색 결과의 문제일 수 있으나 이런 페이지를 근거로 쓸 때 주의가 필요하다. (시장조사 업체, 검색 요약) — [예시](https://www.marketsandmarkets.com/Market-Reports/video-analytics-market-536.html)

ERP (시장조사 업체, 검색 요약. 주장으로 취급)

- Apps Run The World는 세계 ERP 소프트웨어 시장이 2024년 1,359억 달러였고 상위 10개 벤더가 26.5%를 차지했으며 Oracle이 6.5%로 1위, 이어 SAP, Intuit, Constellation Software, Microsoft 순이라고 한다. (시장조사 업체) — [Apps Run The World, Top 10 ERP Software Vendors](https://www.appsruntheworld.com/top-10-erp-software-vendors)
- 다른 추정으로 2025년 ERP 소프트웨어 매출 약 926억 달러와 약 514.3억 달러가 검색 요약에 있었으나 어느 발행처의 수치인지 특정하지 못했다. 후보는 다음 페이지들이다. (시장조사 업체, 발행처 미특정) — [Technavio](https://www.technavio.com/report/enterprise-resource-planning-software-market-industry-analysis); [Market Research Future](https://www.marketresearchfuture.com/reports/erp-software-market)
- Oracle이 2024년 ERP 매출 87억 달러(6.63%)로 SAP의 86억 달러(6.57%)를 넘어 1위가 되었다는 수치가 검색 요약에 있었다. Apps Run The World의 수치를 옮긴 것으로 보이나 원출처를 특정하지 못했다. (시장조사 업체, 발행처 미특정) — [HG Insights](https://hginsights.com/?p=9654)
- Gartner는 "Market Share: Enterprise Resource Planning, Worldwide, 2025"를 냈으나 유료라 수치를 볼 수 없었다. (컨설팅·분석 기관, 초록만 확인) — [Gartner 문서 7875277](https://www.gartner.com/en/documents/7875277)

MES 벤더와 Gartner

- Siemens는 2023년 Gartner Magic Quadrant for MES에서 6회 연속 Leader로 선정되었다고 밝힌다. Rockwell Automation도 2023년 5월 같은 Magic Quadrant에서 Leader로 선정되었다고 발표했다. 둘 다 벤더 자신의 발표다. (벤더 홍보, 검색 요약) — [Siemens 보도자료](https://news.siemens.com/en-us/gartner-magic-quadrant-mes-23); [Rockwell Automation 보도자료](https://www.rockwellautomation.com/en-be/company/news/press-releases/Rockwell-Automation-Named-Leader-in-Gartner-2023-Magic-Quadrant-for-Manufacturing-Execution-Systems.html)
- Gartner는 2025년 5월 5일 "Market Guide for Manufacturing Execution Systems"를 냈고 2026년 3월 23일판도 있다. Market Guide는 대표 벤더(Representative Vendor)를 나열할 뿐 Leader를 가르지 않는다. Critical Manufacturing과 Plex(Rockwell)가 2025년판의 대표 벤더로 올랐다고 각자 밝힌다. (컨설팅·분석 기관 초록 / 벤더 홍보, 검색 요약) — [Gartner 문서 6420807](https://www.gartner.com/en/documents/6420807); [Automation.com, Critical Manufacturing](https://www.automation.com/en-us/articles/july-2025/critical-manufacturing-representative-vendor-2025); [Siemens 블로그, 2026 Market Guide](https://blogs.sw.siemens.com/opcenter/2026-gartner-market-guide-for-manufacturing-execution-systems-how-ai-is-shaping-mes-and-where-opcenter-adds-customer-value/)

### Inferences
- 시장 규모 수치의 무게. 발행처마다 범위 정의가 다르고 방법론이 공개되지 않으며 보고서 판매가 목적이다. 2017년 Grand View Research가 예측한 2025년 스마트 제조 3,952억 달러와 2025년에 Fortune Business Insights가 낸 2025년 3,943.5억 달러가 거의 같다는 점은 흥미롭지만, 발행처가 다르고 정의가 같다는 보장이 없으므로 예측이 맞았다는 증거로 쓰면 안 된다. 배경 절에서는 "시장조사 업체에 따라 2025년 MES 시장을 63억~261억 달러로 추정한다"처럼 범위와 불일치를 함께 적는 것이 정직하다.
- ERP 1위에 대한 통념("SAP가 1위")은 범위에 따라 달라진다. Apps Run The World의 넓은 정의에서는 Oracle과 SAP가 6.5% 안팎으로 사실상 같고, 상위 10개가 합쳐 26.5%뿐인 분산된 시장이다. "제조업 ERP에서 SAP가 지배적"이라는 주장은 이 조사에서 뒷받침할 수치를 찾지 못했다.
- Gartner가 2023년 이후 MES Magic Quadrant를 Market Guide로 바꾼 것으로 보인다. 그렇다면 "Gartner MQ MES Leader"는 2023년 기준이라고 연도를 밝혀 써야 한다. 이 전환 자체는 검색 결과에서 추정한 것이고 Gartner의 공지로 확인한 것은 아니다.

### Gaps
- 2023년 Gartner Magic Quadrant for MES의 Leader 전체 명단을 Gartner나 중립 출처에서 확인하지 못했다. Siemens와 Rockwell은 자사 발표로만 확인했다. Dassault Systèmes, AVEVA, Critical Manufacturing, SAP 등의 위치는 확인하지 못했다. 2024년판 Magic Quadrant가 있었는지도 확인하지 못했다.
- SAP의 점유율 주장(예: 세계 거래의 몇 %가 SAP 시스템을 거친다는 SAP의 문구, 제조업 내 점유율)과 그 출처는 찾지 못했다.
- IDC의 ERP·MES 시장 수치는 찾지 못했다. Gartner 수치는 유료라 볼 수 없었다.
- Grand View Research, Mordor Intelligence 등의 현재 MES·스마트 제조 추정은 발행처 페이지에서 확인하지 못했다.
- 모든 시장 규모 수치는 검색 요약으로만 확인했고 발행처 페이지에서 직접 대조하지 않았다.

## (B-3) SAP ECC 유지보수 종료(2027년, 연장 2030년)와 S/4HANA 전환

### Takeaway
SAP ECC의 표준 유지보수는 2027년 말에 끝나고 2% 추가 요금으로 2030년 말까지 연장할 수 있다. 독일어권 사용자 단체 DSAG의 2026년 조사에서는 ECC에 투자 중인 회원의 절반 가까이가 2030년 말까지, 37%가 2027년 말까지 전환을 계획한다. 미주의 ASUG 쪽 조사는 전환이 더 빠르다고 보고하지만 벤더(Precisely)가 후원한 조사이고 원문을 열지 못했다.

### Cited Findings
- SAP의 ECC 표준(mainstream) 지원은 2027년 말에 끝나고, 연장 지원은 2% 추가 요금으로 2030년 말까지 가능하다. (언론, 원문 열람, 2026-02-27) — [The Register, Half of German-speaking SAP users set to blow past 2027 ECC support deadline](https://www.theregister.com/2026/02/27/dsag_ecc_sap/)
- DSAG 조사(독일, 스위스, 오스트리아의 SAP 사용 조직 고위 책임자 198명, 2025-12-08~2026-01-21 실시): ECC에 아직 투자하는 회원의 절반 가까이가 2030년 말까지 S/4HANA로 전환할 계획이고, 37%는 2027년 말까지, 4%는 2033년 말을 목표로 한다. (언론이 전한 사용자 단체 조사, 원문 열람) — [The Register](https://www.theregister.com/2026/02/27/dsag_ecc_sap/)
- 같은 조사에서 35%는 투자 계획이 SAP의 "새" Business Suite 구상에 크게 의존한다고 답했고 62%는 덜 의존하거나 의존하지 않는다고 답했다. (언론, 원문 열람) — [The Register](https://www.theregister.com/2026/02/27/dsag_ecc_sap/)
- 검색 요약은 DSAG 투자 보고서의 수치를 "49%가 ECC 유지보수를 연장하되 2030년까지 전환 완료"로 전한다. 별도의 DSAG 재무 분과 조사에서는 54%가 아직 ECC 또는 SAP Business Suite를 쓴다고 한다. (언론 / 컨설팅·분석 기관, 검색 요약) — [Constellation Research, DSAG: SAP customer spending selective, AI drags](https://www.constellationr.com/insights/news/dsag-sap-customer-spending-selective-ai-drags)
- Precisely와 ASUG의 조사(2025년 11월 보도)는 59%가 S/4HANA를 전부 또는 일부 가동 중이며 2024년보다 13%p 올랐다고 한다. 가장 큰 전환 난점은 ECC 커스터마이징 처리(53%)다. Precisely는 데이터 소프트웨어 벤더이고 조사 후원자다. (벤더 홍보 / 사용자 단체, 검색 요약. Enterprise Times 기사는 HTTP 403) — [Precisely 보도자료](https://www.precisely.com/press-release/new-research-reveals-sap-s-4hana-migration-momentum-despite-ongoing-automation-challenges); [ASUG 2025 SAP S/4HANA Research Report](https://www.asug.com/insights/2025-research-report-evolving-sap-s-4hana-journeys-beyond-deadlines-to-measurable-value)
- 검색 요약에는 같은 조사 계열의 더 뒤 수치로 "67%가 전부 또는 일부 전환(2025년 59%, 2024년 50%), 23%는 24개월 안에 완료 예상"이 있었으나 어느 문서의 것인지와 발행일을 확인하지 못했다. (발행처·일자 미확인, 검색 요약) — [ASUG, SAP S/4HANA adoption trends](https://www.asug.com/insights/sap-s-4hana-adoption-trends-insights-and-advice)

### Inferences
- 기한이 전환을 밀어붙이는 것은 분명하지만, DSAG 수치로 보면 독일어권 사용자의 큰 부분은 2027년을 넘겨 연장 지원(2030년)에 기대려 한다. "2027년까지 모두 전환한다"고 쓰면 틀린다.
- DSAG(독일어권, 198명)와 ASUG(미주)의 수치는 표본과 질문이 달라 직접 비교할 수 없다. ASUG 쪽이 더 빠르다는 정도만 말할 수 있고, 그것도 벤더 후원 조사라는 단서를 달아야 한다.
- ERP 전환이 진행 중이라는 사실은 MES와의 인터페이스를 다시 짜야 하는 기업이 많다는 뜻으로 이어지지만, 이를 직접 보여 주는 자료는 찾지 못했다. 추론으로만 써야 한다.

### Gaps
- SAP의 공식 유지보수 정책 문서(SAP 지원 포털 또는 2020년 2월 보도자료)를 직접 열람하지 않았다. 2027/2030 일정과 2% 요금은 The Register 기사로 확인했다.
- 전체 ECC 고객 가운데 몇 %가 S/4HANA 라이선스를 샀거나 가동 중인지에 대한 Gartner 수치는 찾지 못했다.
- ASUG 보고서 원문의 표본 크기와 조사 기간을 확인하지 못했다.
- 한국 SAP 사용자의 전환 현황은 이 과제의 범위 밖이라 조사하지 않았다.
