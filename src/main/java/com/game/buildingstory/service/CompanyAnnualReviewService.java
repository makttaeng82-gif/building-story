package com.game.buildingstory.service;

import com.game.buildingstory.domain.*;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.service.AnnualReviewView.*;
import com.game.buildingstory.web.MoneyText;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

import static com.game.buildingstory.service.AnnualReviewService.*;

/** 1월 결산 발행 때만 회사 성적과 날짜가 남은 기록을 모은다. */
@Service
class CompanyAnnualReviewService {
    private final PlayerCompanyRepository companies;
    private final CompanyHeadquartersRepository headquarters;
    private final EntityManager em;
    private final MoneyText money;

    CompanyAnnualReviewService(PlayerCompanyRepository companies, CompanyHeadquartersRepository headquarters,
                               EntityManager em, MoneyText money) {
        this.companies = companies;
        this.headquarters = headquarters;
        this.em = em;
        this.money = money;
    }

    CompanyPage page(Player player, int year, CompanyAnnualResult result, List<SecretarySpec> team, Comment last) {
        var company = companies.findByPlayer(player).orElseThrow();
        int level = headquarters.findByCompany(company).map(h -> h.getTier().getLevel()).orElse(1);
        int start = (year - 1) * 12;
        // 직전 결산일까지의 12회와 이번 결산일까지의 12회. 월별 이용자 기록도 한 번에 읽는다.
        var months = em.createQuery("""
                select m from CompanyMonthlySettlement m where m.company = :company
                and m.periodIndex > :from and m.periodIndex <= :to order by m.periodIndex
                """, CompanyMonthlySettlement.class).setParameter("company", company)
                .setParameter("from", start - 12).setParameter("to", start + 12).getResultList();
        var previous = months.stream().filter(m -> m.getPeriodIndex() <= start).toList();
        long before = previous.stream().mapToLong(CompanyMonthlySettlement::getTotalRevenue).sum();
        int count = previous.size();
        boolean shortYear = result.months() < 12 || (count > 0 && count < 12);
        boolean first = count == 0 && em.createQuery("""
                select count(m) from CompanyMonthlySettlement m where m.company = :company and m.periodIndex <= :start
                """, Long.class).setParameter("company", company).setParameter("start", start).getSingleResult() == 0;
        boolean salesUp = count > 0 ? increased(result.revenue(), result.months(), before, count)
                : first && result.revenue() > 0;
        Long users = result.previousPaidUsers();
        boolean usersUp = users == null ? first && result.paidUsers() > 0 : result.paidUsers() > users;
        boolean won = company.getRivalRecord().awards().stream()
                .anyMatch(a -> a.year() == year && CompanyAward.OURS.equals(a.winner()));
        var checks = List.of(new Check(count > 0 && shortYear ? "월평균 매출 증가" : "매출 증가", salesUp),
                new Check("이용자 증가", usersUp), new Check("흑자", result.operatingProfit() > 0),
                new Check("대상 수상·승급", won || result.promoted()));
        String grade = grade(checks.stream().filter(Check::met).count());
        String note = result.months() < 12 ? result.months() + "개월 정산" : "";
        if (count > 0 && shortYear) note = "올해 " + result.months() + "개월·작년 " + count + "개월, 월평균 매출로 비교";
        if (count == 0 && !first) note += (note.isEmpty() ? "" : " · ") + "작년 매출 기록 없음";
        if (first) note = (note.isEmpty() ? "" : note + " · ") + "첫해는 0부터 비교";
        Long delta = count == 0 || shortYear ? null : result.revenue() - before;
        String userNote = users == null ? (first ? "" : "작년 이용자 기록 없음") : "작년보다 " + (users > result.paidUsers() ? "−" : users < result.paidUsers() ? "+" : "")
                + CompanyGuidanceService.people(Math.abs(result.paidUsers() - users));
        var facts = List.of(new Fact("영업이익", signedWon(result.operatingProfit()), note, tone(result.operatingProfit())),
                new Fact("유료 이용자", CompanyGuidanceService.people(result.paidUsers()), userNote, ""),
                new Fact("기업가치", result.enterpriseValue() > 0 ? won(result.enterpriseValue()) : "산정 전", "", ""));
        var records = moments(company, year, result, won, months);
        String amount = money.format(result.revenue());
        String spoken = won(result.revenue());
        Comment comment = won ? say(team, "secretary-2", last, "올해의 AI 기업 대상을 받았어요!", "올해 대상은 우리 회사가 차지했어요!")
                : say(team, "secretary-2", last, "올해 매출은 " + spoken + "이에요.", "올해 매출을 모아 보니 " + spoken + "이네요.");
        return new CompanyPage(company.getCompanyName(), grade, label(grade), "/assets/hq/hq-lv" + level + ".png",
                result.revenue(), amount, delta, delta == null ? "" : signed(money, delta), checks, facts, records, comment);
    }

