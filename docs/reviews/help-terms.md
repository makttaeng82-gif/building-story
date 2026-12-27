# 도움말 최신화 · 기업 낱말 풀이

- 작업: 딥시크 (`deepseek/help-terms`, 작업 폴더 `C:/Users/maktt/orca/workspaces/gameproject/help-terms`)
- 기준 커밋: `c4bc038`
- 변경 파일:
  - `src/main/resources/static/help-modal.js` (기존 주제 수정, 중복 주제 통합, `company-terms.js`를 가져와 5주제·51단어 표시, 연결 주제 버튼)
  - `src/main/resources/static/help-modal.css` (낱말 풀이의 연결 주제 버튼 모양)
  - `src/main/resources/static/company-terms.js` (51개 낱말 새 글·연결 주제 id 단일 파일)
  - `src/main/resources/templates/fragments/main-help-modal.html` (검색 예시에 `기술부채, 유상증자` 추가)
  - `src/test/js/company-terms.test.mjs` (51단어 수·문장 수·쉬운 말·연결 주제 검사)
  - `docs/reviews/help-terms/*.png` (실제 화면 캡처 8장)
- 기존 63개 주제를 코드와 하나씩 대조했다. 아래 표는 고친 주제의 전 → 후와 근거다. 변경하지 않은 주제: `screen-terms`, `valuation`, `gov-support`, `titles`, `stocks-order-rules`, `company-first-product`, `company-infra-autonomous`, `company-stages`, `company-product-stats`, `company-capacity-costs`, `catalog-cheongju-sejong`, `catalog-daejeon-busan`, `catalog-incheon-seoul`, `building-overlay`, `shortcuts`, `save-update`(문구가 코드와 맞음), 그리고 지시대로 건드리지 않은 `company-autonomous-org`.

근거 경로 약어: `T=src/main/resources/templates`, `S=src/main/resources/static`, `J=src/main/java/com/game/buildingstory`.

## 고친 주제

