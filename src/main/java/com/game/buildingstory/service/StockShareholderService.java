package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderMeetingChoice;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.StockShareholderView.Goal;
import com.game.buildingstory.service.StockShareholderView.Meeting;
import com.game.buildingstory.service.StockShareholderView.Plaque;
import com.game.buildingstory.service.StockShareholderView.Step;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 보유 지분으로 정하는 주주 등급과 해마다 1월에 열리는 주주총회. 주주총회 투표는 내 배당에만 영향을 준다. */
@Service
@Transactional(readOnly = true)
public class StockShareholderService {
    private static final int PRICE_UPDATE_DAYS = 5;

    private final PlayerRepository playerRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final ListedCompanyRepository listedCompanyRepository;
    private final StockUniverseService stockUniverseService;
    private final StockLiquidityService liquidityService;
    private final StockLiquidityPolicy liquidityPolicy;
    private final StockService stockService;

    public StockShareholderService(PlayerRepository playerRepository, OwnedStockRepository ownedStockRepository,
                                   ListedCompanyRepository listedCompanyRepository,
                                   StockUniverseService stockUniverseService, StockLiquidityService liquidityService,
                                   StockLiquidityPolicy liquidityPolicy, StockService stockService) {
        this.playerRepository = playerRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.stockUniverseService = stockUniverseService;
        this.liquidityService = liquidityService;
        this.liquidityPolicy = liquidityPolicy;
        this.stockService = stockService;
    }

