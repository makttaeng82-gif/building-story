package com.game.buildingstory.service;

import com.game.buildingstory.domain.*;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static com.game.buildingstory.service.PhoneRecords.*;

@Service
@Transactional
public class PhoneRecordService {
    private final PlayerRepository players;
    private final EntityManager em;
    private final BigInvestorInterviewService interviews;
    private final MoneyText money;

    public PhoneRecordService(PlayerRepository players, EntityManager em,
                              BigInvestorInterviewService interviews, MoneyText money) {
        this.players = players;
        this.em = em;
        this.interviews = interviews;
        this.money = money;
    }

    /** 첫 요청에서 만료 자료 정리나 거래보다 먼저 완료한다. */
    public void prepare(long playerId) {
        if (!players.existsByIdAndRecordsSinceDayIsNull(playerId)) return;
        Player p = players.findByIdForUpdate(playerId).orElseThrow();
        if (p.getRecordsSinceDay() != null) return;
        AssetMonthRecord prior = null;
        for (var row : em.createQuery("select m from AssetMonthRecord m where m.player=:p order by m.periodIndex",
                AssetMonthRecord.class).setParameter("p", p).getResultList()) {
            assets(p, row, prior);
            prior = row;
        }
        for (String order : List.of("desc", "asc")) {
            em.createQuery("select t from StockTradeHistory t where t.player=:p and t.tradeType='매도' "
                            + (order.equals("desc") ? "and t.realizedProfit > 0 " : "and t.realizedProfit < 0 ")
                            + "order by t.realizedProfit " + order + ", t.id", StockTradeHistory.class)
                    .setParameter("p", p).setMaxResults(1).getResultList()
                    .forEach(t -> trade(p, t.getRealizedProfit(), t.getStockName(), t.getQuantity(), t.getElapsedDays()));
        }
        if (!p.isEmployed()) first(p, First.LEAVE, 0);
        if (!p.canClaimGovernmentCityGrant("서울")) first(p, First.SEOUL, 0);
        if (p.isStockContentUnlocked()) first(p, First.STOCK, 0);
        for (var iv : em.createQuery("select i from BigInvestorInterview i where i.player=:p order by i.id",
                BigInvestorInterview.class).setParameter("p", p).getResultList()) {
            if (iv.getStatus() == BigInvestorInterview.Status.ACTIVE || iv.getStatus() == BigInvestorInterview.Status.FINISHED) {
                first(p, First.INTERVIEW, iv.getFirstAnsweredDay() == null ? 0 : iv.getFirstAnsweredDay());
            }
            if (iv.getStatus() == BigInvestorInterview.Status.FINISHED && iv.getFinishedDay() != null) {
                interviews.savePhoneResult(p, iv);
            }
        }
        em.createQuery("select c from PlayerCompany c where c.player=:p", PlayerCompany.class)
                .setParameter("p", p).getResultList().forEach(c -> importCompany(p, c));
        p.finishRecordImport();
    }

    private void importCompany(Player p, PlayerCompany c) {
        first(p, First.COMPANY, c.getEstablishedElapsedDay());
        if (c.getListedElapsedDay() != null) first(p, First.IPO, c.getListedElapsedDay());
        if (c.getGlobalBranchCount() > 0 || em.createQuery(
                "select b from CompanyOverseasBranch b where b.company=:c", CompanyOverseasBranch.class)
                .setParameter("c", c).getResultList().stream().anyMatch(CompanyOverseasBranch::isOperating)) {
            first(p, First.BRANCH, 0);
        }
        if (c.getRivalRecord().getAwardWins() > 0) first(p, First.AWARD, 0);
        em.createQuery("select m from CompanyMonthlySettlement m where m.company=:c order by m.periodIndex",
                CompanyMonthlySettlement.class).setParameter("c", c).getResultList()
                .forEach(row -> revenue(p, c.getCompanyName(), row));
        var peaks = em.createQuery("""
                select v.enterpriseValue, q.endingPeriodIndex from CompanyValuationSnapshot v, CompanyQuarterlyReport q
                where v.company=:c and q.company=:c and v.quarterSequence=q.quarterSequence
                order by v.enterpriseValue desc, v.quarterSequence
                """, Object[].class).setParameter("c", c).setMaxResults(1).getResultList();
        for (Object[] row : peaks) {
            int period = (int) row[1];
            best(p, Kind.VALUE, (long) row[0], GameCalendar.elapsedDay(period / 12 + 1, period % 12 + 1, 1),
                    c.getCompanyName());
        }
    }

