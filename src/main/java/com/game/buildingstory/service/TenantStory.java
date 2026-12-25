package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedBuilding;

import java.util.List;
import java.util.Optional;

/**
 * 일반 세입자 한 팀의 이름과 지금 하는 말.
 *
 * <p>따로 저장하지 않는다. 건물 번호와 입주일로 고르므로 나갈 때까지 같은 세입자이고, 새로 들어오면 바뀐다.
 * 가게와 회사는 이름에 업종이 들어 있어 {@code role}을 비운다.
 * 보여 주기만 할 뿐 월세와 퇴거 확률에는 쓰지 않는다.</p>
 */
public record TenantStory(String name, String role, String line, String leaveReason) {
    private static final int NEW_TENANT_DAYS = 45;
    private static final int LONG_STAY_DAYS = 365;

    /** 공실, 비서·후배, 특수임대, 특화 운영사업 건물에는 일반 세입자가 없다. */
    public static Optional<TenantStory> of(OwnedBuilding building, int today) {
        if (!building.isOccupied() || building.isProtectedTenant() || building.isSecretaryResident()
                || building.hasActiveSpecialLease() || building.isSpecializedBusiness()) {
            return Optional.empty();
        }
        return TenantStoryCatalog.find(building.getTypeName()).map(group -> {
            Integer moveInDay = building.getTenantMoveInDayCount();
            long seed = mix(building.getId() * 1_000_003L + (moveInDay == null ? 0 : moveInDay));
            TenantStoryCatalog.Profile profile = pick(group.profiles(), seed);
            return new TenantStory(
                    pick(group.names(), mix(seed)) + profile.nameSuffix(),
                    profile.nameSuffix().isBlank() ? profile.role() : "",
                    line(building, group, profile, mix(seed + 1), today),
                    rentRaised(building) ? "월세 부담으로 이사" : profile.leave());
        });
    }

    public String label() {
        return role.isBlank() ? name : name + " · " + role;
    }

    private static String line(OwnedBuilding building, TenantStoryCatalog.Group group, TenantStoryCatalog.Profile profile, long seed, int today) {
        if (building.hasMoveOutNotice()) {
            return rentRaised(building) ? "월세가 부담돼서 이사를 준비하고 있어요." : "곧 이사합니다. 남은 기간 잘 부탁드려요.";
        }
        if (building.isRepairRequested()) {
            return pick(building.getRepairNeglectedMonths() > 0 ? group.repairLate() : group.repair(), seed);
        }
        if (rentRaised(building)) {
            return pick(group.rentUp(), seed);
        }
        if (building.getRentAdjustmentPercent() <= -10) {
            return pick(group.rentDown(), seed);
        }
        Integer moveInDay = building.getTenantMoveInDayCount();
        if (moveInDay == null) {
            return profile.settled();
        }
        int stayed = today - moveInDay;
        if (stayed < NEW_TENANT_DAYS) {
            return profile.arrive();
        }
        return stayed < LONG_STAY_DAYS ? profile.settled() : profile.longStay();
    }

    private static boolean rentRaised(OwnedBuilding building) {
        return building.getRentAdjustmentPercent() > building.getTenantContractRentPercent();
    }

    private static <T> T pick(List<T> from, long seed) {
        return from.get((int) Math.floorMod(seed, (long) from.size()));
    }

    /** 붙어 있는 건물 번호와 날짜도 서로 다른 값으로 흩는다. */
    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
