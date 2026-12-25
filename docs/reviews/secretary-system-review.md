# 비서 시스템 점검 보고서

- 기준 브랜치·커밋: `secretary-review` (`0500588`)
- 점검 범위: 고용 조건, 비서 임차인 이벤트, 거주 건물 생명주기, 부동산·기업 양쪽 역할, 급여·육성·선물·화면 표시
- 점검 방법: 자바 서비스·도메인·컨트롤러·템플릿 코드 정적 대조 (실제 플레이 세이브 장기 시뮬레이션은 수행하지 않았으며, 진행 시점 추산은 코드 수식과 카탈로그 기준 계산으로 표기)

---

## A. 확인된 문제

### [P0] 1. 비서 모달의 「고용」 버튼이 임차인 이벤트·비용·명품·서울 4호 조건을 모두 우회함
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:92-101` (`canHireSecretary`)
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:141-159` (`hireSecretary`)
  - `src/main/java/com/game/buildingstory/web/GameController.java:1002-1009` (`POST /secretaries/{secretaryKey}/hire`)
  - `src/main/resources/templates/fragments/main-modals.html:37, 45, 100-101`
- **재현 조건**:
  1. 기부(30만원당 평판 +1)나 사치품 구매(30만원당 평판 +1.5) 등으로 `SecretaryCatalog`의 `requiredReputation`만 채운다(예: `secretary-6`은 31,500 — 전용기 1개 또는 경비행기 1개만으로 충족).
  2. 비서 모달을 열면 `canHireSecretary`가 `true`를 반환해 상태가 「고용 가능」으로 바뀌고 「고용」 버튼이 활성화된다.
  3. 버튼을 누르면 `POST /secretaries/{key}/hire`가 실행된다.
- **실제 영향**:
  - `secretary-2~6`은 거주 건물 구매, 입주 이벤트, 의뢰비(총 151억원: 1억+30억+120억), 현금 보유(최대 900억), 대출 0원, 전 사치품 보유(354.5억원), 서울 4호(1,700억원) 조건을 **단 하나도 거치지 않고 즉시 고용**된다.
  - `secretary-1`도 1월 3일 입주 뒤 평판 190만 넘기면 현금 1억·60일 월세 감면 없이 바로 고용된다.
  - 이미 임차인으로 입주한 뒤 모달로 우회 고용하면 `hireSecretary()`는 `secretary-1`의 `protectedTenant`만 `moveOut()`하고 `secretary-2~6`의 거주 상태와 `SecretaryTenantEvent`는 정리하지 않는다. 결과적으로 이미 보유한 비서의 이벤트가 계속 진행되거나 건물이 영구 `판매불가`로 남을 수 있다.

