# 전체 작업 인수인계

기준: v0.4.5. 기능별 코드 위치를 찾는 문서다. 설계·과거 기록과 현재 구현이 다르면 코드를 우선한다.

## 주식·기업

| 작업 | 현재 구현·참고 위치 |
| --- | --- |
| 주식 차트 | [차트 모듈](../src/main/resources/static/stock-chart.js), [차트 마크업](../src/main/resources/templates/fragments/stock-chart.html). 기간별 봉과 가격축, 고·저가와 현재가, 이동평균, 연결 뉴스 표시를 담당한다. 한 봉에 연결 뉴스가 여러 건이면 목록과 기사 상세를 오갈 수 있다. |
| 차트 창 분리 | [별도 창 코드](../src/main/resources/static/stock-chart-window.js), [별도 화면](../src/main/resources/templates/stock-chart-window.html). 별도 창은 차트 조회용이며, 게임 시간 진행과 매매는 본 창의 흐름을 사용한다. |
| 뉴스와 배당 공시 | [뉴스 표시](../src/main/java/com/game/buildingstory/service/StockNewsFeedService.java), [내 기업 공시](../src/main/java/com/game/buildingstory/service/PlayerCompanyStockNewsBridgeService.java). 같은 공시에 실적 발표와 배당 확정을 기록하며, 차트에서는 E와 D로 구분한다. |
| 주식 화면 기업 정보 | [기업 활동 서비스](../src/main/java/com/game/buildingstory/service/CompanyActivityService.java), [기업 정보 모달](../src/main/resources/templates/fragments/main-stock-panel.html). 기존 활동 기록의 금액도 조·억·만 단위로 표시한다. |
| 거래·시장 뉴스·신규상장 | [StockService](../src/main/java/com/game/buildingstory/service/StockService.java), [공모주 청약 서비스](../src/main/java/com/game/buildingstory/service/NpcIpoSubscriptionService.java), [주식·기업 설계](content-design/STOCK_COMPANY_V2_DESIGN.md). 시장·업종·기업·IPO 뉴스, 청약과 배정, 회사별 재무·배당 정보는 주식 화면에 연결된다. |
| 플레이어 기업 | [기업 설계](content-design/PLAYER_COMPANY_V1_DESIGN.md), [IPO 설계](content-design/PLAYER_COMPANY_IPO_DESIGN.md), [남겨 둔 제약·마무리 항목](archive/pre-0.4.5/DEFERRED_FINALIZATION_CHECKLIST.md). 부서·인력·업무 슬롯, 제품·설비, 기업 뉴스·경영 보고, 회사채와 플레이어 IPO를 다룬다. 설계서의 보류 항목을 구현 완료로 읽지 않는다. |
| 첫 입금·첫 주문·튜토리얼 | [세부 문서](archive/pre-0.4.5/STOCK_ONBOARDING_AND_WORKSPACE_THEME_CHANGES.md). 예수금 부족 안내와 입금 연결, 1주·직접 수량 주문, 종목 정렬, 주식 6단계 안내, 현재 화면 기준 다시 보기를 반영했다. |

## 부동산·자산 흐름

- **건물 상세와 매각:** 평가손익은 시세와 매입가의 차이, 매각 수령액은 실제 매각 시 현금으로 들어오는 금액이다. 두 값을 섞지 않는다. 건물의 펼침 상세는 목록 높이를 늘리는 대신 오버레이로 표시한다. [보유 건물 요약](archive/pre-0.4.5/BUILDINGS_OVERVIEW_CHANGES.md), [건물 상세 변경 기록](archive/pre-0.4.5/INLINE_BUILDING_DRAWER_CHANGES.md), [매각 화면](../src/main/resources/templates/fragments/building-sale.html).
- **자산 흐름:** 월세 표시액과 운영비 차감 후 월세 수입, 실제 정산과 예정 자금 흐름, 보유 주식의 미실현 평가손익은 각각 의미가 다르다. 유지보수할 때 항목을 하나의 수익으로 합치지 않는다. [자산 흐름 기록](archive/pre-0.4.5/ASSET_FLOW_CASHFLOW_CHANGES.md), [현재 화면](../src/main/resources/templates/fragments/main-asset-flow.html), [대출 한도 안내](archive/pre-0.4.5/LOAN_LIMIT_GUIDANCE_CHANGES.md).
- **특수임대:** 세종 해금 후 해금된 도시의 적격 공실이 대상이다. 신규 제안은 월 30%, 적격 공실 5채 이상이면 50%로 예약한다. 신규 제안 한도는 1~2건이며 재계약 제안은 별개다. 응답 기간은 15일이며 초기 월세와 계약 기간은 [기업 유형](archive/pre-0.4.5/RELEASE_NOTES_v0.3.6.md)에 따라 다르다. 최대 3회 역제안을 할 수 있고, 위험 미리보기와 제출은 같은 서버 판정을 사용한다. 계약 중 매각 위약금은 남은 계약 월세의 절반과 1개월치 계약 월세 중 큰 값이다. [계약 로직](../src/main/java/com/game/buildingstory/service/SpecialLeaseService.java), [계약 계산](../src/main/java/com/game/buildingstory/domain/SpecialLease.java).
- **LIVE 속보와 재개발:** 현재 보고 있는 도시만 기준으로 처리하지 않는다. 해금된 도시의 급매·매물 갱신·시세 급변과 응답 가능한 특수임대 제안을 속보에서 확인하는 흐름이다. 건물 이벤트 명칭은 **재개발**을 사용한다. [속보·시세 개편](archive/pre-0.4.5/GAMEPLAY_EXPANSION_PHASE1_CHANGES.md), [월세·보증금·유지보수](archive/pre-0.4.5/GAMEPLAY_EXPANSION_PHASE2_CHANGES.md), [재개발 연쇄 뉴스](archive/pre-0.4.5/GAMEPLAY_EXPANSION_PHASE3_CHANGES.md).

