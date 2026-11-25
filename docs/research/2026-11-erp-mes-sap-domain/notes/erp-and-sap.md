# ERP와 SAP 조사 노트

- 조사일: 2026-11-25. 제품 이름과 유지보수 일정은 이 날짜 기준이다.
- 용도: "ERP, MES, SAP란 무엇인가" 설명 페이지의 재료. 독자는 제조 IT를 처음 접하는 개발자.
- 표기: 문장 끝의 `[S12]`는 아래 "출처 목록"의 번호다. 출처마다 종류와 확인 수준(원문 확인 / 요약만)을 적었다.
- 읽은 방법: sap.com, learning.sap.com, SAP News, SAP KBA는 페이지 본문을 내려받아 읽었다. help.sap.com은 화면이 스크립트로 그려져서, 같은 사이트가 본문을 내려주는 주소(`help.sap.com/http.svc/pagecontent`)로 해당 문서의 본문을 받아 읽었다. 출처 목록의 URL은 사람이 여는 문서 주소다.
- 열지 못한 것: Gartner 용어집(403), ASCM(APICS) 사전(열람 제한), NetSuite ERP 역사 글(403), SAP Community의 MII 지원 종료 글(403), SAP News의 RISE 발표 영문 원문(404, 지역판은 열림). 해당 주장에는 "요약만" 또는 "미확인"이라고 적었다.
- "추론"이라고 적은 문장은 출처에 그대로 있는 말이 아니라 출처들을 이어 붙인 해석이다.

---

## 1. ERP: 정의와 계보

### 1.1 정의

- SAP의 정의: ERP는 재무, 인사, 제조, 공급망, 영업, 구매 같은 핵심 업무 프로세스를 하나로 묶어 보여 주고 "single source of truth"를 주는 소프트웨어 시스템이다. [S1]
- Oracle의 정의: 회계, 구매, 프로젝트 관리, 리스크·컴플라이언스, 공급망 운영 같은 일상 업무를 관리하는 소프트웨어의 한 종류다. ERP는 "하나의 정의된 데이터 구조(스키마)"를 중심으로 설계되고 보통 공통 데이터베이스를 가진다. [S2]
- 두 벤더가 공통으로 내세우는 핵심은 기능 목록이 아니라 구조다. 모듈은 업무 영역별로 나뉘지만 같은 데이터베이스를 쓴다. SAP: "integrated module solutions or business applications that share a common database". [S1]
- 면접용 한 줄: ERP는 회사의 돈, 물건, 주문에 관한 거래를 한 데이터베이스에 기록해 부서마다 같은 숫자를 보게 하는 업무 시스템이다. (추론. S1, S2의 요약)

### 1.2 계보와 각 단계가 푼 문제

| 단계 | 시기 | 푼 문제 | 출처 |
| --- | --- | --- | --- |
| 재주문점, EOQ | 1913년 EOQ 모형(Ford W. Harris) | 품목마다 따로 "얼마 남으면 얼마를 주문"을 정했다. 완제품 계획과 부품 주문이 연결되지 않았다 | [S2] |
| MRP (Material Requirements Planning) | 1964년. IBM의 Joseph Orlicky가 개발, Black & Decker가 첫 도입 사례로 언급됨. 1970년대에 제조업의 표준 | 완제품 납기와 BOM에서 거꾸로 계산해 부품이 언제 얼마나 필요한지 구한다. MIT 강의 자료의 표현: MRP 이전에는 구매 담당과 생산 담당이 동기화되지 않았다 | [S3] [S2] [S4] |
| MRP II (Manufacturing Resource Planning) | 1983년, Oliver Wight | MRP는 자재만 봤다. MRP II는 능력 계획(설비·인력), 현장 통제, 재무까지 넣었다. MIT 자료의 MRP II 구성: 수요 관리, 예측, 기준 생산 계획(MPS), 개략 능력 계획, 능력 소요 계획(CRP), 작업 배정, 투입·산출 통제 | [S3] [S2] [S4] |
| ERP | 1990년, Gartner가 이름 붙임 | 제조 밖의 재무, 인사, 영업까지 같은 시스템과 데이터로 묶었다 | [S3] [S5] [S2] |
| 클라이언트-서버 ERP | 1990년대 | 메인프레임에서 클라이언트-서버로 옮겨 더 많은 사용자가 더 싸게 쓰게 됐다 | [S3] |
| 클라우드 ERP | 1990년대 말에 등장, 지금은 가장 흔한 배포 방식 | 서버와 업그레이드를 벤더가 맡는다. 구독형(SaaS). SAP는 배포 형태를 cloud, on-premises, two-tier, hybrid 네 가지로 든다 | [S3] [S1] |

주의할 점:

- "ERP라는 말은 1990년 Gartner가 만들었다"는 널리 인용되지만, 이번 조사에서 Gartner의 원문(용어집이나 1990년 보고서)은 열지 못했다. TechTarget은 "By 1990, analysts at research firm Gartner ... dubbing it enterprise resource planning"이라고 쓰고 [S3], IBM은 "Gartner in the 1990s"라고 쓰며 [S5], Oracle은 Gartner 이름 없이 "By 1990, technology analysts had a name"이라고만 쓴다 [S2]. Wikipedia도 "1990s"로 흐리게 쓴다 [S6]. 페이지에는 "1990년 Gartner가 붙인 이름으로 알려져 있다" 정도로 쓰는 것이 안전하다.
- MRP의 "최초"는 출처마다 다르다. Wikipedia는 1950년대 Rolls-Royce와 GE의 전산화를 먼저 든다 [S7]. 1964년, Orlicky, Black & Decker는 Oracle과 TechTarget이 함께 적는 내용이다 [S2] [S3].
- TechTarget의 정리: MRP는 사라지지 않고 ERP 안의 한 모듈로 남았다. MRP II라는 말은 ERP와 같은 뜻이 되어 거의 쓰이지 않는다. [S3]

### 1.3 "하나의 데이터베이스에 통합"의 뜻

- 뜻: 영업, 구매, 생산, 재고, 회계가 각자 DB를 두고 밤마다 맞추는 것이 아니라, 같은 마스터 데이터와 같은 거래 데이터를 본다. SAP Help: 재고 관리는 모든 거래에서 "모든 Logistics 구성요소가 함께 쓰는" 마스터 데이터(자재 마스터 등)와 거래 데이터(구매 문서 등)에 접근한다. [S8]
- 실제 예 (SAP 기준, 원문 확인):
  - 자재 이동을 전기하면 **자재 문서**(material document)가 생기고, 그 이동이 회계에 영향을 주면 **회계 문서**(accounting document)가 "자재 문서와 나란히" 생긴다. G/L 계정은 자동 계정 결정으로 갱신된다. [S9]
  - 출하 전기(post goods issue)를 하면 재고의 수량과 금액이 바뀌고, 금액 변화가 재무회계의 재무상태표 계정에 반영되며, 그 납품이 청구 대상 목록(billing due list)에 올라간다. [S10]
  - 재고 관리는 MRP에 실물 재고뿐 아니라 계획된 이동(소요, 입고 예정)도 알려 준다. 판매오더를 넣으면 가용성 점검이 되고, 납품이 만들어지면 그 수량이 "Scheduled for delivery"로 표시되며, 출하 전기 때 총재고에서 빠진다. [S8]
- 왜 중요한가 (추론): 부서 사이의 대사(맞춰 보기) 작업이 없어지고, 창고에서 한 번 입력한 것이 곧바로 회계와 계획의 입력이 된다. SAP는 이 원칙을 "문서 원칙"이라 부른다. 재고를 바꾸는 모든 사건에는 문서가 있어야 하고(no posting without a document), 전기한 문서는 고치지 못하며 취소 문서로 되돌린다. [S9]
- 이 프로젝트와의 연결 (추론): "재고는 이동 이력과 현재고를 둘 다 두고 같은 트랜잭션에서 고친다"는 규칙이 SAP의 자재 문서와 재고 수량의 관계와 같은 생각이다.

---

## 2. 제조업 ERP의 기능 영역과 문서 흐름

### 2.1 기능 영역

SAP Learning이 설명하는 업무 영역(lines of business)과 하는 일. [S11]

| 영역 | 하는 일 |
| --- | --- |
| Finance | 예산, 매입·매출 채권, 기간 마감, 재무제표. 구매 대금 지급과 판매 대금 입금이 여기로 모인다 |
| Sales | 고객 주문 접수와 확인, 납품, 반품 |
| Sourcing and Procurement | 필요한 것을 정하고, 공급사에 발주하고, 물건을 받고, 대금을 치른다 |
| R&D Engineering | 제품 설계. 결과물이 BOM이고 Manufacturing으로 넘어간다 |
| Manufacturing | MRP로 무엇이 사내에 있고 무엇을 사야 하는지 정하고, 생산 일정을 잡고 실행한다. 창고에서 자재를 내와 반제품을 만들고 최종 조립한다 |
| Asset Management | 생산에 쓰는 설비의 보전 |
| Supply Chain | 창고 관리(창고·위치·플랜트 사이의 자재 이동), 출하 납품, 운송 |
| Service, Professional Services | 설치·수리 같은 현장 서비스, 컨설팅 프로젝트 |

SAP는 Finance, Sales, Sourcing and Procurement를 "Administrative ERP"로 묶고, 물건을 만드는 회사는 그 위에 운영 쪽 영역을 더한다고 설명한다. [S11]

### 2.2 마스터 데이터와 거래 데이터