| 주제 | 전 → 후 | 근거 |
| --- | --- | --- |
| `tutorial` | '튜토리얼 설정으로 끄기' → 튜토리얼 창 안 체크박스로 자동 열기 끄기 · '다시 보기는 현재 화면' → 사옥 화면은 부동산 안내 | `T/fragments/main-spotlight-tutorial.html:32-41`, `S/spotlight-tutorial.js:3-6,8-94,450-455` |
| `first-day` | 수리요청 처리 평판 +5 → 직접 수리 +5, 비서 자동수리 +3(숙련도 16 이상 +1), 관리직원 자동수리 +3 | `J/service/BuildingTradeService.java:289-298`, `J/service/SecretaryOperationsService.java:480-487`, `J/service/PropertyManagementService.java:207-214` |
| `time-flow` | '직장 업무 창만 시간이 흐름' → 제목 도감·경매 기록·패치노트 창도 시간이 흐름 · 1일 재개발 판정 → 신규 신청 판정 · 15일 월급에 운영중단 시 재가동 때 지급 명시 | `S/app.js:2154-2220,4822-4832,4870-4880`, `S/patch-notes-modal.js:150-161`, `J/service/SettlementService.java:629-691`, `J/service/CompanySettlementService.java:357-404` |
| `fees-cooldown` | 판매 쿨타임만 설명 → 매입 뒤 같은 도시 같은 자리 재구매 쿨타임 추가 | `J/service/BuildingTradeService.java:125-128,159,542-548`, `T/fragments/main-market.html:31,50-52,62` |
| `rent-repair` | 수리 +5 단정 → 직접/자동 구분 · 급인상 즉시 퇴거 → 반전세는 D-15 예고 · 2개월 퇴거에 보호기간·특수임대 예외 · 도시의 불빛은 원래 문장(입주할 때마다 창문이 켜지고 8채가 차면 가장 밝은 야경)으로 복원 | `J/service/BuildingTradeService.java:289-298,339-351`, `J/service/SettlementService.java:738-750`, `S/city-lights.js:8-12,16-18`, `T/fragments/main-city-panel.html:11-12` |
| `deposit-mode` | 공실이면 자유 전환 → 특화·특수임대·입주 보호·비서 사택 예약이 없는 공실만 전환 | `J/service/BuildingTradeService.java:363-374`, `T/fragments/main-city-panel.html:313,319` |
| `special-lease` | 재계약은 한도와 별개 → 적격 공실 5채 이상은 월 50%·대기 2건까지, 5채 미만은 월 30%·1건까지이고 대기 제안(재계약 포함)이 한도를 채우면 신규 제안을 미룸 · 계약 성사 평판(대기업 32~35·컨설팅 18~22·스타트업 8) 추가 | `J/service/SpecialLeaseService.java:24-28,59-67,90-104,123-160,448-450,598-599`, `J/domain/SpecialLease.java:165-172` |
| `auction` | 인상 폭 +1/+4만 → +1·+2·+4 · 관망 경매당 1회 → 연속 1회(입찰하면 초기화) · 시작가의 0.3% → 시세 70% 시작가의 0.3% | `J/service/AuctionService.java:42,271,296-297,317-333,721,844-847`, `T/fragments/main-modals.html:220-229` |
| `long-term-remodel` | 2년+ 혜택에 퇴거 -3%p 누락 → 추가 | `J/domain/OwnedBuilding.java:442-481` |
| `market-news` | LIVE 전광판 → 「속보」 전광판 · 재개발 단계 효과 누적 명시 | `T/fragments/main.html:182-183`, `J/domain/OwnedBuilding.java:603-611`, `J/service/SettlementService.java:644-674,699-714` |
| `specialized-business` | 월 순수익 2배 이상 → 기본 월세의 2.00~2.65배(월세 조정 초기화) · 도시 일반 임대 +10% → 모든 임대 수익 +10% · 실시간 이벤트 → 월 1일 정산 때 건물별 10%(월 최대 2건) · 전환 제한(보호·특수임대·사택·재개발) 추가 | `J/domain/SpecializedBusinessType.java:9-18`, `J/service/SpecializedBusinessService.java:186-235,335-394`, `J/domain/OwnedBuilding.java:650-663`, `J/service/SettlementService.java:305-331`, `J/service/CompanyPhoneService.java:451-461,1481-1530` |
| `personal-credit` | 등급 입력에 월세 안정성 포함 → 순자산·현재 LTV·평판·최근 연체 · A/AA/AAA 기준 추가 · 은행 탭 → 「은행 · 기록」 탭 신용 배너 · 프리셋 10/25/50 → 25/50/최대 | `J/service/PersonalCreditService.java:102-175`, `J/domain/PersonalCreditGrade.java:8-13`, `T/fragments/main-info-grid.html:73-85,135-138`, `T/fragments/main-city-panel.html:352-377` |
| `loan-limit` | 임대수익 한도 25%만 → 등급별 6~18개월분과 시세 25% 중 작음 · 24개월 자동 갱신 → 담보 자동 재심사/일반 자동 갱신 · 연체 처분에 처분 보류·비상 대출 보충 · 대출구매 한도 추가 | `J/service/PersonalCreditService.java:114-120`, `J/domain/PersonalCreditGrade.java:8-13`, `J/domain/Loan.java:57,185`, `J/service/LoanService.java:224-236,248-289`, `J/domain/BuildingOffer.java:105-111`, `J/service/BuildingTradeService.java:130-139` |
| `reputation` | 수리 +5 단정 → 직접 +5, 비서·관리직원 자동 +3(비서 숙련도 16 이상 +1) | `J/service/SecretaryOperationsService.java:480-487`, `J/service/PropertyManagementService.java:207-214`, `J/service/BuildingTradeService.java:40,289-300` |
| `asset-flow` (통합) | 두 주제(자산 흐름/연간 결산)를 하나로 합침 · 현금(개인+증권) → 현금/부동산/주식·예수금, 부채는 별도 행 '부채·보증금' · 최근 기록 3건 → 삭제(건물별 기록은 62일 내 전체) · 이번 달 투자 손익·순자산 추이·월간 예상 수입 지출·역대 20년 성적표 반영 | `T/fragments/main-asset-flow.html:35-265`, `T/fragments/main-modals.html:492-566`, `J/service/GameService.java:398-403,565-606`, `J/service/SettlementService.java:797-808` |
| `secretary-hire` | 운영중단 뒤 재가동 → 개인 유상증자로 재가동하면 밀린 비서 월급 지급·효과/맡긴 업무 복귀 추가 · 사택 표기 「총괄비서 사택 예정/전용 사택」 · 합류 평판 100~2,000·교육비 45%(최소 50만원) 추가 | `J/service/CompanySettlementService.java:357-404`, `J/service/SecretaryOperationsService.java:119-130,332-350`, `T/fragments/main-city-panel.html:133-134,151`, `J/service/SecretaryRecruitService.java:178-182,209-256` |
| `property-manager` | 월급·수리비 규칙 누락 → 관리직원 월 500만원(15일, 개인 현금), 밀리면 전체 자동수리 중단, 수리비 부족 시 미처리 추가 | `J/service/PropertyManagementService.java:35,156-227` |
| `ceo-phone-chat` | 플로팅 버튼 드래그 → 열린 창 상단 바를 끌어 이동 · 시간은 항상 흐름 → 문자 전송 중·선물 창은 정지 · '맡긴 업무 상태' → 맡긴 부서 안내 · 바로 가기 버튼 이름 정확히 · 단체방 순위 변동/올해의 AI 기업 소식 추가 | `T/fragments/main-phone.html:34-43,56,66,225-232`, `S/app.js:2179,4598,5541-5544,5619-5652,6275-6492,7605-7608`, `J/service/CompanyPhoneService.java:715-751,1481-1714,2057-2070` |
| `ceo-phone-apps` | 회사·부동산·성과 앱 누락 → 추가 · 캘린더 10일 기업 소식 추가 | `T/fragments/main-phone.html:115-154,157-233,334-580`, `J/service/CompanyPhoneService.java:1229-1396,1418-1465` |
| `stocks-guide` | '예수금 입출금' → 투자현황 「입출금」/「증권계좌 입출금」 · 우측 주문창 아래 보유종목·빠른 매도 → 아래 보유종목 카드 정렬/종목 전환 · 배당 분기 첫날 → 분기 시작 뒤 첫 주가 갱신(1~5일) · 예약 최대 15건·종목/종류당 1건 추가 | `T/fragments/main-stock-panel.html:4-5,299-438,472-512,588-823`, `J/service/StockService.java:54-61,175-214`, `J/service/ListedCompanyFinancialService.java:230-279,495`, `J/service/StockLimitOrderService.java:17,71-125` |
| `stocks-window` | 버튼은 「주식창 열림 ↗」로 바뀜 · 본 창 이벤트만 막힘 → 경매·결산·계약·결재·이벤트·일시정지 등 막힘 모두 주문 불가 · 가리면 정지 → 12초 넘게 날짜 갱신 없으면 대기 | `T/fragments/workspace-navigation.html:33-37`, `S/stock-window-host.js:23-57`, `S/stock-window.js:92-141,143-168`, `S/app.js:8989-8996` |
| `stocks-value-terms` | 종합지수 시가총액 가중 평균 → 기준 시가총액 가중 가격 변화율의 연쇄 계산 | `J/service/StockMarketIndexCalculator.java:14-73` |
| `stocks-ipo` | 상단 공모주 버튼 → 시장 뉴스 칸 「공모주 청약」 · 예상 배정률/증거금 → 예상 배정률·배정 수량·예약금·예상 환불·수수료, 발행주식 1%까지·취소 불가 · NEW/락업은 다른 기업 공모주 기준 명시 | `T/fragments/main-stock-panel.html:364-371,514-585`, `J/service/NpcIpoSubscriptionService.java:26,93-146,164-232`, `J/service/CompanyMilestoneService.java:38-63` |
| `stocks-chart-news` | 신호에 상승·하락 추세/1년 고점·저점권 추가 · 업종마다 다른 지표 → 시장 전체 지표·업종별 민감도 · 빨가면 → 빨강이면 · 최근 4분기 기준 1% → 주가 영향 1%p 이상 · 큰 움직임 까닭 추가 | `S/stock-chart.js:602-646,1014-1152`, `T/fragments/main-stock-panel.html:150-212,963-966`, `J/service/StockNewsFeedService.java:78-109`, `J/service/EconomicIndicators.java:7-38`, `J/service/StockMarketRegimeFinancialPolicy.java:7-40`, `J/service/StockQuarterFlow.java:19-101` |
| `stocks-company-info` | 기업 정보 열면 항상 정지 → 본 창에서만 정지(주식창 분리 창 제외) · 제품 구성은 공모주 상장 다른 기업만, 내 기업은 비어 있음 명시 | `T/fragments/main-stock-panel.html:126-148,824-890`, `S/app.js:2208,2938-2946`, `J/service/CompanyProductCatalog.java:43-106`, `J/service/ProductLifecycleService.java:16-50`, `J/service/CompanyActivityService.java:67-95` |
| `stocks-decision` | 즉시 결정 유형(차입금 상환·배당 확대) 추가 · 재건에 분기 자산 40% 매각·매출 50% 유지·3년 제한 추가 | `J/service/CompanyDecisionService.java:47,174-211,270-304,395-411`, `J/service/CompanyDecisionType.java:32-35`, `J/service/ListedCompanyFinancialService.java:30-33,421-433` |
| `stocks-event-chain` | 초대형 최대 15% → 14%p(일반 소식 포함 최대 15%p) · 점검→대형 사고 확률 35% 명시 · 경쟁사 확산 → 가장 가까운 한 곳 | `J/service/StockCompanyNewsService.java:33-37,121-136`, `J/service/CompanyEventChainService.java:90-95`, `J/service/CompanySpecialEventCatalog.java:15,56-64`, `J/service/CompanyRivalryService.java:24-27,53-113` |
| `company-foundation` | D-90 루머 선택이 브랜드/안정성 효과를 준다고 씀 → 티저/깜짝 발표 문구만 바꾸고 수치 효과 없음 | `J/service/CompanyFoundationStoryService.java:124-157,168-172,208-210`, `J/service/CompanyAccessService.java:53-70`, `J/service/FoundingStorySceneView.java:70-85` |
| `company-departments-talent` | 5개 부서 모두 설립 때 가능 → AI개발·영업마케팅·서비스운영 3개로 시작, 인사조직은 직원 60명, 전략재무는 첫 분기 보고서 뒤 · 팀장 조건 등급 5·리더십 40, 면담 2개월 간격 추가 | `J/domain/CompanyDepartmentType.java:3`, `J/service/CompanyDepartmentService.java:21-22,54-78,104-128`, `J/service/CompanyWorkforceService.java:266-285,576-579` |
| `company-operations` | 단기사업에도 30/70·15% 운영비 적용으로 오해 → 고객 기업계약에만 적용, 단기사업은 완성 뒤 3개월 100/70/40% '버는 돈' · IPO '자기자본' 요건 삭제, 실제 요건 요약 | `J/domain/CompanyShortTermProject.java:114-142,165-195`, `J/domain/CompanyCustomerContract.java:156-177`, `J/service/CompanyPageModelAssembler.java:1635-1672`, `J/service/CompanyIpoPolicy.java:11-22`, `J/service/CompanyIpoQualificationService.java:56-126` |
| `company-dept-actions` | 85를 넘기려면 제품 개선·주총만 → 85 상한은 부서 월간 업무에만 적용, 제품 개선·경영 안건·비서 대화·사옥 이벤트·주총은 초과 가능 | `J/service/CompanyDepartmentActionService.java:227-235,248-252,388-401`, `J/domain/PlayerCompany.java:924-959` |
| `company-projects-contracts` | 차세대 모델 연산효율 -5 누락 → 추가 | `J/domain/PlayerCompany.java:657-662` |
| `company-policy` | 전략 노선 이름 초격차 AI/기업 신뢰 → 초격차 모델/엔터프라이즈 신뢰 · 가이던스 상장사 한정 명시 | `T/fragments/main-company-panel.html:491-496,1114-1115`, `J/service/CompanyNewsService.java:188-194` |
| `company-org-systems` | 축약 단계명 → 실제 표시명 · 전사 조직관리부터 전략재무팀 필요, 지역/지능형 전략재무 전문성 65/75 추가 · 30% 선납·분납, 슬롯 1~2개·인사조직팀(전사 조직관리부터 전략재무팀도) 업무량 예약 조건 추가 | `J/domain/CompanyOrganizationSystem.java:9-15`, `J/service/CompanyOrganizationService.java:107-141,235-245,362-390` |
| `company-events` | 기자 인터뷰 효과 뭉뚱그림 → 선택별 수치(+2.5/+0.8, +1.2/+1, +2/+1.5), 주가·경쟁사 3개월 반응 명시 | `J/service/CompanyDepartmentActionService.java:1759-1811`, `J/service/CompanyRivalLines.java:49` |
| `company-settlement` | 법인세를 사옥·거점과 비서로 낮춘다고 씀 → 런던 거점 Lv.2/3과 전략재무 비서만 · 운영중단 시 진행 업무 실패, 개인 유상증자로 재가동하며 밀린 비서 월급 지급 명시 · 비용 목록 보완 | `J/service/CompanySettlementService.java:225-232,357-404,564-581,657-663`, `J/service/CompanyHeadquartersService.java:390-395`, `T/fragments/main-company-panel.html:225,233,238` |
| `company-funding` | 지분 패널티 1~2개 → 20% 아래 3개 추가 · 매출배수 2~6배 → 성숙기 조건 충족 시 7배까지 · 유상증자 운영중단 재가동·밀린 월급 지급 추가 · 배당 0%·만기 미상환 회사채 차단 추가 · 회사채 차환/부분상환(원금 2억원 이상 50%) 안내 | `J/service/CompanyFinanceService.java:143-147,437-460,653-661,727-732,754-759,761-806`, `J/service/CompanySettlementService.java:357-404` |
| `company-ipo-rules` | 공모 후 지분 20% 이상 유지 조건 누락 → 추가 | `J/service/CompanyIpoPolicy.java:22,72-83`, `J/service/CompanyIpoService.java:304-310,423-429` |
| `company-agm` | 75% 압도적 가결 효과 누락 → 브랜드 +2.5·마케팅 +3·더 큰 주가 호재 추가 | `J/service/CompanyDepartmentActionService.java:1089-1108,1246-1265` |
| `hq-main-building` | 완공 건설비 전액 EV 반영 → 60% 반영 · 증축 조건(Lv.3 성장기업, Lv.4 중견기업, Lv.5 대기업+월 반복매출 1조 5,000억), 월 유지비(Lv.1 0원·Lv.2~5 1억·5억·20억·50억원), 프로 전환 목표 Lv.3부터·계약 한도 Lv.4 +1·Lv.5 +2로 수정 | `J/domain/CompanyHeadquartersTier.java:11-40,45-56`, `J/service/CompanyHeadquartersService.java:351-367,506-543` |
| `hq-overseas-branches` | 대형 부지 차액만 지급 → 차액의 110% · 런던 B2B 단가 → 제거하고 도쿄/싱가포르 Lv.3 B2B 계약 한도·런던 법인세 감면으로 수정 · Lv.2/3 조건·공사비·기간·운영비 추가 | `J/domain/CompanyOverseasRegion.java:10-41,125-222`, `J/service/CompanyHeadquartersService.java:351-362,369-395,470-486` |
| `company-rival-race` | 성장 점수 '오른 폭 40점' → 20점 기준 + 1%p당 3점(0~40) · 견제 2%p 넘게 → 이상 · 경쟁사 정보 필드 보완 · 업계 소식(순위 교체·대표 도발·인터뷰 반응) 추가 | `J/service/CompanyAward.java:15-20,38-61`, `J/service/CompanyAwardView.java:88-95`, `J/service/CompanyRivalDynamicsService.java:397-410,431-437,479-511`, `J/service/CompanyRivalInfoView.java:45-77` |
| `hq-rivals-events` | 순위가 바뀌면 무조건 1:1 보고 → 우리 점유율·기술 1위가 3개월 이상 이어지다 바뀌거나 공세를 받을 때 보고, 경쟁사끼리 교체는 소식 · A안 투자 → 투자·환급 | `J/service/CompanyRivalDynamicsService.java:479-511,532-568`, `J/service/CompanyHeadquartersEventCatalog.java:64-65,142-153,168-169,202-203` |
| `catalog-secretaries` | 최대 효과가 Lv.5 기본값만 표시 → 기업 신뢰 95 보너스 포함 최대치(-23%/-23%/+28%/+28%/-53%/-13%)로 수정 | `J/service/CompanySecretaryService.java:78-126,150-168,180-187,252-256`, `J/service/SecretaryCatalog.java:20-25` |
| `display-settings` | 토스트 전체/중요/끄기 → 직접 설정(항목별) 추가 | `T/fragments/workspace-navigation.html:183-195`, `S/game-toasts.js:175-179,219-223,402-410`, `S/toast-types.js:74-99` |

