# 사출 현장의 생산계획과 일정 수립 실무 (자동차 플라스틱 부품 협력사 중심, 2026-11 조사)

읽는 법

- 출처 종류 표기: 공식 문서 / 표준·사전 / 교과서·학술 / 업계 매체 / 벤더 홍보 / 실무자 블로그 / 기타.
- 확인 수준 표기: **[원문]** 은 쪽을 직접 받아 읽은 것, **[검색요약]** 은 원문이 403 등으로 막혀 검색 도구가 돌려준 요약·발췌로만 확인한 것이다. Plastics Technology(ptonline.com), Plastics Today, MDPI, Wiley, Stäubli 쪽은 모두 원문을 받지 못했다. [검색요약]인 숫자는 인용 전에 원문 확인이 필요하다.
- 벤더가 낸 숫자는 "벤더 수치"라고 적었다. 측정 조건이 공개되지 않은 것이 대부분이다.
- 각 질문의 "추론"은 출처에 없는 내 해석이다. 사실과 섞지 않았다.

---

## 1. 금형–설비 호환: 무엇이 정하고, 기준정보에 어떻게 담는가

### Takeaway
금형이 어느 사출기에 올라가는지는 형체력(톤수)만이 아니라 타이바 간격, 플래튼 크기, 금형 두께(최소·최대 다이 하이트), 형개 스트로크, 사출 용량(샷 크기)을 모두 통과해야 정해진다. MES/ERP에서 이것을 조건식으로 푸는 경우보다 "금형–설비 가능 조합"을 기준정보로 미리 적어 두는 경우가 문서로 확인된다(다만 사출 전용 벤더 문서로 직접 확인한 것은 적다).