- SAP Help의 구분: 거래 데이터는 마스터 데이터와 달리 오래 유효하지 않고, 유효한 시점이 있다. [S12] (검색 결과의 문장만 봤다. 요약만)
- 풀어 쓰면 (추론): 마스터 데이터는 "무엇으로, 어디서, 어떻게 만드는가"이고 자주 바뀌지 않는다. 거래 데이터는 "언제 얼마나 주문받고, 만들고, 옮겼는가"이고 매일 쌓인다. 거래 데이터는 마스터 데이터를 가리킨다.

제조의 네 가지 핵심 마스터 (SAP Help, 원문 확인):

| 마스터 | SAP Help의 정의 | 출처 |
| --- | --- | --- |
| Material master (자재 마스터) | 회사가 한 자재를 관리하는 데 필요한 모든 정보를 담은 레코드. 설명용 데이터(이름, 크기)와 시스템을 제어하는 데이터(MRP type, price control)로 나뉜다. 조직 수준별로 계층을 이룬다(클라이언트 수준: 자재 그룹, 기본 단위. 플랜트 수준: 계획 데이터 등) | [S13] [S14] |
| BOM (Bill of Material, 자재 명세서) | 제품이나 조립품을 이루는 구성품의 "정형화된 목록". 구성품마다 번호, 수량, 단위를 가진다. MRP, 생산용 자재 준비, 원가 계산, 설비 보전에 쓰인다 | [S15] |
| Routing (공정 절차) | 자재 생산을 계획하게 해 주는 것. 생산오더의 틀이 되고 원가 계산의 기준이 된다. 공정(operation)들의 순서 | [S16] |
| Work center (작업장) | 공정이 실행되는 곳. 기계, 기계 그룹, 생산 라인, 조립 작업장, 작업자나 작업자 그룹을 나타낸다. "BOM, routing과 함께 생산 계획·통제에서 가장 중요한 마스터 데이터". 일정 계산, 능력 계획, 원가 계산에 쓰인다 | [S17] |

이 프로젝트와의 대응 (추론): 품목 = material master, BOM = BOM, 금형-설비 관계의 표준 사이클 타임 = routing의 표준 시간에 해당, 설비 = work center. 금형은 SAP에서 보통 PRT(production resources/tools)로 다루는데, 이번 조사에서 PRT의 정의 문서는 열지 않았다(미확인).

### 2.3 판매에서 청구까지 (order-to-cash)와 그 사이의 생산

```
판매오더 ──▶ (MRP) ──▶ 계획오더 ──▶ 생산오더 ──▶ 자재 출고 ──▶ 실적 확인 ──▶ 완제품 입고
 sales order            planned order  production order  goods issue   confirmation   goods receipt
                             │
                             └──▶ 구매요청 (사 오는 품목일 때)
                                                                         │
                                          출하 납품 ◀───────────────────┘
                                          outbound delivery ──▶ 피킹 ──▶ 출하 전기 ──▶ 청구
                                                                        post goods issue   billing
```

단계별 설명 (SAP 문서, 원문 확인):

1. **판매오더(sales order)**: 고객 주문. 넣는 순간 재고 가용성 점검을 할 수 있다. MRP에서는 "customer requirements"라는 소요로 잡힌다. [S8] [S18]
2. **MRP 실행**: 소요가 창고 재고와 이미 잡힌 입고 예정으로 덮이는지 확인하고, 모자라면 **조달 제안**(procurement proposal)을 만든다. 조달 제안은 설정에 따라 **계획오더**(planned order), **구매요청**(purchase requisition), 납품 일정 중 하나다. [S19]
3. **계획오더 → 생산오더**: 계획오더는 MRP가 만든 제안이고, 생산오더로 전환된다. SAP DM 문서의 표현: 생산오더는 "보통 MRP 실행의 결과물인 계획오더에서 전환된" 것이다. [S20] [S21]
4. **생산오더(production order)**: 어떤 자재를, 어디서, 언제, 얼마의 작업으로 만들지와 어떤 자원을 쓰고 원가를 어떻게 정산할지를 정한다. 생산을 통제하는 문서이면서 원가 계산의 대상이기도 하다. [S21] 처리 순서는 생성 → 일정 계산 → 능력 소요 계산 → 자재 가용성 점검 → 릴리스 → 실행(자재 출고, 실적 확인, 공정 검사, 완제품 입고) → 마감이다. 이 순서는 process order 문서에서 확인했고, production order도 같은 틀이다. [S22]
5. **자재 출고(goods issue to order)**: 오더에 쓰는 구성품을 창고에서 뺀다. 이동 유형 261. [S23] [S24]
6. **실적 확인(confirmation)**: 오더, 공정의 진행 상태를 기록한다. 양품 수량(yield), 불량 수량(scrap), 재작업 수량, 들어간 작업량(activity), 작업장, 담당자, 교대(shift)를 넣는다. [S25]
7. **완제품 입고(goods receipt for production order)**: 사내 생산에서 창고로 들어오는 입고. [S26]
8. **출하 납품(outbound delivery)**: 판매오더를 참조해서 만든다. 자재와 수량이 판매오더에서 복사된다. 피킹은 저장 위치에서 물건을 꺼내 출하 구역에 준비하는 일이다. [S10]
9. **출하 전기(post goods issue)**: 재고 수량과 금액이 줄고 회계에 반영된다. 이동 유형 601. [S10] [S24]
10. **청구(billing)**: 출하 전기 뒤에 납품이 청구 대상이 된다. 청구 문서가 매출과 매출채권을 회계에 만든다. [S10] (회계 전기의 세부 내용은 강의 제목 "Billing Process and the Integration to SAP S/4HANA Finance"로만 확인했다. 본문 미확인)

### 2.4 구매에서 지급까지 (procure-to-pay)

```
구매요청 ──▶ 구매오더 ──▶ 입고 ──▶ 송장 검증 ──▶ 지급
purchase requisition  purchase order  goods receipt  invoice verification
```

- **구매요청**: 어떤 자재나 서비스를 정해진 시점까지 정해진 수량만큼 조달해 달라는, 구매 부서에 대한 요청 또는 지시. 사람이 만들 수도 있고 MRP가 만들 수도 있다. [S27] [S19]
- **구매오더**: 공급사에 보내는 주문. [S8]
- **입고**: 납품을 구매오더를 참조해 입고로 전기한다. 이동 유형 101. [S8] [S23]
- **송장 검증**: 공급사 송장을 나중에 처리하면서 구매오더와 입고 문서의 수량과 금액이 송장과 맞는지 확인한다. 흔히 3-way match라고 부른다. 송장을 전기하면 자재 관리와 재무회계의 데이터가 함께 갱신된다. [S8] [S28]

---

## 3. MRP 계산을 예 하나로

### 3.1 용어

MIT 강의 자료(Gershwin, 2.853/2.854. 주 참고서는 Hopp과 Spearman의 Factory Physics)와 SAP Help 기준. [S4] [S19]

- **독립 수요**(independent demand): 시스템 밖에서 오는 수요. 완제품의 고객 주문이나 예측. [S4]
- **종속 수요**(dependent demand): 부품과 원재료의 수요. 상위 품목의 계획에서 계산돼 나온다. [S4]
- **총소요**(gross requirements): 언제 얼마가 필요한가. [S4]
- **순소요**(net requirements): 총소요에서 보유 재고와 입고 예정을 뺀 것. MIT 자료는 "(Gross requirements) – (On-hand inventory)"로 적고 이미 발주된 입고 예정(scheduled receipts)의 조정을 따로 다룬다. [S4] SAP는 창고 재고와 "확정된 입고 예정"으로 소요가 덮이는지 본다고 적는다. [S18]
- **로트 크기 결정**(lot sizing): 순소요를 실제 주문·생산 수량으로 바꾸는 규칙. Lot-for-lot(그 기간 순소요만큼), fixed order period(P 기간치 묶음), fixed order quantity(늘 같은 수량, EOQ로 정할 수 있음). [S4] SAP는 static, period, optimum 세 묶음으로 나눈다. [S29]
- **리드타임 오프셋**(time phasing): 입고가 필요한 날에서 리드타임을 빼서 착수일(발주일)을 구한다. [S4] SAP에서는 일정 계산이 늘 역방향이고, 시작일이 과거가 될 때만 순방향으로 바꾼다. [S30]
- **BOM 전개**(BOM explosion): 상위 품목의 계획오더 착수(planned order release)가 하위 품목의 총소요가 된다. 0단계를 끝내고 1단계, 2단계로 내려간다. [S4] SAP도 조달 수량 계산, 로트 크기 계산, 일정 계산을 끝낸 뒤에 BOM을 전개해 종속 소요를 구한다. [S31]
- 여러 제품에 쓰이는 품목은 가장 낮은 단계에서 한 번에 계산한다(low-level code). [S4]

SAP의 계획 실행 순서 (원문 확인): 계획 파일 점검 → 순소요 계산 → 조달 수량 계산(로트 크기, 스크랩, 반올림) → 일정 계산 → 조달 제안 종류 결정 → BOM 전개와 종속 소요 결정 → 예외 메시지 생성. 계획 실행은 보통 플랜트 단위로 한다. [S19]

### 3.2 예제

숫자는 설명용으로 이 노트에서 만든 것이다. 계산 규칙은 3.1의 출처를 따른다.

전제:

