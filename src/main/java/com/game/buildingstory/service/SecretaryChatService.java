package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.domain.SecretaryMessage;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryMessageRepository;
import com.game.buildingstory.service.SecretaryCelebrationService.Occasion;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Text;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 비서와의 1:1 문자다. 합류하기 전의 대화와 모든 선물을 여기서만 처리한다.
 *
 * <p>기다리는 날, 경험치, 선물 구간은 모두 서버에서 확인한다.</p>
 */
@Service
public class SecretaryChatService {
    /** 설아름은 아는 사이라 만나기 전에도 안부 문자를 나눈다. */
    private static final String FRIEND_KEY = SecretaryRecruitService.FRIEND_KEY;
    private static final int GREETING_START_DAY = 3;
    private static final int TEXT_EXPERIENCE = 1;
    private static final int MAX_AFFINITY = 30;
    private static final String PRE_JOIN_GIFT = "dessert";
    private static final int RECORD_RETENTION_DAYS = 62;
    private static final int WELCOME_DAYS = 30;

    private final PlayerRepository playerRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final SecretaryMessageRepository messageRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final SecretaryRecruitService recruitService;
    private final SecretaryProfileService profileService;
    private final SecretaryCatalog secretaryCatalog;
    private final GiftItemCatalog giftItemCatalog;
    private final SecretaryCelebrationService celebrationService;
    private final MoneyText moneyText;

    public SecretaryChatService(
            PlayerRepository playerRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            PlayerCompanyRepository playerCompanyRepository,
            SecretaryMessageRepository messageRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            SecretaryRecruitService recruitService,
            SecretaryProfileService profileService,
            SecretaryCatalog secretaryCatalog,
            GiftItemCatalog giftItemCatalog,
            SecretaryCelebrationService celebrationService,
            MoneyText moneyText
    ) {
        this.playerRepository = playerRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.messageRepository = messageRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.recruitService = recruitService;
        this.profileService = profileService;
        this.secretaryCatalog = secretaryCatalog;
        this.giftItemCatalog = giftItemCatalog;
        this.celebrationService = celebrationService;
        this.moneyText = moneyText;
    }

    /** 문자 목록에 보여 줄, 아직 합류하지 않은 사람들. */
    public List<Contact> contacts(Player player, List<OwnedSecretary> joined) {
        Set<String> joinedKeys = joined.stream().map(OwnedSecretary::getSecretaryKey).collect(Collectors.toSet());
        if (joinedKeys.size() >= secretaryCatalog.all().size()) {
            return List.of();
        }
        Map<String, SecretaryBond> bonds = recruitService.bonds(player);
        return profileService.presentations(player.getId()).stream()
                .filter(profile -> !joinedKeys.contains(profile.key()))
                .filter(profile -> FRIEND_KEY.equals(profile.key()) || bonds.get(profile.key()).isMet())
                .map(profile -> contact(player, bonds.get(profile.key()), profile))
                .toList();
    }

    /** 합류한 비서의 문자 목록 미리보기. 서버에 남은 마지막 문자와 그날이다. */
    public Map<String, Preview> previews(Player player, List<OwnedSecretary> joined) {
        Set<String> joinedKeys = joined.stream().map(OwnedSecretary::getSecretaryKey).collect(Collectors.toSet());
        if (joinedKeys.isEmpty()) {
            return Map.of();
        }
        Map<String, String> names = names(player);
        return messageRepository.findLatestBySecretary(player).stream()
                .filter(message -> joinedKeys.contains(message.getSecretaryKey()))
                .collect(Collectors.toMap(SecretaryMessage::getSecretaryKey, message -> new Preview(
                        SecretaryRecruitCatalog.fill(message.getTheirs() != null ? message.getTheirs() : message.getMine(),
                                names.get(message.getSecretaryKey())),
                        message.getElapsedDay())));
    }