    static boolean increased(long revenue, int months, long previous, int previousMonths) {
        return BigInteger.valueOf(revenue).multiply(BigInteger.valueOf(previousMonths))
                .compareTo(BigInteger.valueOf(previous).multiply(BigInteger.valueOf(months))) > 0;
    }

    static String grade(long count) {
        return switch ((int) count) { case 4 -> "S"; case 3 -> "A"; case 2 -> "B"; default -> "C"; };
    }

    private List<Moment> moments(PlayerCompany company, int year, CompanyAnnualResult result, boolean won,
                                 List<CompanyMonthlySettlement> months) {
        var events = new ArrayList<Moment>();
        add(events, year, company.getListedElapsedDay(), "주식시장에 상장했어요");
        if (result.promoted()) events.add(new Moment("올해", result.stageName() + " 단계로 승급했어요"));
        if (won) events.add(new Moment(CompanyAward.MONTH + "월", "올해의 AI 기업 대상을 받았어요"));
        if (events.size() < 3 && company.getGlobalBranchCount() > 0) {
            var dates = em.createQuery("""
                    select n.occurredElapsedDay from CompanyNewsArticle n where n.company = :company
                    and n.eventKey like 'global-branch-%' order by n.id
                    """, Integer.class).setParameter("company", company).getResultList();
            if (dates.size() == company.getGlobalBranchCount() && !dates.contains(null)) {
                add(events, year, dates.stream().min(Integer::compareTo).orElseThrow(), "첫 해외 지사를 열었어요");
            }
        }
        add(events, year, company.getHeadquartersMovedElapsedDay(), "본사를 이전했어요");
        if (events.size() < 3 && company.getModelGeneration() > 1) {
            Integer day = em.createQuery("""
                    select min(p.completedElapsedDay) from CompanyProductProject p where p.company = :company
                    and p.status = :done and p.improvementType = :type and p.completedElapsedDay between :start and :end
                    """, Integer.class).setParameter("company", company).setParameter("done", CompanyProductProjectStatus.COMPLETED)
                    .setParameter("type", CompanyProductImprovementType.NEXT_GENERATION_MODEL)
                    .setParameter("start", GameCalendar.elapsedDay(year, 1, 1))
                    .setParameter("end", GameCalendar.elapsedDay(year, 12, 31)).getSingleResult();
            add(events, year, day, "새 AI 모델을 내놓았어요");
        }
        if (events.size() < 3) {
            long previousPeak = em.createQuery("""
                    select coalesce(max(m.paidUsers), 0L) from CompanyMonthlySettlement m
                    where m.company = :company and m.gameYear < :year
                    """, Long.class).setParameter("company", company).setParameter("year", year).getSingleResult();
            for (int target : new int[]{3000, 1000, 500, 100}) {
                if (previousPeak >= target * 10_000L) break;
                var reached = months.stream().filter(m -> m.getGameYear() == year && m.getPaidUsers() != null
                        && m.getPaidUsers() >= target * 10_000L).findFirst();
                if (reached.isPresent()) {
                    events.add(new Moment(reached.get().getGameMonth() + "월", "유료 이용자 " + target + "만 명을 달성했어요"));
                    break;
                }
            }
        }
        return events.stream().limit(3).sorted(java.util.Comparator.comparingInt(m ->
                m.when().equals("올해") ? 13 : Integer.parseInt(m.when().replace("월", "")))).toList();
    }

    private static void add(List<Moment> events, int year, Integer day, String text) {
        if (day != null && day > 0 && GameCalendar.year(day) == year) {
            events.add(new Moment(GameCalendar.month(day) + "월", text));
        }
    }
}
