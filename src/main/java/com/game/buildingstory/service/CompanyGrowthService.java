package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 최근 두 개 확정 분기로 회사 성장단계를 일관되게 판정한다. */
@Service
public class CompanyGrowthService {
    private final CompanyQuarterlyReportRepository quarterlyReportRepository;
    private final PlayerCompanyRepository companyRepository;
    private final PlayerRepository playerRepository;

    public CompanyGrowthService(
            CompanyQuarterlyReportRepository quarterlyReportRepository,
            PlayerCompanyRepository companyRepository,
            PlayerRepository playerRepository
    ) {
        this.quarterlyReportRepository = quarterlyReportRepository;
        this.companyRepository = companyRepository;
        this.playerRepository = playerRepository;
    }

    public CompanyGrowthStage stage(PlayerCompany company) {
        return company.getGrowthStage();
    }

    /** 월 정산과 겹쳐도 새 승급 기록을 덮어쓰지 않도록 플레이어를 먼저 잠근다. */
    @Transactional
    public boolean markPromotionSeen(long playerId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return companyRepository.findByPlayer(player).map(company -> {
            company.markPromotionSeen();
            return true;
        }).orElse(false);
    }

    /**
     * 확정 분기보고서가 생성된 직후 최근 두 분기를 평가해 성장단계를 올린다.
     * 화면 조회와 무관하게 정산 흐름에서만 상태가 변경되도록 승급 명령을 분리했다.
     */
    @Transactional
    public CompanyGrowthStage evaluateAndPromote(PlayerCompany company) {
        CompanyGrowthStage current = company.getGrowthStage();
        var reports = quarterlyReportRepository.findTop2ByCompanyOrderByQuarterSequenceDesc(company);
        if (reports.size() < 2) {
            return current;
        }
        CompanyGrowthStage[] stages = CompanyGrowthStage.values();
        int nextIndex = current.ordinal() + 1;
        if (nextIndex >= stages.length) {
            return current;
        }
        CompanyGrowthStage candidate = stages[nextIndex];
        boolean qualified = reports.stream().allMatch(report -> candidate.qualifies(
                report.getRecurringRevenueAtEnd(), report.getPaidUsersAtEnd()));
        if (qualified && company.promoteGrowthStage(candidate)) {
            companyRepository.save(company);
        }
        return company.getGrowthStage();
    }
}