## 2차 수정 (사용자 확인 반영)

- **`hq-main-building`**: 월 유지비를 `Lv.1 0원·Lv.2~5 1억·5억·20억·50억원`으로 고치고, Lv.3 성장기업 조건을 넣고, 프로 전환 목표는 Lv.3부터·계약 한도는 Lv.4 +1·Lv.5 +2라고 바로잡았다. 근거는 `J/domain/CompanyHeadquartersTier.java:11-40`의 `requiredStage`·`monthlyMaintenanceCost`·`contractLimitBonus`·`proTargetBonusBps`와 `J/service/CompanyHeadquartersService.java:351-367,506-543`다.
- **`rent-repair`**: 도시의 불빛 문장은 원래 문장으로 되돌렸다(`S/city-lights.js:8-12,16-18`의 LEVELS·주석대로 입주가 한 채 늘 때마다 창문이 켜지고 8채가 차면 가장 밝은 야경, 퇴거하면 꺼짐).
- **재검수에서 추가로 고친 곳**
  - `special-lease`: '대기 제안 2건 이상이면 신규 제안 미룸'은 적격 공실 5채 미만일 때 틀렸다. 5채 이상은 월 50%·대기 2건까지, 5채 미만은 월 30%·1건까지로 고쳤다(`J/service/SpecialLeaseService.java:24-28,59-67,123-131`).
  - `company-funding`: 회사채 50% 부분상환은 원금 2억원 이상일 때 가능하므로 조건을 넣었다(`J/service/CompanyFinanceService.java:437-460`).
  - `hq-overseas-branches`: 도쿄·싱가포르 Lv.3 한도는 화면 효과 요약과 맞게 `B2B 계약 한도 +1`로 표기했다(`J/domain/CompanyOverseasRegion.java:209-220`).
  - `company-org-systems`: 전사 조직관리부터는 전략재무팀 업무량도 함께 예약하므로 그 조건을 적었다(`J/service/CompanyOrganizationService.java:113-118`, `J/domain/CompanyOrganizationSystem.java:73-83`).
  - `hq-rivals-events`: 3개월 이상 이어 온 1위가 바뀌는 경우라는 뜻이 드러나게 문장을 다듬었다(`J/service/CompanyRivalDynamicsService.java:532-567`).
