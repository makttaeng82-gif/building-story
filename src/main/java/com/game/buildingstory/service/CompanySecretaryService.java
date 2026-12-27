package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/** 기업 비서의 고정 역할, 기업 경력과 성장형 패시브, 급여 체불 패널티, 총괄비서 사택 특전을 계산한다. */
@Service
public class CompanySecretaryService {
    private static final String CHIEF_SECRETARY_KEY = "secretary-6";
    private static final int CHIEF_EFFECT_PERCENT_PER_LEVEL = 3;
    private static final int CHIEF_RESIDENCE_BONUS_PERCENT = 5;

    private final OwnedSecretaryRepository secretaryRepository;
    private final CompanyDepartmentRepository departmentRepository;
    private final OwnedBuildingRepository buildingRepository;

    public CompanySecretaryService(
            OwnedSecretaryRepository secretaryRepository,
            CompanyDepartmentRepository departmentRepository,
            OwnedBuildingRepository buildingRepository
    ) {
        this.secretaryRepository = secretaryRepository;
        this.departmentRepository = departmentRepository;
        this.buildingRepository = buildingRepository;
    }

    @Transactional
    public void processSuccessfulMonth(PlayerCompany company) {
        secretaryRepository.findByPlayerOrderById(company.getPlayer()).forEach(secretary -> {
            Optional<CompanyDepartmentType> departmentType = departmentType(secretary.getSecretaryKey());
            if (CHIEF_SECRETARY_KEY.equals(secretary.getSecretaryKey())
                    || departmentType.filter(type -> departmentRepository
                            .findByCompanyAndDepartmentType(company, type).isPresent()).isPresent()) {
                secretary.advanceCompanyCareerMonth();
            }
        });
    }

    private List<OwnedSecretary> cachedPlayerSecretaries(PlayerCompany company) {
        return CompanyReadCache.forPlayer(company.getPlayer().getId(), "ownedSecretaries",
                () -> secretaryRepository.findByPlayerOrderById(company.getPlayer()));
    }

