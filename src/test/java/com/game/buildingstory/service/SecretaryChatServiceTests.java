package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.OwnedGiftItem;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.OwnedGiftItemRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:secretary-chat-tests;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class SecretaryChatServiceTests {
    @Autowired private SecretaryChatService chats;
    @Autowired private SecretaryRecruitService recruit;
    @Autowired private SecretaryRecruitMigration migration;
    @Autowired private EventFlowService events;
    @Autowired private GiftItemCatalog gifts;
    @Autowired private PlayerRepository players;
    @Autowired private OwnedSecretaryRepository secretaries;
    @Autowired private PlayerCompanyRepository companies;
    @Autowired private OwnedGiftItemRepository oldGifts;
    @Autowired private GameEventRepository gameEvents;
    @Autowired private MockMvc mvc;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("chat-" + System.nanoTime(), "hash"));
        player.addCash(10_000_000_000L);
    }

    @Test
    void friendGreetsOnThirdDayAndNobodyElseIsInTheContacts() {
        assertThat(contacts()).singleElement().satisfies(contact -> {
            assertThat(contact.key()).isEqualTo("secretary-1");
            assertThat(contact.unread()).isFalse();
        });
        assertThat(chat("secretary-1").messages()).isEmpty();
        assertThat(chat("secretary-1").talk().waitDays()).isEqualTo(2);

        passDays(2);
        assertThat(contacts().getFirst().unread()).isTrue();
        assertThat(chat("secretary-1").messages()).singleElement()
                .satisfies(message -> assertThat(message.text()).startsWith("선배, 잘 지내시죠?"));

        var reply = chats.talk(player.getId(), "secretary-1");
        assertThat(reply.ok()).isTrue();
        assertThat(reply.added()).singleElement().satisfies(message -> assertThat(message.me()).isTrue());
        assertThat(reply.chat().messages()).hasSize(2);
        assertThat(contacts().getFirst().unread()).isFalse();
        assertThat(reply.chat().talk().waitDays()).isEqualTo(2);
        assertThat(reply.chat().gift().visible()).isFalse();
        assertThat(reply.chat().affinity()).isEqualTo(3);

        for (int i = 0; i < 2; i++) {
            passDays(2);
            assertThat(chats.talk(player.getId(), "secretary-1").added()).hasSize(2);
        }
        passDays(2);
        assertThat(chat("secretary-1").talk().visible()).isFalse();
        assertThat(chat("secretary-1").affinity()).isEqualTo(3);
        assertThat(chat("secretary-1").experience()).isZero();
    }

    @Test
    void strangersCannotBeTextedBeforeMeeting() {
        assertThat(chats.talk(player.getId(), "secretary-2").ok()).isFalse();
        assertThat(chats.giveGift(player.getId(), "secretary-2", "dessert").ok()).isFalse();
        assertThat(chat("secretary-2").messages()).isEmpty();
    }

    @Test
    void preJoinTextsOpenEveryTwoDaysAndGiveOneExperienceEach() {
        meet("secretary-2");
        assertThat(chats.talk(player.getId(), "secretary-2").ok()).isTrue();
        assertThat(chat("secretary-2").experience()).isEqualTo(1);
        assertThat(chats.talk(player.getId(), "secretary-2").ok()).isFalse();
        assertThat(chat("secretary-2").experience()).isEqualTo(1);
        passDays(1);
        assertThat(chat("secretary-2").talk().waitDays()).isEqualTo(1);
        passDays(1);
        assertThat(chats.talk(player.getId(), "secretary-2").ok()).isTrue();
    }

    @Test
    void fiveDessertsAndTextsLeadToTheJoinWindowInTwentyDays() {
        meet("secretary-2");
        int start = player.getElapsedDays();
        while (!chat("secretary-2").talk().last() || !chat("secretary-2").talk().available()) {
            chats.talk(player.getId(), "secretary-2");
            chats.giveGift(player.getId(), "secretary-2", "dessert");
            if (chat("secretary-2").affinity() < SecretaryBond.JOIN_AFFINITY) passDays(1);
            assertThat(player.getElapsedDays() - start).isLessThanOrEqualTo(20);
        }
        assertThat(chat("secretary-2").affinity()).isEqualTo(5);
        assertThat(chat("secretary-2").gift().available()).isFalse();
        assertThat(contacts()).anySatisfy(contact -> assertThat(contact.status()).isEqualTo("합류를 제안할 수 있음"));
        assertThat(secretaries.findByPlayerAndSecretaryKey(player, "secretary-2")).isEmpty();

        var last = chats.talk(player.getId(), "secretary-2");
        assertThat(last.scene()).isTrue();
        var window = gameEvents.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(window.getEffectKey()).isEqualTo("SECRETARY_SCENE:JOIN:secretary-2");
        assertThat(chats.talk(player.getId(), "secretary-2").ok()).isFalse();

        events.completeEvent(player.getId(), window.getId());
        var joined = chat("secretary-2");
        assertThat(joined.joined()).isTrue();
        assertThat(joined.affinity()).isEqualTo(5);
        assertThat(joined.talk().visible()).isFalse();
        assertThat(joined.messages()).isNotEmpty();
        assertThat(contacts()).noneMatch(contact -> contact.key().equals("secretary-2"));
    }

    @Test
    void onlyDessertBeforeJoiningThenOneOfThreeEveryFiveDays() {
        meet("secretary-3");
        assertThat(chat("secretary-3").gift().options()).extracting("key").containsExactly("dessert");
        assertThat(chats.giveGift(player.getId(), "secretary-3", "tumbler").ok()).isFalse();

        OwnedSecretary secretary = join("secretary-1", 11);
        long cash = player.getCash();
        assertThat(chat("secretary-1").gift().options()).extracting("key")
                .containsExactly("ink-set", "fountain-pen", "leather-diary");
        assertThat(chats.giveGift(player.getId(), "secretary-1", "dessert").ok()).isFalse();
        var given = chats.giveGift(player.getId(), "secretary-1", "fountain-pen");
        assertThat(given.ok()).isTrue();
        assertThat(cash - player.getCash()).isEqualTo(5_000_000L);
        assertThat(secretary.getAffinityExperience()).isEqualTo(10);
        assertThat(given.added().getFirst().gift().key()).isEqualTo("fountain-pen");

        assertThat(chats.giveGift(player.getId(), "secretary-1", "ink-set").ok()).isFalse();
        assertThat(player.getCash()).isEqualTo(cash - 5_000_000L);
        passDays(4);
        assertThat(chat("secretary-1").gift().reason()).isEqualTo("1일 뒤");
        passDays(1);
        assertThat(chats.giveGift(player.getId(), "secretary-1", "ink-set").ok()).isTrue();
    }

    @Test
    void repeatedGiftGetsShortReactionsInTurn() {
        join("secretary-1", 26);
        String first = give("secretary-1", "incentive");
        String second = give("secretary-1", "incentive");
        String third = give("secretary-1", "incentive");
        assertThat(first).isEqualTo(SecretaryRecruitCatalog.giftReaction("secretary-1", "incentive"));
        assertThat(second).isEqualTo(SecretaryRecruitCatalog.repeatGiftReactions("secretary-1").get(0));
        assertThat(third).isEqualTo(SecretaryRecruitCatalog.repeatGiftReactions("secretary-1").get(1));
    }

    @Test
    void giftsAreClosedOnLeaveAtMaximumWithoutMoneyAndAfterFounding() {
        OwnedSecretary secretary = join("secretary-1", 26);
        player.spendCash(player.getCash());
        assertThat(chat("secretary-1").gift().options()).allMatch(option -> !option.affordable());
        assertThat(chats.giveGift(player.getId(), "secretary-1", "incentive").notice()).contains("현금");
        assertThat(chat("secretary-1").gift().available()).isTrue();

        secretary.takeLeave();
        assertThat(chat("secretary-1").gift().reason()).isEqualTo("휴직 중");
        assertThat(chats.giveGift(player.getId(), "secretary-1", "incentive").ok()).isFalse();
        secretary.recordSalaryPaid();

        secretary.startAffinityAt(30);
        assertThat(chat("secretary-1").gift().visible()).isTrue();
        assertThat(chat("secretary-1").gift().available()).isFalse();
        assertThat(chat("secretary-1").gift().reason()).isEqualTo("완료");
        assertThat(chats.giveGift(player.getId(), "secretary-1", "incentive").ok()).isFalse();
        secretary.startAffinityAt(26);
        companies.save(new PlayerCompany(player, "테스트", "AI", 0L, 0L, 1_000_000L, player.getElapsedDays()));
        assertThat(chat("secretary-1").gift().visible()).isFalse();
        assertThat(chats.giveGift(player.getId(), "secretary-1", "incentive").ok()).isFalse();
    }

    @Test
    void lastGiftOpensTheFoundingWindowOnlyWhenProficiencyIsAlsoThirty() {
        OwnedSecretary secretary = join("secretary-1", 29);
        secretary.addAffinityExperience(secretary.getRequiredAffinityExperience() - 1);
        assertThat(chats.giveGift(player.getId(), "secretary-1", "family-trip").scene()).isFalse();
        assertThat(secretary.getAffinity()).isEqualTo(30);

        OwnedSecretary skilled = join("secretary-6", 29);
        skilled.setProficiencyForTest(30);
        skilled.addAffinityExperience(skilled.getRequiredAffinityExperience() - 1);
        assertThat(chats.giveGift(player.getId(), "secretary-6", "family-trip").scene()).isTrue();
        assertThat(gameEvents.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow().getEffectKey())
                .isEqualTo("SECRETARY_SCENE:READY:secretary-6");
    }

    @Test
    void newcomerIsWelcomedByUpToTwoEarlierSecretariesForThirtyDays() {
        recruit.join(player, "secretary-3");
        assertThat(welcomes()).singleElement().satisfies(welcome -> assertThat(welcome.lines()).singleElement()
                .satisfies(line -> assertThat(line.text()).startsWith("어, 제가 첫 멤버네요")));
        recruit.join(player, "secretary-1");
        recruit.join(player, "secretary-2");
        passDays(29);
        recruit.join(player, "secretary-4");

        assertThat(welcomes()).extracting(SecretaryChatService.Welcome::key).containsExactly("secretary-2", "secretary-4");
        assertThat(welcomes().getLast().lines()).extracting(SecretaryChatService.WelcomeLine::key)
                .containsExactly("secretary-1", "secretary-2", "secretary-4");
        passDays(1);
        assertThat(welcomes()).extracting(SecretaryChatService.Welcome::key).containsExactly("secretary-4");
    }

    @Test
    void joinedSecretaryKeepsTheLastTextInTheList() {
        meet("secretary-2");
        chats.talk(player.getId(), "secretary-2");
        String reaction = chats.giveGift(player.getId(), "secretary-2", "dessert").added().getLast().text();
        assertThat(previews()).isEmpty();
        recruit.join(player, "secretary-2");
        assertThat(previews().get("secretary-2").text()).isEqualTo(reaction);
        assertThat(previews().get("secretary-2").day()).isEqualTo(player.getElapsedDays());
    }

    @Test
    void giftPricesKeepTheOldCostPerExperience() {
        assertThat(gifts.all()).extracting(GiftItemSpec::key).containsExactlyElementsOf(SecretaryRecruitCatalog.GIFT_KEYS);
        for (int affinity = 1; affinity < 30; affinity++) {
            assertThat(gifts.usableAt(affinity)).hasSize(3);
            assertThat(gifts.usableAt(affinity).stream().map(gift -> gift.price() / gift.affinityExperience()).distinct()).hasSize(1);
        }
        assertThat(gifts.usableAt(30)).isEmpty();
    }

    @Test
    void birthdayGiftIsOnceAYearInTheBirthMonthAndTheWantedOneGetsASpecialReply() {
        OwnedSecretary secretary = join("secretary-1", 30);
        goTo(1, 3, 1);
        assertThat(chat("secretary-1").celebration()).isNull();
        found();
        var birthday = chat("secretary-1").celebration();
        assertThat(birthday.title()).isEqualTo("생일");
        assertThat(birthday.daysLeft()).isEqualTo(31);
        assertThat(birthday.gifts()).hasSize(6);
        assertThat(chat("secretary-1").gift().visible()).isFalse();
        assertThat(celebrate("secretary-1", birthday.id(), "dessert").ok()).isFalse();
        assertThat(celebrate("secretary-1", "IPO", null).ok()).isFalse();

        long cash = player.getCash();
        var result = celebrate("secretary-1", birthday.id(), "birthday-tea");
        assertThat(result.added()).extracting(SecretaryChatService.Message::text).last().asString().startsWith("앉으세요, 대표님.");
        assertThat(result.chat().celebration()).isNull();
        assertThat(player.getCash()).isEqualTo(cash);
        assertThat(secretary.getCompanyTrust()).isEqualTo(53);
        assertThat(celebrate("secretary-1", birthday.id(), "birthday-tea").ok()).isFalse();
        assertThat(secretary.getCompanyTrust()).isEqualTo(53);

        goTo(1, 4, 1);
        assertThat(celebrations()).isEmpty();
        goTo(2, 3, 31);
        var next = chat("secretary-1").celebration();
        assertThat(next.daysLeft()).isEqualTo(1);
        assertThat(celebrate("secretary-1", next.id(), "birthday-socks").added().getLast().text()).startsWith("생일이라고 챙겨 주셨으니");
    }

    @Test
    void companyMilestonesCanBeCelebratedOnceForThirtyDaysTheSoonestFirst() {
        join("secretary-2", 30);
        PlayerCompany company = found();
        assertThat(celebrations()).isEmpty();
        company.recordLaunch(player.getElapsedDays());
        passDays(29);
        company.recordListing(player.getElapsedDays());
        var launch = chat("secretary-2").celebration();
        assertThat(launch.id()).isEqualTo("FIRST_LAUNCH");
        assertThat(launch.daysLeft()).isEqualTo(1);
        assertThat(launch.gifts()).isEmpty();
        var result = celebrate("secretary-2", launch.id(), null);
        assertThat(result.added()).hasSize(2);
        assertThat(result.added().getLast().text()).startsWith("드디어 밖으로 나갔네요.");
        assertThat(result.chat().celebration().id()).isEqualTo("IPO");
        assertThat(celebrations().get("secretary-2").title()).isEqualTo("상장");
        passDays(30);
        assertThat(celebrations()).isEmpty();
        assertThat(celebrate("secretary-2", "IPO", null).ok()).isFalse();
    }

    @Test
    void oldGiftsAreRefundedOnceAtTheOldPrice() {
        long cash = player.getCash();
        oldGifts.save(new OwnedGiftItem(player, "coffee-beans", 3));
        oldGifts.save(new OwnedGiftItem(player, "incentive", 1));
        migration.refundOldGifts(player);
        assertThat(player.getCash() - cash).isEqualTo(50_450_000L);
        assertThat(oldGifts.findAll()).isEmpty();
        migration.refundOldGifts(player);
        assertThat(player.getCash() - cash).isEqualTo(50_450_000L);
    }

    @Test
    void apiNeedsLoginAndAKnownSecretary() throws Exception {
        meet("secretary-2");
        mvc.perform(get("/secretaries/secretary-2/chat")).andExpect(status().isUnauthorized());
        mvc.perform(get("/secretaries/secretary-9/chat").session(login())).andExpect(status().isNotFound());
        mvc.perform(get("/secretaries/secretary-2/chat").session(login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.talk.available").value(true))
                .andExpect(jsonPath("$.gift.options[0].priceText").value("45만원"));
        mvc.perform(post("/secretaries/secretary-2/chat/gift").param("giftKey", "dessert").session(login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.added[0].gift.key").value("dessert"))
                .andExpect(jsonPath("$.chat.gift.waitDays").value(5));
    }

    private MockHttpSession login() {
        var session = new MockHttpSession();
        session.setAttribute("PLAYER_ID", player.getId());
        return session;
    }

    private String give(String key, String gift) {
        var result = chats.giveGift(player.getId(), key, gift);
        assertThat(result.ok()).isTrue();
        passDays(5);
        return result.added().getLast().text();
    }

    private void meet(String key) {
        recruit.savedBond(player, key).meet(player.getElapsedDays());
    }

    private OwnedSecretary join(String key, int affinity) {
        OwnedSecretary secretary = recruit.join(player, key);
        secretary.startAffinityAt(affinity);
        return secretary;
    }

    private PlayerCompany found() {
        return companies.save(new PlayerCompany(player, "테스트", "AI", 0L, 0L, 1_000_000L, player.getElapsedDays()));
    }

    private SecretaryChatService.Result celebrate(String key, String occasion, String gift) {
        return chats.celebrate(player.getId(), key, occasion, gift);
    }

    private Map<String, SecretaryCelebrationService.Occasion> celebrations() {
        return chats.celebrations(player, null, secretaries.findByPlayerOrderById(player));
    }

    private void goTo(int year, int month, int day) {
        passDays(GameCalendar.elapsedDay(year, month, day) - player.getElapsedDays());
    }

    private void passDays(int days) {
        for (int i = 0; i < days; i++) player.advanceDay();
    }

    private SecretaryChatService.Chat chat(String key) {
        return chats.chat(player.getId(), key);
    }

    private List<SecretaryChatService.Welcome> welcomes() {
        return chats.welcomes(player, secretaries.findByPlayerOrderById(player));
    }

    private Map<String, SecretaryChatService.Preview> previews() {
        return chats.previews(player, secretaries.findByPlayerOrderById(player));
    }

    private List<SecretaryChatService.Contact> contacts() {
        return chats.contacts(player, secretaries.findByPlayerOrderById(player));
    }
}
