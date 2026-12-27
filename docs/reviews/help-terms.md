# 도움말 최신화 · 기업 낱말 풀이

- 작업: 딥시크 (`deepseek/help-terms`, 작업 폴더 `C:/Users/maktt/orca/workspaces/gameproject/help-terms`)
- 기준 커밋: `c4bc038`
- 변경 파일:
  - `src/main/resources/static/help-modal.js` (기존 주제 수정, 중복 주제 통합, `기업 낱말 풀이` 분류 5주제·51단어 추가)
  - `src/main/resources/templates/fragments/main-help-modal.html` (검색 예시에 `기술부채, 유상증자` 추가)
  - `docs/reviews/help-terms/*.png` (실제 화면 캡처 4장)
- 기존 63개 주제를 코드와 하나씩 대조했다. 아래 표는 고친 주제의 전 → 후와 근거다. 변경하지 않은 주제: `screen-terms`, `valuation`, `gov-support`, `titles`, `stocks-order-rules`, `company-first-product`, `company-infra-autonomous`, `company-stages`, `company-product-stats`, `company-capacity-costs`, `catalog-cheongju-sejong`, `catalog-daejeon-busan`, `catalog-incheon-seoul`, `building-overlay`, `shortcuts`, `save-update`(문구가 코드와 맞음), 그리고 지시대로 건드리지 않은 `company-autonomous-org`.

근거 경로 약어: `T=src/main/resources/templates`, `S=src/main/resources/static`, `J=src/main/java/com/game/buildingstory`.

## 고친 주제

