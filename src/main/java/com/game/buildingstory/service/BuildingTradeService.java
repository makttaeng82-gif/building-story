package com.game.buildingstory.service;

import com.game.buildingstory.domain.AuctionEvent;
import com.game.buildingstory.domain.BuildingOffer;
import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PurchaseCooldown;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.ValuationStatus;
import com.game.buildingstory.repo.BuildingOfferRepository;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.PurchaseCooldownRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.ToLongBiFunction;

@Service
@Transactional
public class BuildingTradeService {
    /*
     * 부동산 매물과 보유 건물의 거래 규칙을 담당한다.
     *
     * Offer는 아직 사지 않은 시장 매물이고, OwnedBuilding은 구매 후 실제 보유 건물이다.
     * 구매하면 Offer의 가격/월세/쿨다운 정보가 OwnedBuilding으로 복사되고,
     * 대출 구매라면 Loan도 함께 생성된다.
     */
    public static final int CITY_BUILDING_LIMIT = 8;
    private static final int REPAIR_REPUTATION_REWARD = 5;
    private static final int RECORD_RETENTION_DAYS = 62;

    private final Random random = new Random();
    private final PlayerRepository playerRepository;
    private final BuildingOfferRepository offerRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final LoanRepository loanRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final PurchaseCooldownRepository purchaseCooldownRepository;
    private final BuildingCatalog buildingCatalog;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryRecruitService secretaryRecruitService;
    private final LoanService loanService;
    private final CityMarketIndexService cityMarketIndexService;
    private final PersonalCreditService personalCreditService;

    public BuildingTradeService(
            PlayerRepository playerRepository,
            BuildingOfferRepository offerRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            LoanRepository loanRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            PurchaseCooldownRepository purchaseCooldownRepository,
            BuildingCatalog buildingCatalog,
            ReputationCatalog reputationCatalog,
            SecretaryRecruitService secretaryRecruitService,
            LoanService loanService,
            CityMarketIndexService cityMarketIndexService,
            PersonalCreditService personalCreditService
    ) {
        this.playerRepository = playerRepository;
        this.offerRepository = offerRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.loanRepository = loanRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.purchaseCooldownRepository = purchaseCooldownRepository;
        this.buildingCatalog = buildingCatalog;
        this.reputationCatalog = reputationCatalog;
        this.secretaryRecruitService = secretaryRecruitService;
        this.loanService = loanService;
        this.cityMarketIndexService = cityMarketIndexService;
        this.personalCreditService = personalCreditService;
    }

    @Transactional(readOnly = true)
    public List<BuildingOffer> offers(Player player) {
        return offerRepository.findByPlayerAndCityOrderById(player, player.getCurrentCity());
    }

    @Transactional(readOnly = true)
    public List<BuildingOffer> allOffers(Player player) {
        return offerRepository.findByPlayerOrderByCityAscIdAsc(player);
    }

    @Transactional(readOnly = true)
    public List<OwnedBuilding> ownedBuildings(Player player) {
        return ownedBuildingRepository.findByPlayerAndCityOrderById(player, player.getCurrentCity());
    }

    public BuildingDeal.Result buyOffer(long playerId, long offerId, boolean loanPurchase) {
        return buyOffer(playerId, offerId, loanPurchase, 0L);
    }

