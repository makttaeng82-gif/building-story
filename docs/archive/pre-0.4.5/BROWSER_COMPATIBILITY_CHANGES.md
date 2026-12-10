# 브라우저 호환성 및 로컬 실행 상호작용 개선 변경 내역

- 작업일: 2026-12-06
- 배경: Windows 로컬 실행 배포판(`BuildingStory.exe`, `local-game` 프로파일)에서 네이버 웨일을 제외한 다른 브라우저(크롬·엣지·사파리·파이어폭스 등)에서 상호작용이 원활하지 않다는 피드백 대응.
- 원칙: 게임 비즈니스 로직(Service/Domain/DB)은 변경하지 않고, 프론트엔드 방어 코드 및 로컬 요청 필터 호환성만 보완.

---

## 수정된 파일 목록

### 1. `src/main/resources/templates/main.html`
- **초기 인라인 스크립트 (`<head>` 내 `<script>`)**:
  - `window.sessionStorage.getItem("buildingStory.scrollY")` 호출을 `try/catch`로 감싸 저장소 접근이 제한된 브라우저에서 예외가 발생하지 않도록 수정.
  - `html.restore-scroll-pending`(`body { visibility: hidden; }`)이 모듈 스크립트 로딩 지연·실패 시 영구히 남지 않도록 1초 후 자동 해제하는 `setTimeout` 안전 폴백 추가.
- **스크립트 캐시 버스팅**:
  - `<script type="module" src="/app.js?v=help-v1">` → `/app.js?v=compat-v1`으로 변경.

### 2. `src/main/resources/templates/info.html`
- **스크립트 캐시 버스팅**:
  - `<script type="module" src="/app.js?v=help-v1">` → `/app.js?v=compat-v1`으로 변경 (`main.html`과 동일 버전 유지).

### 3. `src/main/resources/static/app.js`
- **저장소 안전 래퍼 추가**:
  - `readStorage(storage, key)`, `writeStorage(storage, key, value)`, `removeStorage(storage, key)` 헬퍼 함수 추가.
  - 파일 내 모든 직접 `localStorage` / `sessionStorage` 호출을 위 안전 헬퍼로 교체하여, 추적 방지·쿠키 차단·시크릿 모드 등에서 `SecurityError`로 `app.js` 초기화가 중단되는 문제 방지.
- **5초 자동 리로드(`/tick`)와 일반 폼 제출 간 경합 방지**:
  - `document` `submit` 리스너 추가: `event.defaultPrevented`가 아니고 `dialog` / 비동기 폼(`data-stock-exchange-form`, `data-shortcut-form`)이 아닌 일반 폼 제출 시 `navigating = true`를 설정해 제출 직전 5초 리로드가 요청을 취소하는 현상 방지.
  - `window` `pageshow` 리스너에서 `navigating = false` 복구 처리 추가(뒤로가기 bfcache 대응).
- **최근 기록 패널 기본값 변경 (`setupRecordPanel`)**:
  - 기존: `localStorage`에 `"true"`가 저장된 경우만 고정(`docked`), 기본값은 `position: fixed` 떠다니는 모드 → 1700px 초과 모니터에서 우측 비서 패널/버튼을 가리는 문제.
  - 변경: `readStorage(window.localStorage, RECORD_PANEL_DOCKED_KEY) !== "false"`로 변경하여 기본값을 고정(`docked`)으로 두고, 사용자가 "따라오기" 버튼을 눌렀을 때만 떠다니는 모드로 전환.
- **`form.requestSubmit()` 폴백 (`setupCompanyCommandConfirmation`)**:
  - `typeof form.requestSubmit === "function"` 체크 후 미지원 브라우저에서는 `form.submit()`으로 폴백.

### 4. `src/main/resources/static/app-ui.js`
- **`form.requestSubmit()` 폴백 (`confirmSubmit` 클릭 핸들러)**:
  - 확인 모달 제출 시 `typeof form.requestSubmit === "function"` 체크 후 미지원 브라우저에서는 `form.submit()`으로 폴백.

### 5. `src/main/java/com/game/buildingstory/web/LocalGameRequestFilter.java`
- **로컬 호스트/오리진 허용 범위 확장 및 차단 로그 추가**:
  - 기존: `Host`가 `127.0.0.1:<port>`, `Origin`이 `http://127.0.0.1:<port>`인 경우만 허용하고 `Sec-Fetch-Site`가 `same-site`인 경우도 403 차단.
  - 변경:
    - 허용 `Host`: `127.0.0.1:<port>`, `localhost:<port>`, `[::1]:<port>`
    - 허용 `Origin`(존재 시): `http://127.0.0.1:<port>`, `http://localhost:<port>`, `http://[::1]:<port>`
    - `Sec-Fetch-Site`: `"cross-site"`만 차단 (`Host` + `Origin` 포트 일치 검증으로 외부 사이트 CSRF 차단은 유지).
    - 403 차단 시 `logger.warn(...)`으로 `method`, `uri`, `host`, `origin`, `secFetchSite`를 `game.log`에 기록하여 추후 진단 가능하도록 개선.

---

## 검증 결과
- `.\gradlew.bat test --console=plain` 실행 → **BUILD SUCCESSFUL** (기존 테스트 전체 통과).

## 배포 참고
- Windows 로컬 배포판(`BuildingStory.exe`)에 반영하려면 `scripts/package-windows.ps1`로 다시 패키징해야 합니다.
