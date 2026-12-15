# 스마트폰 v3 구현 — 독립 검수 요청

- 기준 브랜치: `codex/economy-rebalance`
- 목적: 스마트폰 기획 v3(보관함 4칸·잠금/제어 제외·매매 제외·부동산 찜/경매 제외) 구현 검수
- 원본 소스·실제 세이브는 수정하지 않았고, 임시 복사본에서 테스트했다.

## 구현 범위

### 1. 홈·보관함·동선
- 홈 타일 4개: 지갑, 회사, 설정, 보관함.
- 보관함 고정 4칸 팝오버: 증권, 부동산, 계산기 + 빈 칸. 드래그 편집 없음.
- 하단 Dock: 홈, 단체방, 알림, 캘린더.
- 성과 쇼케이스는 지갑 앱의 "성과 쇼케이스 보기" 버튼으로 이동.
- 기자 긴급 인터뷰는 회사 앱 상단 카드에서 열림.
- 잠금화면·제어센터·메모 앱은 추가하지 않음. 일시정지·배속·BGM·효과음은 기존 게임 UI/설정 유지.

### 2. 알림 센터
- 기존 부동산/주식/기업 3탭 유지 + 전체/긴급 필터, 모두 읽음.
- 각 카드에 읽음/삭제 버튼을 추가하고 플레이어별 localStorage에 저장.
- 카드 클릭 시 읽음 처리, 기존 딥링크/결재 폼/탭 이동 유지.

### 3. 계산기 5종
- 대출, 월세 수익률, 주식 손익분기(수수료 0.3% 원 단위 올림), 유상증자 희석, 법인 런웨이.
- 현재 게임 수치 자동 채우기: 대출 원금, 건물 가치/월세, 기업가치/발행주식수/지분, 법인 현금.
- 계산 결과는 저장하지 않음. 유상증자 희석은 1주 가격 미만 출자 시 신주 0주 경고.

### 4. 비서 프로필
- 단체방 상단 접이식 프로필: 비서별 얼굴·담당 도시/부서·숙련 Lv.1~5·신뢰도·전략 대화 가능 여부.
- 고용 비서 0명이면 프로필 영역 없음.

### 5. 회사·증권·부동산 앱
- 회사 앱: 기업 미설립 잠금 카드, 법인 현금/월 반복매출/성장 단계/지분/미지급 정산/대기 결재, 기자 인터뷰 상단 카드, 결재함·회사 화면 바로가기.
- 증권 앱: 관심종목·현재가·보유 평가·목표가 설정 및 도달 배너. 매수/매도 버튼 없음. 앱을 열 때만 `/api/phone/stocks` 경량 시세 조회, 주식 화면으로만 이동.
- 부동산 앱: 보유/임대/공실/수리/특별임대/월세 요약, 보유 건물 목록(최대 12채, 수리·공실 우선), 부동산 화면 이동. 찜/경매/매물 검색 없음.

### 6. 도움말
- `info.html` 스마트폰 섹션을 v3(보관함, 알림 센터, 회사/증권/부동산/계산기, 비서 프로필 등)로 갱신.

## 변경 파일
- `src/main/java/com/game/buildingstory/service/CompanyPhoneService.java`
- `src/main/java/com/game/buildingstory/web/GameController.java`
- `src/main/resources/templates/fragments/main-phone.html`
- `src/main/resources/static/phone.css`
- `src/main/resources/static/app.js`
- `src/main/resources/templates/info.html`

## 자체 검증
- `node --check src/main/resources/static/app.js` 통과.
- `CompanyPolishEnhancementsTests`, `CharacterSettingsTests` 통과.
- 임시 렌더 감사: 신규 `data-phone-app` 섹션·보관함·계산기·비서 프로필·알림 필터·증권 API 잠금 응답 확인. 도시 화면 HTML 158,968자.
- 전체 `gradlew clean test`: **452건 / 실패 0 / 에러 0 (BUILD SUCCESSFUL)**.

## 검수 포인트
1. 보관함 4칸 고정·드래그 없음, 잠금화면/제어센터/메모/매매/부동산 찜·경매가 실제로 없는지.
2. 알림 읽음/삭제/필터가 플레이어별로 분리되고 기존 결재 폼·딥링크를 방해하지 않는지.
3. 계산기 5종 산식(특히 수수료 0.3% 원 단위 올림, 유상증자 희석, 런웨이)과 자동 채우기 데이터가 정확한지.
4. 증권 API 인증·잠금·빈 목록·가격 갱신, 목표가 triggered 상태와 재무장 동작.
5. 회사/부동산 요약이 기존 서버 계산과 모순되지 않고 SQL/HTML을 과도하게 늘리지 않는지.
6. 모바일/데스크톱 스마트폰 레이아웃, 홈 무스크롤, 폴더 팝오버 z-index, 기존 테스트 호환성.

