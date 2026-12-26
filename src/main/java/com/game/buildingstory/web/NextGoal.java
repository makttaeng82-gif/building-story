package com.game.buildingstory.web;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.service.BuildingCatalog;
import com.game.buildingstory.service.BuildingTradeService;
import com.game.buildingstory.service.CompanyFoundationEligibilityService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.service.ReputationCatalog;
import com.game.buildingstory.service.ReputationTier;
import com.game.buildingstory.service.SecretaryRecruitCatalog;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 초보자 미션이 끝난 뒤 기업을 세울 때까지 도시 화면에 보여 줄 다음 목표 하나를 고른다.
 * 기업 설립에 꼭 필요한 일만 순서대로 본다: 퇴사 → 도시마다 2호(비서) → 서울 3호·4호 → 설립 준비.
 */
@Component
public class NextGoal {
    private final ReputationCatalog reputations;
    private final BuildingCatalog buildings;
    private final CompanyFoundationEligibilityService eligibility;

    public NextGoal(ReputationCatalog reputations, BuildingCatalog buildings, CompanyFoundationEligibilityService eligibility) {
        this.reputations = reputations;
        this.buildings = buildings;
        this.eligibility = eligibility;
    }

    public Goal of(Player player, List<OwnedBuilding> owned, Map<String, SecretaryBond> bonds, Map<String, Boolean> cityUnlocks) {
        if (player.isEmployed()) {
            ReputationTier fullTime = tier("세종", 2);
            if (player.getReputation() < fullTime.requiredReputation()) {
                return reputationGoal(player, "세종 2호 열기", fullTime, " · 퇴사도 필요합니다");
            }
            String reason = "세종 2호부터는 퇴사해야 살 수 있습니다";
            return player.canResign()
                    ? new Goal("퇴사하고 전업 건물주 되기", reason, null, "퇴사 고민하기", "resign", null)
                    : new Goal("퇴사하고 전업 건물주 되기", reason, player.getElapsedDays() + player.daysUntilResignAvailable(), null, null, null);
        }
        for (String key : SecretaryRecruitCatalog.SECRETARY_KEYS) {
            String city = SecretaryRecruitCatalog.homeCity(key);
            if (!Boolean.TRUE.equals(cityUnlocks.get(city))) {
                return reputationGoal(player, city + " 열기", tier(city, 1), "");
            }
            if (!bonds.get(key).isMet() && !owns(owned, city, 2)) {
                return buildingGoal(player, owned, city, 2, "사면 이 도시를 맡을 비서를 만납니다");
            }
        }
        if (!player.isSeoul3GrantClaimed() && !owns(owned, "서울", 3)) {
            return buildingGoal(player, owned, "서울", 3, "사면 정부 창업 지원금 100억원을 받습니다");
        }
        if (!player.isCompanyContentUnlocked() && !player.hasCompanyUnlockSchedule() && !owns(owned, "서울", 4)) {
            return buildingGoal(player, owned, "서울", 4, "사고 180일이 지나면 기업 설립 제안이 옵니다");
        }
        var status = eligibility.status(player);
        boolean funded = player.getCash() >= PlayerCompanyService.MINIMUM_INVESTMENT;
        boolean ready = status.secretariesReady() && status.propertyHandoverReady() && funded;
        String secretaries = "숙련도·호감도 30 비서 " + status.readySecretaryCount() + "/6명";
        // 관리직원은 설립 제안을 받은 뒤에야 뽑을 수 있다.
        String progress = secretaries + " · 관리직원 " + status.readyPropertyManagerCount() + "/6명"
                + (funded ? "" : " · 설립 자금 1,500억원 필요");
        if (!player.isCompanyContentUnlocked()) {
            return new Goal("기업 설립 준비하기", secretaries + (funded ? "" : " · 설립 자금 1,500억원 필요"),
                    player.companyUnlockDaysLeft() > 0 ? player.getElapsedDays() + player.companyUnlockDaysLeft() : null, null, null, null);
        }
        return ready
                ? new Goal("AI 기업 설립하기", "설립 조건을 모두 채웠습니다", null, "설립하러 가기", "company", null)
                : new Goal("기업 설립 조건 채우기", progress, null, "조건 보기", "company", null);
    }

    private Goal buildingGoal(Player player, List<OwnedBuilding> owned, String city, int slot, String reward) {
        ReputationTier tier = tier(city, slot);
        if (player.getReputation() < tier.requiredReputation()) {
            return reputationGoal(player, city + " " + slot + "호 열기", tier, "");
        }
        String name = buildings.byCity(city).stream().filter(spec -> spec.slot() == slot).findFirst().orElseThrow().name();
        boolean here = city.equals(player.getCurrentCity());
        boolean full = owned.stream().filter(building -> city.equals(building.getCity())).count() >= BuildingTradeService.CITY_BUILDING_LIMIT;
        return new Goal(city + " " + slot + "호 구매하기", name + " · " + (full ? city + "에 8채가 다 차서 한 채를 팔아야 살 수 있습니다" : reward), null,
                here ? "매물 보기" : city + " 가기", here ? "market" : "city", city);
    }

    private static Goal reputationGoal(Player player, String title, ReputationTier tier, String note) {
        return new Goal(title, String.format("평판 %,d / %,d", player.getReputation(), tier.requiredReputation()) + note,
                null, "평판 올리기", "reputation", null);
    }

    private ReputationTier tier(String city, int slot) {
        return reputations.unlockTierForBuilding(city, slot).orElseThrow();
    }

    private static boolean owns(List<OwnedBuilding> owned, String city, int slot) {
        return owned.stream().anyMatch(building -> city.equals(building.getCity()) && Integer.valueOf(slot).equals(building.getBuildingSlot()));
    }

    /** targetDay가 있으면 그날까지 남은 날을 함께 보여 준다. action은 resign·market·city·reputation·company 중 하나이거나 없다. */
    public record Goal(String title, String detail, Integer targetDay, String actionLabel, String action, String city) {}
}