    public record Card(String key, String category, String title, String value, String tone, String detail,
                       String date, String previous, String note, boolean unread, String version, boolean article) {}
    public record Milestone(String key, String title, String date) {}
    public record Page(List<Card> records, List<Milestone> milestones) {}

    @Transactional(readOnly = true)
    public Page page(long id) {
        Player p = players.findById(id).orElseThrow();
        var cards = Arrays.stream(Kind.values()).map(k -> card(p, k))
                .sorted(Comparator.comparingLong((Card c) -> Long.parseLong(c.version())).reversed()).toList();
        var milestones = Arrays.stream(First.values()).filter(k -> p.phoneRecord(k.name()) != null)
                .sorted(Comparator.comparingInt((First k) -> p.phoneRecord(k.name()).day()).reversed()
                        .thenComparingLong(k -> p.phoneRecord(k.name()).revision()))
                .map(k -> {
                    PhoneRecord row = p.phoneRecord(k.name());
                    boolean partial = p.getRecordsSinceDay() != null && p.getRecordsSinceDay() > 1
                            && row.day() >= p.getRecordsSinceDay()
                            && (k == First.INTERVIEW || k == First.AUCTION || k == First.PURCHASE);
                    return new Milestone(k.name(), partial ? "기록 시작 후 " + k.title : k.title, row.date());
                }).toList();
        return new Page(cards, milestones);
    }

    private Card card(Player p, Kind k) {
        PhoneRecord row = p.phoneRecord(k.name());
        String note = switch (k) {
            case SALE -> "리모델링비 제외";
            case HITS -> "확신을 유지한 인터뷰 중 성공한 횟수";
            case BEST, WORST -> "발표일 손익 · 배당 제외";
            default -> "";
        };
        if (p.getRecordsSinceDay() != null && p.getRecordsSinceDay() > 1) {
            String period = switch (k) {
                case SALE, BID, DISCOUNT, SHARE -> GameCalendar.dateText(p.getRecordsSinceDay()) + "부터 기록";
                default -> "남아 있는 기록 기준";
            };
            note = note.isEmpty() ? period : note + " · " + period;
        }
        if (row == null) {
            String hint = switch (k) {
                case WEALTH, GROWTH, RENT -> "매월 1일 정산 때 기록돼요.";
                case SALE -> "건물을 팔아 이익이 나면 기록돼요.";
                case BID, DISCOUNT -> "경매로 건물을 인수하면 기록돼요.";
                case GAIN, LOSS -> "주식을 팔면 기록돼요.";
                case BEST, WORST, HITS -> "인터뷰 결과가 나오면 기록돼요.";
                case VALUE -> "분기 기업가치가 나오면 기록돼요.";
                default -> "기업 월 정산 때 기록돼요.";
            };
            return new Card(k.name(), k.category, k.title, "", "plain", hint, "", "", note, false, "0", false);
        }
        String tone = switch (k) {
            case GROWTH, SALE, GAIN, BEST, RENT -> "up";
            case WORST, LOSS -> "down";
            default -> "plain";
        };
        boolean hits = k == Kind.HITS;
        String value = hits ? row.score().longValueExact() + " / " + row.detail() + "회" : amount(k, row.score(), tone);
        String previous = hits || row.previous() == null ? "" : "이전 기록 " + amount(k, row.previous(), tone);
        return new Card(k.name(), k.category, k.title, value, tone, hits ? "" : row.detail(), row.date(),
                previous, note, row.unread(), Long.toString(row.revision()), row.article() != null);
    }

    private String amount(Kind k, BigDecimal value, String tone) {
        if (k == Kind.SHARE || k == Kind.DISCOUNT) {
            return value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
        }
        String text = money.formatKoreanExact(value.longValueExact()).replace('-', '−');
        return "up".equals(tone) ? "+" + text : text;
    }

    @Transactional(readOnly = true)
    public Optional<BigInvestorInterviewView.ArticleView> article(long id, String key) {
        return players.findById(id).map(p -> p.phoneRecord(key)).map(PhoneRecord::article).map(PhoneRecords::article);
    }

    public int read(long id, List<String> seen) {
        Player p = players.findByIdForUpdate(id).orElseThrow();
        for (String token : seen) {
            int separator = token.indexOf(':');
            if (separator > 0) p.readPhoneRecord(token.substring(0, separator), token.substring(separator + 1));
        }
        return p.getUnreadRecordCount();
    }
}
