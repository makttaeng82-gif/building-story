# v0.6.2 배포 기록

- 배포 범위: `v0.6.1(985a419)` → `b33fa77` + 버전·패치노트
- 담당: 클로드. 사용자가 배포를 지시했다(2026-12-26).
- 포함: [주식 속보 연결 오류](ticker-stock-link.md), [판매 창 확률·손익](sale-price-guide.md), [연출 순서](effect-order.md), [창업 이야기 새 그림](founding-story-scenes.md). 모두 리뷰를 마쳤다.

## 변경 파일

- `game-version.properties`: `version=0.6.2`
- `patch-notes-modal.js`: v0.6.2 내용. `?v=premium-v9`는 v0.6.1 배포 뒤 이미 올려 둔 값이다.

## 배포 전 확인

- Java 748건, JS 41건 통과.
- 실제 저장파일의 복사본을 배포 파일로 열었다. 날짜·현금·건물 69채가 그대로이고, 250일 진행과 재시작에 오류가 없다.
- 패치노트 창: 1300 다크, 390 라이트에서 넘침 없음.
