# 제미나이 인계: 주식 뉴스

기준: 2026-12-09. 이 문서는 현재 동작, 이전 수정, 남은 과제를 구분한다. **[전체 점검 보고서](STOCK_NEWS_AUDIT.md)와 [사건 목록 CSV](STOCK_NEWS_EVENT_INVENTORY.csv)는 수정 전 스냅샷**이다. CSV의 발행 상태와 일부 효과 수치를 현재 코드로 해석하면 안 된다. 최신 변경 수치 목록은 [정합성 개선 기록](STOCK_NEWS_ALIGNMENT_CHANGES.md)을 참조한다.

## 1. 유지할 방향

- 모든 기사에 별도 NPC 경영 시스템을 붙이는 것이 목표가 아니다. **시장 심리 기사와 실제 재무·기업 상태를 바꾸는 기사를 구분**하는 것이 목표다.
- 금리·환율·세제 검토처럼 기대를 다루는 기사는 가격 압력만 있어도 된다. 실제 법 시행, 주식 소각, 지분 변경, 비용 지급을 확정 사실처럼 쓰려면 해당 상태도 바뀌어야 한다.
- 구현 범위가 큰 자사주 소각·행동주의 지분 매입·지원금과 세액공제는 신규 발행에서 제외했다. 차입 기사도 앞서 중단했다. 기사 수를 채우려고 다시 넣지 않는다. 기존 세이브 기사·이미 반영된 재무는 삭제하거나 소급 수정하지 않는다.
- 상세에서는 확정 결과, 주가 전망, 남은 반영 횟수/첫 반영일, 실제 재무 효과를 분리한다. 뉴스 계수는 예상 수익률이나 확정 등락폭이 아니다.

## 2. 현재 구현

| 분류 | 대상과 효과 | 발행 |
|---|---|---|
| 시장 | 상장 종목 전체(상장 플레이어 기업 포함)에 공통 가격 계수 × 시장 베타. 일반 기사는 세율·이자·재무를 직접 변경하지 않는다. 경기 전환 기사 자체의 추가 계수는 0이며 별도의 경기 국면 상태가 주가와 NPC 분기 실적에 반영된다. | 21개 정의: 무작위 18개, 국면 기사 3개. 5일 갱신 후 무작위 발행 시도 4% |
| 업종 | 일치하는 업종에만 가격 계수 × 업종 베타. 확정 재무 효과는 해당 업종 NPC의 매출 성장률·매출원가율·영업비용률 중 연결된 항목에 반영한다. 상장 플레이어 기업은 해당 업종의 주가 효과는 받지만 이 NPC 결산 경로는 적용되지 않는다. | 42개 정의: IT 8, 식품 9, 유통 8, 제조 9, 통신 8. 5일 갱신 후 발행 시도 8% |
| NPC 기업 | 가격과 재무 효과는 해당 NPC 종목에만. 수주·장애·오너리스크는 전용 결과가 있다. 상장된 NPC만 무작위 발행 대상이다. | 31개 NPC의 정의 351개 중 신규 발행 가능 227개. 나머지 124개는 호환용(차입 31개, 다른 중단 유형 93개). 5일 갱신 후 발행 시도 3% |
| 상장 플레이어 기업 | 제품·설비 완공·장애·분기 실적 등 실제 사업 사건의 공시가 주식의 기업 뉴스로 복사된다. 복사 자체가 사업 효과를 다시 적용하지 않는다. | 상장 후만 게시. 이벤트 키로 중복 방지. NPC 무작위 기업 기사와 별도 |

위 확률은 하루나 실제 발행률이 아니다. 활동 기사 건수, 사건·유형·업종/종목 쿨다운, 최근 기사 방향으로 발행이 제한된다. 주가는 가격 뉴스 외에 실적, 적정가, 추세, 개별 변동도 함께 반영한다. 종합지수는 뉴스 계수를 직접 받지 않고 편입 종목의 가격을 따라간다.

**대표 사례**

