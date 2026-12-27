# v0.6.3 배포 기록

- 배포 범위: `v0.6.2(8c41b94)` → `hidden-page-tick` + 버전·패치노트
- 담당: 클로드. 사용자가 배포를 지시했다(2026-12-27).
- 포함: [선물 버튼](gift-max-notice.md), [펫 기록과 휴대폰 이어받기](pet-save-phone-keep.md), [계약서를 여는 동안 시간 흐름](hidden-page-tick.md).

## 변경 파일

- `game-version.properties`: `version=0.6.3`
- `patch-notes-modal.js`: v0.6.3 내용, `?v=premium-v10`

## 배포 전 확인

- Java 753건, JS 51건 통과. 리뷰 반영(JS와 `?v=`만 변경) 뒤에는 JS 51건과 관련 Java 테스트를 다시 통과함.
- 실제 저장파일의 복사본을 배포 파일로 열었다. 날짜(994일)·현금·건물 69채가 그대로이고, 250일 진행과 재시작에 오류가 없다.
- 패치노트 창: 1300 다크, 390 라이트에서 넘침 없음.
