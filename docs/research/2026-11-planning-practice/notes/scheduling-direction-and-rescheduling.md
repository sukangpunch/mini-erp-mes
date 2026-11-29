# 생산 스케줄링의 방향, 능력 제약, 순서 규칙, 재계획 (ERP/MES/APS 실무, 2026-11 조사)

읽는 법

- 출처 종류 표시: [공식] 공식 문서, [사전] 표준·사전, [학술] 교과서·학술, [홍보] 벤더 홍보, [블로그] 실무자 블로그·커뮤니티, [기타].
- 확인 수준 표시: (원문) 쪽을 직접 열어 문장을 확인함. (검색 요약) 검색 결과의 발췌로만 확인했고 원문 전체는 열지 않음. 검색 요약만으로 확인한 항목은 보고서에 쓰기 전에 원문 대조가 필요하다.
- SAP 도움말은 4.6C 판이 가장 잘 열렸다. 개념은 S/4HANA 학습 자료와 겹치는 부분에서 같았지만, 판에 따라 화면 이름과 설정 경로가 다르다.
- 교과서(Pinedo, Hopp & Spearman, Vollmann 외)와 ASCM 사전 원문은 유료이거나 열리지 않아 직접 인용하지 못했다. 각 절의 "빈 곳"에 적었다.

## 1. 전진 스케줄링과 후진 스케줄링, 제품별 기본값

### Takeaway

전진(forward)은 시작일에서 앞으로 채워 가장 이른 완료일을 구하고, 후진(backward)은 납기에서 거꾸로 세어 가장 늦은 시작일을 구한다. SAP, Oracle, Dynamics 365 모두 둘 다 지원하고, MRP가 만드는 계획오더는 납기(소요일)에서 후진으로 잡는 것이 문서에 적힌 기본 동작이며, 후진으로 구한 시작일이 과거가 되면 SAP는 자동으로 전진(오늘 기준)으로 바꾼다.

### Cited Findings

정의

