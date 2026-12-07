# 게임플레이 확장 2단계 변경 내역 (2026-12-07)

## 1. 건물별 월세 조정 (-20% ~ +20%, 5% 단위 9단계)
- `src/main/java/com/game/buildingstory/domain/OwnedBuilding.java`:
  - `rentAdjustmentPercent` 컬럼 추가(±20% 고정 범위, 5% 단위 스냅).
  - `rentMoveInModifierPercent()` (-5%당 입주율 +4%p, +5%당 -3%p), `rentMoveOutModifierPercent()` (-5%당 퇴거율 -2%p, +5%당 +2.5%p), `roundRent()` (100만원 이상 1만원 단위·미만 1천원 단위 반올림).
- `src/main/java/com/game/buildingstory/service/BuildingTradeService.java`, `GameService.java`, `GameController.java`:
  - `POST /buildings/{buildingId}/rent-adjust` 엔드포인트 추가.
  - 입주 중 직전 대비 `+10%p` 이상 급인상 시 즉시 퇴거 판정(`+10%p → 25%`, `+15%p → 45%`, `+20%p+ → 65%`), 반전세 계약 중이면 즉시 퇴거 대신 `퇴거 예고 D-15` 발동.

## 2. 건물별 보증금(반전세) 전략 + 퇴거 예고 전조(D-15)
- `OwnedBuilding.java`: `depositMode`, `heldDepositAmount`, `moveOutNoticeDaysLeft` 컬럼 및 헬퍼 추가.
- `BuildingTradeService.java`, `GameController.java`: `POST /buildings/{buildingId}/deposit-mode` (공실 상태에서 월세형 ↔ 반전세형 전환).
- `SettlementService.java`, `LoanService.java`:
  - 반전세형 건물 입주 시 시세의 **15%** 보증금 현금 수령 + 월세 **40%** 감면 + 퇴거율 **-5%p**.
  - 반전세 세입자 퇴거 판정 시 즉시 퇴거 대신 **`퇴거 예고 D-15`** 진입, 매일 차감 후 `D-0`에 보증금 반환(현금 부족 시 부족분만 `LoanService.createEmergencyLoan`으로 자동 전환).
  - 건물 매각 시 보유 보증금을 매각 대금에서 자동 정산.

## 3. 건물별 장기보유 혜택 · 노후화 · 리모델링 & 유지보수 공사
- `OwnedBuilding.java`, `CityMarketIndexService.java`, `BuildingTradeService.java`, `SettlementService.java`:
  - **장기보유 혜택**: 1년(365일)+ 매도 수수료 **20% 감면** + 퇴거율 **-3%p** / 2년(730일)+ 매도 수수료 **30% 감면** + 월세 **+5%**.
  - **노후화(0~3단계)**: 마지막 리모델링(또는 구매) 후 1년마다 단계 상승(`신축 → 보통 → 노후 → 심각 노후`), 단계당 수리 확률 `+3%p`, 수리비 `+10%`.
  - **리모델링(`POST /buildings/{buildingId}/remodel`)**: Lv.0~2는 시세 **8%** 비용으로 Lv+1 · 시세/월세 **+5% 영구 상승** · 노후도 초기화. Lv.3 완료 후에는 **`유지보수 공사`**(시세 **4%**)로 전환되어 노후도만 신축 컨디션으로 복원.

## 4. UI 반영
- `src/main/resources/templates/fragments/main-city-panel.html`, `src/main/resources/static/city.css`, `src/main/resources/templates/main.html`:
  - 건물 카드에 `퇴거예고 D-XX`, `Lv.1~3` 배지 표시.
  - 건물 상세 드로어에 `월세 조정` 9단계 버튼, `계약 방식(월세형/반전세형)` 전환, `리모델링/유지보수 공사` 패널 및 상태 배지(`안정 임대`, `장기 보유`, `리모델링 Lv`, `노후도`, `반전세`) 추가.

## 2단계 보완 패치 (2026-12-07)
- **입주자 보호기간 월세 조정 잠금 + 30일 쿨타임 + 누적 인상폭 어뷰징 차단**:
  - `OwnedBuilding.java`: `tenantContractRentPercent`, `lastRentAdjustDayCount` 추가. 입주 시점 조정률을 기록해 `+5%`씩 쪼개 올려도 입주 당시 대비 누적 인상폭이 `+10%p` 이상이면 즉시 퇴거 판정이 작동하도록 보완.
  - `BuildingTradeService.java`: 입주자 보호기간(`D-60`) 중 및 입주 중 30일 쿨타임 기간에는 월세 조정 차단.
- **월세 조정 2단계 미리보기 + `[적용]` 버튼 & 카드 배지**:
  - `main-city-panel.html`, `city-atmosphere.js`, `city.css`: 비율 클릭 시 즉시 전송하지 않고 예상 월세·이 건물 입주/퇴거율 변화·급인상 시 즉시 퇴거 위험도를 실시간 미리보기 후 `[적용]`으로 확정. 건물 카드에도 `월세 -20%` / `월세 +15%` 배지 표시.
- **리모델링 노후도 1단계 이상 제한 & 노후도 진행 게이지 바**:
  - `BuildingTradeService.java`, `OwnedBuilding.java`, `main-city-panel.html`: 노후도 1단계(`보통`, 1년 경과) 이상부터 리모델링/유지보수 공사 가능하도록 제한, 드로어에 노후도 프로그레스 바와 다음 노후화 `D-XXX` 표시, `장기보유` 혜택 수치 명시.
