package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockMarketRegimeState;
import com.game.buildingstory.repo.StockMarketRegimeStateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Random;

@Service
@Transactional
public class StockMarketRegimeService {
    private final StockMarketRegimeStateRepository repository;
    private final Random random = new Random();

    public StockMarketRegimeService(StockMarketRegimeStateRepository repository) {
        this.repository = repository;
    }

    public StockMarketRegimeState ensureInitialized(Player player) {
        return repository.findByPlayer(player).orElseGet(() ->
                repository.save(new StockMarketRegimeState(player, StockMarketRegime.NEUTRAL.name(), duration())));
    }

    public MarketPulse currentPulse(Player player) {
        StockMarketRegime regime = currentRegime(player);
        double effect = switch (regime) {
            case EXPANSION -> 0.30 + StockPriceModel.heavyTailed(random) * 0.65;
            case NEUTRAL -> 0.14 + StockPriceModel.heavyTailed(random) * 0.65;
            case RECESSION -> -0.20 + StockPriceModel.heavyTailed(random);
        };
        return new MarketPulse(regime, effect);
    }

    public void advance(Player player) {
        StockMarketRegimeState state = ensureInitialized(player);
        StockMarketRegime current = StockMarketRegime.valueOf(state.getRegime());
        state.advance(nextRegime(current).name(), duration());
    }

    /** 이번 5일 가격 경로에 사용한 국면을 분기 실적용 누적값에 기록한다. */
    public void recordQuarterExposure(Player player) {
        ensureInitialized(player).recordQuarterExposure();
    }

    /** 분기 결산이 누적 경기 노출을 한 번만 사용하도록 읽기와 초기화를 함께 수행한다. */
    public RegimeExposure consumeQuarterExposure(Player player) {
        StockMarketRegimeState state = ensureInitialized(player);
        RegimeExposure exposure = new RegimeExposure(
                state.getQuarterExpansionUpdates(),
                state.getQuarterNeutralUpdates(),
                state.getQuarterRecessionUpdates()
        );
        state.clearQuarterExposure();
        return exposure;
    }

    /** 분기마다 발표한 경기 지표를 다음 발표 때까지 시장 현황에 보여준다. */
    public void recordIndicators(Player player, String text) {
        ensureInitialized(player).recordIndicators(text);
    }

    /** 상장기업의 분기 이자율(0.01% 단위). */
    @Transactional(readOnly = true)
    public int interestBasisPoints(Player player) {
        return repository.findByPlayer(player).map(StockMarketRegimeState::getInterestBasisPoints)
                .orElse(ListedCompanyFinancialService.QUARTERLY_INTEREST_BASIS_POINTS);
    }

    public int changeInterest(Player player, int change) {
        StockMarketRegimeState state = ensureInitialized(player);
        state.changeInterest(NewsDifferencePolicy.changedInterest(state.getInterestBasisPoints(), change));
        return state.getInterestBasisPoints();
    }

    @Transactional(readOnly = true)
    public String indicatorText(Player player) {
        return repository.findByPlayer(player).map(StockMarketRegimeState::getIndicatorText).orElse("다음 분기 발표");
    }

    @Transactional(readOnly = true)
    public StockMarketRegime currentRegime(Player player) {
        return repository.findByPlayer(player)
                .map(state -> StockMarketRegime.valueOf(state.getRegime()))
                .orElse(StockMarketRegime.NEUTRAL);
    }

    private StockMarketRegime nextRegime(StockMarketRegime current) {
        int roll = random.nextInt(100);
        return switch (current) {
            case EXPANSION -> roll < 55 ? StockMarketRegime.EXPANSION
                    : roll < 90 ? StockMarketRegime.NEUTRAL : StockMarketRegime.RECESSION;
            case NEUTRAL -> roll < 30 ? StockMarketRegime.EXPANSION
                    : roll < 70 ? StockMarketRegime.NEUTRAL : StockMarketRegime.RECESSION;
            case RECESSION -> roll < 10 ? StockMarketRegime.EXPANSION
                    : roll < 45 ? StockMarketRegime.NEUTRAL : StockMarketRegime.RECESSION;
        };
    }

    private int duration() {
        return random.nextInt(12, 25);
    }

    public record MarketPulse(StockMarketRegime regime, double effectPercent) {
    }

    public record RegimeExposure(int expansionUpdates, int neutralUpdates, int recessionUpdates) {
        public int totalUpdates() {
            return expansionUpdates + neutralUpdates + recessionUpdates;
        }
    }
}
