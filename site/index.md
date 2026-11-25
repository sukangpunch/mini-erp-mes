---
title: 홈
layout: home
nav_order: 1
---

# mini-erp-mes

가상의 자동차 외장 플라스틱 부품 협력사를 대상으로 한 미니 ERP/MES와 운영 에이전트입니다. 사출성형으로 성형품을 만들고 조립해서 출하하는 공장을 다룹니다. 혼자 개발하는 프로젝트입니다.
{: .fs-5 .fw-300 }

{: .note }
모든 데이터는 시뮬레이터가 만든 생성 데이터입니다. 실제 공장의 데이터가 아닙니다.

## 무엇을 하는가

1. 고객의 주문을 받아, 재고를 먼저 보고 모자란 만큼만 생산을 계획합니다.
2. 설비 20대가 사이클마다 보내는 메시지를 받아 생산실적과 재고로 만듭니다.
3. 운영 에이전트가 "어제 3호기 불량이 왜 늘었나"에 답하고, 작업지시의 일정 변경을 제안합니다. 변경은 사람이 승인해야 실행됩니다.

## 어디부터 읽나

| 알고 싶은 것 | 쪽 |
| --- | --- |
| 공장에서 무슨 일이 어떤 순서로 일어나는가 | [공장 흐름]({{ site.baseurl }}/domain/factory-flow/) |
| 같은 개념이 DB, API, 에이전트의 도구, 설비 메시지에서 각각 무엇인가 | [온톨로지]({{ site.baseurl }}/ontology/) |
| 구성 요소들이 무엇을 주고받는가 | [계층 사이 계약]({{ site.baseurl }}/contracts/) |
| 테이블이 왜 그렇게 생겼는가 | [데이터 모델]({{ site.baseurl }}/data-model/) |
| 지금 어디까지 만들었는가 | [진행 상황]({{ site.baseurl }}/progress/) |

## 구성

```mermaid
flowchart LR
    sim[시뮬레이터<br>설비 20대] -- MQTT --> mq[(RabbitMQ)]
    mq -- AMQP 대기열 --> core[core<br>Kotlin, Spring, MyBatis]
    core --- db[(Oracle)]
    core -- SSE --> web[화면<br>React, Canvas]
    agent[운영 에이전트<br>Python, LangGraph] -- MCP 도구 --> core
    web -- 대화 --> agent
```

에이전트는 DB에 직접 닿지 않고 core의 도구만 부릅니다. 화면은 core가 흘려보내는 것만 그립니다.
