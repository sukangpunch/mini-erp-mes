---
description: simulator의 숫자 파일(factory.yaml, behavior.yaml)을 고칠 때의 규칙
paths:
  - "data/**"
---

# 숫자 파일

| 파일 | 원본 | 고칠 때 |
| --- | --- | --- |
| `factory.yaml` | `docs/domain/master-data.md` | 원본 문서를 먼저 고치고 따라 고친다. 같은지는 `tests/core/test_master.py`가 본다 |
| `behavior.yaml` | 이 파일. 근거는 `docs/data/data-reference-kamp.md`와 `docs/plan/simulator-design.md` | 아래 순서를 따른다 |

## behavior.yaml의 숫자를 바꾸는 순서

1. 숫자마다 바로 위에 근거를 주석으로 적는다. KAMP에서 온 값이면 어느 데이터(A, B)의 무엇인지, 근거가 없으면 줄 끝에 `(기본값)`을 붙인다. 사용자가 정한 숫자(계측값 10초마다, 무작위 사건 하루 1~2건)는 `(날짜에 사용자가 정함)`을 붙이고 바꾸기 전에 묻는다.
2. `tests/core/test_statistics.py`에서 그 숫자를 세는 시험의 범위를 새 근거에서 다시 잡는다.
3. 전체 시험을 돌린다.
4. 표본의 숫자가 바뀌었으면 그 숫자를 적은 검증 기록(`docs/records/verification/`)을 새로 쓰거나, 같은 작업 안이면 고친다.

## 알아 둘 것

- 두 파일의 내용이 지문(`Factory.fingerprint`)이 된다. 주석 한 글자만 바꿔도 지문이 바뀌어, 그 전에 저장한 이어 갈 상태는 되살아나지 않는다. 일부러 그렇게 했다. 다른 숫자로 이어 돌면 과거와 지금이 다른 공장이 된다.
- 숫자를 바꾸면 같은 시드의 결과가 바뀐다. 이미 만든 과거 데이터와 정답지는 새 숫자로 다시 만들어야 맞는다.
- 반복되는 공정값은 YAML 앵커(`&`, `*`)로 쓴다. 금형 하나만 다르게 하려면 앵커를 풀고 그 금형에만 적는다.
