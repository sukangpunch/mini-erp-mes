# web

화면. 지금은 조작 패널(위 막대의 게임 시계, ERP의 수주, MES의 작업지시)이 있고, 픽셀 공장 화면과 현황판, 승인 화면이 뒤에 붙는다.

이 파일과 `web/.claude/`는 web에서 코드를 쓸 때의 규칙만 다룬다. 시스템 전체의 설계 규칙, 계층 사이의 계약, 작업 분담, Git 규격은 루트의 `.claude/CLAUDE.md`에 있고 여기서 반복하지 않는다. 둘이 어긋나면 루트가 우선이다.

## 스택

| 무엇 | 고른 것 |
| --- | --- |
| 시작 도구와 말 | Vite 8 + React 19 + TypeScript 7. 공식 `create-vite`의 react-ts 템플릿에서 시작했다 |
| 패키지 관리자 | npm. `package-lock.json`을 올린다 |
| 데이터 가져오기 | TanStack Query 5 |
| 길(쪽 나누기) | React Router 8 |
| 스타일 | Tailwind CSS 4 (`@tailwindcss/vite`) |
| 시험 | Vitest 5, Testing Library, jsdom |
| 검사 | oxlint, `tsc -b` |
| 띄우는 곳 | 로컬 개발 서버만. Vite가 `/api`를 `localhost:8080`의 core로 넘긴다 |

(위 표의 시작 도구, 패키지 관리자, 데이터 가져오기, 스타일, 시험, 띄우는 곳은 2026-12-06에 사용자가 정함)
(위 표의 검사는 2026-12-06에 사용자가 정함. 같은 날의 ESLint에서 바꿈. 공식 템플릿이 oxlint와 TypeScript 7로 옮겼고 typescript-eslint가 아직 TypeScript 7을 지원하지 않는다)

버전은 `package.json`에 `^` 없이 고정한다. 올릴 때는 npm의 최신과 공식 문서를 확인하고 `npm install`로 잠금 파일을 함께 고친다. Node는 `.nvmrc`의 버전을 쓴다.

서버의 core를 볼 때는 Bastion 터널(`infra/oci/scripts/tunnel.sh`)을 열고 `CORE_URL=http://localhost:18080 npm run dev`로 띄운다. Vite가 `/api`를 그쪽으로 넘긴다(2026-12-06에 사용자가 정함).

## 명령

```bash
cd web
npm ci              # 의존성
npm run dev         # 개발 서버 (http://localhost:5173). core가 8080에 떠 있어야 한다 (infra의 Compose)
npm run lint        # oxlint. 경고도 실패로 본다
npm run typecheck   # tsc -b
npm test            # vitest run
npm run build       # 타입 검사와 빌드
```

작업을 마쳤다고 말하기 전에 lint, typecheck, test, build를 통과시킨다. 같은 것을 웹이 바뀐 PR마다 GitHub Actions가 돌린다(`.github/workflows/ci-web.yml`, 작업 이름 "웹 검사").

## 구조

| 경로 | 하는 일 |
| --- | --- |
| `src/api/` | core를 부르는 함수(`endpoints.ts`), fetch를 감싸 오류를 `ApiError`로 바꾸는 것(`client.ts`), 응답과 요청의 타입(`types.ts`), TanStack Query의 열쇠(`queryKeys.ts`) |
| `src/clock/` | 위 막대. 게임 시각, 멈춤 여부, 공장 켜기와 멈추기 |
| `src/erp/` | ERP 쪽. 수주 넣기와 수주 목록 |
| `src/mes/` | MES 쪽. 공장 화면과 작업지시 목록 |
| `src/factory/` | 공장 화면. SSE에 붙어 지금 상태를 들고 있는 것(`useFactoryStream.ts`, `factoryState.ts`), 설비의 픽셀 그림(`sprites.ts`), 화면(`FactoryScreen.tsx`) |
| `src/components/` | 여러 쪽이 함께 쓰는 것(오류 표시, 쪽 넘기기, 시각 표시) |
| `src/test/` | 시험 도우미(가짜 fetch, 가짜 EventSource, 그리기) |
| `src/router.tsx`, `src/Layout.tsx`, `src/main.tsx` | 길, 공통 틀, 시작 |

업무 단위로 폴더를 나눈다. 쪽 하나가 커지면 그 폴더 안에서 나눈다.

## 지킬 것

- 웹은 core만 부른다. 명령은 REST로, 실시간은 core의 SSE(`/api/stream`)로 받는다. 시뮬레이터와 브로커에 직접 붙지 않는다(2026-12-06에 사용자가 정함).
- 시뮬레이션 엔진은 서버에 둔다. 브라우저는 받은 것을 그리고 움직임만 맡는다(2026-12-06에 사용자가 정함).
- 화면 하나에 시뮬레이션(위 막대), ERP, MES를 함께 두고 쪽으로 나눈다. 작업지시는 MES에 둔다(2026-12-06에 사용자가 정함).
- core의 시각은 시간대 표시가 없는 한국 시간의 글자다. `Date`로 바꾸지 않고 글자로 다룬다. 날짜 계산은 `components/format.ts`를 쓴다.
- 수주의 주문 시각은 보내지 않는다. core가 게임 시계로 채운다.
- core가 보낸 오류는 `message`와 `details`를 그대로 보인다(`components/ErrorMessage.tsx`).

## 나중에 정할 것

- API 타입을 core의 OpenAPI에서 만들기. 지금은 손으로 쓴다(2026-12-06에 사용자가 정함: 손으로 시작하고 API가 늘면 생성)
- Vercel 배포. 도메인, HTTPS, 로그인과 함께 정한다(2026-12-06에 사용자가 정함)
- 로그인. core가 JWT를 발급하면 붙인다
