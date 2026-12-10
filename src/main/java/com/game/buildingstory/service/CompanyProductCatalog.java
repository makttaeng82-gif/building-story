package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 기업별 대표 제품과 매출 비중. 제품 구성은 분기 성장률에 소폭 반영된다. */
@Component
public class CompanyProductCatalog {
    public enum Lifecycle {
        GROWTH("성장", 300),
        MATURE("성숙", 0),
        DECLINE("단종", -300);

        private final String label;
        private final int growthBasisPoints;

        Lifecycle(String label, int growthBasisPoints) {
            this.label = label;
            this.growthBasisPoints = growthBasisPoints;
        }

        public String label() {
            return label;
        }

        public int growthBasisPoints() {
            return growthBasisPoints;
        }
    }

    public record Product(String name, String category, int revenueShareBasisPoints, Lifecycle lifecycle) {
        public int sharePercent() {
            return Math.round(revenueShareBasisPoints / 100f);
        }
    }

    private static Product p(String name, String category, int sharePercent, Lifecycle lifecycle) {
        return new Product(name, category, sharePercent * 100, lifecycle);
    }

    private static final Map<String, List<Product>> PRODUCTS = Map.ofEntries(
            Map.entry("bytecore", List.of(p("세이프뷰 2.0", "산업안전 관제", 60, Lifecycle.GROWTH),
                    p("비전체크", "품질검사", 40, Lifecycle.MATURE))),
            Map.entry("neonsoft", List.of(p("네온웍스", "업무 플랫폼", 55, Lifecycle.MATURE),
                    p("네온AI", "생성형 AI", 45, Lifecycle.GROWTH))),
            Map.entry("cloudnine", List.of(p("나인GPU", "AI 연산", 60, Lifecycle.GROWTH),
                    p("나인스택", "모델 플랫폼", 40, Lifecycle.GROWTH))),
            Map.entry("freshmill", List.of(p("프레시밀 밀키트", "간편식", 55, Lifecycle.GROWTH),
                    p("냉장 간편식", "냉장 유통", 45, Lifecycle.MATURE))),
            Map.entry("goldenfood", List.of(p("골든키친", "외식 브랜드", 50, Lifecycle.MATURE),
                    p("골든델리", "가공식품", 50, Lifecycle.DECLINE))),
            Map.entry("dailybrew", List.of(p("데일리브루 원두", "원두 납품", 60, Lifecycle.MATURE),
                    p("무인 카페", "가맹점", 40, Lifecycle.GROWTH))),
            Map.entry("marketway", List.of(p("마켓웨이 직거래", "지역 유통", 45, Lifecycle.GROWTH),
                    p("물류 대행", "물류", 55, Lifecycle.MATURE))),
            Map.entry("quickbox", List.of(p("퀵박스 당일배송", "당일배송", 60, Lifecycle.MATURE),
                    p("새벽배송", "신선배송", 40, Lifecycle.GROWTH))),
            Map.entry("hubstore", List.of(p("허브몰", "온라인몰", 60, Lifecycle.MATURE),
                    p("허브광고", "광고", 40, Lifecycle.GROWTH))),
            Map.entry("ironworks", List.of(p("아이언강재", "산업용 강재", 70, Lifecycle.MATURE),
                    p("플랜트설비", "대형 설비", 30, Lifecycle.DECLINE))),
            Map.entry("motorline", List.of(p("모터라인 구동모듈", "구동장치", 60, Lifecycle.MATURE),
                    p("전동화부품", "부품", 40, Lifecycle.GROWTH))),
            Map.entry("nextchem", List.of(p("넥스트캐소드", "배터리 소재", 55, Lifecycle.GROWTH),
                    p("재활용 소재", "재활용", 45, Lifecycle.GROWTH))),
            Map.entry("signalnet", List.of(p("시그널넷 전용회선", "기업 회선", 65, Lifecycle.MATURE),
                    p("5G 산업망", "산업 통신", 35, Lifecycle.GROWTH))),
            Map.entry("bluewave", List.of(p("블루웨이브 통신", "무선통신", 60, Lifecycle.MATURE),
                    p("미디어 구독", "구독", 40, Lifecycle.GROWTH))),
            Map.entry("linktel", List.of(p("링크텔 알뜰폰", "알뜰통신", 70, Lifecycle.MATURE),
                    p("도심 특화망", "특화망", 30, Lifecycle.GROWTH))),
            Map.entry("corevision", List.of(p("세이프뷰", "산업안전 AI", 60, Lifecycle.GROWTH),
                    p("비전체크", "영상 분석", 40, Lifecycle.MATURE))),
            Map.entry("greentable", List.of(p("그린테이블 샐러드", "건강식", 55, Lifecycle.GROWTH),
                    p("저당 도시락", "간편식", 45, Lifecycle.GROWTH))),
            Map.entry("logibridge", List.of(p("로지허브", "물류 중개", 50, Lifecycle.GROWTH),
                    p("창고 대행", "창고 관리", 50, Lifecycle.MATURE))),
            Map.entry("hanbitrobotics", List.of(p("한빛 협동로봇", "협동로봇", 60, Lifecycle.GROWTH),
                    p("스마트팩토리", "자동화", 40, Lifecycle.GROWTH))),
            Map.entry("orbitalnet", List.of(p("오비탈 위성", "위성 통신", 55, Lifecycle.GROWTH),
                    p("원격 회선", "원격지 통신", 45, Lifecycle.MATURE))),
            Map.entry("dataforge", List.of(p("데이터포지 스토리지", "데이터 보관", 65, Lifecycle.MATURE),
                    p("라벨링", "데이터 가공", 35, Lifecycle.GROWTH))),
            Map.entry("wellnessfood", List.of(p("웰니스케어", "기능성 식품", 55, Lifecycle.GROWTH),
                    p("맞춤 영양", "구독", 45, Lifecycle.GROWTH))),
            Map.entry("metrocommerce", List.of(p("메트로마트", "생활 유통", 70, Lifecycle.MATURE),
                    p("식자재 공급", "식자재", 30, Lifecycle.MATURE))),
            Map.entry("solidcell", List.of(p("솔리드ESS", "전력저장", 55, Lifecycle.GROWTH),
                    p("배터리팩", "배터리 설비", 45, Lifecycle.MATURE))),
            Map.entry("skylink", List.of(p("스카이 전용망", "기업 전용망", 65, Lifecycle.MATURE),
                    p("AI 관제", "회선 관제", 35, Lifecycle.GROWTH))),
            Map.entry("cubelogic", List.of(p("큐브엣지", "AI 반도체", 55, Lifecycle.GROWTH),
                    p("큐브 컴파일러", "최적화 SW", 45, Lifecycle.GROWTH))),
            Map.entry("tastelab", List.of(p("테이스트 배양", "배양 단백질", 50, Lifecycle.GROWTH),
                    p("식품 소재", "소재", 50, Lifecycle.GROWTH))),
            Map.entry("pickandgo", List.of(p("픽앤고 배송", "즉시 배송", 55, Lifecycle.MATURE),
                    p("픽앤고 구독", "구독", 45, Lifecycle.GROWTH))),
            Map.entry("ecometal", List.of(p("에코메탈 재생금속", "재생금속", 60, Lifecycle.MATURE),
                    p("폐배터리 재활용", "재활용", 40, Lifecycle.GROWTH))),
            Map.entry("nexusmobile", List.of(p("넥서스 알뜰", "알뜰통신", 65, Lifecycle.MATURE),
                    p("기업 모바일", "기업 통신", 35, Lifecycle.GROWTH))),
            Map.entry("auroralabs", List.of(p("오로라비디오", "영상 생성", 55, Lifecycle.GROWTH),
                    p("오로라보이스", "음성 생성", 45, Lifecycle.GROWTH)))
    );

    public List<Product> products(String stockKey) {
        return PRODUCTS.getOrDefault(stockKey, List.of());
    }

    /** 제품 구성에 따른 연간 성장률 보정. ±300bp를 넘지 않는다. */
    public int growthAdjustmentBasisPoints(String stockKey) {
        int weighted = 0;
        for (Product product : products(stockKey)) {
            weighted += product.revenueShareBasisPoints() * product.lifecycle().growthBasisPoints() / 10_000;
        }
        return Math.clamp(weighted, -300, 300);
    }

    public int count() {
        return PRODUCTS.size();
    }
}