    /** stockKey가 없거나 고를 수 없는 회사면 투표할 회사를, 투표할 곳도 없으면 다음 등급까지 가장 적은 돈이 드는 보유 회사(없으면 전체)를 보여 준다. */
    public StockShareholderView view(Player player, String stockKey) {
        Map<String, ListedCompany> companies = companies(player);
        Map<String, OwnedStock> owned = ownedStockRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(OwnedStock::getStockKey, Function.identity()));
        List<Plaque> plaques = stockService.stockListQuotes(player).stream()
                .filter(quote -> !stockUniverseService.isPlayerCompany(quote.stock().key())
                        && companies.containsKey(quote.stock().key()))
                .sorted(Comparator.comparingLong(quote ->
                        quote.currentPrice() * companies.get(quote.stock().key()).getIssuedShares()))
                .map(quote -> plaque(quote, companies.get(quote.stock().key()), owned.get(quote.stock().key())))
                .toList();
        Plaque focus = plaques.stream().filter(plaque -> plaque.key().equals(stockKey)).findFirst()
                .or(() -> plaques.stream().filter(Plaque::meetingOpen).findFirst())
                .or(() -> cheapest(plaques.stream().filter(plaque -> plaque.tierTitle() != null).toList()))
                .or(() -> cheapest(plaques))
                .orElseGet(plaques::getFirst);
        return new StockShareholderView(goal(player, focus, companies.get(focus.key()), owned.get(focus.key())), plaques);
    }

    private static Optional<Plaque> cheapest(List<Plaque> plaques) {
        return plaques.stream().filter(plaque -> plaque.nextCost() != null)
                .min(Comparator.comparingLong(Plaque::nextCost));
    }

    /** 1월 1일 결산 직후 투표할 수 있는 회사 이름. */
    public List<String> openMeetingNames(Player player) {
        Map<String, ListedCompany> companies = companies(player);
        return ownedStockRepository.findByPlayer(player).stream()
                .filter(stock -> companies.containsKey(stock.getStockKey())
                        && !stockUniverseService.isPlayerCompany(stock.getStockKey())
                        && meetingState(companies.get(stock.getStockKey()), stock) == Meeting.State.OPEN)
                .map(stock -> stockUniverseService.find(player, stock.getStockKey()).orElseThrow().name())
                .toList();
    }

    private Map<String, ListedCompany> companies(Player player) {
        return listedCompanyRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(ListedCompany::getStockKey, Function.identity()));
    }

    /** 주문 칸에 한 줄로 보여 줄 지금 등급과 다음 등급. */
    public static Standing standing(long shares, long issued) {
        Optional<ShareholderTier> tier = ShareholderTier.of(shares, issued);
        Optional<ShareholderTier> next = nextTier(tier);
        return new Standing(tier.map(ShareholderTier::title).orElse(null), next.map(ShareholderTier::title).orElse(null),
                next.map(target -> target.requiredShares(issued) - shares).orElse(0L),
                progressPercent(shares, issued, tier, next));
    }

    public record Standing(String tierTitle, String nextTitle, long remainingShares, int progressPercent) {
    }

    @Transactional
    public ActionResult vote(long playerId, String stockKey, ShareholderMeetingChoice choice) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedStock stock = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        if (stock == null || company == null || meetingState(company, stock) != Meeting.State.OPEN) {
            return ActionResult.failure("지금은 투표할 수 있는 주주총회가 아닙니다");
        }
        stock.voteAtMeeting(company.getLatestSettledFiscalPeriod(), choice);
        return ActionResult.success("주주총회 투표 완료 · " + choice.title());
    }

    /** 주주총회는 4분기 결산(1월 1일)부터 다음 분기 결산 전까지 열린다. */
    private static Meeting.State meetingState(ListedCompany company, OwnedStock stock) {
        int period = company.getLatestSettledFiscalPeriod();
        boolean invited = stock != null && ShareholderTier.of(stock.getQuantity(), company.getIssuedShares())
                .filter(tier -> tier.meetingBonusPercent() > 0).isPresent();
        if (!invited) return Meeting.State.NOT_INVITED;
        if (stock.getMeetingVotePeriod() != null && period - stock.getMeetingVotePeriod() < 4) return Meeting.State.VOTED;
        if (company.getDividendPayoutBasisPoints() == 0) return Meeting.State.NO_DIVIDEND;
        return FiscalQuarter.quarter(period) == 4 ? Meeting.State.OPEN : Meeting.State.WAITING;
    }

    private Plaque plaque(StockListQuoteView quote, ListedCompany company, OwnedStock stock) {
        long shares = quote.quantity();
        long issued = company.getIssuedShares();
        Optional<ShareholderTier> tier = ShareholderTier.of(shares, issued);
        Optional<ShareholderTier> next = nextTier(tier);
        return new Plaque(quote.stock().key(), quote.stock().name(), tier.map(ShareholderTier::title).orElse(null),
                percentText(shares, issued), next.map(ShareholderTier::title).orElse(null),
                next.map(target -> readableCost(stockService.projectedBuyCost(
                        quote.currentPrice(), target.requiredShares(issued) - shares))).orElse(null),
                meetingState(company, stock) == Meeting.State.OPEN);
    }

    private Goal goal(Player player, Plaque plaque, ListedCompany company, OwnedStock owned) {
        long shares = owned == null ? 0 : owned.getQuantity();
        long issued = company.getIssuedShares();
        Optional<ShareholderTier> tier = ShareholderTier.of(shares, issued);
        Optional<ShareholderTier> next = nextTier(tier);
        long remaining = next.map(target -> target.requiredShares(issued) - shares).orElse(0L);
        StockSpec stock = stockUniverseService.find(player, plaque.key()).orElseThrow();
        long perUpdate = liquidityPolicy.capacity(stock, Math.max(1L, issued - company.getFounderShares()));
        long later = Math.max(0, remaining - liquidityService.availableBuyQuantity(player, company));
        List<Step> steps = Arrays.stream(ShareholderTier.values())
                .map(step -> new Step(step.percentText(), step.title(), step.reward(),
                        tier.filter(reached -> reached.compareTo(step) >= 0).isPresent(), next.filter(step::equals).isPresent()))
                .toList();
        return new Goal(plaque.key(), plaque.name(), plaque.tierTitle(), plaque.sharePercentText(),
                progressPercent(shares, issued, tier, next), plaque.nextTitle(), remaining,
                plaque.nextCost() == null ? 0 : plaque.nextCost(), player.getSecuritiesCash(),
                (int) (Math.ceilDiv(later, perUpdate) * PRICE_UPDATE_DAYS), perUpdate, steps, meeting(company, owned, tier));
    }

    private static Meeting meeting(ListedCompany company, OwnedStock owned, Optional<ShareholderTier> tier) {
        Meeting.State state = meetingState(company, owned);
        int percent = tier.map(ShareholderTier::meetingBonusPercent).orElse(0);
        int yearEndPercent = percent * ShareholderMeetingChoice.YEAR_END_MULTIPLIER;
        long quarterly = owned == null ? 0
                : Math.multiplyExact(NpcDividendPolicy.projectedPerShare(company), owned.getQuantity());
        boolean voted = state == Meeting.State.VOTED;
        return new Meeting(state, quarterly * percent / 100, quarterly * yearEndPercent / 100, percent, yearEndPercent,
                voted ? owned.getMeetingVoteChoice() : null,
                voted ? 4 - (company.getLatestSettledFiscalPeriod() - owned.getMeetingVotePeriod()) : 0);
    }

    /** 가격 영향에 따라 달라지는 예상 금액이라 10억원부터는 억 단위로 올림한다. */
    private static long readableCost(long cost) {
        return cost < 1_000_000_000L ? cost : Math.ceilDiv(cost, 100_000_000L) * 100_000_000L;
    }

    private static Optional<ShareholderTier> nextTier(Optional<ShareholderTier> tier) {
        return tier.isEmpty() ? Optional.of(ShareholderTier.REGISTERED) : tier.get().next();
    }

    /** 등급 사이를 같은 너비로 놓은 막대에서 지금 위치. */
    private static int progressPercent(long shares, long issued, Optional<ShareholderTier> tier, Optional<ShareholderTier> next) {
        if (next.isEmpty()) return 100;
        long from = tier.map(reached -> reached.requiredShares(issued)).orElse(0L);
        long to = next.get().requiredShares(issued);
        return (int) (next.get().ordinal() * 25 + (shares - from) * 25 / (to - from));
    }

    static String percentText(long shares, long issued) {
        double percent = shares * 100.0 / issued;
        return shares > 0 && percent < 0.01 ? "0.01% 미만"
                : java.math.BigDecimal.valueOf(percent).setScale(2, java.math.RoundingMode.DOWN).toPlainString() + "%";
    }
}
