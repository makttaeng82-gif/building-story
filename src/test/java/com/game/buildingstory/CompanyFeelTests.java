package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyCashTransaction;
import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCashTransactionRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDelegationResult;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyRecordService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.web.CompanySettlementFlowView;
import com.game.buildingstory.web.MoneyText;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 1번(기업 정산일) 현금 등식 고정, 3번(신기록 순간) 규칙·기존 세이브 호환,
 * 10년(120개월) 실측 빈도 및 실제 /company 렌더링(LazyInitializationException 방지) 테스트.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-feel-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyFeelTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyMonthlySettlementRepository monthlyRepository;
    @Autowired private CompanyCashTransactionRepository cashTransactionRepository;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanySettlementService settlementService;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private CompanyRecordService recordService;
    @Autowired private MoneyText moneyText;
    @Autowired private PlatformTransactionManager transactionManager;

    private static final long UK = 100_000_000L;

    @Test
    void settlementFlowEquationMatchesInAllCases() {
        Player p = new Player("flow_unit", "pw");
        PlayerCompany c = new PlayerCompany(p, "테스트 AI", "테스트", 500 * UK, 400 * UK, 1_000_000L, 1);

        // 1) 흑자 달
        CompanyMonthlySettlement surplus = new CompanyMonthlySettlement(
                c, 1, 1, 2,
                80 * UK, 10 * UK, 20 * UK,
                25 * UK, 15 * UK, 10 * UK, 5 * UK, 0, 0, 0, 0,
                55 * UK, 0, 0, 0, 55 * UK,
                100 * UK, 155 * UK, 0
        );
        CompanySettlementFlowView f1 = CompanySettlementFlowView.from(surplus, List.of(), moneyText);
        assertThat(f1.openingCash() + f1.totalSignedDelta()).isEqualTo(f1.closingCash());
        assertThat(f1.inflows()).hasSize(3);
        assertThat(f1.inflows().stream().map(CompanySettlementFlowView.Item::label))
                .containsExactlyInAnyOrder("월 이용료", "기업 계약", "단기 프로젝트");
        assertThat(f1.outflows()).hasSize(3);
        assertThat(f1.unpaidItem()).isNull();

        // 2) 적자 달 (0원 항목 제외 확인)
        CompanyMonthlySettlement deficit = new CompanyMonthlySettlement(
                c, 2, 1, 3,
                30 * UK, 0, 0,
                35 * UK, 15 * UK, 0, 0, 0, 0, 0, 0,
                -20 * UK, 0, 0, 0, -20 * UK,
                100 * UK, 80 * UK, 0
        );
        CompanySettlementFlowView f2 = CompanySettlementFlowView.from(deficit, List.of(), moneyText);
        assertThat(f2.openingCash() + f2.totalSignedDelta()).isEqualTo(f2.closingCash());
        assertThat(f2.inflows()).hasSize(1);
        assertThat(f2.outflows()).hasSize(2);
        assertThat(f2.cashDelta()).isEqualTo(-20 * UK);

        // 3) 대출(회사채) 원금 상환 + 법인세 + 다수 지출 (최대 4개 압축 확인)
        CompanyMonthlySettlement bondAndTax = new CompanyMonthlySettlement(
                c, 3, 1, 4,
                120 * UK, 0, 30 * UK,
                30 * UK, 20 * UK, 12 * UK, 8 * UK, 5 * UK, 0, 0, 0,
                75 * UK, 15 * UK, 6 * UK, 50 * UK, 54 * UK,
                200 * UK, 204 * UK, 0
        );
        CompanySettlementFlowView f3 = CompanySettlementFlowView.from(bondAndTax, List.of(), moneyText);
        assertThat(f3.openingCash() + f3.totalSignedDelta()).isEqualTo(f3.closingCash());
        assertThat(f3.outflows()).hasSize(4);
        assertThat(f3.outflows().stream().map(CompanySettlementFlowView.Item::label)).contains("그 밖의 지출");

        // 4) 실제 장부 거래: 본사 증축, 해외 사옥 건설, 연산망 완공이 있는 달
        CompanyMonthlySettlement withConstruction = new CompanyMonthlySettlement(
                c, 4, 1, 5,
                200 * UK, 0, 0,
                30 * UK, 10 * UK, 0, 0, 0, 0, 0, 0,
                160 * UK, 0, 0, 0, 160 * UK,
                500 * UK, 570 * UK, 0 // +160억 - 본사40억 - 해외30억 - 연산망20억 = +70억
        );
        List<CompanyCashTransaction> buildTxs = List.of(
                new CompanyCashTransaction(c, "hq:installment:m4:lv2", CompanyCashFlowType.INVESTING, "본사 증축 분납금", -40 * UK, 120, 4),
                new CompanyCashTransaction(c, "branch:installment:TOKYO:m4", CompanyCashFlowType.INVESTING, "도쿄 사옥 건설 분납금", -30 * UK, 120, 4),
                new CompanyCashTransaction(c, "compute:complete:1", CompanyCashFlowType.INVESTING, "자체 연산망 완공금", -20 * UK, 120, 4)
        );
        CompanySettlementFlowView f4 = CompanySettlementFlowView.from(withConstruction, buildTxs, moneyText);
        assertThat(f4.openingCash() + f4.totalSignedDelta()).isEqualTo(f4.closingCash());
        assertThat(f4.outflows().stream().map(CompanySettlementFlowView.Item::label))
                .contains("본사 공사비", "해외 사옥 공사비");

        // 5) 정산 직후 자동 지출 3종(조직 개편비, 채용비, 비서에게 맡긴 일 - 신뢰 할인 포함)이 있는 달
        CompanyMonthlySettlement withAutoPost = new CompanyMonthlySettlement(
                c, 5, 1, 6,
                200 * UK, 0, 0,
                30 * UK, 10 * UK, 0, 0, 0, 0, 0, 0,
                160 * UK, 0, 0, 0, 160 * UK,
                500 * UK, 660 * UK, 0
        );
        // 조직 개편 560억, 자동 채용(auto-hire:) 1억, 비서 맡긴 일 50억 - 할인 환급 5억 = 순 606억 추가 지출 -> 최종 현금 54억
        withAutoPost.recordLedgerTxRange(10L, 15L, 54 * UK);
        List<CompanyCashTransaction> autoPostTxs = List.of(
                new CompanyCashTransaction(c, "organization-upgrade:month:REGIONAL:2", CompanyCashFlowType.OPERATING, "조직 개편", -560 * UK, 150, 5),
                new CompanyCashTransaction(c, "auto-hire:SERVICE_OPERATIONS:5", CompanyCashFlowType.OPERATING, "자동 채용", -1 * UK, 150, 5),
                new CompanyCashTransaction(c, "dept-action:5:OPS_CHAOS_DRILL", CompanyCashFlowType.OPERATING, "비서 업무", -50 * UK, 150, 5),
                new CompanyCashTransaction(c, "dept-auto-rebate:5:OPS_CHAOS_DRILL", CompanyCashFlowType.OPERATING, "신뢰 할인", 5 * UK, 150, 5)
        );
        CompanySettlementFlowView f5 = CompanySettlementFlowView.from(withAutoPost, autoPostTxs, moneyText);
        assertThat(f5.closingCash()).isEqualTo(54 * UK);
        assertThat(f5.openingCash() + f5.totalSignedDelta()).isEqualTo(54 * UK);
        assertThat(f5.outflows().stream().map(CompanySettlementFlowView.Item::label))
                .contains("조직 개편비", "비서에게 맡긴 일");
        // 자동 채용만 있는 경우에도 채용비 항목으로 누락 없이 잡혀야 한다
        CompanyMonthlySettlement autoHireOnly = new CompanyMonthlySettlement(
                c, 5, 1, 6, 100 * UK, 0, 0, 10 * UK, 0, 0, 0, 0, 0, 0, 0,
                90 * UK, 0, 0, 0, 90 * UK, 200 * UK, 290 * UK, 0);
        autoHireOnly.recordLedgerTxRange(1L, 2L, 285 * UK);
        CompanySettlementFlowView f5b = CompanySettlementFlowView.from(autoHireOnly, List.of(
                new CompanyCashTransaction(c, "auto-hire:SERVICE_OPERATIONS:5", CompanyCashFlowType.OPERATING, "자동 채용", -5 * UK, 150, 5)
        ), moneyText);
        assertThat(f5b.openingCash() + f5b.totalSignedDelta()).isEqualTo(285 * UK);
        assertThat(f5b.outflows()).anyMatch(it -> it.label().equals("채용비") && it.signedAmount() == -5 * UK);

        // 6) 설명되지 않는 차액이 있으면 임의 항목으로 숨기지 않고 등식이 어긋나야 한다
        CompanyMonthlySettlement unexplained = new CompanyMonthlySettlement(
                c, 6, 1, 7,
                100 * UK, 0, 0,
                30 * UK, 10 * UK, 0, 0, 0, 0, 0, 0,
                60 * UK, 0, 0, 0, 60 * UK,
                200 * UK, 250 * UK, 0 // 장부 없이 10억이 사라진 상황
        );
        CompanySettlementFlowView fUnexplained = CompanySettlementFlowView.from(unexplained, List.of(), moneyText);
        assertThat(fUnexplained.openingCash() + fUnexplained.totalSignedDelta()).isNotEqualTo(fUnexplained.closingCash());

        // 7) 월급·운영비를 못 낸 달(미지급)
        CompanyMonthlySettlement unpaid = new CompanyMonthlySettlement(
                c, 7, 1, 8,
                40 * UK, 0, 0,
                60 * UK, 40 * UK, 0, 0, 0, 0, 0, 0,
                -60 * UK, 0, 0, 30 * UK, -60 * UK,
                50 * UK, 0, 40 * UK
        );
        CompanySettlementFlowView f7 = CompanySettlementFlowView.from(unpaid, List.of(), moneyText);
        assertThat(f7.openingCash() + f7.totalSignedDelta()).isEqualTo(f7.closingCash());
        assertThat(f7.unpaidItem()).isNotNull();
        assertThat(f7.unpaidItem().signedAmount()).isEqualTo(40 * UK);
    }

    @Test
    void recordServiceRulesAndLegacySaveBaseline() {
        Player p = new Player("rec_unit", "pw");
        PlayerCompany fresh = new PlayerCompany(p, "신규 AI", "서비스", 500 * UK, 400 * UK, 1_000_000L, 1);

        // 첫 정산: 기준만 잡고 터지지 않음
        CompanyMonthlySettlement m1 = settlementOf(fresh, 1, 100 * UK, 250_000L);
        assertThat(recordService.evaluateAfterSettlement(fresh, m1, 240_000L, 0L)).isNull();
        assertThat(fresh.getCelebratedPeakRevenue()).isEqualTo(100 * UK);
        assertThat(fresh.getCelebratedPeakRevenueMonth()).isEqualTo(1);
        assertThat(fresh.getCelebratedUserTier()).isEqualTo(0);

        // 5개월 뒤 +50%: 6개월 미만이라 미발동
        CompanyMonthlySettlement m6 = settlementOf(fresh, 6, 150 * UK, 600_000L);
        assertThat(recordService.evaluateAfterSettlement(fresh, m6, 500_000L, 0L)).isNull();

        // 6개월 뒤 +19%: 20% 미만이라 미발동
        CompanyMonthlySettlement m7a = settlementOf(fresh, 7, 119 * UK, 700_000L);
        assertThat(recordService.evaluateAfterSettlement(fresh, m7a, 600_000L, 0L)).isNull();

        // 6개월 뒤 +20%: 월매출 최고 기록 발동
        CompanyMonthlySettlement m7b = settlementOf(fresh, 7, 120 * UK, 700_000L);
        var revEvent = recordService.evaluateAfterSettlement(fresh, m7b, 600_000L, 0L);
        assertThat(revEvent).isNotNull();
        assertThat(revEvent.kind()).isEqualTo(CompanyRecordService.Kind.REVENUE_PEAK);

        // 같은 달에 100만 돌파 + 월매출 조건 동시 충족 -> 가장 큰 것(USERS_1M) 하나만
        CompanyMonthlySettlement m14 = settlementOf(fresh, 14, 200 * UK, 1_050_000L);
        var overlap = recordService.evaluateAfterSettlement(fresh, m14, 950_000L, 0L);
        assertThat(overlap).isNotNull();
        assertThat(overlap.kind()).isEqualTo(CompanyRecordService.Kind.USERS_1M);
        assertThat(fresh.getCelebratedUserTier()).isEqualTo(1);

        // 100만은 이미 축하했으므로 120만에서 다시 안 터짐, 대신 아까 양보한 월매출 신기록이 다음 달에 발동
        CompanyMonthlySettlement m15 = settlementOf(fresh, 15, 210 * UK, 1_200_000L);
        var nextRev = recordService.evaluateAfterSettlement(fresh, m15, 1_050_000L, 0L);
        assertThat(nextRev).isNotNull();
        assertThat(nextRev.kind()).isEqualTo(CompanyRecordService.Kind.REVENUE_PEAK);

        // 1,000만 돌파 1회 발동 후 재발동 없음 (매출은 20% 미만 증가로 둬 이용자 재발동만 검증)
        CompanyMonthlySettlement m30 = settlementOf(fresh, 30, 220 * UK, 10_200_000L);
        var u10m = recordService.evaluateAfterSettlement(fresh, m30, 9_800_000L, 0L);
        assertThat(u10m).isNotNull();
        assertThat(u10m.kind()).isEqualTo(CompanyRecordService.Kind.USERS_10M);
        CompanyMonthlySettlement m31 = settlementOf(fresh, 31, 225 * UK, 11_000_000L);
        assertThat(recordService.evaluateAfterSettlement(fresh, m31, 10_200_000L, 0L)).isNull();

        // 기존 세이브: 이미 150만명, 이전 최고 월매출 300억원이던 회사가 업데이트 후 첫 정산
        PlayerCompany legacy = new PlayerCompany(p, "기존 AI", "서비스", 500 * UK, 400 * UK, 1_000_000L, 1);
        CompanyMonthlySettlement legacyNext = settlementOf(legacy, 20, 310 * UK, 1_600_000L);
        assertThat(recordService.evaluateAfterSettlement(legacy, legacyNext, 1_500_000L, 300 * UK)).isNull();
        assertThat(legacy.getCelebratedUserTier()).isEqualTo(1);
        assertThat(legacy.getCelebratedPeakRevenue()).isEqualTo(300 * UK);
    }

    @Test
    void tenYearSimulationMeasuresRecordFrequencyAndCashEquation() {
        long investment = 8_000 * UK;
        Player player = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = new Player("sim10y_user", "pw-hash");
            p.completeSecretaryProfileSetup();
            p.completeStory();
            p.addCash(investment + 1_000 * UK);
            p.unlockStockContent();
            p.unlockCompanyContent();
            p = playerRepository.save(p);

            PlayerCompany c = companyRepository.save(new PlayerCompany(
                    p, "십년 AI", "십년 플랫폼",
                    investment, investment - PlayerCompanyService.SECRETARY_TRAINING_COST,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, p.getElapsedDays()));
            tutorialService.initializeCompany(p);
            departmentRepository.findByCompanyOrderById(c).forEach(dept -> {
                int count = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> 10;
                    case SALES_MARKETING -> 6;
                    case SERVICE_OPERATIONS -> 8;
                    default -> 0;
                };
                if (count > 0 && dept.getGeneralEmployeeCount() == 0) {
                    dept.assignFoundingWorkforce(count);
                }
            });
            c.completeFoundingHire();
            c.startCommercialization();
            long monthlyComm = tutorialService.monthlyCommercializationCost(c);
            for (int i = 0; i < 4; i++) {
                c.advanceCommercializationMonth(monthlyComm);
            }
            c.launchFirstProduct();
            companyRepository.save(c);
            return p;
        });

        int revPeakCount = 0;
        int users1mCount = 0;
        int users10mCount = 0;
        int settledMonths = 0;

        for (int month = 1; month <= 120; month++) {
            final int m = month;
            String recRaw = new TransactionTemplate(transactionManager).execute(status -> {
                Player p = playerRepository.findById(player.getId()).orElseThrow();
                for (int d = 0; d < 30; d++) {
                    p.advanceDay();
                }
                playerRepository.save(p);
                PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
                // 현실적인 성장: 분기마다 제품/마케팅 보강, 성장 시점에 맞춰 클라우드 확장
                if (m % 3 == 0 && !c.isOperationsSuspended()) {
                    c.applyDilemmaOutcome(4, 2, 1, 2, 1, -1, 1.5, 2.0);
                    CompanyCloudPlan nextPlan = nextCloudPlan(c.getCloudPlanType());
                    if (nextPlan != null && m % 18 == 0) {
                        c.requestCloudPlan(nextPlan);
                    }
                    companyRepository.save(c);
                }
                settlementService.processMonthly(p);
                PlayerCompany updated = companyRepository.findByPlayer(p).orElseThrow();
                List<CompanyMonthlySettlement> recent = monthlyRepository.findTop2ByCompanyOrderByPeriodIndexDesc(updated);
                if (!recent.isEmpty()) {
                    CompanyMonthlySettlement latest = recent.getFirst();
                    List<CompanyCashTransaction> txs = (latest.getSettlementStartTxId() != null && latest.getSettlementEndTxId() != null)
                            ? cashTransactionRepository.findByCompanyAndIdGreaterThanAndIdLessThanEqualOrderByIdAsc(
                                    updated, latest.getSettlementStartTxId(), latest.getSettlementEndTxId())
                            : List.of();
                    CompanySettlementFlowView flow = CompanySettlementFlowView.from(latest, txs, moneyText);
                    assertThat(flow.closingCash()).as("month=%d postMonthlyCash == corporateCash", m)
                            .isEqualTo(updated.getCorporateCash());
                    assertThat(flow.openingCash() + flow.totalSignedDelta())
                            .as("month=%d cash equation", m)
                            .isEqualTo(flow.closingCash());
                }
                return updated.getLatestRecordEvent();
            });
            settledMonths++;
            CompanyRecordService.RecordEvent ev = CompanyRecordService.decode(recRaw);
            if (ev != null) {
                switch (ev.kind()) {
                    case REVENUE_PEAK -> revPeakCount++;
                    case USERS_1M -> users1mCount++;
                    case USERS_10M -> users10mCount++;
                }
            }
        }

        System.out.printf("SIM_10Y_RESULT: months=%d, revenuePeak=%d, users1M=%d, users10M=%d%n",
                settledMonths, revPeakCount, users1mCount, users10mCount);

        assertThat(settledMonths).isEqualTo(120);
        assertThat(revPeakCount).isGreaterThanOrEqualTo(1).isLessThanOrEqualTo(20);
        assertThat(users1mCount).isLessThanOrEqualTo(1);
        assertThat(users10mCount).isLessThanOrEqualTo(1);

        // 실제 /main?view=company 페이지가 LazyInitializationException 없이 렌더링되고 data-flow를 포함하는지 확인
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        try {
            String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).contains("data-company-settlement");
            assertThat(html).contains("data-cs-flow");
            assertThat(html).contains("/company-settlement-fx.css");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void delegationResultDecodesLegacyAndNewFormats() {
        // 1) 옛 세이브 형식 (4칸, 금액·할인 칸 없음)
        String legacy = "4\nSERVICE_OPERATIONS\tRAN\t무중단 장애 모의훈련·보안 점검\t안정성 +3 · 쓴 돈 12억원 (10% 할인)\nSALES_MARKETING\tCASH\t\t";
        CompanyDelegationResult decodedLegacy = CompanyDelegationResult.decode(legacy);
        assertThat(decodedLegacy).isNotNull();
        assertThat(decodedLegacy.month()).isEqualTo(4);
        var opsLegacy = decodedLegacy.entries().get(CompanyDepartmentType.SERVICE_OPERATIONS);
        assertThat(opsLegacy.ran()).isTrue();
        assertThat(opsLegacy.title()).isEqualTo("무중단 장애 모의훈련·보안 점검");
        assertThat(opsLegacy.detail()).contains("쓴 돈 12억원");
        assertThat(opsLegacy.spentAmount()).isNull();
        assertThat(opsLegacy.discountPercent()).isNull();
        var salesLegacy = decodedLegacy.entries().get(CompanyDepartmentType.SALES_MARKETING);
        assertThat(salesLegacy.ran()).isFalse();
        assertThat(salesLegacy.outcome()).isEqualTo(CompanyDelegationResult.Outcome.CASH);

        // 2) 새 세이브 형식 (6칸, 금액·할인율 별도 저장)
        String modern = "5\nAI_DEVELOPMENT\tRAN\t기술부채 집중 리팩토링 스프린트\t안정성 +2 · 기술부채 -8\t1600000000\t10\nHR_ORGANIZATION\tLIMIT\t\t";
        CompanyDelegationResult decodedNew = CompanyDelegationResult.decode(modern);
        assertThat(decodedNew).isNotNull();
        assertThat(decodedNew.month()).isEqualTo(5);
        var devNew = decodedNew.entries().get(CompanyDepartmentType.AI_DEVELOPMENT);
        assertThat(devNew.ran()).isTrue();
        assertThat(devNew.spentAmount()).isEqualTo(1_600_000_000L);
        assertThat(devNew.discountPercent()).isEqualTo(10);
        var hrNew = decodedNew.entries().get(CompanyDepartmentType.HR_ORGANIZATION);
        assertThat(hrNew.ran()).isFalse();
        assertThat(hrNew.outcome()).isEqualTo(CompanyDelegationResult.Outcome.LIMIT);
    }

    private static CompanyMonthlySettlement settlementOf(PlayerCompany company, int period, long revenue, long paidUsers) {
        CompanyMonthlySettlement s = new CompanyMonthlySettlement(
                company, period, 1 + (period - 1) / 12, ((period - 1) % 12) + 1,
                revenue, 0, 0,
                10 * UK, 10 * UK, 0, 0, 0, 0, 0, 0,
                revenue - 20 * UK, 0, 0, 0, revenue - 20 * UK,
                200 * UK, 200 * UK + revenue - 20 * UK, 0
        );
        s.recordUsers(paidUsers, paidUsers, paidUsers + 100_000L, 0);
        return s;
    }

    private static CompanyCloudPlan nextCloudPlan(CompanyCloudPlan cur) {
        CompanyCloudPlan[] all = CompanyCloudPlan.values();
        int idx = cur.ordinal() + 1;
        return idx < all.length ? all[idx] : null;
    }
}