## 알려진 범위 제한
- 자산/가계부의 월별 그래프·현금 흐름 상세는 이번 구현에 포함하지 않았고 기존 지갑 자산 카드만 유지.
- 캘린더는 기존 월간 그리드+D-Day 목록을 유지(주간/목록 전환 없음).
- 증권 목표가 도달은 앱 로드/새로고침 시 평가해 앱 내 배너로 표시되며, 폰 전역 미니 푸시/알림 센터 연동은 아직 없다.

## 제미나이 검수 후 수정 (P2 4건)
- 알림 센터: FAB/Dock 배지 동기화, 기업 결재는 삭제 대신 읽음만 허용(반복 결재 영구 숨김 방지), 필터/삭제 0건 빈 상태 표시, 알림 키에 링크/액션 포함.
- 계산기: `essentialMonthlyCost`를 `CalculatorDefaults`/화면 모델에 추가해 런웨이 월 필수비 자동 채움. 경량 컨텍스트에서 기업가치가 0이면 `max(paidInCapital, corporateCash)` 폴백. 증자 탭을 `외부투자(희석)`으로 명확화하고 본인 유상증자는 회사 화면 안내. 미사용 `data-calc-loan-payment` 제거.
- 비서 프로필: 기업 설립 전에는 부동산 숙련도/호감도 표시, 기업 오픈 후에는 기업 숙련도/신뢰도 표시. 담당 도시가 역할명에 이미 있으면 중복 표기 제거.
- 증권: 목표가 0/음수/손상값 무시 및 삭제, 목표가 비우고 저장 시 알림 해제, 잠금 시 관심종목 추가 UI 숨김 및 재요청 방지, 401 시 `/login` 이동. 부동산 건물 카드는 해당 도시로 이동.

### 수정 후 검증
- `gradlew clean test`: **452건 / 실패 0 / 에러 0**
- `node --check src/main/resources/static/app.js` 통과
- 성능 실측: `[PERF] SQL=129`, `[PERF-10Y] SQL=133, HTML_KB=341` (가드 140/350KB 이내)
- 남은 P3: 신규 기능 전용 자동화 테스트 부재, HTML 341KB 여유 9KB, 실제 브라우저 시각 검증 미실시.

## E2E 검수 후 7건 수정 + SQL 회수 재검수
- F-01 계산기 overflow: `calcSafe`로 1e18 초과/NaN/Infinity 결과 차단 및 범위 초과 안내.
- F-02 전 화면 기업 요약/SQL: `lightweightPhoneBundle`로 도시·주식에서도 동일 결재·재무 기준 적용. 회사 화면은 기존 `companyEssentialMonthlyCost`를 재사용해 SQL 121/125로 회수.
- F-04 긴급 필터: QuickApprovalItem/AlertItem `urgent` 플래그를 서버에서 전달하고 JS가 우선 사용(딜레마 포함).
- F-03 모바일 390px: `width:min(372px, calc(100% - 20px))`, `max-width`, 480px 이하 `right:10px`, clamp에 clientWidth/clientHeight 사용.
- F-05 운영중단 인터뷰: `PressInterviewView.suspended` 추가, 회사 카드·인터뷰 앱에서 중단 안내와 완료 안내 분리.
- F-06 계정 전환: 폰 열림/현재 앱 sessionStorage 키에 `phonePlayerId` 포함.
- F-07 월세 계산기: `매입가` → `건물 가치 (자동 채움: 시장가 합계)` 라벨/안내 일치.

### 재검수 결과
- `gradlew clean test`: **452건 / 실패 0 / 에러 0**
- `node --check src/main/resources/static/app.js`: 통과
- `[PERF] SQL=121`, `[PERF-10Y] SQL=125, HTML_KB=341` (가드 140 / 350KB 이내)
- 참고 P3: `1e309`(Infinity) 입력은 `calcNumber`가 0으로 처리해 NaN/∞는 없지만 overflow 전용 문구 대신 입력 안내가 나옴. 신규 수정 전용 자동화 테스트 없음. 도시/주식 SQL 실측은 별도 확인 필요.
