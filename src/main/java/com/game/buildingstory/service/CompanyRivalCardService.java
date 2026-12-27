package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDilemmaService.ActionResult;
import com.game.buildingstory.service.CompanyDilemmaService.DilemmaView;
import com.game.buildingstory.service.CompanyDilemmaService.EffectBadge;
import com.game.buildingstory.service.CompanyDilemmaService.OptionView;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 경쟁사가 공세를 펴거나 흔들릴 때 대표가 고르는 대응. 한 번에 한 장, 세 회사를 합쳐 1년에 두 장까지 온다. */
@Service
public class CompanyRivalCardService {
    static final String ATTACK = "ATTACK";
    static final String CHECK = "CHECK";
    static final String OPENING = "OPENING";
    private static final long MINIMUM_BASE = 10_000_000_000L;
    private static final long HUNDRED_MILLION = 100_000_000L;

    private final CompanyCompetitorRepository competitorRepository;
    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final MoneyText moneyText;

    public CompanyRivalCardService(CompanyCompetitorRepository competitorRepository, PlayerRepository playerRepository,
                                   PlayerCompanyRepository companyRepository, CompanyCashLedgerService cashLedgerService,
                                   MoneyText moneyText) {
        this.competitorRepository = competitorRepository;
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.cashLedgerService = cashLedgerService;
        this.moneyText = moneyText;
    }

