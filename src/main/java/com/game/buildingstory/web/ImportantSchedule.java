package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyBond;
import com.game.buildingstory.domain.CompanyBondStatus;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyServiceIncidentStatus;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyBondRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.StockCatalog;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class ImportantSchedule {
    private static final int UPCOMING_WARNING_DAYS = 5;
    private static final int INTEREST_PAYMENT_DAY = 20;
    private final NpcCompanyListingRepository listings;
    private final StockCatalog stocks;
    private final PlayerCompanyRepository companies;
    private final CompanyBondRepository bonds;
    private final CompanyMonthlySettlementRepository settlements;
    private final CompanyServiceIncidentService incidents;
    private final MoneyText money;

    public ImportantSchedule(NpcCompanyListingRepository listings, StockCatalog stocks,
                             PlayerCompanyRepository companies, CompanyBondRepository bonds,
                             CompanyMonthlySettlementRepository settlements,
                             CompanyServiceIncidentService incidents, MoneyText money) {
        this.listings = listings;
        this.stocks = stocks;
        this.companies = companies;
        this.bonds = bonds;
        this.settlements = settlements;
        this.incidents = incidents;
        this.money = money;
    }

    @Transactional(readOnly = true)
    public List<Item> items(Player player, boolean stockUnlocked, boolean companyUnlocked,
                            List<OwnedBuilding> buildings, List<Loan> loans, Map<String, Boolean> cityUnlocks) {
        List<Item> items = new ArrayList<>();
        addLeaseDeadline(player.getElapsedDays(), buildings, cityUnlocks, items);
        addLoanInterestWarning(player, loans, items);
        if (companyUnlocked) {
            companies.findByPlayer(player).filter(company -> company.getTutorialStage().isOperational())
                    .ifPresent(company -> {
                        addCompanyItems(player.getElapsedDays(), company, items);
                        addCompanyCashWarning(player, company, items);
                    });
        }
        if (stockUnlocked) {
            listings.findByPlayerAndStage(player, NpcCompanyListingStage.OFFER_CONFIRMED).stream()
                    .min(Comparator.comparingInt(NpcCompanyListing::getTargetElapsedDay))
                    .filter(listing -> !listing.hasSubscription())
                    .ifPresent(listing -> {
                        String company = stocks.find(listing.getStockKey()).orElseThrow().name();
                        int days = listing.getTargetElapsedDay() - player.getElapsedDays();
                        String timing = days < 0 ? "상장 대기" : "상장 " + countdown(days);
                        items.add(new Item("ipo", "주식", company + " 공모주 청약",
                                "공모가 " + money.format(listing.getOfferPrice()), timing,
                                days <= 7 ? "soon" : "open", "/main?view=stocks#notice-ipo"));
                    });
        }
        return items;
    }

    private void addLeaseDeadline(int today, List<OwnedBuilding> buildings,
                                  Map<String, Boolean> cityUnlocks, List<Item> items) {
        buildings.stream()
                .filter(building -> Boolean.TRUE.equals(cityUnlocks.get(building.getCity())))
                .filter(building -> building.hasSpecialLeaseOffer(today)
                        && building.getSpecialLease().getExpiresDay() - today <= UPCOMING_WARNING_DAYS)
                .sorted(Comparator.comparingInt(building -> building.getSpecialLease().getExpiresDay()))
                .forEach(building -> {
                    int days = building.getSpecialLease().getExpiresDay() - today;
                    items.add(new Item("lease", "부동산",
                            building.getSpecialLease().isRenewalOffer() ? "특수임대 재계약 마감" : "특수임대 제안 마감",
                            building.getCity() + " " + building.getName(), countdown(days),
                            days == 1 ? "urgent" : "soon", "/buildings/" + building.getId() + "/special-lease"));
                });
    }

    private void addLoanInterestWarning(Player player, List<Loan> loans, List<Item> items) {
        int days = INTEREST_PAYMENT_DAY - player.getDay();
        if (days < 1 || days > UPCOMING_WARNING_DAYS || loans.isEmpty()) return;
        long shortfall = loans.stream().mapToLong(Loan::getMonthlyPayment).sum() - player.getCash();
        if (shortfall > 0) {
            items.add(new Item("loan-interest", "부동산", "대출 이자 자금 부족",
                    "현재 현금 기준 " + money.format(shortfall) + " 부족", countdown(days),
                    days == 1 ? "urgent" : "soon", "/main?view=city#notice-loan-interest"));
        }
    }

    private void addCompanyCashWarning(Player player, PlayerCompany company, List<Item> items) {
        int days = player.getDaysInCurrentMonth() - player.getDay() + 1;
        if (days > UPCOMING_WARNING_DAYS || company.isOperationsSuspended()) return;
        long averageNetIncome = Math.round(settlements.findTop3ByCompanyOrderByPeriodIndexDesc(company).stream()
                .mapToLong(CompanyMonthlySettlement::getNetIncome).average().orElse(0));
        long shortfall = -averageNetIncome - company.getCorporateCash();
        if (shortfall > 0) {
            items.add(new Item("company-cash", "기업", "다음 결산 자금 부족 예상",
                    "최근 결산 기준 " + money.format(shortfall) + " 부족 예상", countdown(days),
                    days == 1 ? "urgent" : "soon", "/main?view=company#notice-company-cash"));
        }
    }

    private void addCompanyItems(int today, PlayerCompany company, List<Item> items) {
        incidents.activeIncident(company)
                .filter(incident -> incident.getStatus() == CompanyServiceIncidentStatus.AWAITING_DECISION
                        || incident.getStatus() == CompanyServiceIncidentStatus.RESPONSE_REQUIRED)
                .ifPresent(incident -> items.add(new Item("incident", "기업", "서비스 장애 대응",
                        incident.getSeverity().getDisplayName() + " 장애",
                        incident.getStatus() == CompanyServiceIncidentStatus.RESPONSE_REQUIRED ? "착수 필요" : "결정 필요",
                        "urgent", "/main?view=company#notice-incident")));

        bonds.findByCompanyAndStatusInOrderByIdAsc(company, List.of(CompanyBondStatus.ACTIVE, CompanyBondStatus.DEFAULTED))
                .stream()
                .filter(bond -> bond.getStatus() == CompanyBondStatus.DEFAULTED || maturityDay(bond) - today <= 30)
                .min(Comparator.comparing((CompanyBond bond) -> bond.getStatus() != CompanyBondStatus.DEFAULTED)
                        .thenComparingInt(CompanyBond::getMaturityPeriodIndex))
                .ifPresent(bond -> {
                    int days = maturityDay(bond) - today;
                    boolean unpaid = bond.getStatus() == CompanyBondStatus.DEFAULTED || days < 0;
                    items.add(new Item("bond", "기업", unpaid ? "회사채 미상환" : "회사채 만기",
                            "원금 " + money.format(bond.getPrincipal()),
                            unpaid ? "미상환" : countdown(days), unpaid || days == 0 ? "urgent" : "soon",
                            "/main?view=company#notice-bond"));
                });
    }

    private static int maturityDay(CompanyBond bond) {
        int period = bond.getMaturityPeriodIndex();
        return GameCalendar.elapsedDay(period / 12 + 1, period % 12 + 1, 1);
    }

    private static String countdown(int days) {
        return days == 0 ? "오늘" : "D-" + days;
    }

    public record Item(String kind, String area, String title, String detail, String timing, String tone, String href) {
    }
}
