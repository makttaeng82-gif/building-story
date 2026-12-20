const HELP_CATEGORIES = [
    {
        id: "start",
        label: "처음 시작하기",
        topics: [
            {
                id: "tutorial",
                title: "튜토리얼",
                summary: "부동산은 새 게임 시작 시, 주식과 기업은 해당 화면에 처음 들어갈 때 안내가 열립니다. 안내 중에는 게임 시간이 멈추며, 강조된 버튼이 실행되지는 않습니다. 「튜토리얼 다시 보기」는 현재 화면의 안내를 엽니다.",
                points: [
                    ["자동 표시", "부동산·주식·기업 각 1회 (튜토리얼 설정으로 끄기 가능)"],
                    ["시간 정지", "도움말·튜토리얼·기업 정보가 열려 있는 동안 날짜 진행과 시세 변동이 멈춤"],
                    ["다시 보기", "도움말 모달 상단의 「튜토리얼 다시 보기」 · 「초보자 가이드」 버튼으로 언제든 실행"]
                ]
            },
            {
                id: "first-day",
                title: "첫날의 흐름",
                summary: "청주 첫 원룸과 정부 정착지원금으로 시작합니다. 매월 1일에는 입주 건물의 월세(운영비 10% 차감 후 90% 수령)와 재직 중이라면 직장 월급 300만원이 정산됩니다. 현금과 평판을 쌓아 청주 상위 매물과 다음 도시(세종·대전·부산·인천·서울)를 차례로 해금하세요.",
                points: [
                    ["초반 목표", "평판 40 달성 시 청주 오피스텔 해금 · 평판 375 달성 시 세종 해금"],
                    ["수리 챙기기", "수리요청을 1개월 내 처리하면 평판 +5 즉시 획득"],
                    ["정부 지원금", "새 도시에 처음 진입할 때 정착 지원금이 현금으로 1회 자동 지급"]
                ]
            },
            {
                id: "time-flow",
                title: "시간 진행과 일시정지",
                summary: "게임 시간은 5초마다 1일씩 자동으로 진행됩니다. 매물을 비교하거나 대출·매각을 신중히 결정하고 싶을 때는 상단의 일시정지 버튼을 눌러 시간을 멈출 수 있습니다. 이벤트·경매·도움말·튜토리얼 등 안내 창이 열려 있는 동안에도 시간이 자동으로 멈춥니다.",
                points: [
                    ["진행 속도", "1x(5초 = 1일) / 2x(2.5초 = 1일) 전환 가능 · Space 키로 즉시 일시정지/재개"],
                    ["매월 1일", "월세 정산 · 직장 월급 · 도시 시장지수 갱신 · 수리 방치 판정 · 재개발 이벤트 판정"],
                    ["매월 15일", "비서 및 부동산 관리직원 월급 지급"],
                    ["매월 20일", "대출 이자 납부 및 만기 갱신 · 연체 판정"]
                ]
            },
            {
                id: "screen-terms",
                title: "화면 속 핵심 용어",
                summary: "도시 화면과 건물 카드에 표시되는 지표의 의미를 알면 매수·매도 타이밍과 세입자 관리를 훨씬 쉽게 판단할 수 있습니다.",
                points: [
                    ["보호 D-45", "새 세입자 입주 후 45일간 일반 퇴거 및 월세 조정이 제한되는 보호 기간"],
                    ["퇴거예고 D-15", "반전세 세입자 퇴거 시 15일 전 예고 · 보증금 반환 현금을 준비할 수 있는 기간"],
                    ["지수 100.00", "도시 부동산 시장지수 + 최근 추이 스파크라인. 폭등/폭락 시 ±12~18% 즉시 급변"],
                    ["장기보유 · Lv", "1년+ 안정 임대, 2년+ 장기 보유 혜택 · 리모델링 Lv.1~3 및 재개발 상태 배지 표시"]
                ]
            }
        ]
    },
    {
        id: "real-estate",
        label: "부동산·매물",
        topics: [
            {
                id: "valuation",
                title: "현재 시세 · 5% 단위 7단계 평가",
                summary: "매물은 5일마다 갱신되며 현재 시세의 85%(급매)부터 115%(과열)까지 5% 단위 7단계 중 하나로 등장합니다. 할인·할증은 매입가에만 적용되며, 보유 후 현재 시세는 도시 시장지수와 리모델링·재개발 보너스를 반영해 계산됩니다.",
                points: [
                    ["할인 구간 (85~95%)", "급매 85%(에메랄드 강조) · 저평가 90% · 소폭 저평가 95% — 매입 즉시 평가이익 발생"],
                    ["시장가 (100%)", "현재 시세 그대로 매입"],
                    ["할증 구간 (105~115%)", "소폭 고평가 105% · 고평가 110% · 과열 115%(진홍 강조)"],
                    ["매각 시 가격", "판매 시점의 현재 시세 × 매각 시점 새 랜덤 평가(85~115%) − 매도비용(장기보유 감면 적용)"]
                ]
            },
            {
                id: "fees-cooldown",
                title: "거래 비용과 판매 쿨타임",
                summary: "건물을 살 때는 매수 부대비용이, 팔 때는 매도비용이 발생합니다. 또한 건물을 매입한 뒤에는 종류별 판매 쿨타임이 지나야 매각할 수 있습니다.",
                points: [
                    ["매수 부대비용", "실제 구매가의 1.5% (현금구매·대출구매 모두 별도 현금 지출)"],
                    ["매도비용", "매각가격의 1% (담보대출이 있으면 원금도 함께 차감 후 수령)"],
                    ["보유 제한", "도시당 최대 8채까지 보유 가능"],
                    ["쿨타임 단축", "일부 비서 배치 효과로 건물 대기시간 단축 가능"]
                ]
            },
            {
                id: "rent-repair",
                title: "건물별 월세 조정 · 입주 · 수리요청",
                summary: "보유 건물 상세 창에서 건물마다 기준 월세 대비 -20% ~ +20%(5% 단위)로 월세를 조정할 수 있습니다. 비율을 고르면 예상 월세와 입주/퇴거율 변화를 미리 본 뒤 [적용]으로 확정합니다.",
                points: [
                    ["입주·퇴거 보정", "월세 -5%당 입주율 +4%p · 퇴거율 -2%p / +5%당 입주율 -3%p · 퇴거율 +2.5%p"],
                    ["보호·쿨타임", "입주자 보호기간(D-45)에는 조정 불가 · 입주 중 조정 시 30일 쿨타임 적용"],
                    ["급인상 주의", "입주 중 직전 또는 입주 당시 대비 +10%p 이상 올리면 즉시 퇴거 위험(25~65%) 발생"],
                    ["월세·수리", "월세 90% 실수령(운영비 10% 차감) · 1개월 내 수리 시 평판 +5 · 2개월 방치 시 퇴거"]
                ]
            },
            {
                id: "deposit-mode",
                title: "건물별 반전세(보증금)와 퇴거 예고",
                summary: "공실 상태의 건물은 상세 창에서 「월세형」과 「반전세형」을 자유롭게 전환할 수 있습니다. 반전세로 세입자를 받으면 목돈(보증금)을 즉시 확보해 투자 시드머니로 굴릴 수 있습니다.",
                points: [
                    ["반전세 조건", "입주 시 건물 시세의 15%를 보증금(현금)으로 즉시 수령 · 대신 월세 40% 감면 · 퇴거율 -5%p"],
                    ["퇴거 예고 D-15", "반전세 세입자 퇴거 시 즉시 나가지 않고 15일 전 경고 배지 표시 (현금 준비 기간)"],
                    ["보증금 정산", "D-0에 현금 반환(부족분은 자동 대출 전환) · 건물 매각 시 매각 대금에서 자동 차감"],
                    ["자산 흐름", "받은 보증금은 월세 수익이 아니며, 반환할 보증금은 순자산에서 차감됩니다."]
                ]
            },
            {
                id: "special-lease",
                title: "기업 숙소 특수임대 · 협상",
                summary: "세종 해금 후 매월 30% 확률로 신규 기업 임차 제안을 예약합니다. 적격 공실이 5채 이상이면 50%이며 동시에 신규 제안을 최대 2건까지 받을 수 있습니다. 재계약 제안은 이 한도와 별개입니다. 최대 3회까지 월세와 기간을 조율할 수 있습니다.",
                points: [
                    ["3개 기업 유형", "대기업(12~18개월 · 88~92% · 수리 완전 면제 · 평판 최상) / 컨설팅(6~12개월 · 96~102% · 수리 유지 · 퇴실 노후 +90일) / 스타트업(6~9개월 · 104~112% · 수리 2배 · 퇴실 노후 +180일)"],
                    ["대화형 협상", "최대 3회 역제안 가능 · 이미 월세가 높게 설정된 건물은 추가 인상 시 결렬 위험이 큽니다. 상대가 불쾌할 때 한 발 양보하면 분위기가 완화될 수 있습니다."],
                    ["평판 주의", "무리한 요구로 결렬되거나 합의가 성사된 뒤 일방 거절(농락)하면 평판이 하락합니다. 정상 협상 끝 결렬은 평판 변동이 없습니다."],
                    ["중도 매각", "계약 기간 중 퇴거는 없으며, 중도 매각 시 남은 지급 횟수 × 계약 월세의 50%(최소 1개월분) 위약금이 적용됩니다."]
                ]
            },
            {
                id: "auction",
                title: "경매 — 대화형 경쟁 입찰",
                summary: "해금된 도시에 자리가 남아 있으면 하루 1.5% 확률로 경매가 열립니다. 경매장에서 경쟁자 3명과 번갈아 호가를 부르며, 최고가가 낙찰받습니다. 낙찰 뒤에는 계약서에 서명해야 건물이 넘어옵니다.",
                points: [
                    ["진행 방식", "경매사 호가 → 경쟁자 발언이 번갈아 이어지고, 마지막에 내 차례가 됩니다. 라운드는 최대 6회이며 마지막 라운드에 경매사가 알려 줍니다."],
                    ["인상 폭", "+1%는 최종가가 싸지만 라운드가 길어지고, +4%는 비싸지만 경쟁자가 겁먹고 빠질 확률이 높습니다. 오래 끌수록 경쟁자의 무리 입찰 확률도 올라갑니다."],
                    ["관망", "경매당 1회만 가능합니다. 값이 오르는 걸 지켜볼 때 쓰지만, 경쟁자가 한 명만 남은 상황에서는 사실상 패찰입니다."],
                    ["비용", "첫 입찰 때 시작가의 0.3% 참가비를 내고 돌려받지 못합니다. 낙찰되면 입찰가와 매입 수수료 1.5%를 함께 결제합니다."],
                    ["낙찰·포기", "낙찰 후 서명하면 건물이 넘어옵니다. 서명을 포기하면 평판 -10이 적용되고 참가비는 돌아오지 않습니다."],
                    ["비서 소문", "경매 도시에 개인 비서를 배치하면 경쟁자 자금력에 대한 소문을 듣습니다. 숙련도가 높을수록 정확합니다."]
                ]
            },
            {
                id: "long-term-remodel",
                title: "장기보유 혜택 · 노후화 · 리모델링",
                summary: "건물을 오래 보유하면 매도 수수료 감면과 임대 안정 보너스를 얻는 동시에, 1년마다 건물이 노후화됩니다. 노후 1단계 이상부터 리모델링으로 새 단장하고 가치를 끌어올릴 수 있습니다.",
                points: [
                    ["장기보유 혜택", "1년+ 매도수수료 20% 감면 · 퇴거 -3%p / 2년+ 매도수수료 30% 감면 · 월세 +5%"],
                    ["노후화 (0~3단계)", "1년마다 신축→보통→노후→심각 노후 진행 · 단계당 수리확률 +3%p, 수리비 +10%"],
                    ["리모델링 (Lv.1~3)", "노후 1단계 이상일 때 시세 8% 비용으로 시세·월세 +5% 영구 상승 + 노후도 초기화"],
                    ["유지보수 공사", "Lv.3 완료 후 노후 시 시세 4% 비용으로 노후도만 신축 컨디션으로 복원"]
                ]
            },
            {
                id: "market-news",
                title: "폭등·폭락 속보와 재개발 연쇄 뉴스",
                summary: "해금된 도시에서 폭등/폭락 뉴스가 터지면 도시 지수가 즉시 ±12~18% 급변합니다. 또한 보유 건물에는 3단계로 전개되는 재개발 연쇄 이벤트가 발생할 수 있습니다.",
                points: [
                    ["폭등·폭락 속보", "발동 즉시 해당 도시 지수 ±12~18% 급변 + 배너 컬러 강조 + 다음 매물 2회 편향"],
                    ["재개발 1→2단계", "추진위 구성(+10%) → 대기업 건설사 수주(+20%) 또는 안전진단 보류(-15%)"],
                    ["재개발 최종 분기", "사업시행인가 확정(+25~30% · 월세 +15% 영구) 또는 전면 백지화(-40%) — 건물당 1회성"],
                    ["속보 전광판", "상단 네비게이션 아래 LIVE 전광판에서 폭등/폭락·재개발·85% 급매를 실시간 확인"]
                ]
            },
            {
                id: "gov-support",
                title: "도시별 정부 정착지원금",
                summary: "새로운 도시를 해금해 처음 진입하면 정착 지원금이 현금으로 1회 자동 지급됩니다.",
                points: [
                    ["청주 · 세종", "청주 3,000만원 · 세종 1억 5,000만원"],
                    ["대전 · 부산", "대전 4억원 · 부산 10억원"],
                    ["인천 · 서울", "인천 25억원 · 서울 100억원"]
                ]
            }
        ]
    },
    {
        id: "loan",
        label: "대출·자산",
        topics: [
            {
                id: "loan-limit",
                title: "전체 대출 한도와 가용 한도",
                summary: "전체 대출 한도는 개인 신용등급(AAA~B)별 담보 한도(시세 × LTV 50~70%)와 월 순임대수익 신용한도의 합계입니다. 여기서 기존 대출 원금을 뺀 금액이 가용 한도이며, B등급(연체 중)은 신규 대출이 중단됩니다.",
                points: [
                    ["가용 한도 공식", "(보유 건물 시세 × 개인 신용등급 LTV + 임대수익 신용한도) − 기존 대출 원금 (B등급은 신규 대출 중단)"],
                    ["건물 매각 시", "해당 대출은 상환되지만 보유 시세·임대수익이 줄어 전체 한도도 함께 감소할 수 있음 (부족분은 무담보 잔존)"],
                    ["한도 늘리기", "보유 건물 시세·임대수익을 키우거나 개인 신용등급을 올리면 전체 한도가 즉시 증가"]
                ]
            },
            {
                id: "loan-interest",
                title: "이자 · 상환 · 연체 처분",
                summary: "대출 원금은 매월 줄어들지 않으며 이자만 매월 20일 납부합니다. 만기(24개월)가 되면 별도 조건 없이 24개월 자동 갱신됩니다.",
                points: [
                    ["이자율", "개인 신용등급별 연 3.2%(AAA) ~ 연 6.8%(B) · 매월 20일 출금 · 등급 상승 시 일괄 갈아타기 가능"],
                    ["상환 방식", "건별 부분상환(10%·25%·50%·직접 입력) 및 전액 즉시상환 가능 · 건물 상세에서 추가 담보대출 지원"],
                    ["연체 처분", "대출별 독립 계산 · 2개월 연속 연체 시 담보 건물 시세 90%로 강제매각 (부족 원금은 무담보 잔존)"]
                ]
            },
            {
                id: "asset-flow",
                title: "자산 흐름과 최근 기록",
                summary: "상단 「자산 흐름」에서 이번 달 예상 수입·지출(1일·15일·20일)과 실제 매매·원금·급여 내역을 확인할 수 있습니다. 하단 「최근 기록」은 고정하거나 따라오기 모드로 전환할 수 있습니다.",
                points: [
                    ["자산 흐름", "한 달 예상 현금흐름과 이번 달 실제 정산 내역을 한눈에 확인"],
                    ["건물별 기록", "보유 건물 카드를 클릭하면 해당 건물의 최근 기록 3건만 따로 확인 가능"]
                ]
            }
        ]
    },
    {
        id: "growth",
        label: "평판·도시·상점",
        topics: [
            {
                id: "reputation",
                title: "평판과 도시 해금 순서",
                summary: "평판은 상위 매물과 다음 도시, 비서, 주식, 기업 콘텐츠를 여는 핵심 성장 지표입니다.",
                points: [
                    ["도시 순서", "청주 → 세종(375) → 대전(1,725) → 부산(4,500) → 인천(10,125) → 서울(19,500)"],
                    ["평판 획득", "월세 정산(+2~4) · 1개월 내 수리(+5) · 비서 배치(+1~3) · 기부 · 사치품"],
                    ["자발적 퇴사", "6개월 도달 시 퇴사 선택창 제공 · 원할 때 상단 직장 카드에서 언제든 수동 퇴사 가능"]
                ]
            },
            {
                id: "shop-donation",
                title: "기부 · 사치품 · 선물",
                summary: "하단 상점에서 여유 현금으로 평판을 즉시 올리거나 비서에게 줄 선물을 구매할 수 있습니다.",
                points: [
                    ["기부", "30만원당 평판 1 즉시 획득 (x1 ~ x1000 단위 구매)"],
                    ["사치품", "30만원당 평판 1.5 (소수점 버림) · 각 아이템 1회 한정 구매"],
                    ["선물", "구입 후 보유 비서에게 선물해 호감도 경험치 상승"]
                ]
            }
        ]
    },
    {
        id: "secretary",
        label: "비서·관리직원",
        topics: [
            {
                id: "secretary-hire",
                title: "비서 영입과 도시 배치",
                summary: "도시별 임차인 이벤트가 발생하면 부탁을 해결하고 비서로 고용할 수 있습니다. 한 도시에 비서 한 명을 배치할 수 있으며, 배치된 도시에서 자동수리와 특수효과를 제공합니다.",
                points: [
                    ["숙련도 (1~30)", "도시 배치 중 매월 1일 숙련도 +1 · 자동수리 경험 및 실무 교육으로 성장 (교육 경험치 +2, 대기 15일)"],
                    ["호감도 (1~30)", "선물로 성장 · 비서별 특수효과(입주·퇴거·월세·쿨타임 등) 수치를 직접 강화"],
                    ["월급", "미배치 상태에도 매월 15일 지급 (숙련도 1: 150만원 ~ 숙련도 30: 1,750만원). 법인 설립 전에는 2개월 미지급 시 계약 종료"]
                ]
            },
            {
                id: "property-manager",
                title: "부동산 관리직원 인계",
                summary: "서울 해금 후 관리직원 메뉴가 열리며, 비서 6명을 모두 고용하면 도시별 관리직원에게 자동수리를 인계해 비서를 기업 경영 등에 투입할 수 있습니다.",
                points: [
                    ["개방 조건", "서울 해금 + 비서 6명 전원 고용"],
                    ["역할", "인계된 도시의 수리요청을 즉시 자동 처리"]
                ]
            }
        ]
    },
    {
        id: "stocks-company",
        label: "주식·기업",
        topics: [
            {
                id: "stocks-guide",
                title: "주식 시장 · 매매 · 예약 주문 · 보유종목",
                summary: "순자산 30억원·평판 8,250을 달성하거나 서울 매물 해금 이벤트를 거치면 주식 개방 절차가 시작됩니다. 개인 현금을 「증권 예수금」으로 입금해 종목을 매매하거나, 목표가 예약 주문과 분기 배당을 이용할 수 있습니다.",
                points: [
                    ["증권 계좌 & 수수료", "상단 「예수금 입출금」에서 개인 현금 ↔ 증권 예수금을 자유롭게 이체 · 매수/매도 수수료 0.3%"],
                    ["보유종목 정렬 & 빠른 매도", "우측 주문창 아래 「보유종목」 상단(종목·비중 / 수량 / 평가손익 / 평가금액)을 클릭해 오름·내림차순 정렬 및 1클릭 종목 전환"],
                    ["자동 예약 주문", "「예약」 탭에서 등록한 목표가는 차트에 점선으로 표시됩니다. 조건을 충족하면 다른 화면에서도 주문을 시도합니다. 예수금·보유량은 미리 묶이지 않으며 체결가나 수량이 달라지거나 주문이 취소될 수 있습니다."],
                    ["분기 배당 & 포트폴리오", "투자현황의 「포트폴리오」 버튼에서 전체·이 주식·업종별 실현손익·누적배당·예수수료를 확인 · 배당락일 보유 수량 기준 자동 입금"]
                ]
            },
            {
                id: "stocks-ipo",
                title: "신규 상장(IPO) 공모주 청약",
                summary: "일정 주기로 신규 상장 예정 기업이 등장하면 공모가로 미리 청약을 넣을 수 있습니다. 청약 내역은 「거래내역」 최상단에 「청약대기」로 즉시 표시됩니다.",
                points: [
                    ["청약 신청", "주식 화면 상단 공모주 버튼에서 희망 수량 입력 · 예상 배정률과 청약 증거금을 미리 확인 가능"],
                    ["배정 & 환불", "상장일이 되면 배정 수량만큼 보유종목에 자동 입고되고, 미배정 증거금은 증권 예수금으로 즉시 환불"],
                    ["결과 팝업", "어느 화면(부동산·주식·기업)에 있더라도 배정 결과 팝업이 뜨며, 「종목 보러가기 ↗」로 상장 차트를 바로 확인 가능"],
                    ["상장 후", "상장 90일간 NEW 배지 · 180일 뒤 보호예수(락업) 해제 · 첫 분기 실적이 기업 타임라인에 자동 기록"]
                ]
            },
            {
                id: "stocks-chart-news",
                title: "차트 기술적 분석 · 뉴스 읽는 법",
                summary: "주가 차트 상단에 기술적 시그널(이평선·RSI·적정가·신고가)과 현재 반영 중인 뉴스가 자동 표시됩니다. 새 뉴스는 발행 당일에는 아직 주가에 반영되지 않고 다음 5일봉부터 반영되므로 선대응할 수 있습니다.",
                points: [
                    ["기술적 시그널", "✨ 골든크로스/⚠ 데드크로스(5·20봉 이평선), 💧 과매도(RSI≤30)/🔥 과매수(RSI≥70), 💎 적정가 하단 이탈(저평가), 🏆 1년 신고가 자동 감지"],
                    ["호재 · 악재 색상", "▲ 호재(빨강) · ▼ 악재(파랑) 배지와 「반영 중」 표시로 현재 주가에 반영 중인 뉴스인지 확인"],
                    ["확정·관측·미확인", "확정(100% 사실 · 실적 반영) · 관측(65~70% 사실) · 미확인(50~55% 찌라시 · 5~15일 뒤 진위 보도, 헛소문 시 주가 되돌림)"],
                    ["실전 콤보 팁", "「💎 적정가 하단」 + 「💧 과매도 RSI」 + 「▲ 호재 반영 중」이 겹친 종목은 반등 확률이 높아지는 핵심 타점"],
                    ["경기국면", "확장·중립·침체에 따라 5일 시장 충격과 분기 업종 실적이 달라집니다. 확장기에는 추세가 오래 살고, 침체기에는 조정이 빠릅니다."]
                ]
            },
            {
                id: "stocks-company-info",
                title: "기업 정보 · 제품 · 활동 로그",
                summary: "기업 개요 우측 상단의 「기업 정보」에서 제품 구성, 수명주기, 활동과 타임라인을 확인합니다. 새 패널을 만들지 않아 주식 화면의 높이는 그대로입니다.",
                points: [
                    ["제품과 비중", "NPC 기업은 대표 제품 2개 · 제품별 매출 비중 표시 · 비중은 분기 성장률에 반영"],
                    ["확인 중 정지", "기업 정보를 열어 둔 동안 게임 시간이 멈춥니다. 제품·타임라인을 천천히 확인하세요."],
                    ["수명주기", "성장 4년 → 성숙 4년 → 단종 수순 2년 · 단종되면 후속 제품 출시 · 대박/성공/보통/부진/실패에 따라 비중과 수명이 달라짐"],
                    ["활동 로그", "채용·제품·매장·수상 같은 일상 기록 · 가격에는 영향을 주지 않음"],
                    ["타임라인", "활동 + 중요 뉴스 + 상장·첫 실적·락업을 시간순으로 최근 15건 표시"]
                ]
            },
            {
                id: "stocks-event-chain",
                title: "사건 체인 · 초대형 이벤트",
                summary: "수주·운영위험·오너리스크는 루머 → 공식 발표 → 결과의 3단계로 2~5주에 걸쳐 진행됩니다. 초대형 이벤트는 일반 뉴스 상한과 별도로 최대 10%까지 움직입니다.",
                points: [
                    ["체인 단계", "수주(협의→확정→납품) · 운영위험(점검→중단→복구) · 오너리스크(의혹→확인→소송)"],
                    ["초대형 이벤트", "신제품 대호황·대형 사고는 일반 기사와 별도로 발생하며 같은 기업에는 2년 간격을 둡니다."],
                    ["초대형 오너리스크", "오너리스크 의혹이 사실로 확인된 경우 15% 확률로 중대 위반으로 확대됩니다. 이 경우에만 대표가 교체됩니다."],
                    ["가격 반영", "발행 당일이 아니라 다음 5일봉부터 반영 · 활성 기간 동안 단계별 충격이 누적"],
                    ["확인 방법", "기업 헤더의 사건 배지(예: 수주 2/3), 활성 뉴스 칩, 기업 정보 타임라인"]
                ]
            },
            {
                id: "company-foundation",
                title: "기업 설립 조건 · 5개 부서 & 비서 기여도",
                summary: "서울 마지막 건물(여의도 대형 오피스복합) 취득 180일 뒤부터 설립 제안을 받을 수 있습니다. 비서 6명 전원 숙련도·호감도 30과 6개 도시 관리직원 인계를 마친 뒤 개인 자금을 출자해 AI 기업을 설립합니다.",
                points: [
                    ["5개 부서 구조", "AI개발팀(핵심제품/구축) · 영업마케팅팀(유저/계약/프로젝트) · 서비스운영팀(장애/인프라) · 인사조직팀(채용/성장) · 전략재무팀(재무전망/법인세/배당)"],
                    ["비서 기업숙련도 (Lv.1~5)", "기업 근무 6개월마다 1단계 상승(최대 24개월 Lv.5) · 개발 -20% / 마케팅 +25% / 장애 -20% / 직원성장 +25% / 법인세 -10% / 총괄 +15%"],
                    ["👑 6번 비서 서울 사택 특전", "서울 4번 건물에 6번 비서가 거주 중이면 해당 건물 수리 완전 면제 + 기업 총괄 효율 추가 +5% (최대 +20%)"],
                    ["⚠️ 급여 체불 패널티", "체불된 비서의 효과가 중단되고 역할별 불이익이 적용됩니다. 예: 서비스운영팀 장애 발생 확률 +25~50%, 총괄 효율 -10%"]
                ]
            },
            {
                id: "company-operations",
                title: "기업 운영 · 인프라 · 계약 · 분기 배당 · 상장(IPO)",
                summary: "좌측 「업무 현황」의 항목을 클릭하면 해당 실행 영역으로 바로 이동하며 하이라이트됩니다. 매월 1일 실적 정산, 3개월마다 분기 보고서와 배당 결정을 진행합니다.",
                points: [
                    ["연산 인프라", "이용자·계약이 늘어 연산 처리용량이 초과되면 서비스 장애와 이탈이 발생하므로 클라우드 증설 또는 자체망 구축을 미리 진행"],
                    ["단기 프로젝트 · 기업 계약", "제안 기한(D-N) 내에 검토해 수락/거절 · 구축비·월 이용료·납기 위험을 확인하고 부서 업무 슬롯 여유에 맞춰 수주"],
                    ["분기 배당 정책", "분기 순이익 흑자 + 최소 안전 현금 요건을 충족해야 배당 가능(미충족 시 배당 가능 0원 사유가 배당 정책 영역에 상세 표시)"],
                    ["기업 상장 (IPO)", "매출·유료 이용자·연속 흑자 요건을 채워 기업 단계를 올리면 주식 시장에 직접 상장해 지분 가치 실현 및 배당 수령 가능"]
                ]
            }
        ]
    },
    {
        id: "catalog",
        label: "건물·비서 도감",
        topics: [
            {
                id: "catalog-cheongju-sejong",
                title: "청주 · 세종 건물 시세표",
                summary: "초반~중반 핵심 도시인 청주와 세종의 기준 시장가(100%), 기본 월세, 판매 쿨타임입니다.",
                points: [
                    ["청주 #1 사창동 12평 원룸", "기준가 3,000만원 · 월세 37.5만원 · 쿨타임 4일"],
                    ["청주 #2 복대동 구식 오피스텔", "기준가 7,000만원 · 월세 85.75만원 · 쿨타임 7일"],
                    ["청주 #3 율량동 소형 아파트", "기준가 1억 4,000만원 · 월세 169.17만원 · 쿨타임 10일"],
                    ["청주 #4 가경동 21평형 아파트", "기준가 2억 6,000만원 · 월세 307.67만원 · 쿨타임 13일"],
                    ["세종 #1 나성동 1층 상가", "기준가 2억 8,000만원 · 월세 326.67만원 · 쿨타임 14일"],
                    ["세종 #2 도담동 아파트 2채", "기준가 3억 2,000만원 · 월세 368만원 · 쿨타임 17일"],
                    ["세종 #3 어진동 오피스텔 4실", "기준가 3억 7,000만원 · 월세 419.33만원 · 쿨타임 20일"],
                    ["세종 #4 고운동 상가주택", "기준가 4억 3,000만원 · 월세 480.17만원 · 쿨타임 24일"]
                ]
            },
            {
                id: "catalog-daejeon-busan",
                title: "대전 · 부산 건물 시세표",
                summary: "중반 성장 거점인 대전과 부산의 기준 시장가, 기본 월세, 판매 쿨타임입니다.",
                points: [
                    ["대전 #1 대흥동 다가구주택", "기준가 5억원 · 월세 550만원 · 쿨타임 24일"],
                    ["대전 #2 봉명동 상가주택", "기준가 6억 5,000만원 · 월세 704.17만원 · 쿨타임 28일"],
                    ["대전 #3 둔산동 의원 빌딩", "기준가 8억 5,000만원 · 월세 906.67만원 · 쿨타임 33일"],
                    ["대전 #4 도안동 소형 오피스", "기준가 11억원 · 월세 1,155만원 · 쿨타임 38일"],
                    ["부산 #1 해운대 5층 근린상가", "기준가 15억원 · 월세 1,550만원 · 쿨타임 45일"],
                    ["부산 #2 센텀 소형 비즈니스호텔", "기준가 20억원 · 월세 2,033.33만원 · 쿨타임 52일"],
                    ["부산 #3 마린시티 10층 오피스", "기준가 27억원 · 월세 2,700만원 · 쿨타임 60일"],
                    ["부산 #4 센텀 중형 업무빌딩", "기준가 36억원 · 월세 3,540만원 · 쿨타임 68일"]
                ]
            },
            {
                id: "catalog-incheon-seoul",
                title: "인천 · 서울 건물 시세표",
                summary: "후반 최상위 도시인 인천과 서울(관리직원 · 기업 개방 도시)의 기준 시장가, 기본 월세, 판매 쿨타임입니다.",
                points: [
                    ["인천 #1 구월동 메디컬 빌딩", "기준가 50억원 · 월세 4,833.33만원 · 쿨타임 75일"],
                    ["인천 #2 송도 물류센터", "기준가 70억원 · 월세 6,650만원 · 쿨타임 88일"],
                    ["인천 #3 공항 업무지원센터", "기준가 100억원 · 월세 9,333.33만원 · 쿨타임 102일"],
                    ["인천 #4 청라 복합오피스", "기준가 140억원 · 월세 1억 2,833.33만원 · 쿨타임 116일"],
                    ["서울 #1 강남 중형 근린빌딩", "기준가 200억원 · 월세 1억 8,000만원 · 쿨타임 125일"],
                    ["서울 #2 강남 업무빌딩", "기준가 400억원 · 월세 3억 5,333.33만원 · 쿨타임 145일"],
                    ["서울 #3 잠실 중형 비즈니스타워", "기준가 750억원 · 월세 7억 8,000만원 · 쿨타임 165일"],
                    ["서울 #4 여의도 대형 오피스복합", "기준가 1,700억원 · 월세 18억 3,333.33만원 · 쿨타임 185일 (기업 개방 조건)"]
                ]
            },
            {
                id: "catalog-secretaries",
                title: "비서 6명 영입 · 능력 요약",
                summary: "각 도시의 임차인 이벤트를 통해 총 6명의 비서를 영입할 수 있습니다. 상세 프로필과 사진은 우측 상단 「전체 도감 페이지 ↗」에서 확인할 수 있습니다.",
                points: [
                    ["영입 순서", "청주 · 세종 · 대전 · 부산 · 인천 · 서울 각 도시별 1명씩 총 6명"],
                    ["숙련도 (1~30)", "자동수리 경험으로 상승 · 관리 건물 수, 확인 주기, 1회 수리 건수, 퇴거방어 증가"],
                    ["호감도 (1~30)", "선물 지급으로 상승 · 전 비서 월세 증가(+6%~+15%) + 수리비·퇴거·입주·쿨타임 고유 효과 강화"],
                    ["기업 배치", "부서별 성장 패시브 적용 (전략재무팀은 재무 전망 오차 최대 -50% + 분기 법인세 최대 -10% 감면)"],
                    ["관리직원 인계", "서울 해금 + 비서 6명 전원 고용 시 도시별 관리직원에게 자동수리 인계 가능"]
                ]
            }
        ]
    },
    {
        id: "controls",
        label: "화면·단축키",
        topics: [
            {
                id: "building-overlay",
                title: "건물 상세 오버레이와 한눈에 보기",
                summary: "보유 건물 카드를 클릭하면 화면이 늘어나지 않고 해당 카드 바로 아래에 상세 오버레이가 뜹니다. 상단 「건물 정보 보기」를 누르면 현재 도시 보유 건물 전체의 구매가·시세·평가손익을 한 번에 비교할 수 있습니다.",
                points: [
                    ["오버레이 닫기", "같은 카드 재클릭 · 바깥 영역 클릭 · × 버튼 · Esc 키"],
                    ["빠른 수리", "카드 우측 상단 빨간 「수리요청」 버튼을 누르면 펼치지 않고 바로 수리"]
                ]
            },
            {
                id: "shortcuts",
                title: "비주얼 키보드 단축키 설정",
                summary: "우측 상단 「설정 → 설정하기 → 단축키」 탭에서 가상 키보드를 보며 원하는 키를 눌러 화면 이동 단축키를 자유롭게 바꿀 수 있습니다.",
                points: [
                    ["1 ~ 6", "청주 · 세종 · 대전 · 부산 · 인천 · 서울 이동"],
                    ["7 · 8 · 9 · 0", "주식 · 기업 · 도움말 · 자산 흐름 바로 열기"],
                    ["Space · Enter · Esc", "일시정지/재개(Space) · 건물 판매 확인 즉시 확정(Enter) · 열린 창 닫기(Esc)"]
                ]
            },
            {
                id: "annual-report-asset-flow",
                title: "자산 구성 도넛 차트 · 연간 결산 리포트",
                summary: "상단 「자산 흐름」(단축키 0)에서 월간 현금흐름, 순자산 추이, 자산 구성 도넛 차트, 역대 연간 결산 성적표를 한눈에 확인할 수 있습니다.",
                points: [
                    ["자산 구성 도넛", "보유 현금(개인+증권) · 부동산 평가액 · 주식 평가액 비중과 대출 잔액을 시각적으로 비교"],
                    ["연간 결산 리포트", "매년 1월 1일 정산 시 전년도 경영 등급(S~C), 순자산 증감, 올해의 효자 건물을 요약해 표시"],
                    ["역대 성적표", "자산 흐름 모달 하단에 최근 20년치 연간 결산 성적표가 자동 누적"]
                ]
            },
            {
                id: "display-settings",
                title: "게임 설정 (BGM · 효과음 · 화면 펫 육성)",
                summary: "「설정 → 설정하기 → 화면 · 연출」에서 배경음악, 효과음, 시각 연출, 화면 펫을 실시간으로 조절할 수 있습니다.",
                points: [
                    ["우측 상단 토스트", "주의(빨강)·알림(골드)·안내(블루)로 분리 · 클릭 즉시 닫기 · 전체 보기 / 중요 알림만 / 끄기 선택 가능"],
                    ["무중단 BGM", "배경음악 4곡 중 순환할 곡을 체크박스로 선택·즉시 재생 · 상단 ♪ / ⏭ 버튼으로 원클릭 음소거 및 다음 곡 넘기기"],
                    ["효과음 6종", "입금 · 지출 · 경매 · 펫 · 연간 결산 · 버튼 클릭 효과음 ON/OFF, 볼륨 조절 지원"],
                    ["화면 펫 육성", "렉돌·포메라니안·아기돼지 3종(각 6모션) · 클릭 시 쓰다듬기(하루 1회 교감) 및 LIVE 속보·꿀팁 브리핑"],
                    ["펫 케어 카드", "펫 우클릭(또는 🐾 버튼)으로 이름 짓기, 간식·놀이(3일 쿨다운), 재우기, Lv.3 특기, Lv.5 행운, Lv.10 황금 왕관 육성"]
                ]
            },
            {
                id: "save-update",
                title: "자동 저장과 원클릭 업데이트",
                summary: "로컬 실행기 버전은 게임 폴더의 data 폴더에 자동 저장됩니다. 새 버전이 출시되면 로그인 화면이나 인게임 상단 배지·설정 → 버전 확인에서 패치노트를 보고 원클릭으로 업데이트할 수 있습니다.",
                points: [
                    ["저장 위치", "게임 설치 폴더의 data/building-story.mv.db (업데이트 시 그대로 유지)"],
                    ["버전 확인", "설정 → 버전 확인에서 현재 버전과 최신 패치노트 즉시 확인"]
                ]
            }
        ]
    }
];

