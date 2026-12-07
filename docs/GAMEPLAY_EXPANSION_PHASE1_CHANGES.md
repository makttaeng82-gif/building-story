# 게임플레이 확장 1단계 변경 내역 (2026-12-07)

## 1. 자발적 퇴사 선택권 및 상단 직장 카드 수동 퇴사 버튼
- `src/main/java/com/game/buildingstory/service/EventFlowService.java`:
  - `processAutoResignation(Player)`: 181일(6개월) 도달 시 강제 퇴사 대신 `RESIGN_CONFIRM` 선택 이벤트 모달(`resign_offer_181_<playerId>`)을 띄워 `[퇴사하고 전업 건물주 되기]` vs `[직장 계속 다니기]`를 플레이어가 직접 선택하도록 변경.
  - `resign(long playerId)`: 일시정지 중에도 퇴사 신청 가능하도록 완화하고 모달 문구에 예상 퇴직금 표시.
- `src/main/resources/templates/main.html`, `src/main/resources/templates/fragments/main-city-panel.html`, `src/main/resources/templates/fragments/main-modals.html`, `src/main/resources/static/workspace-nav.css`:
  - 상단 `직장` KPI 카드에 인라인 `퇴사` 버튼(30일 전에는 `퇴사 가능 D-XX`) 추가, 취소 버튼 문구를 `직장 계속 다니기`로 명확화.

## 2. 저평가 · 고평가 5% 단위 7단계 세분화 (85% ~ 115%)
- `src/main/java/com/game/buildingstory/domain/ValuationStatus.java`:
  - 기존 DB 호환을 위해 `UNDER(90)`, `FAIR(100)`, `OVER(110)` 상수명을 유지하면서 `BARGAIN(급매, 85)`, `UNDER_5(소폭 저평가, 95)`, `OVER_5(소폭 고평가, 105)`, `OVERHEAT(과열, 115)` 추가 및 `isDiscounted()`, `isPremium()`, `isBargain()`, `isOverheat()`, `hintText()` 헬퍼 제공.
- `src/main/java/com/game/buildingstory/service/BuildingTradeService.java`:
  - 평시 7단계 확률 분포(5/12/18/30/18/12/5%) 및 폭등/폭락 뉴스 시 강한 편향 적용.
- `src/main/resources/templates/fragments/main-market.html`, `src/main/resources/static/city.css`:
  - 7단계 배지·할인/할증 힌트 및 `85% 급매`(에메랄드 글로우) / `115% 과열`(진홍 글로우) 카드 강조.

## 3. 폭등 · 폭락 시세 급변 및 시각 연출 강화
- `src/main/java/com/game/buildingstory/domain/CityMarketIndex.java`:
  - 지수 허용 범위 확장(`5,500 ~ 20,000`), `applyImmediateNewsShock(int basisPoints)` 메서드 추가(최대 ±20% 즉시 반영 + 스파크라인 이력 즉시 기록), 월간 여진 허용폭 `±500bps` 확장.
- `src/main/java/com/game/buildingstory/service/CityMarketIndexService.java`, `src/main/java/com/game/buildingstory/service/SettlementService.java`:
  - 폭등/폭락 뉴스 발동 즉시 **+12.0~18.0% / -12.0~18.0%** 도시 지수 급변 반영 및 월말 여진(1.5~3.0%) 예약, 속보 모달/기록에 실제 변동률 표기.
- `src/main/resources/templates/fragments/main-city-panel.html`, `src/main/resources/static/city.css`:
  - 폭등/폭락 진행 중 도시 배너에 `▲ 폭등장 진행중` / `▼ 폭락장 진행중` 필 배지 및 컬러 림 글로우 추가.

## 4. 부동산 · 경제 속보 전광판 (뉴스 티커 + 설정 ON/OFF)
- `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`, `src/main/java/com/game/buildingstory/service/GameService.java`:
  - `newsTickerItems` 생성(활성 폭등/폭락 속보, 85% 급매 포착, ±6% 이상 시세 변동 도시, 다음 매물 갱신 D-day, 퇴사 가능 안내).
- `src/main/resources/templates/main.html`, `src/main/resources/templates/fragments/workspace-navigation.html`, `src/main/resources/static/city-atmosphere.js`, `src/main/resources/static/workspace-nav.css`:
  - 상단 네비게이션 아래 32px 마키 전광판(`.news-ticker-bar`) 배치(호버 시 일시정지), `게임 설정 → 화면 · 연출`에 `부동산 · 경제 속보 전광판` 실시간 ON/OFF 스위치(`buildingStory.pref.newsTicker`) 연동.

## 검증
- `.\gradlew.bat test`: 전체 296개 테스트 통과 (`BuildingStoryApplicationTests` 2건의 기대값을 신규 7단계 평가 및 폭등/폭락 속보 형식에 맞춰 갱신 후 재검증 완료).

## 버그 수정 (H2 기존 세이브 파일 `valuation_status` ENUM 제약 완화)
- 원인: 기존 H2 세이브 DB에서 Hibernate가 `building_offer.valuation_status`를 `ENUM('FAIR','OVER','UNDER')`로 생성해 두어, 5일 매물 갱신 시 신규 7단계 enum(`BARGAIN`, `UNDER_5`, `OVER_5`, `OVERHEAT`) 저장이 `SQL Error 22030`으로 실패하면서 `/tick`이 롤백되던 현상.
- 조치:
  - `BuildingOffer.java`: `valuationStatus`에 `@Column(columnDefinition = "varchar(32)")` 지정.
  - `H2EnumColumnMigration.java`: 앱 기동 시 `ALTER TABLE building_offer ALTER COLUMN valuation_status VARCHAR(32)`를 안전하게 자동 실행해 기존 로컬 세이브 파일도 별도 초기화 없이 정상 진행되도록 수정.
