# 비서 개편(한 명씩, 우리 팀) 구현 전 점검 보고서

- 대상 기획안: `docs/content-design/SECRETARY_STORY_PLAN.md` (`0500588`)
- 점검 방식: 코드 정적 대조 (코드 수정·실행 없음). 실제 플레이 세이브 장기 시뮬레이션은 수행하지 않았으며, 진행 시점 추산은 코드 수식 기준 계산이다.
- 심각도 기준: **막힘** (기능 오동작·진행 불가·데이터 손실) / **중요** (구조 불일치·밸런스·UX 결함) / **참고** (문구·정리·단순화 제안)

---

## 1. 영향 범위 (코드 전수 조사)

### 백엔드 (Java)
| 영역 | 파일 · 줄 | 현재 역할 | 개편 시 변경 필요 |
| :--- | :--- | :--- | :--- |
| 고용·배치 | `SecretaryOperationsService.java:70-208` | `hireFirstSecretary`, `canHireSecretary`, `hireSecretary`, `assignSecretary`, `unassignSecretary`, `canAssignSecretaryToCity` | 자유 배치·평판 우회 고용 제거, 담당 도시 고정 매핑, 휴직 상태 추가 |
| 급여·미지급 | `SecretaryOperationsService.java:346-385`, `OwnedSecretary.java:103-112` | 2개월 미지급 시 `ownedSecretaryRepository.delete(secretary)` 및 `assignedCity = null` | 삭제 대신 휴직 플래그, 밀린 월급 정산 복귀 경로 추가 |
| 임차인 이벤트 | `SecretaryTenantEventService.java:1-383`, `SecretaryTenantScenarioCatalog.java:1-115` | 1월 3일 입주 + 2~6호 임차인·부탁·고용 흐름, 월세 감면, `reservedForSecretary`, `hasActiveTenancy` | 2호 건물 조우·합류·기업 약속 창으로 전면 교체 (서울 4호 사택 로직은 별도 보존) |
| 건물·경매·특화·대출 | `BuildingTradeService.java:160, 211, 242, 315, 368, 487-497`, `AuctionService.java:600, 1342-1360`, `SpecializedBusinessService.java:219-225`, `SpecialLeaseService.java:962`, `LoanService.java:236, 265`, `SettlementService.java:122-132, 292-375, 585, 712-730` | `tryActivateIntro` 호출, 비서 거주 건물 매각/특화/압류 차단, 경매 비서 소문(`findByPlayerAndAssignedCityOrderById`) | 조우 트리거를 2호 구매·경매 낙찰로 연결. 비서 거주는 **서울 4호 사택(6번)**만 남기고 나머지 1~5번 거주·월세감면 경로 제거 |
| 상점·선물 | `ShopService.java:65-95, 130-217`, `GiftItemCatalog.java:16-22`, `OwnedGiftItem.java`, `OwnedGiftItemRepository.java` | 상점 선물 구매(`buyGiftItem`) 및 보유 선물 지급(`giveGiftToSecretary`) | 상점 선물 구매 폐지, 1:1 문자 직접 선물 API 신설(15종 + 5일 쿨타임 서버 검증), 기존 보유 선물 환불 마이그레이션 |
| 컨트롤러 | `GameController.java:594-601, 909-921, 1002-1082` | `/secretary/first/hire`, `/gift-items/{key}/buy`, `/secretaries/{key}/hire`, `/owned-secretaries/{id}/assign|unassign|gifts` | 미사용 엔드포인트 정리 및 문자 선물/휴직 복귀 API 추가 |
| 스마트폰·문자 | `CompanyPhoneService.java:421-445, 950-960, 1565-1695, 1795-2005` | `OwnedSecretary` 기준으로만 `activeSecKeys`·단체방·역할 라벨 생성, 미배치 비서 안내 문구(`1895행`) | **합류 전 연락처(설아름 초기 + 조우 완료 미합류 비서)**를 단체방에서 제외하되 1:1 목록에는 노출하는 분리 구조 필요 |
| 관리직원·기업 | `PropertyManagementService.java:85-130`, `CompanyFoundationEligibilityService.java:33-72`, `CompanyFoundationStoryService.java:68-137`, `CompanySecretaryService.java:135-145` | 관리직원 인계(`isHandoffReady` — 6명 보유 + 해당 도시 배치 30/30), 기업 설립 6명 30/30, 서울 2·3호 AI 스토리, 6번 서울 4호 사택 보너스 | 서울 2호 조우 ↔ AI 만화 순서 연동, 휴직 비서의 `isSecretaryReady` 차단 유지 |
| 업적·가이드·QA | `AchievementBook.java:142-165`, `BeginnerGuide.java:23`, `QaService.java:96-185`, `MainPageModelAssembler.java:120, 163-218` | 비서 영입/호감도 업적, 초보자 가이드, QA 테스트 조건 세팅(`prepareSecretaryEventTestConditions`) | `QaService`가 `SecretaryTenantScenarioCatalog`에 강결합되어 있어 함께 수정 필요 |
| 테스트 | `BuildingStoryApplicationTests.java`, `AuditV053RegressionTests.java`, `RealEstateExpansionTests.java`, `CompanyPolishEnhancementsTests.java`, `PropertyManagementServiceTests.java`, `TenantStoryTests.java`, `CharacterSettingsTests.java`, `CompanySettlementServiceTests.java`, `CompanyWorkforceServiceTests.java`, `EconomyBalanceRulesTests.java`, `PlayerCompanyServiceTests.java` | 기존 `hireSecretary`, `assignSecretary`, `buyGiftItem`, `giveGiftToSecretary`, `SecretaryTenantEvent` 호출 | 11개 테스트 파일 영향 (특히 `BuildingStoryApplicationTests`, `RealEstateExpansionTests`, `PropertyManagementServiceTests`) |

