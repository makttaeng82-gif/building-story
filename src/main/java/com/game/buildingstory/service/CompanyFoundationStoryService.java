package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 서울 2호·3호(제1막: 창업 동기·정부 창업 지원금 100억) → 서울 4호 180일(제2막: 창업 준비·여의도 루머)
 * → 기업 설립 완료(축하 4컷 컷씬)까지 이어지는 창업 스토리라인 서비스.
 */
@Service
@Transactional
public class CompanyFoundationStoryService {
    public static final long SEOUL3_STARTUP_GRANT = 10_000_000_000L; // 정부 창업 지원금 100억원

    public static final String EFFECT_SEOUL2_DREAM = "FOUNDATION_SEOUL2_DREAM";
    public static final String EFFECT_SEOUL3_GRANT = "FOUNDATION_SEOUL3_GRANT";
    public static final String EFFECT_D90_RUMOR = "FOUNDATION_D90_RUMOR";
    public static final String EFFECT_COMPANY_LAUNCH_COMIC = "COMPANY_LAUNCH_COMIC";

    public static final String IMAGE_COMIC_SEOUL2 = "COMIC:SEOUL2_DREAM";
    public static final String IMAGE_COMIC_LAUNCH = "COMIC:COMPANY_LAUNCH";

    public static final String CHOICE_TEASER = "TEASER";
    public static final String CHOICE_STEALTH = "STEALTH";

    private static final int RECORD_RETENTION_DAYS = 62;

    private final OwnedBuildingRepository ownedBuildingRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final GameEventRepository gameEventRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;

    public CompanyFoundationStoryService(
            OwnedBuildingRepository ownedBuildingRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            PlayerCompanyRepository playerCompanyRepository,
            GameEventRepository gameEventRepository,
            MonthlyRecordRepository monthlyRecordRepository
    ) {
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.gameEventRepository = gameEventRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
    }

    /**
     * 서울 화면 진입 시(또는 일일 진행 시) 제1막·제2막 스토리 이벤트를 평가한다.
     * 이미 기업이 설립된 플레이어에게는 절대 발생하지 않는다.
     */
    public boolean evaluateOnSeoulEntry(Player player) {
        if (player == null || player.getId() == null) {
            return false;
        }
        if (isCompanyAlreadyEstablished(player)) {
            return false;
        }
        if (gameEventRepository.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).isPresent()) {
            return false;
        }
        List<OwnedBuilding> seoulBuildings = ownedBuildingRepository.findByPlayerAndCityOrderById(player, "서울");
        boolean hasSeoul2 = seoulBuildings.stream().anyMatch(b -> Integer.valueOf(2).equals(b.getBuildingSlot()));
        boolean hasSeoul3 = seoulBuildings.stream().anyMatch(b -> Integer.valueOf(3).equals(b.getBuildingSlot()));

