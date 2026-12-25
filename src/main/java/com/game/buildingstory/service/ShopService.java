package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedGiftItem;
import com.game.buildingstory.domain.OwnedLuxuryItem;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedGiftItemRepository;
import com.game.buildingstory.repo.OwnedLuxuryItemRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ShopService {
    /*
     * 명품, 기부, 선물 구매/사용을 담당한다.
     *
     * 상점 기능은 현금을 평판, 비서 호감도, 보유 아이템으로 바꾸는 역할을 한다.
     * 실제 보유 수량은 OwnedLuxuryItem/OwnedGiftItem 엔티티에 저장된다.
     */
    private static final int RECORD_RETENTION_DAYS = 62;

    private final PlayerRepository playerRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final OwnedLuxuryItemRepository ownedLuxuryItemRepository;
    private final OwnedGiftItemRepository ownedGiftItemRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryCatalog secretaryCatalog;
    private final LuxuryItemCatalog luxuryItemCatalog;
    private final GiftItemCatalog giftItemCatalog;

    public ShopService(
            PlayerRepository playerRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            OwnedLuxuryItemRepository ownedLuxuryItemRepository,
            OwnedGiftItemRepository ownedGiftItemRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            ReputationCatalog reputationCatalog,
            SecretaryCatalog secretaryCatalog,
            LuxuryItemCatalog luxuryItemCatalog,
            GiftItemCatalog giftItemCatalog
    ) {
        this.playerRepository = playerRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.ownedLuxuryItemRepository = ownedLuxuryItemRepository;
        this.ownedGiftItemRepository = ownedGiftItemRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.reputationCatalog = reputationCatalog;
        this.secretaryCatalog = secretaryCatalog;
        this.luxuryItemCatalog = luxuryItemCatalog;
        this.giftItemCatalog = giftItemCatalog;
    }

    public List<LuxuryItemSpec> luxuryItems() {
        return luxuryItemCatalog.all();
    }

    public List<GiftItemSpec> giftItems() {
        return giftItemCatalog.all();
    }

    public int ownedGiftQuantity(Player player, GiftItemSpec gift) {
        return ownedGiftItemRepository.findByPlayerAndGiftKey(player, gift.key())
                .map(OwnedGiftItem::getQuantity)
                .orElse(0);
    }

    public int maxGiftQuantityForSecretary(Player player, OwnedSecretary secretary, GiftItemSpec gift) {
        int ownedQuantity = ownedGiftQuantity(player, gift);
        return maxGiftQuantityForSecretary(secretary, gift, ownedQuantity);
    }

    public java.util.Set<String> ownedLuxuryItemKeys(Player player) {
        return ownedLuxuryItemRepository.findByPlayerOrderById(player).stream()
                .map(OwnedLuxuryItem::getItemKey)
                .collect(java.util.stream.Collectors.toSet());
    }

    public java.util.Map<String, Integer> ownedGiftQuantitiesByKey(Player player) {
        return ownedGiftItemRepository.findByPlayerOrderById(player).stream()
                .collect(java.util.stream.Collectors.toMap(
                        OwnedGiftItem::getGiftKey,
                        OwnedGiftItem::getQuantity,
                        Integer::sum
                ));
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

    public String buyGiftItem(long playerId, String giftKey, int quantity) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        GiftItemSpec gift = giftItemCatalog.find(giftKey).orElseThrow();
        if (quantity < 1 || quantity > 99) {
            return "선물 수량은 1~99개 사이여야 합니다";
        }
        long totalPrice = gift.price() * quantity;
        if (!player.spendCash(totalPrice)) {
            return "현금 부족 · 필요 금액 " + totalPrice + "원";
        }
        OwnedGiftItem ownedGift = ownedGiftItemRepository.findByPlayerAndGiftKey(player, gift.key())
                .orElseGet(() -> ownedGiftItemRepository.save(new OwnedGiftItem(player, gift.key(), 0)));
        ownedGift.addQuantity(quantity);
        saveRecord(player, RecordType.BUILDING_BUY, "선물 구매", -totalPrice, 0, gift.name(), quantity + "개");
        return gift.name() + " " + quantity + "개 구매 완료";
    }

    public String giveGiftToSecretary(long playerId, long ownedSecretaryId, String giftKey, int quantity) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedSecretary secretary = ownedSecretaryRepository.findById(ownedSecretaryId).orElseThrow();
        if (!secretary.getPlayer().getId().equals(player.getId())) {
            throw new IllegalArgumentException("잘못된 비서");
        }
        GiftItemSpec gift = giftItemCatalog.find(giftKey).orElseThrow();
        if (secretary.isOnLeave()) return "휴직 중인 비서에게는 선물할 수 없습니다";
        if (secretary.getAffinity() >= 30) return "최대 호감도에 도달했습니다";
        if (!gift.usableAt(secretary.getAffinity())) {
            return "호감도 구간에 맞지 않는 선물";
        }
        if (quantity < 1) {
            return "선물 수량은 1개 이상이어야 합니다";
        }
        OwnedGiftItem ownedGift = ownedGiftItemRepository.findByPlayerAndGiftKey(player, gift.key()).orElse(null);
        if (ownedGift == null || ownedGift.getQuantity() < quantity) {
            return "선물 수량 부족";
        }
        int maxGiftQuantity = maxGiftQuantityForSecretary(secretary, gift, ownedGift.getQuantity());
        if (quantity > maxGiftQuantity) {
            return "현재 호감도 구간에서 선물 가능한 수량 초과 · 최대 " + maxGiftQuantity + "개";
        }
        ownedGift.spendQuantity(quantity);
        int beforeAffinity = secretary.getAffinity();
        int gain = gift.affinityExperience() * quantity;
        int beforeExperience = secretary.getAffinityExperience();
        secretary.addAffinityExperience(gain);
        int affinity = secretary.getAffinity();
        int required = secretary.getRequiredAffinityExperience();
        if (required == 0) {
            gain = -beforeExperience;
            for (int level = beforeAffinity; level < affinity; level++) {
                gain += OwnedSecretary.requiredAffinityExperienceAt(level);
            }
        }
        saveRecord(player, RecordType.BUILDING_BUY, "비서 선물", null, 0, gift.name(), "호감도 " + beforeAffinity + " -> " + secretary.getAffinity());
        SecretarySpec spec = secretaryCatalog.find(secretary.getSecretaryKey()).orElseThrow();
        String level = affinity == beforeAffinity ? "호감도 " + affinity + " 유지" : "호감도 " + beforeAffinity + " → " + affinity;
        String progress = required == 0 ? "최대 호감도 달성" : "경험치 " + secretary.getAffinityExperience() + " / " + required;
        return spec.name() + "에게 " + gift.name() + " " + quantity + "개 선물 완료"
                + " · 획득 경험치 +" + gain + " · " + level + " · " + progress;
    }

    private int maxGiftQuantityForSecretary(OwnedSecretary secretary, GiftItemSpec gift, int ownedQuantity) {
        int maxByOwned = Math.max(0, Math.min(99, ownedQuantity));
        int affinity = secretary.getAffinity();
        int affinityExperience = secretary.getAffinityExperience();
        int usableQuantity = 0;
        for (int i = 0; i < maxByOwned; i++) {
            if (!gift.usableAt(affinity)) {
                break;
            }
            usableQuantity++;
            affinityExperience += gift.affinityExperience();
            while (affinity < 30 && affinityExperience >= OwnedSecretary.requiredAffinityExperienceAt(affinity)) {
                affinityExperience -= OwnedSecretary.requiredAffinityExperienceAt(affinity);
                affinity++;
            }
            if (affinity >= 30) {
                affinity = 30;
                affinityExperience = 0;
            }
        }
        return usableQuantity;
    }

    private void refreshTitle(Player player) {
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }
}
