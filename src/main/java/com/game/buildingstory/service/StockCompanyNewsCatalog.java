package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.game.buildingstory.service.StockNewsCertainty.CONFIRMED;
import static com.game.buildingstory.service.StockNewsCertainty.OUTLOOK;
import static com.game.buildingstory.service.StockNewsCertainty.RUMOR;
import static com.game.buildingstory.service.StockNewsDirection.NEGATIVE;
import static com.game.buildingstory.service.StockNewsDirection.POSITIVE;

/** 기존 상장기업과 신규 상장 후보의 기업별 사건을 관리한다. */
@Component
public class StockCompanyNewsCatalog {
    static final String OWNER_RISK_FAMILY = "오너리스크";
    static final String CONTRACT_FAMILY = "수주";
    static final String OPERATIONS_FAMILY = "운영위험";
    static final String FINANCING_FAMILY = "재무";
    private static final Set<String> RETIRED_FAMILIES = Set.of(FINANCING_FAMILY, "경영권분쟁", "주주환원", "정책수혜");
    private final List<StockCompanyNewsDefinition> definitions;

    public StockCompanyNewsCatalog(StockCatalog stockCatalog) {
        List<CompanyProfile> profiles = List.of(
                profile("bytecore", "바이트코어", "IT",
                        "데이터센터용 칩 장기 공급계약 협의", "해외 데이터센터 운영사와 기업용 반도체 공급 조건을 협의 중인 것으로 알려졌다.",
                        "첨단 패키징 공정 수율 개선", "신규 패키징 공정의 수율이 목표 수준에 도달했다고 공시했다.",
                        "서버용 칩 결함 조사설", "일부 서버용 반도체의 결함 가능성을 조사한다는 제보가 시장에 퍼졌다.",
                        "차세대 생산라인 투자비 부담", "차세대 생산라인 증설에 필요한 자금을 차입으로 조달하는 방안을 검토하고 있다."),
                profile("neonsoft", "네온소프트", "IT",
                        "대기업 업무 플랫폼 전환 수주 추진", "대기업 계열사의 업무 플랫폼을 자사 클라우드로 전환하는 계약을 논의 중이다.",
                        "클라우드 운영 자동화 완료", "서버 배치와 장애 대응 절차를 자동화해 운영 인력을 효율화했다고 밝혔다.",
                        "핵심 고객 계약 갱신 지연설", "주요 고객사의 장기 소프트웨어 계약 갱신이 늦어지고 있다는 이야기가 나왔다.",
                        "해외 서비스 확장비용 증가", "해외 데이터센터와 현지 영업조직 구축비를 외부 자금으로 충당할 계획이다."),
                profile("cloudnine", "클라우드나인", "IT",
                        "AI 연산서비스 대형 예약계약 추진", "연구기관과 고성능 AI 연산자원 장기 예약계약을 협의하고 있다.",
                        "신형 가속기 전력효율 개선", "신형 연산 가속기의 전력당 처리량이 기존 제품을 웃돌았다고 발표했다.",
                        "AI 인프라 납품 일정 지연설", "핵심 장비 조달 문제로 대형 인프라 납품이 늦어질 수 있다는 소문이 확산됐다.",
                        "연구개발 차입 확대 가능성", "차세대 모델과 전용 장비 개발비를 마련하기 위해 추가 차입을 검토하고 있다."),
                profile("freshmill", "프레시밀", "식품",
                        "대형 급식업체 간편식 공급 협의", "전국 급식망에 냉장 간편식을 공급하는 계약을 협의 중인 것으로 알려졌다.",
                        "냉장 생산라인 폐기율 감소", "공정 개선으로 유통기한 내 폐기되는 제품 비율을 낮췄다고 밝혔다.",
                        "일부 냉장제품 회수 검토설", "특정 생산일자의 냉장제품을 대상으로 품질 확인이 진행 중이라는 제보가 나왔다.",
                        "신규 냉장물류센터 비용 부담", "신규 물류센터 건설비 일부를 장기 차입으로 조달할 계획이다."),
                profile("goldenfood", "골든푸드", "식품",
                        "외식 브랜드 해외 가맹계약 추진", "해외 유통사와 외식 브랜드 마스터프랜차이즈 계약을 논의하고 있다.",
                        "원재료 공동구매 체계 확대", "계열 브랜드의 원재료 구매를 통합해 매입단가를 낮췄다고 공시했다.",
                        "주력 가공식품 판매 둔화설", "주력 제품의 재주문 물량이 예상보다 적다는 유통업계 관측이 나왔다.",
                        "노후 공장 교체투자 부담", "생산설비 교체와 안전시설 보강에 필요한 자금을 차입으로 마련할 예정이다."),
                profile("dailybrew", "데일리브루", "식품",
                        "편의점 전용 원두 공급계약 협의", "대형 편의점 체인과 자체브랜드 원두 공급계약을 추진하고 있다.",
                        "소형 매장 표준화로 운영비 절감", "매장 장비와 메뉴를 표준화해 점포당 운영비를 낮췄다고 밝혔다.",
                        "신규 가맹점 폐점 증가설", "최근 출점한 일부 가맹점의 매출 부진과 폐점 가능성이 제기됐다.",
                        "직영점 확대자금 조달 부담", "핵심 상권 직영점 확보를 위해 단기 차입을 늘리는 방안을 검토하고 있다."),
                profile("marketway", "마켓웨이", "유통",
                        "공공 생필품 유통계약 추진", "지역 공공기관과 생필품 통합 유통계약을 협의하고 있다.",
                        "전국 물류망 통합배차 완료", "권역별 배차시스템을 통합해 공차 운행과 배송 지연을 줄였다고 발표했다.",
                        "대형 점포 매출 감소설", "일부 대형 점포의 방문객과 객단가가 동시에 낮아졌다는 관측이 나왔다.",
                        "노후 물류거점 재건축 부담", "핵심 물류거점 재건축 비용을 회사채와 장기 차입으로 조달할 계획이다."),
                profile("quickbox", "퀵박스", "유통",
                        "대형 온라인몰 당일배송 계약 협의", "대형 온라인몰의 수도권 당일배송 물량을 전담하는 계약을 추진 중이다.",
                        "도심 거점 분류시간 단축", "자동분류 장비 개선으로 주문 마감 이후 처리시간을 줄였다고 밝혔다.",
                        "배송기사 이탈 증가설", "일부 지역에서 배송기사 계약 해지가 늘고 있다는 현장 제보가 나왔다.",
                        "도심 물류거점 임차비 부담", "신규 도심 거점의 보증금과 설비비를 차입으로 조달하는 방안을 검토하고 있다."),
                profile("hubstore", "허브스토어", "유통",
                        "대형 브랜드 공식몰 입점 협의", "복수의 소비재 브랜드와 공식 온라인몰 입점 조건을 논의하고 있다.",
                        "광고 추천시스템 전환율 개선", "개인화 추천시스템 개편 이후 광고 구매전환율이 개선됐다고 발표했다.",
                        "판매자 정산 지연설", "일부 판매자의 정산일이 늦어졌다는 주장이 커뮤니티를 통해 확산됐다.",
                        "시장점유율 확보 마케팅비 부담", "신규 이용자 확보를 위한 마케팅비를 외부 조달자금으로 충당할 계획이다."),
                profile("ironworks", "아이언웍스", "제조",
                        "대형 플랜트용 강재 공급협의", "해외 플랜트 사업에 산업용 강재를 장기 공급하는 계약을 협의 중이다.",
                        "고로 에너지 사용량 절감", "공정 열회수 설비를 개선해 제품당 에너지 사용량을 낮췄다고 공시했다.",
                        "주요 설비 가동중단 조사설", "핵심 생산설비의 이상으로 정밀점검이 진행 중이라는 소문이 나왔다.",
                        "친환경 설비전환 자금 부담", "배출저감 설비와 전기로 전환에 필요한 자금을 장기 차입으로 마련할 예정이다."),
                profile("motorline", "모터라인", "제조",
                        "차세대 구동장치 공급계약 추진", "완성차 업체와 차세대 구동장치 장기 공급계약을 협상 중인 것으로 알려졌다.",
                        "부품 공용화로 생산비 절감", "차종별로 달랐던 핵심 부품을 공용화해 조달비와 조립시간을 줄였다고 밝혔다.",
                        "납품 부품 내구성 조사설", "일부 납품 부품의 내구성 기준을 재검토한다는 업계 제보가 나왔다.",
                        "해외 생산거점 증설 부담", "해외 조립공장 증설비를 현지 금융기관 차입으로 조달할 계획이다."),
                profile("nextchem", "넥스트켐", "제조",
                        "고밀도 배터리 소재 공동개발 추진", "배터리 제조사와 고밀도 양극재 공동개발 및 공급계약을 논의하고 있다.",
                        "촉매 회수공정 원가 절감", "희소금속 촉매 회수율을 높여 원재료 투입비를 줄였다고 발표했다.",
                        "시험생산 수율 부진설", "신규 배터리 소재의 시험생산 수율이 목표에 못 미친다는 소문이 확산됐다.",
                        "상업생산 설비투자 차입 부담", "연구단계 제품의 상업생산 설비를 마련하기 위해 대규모 차입을 검토하고 있다."),
                profile("signalnet", "시그널넷", "통신",
                        "공공기관 전용회선 계약협의", "복수의 공공기관과 전국 전용회선 통합계약을 논의하고 있다.",
                        "유선망 장애예측 시스템 도입", "장비 이상을 사전에 탐지하는 시스템으로 현장 출동비를 줄였다고 밝혔다.",
                        "노후 교환기 장애 조사설", "일부 지역 노후 교환기의 반복 장애를 조사 중이라는 제보가 나왔다.",
                        "전국 광망 교체비용 부담", "노후 광망과 교환설비 교체비를 장기 회사채로 조달할 계획이다."),
                profile("bluewave", "블루웨이브", "통신",
                        "미디어 결합요금제 제휴 추진", "대형 콘텐츠 사업자와 통신·미디어 결합상품 출시를 협의하고 있다.",
                        "기지국 전력관리 비용 절감", "트래픽에 따라 기지국 전력을 조절하는 시스템으로 운영비를 낮췄다고 발표했다.",
                        "가입자 순감 확대설", "주력 요금제의 번호이동 이탈이 예상보다 많다는 시장 관측이 나왔다.",
                        "콘텐츠 판권 확보비 부담", "장기 콘텐츠 판권 확보에 필요한 선급금을 외부 자금으로 조달할 계획이다."),
                profile("linktel", "링크텔", "통신",
                        "도심 특화망 운영계약 추진", "대형 복합시설의 전용 통신망을 운영하는 계약을 협의 중이다.",
                        "저가요금제 개통 자동화", "가입과 개통 절차를 자동화해 고객당 처리비용을 낮췄다고 밝혔다.",
                        "망 임차계약 조건 악화설", "핵심 통신망 임차단가가 크게 오를 수 있다는 업계 소문이 퍼졌다.",
                        "가입자 확보 보조금 부담", "신규 가입자 유치를 위한 단말기 지원비 일부를 단기 차입으로 충당할 계획이다."),
                profile("corevision", "코어비전", "IT",
                        "제조사 산업안전 AI 관제 계약 협의", "국내 대형 제조사와 공장 안전 관제 서비스 공급 계약을 논의 중인 것으로 알려졌다.",
                        "위험 감지 모델 오탐률 개선", "현장 영상 학습 데이터를 보강해 위험 감지 모델의 오탐률을 낮췄다고 밝혔다.",
                        "핵심 고객사 재계약 지연설", "주요 고객사의 관제 서비스 재계약 협상이 예상보다 늦어지고 있다는 제보가 나왔다.",
                        "AI 안전규제 인증비 부담", "안전 AI 규제 대응을 위한 인증·개발 비용을 외부 자금으로 충당할 계획이다."),
                profile("greentable", "그린테이블", "식품",
                        "대형 급식업체 건강식 공급 협의", "전국 급식망에 저당·고단백 간편식을 공급하는 계약을 논의 중이다.",
                        "냉장 유통 폐기율 감소", "발주·재고 연동을 개선해 냉장 제품 폐기율을 낮췄다고 밝혔다.",
                        "신제품 재주문 부진설", "신규 건강식 라인의 재주문 물량이 기대에 못 미친다는 유통업계 관측이 나왔다.",
                        "냉장 물류센터 투자 부담", "신규 냉장 물류센터 건설비를 장기 차입으로 조달할 계획이다."),
                profile("logibridge", "로지브릿지", "유통",
                        "대형 유통사 물류 위탁 계약 협의", "대형 유통사의 수도권 물류 운영을 위탁받는 계약을 협의 중이다.",
                        "창고 자동화로 처리비 절감", "입출고 자동화 설비를 도입해 톤당 처리비를 낮췄다고 밝혔다.",
                        "물동량 감소설", "주요 고객사의 발주량이 줄면서 위탁 물동량이 감소했다는 관측이 나왔다.",
                        "거점 창고 임차료 부담", "수도권 거점 창고 임차료 상승분을 감당하기 위해 차입을 검토하고 있다."),
                profile("hanbitrobotics", "한빛로보틱스", "제조",
                        "협동로봇 라인 공급 계약 협의", "스마트공장 구축을 추진하는 제조사와 협동로봇 라인 공급 계약을 논의 중이다.",
                        "양산 수율 개선", "핵심 관절 모듈의 양산 수율을 끌어올려 생산단가를 낮췄다고 밝혔다.",
                        "납기 지연설", "일부 고객사 납품 일정이 부품 조달 문제로 밀리고 있다는 제보가 나왔다.",
                        "양산 설비 투자 부담", "협동로봇 양산 설비 확충에 필요한 자금을 외부 차입으로 마련할 계획이다."),
                profile("orbitalnet", "오비탈넷", "통신",
                        "위성 회선 장기 공급 협의", "원격지 통신 사업자와 저궤도 위성 회선 장기 공급 계약을 논의 중이다.",
                        "지상국 운영비 절감", "지상국 안테나 운영을 자동화해 원격지 통신 운영비를 낮췄다고 밝혔다.",
                        "발사 일정 지연설", "차기 위성 발사 일정이 조정될 수 있다는 업계 관측이 나왔다.",
                        "위성 발사 비용 조달 부담", "추가 위성 발사와 지상국 구축 비용을 외부 자금으로 조달할 계획이다."),
                profile("dataforge", "데이터포지", "IT",
                        "금융권 데이터 보관 계약 협의", "금융회사들의 장기 데이터 보관·가공 계약을 협의 중인 것으로 알려졌다.",
                        "데이터센터 냉각 효율 개선", "냉각 설비를 개선해 전력 사용량을 줄였다고 발표했다.",
                        "보안 사고 조사설", "일부 고객 데이터 접근 기록을 조사하고 있다는 제보가 나왔다.",
                        "데이터센터 증설 비용 부담", "수요 증가에 대응하기 위한 데이터센터 증설비를 차입으로 조달할 계획이다."),
                profile("wellnessfood", "웰니스푸드", "식품",
                        "헬스케어 채널 기능성 식품 공급 협의", "건강검진·헬스케어 채널과 맞춤 영양 제품 공급 계약을 논의 중이다.",
                        "원료 공동구매로 원가 절감", "기능성 원료를 공동구매해 제품당 원가를 낮췄다고 밝혔다.",
                        "인허가 심사 지연설", "신규 기능성 원료의 인허가 심사가 예상보다 길어지고 있다는 관측이 나왔다.",
                        "브랜드 마케팅비 부담", "개인 맞춤 영양 서비스 확대를 위한 마케팅비를 외부 자금으로 충당할 계획이다."),
                profile("metrocommerce", "메트로커머스", "유통",
                        "지역 식자재 공동구매 계약 협의", "지역 급식업체와 식자재 공동구매·공급 계약을 논의 중이다.",
                        "배송 경로 통합으로 비용 절감", "점포별 배송 경로를 통합해 물류비를 낮췄다고 밝혔다.",
                        "점포 매출 둔화설", "도심 점포의 객단가가 낮아지고 있다는 유통업계 관측이 나왔다.",
                        "노후 점포 리뉴얼 비용 부담", "노후 점포 리뉴얼과 냉장 설비 교체비를 차입으로 마련할 계획이다."),
                profile("solidcell", "솔리드셀", "제조",
                        "전력저장장치 공급 계약 협의", "발전사와 산업용 전력저장장치 장기 공급 계약을 협의 중이다.",
                        "셀 조립 공정 개선", "셀 조립 공정을 개선해 불량률을 낮췄다고 밝혔다.",
                        "품질 보증 이슈 조사설", "일부 납품 제품의 품질 보증 기준을 재검토하고 있다는 제보가 나왔다.",
                        "생산라인 증설 차입 부담", "전력저장장치 생산라인 증설비를 장기 차입으로 조달할 계획이다."),
                profile("skylink", "스카이링크", "통신",
                        "공공기관 전용망 계약 협의", "복수 공공기관과 전용 데이터 회선 통합 계약을 논의 중이다.",
                        "회선 관리 자동화", "회선 장애 대응을 자동화해 운영 인력을 줄였다고 밝혔다.",
                        "요금 규제 검토설", "기업 전용망 요금 체계를 관계기관이 검토하고 있다는 관측이 나왔다.",
                        "망 교체 투자 부담", "노후 회선 교체 투자비를 회사채로 조달할 계획이다."),
                profile("cubelogic", "큐브로직", "IT",
                        "AI 반도체 고객사 채택 협의", "엣지 AI 반도체를 대형 가전사 제품에 채택하는 협의를 진행 중이다.",
                        "컴파일러 최적화 성과", "자체 컴파일러 최적화로 추론 전력당 성능을 개선했다고 밝혔다.",
                        "고객사 채택 지연설", "주요 고객사의 신제품 적용 일정이 미뤄지고 있다는 제보가 나왔다.",
                        "차세대 칩 개발비 부담", "차세대 AI 반도체 개발비를 외부 투자로 조달할 계획이다."),
                profile("tastelab", "테이스트랩", "식품",
                        "대체식품 유통사 공급 협의", "대형 유통사와 배양 단백질 제품 공급 계약을 논의 중이다.",
                        "배양 공정 수율 개선", "배양 공정 수율을 높여 생산단가를 낮췄다고 밝혔다.",
                        "시장 수용성 우려", "소비자 가격이 높아 초기 판매가 기대에 못 미친다는 관측이 나왔다.",
                        "연구개발 인력 확충 비용", "연구개발 인력 확충과 파일럿 설비 투자비를 조달할 계획이다."),
                profile("pickandgo", "픽앤고", "유통",
                        "브랜드 공식몰 입점 협의", "소비재 브랜드들과 공식몰 입점·배송 계약을 논의 중이다.",
                        "배송 원가 절감", "거점 간 배송을 통합해 건당 배송 원가를 낮췄다고 밝혔다.",
                        "반품률 증가설", "신규 카테고리의 반품률이 높아지고 있다는 관측이 나왔다.",
                        "마케팅비 조달 부담", "신규 이용자 확보를 위한 마케팅비를 외부 자금으로 충당할 계획이다."),
                profile("ecometal", "에코메탈", "제조",
                        "재생금속 장기 공급 협의", "전기차 부품사와 재생금속 장기 공급 계약을 논의 중이다.",
                        "회수 공정 수율 개선", "폐배터리 금속 회수율을 높여 원가를 낮췄다고 밝혔다.",
                        "원자재 시황 악화설", "재생금속 가격이 하락해 판매단가가 눌리고 있다는 관측이 나왔다.",
                        "친환경 설비 투자 부담", "정련 설비 환경개선 투자비를 장기 차입으로 조달할 계획이다."),
                profile("nexusmobile", "넥서스모바일", "통신",
                        "기업 모바일 단체 계약 협의", "중견기업들과 임직원용 모바일 단체 요금 계약을 논의 중이다.",
                        "개통 자동화로 비용 절감", "셀프 개통 비중을 높여 가입자당 처리비를 낮췄다고 밝혔다.",
                        "가입자 이탈 증가설", "알뜰폰 경쟁 심화로 순이동 가입자가 줄고 있다는 관측이 나왔다.",
                        "망 임차료 부담", "통신망 임차료 상승분을 반영해 수익성이 눌릴 수 있다는 전망이 나왔다."),
                profile("auroralabs", "오로라랩스", "IT",
                        "미디어 기업 생성형 AI 공급 협의", "방송·광고 사업자와 생성형 미디어 AI 도구 공급 계약을 논의 중이다.",
                        "추론 비용 절감", "모델 경량화로 영상 생성 추론 비용을 낮췄다고 밝혔다.",
                        "저작권 분쟁 조사설", "학습 데이터 저작권을 둘러싼 분쟁 가능성이 제기됐다.",
                        "연산 자원 확보 비용 부담", "영상 생성 수요에 대응하기 위한 GPU 확보 비용을 조달할 계획이다.")
        );
        List<StockCompanyNewsDefinition> built = new ArrayList<>();
        profiles.forEach(profile -> built.addAll(events(profile)));
        stockCatalog.all().stream()
                .filter(spec -> profiles.stream().noneMatch(profile -> profile.stockKey().equals(spec.key())))
                .forEach(spec -> built.addAll(genericEvents(spec)));
        stockCatalog.all().forEach(spec -> built.addAll(additionalEvents(spec)));
        stockCatalog.all().forEach(spec -> built.addAll(dramaEvents(spec)));
        this.definitions = List.copyOf(built);
    }

