package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Embedded;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(indexes = @Index(name = "idx_owned_building_player_city", columnList = "player_id, city"))
public class OwnedBuilding {
    private static final int GOVERNMENT_SUPPORT_HOLDING_DAYS = 365;

    /*
     * 플레이어가 실제로 소유한 건물이다.
     *
     * BuildingSpec/BuildingOffer가 "살 수 있는 후보"라면 OwnedBuilding은 구매 후 저장되는 결과다.
     * 입주 여부, 수리 요청, 매각 가능일, 보호 임차인/비서 거주 상태처럼 시간이 지나며 변하는 값은
     * 이 엔티티에 저장된다.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String city;
    private String typeName;
    private String name;
    private Integer buildingSlot;
    private long marketPrice;
    private long purchasePrice;
    private Long governmentSupportAmount;
    private long monthlyRent;
    private Integer purchaseDayCount;
    private Integer tradeCooldownDays;
    private boolean occupied;
    private boolean repairRequested;
    private Integer repairNeglectedMonths;
    private Boolean protectedTenant;
    private String residentSecretaryKey;
    private Integer tenantMoveInDayCount;
    private Integer rentAdjustmentPercent;
    private Boolean depositMode;
    private Long heldDepositAmount;
    private Integer moveOutNoticeDaysLeft;
    private Integer remodelLevel;
    private Integer lastRemodelDayCount;
    private Integer tenantContractRentPercent;
    private Integer lastRentAdjustDayCount;
    @Embedded
    private SpecialLease specialLease;
    private String reconstructionStage;
    private Integer reconstructionValueBonusPercent;
    private Integer reconstructionRentBonusPercent;
    private Integer reconstructionNextEventDay;
    private String specializedBusinessType;
    private Integer specializedStartedDay;
    private Long lastRentPaid;
    private Integer rentYear;
    private Long rentThisYear;

    protected OwnedBuilding() {
    }

    /** 이번 달 1일에 운영비를 빼고 실제로 들어온 월세. 공실·감면·선지급이면 0. */
    public void recordRentPaid(long amount) {
        lastRentPaid = amount;
    }

    /** 결산에 쓸 1년 월세. 1월 1일 정산 월세만 지난해 몫이고, 그날 정산 뒤에 받은 돈은 새해 몫이다. */
    public void addSettledRent(long amount) {
        addYearRent(player.getMonth() == 1 && player.getDay() == 1 ? player.getYear() - 1 : player.getYear(), amount);
    }

    public void addYearRent(long amount) {
        addYearRent(player.getYear(), amount);
    }

    private void addYearRent(int year, long amount) {
        rentThisYear = yearRent(year) + amount;
        rentYear = year;
    }

    public long yearRent(int year) {
        return rentYear != null && rentYear == year && rentThisYear != null ? rentThisYear : 0L;
    }

    public long rentPaidToday(Player player) {
        return player.getDay() == 1 && lastRentPaid != null ? lastRentPaid : 0L;
    }

    public OwnedBuilding(Player player, BuildingOffer offer) {
        this.player = player;
        this.city = offer.getCity();
        this.typeName = offer.getTypeName();
        this.name = offer.getName();
        this.buildingSlot = offer.getBuildingSlot();
        this.marketPrice = offer.getMarketPrice();
        this.purchasePrice = offer.effectivePurchasePrice();
        this.governmentSupportAmount = offer.governmentSupportAmount();
        this.monthlyRent = offer.getMonthlyRent();
        this.purchaseDayCount = player.getElapsedDays();
        this.tradeCooldownDays = offer.getTradeCooldownDays();
        this.occupied = false;
        this.repairRequested = false;
        this.repairNeglectedMonths = 0;
        this.protectedTenant = false;
    }

    public OwnedBuilding(Player player, String city, String typeName, String name, long marketPrice, long purchasePrice, long monthlyRent, int tradeCooldownDays) {
        this(player, city, null, typeName, name, marketPrice, purchasePrice, monthlyRent, tradeCooldownDays, 0L);
    }

    public OwnedBuilding(Player player, String city, Integer buildingSlot, String typeName, String name, long marketPrice, long purchasePrice, long monthlyRent, int tradeCooldownDays) {
        this(player, city, buildingSlot, typeName, name, marketPrice, purchasePrice, monthlyRent, tradeCooldownDays, 0L);
    }

