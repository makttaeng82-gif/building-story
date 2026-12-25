package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventDefinition;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@Transactional
public class SettlementService {
    /*
     * 하루가 지날 때 발생하는 정산과 월간 이벤트를 담당한다.
     *
     * GameService.tick()이 날짜를 하루 증가시킨 뒤 이 서비스를 호출한다.
     * 월초 월세/월급/대출 상환, 수리 방치 패널티, 부동산 뉴스 예약처럼
     * "시간이 지나면 자동으로 일어나는 일"이 이곳에 모여 있다.
     */
    private static final int RECORD_RETENTION_DAYS = 62;
    private static final int MARKET_NEWS_CHANCE_PERCENT = 15;
    public static final String MARKET_NEWS_RISE = "RISE";
    public static final String MARKET_NEWS_FALL = "FALL";

    private final Random random = new Random();
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final GameEventRepository gameEventRepository;
    private final BuildingCatalog buildingCatalog;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryTenantEventService secretaryTenantEventService;
    private final SecretaryOperationsService secretaryOperationsService;
    private final PropertyManagementService propertyManagementService;
    private final LoanService loanService;
    private final CityMarketIndexService cityMarketIndexService;
    private final CompanyTutorialService companyTutorialService;
    private final CompanySettlementService companySettlementService;
    private final SpecialLeaseService specialLeaseService;
    private final NetWorthService netWorthService;
    private final SpecializedBusinessService specializedBusinessService;
    private final PersonalCreditService personalCreditService;
    private final CompanyAnnualResultService companyAnnualResultService;

    public SettlementService(
            OwnedBuildingRepository ownedBuildingRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            GameEventRepository gameEventRepository,
            BuildingCatalog buildingCatalog,
            ReputationCatalog reputationCatalog,
            SecretaryTenantEventService secretaryTenantEventService,
            SecretaryOperationsService secretaryOperationsService,
            PropertyManagementService propertyManagementService,
            LoanService loanService,
            CityMarketIndexService cityMarketIndexService,
            CompanyTutorialService companyTutorialService,
            CompanySettlementService companySettlementService,
            SpecialLeaseService specialLeaseService,
            NetWorthService netWorthService,
            SpecializedBusinessService specializedBusinessService,
            PersonalCreditService personalCreditService,
            CompanyAnnualResultService companyAnnualResultService
    ) {
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.gameEventRepository = gameEventRepository;
        this.buildingCatalog = buildingCatalog;
        this.reputationCatalog = reputationCatalog;
        this.secretaryTenantEventService = secretaryTenantEventService;
        this.secretaryOperationsService = secretaryOperationsService;
        this.propertyManagementService = propertyManagementService;
        this.loanService = loanService;
        this.cityMarketIndexService = cityMarketIndexService;
        this.companyTutorialService = companyTutorialService;
        this.companySettlementService = companySettlementService;
        this.specialLeaseService = specialLeaseService;
        this.netWorthService = netWorthService;
        this.specializedBusinessService = specializedBusinessService;
        this.personalCreditService = personalCreditService;
        this.companyAnnualResultService = companyAnnualResultService;
    }

    public String runDailySettlement(Player player) {
        return runDailySettlement(player, false);
    }

