package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "players")
public class Player {
    private static final int ANNUAL_REPORT_HISTORY_LENGTH = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    // 현금은 부동산, 선물, 명품, 기부처럼 기본 경제 활동에 쓰는 메인 재화다.
    private long cash;
    // 증권계좌 예수금은 주식 주문에만 쓰되, 단위는 개인 현금과 같은 원이다.
    private Long securitiesCash = 0L;
    // 스토리를 완료해야 메인 게임이 열린다. 완료 시 초기 현금과 첫 건물이 지급된다.
    private boolean storySeen;
    // 첫 화면의 이어하기가 고를 저장이다. 이 값이 생기기 전의 저장은 비어 있다.
    private Instant lastPlayedAt;
    private Boolean secretaryProfilesConfigured;
    // 첫 임차인 이벤트는 한 번만 발생해야 하므로 완료 여부를 플레이어 상태에 저장한다.
    private Boolean firstTenantEventDone = false;
    // 이벤트 모달, 일시정지 버튼, 특정 선택지 처리 중에는 자동 날짜 진행을 막는다.
    private Boolean paused = false;
    // 현재 선택된 도시는 매물 화면, 비서 배치 효과, 도시 이벤트의 기준이 된다.
    private String currentCity = "청주";
    // 평판은 도시 해금, 칭호, 일부 기능 접근 조건에 쓰이는 성장 자원이다.
    private int reputation = 0;
    private String title = "첫 건물주";
    // 플레이어가 직접 고른 표시용 칭호. 비어 있으면 평판 칭호(title)를 쓴다.
    private String selectedTitle;
    private Long cumulativeDonation = 0L;
    private String rewardedBuildingMilestones = "";
    // 과거 구매 할인 이력이다. 기존 데이터 호환을 위해 컬럼은 유지하지만 신규 지원금 판정에는 사용하지 않는다.
    private String governmentSupportedCities = "";
    // 도시 첫 진입 현금 지원금을 받은 도시를 |청주| 형식으로 저장한다.
    private String governmentGrantClaimedCities = "";
    private Integer economyVersion = 7;
    // 퇴사 전에는 월급을 받지만, 일부 평판 조건에는 고용 상태가 반대로 작동한다.
    private Boolean employed = true;
    // 재직 중 이번 달 직장 업무(O/X 서류 판정) 완료 건수와 다음 카드 번호. 옛 저장본은 null이다.
    private Integer monthlyJobTasksCompleted;
    private Integer monthlyJobCardIndex;
    private Boolean firstSecretaryHired = false;
    /** 비서 개편 전 저장파일은 null. {@code SecretaryRecruitMigration}이 옮기고 표시한다. */
    private Boolean secretaryRecruitReady;
    // elapsedDays는 월/일과 별개로 흐른 총 일수다. 쿨다운과 5일 주가 갱신처럼 절대 시간이 필요한 기능에 쓴다.
    private Integer elapsedDays = 1;
    // 다음 부동산 매물 갱신일이다. tick에서 현재 elapsedDays가 이 값 이상이면 새 매물을 만든다.
    private Integer nextOfferRefreshDay = 6;
    private Integer specialLeaseOfferDay;
    @Column(name = "game_month")
    private int month = 1;

