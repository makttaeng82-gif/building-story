package com.game.buildingstory.service;

import com.game.buildingstory.domain.BigInvestorInterview;
import com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.Status;
import com.game.buildingstory.domain.CompanyDecision;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.BigInvestorInterviewRepository;
import com.game.buildingstory.repo.CompanyDecisionRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * 큰손 인터뷰의 시작 조건·답변·5일 열기 갱신·결과 정산·매도 기록을 관리한다.
 *
 * <p>인터뷰용 난수는 기존 주가 난수와 완전히 분리해, 인터뷰가 없거나 "답하지 않기"일 때
 * 기존 가격·난수 순서가 한 비트도 달라지지 않게 한다.</p>
 */
@Service
@Transactional
public class BigInvestorInterviewService {
    public static final int START_MIN_REMAINING_DAYS = 45;
    public static final int START_MAX_REMAINING_DAYS = 60;
    public static final int ANSWER_TIMEOUT_DAYS = 10;
    public static final int UPDATE_INTERVAL_DAYS = 5;
    private static final int RETENTION_DAYS = GameCalendar.DAYS_PER_YEAR;
    private static final EnumSet<Status> RUNNING_STATUSES = EnumSet.of(Status.ASKING_FIRST, Status.ACTIVE);

    private final BigInvestorInterviewRepository interviewRepository;
    private final CompanyDecisionRepository decisionRepository;
    private final ListedCompanyRepository listedCompanyRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final PlayerRepository playerRepository;
    private final StockUniverseService stockUniverseService;
    private final BigInvestorInterviewModel model;
    private RandomGenerator interviewRandom = new Random();

    public BigInvestorInterviewService(
            BigInvestorInterviewRepository interviewRepository,
            CompanyDecisionRepository decisionRepository,
            ListedCompanyRepository listedCompanyRepository,
            OwnedStockRepository ownedStockRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            PlayerRepository playerRepository,
            StockUniverseService stockUniverseService,
            BigInvestorInterviewModel model
    ) {
        this.interviewRepository = interviewRepository;
        this.decisionRepository = decisionRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.playerRepository = playerRepository;
        this.stockUniverseService = stockUniverseService;
        this.model = model;
    }

    /** 테스트에서 인터뷰 난수만 고정할 수 있게 한다. */
    void setInterviewRandomForTest(RandomGenerator random) {
        this.interviewRandom = random;
    }

    /** 10일 안에 답하지 않은 첫 질문을 "답하지 않기"로 자동 처리한다. 시간은 멈추지 않는다. */
    public void expireIfTimedOut(Player player) {
        Optional<BigInvestorInterview> runningOpt = interviewRepository
                .findFirstByPlayerAndStatusInOrderByIdDesc(player, RUNNING_STATUSES);
        if (runningOpt.isEmpty()) {
            return;
        }
        BigInvestorInterview interview = runningOpt.get();
        if (interview.getStatus() == Status.ASKING_FIRST
                && player.getElapsedDays() >= interview.getAskedDay() + ANSWER_TIMEOUT_DAYS) {
            interview.declineByTimeout(player.getElapsedDays());
        }
    }

    /**
     * 5일 주가 갱신 직전(경영 결정 결과 발표 직후, 캔들 생성 직전)에 호출한다.
     *
     * <p>진행 중인 답변 완료 인터뷰가 있으면 이번 5일 열기 변화(deltaP)를 계산해 반환한다.
     * 인터뷰가 없거나 "답하지 않기"/미응답 상태면 빈 맵을 반환하며 인터뷰 난수를 쓰지 않는다.</p>
     */
    public Map<String, Double> advanceForPriceUpdate(Player player) {
        expireIfTimedOut(player);
        int today = player.getElapsedDays();
        interviewRepository.deleteByPlayerAndFinishedDayLessThan(player, today - RETENTION_DAYS);

        Optional<BigInvestorInterview> activeOpt = interviewRepository
                .findFirstByPlayerAndStatusInOrderByIdDesc(player, EnumSet.of(Status.ACTIVE));
        if (activeOpt.isEmpty()) {
            return Map.of();
        }
        BigInvestorInterview interview = activeOpt.get();
        CompanyDecision decision = decisionRepository.findById(interview.getDecisionId()).orElse(null);
        double previousHeat = interview.getCurrentHeat();

        if (decision == null || !decision.isActive()) {
            boolean success = decision != null && decision.isSuccess();
            double finalHeat = model.resultDayHeat(previousHeat, success);
            double delta = finalHeat - previousHeat;
            interview.finish(today, finalHeat, success);
            double trustDelta = model.trustDelta(interview.getFirstAnswer(), interview.getSecondAnswer(), success);
            player.adjustInterviewTrust(trustDelta);
            return Map.of(interview.getStockKey(), delta);
        }

        double nextHeat;
        boolean consumedSecond = false;
        if (interview.getUpdatesApplied() == 0) {
            nextHeat = model.firstUpdateHeat(interview.getFirstAnswer(), interview.getTrustAtStart(), interviewRandom);
        } else {
            SecondAnswer pending = interview.hasPendingSecondEffect() ? interview.getSecondAnswer() : null;
            consumedSecond = pending != null;
            nextHeat = model.nextUpdateHeat(
                    previousHeat,
                    interview.getFirstAnswer(),
                    interview.getTrustAtStart(),
                    pending,
                    interviewRandom
            );
        }
        interview.recordHeatUpdate(nextHeat, consumedSecond);

        if (interview.getFirstAnswer() == FirstAnswer.CONFIDENT
                && interview.getSecondQuestionDay() != null
                && today >= interview.getSecondQuestionDay()
                && interview.getSecondAskedDay() == null
                && interview.getSecondAnswer() == null) {
            interview.openSecondQuestion(today);
        }

        return Map.of(interview.getStockKey(), nextHeat - previousHeat);
    }