    public String runDailySettlement(Player player, boolean deferCityEvents) {
        // 랜덤 입주/퇴거/수리 이벤트 날짜는 매달 한 번만 확정한다.
        ensureMonthlyEventSchedule(player);
        String notice = processMoveOutNotices(player);
        notice = appendNotice(notice, processReconstructionEvents(player));
        if (player.getDay() == 1) {
            var portfolio = ownedBuildingRepository.findByPlayerOrderById(player);
            specialLeaseService.scheduleMonthlyOffer(player);
            notice = appendNotice(notice, specialLeaseService.closeEndedLeases(player, portfolio));
            // 월초에는 지난 달 누적 상태를 기록하고, 이번 달 고정 수입/지출을 반영한다.
            cityMarketIndexService.updateMonthlyIndexes(player);
            notice = appendNotice(notice, processRepairNeglect(player));
            notice = appendNotice(notice, companyTutorialService.processMonthly(player));
            notice = appendNotice(notice, companySettlementService.processMonthly(player));
            long paidJobSalary = 0L;
            if (player.isEmployed()) {
                paidJobSalary = JobWorkService.expectedMonthlySalary(player);
                player.addSalaryIncome(paidJobSalary);
                saveRecord(player, RecordType.SALARY_INCOME, "직장 월급", paidJobSalary, 0, null, null);
                player.resetMonthlyJobWork();
            }
            int oldReputation = player.getReputation();
            long[] monthlyRentSummary = {0L, 0L};
            var slotSummary = specializedBusinessService.summarize(portfolio);
            var cityBonuses = secretaryOperationsService.rentBonusesByCity(player);
            portfolio.forEach(building -> building.recordRentPaid(0L));
            portfolio.stream()
                    .filter(b -> b.isOccupied() || b.isSpecializedBusiness())
                    .forEach(building -> {
                        if (!building.isSpecializedBusiness()
                                && !building.hasActiveSpecialLease()
                                && secretaryTenantEventService.isRentWaived(player, building)) {
                            saveRecord(player, RecordType.RENT_INCOME, "월세 감면", 0L, 0, building.getName(), secretaryTenantEventService.statusText(building));
                            return;
                        }
                        boolean special = !building.isSpecializedBusiness() && building.hasActiveSpecialLease();
                        if (special && !building.getSpecialLease().recordPayment()) {
                            int reputationChange = random.nextInt(3) + 2;
                            player.addReputation(reputationChange);
                            monthlyRentSummary[1] += reputationChange;
                            saveRecord(player, RecordType.RENT_INCOME, "특수임대 선지급 적용", 0L,
                                    reputationChange, building.getName(), "계약금 선지급 구간");
                            return;
                        }
                        boolean hasSynergy = slotSummary.hasCitySynergy(building.getCity());
                        long rent = calculateBuildingMonthlyRent(
                                player, building, cityBonuses.getOrDefault(building.getCity(), 0.0), hasSynergy);
                        long operatingCost = EconomyBalanceRules.rentOperatingCost(rent);
                        long netRent = rent - operatingCost;
                        building.recordRentPaid(netRent);
                        player.addMonthlyRentIncome(netRent);
                        monthlyRentSummary[0] += netRent;
                        int reputationChange = random.nextInt(3) + 2;
                        player.addReputation(reputationChange);
                        monthlyRentSummary[1] += reputationChange;
                        String recordTitle = building.isSpecializedBusiness()
                                ? "특화운영(" + building.specializedBusiness().getDisplayName() + ")"
                                : (special ? "특수임대 월세" : "월세");
                        String memo = "운영비 " + String.format("%,d", operatingCost) + "원 차감"
                                + (hasSynergy ? " · 도시 시너지 +10%" : "");
                        saveRecord(player, RecordType.RENT_INCOME, recordTitle, netRent,
                                reputationChange, building.getName(), memo);
                    });
            String leadSecretaryName = secretaryOperationsService.ownedSecretaries(player).stream()
                    .findFirst()
                    .map(s -> switch (s.getSecretaryKey()) {
                        case "secretary-1" -> "설아름";
                        case "secretary-2" -> "설하은";
                        case "secretary-3" -> "이다은";
                        case "secretary-4" -> "한아리";
                        case "secretary-5" -> "김채린";
                        case "secretary-6" -> "신수아";
                        default -> "비서";
                    })
                    .orElse(null);
            String specializedBonusNotice = specializedBusinessService.processMonthlyUniqueEvents(
                    player,
                    portfolio,
                    b -> netRent(calculateBuildingMonthlyRent(
                            player, b, cityBonuses.getOrDefault(b.getCity(), 0.0), slotSummary.hasCitySynergy(b.getCity()))),
                    leadSecretaryName
            );
            notice = appendNotice(notice, specializedBonusNotice);
            if (monthlyRentSummary[0] > 0L || player.isEmployed()) {
                StringBuilder summary = new StringBuilder("월간 정산");
                if (monthlyRentSummary[0] > 0L) {
                    summary.append(" · 월세 +").append(compactKoreanMoney(monthlyRentSummary[0]));
                }
                if (paidJobSalary > 0L) {
                    summary.append(" · 월급 +").append(compactKoreanMoney(paidJobSalary));
                }
                if (monthlyRentSummary[1] > 0L) {
                    summary.append(" · 평판 +").append(monthlyRentSummary[1]);
                }
                notice = appendNotice(notice, summary.toString());
            }
            String secretaryReputationNotice = secretaryOperationsService.processMonthlyReputation(player);
            notice = appendNotice(notice, secretaryReputationNotice);
            reputationCatalog.newlyUnlocked(oldReputation, player.getReputation(), !player.isEmployed()).stream()
                    // 도시의 첫 건물은 CityOpeningService가 도시 개방으로 알린다.
                    .filter(tier -> tier.unlockBuildingSlot() > 1)
                    .findFirst()
                    .ifPresent(tier -> activateUnlockEvent(player, tier));
            var snapshot = netWorthService.snapshot(player, portfolio);
            var creditSnapshot = personalCreditService.evaluate(
                    player, portfolio, loanService.loans(player), snapshot.total(), monthlyRentSummary[0]);
            personalCreditService.syncGradeUpgradeNotification(player, creditSnapshot.grade(), leadSecretaryName);
            String monthLabel = player.getCurrentDateText().replaceAll("\\s*\\d+일$", "");
            player.recordMonthlyNetWorth(monthLabel, snapshot.total());
            player.recordYearStartNetWorthIfMissing(snapshot.total());
            if (player.getMonth() == 1 && player.shouldIssueAnnualReport()) {
                int completedYear = player.getYear() - 1;
                long startNetWorth = player.getYearStartNetWorth() == null ? snapshot.total() : player.getYearStartNetWorth();
                long growthAmount = snapshot.total() - startNetWorth;
                double growthPct = startNetWorth > 0L
                        ? (growthAmount * 100.0) / startNetWorth
                        : (growthAmount > 0L ? 100.0 : 0.0);
                long growthPct10 = Math.round(growthPct * 10.0);
                String grade = annualReportGrade(growthPct, portfolio.size());
                OwnedBuilding topBuilding = null;
                long topRent = 0L;
                for (OwnedBuilding b : portfolio) {
                    long bRent = (b.isOccupied() || b.isSpecializedBusiness())
                            ? calculateBuildingMonthlyRent(player, b, cityBonuses.getOrDefault(b.getCity(), 0.0), slotSummary.hasCitySynergy(b.getCity()))
                            : 0L;
                    if (topBuilding == null || bRent > topRent) {
                        topBuilding = b;
                        topRent = bRent;
                    }
                }
                String topName = topBuilding == null ? "없음" : topBuilding.getName().replace("|", " ").trim();
                CompanyAnnualResult companyResult = companyAnnualResultService.lastYear(player);
                if (companyResult != null && companyResult.promoted()) {
                    String raised = CompanyAnnualResult.raise(grade);
                    companyResult = companyResult.withGradeRaised(!raised.equals(grade));
                    grade = raised;
                }
                String serialized = completedYear + "|" + grade + "|" + snapshot.total() + "|"
                        + growthAmount + "|" + growthPct10 + "|" + portfolio.size() + "|"
                        + monthlyRentSummary[0] + "|" + topName + "|" + topRent
                        + (companyResult == null ? "" : companyResult.serialize());
                player.issueAnnualReport(completedYear, snapshot.total(), serialized);
            }
        }
        if (player.getDay() == 15) {
            secretaryOperationsService.processSalaries(player);
            notice = appendNotice(notice, propertyManagementService.processSalaries(player));
        }
        if (player.getDay() == 20) {
            String loanNotice = loanService.processMaturity(player);
            notice = appendNotice(notice, loanNotice);
        }
        notice = appendNotice(notice, specialLeaseService.offerOnScheduledDay(player,
                building -> calculateBuildingMonthlyRent(
                        player,
                        building,
                        secretaryOperationsService.rentBonusPercent(player, building.getCity()),
                        false)));
        String eventNotice = runMonthlyRandomBuildingEvent(player, deferCityEvents);
        if (!eventNotice.isBlank()) {
            notice = notice.isBlank() ? eventNotice : notice + " · " + eventNotice;
        }
        List<OwnedBuilding> newRepairRequests = player.isRepairEventDay() ? attemptRepairRequest(player) : List.of();
        String managerNotice = propertyManagementService.processAutoRepairs(player);
        notice = appendNotice(notice, managerNotice);
        String secretaryNotice = secretaryOperationsService.processAutoRepairs(
                player, propertyManagementService.managedCities(player));
        notice = appendNotice(notice, secretaryNotice);
        long pendingRepairs = newRepairRequests.stream().filter(OwnedBuilding::isRepairRequested).count();
        if (pendingRepairs > 0) {
            notice = appendNotice(notice, "새 수리 대기 " + pendingRepairs + "건");
        }
        return notice;
    }

