# 비서 선물과 호감도 UI 리뷰

DeepSeek 리뷰 결과를 확인했다. 새 워커에 인증 오류가 발생해 기존 Orca의 DeepSeek 채팅으로 검토를 진행했다. Gemini는 사용 한도로 이번 배정에서 제외했다.

## 변경과 완료 기준

비서 목록에서는 현재 호감도 경험치와 다음 단계까지 남은 수치가 보여야 한다. 선물창에서는 사용 구간과 이번 수량 한도를 볼 수 있어야 한다. 수량 변경 시 획득 경험치와 예상 호감도가 갱신되고, 지급 후에는 서버가 계산한 결과가 표시되어야 한다.

## 비교 범위

로컬 작업 폴더는 `D:/codex/gameproject`다. `codex/economy-rebalance`의 기준 커밋 `22def8d`와 아래 파일의 커밋 전 변경분을 비교한다.

- [ShopService.java](../../src/main/java/com/game/buildingstory/service/ShopService.java)
- [app-ui.js](../../src/main/resources/static/app-ui.js)
- [styles.css](../../src/main/resources/static/styles.css)
- [gift-picker.html](../../src/main/resources/templates/fragments/gift-picker.html)
- [main-modals.html](../../src/main/resources/templates/fragments/main-modals.html)
- [BuildingStoryApplicationTests.java](../../src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java)

`app.js`, `special-lease.js`, `main.html`의 임대 협상 변경은 별도 작업이다.

## 검토 항목

- **DeepSeek** — 미리보기와 실제 지급 결과를 비교한다. 같은 단계에서 경험치가 쌓일 때, 호감도 10에서 11로 올라갈 때, 최대치 30에 도달할 때를 확인한다. 보유량과 사용 구간 제한도 확인한다.
- **DeepSeek** — 배치된 비서 패널과 보유 비서 목록에서 선물 확인, 취소, 재진입을 검토한다. 비서 배치 후 목록이 부분 갱신되어도 확인창이 열리는지 확인한다.

## 검증과 결과

- Codex가 선물 관련 통합 테스트 6개를 실행했고 모두 통과했다. 미리보기의 구간 전환, 여러 단계 상승, 최대 호감도 계산도 별도로 확인했다.
- 로그인한 브라우저에서 선물을 지급하고 목록을 갱신하는 검증은 남아 있다.
- [DeepSeek 리뷰 결과](secretary-gift-affinity.review.md). 리뷰어 판정은 P0/P1 없음, P2 1건과 P3 4건이다.
- P2는 Edge 테스트 화면에서 재현했다. 선물창을 연 상태에서 교육으로 목록을 갱신하고 다시 열면 같은 ID의 창 2개가 동시에 표시됐다. 목록 교체 전에 기존 창과 해당 확인창을 정리하도록 수정했다. 같은 경로에서 창이 1개만 열리고 확인 버튼이 동작하는 것을 확인했다.
- 같은 창 정리 문제로 기록된 P3도 반영했다. 비서 목록을 닫으면 그 목록의 선물창이 함께 닫힌다. 갱신 요청 중 열었던 확인창도 기존 폼이 교체될 때 닫히는 것을 브라우저에서 확인했다. 나머지 P3 세 건은 검토 대기다.
- DeepSeek가 회신을 인증 오류가 난 이전 워커로 보냈다. Codex는 DeepSeek 채팅 기록과 결과 파일에서 회신을 확인했다.