- 완제품 A(도어 몰딩 조립품) 1개 = 성형품 B 1개 + 클립 C 4개.
- A: 5주차에 1,000개 납품(판매오더, 독립 수요). 재고 200. 조립 리드타임 1주. Lot-for-lot.
- B(사내 생산): 재고 100. 성형 리드타임 1주. 로트는 500개 단위.
- C(구매품): 재고 1,000. 3주차에 500개 입고 예정(이미 발주됨). 구매 리드타임 2주. 발주는 1,000개 단위.

계산:

| 품목 | 총소요 | 쓸 수 있는 재고 | 순소요 | 로트 적용 뒤 수량 | 입고 필요 | 착수 또는 발주 |
| --- | --- | --- | --- | --- | --- | --- |
| A | 1,000 (5주차) | 200 | 800 | 800 | 5주차 | 4주차에 조립 착수 |
| B | 800 (4주차) = A 착수 800 × 1 | 100 | 700 | 1,000 | 4주차 | 3주차에 성형 착수 |
| C | 3,200 (4주차) = A 착수 800 × 4 | 1,000 + 500 = 1,500 | 1,700 | 2,000 | 4주차 | 2주차에 발주 |

읽는 법:

1. 독립 수요는 A뿐이다. B와 C의 수요는 A의 계획에서 계산돼 나온 종속 수요다.
2. 순소요 계산(netting): A는 1,000이 필요하지만 재고 200이 있으니 800만 만든다.
3. BOM 전개: 하위 품목의 총소요는 A의 납기(5주차)가 아니라 A의 **착수 시점**(4주차)에 생기고, 수량은 A의 고객 주문량(1,000)이 아니라 A의 **계획 수량**(800)에서 나온다.
4. 로트 크기: B는 700이 모자라지만 500 단위로 만들므로 1,000을 만든다. 남는 300은 재고가 되어 다음 계산에서 쓰인다.
5. 리드타임 오프셋: C는 4주차에 필요하고 2주가 걸리므로 2주차에 발주해야 한다. 완제품 납기는 5주차인데 가장 먼저 움직여야 하는 것은 2주차의 클립 발주다.
6. 결과물: A와 B에는 계획오더(나중에 생산오더로 전환), C에는 구매요청(나중에 구매오더로 전환)이 생긴다. [S19]

B의 아래에 수지(원재료)가 있으면 같은 계산을 한 번 더 한다. 그때 수지의 총소요는 B의 순소요 700이 아니라 계획 수량 1,000에서 나온다.

### 3.3 MRP의 한계

MIT 자료가 직접 짚는 것. [S4]

- MRP는 결정론적 계산인데 현실은 그렇지 않다. 그래서 안전 재고(수량의 불확실성)와 안전 리드타임(시점의 불확실성)을 둔다.
- 수율: N개가 필요하고 수율이 y이면 N/y개로 시작한다. (이 프로젝트의 "지시 수량 = 필요 수량 ÷ 금형의 예상 수율"과 같은 식이다.)
- 능력을 무한하다고 가정한다. 그래서 실행할 수 없는 일정이 자주 나오고 사람이 계속 손으로 고쳐야 한다.
- Nervousness: 작은 변화가 일정 전체를 크게 흔든다. 대책은 가까운 미래의 일정을 고정(freeze)하는 것이다.
- MRP는 push 방식이다. 현재 수요가 아니라 계획과 예측에 따라 자재를 투입한다.

---

## 4. SAP: 회사와 제품

### 4.1 회사

- 1972년 4월 1일, IBM 출신 다섯 명(Dietmar Hopp, Hasso Plattner, Claus Wellenreuther, Klaus Tschira, Hans-Werner Hector)이 독일에서 세웠다. 처음 이름은 SystemAnalyse Programmentwicklung. 목표는 모든 업무 프로세스를 통합하고 데이터를 실시간으로 처리하는 표준 기업용 소프트웨어였다. [S32]
- 처음 본사는 Weinheim, 사무실은 Mannheim에 있었고 나중에 Walldorf로 옮겼다. [S33] [S32]
- SAP는 "Systems, Applications, and Products in Data Processing"의 약자다. [S34]
- 1988년 SAP AG로 상장(프랑크푸르트, 슈투트가르트). [S35]
- 주요 제품(SAP가 드는 목록): SAP S/4HANA, SAP Business Technology Platform, SAP SuccessFactors(인사), SAP Ariba(구매), SAP Concur(경비), SAP Customer Experience. [S34]

### 4.2 제품 세대

| 세대 | 시기 | 특징 | 출처 |
| --- | --- | --- | --- |
| RF → R/1 | 1973년 | 첫 재무회계 시스템 RF. R은 "real time". 나중에 SAP R/1로 불림. 고객의 메인프레임에서 개발 | [S33] |
| R/2 | 1979년 개발 시작, 1981년 출시 | 메인프레임. 기업의 업무 기능을 통합 | [S32] [S35] |
| R/3 | 1991년 CeBIT에서 첫 공개, 1992년 시장 출시 | 클라이언트-서버, 일관된 그래픽 화면, 관계형 DB 사용, 여러 벤더의 서버 지원 | [S36] |
| mySAP ERP → SAP ERP (ECC) | 2003년 mySAP ERP 발표, 2004년 SAP NetWeaver 첫 버전, 2006년 SAP ERP 일반 출시 발표 | NetWeaver 기반. ECC는 "SAP ERP Central Component"의 약자 | [S37] [S38] |
| SAP HANA | 2011년 첫 고객 사용, 2013년 Business Suite 전체가 HANA 위로 | 인메모리 DB | [S39] |
| SAP S/4HANA | 2015년 2월 3일 발표 | SAP HANA 전용으로 새로 만든 suite. Fiori 화면, 단순화한 데이터 모델. 정식 이름은 "SAP Business Suite 4 SAP HANA" | [S40] [S39] |

- HANA가 무엇인가: 인메모리, 컬럼 지향 DB. 데이터를 디스크가 아니라 주 메모리에서 처리하고, 한 컬럼의 데이터를 함께 저장해서 질의에 필요한 컬럼만 읽는다. [S38]
- S/4HANA의 "4"가 4세대(R/2, R/3, Business Suite 다음)라는 설명은 검색 결과에서만 봤다(요약만).
- S/4HANA의 "단순화한 데이터 모델"의 대표 예는 Universal Journal이다. FI와 CO의 회계 거래를 하나의 분개로 담아 재무회계와 관리회계의 "single source of truth"가 된다. [S41]
- "SAP ERP 6.0", "ECC 6.0"의 출시 연도는 SAP 역사 페이지에 제품 번호와 함께 적혀 있지 않아 확인하지 못했다. 2006년 항목은 "flagship application, SAP ERP"의 일반 출시라고만 적혀 있다. [S37]

### 4.3 배포 방식 (2026년 11월 기준 이름)

SAP Learning의 정리(원문 확인). [S38]

| 방식 | 내용 |
| --- | --- |
| SAP S/4HANA (on-premise) | 고객이 직접 운영(자사 또는 호스팅). 영구 라이선스. 업그레이드 의무 없음 |
| SAP S/4HANA Cloud Private Edition | on-premise와 같은 소프트웨어 코드, 같은 기능 범위. 구독. SAP나 하이퍼스케일러가 호스팅하고 SAP가 기술 운영을 맡음. 2023 릴리스부터 2년마다 새 릴리스, 6개월마다 feature pack. mainstream maintenance(7년) 안에 머물러야 함. 커스터마이징 자유도가 높음 |
| SAP S/4HANA Cloud Public Edition | 표준 프로세스를 그대로 쓰는 SaaS. 1년에 두 번(2월, 8월) SAP가 자동 업그레이드. 확장은 clean core 방식으로 |

- 이름: "SAP Cloud ERP"(public)와 "SAP Cloud ERP Private"(private)는 메시지를 단순하게 하려는 이름이고, "SAP S/4HANA Cloud Public Edition / Private Edition"은 기술 제품명이다. [S38] 그래서 2026년 자료에서는 같은 제품이 두 이름으로 나온다.
- **RISE with SAP**와 **GROW with SAP**는 제품이 아니라 고객이 사는 상업 패키지 이름이다. ERP 소프트웨어와 추가 제품, 부가 서비스의 묶음이다. [S38] RISE with SAP는 2021년 1월에 "business transformation as a service"로 발표됐다. 구독형이고 SLA, 운영, 지원의 책임 주체가 하나다. [S42] [S43] 2026년의 RISE 페이지는 "SAP Cloud ERP Private"를 기반으로 설명한다. [S44]
- GROW with SAP의 발표 연도는 이번 조사에서 확인하지 않았다(미확인).

### 4.4 ECC 유지보수 종료

- SAP Business Suite 7(SAP ERP 6.0 포함)의 핵심 애플리케이션: mainstream maintenance는 **2027년 말**까지. 그 뒤 선택 사항인 extended maintenance가 2028년 초부터 **2030년 말**까지 3년. 기존 유지보수료 기준에 2%포인트의 추가 요금이 붙는다. 2027년 말까지 extended를 택하지 않으면 customer-specific maintenance로 자동 전환된다. [S45] [S46]
- 조건: mainstream 2027년 말은 SAP ERP 6.0의 "최신 세 개 enhancement package"에 해당한다. [S46] (패키지 번호는 그 페이지에 없다.)
- S/4HANA는 2040년 말까지 유지보수를 약속했다. [S45]
- 2025년 추가 발표: 2030년 뒤를 위해 "SAP ERP, private edition, transition option"을 2031년부터 2033년 말까지 제공한다고 했다. SAP는 이것이 2027년과 2030년 기한의 연장이 아니라고 밝혔다. [S47] [S48] (언론과 분석 기관 글로 확인. SAP 공식 문서는 열지 않았다.)
- 채용 공고에 "S/4HANA 전환", "ECC to S/4 마이그레이션"이 많이 보이는 배경이 이 일정이다. (추론) The Register는 2024년 9월 Gartner 수치로 ECC 고객 중 S/4HANA 라이선스를 가진 곳이 37%라고 전했다. [S47] (Gartner 원문 미확인)

