# 소리 다듬기 구현 및 검증 기록 (`sound-wiring`)

- 작업 폴더: `C:/Users/maktt/orca/workspaces/gameproject/sound-wiring` (브랜치 `sound-wiring`, 기준 커밋 `ea79107`)
- 범위:
  1. BGM 10곡·SFX 29종 음량 보정 (`volumeScale`, 기존 MP3 재인코딩 없음)
  2. 입금음 3단계(`cash-small.mp3` / `cash-mid.mp3` / `cash-big.mp3`) 및 기존 `cash-gain.mp3`·Web Audio 폴백 제거
  3. 화면·계절별 현장 소리 3종(`city-evening.mp3`, `office-quiet.mp3`, `winter-wind.mp3`, 총 0.89 MB) 및 설정 「현장 소리」 스위치
  4. 전체 화면 연출 장면 재생 중 BGM·현장 소리 35% 덕킹 및 복원

## 1. 변경 파일 요약

### 신규 / 삭제 음원
- 추가(입금음 CC0): `src/main/resources/static/assets/sfx/cash-small.mp3`, `cash-mid.mp3`, `cash-big.mp3`
- 삭제: `src/main/resources/static/assets/sfx/cash-gain.mp3`
- 추가(현장 소리 CC0, 40초 무이음 루프):
  - `src/main/resources/static/assets/ambient/city-evening.mp3` (319 KB, -26.0 dB RMS)
  - `src/main/resources/static/assets/ambient/office-quiet.mp3` (297 KB, -26.5 dB RMS)
  - `src/main/resources/static/assets/ambient/winter-wind.mp3` (296 KB, -26.0 dB RMS)
  - 합계: **0.89 MB** (1.5 MB 상한 이내)

### 코드 · 문서
- `src/main/resources/static/bgm-tracks.js`: BGM 10곡별 `volumeScale` 표, `AMBIENT_TRACKS`, `AMBIENT_BASE_SCALE(0.24)`, `SCENE_DUCK_FACTOR(0.35)`, `PREF_AMBIENT`, `resolveAmbientKey(viewMode, month)` 등 공통 정의 (`/play` 외곽 쉘과 단독 화면 공용)
- `src/main/resources/static/ambient-player.js` (신규): Web Audio `AudioBufferSourceNode` 기반 무이음 루프(파일 전체를 그대로 반복), 화면 전환 1초 크로스페이드, 덕킹 부드러운 페이드, 끌 때 즉시 정지, 첫 제스처 전 자동재생 실패 무음 처리
- `src/main/resources/static/bgm-host.js`: BGM 곡별 배율 적용, 외곽 쉘 현장 소리 재생(새로고침·날짜 진행 무중단), `buildingStory:ambientContext` / `buildingStory:sceneDuck` / `PREF_AMBIENT` / `PREF_SOUND_VOL` 처리, 화면 교체(`commitSwap`)와 활성 프레임 로드 때 그 화면의 장면 상태를 읽어 덕킹을 맞춤
- `src/main/resources/static/game-audio.js`: `cashGainSpec(amount)` 3단계(1억 미만 / 1억~100억 미만 / 100억 이상, 금액 미상은 `cash-small.mp3`), `playCashGainFallback` 제거, `SFX_CALIBRATION` 파일별 보정 계수 적용(장면 `CUES` 상대 세기 유지), `setSceneAudioDuck(ducked)` 추가, 단독 화면(`?direct=1`) 현장 소리·덕킹 폴백
- `src/main/resources/static/app.js`: `hasFullscreenScene()` 추가(전체 화면 장면 7종만 포함, 일반 대화창·직장 업무 제외), `syncGamePauseState()`에서 `setSceneAudioDuck(hasFullscreenScene())` 호출, 모듈 버전 갱신
- `src/main/resources/static/city-atmosphere.js`: `playCashGainSound(delta)`로 실제 입금액 전달
- `src/main/resources/static/special-lease.js`, `app-ui.js`: `pen-sign.mp3`(`0.80 -> 0.51`), `stamp-seal.mp3`(`1.00 -> 0.95`), `lease-fanfare.mp3`(`0.90 -> 0.77`), `lease-rip.mp3`(`0.95 -> 1.00`) 보정
- `src/main/resources/static/navigation-shortcuts.js`, `screen-pet.js`, `help-modal.js`: 모듈 `?v=` 갱신, 도움말 `display-settings`에 입금 3단계·현장 소리 안내 반영
- `src/main/resources/templates/play-shell.html`, `main.html`, `fragments/workspace-navigation.html`: `bgm-host.js?v=10`, `app.js?v=premium-v16`, `body[data-game-month]`, 설정 「현장 소리」 스위치 1개 추가
- `docs/content-design/ASSET_SOURCES.md`: 신규 CC0 음원 6종 출처·제작자·링크·가공 기록 추가
- `src/test/js/game-audio.test.mjs`: 입금음 3단계, BGM 배율 표, 현장 소리 화면/겨울 분기 단위 테스트 추가

## 2. 음량 보정 전·후 요약

