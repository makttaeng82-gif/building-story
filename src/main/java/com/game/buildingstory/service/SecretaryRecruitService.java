package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.SecretaryBondRepository;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Stage;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 비서를 만나고 팀이 되기까지의 규칙이다.
 *
 * <p>각 도시 2호 건물을 사면 그 도시의 비서를 만나고, 합류하면 그 도시를 맡는다.
 * 담당 도시는 바꿀 수 없다. 대사는 {@link SecretaryRecruitCatalog}에 있다.</p>
 */
@Service
public class SecretaryRecruitService {
    public static final String SCENE_EFFECT_PREFIX = "SECRETARY_SCENE:";
    public static final String CHIEF_RESIDENCE_EFFECT = "CHIEF_RESIDENCE";

    /** 설아름. 만나기 전부터 아는 사이다. */
    static final String FRIEND_KEY = "secretary-1";
    public static final String CHIEF_KEY = "secretary-6";
    private static final int MEETING_SLOT = 2;
    private static final int CHIEF_RESIDENCE_SLOT = 4;
    private static final int RECORD_RETENTION_DAYS = 62;

    private final SecretaryBondRepository bondRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final OwnedPropertyManagerRepository propertyManagerRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final GameEventRepository gameEventRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final SecretaryCatalog secretaryCatalog;
    private final ReputationCatalog reputationCatalog;
    private final BuildingCatalog buildingCatalog;
    private final SecretaryProfileService secretaryProfileService;

    public SecretaryRecruitService(
            SecretaryBondRepository bondRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            OwnedPropertyManagerRepository propertyManagerRepository,
            PlayerCompanyRepository playerCompanyRepository,
            GameEventRepository gameEventRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            SecretaryCatalog secretaryCatalog,
            ReputationCatalog reputationCatalog,
            BuildingCatalog buildingCatalog,
            SecretaryProfileService secretaryProfileService
    ) {
        this.bondRepository = bondRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.propertyManagerRepository = propertyManagerRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.gameEventRepository = gameEventRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.secretaryCatalog = secretaryCatalog;
        this.reputationCatalog = reputationCatalog;
        this.buildingCatalog = buildingCatalog;
        this.secretaryProfileService = secretaryProfileService;
    }

