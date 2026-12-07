# 편의성 · 전략성 · 도움말/튜토리얼 통합 업그레이드 패치

## 반영 항목
1. **도시 탭 폭등(▲)/폭락(▼) 뉴스 배지 & 해금 남은 평판 안내**
   - [GameService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/GameService.java#L933-L970): `allOwnedBuildings`, `cityUnlockHint`, `nextCityUnlockSummary` 추가.
   - [workspace-navigation.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/workspace-navigation.html): 각 도시 탭에 활성 부동산 뉴스 배지(`▲` 폭등 / `▼` 폭락) 및 잠긴 도시의 남은 평판/퇴사 조건 표시.
   - [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html): 상단 `평판` 카드에 다음 도시 해금까지 남은 조건 한 줄 요약 추가.
2. **배속 조절(`1x` / `2x`) + `Space` 일시정지 단축키**
   - [workspace-navigation.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/workspace-navigation.html), [workspace-nav.css](file:///D:/codex/gameproject/src/main/resources/static/workspace-nav.css), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)
   - `1x`(5초=1일) / `2x`(2.5초=1일) 전환 스위치(`localStorage` 유지) 및 `Space` 키로 일시정지/재개 토글 지원.
3. **전체 도시 보유 건물 통합 포트폴리오 비교 (`보유 건물 비교` 모달 업그레이드)**
   - [MainPageModelAssembler.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java), [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html), [styles.css](file:///D:/codex/gameproject/src/main/resources/static/styles.css), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)
   - `현재 도시` / `전체 도시` 필터 탭과 4열 합계 요약(`총 구매가`, `총 현재 시세`, `총 평가손익 (+XX.X%)`, `총 월세`) 추가.
   - 각 건물별 `판매 확인` 버튼은 기존 Codex 매각 미리보기 모달(`/buildings/{id}/sale-preview`)과 그대로 연동.
4. **매월 1일 월간 결산 한 줄 요약 알림**
   - [SettlementService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/SettlementService.java#L94-L130): 매월 1일 정산 완료 시 `월간 정산 · 월세 +XX만원 · 월급 +300만원 · 평판 +X` 요약 토스트 출력.
5. **도움말 모달 내 6개 도시 24개 건물·비서 6명 도감 추가**
   - [help-modal.js](file:///D:/codex/gameproject/src/main/resources/static/help-modal.js): `건물·비서 도감` 카테고리 추가로 모달 검색창에서 모든 건물 시세·월세·쿨타임과 비서 요약 즉시 검색 가능.
6. **스포트라이트 튜토리얼 기능별 첫 사용 안내 & 초보자 미션 바 정리**
   - [main-spotlight-tutorial.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-spotlight-tutorial.html), [spotlight-tutorial.css](file:///D:/codex/gameproject/src/main/resources/static/spotlight-tutorial.css), [spotlight-tutorial.js](file:///D:/codex/gameproject/src/main/resources/static/spotlight-tutorial.js): `기능별 첫 사용 안내`(주식·기업 화면 첫 진입 시 자동 스포트라이트 팁) 체크박스 및 `기능 안내 기록 초기화` 버튼 추가.
- **검증**: `LocalGameUpdaterTests`, `BuildingStoryApplicationTests.cityViewRendersSectionsBelowMarketAfterServiceTransactionCloses` 통과.

## 추가 다듬기 (2차)
- **건물 판매 확인창 좌우 스크롤 제거**: [asset-flow.css](file:///D:/codex/gameproject/src/main/resources/static/asset-flow.css)에서 `.building-sale-dialog` 폭을 700px로 확장하고 4열 요약 카드 + 고정 비율 테이블(`22% / 26% / 22% / 30%`)과 `overflow-x: hidden` 적용.
- **보유 건물 한눈에 보기 도시별 탭**: [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)에서 `전체 (N)` + 보유 건물이 있는 각 도시별 탭(`청주 (N)`, `세종 (N)` …)으로 즉시 필터링 및 합계 재계산.
- **1x / 2x 배속 선택 시각 강조**: [workspace-nav.css](file:///D:/codex/gameproject/src/main/resources/static/workspace-nav.css), [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)에서 선택자 우선순위를 높여 `1x` 선택 시 파란색, `2x` 선택 시 주황색 활성 배지로 명확하게 구분(다크 모드 대응 포함).

## 추가 업그레이드 (3차)
- **건물 판매 확인창 잘림 해소 + 주식형 색상 및 수익률(%) 표시**: [building-sale.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/building-sale.html), [asset-flow.css](file:///D:/codex/gameproject/src/main/resources/static/asset-flow.css)
  - `<colgroup>` 고정 비율(`19% / 27% / 22% / 32%`)과 `min-width: 0`으로 고가 건물(억/조 단위)에서도 우측 `현금 입금` 컬럼이 잘리지 않도록 수정.
  - `구매가 대비 시세 변화`에 `+` 빨강 / `-` 파랑 색상 및 수익률 `(±XX.X%)` 표기.
- **도시별 시장지수 미니 스파크라인**: [CityMarketIndex.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/domain/CityMarketIndex.java), [CityMarketIndexService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/CityMarketIndexService.java), [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html)
  - 최근 12개월 지수 이력(`recentIndexHistory`)을 저장해 도시 헤더 `부동산 지수` 옆에 인라인 SVG 스파크라인(상승 빨강 / 하락 파랑 + 최저~최고 툴팁) 표시.
- **내 순자산 추이 그래프 (`자산 흐름` 모달)**: [Player.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/domain/Player.java), [SettlementService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/SettlementService.java), [GameService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/GameService.java), [GameController.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/web/GameController.java), [main-asset-flow.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-asset-flow.html), [asset-flow.css](file:///D:/codex/gameproject/src/main/resources/static/asset-flow.css)
  - 매월 1일 순자산(`현금 + 보유 건물 시세 + 주식 평가액 − 대출 원금`)을 최근 12개월 저장하고 `자산 흐름` 모달 상단에 SVG 영역/꺾은선 그래프와 증감률(%) 표시.

## 비주얼 리파인 (4차)
- **6개 도시 파노라마 히어로 배너**: 청주·세종·대전·부산·인천·서울 6개 도시 전용 고해상도 키아트 배너(`static/assets/cities/banners/{city}.jpg`)를 생성·적용해 도시 패널 최상단(`.city-hero-header`)에 표시.
- **내비게이션 1줄 고정**: [workspace-navigation.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/workspace-navigation.html)에서 잠긴 도시 탭 문구를 `잠김`으로 간결하게 유지하고 남은 평판 안내는 툴팁(`title`)과 상단 `평판` 카드로 표시해 미해금 유저도 상단 바가 2줄로 밀리지 않도록 수정.
- **행·패널 높낮이 균일화**: [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)에서 `.skyline`에 `grid-auto-rows: 1fr`과 `.building-slot` 통일 높이(`204px`), `.layout { align-items: stretch; }` 적용.
- **다크 모드 가독성·톤 통일**: `청주 관리팀` 어두운 글자 버그 수정, 건물 이미지 배경을 웜 톤 프레임으로 완화해 하얀 스티커 이질감 제거, `1x`/`2x` 배속 버튼을 샴페인 골드 테마로 통일.

## 하단 게임형 탭 도크 개편 (5차)
- **3탭 운영 도크 (`매물 시장` / `은행 · 기록` / `평판 · 상점`)**: [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html), [main-info-grid.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-info-grid.html), [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)
  - 세로로 길게 쌓이던 매물·대출·기록·기부·사치품·선물을 하단 3개 탭으로 통합해 세로 스크롤을 대폭 줄이고, `은행 · 기록` 탭을 5:5 2열로 꽉 채워 기존 우측 빈 공백을 완전히 제거했습니다.
  - 선택한 탭은 `sessionStorage`에 저장돼 5초 자동 갱신(`/tick`) 이후에도 유지됩니다.
- **일시정지 버튼 문구 정리**: [main-market.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-market.html), [main-info-grid.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-info-grid.html)에서 일시정지 시 모든 버튼이 `일시정지`로 도배되던 현상을 제거하고, 원래 버튼명(`현금구매`, `대출구매`, `기부`, `구매`, `원금 전액 상환`)을 유지한 채 비활성화 + 상단 도크 바에 `일시정지 중 · 진행 재개 후 거래 가능` 배지 1개만 표시하도록 정리했습니다.
- **신규 유저 기본 테마를 다크 럭셔리로 통일**: [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html)에서 초기 `cityTheme` 기본값을 `dark`로 맞춰 시작 화면에서 인게임 진입 시 무드가 자연스럽게 이어지도록 조정했습니다.

## 디테일 폴리싱 (6차)
- **다크 모드 `판매불가`/`보호` 라벨 가림 및 대비 수정**: [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)에서 `z-index: 4`와 골드 테두리 고대비 배지로 건물 이미지 위에 항상 선명하게 표시되도록 수정.
- **`최근 기록` 따라오기 전 탭 유지**: [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)에서 `따라오기` 전환 시 `.app` 직하위로 이동해 `매물 시장`/`평판 · 상점` 탭에서도 항상 떠 있도록 수정(동시에 `은행 · 기록` 탭의 대출 카드는 1열 풀폭으로 자동 확장).
- **라이트 모드 호버 효과 강화**: [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)에서 보유 건물·빈 부지·매물 카드 호버 시 선명한 웜 골드 테두리(`#b47d2a`)·배경·그림자 리프트 적용.
- **상단 헤더 리디자인**: [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)에서 각진 네모 카드 6개를 제거하고 둥근 일체형 KPI 바 + 얇은 세로 구분선 레이아웃으로 고급화.

## 앰비언트 연출 · 마이크로 인터랙션 · 청주 건축 일러스트 시범 적용 (7차)
- **계절 연동 도시 배너 60fps 앰비언트 캔버스**: [city-atmosphere.js](file:///D:/codex/gameproject/src/main/resources/static/city-atmosphere.js), [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html)
  - 게임 날짜의 월(Month)에 맞춰 도시 히어로 배너 안쪽에서만 은은하게 작동(겨울 보케 눈송이 / 봄 벚꽃잎 / 여름 샴페인 빛망울 / 가을 단풍잎, `prefers-reduced-motion` 존중 및 백그라운드 탭 자동 정지).
- **현금 증감 플로팅 피드백**: [city-atmosphere.js](file:///D:/codex/gameproject/src/main/resources/static/city-atmosphere.js), [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html), [city.css](file:///D:/codex/gameproject/src/main/resources/static/city.css)
  - 월세 정산·매매 등으로 현금이 변할 때 상단 `현금` 카드 위로 `+XX만원` / `-XX만원`이 부드럽게 떠올라 사라지는 마이크로 연출 추가.
- **상황별 절제된 시각 강조**: 폭등/폭락 뉴스 발생 도시의 히어로 배너 톤 변화(`.hero-news-rise` / `.hero-news-fall`), 저평가/고평가 매물 카드 상단 2px 포인트 라인, 수리요청 건물 카드의 부드러운 맥박 테두리(`.needs-repair`).
- **청주 건물 일러스트 시범 교체**: `cheongju-1.jpg`(사창동 원룸), `cheongju-2.jpg`(복대동 오피스텔)을 16:9 풀블리드 건축 키아트로 시범 교체 (`cheongju-3`, `cheongju-4`는 이미지 생성 쿼터 리셋 후 추가 가능).







## 추가 연출 및 청주 건물 키아트 업그레이드 (2026-12-07)

### 1. 전체 뷰포트 좌우 여백 계절 파티클 배경
- `src/main/resources/templates/main.html`: 도시 뷰(`.view-city`) 최상단에 고정 배경 캔버스(`<canvas class="season-backdrop-canvas" data-season-backdrop>`) 추가 및 `city.css?v=atmo-v2`, `app.js?v=atmo-v2` 캐시 버스트.
- `src/main/resources/static/city-atmosphere.js`: 히어로 배너 캔버스(`data-season-canvas`)와 별도로 전체 뷰포트 여백 캔버스(`data-season-backdrop`)를 동시 구동. 라이트/다크 모드별 대비를 분리 조정하여 봄(벚꽃 잎), 여름(골드/시안 보케), 가을(단풍잎), 겨울(눈송이)이 좌우 여백에 은은하게 흐르도록 구현.
- `src/main/resources/static/city.css`: `.season-backdrop-canvas` (`position: fixed; inset: 0; z-index: 0; pointer-events: none;`) 및 `.app` (`position: relative; z-index: 1;`) 레이어링 적용.

### 2. 현금 변동 피드백 강화 (모바일 게임 스타일)
- `src/main/resources/static/city-atmosphere.js` (`setupCashDeltaFeedback`), `src/main/resources/static/city.css`:
  - 현금 변동 감지 시 560ms 이징 숫자 롤업(`requestAnimationFrame`), 스프링 팝 그라데이션 필 배지(`.cash-delta-float`), 샴페인 골드 반짝임 파티클 6개(`.cash-sparkle`), 현금 KPI 카드 소프트 글로우 애니메이션 추가.

### 3. 청주 건물 4종 풀블리드 16:9 야경 건축 키아트 완료
- `src/main/resources/static/assets/buildings/cheongju-1.jpg` (사창동 12평 원룸)
- `src/main/resources/static/assets/buildings/cheongju-2.jpg` (복대동 구식 오피스텔)
- `src/main/resources/static/assets/buildings/cheongju-3.jpg` (율량동 소형 아파트)
- `src/main/resources/static/assets/buildings/cheongju-4.jpg` (가경동 21평형 아파트)

## 파티클 밀도 강화 · 키보드 단축키 UI · 세종/대전 건물 키아트 교체 (2026-12-07)

### 1. 좌우 여백 계절 파티클 밀도 및 라이트모드 가시성 강화
- `src/main/resources/static/city-atmosphere.js`:
  - 배경 캔버스 파티클 수를 2.5~3배 확대(겨울 135, 여름 115, 봄 110, 가을 100)하고, 전체 스폰의 78%를 `.app` 좌우 실제 여백 영역에 집중 배치(`pickSpawnX()`).
  - 라이트모드에서도 또렷하고 고급스럽게 보이도록 계절별 채도와 대비를 상향(여름 앰버골드/에메랄드 빛망울, 겨울 쿨 슬레이트-아이스 눈송이 + 십자 결정, 봄 로즈 벚꽃, 가을 단풍).

### 2. 비주얼 키보드 형태 단축키 설정 UI
- `src/main/resources/templates/fragments/workspace-navigation.html`, `src/main/resources/static/navigation-shortcuts.js`, `src/main/resources/static/workspace-nav.css`, `src/main/resources/templates/main.html`, `src/main/resources/static/app.js`:
  - 기존 2열 텍스트 입력 폼을 **기능 선택 칩 + 인터랙티브 가상 키보드(숫자열·QWERTY·Space/Esc 고정 키 표시)** UI로 전면 개편.
  - 기능을 고른 뒤 실제 키보드를 누르거나 화면의 키캡을 클릭해 즉시 지정(중복 키는 자동 맞바꿈/이동), `Backspace`/`Delete` 또는 `⌫` 키캡으로 간편 해제, 라이트/다크 모드 전용 입체 키캡 스타일 적용.

### 3. 건물 키아트 교체 진행 현황 (11 / 24 완료)
- **청주 (4/4 완료)**: `cheongju-1.jpg` ~ `cheongju-4.jpg`
- **세종 (4/4 완료)**: `sejong-1.jpg` (나성동 1층 상가), `sejong-2.jpg` (도담동 아파트 2채), `sejong-3.jpg` (어진동 오피스텔 4실), `sejong-4.jpg` (고운동 상가주택)
- **대전 (3/4 완료)**: `daejeon-1.jpg` (대흥동 다가구주택), `daejeon-2.jpg` (봉명동 상가주택), `daejeon-4.jpg` (도안동 소형 오피스)
- **남은 작업 (이미지 생성 한도 초기화 후 이어서 진행)**: `daejeon-3.jpg` (둔산동 의원 빌딩), `busan-1~4.jpg`, `incheon-1~4.jpg`, `seoul-1~4.jpg` (총 13채)

## 설정 메뉴 개편 · 통합 설정 모달 · 매물 해금 조건 표시 (2026-12-07)

### 1. 설정 드롭다운 단순화 및 통합 `게임 설정` 모달
- `src/main/resources/templates/fragments/workspace-navigation.html`, `src/main/resources/static/navigation-shortcuts.js`, `src/main/resources/static/workspace-nav.css`:
  - 우측 상단 `설정` 드롭다운을 **3개 항목(`설정하기`, `버전 확인`, `로그아웃`)**으로 정리.
  - `설정하기` 클릭 시 2탭 구조의 통합 **게임 설정 모달**(`화면 · 연출` / `단축키`)이 열리도록 개편(향후 옵션 확장 용이).
  - `화면 · 연출` 탭: **배경 계절 파티클 효과 ON/OFF** (`buildingStory.pref.seasonBackdrop`, 즉시 실시간 반영), **현금 변동 연출 ON/OFF** (`buildingStory.pref.cashFx`), **인물 · 비서 외형 설정 이동** 링크 배치.
  - `단축키` 탭: 기존 비주얼 키보드 단축키 설정 UI를 통합(`단축키` 탭 활성 시에만 물리 키 입력 캡처).
- `src/main/resources/static/city-atmosphere.js`: `buildingStory:settingsChanged` 이벤트를 수신해 배경 계절 파티클 캔버스 표시/정지를 실시간 토글하고, 현금 변동 연출도 설정값을 따르도록 연동.

### 2. 도움말 모달에 초보자 가이드·튜토리얼 통합
- `src/main/resources/templates/fragments/main-help-modal.html`, `src/main/resources/static/help-modal.js`, `src/main/resources/static/help-modal.css`, `src/main/resources/static/app.js`:
  - 설정 드롭다운에서 `튜토리얼`·`초보자 가이드`를 제거하고, 도움말 모달 상단 툴바에 **`튜토리얼 다시 보기`**와 **`초보자 가이드`** 버튼을 나란히 배치(`buildingStory:openBeginnerGuide` 커스텀 이벤트 연동).

### 3. 매물 카드 `해금 필요` 오버레이에 구체적 해금 조건 표시
- `src/main/java/com/game/buildingstory/service/ReputationCatalog.java` (`unlockTierForBuilding`), `src/main/java/com/game/buildingstory/service/GameService.java` (`offerUnlockHint`):
  - 잠긴 매물 카드의 정확한 필요 평판·남은 평판·퇴사 필요 여부를 계산해 반환.
- `src/main/resources/templates/fragments/main-market.html`, `src/main/resources/static/styles.css`:
  - `해금 필요` 아래에 구체적 해금 조건(예: `평판 40 달성 시 해금 (남은 평판 40)`)과 평판 획득 안내(`수리 · 기부 · 사치품 구매로 평판 획득`)를 표시.

## 일러스트 2차 배치 완료 — 펫 3종 치비 + 대전/부산 완료 + 인천 2종 (2026-12-07)
- **화면 펫 3종 투명 PNG 치비 스프라이트 (3/3 완료)**:
  - `src/main/resources/static/assets/pets/ragdoll.png` (렉돌 고양이)
  - `src/main/resources/static/assets/pets/pomeranian.png` (포메라니안)
  - `src/main/resources/static/assets/pets/piglet.png` (아기 돼지)
- **건물 키아트 추가 완료 (총 18 / 24채 완료)**:
  - **대전 (4/4 완료)**: `daejeon-3.jpg` (둔산동 의원 빌딩) 추가 완료
  - **부산 (4/4 완료)**: `busan-1.jpg` ~ `busan-4.jpg` 전체 완료
  - **인천 (2/4 완료)**: `incheon-2.jpg` (송도 물류센터), `incheon-4.jpg` (청라 복합오피스) 완료
- **남은 작업 (6채 — 오후 2시 45분경 한도 초기화 후 1회 배치로 완료 예정)**:
  - `incheon-1.jpg` (구월동 메디컬 빌딩), `incheon-3.jpg` (공항 업무지원센터), `seoul-1~4.jpg` (강남 2종 · 잠실 · 여의도)
