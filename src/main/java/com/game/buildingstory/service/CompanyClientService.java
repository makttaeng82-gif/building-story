package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyClientCatalog.Client;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** 고객사마다 지금 조건을 채웠는지 판단하고, 플레이어가 다음 고객을 고르게 한다. */
@Service
public class CompanyClientService {
    private static final Set<CompanyCustomerContractStatus> CLOSED = Set.of(
            CompanyCustomerContractStatus.COMPLETED, CompanyCustomerContractStatus.EXPIRED,
            CompanyCustomerContractStatus.REJECTED, CompanyCustomerContractStatus.FAILED,
            CompanyCustomerContractStatus.TERMINATED);
    private static final Set<CompanyCustomerContractStatus> SERVED = Set.of(
            CompanyCustomerContractStatus.ACTIVE, CompanyCustomerContractStatus.RENEWAL_OFFERED,
            CompanyCustomerContractStatus.COMPLETED);

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyCustomerContractRepository contractRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final ListedCompanyRepository listedCompanyRepository;
    private final CompanyGrowthService growthService;
    private final CompanyExternalEventService externalEventService;
    private final CompanyListingBenefitService listingBenefitService;

    public CompanyClientService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyCustomerContractRepository contractRepository,
            OwnedStockRepository ownedStockRepository,
            ListedCompanyRepository listedCompanyRepository,
            CompanyGrowthService growthService,
            CompanyExternalEventService externalEventService,
            CompanyListingBenefitService listingBenefitService
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.contractRepository = contractRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.growthService = growthService;
        this.externalEventService = externalEventService;
        this.listingBenefitService = listingBenefitService;
    }

    @Transactional
    public String chooseTarget(long playerId, String clientKey) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        ClientState state = clientStates(company).stream()
                .filter(item -> item.client().key().equals(clientKey)).findFirst().orElse(null);
        if (!company.getTutorialStage().isOperational() || state == null || !state.selectable()) {
            return "지금은 고를 수 없는 고객사입니다";
        }
        company.chooseTargetClient(clientKey);
        return "다음 고객 · " + state.client().clientName();
    }

    /** 모든 고객사의 지금 조건과 계약 상태. 목록 순서와 같다. */
    @Transactional(readOnly = true)
    public List<ClientState> clientStates(PlayerCompany company) {
        List<CompanyCustomerContract> history = CompanyReadCache.forCompany(company.getId(), "contracts",
                () -> contractRepository.findByCompanyOrderByIdDesc(company));
        boolean trialCompleted = trialCompleted(history);
        CompanyCustomerContractType highest = growthService.stage(company).getHighestContractType();
        Set<String> largeHoldings = CompanyReadCache.forCompany(
                company.getId(), "largeStockHoldings", () -> largeHoldings(company));
        int regulation = externalEventService.contractSecurityRequirementBonus(company);
        return CompanyClientCatalog.clients().stream().map(client -> {
            List<CompanyCustomerContract> own = history.stream()
                    .filter(contract -> client.key().equals(contract.getCatalogKey())).toList();
            boolean shareholder = client.stockKey() != null && largeHoldings.contains(client.stockKey());
            return new ClientState(
                    client,
                    conditions(company, client, shareholder, regulation),
                    shareholder,
                    client.type().ordinal() <= highest.ordinal(),
                    client.type() == CompanyCustomerContractType.TRIAL || trialCompleted,
                    own.stream().map(CompanyCustomerContract::getStatus)
                            .filter(status -> !CLOSED.contains(status)).findFirst().orElse(null),
                    own.stream().anyMatch(contract -> SERVED.contains(contract.getStatus())),
                    own.stream().anyMatch(contract -> company.getMarketMonthsProcessed()
                            - contract.getOfferedMarketMonth() < CompanyClientCatalog.OFFER_COOLDOWN_MONTHS));
        }).toList();
    }

    /**
     * 다음 고객. 직접 고른 곳이 없으면 지금 조건이 되는 가장 큰 새 고객을,
     * 그런 곳이 없으면 가장 쉬운 새 고객을 대신 고른다.
     */
    @Transactional(readOnly = true)
    public Optional<Target> target(PlayerCompany company, List<ClientState> states) {
        Optional<ClientState> chosen = states.stream()
                .filter(state -> state.client().key().equals(company.getTargetClientKey()) && state.selectable())
                .findFirst();
        if (chosen.isPresent()) {
            return Optional.of(new Target(chosen.get(), true));
        }
        List<ClientState> ready = automatic(states);
        List<ClientState> fresh = ready.stream().filter(state -> !state.served()).toList();
        return lastMet(fresh)
                .or(() -> fresh.stream().findFirst())
                .or(() -> lastMet(ready))
                .map(state -> new Target(state, false));
    }

    /** 게임이 알아서 제안을 보낼 수 있는 고객. 첫 시험계약을 마친 뒤에는 시험계약을 다시 보내지 않는다. */
    List<ClientState> automatic(List<ClientState> states) {
        boolean trialCompleted = states.stream().anyMatch(state ->
                state.client().type() != CompanyCustomerContractType.TRIAL && state.trialPassed());
        return states.stream()
                .filter(state -> state.selectable() && !state.coolingDown())
                .filter(state -> !trialCompleted || state.client().type() != CompanyCustomerContractType.TRIAL)
                .toList();
    }

    static boolean trialCompleted(List<CompanyCustomerContract> history) {
        return history.stream().anyMatch(contract ->
                contract.getContractType() == CompanyCustomerContractType.TRIAL
                        && contract.getStatus() == CompanyCustomerContractStatus.COMPLETED);
    }

    private Optional<ClientState> lastMet(List<ClientState> states) {
        return states.stream().filter(state -> state.conditions().met()).reduce((first, second) -> second);
    }

    private Conditions conditions(PlayerCompany company, Client client, boolean shareholder, int regulation) {
        var listed = listingBenefitService.contractRequirementReduction(company, client.type());
        int stock = shareholder ? CompanyClientCatalog.LARGE_SHAREHOLDER_REDUCTION : 0;
        return new Conditions(
                company.getPrototypeBenchmark(), client.benchmark() - listed.benchmark(),
                company.getProductStability(), client.stability() - listed.stability() - stock,
                company.getProductSecurity(),
                Math.min(100, client.security() + regulation - listed.security() - stock));
    }

    private Set<String> largeHoldings(PlayerCompany company) {
        Map<String, Long> quantities = ownedStockRepository.findByPlayer(company.getPlayer()).stream()
                .filter(stock -> stock.getQuantity() > 0)
                .collect(Collectors.toMap(OwnedStock::getStockKey, OwnedStock::getQuantity));
        if (quantities.isEmpty()) {
            return Set.of();
        }
        return listedCompanyRepository.findByPlayer(company.getPlayer()).stream()
                .filter(listed -> ShareholderTier.of(
                                quantities.getOrDefault(listed.getStockKey(), 0L), listed.getIssuedShares())
                        .filter(tier -> tier.compareTo(ShareholderTier.LARGE) >= 0).isPresent())
                .map(ListedCompany::getStockKey)
                .collect(Collectors.toSet());
    }

    /** 내 제품의 지금 값과 고객사가 바라는 값. */
    public record Conditions(
            int benchmark, int requiredBenchmark,
            int stability, int requiredStability,
            int security, int requiredSecurity
    ) {
        public boolean met() {
            return benchmark >= requiredBenchmark && stability >= requiredStability && security >= requiredSecurity;
        }
    }

    /** liveStatus는 진행 중인 제안·계약의 상태이며 없으면 null이다. */
    public record ClientState(
            Client client, Conditions conditions, boolean largeShareholder,
            boolean stageOpen, boolean trialPassed, CompanyCustomerContractStatus liveStatus,
            boolean served, boolean coolingDown
    ) {
        public boolean selectable() {
            return stageOpen && trialPassed && liveStatus == null;
        }
    }

    public record Target(ClientState state, boolean chosen) {
    }
}
