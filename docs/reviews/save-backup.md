# 세이브 자동 백업

- 구현자: 제미나이 (2026-12-28)
- 브랜치 / 기준 커밋: `gemini/save-backup` (기준 `68f8445` = v0.6.9)
- 작업 폴더: `C:/Users/maktt/orca/workspaces/gameproject/save-backup`
- 상태: 딥시크 독립 검수 완료 및 P3 반영 완료 (커밋 완료)

## 목적 및 변경 범위

강제 종료 등으로 `data/building-story.mv.db`가 손상됐을 때 되살릴 수 있도록, 로컬 실행 시 DB를 열기 전에 자동 백업을 남기고 오류 창과 도움말에 복구 방법을 안내한다.

1. [SaveBackup.java](../../src/main/java/com/game/buildingstory/desktop/SaveBackup.java) (신규):
   - `backupBeforeOpen(dataDirectory, version)`: `data/building-story.mv.db`가 없거나 0바이트면 건너뛰고, 있으면 `data/backup/building-story-<YYYY-MM-DD>-v<버전>.mv.db`로 임시 파일(`save-backup-*.tmp`) 복사 후 원자적 이동으로 완성한다.
   - 같은 날짜·같은 버전 파일이 이미 있으면 건너뛰어, 망가진 세이브로 같은 날 여러 번 켜도 기존 백업이 밀리지 않게 하고 업데이트 뒤 첫 실행에서는 새 백업을 남긴다.
   - 새 백업이 성공한 뒤에만 관리 형식(`building-story-YYYY-MM-DD-v*.mv.db`)에 맞는 파일 중 최근 3개만 남기고 오래된 것을 삭제한다. 관계없는 파일은 보존한다.
   - 어떤 오류가 나도 예외를 밖으로 던지지 않고 로그만 남겨 게임 시작을 막지 않는다.
   - `recoveryGuide(dataDirectory)`: 관리 백업 파일이 1개 이상 있을 때만 백업 폴더 위치와 복구 방법을 반환한다.
2. [LocalGameLauncher.java](../../src/main/java/com/game/buildingstory/desktop/LocalGameLauncher.java):
   - `game.lock` 확보 및 `importPreviousSave(directory)` 완료 뒤, `runGame(...)`(DB 오픈) 앞에서 `SaveBackup.backupBeforeOpen(directory, LocalGameUpdater.currentVersion())` 호출.
   - 실행 실패 오류 창(`게임을 시작할 수 없습니다`)에 `SaveBackup.recoveryGuide(directory)` 덧붙임.
3. [help-modal.js](../../src/main/resources/static/help-modal.js):
   - `화면·단축키` → `자동 저장 · 백업과 원클릭 업데이트` 항목에 자동 백업(최근 3개)과 되살리는 방법 추가(`?v=`는 배포 시 갱신).
4. [SaveBackupTests.java](../../src/test/java/com/game/buildingstory/desktop/SaveBackupTests.java) (신규):
   - 첫 백업 및 바이트 일치, 같은 날 같은 버전 건너뜀, 같은 날 다른 버전 새 백업, 4번째에 가장 오래된 것만 삭제 및 관계없는 파일 보존, 세이브 없음/0바이트, 복사 실패 시 무예외·임시 파일 미잔존·기존 백업 보존, 복구 안내 조건, H2 DB 백업본 새 폴더 복구 후 플레이어 수 일치(7건).

## 확인한 것 / 못 한 것

- 확인함:
  - `.\gradlew.bat test --tests "com.game.buildingstory.desktop.SaveBackupTests" --no-daemon`: 7/7 통과.
  - `node --test src/test/js/*.mjs`: 68/68 통과.
  - 도움말 화면(정적 검증 서버 + 무음 헤드리스 크롬): `1440×900`·`390×844` 다크/라이트 4조합 모두 가로 넘침 `0px`, 콘솔 오류 `0건`, 백업 안내 문구 표시 확인.
  - 실제 세이브 `D:/codex/gameproject/data/building-story.mv.db` MD5 `f1698a8bd7a89a331da5b2fe714f55a6` 미변경 확인.
- 못 한 것:
  - Windows 배포 실행 파일(`BuildingStory.exe`)을 통한 실제 Swing 오류 대화상자 팝업은 실행 환경 제약으로 직접 띄우지 않고 `SaveBackup.recoveryGuide` 단위 테스트와 `LocalGameLauncher` 코드 경로로 확인했다.

## 리뷰 결과

- 딥시크 독립 검수(2026-12-28): **P0~P2 없음 · P3 3건**
  - P3-1 (반영): `help-modal.js` 요약을 "날짜·버전별로 하루 한 번(업데이트 뒤 첫 실행 포함)"으로 상세 항목과 일치시킴.
  - P3-2 (반영): `SaveBackup.pruneOldBackups`에서 오래된 파일 삭제 실패를 파일별로 격리해 로그만 남기고 새 백업 성공 반환(`true`)을 유지.
  - P3-3 (반영): 백업 성공 뒤 정리 시 이전 비정상 종료로 남은 `save-backup-*.tmp`도 함께 삭제하도록 추가.
  - 테스트 참고 (반영): `SaveBackupTests`의 `lastModifiedTime` 기준을 `Instant.now()` 상대 시각으로 변경해 시스템 시계 의존성 제거 및 잔여 `.tmp` 정리 검증 추가.
- 재검증: `SaveBackupTests` 7/7 통과, `node --test src/test/js/*.mjs` 68/68 통과, 실제 세이브 MD5 미변경 확인.

## 마지막 확인 (클로드, 2026-12-28)

- 고친 것: 윈도우는 파일을 복사할 때 원본의 수정 시각까지 옮긴다. 예전 백업으로 되살린 뒤 켜면 방금 만든 백업이 가장 오래된 것으로 정렬돼 바로 지워졌다. 백업한 시각으로 맞추고 테스트를 추가했다(고치기 전 실패, 고친 뒤 8개 통과).
- 고친 것: 오류 창의 되살리는 방법을 세 줄로 나눴고, 도움말 문장을 줄이고 빠진 업데이트 안내를 되돌렸다.
- 실제 `BuildingStory.exe`로 확인(시험 세이브): 정상 세이브는 백업이 원본과 바이트까지 같고 게임이 켜진다. PLAYERS 표가 빈 세이브는 오류 창에 백업 폴더와 방법이 나온다. 안내대로 되살리면 이어하기, 도시, 기업 화면이 열린다.
- JS 68개 통과. 실제 세이브 md5는 그대로다.
