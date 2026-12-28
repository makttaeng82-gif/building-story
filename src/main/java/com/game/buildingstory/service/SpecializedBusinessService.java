package com.game.buildingstory.service;

import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SpecializedBusinessType;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.ToLongFunction;

/**
 * 건물 특화 운영사업(6종 · 12슬롯 지역 균형 매트릭스) 및 업종별 42종 고유 이벤트 서비스.
 * - 도시별 최대 2채, 동일 도시 같은 업종 불가, 전국 업종별 최대 2채
 * - 도시별 특화사업 2채 보유 시 해당 도시 전 건물 월세·수익 +10% 시너지
 * - 슬롯 집계는 항상 현재 보유 건물의 specializedBusinessType에서 실시간 산출
 */
@Service
@Transactional
public class SpecializedBusinessService {
    private static final int RECORD_RETENTION_DAYS = 62;
    /** 특화사업 건물당 월 고유 이벤트 발생 확률 (10%, 12채 최대 운영 시 월평균 약 1.2건). */
    public static final int MONTHLY_EVENT_TRIGGER_PERCENT = 10;
    private static final int MAX_EVENTS_PER_MONTH = 2;

    private final PlayerRepository playerRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final CityMarketIndexService cityMarketIndexService;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryRecruitService secretaryRecruitService;
    private final LoanRepository loanRepository;
    private final Random random = new Random();

    public SpecializedBusinessService(
            PlayerRepository playerRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            CityMarketIndexService cityMarketIndexService,
            ReputationCatalog reputationCatalog,
            SecretaryRecruitService secretaryRecruitService,
            LoanRepository loanRepository
    ) {
        this.playerRepository = playerRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.cityMarketIndexService = cityMarketIndexService;
        this.reputationCatalog = reputationCatalog;
        this.secretaryRecruitService = secretaryRecruitService;
        this.loanRepository = loanRepository;
    }

    public record SlotSummary(
            Map<String, Integer> cityCount,
            Map<String, Set<SpecializedBusinessType>> cityTypes,
            Map<SpecializedBusinessType, Integer> globalTypeCount,
            Map<SpecializedBusinessType, List<String>> globalTypeCities,
            Set<String> synergyCities,
            int totalSpecializedCount
    ) {
        public int countInCity(String city) {
            return cityCount.getOrDefault(city, 0);
        }

        public boolean hasCitySynergy(String city) {
            return synergyCities.contains(city);
        }

        public int globalCountOf(SpecializedBusinessType type) {
            return globalTypeCount.getOrDefault(type, 0);
        }

        public boolean cityHasType(String city, SpecializedBusinessType type) {
            return cityTypes.getOrDefault(city, Set.of()).contains(type);
        }

        public String globalCitiesLabel(SpecializedBusinessType type) {
            List<String> cities = globalTypeCities.getOrDefault(type, List.of());
            return cities.isEmpty() ? "미배치" : String.join("·", cities);
        }
    }

    public record ConversionResult(
            boolean succeeded,
            String message,
            long buildingId,
            String imagePath,
            String buildingName,
            String city,
            String businessName,
            String businessIcon,
            long conversionCost,
            long returnedDeposit,
            long beforeNetMonthly,
            long afterNetMonthly,
            long netDeltaMonthly,
            int netDeltaPercent,
            boolean citySynergyActivated
    ) {
        public static ConversionResult failure(String message) {
            return new ConversionResult(false, message, 0L, "", "", "", "", "", 0L, 0L, 0L, 0L, 0L, 0, false);
        }
    }

    public record UniqueEventSpec(String title, int bonusPercent, String tier) {}

    private static final Map<SpecializedBusinessType, List<UniqueEventSpec>> EVENT_CATALOG = buildEventCatalog();

