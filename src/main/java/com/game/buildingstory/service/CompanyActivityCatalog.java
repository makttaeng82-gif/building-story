package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 가격에 영향이 없는 기업 활동 문구를 업종별로 고른다. */
@Component
public class CompanyActivityCatalog {
    public record Template(String kind, String title, String body) {
    }

    public Template create(StockSpec spec, String city, Random random) {
        List<Template> pool = new ArrayList<>(industryTemplates(spec.industry()));
        pool.addAll(genericTemplates(city));
        return pool.get(random.nextInt(pool.size()));
    }

    private List<Template> industryTemplates(String industry) {
        return switch (industry) {
            case "IT" -> List.of(
                    new Template("채용", "개발 인력 12명 채용", "서버·AI 직군 채용을 시작했다. 다음 달부터 순차적으로 합류한다."),
                    new Template("제품", "신규 기능 베타 공개", "기업 고객을 대상으로 신규 기능의 베타 테스트를 시작했다."),
                    new Template("협력", "클라우드 파트너십 체결", "국내 클라우드 사업자와 공동 판매 협약을 맺었다."),
                    new Template("보안", "보안 인증 갱신", "정보보호 관리체계 인증을 갱신했다."));
            case "식품" -> List.of(
                    new Template("제품", "신제품 2종 출시", "여름 시즌을 겨냥한 신제품을 편의점 채널에 출시했다."),
                    new Template("설비", "생산라인 위생 점검", "정기 위생 점검을 마치고 가동을 재개했다."),
                    new Template("수상", "식품안전 인증 획득", "주력 제품이 국제 식품안전 인증을 받았다."),
                    new Template("품질", "원재료 검수 강화", "협력사 원재료 검수 기준을 강화했다."));
            case "유통" -> List.of(
                    new Template("매장", "신규 매장 오픈", "수도권 핵심 상권에 신규 매장을 열었다."),
                    new Template("협력", "입점사 확대", "신규 브랜드 20곳과 입점 계약을 체결했다."),
                    new Template("물류", "물류센터 자동화", "주문 처리 자동화 설비를 도입했다."),
                    new Template("서비스", "멤버십 개편", "등급별 혜택을 정리한 새 멤버십을 선보였다."));
            case "제조" -> List.of(
                    new Template("설비", "공장 증설 착공", "주력 제품 생산능력을 늘리기 위한 증설 공사를 시작했다."),
                    new Template("수상", "품질 인증 획득", "주요 납품 제품이 국제 품질 인증을 통과했다."),
                    new Template("협력", "부품 공급 계약", "완성차 업체와 부품 공급 계약을 맺었다."),
                    new Template("안전", "안전보건 점검", "전 생산라인의 안전보건 점검을 마쳤다."));
            case "통신" -> List.of(
                    new Template("제품", "요금제 개편", "소상공인 전용 요금제를 새로 출시했다."),
                    new Template("설비", "망 품질 개선", "수도권 일부 지역의 망 품질 개선 작업을 마쳤다."),
                    new Template("협력", "콘텐츠 제휴", "스포츠 콘텐츠 사업자와 제휴를 맺었다."),
                    new Template("서비스", "고객센터 개편", "상담 대기시간을 줄인 새 고객센터를 열었다."));
            default -> List.of();
        };
    }

    private List<Template> genericTemplates(String city) {
        return List.of(
                new Template("채용", "하반기 공개 채용", "다음 달까지 신입·경력 공개 채용을 진행한다."),
                new Template("사회공헌", "지역 환경 정화 활동", city + " 지역의 환경 정화 활동에 임직원이 참여했다."),
                new Template("인터뷰", "대표 인터뷰", "대표가 현지 매체와 인터뷰에서 중장기 계획을 밝혔다."),
                new Template("수상", "업계 어워드 수상", "업계 시상식에서 우수 기업상을 받았다."),
                new Template("행사", "협력사 간담회", "주요 협력사를 초청해 품질·납기 개선 방안을 논의했다."));
    }
}
