# ontology

공장의 개념과 구성 요소 사이의 약속을 한 곳에 모은 폴더입니다. core, agent, simulator, web이 모두 여기를 따릅니다. 어느 한 파트의 것이 아니라서 저장소 루트에 둡니다.

| 파일 | 내용 |
| --- | --- |
| [ontology.yaml](ontology.yaml) | 객체, 관계, 행위. 그리고 각 객체가 테이블, API, MCP 도구, MQTT 토픽, SSE 이벤트에서 어떤 이름으로 나타나는지 |
| [contracts.md](contracts.md) | 구성 요소들이 주고받는 것의 목록: MQTT 토픽과 대기열, MCP 도구, API, SSE 이벤트 |
| [check_consistency.py](check_consistency.py) | ERD, 온톨로지, 계약 문서가 서로 같은지 검사 |

메시지와 API의 정확한 형식(JSON Schema, AsyncAPI, OpenAPI)은 각 파트를 개발할 때 `schemas/`에 추가합니다.

## 왜 온톨로지인가

작업지시 같은 개념 하나가 계층마다 다른 모양으로 존재합니다.

| 계층 | 작업지시의 모습 |
| --- | --- |
| DB | `work_order` 테이블 |
| core | `GET /api/mes/work-orders` |
| agent | `list_work_orders`, `preview_work_order_change`, `propose_work_order_change` 도구 |
| simulator | `factory/{설비}/order` 토픽으로 받는 지시 |
| web | `work-order.updated`, `work-order.progress` 이벤트 |

온톨로지는 이 다섯 가지가 같은 개념이라는 것을 한 곳에 적습니다. 이름이 계층마다 어긋나는 것을 막고, 하나를 바꿀 때 함께 고쳐야 할 곳을 알려 줍니다.

## 쓰임

- **용어의 기준**: 용어집(`docs/domain/glossary.md`), ERD(`docs/design/erd.dbml`)와 같은 객체 목록을 씁니다.
- **에이전트의 원본**: 에이전트의 시스템 프롬프트와 MCP 도구 설명이 이 파일의 이름과 설명을 따릅니다.
- **회귀 게이트의 지도**: 계약이 바뀌었을 때 어느 파트의 테스트를 돌려야 하는지를 여기서 찾습니다.

## 고치는 절차

객체나 계약을 추가하거나 바꿀 때는 이 순서를 지키고 한 커밋에 담습니다. 자세한 절차는 `.claude/skills/contract-change`에 있습니다.

1. `ontology.yaml`과 `contracts.md`를 고칩니다. 테이블이 바뀌면 `docs/design/erd.dbml`도 고칩니다.
2. 양쪽 구현을 고칩니다.
3. 검사를 돌립니다.

```bash
uv run --no-project --with pyyaml python -I ontology/check_consistency.py .
```

커밋의 파트는 `contract`입니다.

## 규칙

- 모든 ERD 테이블은 정확히 한 객체에 속합니다.
- `status: planned`인 객체는 아직 테이블이 없고, 적힌 단계에서 추가합니다.
- 객체 이름과 관계 이름은 영어, 설명은 한국어입니다. 코드와 도구 이름이 객체 이름을 그대로 씁니다.
