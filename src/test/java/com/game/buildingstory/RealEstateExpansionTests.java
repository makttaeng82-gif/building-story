package com.game.buildingstory;

import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.PersonalCreditGrade;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SpecializedBusinessType;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.BuildingCatalog;
import com.game.buildingstory.service.BuildingSpec;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.LoanService;
import com.game.buildingstory.service.PersonalCreditService;
import com.game.buildingstory.service.SettlementService;
import com.game.buildingstory.service.SpecializedBusinessService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 부동산 중반 확장(서울 3·4 가격 조정, 개인 신용등급·대출 확장, 건물 특화 운영사업 6종) 회귀 테스트. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:re-expansion;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class RealEstateExpansionTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedBuildingRepository buildingRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private LoanRepository loanRepository;
    @Autowired private BuildingCatalog buildingCatalog;
    @Autowired private PersonalCreditService personalCreditService;
    @Autowired private LoanService loanService;
    @Autowired private SpecializedBusinessService specializedBusinessService;
    @Autowired private SettlementService settlementService;
    @Autowired private GameService gameService;
    @Autowired private MonthlyRecordRepository monthlyRecordRepository;

    private Player newPlayer(String username, long cash, int reputation) {
        Player p = playerRepository.save(new Player(username, "pw-hash"));
        if (cash > p.getCash()) {
            p.addCash(cash - p.getCash());
        }
        p.addReputation(reputation);
        return playerRepository.save(p);
    }

    private OwnedBuilding addBuilding(Player p, String city, int slot, String name, long price, long rent) {
        OwnedBuilding b = new OwnedBuilding(p, city, slot, "빌딩", name, price, price, rent, 0);
        return buildingRepository.save(b);
    }

    @Test
    void seoul3And4PricesAdjustedWithOriginalRentsPreserved() {
        List<BuildingSpec> seoul = buildingCatalog.byCity("서울");
        BuildingSpec seoul3 = seoul.stream().filter(s -> s.slot() == 3).findFirst().orElseThrow();
        BuildingSpec seoul4 = seoul.stream().filter(s -> s.slot() == 4).findFirst().orElseThrow();

        assertThat(seoul3.marketPrice()).isEqualTo(75_000_000_000L);
        assertThat(seoul3.monthlyRent()).isEqualTo(780_000_000L);
        assertThat(seoul4.marketPrice()).isEqualTo(170_000_000_000L);
        assertThat(seoul4.monthlyRent()).isEqualTo(1_833_333_300L);
    }

    @Test
    void personalCreditGradePriorityZeroLtvAndUpgradeNotification() {
        // 건물 0채·대출 0건: 0으로 나누기 없이 안전하게 평가
        Player p = newPlayer("credit_p1", 100_000_000L, 0);
        var snap0 = personalCreditService.evaluate(p, 0L);
        assertThat(snap0.grade()).isEqualTo(PersonalCreditGrade.BBB);
        assertThat(snap0.ltvPercent()).isEqualTo(0.0);

        // 순자산 500억+ 평판 1500+ 무연체 저LTV -> AAA
        p.addCash(60_000_000_000L);
        p.addReputation(2000);
        playerRepository.save(p);
        var snapAaa = personalCreditService.evaluate(p, 100_000_000L);
        assertThat(snapAaa.grade()).isEqualTo(PersonalCreditGrade.AAA);

        // 비서 0명일 때 등급 상승 알림 생성 & 중복 방지
        boolean notifiedFirst = personalCreditService.syncGradeUpgradeNotification(p, snapAaa.grade(), null);
        assertThat(notifiedFirst).isTrue();
        assertThat(p.getPendingCreditGradeNotice()).contains("AAA");
        boolean notifiedAgain = personalCreditService.syncGradeUpgradeNotification(p, snapAaa.grade(), null);
        assertThat(notifiedAgain).isFalse();

        // 최근 180일 이내 연체 이력이 있으면 순자산 600억이어도 BB 우선
        p.recordLoanDelinquencyDay(p.getElapsedDays());
        playerRepository.save(p);
        var snapBb = personalCreditService.evaluate(p, 100_000_000L);
        assertThat(snapBb.grade()).isEqualTo(PersonalCreditGrade.BB);

        // 현재 연체 중이면 무조건 B 최우선
        OwnedBuilding b = addBuilding(p, "청주", 1, "테스트건물", 1_000_000_000L, 10_000_000L);
        Loan loan = loanRepository.save(new Loan(p, b, 500_000_000L, 480));
        loan.recordDelinquency();
        loanRepository.save(loan);
        var snapB = personalCreditService.evaluate(p, 100_000_000L);
        assertThat(snapB.grade()).isEqualTo(PersonalCreditGrade.B);
    }

    @Test
    void partialRepayBulkRefinanceAdditionalMortgageAndForeclosureRetainsUncoveredPrincipal() {
        Player p = newPlayer("loan_p1", 80_000_000_000L, 2000);
        OwnedBuilding b = addBuilding(p, "서울", 1, "강남빌딩", 20_000_000_000L, 180_000_000L);

        // 1) 보유 건물 담보 추가대출 (AAA 3.2% 적용)
        String borrowMsg = gameService.borrowAgainstBuilding(p.getId(), b.getId(), 5_000_000_000L);
        assertThat(borrowMsg).contains("완료");
        Loan loan = loanRepository.findByBuilding(b).orElseThrow();
        assertThat(loan.getPrincipal()).isEqualTo(5_000_000_000L);
        assertThat(loan.getAnnualInterestBps()).isEqualTo(PersonalCreditGrade.AAA.getAnnualInterestBps());
        assertThat(loan.isMortgage()).isTrue();

        // 2) 부분상환 20억 -> 잔액 30억
        String partialMsg = gameService.repayLoanPartial(p.getId(), loan.getId(), 2_000_000_000L);
        assertThat(partialMsg).contains("부분상환");
        loan = loanRepository.findById(loan.getId()).orElseThrow();
        assertThat(loan.getPrincipal()).isEqualTo(3_000_000_000L);

        // 3) 고금리(4.8%) 대출 추가 후 일괄 우대금리 갈아타기 -> AAA(3.2%)로 인하
        Loan highLoan = loanRepository.save(new Loan(p, null, 1_000_000_000L, 480));
        String refiMsg = gameService.refinanceAllLoans(p.getId());
        assertThat(refiMsg).contains("일괄 갈아타기 완료");
        assertThat(loanRepository.findById(highLoan.getId()).orElseThrow().getAnnualInterestBps())
                .isEqualTo(PersonalCreditGrade.AAA.getAnnualInterestBps());

        // 4) P1-05 강제매각 시 감정가 90%로 부족한 원금은 무담보 잔여 대출로 유지
        OwnedBuilding b2 = addBuilding(p, "청주", 1, "저가빌딩", 100_000_000L, 1_000_000L);
        Loan overLoan = loanRepository.save(new Loan(p, b2, 200_000_000L, 480));
        overLoan.recordDelinquency();
        loanRepository.save(overLoan);
        p.spendCash(p.getCash()); // 현금 0원 -> 2개월 연속 연체 강제매각 유도
        playerRepository.save(p);

        loanService.processMaturity(p);
        // b2는 삭제되고 overLoan은 담보가 해제된 채 (2억 - 강제매각가) 무담보 원금으로 남아야 함
        assertThat(buildingRepository.findById(b2.getId())).isEmpty();
        Loan remained = loanRepository.findById(overLoan.getId()).orElseThrow();
        assertThat(remained.isMortgage()).isFalse();
        assertThat(remained.getPrincipal()).isGreaterThan(0L).isLessThan(200_000_000L);
        assertThat(p.getLastLoanDelinquentDay()).isNotNull();
    }

    @Test
    void specializedBusinessRulesSynergyDepositReturnAndRevert() {
        // 모든 도시 해금될 만큼 높은 평판 + 충분한 현금
        Player p = newPlayer("spec_p1", 500_000_000_000L, 50_000_000);
        // 대전 이후 업종은 퇴사한 뒤에만 열린다.
        p.leaveJob();
        OwnedBuilding cj1 = addBuilding(p, "청주", 1, "청주1", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj2 = addBuilding(p, "청주", 2, "청주2", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj3 = addBuilding(p, "청주", 3, "청주3", 1_000_000_000L, 10_000_000L);
        OwnedBuilding sj1 = addBuilding(p, "세종", 1, "세종1", 1_000_000_000L, 10_000_000L);
        OwnedBuilding dj1 = addBuilding(p, "대전", 1, "대전1", 1_000_000_000L, 10_000_000L);

        // 반전세 보증금 1억이 잡혀 있는 세입자 입주 상태 -> 전환 시 보증금 반환
        cj1.setDepositMode(true);
        cj1.moveIn(0);
        cj1.holdDeposit(100_000_000L);
        buildingRepository.save(cj1);

        long cashBefore = p.getCash();
        var r1 = gameService.convertToSpecializedBusiness(p.getId(), cj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        assertThat(r1.succeeded()).isTrue();
        assertThat(r1.returnedDeposit()).isEqualTo(100_000_000L);
        assertThat(r1.citySynergyActivated()).isFalse();
        assertThat(cj1.isSpecializedBusiness()).isTrue();
        assertThat(cj1.isOccupied()).isFalse();
        assertThat(cj1.canReceiveNextMonthlyRent()).isTrue();
        assertThat(cj1.getHeldDepositAmount()).isZero();
        assertThat(p.getCash()).isEqualTo(cashBefore - r1.conversionCost() - 100_000_000L);

        // 동일 도시 같은 업종 중복 차단
        var dupCity = gameService.convertToSpecializedBusiness(p.getId(), cj2.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        assertThat(dupCity.succeeded()).isFalse();
        assertThat(dupCity.message()).contains("1곳 제한");

        // 청주 두 번째 특화사업(상업구역) -> 도시 시너지 +10% 발동!
        var r2 = gameService.convertToSpecializedBusiness(p.getId(), cj2.getId(), SpecializedBusinessType.COMMERCIAL_DISTRICT);
        assertThat(r2.succeeded()).isTrue();
        assertThat(r2.citySynergyActivated()).isTrue();

        // 청주 3번째 특화사업 -> 도시당 최대 2채 차단
        var cityFull = gameService.convertToSpecializedBusiness(p.getId(), cj3.getId(), SpecializedBusinessType.MEDICAL);
        assertThat(cityFull.succeeded()).isFalse();
        assertThat(cityFull.message()).contains("최대 2채");

        // 시너지 검증: 청주 일반 건물 cj3도 +10% 월세 적용 (입주 기준)
        cj3.moveIn(0);
        buildingRepository.save(cj3);
        long cj3RentWithSynergy = settlementService.effectiveMonthlyRent(p, cj3);
        assertThat(cj3RentWithSynergy).isEqualTo(11_000_000L);

        // 전국 업종별 최대 2채 검증: 세종에 공공임대(2번째) 성공 -> 대전에 공공임대(3번째) 차단
        var sjPub = gameService.convertToSpecializedBusiness(p.getId(), sj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        assertThat(sjPub.succeeded()).isTrue();
        var djPub = gameService.convertToSpecializedBusiness(p.getId(), dj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        assertThat(djPub.succeeded()).isFalse();
        assertThat(djPub.message()).contains("전국");

        // 일반 임대로 전환(무료·공실) -> 대전에 공공임대 재배치 가능
        String revertMsg = gameService.revertToGeneralLease(p.getId(), sj1.getId());
        assertThat(revertMsg).contains("일반 임대");
        assertThat(sj1.isSpecializedBusiness()).isFalse();
        var djPubAfterRevert = gameService.convertToSpecializedBusiness(p.getId(), dj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        assertThat(djPubAfterRevert.succeeded()).isTrue();

        // 리모델링 중복 계산 방지: 리모델링 1단계(+5%) 후에도 monthlyRent × 배수 × 시너지로 1회만 반영
        long rentBeforeRemodel = settlementService.effectiveMonthlyRent(p, cj1); // 10,000,000 * 2.00 * 1.10 = 22,000,000
        assertThat(rentBeforeRemodel).isEqualTo(22_000_000L);
        cj1.applyRemodel(400);
        buildingRepository.save(cj1);
        long rentAfterRemodel = settlementService.effectiveMonthlyRent(p, cj1); // 10,500,000 * 2.00 * 1.10 = 23,100,000
        assertThat(rentAfterRemodel).isEqualTo(23_100_000L);
    }

    @Test
    void specializedBusinessUniqueEventCatalogAndMonthlyIdempotency() {
        int totalEvents = SpecializedBusinessService.eventCatalog().values().stream()
                .mapToInt(List::size)
                .sum();
        assertThat(totalEvents).isEqualTo(42);

        Player p = newPlayer("event_p1", 50_000_000_000L, 50_000_000);
        OwnedBuilding b = addBuilding(p, "청주", 1, "청주빌딩", 1_000_000_000L, 10_000_000L);
        gameService.convertToSpecializedBusiness(p.getId(), b.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        secretaryRepository.save(new OwnedSecretary(p, "secretary-1", 0));

        List<OwnedBuilding> all = buildingRepository.findByPlayerOrderById(p);
        specializedBusinessService.processMonthlyUniqueEvents(p, all, building -> 20_000_000L, "설아름");
        Integer firstMonth = p.getLastSpecializedEventMonth();
        assertThat(firstMonth).isNotNull();

        // 같은 달 재호출 시 멱등하게 스킵
        long cashAfterFirst = p.getCash();
        specializedBusinessService.processMonthlyUniqueEvents(p, all, building -> 20_000_000L, "설아름");
        assertThat(p.getCash()).isEqualTo(cashAfterFirst);
    }

    @Test
    void specializedFormPostBlendedMortgageRateCreditNoticeClearAndSecretaryGuard() throws Exception {
        // 1) P0-1: UI 폼 파라미터(businessType)로 POST /buildings/{id}/specialized 정상 동작 및 전환 팝업 확인
        Player p = playerRepository.save(new Player("mvc_re_p1", "pw-hash"));
        p.completeStory();
        p.addCash(80_000_000_000L);
        p.addReputation(50_000_000);
        playerRepository.save(p);
        OwnedBuilding b = addBuilding(p, "청주", 1, "청주타워", 1_000_000_000L, 10_000_000L);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());

        String cityHtml = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(cityHtml).contains("name=\"businessType\"");
        assertThat(cityHtml).doesNotContain("step=\"1000000\"");
        assertThat(cityHtml).doesNotContain("step=\"10000000\"");

        mockMvc.perform(post("/buildings/" + b.getId() + "/specialized")
                        .param("businessType", "PUBLIC_RENTAL")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("specializedConversionPopup"));
        assertThat(buildingRepository.findById(b.getId()).orElseThrow().isSpecializedBusiness()).isTrue();

        // 2) P1-2: /market/current 엔드포인트 정상 렌더링 확인
        mockMvc.perform(get("/market/current").session(session))
                .andExpect(status().isOk());

        // 3) P1-3: 기존 4.8%(10억) 담보대출에 AAA(3.2%)로 10억 추가대출 시 가중평균 4.0%(400bps) 적용
        OwnedBuilding b2 = addBuilding(p, "서울", 1, "가중평균빌딩", 20_000_000_000L, 180_000_000L);
        loanRepository.save(new Loan(p, b2, 1_000_000_000L, 480));
        gameService.borrowAgainstBuilding(p.getId(), b2.getId(), 1_000_000_000L);
        Loan blended = loanRepository.findByBuilding(b2).orElseThrow();
        assertThat(blended.getPrincipal()).isEqualTo(2_000_000_000L);
        assertThat(blended.getAnnualInterestBps()).isEqualTo(400);

        // 4) P2-4: 신용등급 알림이 다음 평가(유지/하락) 시 자동 정리되어 영구 노출되지 않음
        assertThat(personalCreditService.syncGradeUpgradeNotification(p, PersonalCreditGrade.AAA, "설아름")).isTrue();
        assertThat(p.getPendingCreditGradeNotice()).isNotBlank();
        assertThat(personalCreditService.syncGradeUpgradeNotification(p, PersonalCreditGrade.AAA, "설아름")).isFalse();
        assertThat(p.getPendingCreditGradeNotice()).isNull();
    }

    @Test
    void payingOffAMortgageShowsThePayoffSceneOnlyWhenItIsFullyRepaid() throws Exception {
        Player p = playerRepository.save(new Player("payoff_p1", "pw-hash"));
        p.completeStory();
        p.addCash(10_000_000_000L);
        playerRepository.save(p);
        OwnedBuilding b = addBuilding(p, "청주", 1, "청주타워", 1_000_000_000L, 10_000_000L);
        Loan mortgage = loanRepository.save(new Loan(p, b, 300_000_000L, 480));
        Loan general = loanRepository.save(new Loan(p, 100_000_000L));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());

        // 일부만 갚으면 알림만 뜬다
        mockMvc.perform(post("/loans/" + mortgage.getId() + "/repay-partial").param("amount", "100000000").session(session))
                .andExpect(flash().attributeExists("notice"))
                .andExpect(flash().attribute("loanPayoff", org.hamcrest.Matchers.nullValue()));

        assertThat(mockMvc.perform(get("/main").session(session)).andReturn().getResponse().getContentAsString())
                .doesNotContain("data-kind=\"PAID\"");

        // 남은 원금을 모두 갚으면 그 금액으로 완납 장면이 나오고, 다른 대출이 남았음을 안다
        long remaining = loanRepository.findById(mortgage.getId()).orElseThrow().getPrincipal();
        long interest = loanRepository.findById(mortgage.getId()).orElseThrow().getMonthlyPayment();
        var paid = mockMvc.perform(post("/loans/" + mortgage.getId() + "/repay").session(session)).andReturn();
        assertThat(paid.getFlashMap().get("loanPayoff")).isEqualTo(new com.game.buildingstory.service.LoanPayoff(
                "청주타워", "청주", com.game.buildingstory.service.BuildingCatalog.imagePath("청주", 1), remaining, interest, false));
        String html = mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("data-kind=\"PAID\"", "/deal-scene.css");

        // 건물에 걸리지 않은 대출은 장면 없이 알린다
        mockMvc.perform(post("/loans/" + general.getId() + "/repay").session(session))
                .andExpect(flash().attributeExists("notice"))
                .andExpect(flash().attribute("loanPayoff", org.hamcrest.Matchers.nullValue()));
        assertThat(loanRepository.findByPlayer(p)).isEmpty();

        // 마지막 대출이면 남은 대출이 없다고 알려 주고, 돈이 모자라 못 갚으면 장면이 없다
        Loan last = loanRepository.save(new Loan(p, b, 200_000_000L, 480));
        assertThat(gameService.loanPayoff(p.getId(), last.getId()).orElseThrow().debtFree()).isTrue();
        Player poor = playerRepository.findById(p.getId()).orElseThrow();
        poor.spendCash(poor.getCash());
        playerRepository.save(poor);
        mockMvc.perform(post("/loans/" + last.getId() + "/repay").session(session))
                .andExpect(flash().attribute("loanPayoff", org.hamcrest.Matchers.nullValue()));
        assertThat(loanRepository.findById(last.getId())).isPresent();
    }

    @Test
    void openingASpecializedBusinessShowsTheOpeningSceneAndFailureDoesNot() throws Exception {
        Player p = playerRepository.save(new Player("opening_p1", "pw-hash"));
        p.completeStory();
        p.addCash(80_000_000_000L);
        p.addReputation(50_000_000);
        playerRepository.save(p);
        OwnedBuilding b = addBuilding(p, "청주", 2, "청주상가", 1_000_000_000L, 10_000_000L);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());

        mockMvc.perform(post("/buildings/" + b.getId() + "/specialized")
                .param("businessType", "PUBLIC_RENTAL").session(session));
        String html = mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("data-kind=\"BUSINESS\"", "data-building-id=\"" + b.getId() + "\"",
                "data-image=\"" + com.game.buildingstory.service.BuildingCatalog.imagePath("청주", 2) + "\"");

        // 이미 바꾼 건물을 다시 바꾸려다 실패하면 장면이 없다
        var again = mockMvc.perform(post("/buildings/" + b.getId() + "/specialized")
                .param("businessType", "PUBLIC_RENTAL").session(session)).andReturn();
        assertThat(again.getFlashMap().get("specializedConversionPopup")).isNull();
    }

    @Test
    void specialLeaseSynergyNotDoubledOverviewAndRemodelComparisonAndRentGuard() throws Exception {
        Player p = playerRepository.save(new Player("codex_fix_p1", "pw-hash"));
        p.completeStory();
        p.addCash(200_000_000_000L);
        p.addReputation(50_000_000);
        playerRepository.save(p);

        OwnedBuilding cj1 = addBuilding(p, "청주", 1, "청주특화1", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj2 = addBuilding(p, "청주", 2, "청주특화2", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj3 = addBuilding(p, "청주", 3, "청주일반3", 1_000_000_000L, 10_000_000L);
        gameService.convertToSpecializedBusiness(p.getId(), cj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        gameService.convertToSpecializedBusiness(p.getId(), cj2.getId(), SpecializedBusinessType.COMMERCIAL_DISTRICT);

        // 1) P1: 특수임대 계약액(900만)에 시너지 1회(+10% -> 990만)만 적용, 시너지 해제 시 900만 복귀
        cj3.offerSpecialLease(p.getElapsedDays() + 10, 10_000_000L, 6, "ENTERPRISE", 90, 0, false);
        cj3.acceptSpecialLease(p.getElapsedDays());
        buildingRepository.save(cj3);
        assertThat(cj3.getSpecialLease().getMonthlyRent()).isEqualTo(9_000_000L);
        assertThat(settlementService.effectiveMonthlyRent(p, cj3)).isEqualTo(9_900_000L);

        // 2) P2-2: 도시 시너지가 있는 월세 1,000만 공공임대의 리모델링 비교(1,980만 -> 2,079만)
        var comp = settlementService.buildingRentComparison(p, cj1, 1_000_000_000L, 80_000_000L);
        assertThat(comp.currentNet()).isEqualTo(19_800_000L);
        assertThat(comp.remodeledNet()).isEqualTo(20_790_000L);

        // 3) P2-3: 특화 건물에 일반 임대 설정(월세 조정·반전세) 직접 호출 차단
        String rentMsg = gameService.adjustBuildingRent(p.getId(), cj1.getId(), 15);
        String depMsg = gameService.toggleBuildingDepositMode(p.getId(), cj1.getId(), true);
        assertThat(rentMsg).contains("특화 운영사업");
        assertThat(depMsg).contains("특화 운영사업");
        OwnedBuilding reloadedCj1 = buildingRepository.findById(cj1.getId()).orElseThrow();
        assertThat(reloadedCj1.getRentAdjustmentPercent()).isZero();
        assertThat(reloadedCj1.isDepositMode()).isFalse();

        // 4) P2-1: 보유 건물 비교(/buildings/overview)에서 특화 건물이 공실이 아닌 특화 업종 + 수익으로 렌더링
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        String overviewHtml = mockMvc.perform(get("/buildings/overview").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(overviewHtml).contains("공공임대 운영중");
        assertThat(overviewHtml).contains("data-rent=\"22000000\"");

        // 시너지 해제 후 특수임대 정산 월세가 900만으로 복귀하는지 재확인
        gameService.revertToGeneralLease(p.getId(), cj2.getId());
        assertThat(settlementService.effectiveMonthlyRent(p, cj3)).isEqualTo(9_000_000L);
    }

    @Test
    void smartphoneWalletCreditSpecializedQuotaProactiveReportsAndInstantUpgrade() throws Exception {
        Player p = playerRepository.save(new Player("phone_ext_p1", "pw-hash"));
        p.completeStory();
        p.addCash(80_000_000_000L);
        p.addReputation(50_000_000);
        playerRepository.save(p);

        OwnedBuilding cj1 = addBuilding(p, "청주", 1, "청주특화1", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj2 = addBuilding(p, "청주", 2, "청주담보2", 1_000_000_000L, 10_000_000L);
        OwnedBuilding cj3 = addBuilding(p, "청주", 3, "청주일반3", 1_000_000_000L, 10_000_000L);
        gameService.convertToSpecializedBusiness(p.getId(), cj1.getId(), SpecializedBusinessType.PUBLIC_RENTAL);
        secretaryRepository.save(new OwnedSecretary(p, "secretary-1", 0));

        // 특화 <-> 담보 상호 배타 검증: 특화 건물은 담보대출 불가
        assertThat(gameService.borrowAgainstBuilding(p.getId(), cj1.getId(), 1_000_000L))
                .contains("담보로 설정할 수 없습니다");

        // 고금리(4.8%) 대출 1건(LTV 35% 이하) + 대출 상환으로 즉시 신용등급 상승(AAA) 알림 트리거 확인
        Loan highLoan = loanRepository.save(new Loan(p, cj2, 10_000_000L, 480));
        // 담보 건물은 특화 운영사업 전환 불가
        var blockedSpec = gameService.convertToSpecializedBusiness(p.getId(), cj2.getId(), SpecializedBusinessType.COMMERCIAL_DISTRICT);
        assertThat(blockedSpec.succeeded()).isFalse();
        assertThat(blockedSpec.message()).contains("담보대출이 설정된 건물");

        gameService.repayLoanPartial(p.getId(), highLoan.getId(), 1_000_000L);
        Player reloaded = playerRepository.findById(p.getId()).orElseThrow();
        assertThat(reloaded.getPendingCreditGradeNotice()).contains("AAA");
        // 동일 등급에서 추가 부분상환을 해도 미열람 상승 알림이 즉시 사라지지 않아야 함
        gameService.repayLoanPartial(p.getId(), highLoan.getId(), 1_000_000L);
        assertThat(playerRepository.findById(p.getId()).orElseThrow().getPendingCreditGradeNotice()).contains("AAA");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        String html = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        // 지갑 앱: 개인 신용등급 + 추가 담보대출 가능액
        assertThat(html).contains("개인 신용등급", "추가 담보대출 가능액");
        // 부동산 앱: 특화 인허가 현황 + 건물 딥링크 속성
        assertThat(html).contains("특화 인허가 · 청주 1/2 · 전국 1/12");
        assertThat(html).contains("data-phone-building-id=\"" + cj1.getId() + "\"");
        assertThat(html).contains("data-phone-deep-link=\"SPECIALIZED\"");
        // 비서 능동 보고: 무담보 일반 건물(cj3) 기준 시너지 직전 + 일괄 갈아타기 절감 + 홈 문자 요약
        assertThat(html).contains("data-phone-proactive-reports");
        assertThat(html).contains("proactive-synergy|청주|" + cj3.getId());
        assertThat(html).contains("proactive-refi|AAA|1|");
        assertThat(html).contains("data-brief-notify-key=\"chat-unread-brief\"");
        // 주식 알림함 동적 목표가 컨테이너 + 홈 브리핑 notifyKey 동기화 속성
        assertThat(html).contains("data-phone-stock-dynamic-alerts");
        assertThat(html).contains("data-brief-notify-key=");

        // 코덱스 P2-5: 유일한 무담보 일반 건물(cj3)이 특별임대 제안 중이면 시너지 추천 능동 보고에서 제외됨
        cj3.offerSpecialLease(p.getElapsedDays() + 10, 10_000_000L, 6, "ENTERPRISE", 90, 0, false);
        buildingRepository.save(cj3);
        String htmlWithOffer = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlWithOffer).doesNotContain("proactive-synergy|청주|" + cj3.getId());
    }

    @Test
    void tenantLeavingAfterNoticeIsNamedInTheRecord() {
        for (long deposit : new long[]{0L, 10_000_000L}) {
            Player p = newPlayer("tenant_leave_" + deposit, 100_000_000L, 0);
            OwnedBuilding b = buildingRepository.save(new OwnedBuilding(p, "청주", 1, "원룸", "사창동 원룸", 30_000_000L, 30_000_000L, 375_000L, 0));
            b.moveIn(p.getElapsedDays());
            b.holdDeposit(deposit);
            b.startMoveOutNotice(1);
            var tenant = gameService.tenantStory(p, b);

            settlementService.runDailySettlement(p);

            assertThat(monthlyRecordRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(p, 0))
                    .filteredOn(r -> r.getTitle().contains("퇴거"))
                    .singleElement()
                    .satisfies(r -> assertThat(r.getMemo()).isEqualTo(tenant.name() + " · " + tenant.leaveReason() + (deposit > 0L ? " · 현금 반환 완료" : "")));
        }
    }
}