    public List<StockCompanyNewsDefinition> all() {
        return definitions;
    }

    public List<StockCompanyNewsDefinition> publishable() {
        // Definitions for retired events are still needed to resolve articles from existing saves.
        return definitions.stream().filter(definition -> !RETIRED_FAMILIES.contains(definition.family())).toList();
    }

    private List<StockCompanyNewsDefinition> events(CompanyProfile profile) {
        SupplementalProfile supplemental = supplemental(profile.stockKey());
        return List.of(
                event(profile, "growth", CONTRACT_FAMILY, POSITIVE, OUTLOOK, "업계 관계자", 300, 2, 70,
                        new StockCompanyFinancialEffect(450, 0, 0, 0), profile.growthTitle(), profile.growthLead(),
                        "계약이 확정되면 다음 분기 매출과 생산 가동률이 개선될 수 있다."),
                event(profile, "efficiency", "생산성", POSITIVE, CONFIRMED, "회사 공시", 65, 3, 100,
                        new StockCompanyFinancialEffect(0, -80, 0, 0), profile.efficiencyTitle(), profile.efficiencyLead(),
                        "개선 효과는 다음 분기 영업비용률에 반영될 전망이다."),
                event(profile, "setback", OPERATIONS_FAMILY, NEGATIVE, RUMOR, "미확인 제보", 300, 2, 55,
                        new StockCompanyFinancialEffect(-350, 70, -80, 0), profile.setbackTitle(), profile.setbackLead(),
                        "사실로 확인되면 매출 지연과 추가 대응비용이 함께 발생할 수 있다."),
                event(profile, "finance", FINANCING_FAMILY, NEGATIVE, OUTLOOK, "금융업계", 75, 2, 65,
                        new StockCompanyFinancialEffect(-100, 40, -50, 400), profile.financeTitle(), profile.financeLead(),
                        "실제 조달 규모에 따라 확보 현금과 이자 부담이 달라질 수 있다."),
                event(profile, "product", "신사업", POSITIVE, OUTLOOK, "산업계", 250, 2, 65,
                        new StockCompanyFinancialEffect(250, 30, 0, 0), supplemental.productTitle(), supplemental.productLead(),
                        "사업화가 예정대로 진행되면 다음 분기 매출이 늘지만 초기 출시비용도 함께 발생한다."),
                event(profile, "compliance", "규제품질", NEGATIVE, RUMOR, "업계 제보", 250, 2, 60,
                        new StockCompanyFinancialEffect(-200, 50, -40, 0), supplemental.complianceTitle(), supplemental.complianceLead(),
                        "사실로 확인되면 판매 차질과 점검·보상비용이 다음 분기 실적에 반영될 수 있다.")
        );
    }

