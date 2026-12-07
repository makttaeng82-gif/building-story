# 보유 건물 인라인 상세 펼침 카드 및 하단 2열 그리드 정리

## 변경 목적
- 기존 하단 `선택 건물` 패널을 보기 위해 매번 스크롤을 내려야 하는 불편을 없애고, 도시 스카이라인의 건물 카드를 클릭하면 바로 아래 행에 상세 카드가 펼쳐지도록 개선했습니다.
- 하단의 중복 `선택 건물` 패널을 제거해 `최근 기록`과 `대출현황`을 넓은 2열 레이아웃으로 배치했습니다.

## 수정 파일
1. [main-city-panel.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-city-panel.html)
   - 보유 건물 카드(`.building-slot.owned`) 하단에 토글 안내 문구(`정보 펼치기 ∨` / `접기 ∧`) 및 키보드 접근성 속성(`tabindex`, `role`, `aria-expanded`)을 추가했습니다.
   - `.skyline` 내부에 플로팅 오버레이 상세 카드(`.building-inline-drawer`)를 추가했습니다.
     - 상단: 썸네일, 상태 배지(`보유중`, `입주중`/`공실`, `퇴거보호`, `수리 요청중`, `판매불가`), 건물명, 닫기(`×`) 버튼
     - 중앙 4열 지표 카드: `구매가`, `현재 시세`, `평가손익`, `월세`
     - 하단 2열 요약: `상태`(`입주`, `수리`, `판매 가능`) + `이 건물 최근 기록`(최대 3건, 없으면 안내 문구 표시)
     - 액션 버튼: `수리 처리 · 비용`, `판매`
2. [main-info-grid.html](file:///D:/codex/gameproject/src/main/resources/templates/fragments/main-info-grid.html)
   - 중복되던 하단 `선택 건물` 패널을 제거하고 `최근 기록`과 `대출현황`이 바로 나란히 배치되도록 정리했습니다.
3. [styles.css](file:///D:/codex/gameproject/src/main/resources/static/styles.css)
   - `.building-inline-drawer`를 `position: absolute` 오버레이로 배치해 화면 높이가 늘어나거나 우측 비서 패널이 밀리지 않고 클릭한 카드 바로 아래에 겹쳐 뜨도록 구현했습니다(`.city-panel` / `.skyline` `overflow: visible`).
   - `.info-grid`를 `1fr 1fr 0.8fr`에서 `1fr 1fr` 2열 레이아웃으로 변경했습니다.
4. [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js)
   - 건물 카드 클릭 시 해당 카드의 `offsetTop + offsetHeight + 12` 위치에 `.building-inline-drawer`를 오버레이로 띄우고 상단 화살표(`--caret-left`)를 카드 중앙에 맞춥니다.
   - 같은 카드 재클릭, 바깥 영역 클릭, `×` 버튼, `ESC` 키로 접을 수 있으며 `sessionStorage`로 5초 자동 갱신 후에도 펼침 상태를 유지합니다.
   - 카드 내부 `수리요청` 버튼 클릭 시에는 펼침 토글과 충돌하지 않고 바로 수리 폼이 제출됩니다.
5. [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html)
   - 정적 리소스 캐시 무효화 쿼리 갱신(`styles.css?v=workspace-v8`, `app.js?v=drawer-v2`).
6. [SettlementService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/SettlementService.java)
   - 월간 부동산 폭락/폭등 뉴스 예약(`ensureMonthlyMarketNewsSchedule`) 대상을 현재 도시(`player.getCurrentCity()`) 고정에서 **해금된 전체 도시 중 랜덤 선택**(`pickMarketNewsCity`)으로 변경했습니다.
7. [LocalGameLauncher.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/desktop/LocalGameLauncher.java), [LocalGameUpdater.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/desktop/LocalGameUpdater.java)
   - Spring Context·H2 DB·`game.lock` 정리 직후 `System.exit(0)`을 호출해 잔여 비데몬 스레드가 `app/*.jar` 파일 잠금을 붙잡고 있는 문제를 방지했습니다.
   - PowerShell 업데이터 실행 시 표준 입출력을 `Redirect.DISCARD`로 분리하고, 15초 후에도 이전 PID가 남아 있으면 강제 종료(`Stop-Process`) 후 JAR 교체 및 재실행을 수행하며, 인게임 업데이트 실패 시 `data/updater.log`에 기록하도록 보강했습니다.

## 검증
- `BuildingStoryApplicationTests.cityViewRendersSectionsBelowMarketAfterServiceTransactionCloses` 통과 확인.