| 기사 | 단기 가격 입력 | 회계 결과 |
|---|---|---|
| 철강 가격 급등 | 제조업 -0.85% × 종목의 업종 베타, 최초 4회 | 확정 분기 NPC 제조업 매출원가율 +0.55%p. 매출 성장률에는 별도 보정 없음 |
| 통신 장애 보상 | 통신업 -0.65% × 종목의 업종 베타, 최초 2회 | 확정 분기 NPC 통신업 영업비용률 +0.40%p. 별도 즉시 잔고 차감이 아니라 결산 비용 |
| 배당 관련 세제 완화 논의 | 상장 종목 전체 +0.70% × 시장 베타, 최초 2회 | 배당세나 지급액을 직접 바꾸지 않음 |
| 제조업 수입 부품 관세 | 관측은 예상 범위 중간값, 후속은 직전 중간값과 확정치의 차이로 가격 압력을 계산 | 확정된 매출원가율 +0.30~+0.70%p를 기사에 명시된 분기에만 적용. 검토로 끝나거나 미시행하면 실제 원가 변화 없음 |

확정된 비용은 해당 분기 전망에도 들어간다. 결산 때 이미 알려진 비용을 별도 악재로 한 번 더 더하지 않고, 직전 전망과 실제 실적의 차이로 실적 충격을 계산한다. 확정 실적은 따로 적정가 산정에 사용한다.

## 3. 발견했고 고친 것

| 이전 문제 | 변경 |
|---|---|
| 자사주·행동주의·세액공제 공시가 실제 주식 수·지분·세금을 바꾸지 않음 | 해당 NPC 신규 발행 중단. 시장 세제·인허가도 통과 기사에서 검토 기사로 수정 |
| 철강·곡물·배송·보상 기사가 실제 비용 대신 매출 성장률을 바꿈 | 기존 업종 기사 19종을 매출원가율 6종, 영업비용률 13종으로 정리. 기존 지정 분기 관세·원가 2종 유지. 비용 전망에 해당 비용과 누적 기업 비용을 함께 반영 |
| 관측과 확정·부인 효과가 같은 봉에 겹침. 일반 업종 후속 가격에 매출 계수를 사용 | 원래 영향의 잔여 횟수를 종료. 일반 업종 후속은 가격 계수 사용, 매출 계수와 분리. 수주·운영 사고·신규 관세 전용 규칙 유지 |
| 발행 직후 아직 반영되지 않은 뉴스가 이미 마감된 봉에 표시됨 | 첫 정규 주가 반영일을 저장하고 첫 반영 봉에 연결. 가격 계수가 없는 공시는 발행일에 표시. 이전 기사의 첫 반영일은 저장 기록이 없으므로 자동 기사는 발행 다음 봉을 기준으로 추정 |
| 종목 상단 ‘현재 반영 중인 뉴스’ 버튼이 열리지 않음 | 동일 뉴스 상세에 연결하고 하단 피드 읽음 표시도 갱신 |
| 분기 손익의 원가·비용 변경을 원문까지 따라가기 어려움 | 최근 4분기 표에 매출원가·영업비용 합계를 나눠 표시. 합계에서 그 항목의 가장 최근 관련 기사로 이동 |
| 사업 실패를 예측하기 어려운 일반 뉴스 | 수주는 전량·축소·결렬, 운영 사고는 사실무근·제한·피해 확대(정상화 후속), 오너리스크는 부인·일반 위반·중대 위반 구분. **중대 위반만** 대표 교체 |

## 4. 남은 문제와 검증 기준

