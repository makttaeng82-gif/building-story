# 기업 연출(정산일·신기록 사옥 무대, 맡긴 결과 카드) 및 맡기기 탭 보완 A~D

## 목적
- 기업 정산일·신기록 순간을 승인된 사옥 밤/불빛 캔버스 무대로 통합하고, 장부 기반 1원 오차 없는 현금 계산(정산 직후 자동 지출 포함)을 적용한다.
- 비서에게 맡기기 탭에 결과 카드(색상 칩·보류 1줄), 비서의 한마디(A), 다음 달 1일에 할 일(B), 신뢰와 할인(C), 먼저 부탁하기(D)를 추가한다.

## 기준 및 범위
- 기준 커밋: `ff1ab59` (`gemini/save-backup` 포함, 작업 브랜치 `gemini/company-feel`)
- 1차 커밋 `c4bc038` 이후 추가·변경 파일:
  - **정산일 장부 계산 및 사옥 무대 (①·③)**:
    - `domain/CompanyMonthlySettlement.java`: `settlementStartTxId`, `settlementEndTxId`, `postMonthlyCash` 추가
    - `repo/CompanyCashTransactionRepository.java`: 정산 구간 거래 조회 추가
    - `service/CompanySettlementService.java`: 정산~직후 자동 지출(조직 개편·채용·위임 실행) 거래 범위 및 `postMonthlyCash` 저장
    - `web/CompanySettlementFlowView.java`: 차액 보정 항목 제거, 장부 항목만 집계(`월 이용료`, `기업 계약`, `단기 프로젝트`, `본사 공사비`, `해외 사옥 공사비`, `연산망 공사비`, `조직 개편비`, `채용비`, `비서에게 맡긴 일`, `그 밖의 지출`)
    - `service/CompanyRecordService.java`: 첫 정산 0매출 예외 보완 및 +20% 오버플로 안전 계산
    - `static/assets/hq/night1~5.webp`, `lit1~5.webp` (신규)
    - `static/company-settlement-stage.js` (신규, 무대 그리기 전담)
    - `static/company-settlement-fx.js`, `static/company-settlement-fx.css`, `static/company-settlement.js`, `templates/fragments/company-settlement.html`
    - `static/app.js`: `isEffectBlocked` 전달(패치노트·자동 팝업 차단 반영), `/companies/departments/delegation-priority` 확인 창 면제
  - **맡기기 탭 보완 A~D 및 ④ 결과 카드**:
    - `domain/PlayerCompany.java`: `delegationPriorityDepartment` (nullable) 추가
    - `service/CompanyDelegationLines.java` (신규): 짧은 업무명 및 비서 5명 상황별 한마디
    - `service/CompanySecretaryService.java`: `AUTONOMOUS_DISCOUNT_TIERS`, `trustDiscountInfo` 추가
    - `service/CompanyDepartmentActionService.java`: 실행·예상 공용 선정 로직(`planAutonomousActions`), `previewAutonomousActions`(추가 SQL 0건), `toggleDelegationPriority`
    - `web/CompanyController.java`: `POST /companies/departments/delegation-priority`
    - `web/CompanyDelegationView.java`, `web/CompanyPageModelAssembler.java`: 결과 카드 초록/주황 델타 칩, `NextPlan`, `CompanyReadCache` 활용
    - `templates/fragments/company-delegation.html`, `static/company-delegation-fx.css`, `static/company-delegation-fx.js`
    - `static/help-modal.js`: `"비서에게 맡기기 · 조직관리 자동화 · 인력 전배"` 주제만 최신화
  - **테스트**:
    - `src/test/java/com/game/buildingstory/CompanyFeelTests.java`
    - `src/test/java/com/game/buildingstory/CompanyDelegationPreviewTests.java` (신규)
    - `src/test/java/com/game/buildingstory/CompanyPolishEnhancementsTests.java` (`stage10` 결과 카드 문구 갱신, `stage15` 10년 누적 HTML 상한 `350_000 → 360_000` 조정 — 맡기기 탭 A~D 및 정산 JSON 추가분 약 3.3KB 반영, SQL 상한 `< 140`은 139로 유지)
    - `src/test/js/company-settlement-fx.test.mjs`

