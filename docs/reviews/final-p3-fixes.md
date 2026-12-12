# 사용자 경험 최종 점검 P3 후속 수정

- 기준: `codex/economy-rebalance` 작업 트리, 2026-12-12
- 대상: [최종 점검](final-ux-check.md)의 미해결 선물/호감도, 선물 상점/성장, 비서 교육 P3
- 목적: 남은 결함과 자동 검증 공백을 수정하고 DeepSeek에 읽기 전용 재검수를 요청한다.

## 반영 사항

### 선물 상점·성장

- `ShopService.buyGiftItem`은 1~99 범위를 벗어난 POST 수량을 거부한다. 0개·100개 요청에서 현금과 보유량이 바뀌지 않는 MockMvc 테스트를 추가했다.
- 호감도 29→30 경계, 비서가 없는 선물 선구매, 숙련도만 최대인 성장 카드 테스트를 추가했다.
- `appliedSpecialEffectSummary`의 미지원 비서 키 분기는 기존 `specialEffectSummary()`를 반환한다.
- 선물 구매 확인창은 요약 행이 비면 현재 현금·단가·수량으로 상세를 다시 계산한다. 계산 입력도 없으면 빈칸 대신 안내를 표시한다.
- 상점 미리보기·최대 수량·부족액·확인창 상세에 Node 회귀 테스트를 추가했다.

### 선물 지급 후 재진입

- 확인 전 `sessionStorage`에 모달 재열림 키를 쓰던 동작과 모달 submit의 도달 불가 `.confirm-form` 분기를 제거했다.
- 선물 POST 완료 후 서버 flash로 대상 비서 ID를 전달한다. 그 응답으로 렌더된 페이지에서만 비서 목록을 다시 열도록 했다.
- AJAX 실패 복구용 세션 키는 버전업해 예전 키가 남아 있어도 새 페이지 동작에 영향을 주지 않는다.
- 선물 지급 POST와 후속 페이지의 비서 ID 전달을 통합 테스트로 확인한다.

### 비서 교육

- 교육 폼은 모달·배치 패널 모두 공통 제출 가드를 사용하고, 첫 제출 즉시 버튼을 비활성화한다.
- 패널의 교육 예상 문구를 모달과 맞췄다.
- 모달 교육 결과를 패널 피드백에 표시하고, 모달 닫기 후 갱신을 위해 페이지를 불러와도 한 차례 결과 문구를 복원한다.
- 숙련도 1, 경험치 2/3에서 교육 후 숙련도 2, 경험치 1/4가 되는 경계 사례를 통합 테스트에 추가했다.

## 변경 파일

- `src/main/java/com/game/buildingstory/service/ShopService.java`
- `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java`
- `src/main/java/com/game/buildingstory/web/GameController.java`
- `src/main/resources/static/app-ui.js`
- `src/main/resources/templates/fragments/main-modals.html`
- `src/main/resources/templates/fragments/main-secretary-panel.html`
- `src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java`
- `src/test/java/com/game/buildingstory/service/SecretaryOperationsServiceTests.java`
- `src/test/js/app-ui.test.mjs`

## 자체 검증

- 관련 Gradle 통합 테스트 6건: 통과
- `node --test src/test/js/game-toasts.test.mjs src/test/js/app-ui.test.mjs`: 7건 통과
- `git diff --check`: 통과
- 전체 `gradlew test` 전수 실행: 408건, 실패 0·에러 0·스킵 0 (`BUILD SUCCESSFUL`).
- DeepSeek가 남긴 미지원 비서 효과 기본 분기 테스트 공백은 합성 카탈로그 단위 테스트로 보완했고, 추가 테스트 단독 통과.
- 로컬 서버: 기존 8080 프로세스를 작업 트리에서 재시작, 같은 `jdbc:h2:file:./data/building-story` 사용 확인. `GET /login` 200.

## 독립 재검수 요청 범위

읽기 전용으로 다음 항목을 확인한다.

1. 수량 0·100 POST의 거부 및 현금/보유량 불변.
2. 선물 지급 완료 전에는 재열림 ID가 저장되지 않고, 완료 후 대상 비서가 다시 열린다.
3. 교육 패널/모달의 동일 문구와 중복 제출 방지, 모달 닫기 후 결과 피드백 유지.
4. 2/3 숙련도 이월, 호감도 29→30, 선물 대상자 없음, 한 성장치 최대 카드의 회귀 테스트.
5. 동적 선물 요약·최대 수량·확인창 상세 fallback과 1264px 화면 정렬.
6. 미지원 효과 기본값과 비어 있지 않은 확인창 fallback.

실제 저장 데이터로 거래하거나 게임 날짜를 진행하지 않는다. 브라우저 검증은 별도 임시 DB·테스트 계정을 사용한다.

## 독립 재검수

- 요청: `msg_a44c1a6b1c5a`
- 1차 결과: DeepSeek `msg_0b5a4c8f1c88`, **승인 권고** — 신규 결함 없음, P0/P1/P2 0건.
- 1차 검증: 전체 Gradle 410건(저장소 408 + 임시 전용 2), 실패·에러 0; Node 7건 통과. 별도 테스트 계정·임시 DB 브라우저에서 선물 POST 재진입, 교육 결과 유지, 동적 계산·확인창, 1264px 레이아웃 확인. 실제 세이브와 8080은 미접촉.
- P3 참고 조치: `SecretaryOperationsServiceTests.unsupportedSecretaryEffectKeepsCatalogSummary`가 합성된 미지원 키에서 기존 요약 기본값을 확인한다. 단독 테스트 통과.
- 후속 결과: DeepSeek `msg_10499cf7cb6f`, **P3 공백 해소 확인**. 전체 Gradle 411건(저장소 409 + 임시 전용 2), 실패·에러·스킵 0.
- 상태: 검수 완료. 참고: DeepSeek는 JAR·SHA·패치노트를 검증하지 않았다. JAR smoke 검증은 구현자가 별도 수행했다.

## 배포 준비

- 현재 공개 최신 릴리스 v0.4.7을 기준으로 다음 버전을 v0.4.8로 준비했다.
- 자동 업데이트용 JAR: `build/release/building-story-v0.4.8.jar` (153,224,032 bytes)
- SHA-256: `716979E3DCB668BBC964BA5A8B25EF8E914807A6154287C9F48DDD640306578B`
- JAR 임시 실행 검증: H2 인메모리 DB, 포트 18088에서 `/login` 200, `/app-ui.js` 200.
- 8080 개발 서버는 같은 `jdbc:h2:file:./data/building-story`로 재시작했고 `/login` 200.
- [v0.4.8 패치노트 초안](../RELEASE_NOTES_v0.4.8.md)을 작성했다.
- 최종 후속 테스트는 테스트 파일만 변경해 JAR 코드는 바뀌지 않았다. SHA-256은 동일하다.
- GitHub 업로드와 태그 생성은 하지 않았다.