### 프론트엔드 (HTML / JS)
| 영역 | 파일 · 줄 | 개편 시 변경 필요 |
| :--- | :--- | :--- |
| 비서 모달·도시 패널 | `main-modals.html:35-165`, `main-secretary-panel.html:96-125`, `gift-picker.html`, `main-info-grid.html`(상점 선물 탭) | 고용 버튼·도시 배치 `<select>`·대기 전환 버튼·상점 선물 칸·`gift-picker` 제거 → "문자 보내기" 버튼으로 교체 |
| 문자 화면·JS | `app.js:5080-5660, 6120-6515`, `app-ui.js:417-450, 570-590`, `phone-chat-data.js:287-288, 519-630` | 1:1 문자 내 선물 서랍·호감도 막대·5일 쿨타임·합류 전 상태 추가, `app-ui.js`의 모달 선물 핸들러 제거, `phone-chat-data.js`의 구 안내 문구("다른 도시에 배치", "상점 선물") 수정 |
| 도움말·튜토리얼 | `help-modal.js:202, 241-257, 729-739`, `spotlight-tutorial.js:148-155`, `main-beginner-guide.html` | 영입·고정 배치·문자 선물·휴직 규칙 반영 |

---

## 2. 막히는 상황 점검

1. **[막힘] 서울 2호 매입 시 AI 구상 만화(`CompanyFoundationStoryService`)와 신수아 조우의 충돌 및 서울 3호 선매입 조건**
   - **근거**: `CompanyFoundationStoryService.java:69-90` (`hasSeoul2 && !player.isSeoul2StorySeen()`이면 즉시 4컷 만화 생성), `CompanyFoundationStoryService.java:93` (`hasSeoul3 && player.isSeoul2StorySeen()` — 서울 2호 만화를 봐야만 서울 3호 지원금 100억이 뜸).
   - **재현**: 기획안 8절 4항대로 "신수아 합류 직후 AI 만화"로 바꾸면, 플레이어가 서울 2호를 사고 신수아 호감도 5를 아직 못 채운 상태에서 **서울 3호를 먼저 사도** `player.isSeoul2StorySeen() == false`라 서울 3호 100억 지원금이 안 뜨고, 기획안 말대로 "서울 3호를 먼저 사면 그때 바로 만화가 나오게" 하려면 `evaluateOnSeoulEntry` 조건을 명시적으로 `(hasSeoul2 && secretary6Joined) || hasSeoul3`으로 고쳐야 한다.
   - **권장 처리**: AI 구상 만화 트리거 조건을 `(!player.isSeoul2StorySeen()) && (secretary6Hired || hasSeoul3)`로 명시해 서울 3호 100억 지원금이 지연되지 않게 한다.

