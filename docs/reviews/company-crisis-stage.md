# 사옥 무대: 치명 장애 · 회사 상태 사진 · 운영중단과 재가동 (및 bd456f8 보완 4건)

## 목적
- 치명 장애 발생·해결, 운영중단·재가동 순간을 승인된 사옥 무대(`crisis.js`)로 재생한다.
- 기업 화면 상단 사옥 사진을 야경 + 고정 패턴 창문 불빛(회사 전체 슬롯 사용 비율 / 치명 장애 비상등 / 운영중단 소등)으로 바꾼다.
- `bd456f8` 확인 결과로 지적된 4건(못 낸 돈 표기·구 세이브 정산 미재생·맡는 일 보기 펼침 화살표·무대 아래 그림자)을 함께 반영한다.

## 기준 및 범위
- 기준 커밋: `bd456f8` (브랜치 `gemini/company-feel`)
- 신규·변경 파일:
  - 서버:
    - `domain/PlayerCompany.java`: `latestIncidentEvent`, `latestOperationEvent` (nullable, 기존 세이브는 null → 지난 일 미재생)
    - `service/CompanyServiceIncidentService.java`: `CRITICAL` 발생 시 `incident:...`, `COMPLETED` 전환 시에만 `fixed:...` 기록(`MINOR`/`MAJOR`/`FAILED` 미기록)
    - `service/CompanySettlementService.java`: 운영중단 전환 시 `stop:...`, `contributeAndResume` 재가동 성공 시 `resume:...` 기록
    - `web/CompanyCrisisEventView.java` (신규): `CrisisScene` JSON 및 `HqPhotoState`(alt/title/state/slots) 조립
    - `web/CompanyPageModelAssembler.java`: `companyHqPhoto`, `companyCrisisEventsJson` 모델 추가(추가 SQL 0건), `postMonthlyCash == null` 옛 정산 미재생 처리
  - 화면·JS·CSS:
    - `static/company-stage-core.js` (신규): `HQ_STAGE_LAYOUT`, 난수/캔버스/이미지 로드/금액 포맷 공용 모듈
    - `static/company-crisis-stage.js` (신규): 승인된 `crisis.js` 색·시간·움직임 그대로 포팅(`incident`/`fixed`/`stop`/`resume`)
    - `static/company-hq-photo.js` (신규): `hdr.py` 방식 고정 시드 야경+창문 불빛 1회 렌더링(애니메이션 없음, 실패 시 `night{lv}.webp` 유지)
    - `static/company-settlement-stage.js`: 공용 코어 import, 못 낸 돈 있는 달 `"낼 돈"` + 붉은 큰 숫자(실제 못 낸 돈) 표시
    - `static/company-settlement-fx.js`, `company-settlement.js`, `company-settlement-fx.css`: 위기 무대 오케스트레이션(`playCompanyCrisisStage`), 정산 스킵 뒤에도 이어 재생, 키별 1회 재생(`localStorage`), 무대 아래 부드러운 그림자
    - `static/decision-sheet.js`: `"기업 운영 재개"` 알림 결재서 제외(재가동 무대와 겹침 방지)
    - `templates/fragments/company-settlement.html`, `templates/fragments/main-company-panel.html`, `templates/fragments/company-delegation.html`, `static/company-delegation-fx.css`, `static/company-tabs.css`(`.company-band-photo` 112×64 → 140×80), `static/app.js`
  - 테스트:
    - `src/test/java/com/game/buildingstory/CompanyCrisisStageTests.java` (신규, 5케이스)
    - `src/test/js/company-settlement-fx.test.mjs` (3케이스 추가, 총 75/75)

## 코드 확인 사항 (요청 질문 답변)
1. **장애 종료 경로 (`CompanyServiceIncidentStatus`)**:
   - `CRITICAL` 장애는 `RESPONSE_REQUIRED` → `RESPONSE_IN_PROGRESS` → `COMPLETED`(정상 완료) 또는 `FAILED`(운영중단 시 `failActiveResponse` 호출)로 끝난다.
   - `fixed` 이벤트는 `processSuccessfulMonth`에서 `incident.advanceResponseMonth() == true`(`COMPLETED`)일 때만 기록하며, `FAILED` 및 `MINOR`/`MAJOR`(`RESOLVED`)에는 기록하지 않는다.
2. **운영 재가동 경로 (`resumeOperations`)**:
   - 코드 전체에서 `company.resumeOperations(...)` 호출처는 `CompanySettlementService.contributeAndResume`(개인 유상증자) 1곳뿐이다.