    public void clearVacantRepairRequests(Player player) {
        ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(building -> !building.isOccupied() && !building.isSpecializedBusiness())
                .filter(OwnedBuilding::isRepairRequested)
                .forEach(OwnedBuilding::clearRepairRequest);
    }

    @Transactional(readOnly = true)
    public long totalMonthlyRent(Player player) {
        return currentRentEstimate(player).gross();
    }

    @Transactional(readOnly = true)
    public MonthlyRentEstimate currentRentEstimate(Player player) {
        return currentRentEstimate(player, ownedBuildingRepository.findByPlayerOrderById(player));
    }

    @Transactional(readOnly = true)
    public MonthlyRentEstimate currentRentEstimate(Player player, List<OwnedBuilding> buildings) {
        var waived = secretaryTenantEventService.rentWaivedBuildingIds(player);
        var bonuses = secretaryOperationsService.rentBonusesByCity(player);
        var slotSummaryForEstimate = specializedBusinessService.summarize(buildings);
        long gross = 0;
        long operatingCost = 0;
        for (var building : buildings) {
            if (!building.canReceiveNextMonthlyRent() || (!building.isSpecializedBusiness() && waived.contains(building.getId()))) continue;
            long rent = calculateBuildingMonthlyRent(player, building, bonuses.getOrDefault(building.getCity(), 0.0),
                    slotSummaryForEstimate.hasCitySynergy(building.getCity()));
            gross += rent;
            operatingCost += EconomyBalanceRules.rentOperatingCost(rent);
        }
        return new MonthlyRentEstimate(gross, operatingCost);
    }

    public record MonthlyRentEstimate(long gross, long operatingCost) {
        public long net() {
            return gross - operatingCost;
        }
    }

    @Transactional(readOnly = true)
    public long effectiveMonthlyRent(Player player, OwnedBuilding building) {
        if (!building.isSpecializedBusiness() && secretaryTenantEventService.isRentWaived(player, building)) {
            return 0;
        }
        var portfolio = ownedBuildingRepository.findByPlayerOrderById(player);
        boolean hasSynergy = specializedBusinessService.summarize(portfolio).hasCitySynergy(building.getCity());
        return calculateBuildingMonthlyRent(player, building,
                secretaryOperationsService.rentBonusPercent(player, building.getCity()), hasSynergy);
    }

