# site

서비스 문서 사이트입니다. Jekyll과 Just the Docs 테마로 만들고, 공개 저장소 `sukangpunch/mini-erp-mes-docs`의 GitHub Pages로 내보냅니다.

## 원본은 여기가 아닙니다

| 사이트의 쪽 | 원본 | 고치는 곳 |
| --- | --- | --- |
| 공장 흐름, 용어집 | `docs/domain/` | 원본 |
| 계층 사이 계약 | `ontology/contracts.md` | 원본 |
| ERD 설계 이유 | `docs/design/erd-decisions.md` | 원본 |
| 기록, 진행 상황 | `docs/records/README.md`, `docs/plan/progress.md` | 원본 |
| 온톨로지 그래프 | `ontology/ontology.yaml` | 원본 |
| 홈, 도메인, 데이터 모델, 아키텍처, 개발 방식 | `site/index.md`, `site/pages/` | 여기 |
| 온톨로지 쪽의 설명 글과 그래프의 모양 | `site/pages/ontology.md`, `site/assets/js/ontology-graph.js` | 여기 |
| 데이터 모델 쪽의 테이블 수 | `docs/design/erd.dbml` | 원본 (빌드할 때 셈) |

`build.py`가 원본을 읽어 `generated/`와 `assets/data/`, `assets/img/`를 만듭니다. 이 세 폴더는 커밋하지 않습니다. 사이트에 올릴 원본을 더하려면 `build.py`의 `PAGES`에 한 줄을 더합니다. 결정 일지와 채용 공고 조사는 올리지 않습니다.

## 로컬에서 보기

저장소 루트에서 실행합니다. Docker가 떠 있어야 합니다.

```bash
uv run --no-project --with pyyaml python -I site/build.py .
docker run --rm -p 4000:4000 -v "$PWD/site":/srv -w /srv -e BUNDLE_PATH=/srv/vendor/bundle ruby:3.3 \
  bash -c "bundle install --quiet && bundle exec jekyll serve --host 0.0.0.0"
```

http://localhost:4000/mini-erp-mes-docs/ 에서 봅니다.

## 내보내기

`main`에 `site/`, `docs/`, `ontology/`의 변경이 들어가면 `.github/workflows/docs.yml`이 빌드해서 내보냅니다. PR에서는 빌드까지만 합니다. 준비 절차는 그 파일의 맨 위에 있습니다.

## 버전

| 무엇 | 버전 |
| --- | --- |
| Jekyll | 4.4.1 |
| Just the Docs | 0.12.0 |
| Mermaid | 12.3.0 |
| Cytoscape.js | 3.35.0 |

2026-11-25에 rubygems.org와 cdnjs에서 확인했습니다.
