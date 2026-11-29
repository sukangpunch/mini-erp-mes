# 계획 구간, 타임 펜스, 오더 릴리스: 어느 수주를 지금 생산오더·작업지시로 바꾸는가

조사일 2026-11-26. 출처 종류는 각 줄에 [공식 문서] / [표준·사전] / [교과서·학술] / [벤더 홍보] / [실무자 블로그] / [기타]로 적었다.

확인 수준 표기:

- **(전문 확인)**: 해당 쪽을 직접 받아 읽고 인용했다.
- **(검색 요약만)**: 검색 결과의 요약·발췌로만 확인했다. 원문을 직접 읽지 못했으므로 인용 문구와 URL의 대응이 틀릴 수 있다. 보고서에 쓰기 전에 원문 확인이 필요하다.

읽지 못한 것(먼저 밝힘): ASCM/APICS 사전 원문, Vollmann·Jacobs 교과서, Hopp & Spearman "Factory Physics" 원문, SAP 블로그 "When should you convert planned orders to production orders"(403), INFORMS 논문 초록 쪽(403), Kirchhoff 공급자 물류 매뉴얼(404), LISI 매뉴얼(PDF 글자 추출 실패). 이들에 기댄 내용은 모두 (검색 요약만)이거나 Gaps에 두었다.

---

## 1. 표준 개념과 정의 (계획 구간, PTF, DTF, 동결·준동결·유동 구간, 확정 계획오더, 릴리스 구간)

### Takeaway
타임 펜스는 "오늘부터 N일 안쪽에서는 계획 엔진이 할 수 있는 일을 제한한다"는 경계선이고, 벤더 문서들이 공통으로 세 가지를 구분한다: 수요 타임 펜스(예측을 빼고 실제 주문만 봄), 계획 타임 펜스(엔진이 새 계획오더를 만들거나 앞당기지 않음), 릴리스 타임 펜스(이 안에 든 계획오더만 실제 오더로 바꿈). ASCM 사전 원문은 이번 조사에서 직접 확인하지 못했다.