    @Transactional(readOnly = true)
    public long effectiveNetMonthlyIncome(Player player, OwnedBuilding building, List<OwnedBuilding> allBuildings) {
        if (!building.isSpecializedBusiness() && secretaryTenantEventService.isRentWaived(player, building)) {
            return 0L;
        }
        boolean hasSynergy = specializedBusinessService.summarize(allBuildings).hasCitySynergy(building.getCity());
        long gross = calculateBuildingMonthlyRent(player, building,
                secretaryOperationsService.rentBonusPercent(player, building.getCity()), hasSynergy);
        return netRent(gross);
    }

    private long calculateBuildingMonthlyRent(Player player, OwnedBuilding building, double citySecretaryBonus, boolean hasCitySynergy) {
        if (!building.isSpecializedBusiness() && building.hasActiveSpecialLease()) {
            long specialRent = building.getSpecialLease().getMonthlyRent();
            return hasCitySynergy ? applyPercentBonus(specialRent, com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT) : specialRent;
        }
        if (building.isSpecializedBusiness()) {
            // P2-06: building.getMonthlyRent()에 이미 리모델링(+5%/레벨)이 반영되어 있으므로 중복 곱셈 금지.
            long specializedBase = building.specializedBusiness().applyRentMultiplier(building.getMonthlyRent());
            int synergyPct = hasCitySynergy ? com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT : 0;
            return OwnedBuilding.roundRent(applyPercentBonus(specializedBase, citySecretaryBonus + synergyPct));
        }
        boolean depositDiscount = building.isDepositMode() && (building.getHeldDepositAmount() > 0L || !building.isOccupied());
        int buildingBonus = building.longTermRentBonusPercent(player.getElapsedDays())
                + building.getReconstructionRentBonusPercent()
                + (hasCitySynergy ? com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT : 0);
        return calculateBuildingRent(building.getMonthlyRent(), citySecretaryBonus, buildingBonus,
                building.getRentAdjustmentPercent(), depositDiscount);
    }

    private long calculateBuildingRent(long base, double cityBonus, int buildingBonus, int rentAdjustment, boolean depositDiscount) {
        long baseWithBonus = applyPercentBonus(base, cityBonus + buildingBonus);
        if (rentAdjustment == 0 && buildingBonus == 0 && !depositDiscount) return baseWithBonus;
        double adjusted = baseWithBonus * (100.0 + rentAdjustment) / 100.0;
        if (depositDiscount) {
            adjusted *= 0.60;
        }
        return OwnedBuilding.roundRent(Math.round(adjusted));
    }

    @Transactional(readOnly = true)
    public BuildingRentComparison buildingRentComparison(Player player, OwnedBuilding building, long marketValue, long remodelCost) {
        var portfolio = ownedBuildingRepository.findByPlayerOrderById(player);
        boolean hasSynergy = specializedBusinessService.summarize(portfolio).hasCitySynergy(building.getCity());
        int synergyPct = hasSynergy ? com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT : 0;
        double cityBonus = secretaryOperationsService.rentBonusPercent(player, building.getCity());
        int buildingBonus = building.longTermRentBonusPercent(player.getElapsedDays())
                + building.getReconstructionRentBonusPercent()
                + synergyPct;
        int adjustment = building.getRentAdjustmentPercent();
        boolean waived = !building.isSpecializedBusiness() && secretaryTenantEventService.isRentWaived(player, building);
        boolean depositDiscount = building.isDepositMode() && (building.getHeldDepositAmount() > 0L || !building.isOccupied());
        long base = building.getMonthlyRent();
        var byAdjustment = new java.util.LinkedHashMap<Integer, Long>();
        for (int percent = -20; percent <= 20; percent += 5) {
            byAdjustment.put(percent, waived ? 0L
                    : netRent(calculateBuildingRent(base, cityBonus, buildingBonus, percent, depositDiscount)));
        }
        long standard = netRent(calculateBuildingRent(base, cityBonus, buildingBonus, adjustment, false));
        long deposit = netRent(calculateBuildingRent(base, cityBonus, buildingBonus, adjustment, true));
        long current;
        long remodeled;
        if (building.isSpecializedBusiness()) {
            long curGross = OwnedBuilding.roundRent(applyPercentBonus(
                    building.specializedBusiness().applyRentMultiplier(base), cityBonus + synergyPct));
            current = netRent(curGross);
            if (building.getRemodelLevel() >= 3) {
                remodeled = current;
            } else {
                long remGross = OwnedBuilding.roundRent(applyPercentBonus(
                        building.specializedBusiness().applyRentMultiplier(building.remodeledMonthlyRent()), cityBonus + synergyPct));
                remodeled = netRent(remGross);
            }
        } else if (building.hasActiveSpecialLease()) {
            long specialGross = hasSynergy
                    ? applyPercentBonus(building.getSpecialLease().getMonthlyRent(), synergyPct)
                    : building.getSpecialLease().getMonthlyRent();
            current = netRent(specialGross);
            remodeled = current;
        } else {
            current = byAdjustment.get(adjustment);
            remodeled = building.getRemodelLevel() >= 3 || waived ? current
                    : netRent(calculateBuildingRent(building.remodeledMonthlyRent(), cityBonus, buildingBonus, adjustment, depositDiscount));
        }
        long increase = remodeled - current;
        long paybackMonths = increase > 0 ? Math.ceilDiv(remodelCost, increase) : 0;
        return new BuildingRentComparison(byAdjustment, standard, deposit, OwnedBuilding.depositForMarketValue(marketValue),
                current, remodeled, paybackMonths);
    }