2. **[막힘] 2호 건물을 매각한 뒤 재구매하거나, 경매로 2호를 취득한 경우**
   - **근거**: `BuildingTradeService.java:160` (`tryActivateIntro`), `AuctionService.java:600` (`tryActivateIntro`).
   - **재현**: (a) 2호 건물을 사서 조우한 뒤 매각 → 재구매할 때 조우 창이 중복 생성되면 안 됨. (b) 경매로 해당 도시 2호 건물을 먼저 낙찰받았을 때도 조우가 정상 발생해야 함. (c) 반대로 2호 건물 없이 1·3·4호만 사서 다음 도시로 넘어간 경우(예: 청주 2호 안 사고 세종 2호 매입) 기획안에 "선행 비서 필수" 규칙이 없으므로 세종 비서가 먼저 조우할 수 있는데, 이때 "먼저 온 비서들의 환영" 문구가 0명일 때도 깨지지 않아야 함.
   - **권장 처리**: 조우 여부는 `Player`/`SecretaryContact`에 `met`(1회성)으로 영구 기록해 재구매 중복을 막고, 경매 낙찰 경로(`AuctionService:600`)도 동일 훅을 타게 하며, 2호 없이 상위 도시를 먼저 여는 경우를 허용하되 환영 대사는 `hiredCount == 0` 폴백을 둔다.

3. **[막힘] 관리직원 인계 조건과 6명 비서 배치·서울 4호 사택 시점**
   - **근거**: `PropertyManagementService.java:104-111` (`isHandoffReady`: `서울 해금 && companyAccessService.isUnlocked(서울 4호 + 180일) && ownedSecretaries.size() >= 6 && 해당 도시 배치 비서가 30/30`), `CompanySecretaryService.java:135-140` (`hasChiefResidenceBonus`: 서울 건물에 `residentSecretaryKey == "secretary-6"`).
   - **재현**: 기획안 8절 5항에 "서울 4호 사택은 신수아가 그대로 쓴다"고 했는데, 기존에는 `secretary-6` **고용 이벤트**가 서울 4호 보유를 요구하며 입주시켰다(`SecretaryTenantEventService.java:159-165`). 이제 신수아는 **서울 2호에서 조우 → 호감도 5에 합류**하므로, **합류 시점에는 아직 서울 4호가 없다!** 이후 서울 4호를 샀을 때 누가·언제 `moveInSecretaryTenant("secretary-6")`를 호출할지 규칙이 빠져 있다. 게다가 서울 4호를 사기 전에 이미 특화사업/세입자가 들어차는 경우도 막아야 한다.
   - **권장 처리**: 서울 4호 구매(일반·경매) 시점에 `secretary-6` 보유 여부와 무관하게(또는 보유 시 즉시, 미보유 시 합류 시점에) 서울 4호에 사택 입주 처리하는 훅을 명시하고, 이미 특화사업/세입자가 있으면 충돌하지 않도록 `reservedForSecretary` 규칙을 서울 4호에 유지한다.

4. **[중요] 담당 도시에 건물이 0채일 때(매각 후) 숙련도 자연 성장과 급여**
   - **근거**: `SecretaryOperationsService.java:334-336` (`hasCityBuilding && proficiency < 30`일 때만 매월 1일 `+1 XP`), `SecretaryOperationsService.java:368` (미배치/건물 0채여도 월급 정상 차감).
   - **재현**: 플레이어가 청주 건물을 모두 팔아 청주 보유 건물이 0채가 되면 설아름은 대기 상태가 되고, 매월 1일 숙련도 `+1 XP`는 멈추고 15일 실무 교육(`+2 XP`)으로만 성장한다(기획안 8절 2항과 일치). 다만 화면에서 "왜 자동수리/월간 성장이 안 되는지" 안내가 없으면 버그로 오해할 수 있다.
   - **권장 처리**: 담당 도시 건물이 0채일 때 비서 카드 상태를 `"청주 대기 중(건물 없음 · 교육 가능)"`으로 명확히 표기한다.

5. **[중요] 휴직 중 기업 설립 조건·관리직원 인계·문자 선물 차단**
   - **근거**: `CompanyFoundationEligibilityService.java:58-62` (`unpaidSalaryMonths == 0` 요구), `PropertyManagementService.java:108-111` (현재 `unpaidSalaryMonths` 미검사!).
   - **재현**: 비서가 월급 미지급으로 휴직(2개월 미지급) 중일 때, 기존 코드(`OwnedSecretary.java:110`)는 `recordUnpaidSalary()`에서 `assignedCity = null`로 지워 버린다. 고정 배치 개편 후에도 `assignedCity`를 지우면 복귀 시 다시 도시를 채워야 하고, 안 지우면 `PropertyManagementService`가 휴직 비서를 정상 배치로 오인해 인계를 허용할 수 있다.
   - **권장 처리**: 휴직은 `suspended` 상태(또는 `unpaidSalaryMonths >= 2`)로 구분해 `assignedCity`는 유지하되, 자동수리·월세 보너스·관리직원 인계·기업 설립 조건에서 모두 `unpaidSalaryMonths == 0`을 검사한다.

