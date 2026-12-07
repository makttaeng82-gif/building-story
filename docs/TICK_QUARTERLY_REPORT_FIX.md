# 월초 `/tick` 분기보고서 중복 키 충돌 및 무한 새로고침 수정

## 원인
- `CompanySettlementService.createQuarterlyReportIfDue`가 분기 번호를 단순히 `(int) (settledMonths / 3)`로만 계산해 저장하면서, 이미 같은 `quarter_sequence`의 `company_quarterly_report`가 존재하는 경우 `UK_COMPANY_QUARTER_SEQUENCE_INDEX_2` 유니크 제약 위반(`SQL Error 23505`)으로 `/tick` 트랜잭션이 매번 롤백되었습니다.
- 프론트엔드 `app.js`의 `advanceDay()`는 `response.ok`를 확인하지 않고 Spring의 500 JSON 오류 응답을 정상 응답처럼 파싱해 `window.location.reload()`를 호출하고 있어, 날짜가 진행되지 않은 채 5초마다 계속 새로고침되는 현상이 발생했습니다.

## 수정 파일
1. [CompanySettlementService.java](file:///D:/codex/gameproject/src/main/java/com/game/buildingstory/service/CompanySettlementService.java#L503-L512)
   - 기존 최신 분기 보고서(`findTop2ByCompanyOrderByQuarterSequenceDesc`)를 먼저 확인해 동일 `endingPeriodIndex`면 기존 보고서를 재사용하고, 새 분기 보고서를 생성할 때는 `Math.max((int) (settledMonths / 3), existing.getQuarterSequence() + 1)`로 중복 키 충돌을 원천 방지했습니다.
2. [app.js](file:///D:/codex/gameproject/src/main/resources/static/app.js#L2863-L2868)
   - `/tick` 응답이 `!response.ok`이면 예외를 던져 오류 시 무의미한 무한 리로드를 방지하도록 보강했습니다.
3. [main.html](file:///D:/codex/gameproject/src/main/resources/templates/main.html#L183)
   - `app.js?v=drawer-v4` 캐시 무효화 갱신.