    public BuildingDeal.Result buyOffer(long playerId, long offerId, boolean loanPurchase, long monthlyNetRentIncome) {
        // 구매 요청은 현금구매와 대출구매를 같은 흐름으로 처리한다. 차이는 cashCost와 Loan 생성 여부다.
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<BuildingOffer> offerOptional = offerRepository.findById(offerId);
        if (offerOptional.isEmpty()) {
            return BuildingDeal.Result.rejected("매물 가격이 갱신되었습니다 · 최신 목록에서 다시 선택해 주세요");
        }
        BuildingOffer offer = offerOptional.get();
        if (!offer.getPlayer().getId().equals(player.getId())) {
            throw new IllegalArgumentException("잘못된 매물");
        }
        long ownedCount = ownedBuildingRepository.countByPlayerAndCity(player, offer.getCity());
        if (ownedCount >= CITY_BUILDING_LIMIT) {
            return BuildingDeal.Result.rejected(offer.getCity() + " 보유 제한 8채 도달");
        }
        if (!isOfferUnlocked(player, offer)) {
            return BuildingDeal.Result.rejected("아직 해금되지 않은 매물");
        }
        int purchaseCooldownDaysLeft = purchaseCooldownDaysLeft(player, offer);
        if (purchaseCooldownDaysLeft > 0) {
            return BuildingDeal.Result.rejected("구매 쿨타임 D-" + purchaseCooldownDaysLeft);
        }

        long purchaseFee = offer.purchaseFee();
        long loanAmount = offer.loanAmount();
        int loanRateBps = Loan.DEFAULT_ANNUAL_INTEREST_BPS;
        if (loanPurchase) {
            var credit = personalCreditService.evaluate(player, monthlyNetRentIncome);
            if (credit.availableTotalLimit() < loanAmount) {
                return BuildingDeal.Result.rejected("대출 한도 부족");
            }
            loanRateBps = credit.grade().getAnnualInterestBps();
        }
        long cashCost = loanPurchase ? offer.cashForLoanPurchase() : offer.cashForPurchase();
        if (!player.spendCash(cashCost)) {
            return BuildingDeal.Result.rejected("현금 부족");
        }
        OwnedBuilding purchasedBuilding = ownedBuildingRepository.save(new OwnedBuilding(player, offer));
        PhoneRecords.first(player, PhoneRecords.First.PURCHASE);
        scheduleCompanyProposalIfFinalSeoulBuilding(player, purchasedBuilding);
        if (loanPurchase) {
            loanRepository.save(new Loan(player, purchasedBuilding, loanAmount, loanRateBps));
        }
        awardBuildingMilestone(player, purchasedBuilding);
        saveRecord(
                player,
                RecordType.BUILDING_BUY,
                loanPurchase ? "대출구매" : "현금구매",
                -cashCost,
                0,
                offer.getName(),
                "매수 부대비용 " + purchaseFee + "원"
        );
        startPurchaseCooldown(player, offer);
        secretaryRecruitService.evaluate(player, false);
        return new BuildingDeal.Result(loanPurchase ? "대출구매 완료" : "현금구매 완료",
                new BuildingDeal(BuildingDeal.Kind.BUY, purchasedBuilding.getId(), purchasedBuilding.getName(), purchasedBuilding.getCity(),
                        buildingImagePath(purchasedBuilding), purchasedBuilding.getPurchasePrice(), purchasedBuilding.getPurchasePrice(),
                        purchasedBuilding.getMonthlyRent(), loanPurchase ? loanAmount : 0L, 0L, ownedCount + 1));
    }

    private void scheduleCompanyProposalIfFinalSeoulBuilding(Player player, OwnedBuilding building) {
        if ("서울".equals(building.getCity()) && Integer.valueOf(4).equals(building.getBuildingSlot())) {
            player.scheduleCompanyUnlock(player.getElapsedDays() + CompanyAccessService.PROPOSAL_DELAY_DAYS);
        }
    }

