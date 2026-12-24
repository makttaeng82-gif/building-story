package com.game.buildingstory.domain;

import java.util.ArrayList;
import java.util.List;

/** 첫 제품의 출시 수치. 개발 중 고른 내용이 여기에 더해진다. */
public record CompanyLaunchProduct(
        int benchmark, int completeness, int stability, int security, int efficiency, int technicalDebt) {

    /** 아무것도 고르지 않았을 때의 출시 수치. */
    public static final CompanyLaunchProduct BASE = new CompanyLaunchProduct(200, 35, 65, 45, 55, 15);
    /** 한 달 더 다듬었을 때 더해지는 수치. */
    public static final CompanyLaunchProduct POLISH = new CompanyLaunchProduct(0, 2, 4, 0, 0, -4);

    public CompanyLaunchProduct plus(CompanyLaunchProduct other) {
        return new CompanyLaunchProduct(
                benchmark + other.benchmark, completeness + other.completeness, stability + other.stability,
                security + other.security, efficiency + other.efficiency, technicalDebt + other.technicalDebt);
    }

    /** 이 제품에서 next로 바뀔 때 달라지는 수치만 돌려준다. 좋아지는 것이 먼저 나온다. */
    public List<Change> changesTo(CompanyLaunchProduct next) {
        List<Change> changes = new ArrayList<>();
        add(changes, "성능", benchmark, next.benchmark, true);
        add(changes, "완성도", completeness, next.completeness, true);
        add(changes, "안정성", stability, next.stability, true);
        add(changes, "보안", security, next.security, true);
        add(changes, "연산효율", efficiency, next.efficiency, true);
        add(changes, "기술부채", technicalDebt, next.technicalDebt, false);
        changes.sort((left, right) -> Boolean.compare(right.better(), left.better()));
        return changes;
    }

    private static void add(List<Change> changes, String label, int from, int to, boolean higherIsBetter) {
        if (from != to) {
            changes.add(new Change(label, from, to, (to > from) == higherIsBetter));
        }
    }

    public record Change(String label, int from, int to, boolean better) {
    }
}