1. **상장 플레이어 기업 배당 공시 누락.** 기업화면의 기존 실적 기사에 배당 결정을 병합하면 주식 피드에 복사한 기존 본문은 갱신하지 않는다. 실제 배당 지급 오류와 별개다. 상장 기업으로 *실적 공시 발행 → 이후 배당 확정 → 주식 피드 원문 확인* 순으로 재현한다. 기존 기사를 동기화하거나 배당 결정 공시를 별도로 둘 때 이벤트 중복과 추가 가격 충격이 생기지 않아야 한다. [배당 병합](../src/main/java/com/game/buildingstory/service/CompanyNewsService.java#L165), [주식 피드 복사](../src/main/java/com/game/buildingstory/service/PlayerCompanyStockNewsBridgeService.java#L37)
2. **업종 뉴스 발행 제한에 다른 분류가 섞임.** 업종 서비스가 최근 기사 조회에서 업종 분류만 추리지 않는다. 동일 업종의 기업/IPO 기사도 업종 10일 제한에 들어갈 수 있으며 다른 분류 원문이 최근 방향 판정에 사용된다. 같은 날짜·업종·방향으로 기업/IPO 기사만 있는 경우와 업종 기사가 있는 경우를 고정 난수로 비교하는 테스트가 먼저다. [후보 조회](../src/main/java/com/game/buildingstory/service/StockIndustryNewsService.java#L105), [제한 검사](../src/main/java/com/game/buildingstory/service/StockIndustryNewsService.java#L151)
3. **조회 범위와 체감 빈도.** 피드 필터는 ‘분류별 최신 20건’이 아니라 ‘전체 최신 20건 중 해당 분류’다. 보관 만료 후에는 오래된 봉의 뉴스도 빠진다. 카테고리별 더보기는 필요성이 확인된 뒤 결정한다. 실제 업종별 월간 기사 수, 같은 유형 반복, 3~5년 플레이의 체감은 아직 측정하지 않았다. [피드 조회](../src/main/java/com/game/buildingstory/service/StockNewsFeedService.java#L24)

## 5. 확인할 코드와 테스트

- 가격 갱신·종합지수 뒤 뉴스 처리: [StockService](../src/main/java/com/game/buildingstory/service/StockService.java#L176). 후속 기사·잔여 효과·첫 반영일: [StockNewsArticle](../src/main/java/com/game/buildingstory/domain/StockNewsArticle.java).
- 기사 정의·전용 결과: [시장](../src/main/java/com/game/buildingstory/service/StockMarketNewsCatalog.java), [업종](../src/main/java/com/game/buildingstory/service/StockIndustryNewsCatalog.java), [NPC 기업](../src/main/java/com/game/buildingstory/service/StockCompanyNewsCatalog.java), [수주·사고 등 후속](../src/main/java/com/game/buildingstory/service/StockCompanyNewsOutcome.java).
- 재무·실적 전망·해당 분기 원가: [ListedCompanyFinancialService](../src/main/java/com/game/buildingstory/service/ListedCompanyFinancialService.java). 차트와 뉴스 연결: [StockChartDataService](../src/main/java/com/game/buildingstory/service/StockChartDataService.java). UI: [뉴스 패널](../src/main/resources/templates/fragments/main-stock-panel.html), [피드 이벤트](../src/main/resources/static/app.js#L925), [차트 상세](../src/main/resources/static/stock-chart.js).
- 직전 전체 Gradle 테스트: **332개 통과, 실패·건너뜀 0**. 변경 전의 업종 기사 수 기대값 실패(40개 기대, 실제 42개)는 수정됐다. 대표 검증: [원가 후속 결과](../src/test/java/com/game/buildingstory/service/StockIndustryCostNewsTests.java), [오너리스크](../src/test/java/com/game/buildingstory/service/StockOwnerRiskResolutionTests.java), [첫 반영 봉](../src/test/java/com/game/buildingstory/service/StockChartDataServiceTests.java), [결산 통합](../src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java).
- 브라우저는 고정 기사를 사용해 1440px·390px에서 상단 칩·읽음 처리·발행/반영 날짜·차트 기사 목록 복귀를 확인했다. 장기 간이 시뮬레이터는 실제 원가·영업비용 결산을 재현하지 않아 해당 기사를 추첨하지 않는다. **332개 통과는 장기 뉴스 밸런스가 검증됐다는 뜻이 아니다.**
- 다음 서버 코드 수정 시 새 패키지 대신 기존 포트·세이브로 로컬 서버를 재시작하고 응답을 확인한다. 이번 인계 문서 작성만으로는 게임 코드·서버·세이브를 바꾸지 않았다.
