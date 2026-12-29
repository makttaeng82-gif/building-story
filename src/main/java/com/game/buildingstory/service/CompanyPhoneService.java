package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.web.ImportantSchedule;
import com.game.buildingstory.web.MainPageModelAssembler;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 부동산 · 주식 · 기업 전 화면 공통 스마트폰 데이터 조립 서비스.
 * 이미 로드된 메모리 데이터만 사용해 추가 SQL 0건(N+1 없음)으로 홈 화면·단체방·알림함·인터뷰·쇼케이스·지갑·스킨을 조립한다.
 */
@Service
public class CompanyPhoneService {

    private static final String CHIEF_KEY = "secretary-6";
    private static final Map<String, String> RANK_CHAT_ROLES = Map.of("secretary-1", "서비스운영", "secretary-2", "AI개발",
            "secretary-3", "영업마케팅", "secretary-4", "인사조직", "secretary-5", "전략재무", "secretary-6", "총괄");

    private final MoneyText moneyText;
    private final NetWorthService netWorthService;
    private final CompanyServiceIncidentService incidentService;
    private final CompanyDilemmaService dilemmaService;
    private final PersonalCreditService personalCreditService;
    private final CompanyFoundationEligibilityService foundationEligibilityService;
    private final CompanyHeadquartersService headquartersService;
    private final BigInvestorInterviewService bigInvestorInterviewService;

    @org.springframework.beans.factory.annotation.Autowired
    public CompanyPhoneService(MoneyText moneyText, NetWorthService netWorthService,
                               CompanyServiceIncidentService incidentService,
                               CompanyDilemmaService dilemmaService,
                               PersonalCreditService personalCreditService,
                               CompanyFoundationEligibilityService foundationEligibilityService,
                               CompanyHeadquartersService headquartersService,
                               BigInvestorInterviewService bigInvestorInterviewService) {
        this.moneyText = moneyText;
        this.netWorthService = netWorthService;
        this.incidentService = incidentService;
        this.dilemmaService = dilemmaService;
        this.personalCreditService = personalCreditService;
        this.foundationEligibilityService = foundationEligibilityService;
        this.headquartersService = headquartersService;
        this.bigInvestorInterviewService = bigInvestorInterviewService;
    }

    public CompanyPhoneService(MoneyText moneyText, NetWorthService netWorthService,
                               CompanyServiceIncidentService incidentService,
                               CompanyDilemmaService dilemmaService,
                               PersonalCreditService personalCreditService,
                               CompanyFoundationEligibilityService foundationEligibilityService,
                               CompanyHeadquartersService headquartersService) {
        this(moneyText, netWorthService, incidentService, dilemmaService, personalCreditService,
                foundationEligibilityService, headquartersService, null);
    }

    public CompanyPhoneService(MoneyText moneyText, NetWorthService netWorthService,
                               CompanyServiceIncidentService incidentService,
                               CompanyDilemmaService dilemmaService,
                               PersonalCreditService personalCreditService,
                               CompanyFoundationEligibilityService foundationEligibilityService) {
        this(moneyText, netWorthService, incidentService, dilemmaService, personalCreditService, foundationEligibilityService, null);
    }

    public CompanyPhoneService(MoneyText moneyText, NetWorthService netWorthService,
                               CompanyServiceIncidentService incidentService,
                               CompanyDilemmaService dilemmaService,
                               PersonalCreditService personalCreditService) {
        this(moneyText, netWorthService, incidentService, dilemmaService, personalCreditService, null);
    }

    public CompanyPhoneService(MoneyText moneyText, NetWorthService netWorthService,
                               CompanyServiceIncidentService incidentService,
                               CompanyDilemmaService dilemmaService) {
        this(moneyText, netWorthService, incidentService, dilemmaService, null);
    }

    public CompanyPhoneService(MoneyText moneyText) {
        this(moneyText, null, null, null, null);
    }

    public record ChatMessage(
            String speakerKey,
            String speakerName,
            String speakerRole,
            String avatarPath,
            String text,
            String timeText,
            List<ChatLink> links
    ) {
        ChatMessage withLinks(ChatLink... links) {
            return new ChatMessage(speakerKey, speakerName, speakerRole, avatarPath, text, timeText, List.of(links));
        }
    }

    /** 문자에서 말한 곳으로 바로 가는 버튼. 누르면 기업 화면으로 이동만 한다. */
    public record ChatLink(String label, String navTarget) {}

    public record ChatThread(
            String topicTag,
            List<ChatMessage> messages
    ) {}

    public record QuickApprovalItem(
            String kind,
            String badge,
            String title,
            String detail,
            String actionLabel,
            String actionUrl,
            String paramName1,
            String paramValue1,
            String paramName2,
            String paramValue2,
            String navTarget,
            boolean urgent
    ) {
        public String notifyKey() {
            String d = detail == null ? "" : detail;
            return "co|" + (badge == null ? "" : badge)
                    + "|" + (title == null ? "" : title)
                    + "|" + (actionUrl == null ? "" : actionUrl)
                    + "|" + (paramValue1 == null ? "" : paramValue1)
                    + "|" + (paramValue2 == null ? "" : paramValue2)
                    + "|" + (navTarget == null ? "" : navTarget)
                    + "|" + Integer.toHexString(d.hashCode());
        }
    }

    public record AlertItem(
            String badge,
            String title,
            String tone,
            String href,
            String city,
            boolean urgent
    ) {
        public String notifyKey() {
            return "al|" + (badge == null ? "" : badge)
                    + "|" + (title == null ? "" : title)
                    + "|" + (city == null ? "" : city)
                    + "|" + (href == null ? "" : href);
        }
    }

    public record HomeBriefingItem(
            String text,
            String appLabel,
            String targetApp,
            String targetTab,
            String notifyKey
    ) {
        public HomeBriefingItem(String text, String appLabel, String targetApp, String targetTab) {
            this(text, appLabel, targetApp, targetTab, "");
        }
    }

    public record ProactiveReportItem(
            String key,
            String secretaryKey,
            String secretaryName,
            String role,
            String message,
            String actionLabel,
            String actionKind,
            String actionTarget,
            String city
    ) {}

    public record WalletItem(
            String label,
            String value,
            String sub,
            String href
    ) {}

    public record SkinItem(
            String key,
            String name,
            String conditionText,
            boolean unlocked
    ) {}

    public record InterviewChoice(String key, String label, String quote, String effectHint) {}

    public record PressInterviewView(
            boolean available,
            boolean companyMode,
            boolean suspended,
            String rivalName,
            String headline,
            String reporterQuestion,
            List<InterviewChoice> choices
    ) {}

    public record ShowcaseItem(
            String badge,
            String title,
            String metric,
            String chiefComment,
            boolean achieved
    ) {}

    public record SecretaryProfile(
            String key,
            String name,
            String avatarPath,
            String roleLine,
            String stat1Label,
            String stat1Value,
            String stat2Label,
            String stat2Value,
            String talkStatus
    ) {}

    public record RealEstateBuildingItem(
            String name,
            String city,
            String status,
            String detail,
            String href,
            Long buildingId,
            String deepLinkKind
    ) {
        public RealEstateBuildingItem(String name, String city, String status, String detail, String href) {
            this(name, city, status, detail, href, null, "DETAIL");
        }
    }

    public record RealEstateSummary(
            int ownedCount,
            int occupiedCount,
            int vacantCount,
            int repairCount,
            int specialLeaseCount,
            String monthlyRentText,
            List<RealEstateBuildingItem> buildings,
            int totalSpecializedCount,
            int currentCitySpecializedCount,
            String specializedQuotaSummary
    ) {
        public RealEstateSummary(
                int ownedCount,
                int occupiedCount,
                int vacantCount,
                int repairCount,
                int specialLeaseCount,
                String monthlyRentText,
                List<RealEstateBuildingItem> buildings
        ) {
            this(ownedCount, occupiedCount, vacantCount, repairCount, specialLeaseCount, monthlyRentText, buildings, 0, 0, "");
        }
    }

    public record CompanySummary(
            boolean operational,
            boolean suspended,
            String corporateCashText,
            String recurringRevenueText,
            String growthStageLabel,
            String ownershipText,
            String unpaidText,
            boolean roadmapVisible,
            String roadmapStageLabel,
            String roadmapSummary,
            boolean hasSeoul2,
            boolean hasSeoul3,
            boolean hasSeoul4,
            int readySecretaryCount,
            int daysUntilProposal,
            boolean companyUnlocked,
            int readyManagerCount
    ) {
        public CompanySummary(
                boolean operational,
                boolean suspended,
                String corporateCashText,
                String recurringRevenueText,
                String growthStageLabel,
                String ownershipText,
                String unpaidText
        ) {
            this(operational, suspended, corporateCashText, recurringRevenueText, growthStageLabel, ownershipText, unpaidText,
                    false, "", "", false, false, false, 0, -1, false, 0);
        }
    }

    public record CalendarDayCell(
            int day,
            boolean blank,
            boolean today,
            boolean hasEvent,
            String markerTitle
    ) {}

    public record CalendarEventItem(
            String category,
            String title,
            String detail,
            String ddayLabel,
            String tone,
            String href,
            int sortDays
    ) {}

    public record CalendarView(
            String monthTitle,
            int todayDay,
            List<CalendarDayCell> days,
            List<CalendarEventItem> events
    ) {}

    public record UniversalInput(
            Player player,
            String viewMode,
            boolean stockUnlocked,
            boolean companyUnlocked,
            List<OwnedBuilding> allOwnedBuildings,
            List<Loan> loans,
            long totalMonthlyRent,
            List<OwnedSecretary> ownedSecretaries,
            List<MainPageModelAssembler.NewsTickerItem> newsTickerItems,
            List<ImportantSchedule.Item> importantScheduleItems,
            CompanySecretaryAdvisorService.Context companyCtx,
            int precomputedCompanyMaxHire,
            Map<String, String> avatarBySecKey,
            Map<String, String> nameBySecKey,
            PersonalCreditService.CreditSnapshot personalCredit
    ) {
        public UniversalInput(
                Player player,
                String viewMode,
                boolean stockUnlocked,
                boolean companyUnlocked,
                List<OwnedBuilding> allOwnedBuildings,
                List<Loan> loans,
                long totalMonthlyRent,
                List<OwnedSecretary> ownedSecretaries,
                List<MainPageModelAssembler.NewsTickerItem> newsTickerItems,
                List<ImportantSchedule.Item> importantScheduleItems,
                CompanySecretaryAdvisorService.Context companyCtx,
                int precomputedCompanyMaxHire,
                Map<String, String> avatarBySecKey,
                Map<String, String> nameBySecKey
        ) {
            this(player, viewMode, stockUnlocked, companyUnlocked, allOwnedBuildings, loans, totalMonthlyRent,
                    ownedSecretaries, newsTickerItems, importantScheduleItems, companyCtx, precomputedCompanyMaxHire,
                    avatarBySecKey, nameBySecKey, null);
        }
    }

    public record PhoneView(
            String clockText,
            String dateWeatherText,
            String stageLabel,
            boolean companyOperational,
            int unreadBadgeCount,
            int memberCount,
            String memberKeysCsv,
            String headerAvatarPath,
            String chatTitle,
            List<HomeBriefingItem> todayBriefings,
            List<ChatThread> chatThreads,
            List<AlertItem> realEstateAlerts,
            List<AlertItem> stockAlerts,
            List<QuickApprovalItem> quickApprovals,
            PressInterviewView pressInterview,
            List<ShowcaseItem> showcases,
            List<WalletItem> walletItems,
            List<SkinItem> skins,
            String wallpapersCsv,
            CalendarView calendar,
            String urgentReportText,
            String assetSummaryText,
            String pushPreviewTitle,
            String pushPreviewSub,
            String pushPreviewApp,
            String pushPreviewTab,
            Map<String, String> secretaryNames,
            Map<String, String> secretaryAvatars,
            Map<String, String> secretaryRoles,
            List<SecretaryProfile> secretaryProfiles,
            RealEstateSummary realEstateSummary,
            CompanySummary companySummary,
            String diagnosisSummary,
            String diagnosisTarget,
            List<ProactiveReportItem> proactiveReports,
            String creditSummaryText,
            String specializedSummaryText,
            String nextActionCode,
            String nextActionDetail,
            String nextActionTarget,
            String hqSummaryText,
            String contextFlagsCsv,
            String autonomousSummaryCsv
    ) {}