export function setupHelpModal({ onStartTutorial, syncGamePauseState }) {
    const dialog = document.querySelector("[data-help-modal-dialog]");
    const openers = document.querySelectorAll("[data-help-modal-open]");
    if (!dialog || openers.length === 0) {
        return { open: () => {} };
    }

    const searchInput = dialog.querySelector("[data-help-modal-search]");
    const categoriesNav = dialog.querySelector("[data-help-modal-categories]");
    const topicsBox = dialog.querySelector("[data-help-modal-topics]");
    const contentBox = dialog.querySelector("[data-help-modal-content]");
    const closeBtn = dialog.querySelector("[data-help-modal-close]");
    const tutorialBtn = dialog.querySelector("[data-help-start-tutorial]");
    const beginnerGuideBtn = dialog.querySelector("[data-help-open-beginner-guide]");

    let activeCategoryId = HELP_CATEGORIES[0].id;
    let activeTopicId = HELP_CATEGORIES[0].topics[0].id;
    let searchQuery = "";

    function allTopicsWithCategory() {
        return HELP_CATEGORIES.flatMap((cat) =>
            cat.topics.map((topic) => ({ ...topic, categoryId: cat.id, categoryLabel: cat.label }))
        );
    }

    function filteredTopics() {
        const q = searchQuery.trim().toLowerCase();
        if (q) {
            return allTopicsWithCategory().filter((topic) => {
                const haystack = [
                    topic.categoryLabel,
                    topic.title,
                    topic.summary,
                    ...(topic.points || []).flat()
                ].join(" ").toLowerCase();
                return haystack.includes(q);
            });
        }
        const cat = HELP_CATEGORIES.find((item) => item.id === activeCategoryId) || HELP_CATEGORIES[0];
        return cat.topics.map((topic) => ({ ...topic, categoryId: cat.id, categoryLabel: cat.label }));
    }

    function renderCategories() {
        categoriesNav.replaceChildren(...HELP_CATEGORIES.map((cat) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.role = "tab";
            btn.className = "help-modal-cat-btn" + (!searchQuery.trim() && cat.id === activeCategoryId ? " active" : "");
            btn.setAttribute("aria-selected", String(!searchQuery.trim() && cat.id === activeCategoryId));
            btn.textContent = cat.label;
            btn.addEventListener("click", () => {
                searchQuery = "";
                if (searchInput) searchInput.value = "";
                activeCategoryId = cat.id;
                activeTopicId = cat.topics[0].id;
                renderAll();
            });
            return btn;
        }));
    }

    function renderContent(topic) {
        if (!topic) {
            contentBox.innerHTML = `<p class="help-modal-empty">검색어와 일치하는 도움말 항목이 없습니다.</p>`;
            return;
        }
        const kicker = document.createElement("span");
        kicker.className = "help-modal-kicker";
        kicker.textContent = topic.categoryLabel;

        const heading = document.createElement("h3");
        heading.textContent = topic.title;

        const para = document.createElement("p");
        para.textContent = topic.summary;

        const nodes = [kicker, heading, para];
        if (topic.points && topic.points.length > 0) {
            const list = document.createElement("ul");
            list.className = "help-modal-list";
            topic.points.forEach(([label, text]) => {
                const li = document.createElement("li");
                const strong = document.createElement("strong");
                strong.textContent = label;
                const span = document.createElement("span");
                span.textContent = text;
                li.append(strong, span);
                list.append(li);
            });
            nodes.push(list);
        }
        contentBox.replaceChildren(...nodes);
        contentBox.scrollTop = 0;
    }

    function renderTopics() {
        const list = filteredTopics();
        if (list.length === 0) {
            topicsBox.innerHTML = `<p class="help-modal-empty">일치하는 항목 없음</p>`;
            renderContent(null);
            return;
        }
        let selected = list.find((item) => item.id === activeTopicId);
        if (!selected) {
            selected = list[0];
            activeTopicId = selected.id;
        }
        const isSearching = Boolean(searchQuery.trim());
        topicsBox.replaceChildren(...list.map((topic) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.role = "option";
            btn.className = "help-modal-topic-btn" + (topic.id === selected.id ? " active" : "");
            btn.setAttribute("aria-selected", String(topic.id === selected.id));
            if (isSearching) {
                const catTag = document.createElement("span");
                catTag.className = "help-modal-topic-cat";
                catTag.textContent = topic.categoryLabel;
                btn.append(catTag, document.createTextNode(topic.title));
            } else {
                btn.textContent = topic.title;
            }
            btn.addEventListener("click", () => {
                activeTopicId = topic.id;
                renderTopics();
            });
            return btn;
        }));
        renderContent(selected);
    }

    function renderAll() {
        renderCategories();
        renderTopics();
    }

    function open(initialCategoryId) {
        if (initialCategoryId && HELP_CATEGORIES.some((c) => c.id === initialCategoryId)) {
            activeCategoryId = initialCategoryId;
            activeTopicId = HELP_CATEGORIES.find((c) => c.id === initialCategoryId).topics[0].id;
            searchQuery = "";
            if (searchInput) searchInput.value = "";
        }
        renderAll();
        if (!dialog.open) {
            dialog.showModal();
            syncGamePauseState();
        }
        searchInput?.focus();
    }

    openers.forEach((opener) => {
        opener.addEventListener("click", (event) => {
            event.preventDefault();
            const parentDetails = opener.closest("details");
            if (parentDetails) parentDetails.open = false;
            open(opener.dataset.helpModalOpen || null);
        });
    });

    searchInput?.addEventListener("input", () => {
        searchQuery = searchInput.value || "";
        renderAll();
    });

    closeBtn?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);

    tutorialBtn?.addEventListener("click", () => {
        dialog.close();
        if (typeof onStartTutorial === "function") {
            onStartTutorial(0);
        }
    });

    beginnerGuideBtn?.addEventListener("click", () => {
        dialog.close();
        window.dispatchEvent(new CustomEvent("buildingStory:openBeginnerGuide", { detail: { topic: "basics" } }));
    });

    return { open };
}