    @Column(name = "game_day")
    private int day = 1;
    // 아래 monthly* 값들은 이번 달 누적 기록이다. 월이 바뀌면 SettlementService가 월간 기록으로 남기고 초기화한다.
    private long monthlyRentIncome;
    /*
     * 부업 기능은 제거됐지만 기존 운영 DB의 MONTHLY_SIDE_INCOME 열은 NOT NULL이다.
     * 신규 회원 INSERT가 실패하지 않도록 항상 0으로 저장하는 스키마 호환 필드만 유지한다.
     */
    @Column(name = "monthly_side_income")
    private long legacyMonthlySideIncome;
    private Long monthlySalaryIncome = 0L;
    private long monthlyAdCost;
    private long monthlySecretarySalary;
    private long monthlyLoanPayment;
    // 도시 랜덤 이벤트는 매달 날짜를 미리 뽑아 저장한다. 저장하지 않으면 매 tick마다 결과가 바뀔 수 있다.
    private Integer eventScheduleMonth;
    private Integer eventScheduleCycle;
    private Integer moveInEventDayOne;
    private Integer moveInEventDayTwo;
    private Integer moveOutEventDayOne;
    private Integer moveOutEventDayTwo;
    private Integer repairEventDay;
    private Integer repairEventDayTwo;
    private Integer moveInChancePercent = 35;
    private Integer moveOutChancePercent = 18;
    private Integer repairRequestChancePercent = 10;
    // 부동산 뉴스 이벤트 예약/활성 상태다. 예약은 "이번 달 며칠에 뉴스가 날지", active는 "현재 가격 효과가 남았는지"를 뜻한다.
    private Integer marketNewsScheduleMonth;
    private Integer marketNewsScheduleCycle;
    private Integer marketNewsEventDay;
    private String marketNewsEventCity;
    private String marketNewsEventTrend;
    private String activeMarketNewsCity;
    private String activeMarketNewsTrend;
    private Integer activeMarketNewsRefreshesLeft = 0;
    // 새 건물이 열렸다고 알린 가장 높은 평판 단계. null이면 이 기록이 생기기 전 세이브다.
    private Integer announcedUnlockReputation;
    // 부산 후반부의 평판·순자산 조건 달성 후, 지정된 elapsedDays에 주식 개방 이벤트가 뜬다.
    private Integer stockUnlockAvailableDay;
    private Boolean stockContentUnlocked = false;
    private Boolean stockUnlockNoticeShown = false;
    // 서울 최종 건물 구매일을 기준으로 기업 설립 제안 시점과 수락 여부를 보존한다.
    private Integer companyUnlockAvailableDay;
    private Boolean companyContentUnlocked = false;
    private Boolean companyUnlockNoticeShown = false;
    // 주식 업종 뉴스 이벤트 예약/활성 상태다. activeStockNewsRefreshesLeft는 앞으로 몇 번의 주가 갱신에 효과가 남았는지다.
    private Integer stockNewsScheduleMonth;
    private Integer stockNewsScheduleCycle;
    private Integer stockNewsEventDay;
    private String stockNewsEventIndustry;
    private String stockNewsEventTrend;
    private String activeStockNewsIndustry;
    private String activeStockNewsTrend;
    private Integer activeStockNewsRefreshesLeft = 0;

    @Column(length = 1024)
    private String netWorthHistory;

    private Integer lastAnnualReportYear;
    private Long yearStartNetWorth;

    @Column(length = 1000)
    private String pendingAnnualReport;

    @Column(length = ANNUAL_REPORT_HISTORY_LENGTH)
    private String annualReportHistory;

    // 부동산 단계 개인 신용등급 연체 이력·알림 및 특화 운영사업 고유 이벤트 상태 (기존 세이브 호환 nullable)
    private Integer lastLoanDelinquentDay;
    private String highestNotifiedCreditGrade;
    @Column(length = 500)
    private String pendingCreditGradeNotice;
    @Column(length = 500)
    private String pendingSpecializedEventNotice;
    private Integer lastSpecializedEventMonth;
    private Boolean seoul2StorySeen;
    private Boolean seoul3GrantClaimed;
    private String foundationStoryChoice;
    private Boolean companyLaunchComicSeen;
    // 큰손 인터뷰 믿음 계수(기본 1.0, 범위 0.5~1.2, 기존 세이브 호환 nullable)
    private Double interviewTrust;

    @ElementCollection
    @CollectionTable(name = "phone_records", joinColumns = @JoinColumn(name = "player_id"))
    @MapKeyColumn(name = "record_key", length = 32)
    private Map<String, PhoneRecord> phoneRecords = new HashMap<>();
    private Integer unreadRecordCount;
    private Integer recordsSinceDay;
    private Long recordRevision;

    public int getUnreadRecordCount() { return unreadRecordCount == null ? 0 : unreadRecordCount; }
    public Integer getRecordsSinceDay() { return recordsSinceDay; }
    public void finishRecordImport() { recordsSinceDay = getElapsedDays(); }
    public PhoneRecord phoneRecord(String key) { return phoneRecords.get(key); }

    public void putPhoneRecord(String key, PhoneRecord entry, boolean notify) {
        PhoneRecord old = phoneRecords.get(key);
        boolean alreadyUnread = old != null && old.unread();
        boolean unread = alreadyUnread || (notify && recordsSinceDay != null);
        if (unread && !alreadyUnread) unreadRecordCount = getUnreadRecordCount() + 1;
        recordRevision = recordRevision == null ? 1L : recordRevision + 1;
        entry.stamp(recordRevision, unread, old);
        phoneRecords.put(key, entry);
    }

    public void readPhoneRecord(String key, String version) {
        PhoneRecord entry = phoneRecords.get(key);
        if (entry != null && entry.unread() && Long.toString(entry.revision()).equals(version)) {
            entry.markRead();
            unreadRecordCount = Math.max(0, getUnreadRecordCount() - 1);
        }
    }

    protected Player() {
    }