### Cited Findings
- 금형을 설비에 맞출 때 보는 항목: 타이바 간격(금형이 적어도 한 방향으로 타이바 사이에 들어가는가), 형개 스트로크(부품을 빼낼 만큼 열리는가), 최소/최대 다이 하이트(금형이 형체되는가). [검색요약] — [AIM Institute, Mold vs Machine](https://aim.institute/mold-vs-machine/) (업계 매체·교육기관)
- 원가 산정 도구의 설비 선택 규칙: 설비의 플래튼 폭 ≥ 몰드베이스 폭, 플래튼 길이 ≥ 몰드베이스 길이. 필요한 형체력과 샷 크기는 캐비티 수 등에서 계산한다. [검색요약] — [aPriori Cost Model Guide](https://www.apriori.com/Collateral/Documents/English-US/online_help/2019_R2/COST_MODEL_GUIDE/AP_CMG0105Machine_Selection_for_Insert_Injection_Molding.html) (벤더 문서. 소프트웨어의 규칙이지 현장 표준은 아님)
- 샷 크기는 사출 유닛 용량의 20~80%(PP, PE, PS 같은 범용 수지), 30~50%(ABS, PC, 나일론 같은 엔지니어링 수지) 범위에 들어야 한다. 유닛이 맞지 않으면 체류 시간(residence time) 문제가 생긴다. 타이바 간격, 데이라이트, 스트로크도 확인 항목으로 든다. [원문] — [Plastics Machinery Manufacturing, A guide to sizing injection molding machines (2020-08-20)](https://www.plasticsmachinerymanufacturing.com/injection-molding/article/21151087/a-guide-to-sizing-injection-molding-machines) (업계 매체에 실린 벤더 기고. 저자는 Absolute Haitian의 영업 관리자. 같은 글의 단위 환산 설명에는 오류가 있어 수치 신뢰도는 중간)
- 형체력 계산: 부품 하나의 투영 면적 × 캐비티 수 + (콜드 러너면) 러너 투영 면적, 여기에 톤수 계수를 곱한다. 계수는 "2~10 tons/in²", 출발값으로 3 tons/in²를 권한다. 예: 4.6in × 4.6in 뚜껑 8캐비티 → 169.28in² × 3 = 약 508톤. 형체력이 지나치면 벤트가 뭉개지고 파팅 라인이 말리는 등 금형이 상한다. [원문] — [RJG, Clamp Tonnage: More is Better, Right? (2017-05-01)](https://rjginc.com/clamp-tonnage-more-is-better-right/) (벤더 기술 글. RJG는 공정 관리 교육·센서 업체)
- 재질별 계수: PP·PE·PS는 약 2~3 tons/in², PSU·PA는 약 3~5 tons/in². [검색요약] — [Plastics Engineering(SPE), Clamping force decoding (2024-03)](https://www.plasticsengineering.org/2024/03/clamping-force-decoding-by-key-strategic-ways-003900) (업계 매체)
- 국내 MES 자료: 프레스용 MES 확장 팩 문서가 "설비 1 : 금형 N" 구조와 금형 마스터의 필요 톤수 칸을 보여 준다. 사출이 아니라 프레스·단조용 문서다. [검색요약] — [vexplor 문서, 프레스/스탬핑](https://doc.vexplor.com/en/solutions/mes/industry-packs/%ED%94%84%EB%A0%88%EC%8A%A4%EC%8A%A4%ED%83%AC%ED%95%91) (벤더 문서)
- 국내 스마트공장 해설: 생산하는 제품, 설비 톤수, 금형에 따라 설비 능력이 달라진다고 적는다. [검색요약] — [월간로봇기술, 스마트공장 정보시스템 구축 방향 Ⅰ](https://robotzine.co.kr/entry/256469?locPos=2M5&ts=1621930835&page=6) (업계 매체)
- 국내 사출 MES 벤더: 금형 교체나 작업 시작 때 금형 QR을 찍거나 MES API로 금형 ID를 받아 작업지시·로트에 붙인다. [원문] — [iyulab, 사출 성형 MES 구축](https://www.iyulab.com/industries/injection-molding/) (벤더 홍보)
- 일정 계획 연구의 모델링: 금형 제약이 있는 비동일 병렬 설비 문제로 세우고, 셋업 시간이 설비와 금형 쌍 둘 다에 달려 있다고 둔다. [검색요약] — [IEOM Ankara 2026 proceedings, paper 198](https://ieomsociety.org/proceedings/ankara2026/198.pdf) (교과서·학술. PDF를 받았으나 본문을 읽지 못함)
- 2차 협력사 사례 연구: 병렬의 유연 사출기에서 금형을 일정 계획의 주된 색인으로 삼는 MILP 모델. [검색요약] — [Andres, Guzman, Poler (2021), Complexity](https://onlinelibrary.wiley.com/doi/10.1155/2021/6667516) (교과서·학술)

### Inferences
- 이 프로젝트가 표준 사이클 타임을 "금형–설비 관계"에 두기로 한 것은 실무·학술 모델링과 같은 방향이다. 그 관계 줄이 곧 "이 금형은 이 설비에서 돈다"는 호환 목록 구실을 한다.
- 실제 호환 판정은 치수 여러 개의 동시 통과이므로, 14대 가운데 금형 하나가 올라가는 설비는 보통 인접 톤수대 몇 대로 좁다고 보는 것이 자연스럽다(샷 크기 20~80% 조건 때문에 큰 설비에 작은 금형을 올리는 데도 한계가 있다). 출처에 "몇 대"라는 숫자는 없다.

### Gaps
- DELMIAworks, MPDV HYDRA, Arburg ALS, Engel authentig, Epicor Mattec의 금형–설비 기준정보 화면이나 테이블 구조를 보여 주는 공개 문서는 찾지 못했다. 마케팅 쪽만 나왔다.
- "금형이 타이바 간격의 70%를 차지해야 한다"는 경험칙이 검색 요약에 한 번 나왔으나 어느 글인지 특정하지 못해 싣지 않았다.
- 로봇 취출기, 핫러너 제어기, 가스·코어 유압 회로 같은 부대 장치가 호환을 좁히는지에 대한 출처는 찾지 못했다.

---

## 2. 금형 교체: 실제 걸리는 시간과 구성

### Takeaway
문서에 나온 금형 교체 시간은 "잘 준비된 대형 설비에서 16분"부터 "1,200톤에서 평균 2시간", 벤더가 말하는 "수작업 60~120분, 길면 2~8시간"까지 폭이 넓다. 중립적인 업계 평균은 찾지 못했다. 고정 60분은 이 범위 안에 있어 터무니없지 않지만, 색상·원료 교체와 초기 불량을 뺀 값으로 봐야 한다.

### Cited Findings
- SMED의 구분: 내준비(internal, 설비를 세워야 하는 작업)와 외준비(external, 앞 로트가 도는 동안 할 수 있는 작업). "싱글"은 10분 미만을 뜻한다(Shingo 1981, p.70). Shingo가 든 수치로 1975~1985년 평균 셋업 시간이 원래의 2.5%로 줄었다(Shingo 1985, p.113. 저자 자신의 주장). [원문] — [Wikipedia, Single-minute exchange of die](https://en.wikipedia.org/wiki/Single-minute_exchange_of_die) (표준·사전. 해당 문서에 홍보성 어조 경고가 붙어 있고 여러 수치가 출처 없음)
- 같은 문서의 셋업 시간 구성표: 준비 30%, 탈착 5%, 중심 맞춤·설정 15%, 시운전·조정 50%. 인라인 출처가 없다. [원문] — [Wikipedia, SMED](https://en.wikipedia.org/wiki/Single-minute_exchange_of_die) (표준·사전. 신뢰도 낮음)
- 대형 톤수 자동차 설비의 사례: 게이트가 막힌 금형을 내리고 새 금형으로 양품을 내기까지 16분. 다음 금형을 현재 금형이 도는 동안 미리 준비해 두는 것과 공구를 실은 셋업 카트를 권한다. [검색요약] — [Plastics Technology, Secrets of Quick Part-to-Part Changeover Times](https://ptonline.com/articles/secrets-of-quick-part-to-part-changeover-times) (업계 매체. 단일 사례)
- 1,200톤 설비를 쓰는 주문 성형 업체(Stanford Manufacturing): 표준 금형 교체가 평균 약 2시간, 부속 장치가 붙은 금형은 3시간까지. 타이바 인출 장치가 교체마다 두어 시간을 줄여 준다고 말한다. [검색요약] — [Plastics Today, Fast Mold Changes Slash Downtime in Injection Molding](https://www.plasticstoday.com/injection-molding/fast-mold-changes-slash-downtime-in-injection-molding) (업계 매체. 단일 사례)
- 냉각 호스 연결만 34분 걸리던 것을 2분으로 줄였다. [검색요약] — [Stäubli, Automotive Parts Processors](https://staubli.com/lp/fcs/en/AutomotivePartsProcessors.html) (벤더 홍보. 벤더 수치)
- 벤더가 말하는 출발점: 수작업 교체 60~90분, "대부분의 공장이 재 보면 60~120분", 볼트 체결만 10~20분, 방법 개선만으로 25~35분, 장치를 쓰면 5분 미만. 이 5분은 내준비만이고 금형 예열은 외준비로 빠져 있으며 초품 승인은 다루지 않는다. 예로 든 공장은 "대표적인" 가상 사례다. [원문] — [KingHou, Reduce Mold Change Time in Injection Molding](https://www.kinghou.net/smed-injection-molding-cut-mold-change-time/) (벤더 홍보. 벤더 수치)
- 벤더가 말하는 긴 쪽: 금형 셋업 2~8시간(설치, 유압 연결, 조건 설정 포함), 표준 금형 2~6시간. [검색요약] — [ZetarMold, Injection Molding Production Time](https://zetarmold.com/injection-molding-production-time/) (벤더 홍보. 벤더 수치)
- 급속 교환 장치가 없으면 크고 복잡한 금형은 12시간을 넘을 수 있다. [검색요약] — [EAS change systems, What is injection molding downtime](https://easchangesystems.com/blog/what-is-injection-molding-downtime-and-why-does-it-cost-so-much/) (벤더 홍보. 벤더 수치)
- 국내 사출 SMED 사례: 내준비 일부를 외준비로 옮겨 사출 금형 교환 시간을 81% 줄였다. 초록에 전후의 분 단위 값은 없다. [원문(초록)] — [조대희·이지수·이강원 (2018), 한국설비안전학회지 23(3)](https://www.kci.go.kr/kciportal/ci/sereArticleSearch/ciSereArtiView.kci?sereArticleSearchBean.artiId=ART002393183) (교과서·학술)
- 국내 중소 제조업에 대한 기자의 서술: "금형 교체 시간이 30분을 넘는 곳이 태반". 비교 대상인 일본 도요타 1차 협력사(미후네)는 600kg 금형 교체를 15분에서 5분으로 줄여 하루 교체를 5회에서 8회로 늘렸다. **프레스 공정이며 사출이 아니다.** [원문] — [한국경제 (2025-03-06)](https://www.hankyung.com/article/2025030677401) (기타: 일간지 기사)
- 색상 교체의 시간 정의: 마지막 양품(어두운 색)부터 첫 합격품(밝은 색)까지. 비용에는 생산 손실, 에너지, 인건비를 넣고, 퍼지 덩어리도 스크랩으로 세어야 하는데 불량 성형품만 세는 회사가 많다. [검색요약] — [Plastics Technology, Run Lots of Colors? Time to Consider a Commercial Purging Compound](https://ptonline.com/articles/run-lots-of-colors-time-to-consider-a-commercial-purging-compound) (업계 매체. 요약이 어느 글의 문장인지 완전히 특정되지 않음)
- 일부 사출 분야에서는 어두운 색→밝은 색 교체가 양품에서 양품까지 약 10분인 경우가 흔해졌다. [검색요약] — [Plastics Technology, The 3-to-7 Minute Color Change, Step 3: Color Planning](https://ptonline.com/blog/post/the-3-to-7-minute-color-changestep-3-color-planning) (업계 매체)
- 박막 포장 사출 업체의 파랑→흰색 교체: 4시간 → 1.5시간, 스크랩 68% 감소. [검색요약] — [Packaging Insights, Husky와 Chem-Trend](https://www.packaginginsights.com/news/husky-injection-molding-systems-teams-up-with-chem-trend-to-slash-color-change-times.html) (벤더 홍보. 벤더 수치, 자동차가 아님)
- 재가동 직후: "시작 후 첫 한 시간이 가장 비싸고 가장 통제되지 않는다", 부실한 교체 절차가 초기 스크랩을 낳는다. 비율은 없다. [검색요약] — [automation.com, Beyond Cycle Time](https://www.automation.com/article/beyond-cycle-time-how-manufacturers-increase-injection-molding-efficiency) (업계 매체)

### Inferences
- 고정 60분의 타당성: 벤더가 "수작업 60~90분"을 출발점으로 들고, 업계 매체의 실제 사례가 16분(잘 준비된 대형)과 2시간(1,200톤, 주문 성형) 사이에 있으므로, 중대형 톤수에서 급속 교환 장치를 일부 갖춘 협력사의 "설비 정지 시간"으로 60분은 범위 안의 값이다. 다만 이것은 금형을 바꾸는 시간이지 "마지막 양품에서 첫 양품까지"가 아닐 수 있다. 예열, 조건 안정화, 초품 검사를 넣으면 더 길어진다.
- 실무의 셋업은 세 겹이다: (1) 금형 교체, (2) 원료·색상 교체와 퍼지, (3) 초품 승인까지의 초기 불량. 이 프로젝트의 60분은 (1)만 담는다. (3)은 시간이 아니라 수량 손실(초기 스크랩 몇 샷)로 모델링하는 편이 수율 계산과 잘 맞는다.
- 금형 크기에 따라 교체 시간이 크게 다르므로, 고정값을 유지하더라도 설비 톤수대별 값(예: 소형/중형/대형)으로 나누는 것이 실제와 가까운 다음 단계다. 톤수대별 대표값을 주는 출처는 찾지 못했다.

### Gaps
- 자동차 외장 부품, 1,000톤 이상 설비의 금형 교체 시간에 대한 중립적 통계(업계 평균, 분포)는 찾지 못했다.
- 초품 승인(first-article approval)에 걸리는 시간과 초기 스크랩 샷 수의 문서화된 수치는 찾지 못했다.
- 국내 사출 협력사의 금형 교체 시간 실측값(분)은 찾지 못했다. KCI 논문은 비율(81%)만 초록에 있다.

---

## 3. 순서에 따라 달라지는 셋업과 묶어 돌리기

### Takeaway
색상·원료 교체 시간은 앞뒤 조합에 달려 있고(밝은 색→어두운 색이 쉽고 반대가 어렵다), 학술 문헌은 이것을 "패밀리 셋업" 또는 "순서 의존 셋업"으로 모델링한다. 현장과 연구 모두 같은 금형·같은 원료·같은 색을 이어 붙이는 것이 기본 발상이다.

### Cited Findings
- 사출기 한 대에서 원료/색상 조합 8가지를 만드는 회사가 연구 동기이고, 교체 시간은 조합 쌍마다 다르다. 같은 패밀리 안에서는 셋업이 없고 패밀리가 바뀔 때 순서 의존 셋업이 든다는 틀로 푼다. [검색요약 + 초록 원문] — [Balzereit 외 (2024), arXiv:2409.00771](https://arxiv.org/abs/2409.00771) (교과서·학술. 8가지 조합은 검색요약, 문제 정의는 초록 원문)
- 자동차 헤드램프 라인의 사출기 한 대에서 색 전환 사이에 생기는 폐기물을 줄이려고 타부 서치로 순서를 정한 연구. [검색요약] — [DergiPark 게재 논문](https://dergipark.org.tr/en/download/article-file/1722914) (교과서·학술)
- 금형을 공유하고 순서 의존 셋업이 있는 사출 일정 문제의 통합 정식화. "최초"라는 표현은 저자의 주장이다. [검색요약] — [JIMO 2026, 22(10)](https://www.aimspress.com/aimspress-data/jimo/2026/10/PDF/jimo-22-10-161.pdf) (교과서·학술)
- 밝은 색→어두운 색은 "간단한 색 교체"로 취급한다. [검색요약] — [Plastics Technology, The 3-to-7 Minute Color Change, Step 3](https://ptonline.com/blog/post/the-3-to-7-minute-color-changestep-3-color-planning) (업계 매체)
- 어두운 색→밝은 색에서는 앞 색의 잔여물이 밝은 부품을 오염시켜 스크랩이 나고, 핫러너가 줄무늬의 흔한 원인이다. [검색요약] — [Plastics Today, The Troubleshooter: Fixing Color Defects](https://www.plasticstoday.com/injection-molding/the-troubleshooter-fixing-color-defects-in-injection-molded-parts) (업계 매체)
- 국내 APS 연구: 품목 쌍 단위의 변경 시간을 공정 단위로 지정하는 방식을 설명한다(롤 기반 제조업, 사출이 아님). [검색요약] — [한국 학술지 논문 JAKO200920951512815](https://koreascience.kr/article/JAKO200920951512815.pdf) (교과서·학술)
- 도장에서도 같은 긴장이 있다: 도장 부스는 같은 색을 길게 잇기를 원하고 조립은 원래 고객 순서를 원한다. [검색요약] — [iFactory, Paint Shop Resequencing](https://ifactoryapp.com/article/automotive-paint-shop-resequencing) (벤더 홍보)

### Inferences
- 이 프로젝트의 동점 규칙 "셋업 없음 우선"은 같은 금형 이어 붙이기를 일부 담지만, "가장 빨리 비는 쌍"이 1순위라서 셋업을 피하려고 조금 기다리는 선택(캠페인 묶기)은 하지 못한다. 실무·연구의 묶어 돌리기와 다른 지점이다.
- 외장 몰딩·커버가 원착(색이 든 원료)이라면 색상 순서가 금형 교체만큼 중요해진다. 도장품이라면 사출에서는 색 문제가 작아지고 도장 공정으로 옮겨 간다. 프로젝트 품목이 어느 쪽인지에 따라 "원료/색상 교체 시간"을 둘지가 갈린다.

### Gaps
- 생산관리자가 실제로 쓰는 묶기 규칙(예: 주 단위 캠페인, 금형당 최소 연속 가동 시간)을 적은 실무 문서는 찾지 못했다.
- 원료 교체(예: PP→ABS)의 시간·퍼지 양 수치는 찾지 못했다.

---

## 4. 로트 크기: 주문 수량 그대로인가

### Takeaway
실무의 로트는 주문 수량에 딱 맞추기보다 용기(포장 단위), 교체 비용, 캐비티 수에 끌려 올림된다. ERP는 이것을 올림값(rounding value)과 최소·최대 로트로 담는다. 남는 수량은 재고가 된다. 패밀리 금형의 수량 처리에 대한 공개 문서는 거의 찾지 못했다.

### Cited Findings
- 로트 크기를 정하는 요인으로 용기 크기, 교체(시간과 세척으로 버리는 제품), 설비의 한 번 처리량, 고객 주문 크기를 든다. 사출 예: "금형에 캐비티가 10개면 7개만 만들기 어렵다." [원문] — [Christoph Roser, AllAboutLean, Lot Size Part 2](https://www.allaboutlean.com/lot-size-part-2/) (실무자 블로그. 저자는 린 생산 교수)
- SAP의 올림값: MRP 1 뷰에서 조달 수량이 이 값의 배수가 되게 한다. 올림 프로파일은 문턱값마다 올림값을 붙인 표이고, 최소·최대 로트는 올림값의 배수로 두라고 권한다. [검색요약] — [SAP Help, Rounding Profile (4.6C)](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d28c844af11d182b40000e829fbfe/content.htm) (공식 문서. 옛 릴리스)
- 사출 영역의 간판 운용을 경제적 배치 크기 계산과 연결한 SAE 논문이 있다. [검색요약, 제목 수준] — [SAE 2003-01-3525](https://saemobilus.sae.org/content/2003-01-3525/) (교과서·학술. 본문 미확인)
- 최소 생산량을 만드는 요인: 금형비 상각, 설비 셋업 시간, 원료 최소 구매량, 공장 일정 제약. "업계 표준 MOQ는 없다." [검색요약] — [ZetarMold, 사출 최소 주문 수량](https://zetarmold.com/ko/injection-molding-minimum-order-quantity/) (벤더 홍보)
- 교체 시간과 로트·재고의 관계: 금형 교체를 15분→5분으로 줄인 일본 부품사(프레스)는 로트가 줄고 재고가 평균 6일분이다. 기사는 한국 중소기업이 최소 15~20일분 이상을 쌓아 둔다고 적는다. [원문] — [한국경제 (2025-03-06)](https://www.hankyung.com/article/2025030677401) (기타: 일간지 기사. 한국 수치는 기자의 서술이며 근거 통계가 제시되지 않음)
- 패밀리 금형: DELMIAworks는 한 금형 안의 여러 품번을 지원한다고 하고, BOM에 금형, 스크랩률, 셋업 시간, 수율을 담는다고 한다. 캐비티 수가 지시 수량에 어떻게 들어가는지는 공개 쪽에 없다. [검색요약] — [DELMIAworks, Plastics ERP](https://www.solidworks.com/solution/delmiaworks/erp-manufacturing-industry/plastics-erp/) (벤더 홍보)
- 초과 생산을 줄이는 방향의 사례: 자동차용 고분자 부품 중소기업이 간판, 평준화, 슈퍼마켓을 넣어 사출–도장 사이 재공을 56%, 도장–출하 사이를 45% 줄였다. [검색요약] — [Implementation of a Pull System – A Case Study of a Polymeric Production System for the Automotive Industry](https://www.researchgate.net/publication/357041423_Implementation_of_a_Pull_System_-_A_Case_Study_of_a_Polymeric_Production_System_for_the_Automotive_Industry) (교과서·학술)

### Inferences
- 이 프로젝트의 "캐비티 수 배수로 올림"은 실무의 물리적 제약(한 샷에 캐비티 수만큼 나온다)과 맞는다. 빠진 것은 그 위의 올림 단계들이다: 포장 용기 수량의 배수, 최소 가동량, "금형을 올린 김에 며칠 치를 더 만든다"는 판단.
- 수주 줄에 딱 맞춰 만들고 남는 것을 그 줄 몫으로 예약하는 이 프로젝트의 방식은 주문 생산(make-to-order)에 가깝다. 자동차 협력사는 납품 지시(일·주 단위 물량)가 반복되므로 재고 보충형(간판, 재주문점)으로 완제품 재고를 돌리는 쪽이 문헌에 더 자주 보인다. 직접 비교한 출처는 없다.

### Gaps
- 자동차 협력사의 표준 포장 수량(standard pack) 올림 관행을 직접 적은 문서(AIAG, 완성차 납품 지침)는 찾지 못했다.
- 패밀리 금형에서 좌우 한 쌍처럼 같이 나오는 품목의 계획 수량·재고 처리, 캐비티를 막고(blocked cavity) 돌릴 때의 처리에 대한 벤더 문서는 찾지 못했다.
- Andres 외(2021) 논문이 재고와 미납을 어떻게 다루는지는 원문을 받지 못해 확인하지 못했다.

---

## 5. 스크랩·수율 여유분을 계획 수량에 넣는 방법

### Takeaway
SAP는 예상 스크랩을 세 군데(조립품 스크랩, 구성품 스크랩, 공정 스크랩)에 나눠 두고 "필요량 × (1 + 비율)"로 더한다. 이 프로젝트의 "필요량 ÷ 수율"과 식이 다르다. 사출 스크랩률의 업계 평균은 믿을 만한 출처가 없고 사례 수치만 있다.

### Cited Findings
- 조립품 스크랩(assembly scrap): 자재 마스터 MRP 1 뷰에 비율로 둔다. 만들 수량을 그만큼 늘린다. 예: 100개에 10% → 110개. 하위 구성품 전부와 작업 시간에도 내려간다. BOM 줄에 Net 표시가 있으면 그 줄에서는 무시된다. [원문] — [SAP Help, Assembly Scrap](https://help.sap.com/doc/6297d7531a4d414de10000000a174cb4/1610%20002/en-US/cb95d7531a4d414de10000000a174cb4.html) (공식 문서)
- 구성품 스크랩(component scrap): BOM 줄(그 BOM에만) 또는 MRP 4 뷰(그 자재가 든 모든 BOM)에 둔다. 둘 다 있으면 BOM 줄이 우선한다. 예: 100개에 10% → 110개 투입. 조립품 스크랩이 같이 있으면 조립품 스크랩을 먼저 계산하고 구성품 스크랩을 더한다. [원문] — [SAP Help, Component Scrap](https://help.sap.com/doc/6297d7531a4d414de10000000a174cb4/1610%20002/en-US/d195d7531a4d414de10000000a174cb4.html) (공식 문서)
- 공정 스크랩(operation scrap): 특정 공정에서의 손실. 값비싼 구성품에 쓰고, BOM의 공정 스크랩이 조립품 스크랩을 덮어쓴다(Net 표시 필요). 예: 1,000개, 조립품 스크랩 10%일 때 공정 스크랩 1%와 Net 표시를 준 구성품은 스크랩이 100개가 아니라 10개. [검색요약] — [SAP Help, Operation Scrap (4.6C)](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d28fc44af11d182b40000e829fbfe/content.htm) (공식 문서. 옛 릴리스)
- 스크랩 설정은 표준원가와 생산오더 차이 분석에도 영향을 준다. [검색요약] — [SAP Community, Scrap categories and their effect in SAP PP](https://community.sap.com/t5/enterprise-resource-planning-blogs-by-members/scrap-categories-and-their-effect-in-sap-pp/bc-p/13550327) (실무자 블로그)
- 스크랩률 사례 1: 자동차 유체 시스템 부품사(TI Automotive)의 안전 중요 커넥터, 1.25% → 0.25%. [검색요약] — [RJG, TI Automotive Testimonial](https://es.rjginc.com/wp-content/uploads/2018/10/TI-Automotive-Testimonial.pdf) (벤더 홍보. 벤더 수치)
- 스크랩률 사례 2: 레저 차량 분야 주문 성형 업체(Plastech), 불량이 약 50%이던 작업들이 있었고 지금은 4% 미만. [검색요약] — [DELMIAworks 블로그, Plastech](https://blogs.solidworks.com/delmiaworks/plastech-production-process-monitoring) (벤더 홍보. 벤더 수치)
- "정밀 사출의 스크랩률은 보통 1% 미만"이라는 통계 모음 사이트의 문장. 1차 출처가 불명확하다. [검색요약] — [WifiTalents, Injection Mold Industry Statistics](https://wifitalents.com/injection-mold-industry-statistics/) (기타: 통계 모음. 신뢰도 낮음)
- 실적 집계의 함정: 시운전 타발, 불량 타발, 재작업을 실적에 넣느냐가 수량 차이의 원인이고, 교대 인계 때 빠지기도 한다. [원문] — [iyulab, 사출 성형 MES 구축](https://www.iyulab.com/industries/injection-molding/) (벤더 홍보)
- 국내 공개 데이터: KAMP 사출성형기 데이터셋은 886,227건이고 로트 단위 사출 조건과 일별 불량률의 MES 이력을 담는다. 제품별 하위 데이터셋(cn7, rg3)이 있다. [검색요약] — [KAMP 사출성형기 AI 데이터셋 분석실습 가이드북 (UNIST 사본)](https://faculty.unist.ac.kr/sunghoonlim/wp-content/uploads/sites/393/2020/10/04.-Guidebook_Molding.pdf) (공식 문서: 정부 사업 가이드북. PDF가 커서 본문을 받지 못함. 불량률 수치 미확인)

### Inferences
- 식의 차이(내 계산): 필요 100개, 손실 10%일 때 SAP 방식은 100 × 1.1 = 110개, 이 프로젝트 방식은 100 ÷ 0.9 = 111.1 → 112개(올림)다. 양품 100개를 얻으려면 수학적으로는 ÷ 수율이 맞고, SAP의 비율은 "투입 대비 손실"이 아니라 "필요량 대비 추가분"으로 정의된 값이다. 두 값을 같은 10%로 읽으면 안 된다.
- SAP는 손실을 품목(조립품), BOM 줄(구성품), 공정에 둔다. 이 프로젝트는 금형에 예상 수율을 둔다. 사출에서는 같은 품목이라도 금형 상태에 따라 수율이 다르므로 금형에 두는 것은 합리적인 단순화지만, 조립 공정의 손실(성형품을 조립하다 버리는 양)을 담을 자리가 따로 필요하다. SAP의 구성품 스크랩이 그 자리에 해당한다.
- 초기 스크랩은 수량에 비례하지 않고 셋업 한 번에 고정으로 생긴다. 비율 수율 하나로 뭉치면 작은 로트에서 손실을 적게 잡게 된다.

### Gaps
- 자동차 외장 사출 부품의 스크랩률 업계 평균이나 분포를 주는 중립적 출처(협회 통계, 학술 조사)는 찾지 못했다. 위 숫자는 모두 단일 사례이거나 벤더 수치다.
- 초기 스크랩이 몇 샷인지에 대한 문서화된 수치는 찾지 못했다.
- KAMP 데이터의 실제 일별 불량률 값은 가이드북 본문을 읽지 못해 확인하지 못했다.

---

## 6. 근무 달력: 교대 형태와 여러 날 이어지는 작업

### Takeaway
국내 자동차 사출 협력사의 채용 공고에는 주야 2교대(12시간 맞교대에 가까운 형태)가 반복해서 보이고, 해외 사례에는 24/7 가동이 나온다. 즉 밤에도 설비가 도는 것이 흔하다. ERP는 여러 날 이어지는 작업을 오더 하나에 교대별 부분 확정을 붙이거나, 계획 오더를 교대별로 쪼개는 두 방식을 모두 제공한다.

### Cited Findings
- 국내 채용 공고(자동차 부품 사출): "자동차 부품 사출(OP) 관리자 모집(주야2교대)". [검색요약] — [사람인, ㈜서영피엔아이 공고](https://www.saramin.co.kr/zf_user/jobs/relay/view?view_type=list&rec_idx=54531453) (기타: 채용 공고)
- 국내 채용 공고: 인천 남동공단 자동차 부품사의 사출 생산 공정관리자, 주/야 교대. 같은 회사의 오퍼레이터 공고에는 금형교환, 조건세팅, 사출 생산이 업무로 적혀 있다. [검색요약] — [freehire, ㈜비씨엠케이 공고](https://freehire.me/jobs/jadongca-bupum-sacul-saengsan-gongjeonggwanrija-ju-ya-gyodae-ju-bissiemkei-3witsdrx) (기타: 채용 공고)
- 국내 채용 공고: 평택의 자동차부품 사출성형 주야 2교대, 근무 시간이 월~목 08:30~20:30, 금 08:30~17:00 등으로 적혀 있다(2022~2023년 공고). [검색요약] — [인크루트, 의신정밀 공고](https://job.incruit.com/jobdb_info/jobpost.asp?job=2302020002070) (기타: 채용 공고. 원문은 글자가 깨져 재확인하지 못함)
- 해외 사례: 터키 범퍼 업체 A-Plas는 형체력 16,000~32,000kN 설비에서 "24/7 가동"을 한다고 적는다. [원문] — [KraussMaffei, A-Plas perfects bumper production](https://ahead.kraussmaffei.com/en/d/a-plas-perfects-bumper-production-with-kraussmaffei) (벤더 홍보: 고객 사례)
- 설비를 끄는 기준에 대한 경험칙: 설비가 재가동 시간의 두 배보다 오래 놀 것이면 끄는 것을 고려한다. PVC, POM 같은 수지는 배럴에 오래 두면 안 된다. [검색요약] — [Plastics Technology, Shutting Down & Starting Up an Injection Molding Machine](https://ptonline.com/articles/shutting-down-starting-up-an-injection-molding-machine) (업계 매체)
- SAP의 부분 확정(partial confirmation): 일부만 처리된 공정의 진척을 기록하며, 리드타임이 긴 공정에 특히 쓸모 있다고 적는다. 확정에 교대 칸을 두어 어느 교대가 얼마를 만들고 스크랩을 냈는지 볼 수 있다. [검색요약] — [SAP Help, Scheduling Partially Confirmed Operations](https://help.sap.com/saphelp_46c/helpdata/EN/b1/c043ae439a11d189410000e829fbbd/content.htm), [SAP Help, Confirmations in Process Orders](https://help.sap.com/doc/bd8bbf53f106b44ce10000000a174cb4/3.6/en-US/2887bf53f106b44ce10000000a174cb4.html) (공식 문서)
- SAP 반복 생산(PP-REM) 계획표의 교대 분배: 계획 오더를 교대별로 쪼개 교대마다 계획 오더 하나를 만들고 "원래 계획 오더는 없어진다". 예: 시간당 100개, 2교대 6시간·3교대 4시간, 1,000개 오더 → 600개와 400개. [원문] — [SAP Help, Distributing Planned Orders to Shifts (4.6C)](https://help.sap.com/saphelp_46c/helpdata/en/8a/a5a7404adc11d189740000e8322d00/content.htm) (공식 문서. 옛 릴리스)
- 국내 사출 MES 벤더: Shot 신호를 작업지시와 연결해 생산 수량과 진척을 쌓는다. 교대 인계에서 누락이 생긴다고 적는다. [원문] — [iyulab, 사출 성형 MES 구축](https://www.iyulab.com/industries/injection-molding/) (벤더 홍보)

### Inferences
- 이 프로젝트의 06:00~22:00 2교대는 "밤에는 설비를 세운다"는 가정이다. 국내 공고의 주야 2교대는 낮과 밤을 이어 24시간에 가깝게 도는 형태로 읽히므로, 실제와 가장 크게 다른 가정 가운데 하나다. 다만 공고 몇 건은 표본이지 분포가 아니다.
- 밤에 세우면 아침마다 예열과 초기 불량이 생긴다. 이 프로젝트가 그 비용을 0으로 두고 있다면 수율을 실제보다 좋게 잡는 셈이다.
- "작업지시는 하루 단위, 자정을 넘기지 않는다"는 SAP PP-REM의 교대별 분배와 같은 계열의 선택이다(계획 단위를 달력 구간으로 자른다). 다른 길은 오더 하나를 길게 두고 교대별 실적만 쪼개는 것이다. 이 프로젝트는 생산오더 아래에 하루 단위 작업지시를 여러 개 붙이므로, 생산오더가 "긴 오더", 작업지시가 "교대·일 단위 조각" 역할을 한다고 설명할 수 있다.
- 하루 단위로 자를 때 같은 금형이 다음 날 같은 설비에 이어지면 셋업이 0이어야 한다. 이 프로젝트의 "앞 작업과 금형이 같으면 0" 규칙이 이것을 이미 담는다.

### Gaps
- 국내 사출 공장의 교대 형태 분포(2교대/3교대/연속 가동의 비율)를 주는 통계는 찾지 못했다.
- 사출 전용 MES(HYDRA, ALS, authentig, Mattec, PlantStar)가 여러 날 작업을 오더 하나로 두는지 일별로 쪼개는지에 대한 공개 문서는 찾지 못했다.
- 대형 금형의 예열 시간 수치는 찾지 못했다.

---

## 7. 같은 품목을 두 설비에서 동시에 돌리기

### Takeaway
같은 품목을 두 설비에서 동시에 돌리려면 금형이 두 벌 있어야 한다. 예비·복제 금형이라는 개념은 고객사 금형 지침에 등장하지만, 언제 두 벌을 동시에 돌리는지를 적은 출처는 찾지 못했다. 일정 연구는 금형을 공유 자원(한 벌)으로 두는 것이 보통이다.

### Cited Findings
- 자동차 내장 부품사(Inteva)의 금형 지침: 후속 금형과 "예비 복제(back-up duplicate)" 금형의 번호는 앞 금형의 번호를 이어 붙인다. [검색요약] — [Scribd, Tooling Manual Rev G](https://es.scribd.com/document/377157043/Tooling-Manual-Rev-G) (기타: 기업 문서의 비공식 사본. 날짜와 현행 여부 불명)
- 금형이 유일할 때의 위험: 코어 마모로 금형이 고장난 자동차 고객이 원 공급사에서 대체 부품 납기 10주를 받았다. [검색요약] — [OGM, Reduction of lead-time from 10 weeks to 4](https://ogm.uk.com/?p=3972) (벤더 홍보)
- 일정 연구의 표준 가정: 금형이 여러 작업에 공유되는 제약 자원이다("shared molds", "mold-constrained"). [검색요약] — [JIMO 2026](https://www.aimspress.com/aimspress-data/jimo/2026/10/PDF/jimo-22-10-161.pdf), [IEOM Ankara 2026](https://ieomsociety.org/proceedings/ankara2026/198.pdf) (교과서·학술)

### Inferences
- 이 프로젝트의 "수주 줄 하나는 금형 하나, 두 설비로 나누지 않는다"는 금형이 한 벌뿐이라는 실무의 물리적 제약과 맞는다. CLAUDE.md의 "금형 하나가 같은 시간에 두 설비에 잡히면 안 된다"도 같은 제약이다.
- 다르게 될 수 있는 경우는 같은 품목을 만드는 금형이 두 벌 있는 고물량 품목이다. 이 프로젝트는 "쓸 수 있는 금형 × 설비"에서 한 쌍을 고르므로 금형이 두 벌이어도 하나만 쓴다. 납기가 급할 때 두 벌을 동시에 올리는 선택은 모델 밖이다.

### Gaps
- 복제 금형을 동시에 돌리는 조건(물량 기준, 완성차의 생산 능력 검증 요구)에 대한 출처는 찾지 못했다.
- 좌우 대칭 부품을 패밀리 금형 한 벌로 뽑는지 금형 두 벌로 뽑는지의 관행에 대한 출처는 찾지 못했다.

---

## 8. 사출 → 조립의 연결

### Takeaway
외장 부품은 사출 뒤에 표면 처리·도장이 끼는 경우가 있고, 사출과 다음 공정 사이의 재공은 간판·슈퍼마켓으로 관리하는 사례가 문헌에 있다. 범퍼 같은 대형 부품은 사출→도장→조립이 한 건물 안에서 이어지고 완성차 순서대로 납품한다. "사출 뒤 며칠 뒤에 조립"이라는 고정 간격을 적은 출처는 찾지 못했다.

### Cited Findings
- 범퍼 공장(A-Plas, 터키): 6축 로봇이 스프루를 떼고 화염 처리를 한 뒤 옆의 도장 설비로 넘긴다. 도장 뒤 승강기로 위층 최종 조립으로 올려 안개등·센서 같은 사양을 주문대로 붙인다. "완성차가 계획한 순서 그대로 납품한다", "완충 재고는 대체로 최소로 둔다". [원문] — [KraussMaffei, A-Plas](https://ahead.kraussmaffei.com/en/d/a-plas-perfects-bumper-production-with-kraussmaffei) (벤더 홍보: 고객 사례)
- 범퍼 페이시아·프런트엔드 모듈 조립(Magna T.E.A.M. Systems): 무인 운반 대차가 이동식 조립 라인 역할을 하고, 인근 완성차 공장에 차량 순서대로 조립·납품할 시간 창이 제한되어 있다. [검색요약] — [Modern Materials Handling, Magna's T.E.A.M. Systems](https://www.mmh.com/article/magnas_t.e.a.m._systems_automatic_guided_carts_drive_productivity) (업계 매체)
- 도장 재작업률 10~20%가 순서를 흩뜨려 순서 납품 부품을 굶긴다는 서술. [검색요약] — [iFactory, Paint Shop Resequencing](https://ifactoryapp.com/article/automotive-paint-shop-resequencing) (벤더 홍보. 완성차 도장 공장 대상이며 수치의 근거가 제시되지 않음)
- 자동차용 고분자 부품 중소기업: 간판, 평준화, 슈퍼마켓을 넣어 사출–도장 사이 재공을 56% 줄였다. [검색요약] — [Implementation of a Pull System (ResearchGate)](https://www.researchgate.net/publication/357041423_Implementation_of_a_Pull_System_-_A_Case_Study_of_a_Polymeric_Production_System_for_the_Automotive_Industry) (교과서·학술)
- 흐름 자국 같은 사출 결함은 도장 뒤에야 드러나고 그때는 비용이 두 배가 된다. [검색요약] — [KraussMaffei, A-Plas](https://ahead.kraussmaffei.com/en/d/a-plas-perfects-bumper-production-with-kraussmaffei) (벤더 홍보)

### Inferences
- 이 프로젝트의 "조립은 마지막 사출 작업지시의 다음 근무일 이후"는 사출과 조립을 날짜로 떼어 놓는 밀기(push) 방식이다. 문헌의 사례는 두 공정 사이에 재공 재고(슈퍼마켓)를 두고 조립이 당겨 쓰는 방식이어서, 조립이 "어제 만든 그 로트"를 기다리지 않고 재공 재고에서 꺼내 쓴다.
- 이 프로젝트도 성형품 재고를 먼저 보고 예약하므로, 재고가 있으면 다음 날을 기다리지 않는 길이 이미 있다. 다음 근무일 규칙은 재고가 없을 때의 보수적인 하한으로 설명할 수 있다.
- "설비는 불량을 모른다"는 이 프로젝트의 규칙은 도장 뒤에 결함이 드러난다는 서술과 맞는다. 불량이 발견되는 시점이 만든 시점보다 늦다는 것이 양품 부족 → 작업지시 추가의 현실적 원인이 된다.

### Gaps
- 사출품을 조립 전에 식히거나 치수 안정을 기다리는 시간의 문서화된 수치는 찾지 못했다(수지별 성형 수축 안정 시간 등).
- 몰딩·커버 같은 소형 외장 부품의 사출–조립 사이 재공 일수에 대한 출처는 찾지 못했다. 위 사례는 대부분 범퍼다.
- 국내 협력사의 사출–조립 연결 방식에 대한 출처는 찾지 못했다.

---

## 9. 추적 자산으로서의 금형

### Takeaway
금형은 타수(shot count)로 수명과 보전 주기를 관리하는 자산이고, 국내외 MES가 Shot 신호로 누적 타수를 자동 집계한다. 주기 숫자는 출처마다 다르고 모두 벤더·블로그 수준이다. "타수가 쌓이면 수율이 얼마나 떨어지는가"를 정량으로 보여 주는 출처는 찾지 못했다.

### Cited Findings
- SPI 금형 등급별 기대 수명: Class 101은 100만 사이클 초과, 102는 50만~100만, 103은 50만 미만, 104는 10만 미만. [검색요약] — [Xometry, Plastic Injection Molding Lifespan](https://www.xometry.com/resources/injection-molding/plastic-injection-molding-lifespan/) (벤더 홍보. 등급 자체는 업계 표준 분류이나 여기서는 2차 출처)
- 유리섬유 충전재나 PVC 같은 마모성·부식성 원료는 금형 수명을 30~60% 줄인다. [검색요약] — [ZetarMold, Injection Mold Lifespan](https://zetarmold.com/tr/injection-mold-lifespan/) (벤더 홍보. 벤더 수치)
- 타수 기준 보전 단계의 예: 50,000 / 150,000 / 300,000 샷, 가벼운 작업은 10,000~25,000 샷마다. 원료와 용도에 따라 조정하는 기준선이라고 밝힌다. CMMS를 설비 제어기나 PLC에 이어 실제 타수로 점검을 띄울 수 있다. [검색요약] — [MaintainX, Injection Mold Maintenance Checklist](https://www.getmaintainx.com/blog/injection-mold-maintenance-checklist) (벤더 홍보)
- 세척 주기의 예: 대량 금형은 50,000~100,000 샷마다, 정밀 금형은 25,000 샷. [검색요약] — [ZetarMold](https://zetarmold.com/?p=53221) (벤더 홍보. 벤더 수치)
- 최대 타수를 경험으로 정하고 고쳐 가는 사례: 48캐비티 금형의 한도를 250,000 사이클로 시작해 가동마다 100,000씩 늘려 보니 세척 없이 1,500,000 사이클까지 돌 수 있었다. [검색요약] — [Plastics Technology, How to Determine Maximum Mold Cycle Counts](https://ptonline.com/articles/how-to-determine-maximum-mold-cycle-counts) (업계 매체. 단일 사례)
- 금형 상태가 품질에 주는 영향: 갇힌 가스의 잔여물이 며칠 만에 벤트를 막아 금형 보전을 위해 세워야 했다. 진공 벤팅을 넣은 뒤 불량률이 44%에서 0으로 줄었다는 사례와 보전 주기가 2~3배 늘었다는 사례가 있다. [검색요약] — [Plastics Technology, Vacuum Venting Keeps Molds Running Longer](https://ptonline.com/articles/vacuum-venting-keeps-molds-running-longer) (업계 매체에 실린 벤더 연계 사례. 벤더 수치)
- 국내 사출 MES 벤더: "어느 금형이 몇 타를 쳤는지, 마지막 수리가 언제였는지가 담당자 머릿속과 수첩에 있습니다", "Shot 신호 하나만 연결해도 금형별 누적 타수와 예방 수리 시점이 잡힙니다". [원문] — [iyulab, 사출 성형 MES 구축](https://www.iyulab.com/industries/injection-molding/) (벤더 홍보)
- 국내 금형 관리 서비스·특허: 금형의 위치, 타수, 품질, 보전을 자산 단위로 관리하고, 금형을 설비에 장착할 때 사출 조건 데이터를 저장하며 수리·이동 이력을 QR로 조회한다. [검색요약] — [다가치스토리, 금형관리](http://www.cochain.net/service/mim.html) (벤더 홍보), [KR101520736B1 금형 관리 시스템](https://patents.google.com/patent/KR101520736B1/ko) (기타: 특허)

### Inferences
- "금형 수율이 쓸수록 떨어진다"는 시나리오는 방향으로는 근거가 있다(벤트 막힘, 파팅 라인 마모 → 가스 자국, 버). 다만 출처가 묘사하는 모양은 단조 감소가 아니라 톱니형이다: 세척·보전 사이에 나빠지다가 보전하면 회복하고, 긴 수명에 걸친 마모는 그보다 훨씬 느리다. 시나리오를 만든다면 "마지막 보전 이후 타수"와 "누적 타수" 두 변수를 나누는 것이 출처와 맞다.
- 이 프로젝트에서 누적 타수는 사이클 로그에서 금형별로 세면 나온다(사이클 수 = 타수, 생산 수량 = 타수 × 캐비티 수). 금형이 독립 엔티티라는 기존 규칙과 그대로 이어진다.
- 금형 보전은 금형을 쓸 수 없는 시간을 만든다. "쓸 수 있는 금형"을 고르는 계획 규칙에 보전 중 상태가 들어가야 실제와 맞는다.

### Gaps
- 타수와 불량률의 관계를 수치로 보여 주는 통제된 연구나 공개 데이터는 찾지 못했다. 열화 곡선의 모양과 크기는 가정으로 둘 수밖에 없다.
- 자동차 외장 부품 금형의 일반적인 등급(SPI 101/102 등)과 계약 수명 타수에 대한 출처는 찾지 못했다.
- 한국금형공업협동조합, 스마트제조혁신추진단의 사출 구축 사례 원문은 검색에서 나오지 않았다.

---

## 프로젝트 규칙별 대조표

| 프로젝트 규칙 | 실무에서는 어떻게 하는가 | 이 프로젝트의 단순화와 다른 점 | 근거 출처 |
| --- | --- | --- | --- |
| 금형과 설비를 함께 고른다. 쓸 수 있는 금형 × 올릴 수 있는 설비 가운데 가장 빨리 비는 쌍, 동점은 셋업 없음 → 수율 높음 → 사이클 짧음 | 호환은 타이바 간격, 플래튼, 금형 두께, 스트로크, 형체력, 샷 크기(용량의 20~80%)를 모두 통과해야 한다. 연구는 금형 제약이 있는 병렬 설비 문제로 풀고 셋업을 설비와 금형 쌍에 둔다. 현장은 같은 금형·원료·색을 묶어 돌린다 | 호환 목록을 관계 테이블로 두는 것은 같다. 다른 점은 (1) 납기·우선순위가 아니라 "빨리 비는 쌍"이 1순위, (2) 셋업을 피하려고 기다리는 묶기가 없음, (3) 금형 보전 중 상태가 없음 | [AIM Institute](https://aim.institute/mold-vs-machine/), [Plastics Machinery Manufacturing](https://www.plasticsmachinerymanufacturing.com/injection-molding/article/21151087/a-guide-to-sizing-injection-molding-machines), [RJG](https://rjginc.com/clamp-tonnage-more-is-better-right/), [IEOM 2026](https://ieomsociety.org/proceedings/ankara2026/198.pdf), [arXiv:2409.00771](https://arxiv.org/abs/2409.00771) |
| 지시 수량 = 필요 수량 ÷ 예상 수율(올림) → 캐비티 수의 배수로 올림 | SAP는 필요량 × (1 + 스크랩 비율)로 더하고, 손실을 조립품·구성품·공정 세 군데에 둔다. 로트는 올림값(포장 단위), 최소·최대 로트로 다시 올린다. 캐비티 수만큼 나오는 것은 물리적 제약이다 | 캐비티 배수 올림은 실제와 같다. 다른 점은 (1) ÷ 수율과 × (1+p)는 같은 10%에서 112개와 110개로 갈린다, (2) 포장 단위·최소 가동량 올림이 없음, (3) 초기 스크랩 같은 고정 손실이 비율에 묻힘, (4) 조립 손실을 둘 자리가 따로 필요 | [SAP Assembly Scrap](https://help.sap.com/doc/6297d7531a4d414de10000000a174cb4/1610%20002/en-US/cb95d7531a4d414de10000000a174cb4.html), [SAP Component Scrap](https://help.sap.com/doc/6297d7531a4d414de10000000a174cb4/1610%20002/en-US/d195d7531a4d414de10000000a174cb4.html), [SAP Rounding Profile](https://help.sap.com/SAPHelp_46c/helpdata/EN/f4/7d28c844af11d182b40000e829fbfe/content.htm), [AllAboutLean](https://www.allaboutlean.com/lot-size-part-2/) |
| 금형 교체는 앞 작업과 금형이 다르면 고정 60분, 같으면 0 | 문서에 나온 값은 16분(잘 준비된 대형 자동차 설비, 단일 사례), 평균 2시간(1,200톤 주문 성형, 단일 사례), 수작업 60~120분과 2~8시간(벤더 수치). 교체는 금형 탈착, 냉각·유압 연결, 예열, 원료·색 교체와 퍼지, 초품 승인, 초기 스크랩으로 이뤄진다 | 60분은 범위 안의 값이다. 다른 점은 (1) 금형 크기·톤수에 따라 달라지지 않음, (2) 색상·원료 교체가 없고 순서 의존성이 없음, (3) 초기 스크랩이 수량 손실로 잡히지 않음 | [PT, Secrets of Quick Changeover](https://ptonline.com/articles/secrets-of-quick-part-to-part-changeover-times), [Plastics Today, Fast Mold Changes](https://www.plasticstoday.com/injection-molding/fast-mold-changes-slash-downtime-in-injection-molding), [KingHou](https://www.kinghou.net/smed-injection-molding-cut-mold-change-time/), [KCI 2018](https://www.kci.go.kr/kciportal/ci/sereArticleSearch/ciSereArtiView.kci?sereArticleSearchBean.artiId=ART002393183) |
| 2교대 06:00~22:00(하루 16시간), 작업지시는 자정을 넘기지 않는다 | 국내 자동차 사출 협력사 공고에는 주야 2교대가 반복해서 보이고(낮·밤 연속), 해외 범퍼 공장은 24/7을 말한다. ERP는 긴 오더에 교대별 부분 확정을 붙이거나 계획 오더를 교대별로 쪼갠다 | 가장 큰 차이는 밤에 설비를 세운다는 가정이다. 아침 재가동의 예열과 초기 불량이 빠져 있다. 하루 단위로 자르는 것 자체는 SAP PP-REM의 교대 분배와 같은 계열이고, 생산오더가 긴 오더 구실을 한다 | [사람인 공고](https://www.saramin.co.kr/zf_user/jobs/relay/view?view_type=list&rec_idx=54531453), [비씨엠케이 공고](https://freehire.me/jobs/jadongca-bupum-sacul-saengsan-gongjeonggwanrija-ju-ya-gyodae-ju-bissiemkei-3witsdrx), [KraussMaffei A-Plas](https://ahead.kraussmaffei.com/en/d/a-plas-perfects-bumper-production-with-kraussmaffei), [SAP Distributing Planned Orders to Shifts](https://help.sap.com/saphelp_46c/helpdata/en/8a/a5a7404adc11d189740000e8322d00/content.htm) |
| 수주 줄 하나는 금형 하나를 쓴다. 한 품목을 두 설비로 나누지 않는다 | 금형이 한 벌이면 물리적으로 나눌 수 없다. 예비·복제 금형은 고객사 금형 지침에 나오지만 동시 가동 조건을 적은 출처는 찾지 못했다. 연구는 금형을 공유 자원 한 벌로 둔다 | 금형이 한 벌인 품목에서는 실제와 같다. 금형이 두 벌인 고물량 품목에서 납기가 급할 때 동시에 올리는 선택이 없다 | [Tooling Manual Rev G (Scribd)](https://es.scribd.com/document/377157043/Tooling-Manual-Rev-G), [JIMO 2026](https://www.aimspress.com/aimspress-data/jimo/2026/10/PDF/jimo-22-10-161.pdf) |
| 조립 작업지시는 그 성형품의 마지막 사출 작업지시 다음 근무일 이후에 시작한다 | 사례 문헌은 사출과 다음 공정(도장·조립) 사이에 간판·슈퍼마켓 재공을 두고 당겨 쓴다. 범퍼는 사출→화염 처리→도장→조립이 이어지고 완성차 순서대로 납품한다. 고정 간격(며칠)을 적은 출처는 없다 | 날짜로 떼어 놓는 밀기 방식이다. 성형품 재고 예약이 있어 재고가 있을 때는 당겨 쓰기와 비슷해진다. 도장 같은 중간 공정과 식힘 시간은 없다 | [KraussMaffei A-Plas](https://ahead.kraussmaffei.com/en/d/a-plas-perfects-bumper-production-with-kraussmaffei), [Pull System 사례 연구](https://www.researchgate.net/publication/357041423_Implementation_of_a_Pull_System_-_A_Case_Study_of_a_Polymeric_Production_System_for_the_Automotive_Industry), [MMH, Magna](https://www.mmh.com/article/magnas_t.e.a.m._systems_automatic_guided_carts_drive_productivity) |
| 완제품과 성형품 재고를 먼저 보고 예약한 뒤 모자라는 만큼 만든다 | MRP의 순소요 계산(재고와 예정 입고를 먼저 뺀다)과 같은 원리다. 자동차 협력사 문헌에는 재고 보충형(간판, 평준화)이 더 자주 보이고, 한국 중소기업이 15~20일분 이상을 쌓는다는 기자의 서술이 있다 | 원리는 같다. 다른 점은 수주 줄에 맞춘 주문 생산에 가깝고, 안전 재고나 보충 로트로 미리 만들어 두는 흐름이 없다는 것이다. 순소요 계산 자체를 다룬 SAP 문서는 이번 조사에서 따로 확인하지 않았다 | [Pull System 사례 연구](https://www.researchgate.net/publication/357041423_Implementation_of_a_Pull_System_-_A_Case_Study_of_a_Polymeric_Production_System_for_the_Automotive_Industry), [한국경제](https://www.hankyung.com/article/2025030677401), [SAE 2003-01-3525](https://saemobilus.sae.org/content/2003-01-3525/) |