### [P1] 2. 기업 설립 전 월급 2개월 미지급으로 `secretary-1` 계약 종료 시 재고용 불가 → 기업 설립 영구 차단
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:378-381` (`processSalaries`)
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:70-101` (`hireFirstSecretary`, `canHireSecretary`)
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:297-299` (`activateSecretaryEvent`)
  - `src/main/java/com/game/buildingstory/service/CompanyFoundationEligibilityService.java:58-72`
- **재현 조건**:
  1. `secretary-1`을 고용한다(`moveOut()`으로 청주 건물의 `protectedTenant=false`, `SecretaryTenantEvent`는 `COMPLETED`, `GameEvent` 키 기록 완료).
  2. 기업 설립 전 현금 부족으로 비서 월급을 2개월 연속 미지급한다.
  3. `processSalaries()`가 `ownedSecretaryRepository.delete(secretary)`로 `secretary-1`을 삭제한다.
- **실제 영향**:
  - 삭제 이후 `canHireSecretary("secretary-1")`은 청주에 `isProtectedTenant` 건물이 없으므로 영구 `false`다.
  - `hireFirstSecretary`도 `player.isFirstSecretaryHired() == true`로 막혀 있고, 임차인 이벤트도 이미 `COMPLETED` 및 `existsByPlayerIdAndEventKey` 때문에 재발생하지 않는다.
  - 기업 설립은 `ownedSecretaryCount == 6 && readySecretaryCount == 6`이 필수이므로, 해당 세이브에서는 **기업 콘텐츠 진입이 영구 불가능(소프트락)**해진다. (1번 우회 고용을 막을 경우 `secretary-2~6`도 계약 종료 시 동일하게 재고용 수단이 없어진다.)

### [P1] 3. 비서 부탁(의뢰) 모달 수락 시 현금이 부족하면 `GameEvent`만 완료되고 이벤트 체인이 영구 정지
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:141-153` (`applyRequestEvent`)
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:191-200, 297-305` (`activateNextEvent`, `activateSecretaryEvent`)
  - `src/main/java/com/game/buildingstory/service/EventFlowService.java:96-98` (`completeEvent`)
- **재현 조건**:
  1. `secretary-2`(1억), `secretary-4`(30억), `secretary-5`(120억)의 부탁 모달이 활성화된다(`REQUEST_AVAILABLE`).
  2. 모달을 누르기 전 다른 경로(자동수리, 세금·이자·급여 정산, 별도 탭에서의 지출 등)로 현금이 `requestCost` 미만으로 줄어든 상태에서 모달의 수락 버튼을 누른다.
- **실제 영향**:
  - `applyRequestEvent`는 `player.spendCash(scenario.requestCost())`가 `false`를 반환하면 `event.acceptRequest(...)`를 호출하지 않고 그대로 `return`한다.
  - 그러나 `EventFlowService.completeEvent`는 실패 여부를 알지 못하고 `event.complete()`로 `GameEvent`를 완료 처리한다.
  - 이후 `SecretaryTenantEvent`는 `REQUEST_AVAILABLE` 상태로 남지만, `activateSecretaryEvent`가 `existsByPlayerIdAndEventKey("secretary_request_" + key)`에서 걸려 모달을 다시 생성하지 않는다. 해당 비서 영입이 영구 정지되고, 거주 건물은 `hasActiveTenancy == true`로 영구 `판매불가` 상태에 빠진다.

### [P1] 4. `secretary-6`이 서울 4호로 입주할 때 기존 특화 운영사업·보증금·특수임대 상태를 정리하지 않고 덮어씀
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:159-165` (`applyHireEvent`)
  - `src/main/java/com/game/buildingstory/domain/OwnedBuilding.java:291-295` (`moveInSecretaryTenant`)
- **재현 조건**:
  1. 서울 4호(여의도 대형 오피스복합)를 구매해 특화 운영사업(데이터센터)을 열거나 반전세 세입자(보증금 보유) 또는 특수임대 계약을 맺는다. (`SpecializedBusinessService:222`는 `isSecretaryResident() || hasActiveTenancy()`만 막고 `reservedForSecretary`는 검사하지 않으므로, `secretary-6` 고용 전에는 서울 4호에 특화 운영사업 전환이 가능하다.)
  2. 이후 `secretary-6` 고용 이벤트를 완료한다.
- **실제 영향**:
  - `moveInSecretaryTenant("secretary-6")`는 `occupied=true`, `protectedTenant=true`, `residentSecretaryKey="secretary-6"`만 덮어쓰고 기존 `specializedBusiness`, `heldDepositAmount`, `specialLease`를 비우지 않는다.
  - 결과적으로 특화 운영사업 수익과 총괄비서 사택 보너스(`기업 총괄 효율 +5%`, 수리 면제)가 같은 건물에 중복 적용되거나, 기존 반전세 보증금이 정산 없이 고아 상태로 남는다.

### [P2] 5. 비서 모달에 실제 영입 조건이 표시되지 않으며, 카탈로그·시나리오 간 평판 기준이 불일치함
- **위치**:
  - `src/main/resources/templates/fragments/main-modals.html:131-135`
  - `src/main/java/com/game/buildingstory/service/SecretaryCatalog.java:19-24`
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantScenarioCatalog.java:14-69, 92-114`
  - `src/main/java/com/game/buildingstory/service/GameService.java:677-684` (`secretaryMoveInConditionText`, `secretaryHireConditionText` — 호출처 0건)
- **재현 조건**: 미고용 비서 카드의 잠금 오버레이를 확인한다.
- **실제 영향**:
  - 화면에는 `평판 N 이상 · OO 임차인 이벤트에서 영입 가능`만 표시되어, 어느 건물에 입주하는지·현금/그랜저/전 사치품/대출 0원/서울 4호 조건이 무엇인지 게임 안에서 알 수 없다. (`SecretaryTenantScenarioCatalog`에 안내 문구 메서드가 이미 작성되어 있으나 템플릿과 연결되지 않았다.)
  - `secretary-1`(카탈로그 평판 190 vs 시나리오 평판 0 + 현금 1억), `secretary-6`(카탈로그 평판 31,500 vs 시나리오 평판 0 + 현금 900억 + 전 사치품 + 서울 4호)은 카탈로그와 시나리오의 조건 자체가 어긋나 있다.

### [P2] 6. 1월 3일 첫 비서 입주 이벤트 시 청주 건물이 공실이 아니면 `secretary-1` 시나리오가 시작되지 않음
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:115-123` (`applyFirstTenantMoveIn`), `269-277` (`activateMissingIntro`)
  - `src/main/java/com/game/buildingstory/service/GameEventCatalog.java:18-27`
