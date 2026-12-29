package com.game.buildingstory.web;

import com.game.buildingstory.desktop.LocalGameUpdater;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.service.AssetFlowService;
import com.game.buildingstory.service.BuildingDeal;
import com.game.buildingstory.service.AnnualReviewService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.TitleService;
import com.game.buildingstory.service.StockNewsArticleView;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Controller
public class GameController {
    private static final String LAST_STOCK = "lastSelectedStockKey";
    private static final String APP_VERSION = LocalGameUpdater.currentVersion();
    /*
     * GameController는 브라우저가 호출하는 URL을 서비스 메서드에 연결한다.
     *
     * 규칙:
     * - GET 요청은 화면을 보여준다.
     * - POST 요청은 게임 상태를 바꾼 뒤 redirect 또는 JSON을 돌려준다.
     * - 현재 로그인 사용자는 HttpSession의 playerId로 찾는다.
     *
     * 컨트롤러에는 계산 규칙을 넣지 않는다. 계산은 GameService가 담당하고,
     * 컨트롤러는 입력값을 전달하고 결과 메시지를 화면으로 보내는 역할만 한다.
     */
    private final AnnualReviewService annualReviews;
    private final GameService gameService;
    private final MainPageModelAssembler mainPageModelAssembler;
    private final AssetFlowService assetFlowService;
    private final AchievementBook achievementBook;
    private final com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService;
    private final MoneyText moneyText;
    private final TitleService titleService;
    private final com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService;
    private final com.game.buildingstory.service.CompanyEventChainService companyEventChainService;
    private final com.game.buildingstory.service.PlayerCompanyService playerCompanyService;
    private final com.game.buildingstory.service.CompanyHeadquartersService companyHeadquartersService;
    private final com.game.buildingstory.service.StockShareholderService stockShareholderService;
    private final com.game.buildingstory.service.StockSignalService stockSignalService;
    private final com.game.buildingstory.service.BigInvestorInterviewService bigInvestorInterviewService;

    public GameController(
            GameService gameService, AnnualReviewService annualReviews,
            MainPageModelAssembler mainPageModelAssembler,
            AssetFlowService assetFlowService,
            AchievementBook achievementBook,
            com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService,
            MoneyText moneyText,
            TitleService titleService,
            com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService,
            com.game.buildingstory.service.CompanyEventChainService companyEventChainService,
            com.game.buildingstory.service.PlayerCompanyService playerCompanyService,
            com.game.buildingstory.service.CompanyHeadquartersService companyHeadquartersService,
            com.game.buildingstory.service.StockShareholderService stockShareholderService,
            com.game.buildingstory.service.StockSignalService stockSignalService,
            com.game.buildingstory.service.BigInvestorInterviewService bigInvestorInterviewService
    ) {
        this.annualReviews = annualReviews;
        this.gameService = gameService;
        this.mainPageModelAssembler = mainPageModelAssembler;
        this.assetFlowService = assetFlowService;
        this.achievementBook = achievementBook;
        this.stockLimitOrderService = stockLimitOrderService;
        this.moneyText = moneyText;
        this.titleService = titleService;
        this.companyMilestoneService = companyMilestoneService;
        this.companyEventChainService = companyEventChainService;
        this.playerCompanyService = playerCompanyService;
        this.companyHeadquartersService = companyHeadquartersService;
        this.stockShareholderService = stockShareholderService;
        this.stockSignalService = stockSignalService;
        this.bigInvestorInterviewService = bigInvestorInterviewService;
    }

    @GetMapping("/")
    public String index(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        Player player = gameService.player(playerId);
        if (!player.isSecretaryProfilesConfigured()) {
            return "redirect:/character-settings";
        }
        if (!player.isStorySeen()) {
            return "redirect:/story";
        }
        return "redirect:/main";
    }

    @GetMapping("/play")
    public String playShell(HttpSession session) {
        if (currentPlayerId(session) == null) {
            return "redirect:/login";
        }
        return "play-shell";
    }

    @GetMapping("/story")
    public String story(HttpSession session) {
        if (currentPlayerId(session) == null) {
            return "redirect:/login";
        }
        return "story";
    }

    @PostMapping("/story/complete")
    public String completeStory(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        gameService.completeStory(playerId);
        return "redirect:/main";
    }

    @GetMapping("/main")
    public String main(
            @RequestParam(defaultValue = "city") String view,
            @RequestParam(required = false) String stockKey,
            HttpSession session,
            Model model
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        Player player = gameService.player(playerId);
        if (!player.isStorySeen()) {
            return "redirect:/story";
        }
        gameService.ensureCompanyUnlockSchedule(player);
        String viewMode = "company".equals(view) && gameService.companyContentUnlocked(player)
                ? "company"
                : ("headquarters".equals(view) && playerCompanyService.company(player).isPresent()
                    ? "headquarters"
                    : ("stocks".equals(view) && gameService.stockContentUnlocked(player) ? "stocks" : "city"));
        if ("city".equals(viewMode)) {
            String governmentSupportNotice = gameService.enterCurrentCityScreen(playerId);
            if (!governmentSupportNotice.isBlank()) {
                model.addAttribute("governmentSupportNotice", governmentSupportNotice);
                player = gameService.player(playerId);
                AchievementActivity.mark(session);
            }
        }
        String requestedStock = stockKey == null ? (String) session.getAttribute(LAST_STOCK) : stockKey;
        mainPageModelAssembler.addMainPageAttributes(playerId, player, model, viewMode, requestedStock);
        if ("stocks".equals(viewMode)) {
            session.setAttribute(LAST_STOCK, model.asMap().get("selectedStockKey"));
        }
        if (!"city".equals(viewMode)) {
            // 주식·기업 화면에서는 도시 이벤트/경매 모달을 즉시 띄우지 않는다.
            // 단, 기업 설립 직후 4컷 축하 모달(COMPANY_LAUNCH_COMIC)은 기업 화면에서 즉시 노출한다.
            Object currentEvent = model.asMap().get("activeEvent");
            boolean keepCompanyLaunchComic = "company".equals(viewMode)
                    && currentEvent instanceof com.game.buildingstory.domain.GameEvent ge
                    && com.game.buildingstory.service.CompanyFoundationStoryService.EFFECT_COMPANY_LAUNCH_COMIC.equals(ge.getEffectKey());
            if (!keepCompanyLaunchComic) {
                model.addAttribute("activeEvent", null);
            }
            model.addAttribute("activeAuction", null);
        }
        model.addAttribute("viewMode", viewMode);
        model.addAttribute("appVersion", APP_VERSION);
        model.addAttribute("checkAchievements", AchievementActivity.needsCheck(session));
        model.addAttribute("screenPaused", player.isPaused()
                || model.asMap().get("activeEvent") != null
                || ("city".equals(viewMode) && model.asMap().get("activeAuction") != null));
        return "main";
    }

