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

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 비서가 세입자로 입주해 부탁을 하던 예전 저장파일을 새 규칙으로 옮긴다.
 *
 * <p>옮긴 플레이어에는 표시를 남기므로 두 번 실행되지 않는다.</p>
 */
@Component
@Order
public class SecretaryRecruitMigration implements ApplicationRunner {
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
        playerRepository.findBySecretaryRecruitReadyIsNull().forEach(this::migrate);
        refundOldGifts();
    }

    /** 사 두고 안 준 선물은 돈으로 돌려주고 지운다. 지우고 나면 다시 돌려줄 것이 없다. */
    void refundOldGifts() {
        List<OwnedGiftItem> gifts = ownedGiftItemRepository.findAll();
        gifts.stream().collect(Collectors.groupingBy(OwnedGiftItem::getPlayer)).forEach((player, owned) -> {
            long refund = owned.stream()
                    .mapToLong(gift -> OLD_GIFT_PRICES.getOrDefault(gift.getGiftKey(), 0L) * gift.getQuantity())
                    .sum();
            if (refund > 0) {
                player.addCash(refund);
                monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.BUILDING_SELL, "선물 환급", refund, 0, null,
                        "선물은 이제 1:1 문자에서 바로 전합니다"));
            }
        });
        ownedGiftItemRepository.deleteAll(gifts);
    }

    void migrate(Player player) {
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
            recruitService.assignHome(player, secretary);
        }
        boolean chiefJoined = secretaries.stream().anyMatch(secretary -> CHIEF_KEY.equals(secretary.getSecretaryKey()));
        ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(OwnedBuilding::isProtectedTenant)
                .filter(building -> !(chiefJoined && recruitService.isChiefResidence(building)))
                .forEach(building -> {
                    // 비서가 나간 자리에는 일반 세입자가 바로 들어와 월세가 끊기지 않는다.
                    building.moveOut();
                    building.moveIn(player.getElapsedDays());
                });
        // 부탁을 이미 들어준 비서는 합류한 것으로 본다.
        helped.forEach(key -> recruitService.join(player, key));
        player.markSecretaryRecruitReady();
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