6. **[중요] 현금 부족 시 문자 선물 처리 및 다른 이벤트 창과의 겹침**
   - **근거**: `EventFlowService.java:63-79`, `SecretaryTenantEventService.java:78-80` (`activeEvent.isPresent() || hasActiveAuction`이면 대기).
   - **재현**: 호감도 5(합류 창) 또는 호감도·숙련도 30(기업 약속 창)에 도달하는 순간은 **플레이어가 1:1 문자에서 선물을 보낸 직후**다. 이때 `fetch` 응답으로 선물이 처리되면 페이지 전체를 새로고침하지 않으므로, 합류/약속 모달(`GameEvent`)이 다음 `/tick`이나 화면 이동 때까지 안 뜨거나, 문자 반응 애니메이션(1.85초) 도중에 갑자기 화면 전체 모달이 덮어쓸 수 있다.
   - **권장 처리**: 선물 API 응답 JSON에 `triggeredEvent: true`를 내려 보내고, 문자 반응 말풍선이 표시된 뒤(약 1.5~2초 후) `softReload`로 합류/약속 창을 자연스럽게 띄운다. 현금 부족은 버튼 비활성화 + 서버 `spendCash` 검증으로 이중 차단한다.

---

## 3. 기존 세이브 호환성 점검

1. **[막힘] 기존 보유 선물 환불의 1회성 보장 및 중복 지급 방지**
   - **근거**: `OwnedGiftItem.java`, `OwnedGiftItemRepository.java`, `GiftItemCatalog.java:16-22` (구 가격: 원두 15만, 만년필 50만, 향수 250만, 보석 1,250만, 인센티브 5,000만).
   - **재현**: 기획안 5절 "이미 사 둔 선물은 산 값 그대로 돌려준다". 환불을 `OwnedGiftItem` 조회 후 `player.addCash(refund)`로 처리하고 **`OwnedGiftItem` 행을 즉시 삭제(또는 quantity=0)하지 않으면** 다음 로드/요청에서 중복 환불된다. 반대로 `GiftItemCatalog`를 새 15종 가격(원두 90만, 만년필 500만 등)으로 바로 바꿔 버린 뒤 환불을 계산하면 **6~20배 과다 환불**이 발생한다!
   - **권장 처리**: 구 5종 키의 **구 단가 상수표**(15만/50만/250만/1,250만/5,000만)를 별도 마이그레이션 서비스에 고정해 두고, 단일 트랜잭션(`findByIdForUpdate`) 안에서 현금 가산 + `OwnedGiftItem` 전체 삭제 + 월간 기록 1줄 저장을 한 번에 처리한다.

2. **[막힘] 기존 세이브의 진행 중 임차인 이벤트(입주·보호 세입자·월세 감면) 정리**
   - **근거**: `OwnedBuilding.java:42-43` (`protectedTenant`, `residentSecretaryKey`), `SecretaryTenantEvent.java` (`TENANT`, `REQUEST_AVAILABLE`, `REQUEST_ACCEPTED`, `HIRE_AVAILABLE`).
   - **재현**: 기존 세이브에 `secretary-1`~`5`가 아직 임차인으로 거주 중이거나(`protectedTenant=true`, `residentSecretaryKey="secretary-1"`) `secretary-5`가 인천 2호에 월세 면제로 거주 중일 때, 새 시스템으로 전환하며 `SecretaryTenantEvent`만 안 쓰면 해당 건물이 **영구 `판매불가`·`특화불가`·`월세 감면`** 상태로 굳어 버린다.
   - **권장 처리**: 마이그레이션 시 미고용 비서(`secretary-1`~`5`, 그리고 서울 4호가 아닌 `secretary-6`)가 거주 중인 건물은 `building.moveOut()`으로 해제하고 미완료 `SecretaryTenantEvent`를 종료 처리한다. 해당 도시 2호 건물을 이미 보유 중이면 "조우 완료(연락처 추가)" 상태로 자동 전환한다.

