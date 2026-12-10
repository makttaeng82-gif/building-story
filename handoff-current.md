# Current Handoff

기준: 2026-12-10, `D:\codex\gameproject` 작업 트리. 아래 값은 이 날짜에 코드와 명령으로 확인한 것이다.

## 먼저 읽을 것

1. 이 파일 — 현재 상태와 규칙.
2. [docs/GAMEPLAY_AND_UI_HANDOFF.md](docs/GAMEPLAY_AND_UI_HANDOFF.md) — 기능별 현재 구현 위치. 2026-12-07 기준이라 버전 표기 등 일부는 낡았다.
3. [docs/GEMINI_HANDOFF_AFTER_V0.3.8.md](docs/GEMINI_HANDOFF_AFTER_V0.3.8.md) — 0.3.9 배포 내용과 아직 커밋하지 않은 변경.
4. [docs/STOCK_NEWS_GEMINI_HANDOFF.md](docs/STOCK_NEWS_GEMINI_HANDOFF.md) — 주식 뉴스 현황과 남은 과제.

`docs/archive/`는 참조하지 않는다. `handoff-summary.txt`는 인코딩이 깨져 있어 사용하지 않는다(archive에 보관).

## 저장소 상태

| 항목 | 값 |
|---|---|
| 브랜치 | `codex/economy-rebalance` @ `b80b9f5` · 태그 `v0.4.1` 배포 완료 · 릴리스 JAR `build/release/building-story-v0.4.1.jar` |
| `main` | `60b984c`, 이 브랜치보다 19커밋 뒤 — main 기준으로 판단하지 않는다 |
| 미커밋 변경 | 37개 파일: 예약 매도 부분 체결 + 일시정지 행동 해제 + 확인 모달 Enter 통일 + 대화형 경매 1단계 (아래 참조) |
| 문서 정리 | 2026-07 학습·핸드오프 문서를 `docs/archive/`로 이동 (커밋 `bf2c1a9` 이후 첫 문서 커밋) |
| 서버 | 정지 상태 (8080 리스너 없음) |
| 테스트 | 전체 369 개 통과, 실패·건너뜀 0 (2026-12-10 실행) |

## 실행과 검증

- 실행: `.\gradlew.bat bootRun` → `http://localhost:8080`. 세이브는 `data/building-story.mv.db` (H2 file).
- 테스트: `.\gradlew.bat test --console=plain`. 테스트는 인메모리 H2를 쓰므로 세이브 파일을 건드리지 않는다.
- 서버 코드를 바꾸면 **같은 포트·같은 세이브**로 재시작하고 응답을 확인한다. UI·문서만 바꾼 경우 배포용 실행파일을 새로 만들지 않는다.
- 계정 규칙: 아이디 2~20자, 비밀번호 4자 이상.
- `gh` CLI 없음. push 후 GitHub 웹에서 릴리스한다. 저장소: `makttaeng82-gif/building-story`.

## 시간 흐름 규칙