- **새 숫자·조건 재대조**: 1차에서 새로 넣거나 바꾼 문장 중 숫자·`Lv.`·`이상/이하/넘으면`이 들어간 128개를 추려 코드와 다시 대조했다. 위 7곳을 고쳤고, 나머지(수리 평판, 급인상 25~65%·D-15, 경매 70%·0.3%·+1/+2/+4, 특화 2.00~2.65배·10%·월 2건, 신용등급 A/AA/AAA·180일·LTV 60%, 대출 6~18개월·25%·24개월·80%·90%, 자산 흐름 1/15/20일·20년, 비서 평판 100~2,000·교육 45%·50만원, 관리직원 500만원·15일, 주식 예약 15건·분기 1~5일·상위 3종목, IPO 1%·90/180일, 이벤트 14%p·15%p·35%, 기업 설립·부서·단기사업 100/70/40%·IPO 조건, 조직관리 30%·65/75·2개 슬롯, 법인세 20%·런던 1/2%p, 자금 2~7배·6개월·50/33.4/20%·12/24/36개월·0.6%p·2억·0.3%p·0.5%·1,000만원, AGM 75%·+2.5/+3, 사옥 EV 60%·증축 조건, 해외 100/135/110%·60/110%·3/5개월·150/200%, 경쟁 성장 20+3점·40점·2%p·6개월, 도감 최대치)는 코드와 맞았다.

