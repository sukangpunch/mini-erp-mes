---
name: add-migration
description: core에 Flyway 스키마 파일을 추가하는 절차. 테이블, 칸, 제약, 인덱스, 시퀀스를 만들거나 바꿀 때 사용한다. ERD와 온톨로지가 스키마와 어긋나는 것을 막는다.
---

# 스키마 파일 추가 절차

쓰는 규칙은 `core/.claude/rules/migration.md`에 있다. 여기는 순서다.

1. **무엇을 바꾸는지 ERD에서 확인한다.** `docs/design/erd.dbml`에 그 테이블과 칸이 있는지 본다. 없거나 다르면 스키마를 쓰기 전에 루트의 `contract-change` 절차로 ERD, 온톨로지, 계약 문서부터 고친다. ERD에 없는 칸을 스키마에 먼저 넣지 않는다.
2. **번호를 정한다.** `core/src/main/resources/db/migration/`에서 가장 큰 번호 다음을 쓴다. `origin/main`에도 같은 번호가 없는지 확인한다.
   ```bash
   ls core/src/main/resources/db/migration/
   git ls-tree --name-only origin/main core/src/main/resources/db/migration/
   ```
3. **기존 파일을 고치려는 것이 아닌지 확인한다.** `origin/main`에 있는 파일은 고치지 않는다. 이 브랜치에서 새로 만든 파일은 머지 전까지 고쳐도 된다.
4. **조회용 인덱스이면 근거를 확인한다.** `docs/records/tuning/`에 실행계획과 전후 시간의 기록이 없으면 추가하지 않고, 먼저 재는 것을 제안한다.
5. **파일을 쓴다.** 테이블을 만드는 SQL은 "함께 한다" 영역이다. 쓰기 전에 무엇을 어떤 순서로 만들지 보여 주고 승인받는다.
6. **빈 DB에 처음부터 적용되는지 확인한다.** 테스트가 Testcontainers로 빈 Oracle을 띄워 모든 파일을 차례로 적용한다.
   ```bash
   cd core && ./gradlew test
   ```
7. **로컬 DB에 적용되는지 확인한다.** `infra/`의 Oracle에는 이전 파일까지 적용돼 있으므로 새 파일만 적용된다. 실패하면 Oracle의 DDL은 되돌아가지 않으니, 반쯤 적용된 것을 직접 치운 뒤 다시 한다. 로컬 DB를 지우고 다시 만드는 것은 사용자에게 묻고 한다.
8. **정합성 검사를 돌린다.** 저장소 루트에서 실행한다.
   ```bash
   uv run --no-project --with pyyaml python -I ontology/check_consistency.py .
   ```
9. **매퍼를 같은 커밋에서 고친다.** 칸의 이름이나 타입이 바뀌면 그 칸을 쓰는 매퍼 XML과 타입을 함께 고친다.
