# 특수임대 제안 가시성 및 토스트 알림 UX 개선 기록

## 1. 기업 숙소 임대 제안(특수임대) 가시성 강화
- `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`: 해금된 도시 중 특수임대 제안 대기 건물이 있는 도시 집합(`specialLeaseOfferCities`)을 모델에 추가
- `src/main/resources/templates/fragments/workspace-navigation.html`: 제안이 도착한 도시 탭에 황금 펄스 배지(`임대`) 표시
- `src/main/resources/templates/fragments/main-city-panel.html`: 제안 대기 중인 보유 건물 카드에 `has-lease-offer` 클래스 부여, 카드 우측 상단 원클릭 `📄 임대 제안 · D-N` 계약서 버튼 및 강조 상태 배지 추가
- `src/main/resources/static/special-lease.css`: 황금빛 글로우 펄스 애니메이션(`leaseOfferGlow`), 원클릭 계약서 버튼, 도시 탭 펄스 배지 스타일 추가

## 2. 토스트 알림 UX 개편
- `src/main/resources/static/game-toasts.js`:
  - 단일 중앙 배너 → 최대 3개 세로 슬림 스택으로 개편 (초과 시 일상 알림부터 즉시 교체)
  - ` · `로 뭉쳐 오는 하루 정산 문구를 자동 파싱해 `danger`(경고 5.5초) / `highlight`(정산·제안·주요 수익 4.0초) / `info`(일반 3.2초)로 분리
  - 반복 잡음(`비서 관리 평판 +N`)은 토스트에서 제외(최근 기록 유지)하고 월간 정산은 핵심 항목만 요약
  - 큐 수명 `120초 → 15초`, 마우스 호버 시 일시정지, 카드 클릭 시 즉시 닫기
  - 설정값 `buildingStory.pref.toastMode` (`all` / `important` / `off`) 연동
- `src/main/resources/static/styles.css`: 하단 정중앙(`560px`) → 우측 상단(`top: 108px; right: 16px; width: 350px`) 슬림 스택 & 톤별 컬러 배지 스타일로 개편
- `src/main/resources/templates/fragments/workspace-navigation.html`: 게임 설정 → 화면·연출 탭에 `우측 상단 토스트 알림` 선택지(`전체 보기 (요약)` / `중요 알림만` / `끄기`) 추가