3. **[중요] 기존 세이브의 다른 도시 배치 비서 재배치 & 관리직원 충돌**
   - **근거**: `PropertyManagementService.java:85-95`, `SecretaryOperationsService.java:147-156`.
   - **재현**: 기획안 8절 6항("이미 있는 비서는 담당 도시로 옮긴다. 이미 회사를 세웠으면 배치는 건드리지 않는다"). 만약 기업 설립 **직전** 세이브에서 플레이어가 이미 청주·세종에 **부동산 관리직원**을 채용해 두고 설아름을 대기(`assignedCity=null`)로 돌렸는데, 마이그레이션이 설아름을 다시 `"청주"`로 강제 배치하면 **관리직원과 비서가 같은 도시에 공존**하는 금지 상태가 된다!
   - **권장 처리**: 담당 도시 자동 재배치 시 `playerCompanyRepository.findByPlayer(player).isEmpty()` **AND** `propertyManagerRepository.findByPlayerAndCity(player, fixedCity).isEmpty()`인 경우에만 배치한다.

4. **[중요] 필요한 DB 스키마 변경 목록 (기존 세이브 nullable 필수)**
   - `OwnedSecretary` (또는 신규 `SecretaryRelation` 테이블):
     - **핵심 구조 선택**: 합류 전(호감도 1~4)에도 호감도·경험치·마지막 선물일(`lastGiftDay`)·조우 여부(`met`)를 저장해야 한다! 현재 `OwnedSecretary`는 **고용된 비서만** 행이 존재하므로(`ownedSecretaries.size()`를 고용 수·급여·기업 설립·업적·단체방 인원수 계산에 전부 사용), 합류 전 비서를 `OwnedSecretary`에 그냥 넣으면 급여가 나가고 단체방에 들어가며 업적이 잘못 깨진다.
     - **권장 처리**: `OwnedSecretary`는 기존처럼 "합류 완료 비서"만 유지하고, 합류 전 상태(조우·호감도 1~4·경험치·마지막 선물일)는 별도 소형 테이블 `secretary_contact`에 두거나, `OwnedSecretary`에 `hired` 플래그를 넣을 경우 모든 `ownedSecretaryRepository` 호출부(30여 곳)를 `hired = true`로 필터링해야 하므로 **별도 테이블(또는 `OwnedSecretary` + `lastGiftDay`, `joinChoiceKey`, `suspended`, `lastBirthdayGiftYear`, `milestoneGiftFlags`) 분리**가 기존 세이브와 쿼리 안전성 면에서 훨씬 안전하다.

---

## 4. 균형 분석 (코드 수식 기반)

### 1) 고정 배치 vs 자유 배치 월세 보너스 차이
- 각 도시 4채 기본 월세 합계 (`BuildingCatalog.java:16-45`):
  - 청주 `600만원` / 세종 `1,594만원` / 대전 `3,316만원` / 부산 `9,823만원` / 인천 `3억 3,650만원` / 서울 `31억 4,667만원`
- **6명 전원 합류 후**: 호감도 30 월세 보너스가 `1번 +6% < 2번 +7.5% < 3번 +9% < 4번 +12% < 5번 +13.5% < 6번 +15%`로 도시 월세 규모 순서와 정확히 일치하므로, **최선 배치 = 고정 배치(차이 0%)**다.
- **[중요] 중반 구간(상위 도시 1호만 산 시점) 공백**:
  - 기존 자유 배치에서는 서울 1호(200억, 월세 1.8억)를 사자마자 `secretary-5`(+13.5%, 월 `2,430만원`)를 서울로 올려 월세 보너스·자동수리·경매 소문을 즉시 받았다.
  - 고정 배치에서는 **서울 2호(400억) 구매 + 신수아 호감도 5 달성(최소 15~25일)**까지 서울 비서가 0명이다. 부산·인천도 동일하게 1호 구매~2호 합류 구간 동안 해당 도시 월세 보너스·자동수리·경매 소문이 비게 된다.
  - **권장 처리**: 의도된 단계적 성장(2호에서 파트너 영입)으로 수용 가능하나, 1호 매입 직후 플레이어가 "왜 비서를 서울로 못 옮기지?"라고 헷갈리지 않게 도시 패널에 `"서울 2호 매입 시 전담 비서와 만납니다"`를 안내한다.