### Cited Findings
- 수요 타임 펜스(demand time fence, DTF)의 APICS 정의는 "that point in time inside of which the forecast is no longer included in Total Demand"이다. NetSuite 용어집이 APICS를 인용한 2차 출처다. (검색 요약만) — [NetSuite Supply Planning Glossary](https://docs.oracle.com/en/cloud/saas/netsuite/ns-online-help/section_163664509886.html) [공식 문서, APICS 재인용]
- 계획 타임 펜스(planning time fence, PTF): "The planning time fence is bordered by the current date and a date within which the planning process does not alter the current material plan or master schedule." (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 수요 타임 펜스(Oracle): "Within the demand time fence, Oracle MRP only considers actual demand. Outside the demand time fence, the planning process considers forecast demand." (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 릴리스 타임 펜스(release time fence): "bordered by the current date and a date within which the planning process automatically releases planned orders to Oracle Work in Process as discrete jobs or to Oracle Purchasing as purchase requisitions." 자동 릴리스 조건에는 "the new due date lies within the auto-release time fence", "the lead time is not compressed"가 들어 있다. (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 계획 타임 펜스 안에서의 엔진 동작(이산 품목): "the planning process does not reschedule in (create earlier) order due dates or create new planned orders for the item to satisfy net demand requirements. However, the planning process can reschedule out or cancel an order when it determines that such orders create excess supply." (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 확정 오더(firm order): "A firm order is an order that is frozen in quantity and time (unavailable for rescheduling)." Oracle은 확정 오더가 있으면 그 지점까지를 타임 펜스로 취급한다("resources committed to meeting the firm order would be unavailable for orders scheduled earlier"). (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 타임 펜스 길이를 정하는 기준: "You can define the demand, planning, and release time fence for the item as either the cumulative manufacturing lead time, cumulative total lead time, total lead time, or a user-defined time fence." (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 타임 펜스를 두는 이유: "you can easily change the master production schedule for an item beyond its cumulative lead time, with little effect on related material and capacity plans. However, changes inside the cumulative lead time cause increasing difficulty, to a point where you should resist such changes because of their effect on other operations." 또한 타임 펜스는 "define short term regions within which planning restrictions minimize costly disruption to shop floor and supplier schedules." (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 계획 구간(planning horizon): "The planning horizon represents the period during which requirements are generated and supply is planned." 타임 펜스: "Generally, a time fence is a point in time before which a certain restriction applies." Infor LN은 계획 구간이 "an order horizon and/or a master-planning horizon"으로 이뤄진다고 적는다. (전문 확인) — [Infor LN, Horizons and time fences](https://docs.infor.com/ln/2022.x/en-us/lnolh/cpordplanug/cpom000023.html) [공식 문서]
- 타임 펜스 일반 정의(IBF 용어집): "Borderlines between different periods in the planning horizon, separating windows of time where planning restrictions may be employed to minimize costly disruptions in the supply chain." (검색 요약만) — [IBF Glossary, Time Fence](https://ibf.org/knowledge/glossary/time-fence-282) [표준·사전]
- 확정 계획오더(firm planned order): NetSuite 용어집은 계획 담당자가 확정한 계획오더이며 다음 계획 실행 때 지워지지 않는다고 설명한다. (검색 요약만, 문구는 요약) — [NetSuite Supply Planning Glossary](https://docs.oracle.com/en/cloud/saas/netsuite/ns-online-help/section_163664509886.html) [공식 문서]
- 운영관리 교재의 "Stabilizing the MPS" 절은 MPS를 수요 타임 펜스와 계획 타임 펜스로 세 구간으로 나누고, 수요 타임 펜스 안의 변경은 상위 승인이 필요하며 계획 타임 펜스 안의 변경은 마스터 스케줄러가 처리하고 그 바깥은 시스템 로직이 조정한다고 설명한다. (검색 요약만. 원문 쪽은 403으로 읽지 못했다) — [O'Reilly, Operations Management: An Integrated Approach, "Stabilizing the MPS"](https://www.oreilly.com/library/view/operations-management-an/9781118122679/supled-sec012.html) [교과서·학술]

### Inferences
- 벤더마다 이름은 다르지만 기능은 같은 세 층으로 정리된다: (가) 무엇을 계획 입력으로 볼지 자르는 창(D365의 coverage time fence, Infor의 planning horizon), (나) 이미 세운 계획을 엔진이 건드리지 못하게 하는 창(PTF, freeze), (다) 제안을 실제 오더로 바꾸는 창(release/firming time fence, SAP의 opening period). 이 프로젝트의 질문("납기가 창 안에 든 줄만 계획할 것인가")은 (가)와 (다)를 한 번에 정하는 질문이다.
- "동결(frozen) / 준동결(slushy) / 유동(liquid)"은 위 두 펜스(DTF, PTF)로 나뉜 세 구간에 붙이는 교육용 이름으로 보인다. 다만 이 대응을 명시한 1차 출처를 이번에 읽지 못했다.

### Gaps
- **ASCM/APICS 사전 원문을 확인하지 못했다.** planning horizon, planning time fence, firm planned order, frozen zone의 사전 문구는 인용할 수 없다. DTF 한 건만 NetSuite의 재인용으로 확보했다. ASCM 사전은 회원용이라 공개 검색으로 닿지 않았다.
- "frozen / slushy / liquid zone"이라는 용어를 정의한 1차 출처를 찾지 못했다. 검색에서 벤더 문서(Oracle, Infor, NetSuite)는 이 용어를 정의어로 쓰지 않았다.
- 검색 요약에 "동결 1~2주, 준고정 3~4주, 유동 5~8주 이상"이라는 예시가 나왔으나 어느 출처의 문장인지 특정하지 못했다(O'Reilly 교재, 개인 GitHub 강의 노트, monday.com 블로그가 함께 검색됨). **출처 미확정이므로 수치로 쓰지 말 것.**
- Vollmann·Jacobs "Manufacturing Planning and Control" 원문은 확인하지 못했다.
- 기억에 따르면 APICS는 계획 구간을 "최소한 누적 리드타임 이상"으로 잡으라고 가르치지만, 이번 조사에서 출처로 확인하지 못했다. Oracle 문서의 "누적 리드타임 안쪽 변경은 어렵다"는 설명이 가장 가까운 확인된 근거다.

---

## 2. 계획오더 / 확정 계획오더 / 생산오더 / 릴리스된 생산오더(작업지시)의 차이와 전환 시점

### Takeaway
계획오더는 엔진의 제안이라 다음 계획 실행 때 자유롭게 바뀌거나 지워지고, 사람이 확정(firm)하면 엔진이 손대지 못하며, 생산오더로 전환되면 계획오더는 사라지고 자재 소요가 예약(reservation)으로 바뀐다. 전환은 사람이 고르거나(수동), 시작일이 일정 일수 안에 들어온 것을 배치가 자동으로 바꾸는(시간 기준) 두 방식이 문서화돼 있다.

### Cited Findings
- D365: "When you firm planned orders, they become actual purchase orders, transfer orders, or production orders. These orders are also known as released orders or open orders." 즉 D365에서 firm은 곧 실제 오더 생성이다. (전문 확인) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]
- D365의 전환 방법 세 가지: 수동 확정(계획 담당자가 목록에서 고름), 자동 확정("the system automatically firms planned orders if the order date is within the specified time fence for firming"), 질의 기반 확정(조건으로 골라 배치로 주기 실행). (전문 확인) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]
- D365 경고문: "Uncritical firming of planned orders can cause massive numbers of unwanted purchase, transfer, and production orders to be created." (전문 확인) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]
- SAP: "When converting one planned order, it is deleted and replaced by the production order." "On component level, dependent requirements are replaced by reservations once the planned order was converted." (전문 확인) — [SAP Learning, Creating Production Orders by Planned Order Conversion](https://learning.sap.com/courses/manage-production-orders-in-sap-s-4hana-manufacturing/creating-production-orders-by-planned-order-conversion) [공식 문서]
- SAP: 전환 시 계획오더의 소요 수량, 시작·납품일, 자재, 구성품이 넘어가고 "The BOM is not exploded again." 공정 데이터는 라우팅에서 복사한다. 전환 방식은 개별(individual), 일괄(collective), 부분(partial: "a planned order is reduced in partial quantities into several production orders") 세 가지다. (전문 확인) — [SAP Help 4.6C, Planned Order Conversion](https://help.sap.com/saphelp_46C/helpdata/EN/b1/c040e1439a11d189410000e829fbbd/content.htm) [공식 문서, 구버전]
- SAP: 전환 중 수량이나 기본 종료일을 바꾸면 "a planning file entry is generated"되어 다음 MRP에서 그 자재와 구성품이 다시 계획된다. (전문 확인) — [SAP Help 4.6C, Planned Order Conversion](https://help.sap.com/saphelp_46C/helpdata/EN/b1/c040e1439a11d189410000e829fbbd/content.htm) [공식 문서, 구버전]
- Oracle: 릴리스 타임 펜스 안의 계획오더는 자동으로 WIP의 이산 작업(discrete job)이나 구매요청으로 릴리스된다. 확정 오더는 "frozen in quantity and time (unavailable for rescheduling)". (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- SAP에서 "The planned opening date represents the date on which the planned order should be converted into a production order." SAP Learning은 가까운 미래에 생산할 계획오더를 전환하는 것을 시간 기준 일괄 전환(time-oriented collective conversion)이라 부른다. (전문 확인. 뒤 문장은 요약) — [SAP Learning, Creating Production Orders by Planned Order Conversion](https://learning.sap.com/courses/manage-production-orders-in-sap-s-4hana-manufacturing/creating-production-orders-by-planned-order-conversion) [공식 문서]

### Inferences
- 네 단계의 구분은 "엔진이 다음 실행에서 무엇을 할 수 있는가"로 정리된다. 계획오더: 엔진이 수량·날짜를 바꾸고 지울 수 있다. 확정 계획오더: 엔진이 못 바꾼다(사람만). 생산오더: 계획 엔진의 대상에서 빠지고 자재 예약이 잡힌다. 릴리스된 생산오더: 현장이 실제로 착수할 수 있다(자재 불출, 실적 보고). 마지막 항목, 즉 SAP에서 릴리스가 무엇을 허용하는지는 이번에 문서로 확인하지 못해 추론으로 둔다.
- 이 프로젝트는 "계획 배치가 만든 작업지시를 다시 옮기지 않는다"고 했으므로, 프로젝트의 작업지시는 생성되는 순간 이미 "확정 + 전환"된 상태다. 표준 MRP의 "계획오더(제안)" 단계가 없다. 따라서 표준 실무에서 제안 단계가 흡수하던 변경(수주 변경, 긴급 주문)을 흡수할 층이 없고, 그 역할을 "아직 계획하지 않은 수주 줄"이 대신하게 된다. 창을 두는 선택의 의미가 여기에 있다.

### Gaps
- SAP에서 생산오더의 상태 CRTD(생성) → REL(릴리스)과 릴리스가 허용하는 것(확인, 자재 불출, 작업서 인쇄)을 공식 문서로 확인하지 못했다. SAP Learning에 "Releasing Production Orders" 과목이 따로 있다는 것만 확인했다.
- "확정 계획오더(firmed planned order)" 단계에 대한 SAP 공식 설명(확정 표시, planning time fence와의 관계)은 이번에 읽지 못했다.
- 누가 전환을 누르는가(MRP controller, 생산관리 담당)에 대한 직무 서술은 문서에서 선택 기준으로 "MRP controller"가 나온다는 것까지만 확인했다.

---

## 3. SAP의 구체적 처리: 오프닝 기간, 스케줄링 마진 키, 계획오더 → 생산오더 전환, 일괄 전환, 릴리스일

### Takeaway
SAP는 자재 마스터의 스케줄링 마진 키(scheduling margin key, SMK)에 네 가지 여유(오프닝 기간, 생산 전 여유, 생산 후 여유, 릴리스 기간)를 작업일 단위로 두고, "오프닝일 = 시작일 − 오프닝 기간"이 창 안에 든 계획오더만 일괄 전환하며, "릴리스일 = 일정상 시작 − 릴리스 기간"으로 릴리스 시점을 정한다. 즉 SAP의 창은 납기일이 아니라 **시작일** 기준이다. SAP가 권장하는 일수는 공식 문서에서 찾지 못했다.

### Cited Findings
- SMK의 정의: "the key that the system uses to determine the floats required for scheduling an order". 설정 위치는 Customizing의 Operations → Scheduling → Define Scheduling Margin Key이고 자재 마스터에 키를 지정한다. 네 값은 opening period, float before production, release period, float after production이다. (검색 요약만) — [SAP Help (ME 6.0)](https://help.sap.com/saphelp_me60/helpdata/en/c4/00b753128eb44ce10000000a174cb4/content.htm) [공식 문서]
- 오프닝 기간(opening period): "the number of working days between the date that the order is created and the planned start date". (검색 요약만) — [SAP Help (ME 6.0)](https://help.sap.com/saphelp_me60/helpdata/en/c4/00b753128eb44ce10000000a174cb4/content.htm) [공식 문서]
- 오프닝일 계산식: "Opening date = Production start date − Opening period", 오프닝 기간은 작업일 단위. (검색 요약만. SCM/APO 도움말 쪽이며 두 후보 쪽 중 어느 쪽 문장인지 특정하지 못했다) — [SAP Help SCM 7.0 EHP2](https://help.sap.com/saphelp_scm700_ehp02/helpdata/EN/49/37c95360267614e10000000a174cb4/content.htm) [공식 문서]
- 생산 전 여유(float before production)의 두 기능: "It can compensate for delays in the staging of the material components." "If there is a capacity bottleneck at the work centers involved, you can move the production dates forward in the future." 계산: "The system calculates the scheduled start by adding the float before production to the basic start date." (전문 확인) — [SAP Help 4.6C, Floats Before and After Production](https://help.sap.com/saphelp_46c/helpdata/EN/7e/d4190e455911d189400000e8323c4f/content.htm) [공식 문서, 구버전]
- 생산 후 여유(float after production): "used in the order to compensate for unexpected interruptions in the production process." 계산: "It calculates the scheduled finish by subtracting the float after production from the basic finish date." (전문 확인) — [SAP Help 4.6C, Floats Before and After Production](https://help.sap.com/saphelp_46c/helpdata/EN/7e/d4190e455911d189400000e8323c4f/content.htm) [공식 문서, 구버전]
- 릴리스일 계산: 시스템이 "subtracts the number of days defined in the release period from the scheduled start of the order", "thus calculating the release date of the order." (전문 확인. 공정오더(process order) 쪽 문서지만 같은 SMK 구조다) — [SAP Help 4.6C, Order Floats](https://help.sap.com/saphelp_46C/helpdata/EN/89/a42e36461e11d182b50000e829fbfe/content.htm) [공식 문서, 구버전]
- 일괄 전환의 선택 기준: 계획 플랜트, MRP 영역, MRP 관리자(필수), 오더 유형, 선택 사항으로 자재(와일드카드 가능), 판매오더, **오프닝일 범위**. 사용자 마스터에 오프닝 구간(opening horizon)이 정의돼 있으면 그 날짜가 제안된다. 조건에 맞는 계획오더 목록이 뜨고 담당자가 골라 Convert를 누르면 "The system converts all selected planned orders." 오더마다 로그가 남는다. 내작(in-house production) 가능한 계획오더만 후보가 된다. (전문 확인. 공정오더 쪽 문서) — [SAP Help 4.6C, Converting Planned Orders Collectively](https://help.sap.com/saphelp_46C/helpdata/EN/89/a42de3461e11d182b50000e829fbfe/content.htm) [공식 문서, 구버전]
- "In collective conversion, you can specify an opening period for selecting planned orders that are due for conversion." (전문 확인) — [SAP Learning, Creating Production Orders by Planned Order Conversion](https://learning.sap.com/courses/manage-production-orders-in-sap-s-4hana-manufacturing/creating-production-orders-by-planned-order-conversion) [공식 문서]
- 사용 트랜잭션: 계획 담당자는 CO41(일괄 전환), MD02 또는 "Convert Planned Orders" 앱으로 전환한다. (검색 요약만. 내가 읽은 쪽 본문에는 트랜잭션 코드가 없었으므로 다른 SAP Learning 과목 쪽의 문장일 수 있다) — [SAP Learning, Creating Production Orders](https://learning.sap.com/courses/exploring-business-processes-in-sap-s4-hana-discrete-shopfloor-control/creating-production-orders_c685612d-e590-417c-8145-bb4025a9fac6) [공식 문서]
- 일수의 예: SAP 블로그 글 하나가 "opening period 3일, release period 1일"인 SMK를 예로 든다. **권장값이 아니라 한 글의 예시이고, 원문은 403으로 읽지 못했다.** (검색 요약만) — [SAP Blogs, When should you convert planned orders to production orders (2021)](https://blogs.sap.com/2021/06/23/when-should-you-convert-planned-orders-to-production-orders/) [실무자 블로그]
- 포럼 답변들: 오프닝 기간은 역방향 스케줄링에서만 쓰인다, 기본 일정 계산(MRP basic scheduling)에서는 SMK가 아니라 자재 마스터의 내작 일수(in-house production time)를 쓴다, SMK는 리드타임 스케줄링에서만 효과가 있다. **포럼 글이며 서로 표현이 다르다. 공식 문서로 확인하지 못했다.** (검색 요약만) — [SAP Community, Scheduling Margin Key](https://community.sap.com/t5/enterprise-resource-planning-q-a/scheduling-margin-key/qaq-p/8034942), [SAP Archive thread](https://archive.sap.com/discussions/thread/1068875) [실무자 블로그(포럼)]

### Inferences
- SAP의 날짜 사슬은 다음과 같이 읽힌다(확인된 식을 이은 것): 기본 시작일(basic start) → 여기에 생산 전 여유를 더한 것이 일정상 시작(scheduled start) → 일정상 시작에서 릴리스 기간을 뺀 것이 릴리스일. 오프닝일은 시작일에서 오프닝 기간을 뺀 날로, "이 날부터는 생산오더로 바꿔도 된다"는 표시다. 즉 SAP는 수요일(납기)에서 거꾸로 시작일을 구하고(역방향), 그 **시작일이 가까워졌을 때** 전환한다.
- 이 프로젝트는 정방향(가장 이른 시작)으로 잡으므로, SAP식 "시작일이 창 안에 들 때 전환"을 그대로 옮기면 모든 주문이 곧바로 창 안에 든다(가장 이른 시작은 항상 가깝다). 정방향 스케줄링에서 창을 두려면 창의 기준이 시작일이 아니라 **납기일**이어야 하고, 이는 SAP가 아니라 D365의 coverage time fence(수요 날짜 기준으로 입력을 자름)와 같은 방식이다.
- 오프닝 기간이 "계획 담당자가 전환을 처리할 사무 여유"라는 통상적 설명은 이번에 공식 문구로 확인하지 못했다. 확인된 것은 일괄 전환의 선택 조건으로 쓰인다는 사실뿐이다.

### Gaps
- **SAP가 문서화한 "전형적인 값"은 찾지 못했다.** 표준 납품 SMK(예: 000, 001)의 기본 일수는 기억에 있으나 출처로 확인하지 못했으므로 적지 않는다.
- 릴리스일 기준 일괄 릴리스(CO05N)의 선택 조건을 다룬 공식 문서를 찾지 못했다. 검색에서 CO05N과 릴리스일의 관계를 설명한 결과가 나오지 않았다.
- S/4HANA 현행 버전 도움말(help.sap.com의 최신 쪽)은 내용이 받아지지 않아(빈 쪽) 4.6C 구버전 문서와 SAP Learning으로 대신했다. 개념 구조는 같다고 보이나 현행 화면·필드명은 재확인이 필요하다.
- "오프닝 기간은 짧게 잡아야 한다"는 SAP Learning의 조언이 검색 요약에 나왔으나 내가 읽은 본문에는 없었다. 미확인.

---

## 4. 동결 기간·릴리스 구간의 전형적 길이 (이산 제조, 자동차 1·2차 협력사)

### Takeaway
"전형적인 값"을 뒷받침하는 조사 통계는 찾지 못했다. 확인된 것은 (가) ERP의 기본값과 길이 설정 기준(리드타임), (나) 개별 자동차 부품사의 공급자 매뉴얼에 적힌 계약상 숫자 몇 건, (다) 블로그의 일화뿐이다. 자동차에서는 길이가 업계 표준이 아니라 고객사별 납품 계약(공급자 물류 매뉴얼)으로 정해진다.

### Cited Findings
- D365의 coverage time fence 기본값은 100일(달력일)이다: "The default system value is 100 days." 길이 기준: "To help avoid delays, you must ensure that the coverage time fence is longer than the total lead time." (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- D365(Planning Optimization)의 자동 확정 창은 시작일 기준이라 리드타임을 더할 필요가 없고, "To firm all orders that must start during the current week, the firming time fence must be one week." 구 엔진은 소요일(종료일) 기준이라 "the firming time fence must be the lead time plus one week." (전문 확인. 권장값이 아니라 "이번 주 시작분을 확정하려면"이라는 예시다) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]
- Oracle은 고정 일수 대신 품목별로 누적 제조 리드타임, 누적 총 리드타임, 총 리드타임, 사용자 정의 중 하나를 타임 펜스 길이로 쓰게 한다. (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]
- 자동차(독일 실무): 구속력 있는 수량은 단기 납입지시(call-off)와 생산·자재 릴리스 기간으로 전달되고 고객은 그 기간에 해당하는 수량을 인수·지불할 의무가 있다. 예측 물량은 대체로 고객을 구속하지 않는다. (검색 요약만) — [CMS, Supply chain disputes in the automotive industry (2025)](https://cms.law/en/int/publication/cms-international-disputes-digest-2025-winter-edition/supply-chain-disputes-in-the-automotive-industry) [기타(법무법인 해설)]
- Kirchhoff Automotive 공급자 물류 매뉴얼(2016): "starting from the date of SA transmission first four days up to two calendar weeks to be considered as actual and frozen call-off dates." 즉 4일에서 2주. **1개사의 계약 조건이며, 원문 PDF는 404로 직접 읽지 못했다.** (검색 요약만) — [Kirchhoff Automotive Supplier Logistics Manual V1.1 2016](https://kirchhoff-automotive.com/uploads/tx_sbdownloader/KA_SUPPLIER_Logistics_Manual__V_1.1_2016.pdf) [기타(기업 공급자 매뉴얼)]
- LISI Automotive 물류 매뉴얼(2020): 확정 기간(firm period) 이후 물량은 기간(1개월)당 ±20%까지 변동할 수 있다. 확정 기간 자체의 길이는 확인하지 못했다(PDF 글자 추출 실패). **1개사 조건.** (검색 요약만) — [LISI Automotive Logistic Manual 10-2020](https://www.lisi-automotive.com/wp-content/uploads/2021/05/lisi-automotive-logistic-manual-10-2020.pdf) [기타(기업 공급자 매뉴얼)]
- Astemo(구 Hitachi Automotive) 공급자 매뉴얼: 가공 승인(fabrication authorization) 기간 안의 부품은 고객이 구매 책임을 지고, 자재 승인(material authorization) 기간은 공급자가 자재를 조달해도 되는 범위다. 기간의 주 수는 검색 요약에 나오지 않았다. (검색 요약만) — [Astemo Americas Supplier Manual, Section 03 Production Control, Issue 10](https://www.am.astemo.com/sites/default/files/2025-09/Section%2003%20-%20Production%20Control%20-%20Issue%2010.pdf) [기타(기업 공급자 매뉴얼)]
- Motherson 납품 기준: 릴리스의 각 줄에 F(firm, 출하 확정)와 P(planning, 계획용) 코드가 붙는다. (검색 요약만) — [Motherson, Appendix B Supplier Delivery Standards](https://suppliers.motherson.com/storage/supplier-expectations/vision/Appendix_B_Supplier_Delivery_Standards.pdf) [기타(기업 공급자 매뉴얼)]
- 승인(authorization)의 본질: 구매자가 승인한 구간은 "you bear the risk if you do not need the goods", 즉 필요 없어져도 구매자가 위험을 진다. (검색 요약만) — [Infor LN, Purchase schedule authorizations](https://docs.infor.com/ln/2026.x/en-us/lnolh/crossschedug/tdom000001.html) [공식 문서]
- 일화(한국어): 소설 형식의 브런치 연재 글의 "실무노트"가 "D-7에는 생산계획을 확정하고, D-3부터는 원칙적으로 변경하지 않는다", "D-3부터 D-day까지를 Frozen zone으로 설정했다"고 적는다. **작성자의 직업·경력이 밝혀져 있지 않고 글 자체가 설정한 값이다. 업계 통계가 아니다.** (전문 확인) — [브런치, 9화. 계획은 시간의 언어다](https://brunch.co.kr/@invinoforecast/27) [실무자 블로그(소설 형식)]

### Inferences
- 문서들이 일수 대신 일관되게 제시하는 것은 **길이를 정하는 규칙**이다: 창은 총 리드타임보다 길어야 한다(D365), 펜스는 누적 리드타임에 맞춘다(Oracle). 따라서 "14일이 전형적인가"는 출처로 답할 수 없고, "이 공장의 주문 한 건이 수주에서 출하까지 걸리는 시간보다 14일이 긴가"로 바꿔 물어야 한다.
- 자동차 협력사의 구조는 두 겹이다: 고객이 보내는 확정 구간(며칠~2주 수준의 사례가 있음)과 그 뒤의 예측 구간(변동 허용 폭이 있음). 협력사 내부의 릴리스 창은 대개 이 고객 확정 구간에 묶일 것으로 보이지만, 이를 직접 서술한 출처는 찾지 못했다.
- 이 프로젝트의 수주는 "머리와 줄"이 있는 개별 수주 방식이고 자동차 실무의 누적 납입지시(scheduling agreement + call-off) 방식이 아니다. 위 자동차 숫자를 그대로 옮기기 어렵다는 점을 보고서에서 밝혀야 한다.

### Gaps
- **이산 제조나 자동차 1·2차 협력사의 동결 기간·릴리스 구간 길이에 대한 설문·통계는 찾지 못했다.** 있는 것은 개별 기업 매뉴얼의 숫자(Kirchhoff 4일~2주)와 블로그 일화(D-7, D-3)뿐이며 둘 다 일반화할 수 없다.
- 현대·기아 협력사의 납입지시 확정 기간(예: 주간 확정, D+n 서열)에 대한 공개 문서를 찾지 못했다. 한국어 검색에서 수치가 나오지 않았다.
- VDA 4905 / Odette DELFOR 표준 자체는 메시지 형식이며, 검색 결과에서 동결 구간의 주 수를 정한 대목은 나오지 않았다. 표준이 길이를 정하지 않는다는 것까지는 확인하지 못했고 "찾지 못했다"가 정확하다.
- Webasto, Benteler, Röchling(플라스틱 부품사)의 공급자 물류 매뉴얼이 검색에 나왔으나 내용을 읽지 못했다. Röchling 매뉴얼은 이 프로젝트의 가상 업종(플라스틱 부품)과 가장 가까우므로 추가 확인 가치가 있다: https://roechling.com/fileadmin/downloads/Roechling_Automotive/Purchasing/RA_Global_Supplier_Logistics_Manual_DE_EN.pdf

---

## 5. 너무 일찍 릴리스할 때와 창이 너무 짧을 때의 단점

### Takeaway
일찍 릴리스하면 현장 재공(WIP)과 대기 시간이 늘고 급한 주문의 리드타임을 통제하기 어려워진다는 것이 워크로드 컨트롤(WLC) 연구와 Factory Physics 계열의 공통 주장이며, 계획을 얼리면 변경은 줄지만 비용이 늘 수 있다는 것이 MPS 동결 연구의 결과다. 창이 너무 짧을 때의 위험은 D365 공식 문서가 직접 적는다(창은 총 리드타임보다 길어야 하고, 창 밖의 수요는 보충도 지연 계산도 되지 않는다).

### Cited Findings

**일찍 릴리스할 때**
- WLC의 기본 구조: 주문을 현장 앞 대기 풀(pre-shop pool)에 두고 작업장 부하 한도에 맞춰 릴리스해 WIP를 일정 수준으로 유지하고 작업장 앞 대기열을 짧게 한다. 문헌은 이것이 WIP와 리드타임을 안정시킨다고 보고한다. (검색 요약만) — [Thürer, Stevenson, Silva (2011), Three decades of workload control research, Lancaster eprints](https://eprints.lancs.ac.uk/45658/1/10.pdf) [교과서·학술]
- WLC 연구의 한계: 리드타임과 WIP가 크게 줄었다는 보고는 많지만 어떻게 성공했는지 설명한 경우는 드물고, 실제 구현은 어렵다. (검색 요약만) — [Stevenson et al. (2011), Lancaster eprints](https://eprints.lancs.ac.uk/45803/1/10.pdf) [교과서·학술]
- 릴리스 통제의 목적을 "급하지 않은 작업을 늦춰 병목 앞의 WIP를 통제하고 급한 작업의 리드타임을 통제하는 것"으로 본 MIT 석사 논문이 있다. (검색 요약만) — [MIT DSpace thesis](https://dspace.mit.edu/bitstream/1721.1/38291/2/153312682-MIT.pdf) [교과서·학술(학위논문)]
- Factory Physics의 CONWIP 효율 법칙: "For a given level of throughput, a push system will have more WIP on average than an equivalent CONWIP system." (검색 요약만. 교재 원문이 아니라 법칙을 정리한 2차 자료) — [Factory Physics Principles (정리본)](https://www.academia.edu/9095016/Factory_Physics_Principles) [교과서·학술, 2차]
- WIP 과부하 구간에서는 "throughput is essentially independent of WIP so increasing WIP in the system only increases cycle time and has little or no effect on throughput." 반대로 WIP가 너무 적으면 산출이 급감한다("too little WIP is as bad as too much WIP"). (검색 요약만) — [IndustryWeek, The Great Push vs. Pull Diversion](https://www.industryweek.com/leadership/companies-executives/article/21964751/the-great-push-vs-pull-diversion) [기타(업계 매체 기고)]
- 무분별한 확정은 원치 않는 생산오더를 대량으로 만든다는 D365의 경고. (전문 확인) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]
- 먼 미래의 수요를 계획에 넣으면 "noise"가 생긴다: coverage time fence는 "help prevent 'noise' caused by supply suggestions that don't require attention for months. Examples include next year's forecast and customer orders that are placed far beyond the normal lead time." (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- 확정된 오더는 그 자원을 묶는다: Oracle은 확정 오더가 "implies that resources committed to meeting the firm order would be unavailable for orders scheduled earlier"라고 적는다. (전문 확인) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]

**계획 신경과민(nervousness)과 동결의 비용**
- MPS를 얼리면 일정 변경은 줄지만 생산·재고 비용이 늘 수 있다. 시뮬레이션에서는 계획 구간의 50%까지 얼려도 비용 영향이 미미했고, 오더 기준 동결이 기간 기준 동결보다 나았다. (검색 요약만. 초록 쪽은 403. 저자는 기억상 Sridharan, Berry, Udayabhanu이나 이번에 확인하지 못했다) — [Freezing the Master Production Schedule Under Rolling Planning Horizons, Management Science 33(9), 1987](https://pubsonline.informs.org/doi/fpi/10.1287/mnsc.33.9.1137) [교과서·학술]
- 굴러가는 계획 구간(rolling horizon) 때문에 생기는 신경과민에는 안전재고나 lot-for-lot이 비용 효율적이지 않았고, 구간 내 동결과 변경 비용 부과가 대부분의 조건에서 우세했다. (검색 요약만) — [A Comparison of Strategies to Dampen Nervousness in MRP Systems, Management Science 32(4), 1986](https://pubsonline.informs.org/doi/fpi/10.1287/mnsc.32.4.413) [교과서·학술]
- 수요 불확실성하의 다단계 MRP에서는 동결 길이가 누적 리드타임을 덮을 때 동결이 불안정성과 비용을 함께 줄이는 데 가장 효과적이었다. (검색 요약만) — [Alternative approaches for reducing schedule instability in multistage manufacturing under demand uncertainty (1995)](https://bvbvf1.bib-bvb.de/vufind/PrimoRecord/cdi_proquest_journals_219544748) [교과서·학술]
- 위 세 건은 모두 시뮬레이션 연구이며 초록 수준으로만 확인했다.

**창이 너무 짧을 때**
- 창은 총 리드타임보다 길어야 한다: "To help avoid delays, you must ensure that the coverage time fence is longer than the total lead time." (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- 창 밖의 수요는 엔진에 실리지 않는다: "If any approved supply and demand fall outside the coverage time fence, the system doesn't load them into the engine. Therefore, they don't trigger any replenishment, and the system doesn't calculate delays." (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- 창은 입력만 자르고 결과 날짜는 자르지 않는다: "Coverage time fences affect only input data for master planning. If delays occur, the resulting planned orders might have a date that is after today's date plus the coverage time fence." (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- 하위 품목(자재)의 창이 다르면 문제가 생긴다: 10.0.49부터 파생 소요(BOM 구성품 소요 등)도 그 품목의 coverage time fence로 걸러지며, 원자재의 창 설정이 다른 경우가 예로 나온다. 품목별로 창을 덮어쓸 수 있다(coverage group → item → master plan 순). (전문 확인) — [Microsoft Learn, Coverage time fences](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/coverage-time-fence) [공식 문서]
- 계획 타임 펜스 안에서는 엔진이 새 계획오더를 만들지 않으므로(Oracle), 펜스 안에 갑자기 들어온 수요는 엔진이 자동으로 채우지 못하고 사람이 처리해야 한다. (전문 확인된 문구의 직접적 귀결) — [Oracle EBS MRP, Time Fence Control](https://docs.oracle.com/cd/E18727_01/doc.121/e15188/T478564T479135.htm) [공식 문서]

### Inferences
- 이 프로젝트에 대입하면(추론이며 결정은 사용자의 몫):
  - 전부 계획하는 쪽: 정방향 스케줄링이므로 먼 납기의 줄도 가장 이른 빈 자리에 작업지시가 잡힌다. 작업지시를 옮기지 않으므로, 나중에 들어온 급한 주문은 그 뒤에 선다. 완성품은 납기보다 훨씬 일찍 재고로 들어와 그 수주 줄 몫으로 예약된 채 묵는다. 이것은 문헌이 말하는 "이른 릴리스 → WIP·재고 증가, 급한 작업의 리드타임 악화"와 같은 구조다.
  - 창을 두는 쪽: 창 밖의 줄은 재고 예약도 생산도 잡히지 않는다(D365가 적은 그대로 "보충도 지연 계산도 안 된다"). 창이 주문 한 건의 총 소요 시간(금형·설비 대기 + 사출 + 다음 근무일 이후 조립 + 양품 부족 시 추가 작업지시)보다 짧으면 창에 들어온 시점에 이미 늦다. 하루 단위 작업지시 여러 장이 필요한 큰 주문에서 특히 그렇다.
  - 자재는 재주문점 방식이라 창 밖 수요가 자재 발주를 끌지 않는다. 창 밖의 큰 주문이 한꺼번에 들어오면 재주문점만으로 자재가 모자랄 수 있다. D365가 "원자재의 창을 따로 둘 수 있게" 한 이유와 같은 문제다.
  - 재고 예약도 창의 영향을 받는다. 전부 계획하면 먼 납기 줄이 현재고를 먼저 예약해 가까운 납기 줄이 새로 만들어야 하고, 창을 두면 가까운 줄이 재고를 먼저 쓴다. 이 점을 직접 다룬 출처는 없고 프로젝트 규칙("계획은 재고를 먼저 본다")에서 나온 추론이다.
- 동결 연구의 "얼리면 안정되지만 비용이 는다"는 결과는 이 프로젝트의 "작업지시를 옮기지 않는다"(= 생성 즉시 100% 동결)에 그대로 해당한다. 문헌상 그 비용을 줄이는 방법은 동결 대상을 줄이는 것, 즉 아직 얼리지 않은 구간을 남겨 두는 것이다.
- 두 선택의 중간으로 문서에 실재하는 방식: 창을 납기 기준으로 두되 품목별 리드타임에 따라 길이를 달리한다(D365의 item 단위 override, Oracle의 품목별 누적 리드타임 펜스).

### Gaps
- Hopp & Spearman "Factory Physics" 원문에서 이른 릴리스를 직접 다룬 대목은 확인하지 못했다. 인용한 CONWIP 법칙은 2차 정리본이다.
- "일찍 릴리스하면 뒤에 온 급한 주문의 설비 용량이 막힌다"를 직접 실증한 출처는 찾지 못했다. WLC 문헌의 일반 주장과 Oracle의 확정 오더 설명으로 뒷받침되는 추론이다.
- 완제품 재고가 일찍 쌓이는 비용(보관, 설계 변경에 따른 폐기 위험)을 수치로 보인 출처는 찾지 못했다.
- 창이 짧을 때의 문제(큰 주문, 장납기 자재)를 다룬 학술 출처는 찾지 못했다. 근거는 D365 공식 문서의 주의 사항뿐이다.

---

## 6. APS 없는 중소 제조업체의 실제 방식 (주간 회의, 엑셀, 다음 주 작업지시만 발행) 및 한국 자료

### Takeaway
이 질문은 신뢰할 만한 출처로 답하지 못했다. 한국 중소 제조업의 생산계획 주기나 작업지시 발행 범위를 조사한 통계·실태 보고서는 찾지 못했고, 확보한 것은 논문 초록 수준의 간접 서술, 판매 페이지, 소설 형식의 블로그 글뿐이다.

### Cited Findings
- 한국 자동차 부품업의 생산관리는 고객사의 생산계획에 따라 이뤄지며, MES가 도입돼 있어도 활용도가 낮다는 지적이 있다. (검색 요약만. 영문 초록의 요약이며 확정 기간 수치는 없다) — [KoreaScience, JAKO202220762330371](https://koreascience.kr/article/JAKO202220762330371.pdf) [교과서·학술]
- 다품종 소량생산을 하는 중소 자동차 부품 현장의 총괄 생산계획 사례연구가 있다. 엑셀 사용 실태나 확정 기간은 검색 요약에 없다. (검색 요약만) — [KoreaScience, JAKO202210451587580](https://koreascience.kr/article/JAKO202210451587580.pdf) [교과서·학술]
- 엑셀 매크로 판매 페이지가 "중소 제조업 담당자가 작업지시서와 생산일보를 엑셀로 손으로 작성한다"는 상황을 소개한다. **제품 홍보이며 실태 조사가 아니다.** (검색 요약만) — [크몽 판매 페이지](https://kmong.com/gig/776853) [벤더 홍보]
- 주간 계획을 D-7에 확정하고 D-3부터 얼린다는 서술. **소설 형식 연재 글의 설정이며 작성자 경력 미상.** (전문 확인) — [브런치, 9화. 계획은 시간의 언어다](https://brunch.co.kr/@invinoforecast/27) [실무자 블로그(소설 형식)]
- 시스템이 있는 쪽의 "주 단위" 관행에 가장 가까운 공식 서술은 D365의 예다: 이번 주에 시작해야 하는 오더를 모두 확정하려면 확정 창을 1주로 둔다. (전문 확인) — [Microsoft Learn, Firm planned orders](https://learn.microsoft.com/en-us/dynamics365/supply-chain/master-planning/planning-optimization/planned-order-firming) [공식 문서]

### Inferences
- "APS 없는 중소업체는 주간 회의에서 다음 주 작업지시만 낸다"는 통념을 이번 조사는 **확인도 반박도 하지 못했다.** 보고서에서 이를 사실로 쓰면 안 되고, 쓴다면 "출처 없는 통념"으로 표시해야 한다.
- 확인된 사실만으로 말할 수 있는 것: 주요 ERP는 모두 "가까운 구간만 실제 오더로 바꾸는" 장치를 기본 기능으로 두고 있고(SAP 오프닝 기간과 일괄 전환, Oracle 릴리스 타임 펜스, D365 확정 창), 그 단위로 1주가 예로 쓰인다. 전부를 한꺼번에 실제 오더로 만드는 것을 기본 동작으로 둔 문서는 찾지 못했고, D365는 그것을 경고한다.

### Gaps
- **한국 중소 제조업의 생산계획 주기, 작업지시 발행 범위, 엑셀 사용률에 대한 조사 자료를 찾지 못했다.** 스마트제조혁신추진단, KAMP, 중소벤처기업부 스마트공장 실태조사에서 해당 항목을 다룬 문서는 검색에 나오지 않았다.
- 더존, 영림원 등 한국 ERP 벤더의 공개 매뉴얼에서 타임 펜스나 작업지시 발행 범위를 설명한 쪽을 찾지 못했다(검색어에 직접 넣어 보지는 못했다. 추가 검색 여지가 있다).
- 한국 대학의 생산계획·MRP 강의 자료에서 타임 펜스를 한국어로 정의한 것을 찾지 못했다. "확정구간", "계획 타임 펜스"의 한국어 표준 용어도 확인하지 못했다.
- 현대·기아 협력사의 주간·일간 납입지시 운영 방식에 대한 공개 문서를 찾지 못했다.
- 영어권 중소 제조업의 주간 계획 회의·엑셀 스케줄링 실태 조사도 이번에 검색하지 못했다.
