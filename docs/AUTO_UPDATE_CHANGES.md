# GitHub Releases 기반 원클릭 JAR 자동 업데이트 구현 내역

- 작업일: 2026-12-07
- 대상 저장소: `makttaeng82-gif/building-story` (Public)
- 목적: 매번 200MB+ ZIP 전체를 주고받고 `data` 폴더를 수동 복사하던 번거로움을 없애고, 런처에서 최신 버전을 자동 감지해 `app/`의 JAR 파일만 안전하게 교체·재실행하도록 구현.

---

## 추가·수정된 파일 목록

### 1. `src/main/resources/game-version.properties` (신규)
- `version=0.1.0`, `repository=makttaeng82-gif/building-story` 관리.

### 2. `src/main/java/com/game/buildingstory/desktop/LocalGameUpdater.java` (신규)
- `checkLatestRelease()`: GitHub Releases API(`/releases/latest`)를 타임아웃 3~5초로 조회해 최신 버전과 `.jar` 다운로드 URL을 확인(오프라인·릴리스 없음 시 조용히 무시).
- `downloadUpdateJar()`: 새 JAR을 `app/building-story-update.jar.tmp`로 내려받고 크기(≥1MB) 및 ZIP 매직바이트(`PK`) 무결성 검증.
- `launchSwapHelper()`: UTF-8 BOM PowerShell(`.ps1`) 헬퍼로 현재 PID 종료 대기(`Get-Process` + `Start-Sleep`) → 기존 JAR `.bak` 백업 → 새 JAR 교체(최대 20회 재시도, 실패 시 자동 복구) → `BuildingStory.exe` 자동 재실행 (`data/` 세이브 폴더 유지, `data/updater.log` 로그 기록).

### 3. `src/main/java/com/game/buildingstory/desktop/LocalGameLauncher.java`
- 런처 실행 시 현재 버전(`v0.1.0`) 표시 및 백그라운드 업데이트 확인.
- 새 버전 감지 시 `vX.Y.Z 자동 업데이트` 버튼 표시 → 클릭 시 확인 후 다운로드·교체·자동 재시작.

### 4. `src/main/java/com/game/buildingstory/web/LocalSaveController.java` & `local-saves.html`
- 로컬 타이틀 화면 좌측 상단 배지에 현재 앱 버전(`v0.1.0`) 표시.

### 5. `scripts/build-release-jar.ps1` (신규)
- 향후 업데이트 배포용 스크립트:
  ```powershell
  powershell -ExecutionPolicy Bypass -File scripts\build-release-jar.ps1 -Version 0.1.1
  ```
- 실행 시 `game-version.properties` 버전 자동 갱신 → `bootJar` 빌드 → `build/release/building-story-v0.1.1.jar` 생성 → GitHub Releases 업로드 URL 출력.

### 6. `src/test/java/com/game/buildingstory/desktop/LocalGameUpdaterTests.java` (신규)
- 시맨틱 버전 정규화 및 비교 단위 테스트 추가.

---

## 인게임 업데이트 배지 & 패치노트 모달 추가

### 1. `LocalGameUpdater.java` & `LocalGameLauncher.java`
- `UpdateInfo`에 GitHub Release `name`(제목)과 `body`(패치노트) 파싱 추가.
- 15분 TTL 캐시(`cachedLatestRelease()`) 및 런처 런타임 핸들 등록(`registerRuntime`)으로 인게임에서 `triggerInGameAutoUpdate()` 호출 가능.

### 2. `LocalSaveController.java`
- `GET /local-updates/status`: 현재 버전, 새 버전 유무, 제목, 패치노트, 다운로드 지원 여부 JSON 반환.
- `POST /local-updates/apply`: 인게임 원클릭 자동 업데이트 실행.

### 3. `workspace-navigation.html`, `main.html`, `workspace-nav.css`, `app.js`, `local-saves.html`, `title-screen.css`
- 새 버전 감지 시 인게임 상단 `설정` 옆에 **`vX.Y.Z 업데이트`** 배지(`.workspace-update-pill`) 표시.
- 인게임 `설정` 드롭다운에 **`버전 확인 (vX.Y.Z)`** 버튼(`data-local-update-check`) 추가 → 언제든 `?force=true`로 최신 버전 여부를 직접 확인 가능.
- 로컬 타이틀 화면(`local-saves.html`) 좌측 하단에도 **`vX.Y.Z · 최신 버전` / `vX.Y.Z 업데이트 있음`** 버튼과 전용 패치노트 모달(`#titleUpdateDialog`) 추가.
- 배지/버튼 클릭 시 전용 **패치노트 `<dialog>` 모달**이 열리며 패치노트 열람 및 `지금 업데이트` 원클릭 적용 지원.
