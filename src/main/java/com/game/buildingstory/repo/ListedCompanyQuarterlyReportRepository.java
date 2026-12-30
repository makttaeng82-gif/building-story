package com.game.buildingstory.repo;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 확정된 상장기업 분기 실적 이력을 조회한다. */
public interface ListedCompanyQuarterlyReportRepository extends JpaRepository<ListedCompanyQuarterlyReport, Long> {
    boolean existsByListedCompanyAndFiscalPeriodIndex(ListedCompany listedCompany, int fiscalPeriodIndex);

    List<ListedCompanyQuarterlyReport> findByListedCompany_PlayerOrderByFiscalPeriodIndexDesc(Player player);

    @Query("""
            select r.listedCompany.stockKey, count(r), max(r.fiscalPeriodIndex)
            from ListedCompanyQuarterlyReport r
            where r.listedCompany.player = :player
            group by r.listedCompany.stockKey
            """)
    List<Object[]> summarizeByPlayer(@Param("player") Player player);

    @Query(value = """
            select c.stock_key, r.net_income
            from (
                select listed_company_id, net_income,
                       row_number() over (partition by listed_company_id order by fiscal_period_index desc) as rn
                from listed_company_quarterly_report
                where listed_company_id in (select id from listed_company where player_id = :playerId)
            ) r
            join listed_company c on c.id = r.listed_company_id
            where r.rn <= 3
            order by c.stock_key, r.rn asc
            """, nativeQuery = true)
    List<Object[]> findRecentNetIncomesByPlayer(@Param("playerId") long playerId);

    List<ListedCompanyQuarterlyReport> findByListedCompanyOrderByFiscalPeriodIndexDesc(ListedCompany listedCompany);

    List<ListedCompanyQuarterlyReport> findTop4ByListedCompanyOrderByFiscalPeriodIndexDesc(ListedCompany listedCompany);

    List<ListedCompanyQuarterlyReport> findByListedCompanyAndPublishedElapsedDayGreaterThanOrderByFiscalPeriodIndexDesc(
            ListedCompany listedCompany, int publishedElapsedDay);

    Optional<ListedCompanyQuarterlyReport> findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(ListedCompany listedCompany);

    @EntityGraph(attributePaths = "listedCompany")
    List<ListedCompanyQuarterlyReport> findByListedCompany_PlayerAndFiscalPeriodIndex(Player player, int fiscalPeriodIndex);

    List<ListedCompanyQuarterlyReport> findByListedCompany_PlayerAndPublishedElapsedDayGreaterThan(
            Player player, int publishedElapsedDay);

    long countByListedCompanyAndBaselineHistoryFalseAndPublishedElapsedDayBetween(
            ListedCompany listedCompany,
            int firstPublishedElapsedDay,
            int lastPublishedElapsedDay
    );
}
