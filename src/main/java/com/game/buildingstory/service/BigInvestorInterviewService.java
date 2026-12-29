package com.game.buildingstory.service;

import com.game.buildingstory.domain.BigInvestorInterview;
import com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.Status;
import com.game.buildingstory.domain.CompanyDecision;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.BigInvestorInterviewRepository;
import com.game.buildingstory.repo.CompanyDecisionRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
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
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final SecretaryProfileService secretaryProfileService;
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
            OwnedSecretaryRepository ownedSecretaryRepository,
            SecretaryProfileService secretaryProfileService,
            StockPriceHistoryRepository priceHistoryRepository,
            PlayerRepository playerRepository,
            StockUniverseService stockUniverseService,
            BigInvestorInterviewModel model
    ) {
        this.interviewRepository = interviewRepository;
        this.decisionRepository = decisionRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.secretaryProfileService = secretaryProfileService;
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
            double beforeTrust = player.getInterviewTrust();
            double afterTrust = model.nextTrust(beforeTrust, interview.getFirstAnswer(), interview.getSecondAnswer(), success);
            interview.finish(today, finalHeat, success);
            interview.recordTrustLevels(model.trustLevel(beforeTrust), model.trustLevel(afterTrust));
            player.adjustInterviewTrust(afterTrust - beforeTrust);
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

    /** 5일 캔들이 저장된 직후 인터뷰 종목의 최고 종가와(결과 날이면) 발표일 종가를 고정한다. */
    public void recordObservedPrice(Player player, String stockKey, long closePrice) {
        interviewRepository.findFirstByPlayerAndStockKeyAndStatusInOrderByIdDesc(
                        player, stockKey, EnumSet.of(Status.ACTIVE, Status.FINISHED))
                .ifPresent(interview -> {
                    if (interview.getStatus() == Status.ACTIVE) {
                        interview.recordObservedPrice(closePrice);
                    } else if (interview.getFinishedPrice() == null && interview.getFinishedDay() != null
                            && interview.getFinishedDay() == player.getElapsedDays()) {
                        interview.recordFinishedPrice(closePrice);
                        savePhoneResult(player, interview);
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
            if (decision.getType() != CompanyDecisionType.EXPAND || !decision.hasExpansionClues()) {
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
        if (answer != FirstAnswer.DECLINED) PhoneRecords.first(player, PhoneRecords.First.INTERVIEW);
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
        if (!interview.isAwaitingSecondAnswer(player.getElapsedDays(), ANSWER_TIMEOUT_DAYS)) {
            return ActionResult.failure("이미 답했거나 답할 시간이 지났습니다.");
        }
        interview.answerSecond(answer, player.getElapsedDays());
        return switch (answer) {
            case STILL_CONFIDENT -> ActionResult.success("추가 인터뷰 · “그렇습니다”");
            case GOT_AHEAD -> ActionResult.success("추가 인터뷰 · “기대가 앞섰네요”");
        };
    }

    /** 결과 신문 기사를 닫는다. 완료(FINISHED) 상태일 때만 허용한다. */
    public ActionResult dismissArticle(long playerId, long interviewId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        BigInvestorInterview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || !interview.getPlayer().getId().equals(player.getId())) {
            return ActionResult.failure("기사를 찾을 수 없습니다.");
        }
        if (interview.getStatus() != Status.FINISHED) {
            return ActionResult.failure("완료된 기사만 닫을 수 있습니다.");
        }
        interview.dismissArticle();
        return ActionResult.success("기사를 닫았습니다.");
    }

    /** 인터뷰 진행 중 해당 종목을 추가 매수할 때 수량과 수수료 포함 총액을 기록한다. */
    public void recordBuy(Player player, String stockKey, long quantity, long totalCost) {
        interviewRepository.findFirstByPlayerAndStockKeyAndStatusInOrderByIdDesc(
                        player, stockKey, EnumSet.of(Status.ACTIVE))
                .ifPresent(interview -> interview.recordBuy(quantity, totalCost));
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

    /** 인터뷰 기사 손익: 판 돈 + 남은 주식 평가액 - (시작 보유 원가 + 진행 중 추가 매수 금액). */
    public long calculateInterviewProfit(BigInvestorInterview interview, long currentPrice) {
        long startCost = safeMultiply(interview.getStartOwnedQuantity(), interview.getStartAveragePrice());
        long remaining = Math.max(0L, interview.getStartOwnedQuantity() + interview.getBoughtQuantity() - interview.getSoldQuantity());
        long remainingValue = safeMultiply(remaining, Math.max(0L, currentPrice));
        return interview.getSoldProceeds() + remainingValue - (startCost + interview.getBoughtCost());
    }

    /** 종목 목록 줄에 표시할 "인터뷰 D-N" 태그 맵. 진행 중/질문 대기 종목만 포함한다. */
    @Transactional(readOnly = true)
    public Map<String, String> listTagsByStock(Player player) {
        return activeOrAsking(player)
                .map(iv -> Map.of(iv.getStockKey(), "인터뷰 D-" + Math.max(0, iv.getDecisionDueDay() - player.getElapsedDays())))
                .orElse(Map.of());
    }

    /** 특정 종목의 화면 표시용 뷰 모델. 성공 여부(완료 전)·열기·비율·믿음 수치는 절대 노출하지 않는다. */
    @Transactional(readOnly = true)
    public BigInvestorInterviewView viewForStock(Player player, String stockKey) {
        if (player == null || stockKey == null || stockKey.isBlank()) {
            return null;
        }
        BigInvestorInterview iv = interviewRepository.findFirstByPlayerAndStockKeyOrderByIdDesc(player, stockKey).orElse(null);
        if (iv == null || iv.getStatus() == Status.DECLINED) {
            return null;
        }
        if (iv.getStatus() == Status.FINISHED && iv.isArticleDismissed()) {
            return null;
        }
        int today = player.getElapsedDays();
        int remaining = Math.max(0, iv.getDecisionDueDay() - today);
        boolean awaitingSecond = iv.isAwaitingSecondAnswer(today, ANSWER_TIMEOUT_DAYS);
        String stage = switch (iv.getStatus()) {
            case ASKING_FIRST -> "ASKING_FIRST";
            case ACTIVE -> awaitingSecond ? "ASKING_SECOND" : "ACTIVE";
            case FINISHED -> "ARTICLE";
            case DECLINED -> "DECLINED";
        };
        int answerRemainingDays = "ASKING_FIRST".equals(stage)
                ? iv.firstAnswerRemainingDays(today, ANSWER_TIMEOUT_DAYS)
                : ("ASKING_SECOND".equals(stage) ? iv.secondAnswerRemainingDays(today, ANSWER_TIMEOUT_DAYS) : 0);
        int crowdCount = iv.getStatus() == Status.ACTIVE
                ? (int) Math.round(model.crowdRatio(iv.getCurrentHeat()) * 34.0)
                : (iv.getStatus() == Status.FINISHED && Boolean.TRUE.equals(iv.getResultSuccess())
                        ? (int) Math.round(model.crowdRatio(iv.getCurrentHeat()) * 34.0) : 0);
        String crowdStatusText = iv.getStatus() == Status.ACTIVE
                ? (crowdCount <= 0 ? "지금은 모인 사람이 없습니다"
                        : crowdCount <= 11 ? "지금 모인 사람 적음"
                        : crowdCount <= 22 ? "지금 모인 사람 보통" : "지금 모인 사람 많음")
                : "";
        String said = saidQuote(iv);
        String newsBadge = iv.getStatus() == Status.FINISHED ? "결과" : "인터뷰";
        String newsText = switch (iv.getStatus()) {
            case ASKING_FIRST -> iv.getDecisionTitle() + " · 기자의 연락";
            case ACTIVE -> "주요 주주 " + said;
            case FINISHED -> iv.getDecisionTitle() + " 결과 발표";
            case DECLINED -> "";
        };
        String newsDueText = iv.getStatus() == Status.FINISHED ? "결과 발표" : "신사업 결과까지 D-" + remaining;
        String listTag = iv.isRunning() ? "인터뷰 D-" + remaining : "";

        Speaker speaker = pickSpeaker(player);
        boolean hasSecretary = !speaker.avatarUrl().isEmpty();
        String questionPrompt = "";
        if ("ASKING_FIRST".equals(stage)) {
            questionPrompt = hasSecretary
                    ? "기자가 신사업이 성공할 것 같냐고 묻는데, 뭐라고 할까요?"
                    : "신사업이 성공할까요? 한마디 부탁드립니다.";
        } else if ("ASKING_SECOND".equals(stage)) {
            questionPrompt = hasSecretary
                    ? "기자가 한 번 더 연락했어요. 지금도 같은 생각이신지 묻는데요."
                    : "지금도 같은 생각이신가요?";
        }

        double currentTrust = player.getInterviewTrust();
        int trustLevel = model.trustLevel(currentTrust);
        String trustLabel = model.trustLabel(trustLevel);
        boolean trustCanRecover = currentTrust < BigInvestorInterviewModel.DEFAULT_TRUST;
        List<CompanyDecisionView.Fact> companyFacts = decisionRepository.findById(iv.getDecisionId())
                .map(CompanyDecisionView::expansionFacts)
                .orElse(List.of());

        StockPriceHistory latestCandle = priceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stockKey)
                .orElse(null);
        String candleDirection = "flat";
        if (latestCandle != null) {
            candleDirection = latestCandle.getClosePrice() > latestCandle.getOpenPrice() ? "up"
                    : latestCandle.getClosePrice() < latestCandle.getOpenPrice() ? "down" : "flat";
        }
        String reactionBubble = buildReactionBubble(iv, today, crowdCount, candleDirection, latestCandle);
        List<BigInvestorInterviewView.ChartMarker> markers = buildMarkers(iv);
        BigInvestorInterviewView.ArticleView article = iv.getStatus() == Status.FINISHED
                ? buildArticle(iv, resolvedFinishedPrice(player, iv, latestCandle))
                : null;

        return new BigInvestorInterviewView(
                iv.getId(),
                iv.getStockKey(),
                iv.getStockName(),
                iv.getDecisionTitle(),
                stage,
                remaining,
                answerRemainingDays,
                newsBadge,
                newsText,
                newsDueText,
                listTag,
                crowdCount,
                crowdStatusText,
                questionPrompt,
                speaker.name(),
                speaker.avatarUrl(),
                trustLevel,
                trustLabel,
                trustCanRecover,
                companyFacts,
                reactionBubble,
                candleDirection,
                markers,
                article
        );
    }

    /** 휴대폰 단체방/능동 보고에 표시할 인터뷰 알림(답변 대기 또는 최근 완료 기사). */
    @Transactional(readOnly = true)
    public List<PhoneItem> phoneItems(Player player) {
        List<PhoneItem> items = new ArrayList<>();
        int today = player.getElapsedDays();
        activeOrAsking(player).ifPresent(iv -> {
            boolean awaitingSecond = iv.isAwaitingSecondAnswer(today, ANSWER_TIMEOUT_DAYS);
            if (iv.isAwaitingFirstAnswer() || awaitingSecond) {
                String msg = iv.isAwaitingFirstAnswer()
                        ? iv.getStockName() + " 기자 연락이 왔어요. 주식 화면에서 답해 주세요."
                        : iv.getStockName() + " 기자가 한 번 더 연락했어요. 주식 화면에서 답해 주세요.";
                items.add(new PhoneItem(
                        "interview-ask|" + iv.getId() + "|" + (iv.isAwaitingFirstAnswer() ? "1" : "2"),
                        msg,
                        iv.getStockName() + " 보러 가기",
                        "/main?view=stocks&stockKey=" + iv.getStockKey()
                ));
            }
        });
        interviewRepository.findByPlayerAndStatusIn(player, EnumSet.of(Status.FINISHED)).stream()
                .filter(iv -> iv.getFinishedDay() != null && today - iv.getFinishedDay() <= 30)
                .sorted(Comparator.comparing(BigInvestorInterview::getFinishedDay).reversed())
                .limit(2)
                .forEach(iv -> {
                    long price = resolvedFinishedPrice(player, iv, null);
                    BigInvestorInterviewView.ArticleView a = buildArticle(iv, price);
                    String msg = "[건물주경제 · " + a.stockName() + " 특집] " + a.headline() + " — " + a.subhead()
                            + " (내가 한 말: " + a.saidText() + " · " + a.actualResultText()
                            + " · " + a.profitLabel() + " " + a.profitText()
                            + " · 믿음 " + a.trustChangeLabel() + ")";
                    items.add(new PhoneItem(
                            "interview-article|" + iv.getId(),
                            msg,
                            a.stockName() + " 보기",
                            "/main?view=stocks&stockKey=" + iv.getStockKey()
                    ));
                });
        return items;
    }

    public record PhoneItem(String key, String message, String actionLabel, String targetUrl) {}

    private record Speaker(String name, String avatarUrl) {}

    private Speaker pickSpeaker(Player player) {
        List<OwnedSecretary> hired = ownedSecretaryRepository.findByPlayerOrderById(player).stream()
                .filter(s -> !s.isOnLeave())
                .toList();
        if (hired.isEmpty()) {
            return new Speaker("기자의 연락", "");
        }
        OwnedSecretary chosen = hired.stream()
                .filter(s -> "secretary-6".equals(s.getSecretaryKey()))
                .findFirst()
                .orElse(hired.getFirst());
        String displayName = secretaryProfileService.name(player.getId(), chosen.getSecretaryKey());
        return new Speaker(displayName + " 비서", "/assets/secretaries/" + chosen.getSecretaryKey() + ".png");
    }

    @Transactional(readOnly = true)
    public Optional<String> stockKeyOf(long playerId, long interviewId) {
        return interviewRepository.findById(interviewId)
                .filter(iv -> iv.getPlayer().getId().equals(playerId))
                .map(BigInvestorInterview::getStockKey);
    }

    private long resolvedFinishedPrice(Player player, BigInvestorInterview iv, StockPriceHistory latestCandle) {
        if (iv.getFinishedPrice() != null && iv.getFinishedPrice() > 0L) {
            return iv.getFinishedPrice();
        }
        if (iv.getFinishedDay() != null) {
            List<StockPriceHistory> history = priceHistoryRepository
                    .findByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(player, iv.getStockKey());
            StockPriceHistory atFinish = null;
            for (StockPriceHistory h : history) {
                if (h.getElapsedDays() <= iv.getFinishedDay()) {
                    atFinish = h;
                } else {
                    break;
                }
            }
            if (atFinish != null) {
                return atFinish.getClosePrice();
            }
        }
        if (latestCandle != null) {
            return latestCandle.getClosePrice();
        }
        return stockUniverseService.find(player, iv.getStockKey())
                .map(spec -> currentPrice(player, spec))
                .orElse(iv.getPeakPrice());
    }

    private String saidQuote(BigInvestorInterview iv) {
        if (iv.getSecondAnswer() == SecondAnswer.STILL_CONFIDENT) {
            return "“여전히 확신합니다”";
        }
        if (iv.getSecondAnswer() == SecondAnswer.GOT_AHEAD) {
            return "“기대가 앞섰네요”";
        }
        if (iv.getFirstAnswer() == FirstAnswer.CONFIDENT) {
            return "“성공을 확신합니다”";
        }
        if (iv.getFirstAnswer() == FirstAnswer.WATCH) {
            return "“지켜보겠습니다”";
        }
        return "답하지 않음";
    }

    private String buildReactionBubble(BigInvestorInterview iv, int today, int crowdCount, String candleDirection, StockPriceHistory latestCandle) {
        if (iv.getStatus() == Status.ASKING_FIRST || iv.isAwaitingSecondAnswer(today, ANSWER_TIMEOUT_DAYS)) {
            return "";
        }
        if (iv.getStatus() == Status.FINISHED) {
            int previousCrowdCount = (int) Math.round(model.crowdRatio(iv.getPreviousHeat()) * 34.0);
            if (previousCrowdCount <= 0) {
                return "";
            }
            return Boolean.TRUE.equals(iv.getResultSuccess()) ? "정말 성공했네요!" : "이럴 수가…";
        }
        if (crowdCount <= 0 || iv.getUpdatesApplied() <= 0 || latestCandle == null) {
            return "";
        }
        int pick = Math.abs(latestCandle.getElapsedDays() + iv.getUpdatesApplied()) % 3;
        if ("up".equals(candleDirection)) {
            if (crowdCount > 22) {
                return switch (pick) {
                    case 0 -> "오늘도 올랐어요!";
                    case 1 -> "저도 방금 샀어요";
                    default -> "사람이 정말 많네요";
                };
            }
            return switch (pick) {
                case 0 -> "저도 따라 샀어요!";
                case 1 -> "소식 듣고 왔어요";
                default -> "뭐 하는 회사예요?";
            };
        }
        if ("down".equals(candleDirection)) {
            return switch (pick) {
                case 0 -> "방금 떨어졌네요";
                case 1 -> "저는 팔았어요";
                default -> "요즘 조용하네요";
            };
        }
        return "지켜보고 있어요";
    }

    private List<BigInvestorInterviewView.ChartMarker> buildMarkers(BigInvestorInterview iv) {
        List<BigInvestorInterviewView.ChartMarker> list = new ArrayList<>();
        if (iv.getFirstAnsweredDay() != null && iv.getFirstAnswer() != FirstAnswer.DECLINED) {
            list.add(new BigInvestorInterviewView.ChartMarker(iv.getFirstAnsweredDay(), "말"));
        }
        if (iv.getSecondAnsweredDay() != null) {
            list.add(new BigInvestorInterviewView.ChartMarker(iv.getSecondAnsweredDay(), "말"));
        }
        for (int sellDay : iv.sellDays()) {
            list.add(new BigInvestorInterviewView.ChartMarker(sellDay, "판"));
        }
        return list;
    }

    void savePhoneResult(Player player, BigInvestorInterview iv) {
        long price = iv.getFinishedPrice() == null ? 0L : iv.getFinishedPrice();
        PhoneRecords.interview(player, iv, calculateInterviewProfit(iv, price), () -> buildArticle(iv, price));
    }

    private BigInvestorInterviewView.ArticleView buildArticle(BigInvestorInterview iv, long currentPrice) {
        boolean success = Boolean.TRUE.equals(iv.getResultSuccess());
        boolean zeroPositionAtAnswer = iv.getStartOwnedQuantity() <= 0L && iv.getBoughtQuantity() <= 0L;
        long remaining = Math.max(0L, iv.getStartOwnedQuantity() + iv.getBoughtQuantity() - iv.getSoldQuantity());
        boolean allSold = remaining <= 0L;
        long profit = zeroPositionAtAnswer ? 0L : calculateInterviewProfit(iv, currentPrice);
        long avgSellPrice = iv.getSoldQuantity() > 0L ? iv.getSoldProceeds() / iv.getSoldQuantity() : 0L;
        long quarterThreshold = Math.max(1L, (iv.getStartOwnedQuantity() + iv.getBoughtQuantity()) / 4L);

        String headline;
        String subhead;
        if (zeroPositionAtAnswer) {
            headline = "말만 남긴 사람";
            subhead = "답할 때는 이미 주식을 모두 판 뒤였다";
        } else if (allSold && iv.getPeakPrice() > 0L && avgSellPrice > iv.getPeakPrice() * 0.86) {
            headline = "한발 앞선 사람";
            subhead = "사람들이 가장 몰렸을 때 자리를 떴다";
        } else if (allSold && iv.getSellCount() > 0 && currentPrice > iv.getLastSellPrice()) {
            headline = "불씨를 남긴 사람";
            subhead = "떠난 뒤에도 사람들은 계속 샀다";
        } else if (!success && remaining > quarterThreshold) {
            headline = iv.getSellCount() > 0 ? "절반만 웃은 사람" : "끝까지 믿은 사람";
            subhead = iv.getSellCount() > 0
                    ? "오를 때 일부를 팔았지만 남은 주식은 함께 떨어졌다"
                    : "팔 기회는 있었지만 자리를 지켰다";
        } else if (success && remaining > quarterThreshold) {
            if (profit < 0L) {
                headline = "신사업은 성공했지만";
                subhead = "내 주식은 아직 손해다";
            } else {
                headline = "확신이 맞았다";
                subhead = iv.getSellCount() > 0
                        ? "팔지 않고 남겨 둔 주식이 보답했다"
                        : "끝까지 들고 있던 주식이 보답했다";
            }
        } else {
            headline = "무사히 빠져나온 사람";
            subhead = "조금 늦었지만 대부분 팔고 나왔다";
        }

        String sellTiming;
        if (zeroPositionAtAnswer) {
            sellTiming = "답하기 전에 모두 팜";
        } else if (iv.getSellCount() <= 0 || iv.getFirstSellDay() == null) {
            sellTiming = "팔지 않음";
        } else {
            int daysBefore = Math.max(0, iv.getDecisionDueDay() - iv.getFirstSellDay());
            if (daysBefore == 0) {
                sellTiming = iv.getSellCount() > 1 ? "발표 직전 " + iv.getSellCount() + "번" : "발표 직전";
            } else {
                sellTiming = "발표 " + daysBefore + "일 전" + (iv.getSellCount() > 1 ? "부터 " + iv.getSellCount() + "번" : "");
            }
        }

        double beforeTrust = BigInvestorInterviewModel.clampTrust(iv.getTrustAtStart());
        double afterTrust = model.nextTrust(beforeTrust, iv.getFirstAnswer(), iv.getSecondAnswer(), success);
        int trustLevelBefore = iv.getTrustLevelBefore() != null ? iv.getTrustLevelBefore() : model.trustLevel(beforeTrust);
        int trustLevelAfter = iv.getTrustLevelAfter() != null ? iv.getTrustLevelAfter() : model.trustLevel(afterTrust);
        String beforeLabel = model.trustLabel(trustLevelBefore);
        String afterLabel = model.trustLabel(trustLevelAfter);
        String trustChangeLabel = beforeLabel.equals(afterLabel)
                ? afterLabel
                : beforeLabel + " → " + afterLabel;

        double trustDelta = afterTrust - beforeTrust;
        String trustNote;
        if (!beforeLabel.equals(afterLabel)) {
            if (trustLevelAfter > trustLevelBefore) {
                trustNote = iv.getFirstAnswer() == FirstAnswer.WATCH
                        ? "보통보다 높이려면 확신한 말이 맞아야 합니다."
                        : "다음 인터뷰에는 사람이 더 모입니다.";
            } else {
                trustNote = "다음에는 사람이 덜 모입니다. “지켜보겠습니다”로 조금씩 되찾을 수 있습니다.";
            }
        } else if (trustDelta > 1e-9) {
            trustNote = iv.getFirstAnswer() == FirstAnswer.WATCH && trustLevelAfter == 3
                    ? "조금 올랐습니다. 보통보다 높이려면 확신한 말이 맞아야 합니다."
                    : "조금 올랐습니다. 다음 인터뷰에는 사람이 더 모입니다.";
        } else if (trustDelta < -1e-9) {
            trustNote = "조금 내렸습니다. 다음에는 사람이 덜 모입니다. “지켜보겠습니다”로 조금씩 되찾을 수 있습니다.";
        } else {
            trustNote = "그대로입니다.";
        }

        return new BigInvestorInterviewView.ArticleView(
                iv.getStockName(),
                headline,
                subhead,
                saidQuote(iv),
                sellTiming,
                "신사업 " + (success ? "성공" : "실패"),
                allSold ? "번 돈" : "지금까지 손익",
                zeroPositionAtAnswer ? "0원" : signedKoreanMoney(profit),
                profit >= 0L,
                trustLevelBefore,
                trustLevelAfter,
                trustChangeLabel,
                trustNote
        );
    }

    private String signedKoreanMoney(long amount) {
        String sign = amount < 0L ? "-" : "+";
        long abs = Math.abs(amount);
        if (abs >= 100_000_000L) {
            double eok = abs / 100_000_000.0;
            String num = abs < 1_000_000_000L
                    ? String.format(Locale.KOREA, "%,.1f", eok)
                    : String.format(Locale.KOREA, "%,.0f", eok);
            return sign + num + "억 원";
        }
        if (abs >= 10_000L) {
            return sign + String.format(Locale.KOREA, "%,d만 원", Math.round(abs / 10_000.0));
        }
        return sign + String.format(Locale.KOREA, "%,d원", abs);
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
