package com.game.buildingstory.service;

import com.game.buildingstory.domain.*;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PhoneRecordTests {
    @Autowired PlayerRepository players;
    @Autowired EntityManager em;
    @Autowired PhoneRecordService service;
    @Autowired BigInvestorInterviewService interviews;
    @Autowired MockMvc mvc;

    private Player player(String name) {
        return players.save(new Player(name, "hash"));
    }

    private Player reload(Player player) {
        Long id = player.getId();
        em.flush();
        em.clear();
        return players.findById(id).orElseThrow();
    }

    @Test
    void keepsFirstTieAndDoesNotClearANewerRecord() throws Exception {
        Player p = player("records-a");
        PhoneRecords.trade(p, 300, "첫 종목", 5, 1);
        PhoneRecords.trade(p, 300, "동점", 1, 2);
        p = reload(p);
        assertThat(p.phoneRecord("GAIN").detail()).startsWith("첫 종목");
        String old = "GAIN:" + p.phoneRecord("GAIN").revision();
        PhoneRecords.trade(p, 400, "새 종목", 7, 3);
        PhoneRecords.trade(p, -700, "손실", 9, 3);
        p = reload(p);
        assertThat(service.read(p.getId(), List.of(old))).isEqualTo(2);
        String a = "GAIN:" + p.phoneRecord("GAIN").revision();
        String b = "LOSS:" + p.phoneRecord("LOSS").revision();
        mvc.perform(get("/api/phone/records")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/phone/records").sessionAttr(SessionKeys.PLAYER_ID, p.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.records.length()").value(14))
                .andExpect(jsonPath("$.records[0].value").value("−700원"))
                .andExpect(jsonPath("$.records[1].previous").value("이전 기록 +300원"));
        mvc.perform(post("/api/phone/records/read").sessionAttr(SessionKeys.PLAYER_ID, p.getId())
                .param("seen", a, b, b)).andExpect(jsonPath("$.unread").value(0));
        assertThat(reload(p).phoneRecord("LOSS").unread()).isFalse();
    }

    @Test
    void importsOldSalesOnceBeforeTheFirstSmallerSale() {
        Player p = player("records-old");
        ReflectionTestUtils.setField(p, "recordsSinceDay", null);
        p.advanceDay();
        em.persist(new StockTradeHistory(p, "test", "이전 종목", "매도", 1, 3000, 3000, 9, 2991, 991, 2000));
        em.persist(new PlayerCompany(p, "옛 회사", "상품", 1000, 1000, 1000, 1));
        p = reload(p);
        service.prepare(p.getId());
        PhoneRecords.trade(p, 100, "현재 종목", 1, 2);
        service.prepare(p.getId());
        p = reload(p);
        assertThat(p.getUnreadRecordCount()).isZero();
        assertThat(p.phoneRecord("GAIN").score()).isEqualByComparingTo("2000");
        assertThat(p.phoneRecord("COMPANY").day()).isEqualTo(1);
    }

    @Test
    void existingSessionImportsLossOnlyHistoryBeforeDirectAccess() throws Exception {
        Player p = player("records-loss");
        ReflectionTestUtils.setField(p, "recordsSinceDay", null);
        em.persist(new StockTradeHistory(p, "a", "첫 종목", "매도", 1, 500, 500, 1, 499, 999, -500));
        p.advanceDay();
        em.persist(new StockTradeHistory(p, "b", "다음 종목", "매도", 1, 900, 900, 2, 898, 998, -100));
        p = reload(p);
        mvc.perform(get("/api/phone/records").sessionAttr(SessionKeys.PLAYER_ID, p.getId()))
                .andExpect(status().isOk());
        p = reload(p);
        assertThat(p.getRecordsSinceDay()).isEqualTo(p.getElapsedDays());
        assertThat(p.phoneRecord("LOSS").score()).isEqualByComparingTo("-500");
        assertThat(p.phoneRecord("LOSS").previous()).isNull();
        assertThat(p.getUnreadRecordCount()).isZero();
    }

    @Test
    void keepsArticleAfterOriginalExpiresAndIsolatesAccounts() throws Exception {
        Player p = player("records-paper");
        Player other = player("records-other");
        var iv = new BigInvestorInterview(p, 101L, "abc", "해솔전자", "신사업", 1, 1, 1, 10, 100, 100);
        iv.answerFirst(BigInvestorInterview.FirstAnswer.CONFIDENT, 1, null, 1, 10, 100, 100);
        iv.finish(1, 0.1, true);
        em.persist(iv);
        interviews.recordObservedPrice(p, "abc", 130);
        interviews.recordObservedPrice(p, "abc", 150);
        em.remove(iv);
        p = reload(p);
        assertThat(p.phoneRecord("HITS").detail()).isEqualTo("1");
        assertThat(p.phoneRecord("BEST").score()).isEqualByComparingTo("300");
        mvc.perform(get("/api/phone/records/article/BEST").sessionAttr(SessionKeys.PLAYER_ID, p.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stockName").value("해솔전자"));
        mvc.perform(get("/api/phone/records/article/BEST").sessionAttr(SessionKeys.PLAYER_ID, other.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void yearBoundaryMissingMonthsAndMilestones() {
        Player p = player("records-month");
        ReflectionTestUtils.setField(p, "elapsedDays", 336);
        var dec = new AssetMonthRecord(p, 11, 500, 0, 0, 0, 0);
        PhoneRecords.assets(p, dec, null);
        assertThat(p.phoneRecord("RENT")).isNull();
        ReflectionTestUtils.setField(p, "elapsedDays", 366);
        var jan = new AssetMonthRecord(p, 12, 11_000_000_000L, 0, 0, 0, 0);
        ReflectionTestUtils.setField(jan, "compared", true);
        ReflectionTestUtils.setField(jan, "rent", 500L);
        PhoneRecords.assets(p, jan, dec);
        ReflectionTestUtils.setField(p, "elapsedDays", 425);
        PhoneRecords.assets(p, new AssetMonthRecord(p, 14, 50_000_000_000L, 0, 0, 0, 0), jan);
        p = reload(p);
        assertThat(p.phoneRecord("RENT").date()).isEqualTo("1년 12월");
        assertThat(p.phoneRecord("GROWTH").date()).isEqualTo("1년 12월");
        assertThat(p.phoneRecord("TEN_BILLION").day()).isEqualTo(366);
        assertThat(p.getUnreadRecordCount()).isEqualTo(3);
    }
}