    /** 5일 캔들이 저장된 직후 인터뷰 종목의 최고 종가를 갱신한다. */
    public void recordObservedPrice(Player player, String stockKey, long closePrice) {
        interviewRepository.findFirstByPlayerAndStockKeyAndStatusInOrderByIdDesc(
                        player, stockKey, EnumSet.of(Status.ACTIVE, Status.FINISHED))
                .ifPresent(interview -> {
                    if (interview.getStatus() == Status.ACTIVE
                            || (interview.getFinishedDay() != null && interview.getFinishedDay() == player.getElapsedDays())) {
                        interview.recordObservedPrice(closePrice);
                    }
                });
    }

    /**
     * 5일 유동성 갱신(refreshAll)에 넘길 종목별 매도 한도 배수(1 + 2c).
     * 진행 중(ACTIVE)이고 답변한 인터뷰 종목만 1보다 큰 배수를 가지며, 결과 날(FINISHED)에는 1.0으로 복귀한다.
     */
    @Transactional(readOnly = true)
    public Map<String, Double> activeSellLimitMultipliers(Player player) {
        return interviewRepository.findFirstByPlayerAndStatusInOrderByIdDesc(player, EnumSet.of(Status.ACTIVE))
                .map(interview -> Map.of(interview.getStockKey(), model.sellLimitMultiplier(interview.getCurrentHeat())))
                .orElse(Map.of());
    }

