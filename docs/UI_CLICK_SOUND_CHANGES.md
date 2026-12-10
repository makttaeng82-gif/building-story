# 버튼 클릭 효과음 (2026-12-10)

## 소리 파일

- 추가: `src/main/resources/static/assets/sfx/ui-click.mp3` (13,293 bytes, MP3/ID3)
- 원본: 사용자 제공 `Clean_casual_UI_butt_#2-1796898363478.mp3`
- URL에 `#`이 들어가면 조각(fragment)으로 잘리므로 `ui-click.mp3`로 이름을 바꿨다.

## 재생 규칙

- `game-audio.js`에 `playUiClickSound(force = false)` 추가.
- 기존 효과음 설정(`buildingStory.pref.soundFx`)과 볼륨(`soundVolume`)을 그대로 따른다. 볼륨 배율은 0.4.
- 45ms 스로틀: 연타해도 소리가 겹치지 않는다.
- 재생 실패(파일 없음, 자동재생 차단)는 조용히 무시한다.

## 연결 방식

- `app.js`의 캡처 단계 클릭 리스너에서 `button`만 처리한다.
  - `disabled`, `.locked` 버튼 제외
  - `data-no-click-sound` 제외
  - 효과음 미리 듣기 버튼(`data-sound-preview`) 제외 — 미리 듣기 소리와 겹치지 않게
- 링크(`<a>`)에는 재생하지 않는다. 요청 범위가 버튼이기 때문이다.

## 설정 패널

- 효과음 미리 듣기 그룹에 `클릭` 버튼을 추가했다(`data-sound-preview="click"`).
- 도움말의 "효과음 5종" 문구를 6종으로 갱신했다.

## 범위 밖

- 로그인·스토리·로컬 세이브 화면은 `app.js`를 로드하지 않아 클릭음이 없다.
- 폼 제출 버튼은 소리가 시작된 직후 페이지가 교체되며 잘릴 수 있다(soft reload 포함).