- **재현 조건**: 1월 3일 이벤트 완료 시점에 청주 보유 건물이 모두 이미 일반 세입자 입주 상태이거나 특화 운영사업 상태인 경우.
- **실제 영향**:
  - `!building.isOccupied() && !building.isSpecializedBusiness()` 조건을 만족하는 건물이 없으면 `secretary-1`이 입주하지 못한 채 `player.markFirstTenantEventDone()`만 실행된다.
  - `activateMissingIntro`는 `"secretary-1"`을 명시적으로 건너뛰므로 이후 청주 건물이 공실이 되어도 `secretary-1` 입주 이벤트가 다시 열리지 않는다.

### [P2] 7. 부동산 특수효과 중복·하위호환과 6명 전원 30/30 육성의 반복 부담
- **위치**:
  - `src/main/java/com/game/buildingstory/service/SecretaryCatalog.java:19-24`
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:436-444, 520-528, 593-599`
  - `src/main/java/com/game/buildingstory/domain/OwnedSecretary.java:74-76, 114-116`
  - `src/main/java/com/game/buildingstory/service/GiftItemCatalog.java:16-22`
- **확인된 수치**:
  - **효과 중복·역전**: `secretary-1`과 `secretary-4`가 같은 효과 쌍(`월세 증가 + 자동수리 수리비 감소`)인데, 수리비 감소가 1번(`1.5%/lv`, 최대 45%)보다 후반 비서인 4번(`0.5%/lv`, 최대 15%)이 1/3로 약하다. `secretary-5`와 `secretary-6`도 같은 효과 쌍(`월세 증가 + 건물대기시간 감소`)이며 6번(`15% / 30%`)이 5번(`13.5% / 18%`)의 완전 상위호환이다.
  - **호감도 선물 비용**: 1명당 호감도 1→30에 총 `493` XP(구간별 선물 75+75+100+125+118개, **1인당 77억 6,125만원**, **6인 합계 465억 6,750만원**)가 든다.
  - **숙련도 육성 기간(추산)**: 1명당 Lv.1→30에 `493` XP가 필요하다. `secretary-1`(기본 Lv.1)은 매월 1일 배치(+1 XP) + 15일마다 수동 교육(+2 XP, 쿨타임 15일)만으로 월 5 XP이며, 자동수리(1~2 XP)를 더해도 수년간 15일마다 수동 교육 버튼을 눌러야 한다.
  - **대기 월급 부담**: 1도시 1명 배치 제한 때문에 도시 해금보다 비서가 많거나 기업 전환 전 대기 중인 비서도 Lv.30 기준 월 1,750만원(6명 전원 Lv.30 시 월 1억 500만원)을 그대로 지출한다.

### [P2] 8. 레거시 엔드포인트·죽은 코드 잔존 및 `applyIntroEvent` 예외 방어 부재
- **위치**:
  - `src/main/java/com/game/buildingstory/web/GameController.java:594-601` (`POST /secretary/first/hire`) + `SecretaryOperationsService.java:70-89` (구 평판 1,000 기준)
  - `src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java:118-124` (`availableSecretaryOffer`), `460-462` (`repairRequestReductionPercent` 항상 `0.0`), `MainPageModelAssembler.java:217` (`secretaryOffer` 항상 `null`), `main-modals.html:149-165`
  - `src/main/java/com/game/buildingstory/service/SecretaryTenantEventService.java:128-131` (`applyIntroEvent`에서 대상 건물을 `.orElseThrow()`로 조회 — 매각 쿨타임으로 보통 막히지만 모달 대기 중 건물이 사라지면 예외 발생)

### [P3] 9. 기업 비서 1:1 대화 질문이 비서당 1종 고정
- **위치**: `src/main/java/com/game/buildingstory/service/CompanySecretaryAdvisorService.java:172-227`
- **실제 영향**: 기업 진입 후 비서 6명은 부서 패시브·브리핑 말풍선·자율운영 할인·신뢰도 보너스로 역할이 분명하지만, 2개월마다 열리는 1:1 대화 질문이 비서마다 1개 문항으로 고정되어 있어 몇 차례 지나면 같은 질문과 선택지를 반복하게 된다.

---

## B. 조건·비용·효과 표 (코드 기준)

### 1) 영입 조건·비용·보상 및 기본 스펙

| 키 / 이름 (출신) | 카탈로그 평판 (`SecretaryCatalog`) | 입주 건물 (가격) | 부탁(의뢰) 조건 (`SecretaryTenantScenarioCatalog`) | 의뢰 비용 · 대기 · 월세감면 | 고용 추가조건 · 평판 보상 | 기본 숙련도 · 시작 월급 → Lv.30 월급 |
| :--- | :---: | :--- | :--- | :--- | :--- | :--- |
| `secretary-1`<br>설아름 (회사 후배) | 190 | 청주 1호 사창동 12평 원룸<br>(3,000만원, 1월 3일 이벤트) | 현금 1억 이상<br>(평판 0) | 0원 · 60일<br>60일간 월세 감면 | 없음<br>평판 +100 | Lv.1 (150만원)<br>→ Lv.30 (1,750만원) |
| `secretary-2`<br>설하은 (연구원) | 1,275 | 세종 2호 도담동 아파트 2채<br>(3억 2,000만원) | 평판 1,275 · 현금 3억 이상 | 1억원 지급 · 0일<br>감면 없음 | 없음<br>평판 +300 | Lv.8 (243만 2,223원)<br>→ Lv.30 (1,750만원) |
| `secretary-3`<br>이다은 (공인중개사) | 3,600 | 대전 2호 봉명동 상가주택<br>(6억 5,000만원) | 평판 3,600 · 그랜저 보유<br>(그랜저 5,000만원) | 0원 · 30일<br>감면 없음 | 없음<br>평판 +600 | Lv.11 (340만 2,497원)<br>→ Lv.30 (1,750만원) |
| `secretary-4`<br>한아리 (세무사) | 8,250 | 부산 2호 센텀 비즈니스호텔<br>(20억원) | 평판 8,250 · 현금 80억 이상 | 30억원 지급 · 0일<br>감면 없음 | 없음<br>평판 +1,000 | Lv.17 (637만 392원)<br>→ Lv.30 (1,750만원) |
| `secretary-5`<br>김채린 (재무설계사) | 12,000 | 인천 2호 송도 물류센터<br>(70억원) | 평판 12,000 · 현금 300억 이상 · **대출 0원** | 120억원 지급 · 0일<br>고용 전까지 월세 면제 | 없음<br>평판 +1,500 | Lv.22 (989만 11원)<br>→ Lv.30 (1,750만원) |
| `secretary-6`<br>신수아 (변호사) | 31,500 | 서울 1호 강남 근린빌딩<br>(200억원) | 현금 900억 이상 · **사치품 8종 전체**(총 354억 5,030만원) | 0원 · 0일<br>감면 없음 | **서울 4호(1,700억) 구매**<br>서울 4호 영구 입주 · 평판 +2,000 | Lv.27 (1,436만 879원)<br>→ Lv.30 (1,750만원) |

> **진행 시점 참고(추정)**: `ReputationCatalog` 기준 세종 2호는 평판 600(퇴사 필수), 대전 2호는 2,250, 부산 2호는 5,625, 인천 2호는 12,000, 서울 1호는 19,500, 서울 4호는 31,500에 열린다. 시나리오대로라면 세종~부산 비서는 해당 도시 2호 건물 해금 직후가 아니라 그다음 도시 해금 직전(평판 1,275 / 3,600 / 8,250)에 의뢰가 열리고, 서울 비서(`secretary-6`)는 서울 4호와 현금 900억·전 사치품이 모이는 부동산 최후반부에 열린다.

### 2) 부동산 효과 · 기업 역할 효과 · 육성 비용

- **공통 부동산 능력 (숙련도 Lv.1~30)**:
  - 자동수리 주기: `30 - floor((Lv - 1) * 23 / 29)`일 (`Lv.1=30일` → `Lv.30=7일`), 쿨타임 내 최대 수리 `Lv.1~10: 1건 / Lv.11+: 2건`
  - 관리 가능 건물: `Lv.1~5: 2채 / Lv.6~10: 4채 / Lv.11~15: 6채 / Lv.16+: 8채`
  - 추가 효과: `Lv.16+` 자동수리 평판 +1 추가, `Lv.21~25` 퇴거방어 30%, `Lv.26+` 퇴거방어 50%, 배치 도시 매월 1일 평판 +1~+3 및 숙련도 +1 XP, 경매 힌트(`AuctionService:1342`)
  - 실무 교육: 15일 쿨타임, `+2 XP`, 비용 `max(50만원, round(월급 × 0.45, 만원단위))` (`Lv.1: 68만원` → `Lv.29: 740만원`)
  - 호감도 1→30 선물 비용: **1인 77억 6,125만원** (총 493 XP), 6인 합계 **465억 6,750만원**
- **공통 기업 성장 (기업 경력 0~48개월 → 기업 Lv.1~5, 12개월당 +1)**:
  - 신뢰도(기본 50, 2개월 1회 대화로 상승): `65/80/95` 이상 시 고유 효과 `+1/+2/+3%p` 추가, 자율운영 비용 `10/15/20%` 할인

| 키 / 이름 | 부동산 특수효과 (호감도 Lv.1 → Lv.30) | 부동산 Lv.30까지 필요 숙련도 XP | 기업 고정 역할 | 기업 효과 (Lv.1 → Lv.5, 신뢰 95 포함 최대) |
| :--- | :--- | :---: | :--- | :--- |
| `secretary-1` 설아름 | 월세 `+0.2% → +6%` · 자동수리비 `-1.5% → -45%` | 493 XP | 서비스운영팀 | 장애 확률 `-4% → -20%` (최대 `-23%`) |
| `secretary-2` 설하은 | 월세 `+0.25% → +7.5%` · 퇴거확률 `-0.4% → -12%` | 451 XP | AI개발팀 | 개발 기간 `-4% → -20%` (최대 `-23%`) |
| `secretary-3` 이다은 | 월세 `+0.3% → +9%` · 입주확률 `+0.6% → +18%` | 418 XP | 영업마케팅팀 | 마케팅 효율 `+5% → +25%` (최대 `+28%`) |
| `secretary-4` 한아리 | 월세 `+0.4% → +12%` · 자동수리비 `-0.5% → -15%` | 325 XP | 인사조직팀 | 직원 성장 `+5% → +25%` (최대 `+28%`, 총괄 합산 상한 1.35배) |
| `secretary-5` 김채린 | 월세 `+0.45% → +13.5%` · 매입 쿨타임 `-0.6% → -18%` | 220 XP | 전략재무팀 | 법인세 `-2% → -10%` (최대 `-13%`) · 전망 오차 `-10% → -50%` (최대 `-53%`) |
| `secretary-6` 신수아 | 월세 `+0.5% → +15%` · 매입 쿨타임 `-1% → -30%` | 90 XP | 전사 총괄 | 전사 효율 `+3% → +15%` + 사택 `+5%` + 신뢰 `+3%` (최대 `+23%`) |

---

## C. 더 나은 방안 (추천 순, 최대 5개)

### 1. 영입 경로 단일화 + 교착/소프트락 4종 차단 (최우선)
- **내용**:
  1. 비서 모달의 직접 「고용」 버튼과 `canHireSecretary` 우회 경로를 닫고(또는 이미 임차인 이벤트를 끝낸 비서의 **재고용 전용**으로만 열어) 모든 첫 영입이 임차인 시나리오를 거치도록 단일화한다. 레거시 `POST /secretary/first/hire`와 미사용 `secretaryOffer` 블록도 정리한다.
  2. `applyRequestEvent`에서 현금 부족 시 `GameEvent`를 완료하지 않거나(`EventFlowService`에서 실패 반환 시 모달 유지·안내 문구 출력), 이벤트 키를 소모하지 않도록 고쳐 의뢰 교착을 없앤다.
  3. 기업 설립 전 월급 2개월 미지급 시 `OwnedSecretary` 행을 삭제하지 말고 **장기 휴직(효과 정지 + 미지급금 정산 시 복귀)** 상태로 두거나, 삭제하더라도 `SecretaryTenantEvent`가 `COMPLETED`인 비서는 모달에서 재고용 가능하게 열어 `secretary-1` 소프트락을 원천 차단한다.
  4. `secretary-6`이 서울 4호로 입주할 때 기존 특화사업·특수임대·보증금 충돌을 막도록 `SpecializedBusinessService`에 `reservedForSecretary` 검사를 넣거나, `applyHireEvent`에서 안전하게 정리(또는 사택 지정 전 확인)한다.
  5. 1월 3일 `applyFirstTenantMoveIn`에서 청주 공실이 없으면 `firstTenantEventDone`만 찍고 넘기지 말고, 청주 1호의 일반 세입자를 안내와 함께 정리하거나 다음 공실 발생 시 입주하도록 보강한다.
- **이점**: P0 우회 고용, P1 소프트락·교착·상태 오염 3종, P2 첫 비서 누락을 한 번에 해소해 비서 시스템의 신뢰성을 확보한다.
- **바꿀 파일**: `SecretaryOperationsService.java`, `SecretaryTenantEventService.java`, `EventFlowService.java`, `SpecializedBusinessService.java`, `GameController.java`, `main-modals.html`
- **크기**: 중
- **기존 세이브 영향**: 낮음. 이미 고용된 `OwnedSecretary`는 유지되고, 우회 고용되어 이벤트가 남아 있던 세이브만 `evaluate()` 시작 시 이미 보유한 비서의 미완료 이벤트를 자동 정리하는 보정 1줄을 두면 안전하다.

### 2. 비서 모달에 실제 영입 조건(건물·현금·아이템·진행 단계) 표시
- **내용**:
  - 이미 작성되어 있지만 미연결 상태인 `SecretaryTenantScenarioCatalog.moveInConditionText` / `hireConditionText`를 `main-modals.html` 잠금 카드에 연결한다.
  - 현재 임차인 이벤트가 진행 중인 비서는 「조건 미달」 대신 「거주 중(도시·건물명) · 부탁 대기 / 진행 D-N」으로 현재 단계를 보여 준다.
  - `SecretaryCatalog`의 `requiredReputation`을 시나리오와 맞추거나 잠금 안내 문구를 시나리오 기준으로 통일한다.
- **이점**: 공략이나 코드를 보지 않아도 게임 안에서 6명 비서를 어떻게 영입하는지 바로 알 수 있다.
- **바꿀 파일**: `main-modals.html`, `SecretaryTenantScenarioCatalog.java`, `SecretaryCatalog.java`, `MainPageModelAssembler.java`
- **크기**: 소
- **기존 세이브 영향**: 없음 (표시 전용).

### 3. 겹치는 부동산 특수효과 정리 (`secretary-4` 차별화)
- **내용**:
  - `secretary-1`(수리비 -45%)과 겹치면서 1/3로 약한 `secretary-4`(세무사, 현 수리비 -15%)의 고유 효과를 출신과 맞게 **배치 도시 건물 세금/유지비 감면** 또는 **배치 도시 매각 수수료 감면** 등 기존 `SettlementService`·`BuildingTradeService`에 이미 있는 계산식에 얹는 단일 수치로 교체한다.
  - `secretary-5`(재무설계사)도 `secretary-6`(변호사)과 같은 매입 쿨타임 감소 대신 **배치 도시 대출 이자 감면** 또는 **리모델링 비용 감면**처럼 기존 수치 하나로 구분하면 6명 전원 역할이 겹치지 않는다.
- **이점**: 새 스탯이나 새 UI 없이도 "누구를 어느 도시에 배치할지" 선택하는 재미가 생긴다.
- **바꿀 파일**: `SecretaryCatalog.java`, `SecretaryOperationsService.java`, 해당 정산/거래 서비스 1곳 (`SettlementService.java` 또는 `BuildingTradeService.java`), `help-modal.js`
- **크기**: 소
- **기존 세이브 영향**: 없음 (호감도 수치를 그대로 새 공식에 적용).

### 4. 비서 육성(숙련도·선물)의 반복 클릭 피로 완화
- **내용**:
  - **숙련도**: 15일마다 6명 모달을 열어 교육 버튼을 반복 클릭하는 부담을 줄이기 위해, 교육 쿨타임을 30일(+4 XP, 비용 2배)로 늘려 클릭 횟수를 절반으로 줄이거나, 배치 도시 월간 자동 성장(+1 XP)을 숙련도 구간에 맞춰 조금 높여(+2 XP) 자연 성장 비중을 키운다.
  - **호감도 선물**: 상점 구매 → 비서 모달 → 선물 모달의 왕복을 줄이거나, `gift-picker`에서 현재 호감도 구간 상한까지 필요한 수량을 기본값으로 채워 주는 버튼을 둔다(이미 `maxGiftQuantityForSecretary`가 서버에 있음).
- **이점**: 기업 설립 전 6명×30/30 육성 구간의 단순 반복 조작을 크게 줄이면서도 총 비용·기간 밸런스는 유지할 수 있다.
- **바꿀 파일**: `SecretaryOperationsService.java`, `main-modals.html`, `gift-picker.html`
- **크기**: 소
- **기존 세이브 영향**: 없음 (기존 숙련도·호감도·경험치 그대로 유지).

### 5. 기업 비서 1:1 대화 문항 소폭 확장 (비서당 2~3종 순환)
- **내용**: `CompanySecretaryAdvisorService.talkPromptForKey`에서 비서당 1개 고정 질문을 `currentMonth / 2` 기준으로 2~3개 문항이 번갈아 나오도록 풀만 늘린다(기존 `choiceKey`와 보상 체계는 재사용하거나 소폭 분기).
- **이점**: 새 UI·DB 변경 없이 기업 장기 플레이에서 비서 대화의 반복감을 줄인다.
- **바꿀 파일**: `CompanySecretaryAdvisorService.java`, `CompanyDepartmentActionService.java`
- **크기**: 소
- **기존 세이브 영향**: 없음.

---

## D. 바꾸지 않는 편이 나은 것과 이유

1. **비서 전용 신규 스탯·피로도·이직/불만 시스템 추가**:
   - 현재 비서는 부동산(숙련도·호감도)과 기업(기업 경력·신뢰도)으로 이미 4개 성장 축을 갖고 있다. 여기에 체력·기분·이직 위험 같은 관리 요소를 더하면 게임의 중심(건물·주식·기업 경영)이 흐려지고 피로도만 커진다.
2. **비서 표정 변화·별도 호감도 이벤트 컷신 추가**:
   - 이번 범위에서 제외되었으며, 기존 포트레이트 + 말풍선/모달 구조로도 개성이 충분히 전달된다.
3. **비서 6명 전원 30/30 달성이라는 기업 설립 게이트 구조 자체의 폐지**:
   - 부동산 단계에서 기업 단계로 넘어가는 명확한 장기 목표이자, 부동산 관리직원 인계(`PropertyManagementService`)와 자연스럽게 이어지는 구조다. 게이트를 없애기보다 C-1(소프트락 차단)·C-2(조건 안내)·C-4(반복 클릭 완화)로 불합리한 마찰만 없애는 편이 안전하다.
4. **기업 진입 후 비서 고정 부서 배정(1:1 매핑)**:
   - `secretary-1~5`가 각 부서에, `secretary-6`이 총괄에 고정 배정된 덕분에 부서별 말투·조언·패시브·대화가 일관성 있게 작동한다. 자유 재배치 기능을 넣으면 부서별 대사·UI·밸런스 복잡도가 크게 늘고 얻는 재미는 적다.
5. **부동산 관리직원 인계 구조 (`PropertyManagementService`)**:
   - 서울 해금·기업 설립 제안 수락 후 30/30 비서가 배치된 도시를 관리직원(월 500만원)에게 넘기고 비서를 기업 근무로 전환하는 흐름은 깔끔하게 정리되어 있어 그대로 두는 편이 낫다.
