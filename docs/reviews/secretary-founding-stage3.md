# 비서 개편 3단계: 단체방 환영과 기업 조건 충족 창

- 기준 커밋: `cccdff2`, 브랜치 `secretary-stage3`
- 분업: 서버 규칙은 클로드, 화면·문구는 제미나이(`secretary-stage3-ui`). 서로 교차 검토한다.
- 기획: [SECRETARY_STORY_PLAN.md](../content-design/SECRETARY_STORY_PLAN.md) 3·6·8장, 대사 [SECRETARY_DIALOGUE.md](../content-design/SECRETARY_DIALOGUE.md)

## 완료 기준

1. 비서가 합류하면 단체방에 먼저 온 비서 두 명까지의 환영과 새 비서의 첫마디가 순서대로 보인다. 아무도 없으면 혼자 하는 말이 보인다. 30일 동안 남고, 읽기 전에는 숫자 표시가 있다.
2. 호감도와 숙련도가 모두 30이 되면 비서마다 한 번 기업 조건 충족 창이 뜬다. 선물로 채웠으면 반응 문자가 끝난 뒤, 교육이나 매월 경험치로 채웠으면 도시 화면에서 뜬다. 여러 명이면 한 명씩이다.
3. 창에 설립 멤버 여섯 자리와 "설립 멤버 N/6"이 보인다. 이번 비서도 센다.
4. 월급이 밀렸거나 휴직 중이면 뜨지 않고, 갚으면 뜬다. 회사가 있으면 뜨지 않는다. 옛 세이브에서 이미 30/30이던 비서는 지나간 것으로 본다.
5. 합류한 비서의 문자 목록에 마지막으로 나눈 문자가 보인다.

축하 선물은 4단계다.

## 서버와 화면의 약속

회사를 세운 뒤에는 `phonePreviews`, `phoneWelcomes`가 비어 있다.

- `phonePreviews`: `Map<비서 키, {text, day}>`. 서버에 남은 마지막 문자. 브라우저에 더 나중 날짜(`d`)의 대화가 있으면 그쪽을 보여 준다.
- `phoneWelcomes`: 오래된 것부터 최대 2개. `{key, name, day, lines: [{key, text}]}`. `lines`의 마지막은 새로 들어온 비서의 말이다. 말하는 사람의 이름·그림·역할은 기존 `data-phone-sec-roster`에서 찾는다.
- `foundingMembers`: 기업 조건 충족 창(`effectKey`가 `SECRETARY_SCENE:READY:`로 시작)이 떠 있을 때만 있고 나머지는 null. `{count, members: [{key, name, avatar, member}]}`. `members`는 항상 여섯이고 도시 순서다.
- 선물 응답의 `scene`은 기업 조건 충족 창이 뜰 때도 참이다. 지금 있는 처리(도시 화면으로 이동)가 그대로 맞는다.
