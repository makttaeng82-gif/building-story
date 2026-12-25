package com.game.buildingstory.service;

import com.game.buildingstory.domain.AuctionBidder;
import com.game.buildingstory.domain.AuctionEvent;
import com.game.buildingstory.domain.AuctionStatus;
import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.AuctionBidderRepository;
import com.game.buildingstory.repo.AuctionEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
public class AuctionService {
    /*
     * 경매 이벤트의 생성, 입찰, 결과 처리를 담당한다.
     *
     * 두 가지 경매가 공존한다. 예전 저장 데이터의 경매(round == null)는 정해진 세 비율 중 하나를 고르는
     * 방식이고, 새 경매는 경쟁자와 대화하며 가격을 올리는 방식이다. 화면도 이 값으로 갈린다.
     */
    private static final int CITY_BUILDING_LIMIT = 8;
    private static final int RECORD_RETENTION_DAYS = 62;
    private static final double AUCTION_CHANCE_PERCENT = 1.5;
    private static final int LEGACY_AUCTION_DURATION_SECONDS = 20;

    private static final int DIALOGUE_START_RATE_PERCENT = 70;
    private static final int DIALOGUE_MAX_ROUNDS = 6;
    private static final int DIALOGUE_MAX_PASSES = 1;
    private static final int ABANDON_PENALTY_REPUTATION = 10;
    private static final int SCARE_CHANCE_PERCENT = 15;
    private static final int BIG_SCARE_CHANCE_PERCENT = 35;
    private static final int OVERBID_BASE_CHANCE_PERCENT = 12;
    private static final int OVERBID_CHANCE_PER_ROUND = 8;
    private static final int MAX_RAISE_RATE_PERCENT = 120;

    private static final List<String> BIDDER_NAMES = List.of(
            "박성호", "이재훈", "최은비", "정민석", "한지우", "오태식", "문가영", "서동혁",
            "강민재", "윤서진", "임도현", "백지훈", "신유라", "권태영", "남기훈", "조해성"
    );

    /** 카드에 표시하는 한 줄 소개. 이름만으로는 누가 누군지 구분이 안 된다. */
    private static final List<String> BIDDER_PERSONAS = List.of(
            "재건축 투자자", "선글라스를 낀 남자", "지역 상권 전문가", "첫 경매 나온 청년",
            "은퇴한 은행원", "부동산 카페 운영자", "중개사 출신", "임대업 20년차",
            "해외 자산 투자자", "법인 자금 담당", "현금 부자", "빌딩 소유주",
            "디자이너 출신 건물주", "시골에서 올라온 큰손", "매달 경매장에 나오는 사람",
            "조용한 회계사", "말 많은 컨설턴트", "겉은 조용한 자산가",
            "장갑 낀 중년 남자", "노트북 들고 온 투자자", "옆 동네 사장님",
            "캐피탈 업계 관계자", "세 채째 노리는 사람", "처음 보는 얼굴"
    );

    private final Random random = new Random();
    private final PlayerRepository playerRepository;
    private final AuctionEventRepository auctionEventRepository;
    private final AuctionBidderRepository bidderRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final BuildingCatalog buildingCatalog;
    private final SecretaryRecruitService secretaryRecruitService;
    private final ReputationCatalog reputationCatalog;
    private final CityMarketIndexService cityMarketIndexService;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final SecretaryCatalog secretaryCatalog;
    private final BuildingTradeService buildingTradeService;

    public AuctionService(
            PlayerRepository playerRepository,
            AuctionEventRepository auctionEventRepository,
            AuctionBidderRepository bidderRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            BuildingCatalog buildingCatalog,
            SecretaryRecruitService secretaryRecruitService,
            ReputationCatalog reputationCatalog,
            CityMarketIndexService cityMarketIndexService,
            OwnedSecretaryRepository ownedSecretaryRepository,
            SecretaryCatalog secretaryCatalog,
            BuildingTradeService buildingTradeService
    ) {
        this.playerRepository = playerRepository;
        this.auctionEventRepository = auctionEventRepository;
        this.bidderRepository = bidderRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.buildingCatalog = buildingCatalog;
        this.secretaryRecruitService = secretaryRecruitService;
        this.reputationCatalog = reputationCatalog;
        this.cityMarketIndexService = cityMarketIndexService;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.secretaryCatalog = secretaryCatalog;
        this.buildingTradeService = buildingTradeService;
    }

    public Optional<AuctionEvent> activeAuction(Player player) {
        // 조회 시점에 만료 여부도 함께 정리한다. 별도 스케줄러 없이 화면 진입만으로 상태가 최신화된다.
        Optional<AuctionEvent> auction = auctionEventRepository.findFirstByPlayerAndStatusInOrderByIdDesc(
                player,
                List.of(AuctionStatus.ACTIVE, AuctionStatus.RESULT)
        );
        auction.filter(this::isExpired)
                .filter(active -> active.getStatus() == AuctionStatus.ACTIVE)
                .ifPresent(AuctionEvent::complete);
        return auction.filter(active -> active.getStatus() != AuctionStatus.COMPLETED);
    }

    @Transactional
    public Optional<AuctionEvent> tryActivate(Player player) {
        // 하루 진행 마지막에 낮은 확률로 경매를 연다. 보유 한도가 남은 도시가 하나도 없으면 열지 않는다.
        if (!rollPercent(AUCTION_CHANCE_PERCENT)) {
            return Optional.empty();
        }
        String city = chooseAuctionCity(player);
        if (city == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(open(player, city));
    }

    /**
     * 경매를 열 도시를 고른다.
     *
     * <p>현재 도시가 꽉 찼다고 경매 자체가 멈추면, 다른 도시에 자리가 남아 있어도 몇 달씩 경매가 사라진다.
     * 그래서 해금됐고 자리가 남은 도시 중에서 고르되, 현재 도시가 남아 있으면 우선한다.</p>
     */
    public String chooseAuctionCity(Player player) {
        List<String> candidates = buildingCatalog.cities().stream()
                .filter(city -> reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed()))
                .filter(city -> ownedBuildingRepository.countByPlayerAndCity(player, city) < CITY_BUILDING_LIMIT)
                .toList();
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.contains(player.getCurrentCity()) && random.nextInt(100) < 60) {
            return player.getCurrentCity();
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    /** 대화형 경매를 연다. 확률과 도시 한도 검사는 호출자가 끝낸 뒤 부른다. */
    @Transactional
    public AuctionEvent open(Player player) {
        return open(player, player.getCurrentCity());
    }

    /** 지정한 도시에 경매를 연다. 도시 보유 한도가 찼으면 열지 않는다. */
    public AuctionEvent open(Player player, String city) {
        if (ownedBuildingRepository.countByPlayerAndCity(player, city) >= CITY_BUILDING_LIMIT) {
            return null;
        }
        List<BuildingSpec> citySpecs = buildingCatalog.byCity(city);
        if (citySpecs.isEmpty()) {
            return null;
        }
        BuildingSpec spec = citySpecs.get(random.nextInt(citySpecs.size()));
        AuctionEvent auction = auctionEventRepository.save(new AuctionEvent(
                player,
                spec.city(),
                spec.slot(),
                spec.typeName(),
                spec.name(),
                cityMarketIndexService.marketValue(player, spec.city(), spec.slot(), spec.marketPrice()),
                spec.monthlyRent(),
                spec.tradeCooldownDays()
        ));
        beginDialogue(player, auction);
        return auction;
    }

    private void beginDialogue(Player player, AuctionEvent auction) {
        auction.beginDialogue(DIALOGUE_START_RATE_PERCENT);
        auction.appendDialogue("경매사: " + auction.getCity() + " " + auction.getName() + ", 시장가 "
                + moneyText(auction.getMarketPrice()) + "입니다. 시장가 " + DIALOGUE_START_RATE_PERCENT + "%부터 시작합니다.");

        List<AuctionBidder> bidders = createBidders(auction);
        for (AuctionBidder bidder : bidders) {
            speak(auction, bidder, introLine(bidder));
        }
        String rumor = secretaryRumor(player, auction, bidders);
        if (rumor != null) {
            auction.appendDialogue(rumor);
        }
        auction.appendDialogue(pickLine(null,
                "경매사: 입찰을 시작합니다. 최소 인상은 시장가 1%입니다.",
                "경매사: 자, 시작하겠습니다. 최소 인상 1%입니다.",
                "경매사: 첫 입찰 받겠습니다. 최소 인상은 시장가 1%입니다."));
        runBidderTurns(auction, bidders);
    }

    private List<AuctionBidder> createBidders(AuctionEvent auction) {
        List<String> names = new ArrayList<>(BIDDER_NAMES);
        Collections.shuffle(names, random);
        List<String> personas = new ArrayList<>(BIDDER_PERSONAS);
        Collections.shuffle(personas, random);
        List<AuctionBidder> bidders = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            String type = rollBidderType();
            int[] range = bidderRange(type);
            int ceiling = range[0] + random.nextInt(range[1] - range[0] + 1);
            int aggression = switch (type) {
                case AuctionBidder.TYPE_RICH -> 3;
                case AuctionBidder.TYPE_POOR -> 1;
                default -> 2;
            };
            bidders.add(bidderRepository.save(new AuctionBidder(
                    auction, "bidder-" + (index + 1), names.get(index), type, ceiling, aggression, personas.get(index))));
        }
        return bidders;
    }

