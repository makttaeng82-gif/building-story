# v0.6.0 배포 준비 및 검증 기록

- 배포 범위: `v0.5.8(dccef30)` → `6140ef2` (25개 커밋, 도움말 특화 운영사업 업종 수정 커밋 `6140ef2` 포함)
- 1단계 준비 담당: Gemini (커밋·푸시 전 상태, Claude 확인 후 2단계 배포 진행)

## 1. 변경 파일 (1단계, 미커밋)

- `src/main/resources/game-version.properties`: `version=0.6.0`
- `src/main/resources/static/patch-notes-modal.js`: `CURRENT_PATCH_NOTES`를 `v0.6.0` 내용으로 교체
- `src/main/resources/static/app.js`: `patch-notes-modal.js?v=premium-v5`
- `src/main/resources/templates/main.html`: `app.js?v=premium-v20`
- `docs/reviews/release-v0.6.0.md`, `docs/reviews/README.md`
- 별도 선행 커밋(`6140ef2`): `help-modal.js` 특화 운영사업 6대 업종 이름 수정(물류허브 → 상업구역, 해금 도시 순) 및 `app.js`/`main.html` `?v=` 갱신
- GitHub 배포 설명 초안: `C:/Users/maktt/AppData/Roaming/orca/chat-scratch/550d57686a10624628ca971013cd9ae1/release-v0.6.0-notes.md`
- 1단계 빌드 산출물: `build/release/building-story-v0.6.0.jar`

## 2. 검증 결과

1. **Java 전체 테스트** (`.\gradlew.bat test --rerun --max-workers=1`, `BelowNormal`): **675/675 통과** (실패 0, 에러 0, 스킵 0)
2. **JS 단위 테스트** (`node --test src/test/js/*.test.mjs`): **30/30 통과** (실패 0)
3. **예전 저장(`v0.5.8` → `v0.6.0`) 이어지기 확인** (임시 H2 DB, 임시 포트 `18393` → `18394`):
   - `build/release/building-story-v0.5.8.jar`로 새 저장 생성, 건물 보유 + 주식(`bytecore`) 매수 후 종료
   - 같은 DB를 `build/release/building-story-v0.6.0.jar`로 기동: 서버 로그에 `ERROR` 및 Hibernate/스키마 `WARN` **0건**
   - `/main?view=city`, `stocks`, `company`, `headquarters` 모두 오류 없이 로드(`TOTAL_ERRORS: []`, `version: 0.6.0`)
   - 32일 연속 `/tick`으로 `1년 1월 1일 → 1년 2월 2일` 월 넘김 정상 완료 및 월 넘김 뒤 4개 화면 재열기 정상
4. **패치노트 창 실화면 확인** (`v0.6.0`, 헤드리스 Chrome CDP):
   - 1440 다크·라이트: `overflowX: false`, 가독성 이상 없음
   - 390 다크·라이트: `overflowX: false`, 다크모드 식별 이상 없음 (1차 확인에서 부제목 3줄 줄바꿈이 첫 섹션과 가까워 2줄 이내로 다듬음)

## 3. 추가 저장 호환 확인 (Claude)

- 회사가 있는 v0.6 이전 저장 2개(성장기업, 글로벌기업. `LAUNCH_DIRECTION` 열이 없는 옛 구조)를 `v0.6.0` jar로 열어 각각 약 110일 진행, 월 정산 3회 이상, 도시·주식·기업·사옥 화면 정상, 서버 `ERROR` 0건.
- `v0.4.0` jar로 만든 저장(건물, 대출 6건, 주식 보유)도 현재 코드로 열어 71일 진행, 오류 0건.
