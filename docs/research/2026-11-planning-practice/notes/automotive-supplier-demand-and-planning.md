# 자동차 부품 협력사는 고객 수요를 어떻게 받아 생산으로 바꾸는가 (2026-11 조사)

조사일 2026-11-26. 출처 종류 표기: [공식 문서] [표준·사전] [학술] [정부·공공기관] [언론] [벤더 홍보] [실무자 블로그] [기타].
"(검색 요약만)"이라고 적은 항목은 원문을 직접 열어 확인하지 못하고 검색 결과의 요약문으로만 본 것이다. 인용 전에 원문 확인이 필요하다.

가장 무게가 실리는 1차 자료는 현대차 체코공장(HMMC)과 기아 슬로바키아공장(KMS)이 협력사에 배포한 EDI 지침서 원문이다. 다만 각각 2008년, 2006년 판이고 유럽 공장 것이어서, 2026년 현재와 국내 공장에 그대로 적용된다고 볼 근거는 없다.

## 1. 수요 신호의 종류와 기간·확정도 (장기 예측, 납입 일정, 호출, 서열)

### Takeaway
자동차 양산 부품의 수요는 "납기가 붙은 주문 한 건"이 아니라, 같은 품목에 대해 주기적으로 통째로 덮어쓰는 일정표(장기 예측 → 단기 JIT 납입 일정 → 서열 호출)로 온다. 현대·기아 유럽 공장의 공개 지침서 기준으로 예측은 주 1회·최대 21~22주, JIT 납입 일정은 매일 아침·최대 약 30근무일이며, 그 안의 확정 구간(firm zone)만 바뀌지 않는다.