---

## 5. 채용 공고에 나오는 SAP 모듈 이름

### 5.1 이름이 바뀐 사정

- SAP 공식 설명: 예전에 SAP 사용자들은 주요 업무 기능을 "모듈"이라 불렀고, 그 약어들이 지금도 채용 공고, 교육 자료, 고객과의 대화에서 흔히 쓰인다. SAP가 직접 드는 예: FI(Financial accounting), CO(Controlling), MM(Materials management), SD(Sales and distribution), HCM(Human capital management). [S34]
- S/4HANA의 교육 자료와 제품 설명은 "lines of business(LoB)"로 나눈다. Finance, Sales, Sourcing and Procurement, Manufacturing, Supply Chain, Asset Management, R&D Engineering, Service 등. [S11]
- 그렇지만 S/4HANA의 help.sap.com 문서는 여전히 FI, CO, MM, SD, PP, QM, PM, LE-WM 같은 "application component" 이름으로 구성돼 있다. 약어는 없어진 것이 아니라 기술 문서 쪽에 남아 있다. [S21] [S49] [S50]

### 5.2 약어표

정의 칸은 SAP Help에서 확인한 범위만 적었다. "LoB" 칸의 대응은 S11과 S34를 이어 붙인 추론이고, SAP가 일대일 대응표를 낸 것은 아니다.

| 약어 | 이름 | 다루는 것 | S/4HANA의 LoB (추론) | 출처 |
| --- | --- | --- | --- | --- |
| FI | Financial Accounting | 외부 보고용 회계. 총계정원장, 매입·매출 채권. 모든 거래를 문서 원칙으로 기록해 재무제표에서 개별 문서까지 추적됨 | Finance | [S49] [S34] |
| CO | Controlling | 관리회계. 회사 안의 프로세스를 조정, 감시, 최적화. 생산 요소와 서비스의 소비를 기록. 원가 센터, 제품 원가 | Finance | [S50] [S34] |
| SD | Sales and Distribution | 판매오더, 출하, 청구 | Sales | [S21] [S34] [S10] |
| MM | Materials Management | 구매, 재고 관리(Inventory Management, MM-IM), 송장 검증 | Sourcing and Procurement, 재고는 Supply Chain | [S8] [S34] |
| PP | Production Planning and Control | MRP, 생산오더(PP-SFC), BOM, routing, work center. Logistics(LO) 안에 통합돼 있고 SD, MM, CO와 인터페이스를 가짐 | Manufacturing | [S21] |
| QM | Quality Management | 품질 계획, 검사, 품질 통지. 불량 예방과 지속 개선. ISO 9000 같은 표준 대응 지원 | Manufacturing 쪽 (정확한 소속은 미확인) | [S51] |
| PM | Plant Maintenance | 설비 보전. 점검(inspection), 예방 보전, 수리 | Asset Management | [S52] [S11] |
| WM | Warehouse Management (LE-WM) | 창고 안의 위치(bin) 단위 재고와 이동 | Supply Chain | [S53] |
| EWM | Extended Warehouse Management | 창고의 자재 이동 처리와 재고 관리를 자동화해 지원하는 확장 창고 관리. 생산오더와 통합돼 생산 공급(staging)에 쓰임 | Supply Chain | [S54] [S21] |
| ABAP | (프로그래밍 언어) | SAP가 만든 4세대 언어이자 객체지향 언어. SAP 환경의 업무 애플리케이션을 만드는 데 씀. 표준 기능의 확장과 신규 개발 | 기술 | [S55] |
| BASIS | Basis (컴포넌트 ID BC) | SAP 시스템의 기술 기반 계층과 그 운영(설치, 권한, 전송, 모니터링)을 가리키는 관용 표현 | 기술 | [S56] |
| Fiori | SAP Fiori | 모든 SAP 제품에 쓰는 디자인 시스템. S/4HANA의 화면. Fiori launchpad가 앱으로 들어가는 입구이고 역할별 타일로 구성됨. SAPUI5와 Fiori elements로 만듦 | 기술(UX) | [S57] [S38] |
| BTP | SAP Business Technology Platform | 통합, 자동화, 확장, 애플리케이션 개발을 위한 플랫폼. 표준 ERP를 고치지 않고 바깥에서 확장하는(clean core) 자리 | 기술(플랫폼) | [S58] |

주의:

- **WM과 EWM**: 채용 공고에서 "WM/EWM"으로 묶어 쓰지만 서로 다른 제품이다. LE-WM이 S/4HANA에서 언제까지 지원되는지는 이번 조사에서 확인하지 않았다(미확인). LE-WM의 정의도 문서 제목만 확인했다(요약만).
- **BASIS**: SAP Help의 검색 결과에서 "Basis application component ... component ID BC"라는 문장을 봤지만 그 문서의 본문에서 다시 확인하지는 못했다(요약만). "BASIS 컨설턴트 = SAP 시스템 관리자"라는 쓰임은 업계 관용이고 SAP의 정의 문서로 확인한 것이 아니다.
- **BTP의 이름**: 2026년 11월의 sap.com BTP 페이지 머리에는 "SAP Business Technology Platform capabilities are now a core part of SAP Business AI Platform"이라고 적혀 있고, ABAP 페이지는 "SAP Business AI Platform, ABAP environment"라는 이름을 쓴다. [S58] [S59] 이름이 옮겨 가는 중으로 보인다. 페이지를 쓸 때 다시 확인할 것.
- PP 옆에 PP-PI(공정 산업용, process order)가 있다. 조립·성형 같은 이산 제조는 production order를 쓴다. [S22] [S11]

---

## 6. 개발자가 듣게 되는 SAP 개념

### 6.1 조직 구조

SAP Help의 정의(원문 확인).

| 단위 | 정의 | 출처 |
| --- | --- | --- |
| Client | 상업적, 조직적, 기술적으로 독립된 SAP 시스템 안의 단위. 자기만의 마스터 레코드와 테이블 집합을 가진다. 예를 들면 기업 그룹 하나. 조직 계층의 맨 위 | [S60] [S14] |
| Company code | 외부 보고용으로 완결된 계정 집합을 만들 수 있는 가장 작은 조직 단위. 재무상태표와 손익계산서를 만드는 단위. 예를 들면 법인 하나 | [S61] |
| Plant | 생산, 조달, 보전, 자재 계획의 관점에서 회사를 나누는 단위. 생산 장소일 수도, 저장 위치 하나일 수도, 가까이 있는 저장 위치들의 묶음일 수도 있다. 모든 플랜트는 company code 하나에 속한다 | [S62] [S63] |
| Storage location | 플랜트 안에서 자재 재고를 구분하는 단위 | [S64] |

- 계층: client 하나에 company code 여러 개, company code 하나에 plant 여러 개, plant 하나에 storage location 여러 개. Plant 번호는 company code가 달라도 겹칠 수 없고, storage location 번호는 plant가 다르면 겹쳐도 된다. [S14]
- 그 밖의 단위: purchasing organization, sales organization, warehouse number, storage type. [S14]
- 개발자가 헷갈리는 점 (추론): client는 "고객"도 "클라이언트 프로그램"도 아니다. 같은 시스템 안의 논리적 테넌트에 가깝다. MRP와 재고는 대부분 plant 단위로 돈다(계획 실행은 보통 플랜트 수준 [S19]).

### 6.2 자재 문서와 이동 유형

- **자재 문서**(material document): 자재 이동을 전기하면 생기는 문서. 이동의 증빙이고 뒤따르는 처리의 정보원이다. 머리(날짜 같은 일반 데이터)와 줄 하나 이상(줄 하나가 이동 하나)으로 이루어진다. 전기 뒤에는 고칠 수 없다. [S9]
- **이동 유형**(movement type): 자재 이동을 구분하는 세 자리 키. 수량 필드 갱신, 재고·소비 계정 갱신, 입력 화면에 나오는 필드를 제어한다. [S65]
- 번호대: 1xx 구매·생산에서의 입고와 반품, 2xx 소비를 위한 출고, 3xx와 4xx 이전, 5xx 구매오더나 생산오더를 참조하지 않는 입고, 7xx 재고 실사. 취소는 이동 유형 + 1이다(101의 취소는 102). [S23]

SAP 문서와 대조한 번호:

| 이동 유형 | SAP 문서의 설명 | 확인한 곳 |
| --- | --- | --- |
| 101 | Goods receipt for purchase order. KBA 본문은 "purchase order or order"라고 써서 오더에 대한 입고도 포함한다 | [S23] [S65] [S24] |
| 102 | 101의 취소 | [S23] |
| 122 | Return deliveries to vendor (공급사 반품) | [S23] |
| 201 | Goods issue for a cost center | [S23] [S65] |
| 261 | Goods issue for an order. 판매오더를 뺀 모든 오더(생산오더, 보전오더 등)에 대한 출고. 재고 관리에서 손으로 전기하거나, **오더를 확인할 때 자동으로** 전기된다 | [S23] [S24] |
| 301 | Plant to plant transfer in one step | [S24] |
| 311 | Transfer of storage location to storage location in one step | [S24] |
| 321 | Release from quality inspection stock (품질검사 재고에서 가용 재고로) | [S65] |
| 531 | Goods receipt of by-product from the order | [S23] [S24] |
| 551 | Scrapping from unrestricted-use stock (폐기) | [S23] [S24] |
| 561 | Initial entry of stock balances (초기 재고 등록) | [S23] [S24] |
| 601 | Goods issue for delivery (납품에 대한 출고) | [S24] |

