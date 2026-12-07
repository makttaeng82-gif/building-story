package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyBond;
import com.game.buildingstory.domain.CompanyBondStatus;
import com.game.buildingstory.domain.CompanyServiceIncidentStatus;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyBondRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.StockCatalog;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class ImportantSchedule {
    private final NpcCompanyListingRepository listings;
    private final StockCatalog stocks;
    private final PlayerCompanyRepository companies;
    private final CompanyBondRepository bonds;
    private final CompanyServiceIncidentService incidents;
    private final MoneyText money;

    public ImportantSchedule(NpcCompanyListingRepository listings, StockCatalog stocks,
                             PlayerCompanyRepository companies, CompanyBondRepository bonds,
                             CompanyServiceIncidentService incidents, MoneyText money) {
        this.listings = listings;
        this.stocks = stocks;
        this.companies = companies;
        this.bonds = bonds;
        this.incidents = incidents;
        this.money = money;
    }

    @Transactional(readOnly = true)
    public List<Item> items(Player player, boolean stockUnlocked, boolean companyUnlocked) {
        List<Item> items = new ArrayList<>(3);
        if (companyUnlocked) {
            companies.findByPlayer(player).filter(company -> company.getTutorialStage().isOperational())
                    .ifPresent(company -> addCompanyItems(player.getElapsedDays(), company, items));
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
