# 손맛(모션) 보강 — A~D (2026-12-10)

## A. 전역 press 물리

- `button`에 `transform`·`box-shadow`·`filter` 전이 추가(120ms, `--motion-snap`).
- `:hover` 밝기 +5%, `:active`에서 1px 눌림 + 그림자 축소.
- 비활성(`:disabled`, `.locked`)은 제외.
- 파일: [styles.css](../../../src/main/resources/static/styles.css)

## B. 모션 토큰

`--motion-fast: 120ms`, `--motion-base: 180ms`, `--motion-slow: 260ms`,
`--motion-ease: cubic-bezier(0.22, 1, 0.36, 1)`, `--motion-snap: cubic-bezier(0.2, 0.9, 0.2, 1)`.

새 규칙과 기본 버튼에만 적용했다. 기존 24개 키프레임의 시간값은 건드리지 않았다(회귀 위험 대비 이득이 작음). 앞으로 추가되는 연출은 이 토큰만 쓴다.

## C. 하루 진행 페이드 — 되돌림

- 처음 구현은 `.app`에 180ms 페이드 + `translateY`를 걸었다.
- `transform`이 걸린 조상은 `position: fixed` 자손의 기준이 되어, 화면 우측의 "최근 기록" 패널이 좌측으로 밀리는 문제가 발생했다.
- 투명도만 남기는 방법도 있었지만, 5초마다 화면 전체가 깜빡이는 연출 자체가 이 구조에 맞지 않아 **완전히 제거**했다.

## D. 거래 임팩트

- 현금 변화가 감지되면(`setupCashDeltaFeedback`) 화면 가장자리가 760ms 물드는 효과를 추가.
- 증가는 초록, 감소는 빨강. 도시·주식·기업 세 테마 각각의 다크 값으로 보정.
- 기존 카드 글로우·금액 롤업·스파클과 같은 타이밍에 겹친다.
- 파일: [city-atmosphere.js](../../../src/main/resources/static/city-atmosphere.js), [styles.css](../../../src/main/resources/static/styles.css)

## 테마 대응

| 화면 | 다크 판별 | 가장자리 색 |
|---|---|---|
| 도시 | `html[data-city-theme="dark"]` | `#91c8a5` / `#f3a1a0` |
| 주식 | `html[data-stock-theme="dark"]` | 동일 |
| 기업 | `html[data-company-theme="dark"]` | 동일 |

페이드와 press 물리는 테마와 무관하게 동작한다.

## 접근성

- `prefers-reduced-motion: reduce`에서 버튼 전이·하루 페이드·가장자리 임팩트를 모두 끈다.
- 가장자리 효과는 `pointer-events: none`, `aria-hidden` 성격의 장식이다.

## 검증

- CSS/JS 문법 확인(`node --check`), 서버 재기동 후 `/styles.css`·`/app.js`에 새 규칙이 포함되는지 확인.
- 백엔드 변경 없음, 기존 테스트 영향 없음.