    @GetMapping("/stocks/window")
    public String stockWindow(@RequestParam(required = false) String stockKey, Model model,
                              HttpSession session, HttpServletResponse response) {
        Long id = currentPlayerId(session);
        model.addAttribute("expired", id == null);
        model.addAttribute("stockWindowMode", true);
        model.addAttribute("appVersion", APP_VERSION);
        response.setHeader("Cache-Control", "no-store");
        if (id == null) {
            response.setStatus(401);
        } else {
            var player = gameService.player(id);
            if (gameService.stockContentUnlocked(player)) {
                model.addAttribute("player", player);
                model.addAttribute("viewMode", "stocks");
                mainPageModelAssembler.addStockAttributes(player, model, true, stockKey);
                var quote = (com.game.buildingstory.service.StockQuoteView) model.getAttribute("selectedStockQuote");
                if (quote != null) addDeskPreviews(model, player, quote.stock().key(), 1, quote.quantity() > 0 ? 1 : 0);
            }
        }
        return "stock-window";
    }

    @GetMapping("/stocks/chart-window")
    public String stockChartWindow(@RequestParam String stockKey,
                                   @RequestParam(required = false) Integer knownMarketDay,
                                   @RequestParam(required = false) String knownRevision,
                                   HttpSession session, HttpServletResponse response, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        Player player = gameService.player(playerId);
        if (!player.isStorySeen() || !gameService.stockContentUnlocked(player)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        response.setHeader("Cache-Control", "no-store");
        int marketDay = gameService.lastStockMarketUpdateDay(player);
        int chartMonth = GameCalendar.monthIndex(player.getElapsedDays());
        String revision = gameService.stockChartRevision(player, stockKey);
        if (revision != null && knownMarketDay != null && knownMarketDay == marketDay
                && revision.equals(knownRevision)) {
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return null;
        }
        var quote = gameService.selectedStockQuote(player, stockKey);
        if (!stockKey.equals(quote.stock().key())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("quote", quote);
        model.addAttribute("marketDay", marketDay);
        model.addAttribute("chartRevision", revision);
        model.addAttribute("stockChartMonth", chartMonth);
        model.addAttribute("playerId", playerId);
        companyMilestoneService.ensureHistory(player, stockKey);
        model.addAttribute("companyListingNew", companyMilestoneService.isNewListing(player, stockKey));
        model.addAttribute("companyChainStage", companyEventChainService.stageText(player, stockKey));
        model.addAttribute("selectedStockInterview", bigInvestorInterviewService.viewForStock(player, stockKey));
        return "stock-chart-window";
    }

    private void addDeskPreviews(Model model, Player player, String key, long buy, long sell) {
        if ("player-company".equals(key)) return;
        var previews = new java.util.HashMap<String, Object>();
        if (buy > 0) previews.put("buy", Map.of("quantity", buy, "preview", gameService.stockOrderPreview(player, "buy", key, buy)));
        if (sell > 0) previews.put("sell", Map.of("quantity", sell, "preview", gameService.stockOrderPreview(player, "sell", key, sell)));
        model.addAttribute("deskPreviews", previews);
    }

    @PostMapping(value = "/stocks/interview/{id}/answer", produces = "application/json")
    @ResponseBody
    public Map<String, Object> answerBigInvestorInterview(
            @PathVariable long id,
            @RequestParam String answer,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        String stockKey = bigInvestorInterviewService.stockKeyOf(playerId, id).orElse(null);
        com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer parsed;
        try {
            parsed = com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer.valueOf(answer);
        } catch (IllegalArgumentException ex) {
            return interviewActionPayload(false, "잘못된 답변입니다.", player, stockKey);
        }
        var result = bigInvestorInterviewService.answerFirst(
                playerId, id, parsed, gameService.lastStockMarketUpdateDay(player));
        return interviewActionPayload(result.succeeded(), result.message(), player, stockKey);
    }

    @PostMapping(value = "/stocks/interview/{id}/answer-second", produces = "application/json")
    @ResponseBody
    public Map<String, Object> answerBigInvestorInterviewSecond(
            @PathVariable long id,
            @RequestParam String answer,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        String stockKey = bigInvestorInterviewService.stockKeyOf(playerId, id).orElse(null);
        com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer parsed;
        try {
            parsed = com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer.valueOf(answer);
        } catch (IllegalArgumentException ex) {
            return interviewActionPayload(false, "잘못된 답변입니다.", player, stockKey);
        }
        var result = bigInvestorInterviewService.answerSecond(playerId, id, parsed);
        return interviewActionPayload(result.succeeded(), result.message(), player, stockKey);
    }

    @PostMapping(value = "/stocks/interview/{id}/dismiss", produces = "application/json")
    @ResponseBody
    public Map<String, Object> dismissBigInvestorInterviewArticle(
            @PathVariable long id,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        String stockKey = bigInvestorInterviewService.stockKeyOf(playerId, id).orElse(null);
        var result = bigInvestorInterviewService.dismissArticle(playerId, id);
        return interviewActionPayload(result.succeeded(), result.message(), player, stockKey);
    }

    private Map<String, Object> interviewActionPayload(boolean ok, String message, Player player, String stockKey) {
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("ok", ok);
        payload.put("message", message);
        payload.put("view", stockKey == null ? null : bigInvestorInterviewService.viewForStock(player, stockKey));
        payload.put("listTags", bigInvestorInterviewService.listTagsByStock(player));
        return payload;
    }

    @GetMapping(value = "/stocks/price-panel", produces = "text/html")
    public String stockPricePanel(@RequestParam String stockKey, @RequestParam(defaultValue = "false") boolean news,
                                  @RequestParam(defaultValue = "0") long deskBuy,
                                  @RequestParam(defaultValue = "0") long deskSell,
                                  HttpSession session,
                                  HttpServletResponse response, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var player = gameService.player(playerId);
        if (!player.isStorySeen() || !gameService.stockContentUnlocked(player)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        var quote = gameService.selectedStockQuote(player, stockKey);
        if (!stockKey.equals(quote.stock().key())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var quotes = gameService.stockListQuotes(player);
        var holdings = gameService.stockHoldingSummary(player, quotes);
        var signals = stockSignalService.signals(player);
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("quote", quote);
        model.addAttribute("viewMode", "stocks");
        model.addAttribute("stockChartMonth", GameCalendar.monthIndex(player.getElapsedDays()));
        model.addAttribute("companyListingNew", companyMilestoneService.isNewListing(player, stockKey));
        model.addAttribute("companyChainStage", companyEventChainService.stageText(player, stockKey));
        model.addAttribute("selectedStockInterview", bigInvestorInterviewService.viewForStock(player, stockKey));
        model.addAttribute("interviewListTags", bigInvestorInterviewService.listTagsByStock(player));
        if (deskBuy > 0 || deskSell > 0) addDeskPreviews(model, player, stockKey, deskBuy, deskSell);
        model.addAttribute("stockPriceRows", quotes.stream().map(row -> new StockPriceRow(
                row.stock().key(), row.currentPrice(), row.currentPrice() * row.stock().issuedShares(),
                row.marketCapText(), row.changePercent(), row.changePercentText(), row.changeDirection(),
                row.stock().idiosyncraticVolatilityPercent(), row.projectedDividendYield(), row.quantity(),
                row.valuationProfit(), row.valuationProfitText(), row.valuationText(),
                row.portfolioWeightPercent(holdings.totalValuation()),
                signals.getOrDefault(row.stock().key(), ""))).toList());
        model.addAttribute("stockPriceHoldings", holdings);
        model.addAttribute("includeNews", news);
        if (news) {
            mainPageModelAssembler.addStockNews(player, quote, model);
        } else {
            model.addAttribute("stockPriceNews", gameService.stockNewsArticles(player).stream()
                    .map(article -> new StockPriceNews(article.id(), article.pendingText(), article.priceWindowText())).toList());
        }
        return "fragments/stock-price-update :: panel";
    }

    @GetMapping("/stocks/shareholder-plaques")
    public String shareholderPlaques(@RequestParam(required = false) String stockKey, HttpSession session, Model model) {
        Player player = stockPlayer(session);
        model.addAttribute("shareholders", stockShareholderService.view(player, stockKey));
        return "fragments/shareholder-plaques :: content";
    }

    @PostMapping("/stocks/{stockKey}/meeting-vote")
    public String voteAtMeeting(@PathVariable String stockKey,
                                @RequestParam com.game.buildingstory.domain.ShareholderMeetingChoice choice,
                                HttpSession session, Model model) {
        Long playerId = stockPlayer(session).getId();
        var result = stockShareholderService.vote(playerId, stockKey, choice);
        if (!result.succeeded()) {
            model.addAttribute("shareholderError", result.message());
        }
        return shareholderPlaques(stockKey, session, model);
    }

    private Player stockPlayer(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        if (!player.isStorySeen() || !gameService.stockContentUnlocked(player)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return player;
    }

    public record StockPriceRow(String key, long price, long cap, String capText, double change, String changeText,
                                String direction, double volatility, Double dividendYield, long quantity, long profit,
                                String profitText, String valuationText, int weight, String signal) {}

    public record StockPriceNews(long id, String pending, String window) {}

    @GetMapping("/asset-flow")
    public String assetFlow(HttpSession session, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        Player player = gameService.player(playerId);
        var rent = gameService.currentRentEstimate(player);
        long expectedJobSalary = com.game.buildingstory.service.JobWorkService.expectedMonthlySalary(player);
        long expectedLoanInterest = -gameService.loans(player).stream()
                .mapToLong(Loan::getMonthlyPayment)
                .sum();
        long secretarySalary = gameService.personalSecretaryPayroll(player);
        long managerSalary = gameService.propertyManagers(player).stream()
                .mapToLong(gameService::propertyManagerSalaryDue)
                .sum();
        long expectedStaffSalary = -(secretarySalary + managerSalary);
        var trend = gameService.netWorthTrend(player);
        model.addAttribute("assetFlow", assetFlowService.view(player, trend.currentNetWorth(),
                new AssetFlowService.Expected(rent.net(), expectedJobSalary, expectedStaffSalary, expectedLoanInterest),
                gameService.annualReportHistory(player), annualReviews.companyGrades(player)));
        model.addAttribute("netWorthTrend", trend);
        model.addAttribute("assetMix", gameService.assetMix(player));
        return "fragments/main-asset-flow :: content";
    }

    @GetMapping("/achievements")
    public String achievements(HttpSession session, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        var categories = achievementBook.read(gameService.player(playerId));
        model.addAttribute("categories", categories);
        model.addAttribute("earned", categories.stream().mapToLong(AchievementBook.Category::completed).sum());
        model.addAttribute("total", categories.stream().mapToInt(category -> category.entries().size()).sum());
        return "fragments/main-achievements :: content";
    }

    @PostMapping("/achievements/check")
    @ResponseBody
    public List<String> checkAchievements(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        AchievementActivity.beginCheck(session);
        try {
            List<String> earned = achievementBook.collect(playerId);
            AchievementActivity.finishCheck(session);
            return earned;
        } catch (RuntimeException exception) {
            AchievementActivity.mark(session);
            throw exception;
        }
    }

    @GetMapping("/stocks")
    public String stocks(HttpSession session, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        return "redirect:/main?view=stocks";
    }

    @GetMapping("/company")
    public String company(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        return "redirect:/main?view=company";
    }

    @PostMapping("/offers/{offerId}/buy")
    public String buyOffer(@PathVariable long offerId, @RequestParam(defaultValue = "cash") String mode, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addDealNotice(redirectAttributes, gameService.buyOffer(playerId, offerId, "loan".equals(mode)));
        return "redirect:/main";
    }

    @PostMapping("/resign")
    public String resign(HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.resign(playerId));
        return "redirect:/main";
    }

    @GetMapping("/annual-report/{year}")
    public String annualReport(@PathVariable int year, HttpSession session, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var player = gameService.player(playerId);
        var legacy = gameService.annualReportHistory(player).stream().filter(row -> row.year() == year)
                .findFirst().orElse(null);
        var review = annualReviews.find(player, year, legacy);
        if (review == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        model.addAttribute("review", review);
        return "fragments/annual-review :: pages(review=${review},replay=true)";
    }

    @PostMapping("/annual-report/dismiss")
    public String dismissAnnualReport(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        gameService.dismissAnnualReport(playerId);
        return "redirect:/main";
    }

    @GetMapping("/buildings/{buildingId}/sale-preview")
    public String salePreview(@PathVariable long buildingId, HttpSession session, Model model) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var preview = gameService.buildingSalePreview(gameService.player(playerId), buildingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("sale", preview);
        return "fragments/building-sale :: content";
    }

    @PostMapping("/buildings/{buildingId}/sell")
    public String sellBuilding(@PathVariable long buildingId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addDealNotice(redirectAttributes, gameService.sellBuilding(playerId, buildingId));
        return "redirect:/main";
    }

    private void addDealNotice(RedirectAttributes redirectAttributes, BuildingDeal.Result result) {
        redirectAttributes.addFlashAttribute("notice", result.message());
        redirectAttributes.addFlashAttribute("noticeType", "building-deal");
        redirectAttributes.addFlashAttribute("buildingDeal", result.deal());
    }

    @PostMapping("/loans/{loanId}/repay")
    public String repayLoan(@PathVariable long loanId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addRepayNotice(redirectAttributes, playerId, loanId, () -> gameService.repayLoan(playerId, loanId));
        return "redirect:/main";
    }

    @PostMapping("/loans/{loanId}/repay-partial")
    public String repayLoanPartial(
            @PathVariable long loanId,
            @RequestParam(required = false) Long amount,
            @RequestParam(required = false) Integer percent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        long payAmount = amount == null ? 0L : amount;
        if (payAmount <= 0L && percent != null && percent > 0) {
            var player = gameService.player(playerId);
            long principal = gameService.loans(player).stream()
                    .filter(l -> l.getId().equals(loanId))
                    .mapToLong(com.game.buildingstory.domain.Loan::getPrincipal)
                    .findFirst().orElse(0L);
            payAmount = percent >= 100 ? principal : Math.max(1L, principal * percent / 100L);
        }
        long repayAmount = payAmount;
        addRepayNotice(redirectAttributes, playerId, loanId, () -> gameService.repayLoanPartial(playerId, loanId, repayAmount));
        return "redirect:/main";
    }

    /** 상환 결과를 알리고, 건물에 걸린 대출이 이번에 사라졌으면 완납 장면도 넘긴다. */
    private void addRepayNotice(RedirectAttributes redirectAttributes, long playerId, long loanId, Supplier<String> repay) {
        var payoff = gameService.loanPayoff(playerId, loanId);
        redirectAttributes.addFlashAttribute("notice", repay.get());
        redirectAttributes.addFlashAttribute("noticeType", "loan-principal");
        if (payoff.isPresent() && gameService.loanPayoff(playerId, loanId).isEmpty()) {
            redirectAttributes.addFlashAttribute("loanPayoff", payoff.get());
        }
    }

    @PostMapping("/loans/{loanId}/refinance")
    public String refinanceLoan(@PathVariable long loanId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.refinanceLoanRate(playerId, loanId));
        redirectAttributes.addFlashAttribute("noticeType", "loan-principal");
        return "redirect:/main";
    }

    @PostMapping("/loans/refinance-all")
    public String refinanceAllLoans(HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.refinanceAllLoans(playerId));
        redirectAttributes.addFlashAttribute("noticeType", "loan-principal");
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/mortgage")
    public String borrowAgainstBuilding(
            @PathVariable long buildingId,
            @RequestParam long amount,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.borrowAgainstBuilding(playerId, buildingId, amount));
        redirectAttributes.addFlashAttribute("noticeType", "loan-principal");
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/specialized")
    public String convertSpecializedBusiness(
            @PathVariable long buildingId,
            @RequestParam String businessType,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var type = com.game.buildingstory.domain.SpecializedBusinessType.fromKey(businessType);
        var result = gameService.convertToSpecializedBusiness(playerId, buildingId, type);
        redirectAttributes.addFlashAttribute("notice", result.message());
        if (result.succeeded()) {
            redirectAttributes.addFlashAttribute("specializedConversionPopup", result);
        }
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/specialized/revert")
    public String revertSpecializedBusiness(
            @PathVariable long buildingId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.revertToGeneralLease(playerId, buildingId));
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/repair")
    public String repairBuilding(@PathVariable long buildingId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.repairBuilding(playerId, buildingId));
        redirectAttributes.addFlashAttribute("noticeType", "building-repair");
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/rent-adjust")
    public String adjustBuildingRent(
            @PathVariable long buildingId,
            @RequestParam int percent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.adjustBuildingRent(playerId, buildingId, percent));
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/deposit-mode")
    public String toggleBuildingDepositMode(
            @PathVariable long buildingId,
            @RequestParam boolean depositMode,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.toggleBuildingDepositMode(playerId, buildingId, depositMode));
        return "redirect:/main";
    }

    @PostMapping("/buildings/{buildingId}/remodel")
    public String remodelBuilding(@PathVariable long buildingId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = gameService.remodelBuilding(playerId, buildingId);
        redirectAttributes.addFlashAttribute("notice", result.message());
        redirectAttributes.addFlashAttribute("buildingRemodel", result.remodel());
        return "redirect:/main";
    }

    @PostMapping("/pause/toggle")
    public String togglePause(
            @RequestParam(defaultValue = "city") String redirectView,
            @RequestParam(required = false) String selectedStockKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.togglePause(playerId));
        if ("stocks".equals(redirectView)) {
            return stockRedirect(selectedStockKey);
        }
        if ("company".equals(redirectView)) {
            return "redirect:/main?view=company";
        }
        if ("headquarters".equals(redirectView)) {
            return "redirect:/main?view=headquarters";
        }
        return "redirect:/main";
    }

    @PostMapping("/titles/select")
    public String selectTitle(@RequestParam(defaultValue = "") String title,
                              @RequestParam(required = false) String view,
                              HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", titleService.select(playerId, title));
        if ("stocks".equals(view)) {
            return "redirect:/main?view=stocks";
        }
        if ("company".equals(view)) {
            return "redirect:/main?view=company";
        }
        return "redirect:/main";
    }

    /** 화면 전환과 주식창의 거래가 겹쳐 어느 금액이 최신인지 모를 때 현재 잔고를 다시 읽는다. */
    @GetMapping(value = "/stocks/account", produces = "application/json")
    @ResponseBody
    public Map<String, String> stockAccount(HttpSession session, HttpServletResponse response) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        response.setHeader("Cache-Control", "no-store");
        return securitiesCashResponse(playerId, null, null, "");
    }

    @PostMapping("/stocks/account/deposit")
    @ResponseBody
    public Map<String, String> depositSecuritiesCash(@RequestParam long amount, @RequestParam(required = false) String stockKey,
                                                     @RequestParam(required = false) String ipoStockKey,
                                                     HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return Map.of("redirect", "/login");
        }
        String notice = gameService.depositSecuritiesCash(playerId, amount);
        return securitiesCashResponse(playerId, stockKey, ipoStockKey, notice);
    }

    @PostMapping("/stocks/account/withdraw")
    @ResponseBody
    public Map<String, String> withdrawSecuritiesCash(@RequestParam long amount, @RequestParam(required = false) String stockKey,
                                                      @RequestParam(required = false) String ipoStockKey,
                                                      HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return Map.of("redirect", "/login");
        }
        String notice = gameService.withdrawSecuritiesCash(playerId, amount);
        return securitiesCashResponse(playerId, stockKey, ipoStockKey, notice);
    }