    /** 신규 상장 후보도 상장 후 기존 기업과 같은 밀도의 고유 사건을 받게 한다. */
    private List<StockCompanyNewsDefinition> genericEvents(StockSpec spec) {
        CompanyProfile profile = profile(
                spec.key(), spec.name(), spec.industry(),
                "대형 공급 계약 협상", spec.description() + "의 신규 공급 계약 협상이 진행 중인 것으로 알려졌다.",
                "운영 공정 효율 개선", "자동화와 공정 정비를 통해 기존 운영비 절감 성과를 확인했다고 공시했다.",
                "핵심 제품 품질 점검설", "일부 핵심 제품의 품질과 납기 일정을 재점검하고 있다는 관측이 나왔다.",
                "신규 투자 자금 조달 검토", "성장 설비와 연구개발 투자를 위한 차입 확대 가능성이 제기됐다."
        );
        return List.of(
                event(profile, "growth", CONTRACT_FAMILY, POSITIVE, OUTLOOK, "업계 관계자", 300, 2, 70,
                        new StockCompanyFinancialEffect(450, 0, 0, 0), profile.growthTitle(), profile.growthLead(),
                        "계약이 확정되면 다음 분기 매출과 생산 가동률 개선에 기여할 전망이다."),
                event(profile, "efficiency", "생산성", POSITIVE, CONFIRMED, "회사 공시", 65, 3, 100,
                        new StockCompanyFinancialEffect(0, -80, 0, 0), profile.efficiencyTitle(), profile.efficiencyLead(),
                        "개선 효과는 다음 분기 영업비용률에 반영될 예정이다."),
                event(profile, "setback", OPERATIONS_FAMILY, NEGATIVE, RUMOR, "미확인 제보", 300, 2, 55,
                        new StockCompanyFinancialEffect(-350, 70, -80, 0), profile.setbackTitle(), profile.setbackLead(),
                        "사실로 확인되면 매출 지연과 추가 대응 비용이 함께 발생할 수 있다."),
                event(profile, "finance", FINANCING_FAMILY, NEGATIVE, OUTLOOK, "금융업계", 75, 2, 65,
                        new StockCompanyFinancialEffect(-100, 40, -50, 400), profile.financeTitle(), profile.financeLead(),
                        "투자 여력은 커지지만 이자비용과 부채비율 상승 가능성도 함께 거론된다."),
                event(profile, "product", "신사업", POSITIVE, OUTLOOK, "산업계", 250, 2, 65,
                        new StockCompanyFinancialEffect(250, 30, 0, 0), "신규 제품군 출시 준비",
                        spec.description() + "의 기술을 활용한 신규 제품군을 시험하고 있다.",
                        "출시가 예정대로 진행되면 신규 매출원이 생기지만 초기 판촉비가 발생한다."),
                event(profile, "compliance", "규제점검", NEGATIVE, RUMOR, "업계 제보", 250, 2, 60,
                        new StockCompanyFinancialEffect(-200, 50, -40, 0), "규제기관 자료 제출설",
                        spec.name() + "이 최근 사업 관련 자료를 규제기관에 제출했다는 관측이 나왔다.",
                        "정식 조사로 확인되면 판매 지연과 대응 비용이 다음 분기 실적에 반영될 수 있다.")
        );
    }

