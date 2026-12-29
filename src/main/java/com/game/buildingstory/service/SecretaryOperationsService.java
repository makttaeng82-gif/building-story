package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

@Service
@Transactional
public class SecretaryOperationsService {
    /*
     * 비서 고용, 배치, 숙련도/호감도 성장, 자동 수리 같은 운영 규칙을 담당한다.
     *
     * 비서는 assignedCity가 있을 때만 해당 도시의 건물 운영에 영향을 준다.
     * 숙련도는 관리 가능한 건물 수와 자동 수리 성능을, 호감도는 월세/쿨다운 보너스 같은 효과를 강화한다.
     */
    private static final int REPAIR_REPUTATION_REWARD = 3;
    private static final int RECORD_RETENTION_DAYS = 62;

    private final Random random = new Random();
    private final PlayerRepository playerRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final OwnedPropertyManagerRepository propertyManagerRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final BuildingCatalog buildingCatalog;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryCatalog secretaryCatalog;
    private final CompanyCashLedgerService cashLedgerService;
    private final SecretaryProfileService profileService;

    public SecretaryOperationsService(
            PlayerRepository playerRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            OwnedPropertyManagerRepository propertyManagerRepository,
            PlayerCompanyRepository playerCompanyRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            BuildingCatalog buildingCatalog,
            ReputationCatalog reputationCatalog,
            SecretaryCatalog secretaryCatalog,
            CompanyCashLedgerService cashLedgerService,
            SecretaryProfileService profileService
    ) {
        this.playerRepository = playerRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.propertyManagerRepository = propertyManagerRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.buildingCatalog = buildingCatalog;
        this.reputationCatalog = reputationCatalog;
        this.secretaryCatalog = secretaryCatalog;
        this.cashLedgerService = cashLedgerService;
        this.profileService = profileService;
    }

    /** 사용자가 바꾼 이름이 있으면 그 이름이다. */
    String name(Player player, OwnedSecretary secretary) {
        return profileService.name(player.getId(), secretary.getSecretaryKey());
    }