    /** 설립 멤버가 될 사람이나 만날 사람이 있으면 이야기 창을 띄운다. 만남은 하루에 한 명이다. */
    public void evaluate(Player player, boolean hasActiveAuction) {
        if (hasActiveAuction || gameEventRepository.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).isPresent()) {
            return;
        }
        List<OwnedBuilding> buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        if (settleChiefResidence(player, buildings)) {
            return;
        }
        Map<String, SecretaryBond> bonds = bonds(player);
        if (openFoundingScene(player, bonds)) {
            return;
        }
        if (bonds.values().stream().anyMatch(bond -> Objects.equals(bond.getMetDay(), player.getElapsedDays()))) {
            return;
        }
        for (SecretarySpec spec : secretaryCatalog.all()) {
            String city = SecretaryRecruitCatalog.homeCity(spec.key());
            if (!bonds.get(spec.key()).isMet()
                    && buildings.stream().anyMatch(building -> isAt(building, city, MEETING_SLOT))) {
                activateScene(player, Stage.MEET, spec.key());
                return;
            }
        }
    }

    /** 같이 일하자는 마지막 문자를 보낸 뒤 합류 창을 띄운다. */
    void openJoinScene(Player player, String key) {
        activateScene(player, Stage.JOIN, key);
    }

    /** 호감도와 숙련도가 모두 30이 된 비서가 있으면 기업 조건 충족 창을 띄운다. 한 번에 한 명이다. */
    boolean openFoundingScene(Player player) {
        return openFoundingScene(player, bonds(player));
    }

    private boolean openFoundingScene(Player player, Map<String, SecretaryBond> bonds) {
        if (bonds.values().stream().allMatch(SecretaryBond::isFoundingMember)) {
            return false;
        }
        OwnedSecretary ready = ownedSecretaryRepository.findByPlayerOrderById(player).stream()
                .filter(OwnedSecretary::isReadyForCompany)
                .filter(secretary -> !bonds.get(secretary.getSecretaryKey()).isFoundingMember())
                .findFirst().orElse(null);
        if (ready == null || playerCompanyRepository.findByPlayer(player).isPresent()) {
            return false;
        }
        activateScene(player, Stage.READY, ready.getSecretaryKey());
        return true;
    }

    /** 기업 조건 충족 창에 보여 줄 설립 멤버 여섯 자리. 창의 주인공도 멤버로 센다. */
    public FoundingMembers foundingMembers(Player player, String newMemberKey) {
        Map<String, SecretaryBond> bonds = bonds(player);
        List<FoundingMember> members = secretaryProfileService.presentations(player.getId()).stream()
                .map(profile -> {
                    SecretaryBond bond = bonds.get(profile.key());
                    // 설아름은 처음부터 아는 사이다. 나머지는 만나기 전에 이름을 알리지 않는다.
                    boolean known = bond.isMet() || FRIEND_KEY.equals(profile.key());
                    return new FoundingMember(profile.key(), known ? profile.name() : "???", profile.imagePath(), known,
                            profile.key().equals(newMemberKey) || bond.isFoundingMember());
                })
                .toList();
        return new FoundingMembers((int) members.stream().filter(FoundingMember::member).count(), members);
    }

    /** 이야기 창의 버튼을 눌렀을 때. */
    public void completeScene(Player player, String effectKey) {
        String[] parts = effectKey.split(":");
        Stage stage = Stage.valueOf(parts[1]);
        String key = parts[2];
        if (stage == Stage.MEET) {
            savedBond(player, key).meet(player.getElapsedDays());
        } else if (stage == Stage.JOIN) {
            join(player, key);
        } else {
            savedBond(player, key).becomeFoundingMember(player.getElapsedDays());
        }
    }

    /** 팀에 합류한다. 담당 도시에 배치되고, 예전 고용 때 주던 평판을 준다. */
    public OwnedSecretary join(Player player, String key) {
        var existing = ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, key);
        if (existing.isPresent()) {
            return existing.get();
        }
        SecretaryBond bond = savedBond(player, key);
        bond.meet(player.getElapsedDays());
        bond.recordJoin(player.getElapsedDays());
        SecretarySpec spec = secretaryCatalog.find(key).orElseThrow();
        OwnedSecretary secretary = new OwnedSecretary(player, key, spec.baseProficiency());
        secretary.startAffinityAt(SecretaryBond.JOIN_AFFINITY);
        assignHome(player, secretary);
        ownedSecretaryRepository.save(secretary);
        player.hireFirstSecretary();
        int reputation = joinReputation(key);
        player.addReputation(reputation);
        player.updateTitle(reputationCatalog.currentTier(player.getReputation(), !player.isEmployed()).title());
        monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.BUILDING_BUY, "비서 합류", null, reputation, null,
                secretaryProfileService.name(player.getId(), key) + " · " + SecretaryRecruitCatalog.homeCity(key) + " 담당"));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(
                player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
        settleChiefResidence(player, ownedBuildingRepository.findByPlayerOrderById(player));
        return secretary;
    }

    /** 담당 도시로 보낸다. 관리직원에게 넘긴 도시이거나 회사를 세운 뒤면 기업 합류를 기다린다. */
    void assignHome(Player player, OwnedSecretary secretary) {
        String city = SecretaryRecruitCatalog.homeCity(secretary.getSecretaryKey());
        boolean handedOver = playerCompanyRepository.findByPlayer(player).isPresent()
                || propertyManagerRepository.findByPlayerAndCity(player, city).isPresent();
        secretary.assignTo(handedOver ? null : city);
    }

    /** 여섯 명 모두의 관계. 아직 저장되지 않은 비서는 처음 상태로 채운다. */
    public Map<String, SecretaryBond> bonds(Player player) {
        Map<String, SecretaryBond> bonds = new LinkedHashMap<>();
        secretaryCatalog.all().forEach(spec -> bonds.put(spec.key(), new SecretaryBond(player, spec.key())));
        bondRepository.findByPlayer(player).forEach(bond -> bonds.put(bond.getSecretaryKey(), bond));
        return bonds;
    }

    SecretaryBond savedBond(Player player, String key) {
        return bondRepository.save(bonds(player).get(key));
    }

    /** 서울 4호는 신수아의 사택이다. 합류하기 전은 물론, 합류한 뒤 아직 입주하지 못한 동안에도 비워 둔다. */
    public boolean reservedForSecretary(Player player, OwnedBuilding building) {
        return isChiefResidence(building)
                && (!building.isOccupied() || ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, CHIEF_KEY).isEmpty())
                && chiefResidence(ownedBuildingRepository.findByPlayerOrderById(player))
                        .map(residence -> residence.getId().equals(building.getId())).orElse(false);
    }

    /** 서울 4호가 여러 채여도 사택은 한 채다. 이미 사는 곳, 바로 들어갈 수 있는 곳, 먼저 산 곳 순으로 고른다. */
    private Optional<OwnedBuilding> chiefResidence(List<OwnedBuilding> buildings) {
        List<OwnedBuilding> candidates = buildings.stream().filter(this::isChiefResidence).toList();
        return candidates.stream().filter(building -> CHIEF_KEY.equals(building.getResidentSecretaryKey())).findFirst()
                .or(() -> candidates.stream().filter(SecretaryRecruitService::canMoveIn).findFirst())
                .or(() -> candidates.stream().findFirst());
    }

    /** 비어 있고 다른 용도로 쓰이지 않아 비서가 바로 들어갈 수 있는 건물인지 본다. */
    static boolean canMoveIn(OwnedBuilding building) {
        return !building.isOccupied() && !building.isSpecializedBusiness()
                && !building.hasActiveSpecialLease() && !building.isReconstructionActive();
    }

    boolean isChiefResidence(OwnedBuilding building) {
        return isAt(building, SecretaryRecruitCatalog.homeCity(CHIEF_KEY), CHIEF_RESIDENCE_SLOT);
    }

    /** 총괄비서 사택 입주 장면 이벤트인지 판별한다. */
    public static boolean isChiefResidenceEvent(GameEvent event) {
        return event != null && CHIEF_RESIDENCE_EFFECT.equals(event.getEffectKey());
    }

    private boolean settleChiefResidence(Player player, List<OwnedBuilding> buildings) {
        if (ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, CHIEF_KEY).isEmpty()) {
            return false;
        }
        Optional<OwnedBuilding> residence = chiefResidence(buildings)
                .filter(SecretaryRecruitService::canMoveIn);
        if (residence.isEmpty()) {
            return false;
        }
        residence.get().moveInSecretaryTenant(CHIEF_KEY);
        // 장면은 회사를 세우기 전의 이야기라, 이미 회사가 있으면 조용히 입주한다.
        if (playerCompanyRepository.findByPlayer(player).isPresent()) {
            return false;
        }
        activateChiefResidenceScene(player);
        return true;
    }

    private void activateChiefResidenceScene(Player player) {
        String eventKey = "chief_residence_" + player.getId();
        if (gameEventRepository.existsByPlayerIdAndEventKey(player.getId(), eventKey)) {
            return;
        }
        String description = String.join("\n",
                "여의도 대형 오피스복합까지 확보하셨네요. 이제 곧 회사를 세울 준비를 시작해야 해요.",
                "창업 준비와 앞으로의 총괄 업무를 현장에서 바로 챙기려면 이 건물에 들어와 있는 편이 나아요.",
                "사택으로 내어 주시면, 여기서 준비를 빈틈없이 마무리할게요.");
        gameEventRepository.save(new GameEvent(
                player,
                eventKey,
                "이곳을 거점으로 삼을게요",
                description,
                "/assets/buildings/seoul-4.jpg",
                CHIEF_RESIDENCE_EFFECT,
                "사택 입주 확인"
        ));
        player.pause();
    }

    private void activateScene(Player player, Stage stage, String key) {
        String eventKey = "secretary_scene_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + key;
        if (gameEventRepository.existsByPlayerIdAndEventKey(player.getId(), eventKey)) {
            return;
        }
        var profile = secretaryProfileService.presentations(player.getId()).stream()
                .filter(presentation -> presentation.key().equals(key))
                .findFirst().orElseThrow();
        var scene = SecretaryRecruitCatalog.scene(key, stage);
        gameEventRepository.save(new GameEvent(player, eventKey, scene.title(),
                SecretaryRecruitCatalog.fill(String.join("\n", scene.lines()), profile.name()),
                secretaryCatalog.find(key).orElseThrow().imagePath(),
                SCENE_EFFECT_PREFIX + stage.name() + ":" + key, scene.button()));
        player.pause();
    }

    private boolean isAt(OwnedBuilding building, String city, int slot) {
        return city.equals(building.getCity()) && slot(building) == slot;
    }

    private int slot(OwnedBuilding building) {
        if (building.getBuildingSlot() != null) {
            return building.getBuildingSlot();
        }
        return buildingCatalog.all().stream()
                .filter(spec -> spec.city().equals(building.getCity()))
                .filter(spec -> spec.name().equals(building.getName()) || spec.typeName().equals(building.getTypeName()))
                .map(BuildingSpec::slot)
                .findFirst()
                .orElse(1);
    }

    public record FoundingMember(String key, String name, String avatar, boolean known, boolean member) {}

    public record FoundingMembers(int count, List<FoundingMember> members) {}

    private static int joinReputation(String key) {
        return switch (key) {
            case "secretary-1" -> 100;
            case "secretary-2" -> 300;
            case "secretary-3" -> 600;
            case "secretary-4" -> 1_000;
            case "secretary-5" -> 1_500;
            case CHIEF_KEY -> 2_000;
            default -> 0;
        };
    }
}