    public BuildingDeal.Result sellBuilding(long playerId, long buildingId) {
        // 판매가는 매각 시점에 무작위 평가 상태를 뽑아 결정한다. 그래서 같은 건물도 매각 타이밍마다 가격이 달라질 수 있다.
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<OwnedBuilding> buildingOptional = ownedBuildingRepository.findById(buildingId);
        if (buildingOptional.isEmpty() || !buildingOptional.get().getPlayer().getId().equals(player.getId())) {
            return BuildingDeal.Result.rejected("잘못된 건물");
        }
        OwnedBuilding building = buildingOptional.get();
        String restriction = saleRestriction(player, building);
        if (!restriction.isEmpty()) return BuildingDeal.Result.rejected(restriction);
        ValuationStatus valuationStatus = randomValuation();
        long currentMarketValue = cityMarketIndexService.marketValue(player, building);
        Optional<Loan> securedLoan = loanRepository.findByBuilding(building);
        long debt = securedLoan.map(Loan::getPrincipal).orElse(0L);
        long deposit = building.getHeldDepositAmount();
        long leasePenalty = building.specialLeaseSalePenalty();
        int feeDiscountPct = building.longTermSellFeeDiscountPercent(player.getElapsedDays());
        SaleEstimate estimate = estimateSale(valuationStatus, currentMarketValue, debt, deposit + leasePenalty,
                feeDiscountPct, player.getCash());
        if (estimate.cashContribution() > 0 && !player.spendCash(estimate.cashContribution())) {
            throw new IllegalStateException("판매 정산 중 보유 현금이 변경됐습니다.");
        }
        securedLoan.ifPresent(loan -> {
            if (estimate.remainingPrincipal() > 0) loan.retainAfterSale(estimate.remainingPrincipal());
            else loanRepository.delete(loan);
        });
        if (estimate.uncoveredCostsLoan() > 0) {
            loanRepository.save(Loan.forUncoveredSaleCosts(player, building.getName(), estimate.uncoveredCostsLoan()));
        }
        player.addCash(estimate.payout());
        PhoneRecords.best(player, PhoneRecords.Kind.SALE,
                estimate.price() - estimate.fee() - leasePenalty - building.getPurchasePrice(),
                player.getElapsedDays(), building.getName());
        String memo = valuationStatus.label() + " · 매도비용 " + estimate.fee() + "원 · 대출상환 "
                + (debt - estimate.remainingPrincipal()) + "원"
                + (deposit > 0L ? " · 보증금반환 " + deposit + "원" : "")
                + (leasePenalty > 0L ? " · 특수임대 위약금 " + leasePenalty + "원" : "")
                + (estimate.remainingDebt() > 0 ? " · 매각 후 남은 대출 " + estimate.remainingDebt() + "원" : "")
                + (feeDiscountPct > 0 ? " · 장기보유 수수료 -" + feeDiscountPct + "%" : "");
        saveRecord(player, RecordType.BUILDING_SELL, "건물 판매", estimate.payout() - estimate.cashContribution(),
                0, building.getName(), memo);
        ownedBuildingRepository.delete(building);
        BuildingDeal deal = new BuildingDeal(BuildingDeal.Kind.SELL, building.getId(), building.getName(), building.getCity(),
                buildingImagePath(building), estimate.price(), building.getPurchasePrice(), 0L, 0L, estimate.payout(), 0L);
        return new BuildingDeal.Result("건물 판매 완료 · " + valuationStatus.label()
                + (estimate.cashContribution() > 0 ? " · 보유 현금 " + String.format("%,d원 사용", estimate.cashContribution())
                : " · 현금 입금 " + String.format("%,d원", estimate.payout()))
                + (estimate.remainingDebt() > 0 ? " · 남은 대출 " + String.format("%,d원", estimate.remainingDebt()) : ""), deal);
    }

    @Transactional(readOnly = true)
    public Optional<SalePreview> salePreview(Player player, long buildingId) {
        return ownedBuildingRepository.findById(buildingId)
                .filter(building -> building.getPlayer().getId().equals(player.getId()))
                .map(building -> {
                    long marketValue = cityMarketIndexService.marketValue(player, building);
                    long debt = loanRepository.findByBuilding(building).map(Loan::getPrincipal).orElse(0L);
                    long deposit = building.getHeldDepositAmount();
                    long leasePenalty = building.specialLeaseSalePenalty();
                    int feeDiscountPct = building.longTermSellFeeDiscountPercent(player.getElapsedDays());
                    List<SaleEstimate> estimates = java.util.Arrays.stream(ValuationStatus.values())
                            .map(status -> estimateSale(status, marketValue, debt, deposit + leasePenalty,
                                    feeDiscountPct, player.getCash())).toList();
                    long min = estimates.stream().mapToLong(SaleEstimate::payout).min().orElseThrow();
                    long max = estimates.stream().mapToLong(SaleEstimate::payout).max().orElseThrow();
                    return new SalePreview(building.getId(), building.getName(), building.getPurchasePrice(), marketValue,
                            debt, deposit, leasePenalty, estimates, min, max, saleRestriction(player, building));
                });
    }