    @Transactional(readOnly = true)
    public Optional<DilemmaView> activeView(PlayerCompany company, long essentialMonthlyCost) {
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return Optional.empty();
        }
        return openCard(rivals(company), company).map(rival -> view(company, rival, essentialMonthlyCost));
    }

    /** 화면 한 장을 그리는 동안 한 번만 읽는다. */
    @Transactional(readOnly = true)
    public List<CompanyCompetitor> rivals(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "companyCompetitors",
                () -> competitorRepository.findByCompanyOrderById(company));
    }

    private Optional<CompanyCompetitor> openCard(List<CompanyCompetitor> rivals, PlayerCompany company) {
        return rivals.stream().filter(rival -> rival.hasOpenCard(company.getMarketMonthsProcessed())).findFirst();
    }

    private DilemmaView view(PlayerCompany company, CompanyCompetitor rival, long essentialMonthlyCost) {
        boolean attack = !OPENING.equals(rival.getCardKind());
        String key = rival.getCompetitorKey();
        int remaining = rival.getCardDueMonth() - company.getMarketMonthsProcessed();
        return new DilemmaView(rival.getId(), CHECK.equals(rival.getCardKind()) ? "경쟁사의 견제" : attack ? "경쟁사의 공세" : "경쟁사의 빈틈",
                CHECK.equals(rival.getCardKind()) ? CompanyRivalDynamicsService.checkTitle(key)
                        : attack ? CompanyRivalDynamicsService.attackTitle(key) : CompanyRivalDynamicsService.setbackTitle(key),
                String.format("지금 점유율은 우리 %.1f%%, %s %.1f%%입니다. ", company.getMarketShare(), rival.getName(), rival.getMarketShare())
                        + (attack ? CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " " + remainingMoveMonths(company, rival)
                        + "개월 동안 " + CompanyRivalPolicy.attack(key).style() + " 밀어붙입니다. 어떻게 맞설까요?"
                        : CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " 수습하는 동안 이용자가 흔들립니다. 이 틈을 어떻게 쓸까요?"),
                remaining + "개월 내 결정 · 넘기면 대응하지 않은 것으로 봅니다",
                remaining,
                options(company, rival, essentialMonthlyCost).stream().map(option -> option.view(company, moneyText)).toList());
    }

    private static int remainingMoveMonths(PlayerCompany company, CompanyCompetitor rival) {
        return Math.max(1, rival.getBoostUntilMonth() - company.getMarketMonthsProcessed());
    }

    @Transactional
    public boolean markAwardSeen(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return companyRepository.findByPlayer(player).map(company -> {
            company.getRivalRecord().markAwardSeen();
            return true;
        }).orElse(false);
    }

    @Transactional
    public ActionResult choose(long playerId, long rivalId, String optionKey, long essentialMonthlyCost) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        PlayerCompany company = player == null ? null : companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return new ActionResult(false, "지금은 경쟁사에 대응할 수 없습니다.");
        }
        CompanyCompetitor rival = openCard(competitorRepository.findByCompanyOrderById(company), company)
                .filter(item -> item.getId().equals(rivalId)).orElse(null);
        if (rival == null) {
            return new ActionResult(false, "이미 결정했거나 기한이 지난 안건입니다.");
        }
        Option option = options(company, rival, essentialMonthlyCost).stream()
                .filter(item -> item.key().equals(optionKey)).findFirst().orElse(null);
        if (option == null) {
            return new ActionResult(false, "고를 수 없는 대응입니다.");
        }
        if (option.cost() > 0 && !cashLedgerService.withdraw(company,
                "rival-card:" + rival.getCompetitorKey() + ":" + rival.getCardOfferedMonth(),
                CompanyCashFlowType.OPERATING, rival.getName() + " 대응 · " + option.label(), option.cost())) {
            return new ActionResult(false, "법인 현금이 부족합니다. 필요 금액 " + moneyText.format(option.cost()));
        }
        int month = company.getMarketMonthsProcessed();
        if (option.score() != null) {
            rival.startMove(option.moveLabel(), option.score(),
                    Math.max(rival.getBoostUntilMonth(), month + option.months()), company.getMarketShare());
        }
        company.applyDilemmaOutcome(option.benchmark(), 0, 0, 0, 0, option.debt(), 0.0, 0.0);
        rival.closeCard();
        company.getRivalRecord().respond(rival.getName() + " 대응 · " + option.label());
        competitorRepository.save(rival);
        companyRepository.save(company);
        return new ActionResult(true, option.label() + " 결정 · " + option.result());
    }

    private List<Option> options(PlayerCompany company, CompanyCompetitor rival, long essentialMonthlyCost) {
        long base = Math.max(MINIMUM_BASE, essentialMonthlyCost);
        String name = rival.getName();
        if (OPENING.equals(rival.getCardKind())) {
            int gain = Math.max(5, (int) Math.round(company.getPrototypeBenchmark() * 0.02));
            return List.of(
                    new Option("LURE", "이탈 고객 데려오기", CompanyRivalPolicy.josa(name, "을", "를") + " 떠나려는 이용자에게 이전 혜택을 줍니다.",
                            cost(base, 0.12), -10.0, 3, "이용자 이탈 중", 0, 0,
                            name + " 경쟁력 크게 하락 · 3개월", "good", name + "의 이용자가 흔들립니다."),
                    new Option("OUTRUN", "기술 격차 벌리기", CompanyRivalPolicy.josa(name, "이", "가") + " 멈춘 사이 개발 인력을 몰아 성능을 앞당깁니다.",
                            cost(base, 0.10), null, 0, null, gain, 2, null, null, "우리 기술 점수가 " + gain + "점 올랐습니다."),
                    new Option("STAY", "우리 제품 다지기", "흔들리지 않고 밀린 정비를 끝냅니다.",
                            0, null, 0, null, 0, -2, null, null, "밀린 정비를 끝냈습니다."));
        }
        var contest = CompanyRivalPolicy.contest(company, rival);
        double score = contest.counterScore(rival.boostAt(company.getMarketMonthsProcessed() + 1));
        String compare = String.format("%s에서 우리 %.0f점, %s %.0f점입니다. ", contest.field(), contest.ours(), name, contest.theirs());
        int left = remainingMoveMonths(company, rival);
        int counterMonths = Math.max(4, left);
        return List.of(
                new Option("MATCH", "맞불", "같은 규모로 혜택을 내걸어 공세를 막습니다.",
                        cost(base, 0.10), 0.0, left, "맞불에 막힌 공세", 0, 0,
                        name + " 공세 효과 사라짐", "good", name + "의 공세가 힘을 잃었습니다."),
                new Option("COUNTER", contest.field() + " 역공", compare + (contest.ahead() ? "앞서 있어 오히려 밀어붙일 수 있습니다."
                        : contest.behind() ? "밀리고 있어 공세를 조금 줄이는 데 그칩니다." : "비슷해서 공세를 막아 내는 정도입니다."),
                        cost(base, 0.15), score, counterMonths, score < 0 ? "역공에 밀리는 중" : "공세 이어 가는 중", 0, 3,
                        contest.ahead() ? name + " 경쟁력 하락 · " + counterMonths + "개월" : contest.behind() ? name + " 공세 일부 남음 · " + counterMonths + "개월"
                                : name + " 공세 효과 사라짐", contest.behind() ? "danger" : "good",
                        contest.ahead() ? CompanyRivalPolicy.josa(name, "을", "를") + " 되레 밀어붙였습니다." : contest.behind() ? name + "의 공세를 조금 줄였습니다."
                                : name + "의 공세를 막아 냈습니다."),
                new Option("STAY", "우리 제품 다지기", "싸움에 돈을 쓰지 않고 밀린 정비를 끝냅니다. 공세는 그대로 받습니다.",
                        0, null, 0, null, 0, -2, name + " 공세 그대로 · " + left + "개월", "danger", "공세를 받으며 제품을 다졌습니다."));
    }

    private static long cost(long base, double ratio) {
        return Math.max(1, Math.round(base * ratio / HUNDRED_MILLION)) * HUNDRED_MILLION;
    }

    /** score가 null이면 상대의 지금 상태를 건드리지 않는다. */
    private record Option(String key, String label, String description, long cost, Double score, int months, String moveLabel,
                          int benchmark, int debt, String rivalEffect, String rivalTone, String result) {
        OptionView view(PlayerCompany company, MoneyText moneyText) {
            List<EffectBadge> badges = new ArrayList<>();
            if (rivalEffect != null) badges.add(new EffectBadge(rivalEffect, rivalTone));
            if (benchmark != 0) badges.add(new EffectBadge("우리 기술 +" + benchmark, "good"));
            if (debt != 0) {
                int now = company.getTechnicalDebt();
                badges.add(new EffectBadge("기술부채 " + now + " → " + Math.max(0, now + debt), debt < 0 ? "good" : "danger"));
            }
            boolean affordable = company.getCorporateCash() >= cost;
            return new OptionView(key, label, description, cost == 0 ? "비용 없음" : "-" + moneyText.format(cost),
                    cost == 0 ? "muted" : "warn", badges, affordable, affordable ? "" : "법인 현금 부족");
        }
    }
}
