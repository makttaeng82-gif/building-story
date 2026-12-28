package com.game.buildingstory.service;

import com.game.buildingstory.domain.AssetMonthRecord;
import com.game.buildingstory.domain.CompanyValuationSnapshot;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 자산 흐름 창에 보여 줄 글자를 만든다. */
@Service
public class AssetFlowService {
    private static final int CAUSE_LIMIT = 3;
    private static final long JO = 1_000_000_000_000L;
    private static final long EOK = 100_000_000L;
    private static final long MAN = 10_000L;

    private final AssetYearService assetYears;
    private final MonthlyRecordRepository records;
    private final StockTradeHistoryRepository trades;
    private final PlayerCompanyRepository companies;
    private final CompanyValuationSnapshotRepository valuations;
    private final CompanyIpoService ipo;
    private final CompanyHeadquartersService headquarters;

    public AssetFlowService(AssetYearService assetYears, MonthlyRecordRepository records,
                            StockTradeHistoryRepository trades, PlayerCompanyRepository companies,
                            CompanyValuationSnapshotRepository valuations, CompanyIpoService ipo,
                            CompanyHeadquartersService headquarters) {
        this.assetYears = assetYears;
        this.records = records;
        this.trades = trades;
        this.companies = companies;
        this.valuations = valuations;
        this.ipo = ipo;
        this.headquarters = headquarters;
    }

    /** 다음에 받을 돈과 낼 돈. 나갈 돈은 음수다. */
    public record Expected(long rent, long jobSalary, long staffSalary, long loanInterest) {}

    @Transactional(readOnly = true)
    public AssetFlowView view(Player player, long netWorth, Expected expected,
                              List<GameService.AnnualReportView> reports, Map<Integer, String> companyGrades) {
        return new AssetFlowView(plain(netWorth) + "원", lastMonth(assetYears.lastMonth(player)),
                stake(companies.findByPlayer(player).orElse(null)), month(player, expected),
                reports.stream().map(report -> new AssetFlowView.PastYear(report.year(), plain(report.netWorth()) + "원",
                        signed(report.growthAmount()), report.growthPositive(), report.grade(),
                        companyGrades.get(report.year()))).toList());
    }

    private AssetFlowView.Change lastMonth(AssetMonthRecord row) {
        if (row == null) return null;
        List<Amount> causes = nonZero(List.of(
                new Amount("월세 수입", row.getRent()),
                new Amount(row.getBuildingValue() < 0 ? "건물값 하락" : "건물값 상승", row.getBuildingValue()),
                new Amount(row.getStockProfit() < 0 ? "주식 손실" : "주식 이익", row.getStockProfit()),
                new Amount("회사 배당", row.getCompanyDividend()),
                new Amount("월급·지원금", row.getOtherIncome()),
                new Amount("급여·수리비", row.getUpkeep()),
                new Amount("리모델링·공사비", row.getRemodel()),
                new Amount("경매 비용·위약금", row.getBuildingCost()),
                new Amount("대출이자", row.getInterest()),
                new Amount("선물·사치품·기부", row.getLiving()))).stream()
                .sorted(Comparator.comparingLong((Amount cause) -> Math.abs(cause.value())).reversed())
                .toList();
        List<Amount> top = causes.stream().limit(CAUSE_LIMIT).toList();
        long rest = row.result() - top.stream().mapToLong(Amount::value).sum();
        long largest = top.isEmpty() ? 1L : Math.abs(top.getFirst().value());
        int month = GameCalendar.month(row.getElapsedDays());
        return new AssetFlowView.Change((month == 1 ? 12 : month - 1) + "월 1일 → " + month + "월 1일",
                signed(row.result()), tone(row.result()),
                top.stream().map(cause -> new AssetFlowView.Cause(cause.label(), signed(cause.value()), tone(cause.value()),
                        (int) Math.max(2, Math.round(Math.abs(cause.value()) * 100.0 / largest)))).toList(),
                rest == 0 ? null : "그 밖에 " + signed(rest),
                companyMoves(row.getCompanyOut(), row.getCompanyIn()));
    }

    private AssetFlowView.Stake stake(PlayerCompany company) {
        if (company == null) return null;
        var listed = ipo.listedCapitalActions(company);
        double value = listed != null
                ? (double) listed.currentPrice() * company.getPlayerShares()
                : valuations.findFirstByCompanyOrderByQuarterSequenceDesc(company)
                        .map(CompanyValuationSnapshot::getEnterpriseValue).orElse(0L)
                        * company.getPlayerOwnershipPercent() / 100.0;
        return new AssetFlowView.Stake(String.format(Locale.ROOT, "내 회사 지분 %.1f%%", company.getPlayerOwnershipPercent()),
                value < 1 ? "아직 평가 전" : "약 " + plain(Math.round(value)) + "원",
                headquarters.headquartersTier(company).getImagePath());
    }

