---
title: 온톨로지
nav_order: 4
permalink: /ontology/
---

# 온톨로지

작업지시 같은 개념 하나는 DB의 테이블, core의 API, 에이전트의 도구, 설비와 주고받는 메시지, 화면으로 가는 이벤트에 각각 다른 이름으로 나타납니다. 온톨로지는 그 대응을 한곳에 적어 둔 파일입니다.

- 점은 객체, 선은 관계입니다. 점을 누르면 그 객체가 계층마다 무엇으로 구현되는지 보입니다.
- 계층 단추를 누르면 그 계층에 구현이 있는 객체만 남습니다.
- 점선으로 그린 객체는 아직 만들지 않은 것입니다. 해당 단계에서 추가합니다.

이 그림은 사람이 그린 것이 아닙니다. 저장소의 `ontology/ontology.yaml`에서 자동으로 만들어지며, 정합성 검사가 이 파일과 ERD, 계약 문서가 서로 같은지 확인합니다.

<div class="onto">
  <div class="onto-toolbar" id="onto-toolbar"></div>
  <div class="onto-body">
    <div id="onto-graph" class="onto-graph"></div>
    <aside id="onto-detail" class="onto-detail">
      <p class="onto-hint">객체를 눌러 보세요.</p>
    </aside>
  </div>
  <p class="onto-meta" id="onto-meta"></p>
</div>

## 행위

객체에 대해 할 수 있는 일입니다. 누가 할 수 있는지와 승인이 필요한지를 함께 적습니다.

<div id="onto-actions"></div>

## 메시지

설비와 core가 MQTT로 주고받는 것입니다.

<div id="onto-messages"></div>

<script src="https://cdnjs.cloudflare.com/ajax/libs/cytoscape/3.35.0/cytoscape.min.js"></script>
<script>window.ONTOLOGY_URL = "{{ site.baseurl }}/assets/data/ontology.json";</script>
<script src="{{ site.baseurl }}/assets/js/ontology-graph.js"></script>