    private Map<String, String> securitiesCashResponse(long playerId, String stockKey, String ipoStockKey, String notice) {
        Player player = gameService.player(playerId);
        return Map.of(
                "notice", notice,
                "cash", moneyText.format(player.getCash()),
                "cashRaw", String.valueOf(player.getCash()),
                "securitiesCash", gameService.stockMoneyText(player.getSecuritiesCash()),
                "securitiesCashRaw", String.valueOf(player.getSecuritiesCash()),
                "buyLimit", String.valueOf(gameService.stockBuyLimit(player, stockKey)),
                "ipoLimit", String.valueOf(gameService.npcIpoRequestLimit(player, ipoStockKey))
        );
    }

    @PostMapping("/stocks/{stockKey}/buy")
    public String buyStock(@PathVariable String stockKey, @RequestParam(defaultValue = "1") long quantity,
                           @RequestParam(defaultValue = "0") long expectedPrice,
                           @RequestParam(required = false) String windowPlayer, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        InlineActionError.report(session, redirectAttributes, windowPlayer == null ? "stock" : "desk", stockKey, "buy",
                gameService.buyStockResult(playerId, stockKey, quantity, expectedPrice));
        return stockRedirect(stockKey);
    }

    @PostMapping("/stocks/{stockKey}/buy-max")
    public String buyMaxStock(@PathVariable String stockKey, @RequestParam(required = false) String windowPlayer, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        InlineActionError.report(session, redirectAttributes, windowPlayer == null ? "stock" : "desk", stockKey, "buy",
                gameService.buyMaxStockResult(playerId, stockKey));
        return stockRedirect(stockKey);
    }