| 주제 | 전 → 후 | 근거 |
| --- | --- | --- |
| `tutorial` | '튜토리얼 설정으로 끄기' → 튜토리얼 창 안 체크박스로 자동 열기 끄기 · '다시 보기는 현재 화면' → 사옥 화면은 부동산 안내 | `T/fragments/main-spotlight-tutorial.html:32-41`, `S/spotlight-tutorial.js:3-6,8-94,450-455` |
| `first-day` | 수리요청 처리 평판 +5 → 직접 수리 +5, 비서 자동수리 +3(숙련도 16 이상 +1), 관리직원 자동수리 +3 | `J/service/BuildingTradeService.java:289-298`, `J/service/SecretaryOperationsService.java:480-487`, `J/service/PropertyManagementService.java:207-214` |
| `time-flow` | '직장 업무 창만 시간이 흐름' → 제목 도감·경매 기록·패치노트 창도 시간이 흐름 · 1일 재개발 판정 → 신규 신청 판정 · 15일 월급에 운영중단 시 재가동 때 지급 명시 | `S/app.js:2154-2220,4822-4832,4870-4880`, `S/patch-notes-modal.js:150-161`, `J/service/SettlementService.java:629-691`, `J/service/CompanySettlementService.java:357-404` |
| `fees-cooldown` | 판매 쿨타임만 설명 → 매입 뒤 같은 도시 같은 자리 재구매 쿨타임 추가 | `J/service/BuildingTradeService.java:125-128,159,542-548`, `T/fragments/main-market.html:31,50-52,62` |
| `rent-repair` | 수리 +5 단정 → 직접/자동 구분 · 급인상 즉시 퇴거 → 반전세는 D-15 예고 · 2개월 퇴거에 보호기간·특수임대 예외 · '8채 가장 밝은 야경' → 8채 이상 별도 야경 그림 | `J/service/BuildingTradeService.java:289-298,339-351`, `J/service/SettlementService.java:738-750`, `T/fragments/main-city-panel.html:11-12` |
| `deposit-mode` | 공실이면 자유 전환 → 특화·특수임대·입주 보호·비서 사택 예약이 없는 공실만 전환 | `J/service/BuildingTradeService.java:363-374`, `T/fragments/main-city-panel.html:313,319` |
| `special-lease` | 재계약은 한도와 별개 → 대기 제안(재계약 포함) 2건 이상이면 신규 제안 미룸 · 계약 성사 평판(대기업 32~35·컨설팅 18~22·스타트업 8) 추가 | `J/service/SpecialLeaseService.java:90-104,123-160,448-450,598-599`, `J/domain/SpecialLease.java:165-172` |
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
| `company-org-systems` | 축약 단계명 → 실제 표시명 · 전사 조직관리부터 전략재무팀 필요, 지역/지능형 전략재무 전문성 65/75 추가 · 30% 선납·분납, 슬롯 1~2개·HR 업무량 예약 조건 추가 | `J/domain/CompanyOrganizationSystem.java:9-15`, `J/service/CompanyOrganizationService.java:107-141,235-245,362-390` |
| `company-events` | 기자 인터뷰 효과 뭉뚱그림 → 선택별 수치(+2.5/+0.8, +1.2/+1, +2/+1.5), 주가·경쟁사 3개월 반응 명시 | `J/service/CompanyDepartmentActionService.java:1759-1811`, `J/service/CompanyRivalLines.java:49` |
| `company-settlement` | 법인세를 사옥·거점과 비서로 낮춘다고 씀 → 런던 거점 Lv.2/3과 전략재무 비서만 · 운영중단 시 진행 업무 실패, 개인 유상증자로 재가동하며 밀린 비서 월급 지급 명시 · 비용 목록 보완 | `J/service/CompanySettlementService.java:225-232,357-404,564-581,657-663`, `J/service/CompanyHeadquartersService.java:390-395`, `T/fragments/main-company-panel.html:225,233,238` |
| `company-funding` | 지분 패널티 1~2개 → 20% 아래 3개 추가 · 매출배수 2~6배 → 성숙기 조건 충족 시 7배까지 · 유상증자 운영중단 재가동·밀린 월급 지급 추가 · 배당 0%·만기 미상환 회사채 차단 추가 · 회사채 차환/부분상환 안내 | `J/service/CompanyFinanceService.java:143-147,653-661,727-732,754-759,761-806`, `J/service/CompanySettlementService.java:357-404` |
| `company-ipo-rules` | 공모 후 지분 20% 이상 유지 조건 누락 → 추가 | `J/service/CompanyIpoPolicy.java:22,72-83`, `J/service/CompanyIpoService.java:304-310,423-429` |
| `company-agm` | 75% 압도적 가결 효과 누락 → 브랜드 +2.5·마케팅 +3·더 큰 주가 호재 추가 | `J/service/CompanyDepartmentActionService.java:1089-1108,1246-1265` |
| `hq-main-building` | 완공 건설비 전액 EV 반영 → 60% 반영 · 증축 조건(Lv.4 중견, Lv.5 대기업+MRR 1조 5,000억), 월 유지비, B2B 한도/Pro 목표 추가 | `J/service/CompanyHeadquartersService.java:351-367,506-515,538-543`, `J/domain/CompanyHeadquartersTier.java:17-40,116-129` |
| `hq-overseas-branches` | 대형 부지 차액만 지급 → 차액의 110% · 런던 B2B 단가 → 제거하고 도쿄/싱가포르 Lv.3 계약 한도·런던 법인세 감면으로 수정 · Lv.2/3 조건·공사비·기간·운영비 추가 | `J/domain/CompanyOverseasRegion.java:10-41,125-222`, `J/service/CompanyHeadquartersService.java:351-362,369-395,470-486` |
| `company-rival-race` | 성장 점수 '오른 폭 40점' → 20점 기준 + 1%p당 3점(0~40) · 견제 2%p 넘게 → 이상 · 경쟁사 정보 필드 보완 · 업계 소식(순위 교체·대표 도발·인터뷰 반응) 추가 | `J/service/CompanyAward.java:15-20,38-61`, `J/service/CompanyAwardView.java:88-95`, `J/service/CompanyRivalDynamicsService.java:397-410,431-437,479-511`, `J/service/CompanyRivalInfoView.java:45-77` |
| `hq-rivals-events` | 순위가 바뀌면 무조건 1:1 보고 → 우리 점유율·기술 우위가 3개월 이상 이어질 때 보고, 경쟁사끼리 교체는 소식 · A안 투자 → 투자·환급 | `J/service/CompanyRivalDynamicsService.java:479-511,532-568`, `J/service/CompanyHeadquartersEventCatalog.java:64-65,142-153,168-169,202-203` |
| `catalog-secretaries` | 최대 효과가 Lv.5 기본값만 표시 → 기업 신뢰 95 보너스 포함 최대치(-23%/-23%/+28%/+28%/-53%/-13%)로 수정 | `J/service/CompanySecretaryService.java:78-126,150-168,180-187,252-256`, `J/service/SecretaryCatalog.java:20-25` |
| `display-settings` | 토스트 전체/중요/끄기 → 직접 설정(항목별) 추가 | `T/fragments/workspace-navigation.html:183-195`, `S/game-toasts.js:175-179,219-223,402-410`, `S/toast-types.js:74-99` |

## 중복 정리

- `은행·신용·성장 > 자산 흐름 · 자산 구성 도넛 · 연간 결산 리포트`와 `화면·단축키 > 자산 구성 도넛 차트 · 연간 결산 리포트`가 같은 제목으로 두 번 있었고 내용도 서로 달랐다.
- 두 내용을 `asset-flow` 한 주제(`자산 흐름 · 자산 구성 도넛 · 연간 결산 리포트`)로 합치고 `화면·단축키`의 `annual-report-asset-flow`를 삭제했다. 자산 구성 도넛의 현금·주식·예수금·부채·보증금 구분, 이번 달 투자 손익, 순자산 추이, 예상 수입·지출, 역대 20년 성적표를 모두 코드 기준으로 다시 썼다.
- 그 밖의 중복 제목·중복 id는 0건임을 확인했다.

## 기업 낱말 풀이 (새 분류)

`기업 낱말 풀이` 분류를 `AI 기업` 바로 뒤에 넣고 5개 주제·51개 낱말을 추가했다. 각 줄은 ① 쉬운 뜻, ② 게임에서 달라지는 점, ③ 올리거나 내리는 방법을 코드에서 확인한 만큼만 적고, 자세한 내용은 기존 도움말 주제 이름을 안내한다.