    public PhoneView buildUniversalPhoneView(UniversalInput in) {
        if (in == null || in.player() == null) return null;
        Player p = in.player();
        boolean companyOp = in.companyCtx() != null && in.companyCtx().company() != null
                && in.companyCtx().company().getTutorialStage().isOperational();
        PlayerCompany company = companyOp ? in.companyCtx().company() : null;

        int seed = Math.abs(p.getElapsedDays() * 13
                + (company != null ? company.getMarketMonthsProcessed() * 31 : 7)
                + (int) (p.getId() == null ? 1L : p.getId()));
        int hour = 9 + Math.floorMod(seed, 10);
        int minute = Math.floorMod(seed * 7, 60);
        String ampm = hour < 12 ? "오전" : "오후";
        int displayHour = hour > 12 ? hour - 12 : hour;
        String clockText = String.format("%s %d:%02d", ampm, displayHour, minute);
        String season = switch (p.getMonth()) {
            case 3, 4, 5 -> "봄 · 맑음";
            case 6, 7, 8 -> "여름 · 쾌청";
            case 9, 10, 11 -> "가을 · 선선";
            default -> "겨울 · 맑음";
        };
        String dateWeatherText = p.getCurrentDateText() + " · " + season;

        Map<String, String> av = in.avatarBySecKey() == null ? Map.of() : in.avatarBySecKey();
        Map<String, String> nm = in.nameBySecKey() == null ? Map.of() : in.nameBySecKey();

        List<OwnedSecretary> hired = in.ownedSecretaries() == null ? List.of() : in.ownedSecretaries();
        // 휴직 중인 비서는 단체방 구성원으로 남지만 보고나 업무 이야기를 하지 않는다.
        List<OwnedSecretary> working = hired.stream().filter(secretary -> !secretary.isOnLeave()).toList();
        boolean chiefJoined = hired.stream().anyMatch(secretary -> CHIEF_KEY.equals(secretary.getSecretaryKey()));
        Map<String, String> roleBySecKey = new java.util.LinkedHashMap<>();
        if (companyOp) {
            roleBySecKey.put("secretary-1", "서비스운영");
            roleBySecKey.put("secretary-2", "AI개발");
            roleBySecKey.put("secretary-3", "영업마케팅");
            roleBySecKey.put("secretary-4", "인사조직");
            roleBySecKey.put("secretary-5", "전략재무");
            roleBySecKey.put("secretary-6", "총괄");
        } else {
            for (OwnedSecretary os : hired) {
                roleBySecKey.put(os.getSecretaryKey(), secRoleLabel(os.getSecretaryKey(), os));
            }
        }
        List<String> activeSecKeys = companyOp
                ? List.of("secretary-6", "secretary-2", "secretary-3", "secretary-1", "secretary-4", "secretary-5")
                : hired.stream().map(OwnedSecretary::getSecretaryKey).distinct().toList();
        int memberCount = activeSecKeys.size();
        String memberKeysCsv = String.join(",", activeSecKeys);
        String headerAvatar = !activeSecKeys.isEmpty()
                ? av.getOrDefault(activeSecKeys.get(0), "/images/secretaries/" + activeSecKeys.get(0) + ".png")
                : "";
        String chatTitle = companyOp
                ? "비서실 단체방 (" + memberCount + ")"
                : (memberCount > 0 ? "부동산·투자 단체방 (" + memberCount + ")" : "비서실 단체방");

        // 1) 알림함 분류 (부동산 / 주식 / 기업)
        // 근무 중인 비서가 1명 이상이면 신용등급 상승·특화운영 보너스는 이중 확인을 피하기 위해 1:1 문자로만 안내한다.
        // 근무 중인 비서가 없을 때만 알림함에 시스템 폴백으로 표시한다.
        List<AlertItem> realEstateAlerts = new ArrayList<>();
        if (!companyOp && working.isEmpty()) {
            if (p.getPendingCreditGradeNotice() != null && !p.getPendingCreditGradeNotice().isBlank()) {
                realEstateAlerts.add(new AlertItem("개인 신용등급", p.getPendingCreditGradeNotice(), "good", "/main?view=city#loan-panel", null, true));
            }
            if (p.getPendingSpecializedEventNotice() != null && !p.getPendingSpecializedEventNotice().isBlank()) {
                realEstateAlerts.add(new AlertItem("특화운영 보너스", p.getPendingSpecializedEventNotice(), "good", "/main?view=city", null, false));
            }
            if (!companyOp && !p.isCompanyContentUnlocked() && p.hasCompanyUnlockSchedule()) {
                int dLeft = p.companyUnlockDaysLeft();
                String storyNotice = dLeft <= 30
                        ? "AI 기업 설립 D-" + Math.max(0, dLeft) + " 최종 점검 · 비서 6명(30/30)과 6개 도시 관리직원을 준비하세요."
                        : "AI 기업 창업 준비 진행 중 (D-" + dLeft + ") · 비서가 합류하면 2막 소식을 1:1 문자로 받아볼 수 있습니다.";
                realEstateAlerts.add(new AlertItem("창업 준비", storyNotice, dLeft <= 30 ? "warn" : "info", "/main?view=city", "서울", dLeft <= 30));
            }
        }
        List<AlertItem> stockAlerts = new ArrayList<>();
        classifyTickerAlerts(in.newsTickerItems(), realEstateAlerts, stockAlerts);

        List<SecretaryProfile> secretaryProfiles = buildSecretaryProfiles(
                hired, roleBySecKey, av, nm, company,
                companyOp ? company.getMarketMonthsProcessed() : 0
        );
        RealEstateSummary realEstateSummary = buildRealEstateSummary(p, in.allOwnedBuildings(), in.loans(), in.totalMonthlyRent(), chiefJoined);
        CompanySummary companySummary = buildCompanySummary(p, company, companyOp, in.allOwnedBuildings(), hired);

        // 2) 기업 빠른 결재함 (추가 SQL 0건!)
        List<QuickApprovalItem> approvals = companyOp
                ? buildQuickApprovalsZeroSql(in.companyCtx(), in.precomputedCompanyMaxHire())
                : List.of();

        // 3) 시점별 인터뷰 & 쇼케이스 (단체방 스레드 조건 분기에서 interview.available()을 참조하므로 먼저 조립)
        PressInterviewView interview = companyOp
                ? buildCompanyPressInterview(company, seed)
                : buildPreCompanyPressInterview(p, in.allOwnedBuildings(), in.stockUnlocked(), seed);

        CompanyHeadquartersService.PhoneHqSnapshot hqSnap = (companyOp && headquartersService != null)
                ? headquartersService.phoneSnapshot(company)
                : new CompanyHeadquartersService.PhoneHqSnapshot(
                        com.game.buildingstory.domain.CompanyHeadquartersTier.LV1, false, null, null);

        // 4) 시점별 단체방 대화 (기업 개방 전: 배치 비서 기반 부동산/주식, 개방 후: 전 비서실)
        List<ChatThread> chatThreads = companyOp
                ? buildCompanyChatThreads(p, in.companyCtx(), hqSnap, interview.available(), av, nm, seed)
                : buildPreCompanyChatThreads(in, working, av, nm, seed);

        long personalNetWorth;
        long stockAssets;
        long pendingSubscriptionAssets = 0L;
        if (netWorthService != null) {
            var netWorth = netWorthService.snapshot(p, in.allOwnedBuildings());
            personalNetWorth = Math.max(0L, netWorth.total());
            stockAssets = Math.max(0L, netWorth.stockAssets());
            pendingSubscriptionAssets = Math.max(0L, netWorth.pendingSubscriptionAssets());
        } else {
            long buildingValue = in.allOwnedBuildings().stream().mapToLong(OwnedBuilding::getMarketPrice).sum();
            long depositLiability = in.allOwnedBuildings().stream().mapToLong(OwnedBuilding::getHeldDepositAmount).sum();
            long loanRemain = in.loans().stream().mapToLong(Loan::remainingRepayment).sum();
            personalNetWorth = Math.max(0L, p.getCash() + p.getSecuritiesCash() + buildingValue - loanRemain - depositLiability);
            stockAssets = 0L;
        }
        long corpCash = company != null ? company.getCorporateCash() : 0L;
        // 기존 세이브에서 법인 현금 포함으로 이미 해금된 스킨·배경화면이 갑자기 잠기지 않도록 해금 판정만 보수적으로 보존한다.
        long milestoneAsset = Math.max(personalNetWorth, personalNetWorth + corpCash);

        List<ShowcaseItem> showcases = companyOp
                ? buildCompanyShowcases(company, in.companyCtx())
                : buildPreCompanyShowcases(p, in.allOwnedBuildings(), hired, in.stockUnlocked(), personalNetWorth);

        // 5) 원터치 자산 지갑 (개인 순자산은 공통 NetWorthService 산식, 법인 현금은 별도 표시)
        PersonalCreditService.CreditSnapshot effectiveCredit = in.personalCredit();
        if (effectiveCredit == null && personalCreditService != null) {
            long estGrossRent = in.totalMonthlyRent();
            if (estGrossRent <= 0L && in.allOwnedBuildings() != null) {
                for (OwnedBuilding b : in.allOwnedBuildings()) {
                    if (b.isSpecializedBusiness()) {
                        estGrossRent += b.specializedBusiness().applyRentMultiplier(b.getMonthlyRent());
                    } else if (b.isOccupied()) {
                        estGrossRent += b.getMonthlyRent();
                    }
                }
            }
            long estNetRent = Math.max(0L, estGrossRent - com.game.buildingstory.domain.EconomyBalanceRules.rentOperatingCost(estGrossRent));
            effectiveCredit = personalCreditService.evaluate(p, in.allOwnedBuildings(), in.loans(), personalNetWorth, estNetRent);
        }
        List<WalletItem> walletItems = buildWalletItems(p, in.allOwnedBuildings(), in.totalMonthlyRent(),
                personalNetWorth, stockAssets, pendingSubscriptionAssets, company, in.stockUnlocked(), in.companyUnlocked(),
                effectiveCredit);

        // 6) 자산·상장 연동 스마트폰 케이스 스킨
        boolean listed = companyOp && in.companyCtx().agmSchedule() != null
                && !in.companyCtx().agmSchedule().scheduleLabel().contains("상장 후");
        List<SkinItem> skins = List.of(
                new SkinItem("midnight", "미드나잇 블랙", "기본 제공", true),
                new SkinItem("titanium", "티타늄 실버", "순자산 10억 달성", milestoneAsset >= 1_000_000_000L),
                new SkinItem("gold", "샴페인 골드", "순자산 100억 달성", milestoneAsset >= 10_000_000_000L),
                new SkinItem("ceo-blackgold", "CEO 블랙골드", "기업 운영 개시 또는 상장", companyOp || listed)
        );
        String wallpapersCsv = String.join(",",
                "default:1",
                "cheongju-sunset:" + (!in.allOwnedBuildings().isEmpty() ? "1" : "0"),
                "yeouido-neon:" + (in.stockUnlocked() ? "1" : "0"),
                "seoul-skyline:" + (milestoneAsset >= 5_000_000_000L ? "1" : "0"),
                "ai-datacenter:" + (companyOp ? "1" : "0"),
                "aurora-ceo:" + ((milestoneAsset >= 50_000_000_000L || listed) ? "1" : "0")
        );

        // 7) 캘린더 (월간 미니 달력 + D-Day 타임라인)
        boolean hasStaffPayroll = !hired.isEmpty() || companyOp;
        CalendarView calendar = buildCalendarView(p, companyOp, hasStaffPayroll, in.companyCtx(), in.loans(), in.importantScheduleItems());

        // 8) 실용 퀵 질문용 실제 수치 브리핑
        List<OwnedBuilding> vacantBuildings = in.allOwnedBuildings().stream()
                .filter(b -> !b.isOccupied() && !b.isSpecializedBusiness() && !isAwaitingChief(b, in.allOwnedBuildings(), chiefJoined))
                .toList();
        int vacantCount = vacantBuildings.size();
        long repairCount = in.allOwnedBuildings().stream().filter(OwnedBuilding::isRepairRequested).count();
        String urgentReportText = buildUrgentReportText(p, companyOp, in.companyCtx(), hqSnap, approvals, vacantCount, repairCount,
                realEstateAlerts.size(), stockAlerts.size(), effectiveCredit);
        String assetSummaryText = buildAssetSummaryText(p, in.allOwnedBuildings().size(), in.totalMonthlyRent(),
                personalNetWorth, stockAssets, pendingSubscriptionAssets, company);

        // 8) 홈 화면 "오늘" 브리핑 위젯 + 비서 능동 보고 + 닫힌 상태 미니 푸시 프리뷰
        List<ProactiveReportItem> proactiveReports = buildProactiveReports(
                p, companyOp, in.companyCtx(), hqSnap, in.allOwnedBuildings(), in.loans(), effectiveCredit, working, chiefJoined, roleBySecKey, nm);
        List<HomeBriefingItem> todayBriefings = buildTodayBriefings(
                companyOp, memberCount, chatTitle, approvals, realEstateAlerts, stockAlerts, interview, p, proactiveReports);

        ProactiveReportItem urgentProactive = proactiveReports.stream()
                .filter(r -> r.key() != null && (r.key().startsWith("hq-event|")
                        || r.key().startsWith("hq-rival|")
                        || r.key().startsWith("credit-up|")))
                .findFirst()
                .orElse(null);

        QuickApprovalItem urgentApproval = approvals.stream()
                .filter(QuickApprovalItem::urgent)
                .findFirst()
                .orElse(null);

        String pushTitle = null;
        String pushSub = null;
        String pushApp = "approvals";
        String pushTab = companyOp ? "company" : "realestate";
        if (urgentApproval != null) {
            pushTitle = "[기업 결재] " + urgentApproval.title();
            pushSub = urgentApproval.detail();
            pushTab = "company";
        } else if (urgentProactive != null) {
            String prefix = urgentProactive.key().startsWith("hq-event|") ? "[사옥 이벤트] "
                    : (urgentProactive.key().startsWith("hq-rival|") ? "[경쟁사 속보] " : "[신용등급] ");
            pushTitle = prefix + urgentProactive.secretaryName() + " 비서 보고";
            pushSub = urgentProactive.message();
            pushApp = "chat";
            pushTab = "";
        } else if (!approvals.isEmpty()) {
            pushTitle = "[기업 결재] " + approvals.get(0).title();
            pushSub = approvals.get(0).detail();
            pushTab = "company";
        } else if (!stockAlerts.isEmpty() && ("stocks".equals(in.viewMode()) || in.stockUnlocked())) {
            pushTitle = "[주식 속보] " + stockAlerts.get(0).badge();
            pushSub = stockAlerts.get(0).title();
            pushTab = "stock";
        } else if (!realEstateAlerts.isEmpty()) {
            pushTitle = "[부동산 소식] " + realEstateAlerts.get(0).badge();
            pushSub = realEstateAlerts.get(0).title();
            pushTab = "realestate";
        }

        int unreadBadge = approvals.size()
                + (interview.companyMode() && interview.available() ? 1 : 0)
                + Math.min(3, realEstateAlerts.size() + stockAlerts.size());

        String[] phoneDiagnosis = buildCompanyDiagnosisForPhone(companyOp, in.companyCtx());
        String creditSummaryText = buildCreditSummaryText(effectiveCredit);
        String specializedSummaryText = realEstateSummary.specializedQuotaSummary();
        String[] nextAction = buildNextActionRecommendation(
                p, companyOp, in.companyCtx(), hqSnap, approvals, phoneDiagnosis,
                in.allOwnedBuildings(), in.totalMonthlyRent(), in.stockUnlocked(),
                vacantBuildings, repairCount, effectiveCredit);
        String hqSummaryText = buildHqSummaryText(companyOp, company, hqSnap);
        String contextFlagsCsv = buildContextFlagsCsv(p, companyOp, in.companyCtx(), hqSnap, in.allOwnedBuildings(),
                in.loans(), in.stockUnlocked(), listed, personalNetWorth);
        String autonomousSummaryCsv = buildAutonomousSummaryCsv(companyOp, in.companyCtx());
        return new PhoneView(
                clockText,
                dateWeatherText,
                companyOp ? "기업 경영 모드" : "부동산 · 투자 모드",
                companyOp,
                unreadBadge,
                memberCount,
                memberKeysCsv,
                headerAvatar,
                chatTitle,
                todayBriefings,
                chatThreads,
                realEstateAlerts,
                stockAlerts,
                approvals,
                interview,
                showcases,
                walletItems,
                skins,
                wallpapersCsv,
                calendar,
                urgentReportText,
                assetSummaryText,
                pushTitle,
                pushSub,
                pushApp,
                pushTab,
                Map.copyOf(nm),
                Map.copyOf(av),
                Map.copyOf(roleBySecKey),
                secretaryProfiles,
                realEstateSummary,
                companySummary,
                phoneDiagnosis[0],
                phoneDiagnosis[1],
                proactiveReports,
                creditSummaryText,
                specializedSummaryText,
                nextAction[0],
                nextAction[1],
                nextAction[2],
                hqSummaryText,
                contextFlagsCsv,
                autonomousSummaryCsv
        );
    }

    private String buildAutonomousSummaryCsv(boolean companyOp, CompanySecretaryAdvisorService.Context ctx) {
        if (!companyOp || ctx == null || ctx.company() == null || ctx.departments() == null
                || ctx.delegationPaused()) {
            return "";
        }
        List<String> delegated = new java.util.ArrayList<>();
        for (CompanyDepartment dept : ctx.departments()) {
            if (!dept.isAutonomousMode()) continue;
            String dk = switch (dept.getDepartmentType()) {
                case AI_DEVELOPMENT -> "development";
                case SALES_MARKETING -> "sales";
                case SERVICE_OPERATIONS -> "operations";
                case HR_ORGANIZATION -> "hr";
                case STRATEGY_FINANCE -> "finance";
            };
            delegated.add(dk);
        }
        return String.join(",", delegated);
    }

    private String buildHqSummaryText(boolean companyOp, PlayerCompany company, CompanyHeadquartersService.PhoneHqSnapshot hqSnap) {
        if (!companyOp || company == null) {
            return "";
        }
        int lv = hqSnap != null && hqSnap.tier() != null ? hqSnap.tier().getLevel() : 1;
        boolean upgrading = hqSnap != null && hqSnap.upgrading();
        int branches = Math.max(0, company.getGlobalBranchCount());
        return "본사 Lv." + lv + (upgrading ? "(증축 중)" : "") + " · 해외 거점 " + branches + "/4";
    }

