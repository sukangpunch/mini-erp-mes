# MES란 무엇인가, ERP와 현장 사이에서 무슨 일을 하는가, 개발자가 알아야 할 현장 용어 (2026년 11월 기준)

조사일: 2026-11-25. "ERP, MES, SAP란 무엇인가" 도메인 지식 페이지를 쓰기 위한 조사 노트다. 독자는 제조 IT를 처음 접하는 소프트웨어 개발자이고, 면접에서 직접 설명할 수 있어야 한다는 것이 기준이다.

## 읽는 법

각 항목 끝에 `[출처 유형, 확인 구분]`을 붙였다.

- 출처 유형: 표준·협회 / 벤더 공식 문서 / 분석 기관 / 학술·교재 / 정부·공공기관 / 언론 / 위키류 2차 자료
- 확인 구분: **원문 확인** = 페이지나 PDF를 직접 열어 문장을 대조함. **요약만** = 검색 결과 요약으로만 봄. 인용하기 전에 다시 확인해야 한다.
- "추론"이라고 적은 것은 출처의 문장이 아니라 출처들을 엮어 이 노트에서 내린 판단이다.
- 스마트공장 참조모델의 쪽수는 인쇄된 쪽 번호가 아니라 PDF 파일의 쪽 순서다(전체 705쪽).

표준 본문(ISA-95, IEC 62264, ISO 22400, ISO 9001, SEMI E10/E79, IATF 16949)은 유료다. 이 노트는 표준 기관이나 판매처가 공개한 미리보기 PDF(서문, 범위, 목차, 용어 일부)를 직접 열어 확인한 범위까지만 "원문 확인"으로 적었다.

열지 못한 곳: gartner.com 용어집과 Market Guide(HTTP 403), iso.org 표준 목록(403), semi.org(403), gs1.org 웹 페이지(403, PDF는 열림), sciencedirect.com(403), sap.com 제품 페이지(403), mesa.org(폐쇄되어 ISA로 넘어감), smart-factory.kr(자바스크립트 화면이라 읽히지 않음), sbmi.korcham.net과 miracom.co.kr(접속 거부).

## 먼저 알아 둘 2026년의 변화: MESA International이 문을 닫았다