    private static Map<SpecializedBusinessType, List<UniqueEventSpec>> buildEventCatalog() {
        Map<SpecializedBusinessType, List<UniqueEventSpec>> map = new EnumMap<>(SpecializedBusinessType.class);
        map.put(SpecializedBusinessType.PUBLIC_RENTAL, List.of(
                new UniqueEventSpec("입주민 감사패 및 소액 관리 지원금", 5, "SMALL"),
                new UniqueEventSpec("지자체 주거안정 우수 협력 지원금", 10, "SMALL"),
                new UniqueEventSpec("시립 주거복지 우수 사례 장려금", 15, "SMALL"),
                new UniqueEventSpec("지자체 모범 사례 포상금", 25, "MEDIUM"),
                new UniqueEventSpec("지자체 우수 공공임대 표창 사례금", 30, "MEDIUM"),
                new UniqueEventSpec("광역 지자체 착한건물주 표창 포상금", 40, "LARGE"),
                new UniqueEventSpec("국토부 전국 최우수 공공임대 대상 포상금", 50, "LARGE")
        ));
        map.put(SpecializedBusinessType.COMMERCIAL_DISTRICT, List.of(
                new UniqueEventSpec("주말 플리마켓 부스 임대 수익", 5, "SMALL"),
                new UniqueEventSpec("지역 상권 활성화 공동 프로모션 배당", 10, "SMALL"),
                new UniqueEventSpec("인기 카페·디저트 팝업 입점 수수료", 15, "SMALL"),
                new UniqueEventSpec("계절 쇼핑 페스타 매출 연동 보너스", 25, "MEDIUM"),
                new UniqueEventSpec("유명 브랜드 플래그십 팝업스토어 대흥행", 35, "MEDIUM"),
                new UniqueEventSpec("지역 대표 야시장·페스티벌 랜드마크 흥행 수익", 45, "LARGE"),
                new UniqueEventSpec("연말 대형 쇼핑 시즌 역대 최고 매출 보너스", 50, "LARGE")
        ));
        map.put(SpecializedBusinessType.MEDICAL, List.of(
                new UniqueEventSpec("지역 예방접종 캠페인 협력 지원금", 5, "SMALL"),
                new UniqueEventSpec("건강강좌·세미나 공간 대관 수익", 10, "SMALL"),
                new UniqueEventSpec("인근 약국·검진 연계 협력 보너스", 15, "SMALL"),
                new UniqueEventSpec("지역 기업 단체 건강검진 제휴 수익", 25, "MEDIUM"),
                new UniqueEventSpec("전문 클리닉 확장 입점 특별 인센티브", 35, "MEDIUM"),
                new UniqueEventSpec("지자체 우수 의료거점 빌딩 지원금", 40, "LARGE"),
                new UniqueEventSpec("대형 종합병원 협력 검진센터 유치 특별 보너스", 50, "LARGE")
        ));
        map.put(SpecializedBusinessType.INSTITUTION, List.of(
                new UniqueEventSpec("공공 세미나·교육장 단기 대관 수익", 5, "SMALL"),
                new UniqueEventSpec("산하기관 행사 지원 관리 보너스", 10, "SMALL"),
                new UniqueEventSpec("공공기관 업무 환경 우수 평가 장려금", 15, "SMALL"),
                new UniqueEventSpec("공공기관 프로젝트팀 추가 공간 임차", 25, "MEDIUM"),
                new UniqueEventSpec("지자체·공기업 합동 사업단 입주 성과금", 35, "MEDIUM"),
                new UniqueEventSpec("광역 공공기관 거점 센터 지정 장려금", 45, "LARGE"),
                new UniqueEventSpec("정부 핵심 국책사업 본부 유치 특별 포상금", 50, "LARGE")
        ));
        map.put(SpecializedBusinessType.HOTEL, List.of(
                new UniqueEventSpec("주말 조식·라운지 추가 매출 정산", 5, "SMALL"),
                new UniqueEventSpec("기업 출장객 장기 숙박 패키지 보너스", 10, "SMALL"),
                new UniqueEventSpec("연휴 객실 점유율 초과 달성 인센티브", 15, "SMALL"),
                new UniqueEventSpec("유명 여행 플랫폼 베스트 스테이 선정 특급 예약", 25, "MEDIUM"),
                new UniqueEventSpec("대형 콘서트·스포츠 경기 연계 전 객실 만실", 35, "MEDIUM"),
                new UniqueEventSpec("글로벌 기업 워크숍·VIP 연회 전관 대관", 45, "LARGE"),
                new UniqueEventSpec("국제 컨퍼런스 공식 지정 호텔 특급 매출 보너스", 50, "LARGE")
        ));
        map.put(SpecializedBusinessType.DATA_CENTER, List.of(
                new UniqueEventSpec("중소 기업 백업 스토리지 추가 증설 계약", 5, "SMALL"),
                new UniqueEventSpec("게임사 패치 데이 트래픽 급증 추가 과금", 10, "SMALL"),
                new UniqueEventSpec("금융권 재해복구(DR) 회선 증설 보너스", 15, "SMALL"),
                new UniqueEventSpec("대형 클라우드 기업 엣지 노드 긴급 임차", 25, "MEDIUM"),
                new UniqueEventSpec("글로벌 OTT 스트리밍 트래픽 폭증 추가 정산", 35, "MEDIUM"),
                new UniqueEventSpec("대기업 초거대 AI 모델 학습 GPU 클러스터 단기 임차", 45, "LARGE"),
                new UniqueEventSpec("국가·글로벌 AI 연구 컨소시엄 전용 랙 특급 계약", 50, "LARGE")
        ));
        return map;
    }

