# web

화면. Vite + React + TypeScript.

지금 있는 것은 공장을 조작하는 패널입니다.

- 위 막대: 게임 시각, 가동 중인지, 공장 켜기와 멈추기
- ERP 수주 (`/erp`): 고객과 완제품을 골라 수주를 넣고, 수주 목록을 봅니다. 납기는 게임 날짜 + 7일로 미리 채웁니다
- MES 작업지시 (`/mes`): 계획이 만든 작업지시 목록

## 띄우기

core가 `localhost:8080`에 떠 있어야 합니다(`infra/`의 Compose).

```bash
cd web
npm ci
npm run dev   # http://localhost:5173
```

명령, 구조, 규칙은 `web/CLAUDE.md`에 있습니다.

## 앞으로

- 픽셀 공장 화면 (Canvas), 라인별 진행 줄, 설비 상세. 시안은 `docs/design/mockups/pixel-factory.html`
- 현황판
- 에이전트 패널, 승인 화면
- 사건 주입 버튼