    /**
     * 5일 갱신이 끝난 뒤 시작 조건을 만족하는 EXPAND 결정이 있으면 새 인터뷰 질문을 연다.
     * 여러 종목이 동시에 해당하면 보유 평가 금액이 가장 큰 종목 하나를 고른다.
     */
    public Optional<BigInvestorInterview> startInterviewIfEligible(Player player) {
        expireIfTimedOut(player);
        if (interviewRepository.findFirstByPlayerAndStatusInOrderByIdDesc(player, RUNNING_STATUSES).isPresent()) {
            return Optional.empty();
        }
        int today = player.getElapsedDays();
        List<CompanyDecision> activeDecisions = decisionRepository.findByPlayerAndFinishedDayIsNull(player);
        if (activeDecisions.isEmpty()) {
            return Optional.empty();
        }
        Map<String, ListedCompany> companies = listedCompanyRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(ListedCompany::getStockKey, Function.identity()));
        Map<String, OwnedStock> holdings = ownedStockRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(OwnedStock::getStockKey, Function.identity()));

        record Candidate(CompanyDecision decision, StockSpec stock, OwnedStock holding, long price, long marketValue) {}
        Candidate best = null;
        for (CompanyDecision decision : activeDecisions) {
            if (decision.getType() != CompanyDecisionType.EXPAND) {
                continue;
            }
            int remainingDays = decision.getDueDay() - today;
            if (remainingDays < START_MIN_REMAINING_DAYS || remainingDays > START_MAX_REMAINING_DAYS) {
                continue;
            }
            String stockKey = decision.getStockKey();
            if (stockUniverseService.isPlayerCompany(stockKey)) {
                continue;
            }
            if (interviewRepository.existsByPlayerAndDecisionId(player, decision.getId())) {
                continue;
            }
            ListedCompany company = companies.get(stockKey);
            OwnedStock holding = holdings.get(stockKey);
            if (company == null || holding == null || holding.getQuantity() <= 0L) {
                continue;
            }
            long requiredMajor = ShareholderTier.MAJOR.requiredShares(company.getIssuedShares());
            if (holding.getQuantity() < requiredMajor) {
                continue;
            }
            StockSpec stock = stockUniverseService.find(player, stockKey).orElse(null);
            if (stock == null) {
                continue;
            }
            long currentPrice = currentPrice(player, stock);
            long marketValue = safeMultiply(holding.getQuantity(), currentPrice);
            Candidate candidate = new Candidate(decision, stock, holding, currentPrice, marketValue);
            if (best == null
                    || candidate.marketValue() > best.marketValue()
                    || (candidate.marketValue() == best.marketValue()
                    && candidate.stock().key().compareTo(best.stock().key()) < 0)) {
                best = candidate;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        BigInvestorInterview saved = interviewRepository.save(new BigInvestorInterview(
                player,
                best.decision().getId(),
                best.stock().key(),
                best.stock().name(),
                best.decision().getTitle(),
                best.decision().getDueDay(),
                today,
                player.getInterviewTrust(),
                best.holding().getQuantity(),
                best.holding().getAveragePrice(),
                best.price()
        ));
        return Optional.of(saved);
    }

    /** 첫 질문 답변. 서버에서 소유권·상태·만료를 다시 검증하며 중복 호출해도 한 번만 처리한다. */
    public ActionResult answerFirst(long playerId, long interviewId, FirstAnswer answer, int lastMarketUpdateDay) {
        if (answer == null) {
            return ActionResult.failure("답변을 선택해 주세요.");
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        expireIfTimedOut(player);
        BigInvestorInterview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.getPlayer().getId().equals(player.getId())) {
            return ActionResult.failure("진행 중인 인터뷰가 없습니다.");
        }
        if (interview.getStatus() != Status.ASKING_FIRST) {
            return ActionResult.failure("이미 처리된 인터뷰입니다.");
        }
        int today = player.getElapsedDays();
        Integer secondDay = answer == FirstAnswer.CONFIDENT
                ? model.pickSecondQuestionDay(lastMarketUpdateDay, interview.getDecisionDueDay(), UPDATE_INTERVAL_DAYS, interviewRandom)
                : null;
        OwnedStock holding = ownedStockRepository.findByPlayerAndStockKey(player, interview.getStockKey()).orElse(null);
        long ownedQty = holding == null ? 0L : holding.getQuantity();
        long avgPrice = holding == null ? 0L : holding.getAveragePrice();
        long currentPrice = stockUniverseService.find(player, interview.getStockKey())
                .map(stock -> currentPrice(player, stock))
                .orElse(interview.getPeakPrice());
        interview.answerFirst(answer, today, secondDay, player.getInterviewTrust(), ownedQty, avgPrice, currentPrice);
        return switch (answer) {
            case CONFIDENT -> ActionResult.success("인터뷰 답변 · “성공을 확신합니다”");
            case WATCH -> ActionResult.success("인터뷰 답변 · “지켜보겠습니다”");
            case DECLINED -> ActionResult.success("인터뷰를 정중히 사양했습니다");
        };
    }

    /** 두 번째 질문 답변. 서버에서 상태를 재검증하며 중복 호출해도 한 번만 처리한다. */
    public ActionResult answerSecond(long playerId, long interviewId, SecondAnswer answer) {
        if (answer == null) {
            return ActionResult.failure("답변을 선택해 주세요.");
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        BigInvestorInterview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.getPlayer().getId().equals(player.getId())) {
            return ActionResult.failure("진행 중인 인터뷰가 없습니다.");
        }
        if (!interview.isAwaitingSecondAnswer()) {
            return ActionResult.failure("이미 답했거나 답할 수 없는 상태입니다.");
        }
        interview.answerSecond(answer, player.getElapsedDays());
        return switch (answer) {
            case STILL_CONFIDENT -> ActionResult.success("추가 인터뷰 · “그렇습니다”");
            case GOT_AHEAD -> ActionResult.success("추가 인터뷰 · “기대가 앞섰네요”");
        };
    }

    /** 결과 신문 기사를 닫는다. */
    public ActionResult dismissArticle(long playerId, long interviewId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        BigInvestorInterview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.getPlayer().getId().equals(player.getId())) {
            return ActionResult.failure("기사를 찾을 수 없습니다.");
        }
        interview.dismissArticle();
        return ActionResult.success("기사를 닫았습니다.");
    }

    /** 인터뷰 진행 중 해당 종목을 매도할 때 매도 기록(수량·순수령액·날짜·평균 체결가)을 남긴다. */
    public void recordSale(Player player, String stockKey, long quantity, long netProceeds, long averagePrice) {
        interviewRepository.findFirstByPlayerAndStockKeyAndStatusInOrderByIdDesc(
                        player, stockKey, EnumSet.of(Status.ACTIVE))
                .ifPresent(interview -> interview.recordSale(player.getElapsedDays(), quantity, netProceeds, averagePrice));
    }

    @Transactional(readOnly = true)
    public Optional<BigInvestorInterview> activeOrAsking(Player player) {
        return interviewRepository.findFirstByPlayerAndStatusInOrderByIdDesc(player, RUNNING_STATUSES);
    }

    @Transactional(readOnly = true)
    public Optional<BigInvestorInterview> latestForStock(Player player, String stockKey) {
        return interviewRepository.findFirstByPlayerAndStockKeyOrderByIdDesc(player, stockKey);
    }

    public void deleteAllForPlayer(Player player) {
        interviewRepository.deleteByPlayer(player);
    }

    private long currentPrice(Player player, StockSpec stock) {
        return priceHistoryRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stock.key())
                .map(StockPriceHistory::getClosePrice)
                .orElse(stock.basePrice());
    }

    private long safeMultiply(long left, long right) {
        try {
            return Math.multiplyExact(Math.max(0L, left), Math.max(0L, right));
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }
}
