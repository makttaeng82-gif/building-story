# 별도 도움말 화면(`/info`) 삭제

- 기준 커밋: `ac94e59`, 비교 대상: 작업 폴더의 커밋하지 않은 변경
- 배경: 모든 설명을 게임 안 도움말 창에 담기로 한 결정에 따라 사용자가 삭제를 지시
- 구현: Claude

## 동작

| 항목 | 내용 |
|---|---|
| 삭제 | `info.html`, `help-{company,property,stock}-extra.html`, `help.css`, `help.js`, `InfoPageModelAssembler`, `GameController`의 `/info`. 주소를 열면 404 |
| 함께 정리 | 그 화면에서만 쓰던 `navigation('info')` 분기, `styles.css` 규칙, `app-ui.js`의 이미지 크게 보기, `GameService.reputationTiers()`·`stockSpecs()` |
| 도움말로 옮긴 설명 | 성장단계 기준, 부서 업무 효과, 제품 수치와 자연 감소, 프로젝트와 계약, 회사 방침, 연산망 비용, 조직관리 시스템, 경영 안건, 주주총회(새 항목 9개)와 기본 확률·공모주 배정·차트 표식·자율 운영 순서·법인세·기업 비서 급여(기존 항목에 추가) |
| 옮기지 않은 것 | 코드와 다른 설명(예약 주문 없음, 1년 안에 팔면 지원금 회수 등)과 이미 도움말이나 화면에 나오는 내용 |

## 리뷰 요청 범위와 완료 기준

1. 삭제한 화면·클래스·메서드를 아직 쓰는 곳이 있는지(`src/main`, `src/test`)
2. `workspace-navigation.html`, `main-asset-flow.html`이 네 화면에서 전과 같은지
3. `help-modal.js` 새 설명의 숫자가 코드와 맞는지(`CompanyGrowthStage`, `CompanyDepartmentActionService`, `PlayerCompany`, `CompanyCloudPlan`, `CompanyComputeTier`, `CompanyOrganizationSystem`, `CompanyMarketService`, `CompanySettlementService`)
4. 바꾼 시험이 `/info` 외의 검증을 잃지 않았는지

완료 기준: P0·P1 없음. 코드는 수정하지 않는다. Codex는 사용자 지시로 제외한다.

## 리뷰 결과와 처리

독립 리뷰(리뷰냥이 전달): P0·P1 없음, P2 1건, P3 1건. 도움말의 숫자는 모두 코드와 일치.

| 지적 | 처리 |
|---|---|
| P2 정적 파일의 `?v=`가 그대로라 옛 캐시가 남을 수 있음 | 고치지 않음. 서버가 정적 파일에 `Cache-Control: no-cache`를 보내 매번 새 파일인지 확인한다 |
| P3 법인세 감면의 하한 10%가 도움말에 없음 | 고치지 않음. 비서 감면은 그 뒤에 따로 적용되어 실제 세율은 10%보다 낮아질 수 있다 |

## 검증

- Java 전체 시험 통과, JS 시험 19개 통과
- 도시·주식·기업·사옥 화면과 새 도움말 항목을 어두운 화면, 밝은 화면, 390px에서 확인. 가로 넘침 없음
- `/info`는 404

## 이어서 고친 표시 오류

가격 전략 이름 옆의 수치(`PlayerCompany.getPricingStrategyLabel`)가 실제 계산과 달랐다. `CompanyMarketService`의 값(저가 단가 -8%·시장성장 +18%, 프리미엄 단가 +14%·가격 매력 -15%)과 단추 문구에 맞췄다. 계산은 바꾸지 않았다.