    private String saleRestriction(Player player, OwnedBuilding building) {
        if (building.isProtectedTenant()) {
            return "비서 거주 중에는 판매할 수 없습니다.";
        }
        int cooldown = daysUntilSellable(player, building);
        return cooldown > 0 ? "판매 쿨타임 D-" + cooldown : "";
    }

    private SaleEstimate estimateSale(ValuationStatus status, long marketValue, long debt, long otherDeductions,
                                      int feeDiscountPercent, long playerCash) {
        long price = marketValue * status.rate() / 100;
        long baseFee = EconomyBalanceRules.sellFee(price);
        long fee = feeDiscountPercent > 0 ? Math.round(baseFee * (100.0 - feeDiscountPercent) / 100.0) : baseFee;
        long net = price - fee - otherDeductions - debt;
        long shortfall = Math.max(0, -net);
        long contribution = Math.min(Math.max(0, playerCash), shortfall);
        long unpaid = shortfall - contribution;
        long remainingPrincipal = Math.min(debt, unpaid);
        return new SaleEstimate(status.label(), status.rate(), saleChancePercent(status), price, fee, Math.max(0, net),
                contribution, remainingPrincipal, unpaid - remainingPrincipal);
    }

    public record SalePreview(long buildingId, String name, long purchasePrice, long marketValue, long debt, long deposit,
                              long leasePenalty, List<SaleEstimate> estimates, long minPayout, long maxPayout, String restriction) {
        public long valueChange() { return marketValue - purchasePrice; }
        public long profit(SaleEstimate estimate) {
            return estimate.price() - estimate.fee() - leasePenalty - purchasePrice;
        }
        public boolean sellable() { return restriction.isEmpty(); }
        public boolean usesCashOrDebt() {
            return estimates.stream().anyMatch(row -> row.cashContribution() > 0 || row.remainingDebt() > 0);
        }
    }

    public record SaleEstimate(String label, int rate, int chancePercent, long price, long fee, long payout, long cashContribution,
                               long remainingPrincipal, long uncoveredCostsLoan) {
        public long remainingDebt() { return remainingPrincipal + uncoveredCostsLoan; }
    }

    public String repairBuilding(long playerId, long buildingId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<OwnedBuilding> buildingOptional = ownedBuildingRepository.findById(buildingId);
        if (buildingOptional.isEmpty() || !buildingOptional.get().getPlayer().getId().equals(player.getId())) {
            return "잘못된 건물";
        }
        OwnedBuilding building = buildingOptional.get();
        if (!building.isRepairRequested()) {
            return "수리요청 없음";
        }
        long repairCost = building.repairCost(player.getElapsedDays());
        if (!player.spendCash(repairCost)) {
            return "수리비 부족 · 필요 금액 " + repairCost + "원";
        }
        boolean repairedWithinOneMonth = building.repair();
        int reputationChange = repairedWithinOneMonth ? REPAIR_REPUTATION_REWARD : 0;
        if (repairedWithinOneMonth) {
            player.addReputation(REPAIR_REPUTATION_REWARD);
            refreshTitle(player);
        }
        saveRecord(player, RecordType.REPAIR_COMPLETE, "수리 완료", -repairCost, reputationChange, building.getName(), null);
        return repairedWithinOneMonth ? "수리 완료 · 평판 +" + REPAIR_REPUTATION_REWARD : "수리 완료";
    }

