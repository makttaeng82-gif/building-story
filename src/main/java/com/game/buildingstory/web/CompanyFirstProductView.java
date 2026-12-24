package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyLaunchDirection;
import com.game.buildingstory.domain.CompanyLaunchEvent;
import com.game.buildingstory.domain.CompanyLaunchProduct;
import com.game.buildingstory.domain.CompanyPrototypeResponse;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 첫 제품을 개발해 출시할 때까지의 화면 값. */
public record CompanyFirstProductView(
        int monthsDone,
        int monthsRequired,
        int progressPercent,
        String directionName,
        CompanyLaunchProduct developed,
        CompanyLaunchProduct target,
        List<CompanyLaunchProduct.Change> targetChanges,
        List<Choice> directions,
        String testReaction,
        List<Choice> testAnswers,
        List<Choice> launchEvents,
        List<CompanyLaunchProduct.Change> polishChanges,
        boolean canExtend
) {
    public static CompanyFirstProductView of(PlayerCompany company) {
        CompanyLaunchDirection direction = company.getLaunchDirection();
        CompanyLaunchProduct target = company.getLaunchProduct();
        long cash = company.getCorporateCash();
        boolean testOpen = company.isPrototypeTestOpen();
        return new CompanyFirstProductView(
                company.getCommercializationMonthsCompleted(),
                company.getCommercializationMonthsRequired(),
                company.getCommercializationMonthsCompleted() * 100 / company.getCommercializationMonthsRequired(),
                direction == null ? "" : direction.getDisplayName(),
                company.getDevelopedProduct(),
                target,
                CompanyLaunchProduct.BASE.changesTo(target),
                Arrays.stream(CompanyLaunchDirection.values()).map(item -> new Choice(
                        item.name(), item.getDisplayName(), item.getPromise(), changesFrom(CompanyLaunchProduct.BASE, item.getEffect()),
                        0L, true)).toList(),
                testOpen ? direction.getTestReaction() : "",
                testOpen ? Arrays.stream(CompanyPrototypeResponse.values()).map(item -> new Choice(
                        item.name(), item.getDisplayName(), item == CompanyPrototypeResponse.KEEP ? "변화 없음" : "",
                        changesFrom(target, direction.effectOf(item)), item.getCost(), cash >= item.getCost())).toList() : List.of(),
                Arrays.stream(CompanyLaunchEvent.values()).map(item -> new Choice(
                        item.name(), item.getDisplayName(), item.getEffectText(), List.of(),
                        item.getCost(), cash >= item.getCost())).toList(),
                changesFrom(target, CompanyLaunchProduct.POLISH),
                company.canExtendCommercialization());
    }

    private static List<CompanyLaunchProduct.Change> changesFrom(CompanyLaunchProduct from, CompanyLaunchProduct effect) {
        return from.changesTo(from.plus(effect));
    }

    public record Choice(String key, String name, String note, List<CompanyLaunchProduct.Change> changes,
                         long cost, boolean affordable) {
    }

    /** 출시 직후 한 번 보여 주는 장면. 개발하면서 고른 내용과 그 결과를 되짚는다. */
    public record LaunchScene(String serviceName, String companyName, boolean showcase, long firstUsers,
                              long firstRevenue, List<Step> steps, String promise) {
        public static LaunchScene of(PlayerCompany company, CompanyLaunchEvent event) {
            List<Step> steps = new ArrayList<>();
            CompanyLaunchProduct product = CompanyLaunchProduct.BASE;
            CompanyLaunchDirection direction = company.getLaunchDirection();
            if (direction != null) {
                product = addStep(steps, "개발 방향", direction.getDisplayName(), product, direction.getEffect());
                CompanyPrototypeResponse response = company.getPrototypeResponse();
                if (response != null && response != CompanyPrototypeResponse.KEEP) {
                    product = addStep(steps, "시제품 시험", response.getDisplayName(), product, direction.effectOf(response));
                }
            }
            if (company.isCommercializationExtended()) {
                addStep(steps, "출시 시점", "한 달 더 다듬기", product, CompanyLaunchProduct.POLISH);
            }
            steps.add(new Step("출시 방식", event.getDisplayName(), event.getEffectText(), List.of()));
            return new LaunchScene(company.getServiceName(), company.getCompanyName(),
                    event == CompanyLaunchEvent.SHOWCASE, company.getPaidUsers(), company.getMonthlyRecurringRevenue(),
                    steps, direction == null ? "" : direction.getPromise());
        }

        private static CompanyLaunchProduct addStep(
                List<Step> steps, String title, String choice, CompanyLaunchProduct from, CompanyLaunchProduct effect
        ) {
            steps.add(new Step(title, choice, "", changesFrom(from, effect)));
            return from.plus(effect);
        }
    }

    public record Step(String title, String choice, String note, List<CompanyLaunchProduct.Change> changes) {
    }
}