    public Player(String username, String passwordHash) {
        recordsSinceDay = 1;
        this.username = username;
        this.passwordHash = passwordHash;
        this.monthlyJobTasksCompleted = 0;
        this.monthlyJobCardIndex = 0;
        this.secretaryRecruitReady = true;
        this.announcedUnlockReputation = 0;
    }

    public Integer getAnnouncedUnlockReputation() {
        return announcedUnlockReputation;
    }

    public void recordAnnouncedUnlockReputation(int reputation) {
        this.announcedUnlockReputation = reputation;
    }

    public Long getId() {
        return id;
    }

    public String getNetWorthHistory() {
        return netWorthHistory;
    }

    public Integer getLastLoanDelinquentDay() {
        return lastLoanDelinquentDay;
    }

    public void recordLoanDelinquencyDay(int elapsedDay) {
        this.lastLoanDelinquentDay = elapsedDay;
    }

    public String getHighestNotifiedCreditGrade() {
        return highestNotifiedCreditGrade;
    }

    public void markCreditGradeNotified(String gradeName, String notice) {
        this.highestNotifiedCreditGrade = gradeName;
        this.pendingCreditGradeNotice = notice;
    }

    public String getPendingCreditGradeNotice() {
        return pendingCreditGradeNotice;
    }

    public void clearPendingCreditGradeNotice() {
        this.pendingCreditGradeNotice = null;
    }

    public String getPendingSpecializedEventNotice() {
        return pendingSpecializedEventNotice;
    }

    public void recordSpecializedEventNotice(int monthKey, String notice) {
        this.lastSpecializedEventMonth = monthKey;
        this.pendingSpecializedEventNotice = notice;
    }

    public void markSpecializedEventChecked(int monthKey) {
        this.lastSpecializedEventMonth = monthKey;
    }

    public Integer getLastSpecializedEventMonth() {
        return lastSpecializedEventMonth;
    }

    public void clearPendingSpecializedEventNotice() {
        this.pendingSpecializedEventNotice = null;
    }

    public boolean isSeoul2StorySeen() {
        return Boolean.TRUE.equals(seoul2StorySeen);
    }

    public void markSeoul2StorySeen() {
        this.seoul2StorySeen = true;
    }

    public boolean isSeoul3GrantClaimed() {
        return Boolean.TRUE.equals(seoul3GrantClaimed);
    }

    public void markSeoul3GrantClaimed() {
        this.seoul3GrantClaimed = true;
    }

    public String getFoundationStoryChoice() {
        return foundationStoryChoice;
    }

    public void setFoundationStoryChoice(String choice) {
        this.foundationStoryChoice = choice;
    }

    public boolean isCompanyLaunchComicSeen() {
        return Boolean.TRUE.equals(companyLaunchComicSeen);
    }

    public void markCompanyLaunchComicSeen() {
        this.companyLaunchComicSeen = true;
    }

    public void recordMonthlyNetWorth(String label, long netWorth) {
        if (label == null || label.isBlank()) {
            return;
        }
        String sanitized = label.replace("|", "").replace(":", "").trim();
        java.util.List<String> entries = new java.util.ArrayList<>();
        if (netWorthHistory != null && !netWorthHistory.isBlank()) {
            for (String token : netWorthHistory.split("\\|")) {
                if (!token.isBlank() && !token.startsWith(sanitized + ":")) {
                    entries.add(token);
                }
            }
        }
        entries.add(sanitized + ":" + netWorth);
        while (entries.size() > 12) {
            entries.remove(0);
        }
        netWorthHistory = String.join("|", entries);
    }

    public void recordYearStartNetWorthIfMissing(long netWorth) {
        if (yearStartNetWorth == null) {
            yearStartNetWorth = netWorth;
        }
    }

    public Long getYearStartNetWorth() {
        return yearStartNetWorth;
    }

    public boolean shouldIssueAnnualReport() {
        int completedYear = getYear() - 1;
        if (completedYear < 1) {
            return false;
        }
        return lastAnnualReportYear == null || lastAnnualReportYear < completedYear;
    }

