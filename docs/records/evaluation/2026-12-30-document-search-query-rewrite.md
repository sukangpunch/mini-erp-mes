# 문서 검색 흉내: LLM이 질문을 검색어로 다듬기

#218의 정답지로 잰 문서 검색 개선 시도 하나의 기록입니다. 기준선, 개선 이력 표, 결론은 [기준선 기록](2026-12-29-document-search-baseline.md)에 있습니다.

에이전트가 `search_documents`를 부를 때 하는 일만 떼어 쟀습니다. 로컬 Qwen(`Qwen3.8-27B-4bit`, 온도 0, 생각 끔)에 도구 설명과 문서 용어만 주고, 28문항을 검색어 한 줄로 다듬게 했습니다. 현장 말 사전과 원문은 주지 않았습니다(`experiments/rewrite_queries.py`). 바꾼 것은 질문의 글뿐이고, 조건, 정답지, 검색 경로(MCP)는 같습니다.

```bash
uv run --no-project --with pyyaml python -I core/db/document-eval/experiments/rewrite_queries.py .
uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . --label rewrite-qwen \
  --queries core/db/document-eval/results/2026-12-30-0025-rewrite-Qwen3.8-27B-4bit.yaml \
  --compare core/db/document-eval/results/2026-12-29-2217-baseline.json
```

| 지표 | 기준선 | 다듬은 검색어 |
| --- | --- | --- |
| Hit@5 | 0.40 | **0.40** |
| MRR@10 | 0.346 | 0.370 |
| Recall@5 | 0.38 | 0.34 |

| 바뀐 문항 | 순위 | 무엇이 일어났나 |
| --- | --- | --- |
| Q15 버 조치 | 10 밖 → 1 | "사출성형 버 불량 원인 분석 형체력 사출압력 조정 기준" |
| Q20 4M 신고 | 10 밖 → 4 | "4M 변경 통지 하도급" |
| Q22 히케 | 10 밖 → 2 | "사출성형 히케 보압 불량 조치" |
| Q13, Q14 품목별 성형 조건, 첫 제품 검사 | 4 → 7 | 품목 이름만 남은 짧은 검색어가 되어 같은 품목의 다른 절과 쌍둥이 문서가 앞을 채움 |
| Q16 은줄 | 1 → 10 밖 | "하얗게 반짝이는 가는 줄"을 "하이라이트 불량"으로 잘못 바꿈 |

- 세 문항이 오르고 세 문항이 내려 Hit@5는 그대로입니다. 다듬기는 LLM이 용어를 아느냐에 달려 있고, 틀리게 바꾸면 날것 질문보다 나쁩니다.
- [원인 찾기](2026-12-29-document-search-cause.md)에서 손으로 고쳐 쓴 질문이 크게 올랐던 것은 고쳐 쓴 사람(Claude)이 원문의 낱말을 알고 있었기 때문으로 봅니다. 원문을 모르는 LLM의 다듬기는 그만큼 오르지 않습니다.
