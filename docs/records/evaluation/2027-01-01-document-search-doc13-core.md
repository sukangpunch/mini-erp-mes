# 문서 검색에 넣음: 조건이 없으면 법령을 빼기 (DOC-13)

#218의 정답지로 잰 문서 검색 개선 시도 하나의 기록입니다(#220). 기준선, 개선 이력 표, 결론은 [기준선 기록](2026-12-29-document-search-baseline.md)에 있습니다.

[정답지 다시 보기](2027-01-01-document-search-gold-review.md)에서 DOC-13을 켠 흉내가 고친 정답지로 0.52였습니다. 조각 나눔의 첫 조각으로 이것을 core에 넣고 진짜 core로 다시 쟀습니다.

## 바꾼 것

- `DocumentMapper.xml`의 `findNearestChunks`: 종류(`documentType`)를 주면 그 종류만, 주지 않으면 `document_type != 'LAW'`로 사내 문서만 찾습니다.
- `search_documents`의 설명, `ontology/contracts.md`, 에이전트 프롬프트에 "법령은 documentType에 LAW를 줄 때만 나온다"를 적었습니다. 무엇을 보고 LAW를 줄지(DOC-14의 두 경우)도 로컬 리뷰의 지적으로 프롬프트에 넣었습니다. 에이전트의 LLM이 그 기준을 따르는지는 진짜 LLM으로 재지 않았고, 에이전트 조각에서 잽니다.
- 테스트: `DocumentMapperTest`와 `DocumentToolsTest`에 "종류를 주지 않으면 법령은 나오지 않는다"를 더하고, 법령이 섞여 나오던 기대를 고쳤습니다.

## 실행한 것

```bash
# core 를 새로 빌드해 띄운 뒤 (infra/ 에서 docker compose ... up -d --build core)
# 로그인은 MINIERP_LOGIN_ID, MINIERP_PASSWORD 환경 변수. 저장소 맨 위에서
uv run --no-project --with pyyaml python -I core/db/document-eval/evaluate.py . --label doc13-core
```

## 결과

| 어디서 | Hit@5 | MRR@10 | Recall@5 |
| --- | --- | --- | --- |
| 흉내 (파이썬, `--law-when-asked`) | 0.52 | 0.415 | |
| **core** | **0.52** | **0.415** | 0.44 |

문항마다의 순위도 흉내와 같습니다. 틀린 12문항은 Q02, Q03, Q08, Q10(7위), Q15, Q19, Q20, Q21, Q22, Q23, Q24(9위), Q25입니다. 검색 한 번의 시간은 가운데 값 37ms입니다.

## 읽은 것

- 흉내와 core의 숫자가 같아, 다음 조각(용어집, 리랭커)도 흉내 숫자를 믿고 넣을 수 있습니다.
- 같은 정답지에서 DOC-13 전의 core는 재지 않았습니다. 흉내로는 DOC-13을 켜도 꺼도 0.52였습니다(정답지 다시 보기 기록). 고친 정답지에서 법령 문항은 모두 LAW 조건을 가지고, 현장 질문의 상위 5위에 법령이 드물어서입니다.

실행 조건: 처음 한 번은 임베딩 서버의 첫 응답이 28초 걸려 평가가 시간 초과로 끊겼습니다. 서버를 한 번 데운 뒤 다시 돌린 결과입니다.

## 속성으로 검사한 것

- 없습니다.

## 표본으로 확인한 것

- 정답지 28문항(답이 있는 25문항, 근거 없음 3문항)을 진짜 core의 `search_documents`로 찾았습니다.
- "종류를 주지 않으면 법령은 나오지 않는다"는 `DocumentMapperTest`와 `DocumentToolsTest`의 사례로 봅니다.

## 가정한 것

- 에이전트가 DOC-14의 기준대로 법령 질문에 LAW를 준다고 가정했습니다. `evaluate.py`는 정답지의 조건을 그대로 넘기므로 이 선택을 재지 않습니다.
