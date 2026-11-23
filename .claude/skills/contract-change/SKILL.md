---
name: contract-change
description: 계층 사이의 계약(DB 테이블, API, MCP 도구, MQTT 메시지, SSE 이벤트)이나 온톨로지 객체를 추가·변경할 때 따르는 절차. 한쪽만 고쳐서 계층이 어긋나는 것을 막는다.
---

# 계약 변경 절차

계약을 바꾸는 작업은 아래 순서를 지키고, 전부 한 커밋에 담는다.

1. **온톨로지와 계약 문서부터 고친다.** `ontology/ontology.yaml`에서 해당 객체, 관계, 행위를 추가하거나 수정하고, `ontology/contracts.md`의 목록도 맞춘다. 테이블이 바뀌면 `docs/design/erd.dbml`도 고친다. 새 용어는 `docs/`의 용어집에도 넣는다.
2. **영향받는 계층을 나열한다.** 온톨로지의 매핑(table, api, mcp_tool, events)을 보고 고쳐야 할 곳을 사용자에게 먼저 보여준다.

   | 바뀌는 것 | 같이 고칠 곳 |
   | --- | --- |
   | 테이블, 컬럼 | `core/`의 Flyway 마이그레이션(`src/main/resources/db/migration/`), MyBatis 매퍼와 DTO |
   | API | `core/` 컨트롤러, OpenAPI, `web/` 호출부와 타입 |
   | MCP 도구 | `core/` 도구 정의와 권한·승인 구분, `agent/` 프롬프트와 평가셋의 기대 도구 |
   | MQTT 메시지 | `simulator/` 발행부, `core/` 수집기, 메시지 스키마 |
   | SSE 이벤트 | `core/` 발행부, `web/` 구독부, 이벤트 스키마 |

3. **변경 도구를 추가하면** 승인 필요 여부를 정하고, 승인 준수 속성 테스트의 대상에 포함한다.
4. **양쪽을 구현한다.** 발행하는 쪽과 받는 쪽을 같이 고친다.
5. **검사한다.** 정합성 검사를 돌리고(`uv run --no-project --with pyyaml python -I ontology/check_consistency.py .`) 영향받은 계층의 테스트를 실행한다.
6. 온톨로지, 계약 파일, 양쪽 구현을 한 커밋으로 묶는다.

DB 스키마 변경과 변경 도구 추가는 구현 전에 사용자 확인을 받는다.
