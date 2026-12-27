# 기업 연출 3종 (기업 정산일 · 신기록 순간 · 비서에게 맡긴 결과)

## 목적
기업 화면의 월 정산과 위임 결과, 신기록 달성 순간을 한눈에 알아보기 쉽고 가벼운 연출로 전달한다. 시간은 멈추지 않고 조작도 막지 않으며, 클릭 시 즉시 넘어간다.

## 기준 및 범위
- 기준 커밋: `ff1ab59` (`gemini/save-backup` 포함, 작업 브랜치 `gemini/company-feel`, 작업 폴더 `C:/Users/maktt/orca/workspaces/gameproject/company-feel`)
- 변경·신규 파일:
  - 1번(기업 정산일):
    - `src/main/java/com/game/buildingstory/web/CompanySettlementFlowView.java` (신규)
    - `src/main/resources/static/company-settlement-fx.js` (신규)
    - `src/main/resources/static/company-settlement-fx.css` (신규)
    - `src/main/resources/static/company-settlement.js`
    - `src/main/resources/templates/fragments/company-settlement.html`
    - `src/main/resources/templates/main.html`
    - `src/main/resources/static/app.js`
  - 3번(신기록 순간):
    - `src/main/java/com/game/buildingstory/domain/PlayerCompany.java` (nullable 컬럼 4개 추가)
    - `src/main/java/com/game/buildingstory/service/CompanyRecordService.java` (신규)
    - `src/main/java/com/game/buildingstory/service/CompanySettlementService.java`
    - `src/main/java/com/game/buildingstory/web/CompanyPageModelAssembler.java`
    - `src/main/resources/static/company-settlement-fx.js` / `.css`
  - 4번(비서에게 맡긴 결과):
    - `src/main/java/com/game/buildingstory/service/CompanyDelegationResult.java`
    - `src/main/java/com/game/buildingstory/service/CompanyDepartmentActionService.java`
    - `src/main/java/com/game/buildingstory/web/CompanyDelegationView.java`
    - `src/main/resources/templates/fragments/company-delegation.html`
    - `src/main/resources/static/company-delegation-fx.js` (신규)
    - `src/main/resources/static/company-delegation-fx.css` (신규)
  - 테스트:
    - `src/test/java/com/game/buildingstory/CompanyFeelTests.java` (신규)
    - `src/test/js/company-settlement-fx.test.mjs` (신규)

## 완료 기준
1. **1번(기업 정산일)**:
   - `CompanyMonthlySettlement`의 실제 값만 사용하며, `openingCash + sum(화면 항목) == closingCash`가 흑자·적자·회사채 원금 상환·법인세·사옥/연산망 공사비·미지급 모든 달에서 1원 오차 없이 성립한다.
   - 0원 항목 제외, 받는 돈 최대 3개(초록 `+`), 내는 돈 최대 4개(주황 `-`, 초과 시 작은 항목은 `기타 지출`로 묶음).
   - 전체 4초 이내, 클릭 즉시 종료, `pref.settlementFx` 꺼짐 시 미재생, 움직임 줄이기 시 결과 카드만 표시, `effect-gate.js`로 차단 창 닫힌 뒤 재생, `front-page.js`로 `/play` 뒤 프레임 재생 방지, 기존 `animatePaidUsers` 및 첫 정산 안내 창과 순서대로 겹치지 않게 재생.
2. **3번(신기록 순간)**:
   - 월매출 최고 기록(직전 축하 기록보다 +20% 이상 AND 6개월 이상 경과), 유료 이용자 100만·1,000만 최초 돌파 시 2~3초 금빛 폭발 및 배너 표시.
   - 같은 달 여러 개면 가장 큰 것 하나만(`1,000만 > 100만 > 월매출`), 정산일 연출 끝난 뒤 이어서 재생.
   - 기존 세이브(새 컬럼 null)에서 이미 넘은 기록이 첫 실행 때 갑자기 터지지 않음. 순위 연출 없음.
3. **4번(비서에게 맡긴 결과)**:
   - 결과 카드가 비서에게 맡기기 탭 맨 위에 보이고, 아래 목록에서는 카드에 나온 부서의 지난 결과를 빼서 중복 표시하지 않음(미실행 안내·비서 없음 안내는 유지).
   - `CompanyDelegationResult`가 금액과 할인율을 별도 칸(6칸)으로 저장하고, 옛 세이브(4칸)도 오류 없이 읽어 저장 문장을 그대로 보여 주며 합계는 숨김.
   - 한 일을 먼저, 못 한 일을 뒤에(`보류 · 이유` 작은 한 줄, 0원 없음, 읽히는 색). `"쓴 돈"` 표기. 상단 법인현금 숫자는 건드리지 않고 바닥 합계만 카운트업.
   - 월급 밀림/운영중단 시 안내가 먼저 보이고 카드 연출 미재생. 탭을 실제로 열었을 때 같은 달 1회만 재생.

## 검증 결과
- `node --test src/test/js/*.mjs`: 71/71 통과
- `.\gradlew.bat test --tests "com.game.buildingstory.CompanyFeelTests" --tests "com.game.buildingstory.desktop.SaveBackupTests" --no-daemon`: 전체 통과
  - 현금 등식 단위 테스트 5케이스(흑자·적자·회사채 원금+법인세 압축·사옥/연산망 공사비·미지급) 통과
  - 신기록 규칙 및 기존 세이브 초기화 단위 테스트 통과
  - 10년(120개월) 실측 시뮬레이션: 120개월 매달 현금 등식 100% 일치, 월매출 신기록 2회(`revenuePeak=2`, `users1M=0`, `users10M=0`)
  - `/main?view=company` MockMvc 렌더링 200 OK (`LazyInitializationException` 없음)
  - `CompanyDelegationResult` 옛 형식(4칸) 및 새 형식(6칸) `decode` 테스트 통과
- Chrome headless 화면 확인(1440/1240/1000/390, 다크·라이트): 1·3·4번 모두 가로 넘침 0px, 4번 재생 시 상단 법인현금 변동 없음 확인.
- 실제 세이브 DB(`D:/codex/gameproject/data/building-story.mv.db`) 미수정(시작 MD5 `f1698a8bd7a89a331da5b2fe714f55a6`).

## 확인하지 못한 것
- 실제 패키징 실행 환경에서 오디오 출력(효과음 체감 볼륨) 및 `/play` 백그라운드 iframe 전환 직후 프레임 타이밍 실측
- 전체 Java 테스트 스위트 일괄 실행(관련 테스트 및 백업 테스트 중심 실행)

## 독립 리뷰
- 딥시크(`orca_session_id:b51c5bf6-b1e6-422a-8ad9-bcca7366b436`) 검수 대기 중.