    private long netRent(long rent) {
        return rent - EconomyBalanceRules.rentOperatingCost(rent);
    }

    public record BuildingRentComparison(java.util.Map<Integer, Long> byAdjustment, long standardNet, long depositNet,
                                         long nextTenantDeposit, long currentNet, long remodeledNet, long paybackMonths) {}

    @Transactional(readOnly = true)
    public double moveInChancePercent(Player player, String city) {
        return clampPercent(player.getMoveInChancePercent() + secretaryOperationsService.moveInBonusPercent(player, city));
    }

    @Transactional(readOnly = true)
    public double moveOutChancePercent(Player player, String city) {
        return clampPercent(player.getMoveOutChancePercent() - secretaryOperationsService.moveOutReductionPercent(player, city));
    }

    @Transactional(readOnly = true)
    public double repairRequestChancePercent(Player player, String city) {
        return clampPercent(player.getRepairRequestChancePercent() - secretaryOperationsService.repairRequestReductionPercent(player, city));
    }

    private void ensureMonthlyEventSchedule(Player player) {
        if (player.hasEventScheduleForCurrentMonth()) {
            ensureMonthlyMarketNewsSchedule(player);
            return;
        }
        int firstMoveInDay = randomEventDay(player);
        int secondMoveInDay = randomDistinctEventDay(player, firstMoveInDay);
        int firstMoveOutDay = randomEventDay(player);
        int secondMoveOutDay = randomDistinctEventDay(player, firstMoveOutDay);
        int firstRepairDay = randomEventDay(player);
        int secondRepairDay = randomDistinctEventDay(player, firstRepairDay);
        player.scheduleMonthlyRandomEvents(firstMoveInDay, secondMoveInDay, firstMoveOutDay, secondMoveOutDay, firstRepairDay, secondRepairDay);
        ensureMonthlyMarketNewsSchedule(player);
    }

    private void ensureMonthlyMarketNewsSchedule(Player player) {
        if (player.hasMarketNewsScheduleForCurrentMonth()) {
            return;
        }
        if (!rollPercent(MARKET_NEWS_CHANCE_PERCENT)) {
            player.scheduleNoMonthlyMarketNews();
            return;
        }
        String trend = random.nextBoolean() ? MARKET_NEWS_RISE : MARKET_NEWS_FALL;
        String targetCity = pickMarketNewsCity(player);
        player.scheduleMonthlyMarketNews(randomEventDay(player), targetCity, trend);
    }

