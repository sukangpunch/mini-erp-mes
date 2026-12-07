# 화면 디자인 기준

ERP와 MES 화면의 색, 글꼴, 밀도, 화면 틀을 정한 문서입니다. 웹 코드의 토큰은 이 문서의 표를 옮겨 만들고, 둘이 다르면 이 문서를 먼저 고친 뒤 코드를 따라 고칩니다. 기준일은 2026-12-07입니다.

- **상태:** 문서만 있습니다. 웹 코드에 토큰을 넣고 지금 화면을 옮기는 일은 공장 화면 작업(이슈 #150)을 닫는 PR이 머지된 뒤 다른 이슈에서 합니다(2026-12-07에 사용자가 정함).
- **출처:** SAP Fiori Horizon의 밝은 테마입니다. 값은 SAP가 공개한 테마 패키지 `@sap-theming/theming-base-content` 11.36.5(Apache-2.0)의 `content/Base/baseLib/sap_horizon/css_variables.css`에서 옮겼습니다. 화면 틀과 밀도의 규칙은 [Fiori 디자인 가이드라인](https://www.sap.com/design-system/fiori-design-web/v1-151/foundations/visual/cozy-compact)에서 가져왔습니다.
- **표 읽는 법:** "출처" 칸의 `--sap…`은 위 파일의 변수 이름입니다. 패키지 판이 바뀌어 값이 달라지면 이 표를 고치고 판을 적습니다.

## 1. 정한 것

2026-12-07에 인터뷰로 정했습니다. Claude가 선택지와 결과를 보여 주고 사용자가 골랐습니다.

| # | 무엇 | 정한 것 | 고른 까닭 |
| --- | --- | --- | --- |
| 1 | 들이는 방식 | 디자인 라이브러리를 들이지 않고 값과 규칙만 빌려 Tailwind 토큰으로 만든다. Tailwind의 기본 팔레트를 비워 토큰에 없는 색은 클래스가 생기지 않게 한다 | Tailwind는 이미 정한 스택이다(`web/CLAUDE.md`). 큰 의존성을 피하고, 하드코딩을 빌드가 막는다 |
| 2 | 바탕 | 밝게. 토큰은 한 벌만 둔다 | ERP 업무 화면의 관행이고, 공장 HMI 표준(ISA-101)도 검은 바탕 대신 옅은 회색을 권한다. 두 벌은 색 일이 두 배다 |
| 3 | 설비 상태 색 | 계획서의 화면 표에 있는 색의 이름을 따른다(3절). 값은 정하지 않았다 | 계획서에 있어 이번 인터뷰에서 묻지 않았다. 값을 어디서 가져올지는 9절 |
| 4 | 출처 | SAP Fiori Horizon | "ERP의 표준 모습을 따랐다"고 말할 수 있고, 값과 화면 틀을 한 출처에서 가져와 근거가 하나로 모인다 |
| 5 | 강조색 | `#5d36ff` (`--sapAccentColor5`) | 다섯 상태 색과 겹치지 않고, 출처 안의 값이다. SAP 파랑은 셋업 파랑과 헷갈리고 SAP 제품처럼 보인다 |
| 6 | 밀도 | 촘촘하게(compact) 하나 | 데스크톱 브라우저에서만 띄우고, Fiori도 마우스로 쓰는 데스크톱에는 compact를 권한다. 한 화면에 줄이 많이 보인다 |
| 7 | 글꼴 | Pretendard | Horizon의 글꼴 72에는 한글이 없다. 한글, 영문, 숫자가 한 글꼴이고 숫자 폭 맞추기(`tnum`)가 있다 |

사용자의 말:
- 1: "A. 값과 규칙만 빌려 Tailwind 토큰으로 (권장)"
- 4: 처음에는 Claude가 IBM Carbon을 권했습니다. 사용자가 Fiori를 두고 "이건 어떻게 해야하는데?"라고 되물었고, 값을 옮기는 방법을 본 뒤 Fiori를 골랐습니다.
- 5: "추천대로 가자"
- 나머지는 Claude가 보인 선택지에서 번호로 골랐습니다.

**묻지 않고 Claude가 정한 것.** 사용자가 뒤집을 수 있습니다.
- 이 문서의 위치(`docs/design/`)와 토큰의 이름(2절)
- 키보드 포커스 표시에 Horizon의 포커스 색(`#0032a5`) 대신 강조색을 쓰는 것
- 위 막대를 Horizon처럼 흰 바탕으로 바꾸는 것. 지금은 짙은 회색(`bg-slate-900`)이다
- 번호와 시각에도 고정폭 글꼴(`font-mono`) 대신 Pretendard의 숫자 폭 맞추기를 쓰는 것
- 표에 줄무늬를 두지 않는 것
- 간격은 토큰을 만들지 않고 Tailwind 기본(4px 단위)을 쓰는 것

## 2. 색 토큰

이름은 색이 아니라 용도를 말합니다. Tailwind에서는 `--color-{이름}`으로 정의하고 `bg-surface`, `text-fg-muted`, `border-line`처럼 씁니다. 대비는 WCAG 2의 공식으로 계산했습니다. 글자는 4.5:1, 입력칸 테두리와 그래픽은 3:1 이상이 기준입니다.

### 표면

| 토큰 | 값 | 쓰는 곳 | 출처 |
| --- | --- | --- | --- |
| `surface-page` | `#f5f6f7` | 화면 바탕 | `--sapBackgroundColor` |
| `surface` | `#ffffff` | 판(표, 폼, 공장 화면을 담는 상자), 위 막대, 입력칸 | `--sapGroup_ContentBackground`, `--sapShellColor`, `--sapField_Background` |
| `surface-hover` | `#eaecee` | 마우스를 올린 표의 줄, 버튼 | `--sapList_Hover_Background`, `--sapButton_Hover_Background` |
| `surface-selected` | `#ebf8ff` | 선택한 표의 줄 | `--sapList_SelectionBackgroundColor` |

### 글자

| 토큰 | 값 | 쓰는 곳 | 대비 | 출처 |
| --- | --- | --- | --- | --- |
| `fg` | `#131e29` | 본문, 표의 글자와 머리글, 제목 | 흰 바탕 16.9:1 | `--sapTextColor`, `--sapList_HeaderTextColor` |
| `fg-muted` | `#556b82` | 라벨, 보조 문구, 빈 상태와 불러오는 중의 문구 | 흰 바탕 5.5:1, 화면 바탕 5.1:1 | `--sapContent_LabelColor` |

비활성은 색 토큰을 두지 않고 투명도 0.4로 흐리게 합니다(`--sapContent_DisabledOpacity`).

### 선

| 토큰 | 값 | 쓰는 곳 | 출처 |
| --- | --- | --- | --- |
| `line` | `#e5e5e5` | 표의 줄 구분선, 판의 테두리 | `--sapList_BorderColor` |
| `line-strong` | `#a8b2bd` | 표 머리글 아래의 선 | `--sapList_HeaderBorderColor` |
| `line-control` | `#bcc3ca` | 보통 버튼의 테두리 | `--sapButton_BorderColor` |
| `line-field` | `#556b81` | 입력칸의 테두리 (흰 바탕 5.5:1) | `--sapField_BorderColor` |

### 강조

| 토큰 | 값 | 쓰는 곳 | 대비 | 출처 |
| --- | --- | --- | --- | --- |
| `accent` | `#5d36ff` | 4절의 "쓰는 곳"만 | 흰 바탕 6.1:1 | `--sapAccentColor5` |
| `accent-fg` | `#ffffff` | 강조색으로 채운 버튼의 글자 | 6.1:1 | `--sapButton_Emphasized_TextColor` |

### 업무 메시지

core가 보낸 오류, 수주를 넣었다는 알림, 연결 끊김 같은 업무 상태입니다. 설비 상태가 아닙니다.

| 토큰 | 값 | 쓰는 곳 | 대비 | 출처 |
| --- | --- | --- | --- | --- |
| `negative` | `#aa0808` | 오류 문구의 글자 | 오류 바탕 6.7:1 | `--sapNegativeColor` |
| `negative-bg` | `#ffeaf4` | 오류 문구의 바탕 | | `--sapErrorBackground` |
| `positive` | `#256f3a` | 성공 문구의 글자 | 성공 바탕 5.8:1 | `--sapPositiveColor` |
| `positive-bg` | `#f5fae5` | 성공 문구의 바탕 | | `--sapSuccessBackground` |
| `warning-bg` | `#fff8d6` | 경고 문구(연결 끊김 등)의 바탕. 글자는 `fg` | `fg` 15.8:1 | `--sapWarningBackground` |
| `warning-line` | `#dd6100` | 경고 문구의 테두리나 표시 | 흰 바탕 3.6:1 | `--sapWarningBorderColor` |

Horizon의 경고 글자색(`--sapCriticalColor` `#e76500`)은 경고 바탕 위에서 3.1:1이라 글자에 쓰지 않습니다.

## 3. 설비 상태 색

색의 이름(가동 초록, 대기 노랑, 셋업 파랑, 고장 빨강 깜빡임, 비가동 회색)은 [계획서](../plan/mini-erp-project.md)의 화면 표에 있습니다. 모름의 빈 테두리는 [공장 화면 시나리오](../domain/scenarios/factory-screen.md)에 있습니다.

아래 표의 값은 지금 `web/src/factory/sprites.ts`에 있는 것입니다. 공장 화면을 처음 만들 때(PR #148) Claude가 골랐고, 사용자가 정한 값이 아닙니다. 그래서 이름을 지키는 한 값은 바꿀 수 있습니다. 값을 Horizon에서 가져올지, 대비만 맞춰 고칠지는 9절에 있습니다.

| 토큰 | 상태 | 값 | 흰 바탕 대비 |
| --- | --- | --- | --- |
| `state-running` | 가동 | `#16a34a` | 3.3:1 |
| `state-idle` | 대기 | `#eab308` | 1.9:1 |
| `state-setup` | 셋업(금형 교체) | `#2563eb` | 5.2:1 |
| `state-down` | 고장 (깜빡임) | `#dc2626` | 4.8:1 |
| `state-off` | 비가동 | `#9ca3af` | 2.5:1 |
| (없음) | 모름 | 빈 테두리 | |

- 상태는 색만으로 알리지 않습니다. 설비 아래에 상태 글자를 함께 둡니다(지금 화면이 이미 그렇습니다).
- 상태 색은 설비 상태에만 씁니다. 버튼, 메뉴, 업무 메시지에 쓰지 않습니다.
- 픽셀 그림의 몸체와 윤곽 색(`sprites.ts`의 `FRAME`, `DETAIL`)은 그림의 일부라 토큰으로 만들지 않고 `sprites.ts` 안에 둡니다.

## 4. 강조색을 쓰는 곳

강조색은 "누를 수 있다"와 "지금 여기"만 알립니다.

| 쓰는 곳 | 어떻게 | Horizon에서의 이름 |
| --- | --- | --- |
| 그 화면의 주 버튼 하나 | 바탕을 채움 | 강조 버튼(Emphasized) |
| 지금 보고 있는 메뉴(ERP, MES) | 글자 아래 막대 | 셸의 선택 표시 |
| 선택한 표의 줄 | 왼쪽의 2px 막대. 바탕은 `surface-selected` | `--sapList_SelectionBorderColor` |
| 링크(번호를 누르면 상세로) | 글자색 | `--sapLinkColor` |
| 쪽 넘기기의 지금 쪽 | 글자나 테두리 | |
| 키보드 포커스 | 2px 실선 테두리 | `--sapContent_FocusWidth`, `--sapContent_FocusStyle` |

**쓰지 않는 곳**
- 상태를 알리는 데 쓰지 않습니다. 설비 상태는 3절, 업무 상태는 2절의 메시지 색이 맡습니다.
- 넓은 면적을 칠하지 않습니다. 판의 바탕이나 머리글 띠에 쓰면 주 버튼이 눈에 띄지 않습니다.
- 한 화면에 채운 버튼은 하나입니다. 나머지 버튼은 `surface` 바탕에 `line-control` 테두리, 글자는 `fg`입니다.

## 5. 글꼴

| 무엇 | 값 | 출처 |
| --- | --- | --- |
| 글꼴 | `'Pretendard Variable', Pretendard, -apple-system, BlinkMacSystemFont, system-ui, 'Apple SD Gothic Neo', 'Malgun Gothic', sans-serif` | 사용자가 정함. Pretendard 1.3.9, SIL OFL 1.1 |
| 본문 크기 | 14px | `--sapFontSize` .875rem |
| 작은 글자 | 12px (라벨, 보조 문구) | `--sapFontSmallSize` .75rem |
| 쪽 제목 | 20px, 굵게 | `--sapFontHeader4Size` 1.25rem |
| 판 제목 | 16px, 굵게 | `--sapFontHeader5Size` 1rem |
| 줄 높이 | 1.5 | `--sapContent_LineHeight` |
| 굵기 | 보통 400, 제목과 머리글 700 | Horizon이 제목에 72-Bold를 쓴다(`--sapFontHeaderFamily`) |

**숫자는 폭을 맞춥니다.** Pretendard의 기본 숫자는 폭이 서로 다릅니다. 1.3.9의 가변 글꼴 파일을 열어 보면 `1`은 898, `4`는 1278 단위입니다. 그래서 수량, 시각, 번호처럼 위아래로 견줄 숫자에는 `font-variant-numeric: tabular-nums`(Tailwind의 `tabular-nums`)를 켭니다. 같은 파일에 `tnum` 기능이 들어 있는 것을 확인했습니다.

## 6. 밀도와 모양

| 무엇 | 값 | 출처 |
| --- | --- | --- |
| 버튼과 입력칸의 높이 | 26px | `--sapElement_Compact_Height` 1.625rem |
| 표의 줄 높이, 도구 막대 높이 | 32px | `--sapElement_Compact_LineHeight` 2rem. Fiori의 밀도 지침도 compact의 줄과 도구 막대를 2rem으로 둔다 |
| 버튼의 모서리 | 8px | `--sapButton_BorderCornerRadius` .5rem |
| 입력칸의 모서리 | 4px | `--sapField_BorderCornerRadius` .25rem |
| 판의 모서리 | 12px | `--sapElement_BorderCornerRadius` .75rem |
| 판의 그림자 | `0 0 0.125rem 0 rgba(34,53,72,0.2), 0 0.125rem 0.25rem 0 rgba(34,53,72,0.2)` | `--sapContent_Shadow0` |
| 간격 | Tailwind 기본(4px 단위). 토큰을 따로 만들지 않음 | Claude가 정함 |

Fiori는 한 앱 안에서 cozy와 compact를 섞지 말라고 합니다. 그래서 모든 화면이 compact 하나입니다.

높이와 모서리는 한 종류의 부품만 쓰는 값이라 색처럼 토큰으로 두지 않습니다. 그 부품의 스타일에 둡니다.

## 7. 화면 틀

화면 틀은 Fiori의 floorplan을 따릅니다. floorplan은 업무 화면의 정형 배치입니다.

**전체.** 위 막대가 있고, 그 아래에 쪽이 옵니다. 위 막대는 `surface` 바탕에 아래 선(`line`)을 둡니다. 왼쪽에 제품 이름과 ERP, MES 메뉴를 두고, 오른쪽에 게임 시각과 공장 켜기, 멈추기를 둡니다. 쪽의 바탕은 `surface-page`이고, 그 위에 내용을 판(`surface`)으로 올립니다.

**목록 화면 (List Report).** 수주 목록, 작업지시 목록이 여기에 해당합니다.

```
쪽 제목
┌ 조회조건 ─────────────────────────────────────────┐
│ 라벨        라벨        라벨                [조회] │
│ [입력칸]    [입력칸]    [입력칸]                  │
└───────────────────────────────────────────────────┘
┌ 표 ───────────────────────────────────────────────┐
│ 수주 (128)                          [수주 넣기]    │  ← 표 머리 줄: 제목과 개수, 동작 버튼
│ 수주번호 │ 고객 │ 주문한 시각 │       줄 수       │  ← 머리글. 스크롤해도 고정
│ SO-0012  │ …    │ 03-14 09:12 │           3       │
│▌SO-0011  │ …    │ 03-14 08:40 │          12       │  ← 선택한 줄
│                          ‹ 1 [2] 3 ›              │
└───────────────────────────────────────────────────┘
```

- 조회조건은 조건이 생기면 둡니다. 지금 목록에는 조회조건이 없습니다.
- 글자는 왼쪽, 숫자는 오른쪽에 붙이고 숫자 폭을 맞춥니다.
- 머리글은 굵게 쓰고 아래에 `line-strong`을 둡니다. 줄 사이에는 `line`을 둡니다.
- 데이터를 보이는 판은 불러오는 중, 오류, 빈 상태를 모두 보입니다. 문구는 `fg-muted`이고, 오류는 2절의 메시지 색을 씁니다.

**상세 화면 (Object Page).** 수주 하나, 작업지시 하나를 여는 화면입니다. 지금은 없고, 상세 화면을 만들 때 이 틀을 씁니다.
- 머리: 번호, 상태, 핵심 칸 몇 개(고객, 납기 등)
- 섹션: 주제마다 하나씩 차례로(줄, 계획, 실적)

**MES 쪽.** 공장 화면 판이 위에, 작업지시 목록이 아래에 옵니다. 공장 화면의 바탕도 `surface`입니다.

## 8. 빌리지 않은 것

| 무엇 | 까닭 |
| --- | --- |
| SAP 브랜드 파랑 `#0070f2`, 링크와 버튼 글자의 파랑 `#0064d9` | 셋업 파랑과 헷갈리고 SAP 제품처럼 보인다. 강조색으로 바꿨다 |
| 포커스 색 `#0032a5` | 강조색으로 통일했다(Claude가 정함) |
| 글꼴 72 | 한글이 없다 |
| SAP 아이콘 글꼴과 로고 | 쓰지 않는다 |
| Horizon의 의미 색(`--sapPositiveColor` 등)을 설비 상태에 쓰는 것 | 설비 상태 색의 이름은 계획서가 정했다. 값을 어디서 가져올지는 9절에서 정한다 |
| 어두운 테마(`sap_horizon_dark`), cozy 밀도 | 바탕은 밝게, 밀도는 compact 하나로 정했다 |
| IBM Carbon, Siemens iX, shadcn/ui | 출처 후보였으나 Fiori를 골랐다. 대화상자처럼 키보드와 포커스를 다뤄야 하는 부품을 무엇으로 만들지는 그 부품이 처음 필요할 때 정한다 |

## 9. 확인할 것

| 무엇 | 지금 | 정하는 때 |
| --- | --- | --- |
| 대기와 비가동의 대비 | 대기 노랑 `#eab308`은 흰 바탕에서 1.9:1, 비가동 회색 `#9ca3af`는 2.5:1이다. 그래픽의 기준 3:1에 못 미친다. 상태 글자와 그림의 윤곽(`#334155`, 흰 바탕 10.4:1)이 함께 있어 색만으로 알리지는 않는다. 값은 Claude가 고른 것이라 색의 이름을 지키며 값만 바꿀 수 있다 | 토큰을 옮기는 이슈에서 사용자에게 묻는다 |
| 진척 막대의 색 | 공장 화면 작업(#150)의 진척 막대는 채움 `emerald-600`, 바탕 `slate-200`이다. 초록은 가동에만, 강조색은 누를 수 있는 것과 지금 위치에만 쓰므로 둘 다 이 문서의 규칙에 맞지 않는다. Horizon에는 채움 `--sapProgress_Value_Background` `#617b94`(흰 바탕 4.4:1, 막대 바탕 위 3.1:1)와 바탕 `--sapProgress_Background` `#d5dadd`가 있다 | 토큰을 옮기는 이슈에서 사용자에게 묻는다 |
| 설비 타일의 글꼴과 폭 | #150의 타일은 폭 80px이고 품목과 "312/500" 같은 수량에 고정폭 글꼴을 쓴다. Pretendard의 숫자 폭 맞추기로 바꾸면 "1,022/1,022"가 들어가는지 봐야 한다. "작업 없음"의 `slate-400`은 흰 바탕 2.6:1이라 `fg-muted`(5.5:1)로 옮긴다 | 토큰을 옮길 때 화면으로 확인한다 |
| 강조색과 셋업 파랑의 거리 | 색상각이 강조색 약 252°, 셋업 파랑 약 221°로 약 31° 떨어져 있다. 다른 계열이지만 멀지는 않다. Horizon의 `--sapAccentColor9` `#6c32a9`(약 269°, 흰 바탕 7.9:1)는 더 멀다 | 토큰을 옮기는 이슈에서 사용자에게 묻는다 |
| 강조 버튼에 마우스를 올렸을 때의 색 | Horizon에 이 강조색의 hover 값이 없다 | 토큰을 옮길 때 정한다 |
| Pretendard를 불러오는 방법 | CDN의 글자 범위로 나눈 판, npm 패키지(압축을 푼 크기 약 98MB) 중에서 정하지 않았다 | 토큰을 옮길 때 정한다 |
| 웹 규칙 문서와의 경계 | 이 문서를 지키게 하는 규칙(`web/.claude/rules/`)과 검사는 웹 하네스를 만드는 다른 작업과 겹칠 수 있다 | 토큰을 옮기는 이슈를 열 때 정한다 |