    public void issueAnnualReport(int completedYear, long newYearStartNetWorth, String serializedReport) {
        this.lastAnnualReportYear = completedYear;
        this.yearStartNetWorth = newYearStartNetWorth;
        this.pendingAnnualReport = serializedReport;
        if (serializedReport != null && !serializedReport.isBlank()) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            String yearPrefix = completedYear + "|";
            if (annualReportHistory != null && !annualReportHistory.isBlank()) {
                for (String line : annualReportHistory.split("\\R")) {
                    if (!line.isBlank() && !line.startsWith(yearPrefix)) {
                        lines.add(line);
                    }
                }
            }
            lines.add(serializedReport);
            // 저장 칸을 넘기면 하루 진행이 막히므로 오래된 해부터 뺀다.
            while (lines.size() > 20 || String.join("\n", lines).length() > ANNUAL_REPORT_HISTORY_LENGTH) {
                lines.remove(0);
            }
            this.annualReportHistory = String.join("\n", lines);
        }
    }

    public String getAnnualReportHistory() {
        return annualReportHistory;
    }

    public String getPendingAnnualReport() {
        return pendingAnnualReport;
    }

    public void clearPendingAnnualReport() {
        this.pendingAnnualReport = null;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public long getCash() {
        return cash;
    }

    public long getSecuritiesCash() {
        return securitiesCash == null ? 0L : securitiesCash;
    }

    public void addCash(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("추가 현금은 음수일 수 없습니다");
        }
        this.cash = Math.addExact(this.cash, amount);
    }

    public boolean spendCash(long amount) {
        // spend 계열 메서드는 성공 여부를 boolean으로 돌려준다. 서비스는 이 값으로 "현금 부족" 같은 메시지를 결정한다.
        if (amount < 0 || cash < amount) {
            return false;
        }
        cash -= amount;
        return true;
    }

    public void addSecuritiesCash(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("추가 예수금은 음수일 수 없습니다");
        }
        this.securitiesCash = Math.addExact(getSecuritiesCash(), amount);
    }

    public boolean spendSecuritiesCash(long amount) {
        if (amount < 0 || getSecuritiesCash() < amount) {
            return false;
        }
        securitiesCash = getSecuritiesCash() - amount;
        return true;
    }

    public boolean isStorySeen() {
        return storySeen;
    }

    public boolean isSecretaryProfilesConfigured() {
        return Boolean.TRUE.equals(secretaryProfilesConfigured);
    }

    public void completeSecretaryProfileSetup() {
        secretaryProfilesConfigured = true;
    }

    public void completeStory() {
        // 스토리 완료는 새 게임의 경제 시작점이다. 여기서 초기 자금과 칭호를 한 번에 확정한다.
        this.storySeen = true;
        this.cash = 2_000_000L;
        this.title = "첫 건물주";
        this.reputation = 0;
        this.cumulativeDonation = 0L;
        this.rewardedBuildingMilestones = "";
        this.governmentSupportedCities = "";
        this.governmentGrantClaimedCities = "";
    }

    public void advanceDay() {
        // 이 게임은 한 달을 실제 달력 길이처럼 처리하지 않고 daysInMonth 규칙으로 순환시킨다.
        // elapsedDays는 월이 12월에서 1월로 돌아가도 계속 증가하므로 쿨다운 계산에 안전하다.
        day++;
        elapsedDays = getElapsedDays() + 1;
        if (day > daysInMonth(month)) {
            day = 1;
            month++;
            if (month > 12) {
                month = 1;
            }
        }
    }

    public boolean isFirstTenantEventDue() {
        return storySeen && !Boolean.TRUE.equals(firstTenantEventDone) && month == 1 && day == 3;
    }

    public void markFirstTenantEventDone() {
        this.firstTenantEventDone = true;
    }

    public boolean isPaused() {
        return Boolean.TRUE.equals(paused);
    }

    public void pause() {
        this.paused = true;
    }

    public void resume() {
        this.paused = false;
    }

    public void togglePause() {
        this.paused = !isPaused();
    }

    public String getCurrentCity() {
        return currentCity;
    }

    public void changeCity(String city) {
        this.currentCity = city;
    }

    public int getReputation() {
        return reputation;
    }

    public Instant getLastPlayedAt() {
        return lastPlayedAt;
    }

    public String getTitle() {
        return title;
    }

    public void updateTitle(String title) {
        this.title = title;
    }

    public String getSelectedTitle() {
        return selectedTitle;
    }

    public void selectTitle(String selectedTitle) {
        this.selectedTitle = selectedTitle;
    }

    public boolean isEmployed() {
        return !Boolean.FALSE.equals(employed);
    }

    public void resign() {
        // 퇴사는 한 번만 보상을 지급해야 하므로 현재 employed 상태를 먼저 확인한다.
        if (isEmployed()) {
            employed = false;
            cash += 30_000_000L;
        }
    }

    public void leaveJob() {
        employed = false;
    }

    public Integer getMonthlyJobTasksCompletedRaw() {
        return monthlyJobTasksCompleted;
    }

    public int getMonthlyJobTasksCompleted() {
        return monthlyJobTasksCompleted == null ? 0 : Math.max(0, monthlyJobTasksCompleted);
    }

    public int getMonthlyJobCardIndex() {
        return monthlyJobCardIndex == null ? 0 : Math.max(0, monthlyJobCardIndex);
    }

    public void advanceMonthlyJobCard(boolean correct, int maxTasks) {
        int completed = getMonthlyJobTasksCompleted();
        int nextIndex = getMonthlyJobCardIndex() + 1;
        this.monthlyJobTasksCompleted = correct ? Math.min(maxTasks, completed + 1) : completed;
        this.monthlyJobCardIndex = nextIndex;
    }

    public void resetMonthlyJobWork() {
        this.monthlyJobTasksCompleted = 0;
        this.monthlyJobCardIndex = 0;
    }

    public boolean isFirstSecretaryHired() {
        return Boolean.TRUE.equals(firstSecretaryHired);
    }

    public void hireFirstSecretary() {
        this.firstSecretaryHired = true;
    }

    public void markSecretaryRecruitReady() {
        this.secretaryRecruitReady = true;
    }

    public int getElapsedDays() {
        return elapsedDays == null ? 1 : elapsedDays;
    }

    public int getYear() {
        return GameCalendar.year(getElapsedDays());
    }

    public String getCurrentDateText() {
        return GameCalendar.dateText(getElapsedDays());
    }

    public int getNextOfferRefreshDay() {
        return nextOfferRefreshDay == null ? getElapsedDays() + 5 : nextOfferRefreshDay;
    }

    public void scheduleNextOfferRefresh() {
        this.nextOfferRefreshDay = getElapsedDays() + 5;
    }

    public int offerRefreshDday() {
        return Math.max(0, getNextOfferRefreshDay() - getElapsedDays());
    }

    public void scheduleSpecialLeaseOffer(Integer elapsedDay) {
        specialLeaseOfferDay = elapsedDay;
    }

    public boolean takeSpecialLeaseOfferToday() {
        if (specialLeaseOfferDay == null || specialLeaseOfferDay != getElapsedDays()) return false;
        specialLeaseOfferDay = null;
        return true;
    }

    public int offerRefreshProgressPercent() {
        int daysLeft = Math.min(5, offerRefreshDday());
        return Math.max(0, Math.min(100, (5 - daysLeft) * 100 / 5));
    }

    public int getMonth() {
        return month;
    }

    public int getDay() {
        return day;
    }

    public int getDaysInCurrentMonth() {
        return daysInMonth(month);
    }

    public long getMonthlyRentIncome() {
        return monthlyRentIncome;
    }

    public void addMonthlyRentIncome(long amount) {
        monthlyRentIncome += amount;
        cash += amount;
    }

    public long getMonthlySalaryIncome() {
        return monthlySalaryIncome == null ? 0L : monthlySalaryIncome;
    }

    public void addSalaryIncome(long amount) {
        monthlySalaryIncome = getMonthlySalaryIncome() + amount;
        cash += amount;
    }

    public void addReputation(int amount) {
        reputation = Math.max(0, reputation + amount);
    }

    public long getCumulativeDonation() {
        return cumulativeDonation == null ? 0L : cumulativeDonation;
    }

    public int getEconomyVersion() {
        return economyVersion == null ? 1 : economyVersion;
    }

    public void addDonation(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("기부액은 음수일 수 없습니다");
        }
        cumulativeDonation = Math.addExact(getCumulativeDonation(), amount);
    }

    public boolean claimBuildingMilestone(String city, int slot) {
        String milestone = "|" + city + ":" + slot + "|";
        String claimed = rewardedBuildingMilestones == null ? "" : rewardedBuildingMilestones;
        if (claimed.contains(milestone)) {
            return false;
        }
        rewardedBuildingMilestones = claimed + milestone;
        return true;
    }

    public boolean hasBuildingMilestone(String city, int slot) {
        return rewardedBuildingMilestones != null && rewardedBuildingMilestones.contains("|" + city + ":" + slot + "|");
    }

    public int getBuildingMilestoneCount() {
        if (rewardedBuildingMilestones == null) return 0;
        return new java.util.StringTokenizer(rewardedBuildingMilestones, "|").countTokens();
    }

    public boolean canClaimGovernmentCityGrant(String city) {
        if (EconomyBalanceRules.governmentCityEntryGrant(city) == 0L) {
            return false;
        }
        String supportKey = "|" + city + "|";
        String usedCities = governmentGrantClaimedCities == null ? "" : governmentGrantClaimedCities;
        return !usedCities.contains(supportKey);
    }

    public boolean claimGovernmentCityGrant(String city) {
        if (!canClaimGovernmentCityGrant(city)) {
            return false;
        }
        governmentGrantClaimedCities = (governmentGrantClaimedCities == null ? "" : governmentGrantClaimedCities)
                + "|" + city + "|";
        return true;
    }

    public void setReputationForTest(int reputation) {
        this.reputation = Math.max(0, reputation);
    }

    public boolean paySecretarySalary(long amount) {
        if (!spendCash(amount)) {
            return false;
        }
        monthlySecretarySalary = Math.addExact(monthlySecretarySalary, amount);
        return true;
    }

    public long getMonthlyAdCost() {
        return monthlyAdCost;
    }

    public long getMonthlySecretarySalary() {
        return monthlySecretarySalary;
    }

    public long getMonthlyLoanPayment() {
        return monthlyLoanPayment;
    }

    public boolean payLoanInterest(long amount) {
        if (!spendCash(amount)) {
            return false;
        }
        monthlyLoanPayment = Math.addExact(monthlyLoanPayment, amount);
        return true;
    }

    public long monthlyNetIncome() {
        return monthlyRentIncome + getMonthlySalaryIncome() - monthlyAdCost - monthlySecretarySalary - monthlyLoanPayment;
    }

    public int getMoveInChancePercent() {
        if (hasLegacyDefaultChances()) {
            return 35;
        }
        return moveInChancePercent == null ? 35 : moveInChancePercent;
    }

    public int getMoveOutChancePercent() {
        if (hasLegacyDefaultChances()) {
            return 18;
        }
        return moveOutChancePercent == null ? 18 : moveOutChancePercent;
    }

    public int getRepairRequestChancePercent() {
        if (hasLegacyDefaultChances()) {
            return 10;
        }
        return repairRequestChancePercent == null ? 10 : repairRequestChancePercent;
    }

    public void updateTestChances(int moveInChancePercent, int moveOutChancePercent, int repairRequestChancePercent) {
        this.moveInChancePercent = clampPercent(moveInChancePercent);
        this.moveOutChancePercent = clampPercent(moveOutChancePercent);
        this.repairRequestChancePercent = clampPercent(repairRequestChancePercent);
    }

    public boolean canResign() {
        return getElapsedDays() > 30;
    }

    public int daysUntilResignAvailable() {
        return Math.max(0, 31 - getElapsedDays());
    }

    public String dateTextAfterDays(int days) {
        return GameCalendar.dateText(getElapsedDays() + Math.max(0, days));
    }

    public String ddayText(int days) {
        int safeDays = Math.max(0, days);
        if (safeDays == 0) {
            return "오늘";
        }
        return dateTextAfterDays(safeDays) + " · D-" + safeDays;
    }

    public boolean hasEventScheduleForCurrentMonth() {
        // currentScheduleCycle까지 비교하는 이유: 12월 다음에 1월로 돌아왔을 때 작년 1월 예약을 재사용하지 않기 위해서다.
        return eventScheduleMonth != null && eventScheduleMonth == month
                && eventScheduleCycle != null && eventScheduleCycle == currentScheduleCycle()
                && moveInEventDayOne != null
                && moveInEventDayTwo != null
                && moveOutEventDayOne != null
                && moveOutEventDayTwo != null
                && repairEventDay != null
                && repairEventDayTwo != null;
    }

    public void scheduleMonthlyRandomEvents(int moveInEventDayOne, int moveInEventDayTwo, int moveOutEventDayOne, int moveOutEventDayTwo, int repairEventDay, int repairEventDayTwo) {
        // 랜덤 날짜를 한 번 뽑아 저장하면 같은 달 안에서는 새로고침이나 tick마다 이벤트 날짜가 흔들리지 않는다.
        this.eventScheduleMonth = month;
        this.eventScheduleCycle = currentScheduleCycle();
        this.moveInEventDayOne = moveInEventDayOne;
        this.moveInEventDayTwo = moveInEventDayTwo;
        this.moveOutEventDayOne = moveOutEventDayOne;
        this.moveOutEventDayTwo = moveOutEventDayTwo;
        this.repairEventDay = repairEventDay;
        this.repairEventDayTwo = repairEventDayTwo;
    }

    public boolean isMoveInEventDay() {
        return day == valueOrImpossible(moveInEventDayOne) || day == valueOrImpossible(moveInEventDayTwo);
    }

    public boolean isMoveOutEventDay() {
        return day == valueOrImpossible(moveOutEventDayOne) || day == valueOrImpossible(moveOutEventDayTwo);
    }

    public boolean isRepairEventDay() {
        return day == valueOrImpossible(repairEventDay) || day == valueOrImpossible(repairEventDayTwo);
    }

    public boolean hasMarketNewsScheduleForCurrentMonth() {
        return marketNewsScheduleMonth != null && marketNewsScheduleMonth == month
                && marketNewsScheduleCycle != null && marketNewsScheduleCycle == currentScheduleCycle()
                && marketNewsEventDay != null;
    }

    public void scheduleNoMonthlyMarketNews() {
        // -1은 "이번 달에는 뉴스 없음"을 뜻한다. null로 두면 아직 스케줄을 안 만든 상태와 구분되지 않는다.
        this.marketNewsScheduleMonth = month;
        this.marketNewsScheduleCycle = currentScheduleCycle();
        this.marketNewsEventDay = -1;
        this.marketNewsEventCity = null;
        this.marketNewsEventTrend = null;
    }

    public void scheduleMonthlyMarketNews(int eventDay, String city, String trend) {
        this.marketNewsScheduleMonth = month;
        this.marketNewsScheduleCycle = currentScheduleCycle();
        this.marketNewsEventDay = eventDay;
        this.marketNewsEventCity = city;
        this.marketNewsEventTrend = trend;
    }

    public boolean isMarketNewsEventDay() {
        return day == valueOrImpossible(marketNewsEventDay)
                && marketNewsEventCity != null
                && marketNewsEventTrend != null;
    }

    public String getMarketNewsEventCity() {
        return marketNewsEventCity;
    }

    public String getMarketNewsEventTrend() {
        return marketNewsEventTrend;
    }

    public void activateMarketNews() {
        // 예약된 뉴스를 active 상태로 옮긴다. 이후 매물 갱신이 일어날 때마다 refreshesLeft가 1씩 줄어든다.
        this.activeMarketNewsCity = marketNewsEventCity;
        this.activeMarketNewsTrend = marketNewsEventTrend;
        this.activeMarketNewsRefreshesLeft = 2;
        this.marketNewsEventDay = -1;
    }

    public boolean hasActiveMarketNewsForCity(String city) {
        return city != null
                && city.equals(activeMarketNewsCity)
                && activeMarketNewsTrend != null
                && getActiveMarketNewsRefreshesLeft() > 0;
    }

    public String getActiveMarketNewsCity() {
        return activeMarketNewsCity;
    }

    public String getActiveMarketNewsTrend() {
        return activeMarketNewsTrend;
    }

    public int getActiveMarketNewsRefreshesLeft() {
        return activeMarketNewsRefreshesLeft == null ? 0 : activeMarketNewsRefreshesLeft;
    }

    public void consumeMarketNewsRefresh(String city) {
        // 뉴스 효과는 해당 도시 매물 갱신에만 소비된다. 다른 도시 갱신으로 지속 시간이 줄면 안 된다.
        if (!hasActiveMarketNewsForCity(city)) {
            return;
        }
        activeMarketNewsRefreshesLeft = getActiveMarketNewsRefreshesLeft() - 1;
        if (activeMarketNewsRefreshesLeft <= 0) {
            activeMarketNewsCity = null;
            activeMarketNewsTrend = null;
            activeMarketNewsRefreshesLeft = 0;
        }
    }

    public void scheduleStockUnlock(int availableDay) {
        // 한 번 예약된 주식 개방일은 앞당기거나 덮어쓰지 않는다. 중복 예약 이벤트를 방지하기 위한 방어 코드다.
        if (stockUnlockAvailableDay == null) {
            stockUnlockAvailableDay = Math.max(getElapsedDays(), availableDay);
        }
    }

    public boolean hasStockUnlockSchedule() {
        return stockUnlockAvailableDay != null;
    }

    public int getStockUnlockAvailableDay() {
        return stockUnlockAvailableDay == null ? getElapsedDays() : stockUnlockAvailableDay;
    }

    public boolean isStockContentUnlocked() {
        return Boolean.TRUE.equals(stockContentUnlocked);
    }

    public boolean isStockUnlockNoticeShown() {
        return Boolean.TRUE.equals(stockUnlockNoticeShown);
    }

    public boolean isStockUnlockDue() {
        return !isStockContentUnlocked()
                && stockUnlockAvailableDay != null
                && getElapsedDays() >= stockUnlockAvailableDay;
    }

    public void unlockStockContent() {
        stockContentUnlocked = true;
    }

    public void markStockUnlockNoticeShown() {
        stockUnlockNoticeShown = true;
    }

    public int getCompanyUnlockAvailableDay() {
        return companyUnlockAvailableDay == null ? getElapsedDays() : companyUnlockAvailableDay;
    }

    public void scheduleCompanyUnlock(int availableDay) {
        if (companyUnlockAvailableDay == null) {
            companyUnlockAvailableDay = Math.max(getElapsedDays(), availableDay);
        }
    }

    public boolean hasCompanyUnlockSchedule() {
        return companyUnlockAvailableDay != null;
    }

    public int companyUnlockDaysLeft() {
        return companyUnlockAvailableDay == null
                ? 0
                : Math.max(0, companyUnlockAvailableDay - getElapsedDays());
    }

    public boolean isCompanyContentUnlocked() {
        return Boolean.TRUE.equals(companyContentUnlocked);
    }

    public boolean isCompanyUnlockNoticeShown() {
        return Boolean.TRUE.equals(companyUnlockNoticeShown);
    }

    public boolean isCompanyUnlockDue() {
        return !isCompanyContentUnlocked()
                && companyUnlockAvailableDay != null
                && getElapsedDays() >= companyUnlockAvailableDay;
    }

    public void unlockCompanyContent() {
        companyContentUnlocked = true;
    }

    public void markCompanyUnlockNoticeShown() {
        companyUnlockNoticeShown = true;
    }

    public boolean hasStockNewsScheduleForCurrentMonth() {
        return stockNewsScheduleMonth != null && stockNewsScheduleMonth == month
                && stockNewsScheduleCycle != null && stockNewsScheduleCycle == currentScheduleCycle()
                && stockNewsEventDay != null;
    }

    public void scheduleNoMonthlyStockNews() {
        // 부동산 뉴스와 동일하게 -1은 "이번 달 주식 뉴스 없음"을 의미한다.
        this.stockNewsScheduleMonth = month;
        this.stockNewsScheduleCycle = currentScheduleCycle();
        this.stockNewsEventDay = -1;
        this.stockNewsEventIndustry = null;
        this.stockNewsEventTrend = null;
    }

    public void scheduleMonthlyStockNews(int eventDay, String industry, String trend) {
        this.stockNewsScheduleMonth = month;
        this.stockNewsScheduleCycle = currentScheduleCycle();
        this.stockNewsEventDay = eventDay;
        this.stockNewsEventIndustry = industry;
        this.stockNewsEventTrend = trend;
    }

    public boolean isStockNewsEventDay() {
        return day == valueOrImpossible(stockNewsEventDay)
                && stockNewsEventIndustry != null
                && stockNewsEventTrend != null;
    }

    public String getStockNewsEventIndustry() {
        return stockNewsEventIndustry;
    }

    public String getStockNewsEventTrend() {
        return stockNewsEventTrend;
    }

    public void activateStockNews() {
        this.activeStockNewsIndustry = stockNewsEventIndustry;
        this.activeStockNewsTrend = stockNewsEventTrend;
        this.activeStockNewsRefreshesLeft = 2;
        this.stockNewsEventDay = -1;
    }

    public boolean hasActiveStockNewsForIndustry(String industry) {
        return industry != null
                && industry.equals(activeStockNewsIndustry)
                && activeStockNewsTrend != null
                && getActiveStockNewsRefreshesLeft() > 0;
    }

    public String getActiveStockNewsIndustry() {
        return activeStockNewsIndustry;
    }

    public String getActiveStockNewsTrend() {
        return activeStockNewsTrend;
    }

    public int getActiveStockNewsRefreshesLeft() {
        return activeStockNewsRefreshesLeft == null ? 0 : activeStockNewsRefreshesLeft;
    }

    public void consumeStockNewsRefresh() {
        if (getActiveStockNewsRefreshesLeft() <= 0) {
            return;
        }
        activeStockNewsRefreshesLeft = getActiveStockNewsRefreshesLeft() - 1;
        if (activeStockNewsRefreshesLeft <= 0) {
            activeStockNewsIndustry = null;
            activeStockNewsTrend = null;
            activeStockNewsRefreshesLeft = 0;
        }
    }

    public double getInterviewTrust() {
        return interviewTrust == null ? 1.0 : Math.max(0.5, Math.min(1.2, interviewTrust));
    }

    public void adjustInterviewTrust(double delta) {
        double next = getInterviewTrust() + delta;
        this.interviewTrust = Math.max(0.5, Math.min(1.2, Math.round(next * 1000.0) / 1000.0));
    }

    private int valueOrImpossible(Integer value) {
        return value == null ? -1 : value;
    }

    private int currentScheduleCycle() {
        int completedYears = Math.max(0, getElapsedDays() - getDay()) / 365;
        return completedYears * 12 + month;
    }

    private int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private boolean hasLegacyDefaultChances() {
        return Integer.valueOf(40).equals(moveInChancePercent)
                && Integer.valueOf(20).equals(moveOutChancePercent)
                && Integer.valueOf(30).equals(repairRequestChancePercent);
    }

    private int daysInMonth(int month) {
        return switch (month) {
            case 2 -> 28;
            case 4, 6, 9, 11 -> 30;
            default -> 31;
        };
    }
}