    /** 메모리 내 보유 건물 목록만으로 도시별/전국 특화 슬롯 및 +10% 시너지 도시를 집계한다 (추가 SQL 0건). */
    public SlotSummary summarize(List<OwnedBuilding> allBuildings) {
        Map<String, Integer> cityCount = new HashMap<>();
        Map<String, Set<SpecializedBusinessType>> cityTypes = new HashMap<>();
        Map<SpecializedBusinessType, Integer> globalTypeCount = new EnumMap<>(SpecializedBusinessType.class);
        Map<SpecializedBusinessType, List<String>> globalTypeCities = new EnumMap<>(SpecializedBusinessType.class);
        int total = 0;
        if (allBuildings != null) {
            for (OwnedBuilding b : allBuildings) {
                SpecializedBusinessType type = b.specializedBusiness();
                if (type == null) continue;
                total++;
                cityCount.merge(b.getCity(), 1, Integer::sum);
                cityTypes.computeIfAbsent(b.getCity(), k -> EnumSet.noneOf(SpecializedBusinessType.class)).add(type);
                globalTypeCount.merge(type, 1, Integer::sum);
                globalTypeCities.computeIfAbsent(type, k -> new ArrayList<>()).add(b.getCity());
            }
        }
        Set<String> synergyCities = new HashSet<>();
        for (var entry : cityCount.entrySet()) {
            if (entry.getValue() >= SpecializedBusinessType.MAX_PER_CITY) {
                synergyCities.add(entry.getKey());
            }
        }
        return new SlotSummary(cityCount, cityTypes, globalTypeCount, globalTypeCities, synergyCities, total);
    }

    public boolean isTypeUnlocked(Player player, SpecializedBusinessType type) {
        if (type == null) return false;
        return reputationCatalog.isCityAccessible(player, type.getRequiredCity());
    }

    public String conversionBlockReason(Player player, OwnedBuilding building) {
        if (loanRepository.findByBuilding(building).isPresent()) {
            return "담보대출이 설정된 건물은 전환할 수 없습니다 (대출 상환 후 가능)";
        }
        if (building.isProtectedTenant()) {
            return "보호 임차인이 거주 중인 건물은 전환할 수 없습니다";
        }
        if (building.isSecretaryResident() || secretaryRecruitService.reservedForSecretary(player, building)) {
            return "비서 사택으로 쓰는 건물은 전환할 수 없습니다";
        }
        if (building.hasActiveSpecialLease() || building.hasSpecialLeaseOffer(player.getElapsedDays())) {
            return "특별임대 진행·제안 중인 건물은 전환할 수 없습니다";
        }
        if (building.getReconstructionStage() != null && !building.getReconstructionStage().isBlank()
                && !"CANCELLED".equals(building.getReconstructionStage())) {
            return "재개발 진행 중인 건물은 전환할 수 없습니다";
        }
        return null;
    }

