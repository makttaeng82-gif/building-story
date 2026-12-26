package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedGiftItem;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.domain.SecretaryTenantEvent;
import com.game.buildingstory.domain.SecretaryTenantEventStatus;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedGiftItemRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryTenantEventRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 비서가 세입자로 입주해 부탁을 하던 예전 저장파일을 새 규칙으로 옮긴다.
 *
 * <p>옮긴 플레이어에는 표시를 남기므로 두 번 실행되지 않는다.</p>
 */
@Component
@Order
public class SecretaryRecruitMigration implements ApplicationRunner {
    /** 업데이트로 달라진 것을 한 번 알려 주는 창. 본문의 "비서 키|설명" 줄은 화면에서 비서 한 줄로 보인다. */
    static final String NOTICE_EFFECT = "SECRETARY_UPDATE";
    private static final String OLD_EVENT_PREFIX = "SECRETARY_TENANT_";
    private static final String CHIEF_KEY = "secretary-6";
    /** 상점에서 사 두던 선물의 옛 가격. 새 가격으로 돌려주면 6~20배가 된다. */
    private static final Map<String, Long> OLD_GIFT_PRICES = Map.of(
            "coffee-beans", 150_000L,
            "fountain-pen", 500_000L,
            "premium-perfume", 2_500_000L,
            "jewelry", 12_500_000L,
            "incentive", 50_000_000L
    );

    private final PlayerRepository playerRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final SecretaryTenantEventRepository tenantEventRepository;
    private final GameEventRepository gameEventRepository;
    private final EventFlowService eventFlowService;
    private final SecretaryRecruitService recruitService;
    private final OwnedGiftItemRepository ownedGiftItemRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;

    public SecretaryRecruitMigration(
            PlayerRepository playerRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            SecretaryTenantEventRepository tenantEventRepository,
            GameEventRepository gameEventRepository,
            EventFlowService eventFlowService,
            SecretaryRecruitService recruitService,
            OwnedGiftItemRepository ownedGiftItemRepository,
            MonthlyRecordRepository monthlyRecordRepository
    ) {
        this.playerRepository = playerRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.tenantEventRepository = tenantEventRepository;
        this.gameEventRepository = gameEventRepository;
        this.eventFlowService = eventFlowService;
        this.recruitService = recruitService;
        this.ownedGiftItemRepository = ownedGiftItemRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        playerRepository.findBySecretaryRecruitReadyIsNull().forEach(this::upgrade);
    }

    void upgrade(Player player) {
        announce(player, migrate(player), refundOldGifts(player));
    }

    /** 자리가 바뀐 비서나 돌려준 선물값이 있을 때만 알린다. */
    private void announce(Player player, Map<String, String> changes, long refund) {
        if (changes.isEmpty() && refund == 0) {
            return;
        }
        List<String> lines = new ArrayList<>();
        if (!changes.isEmpty()) {
            lines.add("이제 비서마다 맡은 도시가 정해져 있습니다.");
            changes.forEach((key, change) -> lines.add(key + "|" + change));
        }
        if (refund > 0) {
            lines.add("상점에서 사 둔 선물은 현금 " + String.format("%,d", refund) + "원으로 돌려드렸습니다.");
            lines.add("선물은 이제 휴대폰 1:1 문자에서 바로 전합니다.");
        }
        gameEventRepository.save(new GameEvent(player, "secretary_update", "비서실이 이렇게 바뀌었습니다",
                String.join("\n", lines), "", NOTICE_EFFECT, "확인"));
        player.pause();
    }

