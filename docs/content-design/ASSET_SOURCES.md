# 외부 소재 출처

## 매매 장면 효과음 (`static/assets/sfx/deal-*.mp3`)

앞 무음과 길이, 소리 크기만 다듬었다. 모두 저작자 표시 없이 상업적으로 쓸 수 있는 CC0다.

| 파일 | 원본 | 제작자 | 조건 확인 |
|---|---|---|---|
| deal-keys | [keys_rattle6](https://freesound.org/s/51446/) | vibe_crc | 원본 페이지 CC0 확인 |
| deal-keys-down | [Put Down Keys](https://freesound.org/s/248046/) | sophiehall3535 | 원본 페이지 CC0 확인 |
| deal-register | [Cash Register Purchase](https://freesound.org/s/209578/) | Zott820 | 원본 페이지와 재료 녹음([184438](https://freesound.org/s/184438/), CapsLok) 모두 CC0 확인 |
| deal-profit, deal-loss | [Music Jingles](https://kenney.nl/assets/music-jingles) STEEL02, SAX07 | Kenney | 검색 결과의 공식 목록에 CC0. 공식 페이지는 자동 접속이 막혀 직접 열어 보지 못함 |
| deal-door, deal-paper | RPG Audio doorOpen_1, bookFlip1 | Kenney | 내려받은 [모음 저장소](https://github.com/ismetcabbar9-oss/kenney-audio-assets)의 CC0 문서로만 확인. 공식 페이지는 직접 열어 보지 못함 |

쓰지 않은 소리: 위키미디어의 `Cash register.ogg`. 위키미디어에는 퍼블릭 도메인으로 적혀 있으나 원본인 [SoundBible](http://soundbible.com/333-Cash-Register-Cha-Ching.html)에는 "Personal Use Only"로 적혀 있다.

## 매매 장면 그림 (`static/assets/deal/*.webp`)

책상, 계약서, 인장, 열쇠. Gemini 이미지 생성으로 만들고 초록 배경을 지웠다.

## 주식·기업·사옥·승급 장면 효과음

위와 같이 앞 무음과 길이, 소리 크기만 다듬었다. 모두 CC0다.

| 파일 | 원본 | 제작자 | 조건 확인 |
|---|---|---|---|
| trade-bell | [Typewriter BELL](https://freesound.org/s/433596/) | mincedbeats | 원본 페이지 CC0 확인 |
| hq-hammer | [hammering](https://freesound.org/s/328762/) | aerror | 원본 페이지 CC0 확인 |
| hq-applause | [Applause 1](https://freesound.org/s/277022/) | Sandermotions | 원본 페이지 CC0 확인 |
| fanfare, achieve | [Music Jingles](https://kenney.nl/assets/music-jingles) STEEL10, STEEL00 | Kenney | 검색 결과의 공식 목록에 CC0. 공식 페이지는 직접 열어 보지 못함 |

## 주식·기업·사옥·승급 장면 그림

- `static/assets/deal/{slip,plaque,wall}.webp`: 전표, 현판, 벽. Gemini 이미지 생성.
- `static/assets/hq/build/*.webp`: 기존 사옥 그림 9장을 바탕으로 Gemini가 만든 공사 중 모습. 건물 부분만 원래 그림에 합성했다. Gemini가 그림 구석에 넣는 표시는 합성에 쓰지 않은 영역에 있어 결과물에는 없다.
- `static/assets/hq/lights/*.webp`: `scripts/building-lights.py`가 기존 사옥 그림에서 계산한 창문 지도.
- `static/assets/launch/{stage,office}.webp`: 첫 제품 출시 장면의 발표회장과 창업팀 사무실. Gemini 이미지 생성. 스크린이 화면 가운데에 크게 오도록 가장자리를 잘랐고, 사무실 그림 오른쪽 아래의 Gemini 표시도 잘린 영역에 있었다.

## 상장식과 도시 개방 장면

- `static/assets/sfx/ipo-drum.mp3`: [Bass drum (bdrum_fff_1.wav)](https://freesound.org/s/375260/), 제작자 sgossner. 원본 페이지에서 CC0 확인. 앞 무음과 길이, 음색, 소리 크기를 다듬었다.
- `static/assets/listing/{hall,stick}.webp`: 상장식장과 북채. Gemini 이미지 생성. 북채는 초록 배경을 지웠다.
- `static/assets/title/lights/city-*.webp`: `scripts/building-lights.py`가 기존 도시 그림에서 계산한 창문 지도.
- `static/assets/title/evening/city-*-{0..7}.webp`: 같은 스크립트가 기존 도시 그림과 창문 지도로 만든, 입주 건물 수별 밝기 그림. 8채일 때는 원본 그림을 쓴다.