    private AssetFlowView.Month month(Player player, Expected expected) {
        int firstDay = player.getElapsedDays() - player.getDay() + 1;
        List<MonthlyRecord> monthRecords = records
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, firstDay);
        Map<AssetRecordKind, Long> sums = AssetYearService.sumByKind(monthRecords);
        var monthTrades = trades.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, firstDay);
        long sold = monthTrades.stream().filter(trade -> "매도".equals(trade.getTradeType()))
                .mapToLong(trade -> trade.getRealizedProfit()).sum();
        long dividend = AssetYearService.tradeProfit(monthTrades) - sold;

        List<AssetFlowView.Group> groups = new ArrayList<>();
        long total = 0L;
        total += add(groups, "부동산",
                new Amount("월세 수입", sum(sums, AssetRecordKind.RENT)),
                new Amount("비서·관리인 월급", sum(sums, AssetRecordKind.PAY)),
                new Amount("수리비", sum(sums, AssetRecordKind.REPAIR)),
                new Amount("리모델링·공사비", sum(sums, AssetRecordKind.REMODEL)),
                new Amount("경매 비용·위약금", sum(sums, AssetRecordKind.BUILDING_COST)),
                new Amount("대출이자", sum(sums, AssetRecordKind.INTEREST)));
        total += add(groups, "주식",
                new Amount(sold < 0 ? "팔아서 난 손실" : "팔아서 번 돈", sold),
                new Amount("배당", dividend));
        total += add(groups, "내 회사", new Amount("받은 배당", sum(sums, AssetRecordKind.COMPANY_DIVIDEND)));
        total += add(groups, "그 밖에",
                new Amount("직장 월급", sum(sums, AssetRecordKind.JOB)),
                new Amount("정부 지원금", sum(sums, AssetRecordKind.SUPPORT)),
                new Amount("선물·사치품·기부", sum(sums, AssetRecordKind.LIVING)));
        // 돈의 자리만 바뀐 일은 손익이 아니라 색 없이 보여 주고 합계에 넣지 않는다.
        List<AssetFlowView.Row> moved = nonZero(List.of(
                new Amount("건물 매매", sum(sums, AssetRecordKind.BUILDING_TRADE)),
                new Amount("세입자 보증금", sum(sums, AssetRecordKind.DEPOSIT)),
                new Amount("대출 원금", sum(sums, AssetRecordKind.LOAN_PRINCIPAL)))).stream()
                .map(row -> new AssetFlowView.Row(row.label(), signed(row.value()), "")).toList();
        if (!moved.isEmpty()) {
            groups.add(new AssetFlowView.Group("자리만 옮긴 돈 · 합계에 넣지 않음", moved));
        }

        long companyIn = monthRecords.stream().filter(record -> AssetRecordKind.of(record) == AssetRecordKind.COMPANY_MOVE)
                .mapToLong(MonthlyRecord::getAmount).filter(amount -> amount > 0).sum();
        long companyOut = sum(sums, AssetRecordKind.COMPANY_MOVE) - companyIn;
        String period = player.getMonth() + "월 1일" + (player.getDay() == 1 ? "" : " ~ " + player.getDay() + "일");
        return new AssetFlowView.Month(period, signed(total) + (total == 0 ? "" : "원"), tone(total), groups,
                companyMoves(companyOut, companyIn),
                nonZero(List.of(
                        new Amount("1일 월세", expected.rent()),
                        new Amount("1일 직장 월급", expected.jobSalary()),
                        new Amount("15일 비서·관리인 월급", expected.staffSalary()),
                        new Amount("20일 대출이자", expected.loanInterest()))).stream()
                        .map(row -> new AssetFlowView.Row(row.label(), "약 " + signed(row.value()), tone(row.value()))).toList());
    }

    private static long add(List<AssetFlowView.Group> groups, String title, Amount... amounts) {
        List<AssetFlowView.Row> rows = nonZero(List.of(amounts)).stream()
                .map(row -> new AssetFlowView.Row(row.label(), signed(row.value()), tone(row.value()))).toList();
        if (!rows.isEmpty()) groups.add(new AssetFlowView.Group(title, rows));
        long total = 0L;
        for (Amount amount : amounts) total += amount.value();
        return total;
    }

    private static List<AssetFlowView.CompanyMove> companyMoves(long out, long in) {
        return nonZero(List.of(new Amount("회사에 넣은 돈", -out), new Amount("회사 지분을 판 돈", in))).stream()
                .map(move -> new AssetFlowView.CompanyMove(move.label(), plain(move.value()))).toList();
    }

    private static List<Amount> nonZero(List<Amount> amounts) {
        return amounts.stream().filter(amount -> amount.value() != 0L).toList();
    }

    private static long sum(Map<AssetRecordKind, Long> sums, AssetRecordKind kind) {
        return AssetYearService.sum(sums, kind);
    }

    private static String tone(long amount) {
        return amount > 0 ? "good" : amount < 0 ? "bad" : "";
    }

    static String signed(long amount) {
        return amount == 0 ? "0원" : (amount > 0 ? "+" : "−") + plain(Math.abs(amount));
    }

    /** 한눈에 읽히게 줄인다. 100억부터는 억, 그 아래는 소수 한 자리, 1억 아래는 만 단위다. */
    static String plain(long amount) {
        if (amount < 0) return "−" + plain(-amount);
        if (amount < MAN) return String.format(Locale.ROOT, "%,d", amount);
        long man = Math.round(amount / (double) MAN);
        if (man < EOK / MAN) return String.format(Locale.ROOT, "%,d만", man);
        long tenthEok = Math.round(amount / (EOK / 10.0));
        if (tenthEok < 1_000) {
            return tenthEok % 10 == 0 ? tenthEok / 10 + "억" : tenthEok / 10 + "." + tenthEok % 10 + "억";
        }
        long eok = Math.round(amount / (double) EOK);
        if (eok < JO / EOK) return String.format(Locale.ROOT, "%,d억", eok);
        long jo = eok / (JO / EOK);
        long rest = eok % (JO / EOK);
        return String.format(Locale.ROOT, "%,d조", jo) + (rest == 0 ? "" : String.format(Locale.ROOT, " %,d억", rest));
    }

    private record Amount(String label, long value) {}
}