    private String rollBidderType() {
        int roll = random.nextInt(100);
        if (roll < 30) {
            return AuctionBidder.TYPE_RICH;
        }
        if (roll < 70) {
            return AuctionBidder.TYPE_NORMAL;
        }
        return AuctionBidder.TYPE_POOR;
    }

    private int[] bidderRange(String type) {
        return switch (type) {
            case AuctionBidder.TYPE_RICH -> new int[]{86, 95};
            case AuctionBidder.TYPE_POOR -> new int[]{72, 84};
            default -> new int[]{79, 89};
        };
    }

    @Transactional
    public String raiseBid(long playerId, long auctionId, int increment) {
        return raiseBid(playerId, auctionId, increment, null, null);
    }

    @Transactional
    public String raiseBid(long playerId, long auctionId, int increment, Integer expectedRate, Integer expectedTurn) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null || !auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() != AuctionStatus.ACTIVE) {
            return "진행 중인 경매가 아닙니다";
        }
        if (!auction.isDialogueAuction()) {
            return "잘못된 경매";
        }
        if (auction.isPlayerOut()) {
            return "이미 포기한 경매입니다";
        }
        if (auction.isSigningPending()) {
            return "이미 낙찰되어 서명을 기다리고 있습니다";
        }
        if ((expectedRate != null && auction.getCurrentRatePercent() != expectedRate)
                || (expectedTurn != null && auction.dialogueLines().size() != expectedTurn)) {
            return "경매 호가가 이미 갱신되었습니다. 최신 화면을 확인해 주세요";
        }
        // 도시가 꽉 찼으면 더 진행하지 않는다. 낙찰시켜 놓고 건물을 못 주는 상황을 막는다.
        if (cityIsFull(player, auction.getCity())) {
            return voidWin(player, auction);
        }
        if (increment != 1 && increment != 2 && increment != 4) {
            return "잘못된 인상 폭";
        }
        if (auction.isPlayerTop()) {
            return "이미 최고가입니다";
        }
        int nextRate = auction.getCurrentRatePercent() + increment;
        if (nextRate > MAX_RAISE_RATE_PERCENT) {
            return "더는 올릴 수 없습니다";
        }
        long price = auction.getMarketPrice() * nextRate / 100;
        long purchaseFee = EconomyBalanceRules.purchaseFee(price);
        long totalPurchasePrice = price + purchaseFee;
        long participationFee = participationFee(auction);
        long neededCash = totalPurchasePrice + (auction.isParticipationFeePaid() ? 0L : participationFee);
        if (player.getCash() < neededCash) {
            return "현금 부족 · 필요 " + moneyText(neededCash);
        }
        if (!auction.isParticipationFeePaid()) {
            if (player.spendCash(participationFee)) {
                auction.markParticipationFeePaid();
                saveRecord(player, RecordType.BUILDING_BUY, "경매 참가비", -participationFee, 0,
                        auction.getName(), "첫 입찰 참가비");
            }
        }
        auction.raiseTo(nextRate, "player");
        auction.resetPasses();
        auction.appendDialogue("나: " + pickLine(lastPlayerLine(auction),
                "시장가 " + nextRate + "% (" + moneyText(price) + ")로 올립니다.",
                nextRate + "%. 저도 들어갑니다.",
                nextRate + "% 부르겠습니다.",
                "여기서 멈출 수 없죠. " + nextRate + "%.",
                nextRate + "%… 한번 가보겠습니다.",
                "숫자로 가죠. " + nextRate + "%.",
                "이 정도면 되겠습니다. " + nextRate + "%."));
        if (nextRate - increment <= 100 && nextRate > 100) {
            auction.appendDialogue("경매사: 시장가를 넘었습니다. " + nextRate + "%.");
        }
        List<AuctionBidder> bidders = bidderRepository.findByAuctionOrderById(auction);
        // 크게 부르면 판이 끊긴다. +1%는 싸지만 질질 끌리고, +4%는 비싸지만 빨리 끝난다.
        scareBidders(auction, increment, bidders);
        appendRivalReaction(auction, bidders);
        return advanceAfterPlayerAction(player, auction);
    }

    @Transactional
    public String passTurn(long playerId, long auctionId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null || !auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() != AuctionStatus.ACTIVE
                || !auction.isDialogueAuction()) {
            return "진행 중인 경매가 아닙니다";
        }
        if (auction.isPlayerOut()) {
            return "이미 포기한 경매입니다";
        }
        if (auction.isSigningPending()) {
            return "이미 낙찰되어 서명을 기다리고 있습니다";
        }
        if (auction.isPlayerTop()) {
            return "최고가일 때는 관망할 수 없습니다";
        }
        if (auction.getConsecutivePasses() >= DIALOGUE_MAX_PASSES) {
            return "관망은 한 번만 사용할 수 있습니다";
        }
        auction.recordPass();
        auction.appendDialogue("나: " + pickLine(lastPlayerLine(auction),
                "이번 라운드는 지켜보겠습니다.",
                "조금 더 보죠.",
                "지금은 넘기겠습니다.",
                "분위기를 보겠습니다."));
        return advanceAfterPlayerAction(player, auction);
    }

    @Transactional
    public String withdraw(long playerId, long auctionId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null || !auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() != AuctionStatus.ACTIVE
                || !auction.isDialogueAuction()) {
            return "진행 중인 경매가 아닙니다";
        }
        if (auction.isPlayerOut()) {
            return "이미 포기한 경매입니다";
        }
        if (auction.isSigningPending()) {
            return "이미 낙찰되어 서명을 기다리고 있습니다";
        }
        auction.markPlayerOut();
        auction.appendDialogue("나: " + pickLine(lastPlayerLine(auction),
                "여기서 포기하겠습니다.",
                "이 가격이면 됐습니다. 빠지겠습니다.",
                "무리입니다. 손 떼겠습니다.",
                "다음 기회에 하죠."));
        List<AuctionBidder> bidders = bidderRepository.findByAuctionOrderById(auction);
        int guard = 0;
        while (!allBiddersOut(bidders) && guard++ < DIALOGUE_MAX_ROUNDS) {
            auction.nextRound();
            runBidderTurns(auction, bidders);
        }
        return resolveOutcome(player, auction, bidders);
    }

    private String advanceAfterPlayerAction(Player player, AuctionEvent auction) {
        List<AuctionBidder> bidders = bidderRepository.findByAuctionOrderById(auction);
        if (allBiddersOut(bidders) || auction.getRound() >= DIALOGUE_MAX_ROUNDS) {
            return resolveOutcome(player, auction, bidders);
        }
        auction.nextRound();
        if (auction.getRound() == DIALOGUE_MAX_ROUNDS) {
            auction.appendDialogue(pickLine(null,
                    "경매사: 마지막 라운드입니다.",
                    "경매사: 이번 라운드로 마감하겠습니다.",
                    "경매사: 마지막으로 받겠습니다."));
        }
        runBidderTurns(auction, bidders);
        if (allBiddersOut(bidders)) {
            return resolveOutcome(player, auction, bidders);
        }
        return "";
    }

    private void runBidderTurns(AuctionEvent auction, List<AuctionBidder> bidders) {
        // 실제 경매처럼 경매사 호가 → 응찰자 발언 순서를 반복한다.
        for (AuctionBidder bidder : bidders) {
            if (bidder.isOut() || bidder.getBidderKey().equals(auction.getTopBidderKey())) {
                continue;
            }
            int currentRate = auction.getCurrentRatePercent();
            if (bidder.canRaiseAbove(currentRate)) {
                int nextRate = bidder.nextRaiseRate(currentRate);
                auction.raiseTo(nextRate, bidder.getBidderKey());
                speak(auction, bidder, raiseLine(bidder, nextRate));
                auction.appendDialogue(auctioneerCall(nextRate));
                continue;
            }
            // 라운드가 길어질수록 경쟁자가 조급해진다. 질질 끌면 무리 입찰을 맞을 확률이 올라간다.
            int overbidChance = Math.min(60, OVERBID_BASE_CHANCE_PERCENT + auction.getRound() * OVERBID_CHANCE_PER_ROUND);
            if (bidder.canOverbid(currentRate) && random.nextInt(100) < overbidChance) {
                int nextRate = Math.max(currentRate + 1, bidder.getCeilingRatePercent() + 1);
                bidder.useOverbid();
                auction.raiseTo(nextRate, bidder.getBidderKey());
                speak(auction, bidder, overbidLine(bidder, nextRate));
                auction.appendDialogue(auctioneerCall(nextRate));
                continue;
            }
            bidder.markOut();
            speak(auction, bidder, dropLine(bidder));
            auction.appendDialogue(auctioneerDrop(bidder.getName(), currentRate));
        }
    }

    private boolean allBiddersOut(List<AuctionBidder> bidders) {
        return bidders.stream().allMatch(AuctionBidder::isOut);
    }

    private boolean cityIsFull(Player player, String city) {
        return ownedBuildingRepository.countByPlayerAndCity(player, city) >= CITY_BUILDING_LIMIT;
    }

    /** 도시 보유 한도가 찼을 때 낙찰을 무효로 정리한다. 대금은 건드리지 않는다. */
    private String voidWin(Player player, AuctionEvent auction) {
        int rate = auction.getCurrentRatePercent();
        auction.resolve(rate, 0, false,
                auction.getCity() + " 보유 제한 " + CITY_BUILDING_LIMIT + "채 도달 · 낙찰 무효");
        saveRecord(player, RecordType.BUILDING_BUY, "경매 낙찰 무효", 0L, 0, auction.getName(),
                auction.getCity() + " 보유 제한 " + CITY_BUILDING_LIMIT + "채");
        return "보유 제한 " + CITY_BUILDING_LIMIT + "채 도달 · 낙찰이 무효가 되었습니다";
    }

    private String resolveOutcome(Player player, AuctionEvent auction, List<AuctionBidder> bidders) {
        String topBidderKey = auction.getTopBidderKey();
        if ("player".equals(topBidderKey) && !auction.isPlayerOut()) {
            // 경매가 뜬 뒤에 도시가 꽉 찰 수 있다. 낙찰 직전에 한 번 더 확인한다.
            if (cityIsFull(player, auction.getCity())) {
                return voidWin(player, auction);
            }
            appendWinnerBait(auction, bidders);
            return beginSigning(auction);
        }
        if (topBidderKey == null) {
            auction.resolve(DIALOGUE_START_RATE_PERCENT, 0, false, "유찰 · 입찰자가 없습니다");
            saveRecord(player, RecordType.BUILDING_BUY, "경매 유찰", 0L, 0, auction.getName(), null);
            return "경매 유찰";
        }
        AuctionBidder winner = bidders.stream()
                .filter(bidder -> bidder.getBidderKey().equals(topBidderKey))
                .findFirst()
                .orElse(null);
        int rate = auction.getCurrentRatePercent();
        String winnerName = winner == null ? "다른 응찰자" : winner.getName();
        auction.resolve(rate, 0, false, winnerName + " 낙찰 · 시장가 " + rate + "%");
        saveRecord(player, RecordType.BUILDING_BUY, "경매 패찰", 0L, 0, auction.getName(),
                winnerName + " · 시장가 " + rate + "%");
        return "경매에서 밀렸습니다 · " + winnerName + " 낙찰 (시장가 " + rate + "%)";
    }

    /** 낙찰 직후, 진 경쟁자 한 명이 시장가 대비 가격을 두고 한마디 한다. */
    private void appendWinnerBait(AuctionEvent auction, List<AuctionBidder> bidders) {
        List<AuctionBidder> losers = bidders.stream().filter(AuctionBidder::isOut).toList();
        if (losers.isEmpty() || random.nextInt(100) >= 70) {
            return;
        }
        AuctionBidder speaker = losers.get(random.nextInt(losers.size()));
        int diff = auction.getCurrentRatePercent() - 100;
        String line;
        if (diff > 0) {
            line = pickLine(null,
                    "시장가보다 " + diff + "%나 더 썼네. 잘 사셨다, 진짜.",
                    "그 돈이면 더 좋은 데 샀겠다만. 안목이 참 좋아.",
                    "하, " + diff + "% 오버. 네 계산은 그게 한계였냐?",
                    "비싸게 사 놓고 좋아하는 거 봐라. 귀엽네.");
        } else if (diff < 0) {
            line = pickLine(null,
                    "겨우 " + Math.abs(diff) + "% 아껴서 좋아하냐? 수리비 나오면 남는 거 없어.",
                    "싸게 산 게 아니라, 내가 안 산 거야. 착각하지 마.",
                    "그 정도 아낀다고 네가 이긴 거냐?",
                    "그 가격에 사는 사람이 있다니. 세상 참 넓어.",
                    "운 좋았네. 다음엔 안 통할 거야.",
                    "축하한다. 이제 그 건물 관리나 잘해라.");
        } else {
            line = pickLine(null,
                    "딱 시장가. 용기도 없네.",
                    "본전에 사서 만족하냐?");
        }
        auction.appendDialogue(speaker.getName() + ": " + line);
    }

    /** 낙찰만 확정하고 서명 단계로 넘긴다. 대금과 건물은 서명할 때 처리한다. */
    private String beginSigning(AuctionEvent auction) {
        int rate = auction.getCurrentRatePercent();
        auction.beginSigning(rate);
        auction.appendDialogue("경매사: 낙찰! 시장가 " + rate + "%입니다. 낙찰 확인서에 서명하면 계약이 완료됩니다.");
        return "낙찰 · 서명하면 계약이 완료됩니다 (시장가 " + rate + "%)";
    }

    @Transactional
    public BuildingDeal.Result sign(long playerId, long auctionId, boolean signed) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null || !auction.getPlayer().getId().equals(player.getId()) || !auction.isSigningPending()) {
            return BuildingDeal.Result.rejected("서명할 낙찰이 없습니다");
        }
        if (!signed) {
            return BuildingDeal.Result.rejected("서명이 필요합니다");
        }
        if (cityIsFull(player, auction.getCity())) {
            return BuildingDeal.Result.rejected(voidWin(player, auction));
        }
        int rate = auction.getSelectedRate();
        long price = auction.getMarketPrice() * rate / 100;
        long purchaseFee = EconomyBalanceRules.purchaseFee(price);
        long totalPurchasePrice = price + purchaseFee;
        if (!player.spendCash(totalPurchasePrice)) {
            return BuildingDeal.Result.rejected("잔금 부족 · 필요 " + moneyText(totalPurchasePrice));
        }
        OwnedBuilding building = completePurchase(player, auction, rate, price, purchaseFee, totalPurchasePrice);
        auction.resolve(rate, 0, true, auction.getName() + " 낙찰 성공 · 시장가 " + rate + "%");
        return new BuildingDeal.Result("낙찰 확정 · " + auction.getName() + " (시장가 " + rate + "%)",
                new BuildingDeal(BuildingDeal.Kind.BUY, building.getId(), building.getName(), building.getCity(),
                        buildingTradeService.buildingImagePath(building), price, price, building.getMonthlyRent(), 0L, 0L,
                        ownedBuildingRepository.countByPlayerAndCity(player, building.getCity())));
    }

    public String bid(long playerId, long auctionId, int rate) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null) {
            return "진행 중인 경매가 아닙니다";
        }
        if (!auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() != AuctionStatus.ACTIVE) {
            throw new IllegalArgumentException("잘못된 경매");
        }
        if (isExpired(auction)) {
            auction.complete();
            return "경매 시간이 종료되었습니다";
        }
        if (ownedBuildingRepository.countByPlayerAndCity(player, auction.getCity()) >= CITY_BUILDING_LIMIT) {
            auction.complete();
            return auction.getCity() + " 보유 제한 8채 도달";
        }
        int successChance = successChance(rate);
        if (successChance == 0) {
            throw new IllegalArgumentException("잘못된 입찰가");
        }
        long originalBidPrice = auction.bidPrice(rate);
        long price = auction.effectiveBidPrice(rate);
        long purchaseFee = EconomyBalanceRules.purchaseFee(price);
        long totalPurchasePrice = price + purchaseFee;
        if (!player.spendCash(totalPurchasePrice)) {
            return "현금 부족";
        }
        boolean successful = random.nextInt(100) < successChance;
        if (successful) {
            completePurchase(player, auction, rate, price, purchaseFee, totalPurchasePrice);
            auction.resolve(rate, successChance, true, "경매 낙찰 성공");
        } else {
            long deposit = EconomyBalanceRules.auctionDeposit(originalBidPrice);
            player.addCash(totalPurchasePrice - deposit);
            saveRecord(player, RecordType.BUILDING_BUY, "경매 패찰", -deposit, 0, auction.getName(), "시장가 " + rate + "% 입찰 실패 · 보증비 " + deposit + "원");
            auction.resolve(rate, successChance, false, "경매 낙찰 실패");
        }
        return auction.getResultMessage();
    }

    private OwnedBuilding completePurchase(Player player, AuctionEvent auction, int rate, long price, long purchaseFee, long totalPurchasePrice) {
        BuildingSpec auctionSpec = catalogSpec(auction.getCity(), auction.getBuildingSlot()).orElse(null);
        String typeName = auctionSpec == null ? auction.getTypeName() : auctionSpec.typeName();
        String buildingName = auctionSpec == null ? auction.getName() : auctionSpec.name();
        OwnedBuilding purchasedBuilding = ownedBuildingRepository.save(new OwnedBuilding(
                player,
                auction.getCity(),
                auction.getBuildingSlot(),
                typeName,
                buildingName,
                auction.getMarketPrice(),
                price,
                auction.getMonthlyRent(),
                auction.getTradeCooldownDays(),
                0L
        ));
        if ("서울".equals(purchasedBuilding.getCity())
                && Integer.valueOf(4).equals(purchasedBuilding.getBuildingSlot())) {
            player.scheduleCompanyUnlock(player.getElapsedDays() + CompanyAccessService.PROPOSAL_DELAY_DAYS);
        }
        awardBuildingMilestone(player, purchasedBuilding);
        secretaryRecruitService.evaluate(player, false);
        saveRecord(player, RecordType.BUILDING_BUY, "경매 낙찰", -totalPurchasePrice, 0, auction.getName(), "시장가 " + rate + "% 입찰 · 부대비용 " + purchaseFee + "원");
        return purchasedBuilding;
    }

    @Transactional
    public String cancel(long playerId, long auctionId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null) {
            return "진행 중인 경매가 아닙니다";
        }
        if (!auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() == AuctionStatus.COMPLETED) {
            throw new IllegalArgumentException("잘못된 경매");
        }
        // 낙찰까지 받아 놓고 서명을 거부하면 평판이 깎인다.
        if (auction.isDialogueAuction() && auction.isSigningPending()) {
            int rate = auction.getSelectedRate();
            player.addReputation(-ABANDON_PENALTY_REPUTATION);
            player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
            saveRecord(player, RecordType.BUILDING_BUY, "낙찰 포기", null, -ABANDON_PENALTY_REPUTATION,
                    auction.getName(), "낙찰 후 서명 거부");
            auction.resolve(rate, 0, false, "낙찰 포기 · 평판 -" + ABANDON_PENALTY_REPUTATION);
            return "낙찰을 포기했습니다 · 평판 -" + ABANDON_PENALTY_REPUTATION;
        }
        auction.complete();
        return "경매 취소";
    }

    public void completeResult(long playerId, long auctionId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        AuctionEvent auction = auctionEventRepository.findById(auctionId).orElse(null);
        if (auction == null) {
            return;
        }
        if (!auction.getPlayer().getId().equals(player.getId()) || auction.getStatus() != AuctionStatus.RESULT) {
            throw new IllegalArgumentException("잘못된 경매");
        }
        auction.complete();
    }

    @Transactional(readOnly = true)
    public List<AuctionHistoryView> history(Player player) {
        return auctionEventRepository.findTop20ByPlayerOrderByIdDesc(player).stream()
                .map(auction -> {
                    int rate = auction.getSelectedRate();
                    String amountText = rate > 0
                            ? koreanMoney(auction.getMarketPrice() * rate / 100)
                            : "";
                    String diffText = rate > 0 && auction.isSuccessful()
                            ? (rate == 100 ? "시장가와 동일"
                                    : "시장가 " + (rate > 100 ? "+" : "-") + Math.abs(rate - 100) + "%")
                            : "";
                    String detail = auction.getResultMessage();
                    if (detail == null || detail.isBlank()) {
                        detail = rate > 0
                                ? (auction.isSuccessful() ? "낙찰 성공" : "낙찰 실패") + " · 시장가 " + rate + "%"
                                : "기록 없음";
                    }
                    return new AuctionHistoryView(
                            auction.getCreatedElapsedDay() == null
                                    ? null : GameCalendar.dateText(auction.getCreatedElapsedDay()),
                            auction.getCity(),
                            auction.getName(),
                            historyResultLabel(auction),
                            detail,
                            amountText,
                            diffText,
                            rate > 0 ? auction.getMarketPrice() * rate / 100 : 0L,
                            auction.isSuccessful());
                })
                .toList();
    }

    /** 금액을 조·억·만 단위로 줄여 쓴다. 기록 화면은 좁아서 원 단위 전체 숫자는 읽기 어렵다. */
    private String koreanMoney(long amount) {
        if (amount <= 0) {
            return "0원";
        }
        long jo = amount / 1_000_000_000_000L;
        long rest = amount % 1_000_000_000_000L;
        long eok = rest / 100_000_000L;
        long man = (rest % 100_000_000L) / 10_000L;
        StringBuilder builder = new StringBuilder();
        if (jo > 0) {
            builder.append(jo).append("조");
        }
        if (eok > 0) {
            builder.append(eok).append("억");
        }
        if (man > 0 && jo == 0) {
            builder.append(man).append("만");
        }
        if (builder.isEmpty()) {
            builder.append(amount);
        }
        return builder.append("원").toString();
    }

    private String historyResultLabel(AuctionEvent auction) {
        String message = auction.getResultMessage() == null ? "" : auction.getResultMessage();
        if (message.contains("유찰")) {
            return "유찰";
        }
        if (message.contains("포기")) {
            return "낙찰 포기";
        }
        if (message.contains("무효")) {
            return "낙찰 무효";
        }
        if (auction.isSuccessful()) {
            return "낙찰";
        }
        return auction.getStatus() == AuctionStatus.RESULT || auction.getStatus() == AuctionStatus.COMPLETED
                ? "패찰" : "진행 중";
    }

    @Transactional(readOnly = true)
    public AuctionDialogueView dialogueView(Player player, AuctionEvent auction) {
        List<AuctionBidder> bidders = bidderRepository.findByAuctionOrderById(auction);
        int currentRate = auction.getCurrentRatePercent();
        List<BidderView> bidderViews = bidders.stream()
                .map(bidder -> new BidderView(bidder.getName(), personaOf(bidder), bidder.isOut()))
                .toList();
        long participationFee = participationFee(auction);
        List<RaiseOption> raises = List.of(1, 2, 4).stream()
                .map(increment -> {
                    int rate = currentRate + increment;
                    long price = auction.getMarketPrice() * rate / 100;
                    long total = price + EconomyBalanceRules.purchaseFee(price);
                    long needed = total + (auction.isParticipationFeePaid() ? 0L : participationFee);
                    return new RaiseOption(increment, rate, total, player.getCash() >= needed);
                })
                .toList();
        boolean signing = auction.isSigningPending();
        int winRate = auction.getSelectedRate();
        long winPrice = auction.getMarketPrice() * winRate / 100;
        long winFee = EconomyBalanceRules.purchaseFee(winPrice);
        long winTotal = winPrice + winFee;
        boolean canPass = !auction.isPlayerTop() && !auction.isPlayerOut()
                && auction.getConsecutivePasses() < DIALOGUE_MAX_PASSES;
        return new AuctionDialogueView(
                auction.getRound(),
                DIALOGUE_MAX_ROUNDS,
                auction.getRound() >= DIALOGUE_MAX_ROUNDS,
                currentRate,
                auction.getMarketPrice() * currentRate / 100,
                auction.getMarketPrice(),
                auction.isPlayerTop(),
                auction.isPlayerOut(),
                Math.max(0, DIALOGUE_MAX_PASSES - auction.getConsecutivePasses()),
                canPass,
                participationFee,
                auction.isParticipationFeePaid(),
                bidderViews,
                dialogueLines(auction),
                raises,
                signing,
                winRate,
                winPrice,
                winFee,
                winTotal,
                signing && player.getCash() >= winTotal,
                ABANDON_PENALTY_REPUTATION
        );
    }

    /** 저장된 대사 로그를 발화자와 역할로 나눈다. 화면에서 말풍선을 나누기 위해서다. */
    private List<DialogueLine> dialogueLines(AuctionEvent auction) {
        List<DialogueLine> lines = new ArrayList<>();
        for (String raw : auction.dialogueLines()) {
            int separator = raw.indexOf(": ");
            if (separator <= 0) {
                lines.add(new DialogueLine("경매사", "host", raw));
                continue;
            }
            String speaker = raw.substring(0, separator);
            String text = raw.substring(separator + 2);
            String role = "나".equals(speaker) ? "me" : ("경매사".equals(speaker) ? "host" : "rival");
            lines.add(new DialogueLine(speaker, role, text));
        }
        return lines;
    }

    public record DialogueLine(String speaker, String role, String text) {
    }

    public record AuctionHistoryView(String dateText, String city, String buildingName,
                                     String resultLabel, String detailText, String amountText,
                                     String diffText, long amountValue, boolean success) {
    }

    public record AuctionHistorySummary(int total, int won, int lost, String totalWonText) {
    }

    public AuctionHistorySummary summarize(List<AuctionHistoryView> history) {
        int won = (int) history.stream().filter(AuctionHistoryView::success).count();
        long totalWon = history.stream().mapToLong(AuctionHistoryView::amountValue).sum();
        return new AuctionHistorySummary(
                history.size(),
                won,
                history.size() - won,
                koreanMoney(totalWon));
    }

    public record BidderView(String name, String persona, boolean out) {
    }

    private String personaOf(AuctionBidder bidder) {
        if (bidder.getPersona() != null && !bidder.getPersona().isBlank()) {
            return bidder.getPersona();
        }
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> "자금력 있는 투자자";
            case AuctionBidder.TYPE_POOR -> "현금이 빠듯한 응찰자";
            default -> "지역 투자자";
        };
    }

    public record RaiseOption(int increment, int rate, long total, boolean affordable) {
    }

    public record AuctionDialogueView(
            int round,
            int maxRounds,
            boolean lastRound,
            int currentRate,
            long currentPrice,
            long marketPrice,
            boolean playerTop,
            boolean playerOut,
            int passesLeft,
            boolean canPass,
            long participationFee,
            boolean participationFeePaid,
            List<BidderView> bidders,
            List<DialogueLine> lines,
            List<RaiseOption> raises,
            boolean signing,
            int winRate,
            long winPrice,
            long winFee,
            long winTotal,
            boolean canSign,
            int abandonPenalty
    ) {
    }

    private long participationFee(AuctionEvent auction) {
        return EconomyBalanceRules.auctionParticipationFee(
                auction.getMarketPrice() * DIALOGUE_START_RATE_PERCENT / 100);
    }

    private boolean isExpired(AuctionEvent auction) {
        // 대화형 경매는 라운드로 끝나므로 실시간 만료를 적용하지 않는다.
        if (auction.isDialogueAuction()) {
            return false;
        }
        return auction.getCreatedAt() != null
                && auction.getCreatedAt().plusSeconds(LEGACY_AUCTION_DURATION_SECONDS).isBefore(LocalDateTime.now());
    }

    private int successChance(int rate) {
        return switch (rate) {
            case 95 -> 70;
            case 88 -> 35;
            case 80 -> 10;
            default -> 0;
        };
    }

    private Optional<BuildingSpec> catalogSpec(String city, Integer slot) {
        if (slot == null) {
            return Optional.empty();
        }
        return buildingCatalog.byCity(city).stream()
                .filter(candidate -> candidate.slot() == slot)
                .findFirst();
    }

    private boolean rollPercent(double percent) {
        return random.nextInt(100) < percent;
    }

    private void speak(AuctionEvent auction, AuctionBidder bidder, String line) {
        bidder.setLastLine(line);
        auction.appendDialogue(bidder.getName() + ": " + line);
    }

    /** 페르소나에서 말투를 고른다. 없으면 유형별 기본 대사를 쓴다. */
    private String speechStyle(AuctionBidder bidder) {
        String persona = personaOf(bidder);
        if (persona.contains("청년") || persona.contains("첫 ")) return "nervous";
        if (persona.contains("중개") || persona.contains("전문") || persona.contains("컨설")) return "pro";
        if (persona.contains("선글라스") || persona.contains("큰손") || persona.contains("현금")
                || persona.contains("자산가") || persona.contains("큰손")) return "slick";
        if (persona.contains("회계") || persona.contains("은행")) return "formal";
        if (persona.contains("사장") || persona.contains("상인")) return "blunt";
        if (persona.contains("디자이너")) return "artsy";
        if (persona.contains("노트북") || persona.contains("투자자") || persona.contains("관계자")) return "analyst";
        return "";
    }

    private String personaIntro(AuctionBidder bidder) {
        return switch (speechStyle(bidder)) {
            case "nervous" -> pickLine(null,
                    "저… 처음이라 잘 부르는지 모르겠습니다.",
                    "긴장되네요. 한번 해보겠습니다.");
            case "pro" -> pickLine(null,
                    "거래 사례는 충분히 봤습니다. 시작하죠.",
                    "권리관계부터 확인했습니다. 들어가죠.");
            case "slick" -> pickLine(null,
                    "재미있어 보이네요. 한번 놀아보죠.",
                    "이 자리, 오늘 제가 가져가겠습니다.");
            case "formal" -> pickLine(null,
                    "검토한 내용을 바탕으로 참여하겠습니다.",
                    "실례가 되지 않는다면 시작하겠습니다.");
            case "blunt" -> pickLine(null,
                    "말 길게 안 하겠소. 시작하죠.",
                    "복잡하게 갈 것 없소. 부르겠소.");
            case "artsy" -> pickLine(null,
                    "이 건물의 선이 마음에 듭니다.",
                    "빛이 드는 방식이 좋군요. 시작하죠.");
            case "analyst" -> pickLine(null,
                    "데이터부터 정리하고 들어가죠.",
                    "시세와 임대수익을 계산해 왔습니다.");
            default -> null;
        };
    }

    private String personaRaise(AuctionBidder bidder, int rate) {
        String previous = bidder.getLastLine();
        return switch (speechStyle(bidder)) {
            case "nervous" -> pickLine(previous,
                    "저, " + rate + "%까지는… 해보겠습니다.",
                    "…" + rate + "%요? 무리지만 해볼게요.",
                    "떨리지만 " + rate + "% 부르겠습니다.");
            case "pro" -> pickLine(previous,
                    "사례 기준으로 " + rate + "%는 정당합니다.",
                    "수익률로 보면 " + rate + "%까지입니다.",
                    rate + "%… 이 선이 마지막 협상선입니다.");
            case "slick" -> pickLine(previous,
                    "그 정도로는 안 되죠. " + rate + "%.",
                    "가볍게 " + rate + "% 가시죠.",
                    "재미있어지는군요. " + rate + "%.",
                    "이 정도는 써야 경쟁이지. " + rate + "%.",
                    "이걸로 어디 한번 버텨 봐. " + rate + "%.");
            case "formal" -> pickLine(previous,
                    "실례지만 " + rate + "%까지 부르겠습니다.",
                    "검토 결과 " + rate + "%가 상한입니다.",
                    rate + "%를 제시하겠습니다.");
            case "blunt" -> pickLine(previous,
                    "그냥 " + rate + "% 주겠소.",
                    rate + "%. 더 안 됩니다.",
                    "말 다 했소. " + rate + "%.",
                    "더 불러 봐, 어디. " + rate + "%.");
            case "artsy" -> pickLine(previous,
                    "분위기값까지 쳐서 " + rate + "%.",
                    "이 공간이라면 " + rate + "%까지.",
                    rate + "%… 선이 살아 있네요.");
            case "analyst" -> pickLine(previous,
                    "모델상 " + rate + "%까지 갑니다.",
                    "기대수익 기준 " + rate + "%입니다.",
                    "리스크 조정 후 " + rate + "%.");
            default -> null;
        };
    }

    private String personaOverbid(AuctionBidder bidder, int rate) {
        String previous = bidder.getLastLine();
        return switch (speechStyle(bidder)) {
            case "nervous" -> pickLine(previous,
                    "…이, 이번 한 번만 " + rate + "%요.",
                    "무리인 건 알지만 " + rate + "%…");
            case "pro" -> pickLine(previous,
                    "예외적으로 " + rate + "%까지 인정하겠습니다.",
                    "이 가격은 사례 밖입니다만, " + rate + "%.");
            case "slick" -> pickLine(previous,
                    "여기서 밀리면 체면이 안 서죠. " + rate + "%.",
                    "재미있게 가죠. " + rate + "%.");
            case "formal" -> pickLine(previous,
                    "원칙을 벗어나지만 " + rate + "%를 제시합니다.",
                    "예외적으로 " + rate + "%까지.");
            case "blunt" -> pickLine(previous,
                    "한 번만 더. " + rate + "%.",
                    "이의 있소? " + rate + "%.");
            case "artsy" -> pickLine(previous,
                    "여기까지는 제 감각이 허락합니다. " + rate + "%.",
                    "아깝네요. " + rate + "%.");
            case "analyst" -> pickLine(previous,
                    "리스크를 감수하고 " + rate + "%.",
                    "상한을 넘깁니다. " + rate + "%.");
            default -> null;
        };
    }

    private String personaDrop(AuctionBidder bidder) {
        String previous = bidder.getLastLine();
        return switch (speechStyle(bidder)) {
            case "nervous" -> pickLine(previous,
                    "죄송해요… 저는 여기까지인 것 같아요.",
                    "…이 가격은 너무 높아요.");
            case "pro" -> pickLine(previous,
                    "이 구간에서는 수익이 안 납니다. 빠지죠.",
                    "사례로 보면 과열입니다. 물러나겠습니다.");
            case "slick" -> pickLine(previous,
                    "이 정도면 흥미가 떨어지네요. 접죠.",
                    "재미없어졌습니다. 다음에 보죠.",
                    "잘 사셨어. 나중에 후회하겠지만.",
                    "그 가격이면 네가 낸 거야. 잘했어.");
            case "formal" -> pickLine(previous,
                    "손익이 맞지 않습니다. 물러나겠습니다.",
                    "검토 결과 여기까지입니다.");
            case "blunt" -> pickLine(previous,
                    "됐소. 여기까지.",
                    "더는 안 하오.",
                    "그 돈에 사? 배짱 좋네.",
                    "됐다, 네가 가져가라.");
            case "artsy" -> pickLine(previous,
                    "아쉽지만 여기서 놓겠습니다.",
                    "이 가격은 좀 거칠군요.");
            case "analyst" -> pickLine(previous,
                    "기대수익을 밑돕니다. 빠지겠습니다.",
                    "이 가격은 모델 밖입니다.");
            default -> null;
        };
    }

    /** 값이 오를수록 나오는 도발 대사. 입찰 의사와 무관한 분위기용이다. */
    private String tauntLine(AuctionBidder bidder) {
        String persona = switch (speechStyle(bidder)) {
            case "slick" -> pickLine(bidder.getLastLine(),
                    "그 정도로 저를 이길 생각인가요?",
                    "재미있네요. 더 올려보시죠.",
                    "돈 떨어졌습니까?",
                    "총알이 그게 전부인가요?",
                    "따라오려면 따라와 보시죠.",
                    "돈 떨어졌냐?",
                    "총알이 그거밖에 안 되냐?",
                    "따라올 거면 따라와 봐.",
                    "그까짓 돈으로 나를 이기려고?");
            case "pro" -> pickLine(bidder.getLastLine(),
                    "이 가격이면 수익률이 마이너스입니다.",
                    "계산은 해보셨습니까?",
                    "그 가격에 사면 손해입니다. 모르시나요?");
            case "blunt" -> pickLine(bidder.getLastLine(),
                    "그깟 돈으로 되겠소?",
                    "더 부르시죠. 어디.",
                    "돈 없으면 나가시죠.",
                    "그게 전부요? 총알이 딸리는데.",
                    "돈 없으면 나가라니까.",
                    "그게 전부냐? 총알이 딸리네.",
                    "더 불러 봐, 어디.");
            case "formal" -> pickLine(bidder.getLastLine(),
                    "무리하시는 것 같습니다만.",
                    "한 번 더 생각해 보시죠.");
            case "artsy" -> pickLine(bidder.getLastLine(),
                    "이 건물엔 그 가격이 어울리지 않네요.",
                    "조금 서두르시는 것 같습니다.");
            case "analyst" -> pickLine(bidder.getLastLine(),
                    "그 가격이면 기대수익이 안 나옵니다.",
                    "숫자를 다시 보시죠.",
                    "자금 여력이 안 되어 보이는데요.");
            case "nervous" -> pickLine(bidder.getLastLine(),
                    "…저, 저보다 잘 아시는 것 같네요.",
                    "무섭네요…");
            default -> null;
        };
        if (persona != null) {
            return persona;
        }
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(bidder.getLastLine(),
                    "…돈이 아깝지 않으신가 보네요.",
                    "그 정도로는 저를 못 이깁니다.",
                    "돈이 떨어졌나 보군요.",
                    "총알이 겨우 그 정도입니까?",
                    "돈이 떨어졌냐?",
                    "총알이 겨우 그 정도냐?");
            case AuctionBidder.TYPE_POOR -> pickLine(bidder.getLastLine(),
                    "…부럽습니다. 저는 못 하겠네요.",
                    "그 가격에 사시면 대단하십니다.");
            default -> pickLine(bidder.getLastLine(),
                    "…세게 나오시네요. 좋은데요?",
                    "그 가격, 후회하지 않으시길.");
        };
    }

    private String personaReaction(AuctionBidder bidder) {
        String previous = bidder.getLastLine();
        return switch (speechStyle(bidder)) {
            case "nervous" -> pickLine(previous, "…계속 오르네요.", "저, 저런…");
            case "pro" -> pickLine(previous, "이 가격대는 이례적입니다.", "임대수익 대비 과열입니다.");
            case "slick" -> pickLine(previous, "좋아요, 더 재미있게 가죠.", "슬슬 지루해지네요.");
            case "formal" -> pickLine(previous, "…예상보다 높군요.", "기록해 두겠습니다.");
            case "blunt" -> pickLine(previous, "세게 나오시네.", "허, 이거.");
            case "artsy" -> pickLine(previous, "…아깝네요.", "이 가격은 좀 거칠군요.");
            case "analyst" -> pickLine(previous, "이 속도면 상한을 넘습니다.", "변동성 대비 과열입니다.");
            default -> null;
        };
    }

    private String introLine(AuctionBidder bidder) {
        String persona = personaIntro(bidder);
        if (persona != null && random.nextInt(100) < 65) {
            return persona;
        }
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(null,
                    "이 자리는 오랜만이군요. 시작해 보죠.",
                    "경쟁이 붙으면 재미있겠네요.",
                    "값은 제가 정합니다. 시작하시죠.",
                    "돈은 준비돼 있습니다.",
                    "이 정도 자리라면 한번 들어가 보죠.");
            case AuctionBidder.TYPE_POOR -> pickLine(null,
                    "사정이 넉넉지는 않지만… 한번 해보겠습니다.",
                    "작게라도 한번 불러보죠.",
                    "예산은 빠듯합니다. 그래도 해봅니다.",
                    "쉽지 않겠지만 해보겠습니다.",
                    "무리하지 않는 선에서 들어가겠습니다.");
            default -> pickLine(null,
                    "무리하지 않는 선에서 보겠습니다.",
                    "적정선은 알고 있습니다. 시작하죠.",
                    "계산은 해봤습니다. 들어가죠.",
                    "과열은 싫습니다만, 해보죠.",
                    "한번 지켜보면서 가겠습니다.");
        };
    }

    private String raiseLine(AuctionBidder bidder, int rate) {
        String persona = personaRaise(bidder, rate);
        if (persona != null && random.nextInt(100) < 60) {
            return persona;
        }
        String previous = bidder.getLastLine();
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(previous,
                    "그 정도라면… 시장가 " + rate + "% 부르겠습니다.",
                    "흥, " + rate + "%까지는 갑니다.",
                    rate + "%. 이 자리면 충분히 값어치가 있죠.",
                    "돈이 아깝진 않습니다. " + rate + "%.",
                    rate + "%로 올리죠. 큰 차이도 아니군요.",
                    "이 정도 경쟁은 오히려 반갑습니다. " + rate + "%.");
            case AuctionBidder.TYPE_POOR -> pickLine(previous,
                    "죄송합니다, " + rate + "%까지는 해보겠습니다.",
                    "…" + rate + "%, 여기까지는 가능합니다.",
                    rate + "%로 한번 불러보겠습니다.",
                    rate + "%. 무리인 건 알지만…",
                    "이번 달 자금이 빠듯해서, " + rate + "%까지입니다.",
                    rate + "%… 더는 못 올라갑니다.");
            default -> pickLine(previous,
                    "무리하지 않는 선에서 " + rate + "% 부르겠습니다.",
                    rate + "%까지 보겠습니다.",
                    "계산해 봤습니다. " + rate + "%가 한계입니다.",
                    rate + "%, 여기서 멈추진 않겠습니다.",
                    "조금 더 얹어 " + rate + "%.",
                    rate + "… 이 정도면 얘기가 되네요.");
        };
    }

    private String overbidLine(AuctionBidder bidder, int rate) {
        String persona = personaOverbid(bidder, rate);
        if (persona != null && random.nextInt(100) < 60) {
            return persona;
        }
        String previous = bidder.getLastLine();
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(previous,
                    "잠깐! " + rate + "%… 이번만은 무리하겠습니다.",
                    rate + "%! 이 정도는 쓸 수 있습니다.",
                    "여기서 밀리긴 싫군요. " + rate + "%.",
                    "판이 커지는군요. " + rate + "% 부르겠습니다.");
            case AuctionBidder.TYPE_POOR -> pickLine(previous,
                    "…이 가격이면 무리입니다만, " + rate + "% 부르겠습니다.",
                    rate + "%. 이번 한 번만.",
                    "무리해서라도 " + rate + "%.",
                    "…" + rate + "%! 마지막입니다.");
            default -> pickLine(previous,
                    "고민됩니다만… " + rate + "%까지 써보겠습니다.",
                    rate + "… 마지막으로 겁니다.",
                    "이 정도면 무리지만 " + rate + "%.",
                    "한 번만 더. " + rate + "%.");
        };
    }

    private String dropLine(AuctionBidder bidder) {
        String persona = personaDrop(bidder);
        if (persona != null && random.nextInt(100) < 55) {
            return persona;
        }
        String previous = bidder.getLastLine();
        return switch (bidder.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(previous,
                    "이 이상은 의미가 없군요. 빠지겠습니다.",
                    "그 가격이면 드리죠. 전 빠집니다.",
                    "흥, 여기까지 하죠.",
                    "이 자리는 다른 분께 넘기겠습니다.",
                    "판이 커지네요. 저는 여기까지.",
                    "재미없어졌군요. 빠지겠습니다.");
            case AuctionBidder.TYPE_POOR -> pickLine(previous,
                    "죄송합니다. 더는 어렵습니다.",
                    "예산이 여기까지입니다.",
                    "…이 가격은 무리입니다.",
                    "다음 기회에 하겠습니다.",
                    "지갑이 따라가질 못하네요.",
                    "여기서 빠지겠습니다.");
            default -> pickLine(previous,
                    "여기서 정리하겠습니다.",
                    "계산이 안 맞네요. 빠지겠습니다.",
                    "이 이상은 오버입니다.",
                    "무리하게 부르진 않겠습니다.",
                    "한 발 물러나겠습니다.",
                    "더는 이득이 없네요.");
        };
    }

    private String auctioneerCall(int rate) {
        return pickLine(null,
                "경매사: " + rate + "% 나왔습니다.",
                "경매사: " + rate + "%… 더 없습니까?",
                "경매사: " + rate + "%입니다. 다음 분?",
                "경매사: 자, " + rate + "%까지 올라왔습니다.",
                "경매사: " + rate + "% 나왔습니다. 한 번, " + rate + "%.",
                "경매사: " + rate + "%! 다시 한 번 확인하겠습니다.",
                "경매사: " + rate + "%로 올라섰습니다.",
                "경매사: " + rate + "%… 이 자리에서 멈출 겁니까?",
                "경매사: " + rate + "%. 망설이시면 넘어갑니다.",
                "경매사: " + rate + "%… 두 번, " + rate + "%.",
                "경매사: 자, " + rate + "%. 더 없으십니까?");
    }

    private String auctioneerDrop(String name, int rate) {
        return pickLine(null,
                "경매사: " + name + " 씨 포기하셨습니다. 현재 " + rate + "%.",
                "경매사: " + name + " 씨 빠집니다. " + rate + "% 이어갑니다.",
                "경매사: " + name + " 씨, 여기서 정리하신다고 합니다. " + rate + "%.",
                "경매사: 한 분 나갑니다. 현재 " + rate + "%.",
                "경매사: " + name + " 씨 정리합니다. " + rate + "% 남았습니다.");
    }

    private String lastPlayerLine(AuctionEvent auction) {
        String last = null;
        for (String line : auction.dialogueLines()) {
            if (line.startsWith("나: ")) {
                last = line.substring(3);
            }
        }
        return last;
    }

    /** 내가 값을 올렸을 때 경쟁자들이 흘리는 반응. 입찰이 아니라 분위기용 대사다. */
    private void appendRivalReaction(AuctionEvent auction, List<AuctionBidder> bidders) {
        int currentRate = auction.getCurrentRatePercent();
        // 곧 포기할 사람이 "힘들다"고 말해 놓고 실제로는 다시 부르는 모순을 막는다.
        List<AuctionBidder> active = bidders.stream()
                .filter(bidder -> !bidder.isOut())
                .filter(bidder -> bidder.canRaiseAbove(currentRate) || bidder.canOverbid(currentRate))
                .toList();
        if (active.isEmpty()) {
            return;
        }
        if (random.nextInt(100) < 30) {
            auction.appendDialogue(pickLine(null,
                    "경매사: 자, 열기가 올라갑니다.",
                    "경매사: 자리 뜨겁습니다. 계속 받겠습니다.",
                    "경매사: 망설이실 필요 없습니다.",
                    "경매사: 오늘 판이 크네요.",
                    "경매사: 조용히들 하시죠. 아직 안 끝났습니다."));
        }
        if (random.nextInt(100) >= 60) {
            return;
        }
        AuctionBidder speaker = active.get(random.nextInt(active.size()));
        String line = random.nextInt(100) < 30 ? tauntLine(speaker) : null;
        if (line == null) {
            line = personaReaction(speaker);
            if (line == null || random.nextInt(100) >= 50) {
                line = switch (speaker.getType()) {
            case AuctionBidder.TYPE_RICH -> pickLine(speaker.getLastLine(),
                    "…제법이군요. 그 정도는 쓸 수 있습니다.",
                    "하, 좋습니다. 판을 키우죠.",
                    "그렇게 나오시면 저도 준비가 필요하군요.",
                    "재미있어졌습니다. 계속 가시죠.",
                    "…돈이 아깝지 않으신가 보네요.",
                    "흠, 만만치 않네요.",
                    "그 정도는 저도 생각하고 있었습니다.");
            case AuctionBidder.TYPE_POOR -> pickLine(speaker.getLastLine(),
                    "…이런, 더 올라가네요.",
                    "조금만 봐주세요. 제발요.",
                    "…예산을 다시 계산해 봐야겠습니다.",
                    "벌써부터 이러시면 곤란한데요.",
                    "세 분이 붙으면 답이 없군요.",
                    "…저는 힘들어 보입니다.",
                    "이번 달엔 정말 빠듯한데…");
            default -> pickLine(speaker.getLastLine(),
                    "…생각보다 세게 나오시네요.",
                    "이건 좀 과합니다.",
                    "계산을 다시 해봐야겠습니다.",
                    "…계속 그러시죠.",
                    "그 가격이면 저도 부담입니다.",
                    "좋은 배짱이네요.",
                    "예상보다 빠르네요.",
                    "그 돈, 어디서 났냐?",
                    "…계속 그렇게 써 봐.");
                };
            }
        }
        auction.appendDialogue(speaker.getName() + ": " + line);
    }

    /** 크게 부르면 겁먹고 빠지는 경쟁자가 생긴다. +1%는 싸지만 질질 끌고, +4%는 비싸지만 판을 끊는다. */
    private void scareBidders(AuctionEvent auction, int jump, List<AuctionBidder> bidders) {
        if (jump < 2) {
            return;
        }
        int chance = jump >= 4 ? BIG_SCARE_CHANCE_PERCENT : SCARE_CHANCE_PERCENT;
        int currentRate = auction.getCurrentRatePercent();
        for (AuctionBidder bidder : bidders) {
            if (bidder.isOut() || bidder.getCeilingRatePercent() <= currentRate) {
                continue;
            }
            if (random.nextInt(100) >= chance) {
                continue;
            }
            bidder.markOut();
            auction.appendDialogue(bidder.getName() + ": " + pickLine(bidder.getLastLine(),
                    "…그렇게 나오시면 저는 빠지겠습니다.",
                    "그 가격이면 저도 할 말이 없군요.",
                    "…됐습니다. 포기하죠.",
                    "세게 나오시네요. 다음에 보죠."));
            auction.appendDialogue(auctioneerDrop(bidder.getName(), currentRate));
        }
    }

    private String pickLine(String previous, String... candidates) {
        List<String> pool = new ArrayList<>(List.of(candidates));
        if (previous != null) {
            pool.removeIf(previous::equals);
        }
        return pool.get(random.nextInt(pool.size()));
    }

    private String secretaryRumor(Player player, AuctionEvent auction, List<AuctionBidder> bidders) {
        List<OwnedSecretary> assigned = ownedSecretaryRepository.findByPlayerAndAssignedCityOrderById(player, auction.getCity()).stream()
                .filter(secretary -> secretary.isAssignedTo(auction.getCity()))
                .toList();
        if (assigned.isEmpty()) {
            return null;
        }
        OwnedSecretary secretary = assigned.get(0);
        String secretaryName = secretaryCatalog.find(secretary.getSecretaryKey())
                .map(SecretarySpec::name)
                .orElse("비서");
        AuctionBidder target = bidders.get(random.nextInt(bidders.size()));
        boolean accurate = random.nextInt(100) < rumorAccuracy(secretary);
        String spokenType = accurate ? target.getType() : adjacentType(target.getType());
        boolean confident = secretary.getProficiency() >= 20;
        return secretaryName + ": " + rumorLine(spokenType, target.getName(), confident);
    }

    private int rumorAccuracy(OwnedSecretary secretary) {
        int proficiency = secretary.getProficiency();
        if (proficiency >= 30) {
            return 100;
        }
        if (proficiency >= 20) {
            return 85;
        }
        if (proficiency >= 10) {
            return 70;
        }
        return 55;
    }

    private String adjacentType(String type) {
        return switch (type) {
            case AuctionBidder.TYPE_RICH -> AuctionBidder.TYPE_NORMAL;
            case AuctionBidder.TYPE_POOR -> AuctionBidder.TYPE_NORMAL;
            default -> random.nextBoolean() ? AuctionBidder.TYPE_RICH : AuctionBidder.TYPE_POOR;
        };
    }

    private String rumorLine(String type, String name, boolean confident) {
        return switch (type) {
            case AuctionBidder.TYPE_RICH -> confident
                    ? name + " 씨는 이 바닥에서 자금줄이 두텁기로 유명합니다. 높게 잡으세요."
                    : name + " 씨… 소문으로는 자금 사정이 꽤 넉넉하다고 하더군요.";
            case AuctionBidder.TYPE_POOR -> confident
                    ? name + " 씨는 요즘 자금이 빠듯합니다. 크게 못 올립니다."
                    : name + " 씨가 요즘 사정이 좋지 않다는 얘기가 있습니다.";
            default -> confident
                    ? name + " 씨는 평범한 편입니다. 큰 승부는 걸지 않습니다."
                    : name + " 씨는 무난하다고 들었습니다.";
        };
    }

    private void awardBuildingMilestone(Player player, OwnedBuilding building) {
        int slot = building.getBuildingSlot() == null ? 1 : building.getBuildingSlot();
        int reputationReward = EconomyBalanceRules.buildingMilestoneReputation(building.getCity(), slot);
        if (reputationReward <= 0 || !player.claimBuildingMilestone(building.getCity(), slot)) {
            return;
        }
        player.addReputation(reputationReward);
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
        saveRecord(player, RecordType.BUILDING_BUY, "최초 건물 단계 달성", null, reputationReward, building.getName(), null);
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }

    private String moneyText(long amount) {
        return String.format("%,d원", amount);
    }
}
