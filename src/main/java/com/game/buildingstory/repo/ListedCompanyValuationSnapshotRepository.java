package com.game.buildingstory.repo;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyValuationSnapshot;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListedCompanyValuationSnapshotRepository extends JpaRepository<ListedCompanyValuationSnapshot, Long> {
    List<ListedCompanyValuationSnapshot> findByListedCompany_Player(Player player);

    @Query("""
            select s.listedCompany.stockKey, max(s.fiscalPeriodIndex)
            from ListedCompanyValuationSnapshot s
            where s.listedCompany.player = :player
            group by s.listedCompany.stockKey
            """)
    List<Object[]> latestFiscalPeriodByPlayer(@Param("player") Player player);

    @Query(value = """
            select c.stock_key, s.fair_value_base
            from (
                select listed_company_id, fair_value_base,
                       row_number() over (partition by listed_company_id order by fiscal_period_index desc) as rn
                from listed_company_valuation_snapshot
                where listed_company_id in (select id from listed_company where player_id = :playerId)
            ) s
            join listed_company c on c.id = s.listed_company_id
            where s.rn = 1
            """, nativeQuery = true)
    List<Object[]> findLatestFairValuesByPlayer(@Param("playerId") long playerId);

    Optional<ListedCompanyValuationSnapshot> findByListedCompanyAndFiscalPeriodIndex(ListedCompany company, int fiscalPeriodIndex);

    Optional<ListedCompanyValuationSnapshot> findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(ListedCompany company);
}
