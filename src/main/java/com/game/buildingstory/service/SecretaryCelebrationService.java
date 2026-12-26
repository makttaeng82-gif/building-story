package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Celebration;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 회사를 세운 뒤의 축하 선물이다. 생일은 그 달 동안, 회사의 큰 순간은 30일 동안 한 번 전할 수 있다.
 *
 * <p>날짜는 회사와 비서에 남아 있어, 화면을 그릴 때 따로 조회하지 않는다.</p>
 */
@Service
public class SecretaryCelebrationService {
    static final int TRUST = 3;
    private static final int MILESTONE_DAYS = 30;

    private static final Map<String, Integer> BIRTH_MONTHS = Map.of(
            "secretary-1", 3, "secretary-2", 11, "secretary-3", 5,
            "secretary-4", 9, "secretary-5", 1, "secretary-6", 7);
    /** 문자로 받고 싶다고 말했던 선물. */
    private static final Map<String, String> FAVORITES = Map.of(
            "secretary-1", "birthday-tea", "secretary-2", "birthday-socks", "secretary-3", "birthday-candle",
            "secretary-4", "birthday-letter", "secretary-5", "birthday-pen", "secretary-6", "birthday-notebook");

    /** 지금 축하할 수 있는 비서와 그 일. 한 사람에 하나씩이고, 먼저 끝나는 일이 앞선다. */
    public Map<String, Occasion> open(PlayerCompany company, List<OwnedSecretary> secretaries, int today) {
        Map<String, Occasion> open = new LinkedHashMap<>();
        secretaries.forEach(secretary -> {
            Occasion occasion = open(company, secretary, today);
            if (occasion != null) {
                open.put(secretary.getSecretaryKey(), occasion);
            }
        });
        return open;
    }

    Occasion open(PlayerCompany company, OwnedSecretary secretary, int today) {
        return Stream.of(
                        birthday(secretary, today),
                        milestone(today, "FIRST_LAUNCH", "첫 서비스 출시", company.getLaunchedElapsedDay()),
                        milestone(today, "IPO", "상장", company.getListedElapsedDay()),
                        milestone(today, "HQ_MOVE", "사옥 이전", company.getHeadquartersMovedElapsedDay()))
                .filter(occasion -> occasion != null && !secretary.hasCelebrated(occasion.id()))
                .min(Comparator.comparingInt(Occasion::daysLeft))
                .orElse(null);
    }

    String reaction(String secretaryKey, Occasion occasion, String giftKey) {
        if (!occasion.birthday()) {
            return SecretaryRecruitCatalog.celebration(secretaryKey, occasion.id());
        }
        return SecretaryRecruitCatalog.celebration(secretaryKey, FAVORITES.get(secretaryKey).equals(giftKey)
                ? Celebration.BIRTHDAY_FAVORITE : Celebration.BIRTHDAY_OTHER);
    }

    static String words(Occasion occasion) {
        return switch (occasion.id()) {
            case "FIRST_LAUNCH" -> "우리 서비스가 드디어 나왔어. 같이 만들어 줘서 고마워.";
            case "IPO" -> "우리 회사가 상장했어. 여기까지 함께 와 줘서 고마워.";
            case "HQ_MOVE" -> "새 사옥으로 옮겼어. 그동안 고생 많았어.";
            default -> throw new IllegalArgumentException(occasion.id());
        };
    }

    private static Occasion birthday(OwnedSecretary secretary, int today) {
        int month = GameCalendar.month(today);
        if (BIRTH_MONTHS.get(secretary.getSecretaryKey()) != month) {
            return null;
        }
        return new Occasion("BIRTHDAY:" + GameCalendar.year(today), true, "생일",
                GameCalendar.daysInMonth(month) - GameCalendar.day(today) + 1);
    }

    private static Occasion milestone(int today, String id, String title, Integer day) {
        int left = day == null ? 0 : day + MILESTONE_DAYS - today;
        return left <= 0 ? null : new Occasion(id, false, title, left);
    }

    /** daysLeft는 오늘을 포함해 전할 수 있는 남은 날이다. */
    public record Occasion(String id, boolean birthday, String title, int daysLeft) {}
}