- **돈 낱말(매출·비용·세금)**: 영업이익, 월 반복매출, 법인세, 회사채, 신용등급, 차환, 배당, 운영중단 · 미지급
- **이용자·서비스 낱말**: 점유율, 안정성, 완성도, 보안성, 브랜드, 마케팅효과, 이탈, 갱신, 약속 위반 (SLA), 전환율, 해지율
- **기술·연산 낱말**: 기술부채, 벤치마크, 추론, 인프라, 클라우드, 연산망, 가동률, 병목, 연산효율, 파이프라인, 리팩토링, 해커톤, GPU, 온콜
- **조직 낱말**: 슬롯, 업무량, 숙련, 신뢰도, 거버넌스, 컴플라이언스
- **투자·상장 낱말**: 기업가치, 유상증자, 지분, 시리즈 A·B, 공모, 상장(IPO), 이사회, 자사주 매입·소각, 구주 블록딜, 거점, 시너지, 부채비율

후보 중 **SLA**는 화면에 그대로 나오지 않고(`약속 위반`으로 표시), **전용망**은 기업 화면이 아니라 주식 종목 설명에만 나와서 제외했다. 대신 화면에 실제로 나오는 `약속 위반 (SLA)` 항목으로 SLA 검색도 되게 했다. `GPU`, `온콜`, `전환율`, `해지율`처럼 문구에만 나오고 별도 수치가 없는 말은 "문구 전용"임을 분명히 적었다.

근거는 `javadoc`·UI 템플릿과 다음 코드다: `T/fragments/main-company-panel.html`, `T/fragments/main-company-reporting.html`, `T/fragments/main-stock-panel.html`, `T/fragments/main-info-grid.html`; `J/service/CompanySettlementService.java`, `J/service/CompanyFinanceService.java`, `J/service/CompanyMarketService.java`, `J/service/CompanyAward.java`, `J/service/CompanySecretaryService.java`, `J/service/CompanyDepartmentActionService.java`, `J/service/CompanyWorkforceService.java`, `J/service/CompanyInfrastructureService.java`, `J/service/CompanyIpoPolicy.java`, `J/service/CompanyIpoService.java`, `J/service/CompanyHeadquartersService.java`, `J/domain/CompanyGrowthStage.java`, `J/domain/CompanyCloudPlan.java`, `J/domain/CompanyComputeTier.java`, `J/domain/PersonalCreditGrade.java`.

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

- `node --test src/test/js/*.mjs`: **71/71 통과**.
- `.\gradlew.bat test --tests "com.game.buildingstory.AuditV048RegressionTests" --no-daemon --console=plain`: **10/10 통과** (도움말 문자열·패치노트 버전 등 포함).
- 도움말 구조 검사: 10개 분류·67개 주제, 중복 제목 0·중복 id 0, 기업 낱말 풀이 5주제·51단어.
- 실제 화면(새 QA H2 `build/qa-data/help-terms.mv.db`, 포트 `18090`, `local-game` 프로필, 18618·사용자 세이브 미사용): 새 QA 계정으로 첫 이야기 완료 뒤 `/play` iframe 안에서 도움말을 열어 검색 `기술부채` 결과에 `기업 낱말 풀이 > 기술·연산 낱말`이 나오는지 확인하고, `기업 낱말 풀이` → `기술·연산 낱말`을 캡처했다.
  - 1440×900 다크/라이트, 390×844 다크/라이트: 문서·모달·본문 가로 넘침 **0px**, 콘솔 오류 0건, 글자 잘림 없음.
  - 캡처: `docs/reviews/help-terms/help-1440-dark.png`, `help-1440-light.png`, `help-390-dark.png`, `help-390-light.png`.
  - 캡처·검증 후 QA 서버와 헤드리스 Chrome을 즉시 종료했고 `127.0.0.1:18090` 응답 없음을 확인했다.

## 확인하지 못한 것 / 코드 확인 필요

- 도움말 문구는 63개 기존 주제를 코드·템플릿·문자열 기준으로 대조했고, 일부는 기존 검수 문서가 아니라 현재 코드를 근거로 삼았다. 실제 화면 캡처는 새 QA 계정의 도시 화면에서 연 도움말의 `기술·연산 낱말` 주제만 확인했다. 다른 66개 주제의 브라우저 배치·검색은 코드와 렌더러 구조로 확인했지만 화면별 캡처는 하지 않았다.
- `rent-repair`의 8채 이상 야경 밝기, 효과음·장면 체감은 이번에 화면으로 확인하지 않았다.
- **코드 확인 필요(도움말에는 정상 절차대로 둠)**: 2개월 수리 방치 퇴거 경로(`J/service/SettlementService.java:738-746`)는 `moveOut()`을 바로 불러 `heldDepositAmount`를 정산·반환하지 않는 것으로 보인다. 일반 퇴거·매각 경로의 보증금 D-0 정산 설명과 다르므로, 실제 버그인지 별도 확인이 필요하다.
- 동적 대화·문구에만 나타나는 단어(`전환율`, `해지율`, `온콜`, `GPU`)는 해당 문구가 노출되는 모든 게임 상태를 브라우저로 재현하지 않았다.