    private List<com.game.buildingstory.domain.CompanyDepartment> cachedCompanyDepartments(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "departments",
                () -> departmentRepository.findByCompanyOrderById(company));
    }

    @Transactional(readOnly = true)
    public Optional<OwnedSecretary> secretary(PlayerCompany company, CompanyDepartmentType type) {
        String key = secretaryKey(type);
        boolean hasDept = cachedCompanyDepartments(company).stream()
                .anyMatch(d -> d.getDepartmentType() == type);
        if (!hasDept) {
            return Optional.empty();
        }
        return cachedPlayerSecretaries(company).stream()
                .filter(secretary -> key.equals(secretary.getSecretaryKey()))
                .findFirst();
    }

    private boolean isUnpaid(Optional<OwnedSecretary> secretary) {
        return secretary.map(s -> s.getUnpaidSalaryMonths() > 0).orElse(false);
    }

    @Transactional(readOnly = true)
    public double developmentWorkMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> sec = secretary(company, CompanyDepartmentType.AI_DEVELOPMENT);
        if (isUnpaid(sec)) return 1.15;
        return 1.0 - effectPercent(company, CompanyDepartmentType.AI_DEVELOPMENT, 4) / 100.0;
    }

    @Transactional(readOnly = true)
    public double marketingEffectMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> sec = secretary(company, CompanyDepartmentType.SALES_MARKETING);
        if (isUnpaid(sec)) return 0.85;
        return 1.0 + effectPercent(company, CompanyDepartmentType.SALES_MARKETING, 5) / 100.0;
    }

    @Transactional(readOnly = true)
    public double incidentProbabilityMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> sec = secretary(company, CompanyDepartmentType.SERVICE_OPERATIONS);
        if (sec.isPresent() && sec.get().getUnpaidSalaryMonths() > 0) {
            return sec.get().getUnpaidSalaryMonths() >= 2 ? 1.50 : 1.25;
        }
        return 1.0 - effectPercent(company, CompanyDepartmentType.SERVICE_OPERATIONS, 4) / 100.0;
    }

    @Transactional(readOnly = true)
    public double employeeGrowthMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> sec = secretary(company, CompanyDepartmentType.HR_ORGANIZATION);
        double hrBonus = isUnpaid(sec)
                ? -0.15
                : effectPercent(company, CompanyDepartmentType.HR_ORGANIZATION, 5) / 100.0;
        Optional<OwnedSecretary> chief = chiefSecretary(company);
        double chiefBonus = isUnpaid(chief) ? -0.10 : chiefEffectPercent(company) / 100.0;
        return Math.max(0.75, Math.min(1.35, 1.0 + hrBonus + chiefBonus));
    }

    @Transactional(readOnly = true)
    public double forecastErrorMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> sec = secretary(company, CompanyDepartmentType.STRATEGY_FINANCE);
        if (isUnpaid(sec)) return 1.20;
        return 1.0 - effectPercent(company, CompanyDepartmentType.STRATEGY_FINANCE, 10) / 100.0;
    }

    @Transactional(readOnly = true)
    public int corporateTaxReductionPercent(PlayerCompany company) {
        return effectPercent(company, CompanyDepartmentType.STRATEGY_FINANCE, 2);
    }

    @Transactional(readOnly = true)
    public double corporateTaxMultiplier(PlayerCompany company) {
        return 1.0 - corporateTaxReductionPercent(company) / 100.0;
    }

    @Transactional(readOnly = true)
    public boolean hasChiefResidenceBonus(PlayerCompany company) {
        if (company == null || company.getPlayer() == null) return false;
        return CompanyReadCache.forCompany(company.getId(), "chiefResidenceBonus",
                () -> buildingRepository.findByPlayerAndCityOrderById(company.getPlayer(), "서울").stream()
                        .anyMatch(b -> b.isSecretaryResident() && CHIEF_SECRETARY_KEY.equals(b.getResidentSecretaryKey())));
    }

    @Transactional(readOnly = true)
    public int chiefResidenceBonusPercent(PlayerCompany company) {
        Optional<OwnedSecretary> chief = chiefSecretary(company);
        if (chief.isEmpty() || chief.get().getUnpaidSalaryMonths() > 0) return 0;
        return hasChiefResidenceBonus(company) ? CHIEF_RESIDENCE_BONUS_PERCENT : 0;
    }

    @Transactional(readOnly = true)
    public double chiefEfficiencyMultiplier(PlayerCompany company) {
        Optional<OwnedSecretary> chief = chiefSecretary(company);
        if (isUnpaid(chief)) return 0.90;
        return 1.0 + chiefEffectPercent(company) / 100.0;
    }

    /** 비서 신뢰도 구간(65/80/95)에 따른 고유 역할 효과 추가 보너스(%p). */
    public static int trustBonusPercent(OwnedSecretary secretary) {
        if (secretary == null || secretary.getUnpaidSalaryMonths() > 0) return 0;
        int trust = secretary.getCompanyTrust();
        if (trust >= 95) return 3;
        if (trust >= 80) return 2;
        if (trust >= 65) return 1;
        return 0;
    }

    /** 비서 신뢰도 구간과 맡긴 월간 업무 비용 할인율(%): {필요 신뢰도, 할인율(%)}. */
    public static final int[][] AUTONOMOUS_DISCOUNT_TIERS = {{65, 10}, {80, 15}, {95, 20}};

    public record TrustDiscountInfo(
            int trust,
            int discountPercent,
            boolean unpaid,
            boolean maxTier,
            int nextTrustNeeded,
            int nextDiscountPercent
    ) {}

    /** 비서 신뢰도 구간에 따른 맡긴 월간 업무 비용 할인율(%). */
    public static int autonomousDiscountPercent(OwnedSecretary secretary) {
        if (secretary == null || secretary.getUnpaidSalaryMonths() > 0) return 0;
        int trust = secretary.getCompanyTrust();
        int pct = 0;
        for (int[] tier : AUTONOMOUS_DISCOUNT_TIERS) {
            if (trust >= tier[0]) {
                pct = tier[1];
            }
        }
        return pct;
    }

    /** 화면 표시용 신뢰도·할인 단계 정보. 비서가 없으면 null. */
    public static TrustDiscountInfo trustDiscountInfo(OwnedSecretary secretary) {
        if (secretary == null) return null;
        int trust = Math.max(0, Math.min(100, secretary.getCompanyTrust()));
        boolean unpaid = secretary.getUnpaidSalaryMonths() > 0;
        int pct = autonomousDiscountPercent(secretary);
        for (int[] tier : AUTONOMOUS_DISCOUNT_TIERS) {
            if (trust < tier[0]) {
                return new TrustDiscountInfo(trust, pct, unpaid, false, tier[0] - trust, tier[1]);
            }
        }
        return new TrustDiscountInfo(trust, pct, unpaid, true, 0, pct);
    }

    @Transactional(readOnly = true)
    public int chiefEffectPercent(PlayerCompany company) {
        Optional<OwnedSecretary> chief = chiefSecretary(company);
        if (chief.isEmpty() || chief.get().getUnpaidSalaryMonths() > 0) return 0;
        int base = chief.get().getCompanyProficiencyLevel() * CHIEF_EFFECT_PERCENT_PER_LEVEL;
        int residenceBonus = hasChiefResidenceBonus(company) ? CHIEF_RESIDENCE_BONUS_PERCENT : 0;
        return base + residenceBonus + trustBonusPercent(chief.get());
    }

    @Transactional(readOnly = true)
    public int effectPercent(PlayerCompany company, CompanyDepartmentType type) {
        int perLevel = switch (type) {
            case AI_DEVELOPMENT, SERVICE_OPERATIONS -> 4;
            case SALES_MARKETING, HR_ORGANIZATION -> 5;
            case STRATEGY_FINANCE -> 10;
        };
        return effectPercent(company, type, perLevel);
    }

    @Transactional(readOnly = true)
    public Overview overview(PlayerCompany company) {
        if (company == null) {
            return new Overview(0, 0, 0, false, List.of());
        }
        List<OwnedSecretary> all = cachedPlayerSecretaries(company);
        int unpaidCount = (int) all.stream().filter(s -> s.getUnpaidSalaryMonths() > 0).count();
        boolean residenceActive = hasChiefResidenceBonus(company);
        Optional<OwnedSecretary> chief = all.stream()
                .filter(s -> CHIEF_SECRETARY_KEY.equals(s.getSecretaryKey())).findFirst();
        boolean chiefPaid = chief.isPresent() && !isUnpaid(chief);
        int residenceBonus = residenceActive && chiefPaid ? CHIEF_RESIDENCE_BONUS_PERCENT : 0;
        int chiefTrustBonus = chiefPaid ? trustBonusPercent(chief.get()) : 0;
        int chiefTotal = chiefPaid
                ? chief.get().getCompanyProficiencyLevel() * CHIEF_EFFECT_PERCENT_PER_LEVEL + residenceBonus + chiefTrustBonus
                : 0;
        var departments = EnumSet.noneOf(CompanyDepartmentType.class);
        cachedCompanyDepartments(company)
                .forEach(department -> departments.add(department.getDepartmentType()));

        List<SecretaryContribution> items = new ArrayList<>();
        chief.ifPresent(secretary -> {
            boolean unpaid = secretary.getUnpaidSalaryMonths() > 0;
            String extra = (residenceBonus > 0 ? "사택 +" + residenceBonus + "%" : "")
                    + (residenceBonus > 0 && chiefTrustBonus > 0 ? "·" : "")
                    + (chiefTrustBonus > 0 ? "신뢰 +" + chiefTrustBonus + "%" : "");
            String text = unpaid
                    ? "급여 체불 · 전사 효율 -10%"
                    : ("전사 효율 +" + chiefTotal + "%" + (extra.isEmpty() ? "" : " (" + extra + ")"));
            items.add(new SecretaryContribution("총괄", secretary.getSecretaryKey(), secretary.getCompanyProficiencyLevel(), text, unpaid));
        });

        for (CompanyDepartmentType type : CompanyDepartmentType.values()) {
            if (!departments.contains(type)) continue;
            String key = secretaryKey(type);
            all.stream().filter(s -> key.equals(s.getSecretaryKey())).findFirst().ifPresent(sec -> {
                boolean unpaid = sec.getUnpaidSalaryMonths() > 0;
                int lv = sec.getCompanyProficiencyLevel();
                int tb = trustBonusPercent(sec);
                String trustTag = tb > 0 ? " (신뢰+" + tb + "%)" : "";
                String text = switch (type) {
                    case AI_DEVELOPMENT -> unpaid ? "체불 · 개발 +15% 지연" : "개발 기간 -" + (lv * 4 + tb) + "%" + trustTag;
                    case SALES_MARKETING -> unpaid ? "체불 · 마케팅 -15%" : "마케팅 효율 +" + (lv * 5 + tb) + "%" + trustTag;
                    case SERVICE_OPERATIONS -> unpaid ? "체불 · 장애 +" + (sec.getUnpaidSalaryMonths() >= 2 ? 50 : 25) + "%" : "장애 확률 -" + (lv * 4 + tb) + "%" + trustTag;
                    case HR_ORGANIZATION -> unpaid ? "체불 · 성장 -15%" : "직원 성장 +" + (lv * 5 + tb) + "%" + trustTag;
                    case STRATEGY_FINANCE -> unpaid ? "체불 · 절세 중단 · 전망 오차 +20%" : "법인세 -" + (lv * 2 + tb) + "% · 오차 -" + (lv * 10 + tb) + "%" + trustTag;
                };
                items.add(new SecretaryContribution(type.displayName(), key, lv, text, unpaid));
            });
        }
        return new Overview(unpaidCount, chiefTotal, residenceBonus, residenceActive, items);
    }

    public String secretaryKey(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> "secretary-2";
            case SALES_MARKETING -> "secretary-3";
            case SERVICE_OPERATIONS -> "secretary-1";
            case HR_ORGANIZATION -> "secretary-4";
            case STRATEGY_FINANCE -> "secretary-5";
        };
    }

    private int effectPercent(PlayerCompany company, CompanyDepartmentType type, int perLevel) {
        return secretary(company, type)
                .filter(secretary -> secretary.getUnpaidSalaryMonths() == 0)
                .map(secretary -> secretary.getCompanyProficiencyLevel() * perLevel + trustBonusPercent(secretary))
                .orElse(0);
    }

    private Optional<OwnedSecretary> chiefSecretary(PlayerCompany company) {
        return cachedPlayerSecretaries(company).stream()
                .filter(secretary -> CHIEF_SECRETARY_KEY.equals(secretary.getSecretaryKey()))
                .findFirst();
    }

    private Optional<CompanyDepartmentType> departmentType(String secretaryKey) {
        for (CompanyDepartmentType type : CompanyDepartmentType.values()) {
            if (secretaryKey(type).equals(secretaryKey)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    public record SecretaryContribution(String role, String key, int level, String effectText, boolean unpaid) {}

    public record Overview(
            int unpaidCount,
            int chiefTotalPercent,
            int chiefResidenceBonusPercent,
            boolean chiefResidenceActive,
            List<SecretaryContribution> items
    ) {}
}
