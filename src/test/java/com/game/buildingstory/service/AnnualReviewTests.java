package com.game.buildingstory.service;

import com.game.buildingstory.domain.*;
import com.game.buildingstory.repo.*;
import com.game.buildingstory.web.GameController;
import com.game.buildingstory.web.SessionKeys;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:annual-review-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class AnnualReviewTests {
    @Autowired PlayerRepository players;
    @Autowired PlayerCompanyRepository companies;
    @Autowired CompanyMonthlySettlementRepository months;
    @Autowired AnnualReviewRepository reports;
    @Autowired AnnualReviewService reviews;
    @Autowired SettlementService settlement;
    @Autowired GameService game;
    @Autowired GameController controller;
    @Autowired EntityManager em;
    @MockitoBean AssetYearService assets;

    private Player player() {
        var player = players.save(new Player("report" + System.nanoTime(), "test"));
        while (player.getYear() < 2) player.advanceDay();
        when(assets.completedYear(player, 1)).thenReturn(new AssetYearSummary(1, 0, 0, 0, 0, 0, 0, 0, null, List.of()));
        return player;
    }

    @Test
    void gradesAndHintsUseInclusiveThresholds() {
        for (int n : new int[]{1, 2, 3, 4}) {
            int a = n < 2 ? 15 : 8;
            int s = n < 4 ? 35 : 20;
            assertThat(SettlementService.annualReportGrade(-0.01, n)).isEqualTo("C");
            assertThat(SettlementService.annualReportGrade(0, n)).isEqualTo("B");
            assertThat(SettlementService.annualReportGrade(a - .01, n)).isEqualTo("B");
            assertThat(SettlementService.annualReportGrade(a, n)).isEqualTo("A");
            assertThat(SettlementService.annualReportGrade(s - .01, n)).isEqualTo("A");
            assertThat(SettlementService.annualReportGrade(s, n)).isEqualTo("S");
            assertThat(AnnualReviewService.next("B", n)).contains(a + "% 이상");
            assertThat(AnnualReviewService.next("A", n)).contains(s + "% 이상");
            assertThat(AnnualReviewService.next("S", n)).isEmpty();
        }
        assertThat(java.util.stream.IntStream.rangeClosed(0, 4).mapToObj(CompanyAnnualReviewService::grade))
                .containsExactly("C", "C", "B", "A", "S");
        assertThat(CompanyAnnualReviewService.increased(1100, 12, 300, 3)).isFalse();
        assertThat(CompanyAnnualReviewService.increased(1200, 12, 300, 3)).isFalse();
        assertThat(CompanyAnnualReviewService.increased(1201, 12, 300, 3)).isTrue();
    }

    @Test
    void personalOnlyOnce() {
        var p = player();
        settlement.runDailySettlement(p);
        settlement.runDailySettlement(p);
        var view = reviews.find(p, 1, null);
        assertThat(view.company()).isNull();
        assertThat(view.personal().facts()).hasSize(1);
        assertThat(view.personal().comment()).isNull();
        assertThat(view.personal().moments()).isEmpty();
        verify(assets, times(1)).completedYear(p, 1);
        assertThat(reports.count()).isOne();
    }

    @Test
    void deletingPlayerCascadesToPreviouslyIssuedReports() {
        var other = players.save(new Player("cascade" + System.nanoTime(), "test"));
        reports.saveAndFlush(new AnnualReview(other, 1, null, "{}"));
        em.clear();
        players.deleteById(other.getId());
        em.flush();
        assertThat(reports.count()).isZero();
    }

    @Test
    void oldSummaryKeepsItsGradeAndOmitsInventedDetails() {
        var p = player();
        var old = "1|A|900000000|100000000|125|3|5000000|행복빌라|2000000";
        p.issueAnnualReport(1, 900000000, old);
        assertThat(reviews.find(p, 1, game.annualReportView(p)).company()).isNull();
        p.issueAnnualReport(2, 900000000, "2" + old.substring(1)
                + new CompanyAnnualResult("중견기업", 3, 456, -50, 20, null, 400, true, true).serialize());
        var view = reviews.find(p, 2, game.annualReportView(p));
        assertThat(view.personal().grade()).isEqualTo("A");
        assertThat(view.personal().moments()).isEmpty();
        assertThat(view.company().grade()).isNull();
        assertThat(view.company().revenue()).isEqualTo(456);
        assertThat(view.company().checks()).isEmpty();
        assertThat(view.company().comment()).isNull();
        p.clearPendingAnnualReport();
        assertThat(reviews.find(p, 2, game.annualReportHistory(p).getFirst())).isEqualTo(view);
    }

    @Test
    void awardAndShortYearAreFrozenAfterReload() {
        var p = player();
        var c = companies.save(new PlayerCompany(p, "결산 AI", "플랫폼", 800_000_000_000L, 799_700_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, 1));
        c.updateMarketResult(20_000_000L, 30.0, 3_000_000L, 0, 0, 100L);
        c.getRivalRecord().recordAward(1, List.of(new CompanyRivalRecord.AwardScore(CompanyAward.OURS, 100)), true);
        for (int i = 10; i <= 12; i++) {
            var m = new CompanyMonthlySettlement(c, i, i / 12 + 1, i % 12 + 1,
                    100, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 10, 0, 0, 0, 10, 0, 0, 0);
            ReflectionTestUtils.setField(m, "paidUsers", 3_000_000L);
            months.save(m);
        }
        var away = new OwnedSecretary(p, "secretary-3", 1);
        away.takeLeave();
        em.persist(away);
        em.persist(new OwnedSecretary(p, "secretary-5", 1));
        when(assets.completedYear(p, 1)).thenReturn(new AssetYearSummary(1, 9, 4, 500, -30, 0, 0, 0,
                new AssetYearSummary.TopBuilding("행복빌라", "/test.png", 500), List.of()));
        settlement.runDailySettlement(p);
        var view = reviews.find(p, 1, null);
        assertThat(view.company().grade()).isEqualTo("S");
        assertThat(reviews.companyGrades(p)).containsEntry(1, "S");
        assertThat(view.company().facts().getFirst().note()).contains("3개월");
        assertThat(view.company().moments()).anyMatch(m -> m.text().contains("대상"));
        assertThat(view.company().moments()).hasSizeLessThanOrEqualTo(3);
        assertThat(view.personal().facts().getFirst().note()).isEqualTo("4월부터 기록");
        assertThat(view.personal().image()).isEqualTo("/test.png");
        assertThat(view.personal().comment().name()).isEqualTo("김채린");
        assertThat(view.company().comment().name()).isEqualTo("김채린");
        p.clearPendingAnnualReport();
        em.flush();
        em.clear();
        assertThat(reviews.find(players.findById(p.getId()).orElseThrow(), 1, null)).isEqualTo(view);
    }

    @Test
    void partialPreviousYearAndPastAwardDoNotInflateGrade() {
        var p = player();
        while (p.getYear() < 3) p.advanceDay();
        var c = companies.save(new PlayerCompany(p, "결산 AI", "플랫폼", 800_000_000_000L, 799_700_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, 1));
        c.getRivalRecord().recordAward(1, List.of(new CompanyRivalRecord.AwardScore(CompanyAward.OURS, 100)), true);
        c.recordListing(GameCalendar.elapsedDay(2, 3, 4));
        for (int i = 10; i <= 24; i++) {
            var m = new CompanyMonthlySettlement(c, i, i / 12 + 1, i % 12 + 1,
                    i <= 12 ? 100 : 90, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 10, 0, 0, 0, 10, 0, 0, 0);
            ReflectionTestUtils.setField(m, "paidUsers", 1_000_000L);
            months.save(m);
        }
        when(assets.completedYear(p, 2)).thenReturn(new AssetYearSummary(2, 0, 0, 0, 0, 0, 0, 0, null, List.of()));
        settlement.runDailySettlement(p);
        var page = reviews.find(p, 2, null).company();
        assertThat(page.revenueChange()).isNull();
        assertThat(page.checks().getFirst().met()).isFalse();
        assertThat(page.checks().getLast().met()).isFalse();
        assertThat(page.facts().getFirst().note()).contains("작년 3개월");
        assertThat(page.moments()).containsExactly(new AnnualReviewView.Moment("3월", "주식시장에 상장했어요"));
    }

    @Test
    void datedBranchMoveAndCompletedModelUseRecordedMonths() {
        var p = player();
        var c = companies.save(new PlayerCompany(p, "기록 AI", "플랫폼", 800_000_000_000L, 799_700_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, 1));
        ReflectionTestUtils.setField(c, "globalBranchCount", 1);
        ReflectionTestUtils.setField(c, "modelGeneration", 2);
        em.persist(new CompanyNewsArticle(c, "global-branch-TOKYO", CompanyNewsCategory.MARKET,
                "첫 지사", "개소", "공시", 3, GameCalendar.elapsedDay(1, 3, 1)));
        c.recordHeadquartersMove(GameCalendar.elapsedDay(1, 4, 10));
        var project = new CompanyProductProject(c, CompanyProductImprovementType.NEXT_GENERATION_MODEL,
                CompanyDevelopmentDirection.BALANCED, 100, 100, 1);
        project.advanceMonth(100);
        project.complete(GameCalendar.elapsedDay(1, 5, 20), 90);
        em.persist(project);
        reviews.save(p, 1, "B", 5000, 0, 0, List.of(),
                new CompanyAnnualResult("창업", 6, 100, 30, 20, null, 0, false, false));
        assertThat(reviews.find(p, 1, null).company().moments()).extracting(AnnualReviewView.Moment::when)
                .containsExactly("3월", "4월", "5월");
    }

    @Test
    void commentsRotateAndDoNotChangeOnRepeatedSave() {
        var p = player();
        em.persist(new OwnedSecretary(p, "secretary-5", 1));
        reviews.save(p, 1, "B", 100, 5, 5, List.of(), null);
        var first = reviews.find(p, 1, null);
        reviews.save(p, 1, "A", 999, 100, 40, List.of(), null);
        assertThat(reviews.find(p, 1, null)).isEqualTo(first);
        when(assets.completedYear(p, 2)).thenReturn(new AssetYearSummary(2, 0, 0, 0, 0, 0, 0, 0, null, List.of()));
        reviews.save(p, 2, "B", 105, 5, 5, List.of(), null);
        assertThat(reviews.find(p, 2, null).personal().comment().text()).isNotEqualTo(first.personal().comment().text());
    }

    @Test
    void replayIsScopedToCurrentPlayer() {
        var p = player();
        settlement.runDailySettlement(p);
        var session = new MockHttpSession();
        var model = new ExtendedModelMap();
        assertThatThrownBy(() -> controller.annualReport(1, session, model))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        session.setAttribute(SessionKeys.PLAYER_ID, player().getId());
        assertThatThrownBy(() -> controller.annualReport(1, session, model))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        assertThat(controller.annualReport(1, session, model)).contains("pages(", "replay=true");
        assertThat(model.get("review")).isEqualTo(reviews.find(p, 1, null));
    }
}