    /** 사 두고 안 준 선물은 돈으로 돌려주고 지운다. 지우고 나면 다시 돌려줄 것이 없다. */
    long refundOldGifts(Player player) {
        List<OwnedGiftItem> gifts = ownedGiftItemRepository.findByPlayer(player);
        long refund = gifts.stream()
                .mapToLong(gift -> OLD_GIFT_PRICES.getOrDefault(gift.getGiftKey(), 0L) * gift.getQuantity())
                .sum();
        if (refund > 0) {
            player.addCash(refund);
            monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.BUILDING_SELL, "선물 환급", refund, 0, null,
                    "선물은 이제 1:1 문자에서 바로 전합니다"));
        }
        ownedGiftItemRepository.deleteAll(gifts);
        return refund;
    }

    /** 새 규칙으로 옮기고, 자리가 바뀐 비서와 그 설명을 돌려준다. */
    Map<String, String> migrate(Player player) {
        Map<String, String> changes = new TreeMap<>();
        closeOldEventWindows(player);
        List<SecretaryTenantEvent> oldEvents = tenantEventRepository.findByPlayer(player);
        List<String> helped = oldEvents.stream()
                .filter(event -> event.getStatus() == SecretaryTenantEventStatus.REQUEST_ACCEPTED
                        || event.getStatus() == SecretaryTenantEventStatus.HIRE_AVAILABLE)
                .map(SecretaryTenantEvent::getSecretaryKey)
                .toList();
        tenantEventRepository.deleteAll(oldEvents);

        List<OwnedSecretary> secretaries = ownedSecretaryRepository.findByPlayerOrderById(player);
        for (OwnedSecretary secretary : secretaries) {
            SecretaryBond bond = recruitService.savedBond(player, secretary.getSecretaryKey());
            bond.meet(player.getElapsedDays());
            if (secretary.getProficiency() >= 30 && secretary.getAffinity() >= 30) {
                // 이미 30/30인 비서의 기업 조건 충족 창은 월급이 밀려 있었어도 지나간 것으로 본다.
                bond.becomeFoundingMember(player.getElapsedDays());
            }
            String before = secretary.getAssignedCity();
            recruitService.assignHome(player, secretary);
            String after = secretary.getAssignedCity();
            if (!Objects.equals(before, after)) {
                changes.put(secretary.getSecretaryKey(),
                        (before == null ? "배치 대기" : before) + " → " + (after == null ? "기업 합류 대기" : after));
            }
        }
        boolean chiefJoined = secretaries.stream().anyMatch(secretary -> CHIEF_KEY.equals(secretary.getSecretaryKey()));
        ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(OwnedBuilding::isProtectedTenant)
                .filter(building -> !(chiefJoined && recruitService.isChiefResidence(building)))
                .forEach(building -> {
                    String key = building.getResidentSecretaryKey();
                    if (key != null && !helped.contains(key)
                            && secretaries.stream().noneMatch(secretary -> key.equals(secretary.getSecretaryKey()))) {
                        changes.put(key, "세입자에서 나감 · " + SecretaryRecruitCatalog.homeCity(key) + " 2호 건물에서 다시 만남");
                    }
                    // 비서가 나간 자리에는 일반 세입자가 바로 들어와 월세가 끊기지 않는다.
                    building.moveOut();
                    building.moveIn(player.getElapsedDays());
                });
        // 부탁을 이미 들어준 비서는 합류한 것으로 본다.
        helped.forEach(key -> {
            String city = recruitService.join(player, key).getAssignedCity();
            changes.put(key, city == null ? "합류 · 기업 합류 대기" : city + " 담당으로 합류");
        });
        player.markSecretaryRecruitReady();
        return changes;
    }

    private void closeOldEventWindows(Player player) {
        boolean closed = false;
        for (GameEvent event : gameEventRepository.findByPlayerAndStatus(player, GameEventStatus.ACTIVE)) {
            if (event.getEffectKey().startsWith(OLD_EVENT_PREFIX)) {
                event.complete();
            } else if (GameEventCatalog.EFFECT_FIRST_TENANT_MOVE_IN.equals(event.getEffectKey())) {
                // 후배가 입주하던 옛 창은 닫고, 첫 세입자가 들어온 것으로 이어 간다.
                eventFlowService.completeEvent(player.getId(), event.getId());
            } else {
                continue;
            }
            closed = true;
        }
        if (closed && gameEventRepository.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).isEmpty()) {
            player.resume();
        }
    }
}
