# 도시 날씨 (비 · 함박눈) 구현 및 검증 기록 (`city-weather`)

- 작업 폴더: `C:/Users/maktt/orca/workspaces/gameproject/city-weather` (브랜치 `city-weather`, 기준 커밋 `c5e2b0a`, 미커밋)
- 범위: 도시 화면 상단 그림 위 비(3단 깊이 빗줄기, 유리창 반전 굴절 물방울, 푸른 저녁 톤, 창문 불빛 번짐), 겨울 약한 눈·가끔 함박눈, 날짜·도시 순수 함수(DB 열 없음), 비 소리 현장음 연결

## 1. 변경 파일

- 신규:
  - `src/main/resources/static/city-weather.js`: 순수 날씨 판정(`cityWeatherFor`, `monthFromElapsedDays`, `seasonForMonth`)과 캔버스 렌더러(`createCityWeatherRenderer`)
  - `src/main/resources/static/assets/ambient/city-rain.mp3`: 비 소리 37.5초 무이음 루프(318.2 KB, -25.92 dB RMS, freesound 824124 CC0)
  - `src/test/js/city-weather.test.mjs`: 날씨 판정·연속 일수·계절 빈도·도시 차이·월/년 경계·현장 소리 선택 단위 테스트 6건
- 수정:
  - `src/main/resources/static/city-atmosphere.js`: `createCityWeatherRenderer` 연결, 겨울 기본 눈 약화(64 → 28개, 크기·속도 완화), 비 오는 동안 꽃잎·빛망울·낙엽 서서히 쉼, `/play` 대기 iframe(`is-back`) 그리기 차단
  - `src/main/resources/static/bgm-tracks.js`: `AMBIENT_TRACKS["city-rain"]` 추가, `resolveAmbientKey(viewMode, month, { city, elapsedDays })` 확장(비 오는 도시 화면은 `city-rain`, 겨울은 `winter-wind` 유지)
  - `src/main/resources/static/bgm-host.js`, `game-audio.js`, `ambient-player.js`, `navigation-shortcuts.js`, `screen-pet.js`, `rent-day.js`: `city`·`elapsedDays` 전달, `buildingStory:dayAdvanced` 연동, `?v=` 갱신
  - `src/main/resources/static/app.js`: `applySoftTick`에서 `buildingStory:dayAdvanced` 이벤트 발행 및 `?v=` 갱신
  - `src/main/resources/templates/main.html`, `play-shell.html`: `app.js?v=premium-v17`, `bgm-host.js?v=11`
  - `src/main/resources/static/help-modal.js`: `display-settings` 한 줄 안내 갱신
  - `docs/content-design/ASSET_SOURCES.md`: `ambient/city-rain.mp3` 출처 기록

## 2. 검증 결과

1. **JS 단위 테스트** (`node --test src/test/js/*.test.mjs`): **30/30 통과** (신규 `city-weather.test.mjs` 6건 포함)
   - 동일 `(city, elapsedDays)` 결정성 확인
   - 6개 도시 4년(1,460일) 구간에서 모든 비/함박눈 에피소드가 4~6일 연속(1일짜리 0건)
   - 10년 통계 계절 빈도: 봄·가을 월 ~1회 비, 여름 월 ~2~3회 굵은 비, 겨울 비 0건·함박눈만 발생
   - 서울·부산 동일 날짜 서로 다른 날씨 확인, 월/년 경계(2/28→3/1, 11/30→12/1, 12/31→1/1) 확인
   - `resolveAmbientKey` 비 오는 날 `city-rain`, 맑은 날 `city-evening`, 겨울 `winter-wind`, 기업 `office-quiet`, 주식 `null` 확인
2. **화면·성능 실측** (임시 포트 `18390`, `dbxrent0` 복사본 서울 7채 입주, 헤드리스 Chrome CDP, 오류 0건):
   - 1440px 맑음: 평균 `16.67 ms` (p95 `16.7 ms`) / 1440px 비: 평균 `16.67 ms` (p95 `16.7 ms`)
   - 390px 맑음: 평균 `16.67 ms` (p95 `16.8 ms`) / 390px 비: 평균 `16.67 ms` (p95 `16.8 ms`)
   - 6개 도시(서울·부산·인천·대전·세종·청주) 비 화면 및 서울 7채 입주 1440 다크/라이트·390 다크·0.3초 간격 6장 육안 확인 완료 (흐린 청회색 하늘, 지평선 물안개, 물결에 끊기는 좁은 세로 강물 반사, `screen` 블렌드 밝은 물길, 원경 +30% 빗줄기·여름비 굵기 강화 반영)
