---
description: web의 시험을 쓰거나 고칠 때의 규칙
paths:
  - "src/**/*.test.ts"
  - "src/**/*.test.tsx"
  - "src/test/**"
---

# 시험

- 시험 파일은 대상 옆에 `{대상}.test.tsx`로 둔다.
- 화면은 Testing Library로 사람이 보는 것(글자, 역할, 라벨)으로 찾는다. 클래스 이름이나 DOM 구조로 찾지 않는다.
- core는 `src/test/fetchMock.ts`의 `mockFetch`로 바꾼다. 방법과 경로를 열쇠로 답을 정하고, 정하지 않은 요청은 500으로 답해 시험이 드러나게 실패한다. 보낸 본문은 돌려받은 기록으로 확인한다.
- 그릴 때는 `src/test/render.tsx`의 `renderWithProviders`를 쓴다. 시험마다 새 QueryClient를 만들고 다시 시도하지 않는다.
- 본문은 `// given`, `// when`, `// then`으로 나눈다. 시험의 이름은 "~하면 ~한다"의 한국어 문장이다. core의 시험 규칙과 같은 모양이다.
- core가 거절하는 경우(4xx)는 화면에 그 이유가 보이는지까지 확인한다.
- 시험이 core의 실제 응답 모양과 어긋나지 않게, 가짜 응답은 core의 DTO와 같은 칸으로 쓴다.