    /** 새로 들어온 비서를 단체방에서 맞는 대화. 먼저 온 사람 두 명까지 맞고, 새 사람이 첫마디를 한다. */
    public List<Welcome> welcomes(Player player, List<OwnedSecretary> joined) {
        if (joined.isEmpty()) {
            return List.of();
        }
        Map<String, SecretaryBond> bonds = recruitService.bonds(player);
        Map<String, String> names = names(player);
        List<Welcome> welcomes = new ArrayList<>();
        for (int i = 0; i < joined.size(); i++) {
            String key = joined.get(i).getSecretaryKey();
            Integer day = bonds.get(key).getJoinedDay();
            if (day == null || player.getElapsedDays() - day >= WELCOME_DAYS) {
                continue;
            }
            List<WelcomeLine> lines = new ArrayList<>();
            joined.subList(Math.max(0, i - 2), i).stream()
                    .map(OwnedSecretary::getSecretaryKey)
                    .forEach(host -> lines.add(new WelcomeLine(host, SecretaryRecruitCatalog.fill(
                            SecretaryRecruitCatalog.welcome(host), names.get(host)))));
            lines.add(new WelcomeLine(key, SecretaryRecruitCatalog.fill(
                    i == 0 ? SecretaryRecruitCatalog.aloneWord(key) : SecretaryRecruitCatalog.firstWord(key), names.get(key))));
            welcomes.add(new Welcome(key, names.get(key), day, lines));
        }
        return welcomes.subList(Math.max(0, welcomes.size() - 2), welcomes.size());
    }

    /** 문자 목록에 표시할, 지금 축하할 수 있는 비서와 그 일. company는 이미 읽어 둔 회사이고 없으면 찾는다. */
    public Map<String, Occasion> celebrations(Player player, PlayerCompany company, List<OwnedSecretary> joined) {
        PlayerCompany found = company != null ? company : playerCompanyRepository.findByPlayer(player).orElse(null);
        return found == null ? Map.of() : celebrationService.open(found, joined, player.getElapsedDays());
    }

    private Contact contact(Player player, SecretaryBond bond, SecretaryProfileService.Presentation profile) {
        boolean unread = greetingWaiting(player, bond);
        boolean canPropose = bond.isMet() && bond.isReadyToJoin();
        Text last = null;
        if (bond.getTextCount() > 0) {
            last = SecretaryRecruitCatalog.preJoinTexts(bond.getSecretaryKey()).get(bond.getTextCount() - 1);
        } else if (unread || bond.getGreetingCount() > 0) {
            last = SecretaryRecruitCatalog.greetings().get(Math.max(0, bond.getGreetingCount() - 1));
        }
        String preview = last == null ? "아직 나눈 문자가 없습니다" : SecretaryRecruitCatalog.fill(last.theirs(), profile.name());
        return new Contact(profile.key(), profile.name(), profile.imagePath(),
                canPropose ? "합류를 제안할 수 있음" : "아직 합류 전", preview, unread);
    }

    @Transactional(readOnly = true)
    public Chat chat(long playerId, String key) {
        return chat(playerRepository.findById(playerId).orElseThrow(), key);
    }

