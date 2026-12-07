# 인게임 도움말 모달 및 스포트라이트 튜토리얼 구현

## 변경 목적
- 상단 `도움말` 버튼(또는 단축키 `9`) 클릭 시 별도 HTML(`/info`) 페이지로 이동하지 않고, 현재 화면 위에서 게임 시간을 자동 일시정지한 채 검색·카테고리 탐색이 가능한 **도움말 모달**을 띄우도록 개선했습니다.
- 실제 게임 화면의 버튼과 영역을 하이라이트(스포트라이트)하며 8단계로 안내하는 **인터랙티브 튜토리얼**을 추가했습니다.

## 추가 및 수정 파일
1. **도움말 모달**
   - [main-help-modal.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-help-modal.html)
   - [help-modal.css](file:///D:/codex/gameproject/src/main/resources/static/help-modal.css)
   - [help-modal.js](file:///D:/codex/gameproject/src/main/resources/static/help-modal.js)
   - 기능: 실시간 키워드 검색, 7개 카테고리 탭(`처음 시작하기`, `부동산·매물`, `대출·자산`, `평판·도시·상점`, `비서·관리직원`, `주식·기업`, `화면·단축키`), 좌측 항목 목록 + 우측 상세 내용, 상단 `튜토리얼 다시 보기` 버튼 및 `/info` 전체 도감 링크 제공.
2. **스포트라이트 튜토리얼**
   - [main-spotlight-tutorial.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-spotlight-tutorial.html)
   - [spotlight-tutorial.css](file:///D:/codex/gameproject/src/main/resources/static/spotlight-tutorial.css)
   - [spotlight-tutorial.js](file:///D:/codex/gameproject/src/main/resources/static/spotlight-tutorial.js)
   - 기능: 실제 화면 요소(`.date-card`, `.status-grid`, `.skyline`, `.market-panel`, `.secretary-focus`, `.info-grid`, `.workspace-reports`, `.workspace-sections`)에 투명 컷아웃 하이라이트 테두리를 씌우고, 인접한 위치에 1/8 단계 카드 표시. `튜토리얼 자동으로 열지 않기` 설정(`localStorage`), `이전`/`다음`/`완료`, 키보드(`←`/`→`/`Esc`), `resize`/`scroll` 자동 위치 재계산 지원.
3. **연동 및 일시정지 동기화**
   - [workspace-navigation.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/workspace-navigation.html): `도움말` 탭을 모달 버튼(`data-help-modal-open`, `aria-haspopup="dialog"`)으로 변경(단축키 `9` 자동 연동), `설정` 메뉴에 `튜토리얼` 항목 추가.
   - [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html): CSS/프래그먼트 포함 및 `app.js?v=help-tutorial-v1` 갱신.
   - [main-beginner-guide.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-beginner-guide.html): 신규 게임 진입 시 스포트라이트 튜토리얼과 중복 자동 오픈되지 않도록 `data-auto-open="false"`로 조정.
   - [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js): `hasBlockingOverlay()`에 도움말 모달·스포트라이트 튜토리얼 추가해 열려 있는 동안 자동 시간 일시정지 보장.
