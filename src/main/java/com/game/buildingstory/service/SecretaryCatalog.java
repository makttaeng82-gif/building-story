package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class SecretaryCatalog {
    /*
     * 비서 원본 스펙 목록이다.
     *
     * 실제 보유 상태는 OwnedSecretary에 저장되고, 이름/출신/이미지/기본 능력 같은 변하지 않는 정보는 여기서 가져온다.
     */
    private static final String COMMON_EFFECT = "수리요청 자동확인";
    private static final String PROFICIENCY_BONUS = "자동확인 주기 30일 -> 7일";
    private static final String PROFICIENCY_DETAIL = "숙련도 1 기준 30일, 숙련도 30 기준 7일. 공식: 30 - floor((숙련도 - 1) * 23 / 29)";

    private final List<SecretarySpec> specs = List.of(
            new SecretarySpec("secretary-1", "설아름", "회사 후배", "/assets/secretaries/secretary-1.png", 190, 17_500_000L, 1, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 자동수리 수리비 감소", "0.2% · 1.5%", "호감도 1 기준 월세 0.2% 증가, 자동수리 수리비 1.5% 감소. 호감도 30 기준 월세 6% 증가, 자동수리 수리비 45% 감소.", "1월 3일 이벤트 후 입주 상태에서 영입 가능"),
            new SecretarySpec("secretary-2", "설하은", "연구원", "/assets/secretaries/secretary-2.png", 1_275, 17_500_000L, 8, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 퇴거확률 감소", "0.25% · 0.4%", "호감도 1 기준 월세 0.25% 증가, 퇴거확률 0.4% 감소. 호감도 30 기준 월세 7.5% 증가, 퇴거확률 12% 감소.", "세종 임차인 이벤트에서 영입 가능"),
            new SecretarySpec("secretary-3", "이다은", "공인중개사", "/assets/secretaries/secretary-3.png", 3_600, 17_500_000L, 11, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 입주확률 증가", "0.3% · 0.6%", "호감도 1 기준 월세 0.3% 증가, 입주확률 0.6% 증가. 호감도 30 기준 월세 9% 증가, 입주확률 18% 증가.", "대전 임차인 이벤트에서 영입 가능"),
            new SecretarySpec("secretary-4", "한아리", "세무사", "/assets/secretaries/secretary-4.png", 8_250, 17_500_000L, 17, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 자동수리 수리비 감소", "0.4% · 0.5%", "호감도 1 기준 월세 0.4% 증가, 자동수리 수리비 0.5% 감소. 호감도 30 기준 월세 12% 증가, 자동수리 수리비 15% 감소.", "부산 임차인 이벤트에서 영입 가능"),
            new SecretarySpec("secretary-5", "김채린", "재무설계사", "/assets/secretaries/secretary-5.png", 12_000, 17_500_000L, 22, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 건물대기시간 감소", "0.45% · 0.6%", "호감도 1 기준 월세 0.45% 증가, 건물대기시간 0.6% 감소. 호감도 30 기준 월세 13.5% 증가, 건물대기시간 18% 감소.", "인천 임차인 이벤트에서 영입 가능"),
            new SecretarySpec("secretary-6", "신수아", "변호사", "/assets/secretaries/secretary-6.png", 31_500, 17_500_000L, 27, COMMON_EFFECT, PROFICIENCY_BONUS, PROFICIENCY_DETAIL, "월세 증가 · 건물대기시간 감소", "0.5% · 1%", "호감도 1 기준 월세 0.5% 증가, 건물대기시간 1% 감소. 호감도 30 기준 월세 15% 증가, 건물대기시간 30% 감소.", "서울 임차인 이벤트에서 영입 가능")
    );

    public List<SecretarySpec> all() {
        return specs;
    }

    public Optional<SecretarySpec> find(String key) {
        return specs.stream()
                .filter(spec -> spec.key().equals(key))
                .findFirst();
    }
}