- MESA International(Manufacturing Enterprise Solutions Association)은 2026년 6월 30일자로 운영을 끝냈고, 교육 프로그램과 콘텐츠는 ISA(International Society of Automation)가 넘겨받았다. ISA 보도자료(2026-06-30, Durham, N.C.)에 따르면 MESA 회원은 2026년 말까지 무료로 ISA 회원으로 옮길 수 있다. MESA 의장 Khris Kammer는 ISA-95와 ISA-88이 MESA 교육 내용의 기술적 토대였다고 말했다. [표준·협회, 원문 확인] — [ISA 보도자료](https://www.isa.org/news-press-releases/2026/june/isa-announces-assumption-of-mesa-content), [mesa.org가 넘어가는 안내 페이지](http://programs.isa.org/isa-receives-mesa-international-content)
- 그래서 mesa.org의 문서 주소(예: "History of the MESA Models")는 2026년 11월 현재 ISA 안내 페이지로 넘어간다. MESA 모델을 인용할 때 "MESA가 정의한다"가 아니라 "MESA가 정의했다(1997)"로 과거형을 쓰고, 현재 보관처가 ISA라는 점을 밝히는 편이 정확하다. [추론]
- 보도자료는 MESA 모델(MESA-11, c-MES 등)을 ISA가 앞으로 어떻게 유지할지는 말하지 않는다. [원문 확인, 해당 내용 없음]

---

## 1. MES의 정의, 용어의 기원, MESA-11, MOM과의 관계

### Takeaway

MES는 "주문이 현장에 내려온 때부터 완제품이 나올 때까지, 현장에서 일어나는 일을 일어나는 그 시각에 안내하고 기록하는 정보 시스템"이다. 용어는 1990년대 초 AMR Research가 만들었고(1990년이라는 자료와 1992년이라는 자료가 갈린다), MESA가 1997년 백서에서 11개 기능으로 범위를 정했다. ISA-95는 같은 영역을 제품 이름이 아닌 활동의 이름인 MOM(Manufacturing Operations Management)으로 부른다. MES는 제품 범주, MOM은 Level 3 활동 전체다.

### Cited Findings

**MESA의 정의 (1997)**

- MESA International White Paper Number 6 "MES Explained: A High Level Vision"(1997년 9월 발행)의 정의 원문: "Manufacturing Execution Systems (MES) deliver information that enables the optimization of production activities from order launch to finished goods. Using current and accurate data, MES guides, initiates, responds to, and reports on plant activities as they occur." 이어서 변화에 대한 빠른 대응과 비부가가치 활동 감소, 그리고 "bi-directional communications"로 기업과 공급망에 생산 정보를 준다는 문장이 붙는다. [표준·협회 문서의 비공식 사본, 원문 확인] — [pdfcoffee.com에 올라온 백서 사본](https://pdfcoffee.com/mes-explained-pdf-free.html)
  - 주의: MESA 공식 배포본이 아니라 문서 공유 사이트에 올라온 사본의 본문을 읽은 것이다. 같은 백서가 대학 서버(cpdee.ufmg.br)와 Scribd에도 있으나 앞의 것은 접속이 안 됐고 뒤의 것은 본문이 읽히지 않았다. 정의 문장은 2006년 Automation World 기사가 인용한 문구와 일치한다.
- 같은 백서는 MES의 시간 감각을 이렇게 적는다: 현장은 빨리 바뀌므로 MES 정보의 적시성이 핵심 이점이고 "response in seconds or minutes"를 가능하게 한다. [같은 출처, 원문 확인]
- 같은 백서는 제조 정보 시스템을 여섯 범주로 나눈다: ERP(재무, 주문 관리, 생산·자재 계획), SCM(예측, 유통·물류, 운송, 고급 계획), SSM(Sales and Service Management), P&PE(Product and Process Engineering: CAD/CAM, PDM), Controls(DCS, PLC, DNC, SCADA 등 "제품이 만들어지는 방식을 제어"하는 하드웨어·소프트웨어), MES("plant-wide information systems"). MES는 나머지 다섯 범주 모두와 닿는다고 설명한다(MES Context Model). [같은 출처, 원문 확인]

**Gartner의 정의**

- Gartner 용어집의 정의(검색 결과에 나온 문구): "Manufacturing execution systems (MESs) manage, monitor and synchronize the execution of real-time, physical processes involved in transforming raw materials into intermediate and/or finished goods. They coordinate this execution of work orders with production scheduling and enterprise-level systems." Gartner의 Market Guide 발췌는 Gartner가 말하는 MES에 자동화 계층(SCADA, HMI, PLC)이 들어가지 않는다고 적는다. [분석 기관, 요약만. gartner.com이 HTTP 403이라 원문을 열지 못했다] — [Gartner 용어집](https://www.gartner.com/en/information-technology/glossary/manufacturing-execution-systems-mes)
- Gartner는 "Market Guide for Manufacturing Execution Systems"를 2026년 3월 23일에 냈다(저자 Jake Cunningham, Christian Hestermann). 이 사실은 Siemens 블로그가 전한 것이다. [벤더 공식 문서가 전한 분석 기관 자료, 원문 확인(블로그), Gartner 원문은 유료] — [Siemens Opcenter 블로그, 2026-05-15](https://blogs.sw.siemens.com/opcenter/2026-gartner-market-guide-for-manufacturing-execution-systems-how-ai-is-shaping-mes-and-where-opcenter-adds-customer-value/)

**용어의 기원**

- "MES"라는 개념은 보스턴의 AMR Research가 1992년에 세웠고, MES를 기업 시스템과 제어 시스템 사이에 있는 "the execution layer of manufacturing applications"로 설명했다. [언론, 원문 확인] — [Automation World, Keith Unger, "MES Definition Work Continues", 2006-03-01](https://www.automationworld.com/products/control/news/13302768/mes-definition-work-continues)
- 한국 논문은 "1990년 초 미국 보스턴의 컨설팅회사 AMR(Advanced Manufacturing Research)사에서 최초로 소개"되었고 "제조업의 시스템 계층 구조를 계획-실행-제어의 3계층으로 구분하여 실행의 기능을 MES로 정의"했다고 쓴다. [학술·교재, 원문 확인] — [손재율, "자동차 부품 프레스공정의 생산시스템 구축", 한국기계가공학회지 8(3), 2009](https://koreascience.kr/article/JAKO200908151981426.pdf)
- 1990년이라는 자료도 있다(1997년 MD&DI 칼럼). [언론, 요약만. 페이지가 403] — [MD&DI](https://www.mddionline.com/manufacturing/manufacturing-execution-systems)
- 정리: "1990년대 초 AMR Research"까지는 여러 자료가 일치한다. 정확한 연도는 1990과 1992로 갈리고, AMR의 원 보고서는 이 조사에서 찾지 못했다. AMR Research는 뒤에 Gartner에 인수되었다고 알려져 있으나(검색 요약에 "now part of Gartner"로 나옴) 인수 사실을 직접 다룬 출처는 열지 않았다. [요약만]

**MESA-11 (백서 Appendix A, 1997). 열한 개 기능과 한 줄 설명**

아래 이름과 순서는 백서 Appendix A "MES Functions"에 인쇄된 그대로이고, 설명은 백서 문장을 줄여 옮긴 것이다. [표준·협회 문서의 비공식 사본, 원문 확인] — [백서 사본](https://pdfcoffee.com/mes-explained-pdf-free.html)

| # | 기능 이름 (원문) | 백서의 설명 요약 |
| --- | --- | --- |
| 1 | Resource Allocation and Status | 설비, 공구, 작업자 숙련, 자재, 문서처럼 작업을 시작하려면 있어야 하는 자원을 관리한다. 자원의 이력과 실시간 상태를 주고, 예약과 배정을 한다 |
| 2 | Operations/Detail Scheduling | 우선순위, 속성, 레시피에 따라 작업 순서를 정한다(예: 색상 순서로 줄 세워 셋업을 줄임). 유한 능력(finite) 기준이고 교대 패턴에 맞춘다 |
| 3 | Dispatching Production Units | job, order, batch, lot, work order 단위의 흐름을 관리한다. 해야 할 순서대로 보여 주고 현장 사건에 따라 실시간으로 바꾼다. 재작업 처리와 버퍼로 WIP 양을 조절한다 |
| 4 | Document Control | 작업 지침, 레시피, 도면, 표준작업절차, 파트 프로그램, 배치 기록, 설계 변경 통지, 교대 간 전달 사항 같은 기록·양식을 관리하고 작업자나 설비 제어기로 내려 보낸다. "as planned"와 "as built" 정보를 다룬다 |
| 5 | Data Collection/Acquisition | 생산 단위에 붙는 기록을 채울 생산 데이터와 공정값(parametric data)을 현장에서 수동 또는 설비에서 자동으로, 분 단위로 최신인 상태로 모은다 |
| 6 | Labor Management | 사람의 상태를 분 단위로 최신으로 준다. 근태, 자격(certification) 추적, 간접 작업 추적(활동 기준 원가의 바탕)을 포함한다 |
| 7 | Quality Management | 현장에서 모은 측정값을 실시간 분석해 품질을 관리하고 문제를 찾아낸다. SPC/SQC, 오프라인 검사 관리, LIMS의 분석을 포함할 수 있다 |
| 8 | Process Management | 생산을 감시하고 자동으로 바로잡거나 작업자의 판단을 돕는다. 허용 범위를 벗어난 공정 변화를 알리는 알람 관리를 포함할 수 있다 |
| 9 | Maintenance Management | 설비와 공구를 쓸 수 있게 유지하는 활동을 추적·지시한다. 정기·예방 보전 일정과 즉시 문제에 대한 대응, 과거 문제 이력을 포함한다 |
| 10 | Product Tracking and Genealogy | 작업물이 지금 어디에 있고 어떤 상태인지 보여 준다. 누가 작업 중인지, 구성 자재의 공급자·lot·serial number, 현재 생산 조건, 알람·재작업 같은 예외를 담는다. 이 기록이 각 완제품의 구성품과 사용 이력의 추적성을 준다 |
| 11 | Performance Analysis | 실제 운영 결과를 분 단위로 최신인 상태로 보고하고 과거 이력, 기대 결과와 비교한다. 자원 가동률, 자원 가용성, 제품 단위 사이클 타임, 일정 준수, 표준 대비 성과를 잰다 |

- 발행 연도에 대한 주의: 백서 자체의 날짜는 1997년 9월이다. 2021년 Control.com 기사와 2025년 Tulip 블로그는 "1997년에 MESA-11"이라고 쓴다. 한편 검색 요약에 나온 MESA의 모델 연혁 페이지는 원래의 MESA-11 모델이 1996년에 나왔다고 한다(원문은 mesa.org 폐쇄로 열지 못함). 안전한 표현은 "MESA-11(백서 6번, 1997년 9월)"이다. [언론/벤더 블로그는 원문 확인, MESA 연혁 페이지는 요약만] — [Control.com, Antonio Armenta, 2021-04-19](https://control.com/technical-articles/an-introduction-to-manufacturing-execution-systems-mes/), [Tulip 블로그, 2025-04-09](https://tulip.co/blog/mes-isa-95-mes-11-cmes-namur/)
- 두 번째 기능의 이름은 자료마다 다르게 옮겨진다. 백서에는 "Operations/Detail Scheduling"으로 인쇄되어 있고, Rockwell(Plex) 자료 등은 "Operations/Detailed Sequencing"이라고 쓴다. [백서는 원문 확인, Rockwell 자료는 요약만(PDF가 403)]

**이후의 MESA 모델**

- 2004년 c-MES(Collaborative MES): MESA-11에 더해 MES가 다른 업무 영역(공급망, 고객, ERP, PLM, 제어 등)과 어떻게 이어지는지를 다루는 층을 붙였다. [언론, 원문 확인] — [Control.com](https://control.com/technical-articles/an-introduction-to-manufacturing-execution-systems-mes/). 벤더 블로그도 같은 내용을 쓴다. [벤더 블로그, 원문 확인] — [Tulip](https://tulip.co/blog/mes-isa-95-mes-11-cmes-namur/)
- 2008년 모델: production, production operations, business operations, strategic initiatives의 층을 두고, 목표는 위에서 아래로, 결과는 아래에서 위로 흐른다고 그린다. Control.com 기사는 이것을 2021년 당시의 "current model"이라고 불렀다. [언론, 원문 확인] — [Control.com](https://control.com/technical-articles/an-introduction-to-manufacturing-execution-systems-mes/)
- Smart Manufacturing Model: MESA의 가장 최근 모델로 Strategic Initiatives Guidebook 일곱 권과 함께 나왔다고 하며, 한 2차 자료는 2022년이라고 한다. [요약만. MESA 원문은 폐쇄로 확인 불가, 연도는 2차 자료 하나에만 나옴]

**MES와 MOM**

- ISO 22400-2:2014의 서문: "MOM, sometimes referred to as manufacturing execution systems (MES), models four major categories of operations management"이고 네 범주는 production, maintenance, quality, inventory operations management다. 같은 서문은 "Manufacturing operations management (MOM) is a term used in IEC 62264"라고 적는다. [표준·협회, 원문 확인(공개 미리보기 PDF)] — [ISO 22400-2:2014 미리보기](https://cdn.standards.iteh.ai/samples/54497/10e33d2a34c144558b5e3024ee5e1cb0/ISO-22400-2-2014.pdf)
- OPC Foundation의 ISA-95 요약은 네 영역을 맡는 시스템을 이렇게 짝짓는다: MES는 "management of production operations", LIMS는 품질 시험과 시험실 관리, WMS(또는 탱크 팜 시스템)는 "inventory operations", 자산 관리나 CMMS는 "maintenance operations". 이 넷을 묶어 MOM이라 하고, 자동화 위와 전사 시스템 아래에 있으며 사이트나 구역(area)에 속한다. [표준·협회, 원문 확인] — [OPC 10030 4.2 ISA-95 Summary](https://reference.opcfoundation.org/specs/OPC-10030/4.2)
- 2006년 Automation World 기사는 MOM을 "the modern equivalent of MES"라고 불렀다. [언론, 원문 확인] — [Automation World](https://www.automationworld.com/products/control/news/13302768/mes-definition-work-continues)
- 2000년에 ANSI/ISA-95가 MESA 모델과 Purdue Reference Model을 합쳤다는 설명이 Wikipedia에 있다(근거로 2006년 학술서를 인용). [위키류 2차 자료, 원문 확인] — [Wikipedia, Manufacturing execution system](https://en.wikipedia.org/wiki/Manufacturing_execution_system)

### Inferences

- 면접용 한 문장: "MES는 제품 범주의 이름이고, ISA-95는 같은 영역을 MOM이라는 활동의 이름으로 정의한다. 좁게 쓰면 MES는 MOM 네 영역 가운데 생산 운영을 맡는 시스템이고(OPC 10030의 짝짓기), 넓게 쓰면 MOM 전체를 가리킨다(ISO 22400 서문). 시중의 MES 제품은 보통 품질, 보전, 재고 기능 일부를 함께 담는다." 마지막 문장은 MESA-11에 Quality Management, Maintenance Management가 들어 있다는 사실에서 나온 추론이다.
- MESA-11과 ISA-95 Part 3의 여덟 활동(2절)은 거의 겹친다. MESA-11이 "무엇을 사는가"의 목록이라면 ISA-95는 "어떤 활동이 있고 그 사이에 무엇이 오가는가"의 모델이다.

### Gaps

- MESA 공식 배포본으로 백서를 확인하지 못했다(비공식 사본).
- Gartner 정의는 원문을 열지 못했다. 본문에 인용하려면 사람이 브라우저로 한 번 확인해야 한다.
- AMR Research의 원 보고서와 정확한 연도(1990 또는 1992)를 확인하지 못했다.
- c-MES와 2008년 모델, Smart Manufacturing Model은 MESA 원문이 아니라 언론·벤더 글과 검색 요약에 기댔다.

---

## 2. ISA-95 / IEC 62264

### Takeaway

ISA-95(국제 표준명 IEC 62264)는 제조 기업의 활동을 Level 0~4로 나누고, 표준의 초점을 Level 3(MOM)과 Level 4(사업 계획·물류) 사이의 인터페이스에 둔다. 층을 가르는 실질 기준은 시간 틀이다. Level 3은 네 운영 영역(생산, 보전, 품질, 재고)마다 같은 여덟 활동을 갖는다. Level 4와 3 사이에는 생산 능력, 제품 정의, 생산 일정, 생산 실적 정보가 오간다. 표준은 "Purdue Reference Model for CIM"을 바탕으로 했다고 스스로 밝힌다.

### Cited Findings

**표준의 정체와 구성**

- ISA-95는 ANSI/ISA-95 또는 IEC 62264로도 불리며, 아키텍처는 Purdue Reference Model 위에 서 있다. 표준은 주로 Level 3과 Level 4 사이의 인터페이스를 다룬다. 구성은 Part 1 Models and Terminology(2025), Part 2 Objects and Attributes(2018), Part 3 Activity Models of Manufacturing Operations Management(2013), Part 4(2018), Part 5 Business-to-Manufacturing Transactions(2018), Part 6 Messaging Service Model(2014), Part 7 Alias Service Model(2017), Part 8 Information Exchange Profiles(2020). Part 4~8의 연도는 페이지 본문이 아니라 링크 주소에서 읽은 것이다. [표준·협회, 원문 확인] — [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- IEC 62264-1:2013(2판)의 서문: 이 표준은 "the Purdue Reference Model for CIM (hierarchical form) as published by ISA"에 바탕을 둔다. 범위는 Level 3(MOM 영역)과 그 활동, Level 3 안과 Level 3-Level 4 사이의 인터페이스 내용과 트랜잭션이고, "The interface content between Level 3 and Level 2 is only briefly discussed." [표준·협회, 원문 확인(공개 미리보기 PDF)] — [IEC 62264-1:2013 미리보기](https://www.vde-verlag.de/iec-normen/preview-pdf/info_iec62264-1{ed2.0}b.pdf)
- 같은 서문은 표준의 의도가 "통합 방법이 하나뿐이라고 말하려는 것"도 "사용자에게 지금의 방식을 버리라고 강요하려는 것"도 아니라고 적는다. [같은 출처, 원문 확인]
- ISA-95는 추상 모델이고 구현을 주지 않는다. B2MML이 그 XML 구현이다(OPC 문서는 "MESA created B2MML"이라고 쓴다). [표준·협회, 원문 확인] — [OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2)

**Level 0~4와 시간 틀**

| Level | 표준 쪽 설명 | 시간 틀 | 사출성형 공장의 예 (추론) |
| --- | --- | --- | --- |
| 0 | 물리 공정 그 자체. ISA 페이지는 "기계와 현장 자산" | 출처에 명시 없음 | 수지가 녹아 금형에 채워지고 식어 굳는 과정, 사출기와 금형이라는 물건 |
| 1 | 공정을 감지하고 조작하는 것. 센서, 액추에이터, 밸브 | 출처에 명시 없음 | 금형 온도 센서, 사출 압력 센서, 히터, 유압 밸브와 서보 |
| 2 | 감시와 감독 제어. PLC, DCS 등. 응답 시간 1초 미만 | 1초 미만 | 사출기 컨트롤러(성형 조건으로 사이클을 돌림), 설비의 HMI 패널 |
| 3 | Manufacturing Operations Management. 작업 배분, 상세 일정, 추적, 보전·품질·재고 이동 | 일, 교대, 시간, 분, 초 | MES: 작업지시를 설비에 내리고, 사이클을 모아 생산실적을 집계하고, 검사 결과와 자재 LOT 투입을 기록 |
| 4 | Business Planning and Logistics. ERP의 물류 시스템이 자동화 | 월, 주, 일 | ERP: 수주, 생산 계획, 재고 장부, 구매, 출하, 원가 |

- 표의 "표준 쪽 설명"과 "시간 틀"의 출처: Level 2는 응답 1초 미만이고 PLC, DCS, OCS로 구현한다. Level 3은 "일, 교대, 시간, 분, 초"의 시간 틀로 움직이고 Level 4는 "월, 주, 일"로 움직인다. Level 3에서 "실시간"은 현장 사건 뒤 몇 초 안에 정보가 있다는 뜻이고, Level 4에서는 매일 또는 교대가 끝난 뒤 몇 시간 안에 있다는 뜻이다. [표준·협회, 원문 확인] — [OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3), [ISA, ISA-95 Standard](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard)
- ISA95의 기능 모델은 제조 활동을 "지원하는 시스템과 무관하게" 시간 지평에 따라 다섯 수준으로 나눈다. 실시간 제어처럼 시간에 민감한 기능은 마이크로초나 밀리초, 덜 민감한 기능은 일이나 주 단위다. [표준·협회 간행물, 원문 확인] — [ISA InTech 2021년 10월호, Dennis Brandl·Charlotta Johnsson, "Beyond the Pyramid"](https://www.isa.org/intech-home/2021/october-2021/features/beyond-the-pyramid-using-isa95-for-industry-4-0-an)
- Level 0과 Level 1의 시간 틀을 숫자로 적은 문장은 열어 본 출처에서 찾지 못했다. [해당 내용 없음]
- 사출성형 예의 근거: 한국 스마트공장 참조모델은 사출기의 관리 항목을 금형 내부·표면 온도, 실린더·냉온수 온도, 계량·사출·보압 속도, 사출·보압·배압 압력, 사출·보압·냉각 시간으로 들고 "상·하한 오차 관리"와 "성형조건 관리"를 한다고 적는다. Level 배치 자체는 이 노트의 추론이다. [정부·공공기관, 원문 확인] — [스마트공장추진단, 스마트공장 참조모델 3차 개정증보판 v3.1, 2017-07-31](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf) (괴산군청 게시 사본, 317쪽)

**SCADA는 몇 층인가**

- ISA의 소개 페이지는 Level 3 설명에 MES와 함께 SCADA를 든다. OPC 10030도 Level 3을 받치는 시스템으로 SCADA, 배치 제어, 히스토리언, 레시피·문서 관리, 상세 일정, 작업 배분, 작업·제품 추적을 나열한다. [표준·협회, 원문 확인] — [ISA](https://www.isa.org/standards-and-publications/isa-standards/isa-95-standard), [OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)
- 한편 MESA 백서(1997)는 SCADA를 PLC, DCS와 같은 "Controls" 범주에 넣고, Gartner Market Guide 발췌는 MES에서 SCADA, HMI, PLC를 뺀다. 시중 자료는 SCADA를 흔히 Level 2에 둔다. [MESA 백서는 원문 확인, Gartner는 요약만]
- 본문에서는 SCADA의 층을 단정하지 말고 "감독 제어이므로 Level 2로 그리는 자료가 많지만 ISA의 소개 페이지는 Level 3에 든다"고 적는 편이 안전하다. [추론]

**Level 3의 네 운영 영역과 여덟 활동**

- ISO 22400-2:2014 서문(IEC 62264-3을 요약): MOM은 네 범주로 나뉜다. production operations management, maintenance operations management, quality operations management, inventory operations management. 각 범주의 활동 모델은 여덟 활동을 갖는다: detailed scheduling, dispatching, execution management, resource management, definition management, tracking, data collection, analysis. "These activities apply to production operations, quality operations, inventory operations and maintenance operations." [표준·협회, 원문 확인] — [ISO 22400-2:2014 미리보기](https://cdn.standards.iteh.ai/samples/54497/10e33d2a34c144558b5e3024ee5e1cb0/ISO-22400-2-2014.pdf)
- ANSI/ISA-95.00.03-2013(Part 3)의 범위: Level 3 기능인 MOM의 활동 모델과 "Level 3 활동들 사이에 교환되는 데이터 일부의 식별"로 한정된다. 모델링한 활동은 Level 4와 Level 2 사이에서 움직인다. 용어 정의의 예: inventory operations management는 "activities within Level 3 of a manufacturing facility which coordinate, direct, manage and track inventory and material movement within manufacturing operations". [표준·협회, 원문 확인(ISA 공개 미리보기 PDF)] — [ISA-95.00.03-2013 미리보기](https://www.isa.org/getmedia/506c4c83-c2d3-4807-83e7-682fd98c17f8/ISA-95-00-03-2013-preview.pdf)
- 같은 미리보기의 개정 내역: 2013년판에서 데이터 이름이 Part 4에 맞춰 바뀌었다. Detailed Production Schedule → Work Schedule, Production Dispatch List → Job list, Production Work Order와 Work Order → Job Order, 그리고 "작업을 어떻게 하는지 정의하는 객체"인 Work Master가 추가됐다. [같은 출처, 원문 확인]
- 같은 미리보기의 서문: 이 표준의 의도는 MOM을 구현하는 방법이 하나뿐이라고 말하는 것이 아니고, 자동화 정도와 관계없이 적용된다. [같은 출처, 원문 확인]
- Wikipedia는 Part 3이 Level 3 활동을 "production, quality, logistics, maintenance" 네 운영으로 나눈다고 쓴다(재고를 logistics로 옮긴 표현). [위키류 2차 자료, 원문 확인] — [Wikipedia](https://en.wikipedia.org/wiki/Manufacturing_execution_system)

**Level 3과 Level 4 사이에 오가는 정보**

- IEC 62264-1:2013의 목차 8.3 "Production operations management information" 아래에 8.3.2 Production capability information, 8.3.3 Product definition information, 8.3.4 Production schedule and production performance information이 있다. 서문은 Clause 8이 "Level 4의 응용과 Level 3의 응용 사이에 교환되는 정보 구조의 범주"를 기술한다고 적는다. [표준·협회, 원문 확인(목차와 서문)] — [IEC 62264-1:2013 미리보기](https://www.vde-verlag.de/iec-normen/preview-pdf/info_iec62264-1{ed2.0}b.pdf)
- 같은 목차의 6.5 Information flows에는 31개 흐름이 나열된다. 예: Schedule, Production from plan, Production capability, Material and energy inventory, Production performance and costs, Quality assurance results, Finished goods inventory, Process data, Maintenance requests와 responses, Production order, Release to ship. [같은 출처, 원문 확인(목차)]
- 정보를 기술하는 자원 모델은 넷이다: 자재(material class, material definition, material lot), 설비(equipment), 물리 자산(physical asset), 인력(personnel과 역할·자격). 예로, 설비의 "역할"과 물리 자산을 나누는 이유를 OPC 문서는 온도 전송기를 교체하면 일련번호는 바뀌지만 태그(TT-101)는 그대로라는 예로 설명한다. [표준·협회, 원문 확인] — [OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2)
- 설비 계층: Enterprise → Site → Area → Work center → Work unit. 이산 생산에서는 work center가 production line, work unit이 work cell이다. [표준·협회, 원문 확인(IEC 62264-1 목차 5.3, ISO 22400-2 서문)] — 위 두 미리보기
- ISO 22400-2의 KPI는 Level 3에서 만들어지고 "일부가 Level 4로 넘어가며", 계산에는 Level 2와 1의 값이 필요할 수 있다. [표준·협회, 원문 확인] — [ISO 22400-2:2014 미리보기](https://cdn.standards.iteh.ai/samples/54497/10e33d2a34c144558b5e3024ee5e1cb0/ISO-22400-2-2014.pdf)

**피라미드는 표준의 요구가 아니다**

- InTech 2021년 10월호 기사: 계층형 피라미드는 기능 모델을 물리적으로 구현하는 전통적 방식일 뿐 ISA95가 요구하는 것이 아니다. Part 3의 네트워크형 활동 모델로 바꿔도 ISA95 준수를 잃지 않는다. 활동 모델은 "무엇이 일어나야 하는가"를 정의하고 "어느 시스템이 하는가"는 정의하지 않는다. [표준·협회 간행물, 원문 확인] — [ISA InTech](https://www.isa.org/intech-home/2021/october-2021/features/beyond-the-pyramid-using-isa95-for-industry-4-0-an)

### Inferences

- "네 범주"를 이 프로젝트의 말로 옮기면: 제품 정의는 품목, BOM, 금형과 금형-설비의 표준 사이클 타임. 생산 능력은 설비와 금형의 가용 시간. 생산 일정은 수주 줄 → 생산오더 → 작업지시. 생산 실적은 작업지시·교대 단위의 양품 수량, 자재 LOT 투입, 검사 결과, 재고 이동. 이 대응은 이전 조사 노트(`docs/research/2026-11-smart-factory-background/notes/isa95-erp-mes-and-global-trend.md`)의 추론을 이어받은 것이다.
- 사이클 로그(원시)와 생산실적(집계)을 다른 테이블에 두고 재고에는 생산실적만 반영하는 설계는, Level 3이 초 단위 사건을 다루고 Level 4는 교대·일 단위 결과만 받는다는 시간 틀 구분과 같은 생각이다.

### Gaps

- 네 범주의 정의 문장(8.3절 본문)과 여덟 활동 각각의 정의는 유료 본문이라 읽지 못했다. 목차, 서문, ISO 22400의 요약으로 이름만 확인했다.
- 최신 판에서 범주 이름이 "operations definition / capability / schedule / performance"로 일반화되었다고 알려져 있으나 이 조사에서는 확인하지 못했다. ISA-95 Part 1 2025년판의 변경 내용도 확인하지 못했다.
- Purdue 모델의 원전(Purdue Enterprise Reference Architecture)은 열지 않았다. IEC 62264-1 서문이 Purdue 모델에 바탕을 둔다고 밝힌 것까지만 확인했다.

---

## 3. MES가 날마다 실제로 하는 일: 기능과 남기는 데이터

### Takeaway

MES의 하루는 "위에서 받은 오더를 현장 단위의 작업으로 쪼개 내리고, 현장에서 일어난 사건을 받아 적고, 그것을 실적·품질·설비·이력으로 묶어 위로 올리는 것"이다. 기능마다 남는 데이터가 다르고, 그 데이터의 낱알(작업지시, LOT, 사이클, 교대)을 구분하는 것이 설계의 핵심이다.

### Cited Findings

아래 표의 "하는 일"은 MESA 백서 Appendix A와 한국 스마트공장 참조모델의 사출성형 기초 수준 기능 구성(322쪽)에 근거한다. "남기는 데이터"는 두 출처의 항목을 옮긴 것과 이 노트의 추론을 섞었고, 추론은 표 아래에 따로 밝혔다. [MESA 백서: 표준·협회 문서의 비공식 사본, 원문 확인 / 참조모델: 정부·공공기관, 원문 확인] — [백서 사본](https://pdfcoffee.com/mes-explained-pdf-free.html), [스마트공장 참조모델 v3.1](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)

| 기능 | 하는 일 | 남기는 데이터 | 근거 |
| --- | --- | --- | --- |
| 작업 배분(dispatch) | 오더를 설비·교대 단위의 작업으로 내리고, 현장 사건에 따라 순서를 바꾼다 | 작업지시(누가, 어느 설비·금형에서, 무엇을, 몇 개, 언제), 작업 시작·종료 기록 | MESA 3번. 참조모델: 생산지시, 작업지시 확정, 작업시작. ISA-95 Part 3의 Job Order, Job list |
| 상세 일정 | 유한 능력 기준으로 순서를 정해 셋업을 줄인다 | 설비별 작업 순서(Work Schedule) | MESA 2번. ISA-95 Part 3 |
| 생산 추적과 계수 | 무엇이 얼마나 만들어졌는지 센다 | 생산실적(작업지시·교대별 양품·불량 수량), 작업 현황 | MESA 5번, 10번. 참조모델: 생산실적등록, 생산일보 |
| 재공(WIP) | 공정 사이에 있는 물건의 양과 위치를 안다 | 공정별 재공 수량, 반제품 재고 | MESA 3번(버퍼로 WIP 조절). ISO 22400-2 약어표의 "WIP work in process inventory". 참조모델: 반제품 재고현황 |
| 계보(genealogy)와 LOT 추적 | 완제품이 어떤 자재 LOT로, 어느 설비에서, 어떤 조건으로 만들어졌는지 잇는다 | 자재 LOT 투입 기록, LOT-작업지시-완제품 연결, 예외(재작업 등) 이력 | MESA 10번. 참조모델: Lot 이력 추적, 원자재투입현황 |
| 품질 데이터 수집과 SPC | 검사 결과와 공정값을 받아 통계로 감시한다 | 검사 결과(시각, 유형, 수량), 측정값, 관리도, Cpk | MESA 7번. 참조모델: 실시간 품질검사, Xbar-R 분석, Cpk 분석 |
| 설비 상태와 비가동 추적 | 설비가 도는지 섰는지, 왜 섰는지 적는다 | 설비 상태 변화 사건, 비가동 구간과 사유 코드 | MESA 1번, 11번. 참조모델: 비가동전환, 비가동이력등록, 비가동코드, 설비고장코드 |
| 인력 | 누가 어느 작업을 했는지, 자격이 있는지 | 작업자별 작업 시간, 자격 기록 | MESA 6번. 참조모델: 근무편성표 |
| 보전 연계 | 예방 보전 일정과 고장 대응을 잇는다 | 보전 요청, 설비·금형 수리 이력 | MESA 9번. 참조모델: 설비 예방보전, 금형수리 이력 |
| 문서 관리 | 작업 지침, 레시피(성형 조건), 도면을 현장에 내린다 | 문서 개정 이력, "as planned"와 "as built" | MESA 4번 |
| 성과 분석 | 위 데이터를 KPI로 묶는다 | OEE, 수율, 불량률, 일정 준수율 | MESA 11번. ISO 22400. 참조모델: 수율분석, 불량분석, 설비효율 |

- 참조모델의 사출성형 기초 수준 구성은 상위 시스템과의 주고받기도 적는다. 수신: 기준정보, 생산계획. 송신: 생산실적, 작업현황, 검사실적, Lot 추적정보, 품질리포트. [정부·공공기관, 원문 확인] — [참조모델 322쪽](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)
- 같은 문서의 기준정보 목록: 공통코드, 공정코드, 작업장정보, 불량코드, 비가동코드, 설비고장코드, 작업목표율, 근무편성표, 금형대장, 사용자정보. 금형관리 기능으로 금형별 이력현황, 금형수리 이력, 금형위치 관리를 둔다. [같은 출처, 원문 확인]
- SPC의 뜻: 참조모델 용어집은 SPC를 "통계적 기법을 이용한 공정관리. Xbar-R 관리도, Cpk 등의 통계적 수단에 의한 공정상황 모니터링 및 수준 측정"이라고 적는다. NIST/SEMATECH 핸드북은 통계적 공정 관리의 바탕 개념이 공정에서 나온 데이터를 과거 데이터나 모델에서 계산한 관리 한계와 "비교"하는 것이라고 설명하고, 도구로 Shewhart, CUSUM, EWMA 관리도를 든다. [정부·공공기관, 원문 확인] — [참조모델 용어집](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf), [NIST/SEMATECH e-Handbook 6.1.2](https://www.itl.nist.gov/div898/handbook/pmc/section1/pmc12.htm)
- 벤더가 자사 MES의 기능을 묶는 방식의 예: 삼성SDS는 Nexplant MES를 스케줄링·디스패칭(계획 수립, 실시간 작업 할당), 생산 실행(투입부터 출하까지, 설비·인원·WIP·품질 통합 관리), 설비 제어(SEMI 표준 프로토콜 기반 설비 데이터 자동 수집과 원격 제어)로 소개한다. [벤더 공식 문서, 원문 확인] — [삼성SDS Nexplant MES](https://www.samsungsds.com/kr/mes/nexplant-mes.html)

### Inferences

- 표의 "남기는 데이터" 가운데 "설비 상태 변화 사건", "LOT-작업지시-완제품 연결", "작업자별 작업 시간"은 출처의 문구가 아니라 기능 설명에서 끌어낸 것이다.
- MESA-11에는 "재고" 기능이 따로 없다. 재공과 자재 투입은 MES가 알지만 재고 장부(현재고, 평가 금액)는 보통 ERP가 갖는다는 통념과 맞는다. 다만 ISA-95는 재고 운영을 Level 3의 네 영역 중 하나로 둔다. 창고 안의 이동은 Level 3, 장부는 Level 4라는 분담으로 설명할 수 있다. 이 분담을 직접 서술한 표준 문장은 확인하지 못했다.

### Gaps

- 기능별 "남기는 데이터"를 표로 정리한 1차 자료는 찾지 못했다. ISA-95 Part 2와 Part 4의 객체 모델이 그 역할을 하지만 유료 본문이다.

---

## 4. OEE

### Takeaway

OEE(Overall Equipment Effectiveness)는 가용성 × 성능 × 품질이다. 식의 뿌리는 일본 JIPM의 Seiichi Nakajima가 TPM의 지표로 내놓은 것이고, 반도체 업계는 SEMI E10·E79로, 국제 표준은 ISO 22400-2로 정리했다. 그러나 "계획 시간에서 무엇을 빼는가", "이상 사이클 타임을 무엇으로 잡는가"가 자료마다 달라 "하나로 합의된 식"은 아니다. 같은 공장 안에서도 정의를 문서로 고정하지 않으면 숫자를 비교할 수 없다.

### Cited Findings

**식과 세 요소 (가장 널리 쓰이는 설명, 벤더 Vorne의 oee.com)**

- Availability = Run Time ÷ Planned Production Time. Performance = (Ideal Cycle Time × Total Count) ÷ Run Time. Quality = Good Count ÷ Total Count. OEE = Availability × Performance × Quality. 간단 계산은 OEE = (Good Count × Ideal Cycle Time) ÷ Planned Production Time이다. [벤더 공식 문서, 원문 확인] — [oee.com, Calculating OEE (Vorne Industries)](https://www.oee.com/calculating-oee/)
- 정의: Planned Production Time = 교대 길이 − 휴식. Run Time = Planned Production Time − Stop Time. Stop Time은 "돌 예정이었는데 돌지 않은 모든 시간"이고 고장 같은 비계획 정지와 품목 교체 같은 계획 정지를 모두 포함한다. Ideal Cycle Time은 "최적 조건에서 낼 수 있는 가장 빠른 사이클 타임". Good Count는 재작업 없이 처음에 통과한 수량. [같은 출처, 원문 확인]
- 세 요소로 나눠 계산하는 까닭: 간단 계산은 숫자 하나만 주고 손실의 성격을 알려 주지 않는다. [같은 출처, 원문 확인]
- 예: 가용성 90% × 성능 95% × 품질 99% ≈ 85%. 같은 사이트는 "world-class OEE"를 "mythical"한 목표라고 부른다. [벤더 공식 문서, 원문 확인] — [oee.com](https://www.oee.com/)

**Six Big Losses**

- Vorne의 이름과 대응: Equipment Failure, Setup and Adjustments(가용성 손실) / Idling and Minor Stops, Reduced Speed(성능 손실) / Process Defects, Reduced Yield(품질 손실). [벤더 공식 문서, 원문 확인] — [oee.com, Six Big Losses](https://www.oee.com/oee-six-big-losses/)
- 미국 EPA의 TPM 소개 페이지는 OEE를 "TPM index"라 부르고 가용성, 성능, 품질률을 곱한다고 설명한다. 표의 "Six major losses"는 unexpected breakdown losses, set-up and adjustment losses, stoppage losses, speed losses, quality defect losses, equipment and capital investment losses다. 여섯째가 Vorne의 것(수율 저하)과 다르고, 같은 페이지 본문에는 "five major losses"라는 표현도 있다. [정부·공공기관, 원문 확인] — [US EPA, Lean Thinking and Methods - TPM](https://www.epa.gov/lean/lean-thinking-and-methods-tpm)
- Wikipedia는 여섯 손실을 Waiting, Breakdowns / Minor Stops, Reduced Speed / Scrap, Rework로 적는다. 이름이 자료마다 다르다는 예다. [위키류 2차 자료, 원문 확인] — [Wikipedia, Overall equipment effectiveness](https://en.wikipedia.org/wiki/Overall_equipment_effectiveness)

**식의 출처**

- Nakajima와 TPM: OEE는 JIPM(Japan Institute of Plant Maintenance)의 Seiichi Nakajima가 TPM의 핵심 요소로 처음 기술했고 1982년 책 "TPM tenkai"(JIPM, 도쿄)에 나온다. TPM 자체는 JIPM이 1971년에 내놓았다. 1980년대 말 Productivity Press가 영어판 "Introduction to TPM"과 "TPM Development Program"을 냈다. [위키류 2차 자료 성격의 전문 사이트, 원문 확인. Nakajima의 책 자체는 열지 않음] — [OEE Academy, History of OEE and TPM (Arno Koch)](https://oee.academy/oee-academy/history-of-oee-and-tpm/), [Wikipedia](https://en.wikipedia.org/wiki/Overall_equipment_effectiveness) (참고문헌: Nakajima, TPM Development Program, Productivity Press, 1989)
- SEMI: SEMI E10은 "Specification for Definition and Measurement of Equipment Reliability, Availability, and Maintainability (RAM) and Utilization"이고 관찰 기간의 모든 시간을 서로 겹치지 않는 여섯 기본 설비 상태로 나눈다. SEMI E79는 "Specification for Definition and Measurement of Equipment Productivity"이고 OEE를 포함한 설비 생산성 지표와 계산을 정의한다. E10의 상태별 시간이 E79 계산의 입력이 된다. [표준·협회, 요약만. semi.org가 403이라 원문을 열지 못했고 표준 본문은 유료] — [SEMI, equipment performance metrics](https://semi.org/en/products-services/standards/step/equipment-performance-metrics), [SEMI E10 판매 페이지](https://store-us.semi.org/products/e01000-semi-e10-specification-for-definition-and-measurement-of-equipment-reliability-availability-and-maintainability-ram-and-utilization)
  - 주의: 검색 요약에서 E79의 OEE는 "overall equipment efficiency"로 적혀 있었다. Nakajima 계열의 "effectiveness"와 낱말이 다르다. 원문으로 확인하지 못했으므로 단정하지 않는다.
- ISO 22400-2:2014 "Automation systems and integration — Key performance indicators (KPIs) for manufacturing operations management — Part 2: Definitions and descriptions"(초판 2014-01-15, ISO/TC 184/SC 5)는 KPI를 식, 요소, 시간 특성, 단위로 기술한다. 약어표에 OEE(overall equipment effectiveness), NEE(net overall equipment effectiveness index)가 있고, 목차에 "Annex B (informative) Alternative OEE calculation based on loss time model"이 있다. 표준 스스로 대안 계산을 부록에 싣고 있다는 뜻이다. [표준·협회, 원문 확인(공개 미리보기 PDF: 표지, 목차, 서문, 용어, 5.1절 일부)] — [ISO 22400-2:2014 미리보기](https://cdn.standards.iteh.ai/samples/54497/10e33d2a34c144558b5e3024ee5e1cb0/ISO-22400-2-2014.pdf)
- ISO 22400-2의 시간 요소 정의(5.1절): Planned busy time(PBT) = planned operation time − planned downtime. Actual production time(APT) = 작업 단위가 실제로 생산하고 있는 시간이고 "It includes only the value-adding functions". Actual unit processing time(AUPT) = APT + actual unit setup time. Actual unit busy time(AUBT) = AUPT + actual unit delay time. Planned run time per item(PRI) = 한 단위를 만드는 계획 시간. [같은 출처, 원문 확인]
- ISO 22400 기호를 쓴 OEE 식: OEE = Availability × Effectiveness × Quality rate, Availability = APT / PBT, Effectiveness = PRI × PQ / APT, Quality rate = GQ / PQ. PBT와 PRI는 보통 설비가 아니라 MES나 ERP에서 와야 한다. 이 식은 ISO 22400 본문(6절, 미리보기에 없음)이 아니라 같은 기호를 쓰는 OPC UA 공작기계 규격의 부록에서 확인했다. 그 페이지가 ISO 22400을 인용하는지는 열어 본 발췌에서 확인하지 못했다. [표준·협회, 원문 확인] — [OPC 40501-1 (OPC UA for Machine Tools) v1.02 Annex C.2.4](https://reference.opcfoundation.org/specs/OPC-40501-1/c-2-4)
  - 식을 곱하면 APT와 PQ가 지워져 OEE = PRI × GQ / PBT가 된다. Vorne의 간단 계산(이상 사이클 타임 × 양품 수 ÷ 계획 시간)과 같은 모양이다. [추론, 산술]
- Wikipedia는 OEE 정의의 근거로 ISO 22400-2:2014와 VDI 3423을 들고, ISO 22400이 서로 맞지 않아 보이는 두 버전을 싣는다고 적으며 Schiraldi·Varisco(2020, Computers & Industrial Engineering 145, "Overall Equipment Effectiveness: consistency of ISO standard with literature")를 인용한다. [위키류 2차 자료, 원문 확인. 논문은 403으로 열지 못함] — [Wikipedia](https://en.wikipedia.org/wiki/Overall_equipment_effectiveness)

**흔한 변형과 비판**

- TEEP(Total Effective Equipment Performance) = OEE × 부하율(계획 시간 ÷ 달력 시간). 달력 시간 전체를 분모로 삼는다. [위키류 2차 자료, 원문 확인] — [Wikipedia](https://en.wikipedia.org/wiki/Overall_equipment_effectiveness)
- 비판(같은 Wikipedia 정리): "85%가 세계 수준"이라는 숫자는 흔히 잘못 쓰인다. OEE는 부서나 공장 단위로 합산하거나 벤치마크하기에 맞지 않는다(두 교대가 같은 56%라도 구성 요소가 전혀 다를 수 있다). 작업자 평가 지표가 아니다. 품목 교체가 OEE를 낮추므로 배치를 키우려는 유인이 생긴다. 숫자를 꾸밀 수 있다. [위키류 2차 자료, 원문 확인]
- 계획 정지를 어디에 넣는가가 갈린다. Vorne은 품목 교체(계획 정지)를 Stop Time에 넣어 가용성을 깎고, 휴식은 Planned Production Time에서 뺀다. ISO 22400은 분모인 PBT에서 planned downtime을 빼고(계획 보전에 쓸 수 있다고 주석), 셋업 시간은 APT에 들어가지 않으므로 가용성을 깎는다. [oee.com과 ISO 미리보기, 원문 확인. 두 정의를 견준 것은 이 노트의 추론]

### Inferences

- 사출성형에서 계산할 때 걸리는 지점: (1) 수량은 사이클 수가 아니라 사이클 수 × 캐비티 수다. Ideal Cycle Time을 "사이클당"으로 잡으면 Total Count도 사이클 수로, "개당"으로 잡으면 수량으로 맞춰야 한다. (2) 이상 사이클 타임을 금형-설비 관계의 표준 사이클 타임으로 잡을지, 관측된 최단값으로 잡을지에 따라 성능이 100%를 넘을 수 있다. (3) 설비는 불량을 모르므로 품질 요소는 사이클 로그가 아니라 검사 결과에서 온다. (4) 금형 교체와 예열을 계획 정지로 볼지 가용성 손실로 볼지 정해야 한다. 이 네 가지는 출처의 문장이 아니라 위 정의들을 이 프로젝트에 대입한 추론이다.
- 면접용 문장: "OEE는 가용성, 성능, 품질의 곱이고 Nakajima의 TPM에서 나왔다. 표준으로는 ISO 22400-2와 SEMI E79가 있다. 다만 분모가 되는 계획 시간과 이상 사이클 타임의 정의가 조직마다 달라서, 숫자보다 정의를 먼저 물어야 한다."

### Gaps

- Nakajima의 책, SEMI E10·E79 본문, ISO 22400-2의 6절(KPI 식)과 Annex B는 직접 읽지 못했다.
- Schiraldi·Varisco(2020) 논문을 열지 못해 ISO 22400의 불일치가 정확히 무엇인지 적지 못했다.
- "world-class OEE 85%"의 원출처(Nakajima의 책이라고 알려져 있음)는 확인하지 못했다.

---

## 5. 설비는 MES와 어떻게 말하는가

### Takeaway

현장에서 위로 올라오는 길은 "센서·액추에이터 → 제어기(PLC) → 감시 화면(HMI, SCADA) → MES"다. 그 사이를 잇는 규격은 산업마다 다르다. 범용은 OPC UA와 MQTT(여기에 Sparkplug), 반도체는 SECS/GEM, 사출성형은 EUROMAP 63(파일 기반, 2000년)과 그 후속인 EUROMAP 77(OPC UA 기반, 2018년)이다.

### Cited Findings

| 용어 | 무엇인가 | 누가 쓰는가 | 출처 |
| --- | --- | --- | --- |
| PLC (Programmable Logic Controller) | "I/O 제어, 논리, 타이밍, 계수, PID 제어, 통신, 연산 같은 특정 기능을 구현하는 명령을 저장하는 사용자 프로그램 가능 메모리를 가진 반도체 제어 시스템" | 설비 제작사, 제어 엔지니어 | NIST SP 800-82r3 용어집 [정부·공공기관, 원문 확인] |
| HMI (Human-Machine Interface) | "작업자가 제어기와 상호작용하는 하드웨어 또는 소프트웨어". 버튼과 표시등이 달린 제어반부터 HMI 소프트웨어를 돌리는 산업용 PC까지 | 설비 작업자 | 같은 출처 [원문 확인] |
| SCADA | "먼 거리에 걸쳐 데이터를 모으고 처리하며 운영 제어를 가하는 컴퓨터 시스템의 총칭". 전형적 용도는 송배전과 배관 | 전력, 수도, 가스. 공장에서는 감시 화면을 뜻하는 말로도 씀 | 같은 출처 [원문 확인. 뒤 구절은 추론] |
| DCS | 제어 지능이 한곳에 모이지 않고 공정 주변에 분산된 제어 시스템 | 정유, 화학 같은 연속 공정 | 같은 출처 [원문 확인. 산업 예는 추론] |
| 필드버스 | 제어기와 개별 센서·액추에이터 사이의 점대점 배선을 없애는 네트워크. 장치 진단 같은 기능도 준다. Modbus 같은 산업 통신 프로토콜이 제어망과 필드버스망에서 쓰인다 | 제어 엔지니어 | NIST SP 800-82r3 본문 [원문 확인] |
| 산업용 이더넷 | 필드버스의 역할을 이더넷 위에서 하는 프로토콜군(PROFINET, EtherNet/IP, EtherCAT 등으로 알려져 있음) | 제어 엔지니어 | 이 조사에서 출처를 확보하지 못함 |
| 데이터 히스토리언 | 통계적 공정 관리 기법으로 데이터 분석을 지원하는 중앙 데이터베이스 | 공정 엔지니어 | NIST SP 800-82r3 용어집 [원문 확인] |

— [NIST SP 800-82 Rev. 3, Guide to Operational Technology (OT) Security, 2023-09](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-82r3.pdf) ([목록 페이지](https://csrc.nist.gov/pubs/sp/800/82/r3/final). 목록 페이지에 따르면 Rev. 4 초안이 공개되어 2026-11-30까지 의견을 받는다)

**POP (생산시점관리)**

- 한국 정부 참조모델 용어집: "POP, Point of Production: 현장에서 생산 시작과 종료 데이터를 수집하는 수준의 제조현장관리 시스템". 같은 문서의 수준 표는 "공정물류 관리(POP)"를 기초 수준의 공장운영 기능으로 든다. [정부·공공기관, 원문 확인] — [스마트공장 참조모델 v3.1, 용어집과 10쪽의 수준 표](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)
- 2009년 한국 논문: "POP(Point Of Production: 생산시점 정보관리)"는 생산 현장에서 시시각각 발생하는 생산 정보를 그 발생원인 "기계, 설비, 작업자, 가공대상물"의 네 측면에서 직접(페이퍼리스) 수집해 실시간으로 현장 관리자에게 주는 것이고, 관리자의 판단을 현장에 다시 지시하는 것을 포함한다. [학술·교재, 원문 확인] — [손재율, 한국기계가공학회지, 2009](https://koreascience.kr/article/JAKO200908151981426.pdf)
- 2013년 한국 학술대회 논문: "POP(Point of Production) 시스템은 제조현장에서 발생되는 생산 정보를 실시간으로 수집, 분석하여 현장의 보고 체계를 정형화시켜준다." 키워드에 "생산시점관리(Point of Production)"를 쓴다. [학술·교재, 원문 확인] — [서정민 외, 한국컴퓨터정보학회 하계학술대회, 2013](https://koreascience.kr/article/CFKO201302135239217.pdf)
- POP가 일본에서, MES가 미국에서 온 개념이라는 설명이 한국 논문에 있다고 검색 요약에 나왔으나 해당 문장을 원문에서 찾지 못했다. [요약만]
- 한국 채용 공고와 정부 문서에서는 "MES/POP"로 붙여 쓰는 일이 흔하다. [정부·공공기관, 원문 확인(참조모델 649쪽 도식의 "MES/POP")]

**OPC UA**

- OPC UA는 2008년에 나온 플랫폼 독립, 서비스 지향 아키텍처다. 임베디드 마이크로컨트롤러부터 클라우드까지 돈다. 정보 모델링 프레임워크가 핵심이고("turns data into information"), 클라이언트/서버와 PubSub 두 방식이 있으며, 암호화·서명·인증서 기반 인증·감사를 갖춘다. 산업 영역별 Companion Specification이 150개 넘게 있다. [표준·협회, 원문 확인] — [OPC Foundation, OPC UA](https://opcfoundation.org/about/opc-technologies/opc-ua/)
- IEC 표준 번호(IEC 62541로 알려져 있음)는 위 페이지에 없어 확인하지 못했다. [해당 내용 없음]
- ISA-95 정보 모델을 OPC UA로 옮긴 Companion Specification이 OPC 10030이다. B2MML 모델을 쉽게 옮길 수 있도록 B2MML을 따랐다. [표준·협회, 원문 확인] — [OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2)

**MQTT와 Sparkplug**

- MQTT는 "an OASIS standard messaging protocol for the Internet of Things (IoT)"이고 발행/구독 방식의 가벼운 전송 규약이다. QoS는 셋이다: "0 - at most once, 1 - at least once, 2 - exactly once". [표준·협회, 원문 확인] — [mqtt.org](https://mqtt.org/)
- MQTT 3.1.1은 ISO/IEC 20922:2016이기도 하다. [표준·협회, 원문 확인(Sparkplug 규격의 참조 문헌 목록)] — [Sparkplug 3.0.0 규격 PDF](https://sparkplug.eclipse.org/specification/version/3.0/documents/sparkplug-specification-3.0.0.pdf)
- Sparkplug가 필요한 까닭: MQTT 규격은 토픽 이름 체계도 페이로드 인코딩도 정하지 않는다. Sparkplug 규격의 목적은 MQTT 토픽 네임스페이스, 페이로드, 세션 상태 관리를 정의하는 것이고 대상은 실시간 SCADA와 제어 HMI 계열의 산업 IoT다. [표준·협회, 원문 확인] — [Sparkplug 규격 페이지](https://sparkplug.eclipse.org/specification/), [Sparkplug 3.0.0 규격 PDF](https://sparkplug.eclipse.org/specification/version/3.0/documents/sparkplug-specification-3.0.0.pdf)
- Sparkplug의 토픽 구조: `namespace/group_id/message_type/edge_node_id/[device_id]`. 네임스페이스는 둘이고 A는 폐기(deprecated), B가 현행이다(B의 값은 `spBv1.0`). 메시지 유형: NBIRTH, NDEATH(Edge Node의 출생·사망 증명), DBIRTH, DDEATH(Device), NDATA, DDATA(데이터), NCMD, DCMD(명령), STATE(Host Application 상태). [표준·협회, 원문 확인] — [Sparkplug 3.0.0 규격 PDF](https://sparkplug.eclipse.org/specification/version/3.0/documents/sparkplug-specification-3.0.0.pdf)
- 상태 관리: Sparkplug는 MQTT의 "Will Message" 기능과 Keep Alive 타이머를 써서 세션 상태를 다른 클라이언트에게 알린다. Birth 증명은 Edge Node나 Host Application이 발행하는 첫 MQTT 메시지여야 한다. [같은 출처, 원문 확인]
- 현행판은 3.0(2022-10-21, "Migrated to AsciiDoc. Completely reorganized.")이다. [표준·협회, 원문 확인] — [Sparkplug 규격 페이지](https://sparkplug.eclipse.org/specification/)
- Sparkplug 3.0은 2023년 11월 ISO/IEC 20237로 발행되었다고 Eclipse Foundation이 발표했다. [표준·협회, 요약만. 발표문을 직접 열지 않음] — [Eclipse 뉴스룸](https://newsroom.eclipse.org/node/39754)
- 페이로드가 Google Protocol Buffers로 인코딩된다는 것은 규격 목차(6.2 Google Protocol Buffers, 6.4 Sparkplug B MQTT Payload Definition)로만 확인했다. [표준·협회, 원문 확인(목차)]

**SECS/GEM (반도체)**

- SECS/GEM은 반도체 업계의 설비 인터페이스 규약으로, 공정 설비와 공장 호스트 사이의 데이터 통신을 정한다. 관련 SEMI 표준: E4(SECS-I, RS-232 직렬 통신), E5(SECS-II, 메시지 표준), E30(GEM, 설비의 공통 동작·메시지·상태 기계·시나리오), E37(HSMS, TCP/IP 통신). 호스트는 공장 쪽 소프트웨어, equipment는 제조 장비다. 처리 시작·정지, 측정 데이터 수집, 변수 변경, 레시피 선택을 한다. 300mm 팹용 GEM300 표준군(E40, E87, E90, E94, E116)이 그 위에 있다. 반도체 후공정, 표면실장, 태양광, 평판 디스플레이에서도 쓴다. [위키류 2차 자료, 원문 확인. semi.org는 403] — [Wikipedia, SECS/GEM](https://en.wikipedia.org/wiki/SECS/GEM)
- 한국 MES 채용 공고에 SECS/GEM이 자격·우대 사항으로 자주 나온다(설비 제어 SW, EAP 개발 직무). [이전 조사 노트, 이번에 재확인 안 함] — `docs/research/2026-11-job-postings/notes/mes-solution-vendors.md`

**EUROMAP 63과 77 (사출성형)**

- EUROMAP 63(2000년): "Data exchange interface (General + Injection moulding machines)". EUROMAP의 기술 권고 목록에 올라 있다. 그 전 규격인 EUROMAP 15(1992년, "Protocol for communication between injection moulding machines and a central computer")는 철회됐고 "EUROMAP 63을 보라"고 안내한다. [표준·협회, 원문 확인] — [EUROMAP Technical Recommendations](https://www.euromap.org/technical-issues/technical-recommendations)
- EUROMAP 63은 사출기와 중앙 컴퓨터 사이의 데이터 교환 인터페이스이고 사출기를 MES에 잇는다. 텍스트 파일 전송에 기반하는데 이것이 "not state of the art"라서 OPC UA 기반의 EUROMAP 77로 바꾸려 한다. 새 인터페이스는 중앙 컴퓨터가 운전 파라미터를 정하고 공정 데이터를 감시하게 하지만 직접 제어나 안전 기능은 주지 않는다. [표준·협회, 원문 확인] — [OPC Foundation, Plastics and Rubber Machinery](https://opcfoundation.org/markets-collaboration/plastics-and-rubber-machinery/)
- EUROMAP 77: "describes the interface between injection moulding machines (IMM) and manufacturing execution systems (MES) for data exchange". 목적은 서로 다른 제조사의 사출기와 MES가 호환되도록 하나의 인터페이스를 주는 것. 첫 판은 2018-05-04, 현행 Release 1.01은 2020-06-01이고 "OPC 40077 (Release 1.01) 및 VDMA 40077:2020-06과 동일"하다. 모든 EUROMAP OPC UA 규격의 바탕은 공통 타입을 정의하는 EUROMAP 83이다. [표준·협회, 원문 확인] — [EUROMAP 77](https://www.euromap.org/euromap77), [OPC 40077 v1.01](https://reference.opcfoundation.org/specs/OPC-40077/)
- EUROMAP 63을 읽는 상용 드라이버는 ENGEL, FANUC, KraussMaffei, Sumitomo Demag, TOYO 사출기를 지원한다고 한다. [벤더 공식 문서, 요약만] — [PTC Kepware EUROMAP 63 driver](https://www.ptc.com/en/store/products/kepware/drivers/euromap-63)
- 한국 참조모델의 설비 인터페이스 지침: PLC는 범용 통신(RS-232C 또는 Ethernet)을 지원하고 프로토콜이 공개된 것을 고르고, MES에 통신 기능을 내장하거나 HMI를 두어 PLC와 통신하게 한 뒤 MES가 HMI에서 정보를 얻는다. [정부·공공기관, 원문 확인] — [스마트공장 참조모델 v3.1, Ⅶ. 설비인터페이스 가이드라인](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)

### Inferences

- 이 프로젝트의 시뮬레이터가 MQTT로 사이클, 상태 변화, 검사 결과, 자재 투입을 발행하는 것은 실제 사출 공장의 주류 규격(EUROMAP 63/77)과는 다른 길이다. "실제 사출기는 EUROMAP 77(OPC UA)이나 63(파일)으로 말하고, 그것을 게이트웨이가 MQTT로 바꿔 올리는 구성이 흔하다고 알려져 있다. 이 프로젝트는 게이트웨이 뒤쪽만 흉내 낸다"고 밝히는 편이 정직하다. 게이트웨이 구성이 흔하다는 말 자체는 이 조사에서 출처를 확보하지 못했다.
- 이 프로젝트는 Sparkplug를 쓰지 않는다. Sparkplug가 정하는 세 가지(토픽 체계, 페이로드, 출생·사망 증명에 의한 상태 관리)를 직접 설계했다는 점이 설명 거리다.

### Gaps

- EUROMAP 63 PDF 본문과 OPC 40077의 정보 모델(어떤 변수와 작업 정보를 주고받는지)은 읽지 못했다. OPC Foundation 페이지의 "기계 상태와 구성, 공정·작업 파라미터"라는 요약까지만 확인했다.
- SECS/GEM은 SEMI 원문이 아니라 Wikipedia에 기댔다.
- 산업용 이더넷(PROFINET, EtherNet/IP, EtherCAT)과 Modbus의 1차 자료는 열지 않았다.
- 한국 중소 사출 공장에서 실제로 어떤 방식(EUROMAP, PLC 직접 통신, 수기 입력)이 얼마나 쓰이는지에 대한 자료는 찾지 못했다.

---

## 6. MES와 헷갈리는 시스템들

### Takeaway

MES 주변의 약어는 "누가 주인인 데이터인가"로 가르면 쉽다. 제어와 감시는 SCADA, 시작·종료 시점 수집은 POP, 유한 능력 일정은 APS, 품질 체계는 QMS, 창고는 WMS, 시험실은 LIMS, 보전은 CMMS/EAM, 제품 설계 데이터는 PLM, 공급망 전체는 SCM이다. ISA-95의 눈으로 보면 MES, LIMS, WMS, CMMS는 모두 Level 3의 네 운영 영역을 나눠 맡는 형제다.

### Cited Findings

| 시스템 | 한두 줄 정의 | MES와의 차이 | 출처 |
| --- | --- | --- | --- |
| SCADA | 먼 거리에 걸쳐 데이터를 모으고 운영 제어를 가하는 시스템의 총칭 | 설비와 공정값을 본다. 오더, LOT, 실적은 모른다. MESA 백서는 Controls 범주에 넣는다 | NIST SP 800-82r3 용어집 [정부·공공기관, 원문 확인], MESA 백서 [원문 확인] |
| POP | 현장에서 생산 시작과 종료 데이터를 수집하는 수준의 제조현장관리 시스템 | 수집이 중심이다. 한국 참조모델은 기초 수준의 기능으로 둔다. MES는 그 위에서 배분, 품질, 추적, 분석까지 한다 | 스마트공장 참조모델 v3.1 용어집 [정부·공공기관, 원문 확인] |
| APS (Advanced Planning and Scheduling) | "선행계획을 하여 최상으로 고객요구를 만족하기 위해 생산자원을 배분하는 시스템" | 계획을 세운다. MES는 그 계획을 실행하고 결과를 돌려준다. MESA-11의 2번(상세 일정)과 겹친다 | 스마트공장 참조모델 v3.1 용어집 [정부·공공기관, 원문 확인] |
| QMS (Quality Management System) | 참조모델 용어집은 "품질관리 시스템"으로만 적는다 | 품질 체계 전체(문서, 부적합, 시정 조치, 심사)를 다룬다. MES는 현장 검사 데이터와 SPC를 맡는다 | 스마트공장 참조모델 v3.1 용어집 [원문 확인]. 차이 설명은 추론. ISO의 QMS 정의 페이지는 403 |
| WMS (Warehouse Management System) | ISA-95의 재고 운영(inventory operations)을 맡는 시스템 | 창고 안의 위치와 이동을 다룬다. MES는 공정에 투입된 뒤를 다룬다 | OPC 10030 4.2.2 [표준·협회, 원문 확인] |
| LIMS (Laboratory Information Management System) | ISA-95의 품질 시험과 시험실 관리를 맡는 시스템. 전통적 핵심 기능은 시료 관리(접수, 바코드, 보관 위치 추적) | 시험실의 시료와 시험 결과를 다룬다. MESA-11의 7번은 LIMS의 분석을 "포함할 수 있다"고 적는다 | OPC 10030 4.2.2 [원문 확인], Wikipedia [위키류 2차 자료, 원문 확인], MESA 백서 [원문 확인] |
| CMMS (Computerized Maintenance Management System) | 보전 작업의 일정, 관리, 추적을 돕는 시스템. ISA-95의 보전 운영을 맡는다 | 보전 작업지시와 이력의 주인. MES는 설비 상태와 비가동을 알려 주고 보전 요청을 건다 | IBM [벤더 공식 문서, 원문 확인], OPC 10030 4.2.2 [원문 확인] |
| EAM (Enterprise Asset Management) | 자산의 품질과 사용을 수명 주기 전체에 걸쳐 최적화하는 소프트웨어·시스템·서비스. CMMS가 주로 보전 중의 자산을 본다면 EAM은 "구매부터 폐기까지"를 본다 | CMMS보다 넓다. 재무와 닿는다 | IBM [벤더 공식 문서, 원문 확인] |
| PLM (Product Lifecycle Management) | "제품 설계도부터 최종 제품 생산에 이르는 전체과정을 일관적으로 관리하는 시스템" | 제품이 "무엇인가"(도면, BOM, 설계 변경)의 주인. MES는 그 정의대로 만든 기록의 주인 | 스마트공장 참조모델 v3.1 용어집 [정부·공공기관, 원문 확인], IBM [벤더 공식 문서, 원문 확인] |
| SCM (Supply Chain Management) | 원자재 조달부터 완제품 인도까지 생산 흐름 전체의 조정 | 공장 밖(공급자, 물류, 고객)을 포함한다. MESA 백서는 SCM에 예측, 유통·물류, 운송, 고급 계획을 넣는다 | IBM [벤더 공식 문서, 원문 확인], MESA 백서 [원문 확인] |
| ERP | "재무/회계, 자재/구매, 품질, 생산, 설비 등을 유기적으로 연계하여 관리하는 시스템" | Level 4. 월·주·일 단위. 현장의 초·분 단위 사건은 받지 않는다 | 스마트공장 참조모델 v3.1 용어집 [원문 확인], OPC 10030 4.2.3 [원문 확인] |

— 출처 주소: [NIST SP 800-82r3](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-82r3.pdf), [스마트공장 참조모델 v3.1](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf), [OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2), [IBM CMMS](https://www.ibm.com/think/topics/cmms), [IBM EAM](https://www.ibm.com/think/topics/enterprise-asset-management), [IBM PLM](https://www.ibm.com/think/topics/product-lifecycle-management), [IBM SCM](https://www.ibm.com/think/topics/supply-chain-management), [Wikipedia LIMS](https://en.wikipedia.org/wiki/Laboratory_information_management_system), [MESA 백서 사본](https://pdfcoffee.com/mes-explained-pdf-free.html)

- ISA-95가 다루는 정보 교환의 대상 시스템으로 OPC 문서는 ERP, EAM, CMMS, MES, WMS, LIMS, PLC, DCS를 나열한다. [표준·협회, 원문 확인] — [OPC 10030 4.2.3](https://reference.opcfoundation.org/specs/OPC-10030/4.2.3)

### Gaps

- 표의 "MES와의 차이" 칸은 대부분 정의들을 견줘 쓴 추론이다. 각 시스템과 MES의 경계를 직접 서술한 중립 출처는 찾지 못했다.
- APS, QMS, WMS는 Gartner 용어집이나 ISO 페이지로 확인하려 했으나 열리지 않았다. QMS는 ISO 9000의 정의로 다시 확인하는 편이 좋다.

---

## 7. 추적성 (traceability)

### Takeaway

추적성은 "물건의 이력, 쓰임, 위치를 거슬러 찾거나 따라갈 수 있는 능력"이다. 식별의 낱알은 품목, 배치/LOT, 개체(시리얼) 셋이고, 방향은 거슬러 올라가는 trace(backward)와 따라 내려가는 track(forward) 둘이다. 불량 자재 LOT 하나가 발견됐을 때 어느 완제품이 영향을 받았는지(forward), 불량 완제품이 어떤 자재와 조건으로 만들어졌는지(backward)를 답하는 것이 MES의 계보 기능이다. ISO 9001의 조항 문구와 IATF 16949의 요구는 이번 조사에서 원문으로 확인하지 못했고 2차 자료만 있다.

### Cited Findings

- 정의: "Traceability is the ability to trace the history, application or location of an object [ISO 9001:2015]." 제품에서는 자재와 부품의 출처, 가공 이력, 인도 뒤의 유통과 위치에 관련될 수 있다. [표준·협회, 원문 확인. GS1 표준이 ISO 9001:2015를 인용한 문장이고 ISO 원문은 열지 않음] — [GS1 Global Traceability Standard, Release 2.0, Ratified, 2017-08](https://www.gs1.org/docs/traceability/GS1_Global_Traceability_Standard_i2.pdf)
- 식별의 세 수준: (1) 품목 수준 식별(제품·부품 ID로 다른 종류와 구분), (2) 배치/LOT 수준 식별(ID에 배치/LOT 번호를 붙여 "같은 때 생산된 것" 같은 더 작은 무리로 좁힘), (3) 개체 수준 식별(serialised ID로 하나의 개체로 좁힘). 위험이 큰 제품과 원료는 늘 배치/LOT 또는 개체 수준으로 식별하고, 기업은 흔히 여러 수준을 섞어 쓴다. [같은 출처, 원문 확인]
- 방향: Tracing은 기록된 데이터를 바탕으로 추적 대상의 출처와 이력을 상류로 확인하는 능력("Trace or Tracing backward or ascending traceability"), Tracking은 하류로 경로를 따라가는 능력("Track forward or descending traceability")이다. [같은 출처, 원문 확인(용어집)]
- 공급망의 최소 요건: 각 참여자는 적어도 직접 공급자까지 trace back하고 직접 수령자까지 track forward할 수 있어야 한다("one-up, one-down"). [같은 출처, 원문 확인]
- 무엇을 기록하는가: Critical Tracking Events(CTE: 입고, 변환, 포장, 출하, 운송 같은 사건)와 Key Data Elements(KDE: 사건을 기술하는 데이터. 누가, 무엇을, 어디서, 언제, 왜의 다섯 차원). [같은 출처, 원문 확인]
- 누가 쓰는가: 품질·안전 조직(위험 관리, recall readiness, 심사), 규제 준수 조직 등. [같은 출처, 원문 확인]
- ISA-95의 자재 모델: 자재는 material class, material definition, material lot으로 나뉘고 lot은 sublot을 가질 수 있다. 품질 분석과 리콜을 위한 추적성을 받친다. [표준·협회, 원문 확인] — [OPC 10030 4.2](https://reference.opcfoundation.org/specs/OPC-10030/4.2)
- MESA-11의 10번 Product Tracking and Genealogy: 구성 자재의 공급자, lot, serial number, 현재 생산 조건, 알람·재작업 같은 예외를 기록하고, 이 기록이 "각 완제품의 구성품과 사용의 추적성"을 준다. [표준·협회 문서의 비공식 사본, 원문 확인] — [MESA 백서 사본](https://pdfcoffee.com/mes-explained-pdf-free.html)
- 한국 사출성형의 관행(정부 참조모델): "품질추적을 위한 Lot 관리는 Rack 및 박스 단위로 하고, 대물일 경우 개별로 시리얼 관리를 하는 경우도 있다." 자동차 사출은 내·외장재로서 모기업의 신제품과 설계 변경에 따른 품질 대응이 가장 중요한 요소다. 기초 수준의 공장운영 정의는 "자재와 제품 생산이력이 관리되어지고 역추적 가능(Lot-tracking)"이다. [정부·공공기관, 원문 확인] — [스마트공장 참조모델 v3.1, 314쪽과 11쪽](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)
- ISO 9001:2015 조항 8.5.2 "Identification and traceability": 한 ISO 컨설팅 회사의 해설은 이 조항이 제품과 서비스를 식별하는 절차를 세우고 "필요할 때 추적성을 제공"하도록 요구한다고 요약한다. 검색 요약에 나온 다른 블로그는 추적성이 요구 사항일 때 산출물의 고유 식별을 관리하고 추적성을 가능하게 하는 문서화된 정보를 보유해야 한다는 문구를 옮긴다. [위키류 2차 자료 성격의 컨설팅·블로그 글. 앞의 것은 원문 확인, 뒤의 것은 요약만. ISO 9001 본문은 유료라 열지 못함] — [Core Business Solutions](https://www.thecoresolution.com/clause-8-5-2-iso-9001-2015-explained)
- IATF 16949:2016 조항 8.5.2.1(자동차 추가 요구): 품질·안전 부적합이 있을 수 있는 제품의 시작점과 끝점을 명확히 하는 것이 추적성의 목적이고, 고객이나 규제가 정하면 시리얼 식별을 하며, 안전·규제 특성이 있는 외부 공급 제품까지 추적성을 넓힌다는 요약이 블로그에 있다. [위키류 2차 자료, 요약만. IATF 원문은 유료이고 이 조사에서 1차 자료를 찾지 못했다] — [블로그 글](https://qualitysystemanalysist.blogspot.com/2024/09/iatf16949-852-identification-and.html)

### Inferences

- 규제 산업과 자동차 공급망이 추적성을 요구하는 까닭을 한 문장으로: 문제가 생겼을 때 영향 범위를 "그 LOT가 들어간 완제품"으로 좁혀 리콜과 선별 비용을 줄이기 위해서다. GS1이 recall readiness를 용도로 들고, OPC 10030이 리콜을 위한 추적성을 말하고, IATF 요약이 "시작점과 끝점"을 말하는 것을 엮은 것이다. 자동차 업계의 요구를 직접 서술한 1차 자료(IATF, 완성차의 고객 고유 요구사항)는 확보하지 못했다는 단서를 달아야 한다.
- 이 프로젝트는 자재 LOT를 사이클 로그에 적지 않고 투입 사건(설비, LOT, 시각, 양)으로 따로 기록한 뒤 시각 범위로 잇는다. GS1의 말로는 "LOT 수준 식별 + 투입이라는 CTE를 KDE(무엇을, 어디서, 언제)와 함께 기록"하는 방식이다. 호퍼 안에서 앞뒤 LOT가 섞이는 구간은 시각 범위만으로는 가를 수 없다는 한계가 있고, 이것은 이 노트의 추론이다.

### Gaps

- ISO 9001:2015 8.5.2와 ISO 9000:2015의 traceability 정의 원문, IATF 16949 8.5.2.1 원문을 열지 못했다. 본문에 조항 문구를 따옴표로 인용하면 안 된다.
- 자동차 부품 업계의 실제 추적 단위(LOT, 박스, 시리얼)와 보관 기간 요구는 확인하지 못했다.
- "genealogy"라는 낱말을 정의한 표준 문서는 찾지 못했다. MESA-11의 기능 이름으로만 확인했다.

---

## 8. 한국에서의 MES

### Takeaway

한국 정부의 스마트공장 수준 체계(기초, 중간1, 중간2, 고도화)는 사실상 "MES가 어디까지 하는가"의 단계표다. 기초는 생산실적을 집계해 LOT 추적이 되는 수준(POP), 중간1은 설비 데이터를 자동으로 모아 실시간 모니터링과 품질 분석을 하는 수준, 중간2는 설비 제어까지 자동화하고 시스템들이 실시간으로 이어지는 수준, 고도화는 CPS와 AI 기반의 자율 운영이다. 수준 체계의 현재 근거는 KS X 9001-1이라고 중기부 공고가 밝힌다.

### Cited Findings

**수준의 공식 정의**

- 스마트공장 참조모델(스마트공장추진단 코디네이터실, 3차 개정증보판 v3.1, 2017-07-31): 수준은 스마트공장의 성숙도 지표이고 "기초, 중간1, 중간2, 그리고 고도화의 4개로 구분"한다. 수준은 전체 수준과 큰 기능별 수준(현장자동화와 공장운영, 제품 및 공정 설계·개발, 공급사슬관리, 기업자원관리)으로 정의한다. [정부·공공기관, 원문 확인] — [괴산군청 게시 사본](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)
  - 주의: 발행 주체는 당시의 민관합동 스마트공장추진단이고, 지금의 스마트제조혁신추진단이 낸 최신 문서가 아니다. 2017년 문서다.
- 같은 문서의 수준 정의 표(9쪽):

| 수준 | IoT 대상 | 자동화 성격 | 운영 및 의사결정 |
| --- | --- | --- | --- |
| 미적용 | 없음 | - | 없음 |
| 기초 | 1M: Materials(자재) | 실시간 집계 | 자재이력관리(Lot-tracking) 및 자재 관리 |
| 중간1 | 3M: Man, Machinery, Materials | 실시간 집계 | 3M 실시간 집계를 활용한 의사결정 |
| 중간2 | 4M: Man, Machinery, Materials, Methods | 실시간 제어 | 4M 실시간 제어 자동화 및 의사결정 최적화 |
| 고도화 | 4M+1E (Environment 추가) | 실시간 제어 | 고객 맞춤형 스마트제품을 생산하는 개인화 공장(One Lot Production) |

- 같은 문서의 기능별 수준 표(10쪽)에서 현장자동화와 공장운영 줄: ICT 미적용(수작업) → 기초(실적집계 자동화 / 공정물류 관리(POP)) → 중간1(설비데이터 자동집계 / 실시간 의사결정) → 중간2(설비제어 자동화 / 실시간 공장제어) → 고도화(IoT/IoS 기반의 CPS화). 기업자원관리 줄: 수작업 → 관리 기능 중심 → 기능 개별 운용 → 기능 간 통합 → 공장운영 통합. [같은 출처, 원문 확인]
- 수준별 서술(11~14쪽)에서 MES·ERP에 해당하는 부분:
  - 기초: 현장자동화는 "Lot별로 생산 시작 및 종료 시점 등의 기초적인 실적정보를 집계하는 수준으로 바코드, Counter와 Timer 등의 기초센서"를 쓴다. 공장운영은 "자재와 제품 생산이력이 관리되어지고 역추적 가능(Lot-tracking)", "생산실적관리 및 작업지시". 기업자원관리는 "수불 및 재고 정도 향상".
  - 중간1: 현장자동화는 생산실적과 계측정보 집계 자동화. 공장운영은 "공장운영상태 실시간 모니터링", "실시간 공정품질분석/경고". 기업자원관리는 "공장운영시스템과 자동생산계획의 연계", "계획과 원가의 정도 향상".
  - 중간2: 현장자동화는 "설비 제어 자동화", "레시피 생성, PLC 및 컨트롤러 자동 제어". 공장운영은 "제어 기반의 공장운영 최적화", "실시간 스케줄링/의사결정". 기업자원관리는 제품개발 시스템 연계, KPI 운영, 대시보드.
  - 고도화: "CPPS, 인공지능 기술 기반의 실시간 공장관제", "자율적응형 컴퓨팅 기반의 공장운영시스템", 고객맞춤형 생산체제(Lot-one). [같은 출처, 원문 확인]
- 2018년 전자신문 기사(중소벤처기업부의 정의로 소개): "기초 단계는 생산실적 정보 자동집계를 통해 생산 이력관리(Lot-Tracking)가 가능한 수준", "중간1은 설비 정보 자동집계를 통해 실시간 모니터링과 품질분석이 가능한 수준", "중간2 수준은 공장운영 시스템으로 설비를 자동 제어해 실시간 생산 최적화되며, 분야별 관리 시스템 간 실시간 연동이 가능", "고도화 수준이 되면 스스로 판단하는 지능형 설비, 시스템을 통한 자율적 공장운영". [언론, 원문 확인] — [전자신문, 2018-12-12](https://m.etnews.com/20181212000063)
- 중소벤처기업부 공고 제2022-160호(2022-02-24, 탄소중립형 스마트공장 보급사업): "스마트공장 수준은 KS X 9001-1(스마트공장 기본개념과 구조) 표준에 의한 수준 참고". 지원 유형 "기초"는 기초 수준 이상 구축, "고도화1"은 중간1 수준 이상 구축이다. 기존 구축 기업의 "구축시스템 스마트화 수준"은 스마트공장 사업관리시스템(smart-factory.kr)에서 조회한다. 수준확인제도로 수준을 잰 기업은 그 수준 이상을 목표로 신청한다. [정부·공공기관, 원문 확인(공고 한글 파일을 내려받아 본문 추출)] — [한국생산기술연구원 게시 사본](https://www.kitech.re.kr/api/v1/attachment/d12251f4-50d3-4382-92aa-a2becf660fad/download)
- 수준확인 제도는 Level 1~5로 나누고 대한상공회의소 안내 표는 Level 3을 중간1(750~850점), Level 4를 중간2(850~950점), Level 5를 고도화(950점 이상)에 대응시킨다고 한다. 다른 자료는 대표 지표(구축시스템 스마트화 수준: ICT 미적용, 기초, 중간1, 중간2, 고도)와 보조 지표(기업제조혁신역량 수준 Level)가 서로 다른 축이라고 설명한다. 대응 관계가 자료마다 다르다. [요약만. 대한상공회의소 페이지는 접속 거부, smart-factory.kr은 읽히지 않음] — [대한상공회의소 스마트제조혁신팀](https://sbmi.korcham.net/Service/SmartFactory/appl/Outline.asp)

**사출성형 업종의 기초 수준이 뜻하는 것 (같은 참조모델, 322~323쪽)**

- 정보 자동화 기능으로 생산관리(생산계획 수립, 생산지시, 작업지시 확정, 생산실적관리), 자재관리, 공정관리(생산실적등록, 부적합판정, 재작업등록, 비가동이력등록, 작업시작), 모니터링(설비별 생산 현황, 품질 현황, 설비 상태), 품질관리(Xbar-R, Cpk, Lot 이력 추적), 설비관리, 금형관리, 기준정보, 보고서를 든다. 업무 흐름도에서는 수주, 생산능력 분석, 생산계획 수립, 작업지시가 "수작업"이고 생산실적 집계와 자재 입출고가 정보화 대상이다. 자재입고와 제품출고는 바코드/RFID, 사출성형과 금형 장착은 리더로 실적을 모은다. [정부·공공기관, 원문 확인] — [스마트공장 참조모델 v3.1](https://www.goesan.go.kr/DATA/bbs/42/C98451DB-2EBD-F3C8-5E5D-478B966EF36F.pdf)

**도입 현황 (이전 조사에서 확인한 수치, 이번에 다시 열지 않음)**

- 제1차 스마트제조혁신 실태조사(2025-04 발표): 도입 기업의 주요 기술은 ERP 76.3%, 제어컨트롤러 16.9%, MES 14.4%. 도입 기업 중 기초 단계가 75.5%. [정부 조사를 전한 자료. 이전 조사 노트, 이번에 재확인 안 함] — `docs/research/2026-11-smart-factory-background/notes/korea-smart-factory-adoption.md`

**한국 MES 벤더와 용어**

- 삼성SDS는 Nexplant MES를 공급·구축·운영을 포괄하는 서비스로 소개하고 대상 산업으로 반도체·디스플레이, 부품·소재, 2차 전지를 든다. 설비 제어 제품(Nexplant TC)은 SEMI 표준 프로토콜 기반이다. [벤더 공식 문서, 원문 확인] — [삼성SDS Nexplant MES](https://www.samsungsds.com/kr/mes/nexplant-mes.html)
- 채용 공고 조사에서 MES 전문 회사로 확인한 이름: 미라콤아이앤씨, 에임시스템, 엠아이큐브솔루션, 엑센솔루션, 위즈코어, 인터엑스. 이 목록은 조사 대상으로 지목된 회사들이고 시장 점유율이나 순위의 근거가 아니다. [이전 조사 노트, 이번에 재확인 안 함. 미라콤 홈페이지는 접속 거부] — `docs/research/2026-11-job-postings/notes/mes-solution-vendors.md`
- 용어: MES의 한국어 표기는 "제조실행시스템"(2009년 논문 키워드, SAP 한국어 페이지 제목 "제조 실행 시스템(MES)이란?")이 표준적이다. 채용 공고에는 "MES(생산관리시스템)"이라는 표기도 있다. POP는 "생산시점관리" 또는 "생산시점 정보관리". 정부 문서는 "공장운영(시스템)"이라는 말로 MES 영역을 가리킨다. [학술·교재와 정부 문서는 원문 확인, SAP 페이지 제목은 요약만, 채용 공고는 이전 조사 노트]

### Inferences

- 수준 표를 MES의 말로 옮기면: 기초 = POP 수준의 실적 집계와 LOT 추적(MESA-11의 5번, 10번 일부), 중간1 = 설비 데이터 자동 수집과 실시간 모니터링·품질 분석(5번, 7번, 11번), 중간2 = 설비 제어와 실시간 일정(2번, 8번), 고도화 = 자율 운영. 이 대응은 이 노트의 해석이다.
- 이 프로젝트(사이클 메시지를 자동 수집하고 1분마다 재집계해 현황판에 보여 줌)는 수준 표로 보면 중간1의 "설비데이터 자동집계 / 실시간 모니터링"에 해당하는 구성을 흉내 낸다. 설비 제어는 하지 않으므로 중간2는 아니다. 자기 평가이므로 문서에 쓸 때는 "참조모델의 정의에 비춰 보면"이라는 단서를 달아야 한다.
- 정부 문서가 기초 수준의 사출성형에서 수주, 생산계획, 작업지시를 "수작업"으로 그린다는 점은, 기초 단계 공장에는 계획 기능이 전산화되어 있지 않은 경우가 많다는 뜻으로 읽힌다.

### Gaps

- 스마트제조혁신추진단이나 중소벤처기업부가 2024~2026년에 낸 수준 정의 원문(수준확인 가이드, KS X 9001-1 본문)을 열지 못했다. 가장 구체적인 근거가 2017년 참조모델이다. 2026년 현재의 지원 사업 공고가 같은 정의를 쓰는지는 확인하지 못했다.
- 수준확인 제도의 Level 1~5와 기초·중간1·중간2·고도화의 대응은 원문으로 확인하지 못했다. 본문에 대응표를 그리면 안 된다.
- 한국 MES 시장의 주요 벤더와 점유율을 다룬 중립 자료는 찾지 못했다. 검색에서도 나오지 않았다. 벤더 이름을 "주요 업체"로 나열하려면 별도 근거가 필요하다.

---

## 9. 최근 방향: 클라우드 MES, IIoT 플랫폼, Unified Namespace, 디지털 트윈

### Takeaway

네 가지 모두 ISA-95의 기능 구분을 없애는 것이 아니라, 그 기능을 어디에 배치하고 어떻게 잇는지를 바꾸는 이야기다. ISA 쪽 저자들은 피라미드가 표준의 요구가 아니라고 말하고, UNS 지지자들도 토픽 계층에는 ISA-95의 설비 계층을 쓰라고 권한다. 이 절의 근거는 벤더 글이 많으므로 주장으로 표시했다.

### Cited Findings

- ISA-95와의 관계(표준 쪽 입장): 피라미드형 구현은 ISA95가 요구하는 것이 아니고 Part 3의 네트워크형 활동 모델로 바꿔도 준수를 잃지 않는다. 저자들은 센서·액추에이터부터 order-to-cash와 공급망 관리까지를 포괄하는 확장 활동 모델을 제안하고, 빠른 응답이 필요한 활동은 edge 장치가 맡는다고 쓴다. 참조 모델로 RAMI 4.0(독일), NIST 모델(미국) 등을 든다. [표준·협회 간행물, 원문 확인] — [ISA InTech, 2021-10](https://www.isa.org/intech-home/2021/october-2021/features/beyond-the-pyramid-using-isa95-for-industry-4-0-an)
- Unified Namespace(벤더 주장): HiveMQ는 UNS를 여러 기능 영역의 맥락화된 데이터를 "real-time semantic hierarchy"로 드러내는 접근이라고 설명하고, ISA-95 모델을 UNS가 벗어나려는 전통적 "pyramidal" 아키텍처로 그린다. 같은 글의 FAQ는 토픽을 조직하는 구조로 ISA-95 방식의 계층을 권한다. MQTT를 UNS의 "de facto communication standard"라 부르고 retained 메시지로 새 참여자가 현재 상태를 바로 볼 수 있다는 점을 강조하며, 일관된 데이터 교환에 "often Sparkplug"를 쓴다고 적는다. HiveMQ는 MQTT 브로커를 파는 회사다. [벤더 공식 문서, 원문 확인. 벤더 주장] — [HiveMQ 블로그, Kudzai Manditereza, 2026-02-22](https://www.hivemq.com/blog/foundations-of-unified-namespace-architecture-iiot/)
  - UNS라는 말을 누가 만들었는지(Walker Reynolds로 알려져 있음)는 위 글에 없어 확인하지 못했다.
- IIoT의 구조: Industry IoT Consortium은 IIoT 시스템을 edge tier, platform tier, enterprise tier의 세 층으로 그린다. enterprise tier가 도메인 응용과 의사결정 지원을 구현한다. NIST 문서는 Purdue 모델과 IIoT 모델을 나란히 놓고 네트워크 분리를 설명한다. [정부·공공기관, 원문 확인] — [NIST SP 800-82r3, 2023-09](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-82r3.pdf)
- 클라우드 MES와 AI(분석 기관 보고서를 벤더가 전한 것): Siemens 블로그는 2026년 Gartner Market Guide for MES를 인용하며, AI를 현장에 가져오려면 연결성과 데이터 품질을 막는 레거시 시스템의 현대화가 먼저이고, 개방형 API, 플랫폼 접근, 마이크로서비스, MCP가 ERP·PLM·QMS와 AI를 잇는 데 필요하다고 읽는다. 클라우드에 대한 서술은 Gartner가 아니라 Siemens 자사 제품 설명(Opcenter가 "cloud-ready"이고 프라이빗 클라우드와 하이브리드 배치를 지원한다)에만 나온다. Gartner의 수치나 예측은 인용되어 있지 않다. [벤더 공식 문서, 원문 확인. Gartner 보고서 본문은 유료라 확인하지 못함. 벤더의 해석] — [Siemens Opcenter 블로그, 2026-05-15](https://blogs.sw.siemens.com/opcenter/2026-gartner-market-guide-for-manufacturing-execution-systems-how-ai-is-shaping-mes-and-where-opcenter-adds-customer-value/)
- 디지털 트윈: ISO 23247은 "Digital Twin Framework for Manufacturing"이라는 표준 시리즈다. NIST 논문(2021)은 디지털 트윈을 스마트 제조를 이루는 중요한 개념이라고 부르고 ISO 23247을 공통 용어와 구현 지침의 출처로 소개하며 세 가지 제조 사례로 적용을 보인다. [정부·공공기관, 원문 확인(초록)] — [NIST, Guodong Shao, "Use Case Scenarios for Digital Twin Implementation Based on ISO 23247", 2021-05-04](https://www.nist.gov/publications/use-case-scenarios-digital-twin-implementation-based-iso-23247)
- EUROMAP는 2025년 4월 금형의 디지털 트윈 표준(EUROMAP 101.1, Asset Administration Shell의 첫 Submodel)을 발표했다. [표준·협회, 원문 확인(euromap.org 첫 화면의 뉴스 제목)] — [EUROMAP](https://www.euromap.org/)

### Inferences

- 네 흐름을 ISA-95에 대어 한 줄씩: 클라우드 MES는 Level 3 기능을 공장 밖 서버에서 돌리는 배치의 문제. IIoT 플랫폼은 Level 1~2의 데이터를 Level 3 이상으로 올리는 길을 넓히는 것. UNS는 층을 차례로 거치던 점대점 연결을 발행-구독 허브 하나로 바꾸되 이름 체계는 ISA-95의 설비 계층을 빌리는 것. 디지털 트윈은 설비와 공정의 모델을 데이터와 계속 맞춰 두는 것. 넷 다 "어떤 활동이 Level 3인가"라는 구분은 그대로 쓴다. 이 정리는 이 노트의 해석이다.
- 이 프로젝트는 설비별 토픽에 retained 메시지를 쓰지만 그것만으로 UNS라고 부를 수는 없다(이전 조사 노트의 판단과 같다).

### Gaps

- 클라우드 MES의 도입률, UNS의 채택률을 보여 주는 중립 조사는 찾지 못했다.
- Gartner Market Guide 본문을 읽지 못해 Gartner가 클라우드와 IIoT 플랫폼에 대해 실제로 무엇이라 썼는지 모른다.
- ISO 23247 본문과 RAMI 4.0 1차 자료는 열지 않았다.

---

## 10. 바로잡을 오해

| 오해 | 바로잡기 | 근거 |
| --- | --- | --- |
| "MES는 생산 현황판이다" | 현황판은 MESA-11의 열한 기능 중 하나(Performance Analysis)의 화면일 뿐이다. MES는 작업을 내리고(Dispatching), 받아 적고(Data Collection), 품질과 계보를 잇는다. MESA의 정의도 "guides, initiates, responds to, and reports"로 보고는 네 동사 중 마지막이다 | MESA 백서 [원문 확인] |
| "ERP가 MES의 일을 할 수 있다" | 표준은 두 층을 시간 틀로 가른다. Level 4는 월·주·일, Level 3은 교대·시간·분·초이고, Level 4에서 "실시간"은 매일 또는 교대 뒤 몇 시간 안이라는 뜻이다. ERP에 생산 모듈이 있어도 초 단위 사건을 받아 적는 일은 다른 문제다. 다만 표준은 "어느 제품이 어느 층을 맡는가"를 정하지 않으므로, ERP 벤더가 MES 제품을 함께 파는 것과 모순되지 않는다 | OPC 10030 4.2.3 [원문 확인], ISA InTech 2021 [원문 확인] |
| "MES는 Level 3이다" | 표준의 문장이 아니라 줄임말이다. Level 3의 이름은 MOM이고 생산, 보전, 품질, 재고 네 영역이다. MES는 그중 생산 운영을 주로 맡는 제품 범주이고 LIMS, WMS, CMMS가 나머지를 맡는다 | OPC 10030 4.2.2 [원문 확인], ISO 22400-2 서문 [원문 확인] |
| "ISA-95는 피라미드 구조를 강제한다" | 표준이 정의하는 것은 활동이지 아키텍처가 아니다. IEC 62264-1 서문은 통합 방법이 하나뿐이라고 말하려는 것이 아니라고 적는다 | IEC 62264-1 미리보기 [원문 확인], ISA InTech 2021 [원문 확인] |
| "OEE는 하나로 합의된 식이다" | 곱셈의 모양은 같지만 분모와 이상 사이클 타임의 정의가 다르다. ISO 22400-2는 부록에 대안 계산을 싣고, 여섯 손실의 이름도 자료마다 다르다. 반도체는 SEMI E10·E79를 따로 쓴다 | ISO 22400-2 목차 [원문 확인], oee.com과 EPA [원문 확인], SEMI [요약만] |
| "OEE 85%가 세계 수준이다" | 널리 인용되지만 잘못 쓰이는 숫자라는 비판이 있고, OEE 교육 사이트를 운영하는 벤더조차 "mythical"이라 부른다. 원출처는 이 조사에서 확인하지 못했다 | oee.com [원문 확인], Wikipedia [2차 자료, 원문 확인] |
| "사이클 수가 곧 생산 수량이다" | 사출은 금형의 캐비티 수만큼 한 사이클에 여러 개가 나온다. OEE의 Total Count와 Ideal Cycle Time의 단위를 맞춰야 한다 | 이 노트의 추론. 직접 서술한 출처는 확보하지 못함 |
| "설비가 불량을 알려 준다" | 설비가 주는 것은 공정값이고, 양·불 판정은 검사에서 나온다. 한국 참조모델도 사출 품질을 금형 온도, 사출 속도 같은 공정 조건과 외관·중량 같은 검사 항목으로 나눠 적는다 | 스마트공장 참조모델 314, 317쪽 [원문 확인]. "설비는 불량을 모른다"는 문장 자체는 추론 |
| "POP와 MES는 같은 말이다" | 한국 정부 참조모델은 POP를 "생산 시작과 종료 데이터를 수집하는 수준"의 시스템으로 정의하고 기초 수준에 둔다. MES는 그보다 넓다. 다만 현장에서는 "MES/POP"로 붙여 부르는 일이 흔하다 | 스마트공장 참조모델 용어집 [원문 확인] |
| "스마트공장을 도입했다 = MES가 있다" | 2025년 발표 실태조사에서 도입 기업의 주요 기술은 ERP 76.3%, MES 14.4%였다 | 이전 조사 노트 [이번에 재확인 안 함] |
| "MQTT를 쓰면 설비 연동 표준을 따른 것이다" | MQTT는 토픽 이름도 페이로드도 정하지 않는다. 그 빈자리를 Sparkplug가 채우고, 사출성형의 업계 규격은 EUROMAP 63/77(파일, OPC UA)이다 | Sparkplug 규격 [원문 확인], EUROMAP [원문 확인] |
| "MESA가 MES 표준을 관리한다" | MESA International은 2026년 6월 30일 운영을 끝냈고 콘텐츠는 ISA가 넘겨받았다. MESA-11은 표준이 아니라 협회의 모델이었다 | ISA 보도자료 [원문 확인] |

---

## 출처별 신뢰도 정리

**직접 열어 문장을 대조한 1차·표준 계열**

- MESA White Paper 6 (1997) 사본: MES 정의, MESA-11 열한 기능, 시스템 여섯 범주. 비공식 사본이라는 단서가 붙는다.
- ISO 22400-2:2014 미리보기: MOM 네 범주, 여덟 활동, 시간 요소 정의, 약어표, 목차의 Annex B.
- IEC 62264-1:2013 미리보기: 범위, Purdue 모델 근거, 목차의 정보 범주와 정보 흐름.
- ANSI/ISA-95.00.03-2013 미리보기: 범위, 용어 정의 일부, 2005년판 대비 변경.
- ISA의 ISA-95 소개 페이지, ISA InTech 2021-10, ISA 보도자료 2026-06-30.
- OPC Foundation: OPC 10030 4.2, OPC UA 소개, OPC 40077 표지, OPC 40501-1 Annex C.2.4, 플라스틱·고무 기계 페이지.
- EUROMAP: EUROMAP 77 페이지, 기술 권고 목록.
- Eclipse Sparkplug 3.0.0 규격 PDF, mqtt.org.
- GS1 Global Traceability Standard 2.0 PDF.
- NIST SP 800-82r3 PDF, NIST/SEMATECH e-Handbook, US EPA TPM 페이지.
- 스마트공장 참조모델 v3.1 (2017), 중소벤처기업부 공고 제2022-160호.

**2차 자료나 벤더 글에 기댄 것**

- OEE의 기원(Nakajima, 1982): OEE Academy, Wikipedia.
- SECS/GEM: Wikipedia.
- c-MES, 2008년 MESA 모델: Control.com 기사, Tulip 블로그.
- 주변 시스템 정의(CMMS, EAM, PLM, SCM): IBM. LIMS: Wikipedia.
- UNS: HiveMQ. 2026 Gartner Market Guide의 내용: Siemens 블로그.

**검색 요약으로만 본 것 (인용 전 재확인 필요)**

- Gartner 용어집의 MES 정의.
- SEMI E10, E79의 내용.
- Sparkplug의 ISO/IEC 20237 발행.
- ISO 9001:2015 8.5.2의 문구, IATF 16949 8.5.2.1의 내용.
- 수준확인 제도 Level 1~5와 기초·중간·고도화의 대응.
- MESA Smart Manufacturing Model의 연도, MESA-11의 1996년 설.
- AMR Research가 Gartner의 일부가 되었다는 것, MES 용어 1990년 설(MD&DI).
