package com.game.buildingstory.service;

import com.game.buildingstory.domain.BigInvestorInterview;
import com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.Status;
import com.game.buildingstory.domain.CompanyDecision;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.domain.StockLiquidityState;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.BigInvestorInterviewRepository;
import com.game.buildingstory.repo.CompanyDecisionRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BigInvestorInterviewTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlatformTransactionManager transactionManager;

    @Autowired private BigInvestorInterviewModel model;
    @Autowired private BigInvestorInterviewService interviewService;
    @Autowired private BigInvestorInterviewRepository interviewRepository;
    @Autowired private CompanyDecisionRepository decisionRepository;
    @Autowired private ListedCompanyRepository listedCompanyRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private StockService stockService;
    @Autowired private StockMarketRegimeService stockMarketRegimeService;
    @Autowired private StockMarketNewsService stockMarketNewsService;
    @Autowired private StockIndustryNewsService stockIndustryNewsService;
    @Autowired private StockCompanyNewsService stockCompanyNewsService;
    @Autowired private CompanyEventChainService companyEventChainService;
    @Autowired private CompanySpecialEventService companySpecialEventService;
    @Autowired private CompanyRivalryService companyRivalryService;
    @Autowired private CompanyDecisionService companyDecisionService;
    @Autowired private StockLiquidityService stockLiquidityService;
    @Autowired private StockLiquidityStateRepository liquidityStateRepository;
    @Autowired private StockLiquidityPolicy liquidityPolicy;
    @Autowired private StockDividendService stockDividendService;
    @Autowired private StockLimitOrderService stockLimitOrderService;
    @Autowired private StockPriceHistoryRepository priceHistoryRepository;

    @Test
    void noHintMonteCarlo200kMeanNextChangeIsZeroAcrossCrowdBucketsAndPreviousDirectionAndStillConfident() {
        int trials = 200_000;
        SplittableRandom rng = new SplittableRandom(20261230L);

        for (FirstAnswer answer : new FirstAnswer[]{FirstAnswer.CONFIDENT, FirstAnswer.WATCH}) {
            double[] bucketSum = new double[5];
            long[] bucketCount = new long[5];
            double upSum = 0.0;
            long upCount = 0;
            double downSum = 0.0;
            long downCount = 0;

            for (int trial = 0; trial < trials; trial++) {
                double pPrev = 0.0;
                double p = model.firstUpdateHeat(answer, 1.0, rng);
                for (int step = 2; step < 12; step++) {
                    double prevDelta = p - pPrev;
                    double c = model.crowdRatio(p);
                    int bucket = Math.min(4, (int) Math.floor(c * 5.0));
                    double nextP = model.nextUpdateHeat(p, answer, 1.0, null, rng);
                    double delta = nextP - p;

                    bucketSum[bucket] += delta;
                    bucketCount[bucket]++;
                    if (prevDelta > 0.0) {
                        upSum += delta;
                        upCount++;
                    } else if (prevDelta < 0.0) {
                        downSum += delta;
                        downCount++;
                    }
                    pPrev = p;
                    p = nextP;
                }
            }

            for (int b = 0; b < 5; b++) {
                if (bucketCount[b] >= 500) {
                    double meanPercentPoints = (bucketSum[b] / bucketCount[b]) * 100.0;
                    assertThat(meanPercentPoints)
                            .as("%s crowd bucket %d (n=%d)", answer, b, bucketCount[b])
                            .isCloseTo(0.0, within(0.10));
                }
            }
            assertThat((upSum / upCount) * 100.0)
                    .as("%s after up (n=%d)", answer, upCount)
                    .isCloseTo(0.0, within(0.10));
            assertThat((downSum / downCount) * 100.0)
                    .as("%s after down (n=%d)", answer, downCount)
                    .isCloseTo(0.0, within(0.10));
        }

        // [그렇습니다] 다음 한 번도 평균 변화 0 (±0.1%p 이내)
        double stillSum = 0.0;
        for (int trial = 0; trial < trials; trial++) {
            double p = model.firstUpdateHeat(FirstAnswer.CONFIDENT, 1.0, rng);
            double nextP = model.nextUpdateHeat(p, FirstAnswer.CONFIDENT, 1.0, SecondAnswer.STILL_CONFIDENT, rng);
            stillSum += (nextP - p);
        }
        assertThat((stillSum / trials) * 100.0)
                .as("[그렇습니다] 다음 한 번 평균 변화")
                .isCloseTo(0.0, within(0.10));
    }

    @Test
    @Transactional
    void heatBeforeResultDayIsIdenticalRegardlessOfDecisionSuccess() {
        Player pSuccess = preparedStockPlayer("iv-indep-ok", "dailybrew", 0.015);
        Player pFail = preparedStockPlayer("iv-indep-fail", "dailybrew", 0.015);

        int startDay = pSuccess.getElapsedDays();
        int dueDay = startDay + 50;
        saveExpandWithClues(pSuccess, "dailybrew", "해외 진출", dueDay, true);
        saveExpandWithClues(pFail, "dailybrew", "해외 진출", dueDay, false);

        BigInvestorInterview ivOk = interviewService.startInterviewIfEligible(pSuccess).orElseThrow();
        BigInvestorInterview ivFail = interviewService.startInterviewIfEligible(pFail).orElseThrow();

        interviewService.setInterviewRandomForTest(new Random(42L));
        interviewService.answerFirst(pSuccess.getId(), ivOk.getId(), FirstAnswer.CONFIDENT, startDay);
        interviewService.setInterviewRandomForTest(new Random(42L));
        interviewService.answerFirst(pFail.getId(), ivFail.getId(), FirstAnswer.CONFIDENT, startDay);

        Random rngOk = new Random(777L);
        Random rngFail = new Random(777L);
        for (int step = 1; step <= 9; step++) {
            advanceDays(pSuccess, 5);
            advanceDays(pFail, 5);
            interviewService.setInterviewRandomForTest(rngOk);
            interviewService.advanceForPriceUpdate(pSuccess);
            interviewService.setInterviewRandomForTest(rngFail);
            interviewService.advanceForPriceUpdate(pFail);

            double hOk = interviewRepository.findById(ivOk.getId()).orElseThrow().getCurrentHeat();
            double hFail = interviewRepository.findById(ivFail.getId()).orElseThrow().getCurrentHeat();
            assertThat(hOk).as("step %d heat must not depend on decision.success", step).isEqualTo(hFail);
        }
        interviewService.setInterviewRandomForTest(new Random());
    }

    @Test
    void declinedAndNonInterviewPriceCalculationIsBitForBitIdentical() {
        StockPriceModel priceModel = new StockPriceModel();
        StockPriceModel.Input input = new StockPriceModel.Input(
                100_000L, 105_000L, 0.4, -0.2, 0.5, 0.1, 120, 2.1, StockRiskType.NORMAL
        );
        StockPriceModel.Result base = priceModel.calculate(input, new Random(12345L));
        StockPriceModel.Result same = priceModel.calculate(input, new Random(12345L));
        BigInvestorInterviewModel.PriceAdjustment zeroAdjusted = model.applyHeatToPrice(same, 0.0);

        assertThat(zeroAdjusted.close()).isEqualTo(base.close());
        assertThat(zeroAdjusted.high()).isEqualTo(base.high());
        assertThat(zeroAdjusted.low()).isEqualTo(base.low());
        assertThat(zeroAdjusted.interviewImpactBasisPoints()).isZero();
        assertThat(zeroAdjusted.totalPathImpactBasisPoints()).isEqualTo(base.pathImpactBasisPoints());

        // 열기가 반영되면 원인 합계(기존 path + 인터뷰 열기)가 실제 실현 변동(totalPath)과 정확히 일치한다.
        BigInvestorInterviewModel.PriceAdjustment hotAdjusted = model.applyHeatToPrice(same, 0.12);
        int sumBp = same.marketImpactBasisPoints() + same.industryImpactBasisPoints()
                + same.companyImpactBasisPoints() + same.earningsImpactBasisPoints()
                + same.valuationImpactBasisPoints() + same.trendImpactBasisPoints()
                + same.idiosyncraticImpactBasisPoints() + hotAdjusted.interviewImpactBasisPoints();
        assertThat(sumBp).isEqualTo(hotAdjusted.totalPathImpactBasisPoints());
        assertThat(hotAdjusted.close()).isGreaterThan(base.close());
        assertThat(hotAdjusted.high()).isGreaterThanOrEqualTo(hotAdjusted.close());
        assertThat(hotAdjusted.low()).isLessThanOrEqualTo(hotAdjusted.close());
    }

    @Test
    void expandedSellImpactMatchesBaseBelowLimitAndUsesMinus5PercentBeyondLimitAndIsSplitInvariant() {
        long baseCap = 100_000L;
        long expandedSellCap = 300_000L;

        // 1. 평소 한도 이하는 기존 식과 완전히 동일
        StockLiquidityPolicy.PriceImpact legacy = liquidityPolicy.priceImpact(baseCap, 0L, -80_000L);
        StockLiquidityPolicy.PriceImpact expanded = liquidityPolicy.priceImpact(baseCap, expandedSellCap, 0L, -80_000L);
        assertThat(expanded).isEqualTo(legacy);

        // 2. 평소 한도를 넘은 매도 구간은 -500bp(-5%)로 체결, 최종 충격은 -800bp(-8%)에서 멈춤
        StockLiquidityPolicy.PriceImpact beyondOnly = liquidityPolicy.priceImpact(baseCap, expandedSellCap, -baseCap, -150_000L);
        assertThat(beyondOnly.averageBasisPoints()).isEqualTo(-500);
        assertThat(beyondOnly.finalBasisPoints()).isEqualTo(-800);

        // 3. 250,000주를 한 번에 팔 때와 100,000주 + 150,000주로 나눠 팔 때 가중평균 충격이 같다
        StockLiquidityPolicy.PriceImpact oneShot = liquidityPolicy.priceImpact(baseCap, expandedSellCap, 0L, -250_000L);
        StockLiquidityPolicy.PriceImpact firstPart = liquidityPolicy.priceImpact(baseCap, expandedSellCap, 0L, -100_000L);
        StockLiquidityPolicy.PriceImpact secondPart = liquidityPolicy.priceImpact(baseCap, expandedSellCap, -100_000L, -150_000L);
        double weightedSplitAvg = (firstPart.averageBasisPoints() * 100_000.0 + secondPart.averageBasisPoints() * 150_000.0) / 250_000.0;
        assertThat(oneShot.averageBasisPoints()).isCloseTo((int) Math.round(weightedSplitAvg), within(1));
        assertThat(oneShot.finalBasisPoints()).isEqualTo(-800);
        assertThat(secondPart.finalBasisPoints()).isEqualTo(-800);

        // 4. 초과 매도 뒤 같은 수량 되사기는 수수료 전 합계가 0을 넘지 않는다(한도 2배·3배, 분할, 반올림, 반복)
        long refPrice = 20_000L;
        for (long mult : new long[]{2L, 3L}) {
            long sellCap = baseCap * mult;
            long totalQty = sellCap - 13L; // 반올림 경계 포함
            long netBeforeFees = 0L;
            long netPos = 0L;
            for (int round = 0; round < 3; round++) {
                // 3회 분할 매도
                long[] sellParts = {baseCap / 2 + 7, baseCap, totalQty - (baseCap / 2 + 7) - baseCap};
                for (long part : sellParts) {
                    StockLiquidityPolicy.PriceImpact imp = liquidityPolicy.priceImpact(baseCap, sellCap, netPos, -part);
                    long execPrice = Math.max(1L, Math.round(refPrice * (10_000L + imp.averageBasisPoints()) / 10_000.0));
                    netBeforeFees += execPrice * part;
                    netPos -= part;
                }
                // 2회 분할 되사기
                long[] buyParts = {totalQty / 3 + 11, totalQty - (totalQty / 3 + 11)};
                for (long part : buyParts) {
                    StockLiquidityPolicy.PriceImpact imp = liquidityPolicy.priceImpact(baseCap, sellCap, netPos, part);
                    long execPrice = Math.max(1L, Math.round(refPrice * (10_000L + imp.averageBasisPoints()) / 10_000.0));
                    netBeforeFees -= execPrice * part;
                    netPos += part;
                }
                assertThat(netPos).isZero();
            }
            assertThat(netBeforeFees).as("round-trip at %dx sell limit must not profit before fees", mult)
                    .isLessThanOrEqualTo(0L);
        }
    }

    @Test
    @Transactional
    void expandedSellLimitSharesWithReserveSellAndResetsAfterResultDayWhileBuyLimitUnchanged() {
        Player player = preparedStockPlayer("iv-sell-limit", "dailybrew", 0.03);
        int startDay = player.getElapsedDays();
        long baseCap = stockLiquidityService.baseCapacity(player, "dailybrew");

        // 진행 중인 EXPAND 결정 + 인터뷰 시작 + 확신 답변
        CompanyDecision decision = saveExpandWithClues(player, "dailybrew", "해외 식품", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();
        interviewService.setInterviewRandomForTest(new Random(7L));
        interviewService.answerFirst(player.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay);

        // 첫 5일 갱신: 열기 상승 -> 매도 한도 확장, 매수 한도는 평소와 동일
        advanceDays(player, 5);
        stockService.processPriceUpdates(player);
        long expandedSellCap = stockLiquidityService.sellCapacity(player, "dailybrew");
        long buyCapAfter = stockLiquidityService.baseCapacity(player, "dailybrew");
        assertThat(buyCapAfter).isEqualTo(baseCap);
        assertThat(expandedSellCap).isGreaterThan(baseCap);

        // 직접 매도로 baseCap만큼 먼저 매도 -> 남은 매도 한도 = expandedSellCap - baseCap
        var directResult = stockService.sellStockResult(player, "dailybrew", baseCap);
        assertThat(directResult.succeeded()).isTrue();
        long remainingAfterDirect = stockLiquidityService.availableSellQuantity(player, "dailybrew");
        assertThat(remainingAfterDirect).isEqualTo(expandedSellCap - baseCap);

        // 예약 매도 등록(남은 한도보다 큰 수량) -> 남은 한도만큼만 체결되고 한도를 공유함
        long currentPrice = stockService.currentPriceForKey(player, "dailybrew");
        String reserveMsg = stockLimitOrderService.createOrder(
                player.getId(), "dailybrew", StockLimitOrder.TYPE_TAKE_PROFIT, currentPrice + 100L, remainingAfterDirect + 500L);
        assertThat(reserveMsg).startsWith("예약 등록");
        // 가격을 목표가 이상으로 올려 예약 매도 체결
        priceHistoryRepository.save(new StockPriceHistory(player, "dailybrew", currentPrice, currentPrice + 200L, currentPrice, currentPrice + 200L, 100));
        String triggerNotice = stockLimitOrderService.processTriggeredOrders(player);
        assertThat(triggerNotice).contains("예약 일부 체결");
        assertThat(stockLiquidityService.availableSellQuantity(player, "dailybrew")).isZero();

        // 결과 날이 지나면 매도 한도가 평소(baseCap)로 복귀한다
        decision.finish(player.getElapsedDays(), "목표 달성", "");
        advanceDays(player, 5);
        stockService.processPriceUpdates(player);
        assertThat(stockLiquidityService.sellCapacity(player, "dailybrew")).isEqualTo(baseCap);
        interviewService.setInterviewRandomForTest(new Random());
    }

    @Test
    @Transactional
    void dividendRebaseKeepsCumulativeOrderVolumeAndBlocksExtraSameWindowOrders() {
        Player player = preparedStockPlayer("iv-div-rebase", "dailybrew", 0.02);
        player.addSecuritiesCash(500_000_000_000L);
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        long buyAvail = stockLiquidityService.availableBuyQuantity(player, company);
        assertThat(buyAvail).isGreaterThan(0L);

        // 배당 전날 매수 한도 끝까지 매수
        var buyRes = stockService.buyStockResult(player, "dailybrew", buyAvail);
        assertThat(buyRes.succeeded()).isTrue();
        assertThat(stockLiquidityService.availableBuyQuantity(player, company)).isZero();

        StockLiquidityState beforeDiv = liquidityStateRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        long refBefore = beforeDiv.getReferencePrice();
        long netBefore = beforeDiv.getNetPlayerBuyQuantity();

        // 배당락 실행: 기준가만 배당만큼 내려가고 누적 주문량은 그대로 유지
        long dividend = 500L;
        stockDividendService.payPersonalDividend(player, company, dividend);

        StockLiquidityState afterDiv = liquidityStateRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        assertThat(afterDiv.getReferencePrice()).isEqualTo(Math.max(1L, refBefore - dividend));
        assertThat(afterDiv.getNetPlayerBuyQuantity()).isEqualTo(netBefore);
        assertThat(stockLiquidityService.availableBuyQuantity(player, company)).isZero();

        // 매도 한도 끝까지 판 뒤 배당락이 와도 추가 매도가 막힌다
        long sellAvail = stockLiquidityService.availableSellQuantity(player, "dailybrew");
        // netBefore == +capacity 상태에서 매도 가능량은 capacity(0까지 되돌리기 아님: sellCapacity - max(0, -net))
        // 즉 capacity만큼 팔면 net == 0, 한 번 더 capacity만큼 팔면 net == -capacity로 소진
        assertThat(stockService.sellStockResult(player, "dailybrew", sellAvail).succeeded()).isTrue();
        long sellAvail2 = stockLiquidityService.availableSellQuantity(player, "dailybrew");
        if (sellAvail2 > 0) {
            assertThat(stockService.sellStockResult(player, "dailybrew", sellAvail2).succeeded()).isTrue();
        }
        assertThat(stockLiquidityService.availableSellQuantity(player, "dailybrew")).isZero();
        stockDividendService.payPersonalDividend(player, company, dividend);
        assertThat(stockLiquidityService.availableSellQuantity(player, "dailybrew")).isZero();
        assertThat(stockService.sellStockResult(player, "dailybrew", 1L).succeeded()).isFalse();
    }

    @Test
    @Transactional
    void startBoundaryConditionsTimeoutOncePerDecisionAndDuplicateAnswerSafety() {
        // 1. 1% 미만 보유는 시작 불가
        Player underMajor = preparedStockPlayer("iv-under-1pct", "dailybrew", 0.005);
        int today = underMajor.getElapsedDays();
        saveExpandWithClues(underMajor, "dailybrew", "신사업", today + 50, true);
        assertThat(interviewService.startInterviewIfEligible(underMajor)).isEmpty();

        // 2. 남은 일수 44일(불가), 61일(불가), 45일(가능), 60일(가능)
        Player boundary = preparedStockPlayer("iv-boundary", "dailybrew", 0.011);
        int bDay = boundary.getElapsedDays();
        CompanyDecision d44 = saveExpandWithClues(boundary, "dailybrew", "신사업44", bDay + 44, true);
        CompanyDecision d61 = saveExpandWithClues(boundary, "dailybrew", "신사업61", bDay + 61, true);
        assertThat(interviewService.startInterviewIfEligible(boundary)).isEmpty();
        decisionRepository.delete(d44);
        decisionRepository.delete(d61);

        CompanyDecision d45 = saveExpandWithClues(boundary, "dailybrew", "신사업45", bDay + 45, true);
        BigInvestorInterview started = interviewService.startInterviewIfEligible(boundary).orElseThrow();
        assertThat(started.getDecisionId()).isEqualTo(d45.getId());
        assertThat(started.getStatus()).isEqualTo(Status.ASKING_FIRST);

        // 3. 10일 무응답 시 자동 "답하지 않기" 처리, 시간 멈추지 않음, 같은 결정에 다시 묻지 않음
        advanceDays(boundary, 9);
        interviewService.expireIfTimedOut(boundary);
        assertThat(interviewRepository.findById(started.getId()).orElseThrow().getStatus()).isEqualTo(Status.ASKING_FIRST);
        advanceDays(boundary, 1);
        interviewService.expireIfTimedOut(boundary);
        BigInvestorInterview expired = interviewRepository.findById(started.getId()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo(Status.DECLINED);
        assertThat(expired.getFirstAnswer()).isEqualTo(FirstAnswer.DECLINED);
        assertThat(boundary.isPaused()).isFalse();
        assertThat(interviewService.startInterviewIfEligible(boundary)).isEmpty();

        // 4. 중복 답변 안전성(첫 질문 2회 호출 -> 2번째 거절)
        Player dup = preparedStockPlayer("iv-dup", "dailybrew", 0.012);
        int dupDay = dup.getElapsedDays();
        saveExpandWithClues(dup, "dailybrew", "신사업60", dupDay + 60, true);
        BigInvestorInterview ivDup = interviewService.startInterviewIfEligible(dup).orElseThrow();
        assertThat(interviewService.answerFirst(dup.getId(), ivDup.getId(), FirstAnswer.CONFIDENT, dupDay).succeeded()).isTrue();
        assertThat(interviewService.answerFirst(dup.getId(), ivDup.getId(), FirstAnswer.WATCH, dupDay).succeeded()).isFalse();
        assertThat(interviewRepository.findById(ivDup.getId()).orElseThrow().getFirstAnswer()).isEqualTo(FirstAnswer.CONFIDENT);
    }

    @Test
    @Transactional
    void secondQuestionFiresOnScheduledDayHandlesBothChoicesAndAppliesTrustDeltas() {
        Player player = preparedStockPlayer("iv-second-q", "dailybrew", 0.015);
        int startDay = player.getElapsedDays();
        int dueDay = startDay + 55;
        CompanyDecision decision = saveExpandWithClues(player, "dailybrew", "신사업2차", dueDay, false);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();

        interviewService.setInterviewRandomForTest(new Random(11L));
        assertThat(interviewService.answerFirst(player.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay).succeeded()).isTrue();
        BigInvestorInterview answered = interviewRepository.findById(iv.getId()).orElseThrow();
        Integer scheduledDay = answered.getSecondQuestionDay();
        assertThat(scheduledDay).isNotNull();
        assertThat(dueDay - scheduledDay).isBetween(20, 35);

        // 예정일까지 5일씩 진행하면 정확히 예정일에 두 번째 질문이 열린다
        while (player.getElapsedDays() < scheduledDay) {
            advanceDays(player, 5);
            interviewService.advanceForPriceUpdate(player);
        }
        BigInvestorInterview askedSecond = interviewRepository.findById(iv.getId()).orElseThrow();
        assertThat(askedSecond.isAwaitingSecondAnswer()).isTrue();

        // [기대가 앞섰네요] 응답 및 중복 응답 방지
        assertThat(interviewService.answerSecond(player.getId(), iv.getId(), SecondAnswer.GOT_AHEAD).succeeded()).isTrue();
        assertThat(interviewService.answerSecond(player.getId(), iv.getId(), SecondAnswer.STILL_CONFIDENT).succeeded()).isFalse();

        // 다음 5일 갱신에서 열기가 40% 식는다
        double beforeCool = interviewRepository.findById(iv.getId()).orElseThrow().getCurrentHeat();
        double expectedS = Math.max(0.0, Math.min(beforeCool + BigInvestorInterviewModel.CONFIDENT_BASE_A * 1.0, 0.16));
        advanceDays(player, 5);
        interviewService.advanceForPriceUpdate(player);
        double afterCool = interviewRepository.findById(iv.getId()).orElseThrow().getCurrentHeat();
        assertThat(afterCool).isCloseTo(beforeCool - expectedS * 0.4, within(1e-9));

        // 실패 정산 시 [기대가 앞섰네요]는 믿음 -0.10만 차감
        decision.finish(player.getElapsedDays(), "목표 미달", "");
        advanceDays(player, 5);
        interviewService.advanceForPriceUpdate(player);
        assertThat(player.getInterviewTrust()).isCloseTo(0.90, within(1e-6));

        // 나머지 믿음 변화량 확인
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, null, true)).isCloseTo(1.15, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, SecondAnswer.STILL_CONFIDENT, true)).isCloseTo(1.15, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, SecondAnswer.GOT_AHEAD, true)).isCloseTo(1.10, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, null, false)).isCloseTo(0.75, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, SecondAnswer.STILL_CONFIDENT, false)).isCloseTo(0.65, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.CONFIDENT, SecondAnswer.GOT_AHEAD, false)).isCloseTo(0.90, within(1e-9));
        assertThat(model.nextTrust(0.85, FirstAnswer.WATCH, null, false)).isCloseTo(0.95, within(1e-9));
        assertThat(model.nextTrust(0.95, FirstAnswer.WATCH, null, true)).isCloseTo(1.00, within(1e-9));
        assertThat(model.nextTrust(1.00, FirstAnswer.WATCH, null, true)).isCloseTo(1.00, within(1e-9));
        assertThat(model.nextTrust(1.15, FirstAnswer.WATCH, null, false)).isCloseTo(1.15, within(1e-9));
        assertThat(model.nextTrust(1.0, FirstAnswer.DECLINED, null, false)).isCloseTo(1.00, within(1e-9));
        interviewService.setInterviewRandomForTest(new Random());
    }

    @Test
    void legacyNullFieldsAndExpandedOrderLimitGuideWorkSafely() {
        Player legacy = new Player("legacy-save-user", "hash");
        assertThat(legacy.getInterviewTrust()).isEqualTo(1.0);
        legacy.adjustInterviewTrust(-0.8);
        assertThat(legacy.getInterviewTrust()).isEqualTo(0.5);
        legacy.adjustInterviewTrust(2.0);
        assertThat(legacy.getInterviewTrust()).isEqualTo(1.2);

        StockOrderLimitGuide guide = StockOrderLimitGuide.of(
                20_000L, 800_000L, 5_000_000L, 128_000L, 128_000L, 128_000L, 356_996L, 4, 128_000L, 356_996L);
        assertThat(guide.sellExpanded()).isTrue();
        assertThat(guide.sellLine()).isEqualTo("지금 사람이 많아 이번에 356,996주까지 팔 수 있습니다");
        assertThat(guide.sellRefillLine()).isEqualTo("평소 128,000주의 2.8배 · 넘는 몫은 5% 싸게 팔립니다");

        // 보유량이 평소 한도 이하이면 확장 문구 대신 일반 전량 매도 안내를 보여 준다
        StockOrderLimitGuide smallHolding = StockOrderLimitGuide.of(
                20_000L, 50_000L, 5_000_000L, 128_000L, 128_000L, 128_000L, 356_996L, 50_000L, 4, 128_000L, 356_996L);
        assertThat(smallHolding.sellExpanded()).isFalse();
        assertThat(smallHolding.sellLine()).isEqualTo("보유 50,000주를 모두 팔 수 있습니다");
    }

    @Test
    @Transactional
    void deepSeekReviewEdgeCasesDismissGuardMissingStateRebaseAndNegativeNetUpdateCapacity() {
        // 1. 완료 전 인터뷰는 dismissArticle이 거부한다
        Player player = preparedStockPlayer("iv-ds-edge", "dailybrew", 0.015);
        int startDay = player.getElapsedDays();
        saveExpandWithClues(player, "dailybrew", "신사업", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();
        assertThat(interviewService.dismissArticle(player.getId(), iv.getId()).succeeded()).isFalse();
        assertThat(interviewRepository.findById(iv.getId()).orElseThrow().isArticleDismissed()).isFalse();

        // 2. 유동성 상태가 없는 종목에서 배당락 rebase 시 배당금을 두 번 빼지 않는다
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        long priceBefore = stockService.currentPriceForKey(player, "dailybrew");
        liquidityStateRepository.findByPlayerAndStockKey(player, "dailybrew").ifPresent(liquidityStateRepository::delete);
        liquidityStateRepository.flush();
        long dividend = 500L;
        stockDividendService.payPersonalDividend(player, company, dividend);
        StockLiquidityState created = liquidityStateRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        assertThat(created.getReferencePrice()).isEqualTo(Math.max(1L, priceBefore - dividend));

        // 3. 평범한 종목에서 음수 누적 매도가 있을 때 updateCapacity가 축소돼도 sellCapacity == capacity 유지
        StockLiquidityState state = new StockLiquidityState(player, "dailybrew", 200_000L, 20_000L);
        state.applyNetBuyChange(-180_000L);
        state.updateCapacity(150_000L);
        assertThat(state.getCapacity()).isEqualTo(180_000L);
        assertThat(state.getSellCapacity()).isEqualTo(180_000L);
    }

    @Test
    @Transactional
    void interviewProfitIncludesAdditionalBuysDuringInterview() {
        Player player = preparedStockPlayer("iv-add-buy", "dailybrew", 0.015);
        player.addSecuritiesCash(200_000_000_000L);
        int startDay = player.getElapsedDays();
        CompanyDecision decision = saveExpandWithClues(player, "dailybrew", "해외 식품", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();
        interviewService.answerFirst(player.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay);

        long startQty = iv.getStartOwnedQuantity();
        long startAvg = iv.getStartAveragePrice();
        long extraQty = 10_000L;
        long cashBeforeBuy = player.getSecuritiesCash();
        assertThat(stockService.buyStockResult(player, "dailybrew", extraQty).succeeded()).isTrue();
        long actualBuyCost = cashBeforeBuy - player.getSecuritiesCash();

        BigInvestorInterview afterBuy = interviewRepository.findById(iv.getId()).orElseThrow();
        assertThat(afterBuy.getBoughtQuantity()).isEqualTo(extraQty);
        assertThat(afterBuy.getBoughtCost()).isEqualTo(actualBuyCost);

        // 보유 전량을 나눠서 매도
        long cashBeforeSell = player.getSecuritiesCash();
        while (stockService.ownedQuantity(player, "dailybrew") > 0) {
            long sellable = Math.min(stockService.ownedQuantity(player, "dailybrew"),
                    stockLiquidityService.availableSellQuantity(player, "dailybrew"));
            if (sellable <= 0) {
                advanceDays(player, 5);
                stockService.processPriceUpdates(player);
                continue;
            }
            assertThat(stockService.sellStockResult(player, "dailybrew", sellable).succeeded()).isTrue();
        }
        long totalProceeds = player.getSecuritiesCash() - cashBeforeSell;
        BigInvestorInterview afterSell = interviewRepository.findById(iv.getId()).orElseThrow();
        long expectedProfit = totalProceeds - (startQty * startAvg + actualBuyCost);
        assertThat(interviewService.calculateInterviewProfit(afterSell, 25_000L)).isEqualTo(expectedProfit);
    }

    @Test
    void updateCapacityShrinkDoesNotExpandNormalSellCapacity() {
        Player player = new Player("cap-shrink-user", "hash");
        StockLiquidityState normal = new StockLiquidityState(player, "dailybrew", 200_000L, 20_000L);
        normal.updateCapacity(150_000L);
        assertThat(normal.getCapacity()).isEqualTo(150_000L);
        assertThat(normal.getSellCapacity()).isEqualTo(150_000L);

        // 이미 매도 한도가 넓혀진 인터뷰 종목은 유지된다
        StockLiquidityState expanded = new StockLiquidityState(player, "dailybrew", 200_000L, 20_000L);
        expanded.refresh(200_000L, 500_000L, 20_000L, 10);
        expanded.updateCapacity(150_000L);
        assertThat(expanded.getCapacity()).isEqualTo(150_000L);
        assertThat(expanded.getSellCapacity()).isEqualTo(500_000L);
    }

    @Test
    void chartFactorTextAttributionSumMatchesRealizedMove() {
        Player player = new Player("factor-sum-user", "hash");
        StockPriceModel priceModel = new StockPriceModel();
        StockPriceModel.Result base = priceModel.calculate(new StockPriceModel.Input(
                100_000L, 102_000L, -0.5, -0.3, 0.2, -0.4, 50, 1.8, StockRiskType.NORMAL
        ), new Random(99L));
        BigInvestorInterviewModel.PriceAdjustment adj = model.applyHeatToPrice(base, 0.09);
        StockPriceHistory row = new StockPriceHistory(
                player, "dailybrew", base.open(), adj.high(), adj.low(), adj.close(), 1000L,
                base.marketImpactBasisPoints(), base.industryImpactBasisPoints(), base.companyImpactBasisPoints(),
                base.earningsImpactBasisPoints(), base.valuationImpactBasisPoints(), base.trendImpactBasisPoints(),
                base.idiosyncraticImpactBasisPoints(), base.noiseImpactBasisPoints(), adj.totalPathImpactBasisPoints()
        );
        row.setInterviewImpactBasisPoints(adj.interviewImpactBasisPoints());

        String text = stockService.chartFactorText(row);
        assertThat(text).contains("인터뷰 열기");
        Matcher m = Pattern.compile("([+-]?\\d+\\.\\d{2})%").matcher(text);
        double sumPercent = 0.0;
        while (m.find()) {
            sumPercent += Double.parseDouble(m.group(1));
        }
        assertThat(sumPercent).isCloseTo(adj.totalPathImpactBasisPoints() / 100.0, within(0.02));
    }

    @Test
    void processPriceUpdatesDeclinedMatchesNoInterviewBitForBit() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long playerId = tx.execute(status -> preparedStockPlayer("iv-same-" + System.nanoTime(), "dailybrew", 0.015).getId());
        assertThat(playerId).isNotNull();

        record CandleSnap(String stockKey, long open, long high, long low, long close, long volume) {}

        Runnable seedAll = () -> {
            long s = 100L;
            for (Object svc : List.of(
                    stockMarketRegimeService, stockMarketNewsService, stockIndustryNewsService,
                    stockCompanyNewsService, companyEventChainService, companySpecialEventService,
                    companyRivalryService, companyDecisionService)) {
                org.springframework.test.util.ReflectionTestUtils.setField(svc, "random", new Random(s++));
            }
            stockService.setRandomForTest(new Random(20261230L));
        };
        Runnable resetAll = () -> {
            for (Object svc : List.of(
                    stockMarketRegimeService, stockMarketNewsService, stockIndustryNewsService,
                    stockCompanyNewsService, companyEventChainService, companySpecialEventService,
                    companyRivalryService, companyDecisionService)) {
                org.springframework.test.util.ReflectionTestUtils.setField(svc, "random", new Random());
            }
            stockService.setRandomForTest(new Random());
        };

        // 1차 실행: 인터뷰 없이 5일 갱신 후 롤백
        List<CandleSnap> noneRows = tx.execute(status -> {
            status.setRollbackOnly();
            Player p = playerRepository.findById(playerId).orElseThrow();
            advanceDays(p, 5);
            seedAll.run();
            try {
                stockService.processPriceUpdates(p);
            } finally {
                resetAll.run();
            }
            return priceHistoryRepository
                    .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(p, p.getElapsedDays())
                    .stream()
                    .map(h -> new CandleSnap(h.getStockKey(), h.getOpenPrice(), h.getHighPrice(), h.getLowPrice(), h.getClosePrice(), h.getVolume()))
                    .toList();
        });

        // 2차 실행: 같은 플레이어에 "답하지 않기" 인터뷰를 둔 상태에서 같은 난수로 5일 갱신 후 롤백
        List<CandleSnap> decRows = tx.execute(status -> {
            status.setRollbackOnly();
            Player p = playerRepository.findById(playerId).orElseThrow();
            int startDay = p.getElapsedDays();
            saveExpandWithClues(p, "dailybrew", "신사업", startDay + 50, true);
            BigInvestorInterview iv = interviewService.startInterviewIfEligible(p).orElseThrow();
            interviewService.answerFirst(p.getId(), iv.getId(), FirstAnswer.DECLINED, startDay);

            advanceDays(p, 5);
            seedAll.run();
            try {
                stockService.processPriceUpdates(p);
            } finally {
                resetAll.run();
            }
            return priceHistoryRepository
                    .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(p, p.getElapsedDays())
                    .stream()
                    .map(h -> new CandleSnap(h.getStockKey(), h.getOpenPrice(), h.getHighPrice(), h.getLowPrice(), h.getClosePrice(), h.getVolume()))
                    .toList();
        });

        assertThat(noneRows).isNotEmpty();
        assertThat(decRows).containsExactlyInAnyOrderElementsOf(noneRows);
    }

    @Test
    @Transactional
    void dividendDayBuyThenSellDoesNotProduceArbitrageProfit() {
        Player player = playerRepository.save(new Player("iv-div-arb", "hash"));
        player.completeStory();
        player.unlockStockContent();
        player.scheduleNoMonthlyMarketNews();
        player.scheduleNoMonthlyStockNews();
        stockService.ensureMarketInitialized(player);
        player.addSecuritiesCash(500_000_000_000L);
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, "dailybrew").orElseThrow();
        long maxBuy = stockLiquidityService.availableBuyQuantity(player, company);
        assertThat(maxBuy).isGreaterThan(0L);

        long cashStart = player.getSecuritiesCash();
        assertThat(stockService.buyStockResult(player, "dailybrew", maxBuy).succeeded()).isTrue();
        long buySpent = cashStart - player.getSecuritiesCash();

        long dividendPerShare = 400L;
        long cashBeforeDiv = player.getSecuritiesCash();
        stockDividendService.payPersonalDividend(player, company, dividendPerShare);
        long divReceived = player.getSecuritiesCash() - cashBeforeDiv;

        // 배당일에 매도 자체는 허용되지만, 방금 산 수량을 전부 팔아도 배당 포함 이익은 0 이하여야 한다
        long cashBeforeSell = player.getSecuritiesCash();
        assertThat(stockService.sellStockResult(player, "dailybrew", maxBuy).succeeded()).isTrue();
        long sellProceeds = player.getSecuritiesCash() - cashBeforeSell;

        long netGain = sellProceeds + divReceived - buySpent;
        assertThat(netGain).isLessThanOrEqualTo(0L);
    }

    @Test
    @Transactional
    void interviewViewAndHtmlContainNoLeakedInternals() throws Exception {
        Player player = preparedStockPlayer("iv-no-leak", "dailybrew", 0.015);
        int startDay = player.getElapsedDays();
        saveExpandWithClues(player, "dailybrew", "해외 진출", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();
        interviewService.answerFirst(player.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay);
        advanceDays(player, 5);
        stockService.processPriceUpdates(player);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("PLAYER_ID", player.getId());
        String html = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "dailybrew").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("data-interview-state");
        assertThat(html).contains("인터뷰 D-");
        assertThat(html).contains("회사 사정");
        assertThat(html).doesNotContain("secondQuestionDay");
        assertThat(html).doesNotContain("trustAtStart");
        assertThat(html).doesNotContain("interviewTrust");
        assertThat(html).doesNotContain("successPercent");
        assertThat(html).doesNotContain("clueSurpriseBasisPoints");
        assertThat(html).doesNotContain("clueExpansionDebtPercent");
        assertThat(html).doesNotContain("clueProductGrowthBasisPoints");
        assertThat(html).doesNotContain("currentHeat");
        assertThat(html).doesNotContain("previousHeat");
        assertThat(html).doesNotContain("resultSuccess");
        assertThat(html).doesNotContain("지금 안 사면 늦어요");
        assertThat(html).doesNotContain("사람 몰림");
        assertThat(html).doesNotContain("사람 빠짐");
    }

    @Test
    @Transactional
    void duplicateAnswerApiReturnsLatestViewAndListTagsAndDeclinedClearsListTag() throws Exception {
        Player player = preparedStockPlayer("iv-api-dup", "dailybrew", 0.015);
        int startDay = player.getElapsedDays();
        saveExpandWithClues(player, "dailybrew", "해외 진출", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("PLAYER_ID", player.getId());

        // 1차 정상 답변 -> ok:true, 최신 view(ACTIVE), listTags 포함
        mockMvc.perform(post("/stocks/interview/{id}/answer", iv.getId())
                        .param("answer", "CONFIDENT").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.view.stage").value("ACTIVE"))
                .andExpect(jsonPath("$.listTags.dailybrew").value("인터뷰 D-50"));

        // 이미 답한 뒤 중복 답변 -> ok:false여도 최신 view(ACTIVE)와 안내 메시지 함께 반환
        mockMvc.perform(post("/stocks/interview/{id}/answer", iv.getId())
                        .param("answer", "WATCH").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("이미 처리된 인터뷰입니다."))
                .andExpect(jsonPath("$.view.stage").value("ACTIVE"));

        // 답하지 않기 -> view는 null이고 listTags에서 해당 종목이 사라진다
        Player declinePlayer = preparedStockPlayer("iv-api-dec", "dailybrew", 0.015);
        int decDay = declinePlayer.getElapsedDays();
        saveExpandWithClues(declinePlayer, "dailybrew", "해외 진출", decDay + 50, true);
        BigInvestorInterview decIv = interviewService.startInterviewIfEligible(declinePlayer).orElseThrow();
        MockHttpSession decSession = new MockHttpSession();
        decSession.setAttribute("PLAYER_ID", declinePlayer.getId());
        mockMvc.perform(post("/stocks/interview/{id}/answer", decIv.getId())
                        .param("answer", "DECLINED").session(decSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.view").doesNotExist())
                .andExpect(jsonPath("$.listTags.dailybrew").doesNotExist());
    }

    @Test
    @Transactional
    void finishedArticleFreezesAtAnnouncementClosePriceEvenAfterLaterPriceMoves() {
        Player player = preparedStockPlayer("iv-freeze", "dailybrew", 0.015);
        int startDay = player.getElapsedDays();
        CompanyDecision decision = saveExpandWithClues(player, "dailybrew", "해외 식품", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(player).orElseThrow();
        interviewService.answerFirst(player.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay);

        // 발표일 완료 + 발표일 종가 기록
        decision.finish(player.getElapsedDays() + 5, "목표 달성", "");
        advanceDays(player, 5);
        stockService.processPriceUpdates(player);

        BigInvestorInterviewView atFinish = interviewService.viewForStock(player, "dailybrew");
        assertThat(atFinish).isNotNull();
        assertThat(atFinish.article()).isNotNull();
        String frozenProfit = atFinish.article().profitText();
        String frozenHeadline = atFinish.article().headline();
        String phoneMsgAtFinish = interviewService.phoneItems(player).stream()
                .filter(item -> item.key().startsWith("interview-article|"))
                .findFirst().orElseThrow().message();

        // 5일 뒤 주가가 2배로 뛰어도 기사 손익·제목·휴대폰 기사는 그대로 고정
        advanceDays(player, 5);
        long jumpedPrice = stockService.currentPriceForKey(player, "dailybrew") * 2L;
        priceHistoryRepository.save(new StockPriceHistory(player, "dailybrew", jumpedPrice, jumpedPrice, jumpedPrice, jumpedPrice, 500));

        BigInvestorInterviewView later = interviewService.viewForStock(player, "dailybrew");
        assertThat(later.article().profitText()).isEqualTo(frozenProfit);
        assertThat(later.article().headline()).isEqualTo(frozenHeadline);
        String phoneMsgLater = interviewService.phoneItems(player).stream()
                .filter(item -> item.key().startsWith("interview-article|"))
                .findFirst().orElseThrow().message();
        assertThat(phoneMsgLater).isEqualTo(phoneMsgAtFinish);

        // 기존 세이브처럼 finishedPrice가 null이어도 발표일 종가 캔들로 폴백되어 이후 주가 변동에 흔들리지 않음
        ReflectionTestUtils.setField(iv, "finishedPrice", null);
        interviewRepository.saveAndFlush(iv);
        BigInvestorInterviewView legacyFallback = interviewService.viewForStock(player, "dailybrew");
        assertThat(legacyFallback.article().profitText()).isEqualTo(frozenProfit);
        assertThat(legacyFallback.article().headline()).isEqualTo(frozenHeadline);
    }

    @Test
    @Transactional
    void articleCopyAndNoSecretaryReporterToneMatchSpec() {
        // 비서 없는 플레이어: 기자 직접 말투 확인
        Player noSec = preparedStockPlayer("iv-no-sec", "dailybrew", 0.015);
        int startDay = noSec.getElapsedDays();
        saveExpandWithClues(noSec, "dailybrew", "해외 식품", startDay + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(noSec).orElseThrow();
        BigInvestorInterviewView ask1 = interviewService.viewForStock(noSec, "dailybrew");
        assertThat(ask1.speakerName()).isEqualTo("기자의 연락");
        assertThat(ask1.questionPrompt()).isEqualTo("신사업이 성공할까요? 한마디 부탁드립니다.");
        assertThat(ask1.trustLevel()).isEqualTo(3);
        assertThat(ask1.trustLabel()).isEqualTo("보통");
        assertThat(ask1.trustCanRecover()).isFalse();
        assertThat(ask1.companyFacts()).hasSize(3);

        interviewService.answerFirst(noSec.getId(), iv.getId(), FirstAnswer.CONFIDENT, startDay);
        iv.openSecondQuestion(startDay + 20);
        BigInvestorInterviewView ask2 = interviewService.viewForStock(noSec, "dailybrew");
        assertThat(ask2.questionPrompt()).isEqualTo("지금도 같은 생각이신가요?");

        // 두 번째 답 [그렇습니다] -> 기사/소식 줄에는 "“여전히 확신합니다”"
        interviewService.answerSecond(noSec.getId(), iv.getId(), SecondAnswer.STILL_CONFIDENT);
        assertThat(interviewService.viewForStock(noSec, "dailybrew").newsText()).contains("“여전히 확신합니다”");
        iv.finish(startDay + 50, 0.12, true);
        iv.recordFinishedPrice(25_000L);
        BigInvestorInterviewView stillConfidentFinished = interviewService.viewForStock(noSec, "dailybrew");
        assertThat(stillConfidentFinished.article().saidText()).contains("“여전히 확신합니다”");
        assertThat(stillConfidentFinished.article().headline()).isEqualTo("확신이 맞았다");

        // 성공했지만 손익이 마이너스 + 발표 당일 2회 매도(발표 직전 2번) + "기대가 앞섰네요" 성공 시 믿음 문구 확인
        Player p2 = preparedStockPlayer("iv-copy-2", "dailybrew", 0.015);
        int d2 = p2.getElapsedDays();
        CompanyDecision dec2 = saveExpandWithClues(p2, "dailybrew", "해외 식품", d2 + 50, true);
        BigInvestorInterview iv2 = interviewService.startInterviewIfEligible(p2).orElseThrow();
        interviewService.answerFirst(p2.getId(), iv2.getId(), FirstAnswer.CONFIDENT, d2);
        iv2.openSecondQuestion(d2 + 20);
        interviewService.answerSecond(p2.getId(), iv2.getId(), SecondAnswer.GOT_AHEAD);
        // 발표 당일(dueDay) 소량 매도 2회 -> "발표 직전 2번"
        iv2.recordSale(d2 + 50, 100L, 1_000_000L, 10_000L);
        iv2.recordSale(d2 + 50, 100L, 1_000_000L, 10_000L);
        // 시작 평균가(20,000원)보다 낮은 종가(12,000원)로 성공 종료 -> 손익 마이너스
        iv2.finish(d2 + 50, 0.05, true);
        iv2.recordFinishedPrice(12_000L);
        BigInvestorInterviewView finished = interviewService.viewForStock(p2, "dailybrew");
        assertThat(finished.article().headline()).isEqualTo("신사업은 성공했지만");
        assertThat(finished.article().subhead()).isEqualTo("내 주식은 아직 손해다");
        assertThat(finished.article().sellTimingText()).isEqualTo("발표 직전 2번");
        assertThat(finished.article().trustChangeLabel()).isEqualTo("보통 → 높음");
        assertThat(finished.article().trustNote()).isEqualTo("다음 인터뷰에는 사람이 더 모입니다.");
    }

    @Test
    @Transactional
    void expansionCluesFreezeAtAnnouncementAndOldDecisionWithoutCluesDoesNotStartInterview() {
        // 1. 단서가 없는 옛 결정은 인터뷰를 시작하지 않고, 경영 결정 화면에서도 회사 사정 줄을 숨긴다
        Player legacy = preparedStockPlayer("iv-old-dec", "dailybrew", 0.015);
        int d0 = legacy.getElapsedDays();
        decisionRepository.save(new CompanyDecision(
                legacy, "dailybrew", CompanyDecisionType.EXPAND, "옛 증설", "성장", "목표", "", d0 + 50, true, 0, true));
        assertThat(interviewService.startInterviewIfEligible(legacy)).isEmpty();
        ListedCompany legacyCompany = listedCompanyRepository.findByPlayerAndStockKey(legacy, "dailybrew").orElseThrow();
        CompanyDecisionView legacyView = companyDecisionService.view(legacy, legacyCompany);
        assertThat(legacyView.current()).isNotNull();
        assertThat(legacyView.current().facts()).isEmpty();

        // 2. 단서가 저장된 결정은 CompanyDecisionPolicy.successPercent와 동일한 경계(<50 / 50..90 / >90, signum)로 표시되고,
        //    이후 회사 부채가 변해도 단서가 바뀌지 않는다
        Player p = preparedStockPlayer("iv-clues-freeze", "dailybrew", 0.015);
        int d = p.getElapsedDays();
        CompanyDecision dec = new CompanyDecision(
                p, "dailybrew", CompanyDecisionType.EXPAND, "즉시배송 신사업", "성장", "목표", "", d + 50, true, 0, true);
        dec.recordExpansionClues(120, 49, -50);
        decisionRepository.save(dec);

        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(p, "dailybrew").orElseThrow();
        CompanyDecisionView beforeView = companyDecisionService.view(p, company);
        assertThat(beforeView.current().facts()).containsExactly(
                new CompanyDecisionView.Fact("실적", "예상보다 좋음", "good"),
                new CompanyDecisionView.Fact("빚", "적음", "good"),
                new CompanyDecisionView.Fact("주력 제품", "쇠퇴 중", "bad")
        );
        assertThat(beforeView.current().facts().get(1).value()).doesNotContain("%");

        // 이후 회사 부채가 크게 늘어도 발표 시점 단서는 그대로 유지된다
        company.invest(company.getNetAssets(), company.getNetAssets());
        listedCompanyRepository.saveAndFlush(company);
        CompanyDecisionView afterView = companyDecisionService.view(p, company);
        assertThat(afterView.current().facts()).isEqualTo(beforeView.current().facts());

        interviewService.startInterviewIfEligible(p).orElseThrow();
        BigInvestorInterviewView ivView = interviewService.viewForStock(p, "dailybrew");
        assertThat(ivView.companyFacts()).isEqualTo(beforeView.current().facts());

        // 경계값 50, 90 -> 보통 / 91 -> 많음 / 0 -> 예상과 비슷, 안정적
        CompanyDecision midDec = new CompanyDecision(
                p, "dailybrew", CompanyDecisionType.EXPAND, "경계", "성장", "목표", "", d + 50, true, 0, true);
        midDec.recordExpansionClues(0, 50, 0);
        assertThat(CompanyDecisionView.expansionFacts(midDec)).containsExactly(
                new CompanyDecisionView.Fact("실적", "예상과 비슷", "mid"),
                new CompanyDecisionView.Fact("빚", "보통", "mid"),
                new CompanyDecisionView.Fact("주력 제품", "안정적", "mid")
        );
        midDec.recordExpansionClues(-10, 91, 10);
        assertThat(CompanyDecisionView.expansionFacts(midDec)).containsExactly(
                new CompanyDecisionView.Fact("실적", "예상보다 나쁨", "bad"),
                new CompanyDecisionView.Fact("빚", "많음", "bad"),
                new CompanyDecisionView.Fact("주력 제품", "성장 중", "good")
        );
    }

    @Test
    @Transactional
    void trustLevelBoundariesAndFinishedArticleTrustStayFrozenAfterLaterTrustChanges() {
        assertThat(model.trustLevel(0.50)).isEqualTo(1);
        assertThat(model.trustLevel(0.69)).isEqualTo(1);
        assertThat(model.trustLevel(0.70)).isEqualTo(2);
        assertThat(model.trustLevel(0.84)).isEqualTo(2);
        assertThat(model.trustLevel(0.85)).isEqualTo(3);
        assertThat(model.trustLevel(1.04)).isEqualTo(3);
        assertThat(model.trustLevel(1.05)).isEqualTo(4);
        assertThat(model.trustLevel(1.19)).isEqualTo(4);
        assertThat(model.trustLevel(1.20)).isEqualTo(5);
        assertThat(model.trustLabel(1)).isEqualTo("낮음");
        assertThat(model.trustLabel(2)).isEqualTo("낮음");
        assertThat(model.trustLabel(3)).isEqualTo("보통");
        assertThat(model.trustLabel(4)).isEqualTo("높음");
        assertThat(model.trustLabel(5)).isEqualTo("높음");

        Player p = preparedStockPlayer("iv-trust-freeze", "dailybrew", 0.015);
        p.adjustInterviewTrust(-0.25); // 0.75 (level 2, 낮음)
        int d = p.getElapsedDays();
        CompanyDecision dec = saveExpandWithClues(p, "dailybrew", "해외 식품", d + 50, false);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(p).orElseThrow();
        BigInvestorInterviewView askView = interviewService.viewForStock(p, "dailybrew");
        assertThat(askView.trustLevel()).isEqualTo(2);
        assertThat(askView.trustLabel()).isEqualTo("낮음");
        assertThat(askView.trustCanRecover()).isTrue();

        interviewService.answerFirst(p.getId(), iv.getId(), FirstAnswer.WATCH, d);
        dec.finish(d + 5, "목표 미달", "");
        advanceDays(p, 5);
        stockService.processPriceUpdates(p);

        assertThat(p.getInterviewTrust()).isCloseTo(0.85, within(1e-6));
        BigInvestorInterviewView finished = interviewService.viewForStock(p, "dailybrew");
        assertThat(finished.article().trustLevelBefore()).isEqualTo(2);
        assertThat(finished.article().trustLevelAfter()).isEqualTo(3);
        assertThat(finished.article().trustChangeLabel()).isEqualTo("낮음 → 보통");
        assertThat(finished.article().trustNote()).isEqualTo("보통보다 높이려면 확신한 말이 맞아야 합니다.");

        // 나중에 믿음이 1.20(높음)으로 올라도 과거 완료 기사의 이전/이후 단계는 변하지 않는다
        p.adjustInterviewTrust(0.35);
        BigInvestorInterviewView afterTrustChange = interviewService.viewForStock(p, "dailybrew");
        assertThat(afterTrustChange.article().trustLevelBefore()).isEqualTo(2);
        assertThat(afterTrustChange.article().trustLevelAfter()).isEqualTo(3);
        assertThat(afterTrustChange.article().trustChangeLabel()).isEqualTo("낮음 → 보통");

        // 옛 세이브(trustLevelBefore/After == null)도 안전하게 폴백된다
        ReflectionTestUtils.setField(iv, "trustLevelBefore", null);
        ReflectionTestUtils.setField(iv, "trustLevelAfter", null);
        interviewRepository.saveAndFlush(iv);
        BigInvestorInterviewView legacyTrust = interviewService.viewForStock(p, "dailybrew");
        assertThat(legacyTrust.article().trustLevelBefore()).isEqualTo(2);
        assertThat(legacyTrust.article().trustLevelAfter()).isEqualTo(3);
    }

    @Test
    @Transactional
    void secondQuestionExpiresAfterTenDaysAndKeepsFirstAnswerTrustAndHandlesLegacyPending() {
        // 1. 9일째는 답 가능(답할 시간 1일, 휴대폰 노출)
        Player p9 = preparedStockPlayer("iv-sec-day9", "dailybrew", 0.015);
        int d9 = p9.getElapsedDays();
        saveExpandWithClues(p9, "dailybrew", "신사업9", d9 + 50, false);
        BigInvestorInterview iv9 = interviewService.startInterviewIfEligible(p9).orElseThrow();
        interviewService.answerFirst(p9.getId(), iv9.getId(), FirstAnswer.CONFIDENT, d9);
        iv9.openSecondQuestion(d9 + 15);
        advanceDays(p9, 15 + 9); // today == secondAskedDay + 9
        BigInvestorInterviewView v9 = interviewService.viewForStock(p9, "dailybrew");
        assertThat(v9.stage()).isEqualTo("ASKING_SECOND");
        assertThat(v9.answerRemainingDays()).isEqualTo(1);
        assertThat(interviewService.phoneItems(p9)).anyMatch(item -> item.key().endsWith("|2"));
        assertThat(interviewService.answerSecond(p9.getId(), iv9.getId(), SecondAnswer.GOT_AHEAD).succeeded()).isTrue();

        // 2. 10일째(secondAskedDay + 10)에는 답 불가, 카드/휴대폰 숨김, 실패 시 처음 말(CONFIDENT) 기준 -0.25 적용
        Player p10 = preparedStockPlayer("iv-sec-day10", "dailybrew", 0.015);
        int d10 = p10.getElapsedDays();
        CompanyDecision dec10 = saveExpandWithClues(p10, "dailybrew", "신사업10", d10 + 50, false);
        BigInvestorInterview iv10 = interviewService.startInterviewIfEligible(p10).orElseThrow();
        interviewService.answerFirst(p10.getId(), iv10.getId(), FirstAnswer.CONFIDENT, d10);
        iv10.openSecondQuestion(d10 + 15);
        advanceDays(p10, 15 + 10); // today == secondAskedDay + 10 (옛 세이브 대기 상태와 동일)
        BigInvestorInterviewView v10 = interviewService.viewForStock(p10, "dailybrew");
        assertThat(v10.stage()).isEqualTo("ACTIVE");
        assertThat(v10.answerRemainingDays()).isZero();
        assertThat(interviewService.phoneItems(p10)).noneMatch(item -> item.key().endsWith("|2"));
        assertThat(interviewService.answerSecond(p10.getId(), iv10.getId(), SecondAnswer.GOT_AHEAD).succeeded()).isFalse();

        // 결과 날 실패 -> 두 번째 답이 없으므로 -0.25 적용(1.0 -> 0.75)
        dec10.finish(p10.getElapsedDays() + 5, "목표 미달", "");
        advanceDays(p10, 5);
        interviewService.advanceForPriceUpdate(p10);
        assertThat(p10.getInterviewTrust()).isCloseTo(0.75, within(1e-6));
    }

    @Test
    @Transactional
    void partialSellExpandedGuideAndZeroShareAnswerArticleMatchSpec() {
        // 1. 일부 판 뒤 남은 5천 주가 전부 5% 구간일 때도 확장 매도 안내 유지 + 보유량 상한 준수
        StockOrderLimitGuide beforePartial = StockOrderLimitGuide.of(
                20_000L, 15_000L, 500_000L, 10_000L, 10_000L, 10_000L, 20_000L, 15_000L, 4, 10_000L, 20_000L);
        assertThat(beforePartial.sellExpanded()).isTrue();
        assertThat(beforePartial.sellLine()).isEqualTo("지금 사람이 많아 이번에 15,000주까지 팔 수 있습니다");
        assertThat(beforePartial.sellRefillLine()).isEqualTo("평소 10,000주의 2배 · 넘는 몫은 5% 싸게 팔립니다");

        StockOrderLimitGuide afterPartial = StockOrderLimitGuide.of(
                20_000L, 5_000L, 500_000L, 10_000L, 10_000L, 10_000L, 10_000L, 5_000L, 4, 10_000L, 20_000L);
        assertThat(afterPartial.sellExpanded()).isTrue();
        assertThat(afterPartial.sellLine()).isEqualTo("지금 사람이 많아 이번에 5,000주까지 팔 수 있습니다");
        assertThat(afterPartial.sellRefillLine()).isEqualTo("평소 한도를 다 써서 지금부터는 5% 싸게 팔립니다");

        // 2. 주식이 0주인 채로 답했을 때 기사 문구 일치
        Player p0 = preparedStockPlayer("iv-zero-share", "dailybrew", 0.015);
        int d0 = p0.getElapsedDays();
        CompanyDecision dec0 = saveExpandWithClues(p0, "dailybrew", "신사업0주", d0 + 50, true);
        BigInvestorInterview iv0 = interviewService.startInterviewIfEligible(p0).orElseThrow();
        // 질문 받은 뒤 전부 매도한 상태로 답변
        OwnedStock holding = ownedStockRepository.findByPlayerAndStockKey(p0, "dailybrew").orElseThrow();
        ownedStockRepository.delete(holding);
        ownedStockRepository.flush();

        interviewService.answerFirst(p0.getId(), iv0.getId(), FirstAnswer.CONFIDENT, d0);
        dec0.finish(d0 + 5, "목표 달성", "");
        advanceDays(p0, 5);
        stockService.processPriceUpdates(p0);

        BigInvestorInterviewView finished = interviewService.viewForStock(p0, "dailybrew");
        assertThat(finished.article().headline()).isEqualTo("말만 남긴 사람");
        assertThat(finished.article().subhead()).isEqualTo("답할 때는 이미 주식을 모두 판 뒤였다");
        assertThat(finished.article().sellTimingText()).isEqualTo("답하기 전에 모두 팜");
        assertThat(finished.article().profitLabel()).isEqualTo("번 돈");
        assertThat(finished.article().profitText()).isEqualTo("0원");
    }

    @Test
    @Transactional
    void crowdCountZeroOneElevenTwelveTwentyThreeBoundariesControlBubbleAndStatusText() {
        Player p = preparedStockPlayer("iv-crowd-bounds", "dailybrew", 0.015);
        int d = p.getElapsedDays();
        saveExpandWithClues(p, "dailybrew", "신사업경계", d + 50, true);
        BigInvestorInterview iv = interviewService.startInterviewIfEligible(p).orElseThrow();
        interviewService.answerFirst(p.getId(), iv.getId(), FirstAnswer.CONFIDENT, d);

        // 0명(heat = -0.039): 말풍선 없음, "지금은 모인 사람이 없습니다"
        iv.recordHeatUpdate(-0.039, false);
        BigInvestorInterviewView v0 = interviewService.viewForStock(p, "dailybrew");
        assertThat(v0.crowdCount()).isZero();
        assertThat(v0.crowdStatusText()).isEqualTo("지금은 모인 사람이 없습니다");
        assertThat(v0.reactionBubble()).isEmpty();

        // 1명: 말풍선 있음, "지금 모인 사람 적음"
        iv.recordHeatUpdate(-0.02 + (1.0 / 34.0) * 0.20, false);
        BigInvestorInterviewView v1 = interviewService.viewForStock(p, "dailybrew");
        assertThat(v1.crowdCount()).isEqualTo(1);
        assertThat(v1.crowdStatusText()).isEqualTo("지금 모인 사람 적음");
        assertThat(v1.reactionBubble()).isNotEmpty();

        // 11명: 말풍선 있음, "지금 모인 사람 적음"
        iv.recordHeatUpdate(-0.02 + (11.0 / 34.0) * 0.20, false);
        BigInvestorInterviewView v11 = interviewService.viewForStock(p, "dailybrew");
        assertThat(v11.crowdCount()).isEqualTo(11);
        assertThat(v11.crowdStatusText()).isEqualTo("지금 모인 사람 적음");
        assertThat(v11.reactionBubble()).isNotEmpty();

        // 12명: 말풍선 있음, "지금 모인 사람 보통"
        iv.recordHeatUpdate(-0.02 + (12.0 / 34.0) * 0.20, false);
        BigInvestorInterviewView v12 = interviewService.viewForStock(p, "dailybrew");
        assertThat(v12.crowdCount()).isEqualTo(12);
        assertThat(v12.crowdStatusText()).isEqualTo("지금 모인 사람 보통");
        assertThat(v12.reactionBubble()).isNotEmpty();

        // 23명: 말풍선 있음, "지금 모인 사람 많음"
        iv.recordHeatUpdate(-0.02 + (23.0 / 34.0) * 0.20, false);
        BigInvestorInterviewView v23 = interviewService.viewForStock(p, "dailybrew");
        assertThat(v23.crowdCount()).isEqualTo(23);
        assertThat(v23.crowdStatusText()).isEqualTo("지금 모인 사람 많음");
        assertThat(v23.reactionBubble()).isNotEmpty();

        // 발표 직전부터 0명이었으면 결과 발표 말풍선도 나오지 않는다
        iv.recordHeatUpdate(-0.039, false);
        iv.finish(d + 50, -0.039, true);
        BigInvestorInterviewView finishedZero = interviewService.viewForStock(p, "dailybrew");
        assertThat(finishedZero.crowdCount()).isZero();
        assertThat(finishedZero.reactionBubble()).isEmpty();

        // 발표 직전에 사람이 있었다면(실패해 0명이 되더라도) 결과 발표 말풍선이 나온다
        iv.recordHeatUpdate(0.10, false);
        iv.finish(d + 50, 0.0, false);
        BigInvestorInterviewView finishedHadCrowd = interviewService.viewForStock(p, "dailybrew");
        assertThat(finishedHadCrowd.reactionBubble()).isEqualTo("이럴 수가…");
    }

    private CompanyDecision saveExpandWithClues(Player player, String stockKey, String title, int dueDay, boolean success) {
        CompanyDecision decision = new CompanyDecision(
                player, stockKey, CompanyDecisionType.EXPAND, title, "성장", "목표", "", dueDay, success, 0, true);
        decision.recordExpansionClues(250, 42, 180);
        return decisionRepository.save(decision);
    }

    private Player preparedStockPlayer(String username, String stockKey, double ownershipRatio) {
        Player player = playerRepository.save(new Player(username, "hash"));
        player.completeStory();
        player.unlockStockContent();
        player.scheduleNoMonthlyMarketNews();
        player.scheduleNoMonthlyStockNews();
        stockService.ensureMarketInitialized(player);
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, stockKey).orElseThrow();
        long shares = Math.max(1L, Math.round(company.getIssuedShares() * ownershipRatio));
        if (ownershipRatio >= 0.01) {
            shares = Math.max(shares, ShareholderTier.MAJOR.requiredShares(company.getIssuedShares()));
        } else {
            shares = Math.min(shares, ShareholderTier.MAJOR.requiredShares(company.getIssuedShares()) - 1L);
        }
        assertThat(company.transferMarketSharesToPlayer(shares)).isTrue();
        OwnedStock holding = new OwnedStock(player, stockKey);
        holding.buy(shares, 20_000L * shares);
        ownedStockRepository.save(holding);
        return player;
    }

    private void advanceDays(Player player, int days) {
        for (int i = 0; i < days; i++) {
            player.advanceDay();
        }
    }
}
