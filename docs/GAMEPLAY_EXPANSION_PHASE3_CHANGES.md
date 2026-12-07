# 게임플레이 확장 3단계 변경 내역 (2026-12-07)

## 1. 월세 조정 카드 배지 레이아웃 정리
- `src/main/resources/templates/fragments/main-city-panel.html`, `src/main/resources/static/city.css`:
  - 기존 카드 본문 월세 숫자를 가리던 절대 위치 `.rent-adjust-card-badge`를 `.slot-footer-row` 내부 **`정보 펼치기 ∨` 우측 인라인 배지**로 이동해 겹침 없이 깔끔하게 정렬.

## 2. 재개발 연쇄 뉴스 (건물당 1회성, 3단계 분기 시나리오)
- `src/main/java/com/game/buildingstory/domain/OwnedBuilding.java`:
  - `reconstructionStage` (`COMMITTEE` / `BUILDER_WON` / `SAFETY_HOLD` / `APPROVED` / `CANCELLED`), `reconstructionValueBonusPercent`, `reconstructionRentBonusPercent`, `reconstructionNextEventDay` 컬럼 및 헬퍼 추가.
- `src/main/java/com/game/buildingstory/service/CityMarketIndexService.java`, `SettlementService.java`:
  - 월초 8% 확률로 재개발 이력이 없는 보유 건물 1채에 1단계(`추진위 구성 +10%`) 발동 → 35~55일 간격으로 2단계(`대기업 건설사 수주 +20%` vs `안전진단 보류 -15%`) → 3단계(`사업시행인가 확정 +25~30% · 월세 +15% 영구 상승` vs `전면 백지화 -40%`) 전개.
  - 건물 시세와 월세에 즉시 반영되고, `MainPageModelAssembler` 속보 전광판 티커(`재개발 속보`) 및 건물 카드·상세 드로어 배지에 실시간 노출.

## 3. 화면 펫 3종 (렉돌 고양이 · 포메라니안 · 아기 돼지) + 설정 ON/OFF + 육성 확장 구조
- `src/main/resources/static/screen-pet.js`, `src/main/resources/static/screen-pet.css`:
  - 화면 하단 경계를 산책·휴식·수면(`Zzz...`)하며 클릭 시 점프·하트·말풍선으로 반응하는 3종 펫 구현.
  - `/assets/pets/{ragdoll,pomeranian,piglet}.png` 고퀄리티 치비 스프라이트 자동 로드(이미지 생성 한도 초기화 후 에셋 배치 시 즉시 교체) + 현재도 깔끔한 전용 치비 SVG 폴백 지원.
  - 추후 간식 사주기·훈련시키기 확장을 대비한 `PetState` (`affinity`, `fullness`, `trainLevel`, `unlockedTricks`) 구조 저장.
- `src/main/resources/templates/fragments/workspace-navigation.html`, `navigation-shortcuts.js`, `workspace-nav.css`, `main.html`, `app.js`:
  - `게임 설정 → 화면 · 연출` 탭에 **`화면 펫 표시` ON/OFF** 및 **`펫 종류 선택`(렉돌 고양이 / 포메라니안 / 아기 돼지)** 실시간 연동.