    private String pickMarketNewsCity(Player player) {
        List<String> unlockedCities = buildingCatalog.cities().stream()
                .filter(city -> reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed()))
                .toList();
        if (unlockedCities.isEmpty()) {
            return player.getCurrentCity();
        }
        return unlockedCities.get(random.nextInt(unlockedCities.size()));
    }

    private int randomEventDay(Player player) {
        return random.nextInt(player.getDaysInCurrentMonth() - 1) + 2;
    }

    private int randomDistinctEventDay(Player player, int usedDay) {
        int day = randomEventDay(player);
        while (day == usedDay) {
            day = randomEventDay(player);
        }
        return day;
    }

    private String runMonthlyRandomBuildingEvent(Player player, boolean deferCityEvents) {
        String notice = "";
        if (player.isMarketNewsEventDay()) {
            notice = activateMarketNews(player, deferCityEvents);
        }
        if (player.isMoveInEventDay()) {
            notice = appendNotice(notice, attemptMoveIn(player));
        }
        if (player.isMoveOutEventDay()) {
            String moveOutNotice = attemptMoveOut(player);
            notice = appendNotice(notice, moveOutNotice);
        }
        return notice;
    }

    private String activateMarketNews(Player player, boolean deferCityEvents) {
        if (activeEvent(player).isPresent()) {
            return "";
        }
        String trend = player.getMarketNewsEventTrend();
        String city = player.getMarketNewsEventCity();
        player.activateMarketNews();
        int appliedShockBps = cityMarketIndexService.recordNewsImpact(player, city, trend);
        String shockPercentText = String.format(java.util.Locale.ROOT, "%+.1f%%", appliedShockBps / 100.0);
        String trendLabel = MARKET_NEWS_RISE.equals(trend) ? "폭등" : "폭락";
        saveRecord(player, RecordType.BUILDING_BUY, "부동산 " + trendLabel + " 뉴스", null, 0, city, "지수 즉시 " + shockPercentText + " · 다음 매물갱신 2회 적용");
        gameEventRepository.save(new GameEvent(
                player,
                "market_news_" + player.getId() + "_" + player.getElapsedDays() + "_" + trend,
                city + " 부동산 " + trendLabel + " 속보 (" + shockPercentText + ")",
                MARKET_NEWS_RISE.equals(trend)
                        ? "투자 수요가 폭주하며 " + city + " 부동산 지수가 즉시 " + shockPercentText + " 급등했습니다! 다음 매물 갱신 2회 동안 고평가·과열 매물이 대거 등장합니다."
                        : "패닉 매도가 쏟아지며 " + city + " 부동산 지수가 즉시 " + shockPercentText + " 급락했습니다! 다음 매물 갱신 2회 동안 급매(85%)·저평가 매물이 대거 등장합니다.",
                marketNewsImagePath(city, trend),
                "NONE",
                "확인"
        ));
        if (!deferCityEvents) {
            player.pause();
        }
        return city + " 부동산 " + trendLabel + " 속보 (" + shockPercentText + ")";
    }

    public String activateMarketNewsForTest(Player player, String trend) {
        player.scheduleMonthlyMarketNews(player.getDay(), player.getCurrentCity(), trend);
        return activateMarketNews(player, false);
    }

    private String attemptMoveIn(Player player) {
        var movedInBuildings = ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(building -> !building.isOccupied() && !building.isSpecializedBusiness())
                .filter(building -> !building.hasSpecialLeaseOffer(player.getElapsedDays()))
                .filter(building -> rollPercent(clampPercent(
                        moveInChancePercent(player, building.getCity()) + building.rentMoveInModifierPercent())))
                .toList();
        if (movedInBuildings.isEmpty()) {
            return "";
        }
        long[] totalDeposits = {0L};
        movedInBuildings.forEach(building -> {
            building.moveIn(player.getElapsedDays());
            if (building.isDepositMode()) {
                long deposit = OwnedBuilding.depositForMarketValue(cityMarketIndexService.marketValue(player, building));
                building.holdDeposit(deposit);
                player.addCash(deposit);
                totalDeposits[0] += deposit;
                saveRecord(player, RecordType.TENANT_DEPOSIT, "반전세 보증금 수령", deposit, 0, building.getName(), withTenant(player, building, "45일 퇴거보호 · 월세 40% 감면"));
            } else {
                saveRecord(player, RecordType.MOVE_IN, "세입자 입주", null, 0, building.getName(), withTenant(player, building, "45일 퇴거보호"));
            }
        });
        String result = movedInBuildings.size() == 1
                ? tenantOf(player, movedInBuildings.get(0))
                        .map(tenant -> movedInBuildings.get(0).getName() + "에 " + tenant.name() + " 입주")
                        .orElse("1채 입주 완료")
                : movedInBuildings.size() + "채 입주 완료";
        if (totalDeposits[0] > 0L) {
            result += " · 보증금 +" + compactKoreanMoney(totalDeposits[0]);
        }
        return result;
    }

    private String attemptMoveOut(Player player) {
        var movedOutBuildings = ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(building -> building.canTenantMoveOut(player.getElapsedDays()))
                .filter(building -> !building.hasMoveOutNotice())
                .filter(building -> rollPercent(clampPercent(
                        moveOutChancePercent(player, building.getCity())
                                + building.rentMoveOutModifierPercent()
                                - building.longTermMoveOutReductionPercent(player.getElapsedDays())
                                - (building.getHeldDepositAmount() > 0L ? 5.0 : 0.0))))
                .toList();
        if (movedOutBuildings.isEmpty()) {
            return "";
        }
        int defendedCount = 0;
        int movedOutCount = 0;
        int noticeCount = 0;
        for (OwnedBuilding building : movedOutBuildings) {
            if (secretaryOperationsService.defendMoveOut(player, building)) {
                defendedCount++;
                continue;
            }
            if (building.getHeldDepositAmount() > 0L) {
                building.startMoveOutNotice(15);
                saveRecord(player, RecordType.MOVE_OUT, "퇴거 예고 (D-15)", null, 0, building.getName(),
                        withLeaveReason(player, building, "보증금 " + compactKoreanMoney(building.getHeldDepositAmount()) + " 반환 예정"));
                noticeCount++;
                continue;
            }
            String leaveMemo = withLeaveReason(player, building, null);
            building.moveOut();
            saveRecord(player, RecordType.MOVE_OUT, "세입자 퇴거", null, 0, building.getName(), leaveMemo);
            movedOutCount++;
        }
        String notice = movedOutCount == 0 ? "" : movedOutCount + "채 세입자 퇴거";
        if (noticeCount > 0) {
            notice = appendNotice(notice, "퇴거 예고 D-15 " + noticeCount + "건 (보증금 준비)");
        }
        if (defendedCount > 0) {
            notice = appendNotice(notice, defendedCount + "채 퇴거방어");
        }
        return notice;
    }

    private static Optional<TenantStory> tenantOf(Player player, OwnedBuilding building) {
        return TenantStory.of(building, player.getElapsedDays());
    }

    private static String withTenant(Player player, OwnedBuilding building, String memo) {
        return tenantOf(player, building).map(tenant -> tenant.label() + " · " + memo).orElse(memo);
    }

    /** 퇴거 기록에 남길 말. 세입자 정보는 퇴거 처리와 함께 지워지므로 그 전에 부른다. */
    private static String withLeaveReason(Player player, OwnedBuilding building, String memo) {
        return tenantOf(player, building)
                .map(tenant -> tenant.name() + " · " + tenant.leaveReason() + (memo == null ? "" : " · " + memo))
                .orElse(memo);
    }

    private String processMoveOutNotices(Player player) {
        String notice = "";
        for (OwnedBuilding building : ownedBuildingRepository.findByPlayerOrderById(player)) {
            if (!building.hasMoveOutNotice()) {
                continue;
            }
            if (!building.decrementMoveOutNoticeAndCheckDue()) {
                continue;
            }
            String leaveMemo = withLeaveReason(player, building, null);
            long deposit = building.releaseDeposit();
            building.moveOut();
            if (deposit > 0L) {
                if (player.spendCash(deposit)) {
                    saveRecord(player, RecordType.TENANT_DEPOSIT, "퇴거 · 보증금 반환", -deposit, 0, building.getName(), appendNotice(leaveMemo, "현금 반환 완료"));
                    notice = appendNotice(notice, building.getName() + " 퇴거 · 보증금 -" + compactKoreanMoney(deposit));
                } else {
                    long paidCash = Math.max(0L, player.getCash());
                    if (paidCash > 0L) {
                        player.spendCash(paidCash);
                    }
                    long shortfall = deposit - paidCash;
                    loanService.createEmergencyLoan(player, shortfall);
                    saveRecord(player, RecordType.TENANT_DEPOSIT, "퇴거 · 보증금 반환", -paidCash, 0, building.getName(),
                            appendNotice(leaveMemo, "부족분 " + compactKoreanMoney(shortfall) + " 대출 전환"));
                    notice = appendNotice(notice, building.getName() + " 보증금 반환 (부족분 " + compactKoreanMoney(shortfall) + " 대출)");
                }
            } else {
                saveRecord(player, RecordType.MOVE_OUT, "세입자 퇴거", null, 0, building.getName(), leaveMemo);
            }
        }
        return notice;
    }

    private String processReconstructionEvents(Player player) {
        String notice = "";
        var allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        int today = player.getElapsedDays();

        for (OwnedBuilding building : allBuildings) {
            if (!building.isReconstructionActive()) {
                continue;
            }
            Integer nextDay = building.getReconstructionNextEventDay();
            if (nextDay == null || today < nextDay) {
                continue;
            }
            String stage = building.getReconstructionStage();
            int nextDelay = 35 + random.nextInt(21);
            if ("COMMITTEE".equals(stage)) {
                if (random.nextInt(100) < 58) {
                    building.updateReconstruction("BUILDER_WON", 20, 0, today + nextDelay);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 대기업 건설사 수주", null, 0, building.getName(), "시세 +20% 상승");
                    notice = appendNotice(notice, building.getName() + " 재개발 대기업 건설사 수주 (+20%)");
                } else {
                    building.updateReconstruction("SAFETY_HOLD", -15, 0, today + nextDelay);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 안전진단 보류", null, 0, building.getName(), "시세 -15% 하락");
                    notice = appendNotice(notice, building.getName() + " 재개발 안전진단 보류 (-15%)");
                }
            } else if ("BUILDER_WON".equals(stage)) {
                if (random.nextInt(100) < 68) {
                    building.updateReconstruction("APPROVED", 30, 15, null);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 사업시행인가 확정", null, 0, building.getName(), "시세 +30% · 월세 +15% 영구 상승");
                    notice = appendNotice(notice, building.getName() + " 재개발 사업시행인가 확정 (+30% · 월세 +15%)!");
                } else {
                    building.updateReconstruction("CANCELLED", -40, 0, null);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 전면 백지화", null, 0, building.getName(), "시세 -40% 급락");
                    notice = appendNotice(notice, building.getName() + " 재개발 전면 백지화 (-40%)!");
                }
            } else if ("SAFETY_HOLD".equals(stage)) {
                if (random.nextInt(100) < 45) {
                    building.updateReconstruction("APPROVED", 25, 15, null);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 안전진단 통과 · 확정", null, 0, building.getName(), "시세 +25% · 월세 +15% 영구 상승");
                    notice = appendNotice(notice, building.getName() + " 재개발 극적 통과! (+25% · 월세 +15%)");
                } else {
                    building.updateReconstruction("CANCELLED", -40, 0, null);
                    saveRecord(player, RecordType.BUILDING_BUY, "재개발 전면 백지화", null, 0, building.getName(), "시세 -40% 급락");
                    notice = appendNotice(notice, building.getName() + " 재개발 전면 백지화 (-40%)!");
                }
            }
        }

        boolean hasActive = allBuildings.stream().anyMatch(OwnedBuilding::isReconstructionActive);
        if (!hasActive && player.getDay() == 1 && rollPercent(8)) {
            var candidates = allBuildings.stream()
                    .filter(b -> !b.hasReconstructionHistory())
                    .filter(b -> !b.isProtectedTenant() && !b.isSecretaryResident())
                    .toList();
            if (!candidates.isEmpty()) {
                OwnedBuilding target = candidates.get(random.nextInt(candidates.size()));
                int nextDelay = 35 + random.nextInt(21);
                target.updateReconstruction("COMMITTEE", 10, 0, today + nextDelay);
                saveRecord(player, RecordType.BUILDING_BUY, "재개발 추진위 구성", null, 0, target.getName(), "기대심리 시세 +10% 상승");
                notice = appendNotice(notice, target.getName() + " 재개발 추진위 구성 (+10%)!");
            }
        }
        return notice;
    }

    private List<OwnedBuilding> attemptRepairRequest(Player player) {
        var repairRequestedBuildings = ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(building -> building.isOccupied() || building.isSpecializedBusiness())
                .filter(building -> !building.isRepairRequested())
                .filter(building -> !(building.hasActiveSpecialLease() && building.getSpecialLease().isRepairExempt()))
                .filter(building -> !(building.isSecretaryResident() && "secretary-6".equals(building.getResidentSecretaryKey())))
                .filter(building -> {
                    double baseChance = repairRequestChancePercent(player, building.getCity())
                            + building.agingRepairChanceBonusPercent(player.getElapsedDays());
                    if (building.hasActiveSpecialLease() && building.getSpecialLease().isDoubleRepairRisk()) {
                        baseChance *= 2.0;
                    }
                    return rollPercent(clampPercent(baseChance));
                })
                .toList();
        repairRequestedBuildings.forEach(building -> {
            building.requestRepair();
            saveRecord(player, RecordType.REPAIR_REQUEST, "수리요청 발생", null, 0, building.getName(), null);
        });
        return repairRequestedBuildings;
    }

    private String processRepairNeglect(Player player) {
        String notice = "";
        for (OwnedBuilding building : ownedBuildingRepository.findByPlayerOrderById(player)) {
            building.advanceRepairNeglectMonth();
            if (building.getRepairNeglectedMonths() >= 2 && building.canTenantMoveOut(player.getElapsedDays())) {
                String tenantName = tenantOf(player, building).map(TenantStory::name).orElse(null);
                building.moveOut();
                saveRecord(player, RecordType.MOVE_OUT, "수리 방치 퇴거", null, 0, building.getName(), tenantName);
                notice = appendNotice(notice, building.getName() + " 수리 방치로 퇴거");
            }
        }
        return notice;
    }

    private void activateUnlockEvent(Player player, ReputationTier tier) {
        if (activeEvent(player).isPresent()) {
            return;
        }
        if ("서울".equals(tier.unlockCity())) {
            player.scheduleStockUnlock(player.getElapsedDays() + 2);
        }
        BuildingSpec building = buildingCatalog.byCity(tier.unlockCity()).get(tier.unlockBuildingSlot() - 1);
        gameEventRepository.save(new GameEvent(
                player,
                new GameEventDefinition(
                        "unlock_" + tier.unlockCity() + "_" + tier.unlockBuildingSlot() + "_" + player.getReputation(),
                        player.getMonth(),
                        player.getDay(),
                        "새 건물이 해금되었습니다",
                        tier.unlockLabel() + " · " + building.name() + " 매물을 거래할 수 있습니다.",
                        "/assets/buildings/" + BuildingCatalog.citySlug(tier.unlockCity()) + "-" + building.slot() + ".jpg",
                        "NONE"
                )
        ));
        player.pause();
    }

    private Optional<GameEvent> activeEvent(Player player) {
        return gameEventRepository.findLatestByPlayerIdAndStatus(player.getId(), GameEventStatus.ACTIVE, PageRequest.of(0, 1)).stream().findFirst();
    }

    private boolean rollPercent(double percent) {
        return random.nextInt(100) < percent;
    }

    private long applyPercentBonus(long baseAmount, double percent) {
        return Math.max(0L, (long) Math.floor(baseAmount * (100.0 + percent) / 100.0));
    }

    private double clampPercent(double value) {
        return Math.max(0.0, Math.min(100.0, value));
    }

    private String compactKoreanMoney(long amount) {
        long eok = amount / 100_000_000L;
        long man = (amount % 100_000_000L) / 10_000L;
        if (eok > 0 && man > 0) {
            return String.format("%,d억 %,d만원", eok, man);
        }
        if (eok > 0) {
            return String.format("%,d억원", eok);
        }
        if (man > 0) {
            return String.format("%,d만원", man);
        }
        return String.format("%,d원", amount);
    }

    private String marketNewsImagePath(String city, String trend) {
        return "/assets/news/" + BuildingCatalog.citySlug(city) + "-" + (MARKET_NEWS_RISE.equals(trend) ? "rise" : "fall") + ".jpg";
    }

    private String appendNotice(String base, String addition) {
        if (addition == null || addition.isBlank()) {
            return base;
        }
        if (base == null || base.isBlank()) {
            return addition;
        }
        return base + " · " + addition;
    }

    private String annualReportGrade(double growthPct, int buildingCount) {
        if (growthPct >= 35.0 || (growthPct >= 20.0 && buildingCount >= 4)) {
            return "S";
        }
        if (growthPct >= 15.0 || (growthPct >= 8.0 && buildingCount >= 2)) {
            return "A";
        }
        if (growthPct >= 0.0) {
            return "B";
        }
        return "C";
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }
}
