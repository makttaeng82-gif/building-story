# 연간 결산 리포트 · 자산 구성 도넛 차트 · 소프트 효과음 · 다크모드 비서 목록 정상화

## 변경 요약

### 1. 다크모드 `보유 비서 목록` 모달 정상화
- 다크모드(도시 · 주식 · 기업 전 뷰)에서 `보유 비서 목록` 모달의 `.secretary-card` 배경이 흰색으로 남아 글자가 보이지 않던 현상을 수정했습니다.
- 수정 파일:
  - `src/main/resources/static/city.css`
  - `src/main/resources/static/workspace-nav.css`
- 적용 내용:
  - `.secretary-card` 다크 배경(`#1d222e`), 본문/제목/수치 고대비(`#f8fafc`), 보조 라벨(`#94a3b8`), 도시 배치 `<select>`/`<option>` 다크 테마, `.help-dot` / `.help-popover` / `.gift-select-popover` 다크 스타일 적용.

### 2. `자산 흐름` 모달 — 자산 구성 도넛 차트 추가
- `순자산 추이` 영역을 2컬럼 그리드(`.net-worth-overview-grid`)로 확장해, 우측에 **자산 구성 도넛 차트**(`.asset-mix-card`)를 추가했습니다.
- 수정 파일:
  - `src/main/java/com/game/buildingstory/service/GameService.java` (`assetMix(Player)`, `AssetMixView`)
  - `src/main/java/com/game/buildingstory/web/GameController.java` (`/asset-flow`에 `assetMix` 모델 추가)
  - `src/main/resources/templates/fragments/main-asset-flow.html`
  - `src/main/resources/static/asset-flow.css`
- 표시 항목: 현금(개인+증권 예수금), 부동산 평가액, 주식 평가액의 비율(%)과 금액, 대출 잔액 요약.

### 3. 매년 1월 1일 「연간 결산 리포트」 모달
- 매년 1월 1일 정산 시 전년도 성과를 요약한 연간 결산 리포트를 발행하고 모달로 표시합니다.
- 수정 파일:
  - `src/main/java/com/game/buildingstory/domain/Player.java` (`lastAnnualReportYear`, `yearStartNetWorth`, `pendingAnnualReport` 컬럼 및 헬퍼 메서드)
  - `src/main/java/com/game/buildingstory/service/SettlementService.java` (1월 1일 정산 시 전년도 등급 `S/A/B/C`, 순자산 증감액/증감률, 보유 건물 수, 1월 순월세, 올해의 효자 건물 계산 및 저장)
  - `src/main/java/com/game/buildingstory/service/GameService.java` (`annualReportView(Player)`, `AnnualReportView`, `dismissAnnualReport(long)`)
  - `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java` (`annualReport` 모델 추가)
  - `src/main/java/com/game/buildingstory/web/GameController.java` (`POST /annual-report/dismiss`)
  - `src/main/resources/templates/fragments/main-modals.html` (`data-annual-report-modal`)
  - `src/main/resources/static/city.css`, `src/main/resources/static/workspace-nav.css`
  - `src/main/resources/static/app.js` (`hasBlockingOverlay()`에 `[data-annual-report-modal]` 추가, 모달 표시 시 연간 결산 팡파르 재생)
- 주의사항: 기존 다년차 시뮬레이션 단위 테스트가 멈추지 않도록 서버측 `player.pause()`는 호출하지 않고, 클라이언트 `hasBlockingOverlay()`로만 자동 진행을 일시 정지합니다.

### 4. 실제 MP3 효과음(11종) + 소프트 폴백 오디오 + 설정 UI
- 사용자 제공 실제 MP3 효과음 11종을 `src/main/resources/static/assets/sfx/`에 설치하고, `game-audio.js`에서 우선 재생(실패 시 또는 전용 파일이 없는 지출·연간 결산은 Web Audio API 소프트 톤으로 폴백)하도록 구성했습니다.
- 설치된 효과음 자산 (`src/main/resources/static/assets/sfx/`):
  - `pet-ragdoll-1.mp3` ~ `pet-ragdoll-3.mp3` (렉돌 고양이 3종 랜덤, 연속 중복 방지)
  - `pet-pomeranian-1.mp3` ~ `pet-pomeranian-3.mp3` (포메라니안 3종 랜덤)
  - `pet-piglet-1.mp3` ~ `pet-piglet-3.mp3` (아기 돼지 3종 랜덤)
  - `cash-gain.mp3` (입금 효과음)
  - `auction-gavel.mp3` (경매 모달 등장 효과음)
