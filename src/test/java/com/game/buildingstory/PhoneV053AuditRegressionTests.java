package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDilemmaEvent;
import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyDilemmaEventRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDilemmaService;
import com.game.buildingstory.service.CompanyPhoneService;
import com.game.buildingstory.service.CompanySecretaryAdvisorService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.NetWorthService;
import com.game.buildingstory.service.NpcCompanyListingService;
import com.game.buildingstory.service.NpcIpoSubscriptionService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.web.MoneyText;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** v0.5.3 기업 안건 달력·폰 지갑 청약 대기금 분리 회귀 테스트. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:phone-v053-audit;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class PhoneV053AuditRegressionTests {
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyDilemmaEventRepository dilemmaRepository;
    @Autowired private NpcCompanyListingRepository listingRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private CompanyTutorialService companyTutorialService;
    @Autowired private CompanyPhoneService companyPhoneService;
    @Autowired private CompanyDilemmaService dilemmaService;
    @Autowired private NpcCompanyListingService listingService;
    @Autowired private NpcIpoSubscriptionService subscriptionService;
    @Autowired private StockService stockService;
    @Autowired private NetWorthService netWorthService;
    @Autowired private MoneyText moneyText;

    private Player createBasicPlayer(String username) {
        Player player = new Player(username, "pw-hash");
        player.completeStory();
        player.completeSecretaryProfileSetup();
        return playerRepository.save(player);
    }

    private PlayerCompany launchCompanyFor(Player player) {
        long investment = PlayerCompanyService.RECOMMENDED_INVESTMENT;
        player.addCash(investment + 100_000_000_000L);
        player.unlockStockContent();
        player.unlockCompanyContent();
        playerRepository.save(player);

        long initialCash = investment - PlayerCompanyService.SECRETARY_TRAINING_COST;
        PlayerCompany company = companyRepository.save(new PlayerCompany(
                player, "테스트AI", "테스트플랫폼",
                investment, initialCash,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        companyTutorialService.initializeCompany(player);
        departmentRepository.findByCompanyOrderById(company).forEach(dept -> {
            int foundingCount = switch (dept.getDepartmentType()) {
                case AI_DEVELOPMENT -> 8;
                case SALES_MARKETING -> 4;
                case SERVICE_OPERATIONS -> 6;
                default -> 0;
            };
            if (foundingCount > 0 && dept.getGeneralEmployeeCount() == 0) {
                dept.assignFoundingWorkforce(foundingCount);
                departmentRepository.save(dept);
            }
        });
        company.completeFoundingHire();
        company.startCommercialization();
        long monthlyComm = companyTutorialService.monthlyCommercializationCost(company);
        for (int i = 0; i < 4; i++) {
            company.advanceCommercializationMonth(monthlyComm);
        }
        company.launchFirstProduct();
        return companyRepository.save(company);
    }

    private CompanySecretaryAdvisorService.Context companyContext(Player player, PlayerCompany company,
                                                                   boolean hasActiveDilemma) {
        return new CompanySecretaryAdvisorService.Context(
                company, player.getElapsedDays(), List.of(), Map.of(), List.of(), Map.of(),
                null, null, hasActiveDilemma, false, 0.0, "스타터"
        );
    }

    private CompanyPhoneService.PhoneView phoneView(Player player, boolean stockUnlocked,
                                                     CompanySecretaryAdvisorService.Context context) {
        return companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", stockUnlocked, context != null,
                List.of(), List.of(), 0L, List.of(), List.of(), List.of(),
                context, 0, Map.of(), Map.of()
        ));
    }

    private void advanceMarketMonths(PlayerCompany company, int months) {
        for (int i = 0; i < months; i++) {
            company.updateMarketResult(0L, 0.0, 0, 0, 0, 0L);
        }
        companyRepository.save(company);
    }

    private String day20Marker(CompanyPhoneService.CalendarView calendar) {
        return calendar.days().stream()
                .filter(cell -> !cell.blank() && cell.day() == 20)
                .map(CompanyPhoneService.CalendarDayCell::markerTitle)
                .findFirst().orElse("");
    }

    @Test
    void dilemmaScheduleUsesActualOccurrenceAndThreeMonthCooldown() {
        Player player = createBasicPlayer("phone053_dilemma_cal");
        PlayerCompany company = launchCompanyFor(player);
        advanceMarketMonths(company, 3);
        dilemmaRepository.save(new CompanyDilemmaEvent(company, "dilemma:2:test", "OPEN_SOURCE_RELEASE", 2, 4))
                .resolve("KEEP_CLOSED", "processed");

        var cooldownView = phoneView(player, false, companyContext(player, company, false));

        assertThat(cooldownView.calendar().events())
                .noneMatch(ev -> ev.title().contains("경영 안건 검토 예정일"))
                .noneMatch(ev -> ev.title().contains("경영 안건 결재 대기"));
        assertThat(day20Marker(cooldownView.calendar())).doesNotContain("경영 안건 예정");
        assertThat(dilemmaService.cooldownMonths()).isEqualTo(3);
        assertThat(dilemmaService.latestOccurredMarketMonth(company)).isEqualTo(2);

        // 2개월차 + 3개월 쿨다운이 끝난 5개월차부터 다시 예정 일정이 열린다.
        advanceMarketMonths(company, 2);
        var readyView = phoneView(player, false, companyContext(player, company, false));

        assertThat(readyView.calendar().events())
                .anyMatch(ev -> ev.title().contains("경영 안건 검토 예정일"));
        assertThat(day20Marker(readyView.calendar())).contains("경영 안건 예정");

        // 진행 중 결재가 있으면 예정 일정 대신 결재 대기만 표시한다.
        dilemmaRepository.save(new CompanyDilemmaEvent(company, "dilemma:5:active", "OPEN_SOURCE_RELEASE", 5, 7));
        var activeView = phoneView(player, false, companyContext(player, company, true));

        assertThat(activeView.calendar().events())
                .anyMatch(ev -> ev.title().contains("경영 안건 결재 대기"))
                .noneMatch(ev -> ev.title().contains("경영 안건 검토 예정일"));
        assertThat(day20Marker(activeView.calendar())).contains("경영 안건 결재 대기");

        // 첫 발행 전(1개월차)에는 예정 일정이 없다.
        Player freshPlayer = createBasicPlayer("phone053_dilemma_month1");
        PlayerCompany freshCompany = launchCompanyFor(freshPlayer);
        advanceMarketMonths(freshCompany, 1);
        var earlyView = phoneView(freshPlayer, false, companyContext(freshPlayer, freshCompany, false));
        assertThat(earlyView.calendar().events())
                .noneMatch(ev -> ev.title().contains("경영 안건 검토 예정일"));
    }

    @Test
    void walletSeparatesHeldStockValueAndPendingIpoSubscriptionWithoutDoubleCounting() {
        Player player = createBasicPlayer("phone053_wallet_ipo");
        player.scheduleStockUnlock(1);
        player.unlockStockContent();
        player.addCash(10_000_000_000L);
        player.addSecuritiesCash(1_000_000_000L);
        player.unlockCompanyContent();
        playerRepository.save(player);

        stockService.ensureMarketInitialized(player);
        long heldPrice = stockService.currentPriceForKey(player, "bytecore");
        OwnedStock held = ownedStockRepository.save(new OwnedStock(player, "bytecore"));
        held.buy(10L, Math.multiplyExact(heldPrice, 10L));
        ownedStockRepository.save(held);

        listingService.process(player);
        NpcCompanyListing listing = listingRepository.findByPlayerOrderByTargetElapsedDayAsc(player).getFirst();
        while (listing.getStage() != NpcCompanyListingStage.OFFER_CONFIRMED) {
            player.advanceDay();
            listingService.process(player);
        }
        long reservedBefore = listing.getOfferPrice() * 100L;
        long securitiesBefore = player.getSecuritiesCash();
        assertThat(subscriptionService.subscribe(player, listing.getStockKey(), 100L)).contains("청약 신청");

        var pendingSnapshot = netWorthService.snapshot(player, List.of());
        assertThat(pendingSnapshot.pendingSubscriptionAssets()).isEqualTo(reservedBefore);
        assertThat(pendingSnapshot.stockAssets()).isGreaterThan(0L);
        assertThat(pendingSnapshot.total())
                .isEqualTo(player.getCash() + player.getSecuritiesCash() + pendingSnapshot.stockAssets()
                        + pendingSnapshot.pendingSubscriptionAssets());

        var pendingPhone = phoneView(player, true, null);
        assertThat(pendingPhone.walletItems())
                .anySatisfy(item -> {
                    assertThat(item.label()).isEqualTo("개인 순자산");
                    assertThat(item.value()).isEqualTo(moneyText.format(pendingSnapshot.total()));
                })
                .anySatisfy(item -> {
                    assertThat(item.label()).isEqualTo("보유 주식 평가액");
                    assertThat(item.value()).isEqualTo(moneyText.format(pendingSnapshot.stockAssets()));
                })
                .anySatisfy(item -> {
                    assertThat(item.label()).isEqualTo("공모주 청약 대기금");
                    assertThat(item.value()).isEqualTo(moneyText.format(pendingSnapshot.pendingSubscriptionAssets()));
                });
        assertThat(pendingPhone.assetSummaryText())
                .contains("보유 주식 " + moneyText.format(pendingSnapshot.stockAssets()))
                .contains("공모주 청약 대기금 " + moneyText.format(pendingSnapshot.pendingSubscriptionAssets()));
        assertThat(securitiesBefore - player.getSecuritiesCash())
                .isEqualTo(reservedBefore + 20_000L);

        while (player.getElapsedDays() < listing.getTargetElapsedDay() - 1) {
            player.advanceDay();
        }
        stockService.processPriceUpdates(player);
        while (!listing.isListed()) {
            player.advanceDay();
            listingService.process(player);
        }
        assertThat(listing.isSubscriptionSettled()).isTrue();

        var settledSnapshot = netWorthService.snapshot(player, List.of());
        assertThat(settledSnapshot.pendingSubscriptionAssets()).isZero();
        assertThat(settledSnapshot.stockAssets()).isGreaterThan(0L);
        assertThat(settledSnapshot.total())
                .isEqualTo(player.getCash() + player.getSecuritiesCash() + settledSnapshot.stockAssets());

        var settledPhone = phoneView(player, true, null);
        assertThat(settledPhone.walletItems())
                .anySatisfy(item -> {
                    assertThat(item.label()).isEqualTo("개인 순자산");
                    assertThat(item.value()).isEqualTo(moneyText.format(settledSnapshot.total()));
                })
                .anySatisfy(item -> {
                    assertThat(item.label()).isEqualTo("보유 주식 평가액");
                    assertThat(item.value()).isEqualTo(moneyText.format(settledSnapshot.stockAssets()));
                })
                .noneMatch(item -> item.label().equals("공모주 청약 대기금"));
        assertThat(settledPhone.assetSummaryText())
                .contains("보유 주식 " + moneyText.format(settledSnapshot.stockAssets()))
                .doesNotContain("공모주 청약 대기금");
    }
}