3. **재가동 시 겹치는 기존 안내**:
   - `CompanyController.fundCompany`가 `"유상증자 완료 · 기업 운영 재개 · 밀린 비서 월급 지급 ..."` 플래시 `notice`를 보내는데, `decision-sheet.js`의 `/완료 ·/` 정규식에 걸려 결재서(`승인` 도장)가 재가동 무대 위에 겹쳐 뜰 수 있었다. `decisionFromNotice`에서 `"기업 운영 재개"`를 제외해 겹침을 막았다.
4. **겹침 순서 및 전체 길이**:
   - 정산 + 신기록 + 치명 장애: 정산·신기록 무대(8.4초) → 치명 장애 무대(5.85초) = 총 14.25초. 정산 무대를 클릭해 넘겨도 치명 장애 무대가 이어서 재생된다.
   - 정산 + 운영중단: 정산 무대(5.2초) → 운영중단 무대(5.45초) = 총 10.65초.

## 검증 결과
- `node --test src/test/js/*.mjs`: 75/75 통과
- Java 테스트(`CompanyCrisisStageTests`, `CompanyFeelTests`, `CompanyDelegationPreviewTests`, `CompanyPolishEnhancementsTests.stage15`): 전체 통과
- 실서버 Chrome 확인(임시 포트 18443, 세이브 복사본, 확인 후 서버 종료):
  - 사옥 사진 크기 비교: `112×64` → `140×80` 확대 후에도 옆 핵심 숫자 5개 줄바꿈·밀림 없음, 다크·라이트 모두 자연스러움, `alt`/`title`에 상태 문구 포함.
  - 4종 무대(`incident`/`fixed`/`stop`/`resume`), 1440/720/390 다크·라이트, 못 낸 돈 정산 무대(`"낼 돈"` + 붉은 실제 못 낸 돈): 가로 넘침 0px, JS 오류 0건, 클릭 스킵 및 1회 재생(재실행 불가) 통과.
- 원본 세이브 DB(`D:/codex/gameproject/data/building-story.mv.db`) MD5 일치: `f1698a8bd7a89a331da5b2fe714f55a6`.

## 확인하지 못한 것
- 패키징 실행 환경에서의 오디오 체감 볼륨.

## 4900e31 실게임 확인 후속 수정 7건 (및 딥시크 검수 반영)
1. **정산 → 운영중단/장애 발생/장애 해결 seamless 이어짐**: `playCompanyStageSequence`에서 다음 장면이 있으면 `joinOut: true`로 무대 DOM과 캔버스를 유지한 채 `handoff`로 바로 이어 재생하며, 정산 끝의 창문 밝기(`endDim`)를 그대로 이어받아 갑자기 환해지지 않게 수정. 클릭 스킵 시에는 새 무대로 시작.
2. **페이드아웃 세로 경계선 제거**: `company-settlement-stage.js`·`company-crisis-stage.js`에서 레이어별 alpha 곱셈을 제거하고 캔버스 요소 전체 `opacity`로 일괄 페이드 처리.
3. **무대 아래 끝 줄 자름 방지 및 라이트 그림자 완화**: `computeStageBox`에서 `.cd-row`/`.cd-head`/`.cd-calm` 중간에 걸치면 해당 줄 아래 경계까지(최대 1줄 높이) 스냅하고, 라이트 테마 그림자를 옅게 조정.
4. **맡기기 탭 결과 카드 무대 대기**: `isCompanyStageActive()` + `setCompanyStagePending()`을 `company-delegation-fx.js`의 차단 조건에 연결해 무대가 모두 끝난 뒤 결과 카드 연출 시작.
5. **결과 카드 실행 순서 일치**: `CompanyDelegationResult`의 `EnumMap`을 `LinkedHashMap`으로 변경하고, `CompanyDelegationView.buildReport`가 `last.entries()` 삽입 순서(실제 처리 순서)대로 카드를 구성하도록 수정.
6. **2달 지난 해결·재가동 장면 미재생**: `CompanyCrisisEventView`에서 `fixed`(정산 2개월 이상), `resume`(60일 이상) 장면 제외 및 `CompanyCrisisStageTests` 검증 추가.
7. **유상증자 확인 창 "지금 내는 돈" 표시**: `app.js` `renderCommandSummary`에서 `/companies/funding` 폼의 입력 금액을 읽어 `"개인 현금 {금액}"`으로 표시(재가동·일반 유상증자 공통).