### 2) 청주 초반 합류 시점 변화
- **기존(정상 진행 기준)**: 1월 3일 청주 1호 입주 → 현금 1억 달성 + 60일 월세 감면 → 합류. (실제로는 P0 우회 버그 때문에 평판 190에 즉시 고용 가능했음.)
- **개편 후**: 청주 2호(7,000만원, 평판 40 해금) 매입 시 조우 → 설아름 시작 호감도 3 → 5까지 필요 XP `5 + 6 = 11` → 디저트(`+3`, 45만원) 4회(첫 선물 즉시 + 3회×5일 = **15일**, 문자 대화 보너스 포함 시 10일 이내) → 합류.
- **판정**: 정상 플레이 기준으로는 오히려 **기존보다 훨씬 빠르고 자연스럽다.** 단, 청주 1호~2호 구매 전(평판 0~40)까지 약 1~3개월은 비서 없이 수동 수리(10% 확률)를 해야 하는데, 건물 1채뿐이라 부담이 작다.

### 3) 선물 5일 간격 & 30/30 도달 예상 시점
- 호감도 1 → 30 총 필요 XP = `493` (`OwnedSecretary.java:114-116`, `∑(a+2)`).
- 합류 전(`1→5`: 18 XP, 설아름 `3→5`: 11 XP)은 가벼운 것(디저트 `+3`)만 가능 → **15~25일** (문자 대화로 단축).
- 합류 후(`5→30`: 475 XP) 5일 간격 선물 소요일수:
  - **특별한 것 위주**(`+10 / +15 / +20 / +25 / +30`): `6 + 5 + 5 + 5 + 4 = 25회` × 5일 = **125일 (약 4개월)**
  - **보통 선물 위주**(`+6 / +10 / +12 / +15 / +20`): `10 + 8 + 9 + 9 + 6 = 42회` × 5일 = **210일 (약 7개월)**
  - **가벼운 것 위주**(`+3 / +5 / +6 / +8 / +10`): `19 + 15 + 17 + 16 + 12 = 79회` × 5일 = **395일 (약 13개월)**
- **설립 시점(서울 4호 + 180일)과의 관계**:
  - 신수아는 서울 2호에서 조우하므로, 서울 4호 구매 + 180일 대기 기간 안에 특별한 것 기준 125일(4개월)이면 호감도 30이 여유 있게 끝난다.
  - **[참고] 실제 병목은 숙련도 30**: 신수아 기본 Lv.27 → Lv.30은 `90 XP`로, 15일 실무 교육(+2 XP) + 매월 1일 배치(+1 XP) = 월 5 XP(자동수리 제외 시 18개월, 자동수리 포함 시 약 10~12개월 **추정**). 5일 선물 간격은 기업 설립을 늦추는 병목이 아니며, 1배속 25초(4배속 6.25초) 간격이라 클릭 피로도 기존 493회 대비 **1/10~1/18 수준**으로 크게 개선된다.
- **[참고] 구간 넘김 이월 미세 이득**: `OwnedSecretary.addAffinityExperience`는 초과 XP를 다음 구간으로 이월한다(`OwnedSecretary.java:226-238`). 호감도 10(남은 XP 1)에서 텀블러(`+10`, 150만원)를 주면 9 XP가 11구간(원래 50만원/XP)으로 넘어가 약 315만원 절약되나, 전체 78억 대비 0.04%라 무시 가능하다.

---

## 5. 문자 화면 기술 점검

1. **[막힘] 약한 새로고침(`softReload`) 시 열려 있던 1:1 대화방과 선물 서랍이 문자 목록으로 튕김**
   - **근거**: `app.js:5080-5081` (`SESSION_PHONE_OPEN`, `SESSION_PHONE_APP`만 저장), `app.js:6495` (`if (activePhoneApp === "chat" && !phoneShell.hidden) showChatInbox();`).
   - **재현**: `/play`에서 1:1 문자 방을 열고 선물 서랍을 올려 선물을 고르는 도중(5초마다 `/tick` 또는 날짜 변경 `softReload` 발생) 화면이 교체되면, 새 프레임이 로드되면서 `showChatInbox()`가 실행되어 **대화방과 선물 서랍이 강제로 닫히고 목록 화면으로 돌아간다.**
   - **권장 처리**: `sessionStorage`에 `activeChatDmKey`와 `giftDrawerOpen`을 함께 저장해 복원하고, 선물 서랍이 열려 있거나 `dmStreaming` 중일 때는 `tick`의 `softReload`를 잠시 보류(또는 반응 완료 후 갱신)한다.