    private List<OwnedSecretary> cachedOwnedSecretaries(Player player) {
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return CompanyReadCache.forPlayer(player.getId(), "ownedSecretaries",
                    () -> ownedSecretaryRepository.findByPlayerOrderById(player));
        }
        return ownedSecretaryRepository.findByPlayerOrderById(player);
    }

    /** 대표로 소식을 전할, 휴직하지 않은 첫 비서의 이름. 없으면 null이다. */
    String leadSecretaryName(Player player) {
        return cachedOwnedSecretaries(player).stream()
                .filter(secretary -> !secretary.isOnLeave())
                .findFirst()
                .map(secretary -> name(player, secretary))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public Optional<OwnedSecretary> ownedSecretary(Player player, SecretarySpec spec) {
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return cachedOwnedSecretaries(player).stream()
                    .filter(secretary -> spec.key().equals(secretary.getSecretaryKey()))
                    .findFirst();
        }
        return ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, spec.key());
    }

    @Transactional(readOnly = true)
    public List<OwnedSecretary> ownedSecretaries(Player player) {
        return cachedOwnedSecretaries(player);
    }

    @Transactional(readOnly = true)
    public Optional<OwnedSecretary> assignedSecretary(Player player, String city) {
        return cachedOwnedSecretaries(player).stream()
                .filter(secretary -> secretary.isAssignedTo(city))
                .findFirst();
    }

    @Transactional(readOnly = true)
    public boolean isAssignedToCompany(Player player, OwnedSecretary secretary) {
        if (player == null || secretary == null || secretary.getAssignedCity() != null) {
            return false;
        }
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return CompanyReadCache.forPlayer(player.getId(), "playerCompany",
                    () -> playerCompanyRepository.findByPlayer(player)).isPresent();
        }
        return playerCompanyRepository.findByPlayer(player).isPresent();
    }

    public static final int TRAINING_COOLDOWN_DAYS = 15;
    public static final int TRAINING_XP_GAIN = 5;

    @Transactional(readOnly = true)
    public long trainingCost(OwnedSecretary secretary) {
        if (secretary == null) {
            return 0L;
        }
        SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElse(null);
        if (spec == null) {
            return 500_000L;
        }
        long salary = spec.monthlySalaryForProficiency(secretary.getProficiency());
        long rounded = Math.round(salary * 0.45 / 10_000.0) * 10_000L;
        return Math.max(500_000L, rounded);
    }

    public String trainingPreview(OwnedSecretary secretary) {
        TrainingProgress progress = trainingProgress(secretary);
        return trainingSummary(secretary.getProficiency(), progress.level(), progress.experience(), progress.gained());
    }

    private TrainingProgress trainingProgress(OwnedSecretary secretary) {
        int level = secretary.getProficiency();
        int experience = secretary.getProficiencyExperience() + TRAINING_XP_GAIN;
        int required = OwnedSecretary.requiredProficiencyExperienceAt(level);
        while (required > 0 && experience >= required) {
            experience -= required;
            required = OwnedSecretary.requiredProficiencyExperienceAt(++level);
        }
        return required == 0
                ? new TrainingProgress(level, 0, TRAINING_XP_GAIN - experience)
                : new TrainingProgress(level, experience, TRAINING_XP_GAIN);
    }

    private String trainingSummary(int previousLevel, int level, int experience, int gained) {
        int required = OwnedSecretary.requiredProficiencyExperienceAt(level);
        String change = level == previousLevel ? "숙련도 " + level + " 유지" : "숙련도 " + previousLevel + " → " + level;
        String progress = required == 0 ? "최대 숙련도 달성" : "경험치 " + experience + " / " + required;
        return "숙련도 경험치 +" + gained + " · " + change + " · " + progress;
    }

    private record TrainingProgress(int level, int experience, int gained) {}

    public String trainSecretary(long playerId, long ownedSecretaryId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedSecretary secretary = ownedSecretaryRepository.findById(ownedSecretaryId).orElseThrow();
        if (!secretary.getPlayer().getId().equals(player.getId())) {
            return "잘못된 비서";
        }
        String name = name(player, secretary);
        if (secretary.isOnLeave()) {
            return name + " 비서는 휴직 중입니다";
        }
        if (secretary.getProficiency() >= 30) {
            return name + " 비서는 이미 최대 숙련도(30)입니다";
        }
        int daysLeft = secretary.trainCooldownDaysLeft(player.getElapsedDays());
        if (daysLeft > 0) {
            return name + " 교육 대기 중 (D-" + daysLeft + ")";
        }
        long cost = trainingCost(secretary);
        if (!player.spendCash(cost)) {
            return "교육비 부족 (" + cost + "원 필요)";
        }
        int beforeProf = secretary.getProficiency();
        int gained = trainingProgress(secretary).gained();
        secretary.recordTraining(player.getElapsedDays(), TRAINING_COOLDOWN_DAYS, gained);
        String summary = trainingSummary(beforeProf, secretary.getProficiency(), secretary.getProficiencyExperience(), gained);
        saveRecord(player, RecordType.SECRETARY_SALARY, "비서 실무 교육", -cost, 0, null,
                name + " · " + summary);
        return name + " 비서 실무 교육 완료 · " + summary;
    }

    /** 휴직한 비서가 돌아올 때 줄 밀린 월급. */
    public long backPay(OwnedSecretary secretary) {
        return secretaryCatalog.find(secretary.getSecretaryKey()).orElseThrow()
                .monthlySalaryForProficiency(secretary.getProficiency()) * secretary.getUnpaidSalaryMonths();
    }

    public String returnFromLeave(long playerId, long ownedSecretaryId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedSecretary secretary = ownedSecretaryRepository.findById(ownedSecretaryId).orElse(null);
        if (secretary == null || !secretary.getPlayer().getId().equals(player.getId()) || !secretary.isOnLeave()) {
            return "휴직 중인 비서가 아닙니다";
        }
        long pay = backPay(secretary);
        if (!player.spendCash(pay)) {
            return "밀린 월급을 줄 현금이 부족합니다";
        }
        secretary.recordSalaryPaid();
        String name = name(player, secretary);
        saveRecord(player, RecordType.SECRETARY_SALARY, "비서 복귀", -pay, 0, null, name + " · 밀린 월급 지급");
        return name + " 비서가 돌아왔습니다";
    }

    @Transactional(readOnly = true)
    public long totalMonthlySalary(Player player) {
        return totalMonthlySalary(cachedOwnedSecretaries(player));
    }

    @Transactional(readOnly = true)
    public int readySecretaryCount(Player player) {
        return (int) cachedOwnedSecretaries(player).stream()
                .filter(OwnedSecretary::isReadyForCompany)
                .count();
    }

    public String processAutoRepairs(Player player) {
        return processAutoRepairs(player, Set.of());
    }

    /** 관리직원에게 인계된 도시는 비서 자동수리 대상에서 제외한다. */
    public String processAutoRepairs(Player player, Set<String> managerAssignedCities) {
        String notice = "";
        for (OwnedSecretary secretary : ownedSecretaryRepository.findByPlayerOrderById(player)) {
            if (!secretary.isAssignedTo(secretary.getAssignedCity()) || managerAssignedCities.contains(secretary.getAssignedCity())) {
                continue;
            }
            SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElse(null);
            int maxRepairs = maxAutoRepairsPerCooldown(secretary);
            if (spec == null || !secretary.canAutoRepair(player.getElapsedDays(), maxRepairs)) {
                continue;
            }
            for (int repaired = 0; repaired < maxRepairs && secretary.canAutoRepair(player.getElapsedDays(), maxRepairs); repaired++) {
                String repairNotice = repairOneBuilding(player, secretary, spec);
                if (repairNotice.isBlank()) {
                    break;
                }
                notice = appendNotice(notice, repairNotice);
            }
        }
        return notice;
    }

    public String processMonthlyReputation(Player player) {
        String notice = "";
        Map<String, String> names = profileService.names(player.getId());
        for (OwnedSecretary secretary : ownedSecretaryRepository.findByPlayerOrderById(player)) {
            if (!secretary.isAssignedTo(secretary.getAssignedCity())) {
                continue;
            }
            SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElse(null);
            if (spec == null) {
                continue;
            }
            int reputationGain = random.nextInt(3) + 1;
            player.addReputation(reputationGain);
            boolean hasCityBuilding = !ownedBuildingRepository.findByPlayerAndCityOrderById(player, secretary.getAssignedCity()).isEmpty();
            if (hasCityBuilding && secretary.getProficiency() < 30) {
                secretary.addProficiencyExperience(1);
            }
            saveRecord(player, RecordType.SECRETARY_SALARY, "비서 관리", null, reputationGain, null, names.get(spec.key()) + " · " + secretary.getAssignedCity());
            notice = appendNotice(notice, names.get(spec.key()) + " 비서 관리 평판 +" + reputationGain);
        }
        if (!notice.isBlank()) {
            refreshTitle(player);
        }
        return notice;
    }

    public void processSalaries(Player player) {
        List<OwnedSecretary> secretaries = ownedSecretaryRepository.findByPlayerOrderById(player);
        var company = playerCompanyRepository.findByPlayer(player);
        if (company.isPresent() && company.get().getTutorialStage().isOperational()) {
            return;
        }
        long corporatePayroll = totalMonthlySalary(secretaries);
        boolean corporatePayrollPaid = company.isPresent() && cashLedgerService.withdraw(
                company.get(),
                "secretary-payroll:" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING,
                "비서 급여",
                corporatePayroll
        );

        Map<String, String> names = profileService.names(player.getId());
        for (OwnedSecretary secretary : secretaries) {
            SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElse(null);
            if (spec == null || secretary.isOnLeave()) {
                continue;
            }
            long salary = spec.monthlySalaryForProficiency(secretary.getProficiency());
            boolean salaryPaid = company.isPresent() ? corporatePayrollPaid : player.paySecretarySalary(salary);
            if (salaryPaid) {
                secretary.recordSalaryPaid();
                saveRecord(player, RecordType.SECRETARY_SALARY, "비서 월급", -salary, 0, null,
                        names.get(spec.key()) + " · 숙련도 " + secretary.getProficiency() + (company.isPresent() ? " · 법인 지급" : ""));
                continue;
            }
            secretary.recordUnpaidSalary();
            saveRecord(player, RecordType.SECRETARY_SALARY, "비서 월급 미지급", null, 0, null, names.get(spec.key()) + " · 효과 정지 · 미지급 " + secretary.getUnpaidSalaryMonths() + "개월");
            if (company.isEmpty() && secretary.getUnpaidSalaryMonths() >= 2) {
                secretary.takeLeave();
                saveRecord(player, RecordType.SECRETARY_SALARY, "비서 휴직", null, 0, null, names.get(spec.key()) + " · 월급 2개월 미지급");
            }
        }
    }

    /**
     * 출시된 기업의 월 손익 계산에서 사용할 비서 급여 총액이다.
     * 실제 차감은 기업 월 정산이 모든 운영비와 함께 한 번만 수행한다.
     */
    @Transactional(readOnly = true)
    public long companyMonthlyPayroll(Player player) {
        return totalMonthlySalary(CompanyReadCache.forPlayer(player.getId(), "ownedSecretaries",
                () -> ownedSecretaryRepository.findByPlayerOrderById(player)));
    }

    public long personalMonthlyPayroll(Player player) {
        return playerCompanyRepository.existsByPlayer(player) ? 0 : companyMonthlyPayroll(player);
    }

    /**
     * 기업 월 정산 결과를 각 비서의 급여 상태와 최근 기록에 반영한다.
     * 이 메서드는 이미 정산된 현금을 다시 차감하지 않는다.
     */
    public void recordCompanySalarySettlement(Player player, boolean paid) {
        Map<String, String> names = profileService.names(player.getId());
        for (OwnedSecretary secretary : ownedSecretaryRepository.findByPlayerOrderById(player)) {
            SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElse(null);
            if (spec == null) {
                continue;
            }
            long salary = spec.monthlySalaryForProficiency(secretary.getProficiency());
            if (paid) {
                secretary.recordSalaryPaid();
                saveRecord(player, RecordType.SECRETARY_SALARY, "비서 월급", -salary, 0, null,
                        names.get(spec.key()) + " · 숙련도 " + secretary.getProficiency() + " · 법인 지급");
            } else {
                secretary.recordUnpaidSalary();
                saveRecord(player, RecordType.SECRETARY_SALARY, "비서 월급 미지급", null, 0, null,
                        names.get(spec.key()) + " · 법인 운영 중단 · 미지급 " + secretary.getUnpaidSalaryMonths() + "개월");
            }
        }
    }

    private long totalMonthlySalary(List<OwnedSecretary> secretaries) {
        return secretaries.stream()
                .filter(secretary -> !secretary.isOnLeave())
                .mapToLong(secretary -> secretaryCatalog.find(secretary.getSecretaryKey())
                        .map(spec -> spec.monthlySalaryForProficiency(secretary.getProficiency()))
                        .orElse(0L))
                .sum();
    }

    @Transactional(readOnly = true)
    public String appliedSpecialEffectSummary(OwnedSecretary secretary) {
        SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElseThrow();
        int affinity = secretary.getAffinity();
        return switch (spec.key()) {
            case "secretary-1", "secretary-2", "secretary-3", "secretary-4", "secretary-5", "secretary-6" ->
                    spec.specialEffect() + " " + rentEffect(spec, affinity) + " · " + uniqueEffect(spec, affinity);
            default -> spec.specialEffectSummary();
        };
    }

    public String rentEffect(SecretarySpec spec, int affinity) {
        return GameTextFormatter.percent(rentBonusPercent(spec.key(), affinity));
    }

    public String uniqueEffect(SecretarySpec spec, int affinity) {
        double bonus = switch (spec.key()) {
            case "secretary-1", "secretary-4" -> repairCostReductionPercent(spec.key(), affinity);
            case "secretary-2" -> 0.4 * affinity;
            case "secretary-3", "secretary-5" -> 0.6 * affinity;
            case "secretary-6" -> affinity;
            default -> 0.0;
        };
        return GameTextFormatter.percent(bonus);
    }

    @Transactional(readOnly = true)
    public List<String> activeAbilitySummaries(OwnedSecretary secretary) {
        SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElseThrow();
        return List.of(
                appliedSpecialEffectSummary(secretary),
                "관리 가능 건물 " + managedBuildingLimit(secretary) + "채",
                "자동수리 주기 " + spec.autoCheckDays(secretary.getProficiency()) + "일",
                "쿨타임 내 자동수리 최대 " + maxAutoRepairsPerCooldown(secretary) + "건",
                secretary.getProficiency() >= 16 ? "자동수리 시 평판 +1 추가 증가" : "",
                moveOutDefenseChance(secretary) > 0 ? "입주자 퇴거방어 " + moveOutDefenseChance(secretary) + "%" : "",
                secretary.getAssignedCity() == null ? "" : "매월 1일 평판 +1~+3"
        ).stream()
                .filter(summary -> summary != null && !summary.isBlank())
                .toList();
    }

    public double repairRequestReductionPercent(Player player, String city) {
        return 0.0;
    }

    public double moveOutReductionPercent(Player player, String city) {
        return assignedSecretary(player, city)
                .filter(secretary -> "secretary-2".equals(secretary.getSecretaryKey()))
                .map(secretary -> 0.4 * secretary.getAffinity())
                .orElse(0.0);
    }

    public double moveInBonusPercent(Player player, String city) {
        return assignedSecretary(player, city)
                .filter(secretary -> "secretary-3".equals(secretary.getSecretaryKey()))
                .map(secretary -> 0.6 * secretary.getAffinity())
                .orElse(0.0);
    }

    public double rentBonusPercent(Player player, String city) {
        return assignedSecretary(player, city)
                .map(this::rentBonusPercent)
                .orElse(0.0);
    }

    java.util.Map<String, Double> rentBonusesByCity(Player player) {
        var bonuses = new java.util.HashMap<String, Double>();
        for (OwnedSecretary secretary : ownedSecretaryRepository.findByPlayerOrderById(player)) {
            String city = secretary.getAssignedCity();
            if (city != null && secretary.isAssignedTo(city)) bonuses.putIfAbsent(city, rentBonusPercent(secretary));
        }
        return bonuses;
    }

    private double rentBonusPercent(OwnedSecretary secretary) {
        return rentBonusPercent(secretary.getSecretaryKey(), secretary.getAffinity());
    }

    private double rentBonusPercent(String key, int affinity) {
        return switch (key) {
            case "secretary-1" -> 0.2 * affinity;
            case "secretary-2" -> 0.25 * affinity;
            case "secretary-3" -> 0.3 * affinity;
            case "secretary-4" -> 0.4 * affinity;
            case "secretary-5" -> 0.45 * affinity;
            case "secretary-6" -> 0.5 * affinity;
            default -> 0.0;
        };
    }

    public boolean defendMoveOut(Player player, OwnedBuilding building) {
        Optional<OwnedSecretary> secretaryOptional = assignedSecretary(player, building.getCity())
                .filter(secretary -> secretary.getProficiency() >= 21);
        if (secretaryOptional.isEmpty()) {
            return false;
        }
        OwnedSecretary secretary = secretaryOptional.get();
        int chance = moveOutDefenseChance(secretary);
        if (random.nextInt(100) >= chance) {
            return false;
        }
        saveRecord(player, RecordType.MOVE_OUT, "퇴거방어", null, 0, building.getName(), name(player, secretary) + " · 방어확률 " + chance + "%");
        return true;
    }

    private String repairOneBuilding(Player player, OwnedSecretary secretary, SecretarySpec spec) {
        Optional<OwnedBuilding> repairTarget = ownedBuildingRepository.findByPlayerAndCityOrderById(player, secretary.getAssignedCity()).stream()
                .limit(managedBuildingLimit(secretary))
                .filter(OwnedBuilding::isRepairRequested)
                .findFirst();
        if (repairTarget.isEmpty()) {
            return "";
        }
        OwnedBuilding building = repairTarget.get();
        long repairCost = automaticRepairCost(secretary, building);
        if (!player.spendCash(repairCost)) {
            return "";
        }
        boolean repairedWithinOneMonth = building.repair();
        int reputationChange = repairedWithinOneMonth ? REPAIR_REPUTATION_REWARD : 0;
        if (repairedWithinOneMonth && secretary.getProficiency() >= 16) {
            reputationChange += 1;
        }
        if (repairedWithinOneMonth) {
            player.addReputation(reputationChange);
            refreshTitle(player);
        }
        int experienceGain = random.nextInt(100) < 70 ? 1 : 2;
        secretary.addProficiencyExperience(experienceGain);
        secretary.recordAutoRepair(player.getElapsedDays(), spec.autoCheckDays(secretary.getProficiency()));
        String name = name(player, secretary);
        saveRecord(player, RecordType.REPAIR_COMPLETE, "비서수리", -repairCost, reputationChange, building.getName(), name + " · 숙련도 경험치 +" + experienceGain);
        return name + " 비서수리 1건";
    }

    private int managedBuildingLimit(OwnedSecretary secretary) {
        int proficiency = secretary.getProficiency();
        if (proficiency >= 16) {
            return 8;
        }
        if (proficiency >= 11) {
            return 6;
        }
        if (proficiency >= 6) {
            return 4;
        }
        return 2;
    }

    private int maxAutoRepairsPerCooldown(OwnedSecretary secretary) {
        return secretary.getProficiency() >= 11 ? 2 : 1;
    }

    private int moveOutDefenseChance(OwnedSecretary secretary) {
        if (secretary.getProficiency() >= 26) {
            return 50;
        }
        if (secretary.getProficiency() >= 21) {
            return 30;
        }
        return 0;
    }

    private long automaticRepairCost(OwnedSecretary secretary, OwnedBuilding building) {
        double reduction = repairCostReductionPercent(secretary.getSecretaryKey(), secretary.getAffinity());
        return Math.max(0L, (long) Math.floor(building.repairCost() * (100.0 - reduction) / 100.0));
    }

    private double repairCostReductionPercent(String key, int affinity) {
        return switch (key) {
            case "secretary-1" -> 1.5 * affinity;
            case "secretary-4" -> 0.5 * affinity;
            default -> 0.0;
        };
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

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }

    private void refreshTitle(Player player) {
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
    }
}
