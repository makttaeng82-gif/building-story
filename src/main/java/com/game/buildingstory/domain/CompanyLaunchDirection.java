package com.game.buildingstory.domain;

/** 첫 제품의 개발 방향. 이름이 전략 노선 키와 같아 출시하면 그대로 노선이 된다. */
public enum CompanyLaunchDirection {
    FOUNDATION_MODEL("초격차 모델", "기술에서 앞서 이용자가 빨리 늡니다. 대신 장애가 잦습니다.",
            new CompanyLaunchProduct(15, 0, -5, 0, -5, 0),
            "똑똑한데, 자주 멈춰요.",
            new CompanyLaunchProduct(0, 0, 4, 0, 0, 0),
            new CompanyLaunchProduct(8, 0, 0, 0, 0, 0)),
    MASS_PLATFORM("대중 플랫폼", "프로 요금제에 필요한 완성도 40을 출시 때 채웁니다.",
            new CompanyLaunchProduct(-5, 5, 0, 0, 0, 3),
            "쓰기는 편한데, 답이 자주 틀려요.",
            new CompanyLaunchProduct(6, 0, 0, 0, 0, 0),
            new CompanyLaunchProduct(0, 4, 0, 0, 0, 0)),
    ENTERPRISE_TRUST("엔터프라이즈 신뢰", "장애가 적고, 첫 일반계약 고객이 바라는 안정성·보안성을 채웁니다.",
            new CompanyLaunchProduct(-10, 0, 5, 15, 0, 0),
            "믿음은 가는데, 똑똑하진 않아요.",
            new CompanyLaunchProduct(6, 0, 0, 0, 0, 0),
            new CompanyLaunchProduct(0, 0, 4, 0, 0, 0));

    private final String displayName;
    private final String promise;
    private final CompanyLaunchProduct effect;
    private final String testReaction;
    private final CompanyLaunchProduct weaknessFix;
    private final CompanyLaunchProduct strengthPush;

    CompanyLaunchDirection(
            String displayName, String promise, CompanyLaunchProduct effect, String testReaction,
            CompanyLaunchProduct weaknessFix, CompanyLaunchProduct strengthPush
    ) {
        this.displayName = displayName;
        this.promise = promise;
        this.effect = effect;
        this.testReaction = testReaction;
        this.weaknessFix = weaknessFix;
        this.strengthPush = strengthPush;
    }

    public String getDisplayName() { return displayName; }
    public String getPromise() { return promise; }
    public CompanyLaunchProduct getEffect() { return effect; }
    public String getTestReaction() { return testReaction; }

    public CompanyLaunchProduct effectOf(CompanyPrototypeResponse response) {
        return switch (response) {
            case FIX_WEAKNESS -> weaknessFix;
            case PUSH_STRENGTH -> strengthPush;
            case KEEP -> new CompanyLaunchProduct(0, 0, 0, 0, 0, 0);
        };
    }
}
