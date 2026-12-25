package com.game.buildingstory.service;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 상장사들의 숫자를 나란히 놓고 한 회사가 중간보다 높은지 낮은지 알려준다.
 *
 * <p>중간값과 견주므로 높은 회사와 낮은 회사의 수가 같다. 그래서 회사 사정을 확률에 넣어도 전체 평균은 바뀌지 않는다.</p>
 */
record CompanyStandings(Map<CompanyMetric, Map<String, Double>> values) {

    boolean knows(CompanyMetric metric, String stockKey) {
        return values.getOrDefault(metric, Map.of()).containsKey(stockKey);
    }

    double value(CompanyMetric metric, String stockKey) {
        return values.get(metric).get(stockKey);
    }

    double median(CompanyMetric metric) {
        double[] sorted = values.getOrDefault(metric, Map.of()).values().stream().mapToDouble(Double::doubleValue).sorted().toArray();
        if (sorted.length == 0) {
            return 0;
        }
        int middle = sorted.length / 2;
        return sorted.length % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2;
    }

    /** 중간보다 높으면 1, 낮으면 -1, 같거나 모르면 0. */
    int side(CompanyMetric metric, String stockKey) {
        return knows(metric, stockKey) ? (int) Math.signum(value(metric, stockKey) - median(metric)) : 0;
    }

    /** 같은 업종처럼 일부 회사끼리만 견줄 때 쓴다. */
    CompanyStandings among(Collection<String> stockKeys) {
        Map<CompanyMetric, Map<String, Double>> narrowed = new EnumMap<>(CompanyMetric.class);
        values.forEach((metric, byStock) -> narrowed.put(metric, byStock.entrySet().stream()
                .filter(entry -> stockKeys.contains(entry.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))));
        return new CompanyStandings(narrowed);
    }
}