### Cited Findings
- AIAG·Odette의 MMOG/LE v6 용어집은 EDI 메시지를 이렇게 대응시킨다. 구매오더(Purchase Order) = X12 850 / EDIFACT ORDERS. 계획 일정·자재 릴리스(Planning Schedule / Material Release) = X12 830 / DELFOR / VDA 4984. 출하 일정(Shipping Schedule) = X12 862 / DELJIT / VDA 4986. 출하 통지(ASN) = X12 856 / DESADV / VDA 4987. 생산 서열(Production Sequence) = X12 866 / DELJIT / VDA 4986. [표준·사전] — [MMOG/LE V6 Glossary, 2023-03](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- VDA 메시지 목록(2015-02 기준 표): 4905 = 호출(call off) 전송, 4915 = 상세 호출(JIT) 전송, 4916 = 서열(just-in-sequence) 호출 전송, 4984 = 납입 예측 전송(2014-06), 4985 = JIT 호출 전송(2013-01), 4986 = 생산 동기(JIS) 호출 전송(2014-06), 4987 = 납품서 전송. [벤더 홍보: EDI 업체 ecosio의 블로그. 표 자체는 VDA 권고 목록을 옮긴 것] — [ecosio](https://ecosio.com/en/blog/electronic-data-interchange-edi-using-vda-standards/)
- JIS 흐름은 보통 VDA 4905로 장기 납입 계획을 정하고, VDA 4915로 날짜별 수량을 구체화한 뒤, VDA 4916으로 조립 라인에서 개별 품목이 쓰일 예상 시각을 알린다. VDA 4916은 VDA 4986으로 대체되었다. 다른 표준에서는 DELJIT와 X12 866이 서열 정보에 쓰인다. [벤더 홍보: EDI 업체 Seeburger] — [Seeburger](https://www.seeburger.com/resources/good-to-know/edi-vda-4916-message)
- VDA 4905의 대응 메시지는 X12 830, EDIFACT DELFOR, Odette DELINS다. [벤더 홍보] — [Data Interchange](https://datainterchange.com/understandings-vda-4905/)
- 같은 업체의 다른 글은 VDA 4915를 "출하·포장 정보" 메시지로 설명하고 대응을 X12 856 / DESADV로 적는다. 위의 ecosio, Seeburger, MMOG/LE 설명(4915 = JIT 상세 호출, DELJIT 계열)과 어긋난다. 이 글은 틀렸을 가능성이 높으므로 인용하지 않는 편이 낫다. [벤더 홍보] — [Data Interchange](https://datainterchange.com/the-vda-4915-message-explained/); 반대 근거 [ecosio](https://ecosio.com/en/blog/electronic-data-interchange-edi-using-vda-standards/)
- 현대차 체코공장(HMMC)은 생산 자재를 JIT와 JIS 두 종류로 나눈다. 업무는 예측(Forecast), 주문(Order), 납품(Delivery) 세 범주이고, 주문과 납품 절차는 JIT 자재에만 적용된다. [공식 문서: HMMC EDI 지침서 v1.1, 2008-07-01] — [Guidelines for HMMC EDI Standard](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- HMMC의 예측 납입 일정(DELFOR): 전송 범위 최대 22주, 앞쪽 최대 30근무일은 일 단위 칸(bucket), 나머지는 주 단위 칸. 주 1회 전송. 대상은 JIT와 JIS 자재 모두. 문서 표현은 "매주 월요일 아침에 다시 일정을 잡는다"와 "보통 매주 일요일에 전송한다"가 함께 있다. HMMC는 이 메시지를 "단순 예측(simple forecast)"으로 쓴다고 적는다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- HMMC의 JIT 납입 일정(DELJIT): 매일 아침 전송, 최대 30근무일, 확정 구간(firm zone) 안은 하루보다 잘게 나눈 칸(sub-daily), 나머지는 일 단위 칸. 대상은 JIT 자재만. 전체 기간은 차량 생산계획의 범위에 따라 달라진다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 확정 구간은 자재별로 정의된다. 확정 구간 안에 이미 전송된 수량은 HMMC 자재 담당자가 손으로 고치지 않는 한 바뀌지 않는다. 확정 구간 안에서 수량이 모자라면 일정 수정이 아니라 긴급 주문(ORDERS, 내부 명칭 emergency order)으로 추가 발주한다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 예측과 JIT 일정 모두 수정·취소 메시지를 보내지 않는다. 협력사는 새 메시지를 받으면 옛 데이터를 새 데이터로 덮어써야 한다. JIT 일정에는 과거 날짜의 미납 수량(open quantity)도 함께 실려 오고, 이미 납품한 미래분은 빼고 남은 수량만 온다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- JIS 자재는 DELJIT·ORDERS·DESADV·APERAK를 주고받지 않는다. JIS 자재는 MES의 방송(broadcasting) 정보에 따라 ASN 없이 납품하고, 라인에서 소비된 수량만큼 입고 처리한다. JIT 자재는 ERP(EDI) 주문에 따라 ASN과 함께 납품하고 입고 도크에서 입고 처리한다. 대금은 두 경우 모두 ERS(입고 기준 자동 정산)로 매일 아침 처리한다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 기아 슬로바키아공장(KMS)도 구조가 같다. 예측(DELFOR) 최대 21주, 앞쪽 최대 28일은 일 단위·나머지는 주 단위, 주 1회. JIT 납입 일정(DELJIT) 매일 아침, 최대 21~28일, 확정 구간은 sub-daily. 확정 구간·긴급 주문·덮어쓰기 규칙도 HMMC와 같은 문장이다. 전송 요일은 표에는 일요일, 업무 규칙에는 월요일 아침으로 적혀 있어 문서 안에서 어긋난다. [공식 문서: KMS EDI 사용자 지침 v2.1, 2006-05-02] — [KMS EDI Standard User's Guide](http://www.iconnect-corp.com/specs/vendors/kia/User%20guide%20for%20KMS%20EDI%20Standard_Ver2%203%20(2).pdf)
- 유럽 완성차 한 곳(논문의 사례 기업, 익명)에서는 앞으로 2일의 호출 수량이 동결되고, 입고 자재에 2일의 안전 리드타임을 둔다. 차량 주문 확정 마감(LDOC)은 인도 3~4주 전이고, 매주 목요일에 주문 장부 4주치를 동결한다. 조립 순서는 다음 2주가 고정된다. [학술: Jonsson 외, IJOPM 44(13), 2024] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 메르세데스-벤츠 협력사 자료는 VDA 4905를 창고로 가는 표준 납품에, VDA 4915 또는 4905를 표준 JIT 납품에 쓴다고 설명한다. (검색 요약만. PDF 본문은 열리지 않았다.) [공식 문서] — [Mercedes-Benz Supplier Portal, Call-off messages](https://supplier.mercedes-benz.com/servlet/JiveServlet/download/3305-14-4728/02.+Call-off+messages.pdf)
- 포드 유럽의 협력사 안내문은 VDA 4905 또는 DELFOR로 6개월 예측 기간을 보낸다고 적는다. (검색 요약만) [공식 문서] — [Ford ILVS Brochure](https://www.suppcomm.ford.com/europe/Documents/ILVS_Brochure.pdf)
- Odette는 DELFOR·DELJIT 공동 구현 지침(2025년판, EDIFACT D.04A·D.18A)을 공개한다. (검색 요약만) [표준·사전] — [Odette Ordering Resources](https://www.odette.org/resources/ordering)

### Inferences
- 세 층의 신호는 "예측(주 단위, 약 5개월) → JIT 일정(일 단위, 4~6주) → 확정 구간(시간대 단위) → 서열(차량 한 대 단위)" 순으로 좁혀지고, 층마다 대상 품목이 다르다. 현대·기아 유럽 공장의 지침에서 서열 자재는 예측만 EDI로 받고 실제 호출은 MES 방송으로 받는다.
- 확정 구간의 길이(며칠인지)는 공개 지침서에 숫자로 나오지 않는다. "자재별로 정의"라고만 적혀 있다.
- 메시지가 "전체 덮어쓰기" 방식이므로 협력사 시스템은 주문 건의 추가·변경·취소가 아니라 품목별 일정표의 최신판을 보관하는 구조가 된다.

### Gaps
- VDA 4905/4915/4916 권고 원문은 유료·회원용이라 기간과 확정도에 대한 표준 자체의 규정은 확인하지 못했다. 찾은 범위에서는 기간을 정하는 것은 표준이 아니라 완성차별 구현 지침이다.
- EDIFACT DELFOR/DELJIT의 UN 원문 정의(메시지 기능 설명)는 직접 열어 보지 않았다.
- 2026년 현재 현대·기아가 쓰는 메시지 버전과 기간은 공개 자료에서 찾지 못했다. 위 두 지침서는 18~20년 전 판이다.

## 2. SAP는 이것을 어떻게 모델링하는가 (납품 일정 계약 대 일반 판매오더)

### Takeaway
SAP는 이 방식을 "납품 일정 계약(scheduling agreement)" 한 건에 품목을 두고, 그 아래에 예측 납입 일정(forecast delivery schedule)과 JIT 납입 일정을 계속 갈아 끼우며, 누계 수량(cumulative quantity)으로 양쪽 수량을 맞추는 구조로 다룬다. 일정 줄은 확정 구간, 절충 구간(trade-off zone), 계획 구간으로 나뉘어 구속력이 달라진다.

### Cited Findings
- 납품 일정 계약 아래의 순환 납입 일정은 구속력에 따라 구간으로 나뉜다. 1구간 확정 구간 = 생산 승인(go-ahead for production). 이 구간의 일정 줄은 완전히 구속되고, 취소하면 공급사가 생산비와 자재 조달비를 청구할 수 있다. 2구간 절충 구간 = 자재 조달 승인. 반(半)확정이며 취소하면 자재비만 청구할 수 있다. 3구간 계획 구간 = 그 밖의 모든 줄, 예측. 두 구간의 길이는 품목별로 "오늘부터 며칠"로 넣는다. [공식 문서: SAP 구매(MM-PUR) 도움말, R/3 4.7 판] — [SAP Help](https://help.sap.com/saphelp_470/helpdata/en/75/ee0f9b55c811d189900000e8322d00/content.htm)
- 주의: 위 문서는 구매자 쪽(MM) 설명이다. 프로젝트의 협력사는 판매자 쪽(SD)이지만, 구간의 뜻은 고객이 보내는 일정에 그대로 실려 온다.
- SAP는 확정 구간과 절충 구간을 근무일이 아닌 달력일로 계산한다(주말·휴일 포함). (검색 요약만) [공식 문서: SAP KBA 2385381] — [SAP Knowledge Base](https://userapps.support.sap.com/sap/support/knowledge/en/2385381)
- 예측 납입 일정(FRC)은 공급사에 더 긴 기간의 수량과 시점을 알리고, JIT 납입 일정은 같은 구조이되 단기 소요에 맞춘 것이다. 예측 납입 일정은 JIT보다 더 크게 묶은(aggregation) 수량으로 보낼 수 있다. (검색 요약만) [공식 문서] — [SAP Help, SA Releases](https://help.sap.com/saphelp_46C/helpdata/EN/75/ee0fb555c811d189900000e8322d00/content.htm), [SAP Learning](https://learning.sap.com/courses/purchasing-in-sap-s-4hana/creating-scheduling-agreements-with-release-documentation)
- 판매(SD) 쪽 납품 일정 계약에는 예측, JIT, 계획(planning) 세 가지 납입 일정이 있고 한 화면에서 둘씩 비교할 수 있다. 분석 화면은 누계 자재 승인 수량(material go-ahead), 누계 생산 승인 수량(production go-ahead), 누계 납품 수량을 보여 주고, 두 판의 일정을 수량·누계·누계 차이로 비교한다. [공식 문서] — [SAP Help, Analyzing Delivery Schedules](https://help.sap.com/doc/4b31b853dcfcb44ce10000000a174cb4/3.6/en-US/fc20bf53d25ab64ce10000000a174cb4.html)
- 납품 오더(delivery order)를 쓰는 계약 유형(LZM)에서는 계약에 예측 납입 일정을 두고 납품 오더를 따로 만들며, 누계 수량은 납품이 아닌 납품 오더를 기준으로 센다. 이 유형에는 JIT 납입 일정을 쓰지 않는다. [공식 문서] — [SAP Help, Scheduling Agreements with Delivery Orders](https://help.sap.com/doc/4b31b853dcfcb44ce10000000a174cb4/3.6/en-US/4021bf53d25ab64ce10000000a174cb4.html)
- SD에서는 고객 일정이 EDI로 들어와 계약에 자동 반영되고, 계획 납입 일정으로 소요 계획을 다듬는다. 새 예측·JIT 줄을 현재 계획 일정과 비교하는 허용 오차 검사가 있다. (검색 요약만) [공식 문서] — [SAP, Tolerance checks for scheduling agreement releases](https://www.sap.com/documents/2025/07/2465bd60-157f-0010-bca6-c68f7e60039b.html)
- 누계 수량의 뜻: 일련의 출하에서 출하했거나 받은 부품을 계속 더해 온 합계. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 자재 승인(Material Authorization)의 뜻: 고객이 공급사에 원자재 구매(RAW) 또는 생산(FAB)을 승인한 양. 고객이 주문을 취소하면 승인한 만큼은 공급사에 지급한다. 단종 정산을 위해 RAW와 FAB 승인의 최고값을 추적하는 것이 중요하다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)

### Inferences
- 일반 판매오더와의 차이는 세 가지로 요약된다. (1) 문서가 품목 계약 하나로 오래 살아 있고 일정 줄만 바뀐다. (2) 일정 줄의 구속력이 날짜 거리에 따라 다르다. (3) 수량 대조를 건별이 아니라 누계로 한다.
- SAP의 구간 구분과 MMOG/LE의 RAW/FAB 승인은 같은 개념이다(생산 승인 = FAB, 자재 승인 = RAW).

### Gaps
- SD 쪽에서 "예측 일정은 소요 계획에, JIT 일정은 납품에 쓰인다"는 식의 역할 분담을 적은 SAP 원문은 직접 열어 확인하지 못했다. 흔히 그렇게 설명되지만 여기서는 출처 없이 적지 않는다.
- S/4HANA 최신판 도움말에서 같은 설명이 유지되는지 확인하지 않았다. 열어 본 문서는 R/3 4.7과 구 ERP 판이다.

## 3. 한국의 관행: 현대·기아·현대모비스와 협력사

### Takeaway
국내 공장의 납입지시 절차, D+N 계획 공유, 협력사 포털의 화면과 규칙을 적은 믿을 만한 공개 자료는 이번 조사에서 찾지 못했다. 공개적으로 확인되는 것은 유럽 공장의 옛 EDI 지침서, 직서열을 다룬 2009년 기사, 생산계획 주기에 관한 2023년 업계 전언 보도 정도다.

### Cited Findings
- 현대차 체코·기아 슬로바키아 공장은 자재를 JIT와 JIS로 나누고, 주 1회 예측과 일 1회 JIT 일정, 확정 구간, 긴급 주문 구조를 쓴다(1절 참조). [공식 문서, 2006·2008년 판, 유럽 공장] — [HMMC](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf), [KMS](http://www.iconnect-corp.com/specs/vendors/kia/User%20guide%20for%20KMS%20EDI%20Standard_Ver2%203%20(2).pdf)
- HMMC 지침서에는 "HMMC EDI에서 HMMC SAP 시스템으로의 전달이 실패한 경우"라는 문장이 있어, 당시 체코공장의 기간 시스템이 SAP였음을 알 수 있다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 현대모비스의 직서열(JIS) 방식: 완성차 조립 라인이 생산계획을 내리고 생산을 시작할 때 그 계획에 맞는 모듈이 순서대로 들어가야 한다. 아산 사례에서 모듈 공장과 완성차 공장의 거리는 12km이고, 모듈별로 11~114분의 여유 시간을 둔다. 완성차는 57초에 한 대(시간당 63대)가 나온다. 수치는 회사 측 설명이다. [언론: 주간경향 2009-11-04] — [주간경향](https://weekly.khan.co.kr/article/200911041643221)
- 현대차는 2020년 3월 코로나19 이후 생산계획을 월간에서 주간 단위로 바꿔 운영해 왔고, 2023년 3월 13일부터 2주 단위 계획을 각 사업부에 공지할 방침이라고 보도되었다. 기아 광주 2공장은 연간 특근 계획(68회)을 세웠다. "자동차업계에 따르면" 형식의 전언 보도이고 회사 공식 발표가 아니다. 협력사에 미치는 영향은 기사에 없다. [언론] — [아시아타임즈 2023-03-08](https://www.asiatime.co.kr/article/20230308500314)
- 완성차와 부품사의 계약에는 부품사 과실로 완성차 라인이 멈추면 손실 금액을 청구하는 배상 조항이 들어간다. 판매 부진으로 계획 물량을 채우지 못하면 최소 보장 물량을 완성차가 보전한다는 설명도 있다. 금액과 산정 방식은 없고, 글쓴이의 소속·경력은 글에서 확인되지 않는다. 특정 완성차를 지칭하지 않은 일반론이다. [실무자 블로그] — [브런치 @nostalgia9, 2026-07-02](https://brunch.co.kr/@nostalgia9/909)
- 중국의 "H자동차" 사례 논문(저자 한 명이 "중국 H자동차 재직"): 3자 물류 업체와 MES로 생산 정보를 공유하고, 2일 전 생산계획과 BOM에 따라 운송 지시를 내렸다. 생산계획이 바뀌어도 2일 전 지시대로 납품되어 완충 구역의 재고가 늘고 역물류가 생겼다. 개선안은 3일 전 계획으로 준비하되 배송은 당일 MES 정보로 확인해 하루 4회로 나누는 것, 생산 라인 2시간분을 하루 8회 배송하는 것 등이다. 논문 그림에 D-3(생산계획), D-2(배송 주문서), D-1(포장·준비), D(배송·생산) 구분이 나온다. [학술: 대한안전경영과학회지 15(4), 2013] — [KoreaScience](https://koreascience.kr/article/JAKO201306366997569.pdf)
- 주의: 이 논문의 "H자동차"는 본사가 북경, 공장이 얼더스(鄂尔多斯)와 영성(荣成)이라고 적혀 있다. 논문은 회사명을 밝히지 않으며, 이 조사에서는 이 회사가 현대차라는 근거를 찾지 못했다. 현대차 사례로 인용하면 안 된다.
- 국내 자동차 부품업체의 납기 신뢰성 확보를 위한 생산계획 연구(인하대, 2006)는 주문 생산을 하는 국내 완성차가 JIT 공급에 의존한다는 전제에서 부품업체의 업무 절차와 정보를 분석했다. 초록만 확인했고 계획 주기·재고 수치는 초록에 없다. [학술] — [KoreaScience](https://koreascience.kr/article/JAKO200606142235404.pub?lang=en)

### Inferences
- 유럽 공장 지침서의 구조(주간 예측 + 일간 JIT 일정 + 확정 구간 + 서열은 MES 방송)가 국내 공장에도 비슷하게 쓰일 가능성은 있으나, 이를 뒷받침하는 공개 문서는 찾지 못했다. 추정으로만 다뤄야 한다.
- 완성차의 생산계획 주기가 월간 ↔ 주간 ↔ 2주로 바뀐 보도는, 협력사가 받는 계획의 안정 구간도 시기에 따라 달라졌음을 시사한다.

### Gaps
- "납입지시", "납입지시서", "D+N 생산계획 공유", "VAAS", 현대모비스 협력사 포털의 운영 방식에 대해 공식 문서도, 출처가 분명한 실무자 글도 찾지 못했다. 여러 한국어 검색에서 직접 관련된 결과가 나오지 않았다. 이 용어들의 구체 내용(예: 며칠 전 확정, 하루 몇 회 납입)은 이 노트에 적지 않는다.
- 검색 요약에 "D+1 확정서열계획(10시간 분량)"과 "표준재고 = (일일 최대 소요량 × 자재 재고일수) × 자재별 리드타임, 재고일수 기본값 3일"이라는 내용이 KoreaScience 논문에서 나온다고 표시되었으나, 어느 논문인지 특정해 원문을 확인하지 못했다. 후보는 [JAKO200641133323433](https://koreascience.kr/article/JAKO200641133323433.pdf), [JAKO201421154208686](https://koreascience.kr/article/JAKO201421154208686.pdf)다. 확인 전에는 사실로 쓰지 않는다.
- KAICA, KATECH, KIET, 스마트제조혁신추진단 자료에서 수요 전달 절차를 설명한 문서는 찾지 못했다(이번 조사에서 충분히 뒤지지 못한 영역이다).
- 채용 공고의 직무 기술은 조사하지 못했다.

## 4. 재고 생산(MTS)인가 주문 생산(MTO)인가: 완제품·재공 완충 정책

### Takeaway
공개 문헌이 보여 주는 것은 "고객 일정에 맞춰 만들되, 일정이 부정확하므로 협력사가 안전재고와 여유 능력으로 고객 신호와 분리(decoupling)한다"는 일반 패턴이다. 사출 외장 부품 협력사가 완제품을 며칠분 쌓아 두는지에 대한 공개된 수치는 찾지 못했다.

### Cited Findings
- 납입 일정이 부정확하면 협력사는 완성차의 수요 신호에서 분리되어야 하고, 사후 재계획·재작업과 함께 능력 유연성과 안전재고를 미리 쌓아야 한다. 이런 조치는 비용을 올리지만 납품 서비스 문제를 반드시 풀어 주지는 않는다. [학술: Jonsson 외 2024, Holweg 2005와 Myrelid 2017을 인용] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 사례 완성차 쪽도 입고 자재에 2일의 안전 리드타임을 둔다. [학술] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 재고의 뜻(MMOG/LE): 수요의 불확실성, 공정의 변동, 공정의 사이클 타임으로부터 생산 공정을 보호하는 완충. 풀 시스템(pull)은 소비된 뒤에만 보충해 재고 수준을 통제하고 과잉 생산을 피하는 방식, 간반(kanban)은 앞선 묶음의 사용량에 따라 다음 묶음을 주문하는 방식이다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 확정 구간 안에서 완성차의 필요가 늘면 긴급 주문으로 추가분이 온다(HMMC·KMS). 협력사는 일정에 없던 수량을 당일 또는 단기에 내놓아야 한다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 완성차 쪽 사례에서 2일 전 지시대로 들어온 부품이 계획 변경 때문에 쓰이지 않아 완충 구역에 쌓였다. [학술, 중국 H자동차(현대차로 확인되지 않음)] — [KoreaScience](https://koreascience.kr/article/JAKO201306366997569.pdf)
- 현대자동차그룹이 반도체 등 부품 공급 차질 이후 협력사에 부품 재고 확보를 주문했다는 보도가 있다. (검색 요약만) [언론] — [아주경제 2021-08-12](https://www.ajunews.com/view/20210812120055572)

### Inferences
- 긴급 주문이 제도로 존재한다는 것은 협력사가 완제품 재고 없이 일정 수량만 딱 맞춰 만들어서는 대응할 수 없다는 뜻이다. 따라서 "고객 일정 기준 생산 + 완제품 안전재고"가 합리적인 기본형으로 보인다. 다만 이는 추론이고, 며칠분인지의 근거는 없다.
- 사출은 금형 교체 시간 때문에 한 번에 묶어 찍는 편이 유리하므로 납입 수량과 생산 로트가 일치하지 않고, 그 차이가 완제품 재고가 된다는 것이 통상의 설명이다. 이번 조사에서 이를 직접 뒷받침하는 출처는 확보하지 못했다.

### Gaps
- 외장 사출 부품의 완제품·재공 재고 일수, 완성차가 협력사에 요구하는 재고 보유 일수에 대한 공개 수치를 찾지 못했다.
- 도장·조립을 거친 서열 납품 품목(범퍼 등)의 서열 버퍼 운영에 대한 국내 공개 사례를 찾지 못했다.

## 5. 협력사의 계획 리듬과 일일 작업지시의 확정 범위

### Takeaway
완성차가 보내는 신호의 리듬은 "주 1회 예측 + 매일 아침 JIT 일정"이고, 진짜로 고정되는 것은 자재별 확정 구간뿐이다. 협력사가 자기 일일 작업지시를 며칠 앞까지 확정하는지 적은 공개 자료는 찾지 못했다.

### Cited Findings
- HMMC: 예측은 주 1회(최대 22주, 앞 30근무일은 일 단위), JIT 일정은 매일 아침(최대 30근무일). HMMC는 같은 날 일정이 바뀌어도 JIT 일정을 다시 보내지 않도록 노력한다고 적는다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 예측이 드물게 다시 전송되는 경우: 이미 보낸 일정에 변경이 생기면 HMMC가 생산 일정을 고치고 MRP를 다시 돌린 뒤 모든 협력사에 예측을 다시 보낸다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 유럽 사례 완성차: 호출 수량 2일 동결, 조립 순서 2주 고정, 주문 장부 4주 동결(매주 목요일). 그래서 총소요는 2~4주 범위에서 거의 고정될 것으로 기대된다. [학술] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- VDA(2008)는 3~8주 범위의 주 단위 칸에서 품목 수준 일정 정확도가 90%에 못 미치면 나쁜 것으로 본다. 논문 저자들은 이 목표가 실무에서 크게 미달이라고 적는다. [학술: Jonsson 외 2024가 VDA 2008과 Shurrab & Jonsson 2023을 인용] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 일정 부정확의 원인: 제품 복잡도(장착률, 예측 물량)가 중심 요인이다. 집하 빈도가 높을수록, 운송 리드타임이 길수록 부정확이 커진다. 큰 운반 단위는 큰 변동은 흡수하지만 작은 변동에서는 수량이 뭉쳐 정확도를 떨어뜨린다. 생산 편차는 조립 순서가 동결된 단기에 영향을 준다. [학술] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 완성차 세 곳의 2년치 납입 일정 이력을 본 연구는 장착률, 운송 리드타임, 운반 단위, 집하 빈도가 일정 불안정(부정확과 신경과민, nervousness)을 키운다고 제안한다. (검색 요약만) [학술: Shurrab & Jonsson] — [Chalmers Research](https://research.chalmers.se/en/publication/519802)
- 독일 판금 가공 업계 단체는 완성차 라인 정지로 호출 물량이 크게 출렁이고 완성차가 호출을 임박해서 취소한다고 비판했다. (검색 요약만) [언론] — [Eurometal](https://eurometal.net/german-sheet-fabricators-lambast-carmakers/)
- 현대차의 생산계획 주기는 월간 → 주간(2020-03) → 2주(2023-03 방침)로 바뀌었다고 보도되었다. [언론, 업계 전언] — [아시아타임즈](https://www.asiatime.co.kr/article/20230308500314)

### Inferences
- 협력사의 자연스러운 계획 층은 다음과 같이 대응된다. 예측의 주 단위 구간 → 능력·자재 계획(월·주), JIT 일정의 일 단위 구간 → 주간 생산계획, 확정 구간 → 일일 작업지시. 이는 신호의 구조에서 끌어낸 추론이며, 협력사 내부 관행을 적은 출처는 아니다.
- 프로젝트의 "작업지시는 하루 단위" 규칙은 JIT 일정의 일 단위 칸과 잘 맞는다. 확정 범위를 며칠로 둘지는 고객 확정 구간(자재별, 공개 수치 없음)에 맞추는 설계 판단으로 남는다.
- 매일 덮어쓰는 일정을 그대로 생산계획에 반영하면 계획이 매일 흔들린다. 문헌이 말하는 "분리"는 계획에 동결 구간을 두고 그 차이를 재고로 흡수하는 것을 뜻한다.

### Gaps
- 국내 협력사의 "월간 계획 → 주간 계획 → 일일 작업지시" 운영과 확정 범위(익일, 3일, 1주)를 적은 믿을 만한 공개 자료를 찾지 못했다. 검색 요약에 한 자료가 월간·주간·일일 계획 흐름을 도식으로 보인다고 나왔으나 원문을 특정하지 못했다.
- 사출 공정의 금형 교체를 고려한 일정 확정 관행(예: 주 단위 금형 배치표)에 대한 출처를 확보하지 못했다.

## 6. 납기 신뢰성 요구와 지연의 비용

### Takeaway
지연의 비용은 "늦은 주문 한 건의 위약금"이 아니라 라인 정지 배상, 추가 운임(premium freight), 납품 성과 지표 악화로 나타난다. 계약 조항과 용어 정의 수준에서는 확인되지만, 금액 기준이나 현대·기아의 평가 배점은 공개 자료에서 확인하지 못했다.

### Cited Findings
- 추가 운임(premium freight)의 뜻: 계약된 납품에 더해 발생한 추가 비용이나 요금. 운송 방법, 수량, 계획에 없던 납품이나 지연 납품 등으로 생길 수 있다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 완성차와 부품사 계약에는 부품사 과실로 라인이 멈추면 손실 금액을 청구하는 배상 조항이 들어간다. 금액은 제시되지 않는다. [실무자 블로그, 글쓴이 경력 미확인] — [브런치 @nostalgia9](https://brunch.co.kr/@nostalgia9/909)
- 확정 구간 안의 부족분은 긴급 주문으로 온다(HMMC·KMS). 지연이나 부족은 "주문을 뒤로 미루는 것"이 아니라 추가 납품 요구로 되돌아온다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- JIT 납입 일정에는 과거 날짜의 미납 수량이 다음 날 일정에 계속 실려 온다(HMMC). 밀린 수량은 사라지지 않고 누적된다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 협력사는 트럭이 출발하기 전에 ASN을 보내고 HMMC의 확인 응답(APERAK)까지 받아야 한다. 오류 응답을 받으면 고쳐서 다시 보내야 한다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 고객이 제공하는 웹 포털에서 협력사는 예측·일정 정보와 함께 성과 데이터(performance data)를 조회할 수 있다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 예측 물량은 대체로 고객을 구속하지 않는다는 법률 해설이 있다. (검색 요약만) [기타: 법무법인 간행물] — [CMS International Disputes Digest 2025](https://cms.law/en/int/publication/cms-international-disputes-digest-2025-winter-edition/supply-chain-disputes-in-the-automotive-industry)
- 1차 협력사(Motherson)의 협력사 납품 기준서에는 라인 정지, 독촉, 추가 운임에 대한 비용 청구(chargeback)와 추가 운임 승인 번호 규칙이 들어 있다. (검색 요약만. 본문은 403으로 열리지 않았다.) [공식 문서] — [Motherson Appendix B](https://suppliers.motherson.com/storage/supplier-expectations/vision/Appendix_B_Supplier_Delivery_Standards.pdf)

### Inferences
- 프로젝트 규칙 "납기를 못 맞춰도 가장 이른 날짜로 계획하고 보고한다"는 실제와 방향이 같다. 완성차 일정에서는 미납이 취소되지 않고 다음 일정에 미납 수량으로 남으며, 협력사가 할 수 있는 일은 가장 빨리 채우고 미리 알리는 것이다.
- 실제로는 "늦게 납품"보다 "특송으로 제때 납품하고 추가 운임을 부담"하는 선택지가 먼저 온다. 프로젝트 모델에는 이 선택지(운송 수단, 비용)가 없다.

### Gaps
- IATF 16949 조항 원문(납품 성과 감시, 고객 만족 지표, 생산 일정 수립, 추가 운임 감시)은 유료 표준이라 직접 확인하지 못했다. 검색 요약에는 "고객 만족 보충 조항이 납품 부품 품질, 고객 중단(customer disruption), 현장 반품, 납품 일정 성과, 추가 운임 발생, 품질·납품 문제에 대한 고객 통지를 지표로 든다"는 벤더 글이 있었으나, 조항 번호와 문구를 원문으로 대조하지 못했다. 인용하려면 표준 원문 확인이 필요하다.
- 라인 정지 시간당 배상 금액: 검색 요약에 "시간당 1만~10만 달러 이상", "특송 한 건에 2만~8만 달러"라는 벤더 글의 수치가 있었으나 어느 글인지 특정하지 못했고 근거도 불명이다. 사실로 쓰지 않는다.
- 현대·기아의 협력사 납입 평가(납입률, 배점, 5스타 등)의 공개 기준을 찾지 못했다.

## 7. 추적성과 로트·포장 단위가 계획에 주는 제약

### Takeaway
납품은 포장 단위(상자, 팔레트)와 납품서 단위로 묶여 ASN으로 미리 통지되고, 생산 잔량이 포장 수량에 못 미치는 "부분 로트"가 별도 용어로 관리될 만큼 포장 수량이 계획 단위에 영향을 준다. 현대·기아의 로트 추적 요구 수준은 공개 지침서에서 확인하지 못했다.

### Cited Findings
- ASN 구조(HMMC): 출하 수준(납품서) 아래에 포장 수준(팔레트 또는 상자)이 하나 이상 있고, 포장 수준 하나에는 품목 수준 하나가 들어간다. 포장 수준 하나가 여러 납품서에 걸칠 수 없다. 한 트럭의 자재를 공장의 문(gate) 두 곳 이상에서 내리면 문마다 납품서를 따로 만든다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- HMMC의 메시지 예시에는 품목별 포장 정보(포장재 코드 BOX, 포장 수량 100·300·24 EA 등)가 일정 메시지에 실린다. v1.1 개정 내용은 납품서 번호와 용기 라벨 번호 규칙의 수정이다. [공식 문서] — [HMMC EDI 지침서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 부분 로트(Partial Lot)의 뜻: 생산 후 남은 양이 고객이 요구한 출하 수량의 용기나 포장을 채우기에 모자란 것. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 로트의 뜻: 제조했거나 입고한 균질한 자재의 양. 배치와 같은 말. 마스터 라벨: 한 품번의 여러 포장을 묶은 단위(팔레트 등)의 내용을 식별·요약하는 라벨. 혼적 라벨: 서로 다른 품번의 포장이 섞인 적재를 식별하는 라벨. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 재고 거래 기록에는 수량 변화와 함께 맥락 정보(공급사, 입고 일시, 부품 로트 번호 등)를 남긴다. 선입선출(FIFO)은 먼저 받은 자재를 먼저 쓰는 재고 관리 절차다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- ASN은 바코드 출하 라벨과 함께 쓰면 수작업 입고 처리를 거의 없앤다. 납품 시간대(window time)는 고객과 공급사가 합의한 상·하차 시간이다. [표준·사전] — [MMOG/LE V6 Glossary](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 운반 단위가 크면 납입 일정의 수량이 뭉쳐(lumpiness) 작은 변동에서 일정 정확도가 떨어진다. [학술] — [Emerald](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- 2014년 이후의 VDA 메시지(4984, 4985, 4987)는 제목에 "라벨 포함"이 붙어 있어 일정·납품 메시지와 라벨 정보가 함께 다뤄진다. [벤더 홍보, VDA 목록 인용] — [ecosio](https://ecosio.com/en/blog/electronic-data-interchange-edi-using-vda-standards/)

### Inferences
- 납입 수량은 포장 수량(SNP)의 배수로 호출되는 것이 통상이므로, 계획 수량을 포장 수량 단위로 올림하는 것이 현실에 가깝다. 다만 "호출 수량이 반드시 포장 수량의 배수"라고 적은 문장은 이번에 본 자료에 없다.
- 프로젝트의 "자재 LOT는 투입 사건으로 기록, 사이클과는 시각 범위로 연결" 방식은 MMOG/LE가 말하는 재고 거래의 로트 맥락 기록과 충돌하지 않는다. 완제품 쪽 로트(생산일·작업지시)를 출하 라벨·ASN과 잇는 부분은 프로젝트 범위 밖일 수 있다.

### Gaps
- "SNP"라는 용어와 현대·기아의 부품 식별표·바코드 라벨 규격에 대한 공개 문서를 찾지 못했다.
- IATF 16949의 식별·추적성 보충 조항 원문은 확인하지 못했다.
- VDA 4902, Odette 운송 라벨, GTL 등 라벨 표준의 내용은 조사하지 못했다.

## 이 프로젝트의 '납기가 있는 수주 줄' 모델이 실제와 다른 점

- 실제 수요는 건별 수주가 아니라 품목별 일정표다. 완성차는 예측(주 1회)과 JIT 납입 일정(매일)을 보내고, 협력사는 받을 때마다 옛 데이터를 통째로 덮어쓴다. 수정·취소 메시지는 따로 없다. 프로젝트의 "OPEN으로 저장되는 수주 머리 + 줄"에는 덮어쓰기와 판(version) 개념이 없다. — [HMMC EDI 지침서, 공식 문서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 납기의 구속력이 날짜 거리에 따라 다르다. 확정 구간만 고정이고, 그 뒤는 자재 조달 승인 수준이거나 단순 예측이다. 프로젝트의 수주 줄은 모든 줄이 같은 무게의 확정 주문이다. — [SAP Help, 공식 문서](https://help.sap.com/saphelp_470/helpdata/en/75/ee0f9b55c811d189900000e8322d00/content.htm), [MMOG/LE Glossary, 표준·사전](https://www.odette.org/mmognp/mmog_glossary_v6.pdf)
- 납기의 단위가 "날짜"보다 잘다. 확정 구간 안은 하루보다 잘게 나눈 칸으로 오고, 서열 자재는 차량 순서 단위로 MES 방송을 받아 납품한다. 프로젝트의 줄은 날짜 하나만 가진다. — [HMMC EDI 지침서, 공식 문서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf), [Seeburger, 벤더 홍보](https://www.seeburger.com/resources/good-to-know/edi-vda-4916-message)
- 수량 대조는 건별이 아니라 누계로 한다. 미납 수량은 다음 날 일정에 다시 실려 오고, 이미 납품한 미래분은 빠진 채 온다. 프로젝트는 줄마다 채움 수량과 생산 수량을 나눠 예약으로 잡는다. — [HMMC EDI 지침서, 공식 문서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf), [SAP Help, 공식 문서](https://help.sap.com/doc/4b31b853dcfcb44ce10000000a174cb4/3.6/en-US/fc20bf53d25ab64ce10000000a174cb4.html)
- 프로젝트의 수주와 가장 가까운 실제 문서는 긴급 주문(ORDERS)이다. 현대·기아 유럽 공장에서 건별 구매오더는 확정 구간 안의 부족분을 채우는 예외 경로다. 즉 프로젝트는 예외 경로를 기본 경로로 삼은 셈이다. — [KMS EDI 지침, 공식 문서](http://www.iconnect-corp.com/specs/vendors/kia/User%20guide%20for%20KMS%20EDI%20Standard_Ver2%203%20(2).pdf)
- 현실적인 계획 창은 "앞 4~6주는 일 단위, 그 뒤 약 5개월은 주 단위"다(HMMC 30근무일/22주, KMS 28일/21주). 프로젝트가 수주의 납기 범위를 정할 때 참고할 수 있는 유일한 현대·기아 공개 수치이며, 2006·2008년 유럽 공장 기준이다. — [HMMC](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf), [KMS](http://www.iconnect-corp.com/specs/vendors/kia/User%20guide%20for%20KMS%20EDI%20Standard_Ver2%203%20(2).pdf)
- 일정은 계속 바뀐다. 3~8주 범위에서 품목 수준 정확도 90%가 업계 기준인데 실무는 크게 미달이고, 협력사는 안전재고와 여유 능력으로 고객 신호와 분리한다. 프로젝트는 수주가 바뀌지 않는다고 가정하고, 재고는 수주 줄에 예약으로 묶는다(안전재고 개념이 없다). — [Jonsson 외 2024, 학술](https://www.emerald.com/insight/content/doi/10.1108/IJOPM-12-2022-0806/full/html)
- "납기를 못 맞추면 가장 이른 날짜로 계획하고 보고한다"는 규칙은 방향이 맞다. 다만 실제 비용은 납기 지연 자체보다 라인 정지 배상과 추가 운임으로 나타나고, 프로젝트에는 특송이나 비용을 표현할 자리가 없다. — [MMOG/LE Glossary, 표준·사전](https://www.odette.org/mmognp/mmog_glossary_v6.pdf), [브런치 @nostalgia9, 실무자 블로그](https://brunch.co.kr/@nostalgia9/909)
- 납품은 포장 수량·팔레트·납품서 단위로 묶이고 출발 전 ASN 통지와 확인 응답이 필요하다. 프로젝트의 수주 줄 수량은 낱개 단위이고 출하 문서가 없다. — [HMMC EDI 지침서, 공식 문서](http://www.iconnect-corp.com/specs/vendors/hyundai/Guidelines%20for%20HMMC%20EDI%20Standard_v1%201.pdf)
- 국내 현대·기아·현대모비스의 납입지시와 D+N 계획 공유가 위 구조와 얼마나 같은지는 공개 자료로 확인하지 못했다. 프로젝트 문서에서 "실제 현대·기아 방식"이라고 단정하는 표현은 피하고, "유럽 공장의 공개 EDI 지침과 국제 표준 기준"이라고 적는 것이 정확하다. — 근거: 이 노트 3절의 Gaps
