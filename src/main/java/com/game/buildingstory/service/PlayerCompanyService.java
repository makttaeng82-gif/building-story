package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** 기업 설립과 법인 기본 상태 조회를 담당한다. */
@Service
public class PlayerCompanyService {
    public static final long MINIMUM_INVESTMENT = 150_000_000_000L;
    public static final long RECOMMENDED_INVESTMENT = 800_000_000_000L;
    public static final long AGGRESSIVE_INVESTMENT = 1_200_000_000_000L;
    public static final long SECRETARY_TRAINING_COST = 300_000_000L;
    public static final long INITIAL_ISSUED_SHARES = 10_000_000L;
    public static final long ESTIMATED_MONTHLY_FIXED_COST = 9_460_000_000L;
    /** 제품을 개발하는 동안의 예상 월 비용. 출시 뒤 비용과 클라우드 계약이 다르다. */
    public static final long ESTIMATED_DEVELOPMENT_MONTHLY_COST = ESTIMATED_MONTHLY_FIXED_COST
            - CompanyCloudPlan.STARTER.getMonthlyCost() + CompanyTutorialService.CLOUD_MONTHLY_COST;

    public static final String DEFAULT_COMPANY_NAME = "플레이어 AI";
    public static final String DEFAULT_SERVICE_NAME = "인공지능 AI 플랫폼";

    private static final int RECORD_RETENTION_DAYS = 62;

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final StockCatalog stockCatalog;
    private final CompanyDepartmentRepository companyDepartmentRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyAccessService companyAccessService;
    private final CompanyFoundationEligibilityService foundationEligibilityService;
    private final CompanyFoundationStoryService companyFoundationStoryService;
    private final CompanyHeadquartersService companyHeadquartersService;