3. **Java 전체 테스트**: 합친 뒤 결과는 아래 4장에 적는다.

## 3. 확인하지 못한 것

- 실제 스피커 청감 확인(헤드리스 환경에서는 Web Audio·배율·전환 경로와 RMS `-25.92 dB` 수치만 확인)
- 사용자 피드백에 따른 빗줄기/물방울 강도 미세 조정 여부

## 4. 독립 검토와 수정 (Claude)

코드를 읽고 `/play`에서 비 오기 전날부터 갠 뒤까지 시간을 흘려 확인했다. 아래를 고쳐 리모델링 반짝임과 합쳤다.

| 심각도 | 문제 | 처리 |
| --- | --- | --- |
| P2 | 불빛 번짐 위치를 그림 전체 비율로 계산해, 위아래가 잘린 실제 화면의 창문과 어긋났다(다리 옆 둥근 얼룩의 원인) | 화면과 똑같이 잘라 표본을 만든다 |
| P2 | 비가 오면 켜진 창문도 같이 어두워져 입주로 밝힌 도시가 묻혔다 | 창문 지도로 켜진 창만 골라 구름 위로 다시 살린다. 노을이 비친 유리벽과 하늘은 뺀다. 글자가 놓이는 아래쪽은 약하게 한다 |
| P2 | 비 소리의 도시를 화면의 첫 `[data-city]`에서 읽어, 매매 장면이 있으면 다른 값("서울")을 잡아 화면과 소리가 다른 날씨가 될 수 있었다 | `[data-city-lights]`에서 읽는다. 두 곳의 같은 코드를 `ambientContext`로 합쳤다 |
| P3 | 계절 효과를 끄거나 움직임 줄이기를 쓰면 비는 안 보이는데 비 소리만 났다 | 그때는 도시 저녁 소리를 낸다 |
| P3 | 함박눈인데 하늘이 맑은 노을이고 눈송이가 큰 얼룩으로 보였다 | 겨울 하늘색 구름을 깔고, 작은 눈을 늘리고 큰 눈송이는 드물게 했다 |
| P3 | 강물 세로 반사는 강이 아닌 건물 위에도 그려졌고 거의 보이지 않았다 | 뺐다 |
| P3 | 쓰지 않는 함수와 중복된 계절 함수 | 정리했다 |

확인한 것:

- 서울 4년 3월: 7일(표시 날짜)부터 서서히 내리고 5일 뒤 서서히 갠다. 날짜가 바뀌어도 비가 끊기지 않는다. 소리는 도시 저녁 → 비 → 도시 저녁.
- 여섯 도시의 여름비(1440), 서울 390 다크·라이트, 함박눈 1440 라이트·390 다크. JS 오류 없음.
- 프레임 중앙값/95%: 1440 맑음 6.1/6.3ms, 비 6.1/6.3ms. 390(CPU 4배 느리게) 맑음 12.0/30.3ms, 비 12.2/36.5ms.
- 교차검토 수정까지 넣은 뒤 Java 전체 675건 실패 0, JS 30건 실패 0. (번짐 밝기 조정은 그 뒤에 했고 JS 테스트와 화면으로 확인했다)

## 5. 교차검토 (Gemini)와 처리 (Claude)

| 심각도 | 문제 | 처리 |
| --- | --- | --- |
| P2 | 도시 그림의 폭이 0일 때 표본을 만들면 오류가 난다 | 폭·높이가 모두 있을 때만 만든다 |
| P2 | 비 오는 중에 「계절 효과」를 바꿔도 다음 날까지 비 소리가 그대로다 | 설정을 바꾸는 즉시 현장 소리를 다시 고른다. 끄면 도시 저녁 소리로 바뀌는 것을 확인했다 |
| P2 | 이전 모양의 저장 상태를 이어 받으면 눈송이가 비어 함박눈이 안 보인다 | 비와 눈이 모두 있을 때만 이어 받는다 |
| P3 | 입주 수가 바뀌어 창문이 켜지는 장면보다 불빛 번짐이 먼저 나온다 | 장면이 끝난 뒤 새 그림으로 바꾸고 서서히 밝힌다. 비 오는 서울에서 0단계→7단계로 확인했다 |

추가로, 넓게 빛나는 벽면이 조명처럼 튀어 보여 번짐의 밝기를 눌렀다.

알려진 점: 달이 바뀌는 순간에는 화면 전체를 새로 불러오므로, 그날 비가 그치면 서서히가 아니라 바로 갠다.