- BGM 10곡 (목표: 사용자 볼륨 100% 기준 Active RMS `-20.0 dB`):
  - 기존 전 곡 일괄 `0.72` (-21.6 ~ -16.4 dB, 편차 5.2 dB) → 곡별 보정 `0.47` (`bgm-7`) ~ `0.86` (`bgm-8`) 적용 후 전 곡 `-20.1 ~ -19.9 dB`
- SFX 29종 (목표: 주목/축하 `-19 dB`, 행동 `-21 dB`, 일상/펫 `-23 dB`, 클릭 `-30 dB`):
  - `game-audio.js` `SFX_CALIBRATION` 및 개별 호출부(`special-lease.js`, `app-ui.js`, 펫·경매·클릭·팡파레)에 `loudness-table.md` 권장 배율 반영
- 입금음 3단계:
  - 1억 미만: `cash-small.mp3` (`0.62`), 1억~100억 미만: `cash-mid.mp3` (`1.00`), 100억 이상: `cash-big.mp3` (`0.65`)
- 현장 소리:
  - 기준 음량 `0.24 × soundVolume` (기본 65% 기준 gain `0.156`, BGM보다 잔잔하게 유지)
  - 전체 화면 장면 덕킹: BGM·현장 소리 모두 `0.35` 배율로 감쇠, 장면 종료 또는 화면 교체/로드 시 `1.0`으로 복원

## 3. 검증 결과 (구현자, 작업 폴더 기준)

1. **JS 단위 테스트**: `node --test src/test/js/*.test.mjs` — **24/24 통과**
2. **Java 전체 테스트**: `.\gradlew.bat test --max-workers=1` (`BelowNormal`) — **668/668 통과** (실패 0, 스킵 0)
3. **HTML 상한 테스트**: `CompanyPolishEnhancementsTests` (`stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded`) — 수정 후 재실행 통과 (`view=company` 350,000자 미만 유지)
4. **`/play` 실화면 검증** (임시 포트 `18390`, 임시 H2 DB, 헤드리스 Chrome CDP):
   - 첫 클릭 전 JS 오류 0건 (`errorsBeforeGesture: []`, `TOTAL_ERRORS: []`)
   - 첫 제스처 후 BGM `bgm-1` 배율 적용(`0.4 × 0.72 = 0.288`), 1월 도시 화면에서 `winter-wind` 자동 재생(`targetGain: 0.156`)
   - iframe 새로고침 후에도 BGM·현장 소리 중단 없이 유지(`activeKey: "winter-wind"`)
   - 화면/계절 전환 확인: 6월 도시 `city-evening` → 기업 `office-quiet` → 주식 `null` → 12월 도시 `winter-wind`
   - 장면 덕킹 확인: 일반 설정 창에서는 덕킹 안 됨(`false`), 전체 화면 장면 시 `0.288 -> 0.1008`(35%) 및 현장 소리 동시 덕킹, 덕킹 상태에서 새로고침 시 자동 복원(`false`, `0.288`)
   - 「현장 소리」 끄기 시 즉시 정지(`activeKey: null, targetGain: 0`), 다시 켜기 시 즉시 재개
   - 390px 모바일 다크/라이트 설정 창 스크린샷 확인 (1차 검증에서 발견한 모바일 스위치 원형 팽창 문제를 `settings-sound-controls` 래퍼로 수정 후 재확인)

## 4. 독립 검토 (Claude)

작업 폴더의 변경을 읽고 `/play` 실화면에서 음량을 재어 확인했다. 아래를 직접 고친 뒤 본 작업 폴더에 합쳤다.

| 심각도 | 문제 | 처리 |
| --- | --- | --- |
| P2 | 화면을 새로 불러오면서 장면이 바로 열리면(도시 개방 등) 외곽 쉘이 덕킹을 초기화해 배경음악이 작아지지 않았다 | `<html data-scene-duck>`에 상태를 남기고, 쉘이 교체·로드 때 읽는다 |
| P3 | 반복 구간 앞뒤 0.08초를 잘라 이음새가 오히려 튀었다 | 자르지 않고 전체를 반복한다. 파형으로 이음새를 비교해 확인했다 |
| P3 | 단독 화면(`?direct=1`)의 기존 배경음악 코드와 주석이 요청 없이 다시 쓰였다 | 원래 코드로 되돌렸다 |
| P3 | 검증용 `window.__bgmHostDebug`, `state()`와 깨진 `city-evening.ogg`가 남아 있었다 | 지웠다 |

합친 뒤 확인한 것(`/play`):

- 도시 개방 장면: 배경음악 .288 → .101, 현장 소리 .156 → .055, 닫으면 원래 값으로 돌아온다. 기업 수주 장면도 작아진다.
- 도시 → 기업·사옥 → 주식 → 도시: 도시 저녁, 사무실, 무음, 도시 저녁 순서로 바뀐다.
- 「현장 소리」를 끄면 바로 0이 되고, 켜면 다시 들린다.
- 월세 받는 날 27억 1,669만원 입금 때 `cash-mid.mp3`가 한 번 재생된다. JS 오류 없음.

직접 재지 않은 것: 겨울 바람 전환(구현자가 실화면에서 확인), 100억 이상 입금음의 실화면 재생(단위 테스트로만 확인).