    private String buildContextFlagsCsv(
            Player p,
            boolean companyOp,
            CompanySecretaryAdvisorService.Context ctx,
            CompanyHeadquartersService.PhoneHqSnapshot hqSnap,
            List<OwnedBuilding> buildings,
            List<Loan> loans,
            boolean stockUnlocked,
            boolean listed,
            long personalNetWorth
    ) {
        List<String> flags = new ArrayList<>();
        if (stockUnlocked) flags.add("stock");
        if (loans != null && !loans.isEmpty()) flags.add("loan");
        boolean hasSpec = buildings != null && buildings.stream().anyMatch(OwnedBuilding::isSpecializedBusiness);
        if (hasSpec) flags.add("spec");
        boolean midgame = p.hasCompanyUnlockSchedule()
                || p.isSeoul2StorySeen()
                || p.isCompanyContentUnlocked()
                || personalNetWorth >= 5_000_000_000L
                || (buildings != null && (buildings.size() >= 5 || buildings.stream().anyMatch(b -> "서울".equals(b.getCity()))));
        if (midgame) flags.add("midgame");
        if (companyOp && ctx != null && ctx.company() != null) {
            PlayerCompany c = ctx.company();
            if (listed) flags.add("listed");
            if (c.getGlobalBranchCount() >= 1) flags.add("branch");
            if (c.getTechnicalDebt() >= 20) flags.add("debt");
            if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) flags.add("bottleneck");
            if (c.getGrowthStage() != null && c.getGrowthStage().ordinal() >= com.game.buildingstory.domain.CompanyGrowthStage.GROWTH.ordinal()) {
                flags.add("growth");
            }
            if (hqSnap != null) {
                if (hqSnap.upgrading()) flags.add("hqUpgrade");
                if (hqSnap.activeEvent() != null) flags.add("hqEvent");
            }
        }
        return String.join(",", flags);
    }

    private String[] buildNextActionRecommendation(
            Player p,
            boolean companyOp,
            CompanySecretaryAdvisorService.Context ctx,
            CompanyHeadquartersService.PhoneHqSnapshot hqSnap,
            List<QuickApprovalItem> approvals,
            String[] phoneDiagnosis,
            List<OwnedBuilding> allBuildings,
            long totalMonthlyRent,
            boolean stockUnlocked,
            List<OwnedBuilding> vacantBuildings,
            long repairCount,
            PersonalCreditService.CreditSnapshot credit
    ) {
        if (companyOp && ctx != null && ctx.company() != null) {
            PlayerCompany c = ctx.company();
            if (c.isOperationsSuspended()) {
                return new String[]{
                        "COMPANY_SUSPENDED",
                        "법인 운영중단 상태 · 미지급 " + moneyText.format(c.getUnpaidSettlementAmount()) + " 유상증자 재가동 시급",
                        "href:/main?view=company"
                };
            }
            if (approvals.stream().anyMatch(a -> "장애".equals(a.badge()))) {
                return new String[]{
                        "COMPANY_INCIDENT",
                        "서비스 장애 진행 중 · 즉시 서비스운영팀에서 장애 대응 필요",
                        "companyNav:operations"
                };
            }
            var firstIssue = companyIssues(true, ctx).stream().findFirst();
            if (firstIssue.filter(issue -> "CAPACITY".equals(issue.key())
                    || "CASH".equals(issue.key()) && "danger".equals(issue.tone())).isPresent()) {
                return new String[]{
                        "CAPACITY".equals(firstIssue.get().key()) ? "COMPANY_CLOUD_BOTTLENECK" : "COMPANY_DIAGNOSIS",
                        firstIssue.get().title(),
                        "companyNav:" + firstIssue.get().target().split(":")[0]
                };
            }
            if (ctx.hasActiveDilemma()) {
                return new String[]{
                        "COMPANY_DILEMMA",
                        "CEO 경영 딜레마 안건 결재 대기 중 · 방향 결정 필요",
                        "href:/main?view=company"
                };
            }
            var hqEv = hqSnap != null ? hqSnap.activeEvent() : null;
            if (hqEv != null) {
                return new String[]{
                        "HQ_EVENT",
                        hqEv.targetLabel() + " '" + hqEv.title() + "' (" + hqEv.monthsRemaining() + "개월 남음)",
                        "href:/main?view=headquarters"
                };
            }
            if (phoneDiagnosis != null && phoneDiagnosis[0] != null && !phoneDiagnosis[0].isBlank()) {
                String diag = phoneDiagnosis[0];
                boolean isCloudDiag = diag.contains("가동률") || diag.contains("클라우드") || diag.contains("병목");
                return new String[]{
                        isCloudDiag ? "COMPANY_CLOUD_BOTTLENECK" : "COMPANY_DIAGNOSIS",
                        diag,
                        (phoneDiagnosis[1] != null && !phoneDiagnosis[1].isBlank())
                                ? "companyNav:" + phoneDiagnosis[1]
                                : "href:/main?view=company"
                };
            }
            if (hqSnap != null && hqSnap.tier() != null) {
                var tier = hqSnap.tier();
                var nextTier = tier.next();
                if (nextTier != null
                        && c.getGrowthStage().ordinal() >= nextTier.getRequiredStage().ordinal()
                        && (nextTier != com.game.buildingstory.domain.CompanyHeadquartersTier.LV5
                            || c.getMonthlyRecurringRevenue() >= 1_500_000_000_000L)
                        && c.getCorporateCash() >= nextTier.upfrontPayment() * 2L) {
                    return new String[]{
                            "HQ_UPGRADE",
                            "본사 " + nextTier.getDisplayName() + " 착공 여력 충족 (착공금 " + moneyText.format(nextTier.upfrontPayment()) + ")",
                            "href:/main?view=headquarters"
                    };
                }
                int openedBranches = c.getGlobalBranchCount();
                if (c.getGrowthStage().ordinal() >= com.game.buildingstory.domain.CompanyGrowthStage.GROWTH.ordinal()
                        && openedBranches < 4) {
                    return new String[]{
                            "BRANCH_EXPAND",
                            "글로벌 해외 거점 신규 진출 검토 가능 (현재 " + openedBranches + "/4 운영 중)",
                            "href:/main?view=headquarters"
                    };
                }
            }
            if (!approvals.isEmpty()) {
                QuickApprovalItem first = approvals.get(0);
                return new String[]{
                        "COMPANY_APPROVALS",
                        first.title() + " · " + first.detail(),
                        "href:/main?view=company"
                };
            }
            return new String[]{
                    "COMPANY_STEADY",
                    c.getGrowthStage().getDisplayName() + " · 유료 " + String.format("%,d명", c.getPaidUsers())
                            + " · 제품 고도화·사옥·장기 전략 점검",
                    "href:/main?view=company"
            };
        }

        // 부동산 · 창업 준비 시점
        if (repairCount > 0) {
            OwnedBuilding first = allBuildings.stream().filter(OwnedBuilding::isRepairRequested).findFirst().orElse(null);
            String city = first != null ? first.getCity() : "";
            String label = first != null ? "[" + city + "] " + first.getName() + " 외 수리 요청 " + repairCount + "건" : "수리 요청 " + repairCount + "건";
            return new String[]{"RE_REPAIR", label, city.isBlank() ? "app:realestate" : "city:" + city};
        }
        if (!vacantBuildings.isEmpty()) {
            OwnedBuilding first = vacantBuildings.getFirst();
            String city = first.getCity();
            return new String[]{"RE_VACANCY", "[" + city + "] " + first.getName() + " 외 공실 " + vacantBuildings.size() + "채", "city:" + city};
        }
        if (credit != null && credit.refinancableLoanCount() > 0 && credit.refinancableMonthlySavings() > 0L) {
            return new String[]{
                    "RE_LOAN_REFI",
                    "신용등급 " + credit.grade().name() + " 일괄 우대금리 갈아타기 가능 (월 "
                            + moneyText.format(credit.refinancableMonthlySavings()) + " 절감)",
                    "href:/main?view=city#loan-panel"
            };
        }
        if (p.hasCompanyUnlockSchedule() && !p.isCompanyContentUnlocked()) {
            return new String[]{
                    "RE_SEOUL_FOUNDATION",
                    "AI 기업 설립 제안 D-" + p.companyUnlockDaysLeft() + "일 · 비서 6명 30/30 육성 및 자금 준비",
                    "app:company"
            };
        }
        long totalSpec = allBuildings.stream().filter(OwnedBuilding::isSpecializedBusiness).count();
        if (totalSpec < 12) {
            Map<String, Long> specByCity = allBuildings.stream()
                    .filter(OwnedBuilding::isSpecializedBusiness)
                    .collect(java.util.stream.Collectors.groupingBy(OwnedBuilding::getCity, java.util.stream.Collectors.counting()));
            for (var e : specByCity.entrySet()) {
                if (e.getValue() == 1L) {
                    boolean hasConvertible = allBuildings.stream().anyMatch(b ->
                            e.getKey().equals(b.getCity()) && !b.isSpecializedBusiness()
                                    && !b.hasActiveSpecialLease() && !b.hasSpecialLeaseOffer(p.getElapsedDays()));
                    if (hasConvertible) {
                        return new String[]{
                                "RE_SPECIALIZED_SYNERGY",
                                e.getKey() + " 특화운영 1채 더 전환 시 도시 전 건물 월세 +10% 시너지 발동!",
                                "city:" + e.getKey()
                        };
                    }
                }
            }
        }
        if (allBuildings.isEmpty() || p.getCash() >= 500_000_000L) {
            return new String[]{
                    "RE_BUY_NEXT",
                    "가용 현금 " + moneyText.format(p.getCash()) + " · 신규 건물 매입 또는 급매·경매 탐색",
                    "app:realestate"
            };
        }
        if (stockUnlocked) {
            return new String[]{
                    "RE_REMODEL_STOCK",
                    "보유 건물 리모델링 수익 극대화 및 주식 분산 투자 점검",
                    "href:/main?view=stocks"
            };
        }
        return new String[]{
                "RE_STEADY",
                "보유 " + allBuildings.size() + "채 · 월 임대수익 " + moneyText.format(totalMonthlyRent) + " · 현금 축적 및 다음 도시 해금 준비",
                "app:realestate"
        };
    }

    /** 기업 화면과 같은 판정에서 가장 급한 항목을 가져온다. 결재는 별도 목록이 있어 제외한다. */
    private String[] buildCompanyDiagnosisForPhone(boolean companyOp, CompanySecretaryAdvisorService.Context ctx) {
        return companyIssues(companyOp, ctx).stream()
                .filter(issue -> !"SUSPENDED".equals(issue.key()) && !"DILEMMA".equals(issue.key()))
                .findFirst()
                .map(issue -> new String[]{issue.title(), issue.target().split(":")[0]})
                .orElseGet(() -> new String[]{"", ""});
    }

    private List<CompanyGuidance.Issue> companyIssues(boolean companyOp, CompanySecretaryAdvisorService.Context ctx) {
        if (!companyOp || ctx == null || ctx.company() == null) {
            return List.of();
        }
        return CompanyGuidance.judge(ctx.company(), ctx.cloudUtilizationPercent(), ctx.operationsBottlenecked(),
                ctx.essentialMonthlyCost(), ctx.loads(),
                incidentService != null && incidentService.activeIncident(ctx.company()).isPresent(),
                ctx.hasActiveDilemma());
    }

    private List<SecretaryProfile> buildSecretaryProfiles(
            List<OwnedSecretary> hired,
            Map<String, String> roleBySecKey,
            Map<String, String> av,
            Map<String, String> nm,
            PlayerCompany company,
            int currentMarketMonth
    ) {
        List<SecretaryProfile> profiles = new ArrayList<>();
        for (OwnedSecretary sec : hired) {
            String key = sec.getSecretaryKey();
            String city = sec.getAssignedCity() == null ? "" : sec.getAssignedCity();
            String role = roleBySecKey.getOrDefault(key, "기업 합류 대기");
            String roleLine = roleLineFor(role, city);
            String talkStatus;
            if (company == null) {
                talkStatus = "기업 설립 후 전략 대화";
            } else if (sec.canCompanyTalkAt(currentMarketMonth)) {
                talkStatus = "지금 대화 가능";
            } else {
                talkStatus = "2개월 주기 · 쿨다운";
            }
            profiles.add(new SecretaryProfile(
                    key,
                    nm.getOrDefault(key, key),
                    av.getOrDefault(key, "/images/secretaries/" + key + ".png"),
                    roleLine,
                    "숙련",
                    company == null ? "Lv." + sec.getProficiency() : "Lv." + sec.getCompanyProficiencyLevel() + "/5",
                    company == null ? "호감" : "신뢰",
                    company == null ? String.valueOf(sec.getAffinity()) : sec.getCompanyTrust() + "%",
                    talkStatus
            ));
        }
        return profiles;
    }

    private String roleLineFor(String role, String city) {
        if (city == null || city.isBlank() || role == null || role.contains(city)) {
            return role == null || role.isBlank() ? "기업 합류 대기" : role;
        }
        return role + " · " + city;
    }

    private RealEstateSummary buildRealEstateSummary(
            Player player,
            List<OwnedBuilding> buildings,
            List<Loan> loans,
            long monthlyRent,
            boolean chiefJoined
    ) {
        java.util.Set<Long> mortgageBuildingIds = new java.util.HashSet<>();
        if (loans != null) {
            for (Loan loan : loans) {
                if (loan.getBuilding() != null && loan.getBuilding().getId() != null) {
                    mortgageBuildingIds.add(loan.getBuilding().getId());
                }
            }
        }
        int occupied = 0;
        int vacant = 0;
        int repair = 0;
        int specialLease = 0;
        int totalSpec = 0;
        int curCitySpec = 0;
        Map<String, Long> specCountByCity = new java.util.HashMap<>();
        Map<com.game.buildingstory.domain.SpecializedBusinessType, Integer> specCountByType = new java.util.EnumMap<>(com.game.buildingstory.domain.SpecializedBusinessType.class);
        for (OwnedBuilding b : buildings == null ? List.<OwnedBuilding>of() : buildings) {
            if (b.isSpecializedBusiness()) {
                totalSpec++;
                if (player.getCurrentCity() != null && player.getCurrentCity().equals(b.getCity())) {
                    curCitySpec++;
                }
                specCountByCity.merge(b.getCity(), 1L, Long::sum);
                specCountByType.merge(b.specializedBusiness(), 1, Integer::sum);
            }
        }
        List<String> typeParts = new ArrayList<>();
        for (var st : com.game.buildingstory.domain.SpecializedBusinessType.values()) {
            int cnt = specCountByType.getOrDefault(st, 0);
            if (cnt > 0) {
                typeParts.add(st.getDisplayName() + " " + cnt + "/2");
            }
        }
        String quotaSummary = (player.getCurrentCity() != null ? player.getCurrentCity() + " " + curCitySpec + "/2 · " : "")
                + "전국 " + totalSpec + "/12"
                + (typeParts.isEmpty() ? "" : " (" + String.join(" · ", typeParts) + ")");
        List<RealEstateBuildingItem> rows = new ArrayList<>();
        for (OwnedBuilding building : buildings == null ? List.<OwnedBuilding>of() : buildings) {
            boolean hasRepair = building.isRepairRequested();
            boolean hasSpecial = building.hasSpecialLeaseOffer(player.getElapsedDays());
            boolean isSpec = building.isSpecializedBusiness();
            boolean isMortgage = building.getId() != null && mortgageBuildingIds.contains(building.getId());
            boolean awaitingChief = isAwaitingChief(building, buildings, chiefJoined);
            if (isSpec || building.isOccupied()) occupied++; else if (!awaitingChief) vacant++;
            if (hasRepair) repair++;
            if (hasSpecial) specialLease++;
            String status = hasRepair ? "수리 요청"
                    : isSpec ? building.specializedBusiness().getDisplayName()
                    : awaitingChief ? "사택 예정"
                    : !building.isOccupied() ? "공실"
                    : hasSpecial ? "특별임대 제안" : "임대 중";
            long displayRent = isSpec
                    ? building.specializedBusiness().applyRentMultiplier(building.getMonthlyRent())
                    : (building.hasActiveSpecialLease() ? building.getSpecialLease().getMonthlyRent() : building.getMonthlyRent());
            if (specCountByCity.getOrDefault(building.getCity(), 0L) >= com.game.buildingstory.domain.SpecializedBusinessType.MAX_PER_CITY) {
                displayRent = OwnedBuilding.roundRent(Math.round(displayRent * (100.0 + com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT) / 100.0));
            }
            String detail = (awaitingChief ? "총괄비서가 합류하면 입주" : (isSpec ? "특화수익 " : "월세 ") + moneyText.format(displayRent))
                    + (isMortgage ? " · 담보" : "")
                    + (hasRepair ? " · 방치 " + building.getRepairNeglectedMonths() + "개월" : "");
            String deepLinkKind = hasRepair ? "REPAIR"
                    : hasSpecial ? "SPECIAL_LEASE"
                    : isSpec ? "SPECIALIZED"
                    : isMortgage ? "MORTGAGE"
                    : "DETAIL";
            rows.add(new RealEstateBuildingItem(
                    building.getName(),
                    building.getCity(),
                    status,
                    detail,
                    "/main?view=city",
                    building.getId(),
                    deepLinkKind
            ));
        }
        rows.sort(java.util.Comparator.comparingInt((RealEstateBuildingItem item) ->
                "수리 요청".equals(item.status()) ? 0 : "공실".equals(item.status()) ? 1 : 2)
                .thenComparing(RealEstateBuildingItem::city)
                .thenComparing(RealEstateBuildingItem::name));
        if (rows.size() > 12) {
            rows = new ArrayList<>(rows.subList(0, 12));
        }
        return new RealEstateSummary(
                buildings == null ? 0 : buildings.size(),
                occupied,
                vacant,
                repair,
                specialLease,
                moneyText.format(monthlyRent),
                List.copyOf(rows),
                totalSpec,
                curCitySpec,
                quotaSummary
        );
    }

    private CompanySummary buildCompanySummary(
            Player p,
            PlayerCompany company,
            boolean operational,
            List<OwnedBuilding> allBuildings,
            List<OwnedSecretary> hired
    ) {
        if (company == null) {
            boolean companyUnlocked = p.isCompanyContentUnlocked();
            boolean hasS2 = allBuildings != null && allBuildings.stream()
                    .anyMatch(b -> "서울".equals(b.getCity()) && Integer.valueOf(2).equals(b.getBuildingSlot()));
            boolean hasS3 = allBuildings != null && allBuildings.stream()
                    .anyMatch(b -> "서울".equals(b.getCity()) && Integer.valueOf(3).equals(b.getBuildingSlot()));
            boolean hasS4 = allBuildings != null && allBuildings.stream()
                    .anyMatch(b -> "서울".equals(b.getCity()) && Integer.valueOf(4).equals(b.getBuildingSlot()));
            int readySecs = hired == null ? 0 : (int) hired.stream()
                    .filter(s -> s.getProficiency() >= 30 && s.getAffinity() >= 30 && s.getUnpaidSalaryMonths() == 0)
                    .count();
            int daysLeft = p.hasCompanyUnlockSchedule() ? p.companyUnlockDaysLeft() : -1;
            boolean roadmapVisible = companyUnlocked || hasS2 || hasS3 || hasS4 || p.isSeoul2StorySeen() || p.hasCompanyUnlockSchedule();
            int readyManagers = 0;
            if (roadmapVisible && foundationEligibilityService != null) {
                readyManagers = foundationEligibilityService.status(p).readyPropertyManagerCount();
            }
            boolean noSecretaries = hired == null || hired.isEmpty();
            String stageLabel;
            String summary;
            if (companyUnlocked) {
                stageLabel = "설립 제안 수락 완료 · 창업 가능";
                summary = (readySecs >= 6 && readyManagers >= 6)
                        ? "모든 설립 조건이 충족되었습니다! 지금 바로 기업 화면에서 본사 사옥을 포함한 AI 기업을 설립할 수 있습니다."
                        : "기업 설립이 개방되었습니다. 비서 6명(30/30·급여 정상 " + readySecs + "/6명)과 6개 도시 관리직원(" + readyManagers + "/6명)을 채우면 즉시 설립할 수 있습니다.";
            } else if (hasS4 || p.hasCompanyUnlockSchedule()) {
                stageLabel = daysLeft > 0 ? "2막 · 설립 준비 D-" + daysLeft : "2막 · 설립 제안 도착";
                summary = "비서 30/30(급여 정상) " + readySecs + "/6명 · 관리직원 " + readyManagers + "/6명"
                        + (noSecretaries ? " · 비서가 합류하면 2막 보고를 1:1 문자로 받을 수 있습니다." : " · 남은 기간 동안 비서 교육과 관리직원 인수인계를 마무리하세요.");
            } else if (hasS3) {
                stageLabel = "1막 · 서울 4호 거점 확보 단계";
                summary = "정부 창업 지원금 100억 확보" + (p.isSeoul3GrantClaimed() ? " 완료" : " 예정")
                        + " · 여의도 대형 오피스복합(서울 4호) 확보 및 비서 6명(30/30) 사전 육성 권장";
            } else {
                stageLabel = "1막 · AI 창업 구상 단계";
                summary = "서울 3호(잠실)에서 AI 연구팀 미팅 · 정부 지원금 100억 이벤트가 열립니다.";
            }
            return new CompanySummary(false, false, "0원", "0원", "-", "0%", "0원",
                    roadmapVisible, stageLabel, summary, hasS2, hasS3, hasS4, readySecs, daysLeft, companyUnlocked, readyManagers);
        }
        return new CompanySummary(
                operational,
                company.isOperationsSuspended(),
                moneyText.format(company.getCorporateCash()),
                moneyText.format(company.getMonthlyRecurringRevenue()),
                company.getGrowthStage() == null ? "-" : company.getGrowthStage().getDisplayName(),
                String.format(java.util.Locale.ROOT, "%.1f%%", company.getPlayerOwnershipPercent()),
                moneyText.format(company.getUnpaidSettlementAmount())
        );
    }

    private void classifyTickerAlerts(
            List<MainPageModelAssembler.NewsTickerItem> items,
            List<AlertItem> realEstateAlerts,
            List<AlertItem> stockAlerts
    ) {
        if (items == null) return;
        for (var it : items) {
            String tag = it.tag() == null ? "소식" : it.tag();
            boolean isStock = tag.contains("주식") || tag.contains("공모") || tag.contains("보유주")
                    || tag.contains("예약") || tag.contains("상장");
            boolean isUrgent = "danger".equals(it.tone()) || "warn".equals(it.tone())
                    || tag.contains("긴급") || tag.contains("수리") || tag.contains("연체") || tag.contains("만기");
            if (isStock) {
                if (stockAlerts.size() < 10) {
                    String stockHref = it.reportUrl() != null && !it.reportUrl().isBlank()
                            ? it.reportUrl() : "/main?view=stocks";
                    stockAlerts.add(new AlertItem(tag, it.text(), it.tone(), stockHref, null, isUrgent));
                }
            } else {
                if (realEstateAlerts.size() < 10) {
                    realEstateAlerts.add(new AlertItem(tag, it.text(), it.tone(),
                            it.reportUrl() != null && !it.leaseReport() ? it.reportUrl() : "/main?view=city", it.city(), isUrgent));
                }
            }
        }
    }

    private List<HomeBriefingItem> buildTodayBriefings(
            boolean companyOp,
            int memberCount,
            String chatTitle,
            List<QuickApprovalItem> approvals,
            List<AlertItem> realEstateAlerts,
            List<AlertItem> stockAlerts,
            PressInterviewView interview,
            Player p,
            List<ProactiveReportItem> proactiveReports
    ) {
        List<HomeBriefingItem> list = new ArrayList<>();
        if (memberCount > 0 && proactiveReports != null && !proactiveReports.isEmpty()) {
            List<String> distinctSenders = proactiveReports.stream()
                    .map(ProactiveReportItem::secretaryName)
                    .filter(n -> n != null && !n.isBlank())
                    .distinct()
                    .toList();
            String msgLabel = distinctSenders.isEmpty()
                    ? chatTitle + " 새 메시지"
                    : (distinctSenders.size() == 1
                        ? distinctSenders.get(0) + " 새 메시지"
                        : distinctSenders.get(0) + " 외 " + (distinctSenders.size() - 1) + "명 새 메시지");
            list.add(new HomeBriefingItem(msgLabel, "문자", "chat", "", "chat-unread-brief"));
        }
        if (!approvals.isEmpty()) {
            var first = approvals.get(0);
            list.add(new HomeBriefingItem(first.title(), "알림함", "approvals", "company", first.notifyKey()));
        }
        if (!stockAlerts.isEmpty()) {
            var first = stockAlerts.get(0);
            list.add(new HomeBriefingItem(first.title(), "주식", "approvals", "stock", first.notifyKey()));
        }
        boolean hasMarketRefreshInRealEstate = false;
        if (!realEstateAlerts.isEmpty()) {
            var first = realEstateAlerts.get(0);
            list.add(new HomeBriefingItem(first.title(), "부동산", "approvals", "realestate", first.notifyKey()));
            hasMarketRefreshInRealEstate = first.title() != null && first.title().contains("매물 갱신");
        }
        if (companyOp && interview.available()) {
            list.add(new HomeBriefingItem("기자 긴급 인터뷰 질의 도착", "인터뷰", "interview", "", ""));
        }
        if (memberCount > 0 && (proactiveReports == null || proactiveReports.isEmpty())) {
            list.add(new HomeBriefingItem(chatTitle + " 새 메시지", "문자", "chat", "", "chat-unread-brief"));
        }
        if (list.size() < 4 && !hasMarketRefreshInRealEstate) {
            list.add(new HomeBriefingItem("매물 시장 갱신 " + p.ddayText(p.offerRefreshDday()), "캘린더", "calendar", "", ""));
        }
        return list.size() > 4 ? list.subList(0, 4) : list;
    }

    private CalendarView buildCalendarView(
            Player p,
            boolean companyOp,
            boolean hasStaffPayroll,
            CompanySecretaryAdvisorService.Context companyCtx,
            List<Loan> loans,
            List<ImportantSchedule.Item> importantItems
    ) {
        int year = p.getYear();
        int month = p.getMonth();
        int today = p.getDay();
        int daysInMonth = GameCalendar.daysInMonth(month);
        int offerRefreshDday = Math.max(0, p.offerRefreshDday());
        int offerRefreshDayInMonth = today + offerRefreshDday <= daysInMonth ? today + offerRefreshDday : -1;
        int agmDayInMonth = -1;
        if (companyOp && companyCtx != null && companyCtx.agmSchedule() != null && !companyCtx.agmSchedule().heldThisYear()) {
            int agmD = companyCtx.agmSchedule().daysUntilOpen();
            if (agmD >= 0 && today + agmD <= daysInMonth) {
                agmDayInMonth = today + agmD;
            }
        }
        int leadingBlanks = Math.floorMod(GameCalendar.elapsedDay(year, month, 1) - 1, 7);

        List<CalendarDayCell> days = new ArrayList<>(leadingBlanks + daysInMonth);
        for (int b = 0; b < leadingBlanks; b++) {
            days.add(new CalendarDayCell(0, true, false, false, ""));
        }
        boolean hasActiveDilemma = companyOp && companyCtx != null && companyCtx.hasActiveDilemma();
        Integer latestDilemmaMonth = companyOp && companyCtx != null && companyCtx.company() != null
                && dilemmaService != null
                ? dilemmaService.latestOccurredMarketMonth(companyCtx.company()) : null;
        int dilemmaMinMonth = dilemmaService != null ? dilemmaService.minimumMarketMonth() : 2;
        int dilemmaCooldownMonths = dilemmaService != null ? dilemmaService.cooldownMonths() : 3;
        int marketMonthsProcessed = companyCtx != null && companyCtx.company() != null
                ? companyCtx.company().getMarketMonthsProcessed() : 0;
        boolean dilemmaCooldownSatisfied = latestDilemmaMonth == null
                || marketMonthsProcessed - latestDilemmaMonth >= dilemmaCooldownMonths;
        boolean dilemmaCycleOpen = companyOp && companyCtx != null && companyCtx.company() != null
                && marketMonthsProcessed >= dilemmaMinMonth && dilemmaCooldownSatisfied;
        for (int d = 1; d <= daysInMonth; d++) {
            List<String> marks = new ArrayList<>();
            if (d == 1) {
                if (companyOp) {
                    marks.add(p.isEmployed() ? "월급(입금)·월세·기업 월말 정산" : "월세·기업 월말 정산");
                } else {
                    marks.add(p.isEmployed() ? "직장 월급(입금)·월세 정산" : "월세 정산");
                }
            }
            if (companyOp && d == 10) marks.add("기업 월중 현장 소식");
            if (hasStaffPayroll && d == 15) marks.add((companyOp ? "관리직원" : "비서·관리직원") + " 급여(출금)");
            if (d == 20) {
                if (loans != null && !loans.isEmpty()) marks.add("대출 이자 납부");
                if (hasActiveDilemma) marks.add("경영 안건 결재 대기");
                else if (dilemmaCycleOpen) marks.add("기업 월중 경영 안건 예정(3개월 주기)");
            }
            if (d == offerRefreshDayInMonth) marks.add("매물 시장 갱신");
            if (d == agmDayInMonth) marks.add("정기 주주총회");
            days.add(new CalendarDayCell(d, false, d == today, !marks.isEmpty(), String.join(" · ", marks)));
        }

        List<CalendarEventItem> events = new ArrayList<>();
        if (importantItems != null) {
            for (var it : importantItems) {
                String tone = "urgent".equals(it.tone()) ? "danger" : ("soon".equals(it.tone()) ? "warn" : "info");
                events.add(new CalendarEventItem(
                        it.area(),
                        it.title(),
                        it.detail(),
                        it.timing(),
                        tone,
                        it.href() == null || it.href().isBlank() ? "/main?view=city" : it.href(),
                        parseDdaySortKey(it.timing())
                ));
            }
        }
        events.add(new CalendarEventItem(
                "부동산",
                "매물 시장 갱신",
                "새로운 매물 목록이 갱신됩니다.",
                p.ddayText(offerRefreshDday),
                offerRefreshDday <= 2 ? "warn" : "info",
                "/main?view=city",
                offerRefreshDday
        ));
        int daysToNextMonth = (daysInMonth - today) + 1;
        String firstDayTitle = companyOp
                ? (p.isEmployed() ? "월급(입금) · 월세 · 기업 월말 정산" : "월세 · 기업 월말 정산")
                : (p.isEmployed() ? "직장 월급(입금) · 월세 정산" : "다음 월세 정산일");
        String expectedJobSalaryText = moneyText.format(JobWorkService.expectedMonthlySalary(p));
        String firstDayDetail = companyOp
                ? (p.isEmployed()
                        ? "매월 1일 직장 월급(+" + expectedJobSalaryText + ")·임대 수익 입금과 법인 월말 결산이 진행됩니다."
                        : "매월 1일 임대 수익 입금과 법인 월말 결산이 진행됩니다.")
                : (p.isEmployed()
                        ? "매월 1일 직장 월급(+" + expectedJobSalaryText + ")과 보유 건물 월세가 입금됩니다."
                        : "매월 1일 보유 건물 월세가 입금됩니다.");
        events.add(new CalendarEventItem(
                companyOp ? "정산" : "부동산",
                firstDayTitle,
                firstDayDetail,
                "D-" + daysToNextMonth,
                daysToNextMonth <= 3 ? "warn" : "info",
                companyOp ? "/main?view=company" : "/main?view=city",
                daysToNextMonth
        ));
        if (hasStaffPayroll) {
            int daysToPayroll = today <= 15 ? (15 - today) : (daysInMonth - today + 15);
            events.add(new CalendarEventItem(
                    "지출",
                    (companyOp ? "관리직원" : "비서·관리직원") + " 급여일 (출금)",
                    companyOp ? "매월 15일 부동산 관리직원 급여가 출금됩니다. 비서 급여는 1일 기업 정산에서 나갑니다."
                            : "매월 15일 비서·부동산 관리직원 급여가 출금됩니다.",
                    daysToPayroll == 0 ? "오늘" : "D-" + daysToPayroll,
                    daysToPayroll <= 3 ? "warn" : "info",
                    "/main?view=city",
                    daysToPayroll
            ));
        }
        if (loans != null && !loans.isEmpty()) {
            int daysToLoan = today <= 20 ? (20 - today) : (daysInMonth - today + 20);
            events.add(new CalendarEventItem(
                    "정산",
                    "대출 이자 납부일",
                    "보유 대출 " + loans.size() + "건의 월 상환이 진행됩니다.",
                    daysToLoan == 0 ? "오늘" : "D-" + daysToLoan,
                    daysToLoan <= 3 ? "warn" : "info",
                    "/main?view=city",
                    daysToLoan
            ));
        }
        if (hasActiveDilemma) {
            events.add(new CalendarEventItem(
                    "기업",
                    "경영 안건 결재 대기",
                    "현재 결재 가능한 경영 딜레마 안건이 대기 중입니다.",
                    "결재 가능",
                    "danger",
                    "/main?view=company",
                    0
            ));
        } else if (dilemmaCycleOpen) {
            int daysToDilemma = today <= 20 ? (20 - today) : (daysInMonth - today + 20);
            events.add(new CalendarEventItem(
                    "기업",
                    "경영 안건 검토 예정일",
                    "최초 2개월차부터 3개월 주기(월초·20일 점검) · 진행 중 안건이 없을 때만 신규 발행됩니다.",
                    daysToDilemma == 0 ? "오늘" : "D-" + daysToDilemma,
                    daysToDilemma <= 3 ? "warn" : "info",
                    "/main?view=company",
                    daysToDilemma
            ));
        }
        if (companyOp && companyCtx != null && companyCtx.agmSchedule() != null) {
            var agm = companyCtx.agmSchedule();
            int agmSort = agm.heldThisYear() ? 999 : (agm.windowOpen() ? 0 : Math.max(0, agm.daysUntilOpen()));
            events.add(new CalendarEventItem(
                    "기업",
                    "제" + agm.fiscalYear() + "기 정기 주주총회",
                    agm.heldThisYear() ? "올해 주주총회를 완료했습니다." : "설립 기념일 기준 정기 주주총회 일정입니다.",
                    agm.scheduleLabel(),
                    agm.windowOpen() ? "good" : "info",
                    "/main?view=company",
                    agmSort
            ));
        }
        events.sort(java.util.Comparator.comparingInt(CalendarEventItem::sortDays));
        return new CalendarView(year + "년 " + month + "월", today, days, events);
    }

    private int parseDdaySortKey(String timing) {
        if (timing == null || timing.isBlank()) return 500;
        if (timing.contains("오늘") || timing.contains("미상환") || timing.contains("개회") || timing.contains("긴급") || timing.contains("발생")) {
            return 0;
        }
        int idx = timing.indexOf("D-");
        if (idx >= 0) {
            StringBuilder digits = new StringBuilder();
            for (int i = idx + 2; i < timing.length(); i++) {
                char ch = timing.charAt(i);
                if (Character.isDigit(ch)) digits.append(ch);
                else break;
            }
            if (!digits.isEmpty()) {
                try { return Integer.parseInt(digits.toString()); } catch (NumberFormatException ignored) {}
            }
        }
        return 500;
    }

    private List<WalletItem> buildWalletItems(
            Player p,
            List<OwnedBuilding> buildings,
            long totalMonthlyRent,
            long personalNetWorth,
            long stockAssets,
            long pendingSubscriptionAssets,
            PlayerCompany company,
            boolean stockUnlocked,
            boolean companyUnlocked,
            PersonalCreditService.CreditSnapshot personalCredit
    ) {
        List<WalletItem> list = new ArrayList<>();
        list.add(new WalletItem("개인 순자산", moneyText.format(personalNetWorth),
                "현금 + 부동산 + 증권 - 대출·보증금" + (company != null ? " (법인 별도)" : ""), "/main?view=city"));
        list.add(new WalletItem("개인 현금", moneyText.format(p.getCash()),
                "현재 도시: " + p.getCurrentCity() + " · 보유 건물 " + buildings.size() + "채", "/main?view=city"));
        list.add(new WalletItem("월세 합계", moneyText.format(totalMonthlyRent),
                "운영비 차감 전 기준 · 부동산 화면 이동", "/main?view=city"));
        if (personalCredit != null) {
            list.add(new WalletItem("개인 신용등급", personalCredit.grade().name() + " · " + personalCredit.grade().rateText(),
                    "담보 LTV " + personalCredit.grade().getLtvPercent() + "% · 현재 LTV "
                            + String.format(java.util.Locale.ROOT, "%.1f%%", personalCredit.ltvPercent()),
                    "/main?view=city#loan-panel"));
            list.add(new WalletItem("추가 담보대출 가능액", moneyText.format(personalCredit.availableTotalLimit()),
                    "총 한도 " + moneyText.format(personalCredit.totalLimit())
                            + (personalCredit.refinancableLoanCount() > 0
                                ? " · 갈아타기 " + personalCredit.refinancableLoanCount() + "건 가능"
                                : " · 은행 탭에서 관리"),
                    "/main?view=city#loan-panel"));
        }
        if (stockUnlocked) {
            list.add(new WalletItem("증권 예수금", moneyText.format(p.getSecuritiesCash()),
                    "주식시장 시세·보유종목 바로가기", "/main?view=stocks"));
            list.add(new WalletItem("보유 주식 평가액", moneyText.format(stockAssets),
                    "보유 종목 시가 합계 · 개인 순자산 포함", "/main?view=stocks"));
            if (pendingSubscriptionAssets > 0) {
                list.add(new WalletItem("공모주 청약 대기금", moneyText.format(pendingSubscriptionAssets),
                        "상장·배정 전 청약 예약금 · 개인 순자산 포함", "/main?view=stocks"));
            }
        }
        if (companyUnlocked && company != null) {
            list.add(new WalletItem("법인 현금 (" + company.getCompanyName() + ")",
                    moneyText.format(company.getCorporateCash()),
                    "유료 이용자 " + String.format("%,d명", company.getPaidUsers()) + " · 개인 순자산 별도",
                    "/main?view=company"));
        }
        return list;
    }

    private String buildCreditSummaryText(PersonalCreditService.CreditSnapshot credit) {
        if (credit == null) {
            return "";
        }
        String base = "개인 신용 " + credit.grade().name() + "(" + credit.grade().rateText()
                + ", 추가한도 " + moneyText.format(credit.availableTotalLimit()) + ")";
        if (credit.refinancableLoanCount() > 0 && credit.refinancableMonthlySavings() > 0L) {
            base += " · 일괄 갈아타기 " + credit.refinancableLoanCount() + "건(월 -"
                    + moneyText.format(credit.refinancableMonthlySavings()) + ")";
        }
        return base;
    }

    private List<ProactiveReportItem> buildProactiveReports(
            Player p,
            boolean companyOp,
            CompanySecretaryAdvisorService.Context companyCtx,
            CompanyHeadquartersService.PhoneHqSnapshot hqSnap,
            List<OwnedBuilding> buildings,
            List<Loan> loans,
            PersonalCreditService.CreditSnapshot credit,
            List<OwnedSecretary> hired,
            boolean chiefJoined,
            Map<String, String> roleBySecKey,
            Map<String, String> nm
    ) {
        if (hired == null || hired.isEmpty()) {
            return List.of();
        }
        java.util.Set<Long> mortgageBuildingIds = new java.util.HashSet<>();
        if (loans != null) {
            for (Loan loan : loans) {
                if (loan.getBuilding() != null && loan.getBuilding().getId() != null) {
                    mortgageBuildingIds.add(loan.getBuilding().getId());
                }
            }
        }
        List<ProactiveReportItem> items = new ArrayList<>();
        String honorific = companyOp ? "대표님" : "사장님";
        OwnedSecretary leadSec = hired.get(0);
        String leadKey = leadSec.getSecretaryKey();
        String leadName = nm.getOrDefault(leadKey, leadKey);
        String leadRole = roleBySecKey.getOrDefault(leadKey, "전담비서");

        // 1) 신용등급 상승 톡 -> 실제 비서 1:1 DM 연동
        if (p.getPendingCreditGradeNotice() != null && !p.getPendingCreditGradeNotice().isBlank()) {
            items.add(new ProactiveReportItem(
                    "credit-up|" + p.getHighestNotifiedCreditGrade() + "|" + p.getPendingCreditGradeNotice().hashCode(),
                    leadKey, leadName, leadRole,
                    p.getPendingCreditGradeNotice(),
                    "은행 이동 →", "href", "/main?view=city#loan-panel", p.getCurrentCity()
            ));
        }

        // 2) 특화사업 보너스 톡 -> 실제 비서 1:1 DM 연동
        if (p.getPendingSpecializedEventNotice() != null && !p.getPendingSpecializedEventNotice().isBlank()) {
            items.add(new ProactiveReportItem(
                    "spec-bonus|" + p.getLastSpecializedEventMonth() + "|" + p.getPendingSpecializedEventNotice().hashCode(),
                    leadKey, leadName, leadRole,
                    p.getPendingSpecializedEventNotice(),
                    "내 건물 확인 →", "app", "realestate", p.getCurrentCity()
            ));
        }

        // 2-1) 큰손 인터뷰 연락 및 완료 기사 -> 주식 화면으로 이동 버튼만 제공(답변은 주식 화면에서만)
        if (bigInvestorInterviewService != null) {
            for (BigInvestorInterviewService.PhoneItem ivItem : bigInvestorInterviewService.phoneItems(p)) {
                items.add(new ProactiveReportItem(
                        ivItem.key(), leadKey, leadName, leadRole,
                        ivItem.message(),
                        ivItem.actionLabel(), "href", ivItem.targetUrl(), p.getCurrentCity()
                ));
            }
        }

        // 3) 능동 보고 A — 부동산 시너지 직전(1/2채 보유 + 실제 전환 가능한 일반 건물 및 가용 업종 존재 도시)
        if (buildings != null && !buildings.isEmpty()) {
            Map<com.game.buildingstory.domain.SpecializedBusinessType, Integer> globalTypeCounts =
                    new java.util.EnumMap<>(com.game.buildingstory.domain.SpecializedBusinessType.class);
            Map<String, List<OwnedBuilding>> byCity = new java.util.LinkedHashMap<>();
            for (OwnedBuilding b : buildings) {
                byCity.computeIfAbsent(b.getCity(), k -> new ArrayList<>()).add(b);
                if (b.isSpecializedBusiness()) {
                    globalTypeCounts.merge(b.specializedBusiness(), 1, Integer::sum);
                }
            }
            for (var entry : byCity.entrySet()) {
                String city = entry.getKey();
                List<OwnedBuilding> list = entry.getValue();
                long specCnt = list.stream().filter(OwnedBuilding::isSpecializedBusiness).count();
                if (specCnt != 1L) continue;
                var existingCityType = list.stream()
                        .filter(OwnedBuilding::isSpecializedBusiness)
                        .map(OwnedBuilding::specializedBusiness)
                        .findFirst().orElse(null);
                boolean hasAvailableType = false;
                for (var st : com.game.buildingstory.domain.SpecializedBusinessType.values()) {
                    if (st != existingCityType
                            && globalTypeCounts.getOrDefault(st, 0) < com.game.buildingstory.domain.SpecializedBusinessType.MAX_GLOBAL_PER_TYPE) {
                        hasAvailableType = true;
                        break;
                    }
                }
                OwnedBuilding candidate = list.stream()
                        .filter(b -> !b.isSpecializedBusiness()
                                && (b.getId() == null || !mortgageBuildingIds.contains(b.getId()))
                                && !b.isProtectedTenant()
                                && !b.isSecretaryResident()
                                && !isAwaitingChief(b, buildings, chiefJoined)
                                && !b.hasActiveSpecialLease()
                                && !b.hasSpecialLeaseOffer(p.getElapsedDays())
                                && !b.isReconstructionActive())
                        .findFirst().orElse(null);
                if (hasAvailableType && candidate != null) {
                    long cityGrossBase = list.stream()
                            .mapToLong(b -> b.isSpecializedBusiness()
                                    ? b.specializedBusiness().applyRentMultiplier(b.getMonthlyRent())
                                    : b.getMonthlyRent())
                            .sum();
                    long synergyNetGain = Math.max(1L, Math.round(cityGrossBase * 0.10 * 0.90));
                    OwnedSecretary citySec = hired.stream()
                            .filter(s -> city.equals(s.getAssignedCity()))
                            .findFirst().orElse(leadSec);
                    String cKey = citySec.getSecretaryKey();
                    items.add(new ProactiveReportItem(
                            "proactive-synergy|" + city + "|" + candidate.getId(),
                            cKey, nm.getOrDefault(cKey, cKey), roleBySecKey.getOrDefault(cKey, city + " 담당"),
                            honorific + ", " + city + "에 특화사업 1채만 더 전환하시면 상권 시너지(+10%)가 발동해 이 도시 예상 월 순수익이 약 +"
                                    + moneyText.format(synergyNetGain) + " 이상 늘어납니다!",
                            city + " 건물 확인 →", "city", city, city
                    ));
                    break;
                }
            }
        }

        // 4) 능동 보고 B — 자산관리: 일괄 우대금리 갈아타기 절감 기회 (재무 담당 secretary-5 우선)
        if (credit != null && credit.refinancableLoanCount() > 0 && credit.refinancableMonthlySavings() > 0L) {
            OwnedSecretary finSec = hired.stream()
                    .filter(s -> "secretary-5".equals(s.getSecretaryKey()))
                    .findFirst()
                    .or(() -> hired.stream().filter(s -> "secretary-6".equals(s.getSecretaryKey())).findFirst())
                    .orElse(leadSec);
            String fKey = finSec.getSecretaryKey();
            items.add(new ProactiveReportItem(
                    "proactive-refi|" + credit.grade().name() + "|" + credit.refinancableLoanCount() + "|" + credit.refinancableMonthlySavings(),
                    fKey, nm.getOrDefault(fKey, fKey), roleBySecKey.getOrDefault(fKey, "전략재무"),
                    honorific + ", 개인 신용등급(" + credit.grade().name() + " · " + credit.grade().rateText()
                            + ")으로 기존 대출 " + credit.refinancableLoanCount() + "건을 일괄 갈아타기하시면 월 이자 "
                            + moneyText.format(credit.refinancableMonthlySavings()) + "을 아낄 수 있어요!",
                    "은행 이동 →", "href", "/main?view=city#loan-panel", p.getCurrentCity()
            ));
        }

        // 5) 능동 보고 C — 기업: 서비스운영팀 처리한도 병목 (서비스운영 담당 secretary-1 우선)
        if (companyOp && companyCtx != null && companyCtx.operationsBottlenecked()) {
            OwnedSecretary opsSec = hired.stream()
                    .filter(s -> "secretary-1".equals(s.getSecretaryKey()))
                    .findFirst()
                    .or(() -> hired.stream().filter(s -> "secretary-6".equals(s.getSecretaryKey())).findFirst())
                    .orElse(leadSec);
            String oKey = opsSec.getSecretaryKey();
            items.add(new ProactiveReportItem(
                    "proactive-ops-bottleneck|" + companyCtx.company().getMarketMonthsProcessed(),
                    oKey, nm.getOrDefault(oKey, oKey), roleBySecKey.getOrDefault(oKey, "서비스운영"),
                    "대표님, 현재 서비스운영팀의 처리한도가 병목입니다. 클라우드를 증설해도 당장 처리 가능한 용량은 늘어나지 않으니 운영팀 증원이나 조직 자동화를 먼저 검토해 주세요.",
                    "운영팀 확인 →", "companyNav", "operations", null
            ));
        }
        // 5-2) 능동 보고 D — 사옥 고유 이벤트 도착 -> 비서 1:1 톡 + 사옥 탭 딥링크
        if (companyOp && companyCtx != null && hqSnap != null) {
            var hqEv = hqSnap.activeEvent();
            if (hqEv != null) {
                OwnedSecretary evSec = hired.stream()
                        .filter(s -> hqEv.secretaryKey().equals(s.getSecretaryKey()))
                        .findFirst().orElse(leadSec);
                String eKey = evSec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "hq-event|" + hqEv.code() + "|" + hqEv.eventId(),
                        eKey, nm.getOrDefault(eKey, eKey), roleBySecKey.getOrDefault(eKey, "비서실"),
                        hqEv.dmPreview(),
                        "사옥 이벤트 확인 →", "href", "/main?view=headquarters", null
                ));
            }
            var rivalAlert = hqSnap.rivalAlert();
            if (rivalAlert != null) {
                OwnedSecretary rSec = hired.stream()
                        .filter(s -> "secretary-6".equals(s.getSecretaryKey()))
                        .findFirst().orElse(leadSec);
                String rKey = rSec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "hq-rival|" + rivalAlert.month() + "|" + rivalAlert.text().hashCode(),
                        rKey, nm.getOrDefault(rKey, rKey), roleBySecKey.getOrDefault(rKey, "총괄비서"),
                        rivalAlert.text(),
                        "글로벌 경쟁 현황 →", "href", "/main?view=headquarters", null
                ));
            }
        }

        // 6) 제2막(서울 4호 구매 후 D-180 ~ D-0) 비서 1:1 창업 준비 문자
        if (!companyOp && !p.isCompanyContentUnlocked() && p.hasCompanyUnlockSchedule()) {
            int daysLeft = p.companyUnlockDaysLeft();
            int readySecs = (int) hired.stream().filter(s -> s.getProficiency() >= 30 && s.getAffinity() >= 30).count();
            boolean seoul4DataCenter = buildings != null && buildings.stream().anyMatch(b ->
                    "서울".equals(b.getCity()) && Integer.valueOf(4).equals(b.getBuildingSlot())
                            && b.specializedBusiness() == com.game.buildingstory.domain.SpecializedBusinessType.DATA_CENTER);
            if (daysLeft <= 180 && daysLeft > 150) {
                OwnedSecretary sec = hired.stream().filter(s -> "secretary-6".equals(s.getSecretaryKey())).findFirst().orElse(leadSec);
                String k = sec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "story-d180|" + p.getId(), k, nm.getOrDefault(k, k), roleBySecKey.getOrDefault(k, "전담비서"),
                        "사장님, 여의도 4호 확보 축하드립니다!" + (seoul4DataCenter ? " 데이터센터 인프라까지 갖춰져 연구팀이 더 들떠 있어요." : "")
                                + " 앞으로 180일간 창업 준비 로드맵을 함께 챙겨드릴게요. 폰 [회사] 앱에서 준비 현황을 보실 수 있어요!",
                        "창업 준비 보드 →", "app", "company", "서울"
                ));
            } else if (daysLeft <= 150 && daysLeft > 120) {
                OwnedSecretary sec = hired.stream().filter(s -> "secretary-1".equals(s.getSecretaryKey())).findFirst().orElse(leadSec);
                String k = sec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "story-d150|" + p.getId(), k, nm.getOrDefault(k, k), roleBySecKey.getOrDefault(k, "전담비서"),
                        "사장님, AI 연구팀이 밤새 프로토타입을 돌리느라 건물 냉방비가 꽤 나오네요. 그래도 운영 안정성은 제가 꽉 잡고 있으니 걱정 마세요!",
                        "창업 준비 보드 →", "app", "company", "서울"
                ));
            } else if (daysLeft <= 120 && daysLeft > 60) {
                OwnedSecretary sec = hired.stream().filter(s -> "secretary-2".equals(s.getSecretaryKey())).findFirst().orElse(leadSec);
                String k = sec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "story-d120|" + p.getId(), k, nm.getOrDefault(k, k), roleBySecKey.getOrDefault(k, "전담비서"),
                        "사장님, 연구팀의 첫 AI 모델 구조가 잡혀가고 있어요! 출범 전까지 저도 AI개발 총괄을 맡을 수 있게 교육(숙련·호감 30)을 미리 챙겨주시면 든든할 것 같아요.",
                        "창업 준비 보드 →", "app", "company", "서울"
                ));
            } else if (daysLeft <= 60 && daysLeft > 30) {
                OwnedSecretary sec = hired.stream().filter(s -> "secretary-5".equals(s.getSecretaryKey()) || "secretary-3".equals(s.getSecretaryKey())).findFirst().orElse(leadSec);
                String k = sec.getSecretaryKey();
                items.add(new ProactiveReportItem(
                        "story-d60|" + p.getId(), k, nm.getOrDefault(k, k), roleBySecKey.getOrDefault(k, "전담비서"),
                        "사장님, 설립 제안까지 두 달 남았어요. 초기 출자금(본사 사옥 포함 최소 1,500억 · 권장 8,000억)과 시장 진입 준비를 차근차근 점검해 두시면 좋겠습니다!",
                        "내 지갑 확인 →", "app", "wallet", "서울"
                ));
            } else if (daysLeft <= 30 && daysLeft >= 0) {
                OwnedSecretary sec = hired.stream().filter(s -> "secretary-6".equals(s.getSecretaryKey())).findFirst().orElse(leadSec);
                String k = sec.getSecretaryKey();
                int readyStrict = (int) hired.stream()
                        .filter(s -> s.getProficiency() >= 30 && s.getAffinity() >= 30 && s.getUnpaidSalaryMonths() == 0)
                        .count();
                String remind = readyStrict < 6
                        ? "현재 비서 30/30(급여 정상) 달성 " + readyStrict + "/6명입니다. 비서 교육·선물과 6개 도시 관리직원을 미리 채워두세요!"
                        : "비서 6명(30/30) 준비가 완벽합니다! 6개 도시 관리직원까지 확인하시면 곧바로 AI 기업을 설립할 수 있습니다.";
                String dLabel = daysLeft > 0 ? "D-" + daysLeft + " 최종 점검입니다. " : "설립 제안이 곧 도착합니다. ";
                items.add(new ProactiveReportItem(
                        "story-d30|" + p.getId(), k, nm.getOrDefault(k, k), roleBySecKey.getOrDefault(k, "전담비서"),
                        "사장님, AI 기업 설립 " + dLabel + remind,
                        "창업 준비 보드 →", "app", "company", "서울"
                ));
            }
        }
        return items;
    }

    private String buildUrgentReportText(
            Player p,
            boolean companyOp,
            CompanySecretaryAdvisorService.Context ctx,
            CompanyHeadquartersService.PhoneHqSnapshot hqSnap,
            List<QuickApprovalItem> approvals,
            long vacantCount,
            long repairCount,
            int reCount,
            int stCount,
            PersonalCreditService.CreditSnapshot credit
    ) {
        List<String> parts = new ArrayList<>();
        if (companyOp && approvals != null) {
            List<QuickApprovalItem> urgentApprovals = approvals.stream().filter(QuickApprovalItem::urgent).toList();
            if (!urgentApprovals.isEmpty()) {
                parts.add("기업 긴급 결재 " + urgentApprovals.size() + "건(" + urgentApprovals.get(0).title() + ")");
            }
        }
        if (companyOp && hqSnap != null && hqSnap.activeEvent() != null) {
            parts.add("사옥 이벤트 대기(" + hqSnap.activeEvent().title() + ")");
        }
        if (companyOp && ctx != null) {
            if (ctx.operationsBottlenecked()) {
                parts.add("서비스운영팀 처리한도 병목(가동률 " + Math.round(ctx.cloudUtilizationPercent()) + "%)");
            } else if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) {
                parts.add("클라우드 가동률 " + Math.round(ctx.cloudUtilizationPercent()) + "% · 한도 임박" + (ctx.bothBottlenecked() ? "(운영팀도 부족)" : ""));
            }
        }
        if (repairCount > 0) parts.add("수리 요청 " + repairCount + "건");
        if (vacantCount > 0) parts.add("공실 건물 " + vacantCount + "채");
        if (credit != null && credit.refinancableLoanCount() > 0 && credit.refinancableMonthlySavings() > 0L) {
            parts.add("우대금리 갈아타기 " + credit.refinancableLoanCount() + "건(월 -" + moneyText.format(credit.refinancableMonthlySavings()) + ")");
        }
        if (!companyOp && p != null && !p.isCompanyContentUnlocked() && p.hasCompanyUnlockSchedule() && p.companyUnlockDaysLeft() <= 30) {
            parts.add("AI 기업 설립 준비 D-" + Math.max(0, p.companyUnlockDaysLeft()));
        }
        if (stCount > 0 && parts.size() < 4) parts.add("주식 속보 " + stCount + "건");
        if (reCount > 0 && parts.size() < 3) parts.add("부동산 소식 " + reCount + "건");
        if (parts.isEmpty()) {
            return companyOp
                    ? "현재 특별히 급한 경고는 없습니다! 부동산·주식·기업·사옥 모두 안정적으로 순항 중이에요 👍"
                    : "현재 특별히 급한 경고는 없습니다! 보유 부동산과 투자 현황 모두 안정적으로 순항 중이에요 👍";
        }
        String honorific = companyOp ? "대표님" : "사장님";
        return honorific + ", 지금 가장 먼저 챙기실 항목입니다 👉 " + String.join(" · ", parts) + ". 알림함·사옥 탭에서 바로 이동하실 수 있어요!";
    }

    private String buildAssetSummaryText(
            Player p,
            int buildingCount,
            long totalMonthlyRent,
            long personalNetWorth,
            long stockAssets,
            long pendingSubscriptionAssets,
            PlayerCompany company
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("오늘 기준 브리핑입니다! 개인 순자산 ").append(moneyText.format(personalNetWorth))
                .append(", 개인 현금 ").append(moneyText.format(p.getCash()))
                .append(", 보유 건물 ").append(buildingCount).append("채(월세 ").append(moneyText.format(totalMonthlyRent)).append(")");
        if (p.getSecuritiesCash() > 0 || stockAssets > 0 || pendingSubscriptionAssets > 0) {
            sb.append(", 증권(예수금 ").append(moneyText.format(p.getSecuritiesCash()))
                    .append(" · 보유 주식 ").append(moneyText.format(stockAssets));
            if (pendingSubscriptionAssets > 0) {
                sb.append(" · 공모주 청약 대기금 ").append(moneyText.format(pendingSubscriptionAssets));
            }
            sb.append(")");
        }
        if (company != null) {
            sb.append(", 법인 현금(별도) ").append(moneyText.format(company.getCorporateCash()));
        }
        sb.append("입니다 📊");
        return sb.toString();
    }

    private ChatMessage msg(
            String secKey,
            String role,
            String text,
            String time,
            Map<String, String> avatars,
            Map<String, String> names
    ) {
        String name = names.getOrDefault(secKey, role);
        String avatar = avatars.getOrDefault(secKey, "/images/secretaries/" + secKey + ".png");
        return new ChatMessage(secKey, name, role, avatar, text, time, List.of());
    }

    /** 비어 있는 서울 4호 가운데 먼저 산 곳은 총괄비서의 사택이다. 합류하기 전에는 비어 있어도 공실이 아니다. */
    private static boolean isAwaitingChief(OwnedBuilding building, List<OwnedBuilding> buildings, boolean chiefJoined) {
        return !chiefJoined
                && buildings.stream()
                        .filter(each -> "서울".equals(each.getCity()) && Integer.valueOf(4).equals(each.getBuildingSlot()))
                        .filter(SecretaryRecruitService::canMoveIn)
                        .findFirst().filter(residence -> residence == building).isPresent();
    }

    private String secRoleLabel(String secKey, OwnedSecretary owned) {
        if (owned != null && owned.getAssignedCity() != null && !owned.getAssignedCity().isBlank()) {
            return owned.getAssignedCity() + " 담당";
        }
        return "기업 합류 대기";
    }

    private String citySpotName(String city) {
        return switch (city) {
            case "청주" -> "청주 테크노폴리스·충북대 상권";
            case "세종" -> "세종 정부청사·나성동 중심상권";
            case "대전" -> "대전 둔산동·대덕연구단지";
            case "부산" -> "부산 센텀시티·해운대·서면 상권";
            case "인천" -> "인천 송도국제도시·청라지구";
            case "서울" -> "서울 강남 테헤란로·여의도 핵심지";
            default -> city + " 역세권 핵심 상권";
        };
    }

    private String cityFlavorHighlight(String city) {
        return switch (city) {
            case "청주" -> "초기 수익률이 탄탄하고 공실 방어가 잘 되는 알짜 상권이라 현금흐름 쌓기 딱 좋아요";
            case "세종" -> "공무원·공공기관 임차 수요가 꾸준해서 장기 임대 안정성이 전국 최고 수준이에요";
            case "대전" -> "연구단지·교통 허브 배후 수요 덕분에 오피스와 상가 문의가 끊이지 않고 있습니다";
            case "부산" -> "관광·해운·상업 수요가 함께 몰려서 성수기 상가 프리미엄이 확실히 붙고 있어요";
            case "인천" -> "송도·공항 물류 배후 확장이 빨라서 시세 반등 탄력이 꽤 좋아 보입니다";
            case "서울" -> "임대료 단가와 자산 가치 방어력이 압도적이라 랜드마크 매물 하나가 판도를 바꿉니다";
            default -> "역세권 유동인구가 꾸준히 늘고 있어서 급매물 잡으면 수익률이 잘 나올 것 같아요";
        };
    }

    /** 기업 개방 전: 현재 보유/배치된 비서들이 자기 담당 도시 기준으로 소식을 전하는 부동산·투자 단체방 */
    private List<ChatThread> buildPreCompanyChatThreads(
            UniversalInput in,
            List<OwnedSecretary> hired,
            Map<String, String> av,
            Map<String, String> nm,
            int seed
    ) {
        if (hired.isEmpty()) {
            return List.of();
        }

        List<ChatThread> pool = new ArrayList<>();
        Player p = in.player();
        List<OwnedSecretary> assigned = hired.stream()
                .filter(os -> os.getAssignedCity() != null && !os.getAssignedCity().isBlank())
                .filter(os -> in.allOwnedBuildings().stream().anyMatch(b -> os.getAssignedCity().equals(b.getCity())))
                .toList();

        // 1) 배치된 도시별 실시간 건물 상태(공실/수리/특별임대) 보고 — 반드시 해당 도시 담당 비서가 보고
        for (OwnedSecretary sec : assigned) {
            String city = sec.getAssignedCity();
            String key = sec.getSecretaryKey();
            String role = city + " 담당";
            List<OwnedBuilding> cityBuildings = in.allOwnedBuildings().stream()
                    .filter(b -> city.equals(b.getCity()))
                    .toList();
            long cityVacant = cityBuildings.stream().filter(b -> !b.isOccupied() && !b.isSpecializedBusiness()).count();
            long cityRepair = cityBuildings.stream().filter(OwnedBuilding::isRepairRequested).count();
            boolean citySpecialLease = cityBuildings.stream().anyMatch(b -> b.hasSpecialLeaseOffer(p.getElapsedDays()));

            if (cityVacant > 0 || cityRepair > 0) {
                List<ChatMessage> ms = new ArrayList<>();
                ms.add(msg(key, role,
                        "사장님, 제가 맡고 있는 " + city + " 현장에 공실 " + cityVacant + "채 · 수리 요청 " + cityRepair + "건 확인됐습니다! 방치하면 월세 손실이 커져요 🏢",
                        "방금", av, nm));
                OwnedSecretary peer = assigned.stream().filter(o -> !o.getSecretaryKey().equals(key)).findFirst().orElse(null);
                if (peer != null) {
                    ms.add(msg(peer.getSecretaryKey(), peer.getAssignedCity() + " 담당",
                            city + " 쪽 바쁘시겠네요! 저는 " + peer.getAssignedCity() + " 건물들 먼저 점검해 둘 테니 사장님께서 " + city + "부터 챙겨주세요 🙌",
                            "방금", av, nm));
                }
                pool.add(new ChatThread("🏢 " + city + " 공실 · 수리 긴급 보고", ms));
            }
            if (citySpecialLease) {
                List<ChatMessage> ms = new ArrayList<>();
                ms.add(msg(key, role,
                        "사장님!! " + city + " 담당 건물에 우량 임차인 특별 임대 제안서가 날아왔어요 ✉️ 조건 꽤 괜찮아 보입니다!",
                        "방금", av, nm));
                ms.add(msg(key, role,
                        city + " 화면이나 알림함 [부동산] 탭에서 제안서 바로 열어보시고 협상해 보세요!",
                        "방금", av, nm));
                pool.add(new ChatThread("✉️ " + city + " 특별 임대 제안 도착", ms));
            }
        }

        // 3) 각 배치 도시별 전담 비서의 생생한 현장 리포트 (도시마다 2종씩 생성)
        List<ChatThread> rich = new ArrayList<>();
        for (int idx = 0; idx < assigned.size(); idx++) {
            OwnedSecretary sec = assigned.get(idx);
            String city = sec.getAssignedCity();
            String key = sec.getSecretaryKey();
            String role = city + " 담당";
            String spot = citySpotName(city);
            String flavor = cityFlavorHighlight(city);
            long ownedInCity = in.allOwnedBuildings().stream().filter(b -> city.equals(b.getCity())).count();

            OwnedSecretary peer = assigned.size() > 1 ? assigned.get((idx + 1) % assigned.size()) : null;

            // 도시 현장 시세/임장 브리핑
            if (peer != null) {
                String peerCity = peer.getAssignedCity();
                rich.add(new ChatThread("🏙️ " + city + " 현장 임장 리포트", List.of(
                        msg(key, role, "방금 " + spot + " 한 바퀴 돌고 왔습니다! " + flavor + " 🏙️", "09:20", av, nm),
                        msg(peer.getSecretaryKey(), peerCity + " 담당",
                                "오 " + city + " 분위기 좋네요! 저희 " + peerCity + " 쪽도 매물 호가 체크 중인데 급매 뜨면 바로 올릴게요 🔥", "09:22", av, nm),
                        msg(key, role, "사장님, " + city + " 쪽 현재 보유 건물 " + ownedInCity + "채 관리 중이에요. 추가 매물이나 리모델링 타이밍도 계속 보고드릴게요 👍", "09:24", av, nm)
                )));
            } else {
                rich.add(new ChatThread("🏙️ " + city + " 현장 임장 리포트", List.of(
                        msg(key, role, "사장님, 방금 " + spot + " 임장 돌고 왔습니다! " + flavor + " 🏙️", "09:20", av, nm),
                        msg(key, role, city + "에 보유하신 건물 " + ownedInCity + "채 시세·임차 동향 꼼꼼히 챙겨두고 있어요. 다른 도시에서도 함께할 사람을 만나시면 전국 비교도 같이 해드릴 수 있어요 😊", "09:22", av, nm)
                )));
            }

            // 도시별 상권·임차인·재개발/경매 수다
            if (peer != null) {
                String peerCity = peer.getAssignedCity();
                rich.add(new ChatThread("🔨 " + city + " 경매 · 상권 동향", List.of(
                        msg(key, role, city + " 법원 경매장 분위기 보고 왔는데, 요즘 " + spot + " 인근 물건은 경쟁이 꽤 치열하더라고요 😮", "11:05", av, nm),
                        msg(peer.getSecretaryKey(), peerCity + " 담당",
                                peerCity + " 쪽도 마찬가지예요! 그래도 사장님 눈썰미가 좋으셔서 시세보다 싸게 낙찰받으실 때가 많죠 ✨", "11:07", av, nm),
                        msg(key, role, city + "에 괜찮은 경매나 재개발 호재 뜨면 알림함 [부동산] 탭으로 가장 먼저 띄워드리겠습니다 🏗️", "11:09", av, nm)
                )));
            } else {
                rich.add(new ChatThread("🔨 " + city + " 경매 · 재개발 동향", List.of(
                        msg(key, role, "사장님, " + city + " 인근 경매 매물과 재개발 추진 소식 계속 모니터링 중입니다 🔨", "11:05", av, nm),
                        msg(key, role, "시세 대비 저평가 매물이나 호재가 뜨면 알림함 [부동산] 탭에서 바로 확인하실 수 있어요 🏗️", "11:07", av, nm)
                )));
            }
        }

        // 4) 복수 도시 비서 간 전국 시세 티키타카 (2명 이상 배치 시)
        if (assigned.size() >= 2) {
            OwnedSecretary a0 = assigned.get(0);
            OwnedSecretary a1 = assigned.get(1);
            OwnedSecretary a2 = assigned.size() >= 3 ? assigned.get(2) : a0;
            String c0 = a0.getAssignedCity(), c1 = a1.getAssignedCity(), c2 = a2.getAssignedCity();

            rich.add(new ChatThread("🗺️ " + c0 + " vs " + c1 + " 월세 수익 토크", List.of(
                    msg(a0.getSecretaryKey(), c0 + " 담당", c0 + " 이번 달 임차인 문의가 꽤 많았어요! 월세 조정 살짝 올려볼까 고민 중입니다 👀", "10:30", av, nm),
                    msg(a1.getSecretaryKey(), c1 + " 담당", "오 부럽네요! " + c1 + "은 대출 이자 대비 순수익 방어에 집중하고 있어요. 사장님 자산 커지는 속도가 장난 아니네요 🔥", "10:32", av, nm),
                    msg(a2.getSecretaryKey(), c2 + " 담당", "저는 " + c2 + " 현장 지키면서 다음 투자처 리스트 추려둘게요. 사장님 파이팅입니다! 💪", "10:34", av, nm)
            )));

            rich.add(new ChatThread("☕ 전국 비서실 티타임", List.of(
                    msg(a0.getSecretaryKey(), c0 + " 담당", c0 + " 임장 마치고 카페에서 잠깐 숨 돌리는 중이에요 ☕ 다들 현장 어떠세요?", "13:15", av, nm),
                    msg(a1.getSecretaryKey(), c1 + " 담당", c1 + "도 오늘 날씨 좋아서 임장하기 딱이네요! 사장님 건물 월세 들어오는 날이 제일 뿌듯해요 ㅎㅎ", "13:17", av, nm),
                    msg(a2.getSecretaryKey(), c2 + " 담당", "이 속도면 사장님 조만간 전국구 건물주 넘어 대기업 회장님 되시겠는데요? 미리 줄 서 있겠습니다 🙇", "13:19", av, nm)
            )));
        }

        // 4-2) 상황별 부동산 스레드 (특화 운영사업 보유 / 서울 AI 창업 준비)
        long specTotal = in.allOwnedBuildings().stream().filter(OwnedBuilding::isSpecializedBusiness).count();
        OwnedSecretary firstHired = !assigned.isEmpty() ? assigned.get(0) : hired.get(0);
        OwnedSecretary secondHired = assigned.size() > 1 ? assigned.get(1) : (hired.size() > 1 ? hired.get(1) : null);
        if (specTotal > 0) {
            String fKey = firstHired.getSecretaryKey(), fRole = secRoleLabel(fKey, firstHired);
            rich.add(new ChatThread("✨ 특화 운영사업 현장 후기", secondHired != null
                    ? List.of(
                            msg(fKey, fRole, "사장님, 특화 운영사업 " + specTotal + "채가 공실 걱정 없이 매달 안정적으로 수익을 뽑아주고 있어요! ✨", "12:15", av, nm),
                            msg(secondHired.getSecretaryKey(), secRoleLabel(secondHired.getSecretaryKey(), secondHired),
                                    "같은 도시에 다른 업종 2채를 맞추면 도시 전체 월세 +10% 시너지까지 붙으니 수익률이 진짜 체감돼요 🔥", "12:17", av, nm))
                    : List.of(
                            msg(fKey, fRole, "사장님, 특화 운영사업 " + specTotal + "채가 공실 없이 깔끔하게 돌아가고 있어요! 도시별 2채 상권 시너지도 노려보시죠 ✨", "12:15", av, nm))));
        }
        if (p.hasCompanyUnlockSchedule() || p.isSeoul2StorySeen()) {
            String fKey = firstHired.getSecretaryKey(), fRole = secRoleLabel(fKey, firstHired);
            String dMsg = p.hasCompanyUnlockSchedule()
                    ? "여의도 4호 확보 후 AI 기업 설립 제안까지 D-" + Math.max(0, p.companyUnlockDaysLeft()) + " 남았어요!"
                    : "서울에서 시작된 AI 창업 구상, 점점 현실이 되어가는 느낌이에요!";
            rich.add(new ChatThread("🚀 AI 창업 준비 토크", secondHired != null
                    ? List.of(
                            msg(fKey, fRole, "사장님, " + dMsg + " 저도 교육이랑 호감도 30/30 열심히 채워둘게요 🚀", "13:40", av, nm),
                            msg(secondHired.getSecretaryKey(), secRoleLabel(secondHired.getSecretaryKey(), secondHired),
                                    "맞아요! 6개 도시 관리직원 인수인계랑 초기 출자금만 넉넉히 준비해 두시면 기업 출범이 탄탄대로일 거예요 ✨", "13:42", av, nm))
                    : List.of(
                            msg(fKey, fRole, "사장님, " + dMsg + " 폰 [회사] 앱에서 창업 준비 진행률을 언제든 확인하실 수 있어요 🚀", "13:40", av, nm))));
        }

        // 5) 주식 · 대출 · 공모주 공통 브리핑 (실제 해금/보유 상황에 맞는 스레드만 추가)
        OwnedSecretary lead = !assigned.isEmpty() ? assigned.get(0) : hired.get(0);
        OwnedSecretary sub = assigned.size() > 1 ? assigned.get(1) : (hired.size() > 1 ? hired.get(1) : null);
        String leadKey = lead.getSecretaryKey(), leadRole = secRoleLabel(leadKey, lead);
        String leadCity = lead.getAssignedCity() != null && !lead.getAssignedCity().isBlank() ? lead.getAssignedCity() : p.getCurrentCity();

        if (in.stockUnlocked()) {
            rich.add(new ChatThread("📈 주식시장 · 분산투자 수다", sub != null
                    ? List.of(
                            msg(sub.getSecretaryKey(), secRoleLabel(sub.getSecretaryKey(), sub),
                                    "오늘 주식시장 변동성이 꽤 크네요! 부동산 월세 여유분으로 우량주 분할매수 노려볼 만해요 👀", "14:10", av, nm),
                            msg(leadKey, leadRole,
                                    leadCity + " 월세 수익으로 현금흐름 지켜두고, 주식 속보는 알림함 [주식] 탭에서 챙기면 딱 좋습니다 ✨", "14:12", av, nm))
                    : List.of(
                            msg(leadKey, leadRole,
                                    "사장님, " + leadCity + " 관리하면서 주식시장 속보도 함께 체크해 두고 있습니다! 공모주나 급락 반등 기회는 알림함 [주식] 탭을 봐주세요 📈", "14:10", av, nm))));
        }

        if ((in.loans() != null && !in.loans().isEmpty()) || in.allOwnedBuildings().size() >= 2) {
            rich.add(new ChatThread("🏦 대출 · 레버리지 전략", sub != null
                    ? List.of(
                            msg(leadKey, leadRole, leadCity + " 쪽 매물 보면서 대출 한도랑 월세 수익률 비교해 봤는데, 안전마진 남는 구간이 보이더라고요 🏦", "15:20", av, nm),
                            msg(sub.getSecretaryKey(), secRoleLabel(sub.getSecretaryKey(), sub),
                                    "맞아요, 월세 합계가 대출 이자보다 넉넉하게 남도록 관리하면 레버리지 효과가 정말 강력합니다 👍", "15:22", av, nm))
                    : List.of(
                            msg(leadKey, leadRole, "사장님, " + leadCity + " 매물 매입 시 은행 대출 한도와 월세 현금흐름을 함께 계산해 보시면 훨씬 안전하게 자산을 불리실 수 있어요 🏦", "15:20", av, nm))));
        }

        String expandTopic = in.stockUnlocked() ? "🎯 공모주 · 자산 확장 목표" : "🎯 급매 · 특별임대 포착";
        String expandLine = in.stockUnlocked()
                ? "공모주 청약 일정이나 특별임대 타이밍은 놓치면 진짜 아쉽더라고요! 알림함 수시로 확인해 주세요 🚀"
                : "특별임대 제안이나 할인율 큰 급매 타이밍은 놓치면 진짜 아쉽더라고요! 알림함 [부동산] 탭 수시로 확인해 주세요 🚀";
        rich.add(new ChatThread(expandTopic, sub != null
                ? List.of(
                        msg(sub.getSecretaryKey(), secRoleLabel(sub.getSecretaryKey(), sub), expandLine, "16:30", av, nm),
                        msg(leadKey, leadRole,
                                "네, 저도 " + leadCity + " 현장에서 중요한 소식 생기면 바로 사장님 폰으로 올려드리겠습니다 📱", "16:32", av, nm))
                : List.of(
                        msg(leadKey, leadRole, "사장님, " + leadCity + " 현장 소식이랑 주요 일정은 캘린더·알림함에 계속 정리해 두고 있습니다. 오늘도 파이팅이에요! 🚀", "16:30", av, nm))));

        int total = rich.size();
        int maxPick = Math.min(8, total);
        for (int i = 0; i < maxPick; i++) {
            pool.add(rich.get(Math.floorMod(seed + i, total)));
        }
        return pool;
    }

    /** 기업 개방 후: 6명 전 비서실 단체방 (기업 21+ 시나리오 + 부동산/주식/사옥 토크 통합) */
    private List<ChatThread> buildCompanyChatThreads(
            Player player,
            CompanySecretaryAdvisorService.Context ctx,
            CompanyHeadquartersService.PhoneHqSnapshot hqSnap,
            boolean interviewAvailable,
            Map<String, String> av,
            Map<String, String> nm,
            int seed
    ) {
        PlayerCompany c = ctx.company();
        String svc = c.getServiceName();
        List<ChatThread> pool = new ArrayList<>();

        var record = c.getRivalRecord();
        String rankNews = record.rankNewsAt(c.getMarketMonthsProcessed());
        if (!rankNews.isEmpty()) {
            pool.add(new ChatThread(record.isRankUp() ? "🎉 순위가 올랐어요" : "😤 순위를 내줬어요",
                    CompanyRivalLines.rankChat(record.isRankUp(), rankNews, record.getRankNewsMonth()).stream()
                            .map(line -> msg(line[0], RANK_CHAT_ROLES.get(line[0]), line[1], "방금", av, nm)).toList()));
        }
        if (player.getMonth() == CompanyAward.MONTH && !record.awards().isEmpty()
                && record.awards().getLast().year() == player.getYear()) {
            boolean won = CompanyAward.OURS.equals(record.awards().getLast().winner());
            pool.add(new ChatThread("🏆 올해의 AI 기업",
                    CompanyAwardLines.chat(won, CompanyAward.name(record.awards().getLast().winner(), c), c.getCompanyName(), player.getYear()).stream()
                            .map(line -> msg(line[0], RANK_CHAT_ROLES.get(line[0]), line[1], "방금", av, nm)).toList()));
        }
        if (ctx.operationsBottlenecked()) {
            pool.add(new ChatThread("🚨 운영팀 처리한도 병목 긴급", List.of(
                    msg("secretary-1", "서비스운영", "다들 비상이에요!! 현재 인프라 가동률이 " + Math.round(ctx.cloudUtilizationPercent()) + "%인데, 클라우드보다 서비스운영팀 처리한도가 먼저 막혔습니다 😱", "방금", av, nm),
                    msg("secretary-3", "영업마케팅", "헉 가입자가 몰리고 있는데 지금 클라우드만 올려도 소용없단 말씀이세요?!", "방금", av, nm),
                    msg("secretary-4", "인사조직", "맞아요! 서비스운영팀 인력을 증원하거나 조직 자동화를 승급해야 처리한도가 바로 열립니다!", "방금", av, nm),
                    msg("secretary-6", "총괄", "대표님, '서비스운영팀' 증원이나 '연산 인프라' 대안 비교표부터 확인 부탁드려요 🙏", "방금", av, nm)
                            .withLinks(new ChatLink("운영팀 증원", "operations:workforce"), new ChatLink("대안 비교표", "compute:compare"))
            )));
        } else if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) {
            pool.add(new ChatThread("🚨 클라우드 포화 긴급", List.of(
                    msg("secretary-1", "서비스운영", "다들 비상이에요!! 지금 " + ctx.cloudPlanName() + " 가동률이 " + Math.round(ctx.cloudUtilizationPercent()) + "% 찍었습니다 😱", "방금", av, nm),
                    msg("secretary-3", "영업마케팅", "헉 방금 프로모션 터져서 가입자 몰리고 있는데 서버 버틸 수 있어요?!", "방금", av, nm),
                    msg("secretary-5", "전략재무", ctx.bothBottlenecked()
                            ? "클라우드만 올리면 운영팀에서 다시 막혀요. 운영팀 채용 예산도 같이 보셔야 합니다!"
                            : "상위 클라우드나 자체망 증설을 검토해 주세요. 월 비용이 늘어나는 점은 함께 봐 주셔야 해요!", "방금", av, nm),
                    msg("secretary-6", "총괄", "대표님, 지금 '연산 인프라' 확인 한 번만 부탁드려요! 놓치면 유료 이용자 빠져나가요 🙏", "방금", av, nm)
                            .withLinks(new ChatLink("클라우드 보기", "compute:cloud"), new ChatLink("대안 비교표", "compute:compare"))
            )));
        }
        if (hqSnap != null && hqSnap.upgrading()) {
            pool.add(new ChatThread("🏗️ 본사 사옥 증축 현장 소식", List.of(
                    msg("secretary-6", "총괄", "대표님, 본사 사옥 증축 공사가 계획대로 착착 올라가고 있어요! 외관 렌더링 볼 때마다 가슴이 웅장해져요 🏗️", "10:05", av, nm),
                    msg("secretary-5", "전략재무", "완공되면 클라우드 할인에 플랫폼 수수료 절감까지 매달 고정비가 눈에 띄게 줄어듭니다. 투자 효율이 아주 좋아요!", "10:06", av, nm),
                    msg("secretary-4", "인사조직", "직원들도 새 사옥 라운지 기대하면서 사기가 확 올라갔어요! 이직 방어 효과 벌써 체감됩니다 ✨", "10:07", av, nm)
            )));
        }
        if (c.getGlobalBranchCount() >= 1) {
            pool.add(new ChatThread("🌏 글로벌 거점 실시간 화상회의", List.of(
                    msg("secretary-3", "영업마케팅", "방금 해외 거점(" + c.getGlobalBranchCount() + "곳) 현지 팀장님들과 주간 미팅 끝냈어요! 글로벌 브랜드 반응이 아주 뜨겁습니다 🌏", "10:40", av, nm),
                    msg("secretary-2", "AI개발", "현지 피드백 반영해서 다국어 추론 속도도 같이 튜닝해 뒀습니다!", "10:41", av, nm),
                    msg("secretary-6", "총괄", "사옥 탭 세계지도에 우리 거점 불빛이 켜져 있는 걸 보니 진짜 글로벌 기업이 된 기분이에요 ✨", "10:42", av, nm)
            )));
        }
        if (hqSnap != null && hqSnap.rivalAlert() != null) {
            pool.add(new ChatThread("⚔️ 글로벌 라이벌 동향 체크", List.of(
                    msg("secretary-6", "총괄", "여러분, 경쟁 3사 중 움직임이 포착됐어요! 사옥 탭 하단 라이벌 현황판에 최신 격차가 반영돼 있어요 ⚔️", "11:30", av, nm),
                    msg("secretary-2", "AI개발", "프론티어AI든 모두AI든 벤치마크랑 해외 거점 선점에서 절대 밀릴 수 없죠!", "11:31", av, nm),
                    msg("secretary-5", "전략재무", "무리한 출혈 경쟁보다 현금 버퍼 지키면서 사옥·거점 투자를 밟아가면 장기전은 무조건 우리 승리입니다 💪", "11:32", av, nm)
            )));
        }
        if (c.getTechnicalDebt() >= 30) {
            pool.add(new ChatThread("🔧 기술부채 티키타카", List.of(
                    msg("secretary-2", "AI개발", "하… 코드베이스 기술부채가 " + c.getTechnicalDebt() + "까지 쌓였어요. 개발팀장님 눈밑에 다크서클이 턱까지 내려왔습니다…", "10:12", av, nm),
                    msg("secretary-1", "서비스운영", "저희 관제실도 배포할 때마다 심장이 쫄깃합니다 😭 이번 달엔 리팩토링 한 번 가시죠!", "10:13", av, nm),
                    msg("secretary-3", "영업마케팅", "아 신기능 조금만 더 내고 정리하면 안 될까요? 고객사들이 눈 빠지게 기다리는데…", "10:14", av, nm),
                    msg("secretary-6", "총괄", "두 분 또 시작이시네요 ㅎㅎ 대표님께서 판단해 주실 거예요!", "10:15", av, nm)
                            .withLinks(new ChatLink("기술부채 정리 업무", "development:work:tech-debt"))
            )));
        }
        boolean noActiveIncident = incidentService == null || incidentService.activeIncident(c).isEmpty();
        if (noActiveIncident && c.getIncidentFreeStreak() >= 3) {
            pool.add(new ChatThread("🛡️ 무사고 " + c.getIncidentFreeStreak() + "개월 축하", List.of(
                    msg("secretary-1", "서비스운영", "여러분!! 우리 서비스운영팀 무사고 " + c.getIncidentFreeStreak() + "개월 연속 달성했습니다!! 🎉", "11:05", av, nm),
                    msg("secretary-3", "영업마케팅", "우와!! 덕분에 대기업 영업 미팅에서 '안정성 업계 최고'라고 자신 있게 말하고 있어요!", "11:06", av, nm),
                    msg("secretary-4", "인사조직", "운영팀 야간 긴급 대기조 간식 박스 쏴드려야겠네요 👏", "11:07", av, nm),
                    msg("secretary-5", "전략재무", "무사고 보너스 브랜드 상승분 계산해 보니 간식비 10배는 뽑고 남습니다. 승인! 💳", "11:08", av, nm)
            )));
        }
        if (ctx.agmSchedule() != null && ctx.agmSchedule().daysUntilOpen() <= 45 && !ctx.agmSchedule().heldThisYear()) {
            pool.add(new ChatThread("🏛️ 정기 주주총회 준비", List.of(
                    msg("secretary-5", "전략재무", "대표님, 제" + ctx.agmSchedule().fiscalYear() + "기 정기 주주총회가 코앞입니다! 기관투자자 질문 리스트 정리했어요.", "14:20", av, nm),
                    msg("secretary-6", "총괄", "대표이사 사전 안건 상정해 두셨나요? 올해 회사 운영 기조를 정하는 중요한 자리예요.", "14:21", av, nm)
                            .withLinks(new ChatLink("주주총회 준비", "finance:agm")),
                    msg("secretary-3", "영업마케팅", "주주님들 앞에서 우리 " + svc + " 성장세 시원하게 브리핑하시죠! 🔥", "14:22", av, nm)
            )));
        }

        List<ChatThread> richPool = List.of(
                new ChatThread("☕ 오전 커피 타임", List.of(
                        msg("secretary-3", "영업마케팅", "다들 출근하셨나요? 오늘 사내 카페 신메뉴 아인슈페너 나왔대요 ☕", "09:04", av, nm),
                        msg("secretary-2", "AI개발", "저는 방금 야근 끝나고 퇴근하려던 참인데… 아인슈페너 한 잔만 마시고 갈게요 🫠", "09:05", av, nm),
                        msg("secretary-4", "인사조직", "헉 개발 비서님! 야근 수당이랑 대체휴가 바로 챙겨드릴게요, 무리하시면 안 돼요!", "09:06", av, nm),
                        msg("secretary-6", "총괄", "대표님 오시면 오늘 커피 한 번 쏘시지 않을까요? ㅎㅎ", "09:07", av, nm)
                )),
                new ChatThread("🏢 건물주 & CEO 라이프", List.of(
                        msg("secretary-5", "전략재무", "대표님 개인 부동산 월세랑 주식 배당까지 합치면 현금흐름이 정말 탄탄하시네요 🏢", "09:40", av, nm),
                        msg("secretary-3", "영업마케팅", "건물주이자 AI 기업 CEO라니… 경제지 표지 모델 감이에요 진짜!", "09:42", av, nm),
                        msg("secretary-6", "총괄", "부동산·주식·기업 세 축을 한 번에 보실 수 있게 스마트폰 알림함에 다 정리해 뒀어요 📱", "09:43", av, nm)
                )),
                new ChatThread("🔥 경쟁사 도발 소식", List.of(
                        msg("secretary-3", "영업마케팅", "여러분 방금 뉴스 보셨어요? 경쟁사 대표가 인터뷰에서 우리 " + svc + " 은근히 견제하던데요 😤", "11:20", av, nm),
                        msg("secretary-2", "AI개발", "벤치마크 점수부터 보고 말씀하시라 하세요. 다음 업데이트 때 격차 더 벌려놓겠습니다 💻", "11:21", av, nm),
                        msg("secretary-5", "전략재무", "노이즈 마케팅 효과로 오히려 우리 검색량이 늘었습니다. 나쁘지 않아요 😏", "11:22", av, nm),
                        msg("secretary-6", "총괄", interviewAvailable
                                ? "대표님, '인터뷰' 앱에 기자 질의가 와 있어요. 한 말씀 시원하게 해주시죠!"
                                : "이번 분기 공식 인터뷰는 이미 마쳤으니, 다음 분기 실적과 제품으로 제대로 보여주시죠!", "11:23", av, nm)
                )),
                new ChatThread("🍱 점심 메뉴 전쟁", List.of(
                        msg("secretary-4", "인사조직", "오늘 비서실 점심 뭐 드실래요? 초밥 vs 한우국밥 vs 마라탕!", "11:48", av, nm),
                        msg("secretary-1", "서비스운영", "어제 장애 대응하느라 속 쓰려서 국밥 한 표요 🍲", "11:49", av, nm),
                        msg("secretary-3", "영업마케팅", "미팅 전이라 마늘 안 들어간 초밥 가시죠 🍣", "11:50", av, nm),
                        msg("secretary-5", "전략재무", "법인카드 점심 한도 여유 있습니다. 다 같이 오마카세는… 다음 흑자 때 가시죠 😅", "11:51", av, nm)
                )),
                new ChatThread("📈 주가 · 시장 체크", List.of(
                        msg("secretary-5", "전략재무", "오늘 주식시장 테마 순환매가 꽤 빠르네요. 알림함 [주식] 탭에 주요 속보 올려뒀습니다 📈", "13:15", av, nm),
                        msg("secretary-2", "AI개발", "우리 벤치마크 올라갈 때마다 업계에서도 관심 엄청 높아지는 게 느껴져요!", "13:17", av, nm),
                        msg("secretary-6", "총괄", "대표님, 투자 타이밍 놓치지 않게 폰 지갑에서 바로 주식화면 점프하실 수 있어요!", "13:18", av, nm)
                )),
                new ChatThread("🎉 고객사 호평 후기", List.of(
                        msg("secretary-3", "영업마케팅", "방금 B2B 고객사 담당자한테 연락 왔는데, 우리 " + svc + " 도입 후 업무 속도가 3배 빨라졌대요!! 🥳", "14:10", av, nm),
                        msg("secretary-2", "AI개발", "오!! 지난번에 밤새서 튜닝한 추론 파이프라인 덕분인가 봐요! 뿌듯하네요 🥹", "14:11", av, nm),
                        msg("secretary-1", "서비스운영", "응답 지연 120ms 밑으로 방어해 둔 보람이 있네요 💪", "14:12", av, nm)
                )),
                new ChatThread("🧑‍💻 핵심인재 스카우트 경보", List.of(
                        msg("secretary-4", "인사조직", "헤드헌터들이 요즘 우리 핵심인재 링크드인에 자꾸 쪽지 보낸대요 👀", "15:10", av, nm),
                        msg("secretary-2", "AI개발", "안 돼요!! 우리 팀장님 뺏기면 다음 세대 모델 일정 다 밀립니다 😱", "15:11", av, nm),
                        msg("secretary-6", "총괄", "대표님, 퇴사위험 높은 핵심인재는 1:1 면담으로 미리 다독여 주시는 게 최고예요!", "15:12", av, nm)
                )),
                new ChatThread("🌙 퇴근 전 마무리", List.of(
                        msg("secretary-6", "총괄", "오늘 하루도 모두 고생 많으셨어요! 긴급 결재 건은 알림함 [기업] 탭에 정리해 두었어요.", "18:05", av, nm),
                        msg("secretary-1", "서비스운영", "야간 관제 자동화 켜두고 퇴근합니다. 알림 울리면 바로 달려올게요 🫡", "18:06", av, nm),
                        msg("secretary-3", "영업마케팅", "대표님도 푹 쉬세요! 내일도 대박 계약 따오겠습니다 ✨", "18:07", av, nm)
                )),
                new ChatThread("🏆 대표님 리더십 수다", List.of(
                        msg("secretary-6", "총괄", "다들 대표님 결재 스타일 어떻게 보세요? 저는 위기 때 과감하게 결단하시는 게 진짜 멋지다고 생각해요.", "12:30", av, nm),
                        msg("secretary-5", "전략재무", "숫자 감각이 정말 빠르시죠. 자금·손익표 올려드리면 핵심을 딱 짚으시더라고요.", "12:31", av, nm),
                        msg("secretary-1", "서비스운영", "장애 터졌을 때 당황 안 하고 바로 대응 지시 내려주셔서 운영팀이 늘 믿고 따릅니다 👍", "12:32", av, nm),
                        msg("secretary-4", "인사조직", "엇 대표님 단톡방 보고 계실지도 몰라요!! ㅋㅋ 다들 본심 들켰네요 🤭", "12:33", av, nm)
                ))
        );

        int totalRich = richPool.size();
        for (int i = 0; i < 6; i++) {
            pool.add(richPool.get(Math.floorMod(seed + i * 2, totalRich)));
        }
        return pool;
    }

    /** 추가 SQL 0건 버전: 이미 로드된 ctx.loads()와 precomputedMaxHire만으로 빠른 결재함 조립 */
    private List<QuickApprovalItem> buildQuickApprovalsZeroSql(
            CompanySecretaryAdvisorService.Context ctx,
            int maxHire
    ) {
        List<QuickApprovalItem> items = new ArrayList<>();
        PlayerCompany c = ctx.company();
        if (c.isOperationsSuspended()) {
            items.add(new QuickApprovalItem("nav", "긴급", "법인 운영 중단 해소", "미지급 정산금을 해결해야 운영이 재개됩니다.",
                    "재무 이동", null, null, null, null, null, "finance", true));
            return items;
        }
        if (ctx.hasActiveDilemma()) {
            items.add(new QuickApprovalItem("dilemma", "결재", "경영 딜레마 안건 도착", "책상 위 긴급 결재 안건이 대기 중입니다.",
                    "안건 열기", null, null, null, null, null, null, true));
        }
        if (ctx.agmSchedule() != null && ctx.agmSchedule().windowOpen()) {
            items.add(new QuickApprovalItem("nav", "주총", "정기 주주총회 개회 가능", "설립 기념일 주총 개회 창이 열렸습니다.",
                    "주총 이동", null, null, null, null, null, "finance:agm", true));
        }
        int curMarketMonth = Math.max(1, c.getMarketMonthsProcessed());
        if (c.canMediateCrossDeptAt(curMarketMonth)) {
            items.add(new QuickApprovalItem("nav", "중재", "부서 간 의견 충돌 · CEO 중재 대기",
                    "이번 달 부서 간 이견이 접수되었습니다. 결재 데스크에서 바로 중재할 수 있습니다.",
                    "결재 데스크 →", null, null, null, null, null, "desk:conflict", true));
        }
        items.add(new QuickApprovalItem("nav", "데스크", "CEO 결재 데스크 · 이슈·부서업무",
                "실시간 시장 이슈 긴급 대응과 전 부서 월간 고유업무를 한 화면에서 결재합니다.",
                "결재 데스크 →", null, null, null, null, null, "desk:issues", false));
        if (maxHire > 0 && ctx.departments() != null && ctx.loads() != null) {
            for (CompanyDepartment dept : ctx.departments()) {
                var load = ctx.loads().get(dept.getDepartmentType());
                if (load != null && load.utilizationPercent() >= 105.0) {
                    int deficit = Math.max(1, load.totalWorkload() - load.capacity());
                    int rec = Math.min(maxHire, Math.max(1, (int) Math.ceil(deficit / 12.0)));
                    items.add(new QuickApprovalItem("post", "과부하",
                            dept.getDepartmentType().displayName() + " 즉시 증원 기안 (+" + rec + "명)",
                            "가동률 " + Math.round(load.utilizationPercent()) + "% · 비서가 추천 증원 기안서를 작성했습니다.",
                            "바로 결재 ✔", "/companies/workforce/quick-hire",
                            "departmentType", dept.getDepartmentType().name(),
                            "count", String.valueOf(rec), null, true));
                }
            }
        }
        if (ctx.financeView() != null) {
            ctx.financeView().bonds().stream()
                    .filter(CompanyFinanceService.BondView::refinanceable)
                    .findFirst()
                    .ifPresent(bond -> items.add(new QuickApprovalItem("post", "차환",
                            "회사채 저금리 차환 기안 (" + bond.creditRating() + " → " + ctx.financeView().creditRating() + ")",
                            "월 이자 부담을 즉시 절감할 수 있습니다.",
                            "바로 차환 ✔", "/companies/finance/bonds/" + bond.id() + "/refinance",
                            "maturityMonths", "24", null, null, null, false)));
        }
        if (ctx.coreEmployees() != null) {
            ctx.coreEmployees().stream()
                    .filter(e -> e.isActive() && e.getResignationRisk() >= 60)
                    .findFirst()
                    .ifPresent(emp -> items.add(new QuickApprovalItem("nav", "인재",
                            emp.getName() + " 님 1:1 면담 필요 (위험 " + emp.getResignationRisk() + ")",
                            emp.getDepartmentType().displayName() + " 핵심인재 이탈 방어가 시급합니다.",
                            "부서 이동", null, null, null, null, null,
                            switch (emp.getDepartmentType()) {
                                case AI_DEVELOPMENT -> "development";
                                case SALES_MARKETING -> "sales";
                                case SERVICE_OPERATIONS -> "operations";
                                case HR_ORGANIZATION -> "hr";
                                case STRATEGY_FINANCE -> "finance";
                            }, true)));
        }
        return items;
    }

    private PressInterviewView buildPreCompanyPressInterview(
            Player p,
            List<OwnedBuilding> buildings,
            boolean stockUnlocked,
            int seed
    ) {
        List<String> headlines = List.of(
                "부동산 경제지 특집: \"" + p.getUsername() + " 건물주, " + p.getCurrentCity() + "에서 어떻게 자산을 불렸나?\"",
                stockUnlocked
                        ? "투자 매거진 집중 조명: \"부동산과 주식을 동시에 굴리는 신흥 큰손 " + p.getUsername() + "\""
                        : "주간 재테크 리포트: \"보유 건물 " + buildings.size() + "채 달성, 다음 투자처는 어디?\""
        );
        String headline = headlines.get(Math.floorMod(seed, headlines.size()));
        String question = "사장님, 요즘 시장에서 주목받는 투자 비결을 독자들께 한 말씀 들려주실 수 있을까요? (기업 설립 후에는 분기마다 스탯·주가에 반영되는 공식 기자 인터뷰가 해금됩니다!)";
        List<InterviewChoice> choices = List.of(
                new InterviewChoice("RE_STEADY", "안정적인 월세 현금흐름이 핵심",
                        "“무리한 투기보다 우량 입지와 꾸준한 월세 현금흐름을 지키는 게 정답입니다.”",
                        "신중한 건물주 이미지 (기업 설립 후 공식 효과 해금)"),
                new InterviewChoice("RE_BOLD", "과감한 레버리지와 타이밍",
                        "“급매와 경매, 주식 저점 기회를 놓치지 않고 과감히 베팅한 덕분입니다.”",
                        "공격적 큰손 이미지 (기업 설립 후 공식 효과 해금)")
        );
        return new PressInterviewView(false, false, false, "경제지 기자", headline, question, choices);
    }

    private PressInterviewView buildCompanyPressInterview(PlayerCompany c, int seed) {
        int currentMonth = c.getMarketMonthsProcessed();
        boolean available = c.canAnswerPressInterviewAt(currentMonth) && !c.isOperationsSuspended();
        String rival = switch (c.getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> "프론티어AI";
            case "MASS_PLATFORM" -> "모두AI";
            case "ENTERPRISE_TRUST" -> "트러스트랩";
            default -> List.of("프론티어AI", "모두AI", "트러스트랩").get(Math.floorMod(seed, 3));
        };
        List<String> headlines = List.of(
                rival + " CEO, \"" + c.getCompanyName() + "의 성장은 일시적 거품일 뿐\" 공개 도발",
                rival + ", 차세대 모델 티저 공개하며 \"" + c.getServiceName() + "을 반년 내 추월\" 장담",
                "IT 경제지 긴급 질의: \"" + c.getCompanyName() + ", " + rival + "의 저가 공세에 어떻게 맞설 것인가?\""
        );
        String headline = headlines.get(Math.floorMod(seed, headlines.size()));
        var record = c.getRivalRecord();
        if (record.getPressLine() != null) {
            headline = record.getPressLine();
            rival = headline.substring(0, headline.indexOf(" 대표, "));
        }
        String question = "대표님, 방금 " + rival + " 측 발언이 보도되어 시장이 술렁이고 있습니다. 공식 코멘트 한 말씀 부탁드립니다!";
        List<InterviewChoice> choices = List.of(
                new InterviewChoice("BOLD_CHALLENGE", "정면 도발 맞받아치기",
                        "“말이 아니라 다음 벤치마크와 제품으로 짓밟아 드리겠습니다.”",
                        "마케팅 +2.5 · 브랜드 +0.8 (85 상한) · 상장 뒤 주가 +0.7~0.9% (분기 1회)"),
                new InterviewChoice("CALM_CONFIDENCE", "여유로운 자신감 응수",
                        "“경쟁사의 관심에 감사드립니다. 결국 고객과 안정성이 답할 것입니다.”",
                        "브랜드 +1.2 · 안정성 +1 (85 상한) · 상장 뒤 주가 +0.5~0.7% (분기 1회)"),
                new InterviewChoice("TECH_TEASER", "차세대 신기술 티저 깜짝 공개",
                        "“곧 공개할 차세대 모델 아키텍처가 업계의 판도를 바꿀 것입니다.”",
                        "벤치마크 +2 · 마케팅 +1.5 (85 상한) · 상장 뒤 주가 +0.6% (분기 1회)")
        );
        return new PressInterviewView(available, true, c.isOperationsSuspended(), rival, headline, question, choices);
    }

    private List<ShowcaseItem> buildPreCompanyShowcases(
            Player p,
            List<OwnedBuilding> buildings,
            List<OwnedSecretary> hired,
            boolean stockUnlocked,
            long totalAsset
    ) {
        List<ShowcaseItem> list = new ArrayList<>();
        boolean b1 = !buildings.isEmpty();
        boolean b3 = buildings.size() >= 3;
        boolean a10 = totalAsset >= 1_000_000_000L;
        boolean a100 = totalAsset >= 10_000_000_000L;
        boolean sec1 = !hired.isEmpty();

        list.add(new ShowcaseItem("건물", "첫 건물 매입", "보유 " + buildings.size() + "채",
                b1 ? "첫 건물의 주인이 되셨습니다! 건물주 라이프의 시작이에요 🏢" : "매물 시장에서 첫 건물을 매입해 보세요!", b1));
        list.add(new ShowcaseItem("건물", "멀티 건물주 (3채 보유)", "보유 " + buildings.size() + " / 3채",
                b3 ? "이제 어엿한 멀티 건물주! 월세 파이프라인이 든든합니다 🎉" : "건물 3채 이상 보유 시 포트폴리오 배지가 열립니다.", b3));
        list.add(new ShowcaseItem("비서", "첫 전담 비서 합류", "합류 " + hired.size() + "명",
                sec1 ? "든든한 비서와 함께 단체방이 열렸습니다! 앞으로 잘 부탁드려요 🤝" : "비서가 합류하면 단체방과 자동 관리가 활성화됩니다.", sec1));
        list.add(new ShowcaseItem("자산", "총자산 10억 돌파", "현재 " + moneyText.format(totalAsset),
                a10 ? "10억 자산가 등극! 티타늄 실버 폰 스킨도 해금되었습니다 ✨" : "총자산 10억 달성 시 티타늄 스킨이 해금됩니다.", a10));
        list.add(new ShowcaseItem("주식", "주식시장 개방", stockUnlocked ? "개방 완료" : "준비 중",
                stockUnlocked ? "부동산과 주식을 넘나드는 멀티 투자자가 되셨습니다 📈" : "성장 조건을 채워 주식시장을 개방해 보세요.", stockUnlocked));
        list.add(new ShowcaseItem("자산", "총자산 100억 돌파", "현재 " + moneyText.format(totalAsset),
                a100 ? "100억 클럽 입성!! 샴페인 골드 폰 스킨이 해금되었습니다 🏆" : "총자산 100억 달성 시 샴페인 골드 스킨이 해금됩니다.", a100));
        return list;
    }

    private List<ShowcaseItem> buildCompanyShowcases(PlayerCompany c, CompanySecretaryAdvisorService.Context ctx) {
        List<ShowcaseItem> list = new ArrayList<>();
        boolean paid500k = c.getPaidUsers() >= 500_000L;
        boolean paid1m = c.getPaidUsers() >= 1_000_000L;
        boolean gen2 = c.getModelGeneration() >= 2;
        boolean streak6 = c.getIncidentFreeStreak() >= 6;
        boolean global = c.getGlobalBranchCount() >= 1;
        boolean listed = ctx.agmSchedule() != null && !ctx.agmSchedule().scheduleLabel().contains("상장 후");

        list.add(new ShowcaseItem("모델", "차세대 모델 " + c.getModelVersionLabel(),
                "벤치마크 " + c.getPrototypeBenchmark() + "점",
                gen2 ? "대표님! 새 세대 모델 런칭 쇼케이스가 대성공이었어요!" : "제품 개선으로 v2.0 차세대 런칭을 노려보세요!", gen2));
        list.add(new ShowcaseItem("이용자", "유료 이용자 50만 돌파",
                String.format("현재 %,d명", c.getPaidUsers()),
                paid500k ? "50만 유료 고객 돌파! 이제 명실상부한 대형 AI 플랫폼입니다 🎉" : "50만 유료 이용자 달성 시 대형 성장 축포가 열립니다.", paid500k));
        list.add(new ShowcaseItem("이용자", "유료 이용자 100만 돌파",
                String.format("현재 %,d명", c.getPaidUsers()),
                paid1m ? "유료 이용자 100만 명!! 전 직원이 기립박수를 치고 있습니다 🏆" : "마케팅과 인프라 확장으로 100만 고지에 도전하세요.", paid1m));
        list.add(new ShowcaseItem("안정성", "무사고 6개월 연속",
                c.getIncidentFreeStreak() > 0 ? "현재 " + c.getIncidentFreeStreak() + "개월 연속" : "무사고 운영 시작",
                streak6 ? "운영팀의 철통 방어로 6개월 무사고 신화를 썼습니다 🛡️" : "안정성을 지켜 무사고 6개월 기록을 세워보세요.", streak6));
        list.add(new ShowcaseItem("해외", "글로벌 해외 거점 진출",
                c.getGlobalBranchCount() + " / 4 거점 개설",
                global ? "서울을 넘어 글로벌 무대에 깃발을 꽂았습니다 ✈️" : "성장기업 달성 후 도쿄·실리콘밸리 지사를 열어보세요.", global));
        list.add(new ShowcaseItem("상장", "코스닥/거래소 상장(IPO)",
                listed ? "상장사 운영 중" : "상장 준비 전",
                listed ? "상장 종을 울리던 날의 감동, 아직도 생생합니다 대표님! 🎊" : "기업공개(IPO)로 자본시장의 주인공이 되어보세요.", listed));
        return list;
    }
}
