package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Objects;

/** 플레이어가 설립한 비상장 법인의 자금과 소유구조를 저장한다. */
@Entity
@Table(name = "player_company", uniqueConstraints =
        @UniqueConstraint(name = "uk_player_company_player", columnNames = "player_id"))
public class PlayerCompany {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 20)
    private String companyName;

    @Column(nullable = false, length = 20)
    private String serviceName;

    @Column(nullable = false, length = 20)
    private String industry;

    private long paidInCapital;
    private long corporateCash;
    private long issuedShares;
    private long playerShares;
    private boolean secretaryTrainingCompleted;
    private int establishedElapsedDay;

    @Enumerated(EnumType.STRING)
    private CompanyTutorialStage tutorialStage;
    @Enumerated(EnumType.STRING)
    private CompanyGrowthStage growthStage;
    private Integer prototypeBenchmark;
    private String cloudPlan;
    private Integer commercializationMonthsCompleted;
    private Long commercializationAccumulatedCost;
    private Boolean commercializationFundingPaused;
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(40)")
    private CompanyLaunchDirection launchDirection;
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(40)")
    private CompanyPrototypeResponse prototypeResponse;
    private Boolean commercializationExtended;
    private Integer productCompleteness;
    private Integer productStability;
    private Integer productSecurity;
    private Integer computeEfficiency;
    private Integer technicalDebt;
    private Double technicalDebtBudgetRemainder;
    @Enumerated(EnumType.STRING)
    private CompanyDevelopmentBudgetPolicy developmentBudgetPolicy;
    @Enumerated(EnumType.STRING)
    private CompanyMarketingBudgetPolicy marketingBudgetPolicy;
    private Double marketingEffect;
    private Double brandScore;
    private Long paidUsers;
    private Long monthlyRecurringRevenue;
    private Boolean operationsSuspended;
    private Long unpaidSettlementAmount;
    private Long unpaidOperatingAmount;
    private Long unpaidBondInterestAmount;
    private Long unpaidBondPrincipalAmount;
    private Integer activeMajorWorkCount;
    private Long totalMarketUsers;
    private Double marketShare;
    private Integer marketMonthsProcessed;
    private Long normalSubscribers;
    private Long proSubscribers;
    private Long maxSubscribers;
    private String pendingCloudPlan;
    private Long reserveComputeCapacity;
    private Long reserveComputeCost;
    private Integer reserveComputeExpiresDay;
    @Enumerated(EnumType.STRING)
    private CompanyOrganizationSystem organizationSystem;
    @Enumerated(EnumType.STRING)
    private CompanyOrganizationSystem pendingOrganizationSystem;
    private Integer organizationUpgradeMonthsRemaining;
    private Long organizationUpgradeRemainingCost;
    private Integer organizationUpgradeHrWorkRemaining;
    private Integer organizationUpgradeHrAllocation;
    private Integer organizationUpgradeStrategyWorkRemaining;
    private Integer organizationUpgradeStrategyAllocation;
    private Boolean automaticHiringEnabled;
    private Integer growthStagePromotedMarketMonth;
    private Double generalSalaryTransitionFromMultiplier;
    /** 아직 플레이어에게 보여 주지 않은 승급 단계. */
    @Enumerated(EnumType.STRING)
    private CompanyGrowthStage unseenPromotionStage;
    /** 아직 플레이어에게 보여 주지 않은 사옥 완공. "HQ:3,TOKYO:1"처럼 완공된 순서대로 적는다. */
    private String unseenOpenings;
    private String pricingStrategy;
    private Integer modelGeneration;
    private Integer seriesFundingRound;
    private String earningsGuidance;
    private Integer globalBranchCount;
    private String strategicPositioning;
    @Embedded
    private CompanyRivalRecord rivalRecord;
    private String agmSubmittedAgenda;
    private String activeAgmMandate;
    private Integer incidentFreeStreak;
    @Column(length = 1000)
    private String lastBoardDigest;
    @Column(length = 1000)
    private String lastDelegationResult;
    private Integer lastCrossDeptMediationMonth;
    @Column(length = 40)
    private String lastMediationChoice;
    private Integer lastPressInterviewMonth;
    /** 플레이어가 고른 다음 고객사. 제안이 오면 비운다. */
    @Column(length = 40)
    private String targetClientKey;
    /** 비서에게 축하를 전할 수 있는 회사의 큰 순간. 이 기록이 생기기 전에 지나간 일은 null. */
    private Integer launchedElapsedDay;
    private Integer listedElapsedDay;
    private Integer headquartersMovedElapsedDay;
    /** 신기록 순간(월매출 최고 기록, 유료 이용자 100만·1,000만 돌파). 기존 세이브는 null 허용. */
    private Long celebratedPeakRevenue;
    private Integer celebratedPeakRevenueMonth;
    private Integer celebratedUserTier;
    @Column(length = 120)
    private String latestRecordEvent;
    /** 비서에게 맡기기 "먼저 부탁하기"로 지정한 부서(1회성). 기존 세이브는 null 허용. */
    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private CompanyDepartmentType delegationPriorityDepartment;
    /** 치명 장애 발생·해결 무대 이벤트("incident:id:kind:period" / "fixed:id:kind:period"). 기존 세이브는 null. */
    @Column(length = 120)
    private String latestIncidentEvent;
    /** 운영중단·재가동 무대 이벤트("stop:period:unpaid" / "resume:day:paid"). 기존 세이브는 null. */
    @Column(length = 120)
    private String latestOperationEvent;

    protected PlayerCompany() {
    }

    public PlayerCompany(
            Player player,
            String companyName,
            String serviceName,
            long paidInCapital,
            long corporateCash,
            long issuedShares,
            int establishedElapsedDay
    ) {
        this.player = player;
        this.companyName = companyName;
        this.serviceName = serviceName;
        this.industry = "IT";
        this.paidInCapital = paidInCapital;
        this.corporateCash = corporateCash;
        this.issuedShares = issuedShares;
        this.playerShares = issuedShares;
        this.secretaryTrainingCompleted = true;
        this.establishedElapsedDay = establishedElapsedDay;
        this.tutorialStage = CompanyTutorialStage.FOUNDING_HIRE;
        this.growthStage = CompanyGrowthStage.FOUNDED;
        this.prototypeBenchmark = 180;
        this.cloudPlan = "STARTER";
        this.commercializationMonthsCompleted = 0;
        this.commercializationAccumulatedCost = 0L;
        this.commercializationFundingPaused = false;
        this.operationsSuspended = false;
        this.unpaidSettlementAmount = 0L;
        this.unpaidOperatingAmount = 0L;
        this.unpaidBondInterestAmount = 0L;
        this.unpaidBondPrincipalAmount = 0L;
        this.activeMajorWorkCount = 0;
        this.totalMarketUsers = 2_000_000L;
        this.marketShare = 12.0;
        this.marketMonthsProcessed = 0;
        this.normalSubscribers = 240_000L;
        this.proSubscribers = 0L;
        this.maxSubscribers = 0L;
        this.organizationSystem = CompanyOrganizationSystem.MANUAL;
        this.organizationUpgradeMonthsRemaining = 0;
        this.organizationUpgradeRemainingCost = 0L;
        this.organizationUpgradeHrWorkRemaining = 0;
        this.organizationUpgradeHrAllocation = 0;
        this.organizationUpgradeStrategyWorkRemaining = 0;
        this.organizationUpgradeStrategyAllocation = 0;
        this.automaticHiringEnabled = false;
        this.growthStagePromotedMarketMonth = 0;
        this.generalSalaryTransitionFromMultiplier = 1.0;
        this.developmentBudgetPolicy = CompanyDevelopmentBudgetPolicy.STANDARD;
        this.marketingBudgetPolicy = CompanyMarketingBudgetPolicy.STANDARD;
        this.marketingEffect = 40.0;
        this.brandScore = 20.0;
        this.technicalDebtBudgetRemainder = 0.0;
    }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public String getCompanyName() { return companyName; }
    public String getServiceName() { return serviceName; }
    public String getIndustry() { return industry; }
    public long getPaidInCapital() { return paidInCapital; }
    public long getCorporateCash() { return corporateCash; }
    public long getIssuedShares() { return issuedShares; }
    public long getPlayerShares() { return playerShares; }
    public boolean isSecretaryTrainingCompleted() { return secretaryTrainingCompleted; }
    public int getEstablishedElapsedDay() { return establishedElapsedDay; }
    public CompanyTutorialStage getTutorialStage() { return tutorialStage == null ? CompanyTutorialStage.FOUNDING_HIRE : tutorialStage; }
    public CompanyGrowthStage getGrowthStage() { return growthStage == null ? CompanyGrowthStage.FOUNDED : growthStage; }
    public int getPrototypeBenchmark() { return prototypeBenchmark == null ? 180 : prototypeBenchmark; }
    public String getCloudPlan() { return cloudPlan == null ? "STARTER" : cloudPlan; }
    public int getCommercializationMonthsCompleted() { return commercializationMonthsCompleted == null ? 0 : commercializationMonthsCompleted; }
    public long getCommercializationAccumulatedCost() { return commercializationAccumulatedCost == null ? 0 : commercializationAccumulatedCost; }
    public boolean isCommercializationFundingPaused() { return Boolean.TRUE.equals(commercializationFundingPaused); }
    public int getProductCompleteness() { return productCompleteness == null ? 0 : productCompleteness; }
    public int getProductStability() { return productStability == null ? 0 : productStability; }
    public int getProductSecurity() { return productSecurity == null ? 0 : productSecurity; }
    public int getComputeEfficiency() { return computeEfficiency == null ? 0 : computeEfficiency; }
    public int getTechnicalDebt() { return technicalDebt == null ? 0 : technicalDebt; }
    public CompanyDevelopmentBudgetPolicy getDevelopmentBudgetPolicy() {
        return developmentBudgetPolicy == null ? CompanyDevelopmentBudgetPolicy.STANDARD : developmentBudgetPolicy;
    }
    public CompanyMarketingBudgetPolicy getMarketingBudgetPolicy() {
        return marketingBudgetPolicy == null ? CompanyMarketingBudgetPolicy.STANDARD : marketingBudgetPolicy;
    }
    public double getMarketingEffect() { return marketingEffect == null ? 40.0 : marketingEffect; }
    public double getBrandScore() { return brandScore == null ? 20.0 : brandScore; }
    public long getPaidUsers() { return paidUsers == null ? 0 : paidUsers; }
    public long getMonthlyRecurringRevenue() { return monthlyRecurringRevenue == null ? 0 : monthlyRecurringRevenue; }
    public boolean isOperationsSuspended() { return Boolean.TRUE.equals(operationsSuspended); }
    public long getUnpaidSettlementAmount() { return unpaidSettlementAmount == null ? 0 : unpaidSettlementAmount; }
    public long getUnpaidOperatingAmount() {
        if (unpaidOperatingAmount == null && unpaidBondInterestAmount == null && unpaidBondPrincipalAmount == null) {
            return getUnpaidSettlementAmount();
        }
        return unpaidOperatingAmount == null ? 0 : unpaidOperatingAmount;
    }
    public long getUnpaidBondInterestAmount() {
        return unpaidBondInterestAmount == null ? 0 : unpaidBondInterestAmount;
    }
    public long getUnpaidBondPrincipalAmount() {
        return unpaidBondPrincipalAmount == null ? 0 : unpaidBondPrincipalAmount;
    }
    public int getActiveMajorWorkCount() { return activeMajorWorkCount == null ? 0 : activeMajorWorkCount; }
    public long getTotalMarketUsers() { return totalMarketUsers == null ? 2_000_000L : totalMarketUsers; }
    public double getMarketShare() { return marketShare == null ? 12.0 : marketShare; }
    public int getMarketMonthsProcessed() { return marketMonthsProcessed == null ? 0 : marketMonthsProcessed; }
    public long getNormalSubscribers() { return normalSubscribers == null ? getPaidUsers() : normalSubscribers; }
    public long getProSubscribers() { return proSubscribers == null ? 0 : proSubscribers; }
    public long getMaxSubscribers() { return maxSubscribers == null ? 0 : maxSubscribers; }
    public String getPendingCloudPlan() { return pendingCloudPlan; }
    public long getReserveComputeCost() { return reserveComputeCost == null ? 0L : reserveComputeCost; }
    public int getReserveComputeExpiresDay() { return reserveComputeExpiresDay == null ? 0 : reserveComputeExpiresDay; }
    public CompanyOrganizationSystem getOrganizationSystem() {
        return organizationSystem == null ? CompanyOrganizationSystem.MANUAL : organizationSystem;
    }
    public CompanyOrganizationSystem getPendingOrganizationSystem() { return pendingOrganizationSystem; }
    public int getOrganizationUpgradeMonthsRemaining() {
        return organizationUpgradeMonthsRemaining == null ? 0 : organizationUpgradeMonthsRemaining;
    }
    public long getOrganizationUpgradeRemainingCost() {
        return organizationUpgradeRemainingCost == null ? 0L : organizationUpgradeRemainingCost;
    }
    public int getOrganizationUpgradeHrWorkRemaining() {
        return organizationUpgradeHrWorkRemaining == null ? 0 : organizationUpgradeHrWorkRemaining;
    }
    public int getOrganizationUpgradeHrAllocation() {
        return organizationUpgradeHrAllocation == null ? 0 : organizationUpgradeHrAllocation;
    }
    public int getOrganizationUpgradeStrategyWorkRemaining() {
        return organizationUpgradeStrategyWorkRemaining == null ? 0 : organizationUpgradeStrategyWorkRemaining;
    }
    public int getOrganizationUpgradeStrategyAllocation() {
        return organizationUpgradeStrategyAllocation == null ? 0 : organizationUpgradeStrategyAllocation;
    }
    public boolean isAutomaticHiringEnabled() { return Boolean.TRUE.equals(automaticHiringEnabled); }

    public long getActiveReserveComputeCapacity(int elapsedDay) {
        if (reserveComputeCapacity == null || reserveComputeExpiresDay == null
                || elapsedDay >= reserveComputeExpiresDay) {
            return 0L;
        }
        return reserveComputeCapacity;
    }

    public int getReserveComputeRemainingDays(int elapsedDay) {
        return getActiveReserveComputeCapacity(elapsedDay) == 0
                ? 0
                : Math.max(0, getReserveComputeExpiresDay() - elapsedDay);
    }

    public CompanyCloudPlan getCloudPlanType() {
        try {
            return CompanyCloudPlan.valueOf(getCloudPlan());
        } catch (IllegalArgumentException exception) {
            return CompanyCloudPlan.STARTER;
        }
    }

    public CompanyCloudPlan getPendingCloudPlanType() {
        if (pendingCloudPlan == null || pendingCloudPlan.isBlank()) {
            return null;
        }
        try {
            return CompanyCloudPlan.valueOf(pendingCloudPlan);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public double getPlayerOwnershipPercent() {
        return issuedShares == 0 ? 0.0 : playerShares * 100.0 / issuedShares;
    }

    /**
     * 성장단계는 장기 달성 보상이므로 후보 단계가 현재 단계보다 높을 때만 변경한다.
     * 최근 실적이 나빠져도 이미 개방한 기능과 조직 한도가 다시 잠기지 않는다.
     */
    public boolean promoteGrowthStage(CompanyGrowthStage candidate) {
        if (candidate == null || candidate.ordinal() <= getGrowthStage().ordinal()) {
            return false;
        }
        generalSalaryTransitionFromMultiplier = generalSalaryStageMultiplier();
        growthStagePromotedMarketMonth = getMarketMonthsProcessed();
        growthStage = candidate;
        unseenPromotionStage = candidate;
        return true;
    }

    public String getTargetClientKey() { return targetClientKey; }
    public void chooseTargetClient(String clientKey) { targetClientKey = clientKey; }
    public CompanyGrowthStage getUnseenPromotionStage() { return unseenPromotionStage; }

    public void markPromotionSeen() { unseenPromotionStage = null; }

    public Integer getLaunchedElapsedDay() { return launchedElapsedDay; }

    public void recordLaunch(int day) { launchedElapsedDay = day; }

    public Integer getListedElapsedDay() { return listedElapsedDay; }

    public void recordListing(int day) { listedElapsedDay = day; }

    public Integer getHeadquartersMovedElapsedDay() { return headquartersMovedElapsedDay; }

    public void recordHeadquartersMove(int day) { headquartersMovedElapsedDay = day; }

    public Long getCelebratedPeakRevenue() { return celebratedPeakRevenue; }
    public Integer getCelebratedPeakRevenueMonth() { return celebratedPeakRevenueMonth; }
    public Integer getCelebratedUserTier() { return celebratedUserTier; }
    public String getLatestRecordEvent() { return latestRecordEvent; }

    public void updateCelebratedPeakRevenue(long revenue, int monthIndex) {
        this.celebratedPeakRevenue = Math.max(0L, revenue);
        this.celebratedPeakRevenueMonth = monthIndex;
    }

    public void updateCelebratedUserTier(int tier) {
        this.celebratedUserTier = Math.max(0, tier);
    }

    public void updateLatestRecordEvent(String encoded) {
        this.latestRecordEvent = encoded;
    }

    public CompanyDepartmentType getDelegationPriorityDepartment() {
        return delegationPriorityDepartment;
    }

    public void updateDelegationPriorityDepartment(CompanyDepartmentType type) {
        this.delegationPriorityDepartment = type;
    }

    public void clearDelegationPriorityDepartment() {
        this.delegationPriorityDepartment = null;
    }

    public void recordOpening(String site, int level) {
        String opening = site + ":" + level;
        unseenOpenings = unseenOpenings == null ? opening : unseenOpenings + "," + opening;
    }

    /** 가장 먼저 완공됐지만 아직 보여 주지 않은 사옥. 없으면 null. */
    public String firstUnseenOpening() {
        return unseenOpenings == null ? null : unseenOpenings.split(",", 2)[0];
    }

    public boolean markOpeningSeen(String opening) {
        if (!Objects.equals(firstUnseenOpening(), opening)) {
            return false;
        }
        String[] rest = unseenOpenings.split(",", 2);
        unseenOpenings = rest.length > 1 ? rest[1] : null;
        return true;
    }

    /** 최근 12번의 정산 안에 승급했는지. 설립 자체는 승급이 아니다. */
    public boolean wasPromotedWithinYear() {
        return getGrowthStage() != CompanyGrowthStage.FOUNDED && growthStagePromotedMarketMonth != null
                && getMarketMonthsProcessed() - growthStagePromotedMarketMonth < 12;
    }

    /**
     * 성장단계가 오를 때 일반직원 급여가 즉시 뛰지 않도록 12개월에 걸쳐 새 기준으로 이동한다.
     * 기존 저장 데이터에는 전환 시작값이 없으므로 현재 단계 기준을 즉시 적용한다.
     */
    public double generalSalaryStageMultiplier() {
        double target = getGrowthStage().getGeneralSalaryMultiplier();
        if (growthStagePromotedMarketMonth == null || generalSalaryTransitionFromMultiplier == null) {
            return target;
        }
        double progress = Math.max(0.0, Math.min(
                1.0, (getMarketMonthsProcessed() - growthStagePromotedMarketMonth) / 12.0));
        return generalSalaryTransitionFromMultiplier
                + (target - generalSalaryTransitionFromMultiplier) * progress;
    }

    public boolean spendCorporateCash(long amount) {
        if (amount < 0 || corporateCash < amount) {
            return false;
        }
        corporateCash -= amount;
        return true;
    }

    public void addCorporateCash(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("법인 입금액은 음수일 수 없습니다");
        }
        corporateCash = Math.addExact(corporateCash, amount);
    }

    public void contributeCapital(long amount, long newPlayerShares) {
        if (newPlayerShares < 0) {
            throw new IllegalArgumentException("신규 플레이어 주식 수는 음수일 수 없습니다.");
        }
        addCorporateCash(amount);
        paidInCapital = Math.addExact(paidInCapital, amount);
        issuedShares = Math.addExact(issuedShares, newPlayerShares);
        playerShares = Math.addExact(playerShares, newPlayerShares);
    }

    public void issueExternalShares(long shares) {
        if (shares <= 0) {
            throw new IllegalArgumentException("발행 주식 수는 1주 이상이어야 합니다.");
        }
        issuedShares = Math.addExact(issuedShares, shares);
    }

    public void cancelMarketShares(long shares) {
        if (shares <= 0 || shares >= issuedShares || issuedShares - shares < playerShares) {
            throw new IllegalArgumentException("소각할 시장 유통 주식 수가 유효하지 않습니다.");
        }
        issuedShares -= shares;
    }

    public void sellPlayerShares(long shares) {
        if (shares <= 0 || shares > playerShares) {
            throw new IllegalArgumentException("매각할 창업자 주식 수가 유효하지 않습니다.");
        }
        playerShares -= shares;
    }

    public void completeFoundingHire() {
        if (getTutorialStage() != CompanyTutorialStage.FOUNDING_HIRE) {
            throw new IllegalStateException("창업팀 채용 단계가 아닙니다");
        }
        tutorialStage = CompanyTutorialStage.READY_TO_DEVELOP;
    }

    public void startCommercialization() {
        if (getTutorialStage() != CompanyTutorialStage.READY_TO_DEVELOP) {
            throw new IllegalStateException("상용화 개발을 시작할 수 없는 단계입니다");
        }
        tutorialStage = CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS;
        commercializationFundingPaused = false;
    }

    public boolean advanceCommercializationMonth(long monthlyCost) {
        if (getTutorialStage() != CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS) {
            return false;
        }
        if (!spendCorporateCash(monthlyCost)) {
            commercializationFundingPaused = true;
            return false;
        }
        commercializationFundingPaused = false;
        commercializationAccumulatedCost = Math.addExact(getCommercializationAccumulatedCost(), monthlyCost);
        commercializationMonthsCompleted = getCommercializationMonthsCompleted() + 1;
        if (getCommercializationMonthsCompleted() >= getCommercializationMonthsRequired()) {
            tutorialStage = CompanyTutorialStage.LAUNCH_REVIEW;
            return true;
        }
        return false;
    }

    public CompanyLaunchDirection getLaunchDirection() { return launchDirection; }
    public CompanyPrototypeResponse getPrototypeResponse() { return prototypeResponse; }
    public boolean isCommercializationExtended() { return Boolean.TRUE.equals(commercializationExtended); }
    public int getCommercializationMonthsRequired() { return isCommercializationExtended() ? 5 : 4; }

    public void chooseLaunchDirection(CompanyLaunchDirection direction) {
        if (getTutorialStage() != CompanyTutorialStage.READY_TO_DEVELOP) {
            throw new IllegalStateException("개발 방향을 고를 수 있는 단계가 아닙니다");
        }
        launchDirection = Objects.requireNonNull(direction);
    }

    /** 시제품 시험에 답할 수 있는지. 2개월을 마친 뒤부터 개발이 끝날 때까지 열린다. */
    public boolean isPrototypeTestOpen() {
        return getTutorialStage() == CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS
                && launchDirection != null && prototypeResponse == null
                && getCommercializationMonthsCompleted() >= 2 && !isCommercializationExtended();
    }

    public void answerPrototypeTest(CompanyPrototypeResponse response) {
        if (!isPrototypeTestOpen()) {
            throw new IllegalStateException("시제품 시험에 답할 수 있는 단계가 아닙니다");
        }
        prototypeResponse = Objects.requireNonNull(response);
    }

    public boolean canExtendCommercialization() {
        return getTutorialStage() == CompanyTutorialStage.LAUNCH_REVIEW && !isCommercializationExtended();
    }

    /** 출시를 미루고 한 달 더 개발한다. 한 번만 할 수 있다. */
    public void extendCommercialization() {
        if (!canExtendCommercialization()) {
            throw new IllegalStateException("더 다듬을 수 있는 단계가 아닙니다");
        }
        commercializationExtended = true;
        tutorialStage = CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS;
    }

    /** 지금까지 고른 내용대로 출시했을 때의 수치. */
    public CompanyLaunchProduct getLaunchProduct() {
        CompanyLaunchProduct product = CompanyLaunchProduct.BASE;
        if (launchDirection != null) {
            product = product.plus(launchDirection.getEffect());
            if (prototypeResponse != null) {
                product = product.plus(launchDirection.effectOf(prototypeResponse));
            }
        }
        return isCommercializationExtended() ? product.plus(CompanyLaunchProduct.POLISH) : product;
    }

    /** 지금까지 만들어진 만큼의 수치. 180점 시제품에서 시작해 4개월 동안 목표에 다가간다. */
    public CompanyLaunchProduct getDevelopedProduct() {
        CompanyLaunchProduct target = getLaunchProduct();
        if (getTutorialStage() == CompanyTutorialStage.LAUNCH_REVIEW) {
            return target;
        }
        if (isCommercializationExtended()) {
            return new CompanyLaunchProduct(
                    target.benchmark() - CompanyLaunchProduct.POLISH.benchmark(),
                    target.completeness() - CompanyLaunchProduct.POLISH.completeness(),
                    target.stability() - CompanyLaunchProduct.POLISH.stability(),
                    target.security(), target.efficiency(),
                    target.technicalDebt() - CompanyLaunchProduct.POLISH.technicalDebt());
        }
        int months = getCommercializationMonthsCompleted();
        return new CompanyLaunchProduct(
                180 + (target.benchmark() - 180) * months / 4, target.completeness() * months / 4,
                target.stability() * months / 4, target.security() * months / 4,
                target.efficiency() * months / 4, target.technicalDebt() * months / 4);
    }

    /** 출시 방식에 따라 첫 이용자와 알려진 정도가 달라진다. 출시 직후에만 부른다. */
    public void applyLaunchEvent(CompanyLaunchEvent event) {
        if (getTutorialStage() != CompanyTutorialStage.LAUNCHED || marketMonthsProcessed != 0) {
            throw new IllegalStateException("출시 직후가 아닙니다");
        }
        brandScore = clamp(brandScore + event.getBrandDelta(), 0.0, 100.0);
        marketingEffect = clamp(marketingEffect + event.getMarketingDelta(), 0.0, 100.0);
        monthlyRecurringRevenue = monthlyRecurringRevenue / paidUsers * event.getFirstUsers();
        paidUsers = event.getFirstUsers();
        normalSubscribers = event.getFirstUsers();
        marketShare = event.getFirstUsers() * 100.0 / totalMarketUsers;
    }

    public void launchFirstProduct() {
        if (getTutorialStage() != CompanyTutorialStage.LAUNCH_REVIEW) {
            throw new IllegalStateException("출시 검토 단계가 아닙니다");
        }
        tutorialStage = CompanyTutorialStage.LAUNCHED;
        CompanyLaunchProduct product = getLaunchProduct();
        prototypeBenchmark = product.benchmark();
        productCompleteness = product.completeness();
        productStability = product.stability();
        productSecurity = product.security();
        computeEfficiency = product.efficiency();
        technicalDebt = product.technicalDebt();
        if (launchDirection != null) {
            changeStrategicPositioning(launchDirection.name());
        }
        technicalDebtBudgetRemainder = 0.0;
        developmentBudgetPolicy = CompanyDevelopmentBudgetPolicy.STANDARD;
        marketingBudgetPolicy = CompanyMarketingBudgetPolicy.STANDARD;
        marketingEffect = 40.0;
        brandScore = 20.0;
        paidUsers = 240_000L;
        monthlyRecurringRevenue = 4_800_000_000L;
        totalMarketUsers = 2_000_000L;
        marketShare = 12.0;
        marketMonthsProcessed = 0;
        normalSubscribers = 240_000L;
        proSubscribers = 0L;
        maxSubscribers = 0L;
    }

    public void recordFirstSettlement() {
        if (getTutorialStage() == CompanyTutorialStage.LAUNCHED) {
            tutorialStage = CompanyTutorialStage.FIRST_SETTLEMENT;
        }
    }

    public boolean completeTutorialAfterQuarterRead() {
        if (getTutorialStage() != CompanyTutorialStage.FIRST_SETTLEMENT) {
            return false;
        }
        tutorialStage = CompanyTutorialStage.COMPLETED;
        return true;
    }

    public void updateMarketResult(long totalUsers, double share, long normal, long pro, long max, long revenue) {
        if (totalUsers < 0 || share < 0 || normal < 0 || pro < 0 || max < 0 || revenue < 0) {
            throw new IllegalArgumentException("시장 계산 결과는 음수일 수 없습니다");
        }
        totalMarketUsers = totalUsers;
        marketShare = share;
        normalSubscribers = normal;
        proSubscribers = pro;
        maxSubscribers = max;
        paidUsers = Math.addExact(Math.addExact(normal, pro), max);
        monthlyRecurringRevenue = revenue;
        marketMonthsProcessed = getMarketMonthsProcessed() + 1;
    }

    /** 완료된 제품 프로젝트의 양수 효과에는 프로젝트 품질 배율을 적용한다. */
    public void applyProductImprovement(CompanyProductImprovementType type, CompanyDevelopmentDirection direction, int quality) {
        double resultMultiplier = 0.75 + Math.max(0, Math.min(100, quality)) / 200.0;
        switch (type) {
            case MODEL_REFINEMENT -> {
                int baseGain = Math.max(15, Math.min(150, (int) Math.round(getPrototypeBenchmark() * 0.08)));
                applyModelDirection(baseGain, -2, 5, direction, resultMultiplier);
            }
            case WORKFLOW_AUTOMATION -> {
                int baseGain = Math.max(3, (int) Math.round((100 - getProductCompleteness()) * 0.15));
                productCompleteness = clamp(getProductCompleteness() + scaledGain(baseGain, resultMultiplier), 0, 100);
                technicalDebt = Math.addExact(getTechnicalDebt(), 4);
            }
            case SERVICE_STABILIZATION -> {
                int stabilityGain = Math.max(2, (int) Math.round((100 - getProductStability()) * 0.12));
                int securityGain = Math.max(2, (int) Math.round((100 - getProductSecurity()) * 0.08));
                productStability = clamp(getProductStability() + scaledGain(stabilityGain, resultMultiplier), 0, 100);
                productSecurity = clamp(getProductSecurity() + scaledGain(securityGain, resultMultiplier), 0, 100);
                technicalDebt = Math.max(0, getTechnicalDebt() - 10);
            }
            case INFERENCE_OPTIMIZATION -> {
                int baseGain = Math.max(3, (int) Math.round((100 - getComputeEfficiency()) * 0.15));
                computeEfficiency = clamp(getComputeEfficiency() + scaledGain(baseGain, resultMultiplier), 0, 100);
                technicalDebt = Math.max(0, getTechnicalDebt() - 3);
            }
            case NEXT_GENERATION_MODEL -> {
                int baseGain = Math.max(60, Math.min(400, (int) Math.round(getPrototypeBenchmark() * 0.22)));
                applyModelDirection(baseGain, -5, 12, direction, resultMultiplier);
                productCompleteness = clamp(getProductCompleteness() + scaledGain(5, resultMultiplier), 0, 100);
                productStability = clamp(getProductStability() - 5, 0, 100);
                modelGeneration = getModelGeneration() + 1;
            }
        }
    }

    /** 발생한 장애의 심각도와 보안사고 여부를 제품 상태에 즉시 반영한다. */
    public void applyServiceIncident(CompanyServiceIncidentSeverity severity, boolean securityIncident) {
        // 새 장애가 발생하면 이전 치명 장애의 해결 장면은 무효다.
        latestIncidentEvent = null;
        int stabilityLoss = switch (severity) {
            case MINOR -> 0;
            case MAJOR -> 2;
            case CRITICAL -> 5;
        };
        int securityLoss = securityIncident ? switch (severity) {
            case MINOR -> 0;
            case MAJOR -> 2;
            case CRITICAL -> 5;
        } : 0;
        int debtIncrease = switch (severity) {
            case MINOR -> 1;
            case MAJOR -> 3;
            case CRITICAL -> 8;
        };
        productStability = clamp(getProductStability() - stabilityLoss, 0, 100);
        productSecurity = clamp(getProductSecurity() - securityLoss, 0, 100);
        technicalDebt = Math.addExact(getTechnicalDebt(), debtIncrease);
    }

    /** 비용을 충분히 투입한 장애 대응이 제품 손상의 일부를 복구한다. */
    public void applyIncidentRecovery(CompanyServiceIncidentSeverity severity) {
        int stabilityRecovery = severity == CompanyServiceIncidentSeverity.CRITICAL ? 4 : 1;
        int securityRecovery = severity == CompanyServiceIncidentSeverity.CRITICAL ? 3 : 1;
        int debtReduction = severity == CompanyServiceIncidentSeverity.CRITICAL ? 6 : 2;
        productStability = clamp(getProductStability() + stabilityRecovery, 0, 100);
        productSecurity = clamp(getProductSecurity() + securityRecovery, 0, 100);
        technicalDebt = Math.max(0, getTechnicalDebt() - debtReduction);
    }

    public void changeBudgetPolicies(
            CompanyDevelopmentBudgetPolicy developmentPolicy,
            CompanyMarketingBudgetPolicy marketingPolicy
    ) {
        if (developmentPolicy == null || marketingPolicy == null) {
            throw new IllegalArgumentException("개발비와 마케팅비 정책을 모두 선택해야 합니다.");
        }
        developmentBudgetPolicy = developmentPolicy;
        marketingBudgetPolicy = marketingPolicy;
    }

    /** 확정 월의 지출 결과를 다음 달 시장효과와 기술부채에 반영한다. */
    public void applyMonthlyBudgetEffects(double campaignStrength, double technicalDebtIncrease) {
        double nextMarketingEffect = getMarketingEffect() * 0.6 + clamp(campaignStrength, 0, 100) * 0.4;
        marketingEffect = clamp(nextMarketingEffect, 0, 100);
        double rawBrandChange = (getMarketingEffect() - 50.0) / 100.0;
        double adjustedBrandChange = rawBrandChange >= 0
                ? rawBrandChange * (100.0 - getBrandScore()) / 100.0
                : rawBrandChange * getBrandScore() / 100.0;
        brandScore = clamp(getBrandScore() + adjustedBrandChange, 0, 100);
        if (technicalDebtIncrease > 0) {
            double accumulated = (technicalDebtBudgetRemainder == null ? 0.0 : technicalDebtBudgetRemainder)
                    + technicalDebtIncrease;
            int wholeDebt = (int) Math.floor(accumulated);
            technicalDebtBudgetRemainder = accumulated - wholeDebt;
            technicalDebt = Math.addExact(getTechnicalDebt(), wholeDebt);
        }
    }

    /** 제품 출시, 계약, 장애처럼 월 예산과 무관한 사건이 브랜드에 주는 영향을 반영한다. */
    public void adjustBrandScore(double change) {
        brandScore = clamp(getBrandScore() + change, 0, 100);
    }

    private void applyModelDirection(int baseBenchmarkGain, int baseEfficiencyChange, int baseDebtChange,
                                     CompanyDevelopmentDirection direction, double resultMultiplier) {
        double benchmarkMultiplier = switch (direction) {
            case PERFORMANCE -> 1.25;
            case EFFICIENCY, STABILITY -> 0.75;
            case BALANCED -> 1.0;
        };
        int benchmarkGain = Math.max(1, (int) Math.round(baseBenchmarkGain * benchmarkMultiplier));
        prototypeBenchmark = Math.addExact(getPrototypeBenchmark(), scaledGain(benchmarkGain, resultMultiplier));
        int efficiencyChange = baseEfficiencyChange;
        int debtChange = baseDebtChange;
        switch (direction) {
            case PERFORMANCE -> {
                efficiencyChange -= 3;
                debtChange += 3;
            }
            case EFFICIENCY -> efficiencyChange += 6;
            case STABILITY -> {
                productStability = clamp(getProductStability() + 4, 0, 100);
                productSecurity = clamp(getProductSecurity() + 2, 0, 100);
                debtChange -= 2;
            }
            case BALANCED -> {
            }
        }
        computeEfficiency = clamp(getComputeEfficiency() + efficiencyChange, 0, 100);
        technicalDebt = Math.max(0, Math.addExact(getTechnicalDebt(), debtChange));
    }

    private int scaledGain(int baseGain, double multiplier) {
        return Math.max(1, (int) Math.round(baseGain * multiplier));
    }

    private int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public void requestCloudPlan(CompanyCloudPlan plan) {
        if (plan == null || plan == getCloudPlanType()) {
            throw new IllegalArgumentException("현재와 다른 클라우드 계약을 선택해야 합니다");
        }
        pendingCloudPlan = plan.name();
    }

    public boolean applyPendingCloudPlan() {
        CompanyCloudPlan pending = getPendingCloudPlanType();
        if (pending == null) {
            return false;
        }
        cloudPlan = pending.name();
        pendingCloudPlan = null;
        return true;
    }

    public void activateReserveComputeCapacity(long capacity, long cost, int expiresDay) {
        if (capacity <= 0 || cost <= 0 || expiresDay <= player.getElapsedDays()) {
            throw new IllegalArgumentException("예비용량 구매 정보가 올바르지 않습니다");
        }
        reserveComputeCapacity = capacity;
        reserveComputeCost = cost;
        reserveComputeExpiresDay = expiresDay;
    }

    public void suspendOperations(long unpaidOperating, long unpaidBondInterest, long unpaidBondPrincipal) {
        if (unpaidOperating < 0 || unpaidBondInterest < 0 || unpaidBondPrincipal < 0) {
            throw new IllegalArgumentException("미지급액은 음수일 수 없습니다.");
        }
        operationsSuspended = true;
        unpaidOperatingAmount = unpaidOperating;
        unpaidBondInterestAmount = unpaidBondInterest;
        unpaidBondPrincipalAmount = unpaidBondPrincipal;
        unpaidSettlementAmount = Math.addExact(
                Math.addExact(unpaidOperating, unpaidBondInterest), unpaidBondPrincipal);
    }

    public void suspendOperations(long unpaidAmount) {
        suspendOperations(Math.max(0, unpaidAmount), 0, 0);
    }

    public boolean resumeOperations(long nextMonthEssentialCost) {
        long required = Math.addExact(getUnpaidSettlementAmount(), nextMonthEssentialCost);
        if (!isOperationsSuspended() || corporateCash < required) {
            return false;
        }
        corporateCash -= getUnpaidSettlementAmount();
        unpaidSettlementAmount = 0L;
        unpaidOperatingAmount = 0L;
        unpaidBondInterestAmount = 0L;
        unpaidBondPrincipalAmount = 0L;
        operationsSuspended = false;
        return true;
    }

    public void startOrganizationUpgrade(
            CompanyOrganizationSystem target,
            long upfrontCost,
            int hrWorkload,
            int hrAllocation,
            int strategyWorkload,
            int strategyAllocation
    ) {
        if (target == null || target != getOrganizationSystem().next()
                || pendingOrganizationSystem != null || upfrontCost < 0
                || hrWorkload <= 0 || hrAllocation <= 0
                || strategyWorkload < 0 || strategyAllocation < 0
                || (strategyWorkload == 0) != (strategyAllocation == 0)
                || !spendCorporateCash(upfrontCost)) {
            throw new IllegalStateException("조직관리 시스템 구축을 시작할 수 없습니다.");
        }
        pendingOrganizationSystem = target;
        organizationUpgradeMonthsRemaining = target.getConstructionMonths();
        organizationUpgradeRemainingCost = target.getConstructionCost() - upfrontCost;
        organizationUpgradeHrWorkRemaining = hrWorkload;
        organizationUpgradeHrAllocation = hrAllocation;
        organizationUpgradeStrategyWorkRemaining = strategyWorkload;
        organizationUpgradeStrategyAllocation = strategyAllocation;
    }

    public void advanceOrganizationUpgrade(long installment, int hrWork, int strategyWork) {
        if (pendingOrganizationSystem == null || getOrganizationUpgradeMonthsRemaining() <= 0
                || installment < 0 || installment > getOrganizationUpgradeRemainingCost()
                || hrWork < 0 || strategyWork < 0
                || !spendCorporateCash(installment)) {
            throw new IllegalStateException("조직관리 시스템 구축비를 지급할 수 없습니다.");
        }
        organizationUpgradeRemainingCost = getOrganizationUpgradeRemainingCost() - installment;
        organizationUpgradeMonthsRemaining = getOrganizationUpgradeMonthsRemaining() - 1;
        organizationUpgradeHrWorkRemaining = Math.max(
                0, getOrganizationUpgradeHrWorkRemaining() - hrWork);
        organizationUpgradeStrategyWorkRemaining = Math.max(
                0, getOrganizationUpgradeStrategyWorkRemaining() - strategyWork);
        if (getOrganizationUpgradeMonthsRemaining() == 0
                && getOrganizationUpgradeRemainingCost() == 0
                && getOrganizationUpgradeHrWorkRemaining() == 0
                && getOrganizationUpgradeStrategyWorkRemaining() == 0) {
            organizationSystem = pendingOrganizationSystem;
            pendingOrganizationSystem = null;
            clearOrganizationUpgradeWork();
        }
    }

    public void advanceDelayedOrganizationUpgrade(int hrWork, int strategyWork) {
        if (pendingOrganizationSystem == null || getOrganizationUpgradeMonthsRemaining() != 0
                || getOrganizationUpgradeRemainingCost() != 0
                || hrWork < 0 || strategyWork < 0) {
            throw new IllegalStateException("조직관리 시스템 지연 작업을 진행할 수 없습니다.");
        }
        organizationUpgradeHrWorkRemaining = Math.max(
                0, getOrganizationUpgradeHrWorkRemaining() - hrWork);
        organizationUpgradeStrategyWorkRemaining = Math.max(
                0, getOrganizationUpgradeStrategyWorkRemaining() - strategyWork);
        if (getOrganizationUpgradeHrWorkRemaining() == 0
                && getOrganizationUpgradeStrategyWorkRemaining() == 0) {
            organizationSystem = pendingOrganizationSystem;
            pendingOrganizationSystem = null;
            clearOrganizationUpgradeWork();
        }
    }

    private void clearOrganizationUpgradeWork() {
        organizationUpgradeHrWorkRemaining = 0;
        organizationUpgradeHrAllocation = 0;
        organizationUpgradeStrategyWorkRemaining = 0;
        organizationUpgradeStrategyAllocation = 0;
    }

    public void toggleAutomaticHiring() {
        if (getOrganizationSystem() == CompanyOrganizationSystem.MANUAL) {
            throw new IllegalStateException("채용·급여 시스템 구축 후 자동채용을 사용할 수 있습니다.");
        }
        automaticHiringEnabled = !isAutomaticHiringEnabled();
    }

    public void reserveMajorWork(int companySlotLimit) {
        if (getActiveMajorWorkCount() >= companySlotLimit) {
            throw new IllegalStateException("회사 전체 슬롯이 부족합니다");
        }
        activeMajorWorkCount = getActiveMajorWorkCount() + 1;
    }

    public void releaseMajorWork() {
        if (getActiveMajorWorkCount() <= 0) {
            throw new IllegalStateException("해제할 회사 주요 업무가 없습니다");
        }
        activeMajorWorkCount = getActiveMajorWorkCount() - 1;
    }

    /** CEO 경영 딜레마 결재 결과를 실제 회사 지표에 반영한다. */
    public void applyDilemmaOutcome(
            int benchmarkDelta,
            int stabilityDelta,
            int securityDelta,
            int completenessDelta,
            int efficiencyDelta,
            int techDebtDelta,
            double brandDelta,
            double marketingDelta
    ) {
        if (benchmarkDelta != 0) {
            prototypeBenchmark = Math.max(10, Math.addExact(getPrototypeBenchmark(), benchmarkDelta));
        }
        if (stabilityDelta != 0) {
            productStability = clamp(getProductStability() + stabilityDelta, 0, 100);
        }
        if (securityDelta != 0) {
            productSecurity = clamp(getProductSecurity() + securityDelta, 0, 100);
        }
        if (completenessDelta != 0) {
            productCompleteness = clamp(getProductCompleteness() + completenessDelta, 0, 100);
        }
        if (efficiencyDelta != 0) {
            computeEfficiency = clamp(getComputeEfficiency() + efficiencyDelta, 0, 100);
        }
        if (techDebtDelta != 0) {
            technicalDebt = Math.max(0, Math.addExact(getTechnicalDebt(), techDebtDelta));
        }
        if (brandDelta != 0.0) {
            brandScore = clamp(getBrandScore() + brandDelta, 0.0, 100.0);
        }
        if (marketingDelta != 0.0) {
            marketingEffect = clamp(getMarketingEffect() + marketingDelta, 0.0, 100.0);
        }
    }

    public String getPricingStrategy() {
        return pricingStrategy == null || pricingStrategy.isBlank() ? "BALANCED" : pricingStrategy;
    }

    public void changePricingStrategy(String strategy) {
        if (!"AGGRESSIVE_GROWTH".equals(strategy)
                && !"BALANCED".equals(strategy)
                && !"PREMIUM_MARGIN".equals(strategy)) {
            throw new IllegalArgumentException("지원하지 않는 요금제 가격 전략입니다.");
        }
        this.pricingStrategy = strategy;
    }

    public String getPricingStrategyLabel() {
        return switch (getPricingStrategy()) {
            case "AGGRESSIVE_GROWTH" -> "저가 점유율 공략 (단가 -8% · 시장성장 +18%)";
            case "PREMIUM_MARGIN" -> "프리미엄 고마진 (단가 +14% · 가격 매력 -15%)";
            default -> "표준 균형 (기본 단가)";
        };
    }

    public int getModelGeneration() {
        return modelGeneration == null || modelGeneration < 1 ? 1 : modelGeneration;
    }

    public String getModelVersionLabel() {
        return serviceName + " v" + getModelGeneration() + ".0";
    }

    public int getSeriesFundingRound() {
        return seriesFundingRound == null || seriesFundingRound < 0 ? 0 : seriesFundingRound;
    }

    public void advanceSeriesFundingRound() {
        this.seriesFundingRound = getSeriesFundingRound() + 1;
    }

    public String getEarningsGuidance() {
        return earningsGuidance == null || earningsGuidance.isBlank() ? "BALANCED" : earningsGuidance;
    }

    public void changeEarningsGuidance(String guidance) {
        if (!"CONSERVATIVE".equals(guidance)
                && !"BALANCED".equals(guidance)
                && !"AGGRESSIVE".equals(guidance)) {
            throw new IllegalArgumentException("지원하지 않는 어닝콜 가이던스입니다.");
        }
        this.earningsGuidance = guidance;
    }

    public String getEarningsGuidanceLabel() {
        return switch (getEarningsGuidance()) {
            case "CONSERVATIVE" -> "보수적 안정 기조 (목표 +0% · 서프라이즈 유리)";
            case "AGGRESSIVE" -> "공격적 성장 전망 (목표 +15% · 달성 시 큰 호재)";
            default -> "균형 성장 가이던스 (목표 +5% · 표준 반응)";
        };
    }

    /**
     * 출시 6개월차 이후 장기 운영 유지보수(계단식 상위 구간 소프트 디케이 + 완만한 기술부채 자연 축적).
     * 핵심 임계 바닥값(안정성 75 / 보안성 70 / 완성도 70 / 연산효율 70) 아래로는 절대 내려가지 않으며,
     * 이번 달 관련 부서 고유업무로 유지보수 쉴드를 확보한 지표는 자연 감소가 면제된다.
     */
    public void applyMonthlyMaintenanceDecay() {
        applyMonthlyMaintenanceDecay(java.util.Set.of());
    }

    public void applyMonthlyMaintenanceDecay(java.util.Set<String> shieldedMetrics) {
        java.util.Set<String> shields = shieldedMetrics == null ? java.util.Set.of() : shieldedMetrics;
        if (!shields.contains("stability") && productStability > 75) {
            int drop = productStability >= 93 ? 3 : (productStability >= 85 ? 2 : 1);
            productStability = Math.max(75, productStability - drop);
        }
        if (!shields.contains("security") && productSecurity > 70) {
            int drop = productSecurity >= 93 ? 3 : (productSecurity >= 85 ? 2 : 1);
            productSecurity = Math.max(70, productSecurity - drop);
        }
        if (!shields.contains("completeness") && productCompleteness > 70) {
            int drop = productCompleteness >= 93 ? 3 : (productCompleteness >= 85 ? 2 : 1);
            productCompleteness = Math.max(70, productCompleteness - drop);
        }
        if (!shields.contains("efficiency") && computeEfficiency > 70) {
            int drop = computeEfficiency >= 93 ? 3 : (computeEfficiency >= 85 ? 2 : 1);
            computeEfficiency = Math.max(70, computeEfficiency - drop);
        }
        if (!shields.contains("techDebt") && technicalDebt < 15) {
            technicalDebt = Math.min(15, technicalDebt + 1);
        }
    }

    public int getGlobalBranchCount() {
        return globalBranchCount == null || globalBranchCount < 0 ? 0 : Math.min(4, globalBranchCount);
    }

    public void expandGlobalBranch() {
        if (getGlobalBranchCount() >= 4) {
            throw new IllegalStateException("해외 거점을 모두 개설했습니다.");
        }
        this.globalBranchCount = getGlobalBranchCount() + 1;
    }

    /** SSOT 해외지사 엔티티 개설 수와 호환용 캐시 필드를 동기화한다. */
    public void syncGlobalBranchCount(int operatingCount) {
        this.globalBranchCount = Math.max(0, Math.min(4, operatingCount));
    }

    public String getStrategicPositioning() {
        return strategicPositioning == null || strategicPositioning.isBlank() ? "UNDECIDED" : strategicPositioning;
    }

    public void changeStrategicPositioning(String positioning) {
        if (!"FOUNDATION_MODEL".equals(positioning)
                && !"MASS_PLATFORM".equals(positioning)
                && !"ENTERPRISE_TRUST".equals(positioning)) {
            throw new IllegalArgumentException("지원하지 않는 전략 노선입니다.");
        }
        this.strategicPositioning = positioning;
    }

    public String getStrategicPositioningLabel() {
        return switch (getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> "초격차 파운데이션 모델 (라이벌: 프론티어AI)";
            case "MASS_PLATFORM" -> "대중 구독 플랫폼 (라이벌: 모두AI)";
            case "ENTERPRISE_TRUST" -> "엔터프라이즈 보안·신뢰 (라이벌: 트러스트랩)";
            default -> "전략 노선 미지정 (자유 균형)";
        };
    }

    public CompanyRivalRecord getRivalRecord() {
        if (rivalRecord == null) {
            rivalRecord = new CompanyRivalRecord();
        }
        return rivalRecord;
    }

    public String getRivalCompetitorKey() {
        return switch (getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> "frontier";
            case "MASS_PLATFORM" -> "popular";
            case "ENTERPRISE_TRUST" -> "trust";
            default -> "";
        };
    }

    public String getAgmSubmittedAgenda() {
        return agmSubmittedAgenda == null || agmSubmittedAgenda.isBlank() ? null : agmSubmittedAgenda;
    }

    public void submitAgmAgenda(String agendaKey) {
        if (agendaKey == null || agendaKey.isBlank() || "NONE".equals(agendaKey)) {
            this.agmSubmittedAgenda = null;
            return;
        }
        if (!"CEO_RD_SURGE".equals(agendaKey)
                && !"CEO_SPECIAL_RETURN".equals(agendaKey)
                && !"CEO_GLOBAL_BLITZ".equals(agendaKey)
                && !"CEO_TALENT_ESOP".equals(agendaKey)) {
            throw new IllegalArgumentException("유효하지 않은 대표이사 상정 안건입니다.");
        }
        this.agmSubmittedAgenda = agendaKey;
    }

    public void clearAgmSubmittedAgenda() {
        this.agmSubmittedAgenda = null;
    }

    public String getActiveAgmMandate() {
        return activeAgmMandate == null || activeAgmMandate.isBlank() ? null : activeAgmMandate;
    }

    public void applyAgmMandate(String mandateKey) {
        this.activeAgmMandate = (mandateKey == null || mandateKey.isBlank()) ? null : mandateKey;
    }

    public String getActiveAgmMandateLabel() {
        if (getActiveAgmMandate() == null) {
            return "미지정 (주총 결의 전)";
        }
        return switch (getActiveAgmMandate()) {
            case "CEO_RD_SURGE" -> "이사회 안건: 초격차 AI R&D 집중 투자";
            case "CEO_SPECIAL_RETURN" -> "이사회 안건: 주주친화 특별 환원·자사주";
            case "CEO_GLOBAL_BLITZ" -> "이사회 안건: 글로벌 거점·시장 공격 확장";
            case "CEO_TALENT_ESOP" -> "이사회 안건: 전사 핵심인재 ESOP 결속";
            case "SH_DIVIDEND_FIRST" -> "주주 제안: 고배당·현금흐름 중시 기조";
            case "SH_GOVERNANCE_TRUST" -> "주주 제안: 투명 거버넌스·안정성 우선 기조";
            case "SH_GROWTH_REINVEST" -> "주주 제안: 성장 재투자·점유율 확대 기조";
            default -> "정기 주총 채택 운영 기조";
        };
    }

    public int getIncidentFreeStreak() {
        return incidentFreeStreak == null ? 0 : Math.max(0, incidentFreeStreak);
    }

    public int incrementIncidentFreeStreak() {
        this.incidentFreeStreak = getIncidentFreeStreak() + 1;
        return this.incidentFreeStreak;
    }

    public void resetIncidentFreeStreak() {
        this.incidentFreeStreak = 0;
    }

    public String getLastDelegationResult() {
        return lastDelegationResult;
    }

    public void updateLastDelegationResult(String result) {
        this.lastDelegationResult = result;
    }

    public String getLastBoardDigest() {
        return lastBoardDigest == null ? "" : lastBoardDigest;
    }

    public void updateLastBoardDigest(String digest) {
        if (digest == null) {
            this.lastBoardDigest = "";
            return;
        }
        this.lastBoardDigest = digest.length() > 950 ? digest.substring(0, 950) : digest;
    }

    public boolean canMediateCrossDeptAt(int currentMarketMonth) {
        return lastCrossDeptMediationMonth == null || currentMarketMonth > lastCrossDeptMediationMonth;
    }

    public void recordCrossDeptMediation(int currentMarketMonth) {
        this.lastCrossDeptMediationMonth = currentMarketMonth;
    }

    public void recordCrossDeptMediation(int currentMarketMonth, String choiceKey) {
        this.lastCrossDeptMediationMonth = currentMarketMonth;
        this.lastMediationChoice = choiceKey;
    }

    public String getLastMediationChoice() {
        return lastMediationChoice == null || lastMediationChoice.isBlank() ? null : lastMediationChoice;
    }

    public boolean canAnswerPressInterviewAt(int currentMarketMonth) {
        return lastPressInterviewMonth == null || currentMarketMonth >= lastPressInterviewMonth + 3;
    }

    public void recordPressInterview(int currentMarketMonth) {
        this.lastPressInterviewMonth = currentMarketMonth;
    }

    public String getLatestIncidentEvent() {
        return latestIncidentEvent == null || latestIncidentEvent.isBlank() ? null : latestIncidentEvent;
    }

    public void recordIncidentEvent(String event) {
        this.latestIncidentEvent = (event == null || event.isBlank()) ? null : event;
    }

    public String getLatestOperationEvent() {
        return latestOperationEvent == null || latestOperationEvent.isBlank() ? null : latestOperationEvent;
    }

    public void recordOperationEvent(String event) {
        this.latestOperationEvent = (event == null || event.isBlank()) ? null : event;
    }
}
