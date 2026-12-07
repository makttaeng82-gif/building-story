# 평가손익 수익률(%)·매물 저평가 안내 및 업데이트 모달 개선

## 변경 사항
1. **보유 건물 평가손익 수익률(%) 및 산식 안내**
   - [GameService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/GameService.java#L913-L926): `buildingValuationProfitPercentText(Player, OwnedBuilding)` 추가 (구매가 대비 현재 시세 평가손익 %).
   - [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html):
     - 보유 건물 카드(`.slot-profit`), 플로팅 상세 오버레이(`평가손익 (구매가 대비)`), `건물 정보 보기` 모달 모두에 `금액 (+XX.X%)` 형태로 손익률 표시.
     - 상세 오버레이 지표 하단에 `"평가손익 = 현재 시세 − 구매가 · 저평가(90%) 매물은 시세보다 싸게 매입하므로 구매 직후부터 차익이 +로 표시됩니다."` 안내 문구 추가.
   - [main-market.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-market.html):
     - `시장가` 라벨을 `현재 시세`로 통일하고, 저평가/고평가 매물에 `"매입 한정 10% 할인/할증 · 보유 후에는 현재 시세 기준으로 평가"` 안내 추가.
2. **최신 버전에서도 모달에서 패치노트 바로 표시**
   - [LocalGameUpdater.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/desktop/LocalGameUpdater.java), [LocalSaveController.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/web/LocalSaveController.java):
     - 최신 버전(`available: false`)일 때도 GitHub 최신 릴리스의 제목·패치노트(`notes`)를 함께 내려주도록 개선(`latestReleaseInfo`).
   - [local-saves.html](file:///D:/codex/gameproject/src/main/resources/templates/local-saves.html), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js):
     - 최신 버전 확인 모달에서도 현재 버전의 패치노트를 바로 표시.
3. **자동 업데이트 완료 후 기존 브라우저 탭 정리**
   - [local-saves.html](file:///D:/codex/gameproject/src/main/resources/templates/local-saves.html), [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js):
     - 업데이트 시작 후 구버전 서버 종료를 감지하면 `window.close()`를 시도하고, 브라우저 보안 정책으로 자동 닫기가 차단될 경우 `"업데이트가 완료되어 새 창에서 게임이 실행되었습니다. 이 창은 닫으셔도 됩니다."` 안내와 `이 창 닫기` 버튼으로 전환.