- 과제에서 준 세 번호(101 입고, 261 오더 출고, 601 납품 출고)는 모두 SAP 문서와 맞는다.
- 한계: "생산오더에 대한 완제품 입고도 101을 쓴다"는 널리 알려진 내용이고 KBA의 "purchase order or order"와 맞지만, "production order"와 101을 한 문장에 적은 SAP 문서는 열지 못했다. 601의 출처(S24)는 catch weight 자재용 문서 안의 표다. 번호와 설명은 표준 이동 유형 그대로다.

### 6.3 생산오더 확인과 backflushing

- **확인**(confirmation): 오더와 공정의 처리 상태를 기록하는 것. 양품, 불량, 재작업 수량과 작업량, 교대를 넣는다. 불량 수량 필드를 원인별로 더 나눌 수도 있다. [S25] 확인은 오더를 감시하는 수단이고, 불량이 많다는 것 같은 문제를 MRP 담당자에게 빨리 알리는 데 쓰인다. [S66]
- **Backflushing**: 오더 처리 중에 빼 쓰는 모든 자재에는 출고 전기가 필요하다. 그 전기를 자재를 꺼낼 때 바로 하는 대신, **공정을 확인할 때 그 공정에 배정된 자재의 출고가 함께 전기되게** 하는 것이 backflushing이다. 표시는 routing, 자재 마스터, work center 세 곳에서 할 수 있다. [S67] 이때 전기되는 이동 유형이 261이다. [S23]
- 뜻 (추론): backflushing은 "실제로 얼마 썼는지"를 재지 않고 "양품 몇 개를 만들었으니 BOM대로 이만큼 썼을 것"이라고 역산하는 방식이다. 입력은 줄지만 BOM과 실제 사용량이 어긋나면 장부 재고가 틀어진다. 이 프로젝트는 자재 LOT를 투입 사건으로 따로 기록하므로 backflushing과는 반대 방향의 설계다.

### 6.4 인터페이스: RFC, BAPI, IDoc, OData

SAP Help는 RFC, IDoc Interface/ALE, BAPI를 "Classic SAP Technologies (ABAP)"로 묶는다. [S68]

| 이름 | 무엇인가 | 출처 |
| --- | --- | --- |
| RFC (Remote Function Call) | SAP 시스템 사이 통신의 표준 인터페이스. 원격 시스템의 함수를 호출한다. 동기 RFC(sRFC)는 호출 시점에 양쪽 시스템이 모두 살아 있어야 한다. 그 밖에 aRFC, tRFC, qRFC 변형이 있다 | [S69] |
| BAPI (Business Application Programming Interface) | SAP가 제공하는 표준 인터페이스. SAP 구성요소 사이, SAP와 비SAP 사이의 데이터 교환에 쓴다. BAPI Explorer(트랜잭션 BAPI)에서 찾는다. 재고 이동도 BAPI로 전기할 수 있다 | [S70] [S24] |
| IDoc (Intermediate Document) | 시스템 사이 전자 데이터 교환을 위한 SAP 표준 형식. 메시지 유형(예: 구매오더 ORDERS, 주문 확인 ORDRSP)이 IDoc 유형(예: ORDERS01)에 실린다. ALE(Application Link Enabling)와 EDI에 쓰인다 | [S71] |
| OData | RESTful API를 만들고 쓰는 방법을 정한 ISO/IEC 승인, OASIS 표준. S/4HANA의 공개 API와 Fiori 앱이 OData 서비스를 쓴다. 예: 생산오더 확인용 OData API `API_PROD_ORDER_CONFIRMATION_2_SRV` | [S72] [S59] [S73] |

- 정리 (추론): RFC는 호출 방식이고, BAPI는 RFC로 부를 수 있게 공개한 업무 함수이며, IDoc은 비동기 메시지 문서이고, OData는 HTTP 기반의 최신 방식이다. MES나 외부 시스템이 ECC와 붙을 때는 IDoc과 BAPI가, S/4HANA Cloud와 붙을 때는 OData와 SOAP API가 주로 쓰인다는 것이 업계의 일반적 설명이다. 이 문단의 "주로 쓰인다"는 SAP 문서로 확인한 것이 아니다.
- `API_PROD_ORDER_CONFIRMATION_2_SRV`라는 이름은 SAP Help의 검색 결과 제목과 요약에서만 봤다(요약만).

---

## 7. SAP의 제조 실행 제품과 ERP 대 MES

### 7.1 제품

| 제품 | 무엇인가 | 상태 (2026년 11월) | 출처 |
| --- | --- | --- | --- |
| SAP ME (Manufacturing Execution) | 온프레미스 MES. 이산 제조용 | 은퇴 진행 중. 15.5가 마지막 릴리스 | [S74] |
| SAP MII (Manufacturing Integration and Intelligence) | 현장 시스템과 업무 시스템 사이의 실시간 데이터 통합, 분석, 보고 플랫폼. ERP와 MES 같은 운영 시스템 사이의 데이터 허브 | 은퇴 진행 중. 15.5가 마지막 릴리스 | [S74] [S75] |
| SAP Digital Manufacturing (DM) | 클라우드 기반 MES이자 SAP가 "manufacturing operations management(MOM) platform"이라 부르는 제품. execution과 insights(분석)로 이루어짐 | 현재의 주력. ME와 MII 고객의 전환 대상. 전환 프로그램은 "SAP Customer Evolution Kit for SAP Digital Manufacturing" | [S74] [S76] |

- ME와 MII의 유지보수 기한: E3 Magazine(2023)은 독일어권 사용자 모임 DSAG의 요구로 SAP가 ME와 MII의 유지보수를 2027년에서 **2030년 말**까지 늘렸다고 전한다. [S75] 여러 업체 블로그는 "mainstream 2027년 말, extended 2030년 말"이라고 쓴다(요약만). SAP 공식 문서(SAP Note 2894103, Product Availability Matrix)는 로그인이 필요해 열지 못했다. 날짜를 페이지에 쓸 때는 "2030년까지로 알려져 있다" 수준으로 쓸 것.
- 이름: "SAP Digital Manufacturing Cloud(DMC)"라는 예전 이름이 Help의 일부 문서에 남아 있다("SAP Digital Manufacturing Cloud for insights"). [S76] (검색 결과 요약만)

### 7.2 SAP가 말하는 ERP와 MES의 관계

SAP의 "What is MES" 페이지(원문 확인). [S77]

- MES는 원재료에서 완제품까지 제조 과정을 감시, 추적, 기록, 통제하는 소프트웨어다. "ERP와 공정 제어 시스템 사이의 기능 계층"이다.
- ISA-95의 단순화한 계층에서 MES는 3단계다. 위는 사업 계획과 물류(ERP), 아래는 공정 제어 시스템이다.
- "MES 대 ERP가 아니다." ERP는 공장의 일정(생산, 자재 사용, 납품, 출하)을 만들고 관리하는 데 초점을 두고, MES는 제조 작업을 관리·감시하고 생산 라인의 활동을 **실시간으로** 보고하는 데 초점을 둔다.
- "ERP는 어떤 제품을 만들지 정할 데이터를 주고, MES는 ERP 데이터와 현장 정보를 합쳐 그 제품을 어떻게 만들지 정한다."
- MESA가 1997년에 정의한 MES의 11개 핵심 기능(MESA-11)을 든다: 자원 할당과 상태, 공정·상세 일정, 생산 단위 배정, 문서 관리, 데이터 수집, 인력 관리, 품질 관리, 공정 관리, 보전 관리, 제품 추적과 계보, 성과 분석.

SAP DM의 연동 문서가 보여 주는 실제 경계(원문 확인). [S20]

1. ERP(SAP ERP 또는 S/4HANA)에서 MRP가 계획오더를 만들고 생산오더로 전환한다.
2. 생산오더가 DM으로 전송돼 현장에서 릴리스된다.
3. 현장에서 생산이 진행되면 DM이 양품과 불량의 확인을 ERP로 보낸다.
4. 조립에 쓴 구성품이 확인에 함께 실려 ERP에서 그 오더로 출고 전기된다.
5. 문서의 표현: 오더 전송과 확인 연동이 두 시스템 사이의 "오더 수준 데이터 동기화"를 유지하는 핵심이다.

정리 (추론): ERP는 오더 단위로 "무엇을 몇 개, 언제까지"를 내리고 "몇 개 됐고 자재를 얼마 썼나"를 돌려받는다. 그 사이의 사이클, 설비 상태, 검사, 작업자 화면은 MES의 일이다. 이 프로젝트의 "사이클 로그와 생산실적은 다른 테이블이고 재고에는 생산실적만 반영한다"는 규칙이 이 경계와 같다.

---

## 8. ERP 시장에서의 SAP

### 8.1 세계 시장

믿고 쓸 만한 "SAP의 ERP 점유율" 숫자 하나는 없다. 조사 기관마다 ERP의 범위가 다르고, 벤더가 ERP 매출을 따로 공시하지 않는다.

