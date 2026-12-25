package com.game.buildingstory.service.time;

import com.game.buildingstory.domain.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DailyGameOrchestratorTests {

    @Test
    void processorsRunByOrderAndCombineNotices() {
        List<Integer> executedOrders = new ArrayList<>();
        DailyGameOrchestrator orchestrator = new DailyGameOrchestrator(List.of(
                processor(300, executedOrders, DailyProcessResult.continueWith("주식 갱신")),
                processor(100, executedOrders, DailyProcessResult.continueWith("월세 정산")),
                processor(200, executedOrders, DailyProcessResult.continueWithoutNotice())
        ));

        DailyProcessResult result = orchestrator.process(new Player("tester", "password"), false);

        assertThat(executedOrders).containsExactly(100, 200, 300);
        assertThat(result.notice()).isEqualTo("월세 정산 · 주식 갱신");
        assertThat(result.shouldStop()).isFalse();
    }

    @Test
    void terminalSignalStopsLaterProcessorsButPreservesEarlierNotice() {
        List<Integer> executedOrders = new ArrayList<>();
        DailyGameOrchestrator orchestrator = new DailyGameOrchestrator(List.of(
                processor(100, executedOrders, DailyProcessResult.continueWith("정산 알림")),
                processor(200, executedOrders, DailyProcessResult.stop("EVENT:15")),
                processor(300, executedOrders, DailyProcessResult.continueWith("실행되면 안 됨"))
        ));

        DailyProcessResult result = orchestrator.process(new Player("tester", "password"), false);

        assertThat(executedOrders).containsExactly(100, 200);
        assertThat(result.terminalSignal()).isEqualTo("EVENT:15");
        assertThat(result.notice()).isEqualTo("정산 알림");
    }

    /** 경매로 하루가 끊긴 날에 실적만 먼저 공개되면 주가가 움직이기 전에 사 둘 수 있다. */
    @Test
    void earningsAreSettledAfterAuctionGateAndBeforePrices() {
        int earnings = new DailyListedCompanyProcessor(null, null, null, null).order();

        assertThat(earnings).isGreaterThan(new DailyAuctionGateProcessor(null).order());
        assertThat(earnings).isLessThan(new DailyNpcCompanyListingProcessor(null).order());
        assertThat(earnings).isLessThan(new DailyStockProcessor(null, null, null).order());
    }

    private DailyGameProcessor processor(
            int order,
            List<Integer> executedOrders,
            DailyProcessResult result
    ) {
        return new DailyGameProcessor() {
            @Override
            public int order() {
                return order;
            }

            @Override
            public DailyProcessResult process(DailyProcessContext context) {
                executedOrders.add(order);
                return result;
            }
        };
    }
}