    public ConversionResult convertBuilding(
            long playerId,
            long buildingId,
            SpecializedBusinessType targetType,
            ToLongFunction<OwnedBuilding> beforeNetIncomeFn,
            ToLongFunction<OwnedBuilding> afterNetIncomeFn
    ) {
        if (targetType == null) {
            return ConversionResult.failure("유효하지 않은 특화 운영사업입니다");
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedBuilding building = ownedBuildingRepository.findById(buildingId).orElse(null);
        if (building == null || !building.getPlayer().getId().equals(player.getId())) {
            return ConversionResult.failure("보유 중인 건물이 아닙니다");
        }
        if (!isTypeUnlocked(player, targetType)) {
            return ConversionResult.failure(targetType.getRequiredCity() + " 도시 해금 후 " + NpcCompanyListingService.withJosa(targetType.getDisplayName(), "을", "를") + " 이용할 수 있습니다");
        }
        String blockReason = conversionBlockReason(player, building);
        if (blockReason != null) {
            return ConversionResult.failure(blockReason);
        }
        SpecializedBusinessType currentType = building.specializedBusiness();
        if (currentType == targetType) {
            return ConversionResult.failure("이미 " + targetType.getDisplayName() + "으로 운영 중입니다");
        }

        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        SlotSummary summary = summarize(allBuildings);
        String city = building.getCity();

        if (currentType == null && summary.countInCity(city) >= SpecializedBusinessType.MAX_PER_CITY) {
            return ConversionResult.failure(city + " 특화 운영사업은 최대 " + SpecializedBusinessType.MAX_PER_CITY + "채까지 가능합니다");
        }
        if (summary.cityHasType(city, targetType)) {
            return ConversionResult.failure(city + "에는 이미 " + targetType.getDisplayName() + " 건물이 있습니다 (도시당 동일 업종 1곳 제한)");
        }
        if (summary.globalCountOf(targetType) >= SpecializedBusinessType.MAX_GLOBAL_PER_TYPE) {
            return ConversionResult.failure(NpcCompanyListingService.withJosa(targetType.getDisplayName(), "은", "는") + " 지역 균형 규제로 전국 최대 "
                    + SpecializedBusinessType.MAX_GLOBAL_PER_TYPE + "곳(" + summary.globalCitiesLabel(targetType) + ")까지만 가능합니다");
        }

        long marketValue = cityMarketIndexService.marketValue(player, building);
        long conversionCost = targetType.conversionCost(marketValue);
        long depositToReturn = building.getHeldDepositAmount();
        long totalRequiredCash = Math.addExact(conversionCost, depositToReturn);
        if (!player.spendCash(totalRequiredCash)) {
            return ConversionResult.failure("전환 자금이 부족합니다 · 필요 금액 " + String.format("%,d원", totalRequiredCash)
                    + (depositToReturn > 0L ? " (전환비 + 보증금 반환)" : ""));
        }

        long beforeNet = beforeNetIncomeFn.applyAsLong(building);
        boolean hadSynergyBefore = summary.hasCitySynergy(city);

        if (depositToReturn > 0L) {
            saveRecord(player, RecordType.TENANT_DEPOSIT, "특화전환 · 보증금 반환", -depositToReturn, 0,
                    building.getName(), "기존 일반 세입자 계약 종료");
        }
        building.convertToSpecializedBusiness(targetType, player.getElapsedDays());
        ownedBuildingRepository.save(building);
        saveRecord(player, RecordType.REPAIR_COMPLETE, "특화운영사업 전환 · " + targetType.getDisplayName(),
                -conversionCost, 0, building.getName(), "즉시 개시 · 배수 " + targetType.multiplierText());

        SlotSummary afterSummary = summarize(allBuildings);
        long afterNet = afterNetIncomeFn.applyAsLong(building);
        long delta = afterNet - beforeNet;
        int deltaPct = beforeNet > 0L ? (int) Math.round((delta * 100.0) / beforeNet) : 100;
        boolean synergyActivated = !hadSynergyBefore && afterSummary.hasCitySynergy(city);

        String msg = building.getName() + " · " + targetType.getDisplayName()
                + " 특화운영사업 개시!" + (synergyActivated ? " (" + city + " 특화 상권 시너지 +10% 발동!)" : "");
        return new ConversionResult(
                true, msg, building.getId(),
                BuildingCatalog.imagePath(city, building.getBuildingSlot() == null ? 1 : building.getBuildingSlot()), building.getName(), city, targetType.getDisplayName(), targetType.getIcon(),
                conversionCost, depositToReturn, beforeNet, afterNet, delta, deltaPct, synergyActivated
        );
    }

    /** 특화 운영사업을 종료하고 일반 임대(공실)로 복귀해 전국/도시 슬롯을 반환한다. */
    public String revertToGeneralLease(long playerId, long buildingId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedBuilding building = ownedBuildingRepository.findById(buildingId).orElse(null);
        if (building == null || !building.getPlayer().getId().equals(player.getId())) {
            return "보유 중인 건물이 아닙니다";
        }
        if (!building.isSpecializedBusiness()) {
            return "이미 일반 임대 건물입니다";
        }
        String prevName = building.specializedBusiness().getDisplayName();
        building.revertToGeneralLease();
        ownedBuildingRepository.save(building);
        return building.getName() + " · " + prevName + " 종료 후 일반 임대(공실)로 전환되었습니다";
    }

    /**
     * 매월 1일 정산 시 특화 운영사업 고유 이벤트를 1회만 체크·지급한다 (P2-09 발생/등급 확률 분리, P2-10 멱등성 보장).
     * 보너스는 개인 현금·거래 기록에만 반영되고 고정 월세나 대출 한도에는 반영되지 않는다.
     */
    public String processMonthlyUniqueEvents(
            Player player,
            List<OwnedBuilding> portfolio,
            ToLongFunction<OwnedBuilding> netMonthlyIncomeFn,
            String leadSecretaryName
    ) {
        int monthKey = player.getYear() * 12 + player.getMonth();
        if (Objects.equals(player.getLastSpecializedEventMonth(), monthKey)) {
            return "";
        }
        List<OwnedBuilding> specialized = portfolio.stream()
                .filter(OwnedBuilding::isSpecializedBusiness)
                .toList();
        if (specialized.isEmpty()) {
            player.clearPendingSpecializedEventNotice();
            return "";
        }
        int triggered = 0;
        List<String> talks = new ArrayList<>();
        StringBuilder notice = new StringBuilder();
        for (OwnedBuilding building : specialized) {
            if (triggered >= MAX_EVENTS_PER_MONTH) {
                break;
            }
            if (random.nextInt(100) >= MONTHLY_EVENT_TRIGGER_PERCENT) {
                continue;
            }
            SpecializedBusinessType type = building.specializedBusiness();
            UniqueEventSpec spec = pickEventByTier(type);
            long netMonthly = netMonthlyIncomeFn.applyAsLong(building);
            long bonus = Math.max(1L, Math.round(netMonthly * (spec.bonusPercent() / 100.0)));
            player.addMonthlyRentIncome(bonus);
            building.addSettledRent(bonus);
            saveRecord(player, RecordType.RENT_INCOME,
                    "특화운영 보너스 · " + type.getDisplayName(), bonus, 0,
                    building.getName(), spec.title() + " (월 수익 +" + spec.bonusPercent() + "%)");
            talks.add(formatSecretaryTalk(leadSecretaryName, building.getCity(), type, spec, bonus));
            if (!notice.isEmpty()) notice.append(" · ");
            notice.append(building.getCity()).append(" ").append(type.getDisplayName())
                    .append(" ").append(spec.title()).append(" (+").append(spec.bonusPercent()).append("%)");
            triggered++;
        }
        if (!talks.isEmpty()) {
            player.recordSpecializedEventNotice(monthKey, String.join(" / ", talks));
        } else {
            player.clearPendingSpecializedEventNotice();
            player.markSpecializedEventChecked(monthKey);
        }
        return notice.toString();
    }

    public UniqueEventSpec pickEventByTier(SpecializedBusinessType type) {
        List<UniqueEventSpec> all = EVENT_CATALOG.getOrDefault(type, List.of());
        int roll = random.nextInt(100);
        String targetTier = roll < 55 ? "SMALL" : (roll < 88 ? "MEDIUM" : "LARGE");
        List<UniqueEventSpec> tierList = all.stream().filter(e -> targetTier.equals(e.tier())).toList();
        if (tierList.isEmpty()) {
            tierList = all;
        }
        return tierList.get(random.nextInt(tierList.size()));
    }

    private String formatSecretaryTalk(
            String secretaryName,
            String city,
            SpecializedBusinessType type,
            UniqueEventSpec spec,
            long bonus
    ) {
        String amountText = compactKoreanMoney(bonus);
        if (secretaryName == null || secretaryName.isBlank()) {
            return "[특화운영 보너스] " + city + " " + type.getDisplayName() + " · " + spec.title()
                    + " +" + amountText + " (월 수익 " + spec.bonusPercent() + "%) 입금";
        }
        return secretaryName + " 비서: 사장님! 이번 달 " + city + " " + type.getDisplayName()
                + " 특화운영사업 관련으로 '" + spec.title() + "' 수입이 들어와 +" + amountText
                + "(월 수익 " + spec.bonusPercent() + "%)가 입금됐어요! 🎉";
    }

    private String compactKoreanMoney(long won) {
        long abs = Math.abs(won);
        if (abs >= 100_000_000L) {
            long eok = abs / 100_000_000L;
            long man = (abs % 100_000_000L) / 10_000L;
            return man > 0 ? String.format("%,d억 %,d만원", eok, man) : String.format("%,d억원", eok);
        }
        if (abs >= 10_000L) {
            return String.format("%,d만원", Math.round(abs / 10_000.0));
        }
        return String.format("%,d원", abs);
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }

    public static Map<SpecializedBusinessType, List<UniqueEventSpec>> eventCatalog() {
        return EVENT_CATALOG;
    }
}