2. **[막힘] 브라우저 `localStorage` 대화 기록 vs 서버 호감도·선물 기록 불일치**
   - **근거**: `app.js:5621, 5642` (`buildingStory.phoneDm.${phonePlayerId}.${key}.history`가 브라우저 `localStorage`에만 저장됨).
   - **재현**: (a) 다른 브라우저·시크릿 모드·캐시 삭제 후 접속하면 서버에는 호감도 15·선물 이력이 있는데 문자 창에는 선물 말풍선과 호감도 15 긴 문자가 모두 사라진다. (b) 반대로 같은 PC에서 세이브를 초기화/덮어쓰면 옛 선물 말풍선이 그대로 남는다. (c) 5일 제한을 클라이언트 시간이나 `localStorage`로만 막으면 새로고침·다른 기기에서 우회 가능하다.
   - **권장 처리**: **호감도·마지막 선물일(`lastGiftDay`)·호감도 15 긴 문자 해금 여부·생일/축하 선물 이력은 반드시 서버 DB에 저장하고 서버에서 검증**한다(`player.getElapsedDays() - lastGiftDay >= 5`). `localStorage`에는 표시용 캐시만 두되, 서버에서 "최근 선물/호감도 15 특수 문자"를 내려 주어 `localStorage`가 비어도 핵심 기록이 복원되게 한다.

3. **[중요] 합류 전 비서의 문자 목록·단체방 분리 & 1:1 실시간 브리핑 분기**
   - **근거**: `CompanyPhoneService.java:425-445` (`activeSecKeys`가 단체방 인원수와 1:1 목록을 동시에 결정), `app.js:5823-5875` (`briefing`이 배치 도시 건물 현황을 보고함).
   - **재현**: 합류 전 비서를 `activeSecKeys`에 그냥 넣으면 단체방에도 들어가고, 합류 전인데 "실시간 현황 브리핑"을 눌러 남의 건물 현황을 보고하는 어색한 상황이 생긴다.
   - **권장 처리**: `CompanyPhoneService` 응답에서 `groupMembers`(합류 비서만)와 `dmContacts`(합류 + 조우 완료 미합류 비서, `joined: false` 플래그)를 분리하고, `joined === false`일 때는 `실시간 현황 브리핑`·`업무 수다` 버튼을 숨기고 `대화하기 · 선물`만 노출한다.

4. **[참고] 휴대폰 화면(390px) 및 밝은·어두운 테마**
   - 기획안 6절에서 실제 1:1 문자 화면 위에 얹어 겹침 없음을 사전 확인했다고 적혀 있으나, 390px 화면에서 `이름 아래 줄 오른쪽 호감도 숫자+막대`와 긴 커스텀 이름(최대 12~20자)이 겹치지 않도록 `min-width: 0; text-overflow: ellipsis`와 선물 서랍 3열 카드의 작은 화면 줄바꿈을 구현 시 확인해야 한다. (현재 CSS 수정 전이라 실측 미확인.)

---

## 6. 커스텀 이름·직업 및 성별·연애 표현 점검

1. **[중요] 기획안 4절 조우 설정에 직업명이 직접 들어가 8절 7항과 충돌**
   - **근거**: 기획안 4절 — `"회사 후배 설아름"`, `"1층 중개사 이다은"`, `"세입자 측 변호사 신수아"` vs 기획안 8절 7항 — `"직업 이름과 성별을 드러내는 말은 쓰지 않는다"`.
   - **재현**: 사용자가 인물 설정에서 신수아의 직업을 "회계사"나 "작곡가"로 바꿨는데 조우 창에서 "세입자 측 변호사"로 나오면 설정과 충돌한다.
   - **권장 처리**: 대사 작성 단계(10절 2항)에서 `"예전부터 알던 {이름}"`, `"1층에서 건물을 안내하던 {이름}"`, `"세입자 측 대리인으로 나선 {이름}"`처럼 **그 장면에서 맡은 역할**로만 서술한다.

2. **[중요] 신수아 생일 선호 선물 대사는 이미 코드에 존재함 (기획안 7절 사실 오류)**
   - **근거**: `phone-chat-data.js:610` — `{ me: "기념일 선물로 어떤 걸 좋아해?", her: "예쁜 노트 한 권이요. 글을 적는 걸 좋아합니다." }`.
   - **재현**: 기획안 7절 표에 신수아는 `"아직 대사가 없다. 새로 쓴다"`고 되어 있으나, 실제로는 질문 단어만 "생일" 대신 "기념일"로 되어 있을 뿐 "예쁜 노트"가 이미 존재한다.
   - **권장 처리**: `phone-chat-data.js:610`의 "기념일"을 "생일"로 한 단어만 바꾸고, 신수아 생일 특별 선물을 **"예쁜 노트"**로 연결한다.