## 중복 정리

- `은행·신용·성장 > 자산 흐름 · 자산 구성 도넛 · 연간 결산 리포트`와 `화면·단축키 > 자산 구성 도넛 차트 · 연간 결산 리포트`가 같은 제목으로 두 번 있었고 내용도 서로 달랐다.
- 두 내용을 `asset-flow` 한 주제(`자산 흐름 · 자산 구성 도넛 · 연간 결산 리포트`)로 합치고 `화면·단축키`의 `annual-report-asset-flow`를 삭제했다. 자산 구성 도넛의 현금·주식·예수금·부채·보증금 구분, 이번 달 투자 손익, 순자산 추이, 예상 수입·지출, 역대 20년 성적표를 모두 코드 기준으로 다시 썼다.
- 그 밖의 중복 제목·중복 id는 0건임을 확인했다.

## 기업 낱말 풀이 (2차 다시 쓰기)

`기업 낱말 풀이` 분류는 `AI 기업` 바로 뒤의 5개 주제·51개 낱말이다. 글은 **`src/main/resources/static/company-terms.js` 한 파일**에 `{ term, text, topicId }`로 모아 두고 `help-modal.js`가 가져다 쓴다. 도움말은 `text` 아래에 `topicId`가 가리키는 주제로 가는 버튼(`{주제 제목} 보기`)을 따로 보여 주며, 글 안에는 `→ 「주제」`를 넣지 않는다. 나중에 기업 화면도 같은 파일을 읽을 수 있다.

- 새 글 규칙: 쉽게 쓴 뜻 → 게임에서 달라지는 점 → 바꾸는 방법 순서로 **세 문장 이내**, 51개 모두 **96자 이하(90자 안팎)**.
- 쉬운 말만 쓴다. `EV·MRR·스탯·딥테크·스위칭·프로·맥스 전환·처리수요 배율·매출배수` 같은 말을 쓰지 않았고, 숫자도 꼭 필요한 곳(가동률 100%, 지분 50%·51%·20% 등)만 남겼다.
- 게임 수치가 없는 말(`전환율`, `해지율`, `온콜`, `파이프라인`, `거버넌스`)도 뜻과 게임에서 쓰이는 곳/효과를 적었고, "별도 수치는 없습니다"만으로 끝내지 않았다.
- 후보 중 `전용망`은 기업 화면이 아니라 주식 종목 설명에만 나와 제외했고, `SLA`는 화면 표기 `약속 위반`에 괄호로 붙여 검색되게 했다.
- 사용자가 준 예시 10개(기술부채·병목·가동률·유상증자·회사채·영업이익·지분·온콜·전환율·GPU)도 코드와 대조해 모두 맞았고, 예시가 뜻만 알려 주던 온콜·전환율에는 게임에서 쓰이는 곳을 한 문장씩 보탰다.
- 근거: `T/fragments/main-company-panel.html`, `T/fragments/main-company-reporting.html`, `T/fragments/main-stock-panel.html`, `T/fragments/main-info-grid.html`; `J/service/CompanySettlementService.java`, `J/service/CompanyFinanceService.java`, `J/service/CompanyMarketService.java`, `J/service/CompanyAward.java`, `J/service/CompanySecretaryService.java`, `J/service/CompanyDepartmentActionService.java`, `J/service/CompanyWorkforceService.java`, `J/service/CompanyInfrastructureService.java`, `J/service/CompanyIpoPolicy.java`, `J/service/CompanyIpoService.java`, `J/service/CompanyHeadquartersService.java`, `J/domain/CompanyGrowthStage.java`, `J/domain/CompanyCloudPlan.java`, `J/domain/CompanyComputeTier.java`, `J/domain/PersonalCreditGrade.java`.

### 51개 낱말 새 글 전체