    private List<StockCompanyNewsDefinition> additionalEvents(StockSpec stock) {
        String key = stock.key();
        String name = stock.name();
        String industry = stock.industry();
        return switch (key) {
            case "bytecore" -> List.of(event(key, name, industry, "order-cut", "계약축소", NEGATIVE, CONFIRMED,
                    "회사 공시", 80, 2, 100, new StockCompanyFinancialEffect(-310, 0, 0, 0),
                    "서버용 칩 납품 물량 축소",
                    "주요 데이터센터 고객이 장비 증설 일정을 늦추면서 다음 분기 칩 납품 물량을 줄이기로 했다.",
                    "단가는 유지되지만 납품량 감소로 다음 분기 매출 전망이 낮아졌다."));
            case "freshmill" -> List.of(event(key, name, industry, "cold-chain-recovery", "운영정상화", POSITIVE, CONFIRMED,
                    "회사 공시", 45, 2, 100, new StockCompanyFinancialEffect(100, -45, 0, 0),
                    "냉장 배송 정상화로 임시 운송비 감소",
                    "냉장 물류센터의 냉각 설비를 교체한 뒤 기존 배송 노선을 모두 재개했다.",
                    "미뤘던 납품이 재개되고 외부 차량을 빌리던 비용도 줄어들 전망이다."));
            case "marketway" -> List.of(event(key, name, industry, "discount-margin", "수익성압박", NEGATIVE, CONFIRMED,
                    "회사 공시", 65, 2, 100, new StockCompanyFinancialEffect(90, 120, 0, 0),
                    "할인행사 매출 증가, 판매 마진 하락",
                    "주말 할인행사로 점포 매출은 늘었지만 할인비와 광고비가 추가 매출총이익을 넘어섰다.",
                    "판매액 증가와 달리 다음 분기 영업이익에는 부담이 될 전망이다."));
            case "nextchem" -> List.of(event(key, name, industry, "pilot-delay", "실증지연", NEGATIVE, CONFIRMED,
                    "회사 공시", 75, 2, 100, new StockCompanyFinancialEffect(-130, 60, 0, 0),
                    "배터리 소재 고객 검증 탈락, 납품 연기",
                    "시험 물량이 고객사의 반복 충전 내구성 시험을 통과하지 못해 생산 공정을 다시 조정하기로 했다.",
                    "예정했던 초기 납품이 밀리고 추가 시험 비용이 발생한다."));
            case "signalnet" -> List.of(event(key, name, industry, "line-recovery", "운영정상화", POSITIVE, CONFIRMED,
                    "회사 공시", 45, 2, 100, new StockCompanyFinancialEffect(85, -35, 0, 0),
                    "기업 전용회선 복구, 임시 회선 계약 종료",
                    "장비 교체를 마친 전용회선 구간의 서비스가 정상화돼 타사 임시 회선 사용을 종료했다.",
                    "회선 이용료가 정상 청구되고 임시 우회망 임차비가 줄어든다."));
            case "corevision" -> List.of(event(key, name, industry, "paid-pilot", "실증성과", POSITIVE, CONFIRMED,
                    "회사 공시", 70, 2, 100, new StockCompanyFinancialEffect(270, 25, 0, 0),
                    "산업안전 AI 실증 현장 유료 전환",
                    "실증에 참여한 공장들이 기존 감시 설비를 교체하지 않고 영상 분석 서비스를 유료로 도입하기로 했다.",
                    "설치 지원비가 들지만 월 이용료 수입이 새로 생긴다."));
            case "wellnessfood" -> List.of(event(key, name, industry, "promotion-margin", "수익성압박", NEGATIVE, CONFIRMED,
                    "회사 공시", 55, 2, 100, new StockCompanyFinancialEffect(70, 95, 0, 0),
                    "영양 구독 판매 증가에도 판촉비 부담",
                    "첫 달 할인으로 유료 주문은 늘었지만 체험분 배송과 제휴 판촉비가 예상보다 많이 들었다.",
                    "구독 매출은 늘어도 초기 판매 비용 탓에 다음 분기 이익률은 낮아질 전망이다."));
            case "logibridge" -> List.of(event(key, name, industry, "warehouse-recovery", "운영정상화", POSITIVE, CONFIRMED,
                    "회사 공시", 50, 2, 100, new StockCompanyFinancialEffect(125, -55, 0, 0),
                    "자동화 창고 재가동, 외부 보관비 감소",
                    "재고 스캔 장비 교체가 끝나 임시 창고에 분산했던 물량을 기존 거점으로 다시 옮겼다.",
                    "처리 물량을 회복하면서 외부 창고 임차비와 이중 작업비가 줄어든다."));
            case "hanbitrobotics" -> List.of(event(key, name, industry, "pilot-rollout", "실증성과", POSITIVE, CONFIRMED,
                    "회사 공시", 75, 2, 100, new StockCompanyFinancialEffect(290, 30, 0, 0),
                    "협동로봇 실증 통과, 조립라인 배치 확정",
                    "시험 운영 중이던 조립라인에서 불량률 기준을 충족해 고객사가 나머지 라인에도 장비를 배치하기로 했다.",
                    "추가 납품 매출이 생기며 초기 현장 교육비도 함께 반영된다."));
            case "nexusmobile" -> List.of(event(key, name, industry, "reseller-order-cut", "계약축소", NEGATIVE, CONFIRMED,
                    "회사 공시", 65, 2, 100, new StockCompanyFinancialEffect(-240, 0, 0, 0),
                    "제휴 판매사 기업용 회선 발주 축소",
                    "기업용 모바일 서비스를 재판매하는 파트너가 다음 분기 신규 개통 물량을 줄이기로 했다.",
                    "기존 가입 회선은 유지되지만 신규 개통 수입은 예상에 못 미친다."));
            default -> List.of();
        };
    }

