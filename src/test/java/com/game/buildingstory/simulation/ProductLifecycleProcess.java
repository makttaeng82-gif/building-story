package com.game.buildingstory.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 장기 시뮬레이터용 제품 수명주기. 운영 규칙(4/8년, 후속 출시, ±300bp)을 단순 재현한다. */
final class ProductLifecycleProcess {
    private static final int UPDATES_PER_YEAR = 73;
    private static final int GROWTH = 0;
    private static final int MATURE = 1;
    private static final int DECLINE = 2;
    private static final int RETIRED = 3;

    private record Product(int stage, int shareBasisPoints, int nextUpdate, int growthYears) {
        Product withStage(int nextStage, int nextUpdate) {
            return new Product(nextStage, shareBasisPoints, nextUpdate, growthYears);
        }
    }

    private final List<Product> products = new ArrayList<>();
    private final Random random;

    ProductLifecycleProcess(String stockKey, Random random) {
        this.random = random;
        int base = Math.floorMod(stockKey.hashCode(), 3);
        int[] shares = {6_000, 4_000};
        for (int index = 0; index < 2; index++) {
            int stage = (base + index) % 3;
            int ageYears = switch (stage) {
                case GROWTH -> 2;
                case MATURE -> 5;
                default -> 9;
            };
            int next = switch (stage) {
                case GROWTH -> (4 - ageYears) * UPDATES_PER_YEAR;
                case MATURE -> (8 - ageYears) * UPDATES_PER_YEAR;
                default -> (10 - ageYears) * UPDATES_PER_YEAR;
            };
            products.add(new Product(stage, shares[index], next, 4));
        }
    }

    void advance(int update) {
        for (int index = 0; index < products.size(); index++) {
            Product product = products.get(index);
            if (product.stage() == RETIRED || product.nextUpdate() > update) {
                continue;
            }
            if (product.stage() == GROWTH) {
                products.set(index, product.withStage(MATURE, update + 4 * UPDATES_PER_YEAR));
            } else if (product.stage() == MATURE) {
                products.set(index, product.withStage(DECLINE, update + 2 * UPDATES_PER_YEAR));
            } else {
                products.set(index, new Product(RETIRED, product.shareBasisPoints(), Integer.MAX_VALUE, 4));
                products.add(successor(product, update));
            }
        }
    }

    int adjustmentBasisPoints() {
        int totalShare = 0;
        int weighted = 0;
        for (Product product : products) {
            if (product.stage() == RETIRED) {
                continue;
            }
            totalShare += product.shareBasisPoints();
            int stageBasisPoints = switch (product.stage()) {
                case GROWTH -> 300;
                case MATURE -> 0;
                default -> -300;
            };
            weighted += product.shareBasisPoints() * stageBasisPoints;
        }
        return totalShare == 0 ? 0 : Math.clamp(weighted / totalShare, -300, 300);
    }

    private Product successor(Product retired, int update) {
        int roll = random.nextInt(100);
        int multiplier;
        int growthYears;
        if (roll < 10) {
            multiplier = 120;
            growthYears = 6;
        } else if (roll < 40) {
            multiplier = 105;
            growthYears = 4;
        } else if (roll < 80) {
            multiplier = 90;
            growthYears = 3;
        } else if (roll < 95) {
            multiplier = 75;
            growthYears = 2;
        } else {
            multiplier = 50;
            growthYears = 1;
        }
        int share = Math.clamp(retired.shareBasisPoints() * multiplier / 100, 1_000, 6_000);
        int stage = multiplier >= 105 ? GROWTH : multiplier == 50 ? DECLINE : MATURE;
        int next = update + switch (stage) {
            case GROWTH -> growthYears * UPDATES_PER_YEAR;
            case MATURE -> 4 * UPDATES_PER_YEAR;
            default -> UPDATES_PER_YEAR;
        };
        return new Product(stage, share, next, growthYears);
    }
}
