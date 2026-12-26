# 첫 이야기 화면 (`opening-story`) 구현 및 검증 기록

## 1. 변경 목적과 범위
- 신규 가입 직후 처음 마주하는 프롤로그(`/story`)를 기존 4장 나열 형태에서 한 장씩 넘기는 풀스크린 이야기 장면으로 개편했다.
- 퇴사 장면(`resign-scene`)과 같은 정사각 액자(`object-fit: contain`), 서체, 어두운 대비를 맞추고, 1장(차가운 비 오는 밤)에서 4장(따뜻한 열쇠와 새 출발)으로 배경 톤이 자연스럽게 이어지도록 구성했다.
- 시작 처리(`POST /story/complete`)와 초기 자금·첫 건물 생성 규칙은 변경하지 않았다.
- 자바스크립트가 비활성화된 환경에서도 그림 4장과 `청주 원룸 받고 시작하기` 버튼이 그대로 보이도록 점진적 향상(`data-story-interactive="true"`) 방식을 적용했다.

## 2. 변경 파일
- `src/main/resources/templates/story.html`: 4장 슬라이드 마크업(말풍선과 중복되지 않는 짧은 한 줄 설명), 진행 표시(`1 / 4`), 건너뛰기(마지막 장 이동), 이전/다음, `POST /story/complete` 시작 폼 구성.
- `src/main/resources/static/story-scene.css`: 무JS 세로 폴백 및 JS 활성 풀스크린 2단/모바일 세로 스택 정사각 액자 레이아웃, 1~4장 단계별 배경 톤, `prefers-reduced-motion` 대응.
- `src/main/resources/static/story-scene.js`: 클릭·`Enter`·`Space`·`ArrowRight`/`ArrowLeft` 넘기기, 건너뛰기(4/4 이동 전용), 마지막 장 진입 직후 450ms 연타 오제출 방지(`START_GUARD_MS`), 최초 사용자 조작 이후 기존 효과음(`deal-paper`, `deal-keys`, `ui-click`) 재생.
- `src/main/resources/static/styles.css`: `story.html`에서만 쓰던 미사용 `.story-page`, `.story-head`, `.story-grid`, `.story-card`, `.story-image`, `.story-action` 정리(`.story-comic-*` 유지).
- `src/test/java/com/game/buildingstory/web/OpeningStoryPageTests.java`: `/story` 무JS 마크업(4장 이미지·시작 폼) 및 `POST /story/complete` 리다이렉트·첫 건물 생성 테스트 추가.

## 3. 검증 내역
- Java 테스트: `OpeningStoryPageTests`, `CharacterSettingsTests` 통과.
- JS 테스트: `node --test src/test/js/*.test.mjs` 34건 통과.
- 실브라우저(임시 포트 `18471`, 임시 H2 DB) 전체 흐름·캡처 검증:
  - 신규 가입 → 인물 자동 설정 → `/story` → 넘기기/이전(`ArrowRight`/`ArrowLeft`) → 건너뛰기(4/4 이동) → 450ms 연타 가드 차단 확인(`/story` 유지) → `청주 원룸 받고 시작하기` 클릭 → `/play?target=%2Fmain` 진입 확인.
  - 무JS 환경(`setScriptExecutionDisabled(true)`)에서 4장 이미지와 시작 버튼 모두 표시 확인.
  - `1300×820`, `1300×600`, `1920×1000`, `390×844` 캡처 10건: 말풍선·얼굴 무잘림, `overlapArea: 0`, `overflowX/Y: false`, 콘솔 오류 0건.

## 4. 독립 리뷰 상태
- 구현자: Gemini (`opening-story` 브랜치)
- 독립 리뷰어: Claude. 2건 반영, 내용은 [payoff-opening-scenes.md](payoff-opening-scenes.md)의 "첫 이야기 화면 리뷰" 참고