    public PlayerCompanyService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository playerCompanyRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            StockCatalog stockCatalog,
            CompanyDepartmentRepository companyDepartmentRepository,
            CompanyCashLedgerService cashLedgerService,
            CompanyAccessService companyAccessService,
            CompanyFoundationEligibilityService foundationEligibilityService,
            CompanyFoundationStoryService companyFoundationStoryService,
            CompanyHeadquartersService companyHeadquartersService
    ) {
        this.playerRepository = playerRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.stockCatalog = stockCatalog;
        this.companyDepartmentRepository = companyDepartmentRepository;
        this.cashLedgerService = cashLedgerService;
        this.companyAccessService = companyAccessService;
        this.foundationEligibilityService = foundationEligibilityService;
        this.companyFoundationStoryService = companyFoundationStoryService;
        this.companyHeadquartersService = companyHeadquartersService;
    }

    @Transactional(readOnly = true)
    public Optional<PlayerCompany> company(Player player) {
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return CompanyReadCache.forPlayer(player.getId(), "playerCompany", () -> playerCompanyRepository.findByPlayer(player));
        }
        return playerCompanyRepository.findByPlayer(player);
    }

    @Transactional
    public String establish(long playerId, String requestedCompanyName, String requestedServiceName, long investment) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<PlayerCompany> existingCompany = playerCompanyRepository.findByPlayer(player);
        if (existingCompany.isPresent()) {
            return "이미 설립된 기업이 있음";
        }
        if (!companyAccessService.isUnlocked(player)) {
            return "AI 기업 설립 제안을 먼저 수락해야 합니다.";
        }
        String readinessError = foundationEligibilityService.failureMessage(player);
        if (readinessError != null) {
            return readinessError;
        }
        String companyName = nameOrDefault(requestedCompanyName, DEFAULT_COMPANY_NAME);
        String serviceName = nameOrDefault(requestedServiceName, DEFAULT_SERVICE_NAME);
        String validationError = validateNames(companyName, serviceName);
        if (validationError != null) {
            return validationError;
        }
        if (investment < MINIMUM_INVESTMENT) {
            return "최소 출자금은 1,500억원";
        }
        if (investment > player.getCash()) {
            return "출자금이 개인 현금을 초과함";
        }
        if (!player.spendCash(investment)) {
            return "출자금 부족";
        }

        long initialCorporateCash = Math.subtractExact(investment, SECRETARY_TRAINING_COST);
        PlayerCompany company = new PlayerCompany(
                player,
                companyName,
                serviceName,
                investment,
                initialCorporateCash,
                INITIAL_ISSUED_SHARES,
                player.getElapsedDays()
        );
        playerCompanyRepository.save(company);
        PhoneRecords.first(player, PhoneRecords.First.COMPANY);
        companyHeadquartersService.ensureInitialized(company);
        cashLedgerService.recordApplied(
                company, "founding:capital", CompanyCashFlowType.FINANCING, "설립 출자금", investment);
        cashLedgerService.recordApplied(
                company, "founding:secretary-training", CompanyCashFlowType.OPERATING,
                "비서 기업교육비", -SECRETARY_TRAINING_COST);
        for (CompanyDepartmentType type : List.of(
                CompanyDepartmentType.AI_DEVELOPMENT,
                CompanyDepartmentType.SALES_MARKETING,
                CompanyDepartmentType.SERVICE_OPERATIONS)) {
            companyDepartmentRepository.save(new CompanyDepartment(company, type));
        }
        ownedSecretaryRepository.findByPlayerOrderById(player)
                .forEach(secretary -> secretary.assignTo(null));
        monthlyRecordRepository.save(new MonthlyRecord(
                player,
                RecordType.COMPANY,
                "기업 설립 출자",
                -investment,
                0,
                null,
                companyName + " · 비서 기업교육비 3억원 · 지분 100%"
        ));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(
                player, Math.max(0, player.getElapsedDays() - RECORD_RETENTION_DAYS));
        companyFoundationStoryService.triggerCompanyLaunchComic(player, companyName, serviceName);
        return companyName + " 설립 완료";
    }

    private String nameOrDefault(String value, String defaultName) {
        return value == null || value.isBlank() ? defaultName : value.trim();
    }

    private String validateNames(String companyName, String serviceName) {
        if (!validName(companyName)) {
            return "회사명은 2~20자로 입력";
        }
        if (!validName(serviceName)) {
            return "서비스명은 2~20자로 입력";
        }
        boolean duplicatesListedCompany = stockCatalog.all().stream()
                .anyMatch(spec -> spec.name().equalsIgnoreCase(companyName));
        return duplicatesListedCompany ? "기존 상장기업과 같은 회사명은 사용할 수 없음" : null;
    }

    @Transactional
    public String changePricingStrategy(long playerId, String strategy) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return "플레이어 정보를 찾을 수 없습니다.";
        }
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return "운영 중인 기업만 가격 전략을 변경할 수 있습니다.";
        }
        try {
            company.changePricingStrategy(strategy);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        return "요금제 가격 전략 변경 완료 · " + company.getPricingStrategyLabel();
    }

    @Transactional
    public String changeEarningsGuidance(long playerId, String guidance) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return "플레이어 정보를 찾을 수 없습니다.";
        }
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return "운영 중인 기업만 어닝콜 가이던스를 설정할 수 있습니다.";
        }
        try {
            company.changeEarningsGuidance(guidance);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        return "분기 어닝콜 가이던스 설정 완료 · " + company.getEarningsGuidanceLabel();
    }

    @Transactional
    public String changeStrategicPositioning(long playerId, String positioning) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return "플레이어 정보를 찾을 수 없습니다.";
        }
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return "운영 중인 기업만 전략 노선을 선택할 수 있습니다.";
        }
        try {
            company.changeStrategicPositioning(positioning);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        return "기업 전략 노선 확정 · " + company.getStrategicPositioningLabel();
    }

    private boolean validName(String value) {
        return value.length() >= 2
                && value.length() <= 20
                && value.codePoints().noneMatch(Character::isISOControl);
    }
}
