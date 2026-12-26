# 비서 개편 2단계: 합류 전 문자와 문자 선물

- 기준 커밋: `a178a7f`, 브랜치 `secretary-stage2`
- 분업: 서버 규칙은 클로드, 화면·문구·그림은 제미나이. 서로의 코드를 교차 검토한다.
- 기획: [SECRETARY_STORY_PLAN.md](../content-design/SECRETARY_STORY_PLAN.md) 5·6장, 대사 [SECRETARY_DIALOGUE.md](../content-design/SECRETARY_DIALOGUE.md)

## 완료 기준

1. 비서가 한 명도 없어도 문자가 열리고, 1월 3일에 설아름의 안부 문자가 와 있다.
2. 만난 비서와 이틀에 하나씩 문자를 나눈다. 처음 한 번만 경험치 +1.
3. 선물은 1:1 문자에서만 준다. 15종, 한 번에 하나, 같은 사람에게 5일에 한 번. 합류 전에는 디저트만.
4. 호감도 5가 되면 마지막 문자가 열리고, 보내면 답장 뒤에 합류 창이 뜬다. 창을 닫으면 담당 도시에 배치된다.
5. 상점의 선물 칸과 옛 선물 창이 없다. 사 둔 선물은 옛 가격으로 한 번만 돌려준다.
6. 기업을 세운 뒤, 휴직 중, 호감도 30에는 선물할 수 없다.

단체방 환영 인사와 30/30 창은 3단계, 축하 선물은 4단계다.

## 서버와 화면의 약속

모델 `phoneContacts`: 아직 합류하지 않은, 문자할 수 있는 비서 목록. 필드 `key, name, avatar, status, preview, unread`. 합류한 비서는 지금처럼 `gamePhone`에 있다.

`GET /secretaries/{key}/chat` (예: `secretary-2`)

```json
{
  "key": "secretary-2", "name": "설하은", "joined": false, "met": true, "onLeave": false,
  "today": 41, "affinity": 2, "experience": 1, "required": 4, "proficiency": 0,
  "messages": [
    {"me": true, "text": "…", "gift": null, "day": 39},
    {"me": true, "text": null, "gift": {"key": "dessert", "name": "디저트", "image": "/assets/shop/gift-dessert.webp"}, "day": 40},
    {"me": false, "text": "…", "gift": null, "day": 40}
  ],
  "talk": {"visible": true, "available": false, "waitDays": 1, "label": "대화하기", "last": false},
  "gift": {"visible": true, "available": true, "waitDays": 0, "reason": "", "options": [
    {"key": "dessert", "name": "디저트", "image": "…", "price": 450000, "priceText": "45만원", "experience": 3, "affordable": true}
  ]}
}
```

- `POST /secretaries/{key}/chat/talk`, `POST /secretaries/{key}/chat/gift` (`giftKey`)는 `{"ok", "notice", "added": [메시지…], "scene": true/false, "chat": 위와 같은 전체 상태}`를 준다. `ok`가 거짓이면 `notice`를 보여 준다.
- `added`는 이번에 새로 생긴 말풍선이고 순서대로다. 내 말풍선 → 입력 중 → 답장으로 보여 준다. 내 말만 있을 수도 있다.
- `scene`이 참이면 답장이 다 나온 뒤 화면을 새로 고친다. 서버가 합류 창을 띄운다.
- `talk`는 합류 전에만 보인다. `messages`는 합류 전 대화와 모든 선물이다. 합류한 비서의 업무 수다·개인 이야기는 지금처럼 브라우저에 두고, 저장할 때 그날의 `today`를 함께 적어 날짜순으로 섞는다.
- `gift.reason`은 선물할 수 없을 때의 짧은 설명이다("3일 뒤", "휴직 중").
