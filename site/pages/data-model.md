---
title: 데이터 모델
nav_order: 3
has_children: true
permalink: /data-model/
---

# 데이터 모델

테이블은 {{ site.data.generated.erd.tables }}개이고 네 묶음입니다. DB는 Oracle 하나만 씁니다.

| 묶음 | 테이블 | 내용 |
| --- | --- | --- |
| 기준정보 | {{ site.data.generated.erd.groups.master }} | 품목, BOM, 라인, 설비, 금형, 교대, 달력, 고객, 공급사, 불량 유형 |
| 수주와 계획 | {{ site.data.generated.erd.groups.sales_and_planning }} | 수주, 수주 줄, 재고 예약, 생산오더, 작업지시 |
| 생산 실행 | {{ site.data.generated.erd.groups.execution }} | 설비 상태, 사이클 로그, 계측값 1분 요약, 불량 기록, 생산실적 |
| 자재와 재고 | {{ site.data.generated.erd.groups.material_and_stock }} | 자재 주문, 자재 LOT, 자재 투입, 현재고, 재고 이동, 출하 |

[![논리 ERD]({{ site.baseurl }}/assets/img/erd.svg)]({{ site.baseurl }}/assets/img/erd.svg)

그림을 누르면 크게 볼 수 있습니다.

## 먼저 알아 둘 것

- **사이클 로그와 생산실적은 다른 테이블입니다.** 사이클 로그는 설비가 찍어 낼 때마다 쌓이는 원본이고(수백만 줄), 생산실적은 거기서 다시 계산한 집계입니다. 재고에는 생산실적만 반영합니다.
- **사이클 수와 생산 수량은 다릅니다.** 생산 수량은 사이클 수에 금형의 캐비티 수를 곱한 것입니다.
- **설비는 불량을 모릅니다.** 사이클 로그에는 공정값만 있고, 불량은 검사 결과로 따로 적습니다.
- **사이클 로그는 하루 단위로 나뉩니다.** `occurred_at` 기준 인터벌 파티션이고, 중복은 (설비, 사이클 순번)으로 막습니다.
- **재고는 이동 이력과 현재고를 둘 다 둡니다.** 이동을 쓸 때 현재고를 같은 트랜잭션에서 고칩니다.

테이블마다 왜 그렇게 정했는지는 "ERD 설계 이유"에 있습니다.
