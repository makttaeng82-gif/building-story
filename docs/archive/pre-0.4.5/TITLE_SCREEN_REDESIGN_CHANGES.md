# 타이틀·로그인 화면 5분할 게임 타이틀 UI 개편 변경 내역

- 작업일: 2026-12-06
- 배경: 기존 단순 카드형 로그인/세이브 선택 화면을 풀스크린 5분할 게임 타이틀 화면으로 개편하고, 자동 저장 상태와 최근 세이브 정보를 한눈에 볼 수 있게 개선.
- 호환성: DB 스키마 및 기존 POST 엔드포인트(`/local-saves/new`, `/local-saves/continue`, `/login`, `/register`)를 그대로 유지해 기존 세이브 파일(`building-story.mv.db`)과 100% 호환.

---

## 추가·수정된 파일 목록

### 1. 타이틀 아트워크 (`src/main/resources/static/assets/title/`)
- `real-estate.jpg`: 부동산 (하단 원룸 → 오피스텔 → 아파트 → 주상복합 → 최상단 초호화 빌딩 수직 성장 키아트)
- `stocks.jpg`: 주식 (다크 금융가 야경 + 3D 글래스 캔들스틱 차트 키아트)
- `enterprise.jpg`: 기업 (글로벌 대기업 본사·임원실 타워 키아트)
- `wealth.jpg`: 자산 (현금 지폐와 황금 코인이 비처럼 쏟아지는 럭셔리 키아트)
- 우측 5분할 스트립 배치: `부동산` · `주식` · `기업` · `자산` · `비서`(`/assets/secretaries/secretary-6.png`, 제일 오른쪽 배치).
- 추후 원하시는 이미지로 교체할 때는 `static/assets/title/`의 파일을 교체하면 바로 반영됨.

### 2. `src/main/resources/static/title-screen.css` (신규)
- 좌측 320px 다크 타이틀 메뉴 사이드바 + 우측 풀스크린 5분할 세로 스트립 레이아웃.
- `이어하기` 메인 강조 버튼, `자동 저장` 상태 표시, 우측 하단 `최근 진행 · 자동 저장` 플로팅 요약 카드, `새 게임`/`불러오기` 다크 `<dialog>` 모달 및 모바일 반응형 스타일 정의.

### 3. `src/main/java/com/game/buildingstory/web/LocalSaveController.java`
- `GET /login`에서 `latestSave`(가장 최근 저장 슬롯 `Player`) 모델 속성 추가.

### 4. `src/main/resources/templates/local-saves.html`
- 로컬 실행(`BuildingStory.exe`) 전용 게임 타이틀 화면으로 개편:
  - `이어하기` (최근 세이브 이름·날짜·현금 표시 + 클릭 즉시 이어하기)
  - `새 게임` (다크 모달에서 저장 이름 입력 후 시작)
  - `불러오기` (다크 모달에서 슬롯별 이름·날짜·도시·칭호·현금을 확인하고 이어하기)
  - 우측 5분할 테마 스트립 + 우측 하단 `최근 진행 · 자동 저장` 요약 카드.

### 5. `src/main/resources/templates/login.html` & `src/main/java/com/game/buildingstory/web/AuthController.java`
- 일반 웹 실행 모드에도 동일한 5분할 풀스크린 타이틀 디자인 적용 (좌측 `이어하기(로그인)` / `새 게임(가입)` 탭 전환 폼).
- **`아이디·비밀번호 저장`** 및 **`자동 로그인`** 체크박스 추가(`localStorage` 기반).
- `AuthController.logout()`에서 `loggedOut` FlashAttribute를 전달해 로그아웃 직후 자동 로그인으로 재진입되는 무한 루프 방지.
