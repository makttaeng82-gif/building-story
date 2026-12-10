# 초보자 튜토리얼(핵심 가이드 모달 + 상단 성장 미션 바) 추가 변경 내역

- 작업일: 2026-12-06
- 배경: 처음 플레이하는 유저들이 초반 진행 흐름, 수리요청의 필요성(방치 시 퇴거 / 1개월 내 수리 시 평판 +5), 대출 가용 한도 공식(보유 건물 시세 60% 기준 · 매각 시 한도 감소 / 추가 보유 시 증가)을 쉽게 이해할 수 있도록 깔끔한 카드형 튜토리얼 UI를 추가.
- 설계 원칙:
  - DB 스키마 변경 없이 기존 플레이어/건물/기록/도시 해금 상태로 5단계 진행 상황을 자동 판정.
  - 기존 `asset-flow-dialog` 모달 디자인 시스템과 통일해 가독성 확보 및 모달 오픈 시 게임 시간 자동 일시정지 연동.

---

## 추가·수정된 파일 목록

### 1. `src/main/java/com/game/buildingstory/web/BeginnerGuide.java` (신규)
- 초보자 5단계 성장 미션 상태를 계산하는 Spring `@Component`:
  1. `first-settlement` (첫 정산): `elapsedDays >= 31` 또는 월세 정산 경험
  2. `second-building` (건물 구매): 보유 건물 2채 이상 또는 평판 40 이상
  3. `repair-care` (수리 관리): 수리 완료 기록 보유 또는 비서 고용 또는 건물 3채 이상
  4. `unlock-officetel` (오피스텔 해금): 평판 40 이상
  5. `unlock-sejong` (세종 진출): 세종 해금(평판 375 이상)
- `active` (미완료 단계 존재 여부), `autoOpenModal` (`active && elapsedDays <= 3`) 계산.

### 2. `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`
- `BeginnerGuide` 주입 및 `model.addAttribute("beginnerGuide", ...)` 추가.

### 3. `src/main/resources/templates/fragments/main-beginner-guide.html` (신규)
- `banner` 프래그먼트 (`data-beginner-guide-bar`):
  - 도시 화면(`viewMode == 'city'`)이고 미완료 단계가 남아 있을 때 상단에 표시되는 5단계 성장 미션 바.
  - 현재 추천 목표, 한 줄 가이드, 바로가기/안내 보기 버튼, 전체 가이드 버튼, 숨기기(`×`) 버튼, 5단계 진행 스텝 칩 포함.
- `dialog` 프래그먼트 (`data-beginner-guide-dialog`):
  - 4개 기능 탭으로 구성된 카드형 핵심 가이드 모달:
    1. `1. 기본 흐름` (5초=1일 진행, 매월 1일 정산, 일시정지, 자산 흐름)
    2. `2. 매물·수리` (저평가 90% 팁, 수리요청 1개월 내 처리 시 평판 +5 vs 2개월 방치 시 퇴거 비교)
    3. `3. 대출 시스템` (보유 건물 시세 60% − 원금 공식, 매각 시 한도 감소 이유 및 추가 보유 시 증가 원리, 이자·강제매각 규칙)
    4. `4. 평판·성장` (평판 획득 3가지 경로, 비서 자동수리, 도시·주식·기업 확장 로드맵)
    5. `5. 화면 용어` (`보호 D-60`, `지수 100.00`, `입주·퇴거·수리 %`, `저평가/고평가`, `판매불가·쿨타임`, `부동산 폭등·폭락 뉴스` 안내)

### 4. `src/main/resources/static/beginner-guide.css` (신규)
- 상단 성장 미션 바(`.beginner-guide-bar`, `.beginner-guide-steps`)와 핵심 가이드 모달(`.beginner-guide-dialog`, `.beginner-guide-tabs`, `.guide-callout`, `.guide-grid-two`, `.guide-card`, `.guide-checklist`) 및 반응형 스타일 정의.

### 5. `src/main/resources/templates/main.html`
- `/beginner-guide.css?v=1` 로드, `banner` 및 `dialog` 프래그먼트 삽입, `/app.js?v=guide-v1` 캐시 버스팅 갱신.

### 6. `src/main/resources/templates/fragments/workspace-navigation.html`
- 상단 `설정` 드롭다운 메뉴에 **`초보자 가이드`** 버튼(`data-beginner-guide-open="basics"`) 추가 (언제든 재열람 가능).

### 7. `src/main/resources/static/app.js`
- `hasBlockingOverlay()`에 `[data-beginner-guide-dialog][open]` 추가 (모달 열림 중 자동 일시정지).
- `setupBeginnerGuide()` 추가: 탭 전환, 이전/다음 탐색, `data-beginner-step-action` 스크롤/탭 이동, 배너 숨기기(`localStorage`), 신규 플레이어 첫 진입 1회 자동 오픈(`buildingStory.beginnerGuideSeen.<playerId>`).
