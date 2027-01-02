# 문서 검색 평가

core의 문서 검색(MCP 도구 `search_documents`)이 질문에 맞는 절을 가져오는지 재는 곳입니다. 에이전트의 답이 아니라 검색만 잽니다. 에이전트의 평가셋은 조각 4에서 `agent/`에 따로 둡니다.

| 파일 | 무엇 |
| --- | --- |
| `questions.yaml` | 연습용 정답지 28문항. 고치고 다시 재는 데 씁니다. 칸의 뜻은 파일 머리에 있습니다 |
| `heldout.yaml` | 시험용 정답지 100문항. 점수만 보고 고르는 데 쓰지 않습니다(아래 "연습용과 시험용") |
| `candidates/` | 정답지를 고를 때 본 후보. `eval-questions` 스킬이 만들고, 고른 근거로 남깁니다 |
| `evaluate.py` | 정답지로 검색을 재는 스크립트 |
| `results/` | 잴 때마다 하나씩 쌓이는 결과 원본(JSON) |

지표, 하한, 문항 구성, 쌍둥이 규칙은 `docs/plan/agent-slice-3b.md`의 "평가에서 정한 것"에 있습니다.

## 개선 한 바퀴

```
① 무엇을 잴지 정함   docs/plan/agent-slice-3b.md
② 시험지를 만듦       questions.yaml (eval-questions 스킬로 후보 → 사람이 고름)
③ 기준선을 잼         evaluate.py --label baseline
④ 숫자와 틀린 이유    docs/records/evaluation/YYYY-MM-DD-document-search-baseline.md
⑤ 다음 길을 고름      한 번에 하나만. 계획 문서에 적음
⑥ 고친 뒤 다시 잼     evaluate.py --label {길 이름} --compare results/{이전 결과}.json
⑦ 전후를 적음         ④의 기록 맨 위 "개선 이력" 표에 한 줄, 그 시도는 따로 한 파일
                      (docs/records/evaluation/YYYY-MM-DD-document-search-{길}.md, 파일 하나에 실험 하나)
⑧ 하한을 넘으면 최종 목표를 정함
```

- 한 번에 한 가지만 바꿉니다. 둘을 같이 넣으면 무엇이 효과를 냈는지 모릅니다.
- 정답지는 기준선과 같은 판으로 잽니다. 결과 파일에는 정답지의 지문(`questions_fingerprint`)이 적히고, `--compare`는 지문이 다르면 견주지 않고 멈춥니다. 문항을 고쳤으면 기준선부터 다시 잽니다.
- 원문(`core/documents/`)이나 자르는 방식을 바꾸면 정답지의 절 이름이 맞는지 다시 봅니다.

## 연습용과 시험용

같은 문항으로 고르고 재면 그 문항에 맞춰져 점수가 부풉니다. 그래서 정답지를 둘로 나눕니다(#225).

| | 연습용 `questions.yaml` | 시험용 `heldout.yaml` |
| --- | --- | --- |
| 문항 | 28 (답이 있는 25) | 100 (답이 있는 86) |
| 쓰는 곳 | 흉내 실험, 틀린 문항 보기, 다음 길 고르기 | 조각을 끝낼 때와 Hit@5 0.8을 선언할 때만 |
| 보는 것 | 문항별 순위까지 | 전체와 묶음별 점수만 |
| 고치는 것 | 필요하면 | 정답이 틀린 경우만 |

(위 표의 시험용 규칙은 2027-01-02에 사용자가 정함)

시험용은 `--heldout`으로 잽니다. 문항별 순위와 거리는 화면에도 결과 파일에도 남지 않고, 결과 파일 이름 앞에 `heldout-`이 붙습니다. 기준선과 이력은 `docs/records/evaluation/2027-01-02-document-search-heldout-baseline.md`에 있습니다.

## 돌리는 법

core, Oracle, 임베딩 서버가 떠 있고 원문이 넣어져 있어야 합니다(`core/db/document-sources/send_documents.py`).

```bash
# 로그인은 사람 계정. 환경 변수가 없으면 묻는다. 비밀번호와 토큰은 찍지 않는다
export MINIERP_LOGIN_ID=... MINIERP_PASSWORD=...
uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . --label baseline
uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . --label collapse \
  --compare core/db/document-eval/results/2026-12-29-2217-baseline.json
# 시험용 (점수만)
uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . --heldout --label reranker \
  --compare core/db/document-eval/results/2027-01-02-2303-heldout-field-words-core.json
```

사람 로그인 → 에이전트용 토큰 → `/mcp`의 `search_documents`(limit 10)를 문항마다 한 번 부릅니다. 에이전트가 쓰는 길 그대로입니다. 검색은 같은 입력에 같은 결과를 내므로 한 번 재면 됩니다(2026-12-29에 두 번 재서 같음을 확인).