| 주제 | 낱말 | 새 글 | 연결 주제 id |
| --- | --- | --- | --- |
| 돈 낱말 | 영업이익 | 번 돈에서 회사를 돌리는 데 쓴 돈을 뺀 것입니다. 빌린 돈의 이자는 빼지 않았습니다. 매출을 늘리거나 비용을 줄여 올립니다. | `company-settlement` |
| 돈 낱말 | 월 반복매출 | 매달 꾸준히 들어오는 정기 매출입니다. 화면에 따라 단기사업과 계약 수입까지 더한 총매출을 뜻하기도 합니다. 이용자를 늘리거나 비싼 요금제로 옮겨 올립니다. | `company-stages` |
| 돈 낱말 | 법인세 | 석 달마다 버는 돈에서 내는 세금입니다. 빌린 돈 이자를 뺀 이익이 있을 때만 냅니다. 런던 지사나 전략재무 비서로 줄입니다. | `company-settlement` |
| 돈 낱말 | 회사채 | 회사가 이자를 주기로 하고 빌린 돈입니다. 신용등급이 좋을수록 이자가 쌉니다. 갚지 못하면 회사가 멈춥니다. | `company-funding` |
| 돈 낱말 | 신용등급 | 회사가 돈을 빌릴 때 매기는 신용 점수입니다. 높을수록 회사채 이자가 낮아집니다. 현금을 쌓고 빚을 갚아 올리며, 내 신용등급과는 다릅니다. | `company-funding` |
| 돈 낱말 | 차환 | 비싼 회사채를 더 싼 이자의 빚으로 바꾸는 일입니다. 신용등급이 오르면 이자를 줄일 수 있습니다. | `company-funding` |
| 돈 낱말 | 배당 | 분기 이익의 일부를 주주에게 나눠 주는 돈입니다. 내 지분만큼 내 현금으로 받습니다. 이익이 적거나 빚을 못 갚으면 줄 수 없습니다. | `company-funding` |
| 돈 낱말 | 운영중단 · 미지급 | 내야 할 돈을 다 못 내 회사가 멈춘 상태입니다. 못 낸 돈은 미지급으로 남고 하던 일도 중단됩니다. 내 돈을 회사에 넣어 다시 움직일 수 있습니다. | `company-settlement` |
| 이용자·서비스 낱말 | 점유율 | 전체 이용자 가운데 우리 회사가 가진 몫입니다. 높을수록 매출이 늘어납니다. 좋은 제품과 광고, 저렴한 가격으로 올립니다. | `company-rival-race` |
| 이용자·서비스 낱말 | 안정성 | 서비스가 멈추지 않고 버티는 힘입니다. 낮으면 장애가 잦고 비싼 요금제 조건에 걸립니다. 장애 훈련과 서비스 안정화로 올립니다. | `company-product-stats` |
| 이용자·서비스 낱말 | 완성도 | 제품 기능이 얼마나 갖춰졌는지 나타내는 점수입니다. 높으면 비싼 요금제와 기업계약을 맺기 쉬워집니다. 개발팀 업무와 제품 개선으로 올립니다. | `company-product-stats` |
| 이용자·서비스 낱말 | 보안성 | 개인 정보와 서비스를 안전하게 지키는 힘입니다. 낮으면 보안 사고가 나기 쉽고 계약 조건에 걸립니다. 장애 훈련과 보안 업무로 올립니다. | `company-product-stats` |
| 이용자·서비스 낱말 | 브랜드 | 사람들이 우리 회사를 얼마나 잘 알고 믿는지 나타냅니다. 높으면 시장 경쟁과 계약에 유리합니다. 광고와 인터뷰, 상을 받아 올립니다. | `company-dept-actions` |
| 이용자·서비스 낱말 | 마케팅효과 | 광고와 홍보로 사람들의 관심을 얼마나 끌었는지 나타냅니다. 높으면 이용자와 계약이 늘기 쉽습니다. 광고비를 늘리거나 홍보 업무로 올립니다. | `company-policy` |
| 이용자·서비스 낱말 | 이탈 | 고객이나 직원이 회사를 떠나는 일입니다. 직원은 퇴사 위험, 고객은 계약 갱신으로 따로 관리합니다. 면담과 처우 개선으로 줄입니다. | `company-departments-talent` |
| 이용자·서비스 낱말 | 갱신 | 기업계약이 끝난 뒤 다시 계약하는 일입니다. 다시 맺으면 약속 위반 횟수가 0으로 돌아갑니다. 고객이 만족하도록 약속을 지키면 유지됩니다. | `company-projects-contracts` |
| 이용자·서비스 낱말 | 약속 위반 (SLA) | 기업계약에서 약속한 서비스 기준을 못 지킨 횟수입니다. 두 번 쌓이면 계약이 중간에 끝나고 벌금이 붙습니다. 장애와 과부하를 막아 피합니다. | `company-projects-contracts` |
| 이용자·서비스 낱말 | 전환율 | 무료로 쓰던 사람이 돈을 내는 이용자로 바뀌는 비율입니다. 게임에서는 대화 문구에만 쓰이고 따로 계산하지 않습니다. 실제 이용자는 요금제와 성능으로 늘어납니다. | `company-policy` |
| 이용자·서비스 낱말 | 해지율 | 쓰던 고객이 서비스를 그만두는 비율입니다. 게임에서는 대화 문구에만 쓰이고 고객 이탈은 계약 규칙으로 처리합니다. | `company-projects-contracts` |
| 기술·연산 낱말 | 기술부채 | 급하게 만들면서 쌓인 손볼 거리입니다. 많을수록 장애가 잘 나고 개발팀 일이 늘어납니다. 개발팀 업무 '리팩토링'으로 줄입니다. | `company-product-stats` |
| 기술·연산 낱말 | 벤치마크 | AI 모델의 성능을 잰 점수입니다. 높으면 경쟁과 계약, 상장에 유리합니다. 개발팀 업무와 성능 개선으로 올립니다. | `company-projects-contracts` |
| 기술·연산 낱말 | 추론 | AI가 질문에 답을 계산해 내는 일입니다. 성능을 올리거나 비용을 줄이는 업무에 쓰입니다. | `company-dept-actions` |
| 기술·연산 낱말 | 인프라 | 이용자를 받을 수 있는 계산 설비와 운영 인력입니다. 부족하면 새 이용자를 못 받습니다. 클라우드, 사내 설비, 운영팀을 늘려 키웁니다. | `company-infra-autonomous` |
| 기술·연산 낱말 | 클라우드 | 빌려 쓰는 외부 계산 설비입니다. 비싼 요금제일수록 더 많이 받지만 월 비용도 큽니다. 다음 달 정산부터 바뀝니다. | `company-capacity-costs` |
| 기술·연산 낱말 | 연산망 | 회사가 직접 짓는 사내 계산 설비입니다. 완성하면 계속 쓸 수 있지만 공사비와 시간이 듭니다. 돈을 모아 짓거나 늘립니다. | `company-capacity-costs` |
| 기술·연산 낱말 | 가동률 | 가진 힘을 얼마나 쓰고 있는지입니다. 100%를 넘으면 새 이용자를 받지 못합니다. 설비나 운영 인력을 늘려 낮춥니다. | `company-infra-autonomous` |
| 기술·연산 낱말 | 병목 | 이용자를 더 받지 못하게 막고 있는 곳입니다. 클라우드와 운영팀 가운데 더 작은 쪽을 늘리면 풀립니다. | `company-infra-autonomous` |
| 기술·연산 낱말 | 연산효율 | 같은 일을 더 적은 계산으로 해내는 힘입니다. 높으면 같은 설비로 이용자를 더 받습니다. 최적화 업무와 비용 점검으로 올립니다. | `company-product-stats` |
| 기술·연산 낱말 | 파이프라인 | AI 요청이 처리되는 작업 순서입니다. 이 순서를 손보는 업무가 성능과 안정성을 바꿉니다. | `company-dept-actions` |
| 기술·연산 낱말 | 리팩토링 | 쌓인 기술부채를 정리하는 개발팀 업무입니다. 기술부채는 줄지만 광고 효과는 조금 줄어듭니다. | `company-dept-actions` |
| 기술·연산 낱말 | 해커톤 | 짧은 기간에 몰아서 성능을 올리는 개발팀 업무입니다. 성능은 오르지만 안정성이 조금 떨어지고 기술부채가 늘어납니다. | `company-dept-actions` |
| 기술·연산 낱말 | GPU | AI 계산에 쓰는 부품입니다. 뉴스에 나오며 회사 수치에 영향을 줄 때가 있습니다. | `company-product-stats` |
| 기술·연산 낱말 | 온콜 | 밤이나 쉬는 날에도 문제가 생기면 바로 나설 수 있게 대기하는 일입니다. 게임에서는 비서 대화에 나오며, 그 대화에서 고르는 답이 회사 수치를 바꿉니다. | `company-departments-talent` |
| 조직 낱말 | 슬롯 | 동시에 진행할 수 있는 주요 업무 자리입니다. 자리가 없으면 새 사업이나 계약을 시작할 수 없습니다. 회사가 성장하거나 부서가 강해지면 늘어납니다. | `company-stages` |
| 조직 낱말 | 업무량 | 부서가 한 달에 해야 하는 일의 양입니다. 처리 능력보다 많으면 새 일을 맡기기 어렵습니다. 직원을 늘리거나 진행 중인 일을 줄여 조절합니다. | `company-stages` |
| 조직 낱말 | 숙련 | 일을 얼마나 잘하는지 나타내는 정도입니다. 높으면 맡은 일의 효과가 커집니다. 비서는 기업 경력으로, 일반 직원은 인사 전문성으로 올립니다. | `company-departments-talent` |
| 조직 낱말 | 신뢰도 | 비서나 핵심인재가 회사를 믿는 정도입니다. 비서 신뢰도가 높으면 역할 효과와 맡긴 일 할인이 커집니다. 비서는 대화와 축하로, 핵심인재는 면담으로 퇴사 위험을 관리합니다. | `company-departments-talent` |
| 조직 낱말 | 거버넌스 | 회사가 투명하고 공정하게 운영되는지 나타내는 말입니다. 주주총회에서 '투명 거버넌스' 안건이 통과되면 안정성과 보안성이 오릅니다. | `company-agm` |
| 조직 낱말 | 컴플라이언스 | 법과 규정, 보안 기준을 회사가 잘 지키는지 점검하는 일입니다. 시장 문제 대응 카드로 보안성, 안정성, 브랜드를 올립니다. | `company-events` |
| 투자·상장 낱말 | 기업가치 | 회사를 팔 때 받을 수 있는 값입니다. 투자 유치와 회사채 한도, 상장 공모가의 기준이 됩니다. 현금과 이익, 회사 자산을 늘리면 오릅니다. | `company-funding` |
| 투자·상장 낱말 | 유상증자 | 내 돈을 회사에 넣고 새 주식을 받는 일입니다. 회사 현금과 내 지분이 늘고, 멈춘 회사를 다시 살릴 때도 씁니다. | `company-funding` |
| 투자·상장 낱말 | 지분 | 회사 주식 가운데 내가 가진 몫입니다. 50% 이하로 내려가면 한꺼번에 할 수 있는 일이 줄어듭니다. 회사에 돈을 넣거나 자사주를 사서 없애면 늘어납니다. | `company-funding` |
| 투자·상장 낱말 | 시리즈 A·B | 상장 전에 회사 밖에서 돈을 받는 투자입니다. 새 주식을 내주고 사업에 쓸 돈을 받으며, 고른 투자자에 따라 효과가 다릅니다. 투자 뒤 내 지분은 51% 이상이어야 합니다. | `company-funding` |
| 투자·상장 낱말 | 공모 | 상장할 때 새 주식을 많은 사람에게 파는 일입니다. 받은 돈은 회사 현금이 되고, 내 지분은 줄어듭니다. 공모 뒤에도 내 지분이 20% 이상이어야 합니다. | `company-ipo-rules` |
| 투자·상장 낱말 | 상장(IPO) | 회사를 주식시장에 올리는 일입니다. 조건을 채워 신청하면 공모와 시장 거래, 주주총회가 열립니다. | `company-ipo-rules` |
| 투자·상장 낱말 | 이사회 | 회사의 큰 결정을 주주와 함께 살피는 자리입니다. 내 지분이 낮으면 한꺼번에 할 수 있는 일이 줄고, 상장사는 주주총회에 안건을 올립니다. | `company-funding` |
| 투자·상장 낱말 | 자사주 매입·소각 | 상장 뒤 회사 돈으로 자기 주식을 사서 없애는 일입니다. 남은 주식 수가 줄어 내 지분이 커집니다. | `company-funding` |
| 투자·상장 낱말 | 구주 블록딜 | 상장 뒤 내 주식을 시장에 파는 일입니다. 회사 돈이 아니라 내 현금이 늘고, 판 뒤에도 지분 20% 이상을 남겨야 합니다. | `company-ipo-rules` |
| 투자·상장 낱말 | 거점 | 서울 본사와 해외 네 곳에 두는 회사 터전입니다. 해외 거점은 경쟁력과 성장에 도움이 되고, 지역마다 효과가 다릅니다. 협상과 땅 사기, 건설을 거쳐 만듭니다. | `hq-overseas-branches` |
| 투자·상장 낱말 | 시너지 | 투자사를 고를 때 함께 얻는 보너스입니다. 고른 투자사에 따라 성능, 브랜드, 안정성 같은 수치가 바로 오릅니다. | `company-funding` |
| 투자·상장 낱말 | 부채비율 | 회사가 가진 재산에 비해 빚이 얼마나 되는지 나타냅니다. 높으면 주식 화면의 경영 결정에서 위험한 회사로 봅니다. 빚을 갚고 이익을 쌓아 낮춥니다. | `stocks-decision` |