        // 제1막-1: AI 기업 설립 결심 (4컷 컷씬 모달). 서울 2호에서 만난 비서가 합류한 뒤, 또는 서울 3호를 먼저 산 때.
        boolean chiefJoined = ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, "secretary-6").isPresent();
        if (hasSeoul2 && (chiefJoined || hasSeoul3) && !player.isSeoul2StorySeen()) {
            String key = "foundation_seoul2_dream_" + player.getId();
            if (!gameEventRepository.existsByPlayerAndEventKey(player, key)) {
                gameEventRepository.save(new GameEvent(
                        player,
                        key,
                        "강남의 밤, 새로운 꿈 — AI 기업 구상",
                        "청주에서 시작한 작은 임대 사업이 어느새 서울 강남까지 닿았다. 현장을 발로 뛰며 쌓아온 상권·임대·유동인구 데이터를 바라보며 문득 생각이 스친다. '이 데이터와 자산을 발판으로, 나만의 AI 기업을 직접 세워보면 어떨까?'",
                        IMAGE_COMIC_SEOUL2,
                        EFFECT_SEOUL2_DREAM,
                        "AI 창업의 꿈을 품는다"
                ));
                player.pause();
                return true;
            }
        }

        // 제1막-2: 서울 3호 보유 시 연구원들과의 미팅 + 정부 창업 지원금 100억
        if (hasSeoul3 && player.isSeoul2StorySeen() && !player.isSeoul3GrantClaimed()) {
            String key = "foundation_seoul3_grant_" + player.getId();
            if (!gameEventRepository.existsByPlayerAndEventKey(player, key)) {
                gameEventRepository.save(new GameEvent(
                        player,
                        key,
                        "연구원들과의 미팅 · 창업 초석 & 정부 지원금 100억",
                        "잠실 비즈니스타워에서 핵심 AI 연구원들과 첫 공식 미팅을 가졌다. 실제 부동산 운영 데이터 기반 AI 플랫폼 구상이 혁신 과제로 채택되며 정부 창업 지원금 100억원을 확보했다! 본격적인 AI 기업 출범을 위해 여의도 대형 오피스복합(서울 4호)을 확보하고, 비서 6명의 숙련도·호감도(30/30)도 미리 길러두자.",
                        "AI 연구팀 미팅 · 정부 창업 지원금 100억원",
                        EFFECT_SEOUL3_GRANT,
                        "정부 창업 지원금 100억원 수령"
                ));
                player.pause();
                return true;
            }
        }

        // 제2막: 서울 4호 보유 후 D-90 구간 여의도 루머 선택 모달
        return activateD90RumorIfDue(player);
    }

    /**
     * 제2막(서울 4호 구매 후 D-90 ~ D-1) 여의도 AI 프로젝트 루머 선택 모달을 발생시킨다.
     * 서울 진입 시뿐 아니라 일일 처리(DailyCompanyAccessProcessor)에서도 호출되어 다른 도시·주식 화면 체류로 누락되지 않는다.
     */
    public boolean activateD90RumorIfDue(Player player) {
        if (player == null || player.getId() == null) {
            return false;
        }
        if (isCompanyAlreadyEstablished(player)) {
            return false;
        }
        if (!player.hasCompanyUnlockSchedule() || player.isCompanyUnlockNoticeShown()
                || player.getFoundationStoryChoice() != null) {
            return false;
        }
        int daysLeft = player.companyUnlockDaysLeft();
        if (daysLeft > 90 || daysLeft <= 0) {
            return false;
        }
        if (gameEventRepository.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).isPresent()) {
            return false;
        }
        String key = "foundation_d90_rumor_" + player.getId();
        if (gameEventRepository.existsByPlayerAndEventKey(player, key)) {
            return false;
        }
        gameEventRepository.save(new GameEvent(
                player,
                key,
                "여의도 AI 프로젝트 루머 · 언론 대응 선택",
                "여의도 일대와 경제지 기자들 사이에 '대형 건물주가 AI 기업 창업을 준비 중'이라는 소문이 돌기 시작했다. 설립 제안까지 약 " + daysLeft + "일 남은 시점, 어떤 전략으로 대응할까?",
                "여의도 AI 프로젝트 루머",
                EFFECT_D90_RUMOR,
                "공개 티저로 기대감 선점"
        ));
        player.pause();
        return true;
    }

    /** 기업 설립 완료 직후 축하 4컷 컷씬 모달을 띄운다. */
    public void triggerCompanyLaunchComic(Player player, String companyName, String serviceName) {
        if (player == null || player.getId() == null || player.isCompanyLaunchComicSeen()) {
            return;
        }
        String key = "company_launch_comic_" + player.getId();
        if (gameEventRepository.existsByPlayerAndEventKey(player, key)) {
            return;
        }
        String choiceNote = CHOICE_TEASER.equals(player.getFoundationStoryChoice())
                ? "사전 티저로 모인 업계의 기대 속에 "
                : (CHOICE_STEALTH.equals(player.getFoundationStoryChoice())
                    ? "철저한 보안 끝에 깜짝 출범을 알리며 "
                    : "");
        gameEventRepository.save(new GameEvent(
                player,
                key,
                companyName + " 공식 출범 — AI 기업 설립 축하!",
                choiceNote + companyName + "와 주력 서비스 '" + serviceName + "'가 마침내 출범했습니다! 본사 사옥에서 비서실과 핵심 팀원들이 새로운 시작을 축하합니다.",
                IMAGE_COMIC_LAUNCH,
                EFFECT_COMPANY_LAUNCH_COMIC,
                "새로운 도전을 시작한다"
        ));
        player.pause();
    }

    public void applySeoul2Dream(Player player) {
        player.markSeoul2StorySeen();
    }

    public void applySeoul3Grant(Player player) {
        if (player.isSeoul3GrantClaimed()) {
            return;
        }
        player.markSeoul3GrantClaimed();
        player.addCash(SEOUL3_STARTUP_GRANT);
        monthlyRecordRepository.save(new MonthlyRecord(
                player,
                RecordType.GOVERNMENT_SUPPORT,
                "정부 창업 지원금",
                SEOUL3_STARTUP_GRANT,
                0,
                "잠실 중형 비즈니스타워",
                "AI 연구팀 미팅 · 혁신 창업 과제 채택 (1회 지급)"
        ));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(
                player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }

    public void applyD90Choice(Player player, boolean teaser) {
        player.setFoundationStoryChoice(teaser ? CHOICE_TEASER : CHOICE_STEALTH);
    }

    public void applyCompanyLaunchComic(Player player) {
        player.markCompanyLaunchComicSeen();
    }

    private boolean isCompanyAlreadyEstablished(Player player) {
        return player.isCompanyContentUnlocked() || playerCompanyRepository.findByPlayer(player).isPresent();
    }
}