    @GetMapping(value = "/stocks/{stockKey}/order-preview", produces = "application/json")
    @ResponseBody
    public com.game.buildingstory.service.StockService.StockOrderPreview previewStockOrder(
            @PathVariable String stockKey,
            @RequestParam String side,
            @RequestParam(defaultValue = "1") long quantity,
            HttpSession session,
            HttpServletResponse response
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        response.setHeader("Cache-Control", "no-store");
        return gameService.stockOrderPreview(gameService.player(playerId), side, stockKey, quantity);
    }

    @PostMapping(value = "/stocks/{stockKey}/order", produces = "application/json")
    @ResponseBody
    public com.game.buildingstory.service.GameService.StockOrderResult orderStock(
            @PathVariable String stockKey,
            @RequestParam String side,
            @RequestParam(defaultValue = "1") long quantity,
            @RequestParam(defaultValue = "0") long expectedPrice,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return new com.game.buildingstory.service.GameService.StockOrderResult(
                    "FAILED", "로그인이 필요합니다.", 0L, "", expectedPrice, quantity, null, null);
        }
        return gameService.orderStock(playerId, side, stockKey, quantity, expectedPrice);
    }

    @PostMapping("/stocks/{stockKey}/sell")
    public String sellStock(@PathVariable String stockKey, @RequestParam(defaultValue = "1") long quantity,
                           @RequestParam(defaultValue = "0") long expectedPrice,
                           @RequestParam(required = false) String windowPlayer, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        InlineActionError.report(session, redirectAttributes, windowPlayer == null ? "stock" : "desk", stockKey, "sell",
                gameService.sellStockResult(playerId, stockKey, quantity, expectedPrice));
        return stockRedirect(stockKey);
    }

    @PostMapping("/stocks/{stockKey}/sell-all")
    public String sellAllStock(@PathVariable String stockKey, @RequestParam(required = false) String windowPlayer, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        InlineActionError.report(session, redirectAttributes, windowPlayer == null ? "stock" : "desk", stockKey, "sell",
                gameService.sellAllStockResult(playerId, stockKey));
        return stockRedirect(stockKey);
    }

    @PostMapping("/stocks/{stockKey}/limit-orders")
    public String createStockLimitOrder(
            @PathVariable String stockKey,
            @RequestParam String orderType,
            @RequestParam long targetPrice,
            @RequestParam(defaultValue = "1") long quantity,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                stockLimitOrderService.createOrder(playerId, stockKey, orderType, targetPrice, quantity));
        return stockRedirect(stockKey);
    }

    @PostMapping("/stocks/limit-orders/{orderId}/cancel")
    public String cancelStockLimitOrder(
            @PathVariable long orderId,
            @RequestParam(required = false) String stockKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", stockLimitOrderService.cancelOrder(playerId, orderId));
        return stockKey == null || stockKey.isBlank() ? "redirect:/main?view=stocks" : stockRedirect(stockKey);
    }

    @PostMapping("/stocks/limit-orders/{orderId}/cancel-linked")
    public String cancelStockLimitOrderLinked(
            @PathVariable long orderId,
            @RequestParam(required = false) String stockKey,
            @RequestParam(required = false) Long oppositeOrderId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                stockLimitOrderService.cancelOrder(playerId, orderId, true, oppositeOrderId));
        return stockKey == null || stockKey.isBlank() ? "redirect:/main?view=stocks" : stockRedirect(stockKey);
    }

    @PostMapping("/stocks/ipo/{stockKey}/subscribe")
    public String subscribeNpcIpo(
            @PathVariable String stockKey,
            @RequestParam(defaultValue = "1") long quantity,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.subscribeNpcIpo(playerId, stockKey, quantity));
        return "redirect:/main?view=stocks";
    }

    @PostMapping("/stocks/ipo/{stockKey}/result/read")
    @ResponseBody
    public Map<String, Boolean> acknowledgeNpcIpoResult(@PathVariable String stockKey, HttpSession session) {
        Long playerId = currentPlayerId(session);
        return Map.of("acknowledged", playerId != null && gameService.acknowledgeNpcIpoResult(playerId, stockKey));
    }

    @GetMapping("/stocks/news/{articleId}")
    @ResponseBody
    public StockNewsArticleView stockNewsDetail(@PathVariable long articleId, HttpSession session, HttpServletResponse response) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        if (!gameService.stockContentUnlocked(player)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        response.setHeader("Cache-Control", "no-store");
        return gameService.stockNewsArticle(player, articleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** 폰 증권 감시 앱 전용 경량 시세. 폰에서 매매하지 않고 관심종목/목표가 확인만 한다. */
    @GetMapping("/api/phone/stocks")
    @ResponseBody
    public Map<String, Object> phoneStocks(HttpSession session, HttpServletResponse response) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Player player = gameService.player(playerId);
        response.setHeader("Cache-Control", "no-store");
        if (!gameService.stockContentUnlocked(player)) {
            return Map.of("locked", true, "quotes", List.of());
        }
        List<Map<String, Object>> quotes = gameService.stockListQuotes(player).stream()
                .map(q -> {
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("key", q.stock().key());
                    row.put("name", q.stock().name());
                    row.put("industry", q.stock().industry());
                    row.put("currentPrice", q.currentPrice());
                    row.put("priceText", q.currentPriceText());
                    row.put("changePercent", q.changePercent());
                    row.put("changePercentText", q.changePercentText());
                    row.put("changeDirection", q.changeDirection());
                    row.put("quantity", q.quantity());
                    row.put("averagePriceText", q.averagePriceText());
                    row.put("valuationProfitText", q.valuationProfitText());
                    row.put("returnPercentText", q.returnPercentText());
                    return row;
                })
                .toList();
        return Map.of("locked", false, "quotes", quotes);
    }

    @PostMapping("/stocks/news/{articleId}/read")
    @ResponseBody
    public Map<String, Boolean> readStockNews(@PathVariable long articleId, HttpSession session) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null && gameService.markStockNewsRead(playerId, articleId));
    }

    @PostMapping("/donations")
    public String donate(@RequestParam(defaultValue = "1") int multiplier, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.donate(playerId, multiplier));
        return "redirect:/main";
    }

    @PostMapping("/luxury-items/{itemKey}/buy")
    public String buyLuxuryItem(@PathVariable String itemKey, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.buyLuxuryItem(playerId, itemKey));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/bid")
    public String bidAuction(@PathVariable long auctionId, @RequestParam int rate, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.bidAuction(playerId, auctionId, rate));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/raise")
    public String raiseAuctionBid(
            @PathVariable long auctionId,
            @RequestParam int increment,
            @RequestParam(required = false) Integer expectedRate,
            @RequestParam(required = false) Integer expectedTurn,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addNotice(redirectAttributes, gameService.raiseAuctionBid(playerId, auctionId, increment, expectedRate, expectedTurn));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/pass")
    public String passAuctionTurn(@PathVariable long auctionId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addNotice(redirectAttributes, gameService.passAuctionTurn(playerId, auctionId));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/withdraw")
    public String withdrawAuction(@PathVariable long auctionId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addNotice(redirectAttributes, gameService.withdrawAuction(playerId, auctionId));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/sign")
    public String signAuction(@PathVariable long auctionId, @RequestParam(defaultValue = "false") boolean signed,
                              HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        addDealNotice(redirectAttributes, gameService.signAuction(playerId, auctionId, signed));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/cancel")
    public String cancelAuction(@PathVariable long auctionId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.cancelAuction(playerId, auctionId));
        return "redirect:/main";
    }

    @PostMapping("/auctions/{auctionId}/complete")
    public String completeAuctionResult(@PathVariable long auctionId, HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        gameService.completeAuctionResult(playerId, auctionId);
        return "redirect:/main";
    }

    @PostMapping("/property-managers/hire")
    public String hirePropertyManager(
            @RequestParam String city,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.hirePropertyManager(playerId, city));
        return "redirect:/main";
    }

    @PostMapping("/owned-secretaries/{ownedSecretaryId}/return")
    public String returnSecretary(@PathVariable long ownedSecretaryId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.returnSecretary(playerId, ownedSecretaryId));
        return "redirect:/main";
    }

    @PostMapping("/owned-secretaries/{ownedSecretaryId}/train")
    public String trainSecretary(@PathVariable long ownedSecretaryId, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", gameService.trainSecretary(playerId, ownedSecretaryId));
        redirectAttributes.addFlashAttribute("noticeType", "secretary-training");
        return "redirect:/main";
    }

    @PostMapping(value = "/city", params = "!background")
    public String changeCity(@RequestParam String city, HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        String notice = changeCityAndMarkActivity(playerId, city, session);
        if (!notice.isBlank()) {
            redirectAttributes.addFlashAttribute("notice", notice);
        }
        return "redirect:/main";
    }

    @PostMapping(value = "/city", params = "background")
    @ResponseBody
    public Map<String, String> changeCityInBackground(@RequestParam String city, HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return Map.of("notice", changeCityAndMarkActivity(playerId, city, session));
    }

    private String changeCityAndMarkActivity(long playerId, String city, HttpSession session) {
        String notice = gameService.changeCity(playerId, city);
        if (!notice.isBlank()) AchievementActivity.mark(session);
        return notice;
    }

    @GetMapping(value = "/market/current", produces = "text/html;charset=UTF-8")
    public String currentMarket(HttpSession session, Model model, jakarta.servlet.http.HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var player = gameService.player(playerId);
        var personalCredit = gameService.personalCreditSnapshot(player);
        model.addAttribute("player", player);
        model.addAttribute("offers", gameService.offers(player));
        model.addAttribute("purchaseCooldownsByKey", gameService.purchaseCooldownDaysLeftByKey(player));
        model.addAttribute("personalCredit", personalCredit);
        model.addAttribute("availableLoanLimit", personalCredit.availableTotalLimit());
        return "fragments/main-market :: market";
    }

    @GetMapping(value = "/buildings/overview", produces = "text/html;charset=UTF-8")
    public String buildingsOverview(HttpSession session, Model model, jakarta.servlet.http.HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var player = gameService.player(playerId);
        try (var ignoredReadScope = com.game.buildingstory.service.CompanyReadCache.openScope(playerId, null)) {
            var allOwnedBuildings = gameService.allOwnedBuildings(player);
            java.util.Map<Long, BuildingCardMetrics> buildingMetricsById = new java.util.HashMap<>();
            for (var b : allOwnedBuildings) {
                long mv = gameService.currentBuildingValue(player, b);
                long profit = mv - b.getPurchasePrice();
                String profitPct = gameService.buildingValuationProfitPercentText(player, b);
                long effRent = gameService.effectiveMonthlyRent(player, b);
                boolean sellable = gameService.canSell(player, b);
                String sellText = gameService.sellAvailabilityText(player, b);
                buildingMetricsById.put(b.getId(), new BuildingCardMetrics(mv, profit, profitPct, effRent, sellable, sellText));
            }
            model.addAttribute("player", player);
            model.addAttribute("allOwnedBuildings", allOwnedBuildings);
            model.addAttribute("buildingMetricsById", buildingMetricsById);
        }
        return "fragments/buildings-overview :: rows";
    }

    @PostMapping("/tick")
    @ResponseBody
    public java.util.Map<String, Object> tick(
            @RequestParam(defaultValue = "city") String view,
            @RequestParam int expectedElapsedDays,
            @RequestParam(defaultValue = "false") boolean stockWindow,
            HttpSession session
    ) {
        // 프론트의 공통 시간 루프가 호출한다. 도시 외 화면은 도시 이벤트 표시를 지연시키는 모드로 하루를 진행한다.
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return java.util.Map.of("redirect", "/login");
        }
        var beforePlayer = gameService.player(playerId);
        boolean cityView = "city".equals(view);
        boolean stockView = "stocks".equals(view);
        boolean companyView = "company".equals(view);
        int beforeMarketDay = beforePlayer.isStockContentUnlocked() ? gameService.lastStockMarketUpdateDay(beforePlayer) : -1;
        int beforeOfferRefreshDay = beforePlayer.getNextOfferRefreshDay();
        long beforeCash = beforePlayer.getCash();
        int beforeReputation = beforePlayer.getReputation();
        int beforeQuarter = com.game.buildingstory.service.FiscalQuarter.currentPeriodIndex(beforePlayer);
        var result = gameService.tickWithNotices(playerId, !cityView, expectedElapsedDays);
        var player = gameService.player(playerId);
        boolean marketRefresh = cityView && (beforeOfferRefreshDay != player.getNextOfferRefreshDay()
                || beforeCash != player.getCash());
        var refreshReasons = new java.util.ArrayList<String>();
        if (!result.notice().isBlank()) refreshReasons.add("notice");
        if (result.shouldStop()) refreshReasons.add(result.terminalSignal().startsWith("AUCTION:") ? "auction" : "event");
        if (beforeReputation != player.getReputation()) refreshReasons.add("reputation");
        boolean stockPriceUpdated = player.isStockContentUnlocked() && beforeMarketDay != gameService.lastStockMarketUpdateDay(player);
        if (stockPriceUpdated) {
            if ((!cityView && !stockView && !companyView) || !refreshReasons.isEmpty() || !beforePlayer.isStockContentUnlocked()
                    || gameService.pendingNpcIpoResult(player).isPresent()
                    || (cityView && hasCityControlsAffectedByTime(player, beforeMarketDay))) {
                refreshReasons.add("stock-price");
            }
        }
        if (stockView && beforeQuarter != com.game.buildingstory.service.FiscalQuarter.currentPeriodIndex(player)) {
            refreshReasons.add("quarter");
        }
        boolean refresh = !refreshReasons.isEmpty();
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("notice", result.notice());
        body.put("secretaryPayrollNotice", result.secretaryPayrollNotice());
        body.put("refresh", refresh);
        body.put("refreshReasons", refreshReasons);
        body.put("stockPriceUpdated", stockPriceUpdated);
        body.put("stockPriceRefresh", stockView && stockPriceUpdated && !refresh);
        body.put("stockNewsRefresh", stockView && !refresh && gameService.hasStockNewsPublishedToday(player));
        body.put("elapsedDays", player.getElapsedDays());
        body.put("dateText", player.getCurrentDateText());
        body.put("cash", moneyText.format(player.getCash()));
        body.put("cashRaw", String.valueOf(player.getCash()));
        body.put("securitiesCash", gameService.stockMoneyText(player.getSecuritiesCash()));
        body.put("securitiesCashRaw", String.valueOf(player.getSecuritiesCash()));
        body.put("securitiesCashCompact", moneyText.format(player.getSecuritiesCash()));
        body.put("reputation", gameService.reputationText(player.getReputation()));
        body.put("title", titleService.sync(player).currentTitle());
        body.put("marketRefresh", marketRefresh);
        if (!refresh) {
            body.put("marketCountdown", Map.of("dueText", player.ddayText(player.offerRefreshDday()),
                    "progressPercent", player.offerRefreshProgressPercent()));
        }
        if (stockView && !refresh) {
            body.put("stockStatus", gameService.stockMarketStatus(player));
        }
        if (companyView && !refresh) {
            playerCompanyService.company(player).ifPresent(company -> {
                if (company.getTutorialStage().isOperational()) {
                    body.put("companyLive", Map.of(
                            "corporateCash", moneyText.format(company.getCorporateCash()),
                            "paidUsers", String.format("%,d명", company.getPaidUsers()),
                            "mrr", moneyText.format(company.getMonthlyRecurringRevenue())
                    ));
                }
            });
        }
        if (stockWindow && player.isStockContentUnlocked()) {
            body.put("stockWindow", Map.of(
                    "stockStatus", body.containsKey("stockStatus") ? body.get("stockStatus") : gameService.stockMarketStatus(player),
                    "stockPriceRefresh", stockPriceUpdated,
                    "stockNewsRefresh", stockPriceUpdated || (stockView && !refresh
                            ? Boolean.TRUE.equals(body.get("stockNewsRefresh")) : gameService.hasStockNewsPublishedToday(player)),
                    "month", player.getMonth(),
                    "quarterChanged", beforeQuarter != com.game.buildingstory.service.FiscalQuarter.currentPeriodIndex(player)));
        }
        String terminal = result.terminalSignal();
        if (terminal.startsWith("EVENT:")) {
            body.put("event", terminal.substring("EVENT:".length()));
        } else if (terminal.startsWith("AUCTION:")) {
            body.put("auction", terminal.substring("AUCTION:".length()));
        }
        return body;
    }

    private boolean hasCityControlsAffectedByTime(Player player, int lastMarketDay) {
        int today = player.getElapsedDays();
        int previous = Math.max(0, lastMarketDay);
        // Ordinary quote changes are not displayed on the city screen, but dated city controls still need fresh markup.
        if (player.isEmployed() && previous <= 30) return true;
        return gameService.ownedBuildings(player).stream().anyMatch(building ->
                building.isRepairRequested() || building.hasMoveOutNotice() || building.isReconstructionActive()
                || building.hasSpecialLeaseOffer(previous) || building.hasSpecialLeaseOffer(today)
                || building.tenantProtectedDaysLeft(previous) > 0 || building.rentAdjustCooldownDaysLeft(previous) > 0
                || building.agingStage(previous) != building.agingStage(today));
    }

    @PostMapping("/company/hq/upgrade")
    public String startHqUpgrade(HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.startHqUpgrade(playerId);
        addConstructionNotice(redirectAttributes, playerId, "HQ", result);
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/company/hq/openings/read")
    @ResponseBody
    public Map<String, Boolean> readHqOpening(@RequestParam String code, HttpSession session) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null && companyHeadquartersService.markOpeningSeen(playerId, code));
    }

    @PostMapping("/company/hq/branches/{region}/negotiate")
    public String startBranchNegotiation(
            @PathVariable String region,
            @RequestParam String pact,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.startBranchNegotiation(playerId, region, pact);
        addNotice(redirectAttributes, result.message());
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/company/hq/branches/{region}/build")
    public String purchaseLandAndBuildBranch(
            @PathVariable String region,
            @RequestParam(defaultValue = "false") boolean largePlot,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.purchaseLandAndStartConstruction(playerId, region, largePlot);
        addConstructionNotice(redirectAttributes, playerId, region, result);
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/company/hq/branches/{region}/expand-plot")
    public String expandBranchPlot(
            @PathVariable String region,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.expandBranchPlot(playerId, region);
        addNotice(redirectAttributes, result.message());
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/company/hq/branches/{region}/upgrade")
    public String startBranchUpgrade(
            @PathVariable String region,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.startBranchUpgrade(playerId, region);
        addConstructionNotice(redirectAttributes, playerId, region, result);
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/company/hq/events/resolve")
    public String resolveHqEvent(
            @RequestParam String choice,
            @RequestParam(required = false) Integer eventId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyHeadquartersService.resolveActiveEvent(playerId, choice, eventId);
        addNotice(redirectAttributes, result.message());
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/events/{eventId}/complete")
    public String completeEvent(@PathVariable long eventId,
                                @RequestParam(defaultValue = "false") boolean travel,
                                @RequestParam(defaultValue = "false") boolean goStocks,
                                HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        boolean returnToCompany = isCompanyScreenEvent(playerId, eventId);
        var active = gameService.activeEvent(playerId).filter(event -> event.getId() == eventId);
        String openedCity = travel ? active.map(com.game.buildingstory.service.CityOpeningService::openedCity).orElse(null) : null;
        boolean openStocks = goStocks && active.map(com.game.buildingstory.service.StockService::isStockOpeningEvent).orElse(false);
        gameService.completeEvent(playerId, eventId);
        if (openedCity != null) {
            return changeCity(openedCity, session, redirectAttributes);
        }
        if (openStocks) {
            return "redirect:/main?view=stocks";
        }
        return returnToCompany ? "redirect:/main?view=company" : "redirect:/main";
    }

    @PostMapping("/events/{eventId}/cancel")
    public String cancelEvent(@PathVariable long eventId, HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        boolean returnToCompany = isCompanyScreenEvent(playerId, eventId);
        gameService.cancelEvent(playerId, eventId);
        return returnToCompany ? "redirect:/main?view=company" : "redirect:/main";
    }

    private boolean isCompanyScreenEvent(Long playerId, long eventId) {
        Player player = gameService.player(playerId);
        return gameService.activeEvent(player)
                .filter(ev -> Long.valueOf(eventId).equals(ev.getId()))
                .map(ev -> com.game.buildingstory.service.CompanyFoundationStoryService.EFFECT_COMPANY_LAUNCH_COMIC
                        .equals(ev.getEffectKey())
                        || com.game.buildingstory.service.CompanyAccessService.FOUNDATION_UNLOCK_EFFECT
                        .equals(ev.getEffectKey()))
                .orElse(false);
    }

    private void addConstructionNotice(RedirectAttributes redirectAttributes, long playerId, String site,
                                       com.game.buildingstory.service.CompanyHeadquartersService.ActionResult result) {
        addNotice(redirectAttributes, result.message());
        if (result.succeeded()) {
            redirectAttributes.addFlashAttribute("hqConstruction", companyHeadquartersService.ongoingConstruction(playerId, site));
        }
    }

    private void addNotice(RedirectAttributes redirectAttributes, String notice) {
        if (notice != null && !notice.isBlank()) {
            redirectAttributes.addFlashAttribute("notice", notice);
        }
    }

    private String stockRedirect(String stockKey) {
        if (stockKey == null || stockKey.isBlank()) {
            return "redirect:/main?view=stocks";
        }
        return "redirect:/main?view=stocks&stockKey=" + stockKey;
    }

    private Long currentPlayerId(HttpSession session) {
        return (Long) session.getAttribute(SessionKeys.PLAYER_ID);
    }

}