- **Apps Run The World (ARTW)**, 2026년 8월 기준 자료 (원문 확인, 분석 기관) [S78]
  - 재는 것: ERP 애플리케이션 매출 = 라이선스 + 지원·유지보수 + SaaS. 벤더의 공개 자료와 설문에 근거한 추정치.
  - 2025년 시장 규모 약 1,456억 달러(전년 약 1,316억 달러에서 11% 성장).
  - 2025년 순위와 점유율: Oracle 6.7%(97.2억 달러), SAP 6.6%(96.1억 달러), Intuit 4.5%, Constellation Software 4%, Microsoft 2.2%, FIS Global 2%, Roper 2%, Sage 1.7%, Infor 1.3%, Workday 1%. 상위 10개사 합계 31.9%.
  - 읽는 법: 이 정의는 Intuit(소기업 회계)과 FIS(금융권 소프트웨어)까지 넣을 만큼 넓다. 그래서 1위의 점유율이 7%에도 못 미친다. Oracle의 숫자에는 Fusion Cloud ERP, NetSuite, Cerner가 들어간다.
- 같은 ARTW의 2024년 수치를 인용한 CIO 기사(2025년 4월 23일): Oracle 약 87억 달러(6.63%), SAP 약 86억 달러(6.57%)로 Oracle이 SAP를 앞섰다고 보도했다. 기사는 SAP가 1980년대 초부터 1위였다고 쓰고, 두 회사 모두 ERP 부문 실적을 따로 공시하지 않는다고 적었다. [S79]
- **Gartner**: 2024년 ERP 소프트웨어 시장을 660억 달러(11.3% 성장)로 본다는 요약만 봤다. ARTW의 절반이 안 되는 크기이고 범위 정의가 다르다. 벤더별 점유율은 유료 보고서 안에 있어 확인하지 못했다(요약만). [S80]
- 페이지에 쓸 문장 제안: "SAP는 수십 년 동안 ERP 매출 1위였고 지금도 Oracle과 1위를 다툰다. 다만 점유율 숫자는 무엇을 ERP로 세느냐에 따라 크게 달라진다."
- SAP가 스스로 말하는 규모: 고객 40만 곳 이상. [S32]

### 8.2 경쟁 제품

| 벤더 | 제품 | 대상 | 출처 |
| --- | --- | --- | --- |
| Oracle | Oracle Fusion Cloud ERP, NetSuite | 대기업, 중견·성장 기업 | [S78] [S2] |
| Microsoft | Dynamics 365 Finance와 Supply Chain Management(글로벌 조직), Dynamics 365 Business Central(중소기업) | 대기업, 중소기업 | [S81] |
| Infor | 산업별 클라우드 ERP | 제조·유통 중견 기업 | [S78] |
| Workday, Sage, Intuit | 인사·재무 중심, 중소기업 회계 | | [S78] |

- Infor의 제품 이름(CloudSuite, LN, M3 등)은 이번 조사에서 Infor 페이지로 확인하지 못했다(미확인). ARTW 순위에 Infor가 9위로 있다는 것만 확인했다.

### 8.3 한국

- 믿을 만한 최신(2024년 이후) 점유율 숫자는 찾지 못했다. 한국IDC 보고서 원문은 유료여서 열지 못했고, 아래는 모두 2차 인용이다.
- 2019년: SAP가 국내 ERP 시장 점유율 31.56%로 1위. ZDNet Korea 기사(2021-08-23)가 한국IDC의 국내 ERP 애플리케이션 시장 보고서를 인용했다. 매출 기준인지는 기사에 없다. [S82]
- 2022년: SAP 21%, 더존비즈온 16.8%, 영림원소프트랩 6.1%, 오라클 4%. 요즘IT 기고문(2025-07-17)이 한국IDC 자료를 인용했다. 블로그 성격의 2차 자료다. [S83]
- 2019년 31.56%와 2022년 21%는 출처와 집계 기준이 같은지 확인되지 않는다. 둘을 이어 "SAP 점유율이 10%포인트 떨어졌다"고 쓰면 안 된다.
- 시장 구도: 국내 ERP 시장은 연 1조 원 규모이고, 대기업용 ERP는 SAP와 오라클 같은 해외 기업이 장악하고 있다(MTN 뉴스, 2025-10-09). [S84]
- 국산 벤더와 제품 (같은 기사) [S84]
  - **더존비즈온**: 아마란스10, 위하고, 옴니이솔. 2025년 상반기 연결 매출 2,045억 원.
  - **영림원소프트랩**: 중견·대기업용 K-시스템 에이스 I&I, 클라우드 ERP 디에버 플렉스. ERP와 MES와 그룹웨어를 묶은 플랫폼을 내세운다. 2025년 상반기 매출 357억 원.
- 채용 관점 (추론): 대기업과 그 계열사는 SAP, 중견·중소 제조사는 더존이나 영림원 또는 자체 개발 ERP를 쓰는 구도라서, 공고에 "SAP PP/MM 경험"과 "더존 iCUBE·아마란스 연동 경험"이 따로 나온다. 이 문장은 위 기사의 구도에서 끌어낸 것이고 공고 통계로 확인한 것이 아니다.

---

## 9. 바로잡을 오해

| 오해 | 바로잡기 | 근거 |
| --- | --- | --- |
| "SAP = ERP" | SAP는 회사 이름이다. ERP는 소프트웨어의 종류이고 Oracle, Microsoft, Infor, 더존, 영림원도 ERP를 만든다. SAP의 ERP 제품은 R/2, R/3, ECC를 거쳐 지금은 S/4HANA이고, SAP는 ERP 말고도 SuccessFactors, Ariba, Concur, DM 같은 제품을 판다 | [S34] [S78] [S84] |
| "ERP가 현장을 실시간으로 관리한다" | ERP는 오더 단위로 계획하고 결과(양품, 불량, 자재 사용)를 돌려받는다. 설비 사이클, 작업 배정, 실시간 감시는 MES의 일이다. SAP 스스로 ERP는 일정, MES는 제조 작업의 실시간 관리·보고라고 나눈다. 다만 SAP가 말하는 "real time"은 "입력하는 즉시 전사에 반영된다"는 뜻이지 설비의 초 단위 데이터를 뜻하지 않는다 | [S77] [S20] [S32] |
| "ERP의 생산 모듈이 곧 MES다" | 벤더 설명에서도 섞여 쓰인다. IBM의 ERP 소개 글은 제조 모듈을 "often referred to as a manufacturing execution system"이라고 쓴다. ISA-95 기준으로는 ERP의 생산 계획(4단계)과 MES(3단계)는 다른 계층이다. SAP도 PP와 별도로 ME, DM을 MES 제품으로 판다 | [S5] [S77] [S74] |
| "MRP는 옛날 것이고 ERP가 대체했다" | MRP는 ERP 안의 계산 모듈로 그대로 있다. S/4HANA의 계획 실행도 순소요 계산, 로트 크기, 일정 계산, BOM 전개를 한다. 사라진 말은 MRP II다 | [S3] [S19] |
| "MRP가 만든 계획은 그대로 실행할 수 있다" | 기본 MRP는 능력을 무한하다고 가정하고 리드타임을 고정값으로 본다. 그래서 능력 계획과 사람의 조정이 따로 필요하다 | [S4] |
| "모듈(FI, MM, PP)은 따로 설치하는 별개 프로그램이다" | 같은 시스템과 같은 DB 위의 업무 영역 구분이다. 자재 이동 한 건이 자재 문서와 회계 문서를 함께 만든다 | [S1] [S9] |
| "S/4HANA는 ECC의 다음 버전 번호다" | HANA 전용으로 다시 만든 제품이고 데이터 모델이 다르다(예: Universal Journal). 그래서 "업그레이드"가 아니라 "전환(conversion, migration)"이라 부른다 | [S40] [S41] [S45] |
| "RISE with SAP는 제품 이름이다" | 구독형 상업 패키지다. 안에 든 ERP는 S/4HANA Cloud Private Edition(= SAP Cloud ERP Private)이다 | [S38] [S44] |
| "ECC는 2027년에 못 쓰게 된다" | 2027년 말에 끝나는 것은 mainstream maintenance다. 추가 요금을 내는 extended maintenance가 2030년 말까지 있고, 그 뒤 2033년 말까지 조건부 전환 옵션이 발표됐다 | [S45] [S46] [S47] |
| "client는 고객사를 뜻한다" | SAP 시스템 안의 독립된 데이터 영역이다. 조직 계층의 맨 위 단위 | [S60] |
| "클라우드 ERP는 한 종류다" | Public(표준 프로세스, 자동 업그레이드, 멀티테넌트)과 Private(on-premise와 같은 코드, 단일 테넌트, 커스터마이징 가능)은 운영 방식이 크게 다르다 | [S38] |

---

## 10. 확인 수준 요약

잘 확인된 것 (1차 출처의 원문을 읽음):

- SAP의 조직 구조, 마스터 데이터, 문서 개념, 이동 유형 번호, backflushing, 확인, MRP 계획 실행 순서, RFC·BAPI·IDoc의 정의 (help.sap.com, SAP KBA).
- SAP의 창업과 제품 세대의 연도 (sap.com 역사 페이지, 2015년 보도자료).
- 배포 방식과 2026년의 이름 (learning.sap.com).
- ECC 유지보수 2027년과 2030년 (SAP News, support.sap.com).
- SAP가 말하는 ERP 대 MES, DM과 ERP의 오더 연동 (sap.com, help.sap.com).
- MRP 계산 용어와 한계 (MIT 강의 자료).

