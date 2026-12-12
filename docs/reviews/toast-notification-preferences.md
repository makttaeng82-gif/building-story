# 토스트 알림 유형과 직접 설정 리뷰

DeepSeek 리뷰를 받았고 검토 결과를 반영했다. 최초 배정 범위는 아래와 같다.

## 변경 목적과 완료 기준

기존 `전체 보기`, `중요 알림만`, `끄기`와 저장된 모드 값을 유지한다. `직접 설정`에서는 6개 그룹의 42개 알림 유형을 개별 또는 그룹 단위로 조절하고, 모드를 바꾼 뒤 돌아와도 선택을 유지한다. 월세, 내 월급, 비서 급여, 증권계좌 입금과 출금처럼 서로 다른 사건은 독립적으로 필터링한다.

## 비교 범위

로컬 작업 폴더 `D:/codex/gameproject`에서 `codex/economy-rebalance`의 기준 커밋 `22def8d`와 다음 파일의 작업 트리 변경분을 비교한다.

- [game-toasts.js](../../src/main/resources/static/game-toasts.js), [toast-types.js](../../src/main/resources/static/toast-types.js) — 유형 분류, 표시·저장·복원, 설정 동기화. `toast-types.js`는 새 파일이라 기본 `git diff`에 나타나지 않는다.
- [workspace-navigation.html](../../src/main/resources/templates/fragments/workspace-navigation.html), [workspace-nav.css](../../src/main/resources/static/workspace-nav.css) — 직접 설정과 유형별 체크박스.
- [app.js](../../src/main/resources/static/app.js) — 토스트 모듈 가져오기와 증권계좌 입출금 알림 유형 전달만 검토한다.
- [main.html](../../src/main/resources/templates/main.html) — `data-action-notice-type` 전달만 검토한다.
- [GameController.java](../../src/main/java/com/game/buildingstory/web/GameController.java), [SpecialLeaseController.java](../../src/main/java/com/game/buildingstory/web/SpecialLeaseController.java) — 액션 알림의 `noticeType` 전달.

기존 임대 협상 변경과 비서 선물 UI 변경은 별도 리뷰 범위다.

## 검토 항목

- 기존 세 모드의 동작과 저장값 호환성을 확인한다. 구형 세션 토스트, 직접 설정 전환·복귀, 개별·그룹 선택, 같은 브라우저의 다른 탭에서 설정이 바뀌는 경우를 검토한다.
- 섞여 전달되는 월간 정산에서 월세와 월급을 독립적으로 끌 수 있는지 확인한다. 임대차 제안, 상장과 상장폐지, 상장사 실적, 배당, 대출 이자와 연체 등이 잘못 분류되거나 다른 알림에 붙는 사례를 찾는다.
- 명시 유형이 있는 액션과 문구로 분류하는 기존 알림을 모두 검토한다. 중요 항목 유실, 중복·대기열, 새로고침·부분 갱신 후 잘못 나타나는 알림을 확인한다.

## 확인한 검증

- Edge 헤드리스 테스트 화면에서 기존 모드, 월세와 월급 분리, 증권계좌 입출금 분리, 그룹 선택, 설정 저장 및 모드 복귀를 확인했다.
- 주요 문구 분류 10건과 선물·날짜 진행 관련 Gradle 테스트 8건이 통과했다. 기존 세이브를 연결한 서버에서 로그인 응답과 새 JS 제공을 확인했다.
- 로그인한 게임에서 실제 알림이 발생하는 전체 흐름은 별도 재현이 필요하다.

## 리뷰 결과

- [DeepSeek 리뷰 전문](toast-notification-preferences.review.md). 승인 권고, P0/P1 없음, P2 4건과 P3 6건.
- P2 네 건을 반영했다. 금액의 중복된 `원`을 제거했고, 월세 조정은 임대료 유형, 지역 변경 실패는 경고 유형으로 보낸다. 상장 확정의 공모가와 법인 조달금은 하나의 상장 알림으로 유지한다.
- 대출 재심사·갱신을 별도 유형으로 추가하고, 건물 매각 안내의 남은 대출은 매각 알림에 남도록 분류를 좁혔다. 모드를 전환해도 새 필터에서 허용하는 기존 팝업은 유지한다. 일반·직접 설정 대기열을 각각 최대 5건으로 맞추고, 직접 설정의 위험 배지에 `주의`를 표시한다.
- 비서 급여와 관리직원 급여를 분리했다. 비서 급여는 정산 당일의 실제 지급 기록을 집계해 직접 설정 모드에서만 표시한다. 검토 반영 후 6개 그룹, 44개 유형이다.
- 금액, 상장·매각 문구, 유형 분류 회귀를 Node 테스트로 확인했다. Edge 헤드리스에서 모드 전환, 지급 알림 표시 여부, 경고 배지, 대기열을 확인했다. Gradle 테스트 9건이 통과했고, 같은 날짜 진행 요청을 다시 보내도 급여 알림이 중복되지 않는 것을 확인했다. 로그인한 게임에서 전체 알림 흐름을 시각적으로 재현하는 검증은 남아 있다.
- 로그인 후 실제 알림 검증을 DeepSeek에 배정했다. 별도 포트, 테스트 계정, 인메모리 DB에서 검증하고 결과를 `toast-notification-preferences.e2e.md`에 남기도록 요청했다.
