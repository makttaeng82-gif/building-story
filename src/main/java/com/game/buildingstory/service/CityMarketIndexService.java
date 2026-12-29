package com.game.buildingstory.service;

import com.game.buildingstory.domain.CityMarketIndex;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.CityMarketIndexRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Random;

@Service
@Transactional
public class CityMarketIndexService {
    /*
     * 도시지수 생성, 월간 변동, 뉴스 충격, 현재평가액 계산을 한곳에서 담당한다.
     * 거래·대출·경매가 이 서비스를 공유하므로 서로 다른 시장가를 사용하는 문제를 막는다.
     */
    private final Random random = new Random();
    private final CityMarketIndexRepository cityMarketIndexRepository;
    private final BuildingCatalog buildingCatalog;

    public CityMarketIndexService(CityMarketIndexRepository cityMarketIndexRepository, BuildingCatalog buildingCatalog) {
        this.cityMarketIndexRepository = cityMarketIndexRepository;
        this.buildingCatalog = buildingCatalog;
    }

    public void ensureIndexes(Player player) {
        buildingCatalog.cities().forEach(city -> index(player, city));
    }

    public void updateMonthlyIndexes(Player player) {
        // 매월 모든 도시를 함께 갱신해야 현재 머무는 도시만 가격이 변하는 편향이 생기지 않는다.
        ensureIndexes(player);
        cityMarketIndexRepository.findByPlayerOrderById(player)
                .forEach(index -> index.updateMonthly(player.getElapsedDays(), random.nextInt(121) - 60));
    }

    public int recordNewsImpact(Player player, String city, String trend) {
        // 폭등/폭락 체감을 확실히 주기 위해 즉시 12.0~18.0% 충격을 반영하고, 월말 여진(1.5~3.0%)도 예약한다.
        boolean rise = SettlementService.MARKET_NEWS_RISE.equals(trend);
        int immediateMagnitude = random.nextInt(601) + 1_200; // 12.0% ~ 18.0%
        int aftershockMagnitude = random.nextInt(151) + 150;  // 1.5% ~ 3.0%
        CityMarketIndex cityIndex = index(player, city);
        int applied = cityIndex.applyImmediateNewsShock(rise ? immediateMagnitude : -immediateMagnitude);
        cityIndex.recordNewsImpact(rise ? aftershockMagnitude : -aftershockMagnitude);
        return applied;
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Integer> indexPointsByCity(Player player) {
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return CompanyReadCache.forPlayer(player.getId(), "cityIndexPoints", () -> loadIndexPointsByCity(player));
        }
        return loadIndexPointsByCity(player);
    }

    private java.util.Map<String, Integer> loadIndexPointsByCity(Player player) {
        return cityMarketIndexRepository.findByPlayerOrderById(player).stream()
                .collect(java.util.stream.Collectors.toMap(
                        CityMarketIndex::getCity,
                        CityMarketIndex::getIndexPoints,
                        (first, second) -> first
                ));
    }

    @Transactional(readOnly = true)
    public int indexPoints(Player player, String city) {
        if (CompanyReadCache.isActiveForPlayer(player.getId())) {
            return indexPointsByCity(player).getOrDefault(city, CityMarketIndex.BASE_INDEX);
        }
        return cityMarketIndexRepository.findByPlayerAndCity(player, city)
                .map(CityMarketIndex::getIndexPoints)
                .orElse(CityMarketIndex.BASE_INDEX);
    }

    @Transactional(readOnly = true)
    public long marketValue(Player player, String city, Integer slot, long fallbackBasePrice) {
        return marketValueForIndex(city, slot, fallbackBasePrice, indexPoints(player, city));
    }

    /** 이미 조회해 둔 도시별 지수 맵으로 DB 재조회 없이 현재 평가액을 계산한다. */
    public long marketValue(OwnedBuilding building, java.util.Map<String, Integer> indexPointsByCity) {
        int points = indexPointsByCity.getOrDefault(building.getCity(), CityMarketIndex.BASE_INDEX);
        long base = marketValueForIndex(building.getCity(), building.getBuildingSlot(), building.getMarketPrice(), points);
        return applyBuildingBonuses(base, building);
    }

    @Transactional(readOnly = true)
    public long marketValue(Player player, OwnedBuilding building) {
        long base = marketValue(player, building.getCity(), building.getBuildingSlot(), building.getMarketPrice());
        return applyBuildingBonuses(base, building);
    }

    private long marketValueForIndex(String city, Integer slot, long fallbackBasePrice, int indexPoints) {
        // 슬롯이 있으면 카탈로그 기준가를 원본으로 사용한다. 저장된 과거 시장가를 계속 복리 반영하지 않기 위해서다.
        long basePrice = slot == null ? fallbackBasePrice : buildingCatalog.byCity(city).stream()
                .filter(spec -> spec.slot() == slot)
                .mapToLong(BuildingSpec::marketPrice)
                .findFirst()
                .orElse(fallbackBasePrice);
        return Math.multiplyExact(basePrice, indexPoints) / CityMarketIndex.BASE_INDEX;
    }

    private long applyBuildingBonuses(long base, OwnedBuilding building) {
        int totalBonus = building.remodelValueBonusPercent() + building.getReconstructionValueBonusPercent();
        if (totalBonus == 0) {
            return base;
        }
        double factor = Math.max(0.30, (100.0 + totalBonus) / 100.0);
        return Math.round(base * factor);
    }

    @Transactional(readOnly = true)
    public long valuationProfit(Player player, OwnedBuilding building) {
        return marketValue(player, building) - building.getPurchasePrice();
    }

    @Transactional(readOnly = true)
    public String indexText(Player player, String city) {
        return String.format(Locale.ROOT, "%.2f", indexPoints(player, city) / 100.0);
    }

    @Transactional(readOnly = true)
    public SparklineView sparkline(Player player, String city) {
        var points = cityMarketIndexRepository.findByPlayerAndCity(player, city)
                .map(CityMarketIndex::recentHistoryPoints)
                .orElseGet(() -> java.util.List.of(CityMarketIndex.BASE_INDEX, CityMarketIndex.BASE_INDEX));
        int min = points.stream().mapToInt(Integer::intValue).min().orElse(CityMarketIndex.BASE_INDEX);
        int max = points.stream().mapToInt(Integer::intValue).max().orElse(CityMarketIndex.BASE_INDEX);
        int first = points.get(0);
        int last = points.get(points.size() - 1);
        String direction = last > first ? "up" : (last < first ? "down" : "flat");

        double width = 72.0;
        double height = 18.0;
        double padX = 2.0;
        double padY = 2.0;
        double span = Math.max(1.0, max - min);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < points.size(); i++) {
            double x = padX + (points.size() == 1 ? width / 2.0 : (width * i) / (points.size() - 1));
            double y = max == min
                    ? padY + height / 2.0
                    : padY + height - ((points.get(i) - min) / span) * height;
            if (i > 0) sb.append(' ');
            sb.append(String.format(Locale.ROOT, "%.1f,%.1f", x, y));
        }
        String rangeText = String.format(Locale.ROOT, "최근 %d개월 추이 · 최저 %.2f ~ 최고 %.2f",
                points.size(), min / 100.0, max / 100.0);
        return new SparklineView(sb.toString(), direction, rangeText);
    }

    public record SparklineView(String polylinePoints, String direction, String rangeText) {
    }

    private CityMarketIndex index(Player player, String city) {
        return cityMarketIndexRepository.findByPlayerAndCity(player, city)
                .orElseGet(() -> cityMarketIndexRepository.save(new CityMarketIndex(player, city)));
    }
}
