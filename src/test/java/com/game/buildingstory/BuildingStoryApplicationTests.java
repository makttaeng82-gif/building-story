package com.game.buildingstory;

import com.game.buildingstory.desktop.LocalGameUpdater;
import com.game.buildingstory.domain.AuctionBidder;
import com.game.buildingstory.domain.AuctionEvent;
import com.game.buildingstory.domain.AuctionStatus;
import com.game.buildingstory.domain.BuildingOffer;
import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerAchievementState;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SecretaryTenantEvent;
import com.game.buildingstory.domain.SecretaryTenantEventStatus;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.domain.StockMarketRegimeState;
import com.game.buildingstory.domain.ValuationStatus;
import com.game.buildingstory.repo.AuctionBidderRepository;
import com.game.buildingstory.repo.AuctionEventRepository;
import com.game.buildingstory.repo.BuildingOfferRepository;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.StockMarketRegimeStateRepository;
import com.game.buildingstory.repo.StockMarketIndexHistoryRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.CompanyActivityRepository;
import com.game.buildingstory.repo.CompanyEventChainRepository;
import com.game.buildingstory.repo.CompanyMilestoneRepository;
import com.game.buildingstory.repo.PlayerProductStateRepository;
import com.game.buildingstory.repo.PlayerTitleRepository;
import com.game.buildingstory.repo.PlayerAchievementStateRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedGiftItemRepository;
import com.game.buildingstory.repo.SecretaryTenantEventRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.LoanService;
import com.game.buildingstory.service.AuctionService;
import com.game.buildingstory.service.BuildingDeal;
import com.game.buildingstory.service.ListedCompanyFinancialService;
import com.game.buildingstory.service.ListedCompanyValuationService;
import com.game.buildingstory.service.BuildingTradeService;
import com.game.buildingstory.service.QaService;
import com.game.buildingstory.service.SecretaryCatalog;
import com.game.buildingstory.service.SecretaryOperationsService;
import com.game.buildingstory.service.SettlementService;
import com.game.buildingstory.service.SpecialLeaseService;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.service.StockCompanyNewsService;
import com.game.buildingstory.service.StockIndustryNewsService;
import com.game.buildingstory.service.StockLiquidityService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockMarketNewsService;
import com.game.buildingstory.service.StockMarketRegime;
import com.game.buildingstory.service.StockMarketRegimeService;
import com.game.buildingstory.repo.OwnedLuxuryItemRepository;
import com.game.buildingstory.web.SessionKeys;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:building-story-test;DB_CLOSE_DELAY=-1",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class BuildingStoryApplicationTests {
	/*
	 * 통합 테스트 모음이다.
	 *
	 * 실제 Spring Bean과 H2 인메모리 DB를 띄워 서비스, 엔티티, Repository가 함께 동작하는지 검증한다.
	 * 이 프로젝트는 게임 규칙이 여러 서비스와 엔티티에 걸쳐 있으므로 단위 테스트만으로는
	 * "하루 진행 후 DB 상태가 맞는지"를 확인하기 어렵다. 그래서 주요 회귀는 여기서 실제 흐름으로 검증한다.
	 */

	@Autowired
	private GameService gameService;

	@Autowired
	private BuildingTradeService buildingTradeService;

	@Autowired
	private SpecialLeaseService specialLeaseService;

	@Autowired
	private SettlementService settlementService;

	@Autowired
	private QaService qaService;

	@Autowired
	private SecretaryOperationsService secretaryOperationsService;

	@Autowired
	private StockService stockService;
	@Autowired
	private com.game.buildingstory.repo.NpcCompanyListingRepository npcCompanyListingRepository;
	@Autowired private com.game.buildingstory.service.StockChartDataService stockChartDataService;
	@Autowired private com.game.buildingstory.service.CompanyFinanceService companyFinanceService;
	@Autowired private com.game.buildingstory.service.CompanyNewsService companyNewsService;
	@Autowired private com.game.buildingstory.repo.CompanyQuarterlyReportRepository companyQuarterlyReportRepository;

	@Autowired
	private StockLiquidityService stockLiquidityService;

	@Autowired
	private StockLimitOrderService stockLimitOrderService;
	@Autowired
	private StockLimitOrderRepository stockLimitOrderRepository;
	@Autowired
	private com.game.buildingstory.service.TitleService titleService;

	@Autowired
	private StockLiquidityStateRepository stockLiquidityStateRepository;

	@Autowired
	private LoanService loanService;

	@Autowired
	private ListedCompanyFinancialService listedCompanyFinancialService;

	@Autowired
	private PlayerRepository playerRepository;
	@Autowired
	private PlayerTitleRepository playerTitleRepository;
	@Autowired
	private CompanyActivityRepository companyActivityRepository;
	@Autowired
	private com.game.buildingstory.service.CompanyActivityService companyActivityService;
	@Autowired
	private CompanyEventChainRepository companyEventChainRepository;
	@Autowired
	private com.game.buildingstory.service.CompanyEventChainService companyEventChainService;
	@Autowired
	private com.game.buildingstory.service.CompanyEventChainCatalog companyEventChainCatalog;
	@Autowired
	private com.game.buildingstory.service.CompanySpecialEventService companySpecialEventService;
	@Autowired
	private CompanyMilestoneRepository companyMilestoneRepository;
	@Autowired
	private com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService;
	@Autowired
	private com.game.buildingstory.service.CompanyBrandCatalog companyBrandCatalog;
	@Autowired
	private com.game.buildingstory.service.CompanyProductCatalog companyProductCatalog;
	@Autowired
	private PlayerProductStateRepository playerProductStateRepository;
	@Autowired
	private com.game.buildingstory.service.ProductLifecycleService productLifecycleService;

	@Autowired
	private PlayerAchievementStateRepository playerAchievementStates;

	@Autowired
	private OwnedSecretaryRepository ownedSecretaryRepository;

	@Autowired
	private OwnedBuildingRepository ownedBuildingRepository;

	@Autowired
	private OwnedPropertyManagerRepository ownedPropertyManagerRepository;

	@Autowired
	private MonthlyRecordRepository monthlyRecordRepository;

	@Autowired
	private OwnedLuxuryItemRepository ownedLuxuryItemRepository;

	@Autowired
	private OwnedGiftItemRepository ownedGiftItemRepository;

	@Autowired
	private AuctionBidderRepository auctionBidderRepository;

	@Autowired
	private AuctionService auctionService;

	@Autowired
	private AuctionEventRepository auctionEventRepository;

	@Autowired
	private GameEventRepository gameEventRepository;

	@Autowired
	private StockPriceHistoryRepository stockPriceHistoryRepository;

	@Autowired
	private OwnedStockRepository ownedStockRepository;

	@Autowired
	private StockTradeHistoryRepository stockTradeHistoryRepository;

	@Autowired
	private BuildingOfferRepository buildingOfferRepository;

	@Autowired
	private LoanRepository loanRepository;

	@Autowired
	private ListedCompanyRepository listedCompanyRepository;

	@Autowired
	private ListedCompanyQuarterlyReportRepository listedCompanyQuarterlyReportRepository;

	@Autowired
	private ListedCompanyValuationSnapshotRepository listedCompanyValuationSnapshotRepository;

	@Autowired
	private StockMarketRegimeStateRepository stockMarketRegimeStateRepository;

	@Autowired
	private StockMarketIndexHistoryRepository stockMarketIndexHistoryRepository;

	@Autowired
	private StockNewsArticleRepository stockNewsArticleRepository;

	@Autowired
	private StockIndustryNewsService stockIndustryNewsService;

	@Autowired
	private StockCompanyNewsService stockCompanyNewsService;

	@Autowired
	private StockMarketNewsService stockMarketNewsService;

	@Autowired
	private StockMarketRegimeService stockMarketRegimeService;

	@Autowired
	private ListedCompanyValuationService listedCompanyValuationService;

	@Autowired
	private SecretaryTenantEventRepository secretaryTenantEventRepository;

	@Autowired
	private SecretaryCatalog secretaryCatalog;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@BeforeEach
	void cleanDatabase() {
		// 테스트는 실행 순서에 의존하면 안 된다. 각 테스트 전에 모든 테이블을 비워 독립성을 보장한다.
		// 자식 테이블을 먼저 지우는 이유는 JPA 외래키 제약 때문에 부모 Player를 먼저 삭제할 수 없기 때문이다.
		monthlyRecordRepository.deleteAll();
		auctionBidderRepository.deleteAll();
		auctionEventRepository.deleteAll();
		gameEventRepository.deleteAll();
		buildingOfferRepository.deleteAll();
		secretaryTenantEventRepository.deleteAll();
		ownedGiftItemRepository.deleteAll();
		ownedLuxuryItemRepository.deleteAll();
		loanRepository.deleteAll();
		ownedBuildingRepository.deleteAll();
		ownedSecretaryRepository.deleteAll();
		ownedPropertyManagerRepository.deleteAll();
		stockTradeHistoryRepository.deleteAll();
		stockPriceHistoryRepository.deleteAll();
		stockMarketIndexHistoryRepository.deleteAll();
		stockNewsArticleRepository.deleteAll();
		ownedStockRepository.deleteAll();
		listedCompanyValuationSnapshotRepository.deleteAll();
		listedCompanyQuarterlyReportRepository.deleteAll();
		listedCompanyRepository.deleteAll();
		stockMarketRegimeStateRepository.deleteAll();
		playerTitleRepository.deleteAll();
		companyActivityRepository.deleteAll();
		companyEventChainRepository.deleteAll();
		companyMilestoneRepository.deleteAll();
		playerProductStateRepository.deleteAll();
		playerRepository.deleteAll();
	}

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void cityShowsPurchaseAndRepaymentPreviews() throws Exception {
		Player player = playerRepository.save(new Player("purchase-repayment-preview-test", "hash"));
		gameService.completeStory(player.getId());
		player.setReputationForTest(10_000);
		player.addCash(48_000_000L);
		ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", "대출 미리보기 담보", "대출 미리보기 담보 건물", 1_000_000_000L, 1_000_000_000L, 0L, 0));
		buildingOfferRepository.save(new BuildingOffer(
				player, "청주", 1, "원룸", "매입 미리보기 원룸", 30_000_000L, 200_000L, 4, ValuationStatus.FAIR));
		buildingOfferRepository.save(new BuildingOffer(
				player, "청주", 2, "오피스텔", "부족액 미리보기 오피스텔", 100_000_000L, 600_000L, 4, ValuationStatus.FAIR));
		buildingOfferRepository.save(new BuildingOffer(
				player, "청주", 3, "상가", "대출 현금 부족 미리보기 상가", 500_000_000L, 100_000L, 4, ValuationStatus.FAIR));
		loanRepository.save(new Loan(player, 18_000_000L));
		loanRepository.save(new Loan(player, 100_000_000L));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(html).contains(
				"월 예상 순임대수익", "대출 월 이자", "대출 구매 후 월 현금흐름", "순임대수익률",
				"현금 구매 후 잔액", "대출 구매 후 잔액", "상환 후 현금 잔액", "상환 부족액", "월 이자 절감",
				"입주 전 임대수익 0원");
		assertThat(html).contains("13만 5,000원", "9만 6,000원", "3만 9,000원", "5.3%");
		assertThat(html).contains("6,200만원", "2,000만원", "40만원",
				"부족 2,150만원", "부족 4억 1,343만 7,500원");
	}

	@Test
	@Transactional
	void cashPurchaseAtExactCostShowsZeroBalanceAndSucceeds() throws Exception {
		Player player = playerRepository.save(new Player("exact-cash-purchase-test", "hash"));
		player.setReputationForTest(1_000);
		BuildingOffer offer = buildingOfferRepository.save(new BuildingOffer(
				player, "청주", 1, "원룸", "정확 금액 구매 원룸", 30_000_000L, 200_000L, 4, ValuationStatus.FAIR));
		player.addCash(offer.cashForPurchase() - player.getCash());
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String marketHtml = mockMvc.perform(get("/market/current").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		var cashButton = java.util.regex.Pattern.compile("<button type=\"submit\"([^>]*)>현금구매</button>")
				.matcher(marketHtml);

		assertThat(marketHtml).contains("3,000만원", "45만원", "현금 구매 후 잔액", "0원");
		assertThat(cashButton.find()).isTrue();
		assertThat(cashButton.group(1)).doesNotContain("disabled");
		var bought = gameService.buyOffer(player.getId(), offer.getId(), false);
		assertThat(bought.message()).isEqualTo("현금구매 완료");
		assertThat(bought.deal().cityCount()).isEqualTo(1);
		assertThat(bought.deal().loanAmount()).isZero();
		assertThat(player.getCash()).isZero();
	}

	@Test
	@Transactional
	void loanPurchaseIsRejectedWhenAvailableLimitIsInsufficient() {
		Player player = playerRepository.save(new Player("loan-limit-server-test", "hash"));
		player.setReputationForTest(1_000);
		player.addCash(10_000_000L);
		BuildingOffer offer = buildingOfferRepository.save(new BuildingOffer(
				player, "청주", 1, "원룸", "한도 검증 원룸", 30_000_000L, 200_000L, 4, ValuationStatus.FAIR));
		long cashBefore = player.getCash();

		assertThat(gameService.availableLoanLimit(player)).isZero();
		assertThat(gameService.buyOffer(player.getId(), offer.getId(), true).message()).isEqualTo("대출 한도 부족");
		assertThat(player.getCash()).isEqualTo(cashBefore);
		assertThat(loanRepository.findByPlayer(player)).isEmpty();
		assertThat(ownedBuildingRepository.countByPlayer(player)).isZero();
	}

	@Test
	@Transactional
	void loanRepaymentAtExactCashBalanceSucceeds() {
		Player player = playerRepository.save(new Player("exact-loan-repayment-test", "hash"));
		long loanPrincipal = 24_000_000L;
		player.addCash(loanPrincipal);
		Loan loan = loanRepository.save(new Loan(player, loanPrincipal));

		assertThat(gameService.repayLoan(player.getId(), loan.getId())).isEqualTo("대출상환 완료");
		assertThat(player.getCash()).isZero();
		assertThat(loanRepository.findByPlayer(player)).isEmpty();
	}

	@Test
	@Transactional
	void mainCityAndStockViewsRenderWithWonAccountAndMarketIndex() throws Exception {
		Player player = playerRepository.save(new Player("main-render-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		stockIndustryNewsService.publish(player, "it-public-cloud", 0);
		companyActivityRepository.save(new com.game.buildingstory.domain.CompanyActivity(
				player, "bytecore", "실적", "분기 실적 발표",
				"1년 1분기 · 매출 4,613,088,536,157원 · 영업이익 580,000,000원 · 순이익 -98,250,000원"
						+ " · 예상 대비 -2.5% / 다음 분기 가이던스 매출 4,701,000,000,000원 · 순이익 215,000,000원",
				player.getElapsedDays()));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String cityHtml = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(cityHtml).contains(
				"data-city-theme-option=\"light\"", "data-city-theme-option=\"dark\"",
				"추가 대출 가능액", "남은 원금", "월 이자", "data-loan-help-open",
				"호감도 경험치 +", "name=\"multiplier\" value=\"1000\"",
				"보호 D-45 (입주 보호)", "도움말 → 초보자 가이드").doesNotContain("보호 D-60", "입주 보호 60일");
		String stockHtml = mockMvc.perform(get("/main").param("view", "stocks").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(stockHtml).contains(
				"1년 1월 1일",
				"data-stock-market-overview", "상승 / 하락 / 보합", "최근 시장 소식",
				"stock-portfolio-toggle", "포트폴리오", "stock-brand-mark", "company-product-chips", "company-activity-summary", "기업 정보", "data-company-activity-open", "company-activity-dialog", "data-market-buy-limit",
				"3조원", "실적 발표 D-", "적정가", "시가총액", "내 지분", "경기 지표", "data-stock-filter=\"signal\"",
				"기업 개요", "한도윤", "최근 4분기", "재무·가치평가", "PER", "PBR",
				"배당성향", "최근 주당배당", "예상 주당배당", "내 예상배당금", "stock-news-new", "NEW",
				"주가 갱신", "stock-update-status", "공공 클라우드 전환 예산 확정",
				"정부가 공공 정보시스템의 클라우드 전환 예산을 확정했다.",
				"stock-news-certainty-pill", "수수료 0.3%", "stock-limit-count",
				"data-stock-chart", "data-chart-period=\"18\"", "data-chart-period=\"all\"",
				"data-chart-toggle=\"events\"", "data-chart-toggle=\"fair\"",
				"data-chart-toggle=\"index\"", "data-chart-toggle=\"average\"",
				"data-chart-inspector", "data-factor-text", "data-month-index=\"0\"");
		assertThat(stockHtml).contains("data-stock-theme-option=\"light\"", "data-stock-theme-option=\"dark\"");
		assertThat(stockHtml).contains("data-stock-chart-region", "data-chart-overlay-fit", "data-stock-chart-detach");
		assertThat(stockHtml).contains("company-earnings-values", "company-earnings-outlook", "순이익 예상 대비",
				"4조6130억원", "5억8000만원", "-9825만원", "4조7010억원", "-2.5%")
				.doesNotContain("4,613,088,536,157원");
		assertThat(stockHtml.indexOf("data-chart-period=\"all\"")).isLessThan(stockHtml.indexOf("data-stock-chart-detach"));
		assertThat(stockHtml).contains("stock-quote-facts", "stock-quarter-latest",
				"aria-controls=\"stock-dividend-dialog\"", "data-stock-dividend-dialog", "stock-dividend-history-body")
				.doesNotContain("stock-company-metrics", "stock-financial-summary", "<details class=\"stock-dividend-history\"");
		assertThat(stockHtml).contains("name=\"targetPrice\" min=\"1\" step=\"1\"",
				"예수금과 주식은 미리 묶이지 않으며");
		assertThat(stockHtml).contains("data-stock-sort", "data-stock-volatility", "data-stock-dividend",
				"data-order-one", "data-stock-order-quantity", "예수금 입금", "data-market-buy-limit=\"0\"");
		assertThat(stockHtml).containsOnlyOnce("class=\"stock-candle-chart\"");
		assertThat(stockHtml).containsOnlyOnce("data-stock-order-context");
		var selectedQuote = gameService.selectedStockQuote(player, "bytecore");
		var selectedCompany = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		int surprise = listedCompanyQuarterlyReportRepository
				.findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(selectedCompany).orElseThrow()
				.getEarningsSurpriseBasisPoints();
		assertThat(selectedQuote.earningsSurpriseDirection())
				.isEqualTo(surprise > 0 ? "up" : surprise < 0 ? "down" : "flat");

		String selectedStockHtml = mockMvc.perform(get("/main")
					.param("view", "stocks")
					.param("stockKey", "neonsoft")
					.session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(selectedStockHtml).contains(
				"data-selected-stock-key=\"neonsoft\"",
				"data-stock-detail=\"neonsoft\"",
				"action=\"/stocks/neonsoft/buy\"");
		assertThat(selectedStockHtml).doesNotContain("data-stock-detail=\"bytecore\"");
		mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(status().isOk());
		mockMvc.perform(get("/main").param("view", "stocks").session(session)).andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("data-selected-stock-key=\"neonsoft\"")));

		var failure = mockMvc.perform(post("/stocks/neonsoft/sell").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		assertThat(failure.getFlashMap().containsKey("notice")).isFalse();
		String afterFailure = mockMvc.perform(get("/main").param("view", "stocks")
						.flashAttrs(failure.getFlashMap()).session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(afterFailure).contains("data-fresh-stock-error=\"true\"", "보유 수량 부족", "설정");
		String afterReload = mockMvc.perform(get("/main").param("view", "stocks").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(afterReload).contains("보유 수량 부족").doesNotContain("data-fresh-stock-error");
		var firstShare = gameService.selectedStockQuote(player, "neonsoft").oneShareBuyPrice();
		long firstShareCost = firstShare + (long) Math.ceil(firstShare * 0.003);
		player.addCash(firstShareCost);
		mockMvc.perform(post("/stocks/account/deposit").param("stockKey", "neonsoft")
						.param("amount", Long.toString(firstShareCost)).session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.buyLimit").value("1"));
		mockMvc.perform(post("/stocks/account/withdraw").param("stockKey", "neonsoft")
						.param("amount", "1").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.buyLimit").value("0"));
		mockMvc.perform(post("/stocks/account/deposit").param("stockKey", "neonsoft")
						.param("amount", "1").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.buyLimit").value("1"));
		var success = mockMvc.perform(post("/stocks/neonsoft/buy").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		assertThat(success.getFlashMap().get("notice")).isEqualTo("네온소프트 1주 매수");
		assertThat(session.getAttribute("stockActionError")).isNull();
	}

	@Test
	@Transactional
	void detachedStockChartIsReadOnlyAndRefreshesWhenMarketDayChanges() throws Exception {
		Player player = playerRepository.save(new Player("detached-chart-test", "hash"));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore").session(session))
				.andExpect(status().isNotFound());
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		int marketDay = gameService.lastStockMarketUpdateDay(player);
		String revision = gameService.stockChartRevision(player, "bytecore");

		String original = mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(original).contains("data-stock-detail=\"bytecore\"", "data-market-day=\"" + marketDay + "\"",
				"data-chart-revision=\"" + revision + "\"",
				"data-stock-chart-return", "stock-chart-window.js", "class=\"stock-candle-chart\"")
				.doesNotContain("/app.js", "action=\"/pause/toggle\"", "action=\"/stocks/bytecore/buy\"");
		assertThat(gameService.lastStockMarketUpdateDay(player)).isEqualTo(marketDay);
		mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore")
						.param("knownMarketDay", Integer.toString(marketDay)).param("knownRevision", revision).session(session))
				.andExpect(status().isNoContent());
		var latest = stockPriceHistoryRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, "bytecore")
				.orElseThrow();
		long tradedPrice = latest.getClosePrice() + 100;
		latest.applyTradePrice(tradedPrice);
		stockPriceHistoryRepository.flush();
		String sameDay = mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore")
						.param("knownMarketDay", Integer.toString(marketDay)).param("knownRevision", revision).session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		assertThat(sameDay).contains("data-market-day=\"" + marketDay + "\"", "data-close=\"" + tradedPrice + "\"")
				.doesNotContain("data-chart-revision=\"" + revision + "\"");
		mockMvc.perform(get("/stocks/chart-window").param("stockKey", "invalid").session(session))
				.andExpect(status().isNotFound());

		for (int i = 0; i < 5; i++) player.advanceDay();
		stockService.processPriceUpdates(player);
		int refreshedMarketDay = gameService.lastStockMarketUpdateDay(player);
		assertThat(refreshedMarketDay).isGreaterThan(marketDay);
		String refreshed = mockMvc.perform(get("/stocks/chart-window").param("stockKey", "bytecore")
						.param("knownMarketDay", Integer.toString(marketDay)).session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		assertThat(refreshed).contains("data-market-day=\"" + refreshedMarketDay + "\"",
				"data-elapsed-days=\"" + refreshedMarketDay + "\"");
	}

	@Autowired
	private com.game.buildingstory.repo.PlayerCompanyRepository workspaceCompanyRepository;

	@Autowired
	private com.game.buildingstory.repo.CompanyListingRepository companyListingRepository;
	@Test
	@Transactional
	void chartNewsDetailCanReadOwnedArticleOutsideLatestFeed() throws Exception {
		Player owner = playerRepository.save(new Player("chart-news-owner", "hash"));
		Player other = playerRepository.save(new Player("chart-news-other", "hash"));
		owner.unlockStockContent();
		other.unlockStockContent();
		long archivedId = 0L;
		for (int i = 0; i < 21; i++) {
			var article = stockNewsArticleRepository.save(new com.game.buildingstory.domain.StockNewsArticle(
					owner, "chart-news-" + i, "chart", "IT", "bytecore", "ByteCore",
					com.game.buildingstory.service.StockNewsDirection.NEUTRAL, "Test Desk", "Headline " + i,
					"Article body " + i, "Second paragraph", 0, 0));
			if (i == 0) archivedId = article.getId();
		}
		var remainingId = archivedId;
		assertThat(stockService.newsArticles(owner)).noneMatch(article -> article.id() == remainingId);

		MockHttpSession ownerSession = new MockHttpSession();
		ownerSession.setAttribute(SessionKeys.PLAYER_ID, owner.getId());
		MockHttpSession otherSession = new MockHttpSession();
		otherSession.setAttribute(SessionKeys.PLAYER_ID, other.getId());
		mockMvc.perform(get("/stocks/news/{id}", archivedId)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/stocks/news/{id}", archivedId).session(otherSession)).andExpect(status().isNotFound());
		mockMvc.perform(get("/stocks/news/{id}", archivedId).session(ownerSession)).andExpect(status().isOk())
				.andExpect(jsonPath("$.firstParagraph").value("Article body 0"))
				.andExpect(jsonPath("$.unread").value(true));
		stockNewsArticleRepository.deleteById(archivedId);
		mockMvc.perform(get("/stocks/news/{id}", archivedId).session(ownerSession)).andExpect(status().isNotFound());
	}

	@Autowired
	private com.game.buildingstory.repo.CompanyDepartmentRepository workspaceDepartmentRepository;

	@Test
	@Transactional
	void stockFinancingOutcomePersistsAndRendersInArticleAndFeed() throws Exception {
		Player player = playerRepository.save(new Player("stock-financing-article", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var retiredDefinition = new com.game.buildingstory.service.StockCompanyNewsCatalog(
				new com.game.buildingstory.service.StockCatalog()).all().stream()
				.filter(definition -> definition.key().equals("bytecore-finance")).findFirst().orElseThrow();
		var original = stockNewsArticleRepository.save(new com.game.buildingstory.domain.StockNewsArticle(player,
				retiredDefinition, retiredDefinition.variants().getFirst(), player.getElapsedDays() + 5));
		var article = stockNewsArticleRepository.saveAndFlush(
				com.game.buildingstory.domain.StockNewsArticle.companyOutcomeFollowUp(player, original,
						com.game.buildingstory.service.StockCompanyNewsOutcome.FINANCING_SECURED, -50));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(get("/stocks/news/{id}", article.getId()).session(session)).andExpect(status().isOk())
				.andExpect(jsonPath("$.resultText").value("자금 조달 확정"))
				.andExpect(jsonPath("$.priceWindowText").value("다음 봉에 반영"))
				.andExpect(jsonPath("$.financialEffectText").value(org.hamcrest.Matchers.containsString("현금 +3.95%")));
		String feed = mockMvc.perform(get("/main").param("view", "stocks").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(feed).contains("자금 조달 확정", "신규 차입금의 분기 1%");
	}

	@Test
	@Transactional
	void companyHiringFailureStaysInTheDepartmentInsteadOfAToast() throws Exception {
		Player player = playerRepository.save(new Player("hiring-feedback-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockCompanyContent();
		var company = new com.game.buildingstory.domain.PlayerCompany(player, "채용 검증", "테스트 AI", 0, 0, 10_000_000, 1);
		company.completeFoundingHire();
		company.startCommercialization();
		for (int month = 0; month < 4; month++) company.advanceCommercializationMonth(0);
		company.launchFirstProduct();
		workspaceCompanyRepository.save(company);
		var departmentType = com.game.buildingstory.domain.CompanyDepartmentType.AI_DEVELOPMENT;
		var department = new com.game.buildingstory.domain.CompanyDepartment(company, departmentType);
		department.assignFoundingWorkforce(8);
		workspaceDepartmentRepository.save(department);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		var failure = mockMvc.perform(post("/companies/workforce/hire").param("departmentType", departmentType.name())
						.param("count", "1").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		assertThat(failure.getFlashMap().containsKey("notice")).isFalse();
		String html = mockMvc.perform(get("/main").param("view", "company").flashAttrs(failure.getFlashMap()).session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-fresh-hire-error=\"true\"", "부서 승인 정원이 부족함");
	}

	@ParameterizedTest
	@ValueSource(longs = {0, 5_000_000, 50_000_000})
	@Transactional
	void salePreviewAndSaleUseCashThenKeepTheUnpaidMortgage(long availableCash) throws Exception {
		Player player = playerRepository.save(new Player("sale-shortfall-test", "hash"));
		gameService.completeStory(player.getId());
		player.spendCash(player.getCash());
		player.addCash(availableCash);
		var building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", "테스트", "정산 부족 건물", 100_000_000L, 90_000_000L, 500_000L, 0));
		Loan loan = loanRepository.save(new Loan(player, building, 110_000_000L));
		loan.advanceMonth();
		loan.recordDelinquency();
		building.holdDeposit(15_000_000L);
		player.advanceDay();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		var preview = gameService.buildingSalePreview(player, building.getId()).orElseThrow();
		assertThat(preview.sellable()).isTrue();
		assertThat(preview.estimates()).allSatisfy(estimate -> {
			long shortage = 125_000_000L - (estimate.price() - estimate.fee());
			assertThat(estimate.payout()).isZero();
			assertThat(estimate.cashContribution()).isEqualTo(Math.min(availableCash, shortage));
			assertThat(estimate.remainingPrincipal()).isEqualTo(Math.max(0L, shortage - availableCash));
			assertThat(estimate.uncoveredCostsLoan()).isZero();
		});

		String route = "/buildings/" + building.getId();
		String html = mockMvc.perform(get(route + "/sale-preview").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("평가율별 정산").doesNotContain("판매 불가", "disabled=\"disabled\"");
		if (availableCash < 50_000_000) assertThat(html).contains("남는 대출");
		var sold = mockMvc.perform(post(route + "/sell").session(session)).andExpect(status().is3xxRedirection())
				.andReturn();
		String notice = String.valueOf(sold.getFlashMap().get("notice"));
		var estimate = preview.estimates().stream()
				.filter(row -> notice.startsWith("건물 판매 완료 · " + row.label() + " ·")).findFirst().orElseThrow();
		ownedBuildingRepository.flush();
		assertThat(player.getCash()).isEqualTo(availableCash - estimate.cashContribution());
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		if (estimate.remainingDebt() == 0) {
			assertThat(loanRepository.findById(loan.getId())).isEmpty();
		} else {
			Loan remaining = loanRepository.findById(loan.getId()).orElseThrow();
			assertThat(remaining.getBuilding()).isNull();
			assertThat(remaining.getSoldBuildingName()).isEqualTo("정산 부족 건물");
			assertThat(remaining.getPrincipal()).isEqualTo(estimate.remainingDebt());
			assertThat(remaining.getMonthlyPayment()).isEqualTo((estimate.remainingDebt() + 249) / 250);
			assertThat(remaining.getOriginalPrincipal()).isEqualTo(110_000_000L);
			assertThat(remaining.getRemainingMonths()).isEqualTo(23);
			assertThat(remaining.getDelinquentMonths()).isEqualTo(1);
		}
	}

	@Test
	@Transactional
	void finishedBuildingDealsCarryTheSceneAndRejectedOnesDoNot() throws Exception {
		Player player = playerRepository.save(new Player("building-deal-scene", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(1_000_000_000L);
		var building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "테스트", "장면 건물", 100_000_000L, 90_000_000L, 500_000L, 3));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		var rejected = mockMvc.perform(post("/buildings/{id}/sell", building.getId()).session(session)).andReturn().getFlashMap();
		assertThat(rejected.get("notice")).isEqualTo("판매 쿨타임 D-3");
		assertThat(rejected.get("buildingDeal")).isNull();
		assertThat(mockMvc.perform(get("/main").session(session)).andReturn().getResponse().getContentAsString())
				.doesNotContain("data-building-deal", "/deal-scene.css");

		for (int day = 0; day < 3; day++) player.advanceDay();
		var sold = mockMvc.perform(post("/buildings/{id}/sell", building.getId()).session(session)).andReturn().getFlashMap();
		assertThat((com.game.buildingstory.service.BuildingDeal) sold.get("buildingDeal")).satisfies(deal -> {
			assertThat(deal.kind()).isEqualTo(com.game.buildingstory.service.BuildingDeal.Kind.SELL);
			assertThat(deal.purchasePrice()).isEqualTo(90_000_000L);
			assertThat(deal.price()).isPositive();
			assertThat(deal.imagePath()).isEqualTo("/assets/buildings/cheongju-1.jpg");
		});
		String html = mockMvc.perform(get("/main").session(session)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-building-deal", "data-kind=\"SELL\"", "data-name=\"장면 건물\"", "/deal-scene.css");
	}

	@Test
	@Transactional
	void saleKeepsUncoveredDepositWhenThereIsNoMortgage() {
		Player player = playerRepository.save(new Player("sale-deposit-test", "hash"));
		gameService.completeStory(player.getId());
		player.spendCash(player.getCash());
		var building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", "테스트", "보증금 부족 건물", 100_000_000L, 90_000_000L, 500_000L, 0));
		building.holdDeposit(120_000_000L);
		player.advanceDay();

		var preview = gameService.buildingSalePreview(player, building.getId()).orElseThrow();
		String notice = gameService.sellBuilding(player.getId(), building.getId()).message();
		var estimate = preview.estimates().stream()
				.filter(row -> notice.startsWith("건물 판매 완료 · " + row.label() + " ·")).findFirst().orElseThrow();
		assertThat(estimate.uncoveredCostsLoan()).isEqualTo(120_000_000L - estimate.price() + estimate.fee());
		ownedBuildingRepository.flush();
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		assertThat(loanRepository.findByPlayer(player)).singleElement().satisfies(remaining -> {
			assertThat(remaining.getBuilding()).isNull();
			assertThat(remaining.getPrincipal()).isEqualTo(estimate.uncoveredCostsLoan());
			assertThat(remaining.getSoldBuildingName()).isEqualTo("보증금 부족 건물");
		});
	}

	@Test
	void errorFiveHundredKeepsTheStatusAndShowsTheGameRecoveryPage() throws Exception {
		String html = mockMvc.perform(get("/error").accept(org.springframework.http.MediaType.TEXT_HTML)
						.requestAttr(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE, 500))
				.andExpect(status().isInternalServerError()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-game-load-error", "게임 화면으로 돌아가기").doesNotContain("Whitelabel Error Page");
	}

	@Test
	@Transactional
	void salePreviewSeparatesValueGainFromCashAfterFeesAndDebt() throws Exception {
		Player player = playerRepository.save(new Player("sale-preview-test", "hash"));
		gameService.completeStory(player.getId());
		var building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", "테스트", "예상 매각 대상", 100_000_000L, 90_000_000L, 500_000L, 0));
		loanRepository.save(new Loan(player, building, 30_000_000L));
		player.advanceDay();
		long cash = player.getCash();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String url = "/buildings/" + building.getId() + "/sale-preview";
		mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
		var other = new MockHttpSession();
		other.setAttribute(SessionKeys.PLAYER_ID, playerRepository.save(new Player("sale-preview-other", "hash")).getId());
		mockMvc.perform(get(url).session(other)).andExpect(status().isNotFound());
		String html = mockMvc.perform(get(url).session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("내 현금에 들어올 금액", "+1000만원", "5415만원 ~ 8385만원", "6900만원", "판매 확정");
		building.holdDeposit(15_000_000L);
		String depositPreview = mockMvc.perform(get(url).session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(depositPreview).contains("남은 담보대출", "3000만원", "반환할 보증금", "1500만원", "3915만원 ~ 6885만원");
		building.releaseDeposit();
		assertThat(player.getCash()).isEqualTo(cash);
		assertThat(ownedBuildingRepository.findById(building.getId())).isPresent();
		var sold = mockMvc.perform(post("/buildings/" + building.getId() + "/sell").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		long received = player.getCash() - cash;
		assertThat(received).isIn(
				54_150_000L, 59_100_000L, 64_050_000L, 69_000_000L,
				73_950_000L, 78_900_000L, 83_850_000L);
		assertThat(String.valueOf(sold.getFlashMap().get("notice")))
				.startsWith("건물 판매 완료 · ")
				.endsWith(" · 현금 입금 " + String.format("%,d원", received));
	}

	@Test
	@Transactional
	void specialLeaseOfferExpiresAndSignedLeasePaysExactlyItsTerm() throws Exception {
		Player player = playerRepository.save(new Player("special-lease-test", "hash"));
		gameService.completeStory(player.getId());
		player.addReputation(375);
		var building = ownedBuildingRepository.save(new OwnedBuilding(player, "세종", 1, "오피스텔", "계약 테스트",
				50_000_000L, 50_000_000L, 370_000L, 0));
		var session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		while (player.getDay() != 1 || player.getMonth() < 2) player.advanceDay();
		settlementService.runDailySettlement(player);
		assertThat(building.hasSpecialLeaseOffer(player.getElapsedDays())).isFalse();
		player.scheduleSpecialLeaseOffer(player.getElapsedDays() + 4);
		while (player.getDay() < 4) player.advanceDay();
		assertThat(specialLeaseService.offerOnScheduledDay(player, ignored -> 370_000L)).isEmpty();
		player.advanceDay();
		settlementService.runDailySettlement(player);
		player.resume();
		int expiresDay = building.getSpecialLease().getExpiresDay();
		int term = building.getSpecialLease().getTermMonths();
		long contractRent = building.getSpecialLease().getMonthlyRent();
		assertThat(expiresDay - player.getElapsedDays()).isEqualTo(15);
		assertThat(term).isBetween(6, 18);
		assertThat(building.isOccupied()).isFalse();
		assertThat(buildingTradeService.adjustBuildingRent(player.getId(), building.getId(), 10)).contains("조정할 수 없습니다");

		String main = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk()).andReturn()
				.getResponse().getContentAsString();
		String overview = mockMvc.perform(get("/buildings/overview").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(overview).contains("data-overview-needs-action=\"true\"",
				"/buildings/" + building.getId() + "/special-lease");
		assertThat(main).contains("data-buildings-overview-dialog");
		String url = "/buildings/" + building.getId() + "/special-lease";
		mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
		String contract = mockMvc.perform(get(url).session(session)).andExpect(status().isOk()).andReturn()
				.getResponse().getContentAsString();
		assertThat(contract).contains("일반 월세", "37만원", "data-lease-signature", "최소 1개월분");
		assertThat(specialLeaseService.respond(player.getId(), building.getId(), expiresDay, true, false)).contains("서명");
		assertThat(specialLeaseService.respond(player.getId(), building.getId(), expiresDay + 1, true, true)).contains("제안이 없습니다");
		mockMvc.perform(post(url).session(session).param("expiresDay", String.valueOf(expiresDay))
						.param("accept", "true").param("signed", "true"))
				.andExpect(status().is3xxRedirection());
		assertThat(building.isOccupied()).isTrue();
		assertThat(building.canTenantMoveOut(player.getElapsedDays() + 150)).isFalse();
		assertThat(gameService.effectiveMonthlyRent(player, building)).isEqualTo(contractRent);
		assertThat(buildingTradeService.toggleBuildingDepositMode(player.getId(), building.getId(), true)).contains("바꿀 수 없습니다");
		assertThat(building.specialLeaseSalePenalty()).isEqualTo(Math.max(contractRent, Math.ceilDiv(contractRent * term, 2)));
		assertThat(gameService.buildingSalePreview(player, building.getId()).orElseThrow().leasePenalty())
				.isEqualTo(building.specialLeaseSalePenalty());

		for (int remaining = term - 1; remaining >= 0; remaining--) {
			do { player.advanceDay(); } while (player.getDay() != 1);
			settlementService.runDailySettlement(player);
			assertThat(building.getSpecialLease().getRemainingPayments()).isEqualTo(remaining);
			assertThat(building.isOccupied()).isTrue();
		}
		assertThat(building.specialLeaseSalePenalty()).isEqualTo(contractRent);
		assertThat(building.canReceiveNextMonthlyRent()).isFalse();
		do { player.advanceDay(); } while (player.getDay() != 1);
		settlementService.runDailySettlement(player);
		assertThat(building.isOccupied()).isFalse();
		assertThat(building.hasActiveSpecialLease()).isFalse();
		if (building.getSpecialLease() != null) {
			assertThat(building.getSpecialLease().isRenewalOffer()).isTrue();
			building.declineSpecialLease();
		}

		building.offerSpecialLease(player.getElapsedDays() + 15, 370_000L, 3);
		int deadline = building.getSpecialLease().getExpiresDay();
		assertThat(specialLeaseService.respond(player.getId(), building.getId(), deadline, false, false)).contains("일반 입주 재개");
		assertThat(building.hasSpecialLeaseOffer(player.getElapsedDays())).isFalse();
		building.offerSpecialLease(deadline, 370_000L, 3);
		while (player.getElapsedDays() < deadline) player.advanceDay();
		assertThat(building.hasSpecialLeaseOffer(player.getElapsedDays())).isFalse();
		assertThat(specialLeaseService.respond(player.getId(), building.getId(), deadline, true, true)).contains("제안이 없습니다");
	}

	@Test
	@Transactional
	void specialLeaseRiskPreviewMatchesWalkoutWithoutRevealingTheLimit() throws Exception {
		Player player = playerRepository.save(new Player("lease-risk-preview", "hash"));
		player.addReputation(500);
		var building = ownedBuildingRepository.save(new OwnedBuilding(player, "세종", 1, "오피스텔", "협상 테스트",
				50_000_000L, 50_000_000L, 370_000L, 0));
		int deadline = player.getElapsedDays() + 15;
		building.offerSpecialLease(deadline, 370_000L, 12,
				com.game.buildingstory.domain.SpecialLease.TYPE_ENTERPRISE, 88, 0, false);
		var session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String contractUrl = "/buildings/" + building.getId() + "/special-lease";
		String previewUrl = contractUrl + "/negotiation-preview";
		mockMvc.perform(get(contractUrl).session(session)).andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("data-negotiation-preview-url")));
		mockMvc.perform(get(previewUrl).session(session).param("expiresDay", Integer.toString(deadline - 1))
						.param("proposedRentRate", "96").param("proposedTermMonths", "12"))
				.andExpect(status().isNotFound());
		mockMvc.perform(get(previewUrl).session(session).param("expiresDay", Integer.toString(deadline))
						.param("proposedRentRate", "96").param("proposedTermMonths", "12"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.risk").value("IMMEDIATE_WALKOUT"))
				.andExpect(jsonPath("$.maxAcceptableRate").doesNotExist())
				.andExpect(jsonPath("$.acceptanceChance").doesNotExist());
		assertThat(building.getSpecialLease().getRemainingNegotiationRounds()).isEqualTo(3);
		assertThat(player.getReputation()).isEqualTo(500);
		mockMvc.perform(post(contractUrl + "/negotiate").session(session).param("expiresDay", Integer.toString(deadline))
						.param("proposedRentRate", "96").param("proposedTermMonths", "12"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("WALKOUT"));
		assertThat(player.getReputation()).isBetween(485, 492);
		assertThat(building.hasSpecialLeaseOffer(player.getElapsedDays())).isFalse();
		building.moveIn(player.getElapsedDays());
		assertThat(building.canTenantMoveOut(player.getElapsedDays() + 44)).isFalse();
		assertThat(building.canTenantMoveOut(player.getElapsedDays() + 45)).isTrue();
	}

	@Test
	@Transactional
	void importantScheduleShowsOnlyImminentLeaseAndUnfundedInterest() throws Exception {
		Player player = playerRepository.save(new Player("schedule-lease-interest", "hash"));
		gameService.completeStory(player.getId());
		player.claimGovernmentCityGrant("청주");
		player.addReputation(500);
		player.spendCash(player.getCash());
		while (player.getDay() < 14) player.advanceDay();
		var building = ownedBuildingRepository.save(new OwnedBuilding(player, "세종", 1, "오피스텔", "일정 테스트",
				50_000_000L, 50_000_000L, 370_000L, 0));
		building.offerSpecialLease(player.getElapsedDays() + 6, 370_000L, 12);
		var loan = loanRepository.save(new Loan(player, 10_000_000L));
		var session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String early = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(early).doesNotContain("특수임대 제안 마감", "대출 이자 자금 부족");

		player.advanceDay();
		String upcoming = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(upcoming).contains("특수임대 제안 마감", "대출 이자 자금 부족", "D-5",
				"/main?view=city#notice-loan-interest", "data-report-url=\"/buildings/" + building.getId() + "/special-lease\"");

		player.addCash(loan.getMonthlyPayment());
		building.declineSpecialLease();
		String resolved = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		assertThat(resolved).doesNotContain("특수임대 제안 마감", "대출 이자 자금 부족");
	}

	@Test
	@Transactional
	void scheduledSpecialLeaseOfferIsNotRetriedWhenNoVacancyIsAvailable() {
		Player player = playerRepository.save(new Player("no-lease-vacancy", "hash"));
		gameService.completeStory(player.getId());
		player.addReputation(375);
		var building = ownedBuildingRepository.save(new OwnedBuilding(player, "세종", 1, "오피스텔", "입주 중",
				50_000_000L, 50_000_000L, 370_000L, 0));
		building.moveIn();
		while (player.getDay() < 20) player.advanceDay();
		player.scheduleSpecialLeaseOffer(player.getElapsedDays());

		assertThat(specialLeaseService.offerOnScheduledDay(player, ignored -> 370_000L)).isEmpty();
		building.moveOut();
		assertThat(specialLeaseService.offerOnScheduledDay(player, ignored -> 370_000L)).isEmpty();
		player.advanceDay();
		assertThat(specialLeaseService.offerOnScheduledDay(player, ignored -> 370_000L)).isEmpty();
		assertThat(building.getSpecialLease()).isNull();
	}

	@Test
	@Transactional
	void offerRefreshIncludesOnlyUnlockedCitiesAndKeepsSelectedCity() {
		Player player = playerRepository.save(new Player("all-city-offer-test", "hash"));
		gameService.completeStory(player.getId());
		player.addReputation(375);
		buildingTradeService.refreshUnlockedOffers(player);
		assertThat(gameService.allOffers(player)).extracting(offer -> offer.getCity())
				.contains("청주", "세종").doesNotContain("대전", "서울");
		assertThat(player.getCurrentCity()).isEqualTo("청주");
	}

	@Test
	@Transactional
	void monthlyAssetFlowSeparatesRealizedResultsFromMarketValuationAndPriorMonths() throws Exception {
		Player player = playerRepository.save(new Player("자산점검", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		player.unlockCompanyContent();
		while (player.getElapsedDays() < 365) player.advanceDay();
		monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.RENT_INCOME, "이전 월세", 9_000_000_000L, 0, null, null));
		stockTradeHistoryRepository.save(new StockTradeHistory(player, "bytecore", "바이트코어", "배당",
				1, 5_000_000L, 5_000_000L, 0, 5_000_000L, 0, 0));
		while (player.getElapsedDays() < 377) player.advanceDay();
		player.addCash(325_000_000L);
		player.addSecuritiesCash(58_000_000L);
		var newlyOccupied = new OwnedBuilding(player, "청주", "테스트", "입주 검증", 100_000_000L,
				100_000_000L, 10_000_000L, 0);
		newlyOccupied.moveIn(player.getElapsedDays());
		ownedBuildingRepository.save(newlyOccupied);
		var rentComparison = gameService.buildingRentComparison(player, newlyOccupied, 100_000_000L, 8_000_000L);
		assertThat(rentComparison.standardNet()).isEqualTo(9_000_000L);
		assertThat(rentComparison.depositNet()).isEqualTo(5_400_000L);
		assertThat(rentComparison.remodeledNet()).isEqualTo(9_450_000L);
		assertThat(rentComparison.nextTenantDeposit()).isEqualTo(15_000_000L);
		assertThat(rentComparison.paybackMonths()).isEqualTo(18);
		monthlyRecordRepository.saveAll(java.util.List.of(
				new MonthlyRecord(player, RecordType.RENT_INCOME, "월세", 48_300_000L, 0, null, "운영비 차감"),
				new MonthlyRecord(player, RecordType.RENT_INCOME, "반전세 보증금 수령", 10_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.TENANT_DEPOSIT, "반전세 보증금 수령", 5_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.MOVE_OUT, "퇴거 · 보증금 반환", -2_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.TENANT_DEPOSIT, "퇴거 · 보증금 반환", -1_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.LOAN_PAYMENT, "대출이자", -6_200_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.LOAN_PAYMENT, "대출상환", -500_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.PROPERTY_MANAGER, "관리직원 월급", -2_000_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.REPAIR_COMPLETE, "수리 완료", -300_000L, 0, null, null),
				new MonthlyRecord(player, RecordType.SECRETARY_SALARY, "비서 월급", -1_500_000L, 0, null, "개인 지급"),
				new MonthlyRecord(player, RecordType.SECRETARY_SALARY, "비서 월급", -800_000_000L, 0, null, "비서 · 법인 지급"),
				new MonthlyRecord(player, RecordType.COMPANY_DIVIDEND, "기업 배당 수령", 92_000_000L, 0, null, "검증 기업")
		));
		stockTradeHistoryRepository.saveAll(java.util.List.of(
				new StockTradeHistory(player, "bytecore", "바이트코어", "매도",
						100, 100_000L, 10_000_000L, 25_000L, 9_975_000L, 14_475_000L, -4_500_000L),
				new StockTradeHistory(player, "bytecore", "바이트코어", "배당",
						100, 23_000L, 2_300_000L, 0, 2_300_000L, 0, 0)
		));
		var holding = new OwnedStock(player, "bytecore");
		holding.buy(500, 41_400_000L);
		ownedStockRepository.save(holding);
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", 90_000, 90_000, 90_000, 90_000, 1));
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", 100_000, 100_000, 100_000, 100_000, 1));
		long beforeDeposit = gameService.netWorthTrend(player).currentNetWorth();
		newlyOccupied.holdDeposit(15_000_000L);
		newlyOccupied.startMoveOutNotice(15);
		player.addCash(15_000_000L);
		assertThat(gameService.netWorthTrend(player).currentNetWorth()).isEqualTo(beforeDeposit);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String mainHtml = mockMvc.perform(get("/main").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		String overviewHtml = mockMvc.perform(get("/buildings/overview").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(mainHtml).contains("이번 달 자산 흐름", "data-report-slot", "현재 월세 합계", "운영비 차감 전", "1000만원",
						"data-shortcut-id=\"asset-flow\"", "data-shortcut-default=\"Digit0\"", "data-report-url=\"/asset-flow\"",
						"data-overview-action-filter",
						"월세형 실수령", "반전세형 실수령", "월세 증가분으로 공사비 회수", "data-net-rent=")
				.doesNotContain("data-asset-flow-total", "data-asset-flow-unrealized");
		assertThat(overviewHtml).contains("data-overview-needs-action=\"true\"",
				"/buildings/" + newlyOccupied.getId() + "/sale-preview");
		mockMvc.perform(get("/asset-flow")).andExpect(status().isUnauthorized());
		String report = mockMvc.perform(get("/asset-flow").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(report).contains("2년 1월 · 12일 기준", "+1억2810만원",
				"+3830만원", "-220만원", "+9200만원", "+860만원", "이달 합계 제외",
				"매입원가", "4140만원", "현재 평가금액", "5000만원", "(+20.8%)",
				"이번 달 1일 월세 실수령", "+4830만원", "현재 입주 기준 예상 월세 실수령", "+900만원",
				"월세 비교", "운영비 차감 (10%)", "-100만원", "이번 달 1일 실제 입금",
				"이번 달 별도 현금 이동", "매도비용·담보대출·보증금·위약금 반영",
				"반전세 보증금 수령", "+1500만원", "보증금 반환 · 별도 현금 지출", "-300만원",
				"반환할 보증금 1500만원 차감");
	}

	@Test
	@Transactional
	void monthlyNetWorthUsesSameAssetsAndLiabilitiesAsCurrentValue() {
		Player player = playerRepository.save(new Player("net-worth-monthly-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		player.addCash(20_000_000L);
		player.addSecuritiesCash(2_000_000L);
		player.recordMonthlyNetWorth("1년 1월", 12_345L);
		var building = ownedBuildingRepository.save(new OwnedBuilding(player, "청주", "원룸", "순자산 검증",
				50_000_000L, 50_000_000L, 300_000L, 0));
		building.holdDeposit(7_500_000L);
		building.setDepositMode(true);
		building.moveIn();
		loanRepository.save(new Loan(player, building, 10_000_000L));

		var holding = new OwnedStock(player, "bytecore");
		holding.buy(50, 3_000_000L);
		ownedStockRepository.save(holding);
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", 90_000, 90_000, 90_000, 90_000, 1));
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", 100_000, 100_000, 100_000, 100_000, 1));

		while (player.getMonth() == 1) player.advanceDay();
		settlementService.runDailySettlement(player);
		long property = ownedBuildingRepository.findByPlayerOrderById(player).stream()
				.mapToLong(b -> gameService.currentBuildingValue(player, b)).sum();
		long expected = player.getCash() + 2_000_000L + property + 5_000_000L - 10_000_000L - 7_500_000L;

		assertThat(gameService.netWorthTrend(player).currentNetWorth()).isEqualTo(expected);
		assertThat(player.getNetWorthHistory()).isEqualTo("1년 1월:12345|1년 2월:" + expected);
	}

	@Test
	@Transactional
	void achievementsReflectExistingRecordsWithoutChangingTheSave() throws Exception {
		Player player = playerRepository.save(new Player("achievement-regression", "hash"));
		gameService.completeStory(player.getId());
		player.claimBuildingMilestone("청주", 1);
		player.unlockStockContent();
		stockTradeHistoryRepository.save(new StockTradeHistory(player, "bytecore", "바이트코어", "매도",
				1, 10_000L, 10_000L, 25L, 9_975L, 11_000L, -1_025L));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(get("/achievements")).andExpect(status().isUnauthorized());
		String shell = mockMvc.perform(get("/main").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(shell).contains("data-report-url=\"/achievements\"").doesNotContain("data-achievement-total");
		String initial = mockMvc.perform(get("/achievements").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(initial).contains("data-achievement-total", "2 / 100", "이익 실현", "미달성",
				"0 / 24", "2 / 25", "0 / 27");

		player.claimBuildingMilestone("서울", 4);
		player.hireFirstSecretary();
		stockTradeHistoryRepository.save(new StockTradeHistory(player, "bytecore", "바이트코어", "매도",
				1, 20_000_000L, 20_000_000L, 50_000L, 19_950_000L, 9_950_000L, 10_000_000L));
		long cash = player.getCash();
		int reputation = player.getReputation();
		String earned = mockMvc.perform(get("/achievements").session(session))
				.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(earned).contains("data-achievement-total", "6 / 100", "1 / 24", "서울의 랜드마크");
		stockTradeHistoryRepository.save(new StockTradeHistory(player, "bytecore", "바이트코어", "매도",
				1, 20_000L, 20_000L, 50L, 19_950L, 18_925L, 1_025L));
		mockMvc.perform(get("/achievements").session(session)).andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("7 / 100")));
		assertThat(player.getCash()).isEqualTo(cash);
		assertThat(player.getReputation()).isEqualTo(reputation);
	}

	@Test
	@Transactional
	void achievementNotificationsSkipTheBaselineAndReportARealActionOnlyOnce() throws Exception {
		Player player = playerRepository.save(new Player("achievement-notice-regression", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(400_000_000L);
		OwnedSecretary existing = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 30));
		playerAchievementStates.save(new PlayerAchievementState(
				player.getId(), "secretary-first proficiency-15 proficiency-30"));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/achievements/check")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/main").session(session)).andExpect(status().isOk());
		mockMvc.perform(post("/achievements/check").session(session))
				.andExpect(status().isOk()).andExpect(content().json("[]"));
		ownedSecretaryRepository.delete(existing);
		String tab = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(tab).contains("data-check-achievements=\"false\"");

		mockMvc.perform(post("/donations").param("multiplier", "1000").session(session))
				.andExpect(status().is3xxRedirection());
		String redirectPage = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(redirectPage).contains("data-check-achievements=\"true\"");
		mockMvc.perform(post("/achievements/check").session(session))
				.andExpect(status().isOk()).andExpect(content().json("[\"되돌려주기\"]"));
		mockMvc.perform(post("/achievements/check").session(session))
				.andExpect(status().isOk()).andExpect(content().json("[]"));
		String report = mockMvc.perform(get("/achievements").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(report).contains("5 / 100", "일의 달인", "되돌려주기", "손에 익기 시작한 일");
	}

	@Test
	void companyViewRendersAfterCompanyContentUnlock() throws Exception {
		Player player = playerRepository.save(new Player("company-render-test", "hash"));
		gameService.completeStory(player.getId());
		player = playerRepository.findById(player.getId()).orElseThrow();
		player.unlockCompanyContent();
		playerRepository.save(player);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").param("view", "company").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(html).contains(
				"href=\"/company.css",
				"1년 1월 1일",
				"data-view-mode=\"company\"",
				"data-company-theme-option=\"light\"",
				"data-company-theme-option=\"dark\"",
				"data-company-preparation",
				"AI 기업 설립 준비");
		assertThat(html).doesNotContain("data-company-dashboard");
	}

	@Test
	void cityViewRendersSectionsBelowMarketAfterServiceTransactionCloses() throws Exception {
		Player player = playerRepository.save(new Player("detached-city-render-test", "hash"));
		gameService.completeStory(player.getId());
		OwnedBuilding collateral = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "대출 담보 원룸", 30_000_000L, 30_000_000L, 375_000L, 4));
		OwnedBuilding secondCollateral = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 2, "오피스텔", "두 번째 대출 담보", 70_000_000L, 70_000_000L, 850_000L, 7));
		OwnedBuilding thirdCollateral = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 3, "아파트", "세 번째 대출 담보", 140_000_000L, 140_000_000L, 1_690_000L, 10));
		loanRepository.save(new Loan(player, collateral, 18_000_000L));
		loanRepository.save(new Loan(player, secondCollateral, 42_000_000L));
		loanRepository.save(new Loan(player, thirdCollateral, 84_000_000L));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(html).contains("(부대비용 ", "누적 기부액", "30만원당 평판 1", "순자산 30억원 · 평판 8,250 필요",
				"대출 현황", "추가 대출 가능액", "월 이자", "개인 신용등급",
				"대출 담보 원룸", "두 번째 대출 담보", "세 번째 대출 담보", "전액 상환",
				"사치품", "품목당 1회 구매", "보유 비서에게 선물하면 호감도 경험치 상승");
	}

	@Test
	@Transactional
	void cannotAssignTwoSecretariesToSameCity() {
		Player player = playerRepository.save(new Player("assignment-test", "hash"));
		OwnedSecretary first = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		OwnedSecretary second = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-2", 5));

		assertThat(gameService.assignSecretary(player.getId(), first.getId(), "청주")).isEqualTo("비서 배치 완료");
		assertThat(gameService.assignSecretary(player.getId(), second.getId(), "청주")).isEqualTo("이미 다른 비서가 배치된 도시");
		assertThat(ownedSecretaryRepository.findById(second.getId()).orElseThrow().getAssignedCity()).isNull();
	}

	@Test
	@Transactional
	void updatesSecretaryProficiencyForTestBySecretary() {
		Player player = playerRepository.save(new Player("proficiency-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-2", 5));

		assertThat(qaService.updateTestSecretaryProficiency(player.getId(), "secretary-2", 17)).isEqualTo("설하은 숙련도 변경 완료");
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getProficiency()).isEqualTo(17);

		qaService.updateTestSecretaryProficiency(player.getId(), "secretary-2", 99);
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getProficiency()).isEqualTo(30);
	}

	@Test
	void qaCashChangePersistsWithoutCallerTransaction() {
		Player player = playerRepository.save(new Player("qa-cash-test", "hash"));

		assertThat(qaService.addTestCash(player.getId())).isEqualTo("테스트 현금 1조원 지급");

		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(1_000_000_000_000L);
	}

	@Test
	@Transactional
	void secretaryAutoRepairAddsProficiencyExperience() {
		Player player = playerRepository.save(new Player("auto-repair-test", "hash"));
		player.addCash(1_000_000L);
		player.updateTestChances(0, 0, 0);
		OwnedBuilding building = new OwnedBuilding(player, "청주", "원룸", "테스트 원룸", 30_000_000L, 0L, 200_000L, 4);
		building.moveIn();
		building.requestRepair();
		ownedBuildingRepository.save(building);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.assignTo("청주");

		gameService.tick(player.getId());

		OwnedBuilding repairedBuilding = ownedBuildingRepository.findById(building.getId()).orElseThrow();
		OwnedSecretary experiencedSecretary = ownedSecretaryRepository.findById(secretary.getId()).orElseThrow();
		assertThat(repairedBuilding.isRepairRequested()).isFalse();
		assertThat(experiencedSecretary.getProficiencyExperience()).isBetween(1, 2);
		assertThat(experiencedSecretary.getRequiredProficiencyExperience()).isEqualTo(3);
		assertThat(experiencedSecretary.canAutoRepair(player.getElapsedDays())).isFalse();
		assertThat(monthlyRecordRepository.findAll())
				.anySatisfy(record -> {
					assertThat(record.getTitle()).isEqualTo("비서수리");
					assertThat(record.getMemo()).contains("숙련도 경험치 +");
				});
	}

	@Test
	@Transactional
	void sameDayRepairNoticeCountsOnlyRequestsStillPending() {
		Player player = playerRepository.save(new Player("repair-notice-test", "hash"));
		player.addCash(10_000_000L);
		player.updateTestChances(0, 0, 100);
		player.scheduleMonthlyRandomEvents(0, 0, 0, 0, 2, 0);
		OwnedBuilding managed = new OwnedBuilding(player, "청주", "원룸", "수리관리", 30_000_000L, 0L, 200_000L, 4);
		OwnedBuilding unmanaged = new OwnedBuilding(player, "세종", "원룸", "수리대기", 30_000_000L, 0L, 200_000L, 4);
		managed.moveIn();
		unmanaged.moveIn();
		ownedBuildingRepository.saveAll(java.util.List.of(managed, unmanaged));
		ownedPropertyManagerRepository.save(new com.game.buildingstory.domain.OwnedPropertyManager(player, "청주"));

		String notice = gameService.tick(player.getId(), true);

		assertThat(notice).contains("청주 관리직원 자동수리 1건", "새 수리 대기 1건").doesNotContain("수리요청 발생");
		assertThat(managed.isRepairRequested()).isFalse();
		assertThat(unmanaged.isRepairRequested()).isTrue();
	}

	@Test
	@Transactional
	void cityNavigationAnnouncesOnlyTheFirstVisitGrant() throws Exception {
		Player player = playerRepository.save(new Player("city-notice-test", "hash"));
		gameService.completeStory(player.getId());
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		var firstVisit = mockMvc.perform(post("/city").param("city", "청주").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		assertThat(firstVisit.getFlashMap().get("notice")).isEqualTo("청주 정부지원금 30,000,000원 지급");
		var secondVisit = mockMvc.perform(post("/city").param("city", "청주").session(session))
				.andExpect(status().is3xxRedirection()).andReturn();
		assertThat(secondVisit.getFlashMap().containsKey("notice")).isFalse();
	}

	@Test
	@Transactional
	void backgroundCityNavigationRendersEachCityWithoutRedirectingThePost() throws Exception {
		Player player = playerRepository.save(new Player("city-background-test", "hash"));
		gameService.completeStory(player.getId());
		player.addReputation(100_000);
		player.resign();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(post("/city").param("background", "1").param("city", "청주"))
				.andExpect(status().isUnauthorized());
		for (String city : java.util.List.of("청주", "세종", "대전", "부산", "인천", "서울")) {
			mockMvc.perform(post("/city").param("background", "1").param("city", city).session(session))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.notice").value(org.hamcrest.Matchers.startsWith(city + " 정부지원금")));
			assertThat(player.getCurrentCity()).isEqualTo(city);
			mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(status().isOk())
					.andExpect(content().string(org.hamcrest.Matchers.containsString("data-game-page-complete")));
		}
		mockMvc.perform(post("/city").param("background", "1").param("city", "대전").session(session))
				.andExpect(status().isOk()).andExpect(jsonPath("$.notice").value(""));
	}

	@Test
	@Transactional
	void lowProficiencySecretaryAutoRepairsOnlyFirstTwoManagedBuildings() {
		Player player = playerRepository.save(new Player("managed-repair-limit-test", "hash"));
		player.addCash(1_000_000L);
		for (int i = 1; i <= 3; i++) {
			OwnedBuilding building = new OwnedBuilding(player, "청주", i, "원룸", "테스트 원룸 " + i, 30_000_000L, 0L, 200_000L, 4);
			building.moveIn();
			if (i == 3) {
				building.requestRepair();
			}
			ownedBuildingRepository.save(building);
		}
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.assignTo("청주");

		assertThat(secretaryOperationsService.processAutoRepairs(player)).isBlank();

		var buildings = ownedBuildingRepository.findByPlayerAndCityOrderById(player, "청주");
		assertThat(buildings.get(0).isRepairRequested()).isFalse();
		assertThat(buildings.get(1).isRepairRequested()).isFalse();
		assertThat(buildings.get(2).isRepairRequested()).isTrue();
	}

	@Test
	@Transactional
	void proficiencyElevenSecretaryCanAutoRepairTwoBuildingsPerCooldown() {
		Player player = playerRepository.save(new Player("double-auto-repair-test", "hash"));
		player.addCash(1_000_000L);
		for (int i = 1; i <= 3; i++) {
			OwnedBuilding building = new OwnedBuilding(player, "청주", i, "원룸", "테스트 원룸 " + i, 30_000_000L, 0L, 200_000L, 4);
			building.moveIn();
			building.requestRepair();
			ownedBuildingRepository.save(building);
		}
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-2", 11));
		secretary.assignTo("청주");

		assertThat(secretaryOperationsService.processAutoRepairs(player)).contains("비서수리 1건");

		var buildings = ownedBuildingRepository.findByPlayerAndCityOrderById(player, "청주");
		assertThat(buildings.get(0).isRepairRequested()).isFalse();
		assertThat(buildings.get(1).isRepairRequested()).isFalse();
		assertThat(buildings.get(2).isRepairRequested()).isTrue();
	}

	@Test
	@Transactional
	void secretaryOneAutoRepairCostUsesAffinityDiscount() {
		Player player = playerRepository.save(new Player("auto-repair-discount-test", "hash"));
		player.addCash(1_000_000L);
		OwnedBuilding building = new OwnedBuilding(player, "청주", 1, "원룸", "테스트 원룸", 30_000_000L, 0L, 200_000L, 4);
		building.moveIn();
		building.requestRepair();
		ownedBuildingRepository.save(building);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.addAffinityExperience(63);
		assertThat(secretary.getAffinity()).isEqualTo(10);
		secretary.assignTo("청주");

		secretaryOperationsService.processAutoRepairs(player);

		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(974_500L);
		assertThat(monthlyRecordRepository.findAll())
				.anySatisfy(record -> {
					assertThat(record.getTitle()).isEqualTo("비서수리");
					assertThat(record.getAmount()).isEqualTo(-25_500L);
				});
	}

	@Test
	@Transactional
	void secretaryAbilitySummariesShowCurrentUnlockedAbilities() {
		Player player = playerRepository.save(new Player("secretary-ability-summary-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 16));
		secretary.addAffinityExperience(168);
		assertThat(secretary.getAffinity()).isEqualTo(17);
		secretary.assignTo("청주");

		assertThat(gameService.activeSecretaryAbilitySummaries(secretary))
				.contains(
						"월세 증가 · 자동수리 수리비 감소 3.4% · 25.5%",
						"관리 가능 건물 8채",
						"쿨타임 내 자동수리 최대 2건",
						"자동수리 시 평판 +1 추가 증가",
						"매월 1일 배치 평판 +1~+3"
				);
	}

	@Test
	void secretarySalaryUsesCommonProgressiveCurveAndEqualMaximum() {
		var secretary = secretaryCatalog.find("secretary-1").orElseThrow();

		assertThat(secretary.monthlySalaryForProficiency(1)).isEqualTo(1_500_000L);
		assertThat(secretary.monthlySalaryForProficiency(2)).isEqualTo(1_519_024L);
		assertThat(secretary.monthlySalaryForProficiency(11)).isEqualTo(3_402_497L);
		assertThat(secretaryCatalog.find("secretary-6").orElseThrow().monthlySalaryForProficiency(27)).isEqualTo(14_360_879L);
		assertThat(secretaryCatalog.all()).allSatisfy(spec ->
				assertThat(spec.monthlySalaryForProficiency(30)).isEqualTo(17_500_000L));
	}

	@Test
	void secretarySpecialEffectAndDefaultMoveOutChanceAreUpdated() {
		Player player = new Player("default-chance-test", "hash");

		assertThat(player.getMoveInChancePercent()).isEqualTo(35);
		assertThat(player.getMoveOutChancePercent()).isEqualTo(18);
		assertThat(player.getRepairRequestChancePercent()).isEqualTo(10);
		player.updateTestChances(40, 20, 30);
		assertThat(player.getMoveInChancePercent()).isEqualTo(35);
		assertThat(player.getMoveOutChancePercent()).isEqualTo(18);
		assertThat(player.getRepairRequestChancePercent()).isEqualTo(10);
		assertThat(gameService.baseMoveInChancePercent(player)).isEqualTo(35);
		assertThat(gameService.baseMoveOutChancePercent(player)).isEqualTo(18);
		assertThat(gameService.baseRepairRequestChancePercent(player)).isEqualTo(10);
		assertThat(secretaryCatalog.find("secretary-2").orElseThrow().specialEffectSummary()).isEqualTo("월세 증가 · 퇴거확률 감소 0.25% · 0.4%");
	}

	@Test
	void randomBuildingEventsAllowTwoRepairDaysPerMonth() {
		Player player = new Player("repair-schedule-test", "hash");

		player.scheduleMonthlyRandomEvents(2, 3, 4, 5, 6, 7);

		assertThat(player.hasEventScheduleForCurrentMonth()).isTrue();
		assertThat(player.isRepairEventDay()).isFalse();
		for (int i = 0; i < 5; i++) {
			player.advanceDay();
		}
		assertThat(player.getDay()).isEqualTo(6);
		assertThat(player.isRepairEventDay()).isTrue();
		player.advanceDay();
		assertThat(player.getDay()).isEqualTo(7);
		assertThat(player.isRepairEventDay()).isTrue();
	}

	@Test
	@Transactional
	void donationAwardsOneReputationPerThreeHundredThousandWon() {
		Player player = playerRepository.save(new Player("donation-test", "hash"));
		player.addCash(5_000_000L);

		assertThat(gameService.donate(player.getId(), 10)).isEqualTo("기부 완료 · 평판 +10");
		Player updatedPlayer = playerRepository.findById(player.getId()).orElseThrow();
		assertThat(updatedPlayer.getCash()).isEqualTo(2_000_000L);
		assertThat(updatedPlayer.getReputation()).isEqualTo(10);
		assertThat(updatedPlayer.getCumulativeDonation()).isEqualTo(3_000_000L);
		assertThat(monthlyRecordRepository
				.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(updatedPlayer, 0))
				.singleElement()
				.extracting(record -> record.getMemo())
				.isNull();
	}

	@Test
	void donationPanelShowsCurrentCumulativeDonation() throws Exception {
		Player player = playerRepository.save(new Player("donation-panel-test", "hash"));
		gameService.completeStory(player.getId());
		Player fundedPlayer = playerRepository.findById(player.getId()).orElseThrow();
		fundedPlayer.addCash(5_000_000L);
		playerRepository.save(fundedPlayer);
		gameService.donate(player.getId(), 10);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(html).contains("누적 기부액", "300만원");
		assertThat(html).doesNotContain("누적 기부 3000000원");
	}

	@Test
	@Transactional
	void luxuryItemCanBeBoughtOnceAndHasFixedReputationReward() {
		Player player = playerRepository.save(new Player("luxury-test", "hash"));
		player.addCash(1_000_000L);

		assertThat(gameService.buyLuxuryItem(player.getId(), "bicycle")).isEqualTo("자전거 구매 완료 · 평판 +1");
		Player updatedPlayer = playerRepository.findById(player.getId()).orElseThrow();
		assertThat(updatedPlayer.getCash()).isEqualTo(700_000L);
		assertThat(updatedPlayer.getReputation()).isEqualTo(1);
		assertThat(gameService.buyLuxuryItem(player.getId(), "bicycle")).isEqualTo("이미 구매한 아이템");
	}

	@Test
	@Transactional
	void giftItemCanBeBoughtInQuantityAndGivenByAffinityRange() {
		Player player = playerRepository.save(new Player("gift-test", "hash"));
		player.addCash(1_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));

		assertThat(gameService.buyGiftItem(player.getId(), "coffee-beans", 2)).isEqualTo("고급 원두세트 2개 구매 완료");
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isEqualTo(2);

		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "coffee-beans", 2))
				.isEqualTo("설아름에게 고급 원두세트 2개 선물 완료 · 획득 경험치 +2 · 호감도 1 유지 · 경험치 2 / 3");
		OwnedSecretary updatedSecretary = ownedSecretaryRepository.findById(secretary.getId()).orElseThrow();
		assertThat(updatedSecretary.getAffinity()).isEqualTo(1);
		assertThat(updatedSecretary.getAffinityExperience()).isEqualTo(2);
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isZero();
	}

	@Test
	@Transactional
	void giftPurchaseRejectsQuantityOutsideOneToNinetyNine() throws Exception {
		Player player = playerRepository.save(new Player("gift-invalid-quantity-test", "hash"));
		player.addCash(1_000_000L);
		long cashBefore = player.getCash();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		for (String quantity : List.of("0", "100")) {
			mockMvc.perform(post("/gift-items/coffee-beans/buy").param("quantity", quantity).session(session))
					.andExpect(status().is3xxRedirection())
					.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
							.attribute("notice", "선물 수량은 1~99개 사이여야 합니다"));
		}
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(cashBefore);
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans")).isEmpty();
	}

	@Test
	@Transactional
	void giftCanBePurchasedBeforeOwningASecretary() throws Exception {
		Player player = playerRepository.save(new Player("gift-no-recipient-test", "hash"));
		player.addCash(1_000_000L);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/gift-items/coffee-beans/buy").param("quantity", "1").session(session))
				.andExpect(status().is3xxRedirection())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
						.attribute("notice", "고급 원두세트 1개 구매 완료"));
		assertThat(ownedSecretaryRepository.findByPlayerOrderById(player)).isEmpty();
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isEqualTo(1);
	}

	@Test
	@Transactional
	void giftAffinityCanReachThirtyAndThenReturnsMaximumMessage() {
		Player player = playerRepository.save(new Player("gift-affinity-max-test", "hash"));
		player.addCash(50_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.addAffinityExperience(java.util.stream.IntStream.range(1, 29)
				.map(OwnedSecretary::requiredAffinityExperienceAt).sum() + 30);
		gameService.buyGiftItem(player.getId(), "incentive", 1);

		assertThat(secretary.getAffinity()).isEqualTo(29);
		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "incentive", 1))
				.contains("획득 경험치 +1 · 호감도 29 → 30 · 최대 호감도 달성");
		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "incentive", 1))
				.isEqualTo("최대 호감도에 도달했습니다");
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getAffinity()).isEqualTo(30);
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "incentive").orElseThrow().getQuantity()).isZero();
	}

	@Test
	@Transactional
	void giftPostReopensOnlyTheSecretaryNamedByTheCompletedResponse() throws Exception {
		Player player = playerRepository.save(new Player("gift-reopen-modal-test", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(1_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		gameService.buyGiftItem(player.getId(), "coffee-beans", 1);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		var flash = mockMvc.perform(post("/owned-secretaries/{id}/gifts", secretary.getId())
					.param("giftKey", "coffee-beans").param("quantity", "1").session(session))
				.andExpect(status().is3xxRedirection())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
						.attribute("reopenSecretaryModalId", secretary.getId()))
				.andReturn().getFlashMap();
		String html = mockMvc.perform(get("/main").session(session).flashAttrs(flash)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-reopen-secretary-modal-id=\"" + secretary.getId() + "\"");
	}

	@Test
	@Transactional
	void secretaryGrowthCardKeepsAffinityPreviewWhenProficiencyIsMaxed() throws Exception {
		Player player = playerRepository.save(new Player("secretary-growth-max-test", "hash"));
		gameService.completeStory(player.getId());
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-3", 30));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(secretary.getAffinity()).isEqualTo(1);
		assertThat(html).contains("숙련도 30", "호감도 1 → 2").doesNotContain("숙련도 30 → 31");
	}

	@Test
	@Transactional
	void giftRequiresMatchingAffinityRange() {
		Player player = playerRepository.save(new Player("gift-range-test", "hash"));
		player.addCash(2_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));

		gameService.buyGiftItem(player.getId(), "fountain-pen", 1);

		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "fountain-pen", 1))
				.isEqualTo("호감도 구간에 맞지 않는 선물");
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "fountain-pen").orElseThrow().getQuantity()).isEqualTo(1);
	}

	@Test
	void giftBalancePricesAreUpdated() {
		assertThat(gameService.giftItems().stream()
				.filter(gift -> "jewelry".equals(gift.key()))
				.findFirst()
				.orElseThrow()
				.price()).isEqualTo(12_500_000L);
		assertThat(gameService.giftItems().stream()
				.filter(gift -> "incentive".equals(gift.key()))
				.findFirst()
				.orElseThrow()
				.price()).isEqualTo(50_000_000L);
	}

	@Test
	void luxuryItemReputationUsesOnePointFivePerThreeHundredThousandWonWithFlooring() {
		assertThat(gameService.luxuryItems()).allSatisfy(item ->
				assertThat(item.reputationReward()).isEqualTo((int) Math.floor(item.price() / 300_000.0 * 1.5)));
	}

	@Test
	@Transactional
	void giftQuantityCannotExceedOwnedQuantity() {
		Player player = playerRepository.save(new Player("gift-owned-quantity-test", "hash"));
		player.addCash(1_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));

		gameService.buyGiftItem(player.getId(), "coffee-beans", 1);

		assertThat(gameService.maxGiftQuantityForSecretary(player, secretary, gameService.giftItems().getFirst())).isEqualTo(1);
		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "coffee-beans", 2))
				.isEqualTo("선물 수량 부족");
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isEqualTo(1);
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getAffinityExperience()).isZero();
	}

	@Test
	@Transactional
	void giftQuantityCannotContinuePastGiftAffinityRange() throws Exception {
		Player player = playerRepository.save(new Player("gift-affinity-boundary-test", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(5_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.assignTo("청주");
		secretary.addAffinityExperience(63);
		assertThat(secretary.getAffinity()).isEqualTo(10);

		gameService.buyGiftItem(player.getId(), "coffee-beans", 20);
		var coffeeBeans = gameService.giftItems().stream()
				.filter(gift -> "coffee-beans".equals(gift.key()))
				.findFirst()
				.orElseThrow();

		assertThat(gameService.maxGiftQuantityForSecretary(player, secretary, coffeeBeans)).isEqualTo(12);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String html = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("id=\"assigned-gift-modal\"", "id=\"gift-modal-" + secretary.getId() + "\"",
				"사용 호감도 1~10 · 1개당 경험치 +1", "보유 20개", "이번 최대 12개",
				"호감도 경험치 0 / 12", "다음 호감도 11까지 경험치 12 필요", "호감도 11에 도달하면 다음 구간 선물이 필요합니다.",
				"호감도 11부터 사용 가능", "사용 호감도 26~29", "max=\"12\"");
		assertThat(html).contains("설아름 (10)", "호감도 10 → 11", " → 2.2%", " → 16.5%",
				"숙련도 1 → 2", "자동수리", "30일", " 유지", "data-buy-max", "data-buy-summary");
		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "coffee-beans", 13))
				.isEqualTo("현재 호감도 구간에서 선물 가능한 수량 초과 · 최대 12개");
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isEqualTo(20);

		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "coffee-beans", 12))
				.isEqualTo("설아름에게 고급 원두세트 12개 선물 완료 · 획득 경험치 +12 · 호감도 10 → 11 · 경험치 0 / 13");
		OwnedSecretary updatedSecretary = ownedSecretaryRepository.findById(secretary.getId()).orElseThrow();
		assertThat(updatedSecretary.getAffinity()).isEqualTo(11);
		assertThat(ownedGiftItemRepository.findByPlayerAndGiftKey(player, "coffee-beans").orElseThrow().getQuantity()).isEqualTo(8);
		String after = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(after).contains("사용 구간을 지났습니다", "현재 호감도 11/30", "다음 호감도 12까지 경험치 13 필요");
		assertThat(after).contains("설아름 (11)").doesNotContain("설아름 (10)");
	}

	@Test
	@Transactional
	void giftQuantityAndLuxuryCanBeBoughtWhilePausedAndAffinityUsesExperience() throws Exception {
		Player player = playerRepository.save(new Player("gift-paused-test", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(15_000_000L);
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		player.pause();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/gift-items/coffee-beans/buy").param("quantity", "52").session(session))
				.andExpect(status().is3xxRedirection())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute("notice", "고급 원두세트 52개 구매 완료"));
		mockMvc.perform(post("/luxury-items/bicycle/buy").session(session))
				.andExpect(status().is3xxRedirection())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute("notice", "자전거 구매 완료 · 평판 +1"));
		assertThat(player.isPaused()).isTrue();
		String html = mockMvc.perform(get("/main").param("view", "city").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-game-version=\"" + LocalGameUpdater.currentVersion() + "\"", "data-affinity-level=\"1\"", "data-affinity-experience=\"0\"",
				"data-affinity-costs=\"[3, 4, 5,", "이번 최대 52개", "data-gift-quantity");

		assertThat(gameService.giveGiftToSecretary(player.getId(), secretary.getId(), "coffee-beans", 52))
				.contains("52개 선물 완료");
		assertThat(player.isPaused()).isTrue();
		assertThat(secretary.getAffinity()).isEqualTo(9);
		assertThat(secretary.getAffinityExperience()).isZero();
		assertThat(secretary.getRequiredAffinityExperience()).isEqualTo(11);
	}

	@Test
	@Transactional
	void loanPurchaseUsesSixtyPercentLoanAndFortyPercentCash() {
		Player player = playerRepository.save(new Player("loan-ratio-test", "hash"));
		player.addCash(20_000_000L);
		player.setReputationForTest(1_000);
		ownedBuildingRepository.save(new OwnedBuilding(
				player, "서울", 1, "원룸", "기존 담보", 1_000_000_000L, 0L, 0L, 10));
		BuildingOffer offer = buildingOfferRepository.save(new BuildingOffer(
				player,
				"청주",
				1,
				"원룸",
				"대출 테스트 원룸",
				30_000_000L,
				200_000L,
				4,
				ValuationStatus.FAIR
		));

		assertThat(offer.loanAmount()).isEqualTo(24_000_000L);
		assertThat(gameService.availableLoanLimit(player)).isGreaterThanOrEqualTo(offer.loanAmount());
		assertThat(offer.cashForLoanPurchase()).isEqualTo(6_450_000L);
		assertThat(gameService.buyOffer(player.getId(), offer.getId(), true).message()).isEqualTo("대출구매 완료");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(13_550_000L);
	}

	@Test
	@Transactional
	void firstCityScreenEntryReceivesGovernmentCashGrantOnce() {
		Player player = playerRepository.save(new Player("government-support-test", "hash"));
		long cashBefore = player.getCash();

		assertThat(gameService.enterCurrentCityScreen(player.getId()))
				.isEqualTo("청주 정부지원금 30,000,000원 지급");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash())
				.isEqualTo(cashBefore + 30_000_000L);
		assertThat(gameService.enterCurrentCityScreen(player.getId())).isBlank();
	}

	@Test
	void governmentCashGrantAmountsCoverEveryCity() {
		Player player = new Player("government-support-city-test", "hash");

		assertThat(player.canClaimGovernmentCityGrant("청주")).isTrue();
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("청주")).isEqualTo(30_000_000L);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("세종")).isEqualTo(150_000_000L);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("대전")).isEqualTo(400_000_000L);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("부산")).isEqualTo(1_000_000_000L);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("인천")).isEqualTo(2_500_000_000L);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.governmentCityEntryGrant("서울")).isEqualTo(10_000_000_000L);
		assertThat(player.claimGovernmentCityGrant("세종")).isTrue();
		assertThat(player.claimGovernmentCityGrant("세종")).isFalse();
	}

	@Test
	void buildingPurchaseNoLongerAppliesGovernmentDiscount() {
		Player player = new Player("incheon-support-test", "hash");
		BuildingOffer offer = new BuildingOffer(
				player, "인천", 1, "메디컬 빌딩", "지원 테스트 빌딩", 100_000_000L, 500_000L, 10, ValuationStatus.FAIR);

		assertThat(offer.governmentSupportPercent()).isZero();
		assertThat(offer.effectivePurchasePrice()).isEqualTo(100_000_000L);
		assertThat(offer.governmentSupportAmount()).isZero();
		assertThat(offer.purchaseFee()).isEqualTo(1_500_000L);
	}

	@Test
	void newlyPurchasedBuildingHasNoGovernmentSupportClawback() {
		Player player = new Player("support-clawback-test", "hash");
		BuildingOffer offer = new BuildingOffer(
				player, "청주", 1, "원룸", "환수 테스트 원룸", 30_000_000L, 200_000L, 4, ValuationStatus.FAIR);
		OwnedBuilding building = new OwnedBuilding(player, offer);

		assertThat(building.getGovernmentSupportAmount()).isZero();
		assertThat(building.governmentSupportClawback(player.getElapsedDays())).isZero();
		assertThat(building.governmentSupportClawbackDaysLeft(player.getElapsedDays())).isZero();
	}

	@Test
	@Transactional
	void loanPurchaseUsesPropertyCashFlowInsteadOfReputationLimit() {
		Player player = playerRepository.save(new Player("loan-limit-test", "hash"));
		player.addCash(20_000_000L);
		ownedBuildingRepository.save(new OwnedBuilding(
				player, "서울", 1, "원룸", "기존 담보", 1_000_000_000L, 0L, 0L, 10));
		BuildingOffer offer = buildingOfferRepository.save(new BuildingOffer(
				player,
				"청주",
				1,
				"원룸",
				"한도 테스트 원룸",
				30_000_000L,
				200_000L,
				4,
				ValuationStatus.FAIR
		));

		assertThat(gameService.availableLoanLimit(player)).isGreaterThanOrEqualTo(offer.loanAmount());
		assertThat(gameService.buyOffer(player.getId(), offer.getId(), true).message()).isEqualTo("대출구매 완료");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(13_550_000L);
	}

	@Test
	@Transactional
	void buyingOfferDoesNotRefreshMarketBeforeRefreshDay() {
		Player player = playerRepository.save(new Player("offer-refresh-test", "hash"));
		player.addCash(100_000_000L);
		BuildingOffer offer = buildingOfferRepository.save(new BuildingOffer(
				player,
				"청주",
				1,
				"원룸",
				"갱신 테스트 원룸",
				30_000_000L,
				200_000L,
				4,
				ValuationStatus.FAIR
		));

		assertThat(gameService.buyOffer(player.getId(), offer.getId(), false).message()).isEqualTo("현금구매 완료");
		gameService.ensureOffers(player);

		BuildingOffer remainingOffer = buildingOfferRepository.findById(offer.getId()).orElseThrow();
		assertThat(remainingOffer.getName()).isEqualTo("갱신 테스트 원룸");
		assertThat(gameService.purchaseCooldownDaysLeft(player, remainingOffer)).isPositive();
		assertThat(buildingOfferRepository.findByPlayerAndCityOrderById(player, "청주")).hasSize(1);
	}

	@Test
	@Transactional
	void marketNewsAppliesForTwoOfferRefreshes() {
		Player player = playerRepository.save(new Player("market-news-refresh-test", "hash"));
		player.scheduleMonthlyMarketNews(1, "청주", SettlementService.MARKET_NEWS_RISE);
		player.activateMarketNews();

		assertThat(gameService.marketNewsStatusText(player, "청주")).isEqualTo("부동산 폭등 · 매물갱신 2회");

		buildingTradeService.refreshOffers(player);

		assertThat(player.getActiveMarketNewsRefreshesLeft()).isEqualTo(1);
		assertThat(gameService.marketNewsStatusText(player, "청주")).isEqualTo("부동산 폭등 · 매물갱신 1회");
		assertThat(buildingOfferRepository.findByPlayerAndCityOrderById(player, "청주")).hasSize(4);

		buildingTradeService.refreshOffers(player);

		assertThat(player.hasActiveMarketNewsForCity("청주")).isFalse();
		assertThat(gameService.marketNewsStatusText(player, "청주")).isBlank();
	}

	@Test
	@Transactional
	void qaCanActivateCurrentCityMarketNews() {
		Player player = playerRepository.save(new Player("qa-market-news-test", "hash"));
		player.changeCity("세종");

		assertThat(qaService.activateMarketNewsEvent(player.getId(), SettlementService.MARKET_NEWS_FALL))
				.startsWith("세종 부동산 폭락 속보 (-");

		assertThat(playerRepository.findById(player.getId()).orElseThrow().hasActiveMarketNewsForCity("세종")).isTrue();
		assertThat(gameEventRepository.findFirstByPlayerAndStatus(player, com.game.buildingstory.domain.GameEventStatus.ACTIVE))
				.isPresent()
				.get()
				.extracting(GameEvent::getTitle)
				.asString()
				.startsWith("세종 부동산 폭락 속보 (-");
	}

	@Test
	@Transactional
	void stockContentUnlocksTwoDaysAfterSeoulUnlockSchedule() {
		Player player = playerRepository.save(new Player("stock-unlock-test", "hash"));
		player.scheduleStockUnlock(player.getElapsedDays() + 2);

		player.advanceDay();

		assertThat(gameService.stockContentUnlocked(player)).isFalse();

		player.advanceDay();
		assertThat(stockService.activateUnlockNoticeIfDue(player)).isTrue();

		Player updatedPlayer = playerRepository.findById(player.getId()).orElseThrow();
		assertThat(updatedPlayer.isStockContentUnlocked()).isTrue();
		assertThat(gameEventRepository.findFirstByPlayerAndStatus(updatedPlayer, com.game.buildingstory.domain.GameEventStatus.ACTIVE))
				.isPresent()
				.get()
				.extracting(GameEvent::getTitle)
				.isEqualTo("주식 투자 개방");
		assertThat(stockPriceHistoryRepository.countByPlayer(updatedPlayer))
				.isEqualTo(stockService.stocks().size() * (long) com.game.buildingstory.service.StockChartDataService.INITIAL_HISTORY_CANDLES);
	}

	@Test
	@Transactional
	void stockMarketStartsWithTwoYearsOfValidFiveDayCandles() {
		Player player = playerRepository.save(new Player("stock-history-backfill-test", "hash"));
		player.unlockStockContent();

		stockService.ensureMarketInitialized(player);

		var stock = stockService.stocks().stream()
				.filter(item -> item.key().equals("bytecore"))
				.findFirst()
				.orElseThrow();
		var history = stockPriceHistoryRepository
				.findByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(player, stock.key());
		assertThat(history).hasSize(com.game.buildingstory.service.StockChartDataService.INITIAL_HISTORY_CANDLES);
		assertThat(history.getFirst().getElapsedDays()).isEqualTo(player.getElapsedDays() - 725);
		assertThat(history.getLast().getClosePrice()).isEqualTo(stock.basePrice());
		assertThat(history.stream().mapToLong(com.game.buildingstory.domain.StockPriceHistory::getLowPrice).min().orElseThrow())
				.isGreaterThan(stock.basePrice() / 2);
		assertThat(history.stream().mapToLong(com.game.buildingstory.domain.StockPriceHistory::getHighPrice).max().orElseThrow())
				.isLessThan(stock.basePrice() * 2);
		assertThat(history).allSatisfy(candle -> {
			assertThat(candle.getLowPrice()).isPositive();
			assertThat(candle.getHighPrice()).isGreaterThanOrEqualTo(Math.max(candle.getOpenPrice(), candle.getClosePrice()));
			assertThat(candle.getLowPrice()).isLessThanOrEqualTo(Math.min(candle.getOpenPrice(), candle.getClosePrice()));
		});
		for (int index = 1; index < history.size(); index++) {
			assertThat(history.get(index).getElapsedDays() - history.get(index - 1).getElapsedDays()).isEqualTo(5);
		}

		stockService.ensureMarketInitialized(player);
		assertThat(stockPriceHistoryRepository.countByPlayerAndStockKey(player, stock.key()))
				.isEqualTo(com.game.buildingstory.service.StockChartDataService.INITIAL_HISTORY_CANDLES);
		var quote = stockService.selectedStockQuote(player, stock.key());
		assertThat(quote.currentPrice()).isEqualTo(stock.basePrice());
		assertThat(quote.candles()).hasSize(com.game.buildingstory.service.StockChartDataService.INITIAL_HISTORY_CANDLES);
		assertThat(quote.candles()).filteredOn(com.game.buildingstory.service.StockCandleView::visible).hasSize(73);
	}

	@Test
	@Transactional
	void stockUnlockScheduleUsesLateBusanReputationAndNetWorth() {
		Player player = playerRepository.save(new Player("stock-condition-test", "hash"));
		player.addCash(3_000_000_000L);
		player.addReputation(8_250);

		stockService.ensureUnlockSchedule(player);

		assertThat(player.hasStockUnlockSchedule()).isTrue();
	}

	@Test
	@Transactional
	void stockUnlockScheduleRequiresBothLateBusanConditions() {
		Player lowReputation = playerRepository.save(new Player("stock-low-reputation-test", "hash"));
		lowReputation.addCash(3_000_000_000L);
		lowReputation.addReputation(8_249);
		Player lowNetWorth = playerRepository.save(new Player("stock-low-net-worth-test", "hash"));
		lowNetWorth.addCash(2_999_999_999L);
		lowNetWorth.addReputation(8_250);

		stockService.ensureUnlockSchedule(lowReputation);
		stockService.ensureUnlockSchedule(lowNetWorth);

		assertThat(lowReputation.hasStockUnlockSchedule()).isFalse();
		assertThat(lowNetWorth.hasStockUnlockSchedule()).isFalse();
	}

	@Test
	@Transactional
	void earningsCountdownStaysOnUnsettledQuarterUntilFirstMarketUpdate() {
		Player player = playerRepository.save(new Player("earnings-countdown-test", "hash"));
		while (player.getMonth() != 3 || player.getDay() != 29) {
			player.advanceDay();
		}
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		for (int daysLeft = 5; daysLeft >= 0; daysLeft--) {
			assertThat(stockService.marketStatus(player).daysUntilEarnings()).isEqualTo(daysLeft);
			player.advanceDay();
		}
	}

	@Test
	@Transactional
	void stockPricesUpdateEveryFiveElapsedDays() {
		Player player = playerRepository.save(new Player("stock-price-update-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		long initialHistoryCount = stockService.stocks().size()
				* (long) com.game.buildingstory.service.StockChartDataService.INITIAL_HISTORY_CANDLES;
		assertThat(stockPriceHistoryRepository.countByPlayer(player)).isEqualTo(initialHistoryCount);
		assertThat(stockMarketIndexHistoryRepository.count()).isEqualTo(1L);
		assertThat(stockService.marketStatus(player).indexValueText()).isEqualTo("1,000.00");

		for (int i = 0; i < 4; i++) {
			player.advanceDay();
		}
		stockService.processPriceUpdates(player);
		assertThat(stockPriceHistoryRepository.countByPlayer(player)).isEqualTo(initialHistoryCount);
		assertThat(stockMarketIndexHistoryRepository.count()).isEqualTo(1L);

		player.advanceDay();
		stockService.processPriceUpdates(player);

		assertThat(stockPriceHistoryRepository.countByPlayer(player))
				.isEqualTo(initialHistoryCount + stockService.stocks().size());
		assertThat(stockMarketIndexHistoryRepository.count()).isEqualTo(2L);
		assertThat(stockService.stockQuotes(player))
				.hasSize(stockService.stocks().size())
				.allSatisfy(quote -> {
					assertThat(quote.currentPrice()).isPositive();
					assertThat(quote.previousPrice()).isPositive();
					assertThat(quote.candles()).isNotEmpty();
				});
	}

	@Test
	@Transactional
	void confirmedStockIndustryNewsIsStoredAndAffectsForecastAndNextPriceUpdate() {
		Player player = playerRepository.save(new Player("stock-news-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var bytecore = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		long previousExpectedRevenue = bytecore.getExpectedRevenue();

		stockIndustryNewsService.publish(player, "it-public-cloud", 0);

		assertThat(stockNewsArticleRepository.count()).isEqualTo(1L);
		assertThat(stockService.newsArticles(player)).singleElement()
				.satisfies(article -> {
					assertThat(article.title()).isEqualTo("공공 클라우드 전환 예산 확정");
					assertThat(article.unread()).isTrue();
				});
		long articleId = stockService.newsArticles(player).getFirst().id();
		assertThat(stockService.markNewsRead(player, articleId)).isTrue();
		assertThat(stockService.newsArticles(player).getFirst().unread()).isFalse();
		assertThat(bytecore.getExpectedRevenue()).isGreaterThan(previousExpectedRevenue);
		assertThat(bytecore.getPendingIndustryRevenueImpactBasisPoints()).isEqualTo(180);
		long confirmedExpectedRevenue = bytecore.getExpectedRevenue();
		stockIndustryNewsService.publish(player, "it-export-order", 1);
		assertThat(bytecore.getExpectedRevenue()).isEqualTo(confirmedExpectedRevenue);
		assertThat(bytecore.getPendingIndustryRevenueImpactBasisPoints()).isEqualTo(180);
		assertThat(stockService.marketStatus(player).issueText()).isEqualTo(stockService.newsArticles(player).getFirst().title());
		assertThat(gameEventRepository.findFirstByPlayerAndStatus(player, com.game.buildingstory.domain.GameEventStatus.ACTIVE))
				.isEmpty();

		assertThat(stockIndustryNewsService.activePriceEffectPercent(player, "IT")).isPositive();
		for (int i = 0; i < 5; i++) {
			player.advanceDay();
		}
		stockService.processPriceUpdates(player);

		assertThat(stockNewsArticleRepository.findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(player))
				.filteredOn(article -> article.getEventKey().equals("it-public-cloud"))
				.singleElement()
				.satisfies(article -> {
					assertThat(article.getRemainingPriceRefreshes()).isZero();
					assertThat(article.getFirstPriceAppliedElapsedDay()).isEqualTo(player.getElapsedDays());
				});
		// 봉의 업종 등락에는 소식과 무관한 업종 흐름도 섞이므로 부호가 아니라 효과가 소진됐는지를 본다.
		assertThat(stockIndustryNewsService.activePriceEffectPercent(player, "IT")).isZero();
	}

	@Test
	@Transactional
	void discountNewsRaisesRevenueButLowersExpectedProfitAndPrice() {
		Player player = playerRepository.save(new Player("stock-discount-news", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "marketway").orElseThrow();
		long previousRevenue = company.getExpectedRevenue();
		long previousProfit = company.getExpectedNetIncome();

		var news = stockCompanyNewsService.publish(player, "marketway-discount-margin", 0);

		assertThat(news.getTitle()).contains("판매 마진 하락");
		assertThat(company.getExpectedRevenue()).isGreaterThan(previousRevenue);
		assertThat(company.getExpectedNetIncome()).isLessThan(previousProfit);
		assertThat(stockCompanyNewsService.activePriceEffectPercent(player, "marketway"))
				.isEqualTo(news.getPriceImpactBasisPoints() / 100.0).isLessThan(-0.65);
		assertThat(stockCompanyNewsService.activePriceEffectPercent(player, "quickbox")).isZero();
	}

	@Test
	@Transactional
	void confirmedCompanyNewsAffectsOnlyTargetCompanyFinanceAndPrice() {
		Player player = playerRepository.save(new Player("stock-company-news-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var bytecore = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var neonsoft = listedCompanyRepository.findByPlayerAndStockKey(player, "neonsoft").orElseThrow();
		long bytecoreExpectedNetIncome = bytecore.getExpectedNetIncome();
		long neonsoftExpectedNetIncome = neonsoft.getExpectedNetIncome();

		stockCompanyNewsService.publish(player, "bytecore-efficiency", 0);

		assertThat(bytecore.getExpectedNetIncome()).isGreaterThan(bytecoreExpectedNetIncome);
		assertThat(bytecore.getPendingCompanyOperatingExpenseImpactBasisPoints()).isEqualTo(-80);
		assertThat(bytecore.hasBalancedFinancialPosition()).isTrue();
		assertThat(neonsoft.getExpectedNetIncome()).isEqualTo(neonsoftExpectedNetIncome);
		assertThat(neonsoft.getPendingCompanyOperatingExpenseImpactBasisPoints()).isZero();
		assertThat(stockService.newsArticles(player)).singleElement().satisfies(article -> {
			assertThat(article.category()).isEqualTo("company");
			assertThat(article.scopeText()).isEqualTo(stockService.stocks().stream()
					.filter(stock -> stock.key().equals("bytecore"))
					.findFirst().orElseThrow().name());
		});
		assertThat(stockCompanyNewsService.activePriceEffectPercent(player, "bytecore")).isEqualTo(1.95);
		assertThat(stockCompanyNewsService.activePriceEffectPercent(player, "neonsoft")).isZero();

		for (int i = 0; i < 5; i++) {
			player.advanceDay();
		}
		stockService.processPriceUpdates(player);

		assertThat(stockNewsArticleRepository.findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(player))
				.filteredOn(article -> article.getEventKey().equals("bytecore-efficiency"))
				.singleElement()
				.extracting(article -> article.getRemainingPriceRefreshes())
				.isEqualTo(0);
		assertThat(stockPriceHistoryRepository
				.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, "neonsoft").orElseThrow()
				.getCompanyImpactBasisPoints()).isZero();
	}

	@Test
	@Transactional
	void marketNewsIsShownInUnifiedFeedAndConsumedAfterPriceUpdate() {
		Player player = playerRepository.save(new Player("stock-market-news-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		stockMarketNewsService.publish(player, "market-fiscal-stimulus", 0);

		assertThat(stockMarketNewsService.activePriceEffectPercent(player)).isEqualTo(2.10);
		assertThat(stockService.newsArticles(player)).singleElement().satisfies(article -> {
			assertThat(article.category()).isEqualTo("market");
			assertThat(article.scopeText()).isEqualTo("종합시장");
			assertThat(article.title()).isEqualTo("경기 보강 재정안 확정");
		});
		assertThat(stockService.marketStatus(player).issueText()).isEqualTo("경기 보강 재정안 확정");

		for (int i = 0; i < 5; i++) {
			player.advanceDay();
		}
		stockService.processPriceUpdates(player);

		assertThat(stockNewsArticleRepository.findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(player))
				.filteredOn(article -> article.getEventKey().equals("market-fiscal-stimulus"))
				.singleElement()
				.extracting(article -> article.getRemainingPriceRefreshes())
				.isEqualTo(0);
		assertThat(stockMarketIndexHistoryRepository.count()).isEqualTo(2L);
	}

	@Test
	@Transactional
	void accumulatedExpansionRegimeRaisesActualQuarterlyRevenue() {
		Player player = playerRepository.save(new Player("stock-regime-finance-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		stockMarketRegimeStateRepository.deleteAll();
		stockMarketRegimeStateRepository.flush();
		stockMarketRegimeStateRepository.save(
				new StockMarketRegimeState(player, StockMarketRegime.EXPANSION.name(), 24)
		);
		for (int update = 0; update < 18; update++) {
			stockMarketRegimeService.recordQuarterExposure(player);
		}
		for (int day = 0; day < 90; day++) {
			player.advanceDay();
		}

		listedCompanyFinancialService.setOneTimeEarningsShockEnabled(false);
		try {
			assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isEqualTo(15);
		} finally {
			listedCompanyFinancialService.setOneTimeEarningsShockEnabled(true);
		}

		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var report = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company).getFirst();
		assertThat(report.getRevenueGrowthBasisPoints()).isGreaterThanOrEqualTo(145);
		var state = stockMarketRegimeStateRepository.findByPlayer(player).orElseThrow();
		assertThat(state.getQuarterExpansionUpdates()).isZero();
		assertThat(report.getEndingCash() + report.getEndingNonCashAssets())
				.isEqualTo(report.getEndingDebt() + report.getEndingOtherLiabilities() + report.getEndingNetAssets());
	}

	@Test
	@Transactional
	void securitiesAccountAndImmediateTradeUseWonWithFee() {
		Player player = playerRepository.save(new Player("stock-trade-test", "hash"));
		player.addCash(10_000_000L);
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		assertThat(gameService.buyStock(player.getId(), "bytecore", 1L)).isEqualTo("예수금 부족 · 필요 8만2246원 / 보유 0원");
		assertThat(gameService.sellStock(player.getId(), "bytecore", 5L)).isEqualTo("보유 수량 부족 · 보유 0주 / 매도 요청 5주");

		assertThat(gameService.depositSecuritiesCash(player.getId(), 100_000L)).isEqualTo("10만원 입금");
		assertThat(player.getCash()).isEqualTo(9_900_000L);
		assertThat(player.getSecuritiesCash()).isEqualTo(100_000L);

		assertThat(gameService.buyStock(player.getId(), "bytecore", 1L)).isEqualTo("바이트코어 1주 매수");
		assertThat(player.getSecuritiesCash()).isEqualTo(17_754L);
		assertThat(stockService.stockQuotes(player).stream()
				.filter(quote -> quote.stock().key().equals("bytecore"))
				.findFirst()
				.orElseThrow()
				.quantity()).isEqualTo(1L);

		assertThat(gameService.sellStock(player.getId(), "bytecore", 1L)).isEqualTo("바이트코어 1주 매도");
		assertThat(player.getSecuritiesCash()).isEqualTo(99_508L);

		assertThat(gameService.buyMaxStock(player.getId(), "bytecore")).isEqualTo("바이트코어 1주 매수");
		assertThat(player.getSecuritiesCash()).isEqualTo(17_262L);
		assertThat(gameService.sellAllStock(player.getId(), "bytecore")).isEqualTo("바이트코어 1주 매도");
		assertThat(player.getSecuritiesCash()).isEqualTo(99_016L);
		assertThat(gameService.stockTradeHistories(player)).hasSize(4);
	}

	@Test
	@Transactional
	void pausedPlayerCanBuyAndSellStock() {
		Player player = playerRepository.save(new Player("paused-stock-trade-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000L);
		stockService.ensureMarketInitialized(player);
		player.pause();

		assertThat(gameService.buyStock(player.getId(), "bytecore", 1L)).contains("1주 매수");
		assertThat(stockService.ownedQuantity(player, "bytecore")).isEqualTo(1);
		assertThat(gameService.sellStock(player.getId(), "bytecore", 1L)).contains("1주 매도");
		assertThat(stockService.ownedQuantity(player, "bytecore")).isZero();
		assertThat(player.isPaused()).isTrue();
	}

	@Test
	@Transactional
	void pausedPlayerCanRepairRepayLoanAndDonate() {
		Player player = playerRepository.save(new Player("paused-property-action-test", "hash"));
		player.addCash(40_000_000L);
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "수리 테스트 원룸", 30_000_000L, 30_000_000L, 0L, 5));
		building.requestRepair();
		Loan loan = loanRepository.save(new Loan(player, building, 10_000_000L));
		player.pause();

		assertThat(gameService.repairBuilding(player.getId(), building.getId())).contains("수리 완료");
		assertThat(building.isRepairRequested()).isFalse();
		assertThat(gameService.repayLoan(player.getId(), loan.getId())).isEqualTo("대출상환 완료");
		assertThat(loanRepository.findById(loan.getId())).isEmpty();
		assertThat(gameService.donate(player.getId(), 1)).contains("기부 완료");
		assertThat(player.isPaused()).isTrue();
	}

	@Test
	@Transactional
	void stockBuyLimitRejectsImmediateTargetAndShortCash() {
		Player player = playerRepository.save(new Player("stock-limit-validate-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		long price = stockService.currentPriceForKey(player, "neonsoft");

		assertThat(stockLimitOrderService.createOrder(player.getId(), "neonsoft",
				StockLimitOrder.TYPE_BUY_LIMIT, price + 1, 1)).contains("즉시 체결");

		player.addSecuritiesCash(1_000L);
		assertThat(stockLimitOrderService.createOrder(player.getId(), "neonsoft",
				StockLimitOrder.TYPE_BUY_LIMIT, Math.max(1L, price - 100), 1_000)).contains("예수금 부족");
	}

	@Test
	@Transactional
	void stockBuyLimitPartiallyFillsAndKeepsRemainder() throws Exception {
		Player player = playerRepository.save(new Player("stock-limit-partial-test", "hash"));
		player.completeStory();
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		long price = stockService.currentPriceForKey(player, "neonsoft");
		player.addSecuritiesCash(stockService.projectedBuyCost(price, 2));
		StockLimitOrder order = stockLimitOrderRepository.save(new StockLimitOrder(
				player, "neonsoft", "네온소프트", StockLimitOrder.TYPE_BUY_LIMIT, price + 1_000, 100));

		String notice = stockLimitOrderService.processTriggeredOrders(player);

		assertThat(notice).contains("일부 체결");
		assertThat(stockService.ownedQuantity(player, "neonsoft")).isPositive();
		assertThat(stockLimitOrderRepository.findById(order.getId()).orElseThrow().getQuantity())
				.isLessThan(100L);
		assertThat(stockTradeHistoryRepository.findTop12ByPlayerOrderByElapsedDaysDescIdDesc(player))
				.singleElement().satisfies(trade -> assertThat(trade.isReservedOrder()).isTrue());
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String html = mockMvc.perform(get("/main?view=stocks&stockKey=neonsoft").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-trade-type=\"매수\"", "aria-label=\"예약 매수\"", "예약 주문 체결");
	}

	@Test
	@Transactional
	void legacyTradeHistoryWithoutReservedOrderFlagRendersAsRegularTrade() throws Exception {
		Player player = playerRepository.save(new Player("legacy-trade-source-test", "hash"));
		player.completeStory();
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		stockTradeHistoryRepository.save(new StockTradeHistory(
				player, "neonsoft", "네온소프트", "매수", 1, 100, 100, 0, 100, 100, 0));
		entityManager.flush();
		assertThat(jdbcTemplate.update("UPDATE stock_trade_history SET reserved_order = NULL WHERE player_id = ?",
				player.getId())).isEqualTo(1);
		entityManager.clear();

		StockTradeHistory legacyHistory = stockTradeHistoryRepository
				.findTop12ByPlayerOrderByElapsedDaysDescIdDesc(player).getFirst();
		assertThat(legacyHistory.isReservedOrder()).isFalse();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String html = mockMvc.perform(get("/main?view=stocks&stockKey=neonsoft").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

		assertThat(html).contains("data-trade-type=\"매수\"", "aria-label=\"매수\"")
				.doesNotContain("stock-trade-origin", "aria-label=\"예약 매수\"");
	}

	@Test
	@Transactional
	void stockMoneyOperationsRejectOverflowWithoutChangingBalances() {
		Player player = playerRepository.save(new Player("stock-overflow-test", "hash"));
		player.addCash(1_000_000L);
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		player.addSecuritiesCash(Long.MAX_VALUE);
		assertThat(gameService.depositSecuritiesCash(player.getId(), 1L)).isEqualTo("입금액 오류");
		assertThat(player.getCash()).isEqualTo(1_000_000L);
		assertThat(player.getSecuritiesCash()).isEqualTo(Long.MAX_VALUE);
		assertThat(player.spendCash(-1L)).isFalse();
		assertThat(player.getCash()).isEqualTo(1_000_000L);

		assertThat(gameService.buyStock(player.getId(), "bytecore", Long.MAX_VALUE)).isEqualTo("매수 수량 오류");
		assertThat(player.getSecuritiesCash()).isEqualTo(Long.MAX_VALUE);
	}

	@Test
	void securitiesWithdrawalWaitsForThePlayerLockAndReadsTheCommittedBalance() throws Exception {
		Player player = new Player("stock-concurrent-withdrawal-test", "hash");
		player.addSecuritiesCash(1_000);
		playerRepository.save(player);
		long playerId = player.getId();
		CompletableFuture<String> second = new TransactionTemplate(transactionManager).execute(status -> {
			assertThat(gameService.withdrawSecuritiesCash(playerId, 1_000)).contains("출금");
			var competing = CompletableFuture.supplyAsync(() -> gameService.withdrawSecuritiesCash(playerId, 1_000));
			assertThatThrownBy(() -> competing.get(300, TimeUnit.MILLISECONDS))
					.isInstanceOf(TimeoutException.class);
			return competing;
		});

		assertThat(second.get(5, TimeUnit.SECONDS)).contains("예수금 부족");
		assertThat(playerRepository.findById(playerId).orElseThrow().getSecuritiesCash()).isZero();
	}

	@Test
	@Transactional
	void staleTickRequestDoesNotAdvancePlayerTwice() {
		Player player = playerRepository.save(new Player("stale-tick-test", "hash"));
		player.completeStory();
		player.scheduleNoMonthlyStockNews();
		int renderedElapsedDays = player.getElapsedDays();

		gameService.tick(player.getId(), false, renderedElapsedDays);
		assertThat(player.getElapsedDays()).isEqualTo(renderedElapsedDays + 1);

		assertThat(gameService.tick(player.getId(), false, renderedElapsedDays)).isBlank();
		assertThat(player.getElapsedDays()).isEqualTo(renderedElapsedDays + 1);
	}

	@Test
	@Transactional
	void sharedTickAdvancesDateOnceAndUpdatesDueStockPrices() {
		Player player = playerRepository.save(new Player("shared-stock-tick-test", "hash"));
		player.unlockStockContent();
		player.scheduleNoMonthlyStockNews();
		stockService.ensureMarketInitialized(player);
		for (int i = 0; i < 4; i++) {
			player.advanceDay();
		}
		int elapsedDaysBeforeTick = player.getElapsedDays();
		long historyCountBeforeTick = stockPriceHistoryRepository.countByPlayer(player);

		gameService.tick(player.getId(), true);

		assertThat(player.getElapsedDays()).isEqualTo(elapsedDaysBeforeTick + 1);
		assertThat(stockPriceHistoryRepository.countByPlayer(player))
				.isEqualTo(historyCountBeforeTick + stockService.stocks().size());
	}

	@Test
	@Transactional
	void activeAuctionStopsTickBeforeDateAdvances() {
		Player player = playerRepository.save(new Player("auction-tick-gate-test", "hash"));
		AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
				player, "청주", 1, "원룸", "경매 원룸", 100_000_000L, 300_000L, 10));
		int elapsedDaysBeforeTick = player.getElapsedDays();

		assertThat(gameService.tick(player.getId(), false)).isEqualTo("AUCTION:" + auction.getId());
		assertThat(player.getElapsedDays()).isEqualTo(elapsedDaysBeforeTick);
	}

	@Test
	void naturalKeyUniqueConstraintsAreCreated() {
		Integer constraintCount = jdbcTemplate.queryForObject("""
				SELECT COUNT(*)
				FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
				WHERE CONSTRAINT_TYPE = 'UNIQUE'
				  AND CONSTRAINT_NAME IN (
				      'UK_OWNED_STOCK_PLAYER_KEY',
				      'UK_OWNED_SECRETARY_PLAYER_KEY',
				      'UK_OWNED_GIFT_PLAYER_KEY',
				      'UK_OWNED_LUXURY_PLAYER_KEY',
				      'UK_SECRETARY_TENANT_PLAYER_KEY',
				      'UK_GAME_EVENT_PLAYER_KEY',
				      'UK_PURCHASE_COOLDOWN_PLAYER_SLOT'
				  )
				""", Integer.class);

		assertThat(constraintCount).isEqualTo(7);
	}

	@Test
	@Transactional
	void stockProfitTextShowsPercentAndWonAmount() {
		Player player = playerRepository.save(new Player("stock-profit-text-test", "hash"));
		player.addCash(10_000_000L);
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		gameService.depositSecuritiesCash(player.getId(), 100_000L);
		gameService.buyStock(player.getId(), "bytecore", 1L);
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", 82_000L, 92_660L, 82_000L, 92_660L, 100L));

		assertThat(stockService.stockQuotes(player).stream()
				.filter(quote -> quote.stock().key().equals("bytecore"))
				.findFirst()
				.orElseThrow()
				.valuationProfitText()).isEqualTo("(+12.7%) +1만414원");
		assertThat(stockService.holdingSummary(player).totalProfitText()).isEqualTo("(+12.7%) +1만414원");
	}

	@Test
	@Transactional
	void reservedSellPartiallyFillsAndWaitsForLiquidityAndPrice() throws Exception {
		Player player = reservedSellPlayer("reserved-sell-partial", 10);
		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore", "TAKE_PROFIT", 51_700, 10))
				.contains("예약 등록");
		setReservedSellPrice(player, 61_100);
		var liquidity = stockLiquidityStateRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		liquidity.applyNetBuyChange(-(liquidity.getCapacity() - 3));
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(get("/main?view=stocks&stockKey=bytecore").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("조건 충족 · 현재 최대 3주 매도 가능")));
		assertThat(stockLimitOrderService.processTriggeredOrders(player)).contains("예약 일부 체결", "3주", "7주 대기");
		assertThat(stockLimitOrderService.ordersForStock(player, "bytecore")).singleElement()
				.satisfies(order -> assertThat(order.getQuantity()).isEqualTo(7));
		assertThat(stockService.ownedQuantity(player, "bytecore")).isEqualTo(7);
		assertThat(stockLimitOrderService.processTriggeredOrders(player)).isEmpty();
		assertThat(stockLimitOrderService.ordersForStock(player, "bytecore")).hasSize(1);
		mockMvc.perform(get("/main?view=stocks&stockKey=bytecore").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("조건 충족 · 매도 가능 물량 없음")));

		setReservedSellPrice(player, 50_000);
		assertThat(stockLimitOrderService.processTriggeredOrders(player)).isEmpty();
		assertThat(stockService.ownedQuantity(player, "bytecore")).isEqualTo(7);
		setReservedSellPrice(player, 61_100);
		assertThat(stockLimitOrderService.processTriggeredOrders(player)).contains("예약 체결", "7주");
		assertThat(stockLimitOrderService.ordersForStock(player, "bytecore")).isEmpty();
		assertThat(stockService.ownedQuantity(player, "bytecore")).isZero();
	}

	@ParameterizedTest
	@CsvSource({"STOP_LOSS,42300,37000", "TAKE_PROFIT,51700,61100"})
	@Transactional
	void reservedSellTriggersWhenPriceJumpsPastTarget(String type, long target, long marketPrice) {
		Player player = reservedSellPlayer("reserved-sell-gap-" + type, 5);
		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore", type, target, 5))
				.contains("예약 등록");
		assertThat(stockLimitOrderService.processTriggeredOrders(player)).isEmpty();
		setReservedSellPrice(player, marketPrice);

		assertThat(gameService.tickWithNotices(player.getId(), true, player.getElapsedDays()).notice())
				.contains("예약 체결", "5주");
		assertThat(stockLimitOrderService.ordersForStock(player, "bytecore")).isEmpty();
		assertThat(stockService.ownedQuantity(player, "bytecore")).isZero();
		assertThat(stockTradeHistoryRepository.findTop12ByPlayerOrderByElapsedDaysDescIdDesc(player))
				.singleElement().satisfies(trade -> {
					assertThat(trade.getQuantity()).isEqualTo(5);
					assertThat(trade.getPrice()).isCloseTo(marketPrice, org.assertj.core.data.Offset.offset(10L));
					assertThat(trade.isReservedOrder()).isTrue();
				});
	}

	@Test
	@Transactional
	void reservedSellRejectsQuantityAboveHoldings() {
		Player player = reservedSellPlayer("reserved-sell-quantity-guard", 10);
		long target = stockService.currentPriceForKey(player, "bytecore") + 1_000L;

		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
				StockLimitOrder.TYPE_TAKE_PROFIT, target, 11)).contains("보유 수량(10주)");
		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
				StockLimitOrder.TYPE_TAKE_PROFIT, target, 10)).contains("예약 등록");
	}

	@Test
	@Transactional
	void reservedOrderRejectsDuplicateTypeAndAllowsAnotherType() {
		Player player = reservedSellPlayer("reserved-duplicate-guard", 10);
		long price = stockService.currentPriceForKey(player, "bytecore");

		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
				StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 5)).contains("예약 등록");
		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
				StockLimitOrder.TYPE_TAKE_PROFIT, price + 2_000L, 5)).contains("이미 이 종목에 같은 유형");
		assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
				StockLimitOrder.TYPE_STOP_LOSS, price - 1_000L, 5)).contains("예약 등록");
	}

	@Test
	@Transactional
	void titleCollectionRecordsAndSelection() {
		Player player = playerRepository.save(new Player("title-collection-test", "hash"));
		var view = titleService.sync(player);
		assertThat(view.timeline()).isNotEmpty();
		assertThat(view.reputationTitles()).anyMatch(com.game.buildingstory.service.TitleService.TitleOption::earned);

		assertThat(titleService.select(player.getId(), "없는 칭호")).contains("획득하지 않은");
		String earnedTitle = view.reputationTitles().stream()
				.filter(com.game.buildingstory.service.TitleService.TitleOption::earned)
				.findFirst().orElseThrow().title();
		assertThat(titleService.select(player.getId(), earnedTitle)).contains("칭호 변경");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getSelectedTitle())
				.isEqualTo(earnedTitle);
		assertThat(titleService.sync(player).currentTitle()).isEqualTo(earnedTitle);

		assertThat(titleService.select(player.getId(), "")).contains("기본");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getSelectedTitle()).isNull();
	}

	@Test
	@Transactional
	void legacySaveGetsTitlesWithoutPromotion() {
		Player player = playerRepository.save(new Player("title-legacy-test", "hash"));
		for (int day = 0; day < 5; day++) {
			player.advanceDay();
		}
		player.addReputation(200);

		var view = titleService.sync(player);

		assertThat(view.promotionText()).isEmpty();
		assertThat(view.timeline()).isNotEmpty().allMatch(entry -> entry.dateText().equals("기존 기록"));
	}

	@Test
	@Transactional
	void companyActivityIsQuietAndAppearsInTimeline() {
		Player player = playerRepository.save(new Player("activity-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		// 활동은 두 번에 한 번꼴로만 나온다. 첫 활동이 나올 때까지 갱신한다.
		for (int update = 0; update < 100 && companyActivityRepository.count() == 0; update++) {
			companyActivityService.afterPriceUpdate(player);
		}

		var activities = companyActivityRepository.findAll();
		assertThat(activities).hasSize(1);
		var activity = activities.get(0);
		assertThat(companyActivityService.recent(player, activity.getStockKey())).hasSize(1);
		assertThat(companyActivityService.timeline(player, activity.getStockKey()))
				.anyMatch(entry -> entry.title().equals(activity.getTitle()));
	}

	/** 이어지는 사건은 중간에 무산될 수 있다. 확정되는 쪽만 확인할 때 쓴다. */
	private void withConfirmedChains(Runnable action) {
		var opened = stockNewsArticleRepository.findAll().stream()
				.filter(article -> article.getPlannedToHappen() != null).toList();
		opened.forEach(article -> org.springframework.test.util.ReflectionTestUtils.setField(article, "plannedToHappen", true));
		stockNewsArticleRepository.saveAll(opened);
		Object target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(companyEventChainService);
		Object original = org.springframework.test.util.ReflectionTestUtils.getField(target, "random");
		org.springframework.test.util.ReflectionTestUtils.setField(target, "random", new java.util.Random() {
			@Override public int nextInt(int bound) { return 0; }
		});
		try {
			action.run();
		} finally {
			org.springframework.test.util.ReflectionTestUtils.setField(target, "random", original);
		}
	}

	@Test
	@Transactional
	void companyEventChainAdvancesAndCloses() {
		Player player = playerRepository.save(new Player("event-chain-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		var chain = companyEventChainService.start(player, "bytecore",
				com.game.buildingstory.service.CompanyEventChainCatalog.ChainType.CONTRACT);
		assertThat(chain.getStage()).isEqualTo(1);
		assertThat(companyEventChainService.stageText(player, "bytecore")).isEqualTo("수주 결론 대기");
		assertThat(stockNewsArticleRepository.existsByPlayerAndEventKey(player, "bytecore-chain-contract-1")).isTrue();

		chain.scheduleNextStage(player.getElapsedDays());
		withConfirmedChains(() -> companyEventChainService.advanceDue(player));
		assertThat(chain.getStage()).isEqualTo(2);
		assertThat(stockNewsArticleRepository.existsByPlayerAndEventKey(player, "bytecore-chain-contract-2")).isTrue();

		chain.scheduleNextStage(player.getElapsedDays());
		companyEventChainService.advanceDue(player);
		assertThat(chain.getStage()).isEqualTo(3);
		assertThat(chain.isActive()).isFalse();
		assertThat(companyEventChainService.stageText(player, "bytecore")).isNull();
	}

	@Test
	void companyEventChainStagesStayUnderPriceCap() {
		for (var type : com.game.buildingstory.service.CompanyEventChainCatalog.ChainType.values()) {
			int stage1 = companyEventChainCatalog.stage(type, 1, true).priceBasisPoints();
			int stage2 = companyEventChainCatalog.stage(type, 2, true).priceBasisPoints();
			int stage3 = type.finalStage() >= 3
					? Math.max(Math.abs(companyEventChainCatalog.stage(type, 3, true).priceBasisPoints()),
							Math.abs(companyEventChainCatalog.stage(type, 3, false).priceBasisPoints()))
					: 0;
			int worst = Math.abs(stage1) + Math.abs(stage2) + stage3;
			assertThat(worst).isLessThanOrEqualTo(800);
		}
	}

	@Test
	@Transactional
	void specialEventBypassesNormalCapButKeepsTwoYearCooldown() {
		Player player = playerRepository.save(new Player("special-event-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		assertThat(companySpecialEventService.trigger(player, "bytecore",
				com.game.buildingstory.service.CompanySpecialEventCatalog.SpecialType.DISASTER)).isTrue();
		assertThat(stockCompanyNewsService.activePriceEffectPercent(player, "bytecore")).isEqualTo(-14.0);
		assertThat(stockNewsArticleRepository.findByPlayerAndRemainingPriceRefreshesGreaterThan(player, 0))
				.anyMatch(article -> article.isSpecialEvent()
						&& article.getPriceImpactBasisPoints() == -1_400);
		var disaster = stockNewsArticleRepository.findByPlayerAndRemainingPriceRefreshesGreaterThan(player, 0).stream()
				.filter(article -> article.isSpecialEvent() && article.getPriceImpactBasisPoints() == -1_400)
				.findFirst().orElseThrow();
		var view = gameService.stockNewsArticle(player, disaster.getId()).orElseThrow();
		assertThat(view.priceWindowText()).isEqualTo("다음 봉에 반영");
		assertThat(view.financialEffectText()).contains("현금 -", "매출 성장률 -4.00%p", "영업비용률 +2.00%p");
		disaster.consumePriceRefresh(player.getElapsedDays());
		assertThat(gameService.stockNewsArticle(player, disaster.getId()).orElseThrow().priceWindowText())
				.startsWith(com.game.buildingstory.domain.GameCalendar.dateText(player.getElapsedDays()) + " 봉에 반영");
		assertThat(companySpecialEventService.trigger(player, "bytecore",
				com.game.buildingstory.service.CompanySpecialEventCatalog.SpecialType.DISASTER)).isFalse();
	}

	@Test
	@Transactional
	void companyMilestoneBackfillsListingOnceAndProcessesLockup() {
		Player player = playerRepository.save(new Player("milestone-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		companyMilestoneService.ensureHistory(player, "bytecore");
		companyMilestoneService.ensureHistory(player, "bytecore");

		assertThat(companyActivityRepository.findAll())
				.filteredOn(activity -> activity.getStockKey().equals("bytecore")
						&& activity.getKind().equals("상장"))
				.hasSize(1);
		// 기존 상장 기업은 과거 상장 기록만 남기고 지난 락업을 재생하지 않는다.
		assertThat(companyMilestoneRepository.countByPlayer(player)).isEqualTo(1);

		companyMilestoneRepository.save(new com.game.buildingstory.domain.CompanyMilestone(
				player, "bytecore", com.game.buildingstory.domain.CompanyMilestone.KIND_LOCKUP,
				player.getElapsedDays(), false));
		companyMilestoneService.afterPriceUpdate(player);

		assertThat(companyActivityRepository.findAll())
				.anyMatch(activity -> activity.getStockKey().equals("bytecore")
						&& activity.getKind().equals("락업"));
	}

	@Test
	void companyBrandCatalogCoversEveryListedStock() {
		var catalog = new com.game.buildingstory.service.StockCatalog();
		assertThat(catalog.all()).allSatisfy(stock -> {
			assertThat(companyBrandCatalog.monogram(stock.key())).isNotBlank();
			assertThat(companyBrandCatalog.color(stock.key())).startsWith("#");
		});
	}

	@Test
	void companyProductsCoverEveryListedStock() {
		var catalog = new com.game.buildingstory.service.StockCatalog();
		assertThat(companyProductCatalog.count()).isEqualTo(31);
		assertThat(companyProductCatalog.products("player-company")).isEmpty();
		assertThat(companyProductCatalog.growthAdjustmentBasisPoints("player-company")).isZero();
		assertThat(catalog.all()).allSatisfy(stock -> {
			var products = companyProductCatalog.products(stock.key());
			assertThat(products).hasSize(2);
			assertThat(products.stream().mapToInt(product -> product.revenueShareBasisPoints()).sum())
					.isEqualTo(10_000);
			assertThat(companyProductCatalog.growthAdjustmentBasisPoints(stock.key()))
					.isBetween(-300, 300);
		});
		assertThat(companyProductCatalog.growthAdjustmentBasisPoints("goldenfood")).isEqualTo(-150);
		assertThat(companyProductCatalog.growthAdjustmentBasisPoints("cloudnine")).isEqualTo(300);
	}

	@Test
	@Transactional
	void productLifecycleInitializesAndTransitions() {
		Player player = playerRepository.save(new Player("product-lifecycle-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		productLifecycleService.ensureInitialized(player, "bytecore");
		productLifecycleService.ensureInitialized(player, "bytecore");
		var states = playerProductStateRepository.findByPlayerAndStockKeyOrderById(player, "bytecore");
		assertThat(states).hasSize(2);
		assertThat(states.stream().map(state -> state.getStage()).distinct()).hasSize(2);

		var state = states.get(0);
		String originalStage = state.getStage();
		state.schedule(player.getElapsedDays());
		productLifecycleService.afterPriceUpdate(player);
		if ("GROWTH".equals(originalStage)) {
			assertThat(state.getStage()).isEqualTo("MATURE");
		} else if ("MATURE".equals(originalStage)) {
			assertThat(state.getStage()).isEqualTo("DECLINE");
		} else {
			assertThat(state.isActive()).isFalse();
			assertThat(playerProductStateRepository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, "bytecore"))
					.hasSize(2);
		}

		productLifecycleService.ensureInitialized(player, "player-company");
		assertThat(playerProductStateRepository.findByPlayerAndStockKeyOrderById(player, "player-company")).isEmpty();
		assertThat(productLifecycleService.growthAdjustmentBasisPoints(player, "player-company")).isZero();
	}

	@Test
	@Transactional
	void productLifecycleGrowthAdjustmentFollowsStages() {
		Player player = playerRepository.save(new Player("product-growth-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		productLifecycleService.ensureInitialized(player, "bytecore");
		for (var state : playerProductStateRepository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, "bytecore")) {
			state.schedule(player.getElapsedDays());
		}
		productLifecycleService.afterPriceUpdate(player);
		int adjustment = productLifecycleService.growthAdjustmentBasisPoints(player, "bytecore");
		assertThat(adjustment).isBetween(-300, 300);
	}

	@Test
	@Transactional
	void productLifecycleSurvivesTwentyYears() {
		Player player = playerRepository.save(new Player("product-20y-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		var stocks = new com.game.buildingstory.service.StockCatalog().all();
		stocks.forEach(stock -> productLifecycleService.ensureInitialized(player, stock.key()));
		for (int step = 0; step < 20 * 365 / 5; step++) {
			for (int day = 0; day < 5; day++) {
				player.advanceDay();
			}
			productLifecycleService.afterPriceUpdate(player);
		}

		StringBuilder report = new StringBuilder("# Product lifecycle 20y\n\n");
		report.append("|Company|Products|Adjustment|\n|---|---|---:|\n");
		for (var stock : stocks) {
			var active = playerProductStateRepository
					.findByPlayerAndStockKeyAndActiveTrueOrderById(player, stock.key());
			assertThat(active).as(stock.name() + " active products").hasSize(2);
			assertThat(active.stream().mapToInt(state -> state.getShareBasisPoints()).sum())
					.as(stock.name() + " share sum").isEqualTo(10_000);
			int adjustment = productLifecycleService.growthAdjustmentBasisPoints(player, stock.key());
			assertThat(adjustment).isBetween(-300, 300);
			String products = active.stream()
					.map(state -> state.getName() + " (" + state.getStage() + " "
							+ Math.round(state.getShareBasisPoints() / 100f) + "% " + state.getOutcome() + ")")
					.collect(java.util.stream.Collectors.joining(", "));
			report.append("|").append(stock.name()).append("|").append(products)
					.append("|").append(adjustment).append("bp|\n");
		}
		try {
			java.nio.file.Files.createDirectories(java.nio.file.Path.of("build", "reports"));
			java.nio.file.Files.writeString(
					java.nio.file.Path.of("build", "reports", "product-lifecycle-20y.md"),
					report.toString(), java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.IOException exception) {
			throw new IllegalStateException(exception);
		}
		assertThat(companyActivityRepository.findAll().stream()
				.filter(activity -> activity.getKind().equals("제품"))
				.count()).isGreaterThan(0);
		var allActive = playerProductStateRepository.findAll().stream()
				.filter(com.game.buildingstory.domain.PlayerProductState::isActive)
				.toList();
		assertThat(allActive.stream()
				.filter(state -> state.getStage().equals("GROWTH"))
				.count()).isGreaterThan(0);
		assertThat(allActive.stream()
				.filter(state -> state.getStage().equals("DECLINE"))
				.count()).isLessThan(allActive.size());
	}

	@Test
	@Transactional
	void companyNewsFrequencyStaysInTargetBand() {
		Player player = playerRepository.save(new Player("news-frequency-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		for (int step = 0; step < 20 * 365 / 5; step++) {
			for (int day = 0; day < 5; day++) {
				player.advanceDay();
			}
			stockCompanyNewsService.publishDueNews(player);
			stockCompanyNewsService.afterPriceUpdate(player);
		}

		long companyArticles = stockNewsArticleRepository.findAll().stream()
				.filter(article -> article.getCategory() == com.game.buildingstory.service.StockNewsCategory.COMPANY)
				.count();
		double perYear = companyArticles / 20.0;
		assertThat(perYear).as("company articles per year").isBetween(3.4, 7.0);
	}

	@Test
	@Transactional
	void npcCompanySystemsSkipPlayerCompany() {
		Player player = playerRepository.save(new Player("npc-skip-player-company", "hash"));
		player.unlockStockContent();

		assertThat(companySpecialEventService.trigger(player, "player-company",
				com.game.buildingstory.service.CompanySpecialEventCatalog.SpecialType.DISASTER)).isFalse();
		assertThatThrownBy(() -> companyEventChainService.start(player, "player-company",
				com.game.buildingstory.service.CompanyEventChainCatalog.ChainType.CONTRACT))
				.isInstanceOf(IllegalArgumentException.class);
		companyMilestoneService.ensureHistory(player, "player-company");
		assertThat(companyMilestoneRepository.findByPlayerAndStockKeyAndKind(
				player, "player-company", "LISTING")).isEmpty();
	}

	@Test
	@Transactional
	void earningsSurpriseFrequencyOverTwentyYears() {
		Player player = playerRepository.save(new Player("earnings-frequency-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		for (int day = 0; day < 20 * 365; day++) {
			player.advanceDay();
			listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		}

		var reports = listedCompanyQuarterlyReportRepository.findAll();
		long big = reports.stream()
				.filter(report -> Math.abs(report.getEarningsSurpriseBasisPoints()) >= 2_500)
				.count();
		int maxSurprise = reports.stream()
				.mapToInt(report -> Math.abs(report.getEarningsSurpriseBasisPoints()))
				.max().orElse(0);
		long over10 = reports.stream()
				.filter(report -> Math.abs(report.getEarningsSurpriseBasisPoints()) >= 1_000).count();
		long earningsActivities = companyActivityRepository.findAll().stream()
				.filter(activity -> activity.getKind().equals("실적"))
				.count();
		long bigActivities = companyActivityRepository.findAll().stream()
				.filter(activity -> activity.getKind().equals("실적")
						&& activity.getTitle().contains("어닝"))
				.count();
		String reportText = "# Earnings surprise frequency (20y)\n\n"
				+ "- reports: " + reports.size() + "\n"
				+ "- |surprise| >= 25%: " + big + "\n"
				+ "- share: " + String.format(java.util.Locale.ROOT, "%.2f%%", big * 100.0 / Math.max(1, reports.size())) + "\n"
				+ "- earnings activities: " + earningsActivities + "\n";
		try {
			java.nio.file.Files.createDirectories(java.nio.file.Path.of("build", "reports"));
			java.nio.file.Files.writeString(
					java.nio.file.Path.of("build", "reports", "earnings-surprise-20y.md"),
					reportText, java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.IOException exception) {
			throw new IllegalStateException(exception);
		}
		assertThat(reports).isNotEmpty();
		assertThat(big).isPositive();
		assertThat(bigActivities).isEqualTo(big);
		// 기세가 바뀐 분기에는 예상이 크게 빗나가므로 일회성 손익만 있을 때보다 조금 잦다.
		assertThat(big * 100.0 / reports.size()).isLessThan(3.5);
	}

	@Test
	@Transactional
	void chainArticlesDoNotConsumeNormalNewsSlots() {
		Player player = playerRepository.save(new Player("chain-slot-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		var chain = companyEventChainService.start(player, "bytecore",
				com.game.buildingstory.service.CompanyEventChainCatalog.ChainType.CONTRACT);
		chain.scheduleNextStage(player.getElapsedDays());
		withConfirmedChains(() -> companyEventChainService.advanceDue(player));

		assertThat(stockCompanyNewsService.activeArticleCount(player)).isPositive();
		assertThat(stockCompanyNewsService.activeNormalArticleCount(player)).isZero();
	}

	@Test
	@Transactional
	void staleStockPriceRejectsOrderBeforeExecution() {
		Player player = playerRepository.save(new Player("stale-price-order-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000_000L);
		stockService.ensureMarketInitialized(player);
		var quote = stockService.selectedStockQuote(player, "bytecore");

		var result = stockService.buyStockResult(player, "bytecore", 1L, quote.currentPrice() + 1L);

		assertThat(result.succeeded()).isFalse();
		assertThat(result.message()).contains("시세가 갱신되었습니다");
		assertThat(ownedStockRepository.findByPlayerAndStockKey(player, "bytecore")).isEmpty();

		var buy = stockService.buyStockResult(player, "bytecore", 1L, quote.currentPrice());
		assertThat(buy.succeeded()).isTrue();
		var staleSell = stockService.sellStockResult(player, "bytecore", 1L, quote.currentPrice() + 1L);
		assertThat(staleSell.succeeded()).isFalse();
		assertThat(ownedStockRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow().getQuantity()).isEqualTo(1L);
	}

	@Test
	@Transactional
	void stockOrderEndpointAsksBeforeExecutingAtChangedPrice() throws Exception {
		Player player = playerRepository.save(new Player("order-price-confirm-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000_000L);
		stockService.ensureMarketInitialized(player);
		long currentPrice = stockService.currentPriceForKey(player, "bytecore");
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/stocks/bytecore/order")
						.param("side", "buy")
						.param("quantity", "1")
						.param("expectedPrice", String.valueOf(currentPrice + 1L))
						.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PRICE_CHANGED"))
				.andExpect(jsonPath("$.currentPrice").value(currentPrice));

		assertThat(ownedStockRepository.findByPlayerAndStockKey(player, "bytecore")).isEmpty();
	}

	@Test
	@Transactional
	void stockOrderEndpointReturnsTheFinishedTradeOnlyWhenItSucceeds() throws Exception {
		Player player = playerRepository.save(new Player("order-trade-slip-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000_000L);
		stockService.ensureMarketInitialized(player);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/stocks/bytecore/order").param("side", "buy").param("quantity", "10").session(session))
				.andExpect(jsonPath("$.status").value("SUCCESS"))
				.andExpect(jsonPath("$.trade.sell").value(false))
				.andExpect(jsonPath("$.trade.quantity").value(10));
		var sold = mockMvc.perform(post("/stocks/bytecore/order").param("side", "sell").param("quantity", "4").session(session))
				.andExpect(jsonPath("$.trade.sell").value(true))
				.andExpect(jsonPath("$.trade.quantity").value(4));
		var history = stockTradeHistoryRepository.findFirstByPlayerOrderByIdDesc(player).orElseThrow();
		sold.andExpect(jsonPath("$.trade.amount").value(history.getNetAmount()))
				.andExpect(jsonPath("$.trade.profit").value(history.getRealizedProfit()));
		mockMvc.perform(post("/stocks/bytecore/order").param("side", "sell").param("quantity", "999").session(session))
				.andExpect(jsonPath("$.status").value("FAILED"))
				.andExpect(jsonPath("$.trade").doesNotExist());
	}

	@Test
	@Transactional
	void currentMarketFragmentRendersOffersForPartialRefresh() throws Exception {
		Player player = playerRepository.save(new Player("market-fragment-test", "hash"));
		gameService.completeStory(player.getId());
		gameService.ensureOffers(player);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String fragment = mockMvc.perform(get("/market/current").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(fragment).contains("market-panel", "market-card", "name=\"mode\"");
	}

	@Test
	@Transactional
	void stockPricePanelRendersQuoteWithoutReplacingOrderForm() throws Exception {
		Player player = playerRepository.save(new Player("stock-price-fragment", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String fragment = mockMvc.perform(get("/stocks/price-panel").param("stockKey", "bytecore").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(fragment).contains("data-stock-price-update", "data-stock-key=\"bytecore\"",
				"data-stock-chart-region", "data-price-rows", "\"key\":\"bytecore\"",
				"data-price-field=\"current\"").doesNotContain("data-stock-order-form");
		mockMvc.perform(get("/stocks/price-panel").param("stockKey", "bytecore"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@Transactional
	void stockTickRefreshesOnlyNewsAndChartOnNewIpoNewsWithoutPriceUpdate() throws Exception {
		Player player = playerRepository.save(new Player("tick-new-ipo-news", "hash"));
		// 같은 날 우연히 입주·퇴거·수리가 생기면 화면 전체를 새로 그리므로 막아 둔다.
		player.updateTestChances(0, 0, 0);
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		player.markStockUnlockNoticeShown();
		player.scheduleNoMonthlyMarketNews();
		player.scheduleNoMonthlyStockNews();
		player.resume();
		stockService.ensureMarketInitialized(player);
		int before = player.getElapsedDays();
		int priceDay = stockService.lastMarketUpdateDay(player);
		npcCompanyListingRepository.save(new com.game.buildingstory.domain.NpcCompanyListing(player, "solidcell", before + 121));
		var session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/tick").param("view", "stocks").param("expectedElapsedDays", String.valueOf(before)).session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.refresh").value(false))
				.andExpect(jsonPath("$.stockNewsRefresh").value(true))
				.andExpect(jsonPath("$.stockPriceRefresh").value(false))
				.andExpect(jsonPath("$.elapsedDays").value(before + 1));
		String fragment = mockMvc.perform(get("/stocks/price-panel").param("stockKey", "bytecore")
						.param("news", "true").session(session))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(fragment).contains("data-stock-news-panel", "data-stock-news-category=\"ipo\"",
				"data-stock-news-detail", "data-stock-chart-region").doesNotContain("data-stock-order-form");
		assertThat(stockService.lastMarketUpdateDay(player)).isEqualTo(priceDay);
		assertThat(stockNewsArticleRepository.findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(player))
				.anyMatch(article -> article.getPublishedElapsedDays() == before + 1
						&& article.getCategory() == com.game.buildingstory.service.StockNewsCategory.IPO);
	}

	private Player reservedSellPlayer(String username, long shares) {
		Player player = playerRepository.save(new Player(username, "hash"));
		player.completeStory();
		player.unlockStockContent();
		player.scheduleNoMonthlyMarketNews();
		player.scheduleNoMonthlyStockNews();
		stockService.ensureMarketInitialized(player);
		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		assertThat(company.transferMarketSharesToPlayer(shares)).isTrue();
		var holding = new OwnedStock(player, "bytecore");
		holding.buy(shares, 47_000 * shares);
		ownedStockRepository.save(holding);
		setReservedSellPrice(player, 47_000);
		return player;
	}

	private void setReservedSellPrice(Player player, long price) {
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "bytecore", price, price, price, price, 1));
		stockLiquidityService.rebase(player, "bytecore");
	}

	@Test
	@Transactional
	void stockAccountingIncludesFeesAndAllocatesCostBasisOnPartialSale() {
		Player player = playerRepository.save(new Player("stock-accounting-test", "hash"));
		player.addCash(1_000_000L);
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		gameService.depositSecuritiesCash(player.getId(), 500_000L);
		gameService.buyStock(player.getId(), "bytecore", 2L);
		gameService.sellStock(player.getId(), "bytecore", 1L);

		var holding = ownedStockRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		assertThat(holding.getQuantity()).isEqualTo(1L);
		assertThat(holding.getTotalCostBasis()).isEqualTo(82_246L);
		assertThat(holding.getAveragePrice()).isEqualTo(82_246L);

		var histories = stockTradeHistoryRepository
				.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 1);
		assertThat(histories).hasSize(2);
		assertThat(histories.get(0).getTradeType()).isEqualTo("매도");
		assertThat(histories.get(0).getCostBasis()).isEqualTo(82_246L);
		assertThat(histories.get(0).getRealizedProfit()).isEqualTo(-492L);
		assertThat(histories.get(1).getCostBasis()).isEqualTo(164_492L);
		assertThat(histories).noneMatch(StockTradeHistory::isReservedOrder);

		var summary = stockService.holdingSummary(player);
		assertThat(summary.totalProfit()).isEqualTo(-246L);
		assertThat(summary.totalRealizedProfit()).isEqualTo(-492L);
		assertThat(summary.totalFees()).isEqualTo(738L);
	}

	@Test
	@Transactional
	void listedCompaniesInitializeWithConservedShareComposition() {
		Player player = playerRepository.save(new Player("listed-company-init-test", "hash"));
		player.unlockStockContent();

		stockService.ensureMarketInitialized(player);

		assertThat(listedCompanyRepository.findByPlayer(player)).hasSize(15);
		var safeCompany = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		assertThat(safeCompany.getIssuedShares()).isEqualTo(300_000_000L);
		assertThat(safeCompany.getFounderShares()).isEqualTo(120_000_000L);
		assertThat(safeCompany.getInstitutionalShares()).isEqualTo(60_000_000L);
		assertThat(safeCompany.getMarketParticipantShares()).isEqualTo(120_000_000L);
		assertThat(safeCompany.getCorporatePlayerShares()).isZero();
		assertThat(safeCompany.hasConservedShares(0)).isTrue();
		assertThat(safeCompany.hasBalancedFinancialPosition()).isTrue();

		var aggressiveCompany = listedCompanyRepository.findByPlayerAndStockKey(player, "cloudnine").orElseThrow();
		assertThat(aggressiveCompany.getFounderShares()).isEqualTo(6_000_000L);
		assertThat(aggressiveCompany.getInstitutionalShares()).isEqualTo(4_500_000L);
		assertThat(aggressiveCompany.getMarketParticipantShares()).isEqualTo(19_500_000L);
		assertThat(aggressiveCompany.hasConservedShares(0)).isTrue();
		assertThat(aggressiveCompany.hasBalancedFinancialPosition()).isTrue();
	}

	@Test
	@Transactional
	void stockTradesMoveSharesWithoutChangingIssuedShareTotal() {
		Player player = playerRepository.save(new Player("listed-company-trade-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000L);
		stockService.ensureMarketInitialized(player);

		assertThat(stockService.buyStock(player, "bytecore", 3L)).isEqualTo("바이트코어 3주 매수");
		var companyAfterBuy = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var holdingAfterBuy = ownedStockRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		assertThat(companyAfterBuy.getMarketParticipantShares()).isEqualTo(119_999_997L);
		assertThat(companyAfterBuy.hasConservedShares(holdingAfterBuy.getQuantity())).isTrue();

		assertThat(stockService.sellStock(player, "bytecore", 2L)).isEqualTo("바이트코어 2주 매도");
		var companyAfterSell = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var holdingAfterSell = ownedStockRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		assertThat(companyAfterSell.getMarketParticipantShares()).isEqualTo(119_999_999L);
		assertThat(companyAfterSell.hasConservedShares(holdingAfterSell.getQuantity())).isTrue();
	}

	@Test
	@Transactional
	void stockOrderCannotExceedCurrentLiquidity() {
		Player player = playerRepository.save(new Player("stock-liquidity-limit-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000_000_000L);
		stockService.ensureMarketInitialized(player);

		assertThat(stockService.buyStock(player, "bytecore", 900_001L))
				.isEqualTo("매수 유동성 부족 · 현재 체결 가능 900000주");
		assertThat(ownedStockRepository.findByPlayerAndStockKey(player, "bytecore")).isEmpty();
	}

	@Test
	@Transactional
	void actualQuarterSettlementPaysDividendAndAppliesExDividendPrice() {
		Player player = playerRepository.save(new Player("stock-dividend-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(100_000_000L);
		stockService.ensureMarketInitialized(player);
		assertThat(stockService.buyStock(player, "bytecore", 100L)).isEqualTo("바이트코어 100주 매수");
		long priceBeforeSettlement = stockPriceHistoryRepository
				.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, "bytecore")
				.orElseThrow().getClosePrice();
		long cashBeforeSettlement = player.getSecuritiesCash();
		for (int day = 0; day < 90; day++) {
			player.advanceDay();
		}

		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);

		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var report = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company).getFirst();
		assertThat(report.getDividendPerShare()).isPositive();
		assertThat(player.getSecuritiesCash())
				.isEqualTo(cashBeforeSettlement + report.getDividendPerShare() * 100L);
		assertThat(stockPriceHistoryRepository
				.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, "bytecore")
				.orElseThrow().getClosePrice())
				.isEqualTo(priceBeforeSettlement - report.getDividendPerShare());
		assertThat(stockTradeHistoryRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 1))
				.anyMatch(history -> history.getTradeType().equals("배당"));
	}

	@Test
	@Transactional
	void npcAnnualDividendPolicyPublishesOnceAndChangesTheFollowingQuarters() throws Exception {
		Player player = playerRepository.save(new Player("npc-dividend-policy-test", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		player.addSecuritiesCash(1_000_000L);
		assertThat(stockService.buyStock(player, "bytecore", 1L)).isEqualTo("바이트코어 1주 매수");
		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		for (int target : new int[]{91, 182, 274}) {
			while (player.getElapsedDays() < target) player.advanceDay();
			listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
			assertThat(company.getDividendPayoutBasisPoints()).isEqualTo(2_500);
		}
		while (player.getElapsedDays() < 366) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isZero();
		var lastYear = listedCompanyFinancialService.latestReport(company).orElseThrow();
		assertThat(lastYear.getAppliedDividendPayoutBasisPoints()).isEqualTo(2_500);
		assertThat(lastYear.getNextDividendPayoutBasisPoints()).isEqualTo(3_000);
		assertThat(company.getDividendPayoutBasisPoints()).isEqualTo(3_000);
		var disclosed = stockNewsArticleRepository
				.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(player, 366)
				.stream().filter(article -> article.getEventKey().equals("npc-dividend-policy:bytecore:3")).toList();
		assertThat(disclosed).singleElement().satisfies(article -> {
			assertThat(article.getFirstParagraph()).contains("사유");
			assertThat(article.getPriceImpactBasisPoints()).isZero();
		});
		while (player.getElapsedDays() < 456) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		var newQuarter = listedCompanyFinancialService.latestReport(company).orElseThrow();
		assertThat(newQuarter.getAppliedDividendPayoutBasisPoints()).isEqualTo(3_000);
		assertThat(newQuarter.getNextDividendPayoutBasisPoints()).isNull();

		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String html = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("배당 이력", "2년 (부분)", "25% → 30%", "2년 1분기부터",
				"data-stock-order-context=\"bytecore\"", "stock-trade-history-head",
				"data-stock-news-panel", "data-stock-holdings-table", "data-game-page-complete");
	}

	@Test
	@Transactional
	void listedCompanyMarketCapsStayAboveLateSeoulPersonalCapitalScale() {
		Player player = playerRepository.save(new Player("listed-company-market-cap-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		var quotes = stockService.stockQuotes(player);
		long minimumMarketCap = quotes.stream()
				.mapToLong(quote -> quote.currentPrice() * quote.stock().issuedShares())
				.min()
				.orElseThrow();
		long maximumMarketCap = quotes.stream()
				.mapToLong(quote -> quote.currentPrice() * quote.stock().issuedShares())
				.max()
				.orElseThrow();

		assertThat(minimumMarketCap).isEqualTo(1_520_000_000_000L);
		assertThat(maximumMarketCap).isEqualTo(24_600_000_000_000L);
	}

	@Test
	@Transactional
	void stockQuotesIncludeCompanyOverviewRecentEarningsAndValuation() {
		Player player = playerRepository.save(new Player("stock-company-detail-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);

		var quotes = stockService.stockQuotes(player);
		assertThat(quotes).hasSize(15);
		assertThat(quotes).allSatisfy(quote -> {
			assertThat(quote.companyDetail().chiefExecutive()).isNotBlank();
			assertThat(quote.companyDetail().mainRevenueSource()).isNotBlank();
			assertThat(quote.companyDetail().recentQuarters()).hasSize(4);
			assertThat(quote.companyDetail().cashText()).isNotBlank();
			assertThat(quote.companyDetail().earningsPerShareText()).isNotBlank();
			assertThat(quote.companyDetail().priceEarningsRatioText()).isNotBlank();
		});
	}

	@Test
	@Transactional
	void appointedExecutivePersistsAndAppearsInStockOverview() throws Exception {
		Player player = playerRepository.save(new Player("stock-appointed-executive", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		company.appointChiefExecutive("권유정");
		listedCompanyRepository.saveAndFlush(company);
		assertThat(jdbcTemplate.queryForObject("select chief_executive_override from listed_company where id = ?",
				String.class, company.getId())).isEqualTo("권유정");

		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		String html = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		assertThat(html).contains("권유정").doesNotContain("한도윤");
	}

	@Test
	@Transactional
	void npcCompanyAgeAdvancesAndDividendForecastMatchesStockList() {
		Player player = playerRepository.save(new Player("stock-finance-outlook", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var initial = stockService.selectedStockQuote(player, "bytecore");
		assertThat(initial.companyDetail().foundedText()).isEqualTo("22년차");
		assertThat(initial.companyDetail().valuationBasisText()).isEqualTo("초기 기준 실적");
		assertThat(initial.companyDetail().balanceComparisonPeriod()).isNotBlank();

		company.reviseExpectedResults(company.getExpectedRevenue(), -1);
		var negativeForecast = stockService.selectedStockQuote(player, "bytecore");
		assertThat(negativeForecast.companyDetail().forecastNetIncomeText()).isEqualTo("-1원");
		assertThat(negativeForecast.expectedDividendPerShareText()).isEqualTo("무배당 예상");
		var negativeListQuote = stockService.stockListQuotes(player).stream()
				.filter(quote -> quote.stock().key().equals("bytecore")).findFirst().orElseThrow();
		assertThat(negativeListQuote.projectedDividendYield()).isZero();

		for (int day = 0; day < 365; day++) player.advanceDay();
		assertThat(stockService.selectedStockQuote(player, "bytecore").companyDetail().foundedText()).isEqualTo("23년차");
	}

	@Test
	@Transactional
	void stockNewsReportsActualFinancialChangesWhenPendingEffectsAreCapped() {
		Player player = playerRepository.save(new Player("stock-news-financial-limit", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var listed = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		listed.registerCompanyOperatingImpact(-2_450, 1_950);
		long cash = listed.getCash();
		long debt = listed.getDebt();
		var chain = companyEventChainService.start(player, "bytecore",
				com.game.buildingstory.service.CompanyEventChainCatalog.ChainType.OWNER);
		player.advanceDay();
		chain.scheduleNextStage(player.getElapsedDays());
		withConfirmedChains(() -> companyEventChainService.advanceDue(player));

		var confirmation = stockNewsArticleRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player,
				"bytecore-chain-owner-1:confirmed").orElseThrow();
		assertThat(listed.getPendingCompanyRevenueImpactBasisPoints()).isEqualTo(-2_500);
		assertThat(listed.getPendingCompanyOperatingExpenseImpactBasisPoints()).isEqualTo(2_000);
		assertThat(confirmation.getAppliedCompanyCashChange()).isEqualTo(listed.getCash() - cash);
		assertThat(confirmation.getAppliedCompanyDebtChange()).isEqualTo(listed.getDebt() - debt);
		assertThat(stockService.newsArticle(player, confirmation.getId()).orElseThrow().financialEffectText())
				.contains("매출 성장률 -0.50%p", "영업비용률 +0.50%p");
	}

	@Test
	@Transactional
	void stockNewsKeepsOneListedDividendArticleWithSeparateChartDatesAndActualExDividend() {
		Player player = playerRepository.save(new Player("stock-news-listed-dividend", "hash"));
		player.unlockStockContent();
		var company = workspaceCompanyRepository.save(new com.game.buildingstory.domain.PlayerCompany(
				player, "Audit Test", "AI Test", 100_000_000L, 100_000_000L, 10_000L, 0));
		var listing = new com.game.buildingstory.domain.CompanyListing(company, "player-company", 25, 180, 1_000L);
		listing.advancePreparationMonth(1);
		listing.completeListing(100_000_000L, 10_000L, 2_500L, 25_000_000L, 210, 0, -1);
		companyListingRepository.save(listing);
		while (player.getElapsedDays() < 220) player.advanceDay();
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "player-company", 10_000, 10_000, 10_000, 10_000, 1));
		var report = companyQuarterlyReportRepository.save(new com.game.buildingstory.domain.CompanyQuarterlyReport(
				company, 1, 6, 80_000_000L, 60_000_000L, 20_000_000L, 0, 20_000_000L, company.getCorporateCash(), 0, 0));
		companyNewsService.recordQuarterlyPerformance(company, report);
		var initial = stockService.newsArticles(player).getFirst();
		assertThat(stockService.markNewsRead(player, initial.id())).isTrue();
		while (player.getElapsedDays() < 225) player.advanceDay();
		var price = stockPriceHistoryRepository.save(new StockPriceHistory(player, "player-company", 10_000, 10_000, 10_000, 10_000, 1));
		stockMarketNewsService.publish(player, "market-fiscal-stimulus", 0);
		assertThat(stockService.newsArticles(player).getFirst().id()).isNotEqualTo(initial.id());
		player.advanceDay();
		long cash = player.getCash();
		assertThat(companyFinanceService.decideDividend(player.getId(), 10, 0)).contains("배당 완료");
		assertThat(stockService.hasNewsPublishedToday(player)).isTrue();
		assertThat(player.getCash() - cash).isEqualTo(2_000_000L);
		assertThat(price.getClosePrice()).isEqualTo(9_800L);
		var feed = stockService.newsArticles(player);
		var update = feed.getFirst();
		assertThat(feed.stream().filter(article -> "player-company".equals(article.stockKey()))).hasSize(1);
		assertThat(update.id()).isEqualTo(initial.id());
		assertThat(update.unread()).isTrue();
		assertThat(update.publicationDateText()).isEqualTo(initial.publicationDateText());
		assertThat(update.dividendUpdateDateText()).isNotEqualTo(update.publicationDateText());
		assertThat(update.priceWindowText()).contains("배당락", "200원 하향 조정");
		var spec = stockService.stocks(player).stream().filter(stock -> stock.key().equals("player-company")).findFirst().orElseThrow();
		var candles = stockChartDataService.points(player, spec, null);
		assertThat(candles.getFirst().news()).anyMatch(news -> news.id().equals(initial.id()) && news.title().contains("실적 확정"));
		assertThat(candles.getLast().news()).anyMatch(news -> news.id().equals(initial.id())
				&& news.dividendUpdate() && news.title().contains("배당 확정") && news.date().equals(update.dividendUpdateDateText()));
	}

	@Test
	@Transactional
	void decidingNoDividendDoesNotMarkADividendOnTheChart() {
		Player player = playerRepository.save(new Player("stock-no-dividend", "hash"));
		player.unlockStockContent();
		var company = workspaceCompanyRepository.save(new com.game.buildingstory.domain.PlayerCompany(
				player, "No Dividend", "AI Test", 100_000_000L, 100_000_000L, 10_000L, 0));
		var listing = new com.game.buildingstory.domain.CompanyListing(company, "player-company", 25, 180, 1_000L);
		listing.advancePreparationMonth(1);
		listing.completeListing(100_000_000L, 10_000L, 2_500L, 25_000_000L, 210, 0, -1);
		companyListingRepository.save(listing);
		while (player.getElapsedDays() < 220) player.advanceDay();
		stockPriceHistoryRepository.save(new StockPriceHistory(player, "player-company", 10_000, 10_000, 10_000, 10_000, 1));
		var report = companyQuarterlyReportRepository.save(new com.game.buildingstory.domain.CompanyQuarterlyReport(
				company, 1, 6, 80_000_000L, 60_000_000L, 20_000_000L, 0, 20_000_000L, company.getCorporateCash(), 0, 0));
		companyNewsService.recordQuarterlyPerformance(company, report);
		player.advanceDay();
		companyFinanceService.decideDividend(player.getId(), 0, 0);

		assertThat(companyQuarterlyReportRepository.findById(report.getId()).orElseThrow().isDividendDecided()).isTrue();
		var spec = stockService.stocks(player).stream().filter(stock -> stock.key().equals("player-company")).findFirst().orElseThrow();
		assertThat(stockChartDataService.points(player, spec, null)).allSatisfy(point ->
				assertThat(point.news()).noneMatch(news -> news.dividendUpdate()));
	}

	@Test
	@Transactional
	void playerCompanyAgeUsesFoundingAnniversaryNotListingDate() {
		Player player = playerRepository.save(new Player("stock-player-company-age", "hash"));
		player.unlockStockContent();
		var company = workspaceCompanyRepository.save(new com.game.buildingstory.domain.PlayerCompany(
				player, "Age Test", "AI Test", 100_000_000L, 100_000_000L, 10_000L, 40));
		var listing = new com.game.buildingstory.domain.CompanyListing(company, "player-company", 25, 180, 1_000L);
		listing.advancePreparationMonth(1);
		listing.completeListing(100_000_000L, 10_000L, 2_500L, 25_000_000L, 210, 0, -1);
		companyListingRepository.save(listing);
		while (player.getElapsedDays() < 404) player.advanceDay();

		var before = stockService.selectedStockQuote(player, "player-company");
		assertThat(before.companyDetail().foundedText()).startsWith("1년차");
		assertThat(before.listingDateText()).isEqualTo(com.game.buildingstory.domain.GameCalendar.dateText(210));
		player.advanceDay();
		assertThat(stockService.selectedStockQuote(player, "player-company").companyDetail().foundedText()).startsWith("2년차");
	}

	@Test
	@Transactional
	void confirmedIndustryCostNewsChangesTheNamedExpenseAndDoesNotReviseExpectedSales() throws Exception {
		Player player = playerRepository.save(new Player("industry-cost-lines", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var food = listedCompanyRepository.findByPlayerAndStockKey(player, "freshmill").orElseThrow();
		var telecom = listedCompanyRepository.findByPlayerAndStockKey(player, "signalnet").orElseThrow();
		long initialFoodSales = food.getExpectedRevenue();
		long initialTelecomSales = telecom.getExpectedRevenue();
		long initialTelecomProfit = telecom.getExpectedNetIncome();
		stockIndustryNewsService.publish(player, "food-grain-drop", 0);
		var coldChain = stockIndustryNewsService.publish(player, "food-cold-chain", 0);
		var outage = stockIndustryNewsService.publish(player, "telecom-outage", 0);
		assertThat(outage.isIndustryOperatingCost()).isTrue();
		assertThat(outage.getFinancialImpactBasisPoints()).isZero();
		assertThat(food.getExpectedRevenue()).isEqualTo(initialFoodSales);
		assertThat(telecom.getExpectedRevenue()).isEqualTo(initialTelecomSales);
		assertThat(telecom.getExpectedNetIncome()).isLessThan(initialTelecomProfit);
		assertThat(telecom.getPendingIndustryRevenueImpactBasisPoints()).isZero();
		int resilience = telecom.getPendingCompanyOperatingExpenseImpactBasisPoints();
		assertThat(Math.abs(resilience)).isLessThanOrEqualTo(30);

		while (player.getMonth() < 4) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		var foodReport = listedCompanyFinancialService.latestReport(food).orElseThrow();
		var telecomReport = listedCompanyFinancialService.latestReport(telecom).orElseThrow();
		assertThat(foodReport.getIndustryCostArticleId()).isEqualTo(coldChain.getId());
		assertThat(foodReport.getIndustryCostAdjustment()).isEqualTo(foodReport.getRevenue() * -5 / 10_000);
		assertThat(foodReport.getIndustryOperatingCostArticleId()).isNull();
		assertThat(telecomReport.getIndustryCostArticleId()).isNull();
		assertThat(telecomReport.getIndustryOperatingCostArticleId()).isEqualTo(outage.getId());
		long expenseIncrease = telecomReport.getRevenue() * 40 / 10_000;
		assertThat(telecomReport.getIndustryOperatingCostAdjustment()).isEqualTo(expenseIncrease);
		assertThat(telecomReport.getOperatingExpenses()).isEqualTo(telecomReport.getRevenue()
				* (telecom.getOperatingExpenseBasisPoints() + resilience) / 10_000 + expenseIncrease);
		assertThat(telecom.hasBalancedFinancialPosition()).isTrue();

		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(get("/stocks/news/{id}", outage.getId()).session(session)).andExpect(status().isOk())
				.andExpect(jsonPath("$.financialEffectText").value(org.hamcrest.Matchers.containsString("영업비용률 +0.40%p")));
		String html = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "signalnet").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-stock-quarter-news=\"" + outage.getId() + "\"", "업종 뉴스 · 영업비용");
		assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isZero();
		while (player.getMonth() < 7) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		assertThat(listedCompanyFinancialService.latestReport(telecom).orElseThrow().getIndustryOperatingCostArticleId()).isNull();
	}

	@Test
	@Transactional
	void confirmedTariffFeedsForecastAndOnlyTheScheduledQuarter() throws Exception {
		Player player = playerRepository.save(new Player("stock-tariff-quarter", "hash"));
		gameService.completeStory(player.getId());
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		var affected = listedCompanyRepository.findByPlayerAndStockKey(player, "motorline").orElseThrow();
		var unaffected = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		long forecastBefore = affected.getExpectedNetIncome();
		var review = stockIndustryNewsService.publish(player, "manufacturing-import-parts-tariff", 0);
		assertThat(review.getIndustryCostPeriod()).isEqualTo(1);
		assertThat(affected.getExpectedNetIncome()).isEqualTo(forecastBefore);
		for (int days = 0; days < 5; days++) player.advanceDay();
		review.markResolved();
		review.endPriceImpact();
		var article = stockNewsArticleRepository.saveAndFlush(
				com.game.buildingstory.domain.StockNewsArticle.industryCostFollowUp(player, review, true, 10, 40,
						"수입 부품 관세 확정", "예상 +0.30%p ~ +0.70%p → 확정 +0.40%p"));

		while (player.getMonth() < 4) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		assertThat(listedCompanyFinancialService.latestReport(affected).orElseThrow().getIndustryCostArticleId()).isNull();
		long forecastRevenue = affected.getExpectedRevenue();
		long forecastPretax = forecastRevenue * affected.getGrossMarginBasisPoints() / 10_000
				- forecastRevenue * 40 / 10_000
				- forecastRevenue * affected.getOperatingExpenseBasisPoints() / 10_000
				- affected.getDebt() / 100;
		long expectedIncome = forecastPretax - Math.max(0, forecastPretax) * 2_200 / 10_000;
		assertThat(affected.getExpectedNetIncome()).isEqualTo(expectedIncome);

		while (player.getMonth() < 7) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isZero();
		var report = listedCompanyFinancialService.latestReport(affected).orElseThrow();
		long cost = report.getRevenue() * 40 / 10_000;
		assertThat(report.getFiscalQuarter()).isEqualTo(2);
		assertThat(report.getIndustryCostArticleId()).isEqualTo(article.getId());
		assertThat(report.getIndustryCostAdjustment()).isEqualTo(cost);
		assertThat(report.getCostOfRevenue()).isEqualTo(report.getRevenue()
				- report.getRevenue() * affected.getGrossMarginBasisPoints() / 10_000 + cost);
		assertThat(report.getExpectedNetIncome()).isEqualTo(expectedIncome);
		assertThat(listedCompanyFinancialService.latestReport(unaffected).orElseThrow().getIndustryCostArticleId()).isNull();
		assertThat(affected.hasBalancedFinancialPosition()).isTrue();

		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
		mockMvc.perform(get("/stocks/news/{id}", article.getId()).session(session)).andExpect(status().isOk())
				.andExpect(jsonPath("$.financialEffectText").value(org.hamcrest.Matchers.containsString("1년 2분기")));
		String html = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "motorline").session(session))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(html).contains("data-stock-quarter-news=\"" + article.getId() + "\"", "업종 뉴스 · 매출원가");

		while (player.getMonth() < 10) player.advanceDay();
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);
		assertThat(listedCompanyFinancialService.latestReport(affected).orElseThrow().getIndustryCostArticleId()).isNull();
	}

	@Test
	@Transactional
	void quarterlySettlementIsStoredOnceAndKeepsBalanceSheetBalanced() {
		Player player = playerRepository.save(new Player("listed-company-quarter-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		for (int day = 0; day < 90; day++) {
			player.advanceDay();
		}

		assertThat(player.getMonth()).isEqualTo(4);
		assertThat(player.getDay()).isEqualTo(1);
		assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isEqualTo(15);
		assertThat(listedCompanyFinancialService.settlePreviousQuarterIfDue(player)).isZero();

		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var report = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company)
				.getFirst();
		assertThat(report.getFiscalYear()).isEqualTo(1);
		assertThat(report.getFiscalQuarter()).isEqualTo(1);
		assertThat(report.getRevenue())
				.isEqualTo(report.getCostOfRevenue() + report.getOperatingExpenses() + report.getOperatingProfit());
		assertThat(report.getEndingCash() + report.getEndingNonCashAssets())
				.isEqualTo(report.getEndingDebt() + report.getEndingOtherLiabilities() + report.getEndingNetAssets());
		assertThat(company.getLatestSettledFiscalPeriod()).isZero();
		assertThat(company.hasBalancedFinancialPosition()).isTrue();
		assertThat(listedCompanyQuarterlyReportRepository.findByListedCompanyOrderByFiscalPeriodIndexDesc(company)).hasSize(5);
	}

	@Test
	@Transactional
	void baselineFinancialHistoryProvidesTtmValuationWithoutChangingPlayerMoney() {
		Player player = playerRepository.save(new Player("stock-baseline-financial-test", "hash"));
		player.unlockStockContent();
		long cashBefore = player.getCash();
		long securitiesCashBefore = player.getSecuritiesCash();

		stockService.ensureMarketInitialized(player);

		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var reports = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company);
		assertThat(reports).hasSize(4).allMatch(report -> report.isBaselineHistory());
		assertThat(reports).allSatisfy(report -> {
			assertThat(report.getRevenue())
					.isEqualTo(report.getCostOfRevenue() + report.getOperatingExpenses() + report.getOperatingProfit());
			assertThat(report.getEndingCash() + report.getEndingNonCashAssets())
					.isEqualTo(report.getEndingDebt() + report.getEndingOtherLiabilities() + report.getEndingNetAssets());
		});

		var valuation = listedCompanyValuationService.latest(company).orElseThrow();
		long trailingNetIncome = reports.stream().mapToLong(report -> report.getNetIncome()).sum();
		assertThat(valuation.getEarningsPerShare()).isEqualTo(trailingNetIncome / company.getIssuedShares());
		assertThat(valuation.getFairValueLower()).isPositive().isLessThan(valuation.getFairValueBase());
		assertThat(valuation.getFairValueUpper()).isGreaterThan(valuation.getFairValueBase());
		assertThat(player.getCash()).isEqualTo(cashBefore);
		assertThat(player.getSecuritiesCash()).isEqualTo(securitiesCashBefore);
	}

	@Test
	@Transactional
	void existingPartialFinancialHistoryIsBackfilledToFourQuarters() {
		Player player = playerRepository.save(new Player("stock-partial-history-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		for (int day = 0; day < 90; day++) {
			player.advanceDay();
		}
		listedCompanyFinancialService.settlePreviousQuarterIfDue(player);

		var company = listedCompanyRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
		var reports = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company);
		listedCompanyValuationSnapshotRepository.deleteAll();
		listedCompanyQuarterlyReportRepository.deleteAll(
				reports.stream().filter(report -> report.isBaselineHistory()).toList());

		listedCompanyFinancialService.ensureBaselineHistory(player);

		var backfilled = listedCompanyQuarterlyReportRepository
				.findByListedCompanyOrderByFiscalPeriodIndexDesc(company);
		assertThat(backfilled).hasSize(4);
		assertThat(backfilled).filteredOn(report -> !report.isBaselineHistory()).hasSize(1);
		assertThat(listedCompanyValuationService.latest(company)).isPresent();
	}

	@Test
	@Transactional
	void priceV2StoresConsistentOhlcAndFactorAttribution() {
		Player player = playerRepository.save(new Player("stock-price-v2-test", "hash"));
		player.unlockStockContent();
		stockService.ensureMarketInitialized(player);
		for (int day = 0; day < 5; day++) {
			player.advanceDay();
		}

		stockService.processPriceUpdates(player);

		StockPriceHistory candle = stockPriceHistoryRepository
				.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, "bytecore").orElseThrow();
		assertThat(candle.getHighPrice()).isGreaterThanOrEqualTo(Math.max(candle.getOpenPrice(), candle.getClosePrice()));
		assertThat(candle.getLowPrice()).isLessThanOrEqualTo(Math.min(candle.getOpenPrice(), candle.getClosePrice()));
		assertThat(candle.getLowPrice()).isPositive();
		int attribution = Math.abs(candle.getMarketImpactBasisPoints())
				+ Math.abs(candle.getIndustryImpactBasisPoints())
				+ Math.abs(candle.getCompanyImpactBasisPoints())
				+ Math.abs(candle.getEarningsImpactBasisPoints())
				+ Math.abs(candle.getValuationImpactBasisPoints())
				+ Math.abs(candle.getNoiseImpactBasisPoints());
		// 아주 드물게 5일 경로가 반올림상 0bp로 끝날 수 있다. 그때는 요인도 0인 것이 맞다.
		if (candle.getPathImpactBasisPoints() != 0) {
			assertThat(attribution).isPositive();
		}
		assertThat(candle.getMarketImpactBasisPoints()
				+ candle.getIndustryImpactBasisPoints()
				+ candle.getCompanyImpactBasisPoints()
				+ candle.getValuationImpactBasisPoints()
				+ candle.getNoiseImpactBasisPoints()).isEqualTo(candle.getPathImpactBasisPoints());
	}

	@Test
	@Transactional
	void generalMarketPurchaseCannotExceedTwentyPercentOwnership() {
		Player player = playerRepository.save(new Player("stock-market-limit-test", "hash"));
		player.unlockStockContent();
		player.addSecuritiesCash(1_000_000_000_000_000_000L);
		stockService.ensureMarketInitialized(player);

		for (int refresh = 0; refresh < 66; refresh++) {
			assertThat(gameService.buyStock(player.getId(), "bytecore", 900_000L))
					.isEqualTo("바이트코어 900000주 매수");
			stockLiquidityService.refreshAll(player);
		}
		assertThat(gameService.buyStock(player.getId(), "bytecore", 600_000L))
				.isEqualTo("바이트코어 600000주 매수");
		assertThat(gameService.buyStock(player.getId(), "bytecore", 1L))
				.isEqualTo("일반시장 매집 한도 초과 · 최대 지분 20%");
		assertThat(gameService.buyMaxStock(player.getId(), "bytecore"))
				.isEqualTo("일반시장 매집 한도 도달 · 최대 지분 20%");

		var quote = stockService.stockQuotes(player).stream()
				.filter(item -> item.stock().key().equals("bytecore"))
				.findFirst()
				.orElseThrow();
		assertThat(quote.quantity()).isEqualTo(60_000_000L);
		assertThat(quote.ownershipPercentText()).isEqualTo("20.00%");
		assertThat(quote.remainingMarketBuyQuantity()).isZero();
	}

	@Test
	@Transactional
	void stockViewTickDefersDueCityEventWithoutPausing() {
		Player player = playerRepository.save(new Player("stock-view-defer-event-test", "hash"));
		player.completeStory();
		player.unlockStockContent();
		player.scheduleNoMonthlyStockNews();
		player.scheduleNoMonthlyMarketNews();

		assertThat(gameService.tick(player.getId(), true)).isBlank();
		assertThat(gameService.tick(player.getId(), true)).isBlank();

		Player updatedPlayer = playerRepository.findById(player.getId()).orElseThrow();
		assertThat(updatedPlayer.getMonth()).isEqualTo(1);
		assertThat(updatedPlayer.getDay()).isEqualTo(3);
		assertThat(updatedPlayer.isPaused()).isFalse();
		assertThat(gameService.activeEvent(updatedPlayer)).isPresent();
	}

	@Test
	@Transactional
	void pausedStockViewStaysPausedWhileCityEventIsDeferred() throws Exception {
		Player player = playerRepository.save(new Player("paused-stock-view-test", "hash"));
		player.completeStory();
		player.unlockStockContent();
		player.scheduleNoMonthlyStockNews();
		player.scheduleNoMonthlyMarketNews();
		gameService.tick(player.getId(), true);
		gameService.tick(player.getId(), true);
		assertThat(gameService.activeEvent(player)).isPresent();
		assertThat(player.isPaused()).isFalse();
		gameService.togglePause(player.getId());
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String html = mockMvc.perform(get("/main").param("view", "stocks").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(html).contains("<body class=\"game-paused view-stocks\"");
		assertThat(html).contains("data-player-paused=\"true\"");
	}

	@Test
	void buildingCatalogRentAndCooldownBalanceAreUpdated() {
		var cheongjuRoom = gameService.buildingSpecs().stream()
				.filter(spec -> spec.city().equals("청주") && spec.slot() == 1)
				.findFirst()
				.orElseThrow();
		var seoulFinal = gameService.buildingSpecs().stream()
				.filter(spec -> spec.city().equals("서울") && spec.slot() == 4)
				.findFirst()
				.orElseThrow();

		assertThat(cheongjuRoom.monthlyRent()).isEqualTo(375_000L);
		assertThat(cheongjuRoom.tradeCooldownDays()).isEqualTo(4);
		assertThat(seoulFinal.marketPrice()).isEqualTo(170_000_000_000L);
		assertThat(seoulFinal.monthlyRent()).isEqualTo(1_833_333_300L);
		assertThat(seoulFinal.tradeCooldownDays()).isEqualTo(185);
	}

	@Test
	@Transactional
	void secretaryRentBonusAppliesOnlyToAssignedCity() {
		Player player = playerRepository.save(new Player("secretary-rent-bonus-test", "hash"));
		OwnedBuilding assignedCityBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "test-city", "office", "assigned city office", 100_000_000L, 0L, 1_000_000L, 10));
		OwnedBuilding otherCityBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "other-city", "office", "other city office", 100_000_000L, 0L, 1_000_000L, 10));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-4", 15));
		secretary.assignTo("test-city");

		assertThat(gameService.effectiveMonthlyRent(player, assignedCityBuilding)).isEqualTo(1_004_000L);
		assertThat(gameService.effectiveMonthlyRent(player, otherCityBuilding)).isEqualTo(1_000_000L);
	}

	@Test
	@Transactional
	void cityPanelChanceTextUsesSecretaryEffectForAssignedCityOnly() {
		Player player = playerRepository.save(new Player("secretary-chance-text-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-3", 20));
		secretary.assignTo("test-city");

		assertThat(gameService.effectiveMoveInChancePercentText(player, "test-city")).isEqualTo("35.6%");
		assertThat(gameService.effectiveMoveInChancePercentText(player, "other-city")).isEqualTo("35%");
		assertThat(gameService.effectiveMoveOutChancePercentText(player, "test-city")).isEqualTo("18%");
		assertThat(gameService.effectiveRepairRequestChancePercentText(player, "test-city")).isEqualTo("10%");
	}

	@Test
	@Transactional
	void assignedSecretaryAddsMonthlyReputationRecordOnFirstDay() {
		Player player = playerRepository.save(new Player("secretary-monthly-reputation-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.assignTo("청주");

		secretaryOperationsService.processMonthlyReputation(player);

		assertThat(playerRepository.findById(player.getId()).orElseThrow().getReputation()).isBetween(1, 3);
		assertThat(monthlyRecordRepository.findAll())
				.anySatisfy(record -> {
					assertThat(record.getTitle()).isEqualTo("비서 관리");
					assertThat(record.getReputationChange()).isBetween(1, 3);
				});
	}

	@Test
	@Transactional
	void secretaryBuildingWaitReductionAppliesToPurchaseAndSaleCooldownCity() {
		Player player = playerRepository.save(new Player("secretary-wait-reduction-test", "hash"));
		OwnedBuilding assignedCityBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "test-city", "office", "assigned city office", 100_000_000L, 0L, 1_000_000L, 100));
		OwnedBuilding otherCityBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "other-city", "office", "other city office", 100_000_000L, 0L, 1_000_000L, 100));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-6", 25));
		secretary.assignTo("test-city");

		assertThat(gameService.daysUntilSellable(player, assignedCityBuilding)).isEqualTo(99);
		assertThat(gameService.daysUntilSellable(player, otherCityBuilding)).isEqualTo(100);
	}

	@Test
	@Transactional
	void cityPanelCanDisplayRentBonusAndBuildingWaitReductionText() {
		Player player = playerRepository.save(new Player("secretary-city-effect-text-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-5", 20));
		secretary.assignTo("test-city");

		assertThat(gameService.rentBonusPercent(player, "test-city")).isEqualTo(0.45);
		assertThat(gameService.rentBonusPercentText(player, "test-city")).isEqualTo("0.45%");
		assertThat(gameService.buildingWaitReductionPercent(player, "test-city")).isEqualTo(0.6);
		assertThat(gameService.buildingWaitReductionPercentText(player, "test-city")).isEqualTo("0.6%");
		assertThat(gameService.rentBonusPercent(player, "other-city")).isZero();
		assertThat(gameService.buildingWaitReductionPercent(player, "other-city")).isZero();
	}

	@Test
	@Transactional
	void buildingImagePathUsesCityAndSlot() {
		Player player = playerRepository.save(new Player("building-image-test", "hash"));
		BuildingOffer offer = new BuildingOffer(player, "\uC11C\uC6B8", 4, "landmark", "seoul landmark", 100_000_000L, 1_000_000L, 10, ValuationStatus.FAIR);
		OwnedBuilding building = new OwnedBuilding(player, "\uC778\uCC9C", 2, "tower", "incheon tower", 100_000_000L, 0L, 1_000_000L, 10);

		assertThat(gameService.buildingImagePath(offer)).isEqualTo("/assets/buildings/seoul-4.jpg");
		assertThat(gameService.buildingImagePath(building)).isEqualTo("/assets/buildings/incheon-2.jpg");
	}

	@Test
	@Transactional
	void secretaryTenantRentWaiverBlocksSaleAndShowsEventStatus() {
		Player player = playerRepository.save(new Player("secretary-rent-waiver-test", "hash"));
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "\uCCAD\uC8FC", 1, "room", "cheongju room", 30_000_000L, 0L, 200_000L, 4));
		building.moveInSecretaryTenant("secretary-1");
		SecretaryTenantEvent event = secretaryTenantEventRepository.save(new SecretaryTenantEvent(
				player, building, "secretary-1", "\uCCAD\uC8FC", player.getElapsedDays()));
		event.acceptRequest(player.getElapsedDays(), 60);

		assertThat(gameService.rentWaivedBySecretaryEvent(player, building)).isTrue();
		assertThat(gameService.secretaryTenantStatusText(building)).contains("\uC6D4\uC138 \uAC10\uBA74");
		assertThat(gameService.sellAvailabilityText(player, building)).isEqualTo("\uBE44\uC11C \uAC70\uC8FC\uC911");
		assertThat(gameService.canSell(player, building)).isFalse();
		assertThat(gameService.totalMonthlyRent(player)).isZero();
	}

	@Test
	@Transactional
	void missingDaejeonSecretaryIntroActivatesFromOwnedBuilding() {
		Player player = playerRepository.save(new Player("missing-daejeon-intro-test", "hash"));
		ownedBuildingRepository.save(new OwnedBuilding(
				player, "\uB300\uC804", 2, "\uC0C1\uAC00\uC8FC\uD0DD", "\uBD09\uBA85\uB3D9 \uC0C1\uAC00\uC8FC\uD0DD", 1_350_000_000L, 0L, 4_900_000L, 41));

		gameService.evaluateSecretaryTenantEvents(player);

		assertThat(gameEventRepository.findLatestByPlayerIdAndStatus(player.getId(), com.game.buildingstory.domain.GameEventStatus.ACTIVE, org.springframework.data.domain.PageRequest.of(0, 1)))
				.singleElement()
				.extracting(GameEvent::getEventKey)
				.isEqualTo("secretary_intro_secretary-3");
	}

	@Test
	@Transactional
	void auctionDisplayUsesCatalogNameBySlot() {
		Player player = playerRepository.save(new Player("auction-display-test", "hash"));
		AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
				player,
				"\uC778\uCC9C",
				2,
				"old-type",
				"old-name",
				75_000_000_000L,
				190_000_000L,
				101
		));

		assertThat(gameService.auctionDisplayTypeName(auction)).isEqualTo("물류센터");
		assertThat(gameService.auctionDisplayName(auction)).isEqualTo("송도 물류센터");
	}

	@Test
	@Transactional
	void secretaryRequestEventPaysCostAndUnlocksHire() {
		Player player = playerRepository.save(new Player("secretary-request-test", "hash"));
		player.addCash(500_000_000L);
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "\uC138\uC885", 2, "apt", "sejong apt", 300_000_000L, 0L, 1_600_000L, 21));
		building.moveInSecretaryTenant("secretary-2");
		secretaryTenantEventRepository.save(new SecretaryTenantEvent(player, building, "secretary-2", "\uC138\uC885", player.getElapsedDays()));
		GameEvent request = gameEventRepository.save(new GameEvent(
				player,
				"secretary_request_secretary-2_test",
				"request",
				"body",
				"EMPTY_SECRETARY_EVENT_IMAGE",
				"SECRETARY_TENANT_REQUEST:secretary-2",
				"\uB300\uC2E0 \uAC1A\uC544\uC8FC\uAE30"
		));

		gameService.completeEvent(player.getId(), request.getId());

		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isEqualTo(400_000_000L);
		assertThat(secretaryTenantEventRepository.findByPlayerAndSecretaryKey(player, "secretary-2").orElseThrow().getStatus())
				.isEqualTo(SecretaryTenantEventStatus.HIRE_AVAILABLE);
	}

	@Test
	@Transactional
	void seoulSecretaryHireMovesResidenceToFinalBuilding() {
		Player player = playerRepository.save(new Player("seoul-secretary-hire-test", "hash"));
		OwnedBuilding triplet = ownedBuildingRepository.save(new OwnedBuilding(
				player, "\uC11C\uC6B8", 1, "tower", "triplet", 700_000_000_000L, 0L, 1_400_000_000L, 150));
		OwnedBuilding finalResidence = ownedBuildingRepository.save(new OwnedBuilding(
				player, "\uC11C\uC6B8", 4, "residence", "ximeng li", 10_000_000_000_000L, 0L, 18_000_000_000L, 240));
		triplet.moveInSecretaryTenant("secretary-6");
		SecretaryTenantEvent tenantEvent = secretaryTenantEventRepository.save(new SecretaryTenantEvent(
				player, triplet, "secretary-6", "\uC11C\uC6B8", player.getElapsedDays()));
		tenantEvent.makeHireAvailable();
		GameEvent hire = gameEventRepository.save(new GameEvent(
				player,
				"secretary_hire_secretary-6_test",
				"hire",
				"body",
				"EMPTY_SECRETARY_EVENT_IMAGE",
				"SECRETARY_TENANT_HIRE:secretary-6",
				"\uACE0\uC6A9\uD558\uAE30"
		));

		gameService.completeEvent(player.getId(), hire.getId());

		assertThat(ownedBuildingRepository.findById(triplet.getId()).orElseThrow().isOccupied()).isFalse();
		assertThat(ownedBuildingRepository.findById(finalResidence.getId()).orElseThrow().isSecretaryResident()).isTrue();
		assertThat(ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, "secretary-6")).isPresent();
		assertThat(secretaryTenantEventRepository.findByPlayerAndSecretaryKey(player, "secretary-6").orElseThrow().getStatus())
				.isEqualTo(SecretaryTenantEventStatus.COMPLETED);
	}

	@Test
	@Transactional
	void auctionBidRequiresCash() {
		Player player = playerRepository.save(new Player("auction-cash-test", "hash"));
		AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
				player,
				"청주",
				"원룸",
				"경매 원룸",
				30_000_000L,
				200_000L,
				4
		));

		assertThat(gameService.bidAuction(player.getId(), auction.getId(), 95)).isEqualTo("현금 부족");
		assertThat(auctionEventRepository.findById(auction.getId()).orElseThrow().getStatus()).isEqualTo(AuctionStatus.ACTIVE);
	}

	@Test
	void auctionPriceDoesNotApplyGovernmentPurchaseDiscount() {
		Player player = new Player("auction-support-price-test", "hash");
		AuctionEvent auction = new AuctionEvent(
				player, "대전", 1, "다가구주택", "경매 다가구주택", 100_000_000L, 500_000L, 10);

		assertThat(auction.effectiveBidPrice(88)).isEqualTo(88_000_000L);
		assertThat(auction.totalPurchasePrice(88)).isEqualTo(89_320_000L);
	}

	@Test
	void incheonAuctionAlsoUsesFullBidPrice() {
		Player player = new Player("incheon-auction-support-test", "hash");
		AuctionEvent auction = new AuctionEvent(
				player, "인천", 1, "메디컬 빌딩", "경매 메디컬 빌딩", 100_000_000L, 500_000L, 10);

		assertThat(auction.governmentSupportPercent()).isZero();
		assertThat(auction.effectiveBidPrice(88)).isEqualTo(88_000_000L);
		assertThat(auction.totalPurchasePrice(88)).isEqualTo(89_320_000L);
	}

	@Test
	@Transactional
	void auctionUsesRebalancedChanceAndOnePercentFailureDeposit() {
		Player player = playerRepository.save(new Player("auction-balance-test", "hash"));
		player.addCash(100_000_000L);
		AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
				player, "청주", 1, "원룸", "경매 균형 테스트", 30_000_000L, 200_000L, 4));

		gameService.bidAuction(player.getId(), auction.getId(), 95);

		AuctionEvent resolved = auctionEventRepository.findById(auction.getId()).orElseThrow();
		assertThat(resolved.getSuccessChance()).isEqualTo(70);
		assertThat(com.game.buildingstory.domain.EconomyBalanceRules.auctionDeposit(30_000_000L * 95 / 100))
				.isEqualTo(285_000L);
	}

	@Test
	@Transactional
	void auctionCanBeCanceled() {
		Player player = playerRepository.save(new Player("auction-cancel-test", "hash"));
		AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
				player,
				"청주",
				"원룸",
				"경매 원룸",
				30_000_000L,
				200_000L,
				4
		));

		assertThat(gameService.cancelAuction(player.getId(), auction.getId())).isEqualTo("경매 취소");
		assertThat(auctionEventRepository.findById(auction.getId()).orElseThrow().getStatus()).isEqualTo(AuctionStatus.COMPLETED);
	}

	@Test
	@Transactional
	void dialogueAuctionOpensWithThreeBidders() {
		Player player = playerRepository.save(new Player("dialogue-auction-open-test", "hash"));
		player.addCash(1_000_000_000L);

		AuctionEvent auction = auctionService.open(player);

		assertThat(auction.isDialogueAuction()).isTrue();
		assertThat(auction.getRound()).isEqualTo(1);
		// 첫 경쟁자 라운드가 이미 진행되므로 현재가는 시작가(70%)보다 높다.
		assertThat(auction.getCurrentRatePercent()).isGreaterThan(70);
		assertThat(auction.getMarketPrice()).isPositive();
		assertThat(auction.dialogueLines()).isNotEmpty();
		assertThat(auctionBidderRepository.findByAuctionOrderById(auction)).hasSize(3);
	}

	@Test
	@Transactional
	void dialogueAuctionPlayerWinsByRaisingToTheEnd() {
		Player player = playerRepository.save(new Player("dialogue-auction-win-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);

		int guard = 0;
		while (auction.getStatus() == AuctionStatus.ACTIVE && guard++ < 10) {
			auctionService.raiseBid(player.getId(), auction.getId(), 4);
			auction = auctionEventRepository.findById(auction.getId()).orElseThrow();
		}

		assertThat(auction.getStatus()).isEqualTo(AuctionStatus.ACTIVE);
		assertThat(auction.isSigningPending()).isTrue();
		assertThat(auction.getSelectedRate()).isBetween(71, 120);
		assertThat(ownedBuildingRepository.findByPlayerOrderById(player)).isEmpty();
		assertThat(auctionService.sign(player.getId(), auction.getId(), false))
				.isEqualTo(new BuildingDeal.Result("서명이 필요합니다", null));

		BuildingDeal deal = auctionService.sign(player.getId(), auction.getId(), true).deal();
		assertThat(deal.kind()).isEqualTo(BuildingDeal.Kind.BUY);
		assertThat(deal.price()).isEqualTo(auction.getMarketPrice() * auction.getSelectedRate() / 100);
		assertThat(deal.cityCount()).isEqualTo(1);
		AuctionEvent signed = auctionEventRepository.findById(auction.getId()).orElseThrow();
		assertThat(signed.getStatus()).isEqualTo(AuctionStatus.RESULT);
		assertThat(signed.isSigningPending()).isFalse();
		assertThat(signed.isSuccessful()).isTrue();
		assertThat(ownedBuildingRepository.findByPlayerOrderById(player)).hasSize(1);
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isLessThan(1_000_000_000L);
	}

	@Test
	@Transactional
	void dialogueAuctionWithdrawLeavesTheBuildingToRivals() {
		Player player = playerRepository.save(new Player("dialogue-auction-withdraw-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);

		assertThat(auctionService.raiseBid(player.getId(), auction.getId(), 1)).isEmpty();
		String message = auctionService.withdraw(player.getId(), auction.getId());

		AuctionEvent resolved = auctionEventRepository.findById(auction.getId()).orElseThrow();
		assertThat(resolved.getStatus()).isEqualTo(AuctionStatus.RESULT);
		assertThat(resolved.isSuccessful()).isFalse();
		assertThat(message).contains("낙찰");
		assertThat(ownedBuildingRepository.findByPlayerOrderById(player)).isEmpty();
	}

	@Test
	@Transactional
	void dialogueAuctionAllowsOnlyOnePass() {
		Player player = playerRepository.save(new Player("dialogue-auction-pass-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);

		assertThat(auctionService.passTurn(player.getId(), auction.getId())).isEmpty();

		AuctionEvent afterPass = auctionEventRepository.findById(auction.getId()).orElseThrow();
		if (afterPass.getStatus() == AuctionStatus.ACTIVE) {
			assertThat(auctionService.passTurn(player.getId(), auction.getId()))
					.isEqualTo("관망은 한 번만 사용할 수 있습니다");
		}
	}

	@Test
	@Transactional
	void abandoningSignedWinCostsReputation() {
		Player player = playerRepository.save(new Player("dialogue-auction-abandon-test", "hash"));
		player.addCash(1_000_000_000L);
		int reputationBefore = player.getReputation();
		AuctionEvent auction = auctionService.open(player);
		int guard = 0;
		while (auction.getStatus() == AuctionStatus.ACTIVE && !auction.isSigningPending() && guard++ < 10) {
			auctionService.raiseBid(player.getId(), auction.getId(), 4);
			auction = auctionEventRepository.findById(auction.getId()).orElseThrow();
		}
		assertThat(auction.isSigningPending()).isTrue();

		assertThat(gameService.cancelAuction(player.getId(), auction.getId())).contains("평판");

		AuctionEvent resolved = auctionEventRepository.findById(auction.getId()).orElseThrow();
		assertThat(resolved.getStatus()).isEqualTo(AuctionStatus.RESULT);
		assertThat(resolved.isSuccessful()).isFalse();
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getReputation())
				.isEqualTo(Math.max(0, reputationBefore - 10));
		assertThat(ownedBuildingRepository.findByPlayerOrderById(player)).isEmpty();
	}

	@Test
	@Transactional
	void dialogueAuctionWinIsVoidWhenCityIsFull() {
		Player player = playerRepository.save(new Player("dialogue-auction-full-city-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);
		for (int slot = 1; slot <= 8; slot++) {
			ownedBuildingRepository.save(new OwnedBuilding(
					player, "청주", slot, "원룸", "한도 테스트 " + slot, 10_000_000L, 10_000_000L, 100_000L, 5));
		}

		assertThat(auctionService.raiseBid(player.getId(), auction.getId(), 4)).contains("보유 제한");
		AuctionEvent resolved = auctionEventRepository.findById(auction.getId()).orElseThrow();
		assertThat(resolved.getStatus()).isEqualTo(AuctionStatus.RESULT);
		assertThat(resolved.isSuccessful()).isFalse();
		assertThat(ownedBuildingRepository.countByPlayerAndCity(player, "청주")).isEqualTo(8);
	}

	@Test
	void auctionOverbidCannotLowerThePrice() {
		AuctionBidder poor = new AuctionBidder(
				null, "bidder-3", "최은비", AuctionBidder.TYPE_POOR, 78, 1, "첫 경매 나온 청년");

		assertThat(poor.canRaiseAbove(77)).isTrue();
		assertThat(poor.canOverbid(79)).isTrue();
		assertThat(poor.canOverbid(80)).isFalse();
		assertThat(poor.canOverbid(84)).isFalse();
	}

	@Test
	@Transactional
	void dialogueAuctionPriceNeverFalls() {
		Player player = playerRepository.save(new Player("dialogue-auction-monotonic-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);
		int lastRate = auction.getCurrentRatePercent();
		int guard = 0;
		while (auction.getStatus() == AuctionStatus.ACTIVE && guard++ < 10) {
			auctionService.raiseBid(player.getId(), auction.getId(), 4);
			auction = auctionEventRepository.findById(auction.getId()).orElseThrow();
			assertThat(auction.getCurrentRatePercent()).isGreaterThanOrEqualTo(lastRate);
			lastRate = auction.getCurrentRatePercent();
		}
	}

	@Test
	@Transactional
	void auctionCityMovesToAnotherCityWhenCurrentCityIsFull() {
		Player player = playerRepository.save(new Player("auction-city-choice-test", "hash"));
		player.addReputation(2000);
		for (int slot = 1; slot <= 8; slot++) {
			ownedBuildingRepository.save(new OwnedBuilding(
					player, "청주", slot, "원룸", "한도 " + slot, 10_000_000L, 10_000_000L, 100_000L, 5));
		}

		assertThat(auctionService.chooseAuctionCity(player)).isNotNull().isNotEqualTo("청주");
	}

	@Test
	@Transactional
	void auctionCityIsNullWhenEveryUnlockedCityIsFull() {
		Player player = playerRepository.save(new Player("auction-city-full-test", "hash"));
		player.addReputation(2000);
		for (String city : List.of("청주", "세종", "대전")) {
			for (int slot = 1; slot <= 8; slot++) {
				ownedBuildingRepository.save(new OwnedBuilding(
						player, city, slot, "원룸", city + " " + slot, 10_000_000L, 10_000_000L, 100_000L, 5));
			}
		}

		assertThat(auctionService.chooseAuctionCity(player)).isNull();
	}

	@Test
	@Transactional
	void auctionGateIsDeferredOnNonCityView() {
		Player player = playerRepository.save(new Player("auction-gate-defer-test", "hash"));
		player.completeStory();
		player.scheduleNoMonthlyStockNews();
		player.scheduleNoMonthlyMarketNews();
		auctionEventRepository.save(new AuctionEvent(
				player, "청주", 1, "원룸", "경매 원룸", 30_000_000L, 200_000L, 4));
		int elapsedBeforeTick = player.getElapsedDays();

		var result = gameService.tickWithNotices(player.getId(), true, elapsedBeforeTick);

		assertThat(result.terminalSignal()).isEmpty();
		assertThat(player.getElapsedDays()).isEqualTo(elapsedBeforeTick + 1);
	}

	@Test
	@Transactional
	void auctionHistoryShowsResolvedAuctions() {
		Player player = playerRepository.save(new Player("auction-history-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);
		auctionService.withdraw(player.getId(), auction.getId());
		gameService.completeAuctionResult(player.getId(), auction.getId());

		var history = auctionService.history(player);

		assertThat(history).isNotEmpty();
		assertThat(history.get(0).buildingName()).isEqualTo(auction.getName());
		assertThat(history.get(0).resultLabel()).isNotEmpty();
	}

	@Test
	@Transactional
	void signingIsBlockedWhenCashIsShort() {
		Player player = playerRepository.save(new Player("auction-sign-cash-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);
		int guard = 0;
		while (auction.getStatus() == AuctionStatus.ACTIVE && !auction.isSigningPending() && guard++ < 10) {
			auctionService.raiseBid(player.getId(), auction.getId(), 4);
			auction = auctionEventRepository.findById(auction.getId()).orElseThrow();
		}
		assertThat(auction.isSigningPending()).isTrue();

		assertThat(player.spendCash(player.getCash())).isTrue();

		assertThat(auctionService.dialogueView(player, auction).canSign()).isFalse();
	}

	@Test
	@Transactional
	void dialogueAuctionChargesParticipationFeeOnce() {
		Player player = playerRepository.save(new Player("dialogue-auction-fee-test", "hash"));
		player.addCash(1_000_000_000L);
		AuctionEvent auction = auctionService.open(player);

		assertThat(auctionService.raiseBid(player.getId(), auction.getId(), 1)).isEmpty();
		assertThat(auctionParticipationFeeRecords(player)).isEqualTo(1);

		AuctionEvent afterFirstRaise = auctionEventRepository.findById(auction.getId()).orElseThrow();
		if (afterFirstRaise.getStatus() == AuctionStatus.ACTIVE) {
			auctionService.raiseBid(player.getId(), auction.getId(), 1);
			assertThat(auctionParticipationFeeRecords(player)).isEqualTo(1);
		}
		assertThat(auctionEventRepository.findById(auction.getId()).orElseThrow().isParticipationFeePaid()).isTrue();
	}

	@Test
	@Transactional
	void dialogueAuctionRendersInCityView() throws Exception {
		Player player = playerRepository.save(new Player("dialogue-auction-render-test", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(1_000_000_000L);
		auctionService.open(player);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(get("/main").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("현재 최고가")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("참가비")));
	}

	private long auctionParticipationFeeRecords(Player player) {
		return monthlyRecordRepository
				.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 0).stream()
				.filter(record -> "경매 참가비".equals(record.getTitle()))
				.count();
	}

	@Test
	@Transactional
	void tickEmitsSecretaryPayrollNoticeOnlyForTheDayItAdvances() throws Exception {
		Player player = playerRepository.save(new Player("secretary-payroll-notice-test", "hash"));
		gameService.completeStory(player.getId());
		ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		while (player.getDay() < 14) {
			player.advanceDay();
		}
		int elapsedDays = player.getElapsedDays();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		mockMvc.perform(post("/tick").param("view", "stocks")
						.param("expectedElapsedDays", String.valueOf(elapsedDays)).session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.secretaryPayrollNotice").value("비서 급여 지급 1명"))
				.andExpect(jsonPath("$.notice").value(org.hamcrest.Matchers.not(
						org.hamcrest.Matchers.containsString("비서 급여 지급"))));
		mockMvc.perform(post("/tick").param("view", "stocks")
						.param("expectedElapsedDays", String.valueOf(elapsedDays)).session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.secretaryPayrollNotice").value(""));
	}

	@Test
	@Transactional
	void secretaryTrainingShowsPreviewAndActualProgressIncludingMaximum() throws Exception {
		Player player = playerRepository.save(new Player("training-progress-test", "hash"));
		gameService.completeStory(player.getId());
		player.addCash(50_000_000L);
		OwnedSecretary beginner = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		beginner.assignTo("청주");
		OwnedSecretary nearLevelUp = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-2", 1));
		nearLevelUp.addProficiencyExperience(1);
		OwnedSecretary nearTwoThirds = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-4", 1));
		nearTwoThirds.addProficiencyExperience(2);
		OwnedSecretary nearMaximum = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-3", 29));
		nearMaximum.addProficiencyExperience(30);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

		String before = mockMvc.perform(get("/main").session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(before).contains("숙련도 경험치 0 / 3", "다음 단계까지 3",
				"교육 예상 · 숙련도 경험치 +2 · 숙련도 1 유지 · 경험치 2 / 3",
				"교육 예상 · 숙련도 경험치 +2 · 숙련도 1 → 2 · 경험치 0 / 4",
				"교육 예상 · 숙련도 경험치 +2 · 숙련도 1 → 2 · 경험치 1 / 4",
				"교육 예상 · 숙련도 경험치 +1 · 숙련도 29 → 30 · 최대 숙련도 달성",
				"data-secretary-panel-training-feedback", "data-secretary-training-form",
				"title=\"교육 예상 · 숙련도 경험치 +2 · 숙련도 1 유지 · 경험치 2 / 3\"");

		var training = mockMvc.perform(post("/owned-secretaries/{id}/train", beginner.getId()).session(session))
				.andExpect(status().is3xxRedirection()).andReturn().getFlashMap();
		assertThat(training.get("noticeType")).isEqualTo("secretary-training");
		assertThat(training.get("notice").toString()).contains("숙련도 경험치 +2 · 숙련도 1 유지 · 경험치 2 / 3");
		assertThat(gameService.trainSecretary(player.getId(), nearLevelUp.getId()))
				.contains("숙련도 경험치 +2 · 숙련도 1 → 2 · 경험치 0 / 4");
		assertThat(gameService.trainSecretary(player.getId(), nearTwoThirds.getId()))
				.contains("숙련도 경험치 +2 · 숙련도 1 → 2 · 경험치 1 / 4");
		assertThat(gameService.trainSecretary(player.getId(), nearMaximum.getId()))
				.contains("숙련도 경험치 +1 · 숙련도 29 → 30 · 최대 숙련도 달성");
		assertThat(gameService.trainSecretary(player.getId(), beginner.getId())).contains("교육 대기 중 (D-15)");

		String after = mockMvc.perform(get("/main").session(session).flashAttrs(training)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(after).contains("data-action-notice-type=\"secretary-training\"", "숙련도 경험치 2 / 3",
				"숙련도 경험치 0 / 4", "다음 교육까지 15일", "최대 숙련도 달성",
				"data-secretary-panel-training-feedback role=\"status\"", training.get("notice").toString());
	}

	@Test
	@Transactional
	void secretarySalaryCannotMakeCashNegativeAndTwoMissedMonthsEndContract() {
		Player player = playerRepository.save(new Player("secretary-arrears-test", "hash"));
		OwnedSecretary secretary = ownedSecretaryRepository.save(new OwnedSecretary(player, "secretary-1", 1));
		secretary.assignTo("청주");

		secretaryOperationsService.processSalaries(player);

		assertThat(player.getCash()).isZero();
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getUnpaidSalaryMonths()).isEqualTo(1);
		assertThat(ownedSecretaryRepository.findById(secretary.getId()).orElseThrow().getAssignedCity()).isNull();

		secretaryOperationsService.processSalaries(player);

		assertThat(player.getCash()).isZero();
		assertThat(ownedSecretaryRepository.findById(secretary.getId())).isEmpty();
	}

	@Test
	void completedSecretaryTenancyDoesNotBlockSaleOrEraseProgress() {
		Player player = playerRepository.save(new Player("retired-tenant-sale-test", "hash"));
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "퇴거 완료 원룸", 30_000_000L, 30_000_000L, 0L, 5));
		SecretaryTenantEvent event = new SecretaryTenantEvent(player, building, "secretary-1", "청주", player.getElapsedDays());
		event.complete();
		secretaryTenantEventRepository.save(event);
		for (int i = 0; i < 30; i++) {
			player.advanceDay();
		}
		playerRepository.save(player);

		assertThat(buildingTradeService.sellBuilding(player.getId(), building.getId()).message()).contains("건물 판매 완료");
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		var retainedEvent = secretaryTenantEventRepository.findById(event.getId()).orElseThrow();
		assertThat(retainedEvent.isActiveTenant()).isFalse();
		assertThat(retainedEvent.getBuilding()).isNull();
	}

	@Test
	void concurrentLoanRepaymentsCannotSpendTheSameCashTwice() throws Exception {
		Player player = new Player("concurrent-loan-repayment-test", "hash");
		player.addCash(18_000_000L);
		playerRepository.save(player);
		OwnedBuilding firstBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "첫 담보", 30_000_000L, 30_000_000L, 0L, 5));
		OwnedBuilding secondBuilding = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 2, "오피스텔", "둘째 담보", 30_000_000L, 30_000_000L, 0L, 5));
		Loan first = loanRepository.save(new Loan(player, firstBuilding, 18_000_000L));
		Loan second = loanRepository.save(new Loan(player, secondBuilding, 18_000_000L));
		CompletableFuture<String> competing = new TransactionTemplate(transactionManager).execute(status -> {
			assertThat(loanService.repayLoan(player.getId(), first.getId())).contains("대출상환 완료");
			var pending = CompletableFuture.supplyAsync(() -> loanService.repayLoan(player.getId(), second.getId()));
			assertThatThrownBy(() -> pending.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
			return pending;
		});

		assertThat(competing.get(5, TimeUnit.SECONDS)).contains("상환금 부족");
		assertThat(playerRepository.findById(player.getId()).orElseThrow().getCash()).isZero();
		assertThat(loanRepository.findById(first.getId())).isEmpty();
		assertThat(loanRepository.findById(second.getId())).isPresent();
	}

	@Test
	@Transactional
	void securedLoanChargesMonthlyInterestAndResetsDelinquency() {
		Player player = playerRepository.save(new Player("loan-interest-test", "hash"));
		player.addCash(100_000L);
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "담보 원룸", 30_000_000L, 30_000_000L, 250_000L, 5));
		Loan loan = loanRepository.save(new Loan(player, building, 18_000_000L));

		loanService.processMaturity(player);

		assertThat(player.getCash()).isEqualTo(28_000L);
		assertThat(loanRepository.findById(loan.getId()).orElseThrow().getRemainingMonths()).isEqualTo(23);
		assertThat(loanRepository.findById(loan.getId()).orElseThrow().getDelinquentMonths()).isZero();
	}

	@Test
	@Transactional
	void securedLoanForeclosesAfterTwoMissedInterestPayments() {
		Player player = playerRepository.save(new Player("loan-foreclosure-test", "hash"));
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "연체 원룸", 30_000_000L, 30_000_000L, 250_000L, 5));
		loanRepository.save(new Loan(player, building, 18_000_000L));

		loanService.processMaturity(player);
		loanService.processMaturity(player);

		assertThat(loanRepository.findByPlayer(player)).isEmpty();
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		assertThat(player.getCash()).isEqualTo(9_000_000L);
	}

	@Test
	@Transactional
	void foreclosureSettlesTenantDepositBeforeRemovingBuilding() {
		Player player = playerRepository.save(new Player("deposit-foreclose", "hash"));
		var building = new OwnedBuilding(player, "청주", "원룸", "반전세 원룸", 30_000_000L,
				30_000_000L, 250_000L, 0);
		building.setDepositMode(true);
		building.moveIn();
		building.holdDeposit(4_500_000L);
		ownedBuildingRepository.save(building);
		var loan = new Loan(player, building, 26_000_000L);
		loan.recordDelinquency();
		loanRepository.save(loan);

		assertThat(loanService.processMaturity(player)).contains("보증금 정산");
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		assertThat(player.getCash()).isZero();
		assertThat(loanRepository.findByPlayer(player)).singleElement().satisfies(remaining -> {
			assertThat(remaining.getBuilding()).isNull();
			assertThat(remaining.getPrincipal()).isEqualTo(3_500_000L);
		});
	}

	@Test
	void completedSecretaryTenancyDoesNotDeferForeclosure() {
		Player player = playerRepository.save(new Player("retired-tenant-foreclosure-test", "hash"));
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "퇴거 완료 담보 원룸", 30_000_000L, 30_000_000L, 0L, 5));
		SecretaryTenantEvent event = new SecretaryTenantEvent(player, building, "secretary-1", "청주", player.getElapsedDays());
		event.complete();
		secretaryTenantEventRepository.save(event);
		Loan loan = new Loan(player, building, 18_000_000L);
		loan.recordDelinquency();
		loanRepository.save(loan);

		String notice = new TransactionTemplate(transactionManager).execute(status ->
				loanService.processMaturity(playerRepository.findByIdForUpdate(player.getId()).orElseThrow()));

		assertThat(notice).contains("담보 강제매각");
		assertThat(ownedBuildingRepository.findById(building.getId())).isEmpty();
		assertThat(loanRepository.findById(loan.getId())).isEmpty();
		assertThat(secretaryTenantEventRepository.findById(event.getId()).orElseThrow().getBuilding()).isNull();
	}

	@Test
	@Transactional
	void securedLoanDefersForeclosureWhenSecretaryEventReferencesBuilding() {
		Player player = playerRepository.save(new Player("loan-event-reference-test", "hash"));
		OwnedBuilding building = ownedBuildingRepository.save(new OwnedBuilding(
				player, "청주", 1, "원룸", "이벤트 원룸", 30_000_000L, 30_000_000L, 250_000L, 5));
		Loan loan = loanRepository.save(new Loan(player, building, 18_000_000L));
		secretaryTenantEventRepository.save(new SecretaryTenantEvent(
				player, building, "secretary-1", "청주", player.getElapsedDays()));

		loanService.processMaturity(player);
		String notice = loanService.processMaturity(player);

		assertThat(notice).contains("담보 처분 보류");
		assertThat(loanRepository.findById(loan.getId())).isPresent();
		assertThat(ownedBuildingRepository.findById(building.getId())).isPresent();
	}

}
