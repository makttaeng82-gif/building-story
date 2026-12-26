package com.game.buildingstory.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
public class GiftItemCatalog {
    /*
     * 비서에게 줄 수 있는 선물 목록이다.
     *
     * 호감도 구간마다 가벼운 것, 보통, 특별한 것이 하나씩 있다. 경험치 1당 가격은 구간 안에서 같다.
     * SecretaryChatService가 이 목록을 보고 1:1 문자에서 줄 수 있는 선물을 고른다.
     */
    private final List<GiftItemSpec> items = List.of(
            new GiftItemSpec("dessert", "디저트", 450_000L, "/assets/shop/gift-dessert.webp", 1, 10, 3),
            new GiftItemSpec("coffee-beans", "고급 원두세트", 900_000L, "/assets/shop/gift-coffee-beans.webp", 1, 10, 6),
            new GiftItemSpec("tumbler", "텀블러", 1_500_000L, "/assets/shop/gift-tumbler.webp", 1, 10, 10),
            new GiftItemSpec("ink-set", "잉크 세트", 2_500_000L, "/assets/shop/gift-ink-set.webp", 11, 15, 5),
            new GiftItemSpec("fountain-pen", "만년필", 5_000_000L, "/assets/shop/gift-fountain-pen.webp", 11, 15, 10),
            new GiftItemSpec("leather-diary", "가죽 다이어리", 7_500_000L, "/assets/shop/gift-leather-diary.webp", 11, 15, 15),
            new GiftItemSpec("muffler", "머플러", 15_000_000L, "/assets/shop/gift-muffler.webp", 16, 20, 6),
            new GiftItemSpec("premium-perfume", "프리미엄 향수", 30_000_000L, "/assets/shop/gift-premium-perfume.webp", 16, 20, 12),
            new GiftItemSpec("leather-briefcase", "가죽 서류가방", 50_000_000L, "/assets/shop/gift-leather-briefcase.webp", 16, 20, 20),
            new GiftItemSpec("artwork", "예술 작품", 100_000_000L, "/assets/shop/gift-artwork.webp", 21, 25, 8),
            new GiftItemSpec("jewelry", "최고급 보석", 187_500_000L, "/assets/shop/gift-jewelry.webp", 21, 25, 15),
            new GiftItemSpec("luxury-watch", "고급 시계", 312_500_000L, "/assets/shop/gift-luxury-watch.webp", 21, 25, 25),
            new GiftItemSpec("family-trip", "가족 여행 상품권", 500_000_000L, "/assets/shop/gift-family-trip.webp", 26, 30, 10),
            new GiftItemSpec("incentive", "인센티브", 1_000_000_000L, "/assets/shop/gift-incentive.webp", 26, 30, 20),
            new GiftItemSpec("dedicated-car", "전용 차량", 1_500_000_000L, "/assets/shop/gift-dedicated-car.webp", 26, 30, 30)
    );

    /** 회사를 세운 뒤 생일에 고르는 선물. 값도 호감도 경험치도 없다. */
    private final List<GiftItemSpec> birthdayItems = List.of(
            birthday("birthday-tea", "함께 차 한 잔", "/assets/shop/gift-birthday-tea.webp"),
            birthday("birthday-socks", "편한 양말", "/assets/shop/gift-birthday-socks.webp"),
            birthday("birthday-candle", "예쁜 향초", "/assets/shop/gift-birthday-candle.webp"),
            birthday("birthday-letter", "편지 한 장", "/assets/shop/gift-birthday-letter.webp"),
            birthday("birthday-pen", "오래 쓸 만년필", "/assets/shop/gift-fountain-pen.webp"),
            birthday("birthday-notebook", "예쁜 노트", "/assets/shop/gift-birthday-notebook.webp"));

    private static GiftItemSpec birthday(String key, String name, String imagePath) {
        return new GiftItemSpec(key, name, 0L, imagePath, 0, 0, 0);
    }

    public List<GiftItemSpec> birthdayItems() {
        return birthdayItems;
    }

    public List<GiftItemSpec> all() {
        return items;
    }

    public List<GiftItemSpec> usableAt(int affinity) {
        return items.stream().filter(item -> item.usableAt(affinity)).toList();
    }

    public Optional<GiftItemSpec> find(String key) {
        return Stream.concat(items.stream(), birthdayItems.stream())
                .filter(item -> item.key().equals(key))
                .findFirst();
    }
}
