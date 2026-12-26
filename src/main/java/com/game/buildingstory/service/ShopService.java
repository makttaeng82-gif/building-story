package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedLuxuryItem;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedLuxuryItemRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ShopService {
    /*
     * 명품 구매와 기부를 담당한다. 비서 선물은 SecretaryChatService가 맡는다.
     *
     * 상점 기능은 현금을 평판과 보유 아이템으로 바꾸는 역할을 한다.
     */
    private static final int RECORD_RETENTION_DAYS = 62;

    private final PlayerRepository playerRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final OwnedLuxuryItemRepository ownedLuxuryItemRepository;
    private final ReputationCatalog reputationCatalog;
    private final LuxuryItemCatalog luxuryItemCatalog;

    public ShopService(
            PlayerRepository playerRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            OwnedLuxuryItemRepository ownedLuxuryItemRepository,
            ReputationCatalog reputationCatalog,
            LuxuryItemCatalog luxuryItemCatalog
    ) {
        this.playerRepository = playerRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.ownedLuxuryItemRepository = ownedLuxuryItemRepository;
        this.reputationCatalog = reputationCatalog;
        this.luxuryItemCatalog = luxuryItemCatalog;
    }

    public List<LuxuryItemSpec> luxuryItems() {
        return luxuryItemCatalog.all();
    }

    public java.util.Set<String> ownedLuxuryItemKeys(Player player) {
        return ownedLuxuryItemRepository.findByPlayerOrderById(player).stream()
                .map(OwnedLuxuryItem::getItemKey)
                .collect(java.util.stream.Collectors.toSet());
    }

    public boolean isLuxuryItemOwned(Player player, LuxuryItemSpec item) {
        return ownedLuxuryItemRepository.findByPlayerAndItemKey(player, item.key()).isPresent();
    }

    public String donate(long playerId, int multiplier) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        int safeMultiplier = switch (multiplier) {
            case 10, 100, 1000 -> multiplier;
            default -> 1;
        };
        long amount = 300_000L * safeMultiplier;
        if (!player.spendCash(amount)) {
            return "기부금 부족 · 필요 금액 " + amount + "원";
        }
        player.addDonation(amount);
        int reputationGain = Math.toIntExact(amount / 300_000L);
        player.addReputation(reputationGain);
        refreshTitle(player);
        // 최근 기록에는 이번 거래의 금액과 평판 변화만 남긴다.
        // 계속 변하는 누적 기부액은 기부 패널에서 현재값을 직접 보여 준다.
        saveRecord(player, RecordType.DONATION, "기부", -amount, reputationGain, null, null);
        return "기부 완료 · 평판 +" + reputationGain;
    }

    public String buyLuxuryItem(long playerId, String itemKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        LuxuryItemSpec item = luxuryItemCatalog.find(itemKey).orElseThrow();
        if (ownedLuxuryItemRepository.findByPlayerAndItemKey(player, item.key()).isPresent()) {
            return "이미 구매한 아이템";
        }
        if (!player.spendCash(item.price())) {
            return "현금 부족 · 필요 금액 " + item.price() + "원";
        }
        int reputationGain = item.reputationReward();
        player.addReputation(reputationGain);
        refreshTitle(player);
        ownedLuxuryItemRepository.save(new OwnedLuxuryItem(player, item.key()));
        saveRecord(player, RecordType.BUILDING_BUY, "사치품 구매", -item.price(), reputationGain, item.name(), "30만원당 평판 1.5 · 소수점 버림 · 1회 구매");
        return item.name() + " 구매 완료 · 평판 +" + reputationGain;
    }

    private void refreshTitle(Player player) {
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }
}
