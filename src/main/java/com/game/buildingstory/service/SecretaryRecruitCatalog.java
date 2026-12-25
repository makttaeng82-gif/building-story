package com.game.buildingstory.service;

import java.util.List;
import java.util.Map;

/**
 * 비서 개편("한 명씩, 우리 팀")의 대사·장면·담당 도시·이름 조사 치환을 제공하는 카탈로그다.
 */
public final class SecretaryRecruitCatalog {

    public enum Stage { MEET, JOIN, READY }

    public enum Celebration {
        BIRTHDAY_FAVORITE,
        BIRTHDAY_OTHER,
        FIRST_LAUNCH,
        IPO,
        HQ_MOVE
    }

    public record Scene(String title, List<String> lines, String button) {}

    public record Text(String mine, String theirs) {}

    public static final List<String> SECRETARY_KEYS = List.of(
            "secretary-1", "secretary-2", "secretary-3",
            "secretary-4", "secretary-5", "secretary-6"
    );

    public static final List<String> GIFT_KEYS = List.of(
            "dessert", "coffee-beans", "tumbler",
            "ink-set", "fountain-pen", "leather-diary",
            "muffler", "premium-perfume", "leather-briefcase",
            "artwork", "jewelry", "luxury-watch",
            "family-trip", "incentive", "dedicated-car"
    );

    private static final Map<String, String> HOME_CITIES = Map.of(
            "secretary-1", "청주",
            "secretary-2", "세종",
            "secretary-3", "대전",
            "secretary-4", "부산",
            "secretary-5", "인천",
            "secretary-6", "서울"
    );

    private SecretaryRecruitCatalog() {
    }

    public static Scene scene(String secretaryKey, Stage stage) {
        Map<Stage, Scene> byStage = SecretaryRecruitLines.SCENES.get(secretaryKey);
        if (byStage == null || stage == null || !byStage.containsKey(stage)) {
            throw new IllegalArgumentException("Unknown secretary scene: " + secretaryKey + " / " + stage);
        }
        return byStage.get(stage);
    }

    public static List<Text> preJoinTexts(String secretaryKey) {
        List<Text> list = SecretaryRecruitLines.PRE_JOIN_TEXTS.get(secretaryKey);
        if (list == null) {
            throw new IllegalArgumentException("Unknown secretaryKey: " + secretaryKey);
        }
        return list;
    }

    public static List<Text> greetings() {
        return SecretaryRecruitLines.GREETINGS;
    }

    public static String welcome(String secretaryKey) {
        return require(SecretaryRecruitLines.WELCOMES, secretaryKey, "welcome");
    }

    public static String firstWord(String secretaryKey) {
        return require(SecretaryRecruitLines.FIRST_WORDS, secretaryKey, "firstWord");
    }

    public static String aloneWord(String secretaryKey) {
        return require(SecretaryRecruitLines.ALONE_WORDS, secretaryKey, "aloneWord");
    }

    public static List<String> preJoinGiftReactions(String secretaryKey) {
        List<String> list = SecretaryRecruitLines.PRE_JOIN_GIFT_REACTIONS.get(secretaryKey);
        if (list == null) {
            throw new IllegalArgumentException("Unknown secretaryKey: " + secretaryKey);
        }
        return list;
    }

    public static String giftReaction(String secretaryKey, String giftKey) {
        Map<String, String> byGift = SecretaryRecruitLines.GIFT_REACTIONS.get(secretaryKey);
        if (byGift == null || giftKey == null || !byGift.containsKey(giftKey)) {
            throw new IllegalArgumentException("Unknown gift reaction: " + secretaryKey + " / " + giftKey);
        }
        return byGift.get(giftKey);
    }

    public static List<String> repeatGiftReactions(String secretaryKey) {
        List<String> list = SecretaryRecruitLines.REPEAT_GIFT_REACTIONS.get(secretaryKey);
        if (list == null) {
            throw new IllegalArgumentException("Unknown secretaryKey: " + secretaryKey);
        }
        return list;
    }

    public static String celebration(String secretaryKey, Celebration occasion) {
        Map<Celebration, String> byOccasion = SecretaryRecruitLines.CELEBRATIONS.get(secretaryKey);
        if (byOccasion == null || occasion == null || !byOccasion.containsKey(occasion)) {
            throw new IllegalArgumentException("Unknown celebration: " + secretaryKey + " / " + occasion);
        }
        return byOccasion.get(occasion);
    }

    public static String celebration(String secretaryKey, String occasion) {
        if (occasion == null) {
            throw new IllegalArgumentException("Celebration occasion is null");
        }
        return celebration(secretaryKey, Celebration.valueOf(occasion.trim().toUpperCase()));
    }

    public static String homeCity(String secretaryKey) {
        return require(HOME_CITIES, secretaryKey, "homeCity");
    }

    public static String fill(String text, String name) {
        if (text == null) {
            return "";
        }
        String safeName = (name == null || name.isBlank()) ? "비서" : name.trim();
        boolean batchim = hasFinalConsonant(safeName);
        return text
                .replace("{이름이}", safeName + (batchim ? "이" : "가"))
                .replace("{이름은}", safeName + (batchim ? "은" : "는"))
                .replace("{이름을}", safeName + (batchim ? "을" : "를"))
                .replace("{이름의}", safeName + "의")
                .replace("{이름}", safeName);
    }

    private static boolean hasFinalConsonant(String word) {
        if (word.isEmpty()) {
            return false;
        }
        char last = word.charAt(word.length() - 1);
        if (last < 0xAC00 || last > 0xD7A3) {
            return false;
        }
        return (last - 0xAC00) % 28 != 0;
    }

    private static String require(Map<String, String> map, String key, String label) {
        String value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + label + " for " + key);
        }
        return value;
    }
}