## 화면 단어 쉬운 말 제안 (바꾸지 않음)

| 지금 단어 | 제안 | 나오는 곳 |
| --- | --- | --- |
| 기술부채 | 기술 빚(정리할 일) | 기업 운영·제품 수치·부서 업무 |
| 벤치마크 | 모델 성능 점수 | 기업 상단 지표·성장·계약·IPO |
| 인프라 | 연산 설비 | 기업 인프라·보고서 |
| 연산망 | 사내 연산 설비 | 기업 인프라·공사 |
| 가동률 | 일한 비율 | 기업 인프라·부서 현황 |
| 병목 | 막힌 곳 | 기업 안내·인프라 |
| 점유율 | 시장 몫 | 기업 경쟁·성장 |
| 슬롯 | 업무 자리 | 기업 운영·계약·사업 확인창 |
| 업무량 | 한 달 일감 | 기업 부서 현황 |
| 숙련 | 일 솜씨 | 비서·인사조직·설립 조건 |
| 영업이익 | 운영 이익 | 기업 지표·분기 보고 |
| 월 반복매출 | 매달 구독 매출 | 기업 상단 지표·성장 |
| 법인세 | 회사 세금 | 기업 정산·분기 보고 |
| 회사채 | 회사 빚(채권) | 기업 자금·손익 |
| 신용등급 | 회사 신용 점수 | 기업 자금·손익 (개인 신용등급과 구분) |
| 유상증자 | 대표가 회사에 돈 넣기 | 기업 자금·손익·운영중단 |
| 지분 | 회사 소유 비율 | 기업 자금·상장·주총 |
| 공모 | 상장 새 주식 팔기 | 기업 상장 준비 |
| 상장(IPO) | 주식시장 상장 | 기업 상장 준비·주식 |
| 이사회 | 주주 경영 견제 | 기업 자금·손익·상장 |
| 기업가치 | 회사 값 | 기업 자금·투자·상장 |
| 거버넌스 | 투명 경영 | 주주총회 안건 |
| 컴플라이언스 | 규제·보안 인증 | 시장 이슈 대응 카드 |
| 리팩토링 | 기술 빚 정리 | AI개발팀 월간 업무 |
| 해커톤 | 집중 개발 대회 | AI개발팀 월간 업무 |
| 시너지 | 함께 얻는 효과 | 시리즈 투자사 카드 |
| 약속 위반 (SLA) | 계약 약속 위반 | 기업계약 카드·갱신 |
| 온콜 | 긴급 대기 | 비서 전략 대화(문구) |