3. **[참고] 선물 15종 중 성별·연애로 읽힐 수 있는 품목**
   - **근거**: 기획안 5절 표 — `스카프`, `향수`, `명품 가방`, `보석`, `가족 여행`.
   - **영향**: `명품 가방`·`보석`·`향수`는 동료 선물보다 연인/특정 성별 선물로 읽힐 소지가 있고, `가족 여행`은 "가족과 다녀오라는 여행 상품권"인지 "함께 가는 여행"인지 이름만 보면 오해할 수 있다.
   - **권장 처리**: `명품 가방` → `가죽 서류가방`, `스카프` → `고급 머플러`(또는 `데스크 램프`), `가족 여행` → `가족 여행 상품권`처럼 업무·동료 맥락이 분명한 명칭으로 다듬는다.

---

## 7. 기획안 내부 모순·누락 규칙 및 단순화 제안

1. **[중요] 호감도 15 "긴 문자 한 통"의 발송 시점과 1:1 대화 구조**
   - **누락**: 호감도 15에 도달했을 때 긴 문자가 **능동 1:1 문자(proactive)**로 자동 도착해 안 읽음 배지(`unread`)가 뜨는 것인지, 대화방에 들어가면 바로 보이는 것인지, 또 기존 세이브에서 이미 호감도 15 이상인 비서에게도 한꺼번에 6통이 쏟아지는지 규칙이 빠져 있다.
   - **권장 처리**: 호감도 15 도달 시 서버에서 `milestone15Sent`를 기록하고 안 읽음 배지 1개와 함께 1:1 문자 상단에 1회 도착하게 하되, 기존 세이브에서 이미 호감도 15 이상인 비서는 일괄 발송하지 않고 건너뛴다.

2. **[중요] 합류 전 문자 대화로 오르는 호감도 양과 반복 악용 방지**
   - **누락**: 기획안 5절에 `"합류 전에는 문자 대화로도 호감도가 조금 오른다. 오르는 양은 정하지 않았다"`고 되어 있다. 만약 일반 `개인 이야기` 버튼처럼 쿨타임 없이 연속 클릭으로 호감도가 오르면 선물 없이 1분 만에 호감도 5를 찍어 버린다.
   - **권장 처리**: 합류 전 전용 대화(설아름 4개, 나머지 6개)는 **각 대사당 최초 1회만 `+1 XP` (총 4~6 XP)**를 주고, 하루(또는 2~3일)에 1개씩만 열리도록 서버에 `preJoinTalkCount`와 `lastPreJoinTalkDay`를 둔다. 그러면 디저트 2~3번(10~15일) + 대화로 자연스럽게 합류한다.

3. **[중요] 기업 이후 "회사의 큰 순간" 축하 선물의 유효 기간 누락**
   - **누락**: 기획안 7절에 `"생일(1년에 한 번)"`과 `"회사의 큰 순간(첫 서비스 출시, 상장, 사옥 이전)"`에 선물 버튼이 나타난다고 되어 있는데, **언제 사라지는지(유효 기간)**가 없다.
   - **권장 처리**: 생일은 해당 월(1~30일) 동안, 회사 큰 순간은 발생 후 30일(또는 1회 선물 완료 시 즉시 종료)로 만료 기준을 명시한다.

4. **[참고] 단순화 제안 2가지**
   - **선물 그림 15종 vs 10종**: 합류 전 가벼운 선물 1종 + 합류 후 5구간 × 3종 = 15종(신규 그림 10장 + 생일 5장 = 15장)은 에셋 작업량이 꽤 크다. 구간별 2종(보통/특별)으로 줄이면 10종(신규 5장)으로 에셋과 반응 대사(102개 → 66개)를 35% 줄이면서도 "선택의 맛"은 그대로 유지할 수 있다. *(단, 사용자가 15종을 원하면 그대로 진행.)*
   - **구 `SecretaryTenantEvent` 테이블 정리**: 1~5번 임차인 이벤트가 폐지되므로, 마이그레이션 이후에는 새 조우·합류 상태를 `SecretaryTenantEvent`에 억지로 끼워 넣지 말고 새 상태 컬럼/테이블로 분리하는 편이 유지보수가 훨씬 단순하다.