- 날짜를 올리는 곳은 [GameService.processTick](src/main/java/com/game/buildingstory/service/GameService.java#L158) 한 곳뿐이다.
- 같은 게임 시간을 쓰는 새 콘텐츠는 [DailyGameProcessor](src/main/java/com/game/buildingstory/service/time/DailyGameProcessor.java) 구현을 추가한다. 날짜를 직접 올리면 안 된다.
- 처리 순서: `100` 정산·매물·칭호 → `150` 상장기업 → `200` 경매 게이트 → `275` NPC 신규상장 → `300` 주가·뉴스·예약주문 → `350` 기업 개방 → `400` 도시 이벤트·경매.
- `view != city`인 tick은 `deferCityEvents=true`. 도시 이벤트는 저장만 하고 표시·일시정지를 미룬다.
- **일시정지는 시간만 멈춘다.** 플레이어가 누르는 행동에 `isPaused()` 차단을 새로 넣지 않는다. 차단이 남아 있어야 하는 곳은 tick 경로뿐이다.

## 핵심 수치 (현재 코드 기준)

- 주식 해금: 평판 8,250 이상 + 순자산 30억 이상 → 2일 뒤 계좌 개설 이벤트. `Seoul 해금 후`가 아니다.
- 매매 수수료 0.3% 올림. (예전 문서의 0.5%는 2026-07-21 `836b446` 이전 값)
- 주가 갱신 5일 주기, 초기 NPC 15종목(업종 5 × 3) + 신규상장 후보 16개 + 플레이어 기업.
- 예약 주문: 플레이어당 최대 15건. 지정가 매수·익절·손절. 체결 조건은 등호가 아닌 부등호(익절 현재가 ≥ 목표가, 손절 현재가 ≤ 목표가).
- 도시 해금은 시간이 아니라 평판 임계값이다: 청주 40~190, 세종 375~, 대전 1,725~, 부산 4,500~, 인천 10,125~, 서울 19,500~, 기업가 자격 37,500.

## 미커밋 변경 (0.4.0 배포분)

### 1. 예약 매도 부분 체결

- [StockLimitOrderService.java](src/main/java/com/game/buildingstory/service/StockLimitOrderService.java#L95) — 일시정지 시 중단, 오래된 주문 우선 처리, 유동성 상한 부분 체결, 물량 0이면 주문 유지(알림 없음).
- [StockLimitOrder.java](src/main/java/com/game/buildingstory/domain/StockLimitOrder.java#L85) — `keepRemainingQuantity()`. 스키마 변경 없음.
- [main-stock-panel.html](src/main/resources/templates/fragments/main-stock-panel.html) — 예약 목록에 목표가·남은 수량, 선택 종목에 현재가·상태 배지(`목표가 미도달`, `조건 충족 · 매도 가능 물량 없음`, `조건 충족 · 현재 최대 N주 매도 가능` 등).
- [stock-enhancements.js](src/main/resources/static/stock-enhancements.js), [stock.css](src/main/resources/static/stock.css), [app.js](src/main/resources/static/app.js), [main.html](src/main/resources/templates/main.html) — 프리셋 가격 반올림 제거, 요약 문구 교체, 캐시 버스터 갱신.
- 테스트: [BuildingStoryApplicationTests.java](src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java#L2178) 부분 체결·잔량 재시도와 가격 점프 2건, [NpcCompanyListingServiceIntegrationTests.java](src/test/java/com/game/buildingstory/service/NpcCompanyListingServiceIntegrationTests.java) 예약 목록 렌더링.

### 2. 일시정지 중 행동 제한 해제

일시정지는 시간만 멈춘다. v0.3.9에서 사치품·선물만 허용했던 것을 전 행동으로 확대했다. 상세는 [PAUSE_ACTION_RELAXATION_CHANGES.md](docs/PAUSE_ACTION_RELAXATION_CHANGES.md).

- 서버: `isPaused()` 차단 제거 — [BuildingTradeService](src/main/java/com/game/buildingstory/service/BuildingTradeService.java)(건물 매수·매도·수리·임대료·보증금 모드·리모델링), [LoanService](src/main/java/com/game/buildingstory/service/LoanService.java), [ShopService](src/main/java/com/game/buildingstory/service/ShopService.java)(기부), [StockService](src/main/java/com/game/buildingstory/service/StockService.java)(매수·매도), [NpcIpoSubscriptionService](src/main/java/com/game/buildingstory/service/NpcIpoSubscriptionService.java), [PropertyManagementService](src/main/java/com/game/buildingstory/service/PropertyManagementService.java), [GameService](src/main/java/com/game/buildingstory/service/GameService.java)(비서 제안).
- UI: 템플릿 5개의 `disabled`/`일시정지` 라벨 제거, 도시 탭 안내 칩과 CSS 삭제, `app.js` 주문 버튼, 도움말 공모주 문구. 캐시 버전 `pause-relax-v1`.
- 테스트: `pausedPlayerCanBuyAndSellStock`(기존 차단 테스트 대체), `pausedPlayerCanRepairRepayLoanAndDonate`.

### 3. 확인 모달 Enter 키 통일

건물 판매 확인에만 있던 Enter 확정을 공용 확인창·이벤트 모달·경매 결과·연간 리포트에 적용했다. 상세는 [KEYBOARD_ENTER_CONFIRM_CHANGES.md](docs/KEYBOARD_ENTER_CONFIRM_CHANGES.md).

- [app-ui.js](src/main/resources/static/app-ui.js) — `setupDecisionEnterKeys()` 추가, 공용 확인창 포커스를 취소에서 확인으로 변경, 확인창에서 Space 기본 동작 차단.
- 주 버튼에 `Enter ↵` 캡 표시(공용 확인창·이벤트 모달·경매 결과·연간 리포트), 라벨 span 분리로 캡이 지워지지 않게 처리.
- 경매 입찰(3택)·비서 고용 제안(2택)·특수임대(서명 필수)는 제외.

### 4. 대화형 경매 1단계

경매를 확률 3버튼에서 경쟁자와 대화하는 라운드 경매로 바꿨다. 기획 [AUCTION_DIALOGUE_DESIGN.md](docs/content-design/AUCTION_DIALOGUE_DESIGN.md), 구현 기록 [AUCTION_DIALOGUE_CHANGES.md](docs/AUCTION_DIALOGUE_CHANGES.md).

- [AuctionBidder.java](src/main/java/com/game/buildingstory/domain/AuctionBidder.java) 신규, [AuctionEvent.java](src/main/java/com/game/buildingstory/domain/AuctionEvent.java)에 라운드·현재가·로그 필드 추가.
- [AuctionService.java](src/main/java/com/game/buildingstory/service/AuctionService.java) — `open/raiseBid/passTurn/withdraw`, 경쟁자 턴, 비서 소문, 참가비 0.3%, 발생률 1.5%. 레거시 `bid(rate)`는 그대로 유지.
- 화면: [main-modals.html](src/main/resources/templates/fragments/main-modals.html) 대화 패널, [styles.css](src/main/resources/static/styles.css)·[city.css](src/main/resources/static/city.css) 스타일, 캐시 `auction-dialogue-v2`.
- 발화자별 말풍선 대화, 경매사 호가 교차 진행, 대사 풀 확장, 경쟁자 카드는 페르소나 한 줄, 첫 화면은 즉시·참여 후 1초 간격, 경쟁자 1명일 때 관망 차단, 낙찰 후 서명·도장 단계.
- 남은 일: 대사 63줄, 연출, 경매 시뮬레이션(발생률·참가비 확정).

## 배포 절차

1. `scripts/build-release-jar.ps1 -Version x.y.z` → `build/release/building-story-vx.y.z.jar`.
2. 버전 3종을 함께 갱신한다: `src/main/resources/game-version.properties`, `src/main/resources/static/patch-notes-modal.js`, `docs/RELEASE_NOTES_vx.y.z.md`. 패치노트는 실행기 버전과 문자열이 일치할 때만 1회 표시된다.
3. GitHub 릴리스 생성 후 JAR 업로드. 기존 실행기는 자동 업데이트된다. 세이브는 JAR에 포함하지 않는다.

## 남은 작업

1. **0.4.1 배포 완료** — 커밋 `b80b9f5`, 태그 `v0.4.1`, GitHub 릴리스 JAR 업로드 완료. 다음 배포는 `scripts/build-release-jar.ps1` → 커밋 → 태그 → `gh release create`.
2. **주식 뉴스** — [STOCK_NEWS_GEMINI_HANDOFF.md](docs/STOCK_NEWS_GEMINI_HANDOFF.md) §4의 3건: 상장 플레이어 기업 배당 공시 누락, 업종 뉴스 발행 제한에 타 분류 혼입, 피드 조회 범위·체감 빈도.
3. **경제 밸런스** — 2026-07 시뮬레이션 기준 제안(청주·세종 자본 형성, 반복 임대 평판, 트레이딩 수익 비중 56.2%→50% 이하). 그 뒤 주식·기업 콘텐츠가 추가됐으므로 같은 시드로 **재측정이 먼저**다.

## 문서 규칙

- md는 UTF-8로 읽고 쓴다.
- 기능 변경 기록은 `docs/*_CHANGES.md`에 남긴다. 릴리스 노트는 `docs/RELEASE_NOTES_vX.md`.
- 소스를 그대로 복사한 학습 문서는 다시 만들지 않는다. 코드가 바뀌면 즉시 낡고, 링크와 수치가 어긋난다.
- 문서의 수치와 현재 코드가 다르면 **코드가 우선**이다. 문서를 고칠 때 근거 커밋을 함께 확인한다.
