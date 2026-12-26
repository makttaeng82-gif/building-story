# 비서 개편 4단계: 회사를 세운 뒤의 축하 선물

- 기준 커밋: `01f74df`, 브랜치 `secretary-stage4`
- 분업: 서버 규칙은 클로드, 화면은 제미나이(`secretary-stage4-ui`). 서로 교차 검토한다. 1~3단계 전체 점검은 딥시크.
- 기획: [SECRETARY_STORY_PLAN.md](../content-design/SECRETARY_STORY_PLAN.md) 7장, 대사 [SECRETARY_DIALOGUE.md](../content-design/SECRETARY_DIALOGUE.md)의 "기업 이후 축하 반응"

## 완료 기준

1. 회사를 세운 뒤, 비서의 생일이 있는 달에 1:1 문자에서 선물 여섯 가지 중 하나를 준다. 1년에 한 번이다. 전에 받고 싶다고 말한 선물이면 특별한 반응이 온다.
2. 첫 서비스 출시, 상장, 첫 사옥 이전(Lv.2 완공) 뒤 30일 동안 비서마다 한 번 「축하 전하기」를 누를 수 있다.
3. 값은 받지 않는다. 신뢰가 3 오른다. 안 줘도 벌칙은 없다.
4. 축하할 일이 없으면 버튼이 없다. 여러 개면 먼저 끝나는 것부터 하나씩 나온다.
5. 업데이트 전에 이미 끝난 일은 소급하지 않는다.
6. 회사를 세우기 전의 선물, 합류, 설립 멤버 화면은 그대로다.

## 서버와 화면의 약속

- `phoneCelebrations`: `Map<비서 키, {id, birthday, title, daysLeft}>`. 지금 축하할 수 있는 비서만 있다. `title`은 "생일", "첫 서비스 출시", "상장", "사옥 이전". `daysLeft`는 오늘을 포함한 남은 날이다(1이면 오늘까지). 회사가 없으면 비어 있다.
- `GET /secretaries/{key}/chat`의 `celebration`: 없으면 null. `{id, title, daysLeft, gifts: [{key, name, image}]}`. 생일이면 `gifts`가 여섯, 회사의 큰 순간이면 비어 있다.
- `POST /secretaries/{key}/chat/celebrate`: `occasion`(위의 `id` 그대로), 생일이면 `giftKey`. 응답은 선물·대화와 같은 `Result`다. 다음 축하가 남아 있으면 `chat.celebration`에 바로 이어서 들어온다.
- 회사의 큰 순간은 내가 보낸 글 말풍선과 답장, 생일은 선물 그림 말풍선과 답장이다. 둘 다 서버 기록에 남아 다시 열어도 보인다.
