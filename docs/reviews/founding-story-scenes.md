# 창업 이야기 3종 장면화

- 작업: 제미나이 (`founding-story-scenes`, 기준 커밋 `f08bda8`)
- 독립 리뷰: 클로드 (사진이 어둡고 돈 소리가 금액보다 먼저 나던 두 가지를 지적했고 `e6726d3`에서 고침)

## 목적

그림 자리에 한글 문자열만 표시되던 제1막·제2막 창업 핵심 이벤트 3종을 기존 장면(`stock-opening`, `chief-residence-scene`)과 같은 풀스크린 장면으로 바꾼다. 금액·조건·시점·선택지·효과 처리는 그대로 유지한다.

## 변경 범위

1. **AI 기업 설립 제안** (`COMPANY_FOUNDATION_UNLOCK`): 기존 1단계 본사 사옥(`/assets/hq/hq-lv1.png`)과 창문 불빛 지도(`/assets/hq/lights/hq-lv1.webp`)에 `deal-lights.js`를 적용해 불빛이 켜지는 장면으로 표시. 열리는 기능(기업 설립·관리직원 인계), 설립 조건(비서 6명 30/30·6개 도시 인계), 초기 출자금(최소 1,500억원)을 함께 안내.
2. **연구원 미팅과 지원금 100억** (`FOUNDATION_SEOUL3_GRANT`): 잠실 중형 비즈니스타워(`/assets/buildings/seoul-3.jpg`) 배경과 지원금 100억원·미팅 장소·다음 준비 안내를 표시.
3. **여의도 AI 프로젝트 루머** (`FOUNDATION_D90_RUMOR`): 여의도 대형 오피스복합(`/assets/buildings/seoul-4.jpg`) 배경과 공개 티저/비밀 유지 두 선택지(`complete`/`cancel`)를 표시.
4. `FoundingStorySceneView.of`가 `effectKey`로 판별하므로, 옛 저장파일에 글자 `imageLabel`로 남아 있던 진행 중 이벤트도 새 장면으로 열린다. 추가 SQL은 0건이다.

## 변경 파일

- 신규:
  - `src/main/java/com/game/buildingstory/web/FoundingStorySceneView.java`
  - `src/main/resources/templates/fragments/founding-story-scene.html`
  - `src/main/resources/static/founding-story-scene.css`
  - `src/main/resources/static/founding-story-scene.js`
  - `src/test/java/com/game/buildingstory/service/FoundingStorySceneTests.java`
- 최소 추가(겹침 방지):
  - `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java` (`foundingStoryScene` 모델 1줄)
  - `src/main/resources/templates/fragments/main-modals.html` (`&& foundingStoryScene == null`)
  - `src/main/resources/templates/main.html` (`founding-story-scene.css?v=1`, `<dialog>` 1줄, `app.js?v=premium-v35`)
  - `src/main/resources/static/app.js` (`hasPausingOverlay`, `hasFullscreenScene`, `showFoundingStoryScene` 호출)

## 확인 결과

- Java 테스트: `FoundingStorySceneTests`(3건), `CompanyFoundationStoryTests`(3건), `ResidenceAndStockSceneTests`(6건) 총 12건 실행, 실패 0건.
- JS 테스트: `node --test src/test/js/*.test.mjs` 34건 실행, 실패 0건.
- 실서버 브라우저 확인(임시 포트 `18468`, 임시 H2 DB, 확인 뒤 즉시 종료):
  - 3종 장면 × 1300×820 / 390×844 × 다크/라이트 총 12장 캡처 및 DOM 점검(콘솔 에러 0, 가로 넘침 0, 일반 모달 겹침 없음, 버튼 줄바꿈·가독성 확인).
  - 캡처 경로: `C:/Users/maktt/AppData/Roaming/orca/chat-scratch/550d57686a10624628ca971013cd9ae1/founding-scenes/captures/`

## 확인하지 못한 것

- 전체 Java 테스트 스위트 720여 건 일괄 실행(관련 3개 테스트 클래스 12건만 실행, 기업 화면 SQL 증가 없음을 `FoundingStorySceneView` DB 무접근으로 코드 확인).
- 실제 브라우저 오디오 청취(헤드리스 환경이라 효과음 호출 경로만 코드로 확인).

## 리뷰 보완 (2차)

- 세 장면 모두 위쪽 건물 사진 밝기와 막을 덜어내고, `seoul-3.jpg`와 `seoul-4.jpg`에도 `/assets/buildings/lights/seoul-3.webp`, `seoul-4.webp` 창문 불빛(`deal-lights.js`)을 적용.
- 지원금 장면(`SEOUL3_GRANT`)의 `cash-big` 소리를 금액 등장 시각(`2.2초`)에 맞추고, `0억원 → 100억원` 카운트업(종료·건너뛰기 시 원문 `"정부 창업 지원금 100억원"` 유지) 추가.

## 새 그림 적용 (2026-12-26, 구현 클로드)

- 연구원 미팅은 `events/research-meeting.webp`, 여의도 소문은 `events/yeouido-rumor.webp`로 바꿨다. 사택 장면은 `seoul-4.jpg` 그대로라 이제 두 장면의 그림이 다르다.
- 여의도 소문은 맨 위층만 불이 켜지며 열린다. 연구원 미팅은 불빛 지도 없이 천천히 물러나는 움직임만 쓴다.
- 너비 860 이하 세로 화면에서는 글이 얼굴을 가리지 않게 두 그림을 위쪽 40%에만 둔다. 높이 740 이하에서는 글이 그림 위로 올라와 그림을 어둡게 한다. AI 기업 설립 제안은 그대로다.
- 조건, 금액, 글, 선택지는 바꾸지 않았다.
- 확인: `FoundingStorySceneTests` 통과, 1920·1300·820·390(높이 844·667)에서 넘침과 콘솔 오류 없음.
- 독립 리뷰(제미나이, 코드 대조): 지적 1건(P2). 높이 740 이하에서 여의도 소문은 캔버스로 그려져 어둡게 하는 규칙이 적용되지 않는다. 반영하지 않음: 390×667 화면에서 원래 어두운 밤 그림이고 글이 얼굴 아래에서 시작해 잘 읽힌다. 어둡게 하면 맨 위층 불빛만 약해진다.
