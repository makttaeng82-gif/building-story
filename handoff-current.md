# Current Handoff

기준: 2026-12-12 · `v0.4.7` · 배포 브랜치 `codex/economy-rebalance`.

## 먼저 읽을 문서

- [0.4.7 패치노트](docs/RELEASE_NOTES_v0.4.7.md): 부동산·주식 부분 갱신, 주식 가로 넘침 수정, 주가 갱신 속도 개선.
- [0.4.6 패치노트](docs/RELEASE_NOTES_v0.4.6.md): 이전 배포 변경사항.
- [게임 기능과 코드 위치](docs/GAMEPLAY_AND_UI_HANDOFF.md): 기능별 구현 진입점.
- [Windows 로컬판](docs/windows-local-game.md): 실행·세이브 이전·배포.
- [콘텐츠 설계](docs/content-design/), [서비스 구조 요약](docs/service-logic/).
- [과거 기록](docs/archive/README.md): 이전 릴리스 노트와 변경·검토 기록. 현재 동작은 코드와 최신 패치노트를 우선한다.

## 실행과 배포

- 로컬 실행: `.\gradlew.bat bootRun` → `http://localhost:8080`. 세이브는 `data/building-story.mv.db`에 있다. 서버 코드를 수정하면 같은 포트와 세이브로 재시작한다.
- 테스트: `.\gradlew.bat test --console=plain`. 통합 테스트는 인메모리 H2를 사용한다.
- 버전은 [game-version.properties](src/main/resources/game-version.properties), [게임 안 패치노트](src/main/resources/static/patch-notes-modal.js), 릴리스 노트에 함께 반영한다.
- `scripts/build-release-jar.ps1 -Version x.y.z`로 생성한 버전 JAR을 GitHub 릴리스에 올린다. 저장소는 `makttaeng82-gif/building-story`. 기존 실행기의 자동 업데이트에는 새 EXE가 필요하지 않다.

## 시간 흐름 규칙

- 날짜 진행은 [GameService](src/main/java/com/game/buildingstory/service/GameService.java)의 tick 한 곳에서만 한다. 새 시간 기반 기능은 [DailyGameProcessor](src/main/java/com/game/buildingstory/service/time/DailyGameProcessor.java)에 연결한다.
- 일시정지는 시간만 멈춘다. 플레이어가 누르는 행동에 `isPaused()` 차단을 새로 넣지 않는다.
- 도시가 아닌 화면의 tick에서는 도시 이벤트의 표시와 일시정지만 미룬다.

## 문서 관리

- 현재 실행·설계·코드 안내만 활성 문서로 유지한다. 이전 버전 변경 기록은 보관함에 둔다.
- 릴리스 노트는 플레이어가 체감하는 변경을 담고, 코드와 문서가 어긋나면 현재 코드를 기준으로 확인한다.
- 새 검증 결과는 기존 세이브를 건드리지 않는 테스트와 함께 남긴다.