약한 것:

- "ERP = 1990년 Gartner": Gartner 원문을 열지 못했다. 2차 서술(TechTarget, IBM, Oracle)만 있다.
- MRP 1964년, MRP II 1983년: 벤더 글과 기술 매체, Wikipedia. 학술 문헌(Jacobs & Weston 2007, Orlicky 1975)은 열지 못했다.
- 세계 점유율: ARTW 한 곳의 추정치. Gartner와 IDC의 벤더별 수치는 확인하지 못했다.
- 한국 점유율: 2019년과 2022년 수치의 2차 인용뿐이다. 최신 수치 없음.
- ME와 MII의 유지보수 기한: 언론 한 건과 업체 블로그. SAP 공식 문서 미확인.
- 2033년 전환 옵션: 언론과 분석 기관. SAP 공식 문서 미확인.
- BASIS, LE-WM의 정의, GROW with SAP의 출시 연도, Infor 제품명, PRT, 청구 때의 회계 전기 세부: 미확인 또는 요약만.
- ASCM(APICS) 사전의 MRP 정의: 열지 못했다. MIT 자료로 대신했다.

---

## 출처 목록

help.sap.com 문서의 버전은 SAP S/4HANA (on-premise) 2025 문서 기준이다.

| 번호 | 출처 | URL | 종류 | 확인 |
| --- | --- | --- | --- | --- |
| S1 | SAP, "What is ERP?" | https://www.sap.com/products/erp/what-is-erp.html | 벤더 공식 문서 | 원문 확인 |
| S2 | Oracle, "What is ERP?" | https://www.oracle.com/erp/what-is-erp/ | 벤더 공식 문서 | 원문 확인 |
| S3 | TechTarget, "What is ERP (enterprise resource planning)?" | https://www.techtarget.com/searcherp/definition/ERP-enterprise-resource-planning | 언론(기술 매체) | 원문 확인 |
| S4 | MIT OCW 2.854 (Fall 2016), S. B. Gershwin, "Material Requirements Planning" 강의 슬라이드 44쪽 | https://ocw.mit.edu/courses/2-854-introduction-to-manufacturing-systems-fall-2016/4eec617bb52d64f4ea1bed6d9905bc00_MIT2_854F16_MatrialRequire.pdf | 학술·교재 | 원문 확인 |
| S5 | IBM, "What is enterprise resource planning (ERP)?" | https://www.ibm.com/think/topics/enterprise-resource-planning | 벤더 공식 문서 | 원문 확인 |
| S6 | Wikipedia, "Enterprise resource planning" | https://en.wikipedia.org/wiki/Enterprise_resource_planning | 위키류 2차 자료 | 원문 확인 |
| S7 | Wikipedia, "Material requirements planning" | https://en.wikipedia.org/wiki/Material_requirements_planning | 위키류 2차 자료 | 원문 확인 |
| S8 | SAP Help, "Integration of Inventory Management in the Logistics System" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/91b21005dded4984bcccf4a69ae1300c/d862bd534f22b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S9 | SAP Help, "Document Concept" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/91b21005dded4984bcccf4a69ae1300c/1363bd534f22b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S10 | SAP Learning, "Executing the Shipping Process" | https://learning.sap.com/courses/exploring-sap-s-4hana-sales-essentials/executing-the-shipping-process_e796d891-1485-4b97-874b-f4cbcbd9dbc9 | 벤더 공식 문서 | 원문 확인 |
| S11 | SAP Learning, "Summarizing the Line of Business and Industry Process Flows" | https://learning.sap.com/courses/implementing-sap-s-4hana-cloud-public-edition/summarizing-the-line-of-business-and-industry-process-flows_ae1fe8c2-4195-4a60-9bcb-385541839fb2 | 벤더 공식 문서 | 원문 확인 |
| S12 | SAP Help, "Differences Between Master and Transaction Data" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/71aa2fd6b79b47beac41cfc05182a54c/4b7ecb53f0f67314e10000000a174cb4.html | 벤더 공식 문서 | 요약만 |
| S13 | SAP Help, "Material Master Records" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/f7fddfe4caca43dd967ac4c9ce6a70e4/947cbd534f22b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S14 | SAP Help, "Corporate Structure" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/bc6b9325fedd4344a84412b2195064fa/917cbd534f22b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S15 | SAP Help, "Bill of Material (LO-MD-BOM)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/18ee18df146f46e9a7738186eebceaa7/f56eb953495bb44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S16 | SAP Help, "Routings (PP-BD-RTG)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/000598f44016404fa82337e65a45264c/4f4cbf53f106b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S17 | SAP Help, "Work Center" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/d74941cf210b44768dc074ce2f243890/d184b8535c39b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S18 | SAP Help, "Net Requirements Calculation" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/fe39e10a9a864a8f8dc9537704f0fa13/55fcbe532789b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S19 | SAP Help, "Planning Process" (MRP) | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/fe39e10a9a864a8f8dc9537704f0fa13/bfa9ce5314894208e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S20 | SAP Help (SAP Digital Manufacturing), "Production Order Integration" | https://help.sap.com/docs/SAP_DIGITAL_MANUFACTURING/c86ca4026fae4cb3ba66ed751866175b/58f4d41c6ed54216be565d52328e65a6.html | 벤더 공식 문서 | 원문 확인 |
| S21 | SAP Help, "Production Orders (PP-SFC)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/34de0103497c4b80a7c7fbf6952ff971/4001b753128eb44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S22 | SAP Help, "Process Order Management" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/21aead0c98bd4755abdacd91c99e3393/0986bf53f106b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S23 | SAP KBA 3697643, "Goods Movement types - SAP S/4HANA Cloud Public Edition" | https://userapps.support.sap.com/sap/support/knowledge/en/3697643 | 벤더 공식 문서 | 원문 확인 |
| S24 | SAP Help, "Goods Movements" (catch weight 자재용 이동 유형 표) | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/95f56a29a41e4861ba3424598848ee2b/4d6df0468bf051b0e10000000a42189c.html | 벤더 공식 문서 | 원문 확인 |
| S25 | SAP Help, "Confirmations" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/9905622a5c1f49ba84e9076fc83a9c2c/df9284f0026b439f89c9e55ba5f49323.html | 벤더 공식 문서 | 원문 확인 |
| S26 | SAP Help, "Goods Receipt for Production Order" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/61af834e09164854993e81aa39be576d/086db6531de6b64ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S27 | SAP Help, "Purchase Requisition" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/af9ef57f504840d2b81be8667206d485/4f7eb65334e6b54ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S28 | SAP Help, "Invoice Processing" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/af9ef57f504840d2b81be8667206d485/ab6fb6531de6b64ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S29 | SAP Help, "Lot-Sizing Procedures" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/af9ef57f504840d2b81be8667206d485/bc97b6535fe6b74ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S30 | SAP Help, "Backward Scheduling for In-House Production" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/fe39e10a9a864a8f8dc9537704f0fa13/91abce5314894208e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S31 | SAP Help, "BOM Explosion and Determining Dependent Requirements" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/fe39e10a9a864a8f8dc9537704f0fa13/d2abce5314894208e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S32 | SAP, "SAP History" | https://www.sap.com/about/company/history.html | 벤더 공식 문서 | 원문 확인 |
| S33 | SAP, "SAP History 1972-1980" | https://www.sap.com/about/company/history/1972-1980.html | 벤더 공식 문서 | 원문 확인 |
| S34 | SAP, "What is SAP?" | https://www.sap.com/about/what-is-sap.html | 벤더 공식 문서 | 원문 확인 |
| S35 | SAP, "SAP History 1981-1990" | https://www.sap.com/about/company/history/1981-1990.html | 벤더 공식 문서 | 원문 확인 |
| S36 | SAP, "SAP History 1991-2000" | https://www.sap.com/about/company/history/1991-2000.html | 벤더 공식 문서 | 원문 확인 |
| S37 | SAP, "SAP History 2001-2010" | https://www.sap.com/about/company/history/2001-2010.html | 벤더 공식 문서 | 원문 확인 |
| S38 | SAP Learning, "Describing the Technical Layers and Deployment Variants of SAP S/4HANA" | https://learning.sap.com/courses/exploring-sap-cloud-erp/describing-the-technical-layers-and-deployment-variants-of-sap-s-4hana_b81ddd87-646f-4c28-89e0-e29815cb59d5 | 벤더 공식 문서 | 원문 확인 |
| S39 | SAP, "SAP History 2011-2020" | https://www.sap.com/about/company/history/2011-2020.html | 벤더 공식 문서 | 원문 확인 |
| S40 | SAP 보도자료 (PR Newswire, 2015-02-03), "SAP Unveils the Next Generation of Enterprise Software with a New Business Suite, SAP S/4HANA" | https://www.prnewswire.com/news-releases/sap-unveils-the-next-generation-of-enterprise-software-with-a-new-business-suite-sap-s4hana-300029487.html | 벤더 공식 문서(보도자료) | 원문 확인 |
| S41 | SAP Help, "Universal Journal: FAQ" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/651d8af3ea974ad1a4d74449122c620e/8b8e5695c4dc4749a706f9fa2f6bda92.html | 벤더 공식 문서 | 원문 확인 |
| S42 | SAP News Africa (2021-01), "SAP Debuts Milestone Offering to Revolutionize Customer Business Transformation" | https://news.sap.com/africa/2021/01/sap-debuts-milestone-offering-to-revolutionize-customer-business-transformation/ | 벤더 공식 문서(보도자료) | 원문 확인 |
| S43 | TechCrunch (2021-01-27), "SAP launches 'RISE with SAP'" | https://techcrunch.com/2021/01/27/sap-launches-rise-with-sap-a-concierge-service-for-digital-transformation/ | 언론 | 원문 확인 |
| S44 | SAP, "RISE with SAP" | https://www.sap.com/products/erp/rise.html | 벤더 공식 문서 | 원문 확인 |
| S45 | SAP News (2020-02), "SAP Extends SAP S/4HANA Maintenance Through 2040" | https://news.sap.com/2020/02/sap-s4hana-maintenance-2040-clarity-choice-sap-business-suite-7/ | 벤더 공식 문서(보도자료) | 원문 확인 |
| S46 | SAP Support, "Maintenance Strategy: SAP S/4HANA and SAP Business Suite 7" | https://support.sap.com/en/release-upgrade-maintenance/maintenance-information/maintenance-strategy/s4hana-business-suite7.html | 벤더 공식 문서 | 원문 확인 |
| S47 | The Register (2025-01-28), SAP 지원 기한 관련 기사 | https://www.theregister.com/2025/01/28/sap_extends_support_deadline/ | 언론 | 원문 확인 |
| S48 | Forrester 블로그, "SAP Offers On-Prem ERP Customers Additional Three-Year Support Until 2033 — With Conditions" | https://www.forrester.com/blogs/sap-offers-on-prem-erp-customers-additional-3-year-support-till-2033-with-conditions | 분석 기관 | 원문 확인 |
| S49 | SAP Help, "Financial Accounting – General Topics" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/3cb1182b4a184bdd93f8d62e3f1f0741/68e4cf536db84408e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S50 | SAP Help, "Controlling Integration" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/f61823c79938427ab5dc1ca9f7e99677/c065ce53118d4308e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S51 | SAP Help, "Quality Management (QM)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/25a41481f62e469ba0e61015a0d39d20/e2f8f94be737403696eeea0e2be80d87.html | 벤더 공식 문서 | 원문 확인 |
| S52 | SAP Help, "Overview of Maintenance Management" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/e72f747389b340229f7fa343975bfa57/b97cb6535fe6b74ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S53 | SAP Help, "Warehouse Management (LE-WM)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/95f56a29a41e4861ba3424598848ee2b/4d70ff95ad444195e10000000a42189c.html | 벤더 공식 문서 | 요약만 |
| S54 | SAP Help, "Extended Warehouse Management (EWM)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/9832125c23154a179bfa1784cdc9577a/4ecb88b8b2422afee10000000a42189e.html | 벤더 공식 문서 | 원문 확인 |
| S55 | SAP Help, "Custom Application Development for ABAP" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/29909bc6cb844f23a1a3853e19ef8fa7/749558f41f324820971498a77c79b50a.html | 벤더 공식 문서 | 원문 확인 |
| S56 | SAP Help, "Displaying Source Systems of SAPterm Components" ("Basis", 컴포넌트 ID BC) | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/f25b98d3282345cdadba862a86107b30/e1c717947cb34377954ba92ed2ccdbff.html | 벤더 공식 문서 | 요약만 |
| S57 | SAP, "SAP Fiori" | https://www.sap.com/products/technology-platform/fiori.html | 벤더 공식 문서 | 원문 확인 |
| S58 | SAP, "SAP Business Technology Platform" | https://www.sap.com/products/technology-platform.html | 벤더 공식 문서 | 원문 확인 |
| S59 | SAP, ABAP environment 제품 페이지 | https://www.sap.com/products/technology-platform/abap.html | 벤더 공식 문서 | 원문 확인 |
| S60 | SAP Help, "Client" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/bc6b9325fedd4344a84412b2195064fa/9c14c453f57eb44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S61 | SAP Help, "Company Code" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/bc6b9325fedd4344a84412b2195064fa/95a3be532789b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S62 | SAP Help, "Plants" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/b7eb2f9e70ab4c88abbff8b34a409b26/9f1f2d559c0a3e6ae10000000a44176d.html | 벤더 공식 문서 | 원문 확인 |
| S63 | SAP Help, "Organizational Structures in Material Management" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/7b24a64d9d0941bda1afa753263d9e39/868ac95360267214e10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S64 | SAP Help, "Storage Location, Warehouse Number, and Storage Type" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/bc6b9325fedd4344a84412b2195064fa/a914c453f57eb44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S65 | SAP Help, "The Movement Type Concept" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/91b21005dded4984bcccf4a69ae1300c/1663bd534f22b44ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S66 | SAP Help, "Confirmation Variances (PP-SFC)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/0f18dddf28764f5b807ecd80549044cc/ab6cb6531de6b64ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S67 | SAP Help, "Backflushing" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/000598f44016404fa82337e65a45264c/5486b6535fe6b74ce10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S68 | SAP Help, "Classic SAP Technologies (ABAP)" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/753088fc00704d0a80e7fbd6803c8adb/486392f4b1b0501ee10000000a421937.html | 벤더 공식 문서 | 원문 확인 |
| S69 | SAP Help, "RFC" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/753088fc00704d0a80e7fbd6803c8adb/4888068ad9134076e10000000a42189d.html | 벤더 공식 문서 | 원문 확인 |
| S70 | SAP Help, "Business Application Programming Interfaces" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/e88ba58a6e71437caa4e67d6bc456a00/b504c5536a51204be10000000a174cb4.html | 벤더 공식 문서 | 원문 확인 |
| S71 | SAP Help, "IDoc" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/61af834e09164854993e81aa39be576d/18f1b025ff5bd44a9733687e56c11ee9.html | 벤더 공식 문서 | 원문 확인 |
| S72 | OData.org | https://www.odata.org/ | 표준·협회 | 원문 확인 |
| S73 | SAP Help, "OData API: Production Order Confirmation" | https://help.sap.com/docs/SAP_S4HANA_ON-PREMISE/e296651f454c4284ade361292c633d69/fb258c62e8a44ef6812fc02ffba8a5e0.html | 벤더 공식 문서 | 요약만 |
| S74 | SAP, "SAP Digital Manufacturing" 제품 페이지와 FAQ | https://www.sap.com/products/scm/digital-manufacturing.html | 벤더 공식 문서 | 원문 확인 |
| S75 | E3 Magazine, DSAG의 ME·MII 유지보수 2030년 연장 기사 | https://e3mag.com/en/?p=131329 | 언론 | 원문 확인 |
| S76 | SAP Help (SAP Digital Manufacturing), "Application Help for SAP Digital Manufacturing" | https://help.sap.com/docs/SAP_DIGITAL_MANUFACTURING/aa7186a1126d4034aa31b520180550b0/3bdbee51d16440d7bf49bca50851ec53.html | 벤더 공식 문서 | 요약만 |
| S77 | SAP, "What is a manufacturing execution system (MES)?" | https://www.sap.com/products/scm/digital-manufacturing/what-is-mes.html | 벤더 공식 문서 | 원문 확인 |
| S78 | Apps Run The World, "Top 10 ERP Software Vendors, Market Size and Forecast" (2026년 8월 기준 표) | https://www.appsruntheworld.com/top-10-erp-software-vendors-and-market-forecast | 분석 기관 | 원문 확인 (도구가 뽑아 준 본문. 뒤쪽 약 1만 3천 자는 읽지 않음) |
| S79 | CIO (2025-04-23), "Oracle knocks SAP off the ERP throne" | https://www.cio.com/article/3968728/oracle-knocks-sap-off-the-erp-throne.html | 언론 | 원문 확인 |
| S80 | Gartner, 2024년 ERP 소프트웨어 시장 보고서 초록 | https://www.gartner.com/en/documents/6524002 | 분석 기관 | 요약만 |
| S81 | Microsoft, "What is ERP?" | https://www.microsoft.com/en-us/dynamics-365/resources/what-is-erp | 벤더 공식 문서 | 원문 확인 |
| S82 | ZDNet Korea (2021-08-23), "3천억 한전 ERP 사업…'국산 SW 배제' 뒤집힐까" | https://zdnet.co.kr/view/?no=20210823101429 | 언론 | 원문 확인 |
| S83 | 요즘IT (2025-07-17), 이홍주, "국내 ERP는 왜 SAP 아니면 더존일까?" | https://yozm.wishket.com/magazine/detail/3242/ | 위키류 2차 자료(기고문) | 원문 확인 |
| S84 | MTN 뉴스 (2025-10-09), "더존비즈온·영림원소프트랩, AI·해외시장 '투트랙' 승부수" | https://news.mtn.co.kr/news-detail/2025100908344769131 | 언론 | 원문 확인 |

열지 못해서 출처로 쓰지 않은 것:

- Gartner IT Glossary, "Enterprise Resource Planning (ERP)": https://www.gartner.com/en/information-technology/glossary/enterprise-resource-planning-erp (403)
- NetSuite, "The History of ERP": https://www.netsuite.com/portal/resource/articles/erp/erp-history.shtml (403)
- SAP Community, "SAP MII ends support, no new release": https://community.sap.com/t5/enterprise-resource-planning-q-a/sap-mii-ends-support-no-new-release/qaq-p/12574700 (403)
- Jacobs & Weston (2007), "Enterprise resource planning (ERP)—A brief history", Journal of Operations Management 25(2): 공개된 전문을 찾지 못함
- ASCM Supply Chain Dictionary: 열람 제한
