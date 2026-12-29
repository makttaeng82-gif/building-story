package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventDefinition;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional
public class EventFlowService {
    /*
     * 게임 이벤트 모달의 생성과 완료 처리를 담당한다.
     *
     * 이벤트는 GameEvent 엔티티로 저장되고, 사용자가 버튼을 누르면 effect 문자열에 따라
     * 현금 지급, 퇴사, 비서 고용 가능 상태 변경 같은 후속 처리가 실행된다.
     */
    private static final int AUTO_RESIGN_DAY = 181;
    private static final int RECORD_RETENTION_DAYS = 62;
    private static final long SEVERANCE_PER_DAY = JobWorkService.SEVERANCE_PER_DAY;
    public static final String RESIGN_CONFIRM_EFFECT = "RESIGN_CONFIRM";
    public static final String RESIGN_PAYOUT_EFFECT = "RESIGN_PAYOUT";
    private static final String RESIGN_THINK_IMAGE = "/assets/events/resign-think.jpg";
    private static final String RESIGN_SUBMIT_IMAGE = "/assets/events/resign-submit.jpg";

    private final PlayerRepository playerRepository;
    private final GameEventRepository gameEventRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryRecruitService secretaryRecruitService;
    private final CompanyAccessService companyAccessService;
    private final CompanyFoundationStoryService companyFoundationStoryService;

    public EventFlowService(
            PlayerRepository playerRepository,
            GameEventRepository gameEventRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            ReputationCatalog reputationCatalog,
            SecretaryRecruitService secretaryRecruitService,
            CompanyAccessService companyAccessService,
            CompanyFoundationStoryService companyFoundationStoryService
    ) {
        this.playerRepository = playerRepository;
        this.gameEventRepository = gameEventRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.reputationCatalog = reputationCatalog;
        this.secretaryRecruitService = secretaryRecruitService;
        this.companyAccessService = companyAccessService;
        this.companyFoundationStoryService = companyFoundationStoryService;
    }

    @Transactional(readOnly = true)
    public Optional<GameEvent> activeEvent(Player player) {
        return activeEvent(player.getId());
    }

    @Transactional(readOnly = true)
    public Optional<GameEvent> activeEvent(long playerId) {
        return gameEventRepository.findLatestByPlayerIdAndStatus(playerId, GameEventStatus.ACTIVE, PageRequest.of(0, 1)).stream().findFirst();
    }

    public String activateEvent(Player player, GameEventDefinition definition) {
        return activateEvent(player, definition, true);
    }

    public String activateEvent(Player player, GameEventDefinition definition, boolean pausePlayer) {
        GameEvent event = gameEventRepository.save(new GameEvent(player, definition));
        if (pausePlayer) {
            player.pause();
        }
        return "EVENT:" + event.getId();
    }

    public void completeEvent(long playerId, long eventId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        GameEvent event = gameEventRepository.findById(eventId).orElse(null);
        if (event == null) {
            return;
        }
        if (!event.getPlayer().getId().equals(player.getId())) {
            throw new IllegalArgumentException("잘못된 이벤트");
        }
        if (event.getStatus() != GameEventStatus.ACTIVE) {
            return;
        }
        applyEventEffect(player, event);
        event.complete();
        if (activeEvent(player).isEmpty()) {
            player.resume();
        }
    }

    public void cancelEvent(long playerId, long eventId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        GameEvent event = gameEventRepository.findById(eventId).orElse(null);
        if (event == null) {
            return;
        }
        if (!event.getPlayer().getId().equals(player.getId())) {
            throw new IllegalArgumentException("잘못된 이벤트");
        }
        if (event.getStatus() != GameEventStatus.ACTIVE) {
            return;
        }
        if (CompanyFoundationStoryService.EFFECT_D90_RUMOR.equals(event.getEffectKey())) {
            companyFoundationStoryService.applyD90Choice(player, false);
            event.complete();
            player.resume();
            return;
        }
        if (!RESIGN_CONFIRM_EFFECT.equals(event.getEffectKey())) {
            throw new IllegalArgumentException("취소할 수 없는 이벤트");
        }
        event.complete();
        player.resume();
    }

    /** 퇴사를 묻는 장면을 연다. 장면이 바로 열리므로 따로 알릴 말은 없고, 열 수 없을 때만 까닭을 돌려준다. */
    public String resign(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (!player.isEmployed()) {
            return "이미 퇴사 상태";
        }
        if (!player.canResign()) {
            return "가입 후 한 달간 퇴사 불가 · D-" + player.daysUntilResignAvailable();
        }
        boolean alreadyPending = activeEvent(player)
                .filter(event -> RESIGN_CONFIRM_EFFECT.equals(event.getEffectKey()))
                .isPresent();
        if (alreadyPending) {
            player.pause();
            return "";
        }
        // 오늘 이미 취소한 기록이 남아 있으면 같은 이름의 창을 다시 만들 수 없으므로 먼저 지운다.
        String eventKey = "resign_confirm_" + player.getId() + "_" + player.getElapsedDays();
        gameEventRepository.deleteByPlayerAndEventKey(player, eventKey);
        gameEventRepository.flush();
        long severance = severanceAmount(player);
        gameEventRepository.save(new GameEvent(
                player,
                eventKey,
                "퇴사 고민",
                "정말 회사를 그만두시겠습니까? 지금 퇴사하면 퇴직금 " + String.format("%,d", severance) + "원을 수령합니다.",
                RESIGN_THINK_IMAGE,
                RESIGN_CONFIRM_EFFECT,
                "퇴사하고 전업 건물주 되기"
        ));
        player.pause();
        return "";
    }