    /** 오너 리스크, 경영권 분쟁, 자사주 소각, 정치권·국정감사 개입, 정책 수혜 등 고임팩트 드라마 사건 */
    private List<StockCompanyNewsDefinition> dramaEvents(StockSpec stock) {
        String key = stock.key();
        String name = stock.name();
        String industry = stock.industry();
        return List.of(
                event(key, name, industry, "owner-risk", OWNER_RISK_FAMILY, NEGATIVE, RUMOR,
                        "시장 제보", 300, 2, 50,
                        new StockCompanyFinancialEffect(-180, 90, -120, 0),
                        "오너 일가 지분 블록딜·배임 수사설",
                        name + " 최대주주 측의 장내 대량 매도 및 내부거래 배임 의혹이 제기됐다는 소문이 확산됐다.",
                        "사실로 확인될 경우 실적 전망과 대표 거취에 영향을 줄 수 있다. 아직 공식 조사 결과는 나오지 않았다."),
                event(key, name, industry, "activist-fund", "경영권분쟁", POSITIVE, OUTLOOK,
                        "지분 공시", 170, 2, 70,
                        new StockCompanyFinancialEffect(80, -40, 0, 0),
                        "행동주의 펀드 지분 5% 매입·주주제안",
                        "외부 행동주의 펀드가 " + name + " 지분을 대량 매입하고 배당 확대와 이사회 개편을 요구했다.",
                        "경영권 방어와 주주환원 기대가 겹치며 단기 수급이 급격히 몰릴 가능성이 크다."),
                event(key, name, industry, "share-buyback", "주주환원", POSITIVE, CONFIRMED,
                        "회사 공시", 145, 3, 100,
                        new StockCompanyFinancialEffect(0, -30, 0, 0),
                        "대규모 자사주 매입·전량 소각 결정",
                        name + "이 기업가치 제고를 위해 대규모 자사주 매입 및 전량 소각 계획을 공식 발표했다.",
                        "유통주식 수 감소와 주당순이익(EPS) 개선 기대가 주가에 즉각 긍정적으로 작용하고 있다."),
                event(key, name, industry, "political-audit", "정치규제", NEGATIVE, RUMOR,
                        "국회·규제당국", 250, 2, 55,
                        new StockCompanyFinancialEffect(-150, 85, -90, 0),
                        "국회 국정감사 증인 채택·공정위 조사설",
                        "국회 상임위원회가 " + name + " 경영진을 국정감사 증인으로 검토 중이며 공정위 조사 가능성도 거론된다.",
                        "과징금이나 사업 규제 법안으로 번질 경우 영업이익률과 투자심리에 직접적인 타격이 불가피하다."),
                event(key, name, industry, "policy-subsidy", "정책수혜", POSITIVE, CONFIRMED,
                        "정부 발표", 155, 3, 100,
                        new StockCompanyFinancialEffect(320, -60, 0, 0),
                        "정부 전략산업 국책과제·세액공제 선정",
                        name + "이 정부의 핵심 전략산업 육성 대상 기업으로 선정돼 대규모 세액공제와 연구지원을 받게 됐다.",
                        "정책 자금 유입과 세제 혜택이 다음 분기 실적 개선으로 이어질 것이라는 기대감이 확산되고 있다.")
        );
    }