- 신규/수정 파일:
  - `src/main/resources/static/game-audio.js` (`playCashGainSound`, `playCashLossSound`, `playAuctionSound`, `playPetHappySound(species)`, `playAnnualFanfareSound`)
  - `src/main/resources/static/city-atmosphere.js` (현금 증가/감소 연출 시 효과음 연동)
  - `src/main/resources/static/screen-pet.js` (펫 클릭 시 현재 펫 종류에 맞는 3종 울음소리 랜덤 재생)
  - `src/main/resources/static/app.js` (경매 모달·연간 결산 모달 등장 시 효과음 연동)
  - `src/main/resources/templates/fragments/workspace-navigation.html` (`게임 설정 → 화면 · 연출`에 효과음 ON/OFF, 볼륨 슬라이더, `입금 · 지출 · 경매 · 펫 · 연간 결산` 미리 듣기 버튼 추가)
  - `src/main/resources/static/navigation-shortcuts.js` (`buildingStory.pref.soundFx`, `buildingStory.pref.soundVolume`, 5종 미리 듣기 연동)
  - `src/main/resources/static/asset-flow.css` (`--flow-surface: var(--flow-panel)` 정의로 다크모드 설정 창 버튼/드롭다운 가시성 정상화)
  - `src/main/resources/templates/main.html` (CSS/JS 캐시 버스팅 쿼리 갱신)

### 5. 무중단 배경음악(BGM) 외곽 쉘(`/play`) · 4곡 순환 선택
- `src/main/resources/static/assets/bgm/`: `bgm-1.mp3`(산뜻한 라운지), `bgm-2.mp3`(차분한 피아노), `bgm-3.mp3`(셋은 하나 · 우정 락), `bgm-4.mp3`(햄버거 도전 · 펑크 랩) 설치.
- 신규/수정 파일:
  - `src/main/java/com/game/buildingstory/web/GameController.java` (`GET /play` → `play-shell`)
  - `src/main/resources/templates/play-shell.html` (바깥 창에서 BGM을 영구 재생하고 내부 전체화면 `<iframe id="gameFrame">`에서 기존 게임 화면 실행 — 날짜 진행·탭 전환 시 0ms 무중단)
  - `src/main/resources/static/bgm-tracks.js` (`BGM_CATALOG` 중앙 카탈로그 — 추후 BGM 추가 시 1줄 추가로 자동 반영)
  - `src/main/resources/static/bgm-host.js` (외곽 쉘 전용 무중단 BGM 플레이어, `postMessage` 제어, URL 동기화)
  - `src/main/resources/static/game-audio.js` (`/play` 내부에서는 `window.top.postMessage` 브릿지, `?direct=1` 단독 진입 시 로컬 폴백)
  - `src/main/resources/templates/main.html` (직접 `/main` 진입 시 자동으로 `/play?target=...` 쉘로 감싸기 — MockMvc 테스트 무영향)
  - `src/main/resources/templates/fragments/workspace-navigation.html`, `navigation-shortcuts.js`, `workspace-nav.css` (BGM 순환 목록 체크박스 멀티선택 + 곡별 `▶` 즉시 재생 버튼 + 상단 원클릭 음소거/다음곡 미니 컨트롤 + 설정 드롭다운 현재 곡 표시)

### 6. 무깜빡임 더블 버퍼링 확장 · LIVE 전광판 연속성 · 연간 결산 이력 · 반응형 보강
- **더블 버퍼링 스왑 (`play-shell.html`, `bgm-host.js`, `app.js`)**: 날짜 진행(`/tick`), `일시정지/진행 재개` 및 `Space`, 도시 탭 전환(`/city`), 콘텐츠 탭(`주식`/`기업`) 전환을 숨겨진 백버퍼 iframe에서 완전 렌더 후 단일 프레임 교체. 로그아웃(`/login`) 시 `/play` 쉘 자동 해제 및 BGM 정지.
- **연속성 보강**: LIVE 속보 전광판(`.news-ticker-track`)을 벽시계 위상(`(Date.now()/1000) % 34`)으로 동기화, 화면 펫(`screen-pet.js`) 위치를 `sessionStorage`로 유지.
- **역대 연간 결산 성적표 아카이브**: `Player.annualReportHistory` + `GameService.annualReportHistory(Player)` + `main-asset-flow.html` 하단에 최근 20년 결산 성적표 누적 표시.
- **반응형 보강**: `asset-flow.css`, `workspace-nav.css`에 좁은 창(화면 분할) 대응 브레이크포인트 추가.

### 7. 화면 펫 풀 애니메이션(3종 × 6모션) · 힐링 육성(A안) · 상황별 꿀팁 대사
- 펫 3종(렉돌·포메라니안·아기돼지) 각 6모션 GIF 총 18종 연동 (`screen-pet.js`, `screen-pet.css`).
- **힐링 육성 (하트 포인트 `♥` 기반, `localStorage` `buildingStory.petState.v2` 종별 분리 저장)**:
  - 일반 클릭: 쓰다듬기 (`♥ +1`, `EXP +2`, 펫별 3종 랜덤 울음소리 + 상황별 꿀팁 대사)
  - 우클릭 또는 호버 시 `🐾` 버튼: **펫 케어 미니 카드** 오픈 (이름 짓기, Lv.1~10 친밀도·포만감 게이지, `🍖 간식 주기`, `🎾 놀아주기`, `🌙 재우기`, `Lv.3` 전용 특기 해금, `Lv.5` 산책 중 행운 발견, `Lv.10` 황금 왕관 `👑`).
- **상황별 스마트 꿀팁 대사**: 수리 대기 건물, 85% 급매, 보유 현금 1억 이상, 주식/기업 화면, 배고픔 상태에 따라 실질적으로 도움이 되는 팁을 펫 말투로 안내.
