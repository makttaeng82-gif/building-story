package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:job-work-tests;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JobWorkTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private MonthlyRecordRepository monthlyRecordRepository;

    @Autowired
    private JobWorkService jobWorkService;

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private EventFlowService eventFlowService;

    @Test
    void salaryScalesAcrossZeroOneTwoThreeSixAndNineCompletedTasks() {
        assertThat(JobWorkService.salaryForCompletedTasks(0)).isEqualTo(750_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(1)).isEqualTo(750_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(2)).isEqualTo(1_000_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(3)).isEqualTo(1_500_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(6)).isEqualTo(3_000_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(9)).isEqualTo(4_500_000L);
        assertThat(JobWorkService.salaryForCompletedTasks(12)).isEqualTo(4_500_000L);
        assertThat(JobWorkService.progressText(6)).isEqualTo("6/6건");
        assertThat(JobWorkService.progressText(7)).isEqualTo("7/9건");
    }

    @Test
    void wrongAnswerDoesNotPenalizeAndReturnsReason() {
        Player player = playerRepository.save(new Player("job-wrong-" + System.nanoTime(), "hash"));
        var card = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), 0);

        // 먼저 1건 정답 처리
        var first = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 0, card.shouldApprove());
        assertThat(first.status()).isEqualTo("CORRECT");
        assertThat(first.state().completed()).isEqualTo(1);

        // 2번째 카드는 일부러 오답 제출
        var secondCard = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), 1);
        var wrong = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 1, !secondCard.shouldApprove());
        assertThat(wrong.status()).isEqualTo("WRONG");
        assertThat(wrong.correct()).isFalse();
        assertThat(wrong.message()).isNotBlank();
        assertThat(wrong.state().completed()).isEqualTo(1);
        assertThat(wrong.state().card().cardIndex()).isEqualTo(2);
    }

    @Test
    void duplicateCardSubmissionDoesNotDoubleCount() {
        Player player = playerRepository.save(new Player("job-dup-" + System.nanoTime(), "hash"));
        var card0 = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), 0);

        var first = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 0, card0.shouldApprove());
        assertThat(first.status()).isEqualTo("CORRECT");
        assertThat(first.state().completed()).isEqualTo(1);

        var dup = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 0, card0.shouldApprove());
        assertThat(dup.status()).isEqualTo("DUPLICATE");
        assertThat(dup.state().completed()).isEqualTo(1);
        assertThat(dup.state().card().cardIndex()).isEqualTo(1);

        // 달이 바뀌는 사이에 낸 지난달 서류는 번호가 맞아도 이번 달 서류로 치지 않는다.
        var lastMonth = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player) - 1, 1, true);
        assertThat(lastMonth.status()).isEqualTo("DUPLICATE");
        assertThat(lastMonth.state().card().cardIndex()).isEqualTo(1);
    }

    @Test
    void capsAtNineCompletedTasksPerMonth() {
        Player player = playerRepository.save(new Player("job-cap-" + System.nanoTime(), "hash"));
        for (int i = 0; i < 9; i++) {
            var card = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), i);
            var res = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), i, card.shouldApprove());
            assertThat(res.status()).isEqualTo("CORRECT");
        }
        var state = jobWorkService.currentState(player.getId());
        assertThat(state.completed()).isEqualTo(9);
        assertThat(state.done()).isTrue();
        assertThat(state.expectedSalary()).isEqualTo(4_500_000L);
        assertThat(state.card()).isNull();

        var extra = jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 9, true);
        assertThat(extra.status()).isEqualTo("ALREADY_DONE");
        assertThat(extra.state().completed()).isEqualTo(9);
    }

    @Test
    void monthlySettlementPaysEarnedSalaryAndResetsProgress() {
        Player player = playerRepository.save(new Player("job-reset-" + System.nanoTime(), "hash"));
        for (int i = 0; i < 6; i++) {
            var card = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), i);
            jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), i, card.shouldApprove());
        }
        Player reloaded = playerRepository.findById(player.getId()).orElseThrow();
        long cashBefore = reloaded.getCash();
        // 매월 1일로 이동 (day == 1)
        advanceDays(reloaded, 31);
        assertThat(reloaded.getDay()).isEqualTo(1);

        String notice = settlementService.runDailySettlement(reloaded);
        assertThat(notice).contains("월급 +300만원");
        assertThat(reloaded.getCash() - cashBefore).isEqualTo(3_000_000L);
        assertThat(reloaded.getMonthlyJobTasksCompleted()).isEqualTo(0);
        assertThat(reloaded.getMonthlyJobCardIndex()).isEqualTo(0);
        assertThat(JobWorkService.expectedMonthlySalary(reloaded)).isEqualTo(750_000L);
    }

    @Test
    void legacySaveWithNullJobWorkGetsBaseSalaryOnceThenUsesNewRule() throws Exception {
        Player player = playerRepository.save(new Player("job-legacy-" + System.nanoTime(), "hash"));
        Field completedField = Player.class.getDeclaredField("monthlyJobTasksCompleted");
        completedField.setAccessible(true);
        completedField.set(player, null);
        Field indexField = Player.class.getDeclaredField("monthlyJobCardIndex");
        indexField.setAccessible(true);
        indexField.set(player, null);
        playerRepository.saveAndFlush(player);

        assertThat(JobWorkService.expectedMonthlySalary(player)).isEqualTo(3_000_000L);

        long cashBefore = player.getCash();
        advanceDays(player, 31);
        settlementService.runDailySettlement(player);
        // 옛 저장 첫 달은 300만원 지급
        assertThat(player.getCash() - cashBefore).isEqualTo(3_000_000L);
        // 다음 달부터 새 규칙(0건 = 75만원)
        assertThat(player.getMonthlyJobTasksCompletedRaw()).isEqualTo(0);
        assertThat(JobWorkService.expectedMonthlySalary(player)).isEqualTo(750_000L);
    }

    @Test
    void resignedPlayerCannotAccessOrSubmitJobWork() {
        Player player = playerRepository.save(new Player("job-resign-" + System.nanoTime(), "hash"));
        player.leaveJob();
        playerRepository.saveAndFlush(player);

        assertThat(JobWorkService.expectedMonthlySalary(player)).isEqualTo(0L);
        assertThatThrownBy(() -> jobWorkService.currentState(player.getId()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> jobWorkService.submit(player.getId(), JobWorkService.monthIndex(player), 0, true))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void severancePaysThreeHundredThousandPerElapsedDay() {
        Player player = playerRepository.save(new Player("job-sev-" + System.nanoTime(), "hash"));
        advanceDays(player, 180); // elapsedDays = 181
        playerRepository.saveAndFlush(player);

        assertThat(JobWorkService.severanceAmount(player)).isEqualTo(181L * 300_000L);

        long cashBefore = player.getCash();
        eventFlowService.resign(player.getId());
        GameEvent confirm = eventFlowService.activeEvent(player.getId()).orElseThrow();
        assertThat(confirm.getBody()).contains("54,300,000원");
        eventFlowService.completeEvent(player.getId(), confirm.getId());

        GameEvent payout = eventFlowService.activeEvent(player.getId()).orElseThrow();
        eventFlowService.completeEvent(player.getId(), payout.getId());

        Player resigned = playerRepository.findById(player.getId()).orElseThrow();
        assertThat(resigned.isEmployed()).isFalse();
        assertThat(resigned.getCash() - cashBefore).isEqualTo(54_300_000L);
        assertThat(monthlyRecordRepository.findByPlayerAndElapsedDaysAndType(
                resigned, resigned.getElapsedDays(), RecordType.SALARY_INCOME))
                .anyMatch(r -> "퇴직금".equals(r.getTitle())
                        && Long.valueOf(54_300_000L).equals(r.getAmount()));
    }

    @Test
    void apiEndpointsWorkWithSessionKeysAndRejectResignedOrUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/job-work")).andExpect(status().isUnauthorized());

        Player player = playerRepository.save(new Player("job-api-" + System.nanoTime(), "hash"));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        mockMvc.perform(get("/api/job-work").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employed").value(true))
                .andExpect(jsonPath("$.completed").value(0))
                .andExpect(jsonPath("$.card.cardIndex").value(0));

        var card0 = JobWorkService.generateCard(player.getId(), player.getYear(), player.getMonth(), 0);
        mockMvc.perform(post("/api/job-work/submit")
                        .session(session)
                        .param("monthIndex", String.valueOf(JobWorkService.monthIndex(player)))
                        .param("cardIndex", "0")
                        .param("approve", String.valueOf(card0.shouldApprove())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CORRECT"))
                .andExpect(jsonPath("$.state.completed").value(1));

        player.leaveJob();
        playerRepository.saveAndFlush(player);
        mockMvc.perform(post("/api/job-work/submit")
                        .session(session)
                        .param("monthIndex", String.valueOf(JobWorkService.monthIndex(player)))
                        .param("cardIndex", "1")
                        .param("approve", "true"))
                .andExpect(status().isBadRequest());
    }

    private static void advanceDays(Player player, int days) {
        for (int i = 0; i < days; i++) {
            player.advanceDay();
        }
    }
}
