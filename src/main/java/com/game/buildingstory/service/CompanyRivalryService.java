package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 한 회사의 큰일이 같은 업종 경쟁사에게 번지게 한다.
 *
 * <p>대형 사고, 신제품 대호황, 공급 계약 확정이 나온 날 경쟁사 기사를 함께 낸다. 이득이 될지 손해가 될지는
 * 정해져 있지 않고, 사정이 좋은 회사가 기회를 조금 더 자주 잡는다.</p>
 */
@Service
@Transactional
public class CompanyRivalryService {
    static final String NEWS_FAMILY = "경쟁사소식";
    static final String FACT_LABEL = "관련 회사";
    /** 사고는 경쟁사에게 기회일 때가 많고, 신제품과 수주는 부담일 때가 많다. */
    private static final int LEAN_PERCENT = 20;

    private final StockNewsArticleRepository articleRepository;
    private final StockUniverseService stockUniverseService;
    private final ListedCompanyFinancialCatalog financialCatalog;
    private final ListedCompanyFinancialService financialService;
    private final CompanyStandingService standingService;
    private final Random random = new Random();

    public CompanyRivalryService(StockNewsArticleRepository articleRepository, StockUniverseService stockUniverseService,
                                 ListedCompanyFinancialCatalog financialCatalog, ListedCompanyFinancialService financialService,
                                 CompanyStandingService standingService) {
        this.articleRepository = articleRepository;
        this.stockUniverseService = stockUniverseService;
        this.financialCatalog = financialCatalog;
        this.financialService = financialService;
        this.standingService = standingService;
    }

    private record Reaction(String title, String first, String second, int priceBasisPoints, StockCompanyFinancialEffect effect) {
    }

    /**
     * 오늘 나온 큰일마다 경쟁사 기사를 낸다. 봉을 계산하기 전에 불러야 같은 봉에서 함께 움직인다.
     * 오늘 자기 큰일이 있거나 이미 한 번 반응한 회사는 건너뛴다.
     */
    public void publishDueNews(Player player) {
        List<StockNewsArticle> events = articleRepository
                .findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(player, player.getElapsedDays())
                .stream().filter(article -> trigger(article.getEventKey()) != null).toList();
        Set<String> busy = events.stream().map(StockNewsArticle::getStockKey).collect(Collectors.toSet());
        for (StockNewsArticle event : events) {
            rival(player, event.getStockKey()).filter(rival -> busy.add(rival.key())).ifPresent(rival -> react(player, event, rival));
        }
    }

    /** 이 회사에 큰일이 나면 함께 움직이는 회사. 내 회사와 짝이 없는 회사는 비어 있다. */
    @Transactional(readOnly = true)
    public Optional<StockSpec> rival(Player player, String stockKey) {
        List<StockSpec> stocks = stockUniverseService.baseStocks(player);
        return stocks.stream().filter(stock -> stock.key().equals(stockKey)).findFirst()
                .flatMap(stock -> financialCatalog.closestRival(stock, stocks));
    }

    private void react(Player player, StockNewsArticle event, StockSpec rival) {
        Trigger trigger = trigger(event.getEventKey());
        int gainPercent = CompanyStandingService.upturnPercent(standingService.standings(player), rival.key())
                + (trigger == Trigger.DISASTER ? LEAN_PERCENT : -LEAN_PERCENT);
        Reaction reaction = reaction(trigger, random.nextInt(100) < gainPercent, event.getCompanyName());
        StockNewsArticle article = articleRepository.save(new StockNewsArticle(player, "rival:" + event.getId(), NEWS_FAMILY,
                rival.industry(), rival.key(), rival.name(),
                reaction.priceBasisPoints() > 0 ? StockNewsDirection.POSITIVE : StockNewsDirection.NEGATIVE, "회사 공시",
                rival.name() + ", " + reaction.title(), reaction.first(), reaction.second(),
                CompanyDecisionService.scaled(rival, reaction.priceBasisPoints()), 1));
        article.recordAppliedCompanyEffect(financialService.applyCompanyNews(player, rival.key(), reaction.effect()));
        article.showFacts(StockNewsArticleView.Fact.line(FACT_LABEL, event.getCompanyName()));
        if (event.getSummaryFacts() == null) {
            event.showFacts(StockNewsArticleView.Fact.line(FACT_LABEL, rival.name()));
        }
    }

    private enum Trigger { DISASTER, PRODUCT_BOOM, CONTRACT }

    private static Trigger trigger(String eventKey) {
        if (eventKey.endsWith("-special-disaster")) return Trigger.DISASTER;
        if (eventKey.endsWith("-special-product_boom")) return Trigger.PRODUCT_BOOM;
        return eventKey.endsWith("-chain-contract-2") ? Trigger.CONTRACT : null;
    }

    private static Reaction reaction(Trigger trigger, boolean gain, String other) {
        return switch (trigger) {
            case DISASTER -> gain
                    ? new Reaction(other + " 사고에 대체 주문 늘어", other + "의 설비 사고 뒤 급히 거래처를 찾는 고객이 넘어오고 있다고 밝혔다.",
                    "늘어난 주문은 다음 결산 매출에 들어간다.", 600, new StockCompanyFinancialEffect(350, 0, 0, 0))
                    : new Reaction(other + " 사고 뒤 설비 점검", other + "의 사고 설비와 같은 종류를 쓰고 있어 점검에 들어갔다고 공시했다.",
                    "점검하는 동안 비용이 늘고 일부 공급이 늦어진다.", -500, new StockCompanyFinancialEffect(-150, 80, 0, 0));
            case PRODUCT_BOOM -> gain
                    ? new Reaction(other + " 품절에 주문 늘어", other + "의 신제품이 동나면서 비슷한 제품을 찾는 고객이 넘어왔다고 밝혔다.",
                    "공급을 늘려 주문을 맞추고 있다.", 450, new StockCompanyFinancialEffect(250, 0, 0, 0))
                    : new Reaction(other + " 신제품에 고객 이탈", other + "의 신제품으로 옮겨 가는 고객이 늘고 있다고 밝혔다.",
                    "판촉을 늘려 고객을 붙잡겠다고 덧붙였다.", -500, new StockCompanyFinancialEffect(-250, 50, 0, 0));
            case CONTRACT -> gain
                    ? new Reaction(other + " 계약 뒤 문의 늘어", other + "의 공급 계약 뒤 같은 업종의 다른 고객도 계약을 서두르고 있다고 밝혔다.",
                    "새로 맺은 계약은 다음 결산 매출에 들어간다.", 400, new StockCompanyFinancialEffect(200, 0, 0, 0))
                    : new Reaction(other + "에 대형 계약 내줘", "같은 고객을 두고 협상했지만 계약은 " + other + "에 돌아갔다고 밝혔다.",
                    "이 고객에게서 기대하던 매출은 다음 결산부터 빠진다.", -450, new StockCompanyFinancialEffect(-250, 0, 0, 0));
        };
    }
}