    private SupplementalProfile supplemental(String stockKey) {
        return switch (stockKey) {
            case "bytecore" -> new SupplementalProfile(
                    "저전력 AI 추론칩 시제품 공개", "데이터센터 전력 사용량을 줄이는 AI 추론칩 시제품을 주요 고객사에 공개한 것으로 알려졌다.",
                    "반도체 수출승인 심사 지연설", "일부 고성능 제품의 수출승인 심사가 예상보다 길어지고 있다는 업계 제보가 나왔다.");
            case "neonsoft" -> new SupplementalProfile(
                    "기업용 생성형 AI 서비스 시험 운영", "기존 업무 플랫폼에 생성형 AI 기능을 결합한 서비스를 주요 고객사와 시험 운영 중이다.",
                    "고객정보 접근권한 관리 조사설", "클라우드 관리계정의 접근권한 절차를 내부 조사하고 있다는 제보가 퍼졌다.");
            case "cloudnine" -> new SupplementalProfile(
                    "산업별 AI 모델 장터 개설 추진", "기업 고객이 검증된 AI 모델을 선택해 사용하는 전용 장터 출시를 준비하고 있다.",
                    "연산서비스 표시성능 검증설", "일부 상품의 표시성능과 실제 처리량 차이를 점검한다는 업계 관측이 나왔다.");
            case "freshmill" -> new SupplementalProfile(
                    "고단백 냉장 간편식 출시 추진", "운동·건강 수요를 겨냥한 고단백 냉장 간편식 제품군의 납품을 협의하고 있다.",
                    "냉장 유통온도 관리 점검설", "일부 배송구간의 냉장 유통온도 기록을 다시 확인하고 있다는 제보가 나왔다.");
            case "goldenfood" -> new SupplementalProfile(
                    "식물성 외식 브랜드 시험 출시", "식물성 원료를 사용한 신규 외식 브랜드를 핵심 상권에서 시험 운영할 계획이다.",
                    "가맹점 원산지 표시 조사설", "일부 가맹점의 원산지 표시 절차를 본사가 점검하고 있다는 소문이 확산됐다.");
            case "dailybrew" -> new SupplementalProfile(
                    "무인 소형매장 모델 공개", "주문과 결제를 자동화한 소형매장을 오피스 상권에 시험 출점할 예정이다.",
                    "가맹계약 정보공개 점검설", "신규 가맹계약의 비용 안내 절차를 관계기관이 살펴보고 있다는 관측이 나왔다.");
            case "marketway" -> new SupplementalProfile(
                    "지역 생산자 직거래관 확대", "지역 농수산물 생산자와 소비자를 연결하는 직거래 매장을 전국으로 확대할 계획이다.",
                    "납품대금 정산절차 조사설", "일부 협력사의 납품대금 정산기간을 내부 점검하고 있다는 업계 제보가 나왔다.");
            case "quickbox" -> new SupplementalProfile(
                    "신선식품 새벽배송 진출 추진", "기존 도심 물류망을 활용한 신선식품 새벽배송 서비스를 시험할 예정이다.",
                    "배송 안전기준 준수 점검설", "일부 지역 배송거점의 작업·운행 안전기준을 조사한다는 제보가 나왔다.");
            case "hubstore" -> new SupplementalProfile(
                    "판매자 금융서비스 출시 추진", "입점 판매자의 매출채권을 기반으로 운전자금을 제공하는 서비스를 준비하고 있다.",
                    "검색광고 표시방식 조사설", "광고상품과 일반 검색결과의 구분 표시를 내부 점검 중이라는 관측이 나왔다.");
            case "ironworks" -> new SupplementalProfile(
                    "저탄소 강재 제품군 공개", "재생원료와 전기로를 활용한 저탄소 강재를 건설·조선 고객사에 공개했다.",
                    "산업시설 배출기준 점검설", "주요 생산시설의 대기배출 측정자료를 관계기관이 확인 중이라는 소문이 퍼졌다.");
            case "motorline" -> new SupplementalProfile(
                    "상용차 전동화 부품 시험 공급", "전기 상용차용 통합 구동모듈을 완성차 업체에 시험 공급할 계획이다.",
                    "부품 인증자료 재검토설", "일부 차종에 납품한 부품의 인증자료를 다시 검토하고 있다는 업계 제보가 나왔다.");
            case "nextchem" -> new SupplementalProfile(
                    "배터리 재활용 소재 사업 진출", "폐배터리에서 회수한 금속을 양극재 원료로 재사용하는 시험사업을 추진하고 있다.",
                    "화학물질 보관절차 점검설", "시험공장의 화학물질 보관·기록 절차를 내부 점검 중이라는 소문이 확산됐다.");
            case "signalnet" -> new SupplementalProfile(
                    "산업단지 전용 5G망 출시 추진", "제조설비 연결에 특화된 산업단지 전용 통신망 서비스를 준비하고 있다.",
                    "통신장애 보고절차 조사설", "최근 지역 장애의 보고와 복구 절차를 관계기관이 확인한다는 관측이 나왔다.");
            case "bluewave" -> new SupplementalProfile(
                    "스포츠 중계 구독상품 출시 추진", "통신요금과 실시간 스포츠 중계를 묶은 신규 구독상품을 준비하고 있다.",
                    "결합상품 해지조건 점검설", "일부 결합상품의 해지·환급 안내가 적절했는지 내부 점검 중이라는 제보가 나왔다.");
            case "linktel" -> new SupplementalProfile(
                    "중소사업자 보안통신 상품 출시", "소형 사업장의 회선과 보안관제를 묶은 정액형 통신상품을 준비하고 있다.",
                    "망 품질 고지기준 조사설", "일부 지역의 실제 통신품질이 고지기준을 충족하는지 조사한다는 관측이 나왔다.");
            case "corevision" -> new SupplementalProfile(
                    "산업안전 AI 신규 모듈 공개", "현장 작업자 위험을 실시간으로 알리는 모듈을 공개했다.",
                    "현장 데이터 수집 범위 논란", "일부 고객사가 영상 데이터 수집 범위를 문제 삼고 있다는 제보가 나왔다.");
            case "greentable" -> new SupplementalProfile(
                    "저당 건강식 라인업 확대", "저당·고단백 간편식 라인업을 확대한다고 밝혔다.",
                    "유통기한 표시 오류설", "일부 제품의 유통기한 표시 오류 가능성이 제기됐다.");
            case "logibridge" -> new SupplementalProfile(
                    "당일 배송 중계 시범 운영", "수도권 당일 배송 중계 서비스를 시범 운영한다.",
                    "창고 안전점검 지적설", "일부 창고의 안전점검 지적 사항이 보도됐다.");
            case "hanbitrobotics" -> new SupplementalProfile(
                    "차세대 협동로봇 시연", "페이로드를 높인 차세대 협동로봇을 시연했다.",
                    "로봇 안전인증 재심사설", "일부 모델의 안전인증 재심사가 진행 중이라는 관측이 나왔다.");
            case "orbitalnet" -> new SupplementalProfile(
                    "저궤도 위성 통신 시험", "저궤도 위성과 지상 단말 간 통신 시험을 시작했다.",
                    "주파수 승인 지연설", "위성 주파수 사용 승인이 지연될 수 있다는 제보가 나왔다.");
            case "dataforge" -> new SupplementalProfile(
                    "AI 학습용 데이터 라벨링 서비스", "AI 학습용 데이터 라벨링 서비스를 출시했다.",
                    "개인정보 처리 점검설", "고객 데이터 처리 절차를 관계기관이 점검하고 있다는 관측이 나왔다.");
            case "wellnessfood" -> new SupplementalProfile(
                    "기능성 원료 임상 결과 공개", "주력 기능성 원료의 임상 결과를 공개했다.",
                    "표시광고 조사설", "일부 제품의 표시광고 문구가 조사 대상이 됐다는 제보가 나왔다.");
            case "metrocommerce" -> new SupplementalProfile(
                    "지역 농산물 직매장 확대", "지역 농산물 직매장을 수도권으로 확대한다.",
                    "납품업체 정산 지연설", "일부 납품업체의 정산이 늦어졌다는 주장이 나왔다.");
            case "solidcell" -> new SupplementalProfile(
                    "장수명 ESS 모듈 공개", "수명을 늘린 산업용 ESS 모듈을 공개했다.",
                    "화재 안전성 검증 요구설", "일부 프로젝트에서 화재 안전성 검증 자료가 요구됐다는 제보가 나왔다.");
            case "skylink" -> new SupplementalProfile(
                    "AI 트래픽 관제 서비스 출시", "기업 회선 트래픽을 AI로 관제하는 서비스를 출시했다.",
                    "회선 품질 고지 논란", "일부 구간의 실제 품질과 고지 속도가 다르다는 지적이 나왔다.");
            case "cubelogic" -> new SupplementalProfile(
                    "경량 AI 반도체 시제품 공개", "전력 소모를 낮춘 경량 AI 반도체 시제품을 공개했다.",
                    "설계자산 라이선스 분쟁설", "설계자산 라이선스 분쟁 가능성이 제기됐다.");
            case "tastelab" -> new SupplementalProfile(
                    "배양 단백질 시제품 공개", "배양 단백질 기반 시제품을 공개했다.",
                    "신소재 식품 안전성 검토설", "신소재 식품의 안전성 검토가 진행 중이라는 관측이 나왔다.");
            case "pickandgo" -> new SupplementalProfile(
                    "새벽 배송 구독 서비스", "새벽 배송 구독 서비스를 출시했다.",
                    "판매자 수수료 인상 논란", "판매자 수수료 인상 가능성이 제기됐다.");
            case "ecometal" -> new SupplementalProfile(
                    "폐배터리 재활용 라인", "폐배터리 재활용 라인을 증설했다.",
                    "폐기물 처리 기준 점검설", "일부 공정의 폐기물 처리 기준을 점검하고 있다는 관측이 나왔다.");
            case "nexusmobile" -> new SupplementalProfile(
                    "소상공인 전용 요금제", "소상공인 전용 모바일 요금제를 출시했다.",
                    "단말기 보조금 편법 지급설", "일부 판매점의 보조금 지급 방식이 문제가 됐다는 제보가 나왔다.");
            case "auroralabs" -> new SupplementalProfile(
                    "생성형 영상 편집 도구 공개", "생성형 영상 편집 도구를 공개했다.",
                    "학습 데이터 저작권 소송설", "학습 데이터 저작권 소송 가능성이 제기됐다.");
            default -> throw new IllegalArgumentException("기업 보조 사건 정보 없음: " + stockKey);
        };
    }

