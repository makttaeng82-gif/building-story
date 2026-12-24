package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContractType;

import java.util.List;

import static com.game.buildingstory.domain.CompanyCustomerContractType.LARGE;
import static com.game.buildingstory.domain.CompanyCustomerContractType.MIDSIZE;
import static com.game.buildingstory.domain.CompanyCustomerContractType.NORMAL;
import static com.game.buildingstory.domain.CompanyCustomerContractType.STRATEGIC;
import static com.game.buildingstory.domain.CompanyCustomerContractType.TRIAL;

/** 고객사마다 정해진 계약 조건과 월 이용료. 쉬운 고객부터 적는다. 고객사 수치는 모두 이 파일에서 맞춘다. */
public final class CompanyClientCatalog {
    /** 계약 중에는 안정성·보안성이 조건보다 이만큼 낮아져도 위반으로 보지 않는다. */
    static final int CONTRACT_TOLERANCE = 5;
    /** 고객사의 대주주이면 안정성·보안성 조건이 이만큼 낮아진다. */
    public static final int LARGE_SHAREHOLDER_REDUCTION = 5;
    /** 직접 고르지 않은 고객이 다시 제안하기까지 걸리는 개월 수. */
    static final int OFFER_COOLDOWN_MONTHS = 12;

    /** stockKey가 null이면 상장하지 않은 고객사다. feePercent는 월 구독 매출 대비 이용료 비율이다. */
    public record Client(
            String key, String clientName, String projectName, String stockKey, CompanyCustomerContractType type,
            int benchmark, int stability, int security, int feePercent
    ) {
    }

    private static final List<Client> CLIENTS = List.of(
            new Client("hanul-public", "한울리", "공공문서 분류 AI 구축", null, TRIAL, 180, 55, 40, 3),
            new Client("marketway-support", "마켓웨이", "고객상담 AI 구축", "marketway", TRIAL, 210, 62, 45, 4),
            new Client("ironworks-quality", "아이언웍스", "품질검사 지원 AI 구축", "ironworks", TRIAL, 230, 66, 48, 4),
            new Client("bytecore-knowledge", "바이트코어", "사내 지식검색 AI 구축", "bytecore", TRIAL, 250, 68, 52, 5),

            new Client("freshmeal-demand", "프레시밀", "생산·수요 최적화 AI 구축", "freshmill", NORMAL, 260, 68, 55, 6),
            new Client("quickbox-logistics", "퀵박스", "물류 수요예측 AI 구축", "quickbox", NORMAL, 340, 76, 58, 7),
            new Client("motorline-support", "모터라인", "정비 지식지원 AI 구축", "motorline", NORMAL, 430, 72, 64, 8),
            new Client("neonsoft-office", "네온소프트", "전사 업무자동화 AI 구축", "neonsoft", NORMAL, 520, 75, 70, 10),

            new Client("goldenfood-menu", "골든푸드", "외식 매장 수요·발주 AI 구축", "goldenfood", MIDSIZE, 560, 74, 68, 8),
            new Client("hubstore-recommend", "허브스토어", "온라인몰 상품 추천 AI 구축", "hubstore", MIDSIZE, 620, 80, 66, 9),
            new Client("signalnet-operations", "시그널넷", "기업 회선 장애예측 AI 구축", "signalnet", MIDSIZE, 680, 82, 72, 10),
            new Client("bluewave-care", "블루웨이브", "통신 고객센터 AI 구축", "bluewave", MIDSIZE, 760, 78, 76, 10),
            new Client("nextchem-lab", "넥스트켐", "배터리 소재 연구 AI 구축", "nextchem", MIDSIZE, 840, 76, 80, 11),
            new Client("cloudnine-platform", "클라우드나인", "클라우드 운영 자동화 AI 구축", "cloudnine", MIDSIZE, 940, 80, 78, 12),

            new Client("marketway-commerce-ai", "마켓웨이", "통합 유통 의사결정 AI 구축", "marketway", LARGE, 1_000, 80, 76, 10),
            new Client("ironworks-smart-factory", "아이언웍스", "전사 스마트팩토리 AI 구축", "ironworks", LARGE, 1_100, 84, 78, 11),
            new Client("hanul-national-ai", "한울리", "대규모 공공업무 AI 전환", null, LARGE, 1_200, 80, 84, 12),
            new Client("bytecore-global-knowledge", "바이트코어", "글로벌 사내 AI 플랫폼 구축", "bytecore", LARGE, 1_350, 84, 82, 13),

            new Client("neonsoft-alliance", "네온소프트", "차세대 업무 AI 공동사업", "neonsoft", STRATEGIC, 1_700, 84, 84, 12),
            new Client("ironworks-industrial-ai", "아이언웍스", "글로벌 산업 AI 표준 플랫폼", "ironworks", STRATEGIC, 1_900, 86, 84, 13),
            new Client("bytecore-sovereign-ai", "바이트코어", "글로벌 독립형 AI 연산망 구축", "bytecore", STRATEGIC, 2_150, 85, 86, 14),
            new Client("hanul-public-platform", "한울리", "국가 단위 공공 AI 플랫폼", null, STRATEGIC, 2_400, 86, 88, 15)
    );

    private CompanyClientCatalog() {
    }

    public static List<Client> clients() {
        return CLIENTS;
    }
}