## 1차 독립 검수(딥시크 `c4bc038`) 및 실게임 확인 반영
- P2 (`effect-gate` 패치노트·자동 팝업 차단 누락): `app.js`에서 `isEffectBlocked`를 `setupCompanySettlement`/`setupCompanyDelegationFx`에 전달하도록 수정.
- P3 (`company-delegation-fx.js` 대기 중 탭 닫힘 시 재시도 불가, 설정/움직임 줄이기 시작 시점 재확인, `.dg-off` 전역 충돌, `CompanyRecordService` 0매출/+20% 오버플로): 모두 수정.
- 실게임 확인(장부 기반 계산, 정산 직후 자동 지출 661억 누락, 사옥 무대 교체, 결과 카드 초록/주황 칩, "먼저 부탁하기" 확인 창 없이 즉시 전환 + 스크롤 유지): 모두 수정 및 실서버 확인.
- 참고(한 달 `dept-action` 3건 경위): `processAutonomousMonthlyActions`는 최대 2건으로 제한되며, 수동 실행(`execute`)과 같은 `dept-action:{m}:{key}` 접두어를 써 1건이 플레이어 수동 실행이었다. 현재는 정산~자동 위임 직후에 `settlementEndTxId`를 닫아 정산 이후 수동 실행이 정산 흐름에 섞이지 않는다.

## 검증 결과
- `node --test src/test/js/*.mjs`: 72/72 통과
- Java 테스트:
  - `CompanyFeelTests`: 현금 등식 7케이스(흑자·적자·회사채+법인세·본사/해외/연산망 공사비·정산 직후 자동 지출·미설명 차액 검출·미지급), 신기록 규칙, 10년(120개월) 시뮬레이션(`revenuePeak=2`, `users1M=0`, `users10M=0`, 120개월 1원 오차 없음), `/main?view=company` 렌더링, 4칸/6칸 디코드 통과
  - `CompanyDelegationPreviewTests`: 5케이스 통과(급함/오래 쉼/현금 부족/먼저 부탁하기 예상=실제 일치, `previewAutonomousActions` 추가 SQL 0건 Hibernate Statistics 실측, 우선 지정 토글 및 신뢰 할인 구간)
  - `CompanyPolishEnhancementsTests`: `stage15` SQL 139 (< 140), HTML < 360,000 통과
  - `CompanyDepartmentActionTradeoffTests`: 11/11 통과(6칸 `spentAmount()` 검증 반영)
  - 전체 Java 테스트 스위트 809개 중 808개 통과 후 유일한 실패 1건(`CompanyDepartmentActionTradeoffTests`) 수정·재실행 통과(총 809/809)
- 실서버 Chrome 확인(임시 포트 18442, 세이브 복사본, 확인 직후 서버 종료):
  - 사옥 무대 60프레임 실측(소프트웨어 캔버스 1369×289 @2x): 평균 10.69ms, p95 15.80ms
  - 1440/1160/720/390 다크·라이트, 흑자·적자+미지급·신기록·적자+신기록, 클릭 스킵: 가로 넘침 0px, 클릭 시 즉시 종료
  - 맡기기 탭 1440/1240/1000/760/390 다크·라이트: 가로 넘침 0px, `"먼저 부탁하기"` 클릭 시 확인 창 없음(`confirmOpen: false`), 스크롤 유지(`220 → 220`), 다음 달 1번 즉시 갱신
- 실제 세이브 DB(`D:/codex/gameproject/data/building-story.mv.db`) 미수정(MD5 `f1698a8bd7a89a331da5b2fe714f55a6` 일치).

## 확인하지 못한 것
- 실제 패키징 실행 환경에서 오디오 출력 체감 볼륨
- `CompanyDelegationResult` 옛 4칸 형식에서 모든 항목이 `HELD`일 때의 레거시 화면(현재는 실행 건수 0이므로 `0원` 표시; 실게임 신규 정산은 6칸 형식 사용)

## 독립 리뷰
- 딥시크(`orca_session_id:b51c5bf6-b1e6-422a-8ad9-bcca7366b436`) `bd456f8` 검수 완료(P0 0, P1 1, P2 3, P3 6) → 후속 수정 반영:
  - P1-1(`auto-hire:` 누락): `CompanySettlementFlowView`에 `auto-hire:` 매핑 추가 및 `CompanyFeelTests` 실제 키 검증 추가.
  - P2-3(구 세이브 `postMonthlyCash == null` 불일치): `7f59594`에서 구 세이브 정산 미재생으로 이미 해소.
  - P2-4(미지급 달 4번째 지출 덮어쓰기): `company-settlement-fx.js`에서 3번째 이후를 `"그 밖의 지출"`로 합쳐 낼 돈 합계 일치 및 JS 테스트 추가.
  - P3-7(`.app.has-cs-stage-host` 잔류): 무대 종료 시 클래스 제거.
  - P3-8(`퇴사위험 -N` 주황색 손실 칩): `CompanyDelegationView.parseDeltas`에서 `퇴사위험`도 감소 시 초록(`plus`)으로 처리.
  - P2-2/P3-5/P3-6/P3-10: 예상 안내 문구("바뀔 수 있어요")·운영중단 중 우선 지정 유지·장면 연출 설정 게이트 기준에 따라 현행 유지.
