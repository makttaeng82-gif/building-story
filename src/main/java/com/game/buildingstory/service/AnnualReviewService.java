package com.game.buildingstory.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.game.buildingstory.domain.*;
import com.game.buildingstory.repo.AnnualReviewRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.service.AnnualReviewView.*;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Locale;

@Service
public class AnnualReviewService {
    private final AnnualReviewRepository reports;
    private final AssetYearService assets;
    private final CompanyAnnualReviewService companies;
    private final OwnedSecretaryRepository secretaries;
    private final SecretaryCatalog catalog;
    private final BuildingTradeService buildings;
    private final CityMarketIndexService markets;
    private final MoneyText money;
    private final ObjectMapper json;

    public AnnualReviewService(AnnualReviewRepository reports, AssetYearService assets, CompanyAnnualReviewService companies,
                               OwnedSecretaryRepository secretaries, SecretaryCatalog catalog, BuildingTradeService buildings,
                               CityMarketIndexService markets, MoneyText money, ObjectMapper json) {
        this.reports = reports;
        this.assets = assets;
        this.companies = companies;
        this.secretaries = secretaries;
        this.catalog = catalog;
        this.buildings = buildings;
        this.markets = markets;
        this.money = money;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public Map<Integer, String> companyGrades(Player player) {
        return reports.findByPlayerAndCompanyGradeIsNotNull(player).stream().collect(Collectors.toMap(
                AnnualReviewRepository.Grade::getYear, AnnualReviewRepository.Grade::getCompanyGrade));
    }

    @Transactional(readOnly = true)
    public AnnualReviewView find(Player player, int year, GameService.AnnualReportView old) {
        var row = reports.findByPlayerAndYear(player, year);
        if (row.isPresent()) {
            try {
                return json.readValue(row.get().getPages(), AnnualReviewView.class);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("연간 결산을 읽을 수 없습니다.", ex);
            }
        }
        if (old == null || old.year() != year) return null;
        var facts = new ArrayList<Fact>();
        facts.add(new Fact("1월 순월세 정산", old.monthlyRentText(), "", ""));
        facts.add(new Fact("보유 건물", old.buildingCount() + "채", "", ""));
        if (!"없음".equals(old.topBuildingName())) {
            facts.add(new Fact("결산 당시 최고 월세", old.topBuildingRentText(), old.topBuildingName(), ""));
        }
        var personal = new PersonalPage(old.grade(), old.gradeLabel(), "", old.netWorth(), money.format(old.netWorth()),
                old.growthAmount(), signed(money, old.growthAmount()), "연간 순자산 변동 " + old.growthPctText(), "",
                facts, List.of(), null);
        var c = old.company();
        long revenue = 0;
        if (c != null) {
            String raw = player.getPendingAnnualReport();
            if (raw == null || !raw.startsWith(year + "|")) {
                raw = player.getAnnualReportHistory().lines().filter(line -> line.startsWith(year + "|")).findFirst().orElseThrow();
            }
            revenue = CompanyAnnualResult.parse(raw.split("\\|", -1)).revenue();
        }
        var company = c == null ? null : new CompanyPage(c.stageName(), null, "", "", revenue, c.revenueText(), null, "",
                List.of(), List.of(new Fact(c.profitLabel(), c.profitText(), c.revenueLabel(), c.profitPositive() ? "good" : "bad"),
                new Fact("유료 이용자", c.usersText(), c.usersChangeText(), ""),
                new Fact("기업가치", c.valueText(), c.promoted() ? "올해 승급" : "", "")), List.of(), null);
        return new AnnualReviewView(year, personal, company);
    }

    @Transactional
    public void save(Player player, int year, String grade, long worth, long growth, double percent,
                     List<OwnedBuilding> portfolio, CompanyAnnualResult company) {
        if (reports.existsByPlayerAndYear(player, year)) return;
        var data = assets.completedYear(player, year);
        var active = secretaries.findByPlayerOrderById(player).stream()
                .filter(s -> !s.isOnLeave() && s.getUnpaidSalaryMonths() == 0)
                .flatMap(s -> catalog.find(s.getSecretaryKey()).stream()).toList();
        var last = active.isEmpty() ? null : find(player, year - 1, null);
        var facts = new ArrayList<Fact>();
        var moments = new ArrayList<Moment>();
        var top = data.recordedMonths() > 0 ? data.topBuilding() : null;
        if (data.recordedMonths() > 0) {
            String note = data.recordedMonths() < 12 ? data.firstMonth() + "월부터 기록" : "";
            facts.add(new Fact("받은 월세", won(data.rentIncome()), note, ""));
            facts.add(new Fact("주식 손익", signedWon(data.stockProfit()), note, tone(data.stockProfit())));
            data.moments().stream().limit(top == null ? 3 : 2).forEach(moments::add);
            if (top != null) moments.add(new Moment("올해",
                    "효자 건물은 " + top.name() + " · 월세 " + won(top.rent())));
        }
        facts.add(new Fact("보유 건물", portfolio.size() + "채", "", ""));
        String image = top != null && top.image() != null && !top.image().isBlank() ? top.image() :
                mostValuableImage(player, portfolio);
        String reason = growth == 0 ? "1년 동안 순자산이 그대로예요" :
                "1년 동안 " + (worth > growth && Math.abs(percent) >= 0.05 ? String.format(Locale.ROOT, "%.1f%%", Math.abs(percent)) : money.formatKoreanExact(Math.abs(growth)))
                        + (growth > 0 ? " 늘었어요" : " 줄었어요");
        var comment = personalComment(active, last == null ? null : last.personal().comment(), data, growth);
        var personal = new PersonalPage(grade, label(grade), image, worth, money.format(worth), growth,
                signed(money, growth), reason, next(grade, portfolio.size()), facts, moments, comment);
        var corporate = company == null ? null : companies.page(player, year, company, active,
                last == null || last.company() == null ? null : last.company().comment());
        try {
            reports.save(new AnnualReview(player, year, corporate == null ? null : corporate.grade(), json.writeValueAsString(new AnnualReviewView(year, personal, corporate))));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("연간 결산을 저장할 수 없습니다.", ex);
        }
    }

    private String mostValuableImage(Player player, List<OwnedBuilding> portfolio) {
        OwnedBuilding best = null;
        long highest = Long.MIN_VALUE;
        for (var building : portfolio) {
            long value = markets.marketValue(player, building);
            if (value > highest) {
                best = building;
                highest = value;
            }
        }
        return best == null ? "" : buildings.buildingImagePath(best);
    }

    private Comment personalComment(List<SecretarySpec> team, Comment last, AssetYearSummary data, long growth) {
        if (data.recordedMonths() > 0 && data.rentIncome() > 0) {
            String amount = won(data.rentIncome());
            return say(team, "secretary-3", last, "월세로 " + amount + "을 받았어요.",
                    "기록된 월세를 모아 보니 " + amount + "이에요.");
        }
        if (growth == 0) return null;
        String amount = won(Math.abs(growth));
        return say(team, "secretary-5", last, "순자산이 " + amount + (growth > 0 ? " 늘었어요." : " 줄었어요."),
                "한 해를 시작할 때보다 재산이 " + amount + (growth > 0 ? " 많아졌어요." : " 적어졌어요."));
    }

    static Comment say(List<SecretarySpec> team, String preferred, Comment last, String first, String other) {
        if (team.isEmpty()) return null;
        var speaker = team.stream().filter(s -> preferred.equals(s.key())).findFirst().orElse(team.getFirst());
        boolean repeat = last != null && last.text().replaceAll("[0-9,조억만 ]", "").equals(first.replaceAll("[0-9,조억만 ]", ""));
        return new Comment(speaker.name(), speaker.imagePath(), repeat ? other : first);
    }

    /** 칸과 문구에는 한눈에 읽히게 줄인 금액을 쓴다. 큰 숫자는 세어 올라가는 표기와 맞춰 그대로 둔다. */
    static String won(long amount) { return AssetFlowService.plain(amount) + "원"; }

    static String signedWon(long amount) { return amount == 0 ? "0원" : AssetFlowService.signed(amount) + "원"; }

    static String signed(MoneyText money, long amount) {
        return (amount > 0 ? "+" : amount < 0 ? "−" : "") + money.format(Math.abs(amount));
    }

    static String tone(long amount) { return amount > 0 ? "good" : amount < 0 ? "bad" : ""; }

    static String label(String grade) {
        return switch (grade) {
            case "S" -> "최우수 경영";
            case "A" -> "우수 성장";
            case "B" -> "안정 운영";
            default -> "재정비 필요";
        };
    }

    static String next(String grade, int count) {
        return switch (grade) {
            case "C" -> "순자산이 줄지 않으면 B";
            case "B" -> count >= 2 ? "건물 2채 이상 보유하고 8% 이상 늘면 A" : "15% 이상 늘거나 건물 2채 이상에 8% 이상 늘면 A";
            case "A" -> count >= 4 ? "건물 4채 이상 보유하고 20% 이상 늘면 S" : "35% 이상 늘거나 건물 4채 이상에 20% 이상 늘면 S";
            default -> "";
        };
    }
}