- 전진: "생산을 가능한 한 일찍 시작한다. 밀어내기(push) 방식이라고도 한다. 가장 이른 날짜에 시작하고 끝나도록 잡는다." 후진: "생산을 가능한 한 늦게 시작한다. 당기기(pull) 방식이라고도 한다. 완료해야 하는 날짜에서 거꾸로 세어 납기를 놓치지 않는 가장 늦은 시작일을 구한다." [공식](원문) — [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling)
- Oracle WIP: 작업(job)의 시작 일시를 넣으면 전진 스케줄링으로 완료 일시를, 완료 일시를 넣으면 후진 스케줄링으로 시작 일시를 자동으로 정한다. [공식](원문) — [Oracle WIP, Overview of Work in Process Scheduling](https://docs.oracle.com/cd/A60725_05/html/comnls/us/wip/ovwipsch.htm)
- 중간점 스케줄링(midpoint scheduling): Oracle WIP는 병목 공정의 시작이나 완료 일시를 정해 두고 그 점에서 앞뒤로 전진·후진을 함께 돌릴 수 있다. [공식](원문) — [Oracle WIP, Overview of Work in Process Scheduling](https://docs.oracle.com/cd/A60725_05/html/comnls/us/wip/ovwipsch.htm)
- Preactor(현 Siemens Opcenter APS) 사용자 안내서(17.01판, 오래된 판)는 오더를 하나씩 계획판에 싣는 방식이며 공정마다 현재 시각에서 전진으로 싣거나 납기에서 후진으로 실을 수 있고, 선택한 공정을 기준으로 앞 공정은 후진·뒤 공정은 전진으로 싣는 양방향(bi-directional) 방식도 있다고 적는다. 후진일 때 납기보다 일정 여유(delivery buffer)만큼 일찍 끝나게 둘 수 있다. [홍보·벤더 문서](검색 요약) — [Preactor 17.01 User Guide(대학 서버에 올라온 사본)](https://docs.ufpr.br/~agnelo.vieira/Preactor/Preactor_Versao17_01_UserGuide.pdf)

SAP

- SAP 생산오더의 스케줄링 유형(scheduling type)은 커스터마이징에서 정의하며 다음이 있다: 전진(기본 시작일 또는 계획 시작일에서 앞으로), 후진(기본 종료일 또는 계획 종료일에서 뒤로), 오늘 스케줄링(today scheduling, 오늘을 기본 시작일로 삼아 전진), 능력 소요만(only capacity requirements, 개별 공정을 스케줄하지 않고 기본 날짜를 공정 날짜로 복사), 시각까지 쓰는 전진, 시각까지 쓰는 후진. [공식](원문, 4.6C) — [SAP Help, Scheduling Types](https://help.sap.com/saphelp_46c/helpdata/en/b1/c042aa439a11d189410000e829fbbd/content.htm)
- 같은 내용이 1610판 도움말(공정오더 기준)에도 있다: 전진은 입력한 기본 시작일에서, 후진은 기본 종료일에서, "현재 날짜(Current date)"는 오늘을 기본 시작일로 삼아 전진한다. [공식](검색 요약) — [SAP Help 1610, Scheduling Types](https://help.sap.com/doc/7205b753128eb44ce10000000a174cb4/1610%20002/en-US/d601b753128eb44ce10000000a174cb4.html)
- 계획오더의 기본 날짜: "시스템은 계획오더의 기본 날짜를 항상 후진 스케줄링으로 구한다. 구한 시작일이 과거에 놓이면 자동으로 전진 스케줄링으로 바꾼다." 플랜트별 설정으로, 시작일이 과거가 되어도 후진 계산을 그대로 두게 할 수도 있다. [공식](원문, 4.6C) — [SAP Help, Calculating Basic Dates](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d292344af11d182b40000e829fbfe/content.htm)
- 생산오더: 주문 유형·플랜트별 스케줄링 매개변수(트랜잭션 OPU3)에 스케줄링 유형과 "과거 시작 허용 일수(Start in the past)"를 둔다. 기본 시작일이 그 일수보다 더 과거이면 시스템이 자동으로 오늘 스케줄링을 한다. 칸이 비어 있으면 항상 오늘 날짜를 쓴다. [블로그·커뮤니티](검색 요약) — [SAP Community thread 2035659](https://scn.sap.com/thread/2035659), [SAP Community thread 3163694](https://scn.sap.com/thread/3163694)
- BAPI(BAPI_PRODORD_CREATE)로 만든 생산오더는 과거 날짜를 넣어도 스케줄링 유형이 "전진"이 되고 기본 시작일이 오늘로 잡힌다. [공식 지원 문서](검색 요약, 미리보기만 열림) — [SAP KBA 3413940](https://userapps.support.sap.com/sap/support/knowledge/en/3413940)
- S/4HANA 학습 자료: 계획오더에는 "기본 날짜 결정"과 "리드타임 스케줄링" 두 방법이 있고 생산오더에는 리드타임 스케줄링만 있다. 오더는 전진이나 후진으로 스케줄할 수 있다(기본값은 적혀 있지 않음). 버퍼 시간은 감축 전략(reduction strategy)에 따라 시스템이 자동으로 줄일 수 있다. [공식](원문) — [SAP Learning, Scheduling Production Orders](https://learning.sap.com/courses/manage-production-orders-in-sap-s-4hana-manufacturing/scheduling-production-orders)

Oracle

- Oracle WIP의 상세 스케줄링(detailed scheduling)은 한 공정에서 전진, 후진, 양쪽 모두로 돌릴 수 있다. [공식](검색 요약) — [Oracle Manufacturing Scheduling User's Guide 12.1](https://docs.oracle.com/cd/E18727_01/doc.121/e15190/T473792T475131.htm)
- 제약 기반 스케줄링 엔진을 켜면, 전진은 요청 시작일에서 출발해 자원과 자재가 되는 첫 빈 시간대로 작업을 밀고, 후진은 요청 완료일에 가능한 한 가깝게 끝나도록 잡는다. [공식](검색 요약) — [Oracle Manufacturing Scheduling User's Guide 12.1](https://docs.oracle.com/cd/E18727_01/doc.121/e15190/T473792T475171.htm)

Dynamics 365

- 작업 스케줄링(job scheduling)과 공정 스케줄링(operations scheduling) 모두 전진·후진을 고를 수 있다. 방향 목록에는 "스케줄링 날짜에서 전진", "스케줄링 날짜에서 후진" 등이 있다. [공식](원문 + 검색 요약) — [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling), [Microsoft Learn, Operations scheduling options](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/operation-scheduling-options)
- 기준계획(master planning)이 만드는 계획 생산오더: "계획 생산오더는 소요일에서 후진으로 스케줄된다. 최적 일정에 맞는 능력이 없으면 시스템은 구성품을 더 이른 날짜에 요구하려고 한다." [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)

### Inferences

- 세 제품의 공통된 틀은 "MRP가 만든 계획오더는 납기에서 후진, 과거로 떨어지면 오늘에서 전진"이다. SAP는 이 전환을 문서에 명시했고, Dynamics 365는 "능력이 없으면 납기를 민다"고 적어 같은 결과를 낸다. Oracle의 MRP 계획오더가 과거 시작일을 어떻게 다루는지는 이번에 확인하지 못했으므로 이 문장은 SAP와 Dynamics 365에 대해서만 문서 근거가 있다.
- 후진이 기본인 이유는 문서에 직접 적혀 있지 않다. Microsoft가 후진을 "가능한 한 늦게 시작"으로 정의한 것에서, 재공과 완제품 재고를 일찍 쌓지 않으려는 목적이라고 추론한다. 반대로 전진은 일찍 만들어 재고를 들고 있게 되지만 납기 여유가 생긴다.
- 프로젝트의 "계획 실행 다음 근무일부터 가장 이른 빈 자리에 채운다"는 SAP의 "오늘 스케줄링"과 Oracle 제약 기반 엔진의 전진("첫 빈 시간대로 민다")에 해당한다. 실무 ERP에서는 이것이 기본이 아니라 후진이 실패했을 때의 대체 동작이다.

### Gaps

- SAP 표준 배포본에서 생산오더 유형 PP01의 스케줄링 유형 기본값이 무엇인지 공식 문서로 확인하지 못했다. 커뮤니티 글은 후진을 흔한 설정으로 다루지만 "기본값"이라고 적은 공식 문장은 찾지 못했다.
- Dynamics 365의 생산오더 스케줄링 대화창에서 방향의 기본값이 무엇인지 확인하지 못했다(생산 관리 매개변수로 정하는 값으로 알고 있으나 원문 미확인).
- Oracle Fusion Cloud Manufacturing의 작업오더 스케줄링 방향 기본값은 이번에 열어 보지 못했다. 인용한 Oracle 자료는 E-Business Suite 11i~12.2판이다.
- 전진·후진의 장단점을 서술한 교과서 원문(Vollmann 외, Hopp & Spearman)은 인용하지 못했다.
- 전진·후진 스케줄링을 설명한 한국어 자료는 검색에서 찾지 못했다(검색어가 운영체제의 CPU 스케줄링 자료로 쏠렸다).

## 2. 무한능력(MRP·리드타임 스케줄링)과 유한능력(능력 평준화, APS, MES 상세 스케줄링)

### Takeaway

ERP의 MRP와 기본 리드타임 스케줄링은 다른 오더의 부하를 보지 않는 무한능력 계산이고, 유한능력은 별도 설정이나 별도 엔진(Oracle의 제약 기반 스케줄링, Dynamics 365의 유한능력 옵션, SAP의 PP/DS, 외부 APS)에서 한다. 중소 제조사에서 어느 쪽이 얼마나 쓰이는지에 대한 믿을 만한 조사 수치는 찾지 못했다.

### Cited Findings

- Oracle WIP의 표준 상세 스케줄러는 무한능력이며 다른 작업이 거는 부하를 고려하지 않는다. 자원·자재 제약은 WIP 매개변수의 "Constraint Based Scheduling"을 켜야 쓰는 별도 엔진이 맡고, 제약 범위는 "자원만" 또는 "자원과 자재" 중에서 고른다. 자원은 스케줄 대상(Yes, Prior, Next)으로 표시해야 엔진이 그 능력을 본다. [공식](검색 요약) — [Oracle Manufacturing Scheduling User's Guide 12.1](https://docs.oracle.com/cd/E18727_01/doc.121/e15190/T473792T475131.htm)
- Dynamics 365: 유한능력을 쓰면 "스케줄된 능력이 자원의 가용 능력보다 클 수 없다. 가용 시간은 자원이 쓸 수 있고 다른 능력 예약이 없는 구간"이며 "특정 날짜의 공정 시작·종료 시각이 겹치지 않게 한다." [공식](원문) — [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling)
- Dynamics 365에서 유한능력은 세 곳에서 켜야 한다: 전역 능력 계획, 기준계획(master plan), 자원 각각. 유한능력에서는 "자원에 능력이 모자라면 납품일이 밀리고, 능력이 생기는 때에 작업이 스케줄된다." [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)
- 같은 문서의 예: 무한능력 계획이면 새 주문이 이미 부하가 걸린 용접 라인에 "오늘 8:00~12:00"로 겹쳐 실린다. 유한능력에 구간(finite capacity time fence) 1일이면 다음 날 8:00부터, 2일이면 기존 부하가 끝나는 다음 날 12:00부터 실린다. 구간 밖은 무한능력으로 본다. Microsoft는 "유한능력을 쓰는 대부분의 제조사에게 1일 구간은 너무 짧다"고 적었다. [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)
- 같은 문서의 경고: 교대 편성처럼 소요에 따라 능력이 바뀌는 곳에서는 계산된 처리 시간이 맞지 않으므로 유한능력 기능을 쓰지 말라고 한다. [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)
- Dynamics 365의 작업 스케줄링은 공정을 작업(job)으로 쪼개고 자원 그룹 안에서 "리드타임이 가장 짧은" 자원(또는 우선순위가 높은 자원)을 고르며, 이미 걸린 예약을 고려한다. 유한 자재(finite material) 옵션을 끄면 자재는 필요할 때 모두 있다고 가정한다. [공식](원문) — [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling)
- SAP: 생산오더 스케줄링은 공정별 능력 소요를 계산해 "능력 계획에 쓸 수 있게" 한다. 학습 자료의 이 쪽은 스케줄링이 능력을 제한으로 삼는다고는 적지 않았다. [공식](원문) — [SAP Learning, Scheduling Production Orders](https://learning.sap.com/courses/manage-production-orders-in-sap-s-4hana-manufacturing/scheduling-production-orders)
- Infor CloudSuite Industrial의 APS: "Infinite APS" 방식은 무한능력을 가정해 결과 날짜가 ATP 날짜이고, "APS" 방식은 자원 가용성으로 계획을 제약해 결과가 CTP 날짜다. [공식](검색 요약) — [Infor, APS Overview](https://docs.infor.com/csi/9.01.x/en-us/csbiolh/lsm1454144402967.html)
- "MRP 시스템은 능력 제약을 반영하지 않으므로 무한능력 시스템이라 부른다"는 서술이 실무 안내서에 있다. [학술·실무서](검색 요약) — [Practical Production Control, Chapter 8: MRP and Capacity Analysis](https://www.globalspec.com/reference/24687/203279/chapter-8-mrp-and-capacity-analysis)
- 벤더 주장(표시: 홍보): "MRP는 용량을 무한으로 가정해 화요일 여유가 200대여도 500대를 그날 만들라고 할 수 있다", "무한능력 ERP 스케줄링은 겹치는 제조오더를 같은 기계에 같은 시간에 배정해 계획자가 스프레드시트로 메우게 된다", "MRP는 주~월 단위, APS는 시간~일 단위". [홍보](검색 요약) — [Fabrico, MRP vs APS](https://www.fabrico.io/ro/blog/mrp-vs-aps/), [m365.fm 블로그](https://www.m365.fm/community/u/mirko-p/blog/beyond-mrp-enterprise-resource-planning-finite-scheduling/)
- 한국어 자료: APS는 수요 변화, 설비 가용성, 공정 제약을 함께 고려해 생산 순서와 일정을 계산하고, APS에서 나온 계획은 ERP로 전달되어 생산오더와 자재 계획에 반영되며, ERP·MES의 실적은 APS로 돌아와 다음 계획에 쓰인다고 설명한다. [블로그·채용 플랫폼 글](검색 요약) — [이랜서 블로그, APS가 생산 계획을 운영 기준으로 만드는 방법](https://www.elancer.co.kr/blog/detail/980)
- 지멘스 한국어 쪽은 제조 능력 계획을 "유한 용량 계획"이라고도 부르며 기존 생산 자원의 한계를 반영하는 것이라고 설명한다. [홍보](검색 요약) — [Siemens, 제조 능력 계획](https://www.siemens.com/ko-kr/technology/manufacturing-capacity-planning/)
- 도입 수치로 찾은 것은 대기업 대상뿐이다: Deloitte 2025 스마트 제조 조사에서 고급 생산 스케줄링이 대형 제조사의 35%에게 1~2순위 투자 대상이라는 인용이 검색에 나왔다. 원 보고서는 열어 보지 않았다. [기타](검색 요약, 2차 인용) — [Fabrico, Finite capacity scheduling without APS](https://www.fabrico.io/blog/finite-capacity-scheduling-without-aps/)

### Inferences

- 어디서 도는가: 자재 소요와 대략의 날짜는 ERP의 MRP(무한능력), 설비별 순서와 시각은 APS 또는 MES의 상세 스케줄링(유한능력), 실적은 MES에서 다시 올라오는 구조가 여러 자료에서 같다. 다만 Oracle과 Dynamics 365는 ERP 안에 유한능력 옵션을 갖고 있어서 "ERP는 무한, APS는 유한"으로 딱 자를 수는 없다.
- Dynamics 365의 유한능력 구간은 "가까운 며칠만 유한, 그 뒤는 무한"이라는 절충이다. 프로젝트는 전 구간을 유한으로 본다. 설비 6~10대 규모의 가상 공장에서는 계산량이 문제가 되지 않으므로 전 구간 유한이 가능하지만, 실무 제품은 계산량과 먼 미래 계획의 불확실성 때문에 구간을 둔다고 추론한다.
- 프로젝트의 "설비와 금형을 동시에 잡는다"는 실무 용어로는 주 자원과 보조 자원(secondary resource, 금형·치공구)을 함께 예약하는 것이다. Dynamics 365 문서에 보조 공정(secondary operations)이라는 말이 나오지만 금형을 보조 자원으로 잡는 구체 설정은 이번에 확인하지 않았다.

### Gaps

- 중소 제조사에서 유한 스케줄링을 얼마나 쓰는지, 스프레드시트로 하는 비율이 얼마인지에 대한 출처가 분명한 조사를 찾지 못했다. Capterra의 "23%가 스프레드시트로 계획"이라는 수치가 검색에 나왔으나 조사 방법과 대상이 발췌에 없어 쓰지 않았다.
- SAP의 능력 평준화(capacity leveling, 계획판 CM21/CM25)와 PP/DS의 유한 스케줄링 원문은 열지 못했다. SAP Learning의 PP/DS 과정 쪽은 계획 고정 구간만 다루고 있었다.
- 한국 APS·MES 벤더(미라콤, 엠아이큐브솔루션, 자이오넥스, 티라유텍)의 문서에서 이 주제를 구체적으로 다룬 쪽은 찾지 못했다. 검색 결과는 지멘스와 다쏘의 한국어 홍보 쪽과 채용 플랫폼 블로그뿐이었다.
- 하루 단위 작업지시(밤을 넘기지 않음)와 긴 작업의 날짜별 분할을 표준 동작으로 문서화한 제품은 찾지 못했다. 실무 제품은 달력과 교대 시간에 따라 한 공정이 여러 날에 걸쳐 이어지게 두는 것으로 보이나, 이를 직접 서술한 문장은 확보하지 못했다.

## 3. 작업 순서 규칙(디스패칭 규칙)과 실제 사용 근거

### Takeaway

FCFS(FIFO), SPT, EDD, 긴급률(critical ratio), 여유시간(slack) 계열의 정의는 자료마다 거의 같고 연구는 대부분 시뮬레이션 비교다. 공장들이 실제로 어떤 규칙을 얼마나 쓰는지 센 현장 조사는 찾지 못했다.

### Cited Findings

- 정의: FCFS는 작업장에 도착한 순서, SPT는 처리 시간이 가장 짧은 것 먼저(흐름 시간이 짧아짐), EDD는 납기가 이른 것 먼저(처리 시간은 보지 않음). 긴급률(CR)은 납기까지 남은 시간 ÷ 남은 처리 시간이며 값이 작은 것 먼저. 남은 공정당 여유(S/RO)는 (납기까지 남은 시간 − 남은 작업 시간) ÷ 남은 공정 수이며 작은 것 먼저. [학술·강의 자료](검색 요약) — [University of Kentucky 강의 쪽, Scheduling](https://www.uky.edu/~dsianita/300/schedule.html), [King Saud University 강의 자료](https://faculty.ksu.edu.sa/sites/default/files/scheduling_1.pdf)
- 긴급률의 분모는 자료마다 다르다(남은 전체 작업 시간, 남은 처리 시간, 해당 작업의 처리 시간). [기타](검색 요약) — [University of Kentucky 강의 쪽](https://www.uky.edu/~dsianita/300/schedule.html)
- 고전 조사 논문 둘은 문헌 조사이지 공장 실태 조사가 아니다: Panwalkar & Iskander(1977) "A Survey of Scheduling Rules", Blackstone, Phillips & Hogg(1982) "A state-of-the-art survey of dispatching rules for manufacturing job shop operations". [학술](검색 요약) — [Operations Research 25(1)](https://pubsonline.informs.org/doi/10.1287/opre.25.1.45), [Blackstone 외 서지](https://bvbvf1.bib-bvb.de/vufind/PrimoRecord/cdi_proquest_miscellaneous_23040947)
- 우선순위 규칙은 약 30년간 시뮬레이션으로 집중 연구되었고 현장 관리(Shop Floor Control) 소프트웨어에 들어 있다는 서술이 조사 논문에 있다. [학술](검색 요약) — [Springer, 우선순위 규칙 조사 논문](https://link.springer.com/article/10.1007/BF02096606)
- 한 연구는 18개 규칙을 비교해 최대 납기 지연(maximum tardiness)을 줄이는 데 EDD가 가장 좋았다고 보고했고, 다른 시뮬레이션은 버퍼 크기 5에서 평균 흐름 시간은 EDD나 SPT가 FIFO보다 나았다고 했다. [학술](검색 요약) — [JIEM 논문](https://jiem.org/index.php/jiem/article/view/331/224), [IOS Press 논문](https://ebooks.iospress.nl/pdf/doi/10.3233/ATDE220768)
- 산업 사례 하나: 협력 기업 자료로 한 워털루 대학 학위 논문은 공정 납기가 이른 순(EODD, earliest operation due date)이 그 기업에 가장 좋았다고 결론 냈다. 한 회사의 사례다. [학술](검색 요약) — [University of Waterloo 학위 논문](https://uwspace.uwaterloo.ca/bitstream/handle/10012/8940/Brown_Andrew.pdf?sequence=2)
- APS 제품의 순서 기준: Preactor는 오더를 납기, 우선순위, 또는 사용자가 정한 정렬 순서로 골라 하나씩 싣는다. [벤더 문서](검색 요약) — [Preactor 17.01 User Guide 사본](https://docs.ufpr.br/~agnelo.vieira/Preactor/Preactor_Versao17_01_UserGuide.pdf)
- ERP 제품의 자원 선택 기준: Dynamics 365 작업 스케줄링은 순서 규칙이 아니라 자원 선택 기준(리드타임이 가장 짧은 자원, 또는 우선순위 번호가 낮은 자원)을 둔다. [공식](원문) — [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling)

### Inferences

- 프로젝트의 "납기 → 주문 시각 → 줄 번호"는 EDD를 1차 기준으로, FCFS를 동점 처리로 쓰는 규칙이다. 줄 번호는 결과를 결정적으로 만들기 위한 마지막 동점 처리이며, 이는 시드를 고정해 재현하려는 프로젝트 목적에 맞는다.
- 여기서 한 가지를 구분해야 한다. 교과서의 디스패칭 규칙은 "설비가 비었을 때 대기 중인 작업 가운데 무엇을 다음에 올릴까"를 정하는 현장 규칙이다. 프로젝트의 규칙은 "계획 배치가 오더를 어떤 순서로 빈 자리에 넣을까"이며, Preactor의 "오더를 하나씩 정렬 순서대로 싣는다"와 같은 종류다. 같은 EDD라는 이름이지만 쓰이는 시점이 다르다.
- EDD는 처리 시간과 금형 교체(셋업)를 보지 않는다. 사출 공장에서는 금형 교체와 색상·수지 교체가 순서에 큰 영향을 주므로 실무 APS는 셋업을 묶는 기준을 함께 쓸 것으로 추론한다. 이 추론을 받칠 사출 업종 자료는 이번에 찾지 않았다.

### Gaps

- "공장의 몇 %가 어떤 규칙을 쓴다"는 현장 조사 통계는 찾지 못했다.
- Pinedo의 "Scheduling"과 Hopp & Spearman의 "Factory Physics" 원문은 열지 못해 규칙 정의와 EDD의 최대 지연 최소화 성질(단일 기계)을 교과서에서 직접 인용하지 못했다. 위의 EDD 결과는 시뮬레이션 논문의 발췌다.
- SAP 생산오더의 우선순위 칸이나 PP/DS의 순서 휴리스틱에 대한 공식 문서는 확인하지 못했다.

## 4. 일정이 찬 상태에서 긴급 주문 처리, 일정 불안정(nervousness)과 그 억제 장치

### Takeaway

실무 시스템은 가까운 구간을 고정(확정 구간, time fence, firming)해 자동 재계획이 그 안을 건드리지 못하게 하고, 그 안의 변경은 사람이 손으로 한다. 일정 불안정(nervousness)은 MRP에서 오더가 계획을 돌릴 때마다 바뀌는 현상을 가리키는 학술 용어이며, 일정 동결과 변경 비용 부과가 가장 효과적이었다는 연구가 있다.

### Cited Findings

일정 불안정

- Blackburn, Kropp & Millen(1986)은 MRP 시스템에서 일어나는 "오더 불안정, 즉 nervousness"를 다뤘다. 로트 크기 결정과 계획 기간(rolling horizon)에서 오는 불안정에 한정했고, 다섯 전략(계획 기간 안의 일정 동결, 1단계 뒤 lot-for-lot, 안전재고, 계획 기간 밖 예측, 변경 비용 절차)을 비교했다. 대부분 조건에서 "변경 비용을 넣어 일정 변경을 억제하거나 계획 기간 안의 일정을 동결하는 전략이 우세"했고, 안전재고와 lot-for-lot은 비용 효과가 없었다. [학술](원문, 초록) — [Management Science 32(4), 413-429](https://ideas.repec.org/a/inm/ormnsc/v32y1986i4p413-429.html)
- 재고 생산(make-to-stock) 연구 하나는 동결 길이가 누적 리드타임을 덮을 때 MPS 동결이 불안정과 비용을 줄이는 데 가장 효과적이라고 했다. [학술](검색 요약) — [서지 기록](https://bvbvf1.bib-bvb.de/vufind/PrimoRecord/cdi_proquest_journals_219544748)

확정 구간과 고정

- SAP 계획 고정 구간(planning time fence): 오늘부터 근무일로 센다. "구간 안에서는 입고 요소에 대한 수동 변경만 허용된다. 휴리스틱에 의한 자동 변경은 구간 안에서 실행되지 않는다." 구간으로 고정된 계획오더는 동적으로 고정된다(고정 표시가 따로 서지 않음). [공식](원문) — [SAP Learning, PP/DS 과정](https://learning.sap.com/courses/exploring-advanced-production-planning-with-sap-s-4hana-pp-ds/examining-additional-topics-in-production-planning-1)
- SAP에서 구간 안에 새 소요가 생기면 시스템은 계획오더를 만들어 구간의 끝에 둔다. 기존 계획이 영향을 받지 않게 하기 위해서다. [공식](검색 요약) — [SAP Help, Planning Time Fence (4.6C)](https://help.sap.com/saphelp_46c/helpdata/en/f4/7d30a944af11d182b40000e829fbfe/content.htm)
- SAP 고정: "고정된 조달 제안은 계획 실행으로 더 이상 바뀌지 않는다." 수동으로만 바꿀 수 있고, 손으로 만들거나 고친 제안에는 시스템이 고정 표시를 자동으로 단다. [공식](원문, 4.6C) — [SAP Help, Firming Procurement Proposals](https://help.sap.com/saphelp_46c/helpdata/en/f4/7d2ca444af11d182b40000e829fbfe/content.htm)
- Oracle MRP의 계획 고정 구간: 이산 품목에 대해 구간 안에서는 기존 오더를 당기라고(reschedule in) 권하지 않고 계획오더도 만들지 않는다. 다만 구간 안이어도 미루기(reschedule out)와 취소는 권할 수 있다. Oracle MRP는 수요, 계획, 출고(release) 세 가지 구간을 쓴다. [공식](검색 요약) — [Oracle MRP, Time Fence Control](https://docs.oracle.com/cd/A60725_05/html/comnls/us/mrp/tfctrl.htm)
- Dynamics 365: 동결 구간(freeze time fence)은 계획 활동을 얼릴 일수이며 Planning Optimization에서는 10.0.40판부터 기능을 켜야 쓴다. 자동 확정 구간(firming time fence)은 계획오더의 주문일(시작일)이 구간 안에 들면 기준계획 실행 중에 자동으로 확정한다. [공식](검색 요약 + 원문) — [Microsoft Learn, Master plans overview](https://learn.microsoft.com/en-my/dynamics365/supply-chain/master-planning/master-plans), [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming)

긴급 주문과 재일정 연구

- 긴급 주문 도착은 설비 고장, 주문 취소와 함께 일정 실행 중의 교란 유형으로 분류된다. [학술](검색 요약) — [Aytug 외(2005, EJOR), Executing production schedules in the face of uncertainties](https://typeset.io/papers/executing-production-schedules-in-the-face-of-uncertainties-1ml3ter5t5), [Sabuncuoglu & Goren](https://core.ac.uk/download/52933235.pdf)
- Vieira, Herrmann & Lin(2003)은 재일정(rescheduling)의 전략·정책·방법을 분류하는 틀을 냈다. 초록은 "재일정을 다룬 연구가 많지만 표준 정의와 분류가 없다"고 적는다. [학술](검색 요약) — [Journal of Scheduling 6(1)](https://www.doi.org/10.1023/A:1022235519958)
- 긴급 주문 비중에 관한 모형 연구(함부르크 공대)는 한 시뮬레이션에서 긴급 주문 비중 30%까지는 긴급 주문의 처리 시간이 안정적이었다는 선행 결과를 인용하며, 자기 모형에서는 가동 중인 작업을 끊는 선점(preemption)을 배제했다. [학술](검색 요약) — [TUHH 문서](https://tore.tuhh.de/bitstreams/ec37c8ae-a982-4f33-8110-f2b1d42a579f/download)
- APS 벤더 설명(표시: 홍보·블로그): 긴급 오더 추가나 설비 정지가 생기면 그 변경이 전체 일정에 미치는 영향을 계산해 보여 준다. 사용자가 경험이나 새 정보에 따라 일정을 손으로 고칠 수 있다. [블로그](검색 요약) — [이랜서 블로그](https://www.elancer.co.kr/blog/detail/980); [홍보](검색 요약) — [Siemens, Preactor APS](https://www.siemens.com/en-us/technology/preactor-aps/)

### Inferences

- 문서에서 읽히는 실무의 기본 틀은 "가까운 구간은 얼리고, 그 안에 생긴 새 수요는 구간 끝 뒤로 보내며, 꼭 끼워 넣어야 하면 계획자가 손으로 한다"이다. SAP가 "새 소요의 계획오더를 구간 끝에 둔다"고 적은 것이 이 틀을 가장 분명하게 보여 준다.
- 프로젝트의 "만든 작업지시는 옮기지 않는다"는 고정 구간을 무한대로 둔 것과 같다. 실무는 구간 밖의 아직 확정하지 않은 계획오더를 매번 지우고 다시 만들지만, 프로젝트에는 계획오더와 확정 오더의 구분이 없어 만든 즉시 확정이다.
- 긴급 주문 대응 수단(잔업, 작업 분할, 외주, 진행 중 작업 중단)은 이번에 본 ERP 문서에서 자동 기능으로 서술되지 않았다. 사람의 결정으로 남겨 둔 영역이라고 추론한다. 프로젝트에서 이 자리는 운영 에이전트의 변경안 등록 → 승인 → 실행 흐름과 맞닿는다.

### Gaps

- ASCM 사전의 nervousness, time fence, frozen zone, firm planned order 정의 원문은 확인하지 못했다(사전은 회원 전용).
- 동결 구간을 "누적 리드타임 − 1주"로 잡는다는 서술이 벤더 성격의 글 하나에 있었으나 수치가 글 안에서 서로 맞지 않아 쓰지 않았다. — [ifactoryapp 글](https://ifactoryapp.com/industries/manufacturing-plant/master-production-schedule-mps-erp-configuration)
- 잔업, 선점, 분할, 독촉(expediting)이 현장에서 얼마나 쓰이는지에 대한 조사 자료는 찾지 못했다.
- Vieira 외 논문의 주기적·사건 기반 재일정 분류와 Preactor의 일정 수리(Schedule Repair), 잠금(lock) 동작은 원문을 열지 못했다.
- 자동차 협력사의 납입 지시 체계(완성차의 확정 구간, 서열 납품)에서 긴급 변경을 어떻게 다루는지는 이번 조사 범위에 넣지 않았다.

## 5. 이미 출고된(released) 작업지시를 시스템이 자동으로 다시 잡는가

### Takeaway

문서로 확인된 범위에서 답은 "아니다"에 가깝다. MRP는 확정·고정된 입고 요소를 스스로 고치지 않고 당기기·미루기·취소를 예외 메시지나 권고로만 내며, 실제 변경은 계획자가 한다. 자동으로 지우고 다시 만드는 대상은 확정하지 않은 계획오더다.

### Cited Findings

- SAP 재일정 점검(rescheduling check): 시스템은 고정된 입고에 대해 "재일정 제안이 담긴 예외 메시지를 표시하고 MRP 담당자가 처리하게" 한다. 당기기를 볼 기간인 재일정 기간(rescheduling horizon)은 MRP 날짜에서 세고, 어떤 입고 요소를 볼지는 플랜트·MRP 그룹별 설정이다. 허용 오차를 두어 그 안에서는 메시지를 내지 않게 할 수 있다. [공식](원문, 4.6C) — [SAP Help, Rescheduling Check](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d2c9744af11d182b40000e829fbfe/content.htm)
- SAP 예외 메시지 번호: 10 당기기(reschedule in), 15 미루기(reschedule out), 20 취소(cancel process). 미룰 수 있는 뒤쪽 소요가 없으면 취소 메시지가 나온다. [공식 + 커뮤니티](검색 요약) — [SAP Help, Rescheduling Check (SCM 3.6판)](https://help.sap.com/doc/9dadce5314894208e10000000a174cb4/3.6/en-US/0a98b6535fe6b74ce10000000a174cb4.html), [SAP Community, 예외 10과 20의 차이](https://answers.sap.com/questions/11048371/differences-between-exception-20-and-10-in-md04.html)
- SAP 커뮤니티 답변: 재고/소요 목록(MD04)에서 재일정 제안을 그대로 반영하는 쉬운 표준 기능은 없고, 담당자가 오더 날짜를 손으로 고치는 것이 보통이다. [블로그·커뮤니티](검색 요약) — [SAP Community thread 1028141](https://archive.sap.com/discussions/thread/1028141)
- SAP S/4HANA 학습 자료: 고정된 계획오더는 고정 기간 안에서 자동으로 재일정되지 않고, 다음 계획 실행에서도 머리 정보가 유지된다. 기준 생산 계획에 영향을 주는 변경은 MRP 목록의 예외 메시지로 나온다. [공식](원문) — [SAP Learning, Executing the Planning Run in SAP S/4HANA](https://learning.sap.com/courses/exploring-production-planning-in-sap-s-4hana/executing-the-planning-run-in-sap-s-4hana)
- Oracle: 확정(firm) 오더는 "수량과 시각이 얼려진, 재일정 대상이 아닌 오더"이고, 확정된 예정 입고는 "계획 프로세스가 고치지 않는 보충 오더"다. 이산 작업이나 구매오더에 확정을 걸면 그것이 계획 고정 구간보다 뒤에 있을 때 그 품목에 구간이 자동으로 생긴다. [공식](검색 요약) — [Oracle MRP, Time Fence Control](https://docs.oracle.com/cd/A60725_05/html/comnls/us/mrp/tfctrl.htm)
- Oracle은 반대 방향의 자동화도 제공한다: Master Scheduling/MRP가 낸 이산 작업 재일정 권고를 WIP에 "자동으로 반영할 수 있다"(Planning Based Rescheduling). [공식](원문) — [Oracle WIP, Overview of Work in Process Scheduling](https://docs.oracle.com/cd/A60725_05/html/comnls/us/wip/ovwipsch.htm), [Oracle MRP, Overview of Implementing Planning Recommendations](https://docs.oracle.com/cd/A60725_05/html/comnls/us/mrp/implan.htm)
- Dynamics 365: 계획오더를 확정(firm)하면 실제 구매·이동·생산오더가 되며 이를 "출고된 오더(released orders)" 또는 "열린 오더"라고 부른다. 기준계획은 기존 계획에 조치(Actions)와 계산된 지연(Calculated delays)을 붙여 갱신할 수 있다. [공식](원문 + 검색 요약) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming), [Microsoft Learn, Master plans overview](https://learn.microsoft.com/en-my/dynamics365/supply-chain/master-planning/master-plans)
- Dynamics 365 유한능력: 유한능력이 켜진 계획과 자원에서 계획 생산오더의 스케줄링은 "이미 예약된 능력"을 고려한다. 즉 먼저 잡힌 오더는 그대로 두고 새 오더가 그 주변에 들어간다. [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)

### Inferences

- 세 제품 모두 오더에 두 단계가 있다: 계획 실행이 마음대로 지우고 다시 만드는 "계획오더"와, 사람이나 구간 규칙이 확정한 뒤 시스템이 스스로 건드리지 않는 "확정·출고 오더". 프로젝트의 "한번 만든 작업지시는 옮기지 않는다"는 뒤쪽 단계의 표준 정책과 같다. 다른 점은 프로젝트에 앞쪽 단계가 없다는 것이다.
- 실무 시스템은 옮기지 않는 대신 "옮겨야 한다"는 신호(당기기·미루기·취소 메시지)를 낸다. 프로젝트 규칙에는 이 신호가 없다. 납기가 당겨지거나 주문이 취소되었을 때 기존 작업지시에 대해 사람(또는 에이전트)에게 알릴 장치가 프로젝트에 필요한지는 설계에서 따져 볼 점이다.
- Oracle의 "권고를 자동 반영" 기능은 예외다. 켜면 출고된 작업의 날짜가 계획 결과에 따라 바뀔 수 있다. 문서가 "할 수 있다"고만 적었으므로 기본 동작이 아니라 선택 기능으로 읽었다.

### Gaps

- SAP MRP가 출고된 생산오더의 날짜를 스스로 바꾸지 않는다는 것을 직접 적은 공식 문장은 찾지 못했다. 열어 본 고정 관련 쪽은 계획오더·구매요청·납품일정만 다루고 생산오더를 언급하지 않았다. 생산오더가 고정 입고로 취급되어 재일정 점검의 예외 메시지 대상이 된다는 것은 SAP 실무에서 널리 알려진 내용이나, 이번에는 공식 원문으로 확인하지 못했으므로 추론으로 분류한다.
- Dynamics 365에서 확정된 생산오더를 기준계획이 다시 스케줄하지 않는다는 문장도 직접 찾지 못했다. "조치(Actions)"가 권고라는 점은 검색 요약으로만 확인했다.
- MES나 APS가 출고된 작업지시의 시작 시각을 현장 상황에 따라 다시 잡는 방식(일정 수리, 잠금)은 벤더 문서 원문을 확보하지 못했다.

## 6. 납기를 못 맞출 때의 처리와 전달: ATP, CTP, 납기 재약속, 예외 메시지

### Takeaway

납기 약속은 주문을 받을 때 ATP(재고와 이미 계획된 생산의 미약속분)나 CTP(능력과 자재까지 본 생산 가능일)로 계산해 주문에 확정 납기일로 적고, 계획 실행 뒤의 늦어짐은 "계산된 지연"이나 예외 메시지로 계획자에게 알린다. 못 맞추는 주문을 계획에서 빼지 않고 가능한 가장 이른 날로 잡고 지연을 표시하는 것은 Dynamics 365 문서에 적힌 동작과 같다.

### Cited Findings

- ATP 정의(ASCM/APICS 사전, CPIM 교재 발췌에서 부분 인용): "회사의 재고와 계획된 생산 가운데 약속되지 않은 부분으로, 고객 주문 약속을 지원하기 위해 기준 생산 계획에 유지된다." 기준 생산 계획의 첫 기간과 그 뒤 MPS가 있는 기간마다 계산한다. [사전](검색 요약, 교재 발췌를 통한 2차 인용) — [APICS CPIM 2019 Excerpt](https://learningsystem.ascm.org/wp-content/uploads/2018/11/APICS_CPIM_2019_Excerpt.pdf)
- CTP: Oracle 용어집은 "계획에 없던 수요를 맞추기 위해 구성 자재와 자원의 가용성을 판단하는 능력"으로 설명한다. [공식](검색 요약) — [Oracle 문서](https://docs.oracle.com/cd/E26401_01/doc.122/e48756/T309464T520483.htm)
- Infor: 무한능력 방식의 결과 날짜는 ATP 날짜, 유한능력 방식의 결과는 CTP 날짜다. [공식](검색 요약) — [Infor, APS Overview](https://docs.infor.com/csi/9.01.x/en-us/csbiolh/lsm1454144402967.html)
- Dynamics 365: 납기일 통제 방식(delivery date control)을 회사 단위로 고르고 품목별로 덮어쓸 수 있다. CTP로 계산한 날짜는 판매 주문의 확정 출하일·확정 입고일(confirmed ship/receipt date)에 들어간다. Planning Optimization용 CTP는 10.0.36판부터 기본으로 켜졌다. [공식](검색 요약) — [Microsoft Learn, Calculate sales order delivery dates using CTP](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/calculate-delivery-dates-using-ctp)
- Dynamics 365: CTP 줄이 바뀐 뒤 확정 날짜를 사용자 개입 없이 조정하는 기능(10.0.48판 이상, 미리보기)과, 확정 출하일이 있는 주문 뒤의 공급을 계획 실행 중에 지켜 주는 옵션(keep supply for confirmed demand, 미리보기)이 있다. [공식](검색 요약) — [Microsoft Learn, Optimize confirmed dates for CTP line changes](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/optimize-confirmed-dates-for-ctp-line-changes), [Microsoft Learn, Keep supply for confirmed demand](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/keep-supply-for-confirmed-demand)
- Dynamics 365 유한능력: "능력이 모자라면 납품일이 밀리고, 능력이 생기는 때에 작업이 스케줄된다." [공식](원문) — [Microsoft Learn, Finite capacity planning and scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity)
- Dynamics 365: 지연이 생기면 계획오더의 날짜가 오늘 + 계획 대상 구간(coverage time fence)보다 뒤가 될 수 있고, Planning Optimization은 지연을 항상 계산한다. [공식](검색 요약) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence), [Microsoft Learn, Parameters not used by Planning Optimization](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/not-used-parameters)
- SAP: 후진으로 구한 시작일이 과거이면 전진으로 바꿔 오늘에서 다시 잡는다(1절). 그 결과 종료일이 소요일보다 늦어진다. [공식](원문, 4.6C) — [SAP Help, Calculating Basic Dates](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d292344af11d182b40000e829fbfe/content.htm)
- SAP의 재일정 예외 메시지(당기기 10, 미루기 15, 취소 20)는 5절 참조. [공식](원문) — [SAP Help, Rescheduling Check](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d2c9744af11d182b40000e829fbfe/content.htm)
- 벤더 주장(표시: 홍보): 병목의 실제 설비종합효율(OEE)이 60%인데 일정이 85%를 가정하면 유한 일정이어도 과잉 약속을 한다. [홍보](검색 요약) — [Fabrico, MRP vs APS](https://www.fabrico.io/ro/blog/mrp-vs-aps/)

### Inferences

- 프로젝트의 "납기를 못 맞춰도 가장 이른 날에 잡고 지연을 보고한다"는 SAP의 전진 전환, Dynamics 365의 "납품일이 밀린다 + 계산된 지연"과 같은 동작이다. 실무가 여기에 더하는 것은 두 가지다. 주문을 받을 때 미리 계산해 약속하는 단계(ATP/CTP)와, 늦어진 날짜를 주문의 확정 납기일 칸에 적어 고객에게 다시 알리는 단계다.
- 프로젝트가 계획 때 재고를 먼저 보고 예약을 잡는 규칙(쓸 수 있는 재고 = 현재고 − 예약)은 ATP의 재고 부분과 같은 생각이다. 계획된 생산의 미약속분까지 약속에 쓰는 것은 ATP 정의에 들어 있지만 프로젝트에는 없다.
- 프로젝트의 유한능력 전진 배치는 그 자체로 CTP 날짜를 낼 수 있는 계산이다. 주문 접수 때 "지금 받으면 언제 되나"를 같은 계산으로 미리 돌려 보는 기능은 실무의 CTP에 해당하며, 프로젝트는 계획 실행 뒤에만 지연을 안다.

### Gaps

- ASCM 사전의 CTP 정의 원문은 확인하지 못했다. ATP 정의도 교재 발췌를 통한 부분 인용이다.
- SAP에서 납기를 못 맞추는 경우에 뜨는 날짜 관련 예외 메시지(예: 시작일이 과거, 종료일이 과거)의 번호와 문구는 공식 원문으로 확인하지 못했다. SAP의 ATP 점검과 납기 확인(판매 주문 일정 줄의 확정 수량·날짜), aATP 문서도 열지 못했다.
- 자동차 협력사에서 납기를 못 맞출 때 완성차에 알리는 절차(납입 지연 통보, 특송)에 대한 자료는 이번 조사에 넣지 않았다.

## 7. 동시 실행: 계획 실행 두 개를 한꺼번에 돌릴 수 있는가

### Takeaway

SAP MRP는 한 번의 실행 안에서 작업을 여러 묶음으로 나눠 병렬로 처리하는 것이 표준이지만, 같은 범위에 대해 계획 실행 두 개를 동시에 돌렸을 때의 잠금 동작을 적은 공식 문서는 찾지 못했다. 찾은 것은 "같은 자료를 건드리는 작업 둘을 동시에 돌리면 문제가 나니 차례로 돌리라"는 커뮤니티 수준의 권고다.

### Cited Findings

- SAP: "병렬 처리란 계획 실행을 서로 독립된 여러 작업 묶음으로 나눠 다른 세션에서 나란히 돌리는 것"이다. 계획 범위(scope of planning)를 쓰는 실행은 반드시 병렬 처리로 시작해야 하고, 세션은 "Define Parallel Processing in MRP" 설정에서 정한다. 작업 묶음은 저수준 코드(low-level code)별로 나뉘며, 한 자재에서 런타임 오류가 나도 실행은 계속된다. [공식](원문) — [SAP Learning, Executing the Planning Run in SAP S/4HANA](https://learning.sap.com/courses/exploring-production-planning-in-sap-s-4hana/executing-the-planning-run-in-sap-s-4hana)
- SAP 계획 파일(planning file): 플랜트·자재별 항목이며 저수준 코드, 변경 표시(NETCH), 재전개 표시를 갖는다. 업무 처리 중에 시스템이 자동으로 항목을 만들고, 순변경 계획(net change planning)은 MRP에 영향을 주는 변경이 있던 자재만 계획하며, 계획 실행 뒤에 항목을 지운다. [공식](원문) — [SAP Learning, Executing the Planning Run in SAP S/4HANA](https://learning.sap.com/courses/exploring-production-planning-in-sap-s-4hana/executing-the-planning-run-in-sap-s-4hana)
- MRP Live(MD01N)는 실행 전에 계획 파일 항목의 동기 오류를 찾아 고친다. [블로그·SAP 직원 블로그](검색 요약) — [SAP Blog, Automatic correction of planning file entries during MRP Live run](https://blogs.sap.com/t5/enterprise-resource-planning-blogs-by-sap/automatic-correction-of-planning-file-entries-during-mrp-live-run/ba-p/13358866)
- 전체 계획 실행은 플랜트별 변형(variant)을 둔 백그라운드 작업으로 예약할 수 있다. [공식](검색 요약) — [SAP Learning, Executing the Planning Run in SAP S/4HANA](https://learning.sap.com/courses/exploring-production-planning-in-sap-s-4hana/executing-the-planning-run-in-sap-s-4hana)
- 커뮤니티 답변: MRP 실행과 판매 쪽 재일정(SD rescheduling) 작업을 동시에 돌렸더니 두 작업이 같은 구매요청을 동시에 처리하려다 MRP가 그것을 지워 덤프가 났고, 둘을 차례로 돌리라고 권한다. [블로그·커뮤니티](검색 요약) — [SAP Community, Can running SD-rescheduling and MRP jobs concurrently cause issues?](https://answers.sap.com/questions/162387/can-running-sd-rescheduling-and-mrp-jobs-concurren.html)
- Dynamics 365: 수동 확정에는 "확정 병렬화" 옵션과 스레드 수 설정이 있다. [공식](원문) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming)

### Inferences

- 실무 ERP의 병렬성은 "한 실행 안에서 서로 겹치지 않는 묶음으로 나눠 병렬"이지, "서로 모르는 두 실행이 같은 설비 달력을 동시에 채우는 것"이 아니다. SAP가 저수준 코드별로 묶음을 나누는 것은 상위 품목의 결과가 하위 품목의 소요가 되므로 순서를 지키기 위해서라고 추론한다.
- 유한능력 배치는 먼저 넣은 오더가 뒤 오더의 빈 자리를 바꾸므로 순서에 의존한다. 두 실행이 동시에 같은 설비·금형의 빈 자리를 읽으면 이중 예약이 나올 수 있다. 프로젝트의 "한 번에 한 실행만"은 이 문제를 가장 단순하게 막는 방법이며, 계획 실행을 야간 배치 하나로 예약해 돌리는 실무 운영 방식과 결과가 같다.
- 프로젝트의 금형 이중 예약 금지는 DB 제약으로 막지 못한다고 규칙에 적혀 있으므로, 실행을 하나로 제한하는 잠금이 그 검사의 전제가 된다. 이것은 프로젝트 규칙에서 나온 추론이다.

### Gaps

- SAP에서 같은 플랜트에 MD01/MD01N 두 개가 동시에 시작되었을 때 무엇이 일어나는지(자재 단위 잠금, 실행 단위 잠금, 뒤 실행의 건너뛰기)를 적은 공식 문서나 SAP 노트를 찾지 못했다. 이 질문은 답하지 못한 채로 남는다.
- Dynamics 365의 기준계획 실행 둘을 같은 계획에 대해 동시에 돌렸을 때의 동작도 문서로 확인하지 못했다. 검색 요약에 "다중 스레드 기준계획과 공정 스케줄링을 쓰면 유한능력이 고려되지 않는다"는 문장이 있었으나 어느 쪽에서 나온 문장인지 특정하지 못했고 원문을 열지 않았다. 사실이라면 프로젝트의 "유한능력 + 실행 하나" 조합을 직접 뒷받침하는 근거가 되므로 원문 확인이 필요하다. 후보 쪽: [Microsoft Learn, Operations scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/operations-scheduling)
- Oracle의 계획 실행 동시성(같은 계획에 대한 동시 요청 제한)은 조사하지 못했다.

## 8. 프로젝트의 여섯 가지 단순화 규칙과 실무 비교

표의 "근거 출처" 가운데 (요약)은 검색 요약으로만 확인한 것이다. "추론"이라고 적은 칸은 문서에 직접 적힌 내용이 아니다.

| 프로젝트 규칙 | 실무에서는 어떻게 하는가 | 이 프로젝트의 단순화와 다른 점 | 근거 출처 |
| --- | --- | --- | --- |
| 1. 계획 순서: 납기 → 주문 시각 → 줄 번호 | 오더를 하나씩 싣는 APS는 납기, 우선순위, 사용자 정렬 순서 가운데 골라 쓴다. 현장 순서 규칙으로는 FCFS, SPT, EDD, 긴급률, 여유시간이 알려져 있고 비교 연구는 대부분 시뮬레이션이다. | 프로젝트는 EDD에 FCFS 동점 처리를 붙인 고정 규칙 하나다. 실무는 고객 우선순위, 처리 시간, 셋업(금형·색상 교체)도 기준에 넣을 수 있고 계획자가 순서를 손으로 바꾼다(셋업 부분은 추론). 현장에서 어떤 규칙이 많이 쓰이는지의 통계는 찾지 못했다. | [Preactor 안내서 사본](https://docs.ufpr.br/~agnelo.vieira/Preactor/Preactor_Versao17_01_UserGuide.pdf)(요약), [University of Kentucky 강의 쪽](https://www.uky.edu/~dsianita/300/schedule.html)(요약), [Panwalkar & Iskander 1977](https://pubsonline.informs.org/doi/10.1287/opre.25.1.45)(요약) |
| 2. 전진 스케줄링: 계획 실행 다음 근무일부터 가장 이른 빈 자리 | MRP의 계획오더는 납기에서 후진으로 잡는 것이 SAP와 Dynamics 365의 문서상 동작이다. 후진으로 구한 시작일이 과거이면 SAP는 자동으로 전진(오늘 기준)으로 바꾼다. 전진은 생산오더의 선택지 가운데 하나다. | 프로젝트는 항상 전진이라 일찍 만들어 완제품 재고를 들고 있게 된다. 실무 기본인 후진은 재고를 늦게 쌓는 대신 여유가 없다(목적 부분은 추론). 프로젝트의 동작은 SAP의 "오늘 스케줄링"과 같은 종류다. | [SAP Help, Calculating Basic Dates](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d292344af11d182b40000e829fbfe/content.htm), [SAP Help, Scheduling Types](https://help.sap.com/saphelp_46c/helpdata/en/b1/c042aa439a11d189410000e829fbbd/content.htm), [Microsoft Learn, Finite capacity](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity) |
| 3. 유한능력: 설비·금형 이중 예약 금지, 작업지시는 하루 단위, 긴 작업은 같은 설비·금형으로 날짜별 분할 | ERP의 기본 스케줄링은 무한능력이고(Oracle WIP 표준 스케줄러, Dynamics 365의 기본), 유한능력은 따로 켜는 옵션이나 별도 엔진·APS에서 한다. Dynamics 365는 유한능력을 가까운 구간(time fence)에만 적용하고 그 뒤는 무한으로 본다. | 프로젝트는 전 구간을 유한으로 보고 금형까지 함께 예약한다. 하루 단위로 자르고 밤을 넘기지 않는 규칙을 표준 동작으로 적은 제품 문서는 찾지 못했다. 실무 제품은 달력과 교대에 따라 한 공정이 여러 날에 걸치게 두는 것으로 보인다(추론). | [Microsoft Learn, Finite capacity](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity), [Microsoft Learn, Job scheduling](https://learn.microsoft.com/en-us/dynamics365/supply-chain/production-control/job-scheduling), [Oracle Manufacturing Scheduling 12.1](https://docs.oracle.com/cd/E18727_01/doc.121/e15190/T473792T475131.htm)(요약) |
| 4. 만든 작업지시는 이후 계획 실행이 옮기지 않는다 | 확정·고정된 오더는 계획 실행이 스스로 고치지 않는다(SAP 고정 제안, Oracle 확정 오더). 대신 당기기·미루기·취소를 예외 메시지나 권고로 내고 계획자가 처리한다. 확정하지 않은 계획오더는 실행마다 다시 만든다. 가까운 구간은 고정 구간으로 얼린다. | 프로젝트에는 계획오더와 확정 오더의 구분이 없어 만든 즉시 확정이고 고정 구간이 무한대인 셈이다. 실무에 있는 "옮겨야 한다"는 신호(예외 메시지)가 프로젝트에는 없다. Oracle은 권고를 자동 반영하는 선택 기능도 있다. | [SAP Help, Firming Procurement Proposals](https://help.sap.com/saphelp_46c/helpdata/en/f4/7d2ca444af11d182b40000e829fbfe/content.htm), [SAP Help, Rescheduling Check](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d2c9744af11d182b40000e829fbfe/content.htm), [Oracle MRP, Time Fence Control](https://docs.oracle.com/cd/A60725_05/html/comnls/us/mrp/tfctrl.htm)(요약), [Blackburn 외 1986](https://ideas.repec.org/a/inm/ormnsc/v32y1986i4p413-429.html) |
| 5. 납기를 못 맞춰도 가장 이른 날에 잡고 지연을 보고한다 | 같은 동작이다. Dynamics 365는 능력이 모자라면 납품일을 밀어 능력이 생기는 때에 잡고 지연을 계산해 보여 준다. SAP는 전진으로 바꿔 오늘에서 다시 잡는다. 여기에 더해 주문 접수 때 ATP/CTP로 미리 약속일을 계산하고 주문에 확정 납기일을 적는다. | 프로젝트는 계획 실행 뒤에야 지연을 안다. 주문 접수 시점의 약속 계산(ATP/CTP)과 확정 납기일을 고객에게 다시 알리는 단계가 없다. 프로젝트의 재고 예약은 ATP의 재고 부분에 해당한다(추론). | [Microsoft Learn, Finite capacity](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/finite-capacity), [Microsoft Learn, CTP](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/calculate-delivery-dates-using-ctp)(요약), [SAP Help, Calculating Basic Dates](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d292344af11d182b40000e829fbfe/content.htm), [APICS CPIM 발췌](https://learningsystem.ascm.org/wp-content/uploads/2018/11/APICS_CPIM_2019_Excerpt.pdf)(요약) |
| 6. 계획 실행은 한 번에 하나만 | SAP MRP는 한 실행 안에서 저수준 코드별 작업 묶음으로 나눠 병렬 처리한다. 같은 범위에 실행 둘을 동시에 돌렸을 때의 공식 동작은 찾지 못했다. 같은 자료를 건드리는 작업은 차례로 돌리라는 커뮤니티 권고가 있다. | 프로젝트는 실행 안의 병렬도 없이 실행 하나를 통째로 직렬화한다. 유한능력 배치가 순서에 의존하므로 이 제한이 이중 예약 검사의 전제다(추론). 실무의 문서화된 잠금 방식과 비교할 근거는 확보하지 못했다. | [SAP Learning, Executing the Planning Run](https://learning.sap.com/courses/exploring-production-planning-in-sap-s-4hana/executing-the-planning-run-in-sap-s-4hana), [SAP Community, 동시 실행 문제](https://answers.sap.com/questions/162387/can-running-sd-rescheduling-and-mrp-jobs-concurren.html)(요약) |
