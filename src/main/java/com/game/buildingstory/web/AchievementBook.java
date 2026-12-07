package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerAchievementState;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerAchievementStateRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository.AchievementTradeStats;
import com.game.buildingstory.service.BuildingCatalog;
import com.game.buildingstory.service.CompanyIpoPolicy;
import com.game.buildingstory.service.SecretaryCatalog;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class AchievementBook {
    private static final String CATALOG_BASELINE_KEY = "@catalog-100";

    private final PlayerRepository players;
    private final PlayerAchievementStateRepository stateRepository;
    private final OwnedPropertyManagerRepository managers;
    private final OwnedSecretaryRepository secretaries;
    private final BuildingCatalog buildingCatalog;
    private final SecretaryCatalog secretaryCatalog;
    private final StockTradeHistoryRepository trades;
    private final PlayerCompanyRepository companies;
    private final ListedCompanyRepository listings;

    public AchievementBook(PlayerRepository players, PlayerAchievementStateRepository stateRepository, OwnedPropertyManagerRepository managers,
                           OwnedSecretaryRepository secretaries, BuildingCatalog buildingCatalog,
                           SecretaryCatalog secretaryCatalog, StockTradeHistoryRepository trades,
                           PlayerCompanyRepository companies, ListedCompanyRepository listings) {
        this.players = players;
        this.stateRepository = stateRepository;
        this.managers = managers;
        this.secretaries = secretaries;
        this.buildingCatalog = buildingCatalog;
        this.secretaryCatalog = secretaryCatalog;
        this.trades = trades;
        this.companies = companies;
        this.listings = listings;
    }

    @Transactional(readOnly = true)
    public List<Category> read(Player player) {
        Set<String> saved = savedKeys(stateRepository.findById(player.getId()).orElse(null));
        return evaluate(player).stream()
                .map(category -> new Category(category.key(), category.title(),
                        category.entries().stream().map(entry -> entry.withSavedCompletion(saved)).toList()))
                .toList();
    }

    @Transactional
    public void initialize(long playerId) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        PlayerAchievementState state = stateRepository.findById(playerId).orElse(null);
        if (!savedKeys(state).contains(CATALOG_BASELINE_KEY)) {
            collect(player, state);
        }
    }

    @Transactional
    public List<String> collect(long playerId) {
        Player player = players.findByIdForUpdate(playerId).orElseThrow();
        return collect(player, stateRepository.findById(playerId).orElse(null));
    }

    private List<String> collect(Player player, PlayerAchievementState state) {
        Set<String> saved = savedKeys(state);
        // Version the baseline inside the existing key list to keep old save files compatible.
        boolean needsBaseline = saved.add(CATALOG_BASELINE_KEY);
        List<String> newlyEarned = new ArrayList<>();
        for (Category category : evaluate(player)) {
            for (Entry entry : category.entries()) {
                if (entry.earned() && saved.add(entry.key())) newlyEarned.add(entry.title());
            }
        }
        if (state == null) {
            stateRepository.save(new PlayerAchievementState(player.getId(), String.join(" ", saved)));
            return List.of();
        }
        if (needsBaseline || !newlyEarned.isEmpty()) state.updateEarnedKeys(String.join(" ", saved));
        return needsBaseline ? List.of() : newlyEarned;
    }

    private Set<String> savedKeys(PlayerAchievementState state) {
        return state == null || state.getEarnedKeys().isBlank() ? new LinkedHashSet<>()
                : new LinkedHashSet<>(Arrays.asList(state.getEarnedKeys().split(" ")));
    }

    private List<Category> evaluate(Player player) {
        return List.of(property(player), people(player), stocks(player), company(player));
    }

    private Category property(Player player) {
        int buildings = player.getBuildingMilestoneCount() - (player.hasBuildingMilestone("청주", 1) ? 1 : 0);
        List<String> cities = buildingCatalog.cities();
        long visited = cities.stream().filter(city -> !player.canClaimGovernmentCityGrant(city)).count();
        int managed = managers.countByPlayer(player);
        long collectedRent = player.getMonthlyRentIncome();
        return new Category("property", "부동산", List.of(
                new Entry("building-first", "두 번째 열쇠", "초기 지급 건물 외 매물·경매 건물을 처음 취득", buildings > 0),
                new Entry("building-3", "세 개의 현관", "초기 지급 건물 외 서로 다른 건물 3곳 취득", buildings, 3),
                new Entry("building-5", "골목의 건물주", "초기 지급 건물 외 서로 다른 건물 5곳 취득", buildings, 5),
                new Entry("building-8", "동네 지도에 찍힌 점", "초기 지급 건물 외 서로 다른 건물 8곳 취득", buildings, 8),
                new Entry("building-10", "거리의 큰손", "초기 지급 건물 외 서로 다른 건물 10곳 취득", buildings, 10),
                new Entry("building-14", "여러 동네의 주소", "초기 지급 건물 외 서로 다른 건물 14곳 취득", buildings, 14),
                new Entry("building-18", "스카이라인의 주인", "초기 지급 건물 외 서로 다른 건물 18곳 취득", buildings, 18),
                new Entry("building-21", "등기부의 마지막 장", "초기 지급 건물 외 서로 다른 건물 21곳 취득", buildings, 21),
                new Entry("building-all", "등기부 완주", "초기 지급 건물을 제외한 모든 건물 취득", buildings, buildingCatalog.all().size() - 1),
                new Entry("building-sejong", "세종의 끝자리", "세종 마지막 건물 취득", player.hasBuildingMilestone("세종", 4)),
                new Entry("building-daejeon", "대전의 이정표", "대전 마지막 건물 취득", player.hasBuildingMilestone("대전", 4)),
                new Entry("building-busan", "항구 도시의 주소", "부산 마지막 건물 취득", player.hasBuildingMilestone("부산", 4)),
                new Entry("building-incheon", "인천에 남긴 이름", "인천 마지막 건물 취득", player.hasBuildingMilestone("인천", 4)),
                new Entry("building-seoul", "서울의 랜드마크", "서울 마지막 건물 취득", player.hasBuildingMilestone("서울", 4)),
                new Entry("city-2", "두 번째 도시", "서로 다른 도시 2곳에서 첫 진입 지원금 수령", visited, 2),
                new Entry("city-3", "도시를 건너", "서로 다른 도시 3곳에서 첫 진입 지원금 수령", visited, 3),
                new Entry("city-4", "네 도시의 길", "서로 다른 도시 4곳에서 첫 진입 지원금 수령", visited, 4),
                new Entry("city-5", "목적지를 앞두고", "서로 다른 도시 5곳에서 첫 진입 지원금 수령", visited, 5),
                new Entry("city-all", "전국 순회", "모든 도시에서 첫 진입 지원금 수령", visited, cities.size()),
                new Entry("rent-100m", "월세 통장 첫 억", "운영비를 뺀 누적 월세 수입 1억원 달성", collectedRent >= 100_000_000L),
                new Entry("rent-1b", "월세로 쌓은 자산", "운영비를 뺀 누적 월세 수입 10억원 달성", collectedRent >= 1_000_000_000L),
                new Entry("manager-first", "첫 관리팀", "부동산 관리직원을 처음 채용", managed > 0),
                new Entry("manager-3", "세 도시 관리본부", "도시 3곳에 부동산 관리직원 채용", managed, 3),
                new Entry("manager-all", "전국 관리망", "모든 도시에 부동산 관리직원 채용", managed, cities.size())));
    }

    private Category people(Player player) {
        List<OwnedSecretary> roster = secretaries.findByPlayerOrderById(player);
        int hired = roster.size();
        int proficiency = roster.stream().mapToInt(OwnedSecretary::getProficiency).max().orElse(0);
        int affinity = roster.stream().mapToInt(OwnedSecretary::getAffinity).max().orElse(0);
        long experienced = roster.stream().filter(secretary -> secretary.getProficiency() >= 15).count();
        long trusted = roster.stream().filter(secretary -> secretary.getAffinity() >= 30).count();
        int companyCareer = roster.stream().mapToInt(OwnedSecretary::getCompanyCareerMonths).max().orElse(0);
        int completedYears = player.getYear() - 1;
        return new Category("people", "인물·여정", List.of(
                new Entry("secretary-first", "첫 동료", "비서를 처음 영입", player.isFirstSecretaryHired() || hired > 0),
                new Entry("secretary-2", "두 사람의 사무실", "비서 2명을 영입", hired, 2),
                new Entry("secretary-3", "한 팀이 되다", "비서 3명을 영입", hired, 3),
                new Entry("secretary-4", "늘어난 책상", "비서 4명을 영입", hired, 4),
                new Entry("secretary-all", "모두 모인 사무실", "비서 전원 영입", hired, secretaryCatalog.all().size()),
                new Entry("proficiency-5", "손에 익기 시작한 일", "비서 1명의 부동산 숙련도 5 도달", proficiency, 5),
                new Entry("proficiency-15", "익숙한 손길", "비서 1명의 부동산 숙련도 15 도달", proficiency, 15),
                new Entry("proficiency-30", "일의 달인", "비서 1명의 부동산 숙련도 30 도달", proficiency, 30),
                new Entry("proficiency-team", "일을 아는 동료들", "비서 3명의 부동산 숙련도 15 도달", experienced, 3),
                new Entry("affinity-10", "가까워진 사이", "비서 1명의 호감도 10 도달", affinity, 10),
                new Entry("affinity-20", "믿고 맡기는 일", "비서 1명의 호감도 20 도달", affinity, 20),
                new Entry("affinity-30", "두터운 신뢰", "비서 1명의 호감도 30 도달", affinity, 30),
                new Entry("affinity-team", "오래 쌓은 신뢰", "비서 3명의 호감도 30 도달", trusted, 3),
                new Entry("secretary-career-6", "새 직장의 자리", "비서 1명의 기업 경력 6개월 달성", companyCareer, 6),
                new Entry("secretary-career-24", "기업 운영의 베테랑", "비서 1명의 기업 경력 24개월 달성", companyCareer, 24),
                new Entry("year-1", "건물주의 첫해", "게임에서 1년을 보내고 2년차에 진입", completedYears, 1),
                new Entry("year-2", "돌아온 계절", "게임에서 2년을 보내고 3년차에 진입", completedYears, 2),
                new Entry("year-3", "흔들리지 않는 자리", "게임에서 3년을 보내고 4년차에 진입", completedYears, 3),
                new Entry("year-5", "오래된 건물주", "게임에서 5년을 보내고 6년차에 진입", completedYears, 5),
                new Entry("year-10", "도시와 함께한 10년", "게임에서 10년을 보내고 11년차에 진입", completedYears, 10),
                new Entry("resign", "내 이름으로", "직장을 그만두고 전업 건물주가 됨", !player.isEmployed()),
                new Entry("donation-1", "되돌려주기", "누적 기부액 1억원 달성", player.getCumulativeDonation() >= 100_000_000L),
                new Entry("donation-10", "도시에 남긴 것", "누적 기부액 10억원 달성", player.getCumulativeDonation() >= 1_000_000_000L),
                new Entry("donation-50", "멀리 닿는 기부", "누적 기부액 50억원 달성", player.getCumulativeDonation() >= 5_000_000_000L)));
    }

    private Category stocks(Player player) {
        boolean unlocked = player.isStockContentUnlocked();
        List<AchievementTradeStats> stats = unlocked ? trades.achievementStats(player) : List.of();
        AchievementTradeStats buys = trade(stats, "매수");
        AchievementTradeStats sells = trade(stats, "매도");
        AchievementTradeStats dividends = trade(stats, "배당");
        AchievementTradeStats subscriptions = trade(stats, "청약");
        long buyCount = buys == null ? 0 : buys.getTradeCount();
        long boughtStocks = buys == null ? 0 : buys.getStockCount();
        long saleCount = sells == null ? 0 : sells.getTradeCount();
        long bestProfit = sells == null || sells.getBestProfit() == null ? 0 : sells.getBestProfit();
        long totalProfit = sells == null ? 0 : sells.getTotalProfit();
        long totalDividends = dividends == null ? 0 : dividends.getTotalNetAmount();
        long dividendStocks = dividends == null ? 0 : dividends.getStockCount();
        long allottedStocks = subscriptions == null ? 0 : subscriptions.getStockCount();
        return new Category("stocks", "주식", List.of(
                new Entry("stock-unlock", "거래소 입장", "주식시장 해금", unlocked),
                new Entry("stock-first", "첫 체결", "주식시장에서 첫 매수 체결", buys != null),
                new Entry("stock-buy-10", "열 번의 선택", "주식 매수 10회 체결", buyCount, 10),
                new Entry("stock-buy-50", "계속된 매수 기록", "주식 매수 50회 체결", buyCount, 50),
                new Entry("stock-first-sale", "주식을 현금으로", "주식시장에서 첫 매도 체결", sells != null),
                new Entry("stock-profit", "이익 실현", "수수료를 반영하고도 이익이 남는 매도 체결",
                        bestProfit > 0),
                new Entry("stock-profit-net-10m", "손익을 합해도 이익", "수수료 반영 후 누적 주식 매도 실현손익 1,000만원 달성", totalProfit >= 10_000_000L),
                new Entry("stock-profit-net-1b", "거래의 결산", "수수료 반영 후 누적 주식 매도 실현손익 10억원 달성", totalProfit >= 1_000_000_000L),
                new Entry("stock-sell-10", "매도 버튼에 익숙해지다", "주식 매도 10회 체결", saleCount, 10),
                new Entry("stock-sell-25", "정리하는 손", "주식 매도 25회 체결", saleCount, 25),
                new Entry("stock-sell-50", "거래일지 한 권", "주식 매도 50회 체결", saleCount, 50),
                new Entry("stock-variety-3", "세 종목의 기록", "서로 다른 종목 3개 매수", boughtStocks, 3),
                new Entry("stock-variety-5", "다섯 가지 선택", "서로 다른 종목 5개 매수", boughtStocks, 5),
                new Entry("stock-variety-10", "넓어진 시야", "서로 다른 종목 10개 매수", boughtStocks, 10),
                new Entry("stock-variety-15", "종목표를 두루 보다", "서로 다른 종목 15개 매수", boughtStocks, 15),
                new Entry("stock-dividend", "들어온 배당", "증권계좌로 첫 주식 배당 수령", dividends != null),
                new Entry("stock-dividend-sources-3", "세 곳에서 온 배당", "서로 다른 종목 3개에서 주식 배당 수령", dividendStocks, 3),
                new Entry("stock-dividend-sources-8", "배당의 여러 갈래", "서로 다른 종목 8개에서 주식 배당 수령", dividendStocks, 8),
                new Entry("stock-dividend-10m", "쌓이기 시작한 배당", "증권계좌 주식 배당 누적 1,000만원 수령", totalDividends >= 10_000_000L),
                new Entry("stock-dividend-100m", "배당의 결실", "증권계좌 주식 배당 누적 1억원 수령",
                        totalDividends >= 100_000_000L),
                new Entry("stock-dividend-1b", "배당으로 쌓은 자산", "증권계좌 주식 배당 누적 10억원 수령", totalDividends >= 1_000_000_000L),
                new Entry("stock-ipo-first", "첫 공모주", "NPC 기업 공모주 첫 배정", subscriptions != null),
                new Entry("stock-ipo-3", "세 번의 상장 첫날", "서로 다른 NPC 기업 3곳의 공모주 배정", allottedStocks, 3),
                new Entry("stock-ipo-5", "새 얼굴을 알아보다", "서로 다른 NPC 기업 5곳의 공모주 배정",
                        allottedStocks, 5),
                new Entry("stock-ipo-10", "공모주 기록장", "서로 다른 NPC 기업 10곳의 공모주 배정", allottedStocks, 10)));
    }

    private AchievementTradeStats trade(List<AchievementTradeStats> stats, String kind) {
        return stats.stream().filter(row -> kind.equals(row.getKind())).findFirst().orElse(null);
    }

    private Category company(Player player) {
        var company = companies.findByPlayer(player).orElse(null);
        boolean launched = company != null && company.getTutorialStage().isOperational();
        CompanyGrowthStage stage = company == null ? CompanyGrowthStage.FOUNDED : company.getGrowthStage();
        CompanyOrganizationSystem organization = company == null ? CompanyOrganizationSystem.MANUAL : company.getOrganizationSystem();
        long users = launched ? company.getPaidUsers() : 0;
        int benchmark = launched ? company.getPrototypeBenchmark() : 0;
        return new Category("company", "기업", List.of(
                new Entry("company-unlock", "다음 사업의 문", "기업 콘텐츠 해금", player.isCompanyContentUnlocked()),
                new Entry("company-founded", "창업자", "법인 설립", company != null),
                new Entry("company-secretary-training", "새 업무를 배우다", "기업 비서 교육 완료", company != null && company.isSecretaryTrainingCompleted()),
                new Entry("company-launch", "첫 제품 출시", "인공지능 AI 플랫폼의 첫 상용 버전 출시", launched),
                new Entry("company-market-12", "시장에서 보낸 첫해", "AI 플랫폼 출시 후 시장 정산 12회 처리", launched ? company.getMarketMonthsProcessed() : 0, 12),
                new Entry("company-growth", "성장의 증명", "성장기업 단계에 도달", stage.ordinal() >= CompanyGrowthStage.GROWTH.ordinal()),
                new Entry("company-large", "대기업의 이름으로", "대기업 단계에 도달", stage.ordinal() >= CompanyGrowthStage.LARGE.ordinal()),
                new Entry("company-global", "세계로", "글로벌기업 단계에 도달", stage == CompanyGrowthStage.GLOBAL),
                new Entry("company-users-500k", "가입자 50만", "AI 플랫폼 유료 이용자 50만 명 도달", users, 500_000L),
                new Entry("company-users-1m", "백만 명의 선택", "AI 플랫폼 유료 이용자 100만 명 도달", users >= 1_000_000L),
                new Entry("company-users-5m", "익숙해진 서비스", "AI 플랫폼 유료 이용자 500만 명 도달", users, 5_000_000L),
                new Entry("company-users-10m", "천만 명의 일상", "AI 플랫폼 유료 이용자 1,000만 명 도달", users >= 10_000_000L),
                new Entry("company-pro-100k", "전문 사용자의 선택", "프로 유료 이용자 10만 명 도달", launched ? company.getProSubscribers() : 0, 100_000L),
                new Entry("company-max-10k", "최상위 모델의 고객", "맥스 유료 이용자 1만 명 도달", launched ? company.getMaxSubscribers() : 0, 10_000L),
                new Entry("company-benchmark-500", "첫 기록 경신", "AI 벤치마크 500점 도달", benchmark, 500),
                new Entry("company-benchmark-1000", "네 자리 점수", "AI 벤치마크 1,000점 도달", benchmark, 1_000),
                new Entry("company-benchmark-1500", "정상에 가까이", "AI 벤치마크 1,500점 도달", benchmark, 1_500),
                new Entry("company-benchmark-2000", "새로운 기준", "AI 벤치마크 2,000점 도달", benchmark, 2_000),
                new Entry("company-stability-80", "안정적으로 답하는 서비스", "출시한 AI 플랫폼의 안정성 80 도달", launched ? company.getProductStability() : 0, 80),
                new Entry("company-security-80", "신뢰를 지키는 서비스", "출시한 AI 플랫폼의 보안 80 도달", launched ? company.getProductSecurity() : 0, 80),
                new Entry("company-compute-80", "같은 설비로 더 많은 일", "출시한 AI 플랫폼의 연산 효율 80 도달", launched ? company.getComputeEfficiency() : 0, 80),
                new Entry("company-mrr-100b", "구독으로 만든 수익", "AI 플랫폼 월 반복매출 1,000억원 도달", launched && company.getMonthlyRecurringRevenue() >= 100_000_000_000L),
                new Entry("company-share-35", "시장의 한 축", "AI 유료 시장 점유율 35% 도달", launched && company.getMarketShare() >= 35.0),
                new Entry("company-automation", "손으로 하던 일", "채용·급여 시스템 도입", organization != CompanyOrganizationSystem.MANUAL),
                new Entry("company-automation-enterprise", "전사를 잇는 시스템", "전사 조직관리 시스템 이상 도입", organization.ordinal() >= CompanyOrganizationSystem.ENTERPRISE.ordinal()),
                new Entry("company-automation-final", "스스로 굴러가는 조직", "지능형 조직운영 시스템 도입", organization == CompanyOrganizationSystem.INTELLIGENT),
                new Entry("company-listed", "상장 첫날", "플레이어 기업을 주식시장에 상장",
                        company != null && listings.findByPlayerAndStockKey(player, CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY).isPresent())));
    }

    public record Category(String key, String title, List<Entry> entries) {
        public long completed() {
            return entries.stream().filter(Entry::earned).count();
        }
    }

    public record Entry(String key, String title, String condition, long progress, long target) {
        Entry(String key, String title, String condition, boolean earned) {
            this(key, title, condition, earned ? 1 : 0, 1);
        }

        public boolean earned() {
            return progress >= target;
        }

        Entry withSavedCompletion(Set<String> saved) {
            return !earned() && saved.contains(key) ? new Entry(key, title, condition, target, target) : this;
        }
    }
}