    public String processAutoResignation(Player player) {
        if (!player.isEmployed() || player.getElapsedDays() < AUTO_RESIGN_DAY) {
            return "";
        }
        String offerKey = "resign_offer_181_" + player.getId();
        if (gameEventRepository.existsByPlayerAndEventKey(player, offerKey) || activeEvent(player).isPresent()) {
            return "";
        }
        long severance = severanceAmount(player);
        gameEventRepository.save(new GameEvent(
                player,
                offerKey,
                "6개월 근속 달성 · 퇴사 선택",
                "입사 6개월을 달성했습니다! 지금 퇴사하면 퇴직금 " + String.format("%,d", severance) + "원을 받고 전업 건물주로 전환할 수 있습니다. 직장을 계속 다니며 원할 때 상단 직장 카드에서 퇴사할 수도 있지만, 세종 2호부터는 퇴사해야 살 수 있습니다.",
                RESIGN_THINK_IMAGE,
                RESIGN_CONFIRM_EFFECT,
                "퇴사하고 전업 건물주 되기"
        ));
        player.pause();
        return "6개월 근속 달성!";
    }

    private void applyEventEffect(Player player, GameEvent event) {
        if (GameEventCatalog.EFFECT_FIRST_TENANT_MOVE_IN.equals(event.getEffectKey())) {
            moveInFirstTenant(player);
            return;
        }
        if (event.getEffectKey().startsWith(SecretaryRecruitService.SCENE_EFFECT_PREFIX)) {
            secretaryRecruitService.completeScene(player, event.getEffectKey());
            return;
        }
        if (CompanyAccessService.FOUNDATION_UNLOCK_EFFECT.equals(event.getEffectKey())) {
            companyAccessService.acceptFoundationProposal(player);
            return;
        }
        if (CompanyFoundationStoryService.EFFECT_SEOUL2_DREAM.equals(event.getEffectKey())) {
            companyFoundationStoryService.applySeoul2Dream(player);
            return;
        }
        if (CompanyFoundationStoryService.EFFECT_SEOUL3_GRANT.equals(event.getEffectKey())) {
            companyFoundationStoryService.applySeoul3Grant(player);
            return;
        }
        if (CompanyFoundationStoryService.EFFECT_D90_RUMOR.equals(event.getEffectKey())) {
            companyFoundationStoryService.applyD90Choice(player, true);
            return;
        }
        if (CompanyFoundationStoryService.EFFECT_COMPANY_LAUNCH_COMIC.equals(event.getEffectKey())) {
            companyFoundationStoryService.applyCompanyLaunchComic(player);
            return;
        }
        if (RESIGN_CONFIRM_EFFECT.equals(event.getEffectKey())) {
            activateResignPayoutEvent(player);
            return;
        }
        if (RESIGN_PAYOUT_EFFECT.equals(event.getEffectKey())) {
            completeResignation(player, "퇴직금 수령");
        }
    }

    private void moveInFirstTenant(Player player) {
        ownedBuildingRepository.findByPlayerAndCityOrderById(player, "청주").stream()
                .filter(building -> !building.isOccupied() && !building.isSpecializedBusiness())
                .findFirst()
                .ifPresent(building -> building.moveIn(player.getElapsedDays()));
        player.markFirstTenantEventDone();
    }

    private void activateResignPayoutEvent(Player player) {
        long severance = severanceAmount(player);
        gameEventRepository.save(new GameEvent(
                player,
                "resign_payout_" + player.getId() + "_" + player.getElapsedDays(),
                "퇴사 완료",
                "퇴직금 " + String.format("%,d", severance) + "원을 수령할 수 있습니다.",
                RESIGN_SUBMIT_IMAGE,
                RESIGN_PAYOUT_EFFECT,
                "퇴직금 수령하기"
        ));
        player.pause();
    }

    private long completeResignation(Player player, String memo) {
        if (!player.isEmployed()) {
            return 0L;
        }
        long severance = severanceAmount(player);
        player.leaveJob();
        PhoneRecords.first(player, PhoneRecords.First.LEAVE);
        player.addCash(severance);
        refreshTitle(player);
        saveRecord(player, RecordType.SALARY_INCOME, "퇴직금", severance, 0, null, memo);
        return severance;
    }

    private long severanceAmount(Player player) {
        return JobWorkService.severanceAmount(player);
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }

    private void refreshTitle(Player player) {
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
    }
}
