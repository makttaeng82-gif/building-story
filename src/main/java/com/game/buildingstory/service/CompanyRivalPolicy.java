package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.List;

/** 경쟁사의 성격, 분기 성패, 공세의 세기를 정하는 수치. 상태를 바꾸지 않는다. */
final class CompanyRivalPolicy {
    static final int GENERATION_MONTHS = 42;
    static final List<Integer> GENERATION_TRENDS = List.of(30, 0, -30);
    static final int ATTACK_MONTHS = 4;
    static final double ATTACK_SCORE = 10.0;
    static final int SETBACK_MONTHS = 3;
    static final double SETBACK_SCORE = -5.0;
    static final int CARD_MONTHS = 2;
    static final int CARDS_PER_YEAR = 2;
    /** 상대가 잘하는 분야에서 이만큼 앞서거나 뒤져야 우열이 갈린다. */
    static final double EDGE = 0.10;
    static final double DOMINANT_SHARE = 33.0;

    enum Quarter { BREAKTHROUGH, STEADY, DELAYED, SETBACK }

    private record Odds(int breakthrough, int steady, int delayed,
                        double breakthroughGrowth, double steadyGrowth, double delayedGrowth, double setbackGrowth) {
    }

    private static Odds odds(String key) {
        return switch (key) {
            case "frontier" -> new Odds(25, 40, 15, 2.4, 1.2, 0.3, -0.6);
            case "popular" -> new Odds(12, 64, 16, 1.9, 1.16, 0.4, -0.4);
            default -> new Odds(10, 70, 12, 1.9, 1.2, 0.4, -1.0);
        };
    }

    /** 점유율 1위인 경쟁사는 안주해 대박이 줄고 실패가 는다. 시장의 3분의 1을 넘기면 견제까지 받아 더 심해진다. */
    static int leaderPenalty(boolean leading, double share) {
        return !leading ? 0 : share >= DOMINANT_SHARE ? 24 : 12;
    }

    /** roll은 0~99, penalty는 선두가 받는 불리함이다. */
    static Quarter quarter(String key, int penalty, int roll) {
        Odds odds = odds(key);
        roll += penalty;
        if (roll < odds.breakthrough()) return Quarter.BREAKTHROUGH;
        if (roll < odds.breakthrough() + odds.steady()) return Quarter.STEADY;
        return roll < odds.breakthrough() + odds.steady() + odds.delayed() ? Quarter.DELAYED : Quarter.SETBACK;
    }

    static double growth(String key, Quarter quarter) {
        Odds odds = odds(key);
        return switch (quarter) {
            case BREAKTHROUGH -> odds.breakthroughGrowth();
            case STEADY -> odds.steadyGrowth();
            case DELAYED -> odds.delayedGrowth();
            case SETBACK -> odds.setbackGrowth();
        };
    }

    /** 우리가 앞서고 있어 상대가 움직일 이유가 있는지. 프론티어AI는 기술, 나머지는 점유율을 본다. */
    static boolean provoked(PlayerCompany company, CompanyCompetitor rival) {
        return "frontier".equals(rival.getCompetitorKey())
                ? company.getPrototypeBenchmark() > rival.getBenchmark()
                : company.getMarketShare() > rival.getMarketShare();
    }

    /** 상대가 가장 잘하는 분야에서 우리와 상대의 수치. */
    static Contest contest(PlayerCompany company, CompanyCompetitor rival) {
        return switch (rival.getCompetitorKey()) {
            case "frontier" -> new Contest("기술", company.getPrototypeBenchmark(), rival.getBenchmark());
            case "popular" -> new Contest("마케팅", company.getMarketingEffect(), rival.getMarketing());
            default -> new Contest("보안", company.getProductSecurity(), rival.getSecurity());
        };
    }

    record Contest(String field, double ours, double theirs) {
        boolean ahead() { return ours >= theirs * (1 + EDGE); }
        boolean behind() { return ours <= theirs * (1 - EDGE); }

        /** 역공 뒤 상대에게 남는 경쟁력. */
        double counterScore() { return ahead() ? -8.0 : behind() ? 6.0 : -2.0; }
    }

    /** 회사 이름 뒤의 조사. 영문은 읽는 소리에 맞춘다. */
    static String josa(String name, String closed, String open) {
        char last = Character.toUpperCase(name.charAt(name.length() - 1));
        if (last >= 'A' && last <= 'Z') {
            return name + ("LMNR".indexOf(last) >= 0 ? closed : open);
        }
        return NpcCompanyListingService.withJosa(name, closed, open);
    }

    private CompanyRivalPolicy() {
    }
}