## 공통 UI와 플레이 편의

- **단축키와 설정:** 도시·주식·기업·도움말·자산 흐름에 설정된 키를 버튼 옆에 표시한다. 잠긴 화면은 단축키로도 들어가지 못해야 한다. [단축키 코드](../src/main/resources/static/navigation-shortcuts.js), [상단 내비게이션·설정](../src/main/resources/templates/fragments/workspace-navigation.html), [설정·배너·연출 변경 기록](archive/pre-0.4.5/QOL_UPGRADE_PACK_CHANGES.md).
- **업적과 알림:** 업적은 수집 목표이며 게임 자원 보상을 주지 않는다. 달성 알림과 게임 일반 토스트는 같은 종류의 알림으로 취급하지 않는다. [업적 정의](../src/main/java/com/game/buildingstory/web/AchievementBook.java), [업적 화면](../src/main/resources/templates/fragments/main-achievements.html), [토스트 모듈](../src/main/resources/static/game-toasts.js).
- **도움말과 화면 테마:** 첫 가이드·검색 도움말·스포트라이트 튜토리얼의 용도는 각각 다르다. 주식·기업·부동산 테마는 독립 저장하고, 해·달 버튼의 디자인과 위치만 공유한다. [초보자 가이드](archive/pre-0.4.5/BEGINNER_TUTORIAL_CHANGES.md), [도움말 구현](archive/pre-0.4.5/HELP_MODAL_AND_SPOTLIGHT_TUTORIAL_CHANGES.md), [최신 테마·다시 보기 수정](archive/pre-0.4.5/STOCK_ONBOARDING_AND_WORKSPACE_THEME_CHANGES.md).

## 로컬판과 배포

- **실행·세이브:** 배포용 실행기는 내장 서버를 시작하고 기본 브라우저에서 게임을 연다. 저장 슬롯과 게임·로그 데이터는 실행 파일 옆 `data`에 둔다. 기존 세이브를 이식할 때 게임을 종료하고 먼저 백업한다. [Windows 로컬판](windows-local-game.md), [저장 슬롯 코드](../src/main/java/com/game/buildingstory/web/LocalSaveController.java).
- **인물 설정:** 자동 설정은 기본 이미지·이름·직업을 사용한다. 직접 설정 초기 입력은 예시만 표시하며 실제 값은 사용자가 작성한다. 이름 2~5자, 직업 2~7자. 이미지와 표시 정보는 세이브에 저장되며 비서 효과를 바꾸지 않는다. 현재 다시 편집하는 위치는 **설정 → 설정하기 → 화면·연출 → 인물 설정**이다. [인물 설정 화면](../src/main/resources/templates/character-settings.html), [설정 처리](../src/main/java/com/game/buildingstory/web/CharacterSettingsController.java).
- **업데이트:** [현재 버전 설정](../src/main/resources/game-version.properties)과 [최신 패치노트](RELEASE_NOTES_v0.4.5.md)를 확인한다. 자동 업데이트는 GitHub 최신 릴리스의 JAR을 사용한다.

## 이어서 작업할 때

- Git 작업 트리에 이미 여러 변경이 있다. 작업 전 `git status --short`와 해당 파일 diff를 확인하고 기존 변경을 되돌리지 않는다.
- 서버 측 변경 후 기존 세이브 DB와 포트를 유지해 로컬 서버를 재시작한다. UI나 문서 수정만으로 배포용 실행파일을 다시 만들지 않는다.
- 이 문서는 기존 검증과 현재 구현 위치를 모은 것이다. 전체 기능을 다시 플레이하거나 배포 패키지를 새로 검증했다는 뜻은 아니다.