## 검증

- `node --test src/test/js/*.mjs`: **74/74 통과** (기존 71개 + `company-terms.test.mjs` 3개).
- `.gradlew.bat test --tests "com.game.buildingstory.AuditV048RegressionTests" --no-daemon --console=plain`: **10/10 통과** (도움말 문자열·패치노트 버전 등 포함).
- 도움말 구조 검사: 10개 분류·67개 주제, 중복 제목 0·중복 id 0, 기업 낱말 풀이 5주제·51단어. 새 글 51개 문장 수 1~3, 최대 96자, 어려운 말·`→` 없음, 연결 주제 id 51/51 유효.
- 실제 화면(새 QA H2 `build/qa-data/help-terms-r2.mv.db`, 포트 `18090`, `local-game`, 18618·사용자 세이브 미사용): 새 QA 계정으로 첫 이야기 완료 뒤 `/play` iframe 안에서 도움말을 열어 **51개 낱말 검색 51/51** 모두 해당 낱말 풀이 주제가 결과에 나오는지 확인했다. `기업 낱말 풀이` 5개 주제(8/11/14/6/12줄)를 열고, 돈 낱말의 첫 항목 버튼(`월 정산 · 요금제 · 운영중단 보기`)을 눌러 해당 주제로 이동하는 것도 확인했다.
  - 캡처 8장: `terms-1440-dark-money.png`, `terms-1440-dark-users-service.png`, `terms-1440-dark-tech-compute.png`, `terms-1440-dark-org.png`, `terms-1440-dark-invest-ipo.png`(낱말 5주제 모두 1440 다크), `terms-1440-light-tech-compute.png`, `terms-390-dark-tech-compute.png`, `terms-390-light-tech-compute.png`(나머지 조합 1장씩).
  - 1440×900·390×844 모두 문서·모달·본문 가로 넘침 **0px**, 콘솔 오류 0건, 버튼이 본문 다음 줄에 따로 보임을 확인했다.
  - 캡처·검증 후 QA 서버와 헤드리스 Chrome을 즉시 종료했고 `127.0.0.1:18090` 응답 없음을 확인했다.

## 확인하지 못한 것 / 사용자 결정 대기

- **보증금 버그**: 2개월 수리 방치 퇴거 경로(`J/service/SettlementService.java:738-746`)가 `heldDepositAmount`를 정산·반환하지 않는 것은 실제 버그로 확인됐고, 사용자 승인 뒤 별도 수정했다(`docs/reviews/deposit-return-fix.md`). 도움말 `rent-repair`에도 반전세 15일 예고·보증금 반환을 반영했다.
- `rent-repair`의 8채 이상 야경 밝기는 원래 문장으로 되돌렸으나, 0→8채 전환 장면을 이번에 화면으로 재현하지는 않았다.
- 실제 화면 캡처는 새 QA 계정에서 연 기업 낱말 풀이 8장만 확인했다. 63개 기존 주제 전체를 브라우저로 다시 캡처하지는 않았고, 문구·숫자는 코드와 템플릿으로 대조했다.
- 전체 Java 시험은 돌리지 않고 도움말 관련 `AuditV048RegressionTests`만 확인했다.
- 동적 대화·문구에만 나타나는 단어(`전환율`, `해지율`, `온콜`, `GPU`)는 모든 노출 상태를 브라우저로 재현하지 않았다.
