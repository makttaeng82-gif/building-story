package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyValuationSnapshot;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 1월 1일 정산까지 끝난 뒤, 연간 결산에 실을 회사의 최근 열두 번 정산을 모은다. */
@Service
public class CompanyAnnualResultService {
    private final PlayerCompanyRepository companyRepository;
    private final CompanyMonthlySettlementRepository settlementRepository;
    private final CompanyValuationSnapshotRepository valuationRepository;

    public CompanyAnnualResultService(
            PlayerCompanyRepository companyRepository,
            CompanyMonthlySettlementRepository settlementRepository,
            CompanyValuationSnapshotRepository valuationRepository
    ) {
        this.companyRepository = companyRepository;
        this.settlementRepository = settlementRepository;
        this.valuationRepository = valuationRepository;
    }

    /** 회사가 없거나 지난 한 해 정산이 없으면 null이다. */
    @Transactional(readOnly = true)
    public CompanyAnnualResult lastYear(Player player) {
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null) {
            return null;
        }
        int lastYearPeriod = (player.getYear() - 2) * 12 + player.getMonth() - 1;
        List<CompanyMonthlySettlement> months = settlementRepository
                .findTop12ByCompanyOrderByPeriodIndexDesc(company).stream()
                .filter(settlement -> settlement.getPeriodIndex() > lastYearPeriod)
                .toList();
        if (months.isEmpty()) {
            return null;
        }
        return new CompanyAnnualResult(
                company.getGrowthStage().getDisplayName(),
                months.size(),
                months.stream().mapToLong(CompanyMonthlySettlement::getTotalRevenue).sum(),
                months.stream().mapToLong(CompanyMonthlySettlement::getOperatingProfit).sum(),
                company.getPaidUsers(),
                settlementRepository.findByCompanyAndPeriodIndex(company, lastYearPeriod)
                        .map(CompanyMonthlySettlement::getPaidUsers).orElse(null),
                valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company)
                        .map(CompanyValuationSnapshot::getEnterpriseValue).orElse(0L),
                company.wasPromotedWithinYear()
                        && !company.getGrowthStage().getDisplayName().equals(stageInLastReport(player)),
                false);
    }

    /** 운영중단으로 정산이 밀리면 재작년 승급도 열두 번 안에 들 수 있어, 지난 결산의 단계와 다를 때만 승급으로 본다. */
    private String stageInLastReport(Player player) {
        String history = player.getAnnualReportHistory();
        if (history == null || history.isBlank()) {
            return null;
        }
        String[] years = history.split("\n");
        for (int index = years.length - 1; index >= 0; index--) {
            CompanyAnnualResult result = CompanyAnnualResult.parse(years[index].split("\\|", -1));
            if (result != null) {
                return result.stageName();
            }
        }
        return null;
    }
}