    private StockCompanyNewsDefinition event(
            CompanyProfile profile,
            String suffix,
            String family,
            StockNewsDirection direction,
            StockNewsCertainty certainty,
            String source,
            int priceImpactBasisPoints,
            int durationRefreshes,
            int confirmationChancePercent,
            StockCompanyFinancialEffect effect,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        return event(profile.stockKey(), profile.name(), profile.industry(), suffix, family, direction, certainty,
                source, priceImpactBasisPoints, durationRefreshes, confirmationChancePercent, effect,
                title, firstParagraph, secondParagraph);
    }

    private StockCompanyNewsDefinition event(
            String stockKey, String companyName, String industry,
            String suffix, String family, StockNewsDirection direction, StockNewsCertainty certainty, String source,
            int priceImpactBasisPoints, int durationRefreshes, int confirmationChancePercent,
            StockCompanyFinancialEffect effect, String title, String firstParagraph, String secondParagraph
    ) {
        String fullTitle = companyName + ", " + title;
        return new StockCompanyNewsDefinition(
                stockKey + "-" + suffix,
                stockKey,
                companyName,
                industry,
                family,
                direction,
                certainty,
                source,
                priceImpactBasisPoints,
                durationRefreshes,
                confirmationChancePercent,
                effect,
                List.of(
                        new StockCompanyNewsDefinition.StockNewsVariant(fullTitle, firstParagraph, secondParagraph),
                        new StockCompanyNewsDefinition.StockNewsVariant(
                                "기업 점검 · " + fullTitle,
                                firstParagraph + " 시장은 구체적인 규모와 적용 시점을 확인하고 있다.",
                                secondParagraph
                        ),
                        new StockCompanyNewsDefinition.StockNewsVariant(
                                fullTitle + "에 투자자 주목",
                                firstParagraph,
                                secondParagraph + " 실제 영향은 후속 공시와 분기 실적에서 확인해야 한다."
                        )
                )
        );
    }

    private static CompanyProfile profile(
            String stockKey, String name, String industry,
            String growthTitle, String growthLead,
            String efficiencyTitle, String efficiencyLead,
            String setbackTitle, String setbackLead,
            String financeTitle, String financeLead
    ) {
        return new CompanyProfile(
                stockKey, name, industry,
                growthTitle, growthLead, efficiencyTitle, efficiencyLead,
                setbackTitle, setbackLead, financeTitle, financeLead
        );
    }

    private record CompanyProfile(
            String stockKey,
            String name,
            String industry,
            String growthTitle,
            String growthLead,
            String efficiencyTitle,
            String efficiencyLead,
            String setbackTitle,
            String setbackLead,
            String financeTitle,
            String financeLead
    ) {
    }

    private record SupplementalProfile(
            String productTitle,
            String productLead,
            String complianceTitle,
            String complianceLead
    ) {
    }
}