    public OwnedBuilding(Player player, String city, Integer buildingSlot, String typeName, String name, long marketPrice, long purchasePrice, long monthlyRent, int tradeCooldownDays, long governmentSupportAmount) {
        this.player = player;
        this.city = city;
        this.buildingSlot = buildingSlot;
        this.typeName = typeName;
        this.name = name;
        this.marketPrice = marketPrice;
        this.purchasePrice = purchasePrice;
        this.governmentSupportAmount = governmentSupportAmount;
        this.monthlyRent = monthlyRent;
        this.purchaseDayCount = player.getElapsedDays();
        this.tradeCooldownDays = tradeCooldownDays;
        this.occupied = false;
        this.repairRequested = false;
        this.repairNeglectedMonths = 0;
        this.protectedTenant = false;
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public String getCity() {
        return city;
    }

    public String getTypeName() {
        return typeName;
    }

    public String getName() {
        return name;
    }

    public Integer getBuildingSlot() {
        return buildingSlot;
    }

    public long getMarketPrice() {
        return marketPrice;
    }

    public long getPurchasePrice() {
        return purchasePrice;
    }

    public long getGovernmentSupportAmount() {
        return governmentSupportAmount == null ? 0L : governmentSupportAmount;
    }

    public int governmentSupportClawbackDaysLeft(int currentDayCount) {
        if (getGovernmentSupportAmount() == 0L) {
            return 0;
        }
        int purchaseDay = getPurchaseDayCountForCalculation(currentDayCount);
        return Math.max(0, purchaseDay + GOVERNMENT_SUPPORT_HOLDING_DAYS - currentDayCount);
    }

    public long governmentSupportClawback(int currentDayCount) {
        return governmentSupportClawbackDaysLeft(currentDayCount) > 0 ? getGovernmentSupportAmount() : 0L;
    }

    public long getMonthlyRent() {
        return monthlyRent;
    }

    public int getTradeCooldownDays() {
        return tradeCooldownDays == null ? 15 : tradeCooldownDays;
    }

    public int getPurchaseDayCountForCalculation(int currentDayCount) {
        return purchaseDayCount == null ? currentDayCount : purchaseDayCount;
    }

    public int daysUntilSellable(int currentDayCount) {
        int purchaseDay = purchaseDayCount == null ? currentDayCount : purchaseDayCount;
        return Math.max(0, purchaseDay + getTradeCooldownDays() - currentDayCount);
    }

    public boolean isSellable(int currentDayCount) {
        return daysUntilSellable(currentDayCount) == 0;
    }

    public boolean canSell(int currentDayCount) {
        return isSellable(currentDayCount) && !isProtectedTenant();
    }

    public boolean isOccupied() {
        return occupied;
    }

    public boolean isRepairRequested() {
        return repairRequested;
    }

    public int getRepairNeglectedMonths() {
        return repairNeglectedMonths == null ? 0 : repairNeglectedMonths;
    }

    public long repairCost() {
        return marketPrice / 1000;
    }

    public void requestRepair() {
        if (!repairRequested) {
            this.repairRequested = true;
            this.repairNeglectedMonths = 0;
        }
    }

    public boolean repair() {
        if (!repairRequested) {
            return false;
        }
        boolean repairedWithinOneMonth = getRepairNeglectedMonths() == 0;
        this.repairRequested = false;
        this.repairNeglectedMonths = 0;
        return repairedWithinOneMonth;
    }

    public void clearRepairRequest() {
        this.repairRequested = false;
        this.repairNeglectedMonths = 0;
    }

    public void advanceRepairNeglectMonth() {
        if (repairRequested) {
            this.repairNeglectedMonths = getRepairNeglectedMonths() + 1;
        }
    }

    public void moveIn() {
        this.occupied = true;
    }

    public void moveIn(int currentDayCount) {
        this.occupied = true;
        this.tenantMoveInDayCount = currentDayCount;
        this.tenantContractRentPercent = getRentAdjustmentPercent();
        this.lastRentAdjustDayCount = null;
    }

    /** 지금 세입자가 들어온 날. 기록이 없는 예전 세입자는 null. */
    public Integer getTenantMoveInDayCount() {
        return tenantMoveInDayCount;
    }

    public boolean canTenantMoveOut(int currentDayCount) {
        if (!occupied || isProtectedTenant() || hasActiveSpecialLease()) {
            return false;
        }
        if (tenantMoveInDayCount == null) {
            return true;
        }
        int moveInDay = tenantMoveInDayCount;
        return currentDayCount - moveInDay >= 45;
    }

    public int tenantProtectedDaysLeft(int currentDayCount) {
        if (!occupied || isProtectedTenant() || hasActiveSpecialLease()) {
            return 0;
        }
        if (tenantMoveInDayCount == null) {
            return 0;
        }
        int moveInDay = tenantMoveInDayCount;
        return Math.max(0, 45 - (currentDayCount - moveInDay));
    }

    public boolean isProtectedTenant() {
        return Boolean.TRUE.equals(protectedTenant);
    }

    public void moveInProtectedTenant() {
        this.occupied = true;
        this.protectedTenant = true;
    }

    public boolean isSecretaryResident() {
        return residentSecretaryKey != null && !residentSecretaryKey.isBlank();
    }

    public String getResidentSecretaryKey() {
        return residentSecretaryKey;
    }

    public void moveInSecretaryTenant(String secretaryKey) {
        this.occupied = true;
        this.protectedTenant = true;
        this.residentSecretaryKey = secretaryKey;
    }

    public void moveOut() {
        this.occupied = false;
        this.protectedTenant = false;
        this.residentSecretaryKey = null;
        this.tenantMoveInDayCount = null;
        this.moveOutNoticeDaysLeft = 0;
        this.tenantContractRentPercent = null;
        this.lastRentAdjustDayCount = null;
        this.specialLease = null;
    }

    public SpecialLease getSpecialLease() { return specialLease; }

    public boolean hasSpecialLeaseOffer(int day) {
        return specialLease != null && specialLease.offeredOn(day);
    }

    public boolean hasActiveSpecialLease() {
        return specialLease != null && specialLease.active();
    }

    public boolean canReceiveNextMonthlyRent() {
        return isSpecializedBusiness() || (occupied && (!hasActiveSpecialLease() || specialLease.getRemainingPayments() > 0));
    }

    public void offerSpecialLease(int expiresDay, long normalRent, int termMonths) {
        this.specialLease = new SpecialLease(expiresDay, normalRent, termMonths);
    }

    public void offerSpecialLease(int expiresDay, long normalRent, int termMonths, String tenantType,
                                  int rentRatePercent, int upfrontMonths, boolean renewalOffer) {
        this.specialLease = new SpecialLease(expiresDay, normalRent, termMonths, tenantType,
                rentRatePercent, upfrontMonths, renewalOffer);
    }

    public void accelerateAgingDays(int currentDayCount, int extraDays) {
        if (extraDays <= 0) {
            return;
        }
        int baseDay = lastRemodelDayCount != null
                ? lastRemodelDayCount
                : getPurchaseDayCountForCalculation(currentDayCount);
        this.lastRemodelDayCount = baseDay - extraDays;
    }

    public void acceptSpecialLease(int day) {
        moveIn(day);
        specialLease.accept();
    }

    public void declineSpecialLease() { this.specialLease = null; }

    public long specialLeaseSalePenalty() {
        return specialLease == null ? 0 : specialLease.salePenalty();
    }

    public int getTenantContractRentPercent() {
        return tenantContractRentPercent == null ? getRentAdjustmentPercent() : tenantContractRentPercent;
    }

    public int rentAdjustCooldownDaysLeft(int currentDayCount) {
        if (!occupied || lastRentAdjustDayCount == null) {
            return 0;
        }
        return Math.max(0, lastRentAdjustDayCount + 30 - currentDayCount);
    }

    public void markRentAdjusted(int currentDayCount) {
        if (occupied) {
            this.lastRentAdjustDayCount = currentDayCount;
        }
    }

    public int getRentAdjustmentPercent() {
        return rentAdjustmentPercent == null ? 0 : rentAdjustmentPercent;
    }

    public void setRentAdjustmentPercent(int percent) {
        int clamped = Math.max(-20, Math.min(20, percent));
        this.rentAdjustmentPercent = (int) (Math.round(clamped / 5.0) * 5);
    }

    public int rentMoveInModifierPercent() {
        int adj = getRentAdjustmentPercent();
        if (adj < 0) {
            return (-adj / 5) * 4;
        }
        return -(adj / 5) * 3;
    }

    public int rentMoveOutModifierPercent() {
        int adj = getRentAdjustmentPercent();
        if (adj < 0) {
            return -((-adj / 5) * 2);
        }
        return (int) Math.round((adj / 5.0) * 2.5);
    }

    public boolean isDepositMode() {
        return Boolean.TRUE.equals(depositMode);
    }

    public void setDepositMode(boolean depositMode) {
        this.depositMode = depositMode;
    }

    public long getHeldDepositAmount() {
        return heldDepositAmount == null ? 0L : heldDepositAmount;
    }

    public void holdDeposit(long amount) {
        this.heldDepositAmount = Math.max(0L, amount);
    }

    public long releaseDeposit() {
        long amount = getHeldDepositAmount();
        this.heldDepositAmount = 0L;
        return amount;
    }

    public int getMoveOutNoticeDaysLeft() {
        return moveOutNoticeDaysLeft == null ? 0 : moveOutNoticeDaysLeft;
    }

    public boolean hasMoveOutNotice() {
        return occupied && getMoveOutNoticeDaysLeft() > 0;
    }

    public void startMoveOutNotice(int days) {
        this.moveOutNoticeDaysLeft = Math.max(1, days);
    }

    public boolean decrementMoveOutNoticeAndCheckDue() {
        if (!hasMoveOutNotice()) {
            return false;
        }
        int next = getMoveOutNoticeDaysLeft() - 1;
        this.moveOutNoticeDaysLeft = Math.max(0, next);
        return next <= 0;
    }

    public int heldDays(int currentDayCount) {
        return Math.max(0, currentDayCount - getPurchaseDayCountForCalculation(currentDayCount));
    }

    public int longTermSellFeeDiscountPercent(int currentDayCount) {
        int days = heldDays(currentDayCount);
        if (days >= 730) {
            return 30;
        }
        if (days >= 365) {
            return 20;
        }
        return 0;
    }

    public int longTermMoveOutReductionPercent(int currentDayCount) {
        return heldDays(currentDayCount) >= 365 ? 3 : 0;
    }

    public int longTermRentBonusPercent(int currentDayCount) {
        return heldDays(currentDayCount) >= 730 ? 5 : 0;
    }

    public String longTermBadgeLabel(int currentDayCount) {
        int days = heldDays(currentDayCount);
        if (days >= 730) {
            return "장기 보유 2년+";
        }
        if (days >= 365) {
            return "안정 임대 1년+";
        }
        return "";
    }

    public String longTermBenefitSummary(int currentDayCount) {
        int days = heldDays(currentDayCount);
        if (days >= 730) {
            return "매도수수료 -30% · 월세 +5% · 퇴거 -3%p";
        }
        if (days >= 365) {
            return "매도수수료 -20% · 퇴거 -3%p";
        }
        return "보유 " + days + "일 (1년 도달 시 매도수수료 -20% · 퇴거 -3%p)";
    }

    public int getRemodelLevel() {
        return remodelLevel == null ? 0 : remodelLevel;
    }

    public int remodelValueBonusPercent() {
        return getRemodelLevel() * 5;
    }

    public int agingStage(int currentDayCount) {
        int baseDay = lastRemodelDayCount != null
                ? lastRemodelDayCount
                : getPurchaseDayCountForCalculation(currentDayCount);
        int elapsed = Math.max(0, currentDayCount - baseDay);
        return Math.min(3, elapsed / 365);
    }

    public int agingProgressPercent(int currentDayCount) {
        int stage = agingStage(currentDayCount);
        if (stage >= 3) {
            return 100;
        }
        int baseDay = lastRemodelDayCount != null
                ? lastRemodelDayCount
                : getPurchaseDayCountForCalculation(currentDayCount);
        int elapsedInCycle = Math.max(0, currentDayCount - baseDay) % 365;
        return Math.min(100, (int) Math.round(elapsedInCycle * 100.0 / 365.0));
    }

    public int daysUntilNextAging(int currentDayCount) {
        if (agingStage(currentDayCount) >= 3) {
            return 0;
        }
        int baseDay = lastRemodelDayCount != null
                ? lastRemodelDayCount
                : getPurchaseDayCountForCalculation(currentDayCount);
        int elapsedInCycle = Math.max(0, currentDayCount - baseDay) % 365;
        return 365 - elapsedInCycle;
    }

    public String agingLabel(int currentDayCount) {
        return switch (agingStage(currentDayCount)) {
            case 0 -> "신축";
            case 1 -> "보통";
            case 2 -> "노후";
            default -> "심각 노후";
        };
    }

    public int agingRepairChanceBonusPercent(int currentDayCount) {
        return agingStage(currentDayCount) * 3;
    }

    public long repairCost(int currentDayCount) {
        int stage = agingStage(currentDayCount);
        if (stage == 0) {
            return repairCost();
        }
        return Math.round(repairCost() * (100.0 + stage * 10.0) / 100.0);
    }

    public boolean applyRemodel(int currentDayCount) {
        boolean upgraded = false;
        if (getRemodelLevel() < 3) {
            this.remodelLevel = getRemodelLevel() + 1;
            this.monthlyRent = remodeledMonthlyRent();
            upgraded = true;
        }
        this.lastRemodelDayCount = currentDayCount;
        return upgraded;
    }

    public long remodeledMonthlyRent() {
        return roundRent(Math.round(monthlyRent * 1.05));
    }

    public static long depositForMarketValue(long marketValue) {
        return roundRent(Math.round(marketValue * 0.15));
    }

    public static long roundRent(long raw) {
        if (raw <= 0L) {
            return 0L;
        }
        long unit = raw >= 1_000_000L ? 10_000L : 1_000L;
        return Math.round(raw / (double) unit) * unit;
    }

    public String getReconstructionStage() {
        return reconstructionStage;
    }

    public int getReconstructionValueBonusPercent() {
        return reconstructionValueBonusPercent == null ? 0 : reconstructionValueBonusPercent;
    }

    public int getReconstructionRentBonusPercent() {
        return reconstructionRentBonusPercent == null ? 0 : reconstructionRentBonusPercent;
    }

    public Integer getReconstructionNextEventDay() {
        return reconstructionNextEventDay;
    }

    public boolean isReconstructionActive() {
        return "COMMITTEE".equals(reconstructionStage)
                || "BUILDER_WON".equals(reconstructionStage)
                || "SAFETY_HOLD".equals(reconstructionStage);
    }

    public boolean hasReconstructionHistory() {
        return reconstructionStage != null && !reconstructionStage.isBlank();
    }

    public int reconstructionDaysUntilNext(int currentDayCount) {
        if (!isReconstructionActive() || reconstructionNextEventDay == null) {
            return 0;
        }
        return Math.max(0, reconstructionNextEventDay - currentDayCount);
    }

    public void updateReconstruction(String stage, int valueDeltaPercent, int rentBonusPercent, Integer nextEventDay) {
        this.reconstructionStage = stage;
        int nextVal = getReconstructionValueBonusPercent() + valueDeltaPercent;
        this.reconstructionValueBonusPercent = Math.max(-50, Math.min(80, nextVal));
        if (rentBonusPercent > 0) {
            this.reconstructionRentBonusPercent = rentBonusPercent;
        }
        this.reconstructionNextEventDay = nextEventDay;
    }

    public String reconstructionBadgeLabel() {
        if (reconstructionStage == null || reconstructionStage.isBlank()) {
            return "";
        }
        int val = getReconstructionValueBonusPercent();
        String pct = (val >= 0 ? "+" : "") + val + "%";
        return switch (reconstructionStage) {
            case "COMMITTEE" -> "재개발 추진위 (" + pct + ")";
            case "BUILDER_WON" -> "건설사 수주 (" + pct + ")";
            case "SAFETY_HOLD" -> "안전진단 보류 (" + pct + ")";
            case "APPROVED" -> "재개발 확정 (" + pct + ")";
            case "CANCELLED" -> "재개발 백지화 (" + pct + ")";
            default -> "";
        };
    }

    public String getSpecializedBusinessType() {
        return specializedBusinessType;
    }

    public SpecializedBusinessType specializedBusiness() {
        return SpecializedBusinessType.fromKey(specializedBusinessType);
    }

    public boolean isSpecializedBusiness() {
        return specializedBusiness() != null;
    }

    public Integer getSpecializedStartedDay() {
        return specializedStartedDay;
    }

    /**
     * 일반 공실/일반 세입자 건물을 특화 운영사업 건물로 즉시 전환한다.
     * 일반 입주/퇴거/보증금 이벤트와 충돌하지 않도록 occupied=false로 정리하고
     * 전용 isSpecializedBusiness() 상태로 수익·노후화만 독립 처리한다.
     */
    public void convertToSpecializedBusiness(SpecializedBusinessType type, int elapsedDays) {
        if (type == null) {
            throw new IllegalArgumentException("특화 운영사업 유형이 올바르지 않습니다.");
        }
        this.specializedBusinessType = type.name();
        this.specializedStartedDay = elapsedDays;
        this.occupied = false;
        this.depositMode = false;
        this.heldDepositAmount = 0L;
        this.moveOutNoticeDaysLeft = null;
        this.tenantMoveInDayCount = null;
        this.rentAdjustmentPercent = 0;
        this.tenantContractRentPercent = 0;
    }

    /** 특화 운영사업을 종료하고 일반 임대(공실) 상태로 복귀한다. */
    public void revertToGeneralLease() {
        this.specializedBusinessType = null;
        this.specializedStartedDay = null;
        this.occupied = false;
    }
}