    public String adjustBuildingRent(long playerId, long buildingId, int targetPercent) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<OwnedBuilding> buildingOptional = ownedBuildingRepository.findById(buildingId);
        if (buildingOptional.isEmpty() || !buildingOptional.get().getPlayer().getId().equals(player.getId())) {
            return "잘못된 건물";
        }
        OwnedBuilding building = buildingOptional.get();
        if (building.isSpecializedBusiness()) {
            return "특화 운영사업 진행 중에는 월세를 조정할 수 없습니다";
        }
        if (building.hasActiveSpecialLease() || building.hasSpecialLeaseOffer(player.getElapsedDays())) {
            return "특수임대 제안 또는 계약 중에는 월세를 조정할 수 없습니다";
        }
        if (building.isProtectedTenant() || building.isSecretaryResident()) {
            return "특수 임차인 거주 건물은 월세를 조정할 수 없습니다";
        }
        int protectedDays = building.tenantProtectedDaysLeft(player.getElapsedDays());
        if (protectedDays > 0) {
            return "입주자 보호기간(D-" + protectedDays + ")에는 월세를 조정할 수 없습니다";
        }
        int cooldownDays = building.rentAdjustCooldownDaysLeft(player.getElapsedDays());
        if (cooldownDays > 0) {
            return "입주 중 월세 조정 쿨타임 D-" + cooldownDays;
        }
        int previous = building.getRentAdjustmentPercent();
        int contractBaseline = building.getTenantContractRentPercent();
        building.setRentAdjustmentPercent(targetPercent);
        int updated = building.getRentAdjustmentPercent();
        if (previous == updated) {
            return "월세 조정률 변동 없음 (" + (updated > 0 ? "+" : "") + updated + "%)";
        }
        building.markRentAdjusted(player.getElapsedDays());
        int delta = updated - previous;
        int cumulativeRise = updated - contractBaseline;
        int effectiveRise = Math.max(delta, cumulativeRise);
        String label = (updated > 0 ? "+" : "") + updated + "%";
        if (building.isOccupied() && delta > 0 && effectiveRise >= 10) {
            int moveOutChance = effectiveRise >= 20 ? 65 : (effectiveRise >= 15 ? 45 : 25);
            if (random.nextInt(100) < moveOutChance) {
                String tenant = TenantStory.of(building, player.getElapsedDays()).map(story -> story.name() + " · ").orElse("");
                if (building.getHeldDepositAmount() > 0L) {
                    building.startMoveOutNotice(15);
                    saveRecord(player, RecordType.MOVE_OUT, "월세 급인상 퇴거 예고", null, 0, building.getName(), tenant + "D-15 보증금 반환 예정");
                    return building.getName() + " 월세 " + label + " 조정 · 인상 반발로 세입자 퇴거 예고(D-15)!";
                }
                building.moveOut();
                saveRecord(player, RecordType.MOVE_OUT, "월세 급인상 즉시 퇴거", null, 0, building.getName(), tenant + "누적 인상 +" + effectiveRise + "%p");
                return building.getName() + " 월세 " + label + " 조정 · 인상 반발로 세입자가 즉시 퇴거했습니다!";
            }
        }
        return building.getName() + " 월세 기준 대비 " + label + "로 조정했습니다";
    }

    public String toggleBuildingDepositMode(long playerId, long buildingId, boolean depositMode) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<OwnedBuilding> buildingOptional = ownedBuildingRepository.findById(buildingId);
        if (buildingOptional.isEmpty() || !buildingOptional.get().getPlayer().getId().equals(player.getId())) {
            return "잘못된 건물";
        }
        OwnedBuilding building = buildingOptional.get();
        if (building.isSpecializedBusiness()) {
            return "특화 운영사업 진행 중에는 계약 방식을 바꿀 수 없습니다";
        }
        if (building.hasActiveSpecialLease() || building.hasSpecialLeaseOffer(player.getElapsedDays())) {
            return "특수임대 제안 또는 계약 중에는 계약 방식을 바꿀 수 없습니다";
        }
        if (building.isProtectedTenant() || building.isSecretaryResident()) {
            return "특수 임차인 거주 건물은 계약 방식을 바꿀 수 없습니다";
        }
        if (secretaryRecruitService.reservedForSecretary(player, building)) {
            return "총괄비서 사택으로 비워 둔 건물입니다";
        }
        if (building.isOccupied()) {
            return "공실 상태에서만 계약 방식(월세/반전세)을 변경할 수 있습니다";
        }
        building.setDepositMode(depositMode);
        return depositMode
                ? building.getName() + " 반전세형 전환 · 다음 입주 시 시세 15% 보증금 수령 (월세 40% 감면)"
                : building.getName() + " 일반 월세형으로 전환했습니다";
    }

    @Transactional(readOnly = true)
    public long remodelCost(Player player, OwnedBuilding building) {
        long marketValue = cityMarketIndexService.marketValue(player, building);
        double rate = building.getRemodelLevel() >= 3 ? 0.04 : 0.08;
        return OwnedBuilding.roundRent(Math.round(marketValue * rate));
    }

    /** monthlyRent는 건물 카드에 보이는 월세를 구한다. 공사 전후를 견주는 데 쓴다. */
    public BuildingRemodel.Result remodelBuilding(long playerId, long buildingId, ToLongBiFunction<Player, OwnedBuilding> monthlyRent) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<OwnedBuilding> buildingOptional = ownedBuildingRepository.findById(buildingId);
        if (buildingOptional.isEmpty() || !buildingOptional.get().getPlayer().getId().equals(player.getId())) {
            return BuildingRemodel.Result.rejected("잘못된 건물");
        }
        OwnedBuilding building = buildingOptional.get();
        int agingStage = building.agingStage(player.getElapsedDays());
        boolean isMaintenanceOnly = building.getRemodelLevel() >= 3;
        if (agingStage < 1) {
            int daysLeft = building.daysUntilNextAging(player.getElapsedDays());
            return BuildingRemodel.Result.rejected("신축 상태입니다 · 노후도 1단계(보통) 도달 후 가능 (D-" + daysLeft + ")");
        }
        long cost = remodelCost(player, building);
        if (!player.spendCash(cost)) {
            return BuildingRemodel.Result.rejected((isMaintenanceOnly ? "유지보수 공사비 부족 · " : "리모델링 비용 부족 · ") + String.format("%,d원", cost));
        }
        long rentBefore = monthlyRent.applyAsLong(player, building);
        boolean upgraded = building.applyRemodel(player.getElapsedDays());
        BuildingRemodel remodel = new BuildingRemodel(building.getId(), upgraded ? building.getRemodelLevel() : 0,
                rentBefore, monthlyRent.applyAsLong(player, building));
        if (upgraded) {
            saveRecord(player, RecordType.REPAIR_COMPLETE, "리모델링 Lv." + building.getRemodelLevel(), -cost, 0,
                    building.getName(), "시세·월세 +5% 영구 상승 · 노후도 초기화");
            return new BuildingRemodel.Result(building.getName() + " 리모델링 Lv." + building.getRemodelLevel() + " 완료! 시세·월세 +5% 상승", remodel);
        }
        saveRecord(player, RecordType.REPAIR_COMPLETE, "유지보수 공사", -cost, 0, building.getName(), "노후도 신축 컨디션 복원");
        return new BuildingRemodel.Result(building.getName() + " 유지보수 공사 완료 · 신축 컨디션 복원", remodel);
    }

    public void ensureOffers(Player player) {
        if (!offerRepository.existsByPlayerAndCity(player, player.getCurrentCity())
                && !purchaseCooldownRepository.existsByPlayerAndCity(player, player.getCurrentCity())) {
            refreshOffers(player);
        }
    }

    public void refreshOffers(Player player) {
        refreshCityOffers(player, player.getCurrentCity());
    }

    public void refreshUnlockedOffers(Player player) {
        for (String city : buildingCatalog.cities()) {
            if (reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed())) {
                refreshCityOffers(player, city);
            }
        }
    }

    private void refreshCityOffers(Player player, String city) {
        offerRepository.deleteByPlayerAndCity(player, city);
        buildingCatalog.byCity(city).stream()
                .map(spec -> new BuildingOffer(
                        player,
                        spec.city(),
                        spec.slot(),
                        spec.typeName(),
                        spec.name(),
                        cityMarketIndexService.marketValue(player, spec.city(), spec.slot(), spec.marketPrice()),
                        spec.monthlyRent(),
                        spec.tradeCooldownDays(),
                        randomOfferValuation(player, city)
                ))
                .forEach(offerRepository::save);
        player.consumeMarketNewsRefresh(city);
    }

    @Transactional(readOnly = true)
    public boolean isOfferUnlocked(Player player, BuildingOffer offer) {
        return reputationCatalog.isBuildingUnlocked(offer.getCity(), offer.getBuildingSlot(), player.getReputation(), !player.isEmployed());
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Integer> purchaseCooldownDaysLeftByKey(Player player) {
        int elapsedDays = player.getElapsedDays();
        return purchaseCooldownRepository.findByPlayer(player).stream()
                .collect(java.util.stream.Collectors.toMap(
                        cooldown -> cooldown.getCity() + ":" + cooldown.getBuildingSlot(),
                        cooldown -> cooldown.daysLeft(elapsedDays),
                        Math::max
                ));
    }

    @Transactional(readOnly = true)
    public int purchaseCooldownDaysLeft(Player player, BuildingOffer offer) {
        return purchaseCooldownRepository.findByPlayerAndCityAndBuildingSlot(player, offer.getCity(), offer.getBuildingSlot())
                .map(cooldown -> cooldown.daysLeft(player.getElapsedDays()))
                .orElse(0);
    }

    @Transactional(readOnly = true)
    public int daysUntilSellable(Player player, OwnedBuilding building) {
        int purchaseDay = building.getPurchaseDayCountForCalculation(player.getElapsedDays());
        int effectiveCooldown = effectiveBuildingWaitDays(player, building.getCity(), building.getTradeCooldownDays());
        return Math.max(0, purchaseDay + effectiveCooldown - player.getElapsedDays());
    }

    @Transactional(readOnly = true)
    public boolean canSell(Player player, OwnedBuilding building) {
        return daysUntilSellable(player, building) == 0 && !building.isProtectedTenant();
    }

    @Transactional(readOnly = true)
    public String sellAvailabilityText(Player player, OwnedBuilding building) {
        if (building.isSecretaryResident()) {
            return "비서 거주중";
        }
        if (building.isProtectedTenant()) {
            return "판매불가";
        }
        int daysLeft = daysUntilSellable(player, building);
        return daysLeft == 0 ? "가능" : player.ddayText(daysLeft);
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(BuildingOffer offer) {
        return buildingImagePath(offer.getCity(), offer.getBuildingSlot());
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(OwnedBuilding building) {
        int slot = building.getBuildingSlot() == null ? catalogSlot(building.getCity(), building.getTypeName(), building.getName()) : building.getBuildingSlot();
        return buildingImagePath(building.getCity(), slot);
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(AuctionEvent auction) {
        int slot = auction.getBuildingSlot() == null ? catalogSlot(auction.getCity(), auction.getTypeName(), auction.getName()) : auction.getBuildingSlot();
        return buildingImagePath(auction.getCity(), slot);
    }

    @Transactional(readOnly = true)
    public String auctionDisplayName(AuctionEvent auction) {
        return catalogSpec(auction.getCity(), auction.getBuildingSlot())
                .map(BuildingSpec::name)
                .orElse(auction.getName());
    }

    @Transactional(readOnly = true)
    public String auctionDisplayTypeName(AuctionEvent auction) {
        return catalogSpec(auction.getCity(), auction.getBuildingSlot())
                .map(BuildingSpec::typeName)
                .orElse(auction.getTypeName());
    }

    public int effectiveBuildingWaitDays(Player player, String city, int baseDays) {
        double reduction = buildingWaitReductionPercent(player, city);
        return Math.max(1, (int) Math.round(baseDays * (100.0 - reduction) / 100.0));
    }

    private void startPurchaseCooldown(Player player, BuildingOffer offer) {
        int availableDayCount = player.getElapsedDays() + effectiveBuildingWaitDays(player, offer.getCity(), offer.getTradeCooldownDays());
        PurchaseCooldown cooldown = purchaseCooldownRepository
                .findByPlayerAndCityAndBuildingSlot(player, offer.getCity(), offer.getBuildingSlot())
                .orElseGet(() -> purchaseCooldownRepository.save(new PurchaseCooldown(player, offer.getCity(), offer.getBuildingSlot(), availableDayCount)));
        cooldown.reset(availableDayCount);
    }

    private void awardBuildingMilestone(Player player, OwnedBuilding building) {
        int reputationReward = EconomyBalanceRules.buildingMilestoneReputation(building.getCity(), building.getBuildingSlot());
        if (reputationReward <= 0 || !player.claimBuildingMilestone(building.getCity(), building.getBuildingSlot())) {
            return;
        }
        player.addReputation(reputationReward);
        refreshTitle(player);
        saveRecord(player, RecordType.BUILDING_BUY, "최초 건물 단계 달성", null, reputationReward, building.getName(), null);
    }

    private ValuationStatus randomValuation() {
        int roll = random.nextInt(100);
        for (ValuationStatus status : ValuationStatus.values()) {
            roll -= saleChancePercent(status);
            if (roll < 0) {
                return status;
            }
        }
        return ValuationStatus.OVERHEAT;
    }

    /** 평가율별 확률. 판매 창에도 그대로 보여 준다. 합계는 100이다. */
    private static int saleChancePercent(ValuationStatus status) {
        return switch (status) {
            case BARGAIN, OVERHEAT -> 5;
            case UNDER, OVER -> 12;
            case UNDER_5, OVER_5 -> 18;
            case FAIR -> 30;
        };
    }

    private ValuationStatus randomOfferValuation(Player player, String city) {
        if (!player.hasActiveMarketNewsForCity(city)) {
            return randomValuation();
        }
        int roll = random.nextInt(100);
        if (SettlementService.MARKET_NEWS_RISE.equals(player.getActiveMarketNewsTrend())) {
            if (roll < 5) {
                return ValuationStatus.UNDER_5;
            }
            if (roll < 18) {
                return ValuationStatus.FAIR;
            }
            if (roll < 42) {
                return ValuationStatus.OVER_5;
            }
            if (roll < 74) {
                return ValuationStatus.OVER;
            }
            return ValuationStatus.OVERHEAT;
        }
        if (roll < 28) {
            return ValuationStatus.BARGAIN;
        }
        if (roll < 62) {
            return ValuationStatus.UNDER;
        }
        if (roll < 84) {
            return ValuationStatus.UNDER_5;
        }
        if (roll < 95) {
            return ValuationStatus.FAIR;
        }
        return ValuationStatus.OVER_5;
    }

    public double buildingWaitReductionPercent(Player player, String city) {
        return ownedSecretaryRepository.findByPlayerOrderById(player).stream()
                .filter(secretary -> secretary.isAssignedTo(city))
                .findFirst()
                .map(secretary -> switch (secretary.getSecretaryKey()) {
                    case "secretary-5" -> 0.6 * secretary.getAffinity();
                    case "secretary-6" -> 1.0 * secretary.getAffinity();
                    default -> 0.0;
                })
                .orElse(0.0);
    }

    private Optional<BuildingSpec> catalogSpec(String city, Integer slot) {
        if (slot == null) {
            return Optional.empty();
        }
        return buildingCatalog.byCity(city).stream()
                .filter(candidate -> candidate.slot() == slot)
                .findFirst();
    }

    private String buildingImagePath(String city, int slot) {
        return BuildingCatalog.imagePath(city, slot);
    }

    private int catalogSlot(String city, String typeName, String name) {
        return buildingCatalog.all().stream()
                .filter(spec -> spec.city().equals(city))
                .filter(spec -> spec.name().equals(name) || spec.typeName().equals(typeName))
                .map(BuildingSpec::slot)
                .findFirst()
                .orElse(1);
    }

    private void refreshTitle(Player player) {
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }
}
