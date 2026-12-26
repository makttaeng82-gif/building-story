package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.service.CompanyAccessService;
import com.game.buildingstory.service.CompanyFoundationStoryService;

import java.util.List;

/**
 * 제1막·제2막 창업 이야기 3종(지원금 미팅, 여의도 소문, AI 기업 설립 제안) 장면에 보여 줄 내용.
 *
 * <p>effectKey로 판별하므로, 옛 저장파일에 글자 imageLabel로 남아 있던 진행 중 이벤트도 그대로 새 장면으로 열린다.</p>
 */
public record FoundingStorySceneView(
        long eventId,
        String kind,
        String kicker,
        String title,
        String body,
        String imagePath,
        String lightsPath,
        List<Fact> facts,
        String primaryLabel,
        String secondaryLabel
) {
    public record Fact(String label, String value, String detail) {}

    /** 창업 이야기 3종 이벤트가 아니면 null. */
    static FoundingStorySceneView of(GameEvent event) {
        if (event == null || event.getEffectKey() == null) {
            return null;
        }
        String effect = event.getEffectKey();
        if (CompanyAccessService.FOUNDATION_UNLOCK_EFFECT.equals(effect)) {
            return new FoundingStorySceneView(
                    event.getId(),
                    "PROPOSAL",
                    "제2막 · AI 기업 설립 제안",
                    event.getTitle(),
                    event.getBody(),
                    "/assets/hq/hq-lv1.png",
                    "/assets/hq/lights/hq-lv1.webp",
                    List.of(
                            new Fact("열리는 기능", "기업 설립 · 관리직원 인계", "6개 도시 관리직원 메뉴와 기업 설립 화면이 열립니다"),
                            new Fact("설립 조건", "비서 6명 30/30 · 6개 도시 인계", "모든 비서가 급여 정상 상태여야 합니다"),
                            new Fact("초기 출자금", "최소 1,500억원", "본사 사옥 포함 개인 자본으로 출자합니다")
                    ),
                    event.getActionLabel(),
                    null
            );
        }
        if (CompanyFoundationStoryService.EFFECT_SEOUL3_GRANT.equals(effect)) {
            return new FoundingStorySceneView(
                    event.getId(),
                    "SEOUL3_GRANT",
                    "제1막 · 잠실 연구팀 미팅",
                    "연구원들과의 미팅 · 정부 지원금 100억",
                    event.getBody(),
                    "/assets/buildings/seoul-3.jpg",
                    "/assets/buildings/lights/seoul-3.webp",
                    List.of(
                            new Fact("혁신 과제 채택", "정부 창업 지원금 100억원", "확인 시 개인 현금으로 1회 지급됩니다"),
                            new Fact("미팅 장소", "잠실 중형 비즈니스타워", "실제 임대·상권 데이터 기반 AI 플랫폼 구상"),
                            new Fact("다음 준비", "여의도 4호 확보 · 비서 30/30", "서울 4호를 확보하면 설립 제안 카운트다운이 시작됩니다")
                    ),
                    event.getActionLabel(),
                    null
            );
        }
        if (CompanyFoundationStoryService.EFFECT_D90_RUMOR.equals(effect)) {
            return new FoundingStorySceneView(
                    event.getId(),
                    "D90_RUMOR",
                    "제2막 · 언론 대응 선택",
                    "여의도 AI 프로젝트 루머",
                    event.getBody(),
                    "/assets/buildings/seoul-4.jpg",
                    "/assets/buildings/lights/seoul-4.webp",
                    List.of(
                            new Fact("공개 티저", "기대감 선점", "사전 공개 티저로 업계의 관심을 모으며 출범합니다"),
                            new Fact("비밀 유지", "깜짝 발표", "철저한 보안 속에 준비를 마친 뒤 출범을 알립니다")
                    ),
                    event.getActionLabel(),
                    "비밀 유지 후 깜짝 발표"
            );
        }
        return null;
    }
}
