package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TenantStoryTests {
    private static final int DAY = 100;
    private final Player player = new Player("tenant-tester", "pw-hash");

    @Test
    void sameTenantStaysUntilMoveOutAndOnlyTheLineChanges() {
        OwnedBuilding building = studio(7L);
        building.moveIn(DAY);
        TenantStory arrived = story(building, DAY);
        TenantStory settled = story(building, DAY + 45);
        TenantStory longStay = story(building, DAY + 365);

        assertThat(settled.label()).isEqualTo(arrived.label());
        assertThat(longStay.label()).isEqualTo(arrived.label());
        assertThat(Set.of(arrived.line(), settled.line(), longStay.line())).hasSize(3);

        building.moveOut();
        assertThat(TenantStory.of(building, DAY + 400)).isEmpty();
    }

    @Test
    void lineFollowsRepairRentAndNotice() {
        OwnedBuilding building = studio(8L);
        TenantStoryCatalog.Group group = TenantStoryCatalog.find("원룸").orElseThrow();
        building.moveIn(DAY);

        building.setRentAdjustmentPercent(-10);
        assertThat(group.rentDown()).contains(story(building, DAY + 60).line());
        building.setRentAdjustmentPercent(10);
        assertThat(group.rentUp()).contains(story(building, DAY + 60).line());
        assertThat(story(building, DAY + 60).leaveReason()).isEqualTo("월세 부담으로 이사");
        building.requestRepair();
        assertThat(group.repair()).contains(story(building, DAY + 60).line());
        building.advanceRepairNeglectMonth();
        assertThat(group.repairLate()).contains(story(building, DAY + 60).line());
        building.startMoveOutNotice(15);
        assertThat(story(building, DAY + 60).line()).contains("이사");
    }

    @Test
    void rentThatWasAlreadyHighAtMoveInIsNotCalledARaise() {
        OwnedBuilding building = studio(9L);
        building.setRentAdjustmentPercent(15);
        building.moveIn(DAY);
        assertThat(TenantStoryCatalog.find("원룸").orElseThrow().rentUp()).doesNotContain(story(building, DAY + 60).line());
    }

    @Test
    void secretaryAndUnknownBuildingsKeepTheirOwnText() {
        OwnedBuilding secretary = studio(10L);
        secretary.moveInSecretaryTenant("secretary-1");
        assertThat(TenantStory.of(secretary, DAY)).isEmpty();

        OwnedBuilding unknown = building(11L, "없는 종류");
        unknown.moveIn(DAY);
        assertThat(TenantStory.of(unknown, DAY)).isEmpty();
    }

    @Test
    void buildingsFilledOnTheSameDayGetDifferentTenants() {
        Set<String> labels = new HashSet<>();
        for (long id = 1; id <= 12; id++) {
            OwnedBuilding building = studio(id);
            building.moveIn(DAY);
            labels.add(story(building, DAY).label());
        }
        assertThat(labels).hasSizeGreaterThanOrEqualTo(10);
    }

    @Test
    void businessNameAlreadyTellsTheTradeSoRoleIsNotRepeated() {
        OwnedBuilding shop = building(12L, "1층 상가");
        shop.moveIn(DAY);
        TenantStory tenant = story(shop, DAY);
        assertThat(tenant.role()).isEmpty();
        assertThat(tenant.label()).isEqualTo(tenant.name());
    }

    private TenantStory story(OwnedBuilding building, int today) {
        return TenantStory.of(building, today).orElseThrow();
    }

    private OwnedBuilding studio(long id) {
        return building(id, "원룸");
    }

    private OwnedBuilding building(long id, String typeName) {
        OwnedBuilding building = new OwnedBuilding(player, "청주", 1, typeName, "사창동 12평 원룸", 30_000_000L, 30_000_000L, 375_000L, 4);
        ReflectionTestUtils.setField(building, "id", id);
        return building;
    }
}