    /** 합류하기 전의 다음 문자를 보낸다. */
    @Transactional
    public Result talk(long playerId, String key) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        SecretaryBond bond = recruitService.bonds(player).get(key);
        TalkState state = talkState(player, bond, joined(player, key) != null);
        if (!state.available()) {
            return new Result(false, state.waitDays() > 0 ? state.waitDays() + "일 뒤에 다시 이야기할 수 있습니다" : "지금은 나눌 이야기가 없습니다",
                    List.of(), false, chat(player, key));
        }
        bond = recruitService.savedBond(player, key);
        int today = player.getElapsedDays();
        Text text;
        boolean theirsAlreadyShown = false;
        if (!bond.isMet()) {
            text = SecretaryRecruitCatalog.greetings().get(bond.getGreetingCount());
            theirsAlreadyShown = bond.getGreetingCount() == 0;
            if (theirsAlreadyShown) {
                messageRepository.save(SecretaryMessage.text(player, key, null, text.theirs()));
                messageRepository.save(SecretaryMessage.text(player, key, text.mine(), null));
            } else {
                messageRepository.save(SecretaryMessage.text(player, key, text.mine(), text.theirs()));
            }
            bond.recordGreeting(today);
        } else {
            text = SecretaryRecruitCatalog.preJoinTexts(key).get(bond.getTextCount());
            messageRepository.save(SecretaryMessage.text(player, key, text.mine(), text.theirs()));
            bond.recordText(today);
            if (state.last()) {
                recruitService.openJoinScene(player, key);
            } else {
                bond.addAffinityExperience(TEXT_EXPERIENCE);
            }
        }
        String name = name(player, key);
        List<Message> added = new ArrayList<>();
        added.add(bubble(true, text.mine(), name, today));
        if (!theirsAlreadyShown) {
            added.add(bubble(false, text.theirs(), name, today));
        }
        return new Result(true, "", added, state.last(), chat(player, key));
    }

    /** 선물은 한 번에 하나, 같은 사람에게 5일에 한 번이다. */
    @Transactional
    public Result giveGift(long playerId, String key, String giftKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedSecretary secretary = joined(player, key);
        SecretaryBond bond = recruitService.bonds(player).get(key);
        GiftState state = giftState(player, bond, secretary);
        if (!state.available()) {
            return new Result(false, state.reason().isBlank() ? "지금은 선물할 수 없습니다" : "지금은 선물할 수 없습니다 · " + state.reason(),
                    List.of(), false, chat(player, key));
        }
        if (state.options().stream().noneMatch(option -> option.key().equals(giftKey))) {
            return new Result(false, "지금 줄 수 있는 선물이 아닙니다", List.of(), false, chat(player, key));
        }
        GiftItemSpec gift = giftItemCatalog.find(giftKey).orElseThrow();
        if (!player.spendCash(gift.price())) {
            return new Result(false, "현금이 부족합니다", List.of(), false, chat(player, key));
        }
        String reaction = reaction(player, key, giftKey, secretary != null);
        int before = secretary == null ? bond.getAffinity() : secretary.getAffinity();
        bond = recruitService.savedBond(player, key);
        bond.recordGift(player.getElapsedDays());
        if (secretary == null) {
            bond.addAffinityExperience(gift.affinityExperience());
        } else {
            secretary.addAffinityExperience(gift.affinityExperience());
        }
        int after = secretary == null ? bond.getAffinity() : secretary.getAffinity();
        messageRepository.save(SecretaryMessage.gift(player, key, giftKey, reaction));
        String name = name(player, key);
        monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.BUILDING_BUY, "비서 선물", -gift.price(), 0, gift.name(),
                name + " · 호감도 " + before + (after == before ? "" : " → " + after)));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(
                player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
        int today = player.getElapsedDays();
        boolean scene = secretary != null && recruitService.openFoundingScene(player);
        return new Result(true, "", List.of(giftBubble(gift, today), bubble(false, reaction, name, today)), scene, chat(player, key));
    }

    /** 회사를 세운 뒤 생일이나 회사의 큰 순간을 축하한다. 생일에만 선물을 고른다. */
    @Transactional
    public Result celebrate(long playerId, String key, String occasionId, String giftKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedSecretary secretary = joined(player, key);
        Occasion occasion = occasion(player, secretary);
        if (occasion == null || !occasion.id().equals(occasionId)) {
            return new Result(false, "지금은 축하할 일이 없습니다", List.of(), false, chat(player, key));
        }
        GiftItemSpec gift = null;
        if (occasion.birthday()) {
            gift = giftItemCatalog.birthdayItems().stream().filter(item -> item.key().equals(giftKey)).findFirst().orElse(null);
            if (gift == null) {
                return new Result(false, "지금 줄 수 있는 선물이 아닙니다", List.of(), false, chat(player, key));
            }
        }
        String reaction = celebrationService.reaction(key, occasion, giftKey);
        String words = gift == null ? SecretaryCelebrationService.words(occasion) : null;
        secretary.recordCelebration(occasion.id());
        secretary.addCompanyTrust(SecretaryCelebrationService.TRUST);
        messageRepository.save(gift == null ? SecretaryMessage.text(player, key, words, reaction)
                : SecretaryMessage.gift(player, key, giftKey, reaction));
        String name = name(player, key);
        int today = player.getElapsedDays();
        return new Result(true, "", List.of(gift == null ? bubble(true, words, name, today) : giftBubble(gift, today),
                bubble(false, reaction, name, today)), false, chat(player, key));
    }

    private Occasion occasion(Player player, OwnedSecretary secretary) {
        return secretary == null ? null : playerCompanyRepository.findByPlayer(player)
                .map(company -> celebrationService.open(company, secretary, player.getElapsedDays()))
                .orElse(null);
    }

    private Celebration celebration(Player player, OwnedSecretary secretary) {
        Occasion occasion = occasion(player, secretary);
        return occasion == null ? null : new Celebration(occasion.id(), occasion.title(), occasion.daysLeft(),
                occasion.birthday() ? giftItemCatalog.birthdayItems().stream()
                        .map(gift -> new GiftView(gift.key(), gift.name(), gift.imagePath())).toList() : List.of());
    }

    /** 처음 받는 선물에는 그 선물의 반응을, 다시 받으면 짧은 반응을 돌아가며 보낸다. */
    private String reaction(Player player, String key, String giftKey, boolean joined) {
        List<SecretaryMessage> gifts = messageRepository.findByPlayerAndSecretaryKeyOrderById(player, key).stream()
                .filter(message -> message.getGiftKey() != null)
                .toList();
        if (!joined) {
            List<String> lines = SecretaryRecruitCatalog.preJoinGiftReactions(key);
            return lines.get(gifts.size() % lines.size());
        }
        String first = SecretaryRecruitCatalog.giftReaction(key, giftKey);
        if (gifts.stream().noneMatch(message -> first.equals(message.getTheirs()))) {
            return first;
        }
        List<String> repeats = SecretaryRecruitCatalog.repeatGiftReactions(key);
        long used = gifts.stream().filter(message -> repeats.contains(message.getTheirs())).count();
        return repeats.get((int) (used % repeats.size()));
    }

    private Chat chat(Player player, String key) {
        OwnedSecretary secretary = joined(player, key);
        SecretaryBond bond = recruitService.bonds(player).get(key);
        String name = name(player, key);
        List<Message> messages = new ArrayList<>();
        for (SecretaryMessage message : messageRepository.findByPlayerAndSecretaryKeyOrderById(player, key)) {
            if (message.getGiftKey() != null) {
                messages.add(giftBubble(giftItemCatalog.find(message.getGiftKey()).orElseThrow(), message.getElapsedDay()));
            } else if (message.getMine() != null) {
                messages.add(bubble(true, message.getMine(), name, message.getElapsedDay()));
            }
            if (message.getTheirs() != null) {
                messages.add(bubble(false, message.getTheirs(), name, message.getElapsedDay()));
            }
        }
        if (secretary == null && greetingWaiting(player, bond)) {
            messages.add(bubble(false, SecretaryRecruitCatalog.greetings().getFirst().theirs(), name, GREETING_START_DAY));
        }
        return new Chat(key, name, secretary != null, bond.isMet(), secretary != null && secretary.isOnLeave(),
                player.getElapsedDays(),
                secretary == null ? bond.getAffinity() : secretary.getAffinity(),
                secretary == null ? bond.getAffinityExperience() : secretary.getAffinityExperience(),
                secretary == null ? bond.getRequiredAffinityExperience() : secretary.getRequiredAffinityExperience(),
                secretary == null ? 0 : secretary.getProficiency(),
                messages,
                talkState(player, bond, secretary != null),
                giftState(player, bond, secretary),
                celebration(player, secretary));
    }

    private TalkState talkState(Player player, SecretaryBond bond, boolean joined) {
        int today = player.getElapsedDays();
        if (joined || (!bond.isMet() && !FRIEND_KEY.equals(bond.getSecretaryKey()))) {
            return TalkState.HIDDEN;
        }
        if (!bond.isMet()) {
            if (bond.getGreetingCount() >= SecretaryRecruitCatalog.greetings().size()) {
                return TalkState.HIDDEN;
            }
            int wait = bond.getGreetingCount() == 0 ? Math.max(0, GREETING_START_DAY - today) : bond.textWaitDays(today);
            return new TalkState(true, wait == 0, wait, bond.getGreetingCount() == 0 ? "답장하기" : "대화하기", false);
        }
        int size = SecretaryRecruitCatalog.preJoinTexts(bond.getSecretaryKey()).size();
        if (bond.getTextCount() >= size) {
            return TalkState.HIDDEN;
        }
        if (bond.getTextCount() == size - 1) {
            return new TalkState(true, bond.isReadyToJoin(), 0,
                    bond.isReadyToJoin() ? "같이 일하자고 말하기" : "호감도 5에 이어집니다", true);
        }
        // 호감도 5가 되면 남은 이야기는 기다리지 않고 이어서 나눈다.
        int wait = bond.isReadyToJoin() ? 0 : bond.textWaitDays(today);
        return new TalkState(true, wait == 0, wait, "대화하기", false);
    }

    private GiftState giftState(Player player, SecretaryBond bond, OwnedSecretary secretary) {
        boolean joined = secretary != null;
        if (!joined && !bond.isMet()
                || joined && secretary.getAffinity() >= MAX_AFFINITY
                || playerCompanyRepository.findByPlayer(player).isPresent()) {
            return GiftState.HIDDEN;
        }
        if (joined && secretary.isOnLeave()) {
            return new GiftState(true, false, 0, "휴직 중", List.of());
        }
        if (!joined && bond.isReadyToJoin()) {
            return new GiftState(true, false, 0, "합류한 뒤에", List.of());
        }
        List<GiftOption> options = (joined ? giftItemCatalog.usableAt(secretary.getAffinity())
                : giftItemCatalog.find(PRE_JOIN_GIFT).stream().toList()).stream()
                .map(gift -> new GiftOption(gift.key(), gift.name(), gift.imagePath(), gift.price(), moneyText.format(gift.price()),
                        gift.affinityExperience(), player.getCash() >= gift.price()))
                .toList();
        int wait = bond.giftWaitDays(player.getElapsedDays());
        return new GiftState(true, wait == 0, wait, wait == 0 ? "" : wait + "일 뒤", options);
    }

    private boolean greetingWaiting(Player player, SecretaryBond bond) {
        return FRIEND_KEY.equals(bond.getSecretaryKey()) && !bond.isMet() && bond.getGreetingCount() == 0
                && player.getElapsedDays() >= GREETING_START_DAY;
    }

    private OwnedSecretary joined(Player player, String key) {
        return ownedSecretaryRepository.findByPlayerAndSecretaryKey(player, key).orElse(null);
    }

    private Map<String, String> names(Player player) {
        return profileService.presentations(player.getId()).stream()
                .collect(Collectors.toMap(SecretaryProfileService.Presentation::key, SecretaryProfileService.Presentation::name));
    }

    private String name(Player player, String key) {
        return profileService.presentations(player.getId()).stream()
                .filter(profile -> profile.key().equals(key))
                .findFirst().orElseThrow().name();
    }

    private static Message bubble(boolean me, String text, String name, int day) {
        return new Message(me, SecretaryRecruitCatalog.fill(text, name), null, day);
    }

    private static Message giftBubble(GiftItemSpec gift, int day) {
        return new Message(true, null, new GiftView(gift.key(), gift.name(), gift.imagePath()), day);
    }

    public record Contact(String key, String name, String avatar, String status, String preview, boolean unread) {}

    public record Preview(String text, int day) {}

    /** lines의 마지막은 새로 들어온 사람의 첫마디다. */
    public record Welcome(String key, String name, int day, List<WelcomeLine> lines) {}

    public record WelcomeLine(String key, String text) {}

    public record Chat(String key, String name, boolean joined, boolean met, boolean onLeave, int today,
                       int affinity, int experience, int required, int proficiency,
                       List<Message> messages, TalkState talk, GiftState gift, Celebration celebration) {}

    /** 회사를 세운 뒤 지금 축하할 일. 없으면 null이고, 생일이 아니면 gifts가 비어 있다. */
    public record Celebration(String id, String title, int daysLeft, List<GiftView> gifts) {}

    public record Message(boolean me, String text, GiftView gift, int day) {}

    public record GiftView(String key, String name, String image) {}

    public record TalkState(boolean visible, boolean available, int waitDays, String label, boolean last) {
        static final TalkState HIDDEN = new TalkState(false, false, 0, "", false);
    }

    public record GiftState(boolean visible, boolean available, int waitDays, String reason, List<GiftOption> options) {
        static final GiftState HIDDEN = new GiftState(false, false, 0, "", List.of());
    }

    public record GiftOption(String key, String name, String image, long price, String priceText, int experience, boolean affordable) {}

    /** added는 방금 생긴 말풍선, scene은 답장 뒤에 이야기 창(합류, 기업 조건 충족)이 뜨는지를 알린다. */
    public record Result(boolean ok, String notice, List<Message> added, boolean scene, Chat chat) {}
}
