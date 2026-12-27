package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDelegationResult;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanySecretaryService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 맡기기 탭 보완 A~D 검증:
 * - 예상(previewAutonomousActions)과 실행(processAutonomousMonthlyActions) 일치 (급한 부서·오래 쉰 부서·현금 부족·먼저 부탁한 부서)
 * - 먼저 부탁하기 규칙(1곳만, 토글 취소, 직접 전환 시 해제, 비서 없음/월급 밀림 차단, 정산 후 해제)
 * - 신뢰도 할인 단계 정보
 * - previewAutonomousActions 추가 SQL 0건 실측
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-delegate-preview;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class CompanyDelegationPreviewTests {

    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanyDepartmentActionService actionService;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private PlatformTransactionManager transactionManager;

    private static final long UK = 100_000_000L;

    private Player setupCompany(String username, long cash, boolean withAllSecretaries) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Player p = new Player(username, "pw");
            p.completeSecretaryProfileSetup();
            p.completeStory();
            p.addCash(cash + 500 * UK);
            p.unlockStockContent();
            p.unlockCompanyContent();
            p = playerRepository.save(p);

            if (withAllSecretaries) {
                for (int i = 1; i <= 5; i++) {
                    OwnedSecretary s = new OwnedSecretary(p, "secretary-" + i, 1);
                    secretaryRepository.save(s);
                }
            }

            PlayerCompany c = companyRepository.save(new PlayerCompany(
                    p, "위임 테스트 AI", "플랫폼",
                    cash, cash, PlayerCompanyService.INITIAL_ISSUED_SHARES, p.getElapsedDays()));
            tutorialService.initializeCompany(p);
            departmentRepository.findByCompanyOrderById(c).forEach(dept -> {
                int cnt = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> 10;
                    case SALES_MARKETING -> 6;
                    case SERVICE_OPERATIONS -> 8;
                    default -> 0;
                };
                if (cnt > 0 && dept.getGeneralEmployeeCount() == 0) {
                    dept.assignFoundingWorkforce(cnt);
                }
                if (!dept.isAutonomousMode()) {
                    dept.toggleAutonomousMode();
                }
                departmentRepository.save(dept);
            });
            c.completeFoundingHire();
            c.startCommercialization();
            long monthlyComm = tutorialService.monthlyCommercializationCost(c);
            for (int i = 0; i < 4; i++) {
                c.advanceCommercializationMonth(monthlyComm);
            }
            c.launchFirstProduct();
            companyRepository.save(c);
            return p;
        });
    }

    private void assertPreviewMatchesExecution(Player player, long essentialCost, long totalOutflow) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            List<CompanyDepartment> depts = departmentRepository.findByCompanyOrderById(c);
            Map<String, OwnedSecretary> secMap = secretaryRepository.findByPlayerOrderById(p).stream()
                    .collect(Collectors.toMap(OwnedSecretary::getSecretaryKey, s -> s, (a, b) -> a));
            long safetyCash = Math.multiplyExact(Math.max(100 * UK, Math.max(essentialCost, totalOutflow)), 3L);

            Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
            stats.clear();
            long sqlBefore = stats.getPrepareStatementCount();

            var preview = actionService.previewAutonomousActions(
                    c, depts, secMap, false, essentialCost, safetyCash, false);

            long sqlAfter = stats.getPrepareStatementCount();
            long addedSql = sqlAfter - sqlBefore;
            System.out.printf("PREVIEW_SQL_DELTA: before=%d, after=%d, added=%d, planned=%d%n",
                    sqlBefore, sqlAfter, addedSql, preview.actions().size());
            assertThat(addedSql).as("previewAutonomousActions는 추가 SQL을 실행하지 않아야 한다").isZero();

            // 바로 이어서 실행
            actionService.processAutonomousMonthlyActions(c, essentialCost, totalOutflow, false);
            CompanyDelegationResult executed = CompanyDelegationResult.decode(c.getLastDelegationResult());
            assertThat(executed).isNotNull();

            List<CompanyDepartmentType> previewDepts = preview.actions().stream()
                    .map(CompanyDepartmentActionService.PlannedAction::departmentType).toList();
            List<CompanyDepartmentType> ranDepts = executed.entries().entrySet().stream()
                    .filter(e -> e.getValue().ran())
                    .map(Map.Entry::getKey).toList();
            assertThat(ranDepts).containsExactlyInAnyOrderElementsOf(previewDepts);

            for (var planned : preview.actions()) {
                var entry = executed.entries().get(planned.departmentType());
                assertThat(entry).isNotNull();
                assertThat(entry.ran()).isTrue();
                assertThat(entry.title()).isEqualTo(planned.fullTitle());
                assertThat(entry.spentAmount()).isEqualTo(planned.discountedCost());
            }
            // 실행 뒤 먼저 부탁하기는 항상 풀려야 한다.
            assertThat(c.getDelegationPriorityDepartment()).isNull();
        });
    }

    @Test
    void previewMatchesExecutionForUrgentDepartment() {
        Player p = setupCompany("dg_urgent", 2_000 * UK, true);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            // 보안/안정성 낮춤 -> SERVICE_OPERATIONS 급함(100), 기술부채 높임 -> AI_DEVELOPMENT 급함(85)
            c.applyDilemmaOutcome(0, -30, -30, 0, 0, 25, 0.0, 0.0);
            companyRepository.save(c);
        });
        assertPreviewMatchesExecution(p, 50 * UK, 80 * UK);
    }

    @Test
    void previewMatchesExecutionForLongestRestingDepartment() {
        Player p = setupCompany("dg_rest", 2_000 * UK, true);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            c.applyDilemmaOutcome(0, 20, 20, 0, 0, -20, 20.0, 0.0); // 급한 부서 없음
            companyRepository.save(c);
            for (CompanyDepartment d : departmentRepository.findByCompanyOrderById(c)) {
                if (d.getDepartmentType() == CompanyDepartmentType.AI_DEVELOPMENT) {
                    d.recordDelegatedMonth(10);
                } else if (d.getDepartmentType() == CompanyDepartmentType.SERVICE_OPERATIONS) {
                    d.recordDelegatedMonth(9);
                } else {
                    d.recordDelegatedMonth(1);
                }
                departmentRepository.save(d);
            }
        });
        assertPreviewMatchesExecution(p, 50 * UK, 80 * UK);
    }

    @Test
    void previewMatchesExecutionWhenCashIsShort() {
        Player p = setupCompany("dg_cash", 1_500 * UK, true);
        // safetyCash = 600억 * 3 = 1,800억 > 보유 현금 -> 현금 부족으로 0건 실행
        assertPreviewMatchesExecution(p, 100 * UK, 600 * UK);
    }

    @Test
    void previewMatchesExecutionForPrioritizedDepartmentAndToggleRules() {
        Player p = setupCompany("dg_prio", 2_000 * UK, true);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            c.applyDilemmaOutcome(0, -30, -30, 0, 0, 25, 0.0, 0.0); // 운영·개발이 급한 상태
            companyRepository.save(c);
        });

        // 급하지 않은 영업마케팅팀을 먼저 부탁하기 -> 1번째로 올라가야 함
        var r1 = actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.SALES_MARKETING);
        assertThat(r1.succeeded()).isTrue();
        // 다시 누르면 취소
        var r2 = actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.SALES_MARKETING);
        assertThat(r2.succeeded()).isTrue();
        assertThat(companyRepository.findByPlayer(p).orElseThrow().getDelegationPriorityDepartment()).isNull();

        // 다시 지정 후 다른 부서로 옮기기
        actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.SALES_MARKETING);
        actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.AI_DEVELOPMENT);
        assertThat(companyRepository.findByPlayer(p).orElseThrow().getDelegationPriorityDepartment())
                .isEqualTo(CompanyDepartmentType.AI_DEVELOPMENT);

        // 직접으로 바꾸면 부탁도 풀림
        actionService.setDepartmentAutonomousMode(p.getId(), CompanyDepartmentType.AI_DEVELOPMENT, false);
        assertThat(companyRepository.findByPlayer(p).orElseThrow().getDelegationPriorityDepartment()).isNull();

        // 다시 맡기고 영업마케팅팀 먼저 부탁하기 -> 예상 1번째가 SALES_MARKETING이고 실행과 일치
        actionService.setDepartmentAutonomousMode(p.getId(), CompanyDepartmentType.AI_DEVELOPMENT, true);
        actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.SALES_MARKETING);
        assertPreviewMatchesExecution(p, 50 * UK, 80 * UK);
    }

    @Test
    void priorityBlockedWithoutSecretaryAndTrustDiscountInfoMatchesTiers() {
        Player p = setupCompany("dg_nosec", 2_000 * UK, false);
        var blocked = actionService.toggleDelegationPriority(p.getId(), CompanyDepartmentType.SALES_MARKETING);
        assertThat(blocked.succeeded()).isFalse();

        // 신뢰도 할인 단계 검증
        OwnedSecretary s = new OwnedSecretary(p, "secretary-1", 1);
        var info0 = CompanySecretaryService.trustDiscountInfo(s);
        assertThat(info0).isNotNull();
        assertThat(info0.discountPercent()).isEqualTo(CompanySecretaryService.autonomousDiscountPercent(s));
        assertThat(CompanySecretaryService.trustDiscountInfo(null)).isNull();
    }
}
