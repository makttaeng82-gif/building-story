package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.List;

/** 경쟁사가 지금 처한 상황과 그에 맞는 별명, 태도, 대표의 말. */
public final class CompanyRivalLines {
    public enum Situation { ATTACKING, WEAKENED, BEHIND, CLOSE, AHEAD }

    private static final double CLOSE_SHARE = 5.0;

    public static Situation situation(PlayerCompany company, CompanyCompetitor rival, int month) {
        double boost = rival.boostAt(month);
        if (boost > 0) return Situation.ATTACKING;
        if (boost < 0) return Situation.WEAKENED;
        if (CompanyRivalPolicy.provoked(company, rival)) return Situation.BEHIND;
        return rival.getMarketShare() - company.getMarketShare() <= CLOSE_SHARE ? Situation.CLOSE : Situation.AHEAD;
    }

    /** 이름 아래에 붙는 한 줄. */
    public static String nickname(String key, Situation situation) {
        return switch (key) {
            case "frontier" -> switch (situation) {
                case ATTACKING -> "새 모델을 들고 싸움을 걸어온 승부사";
                case WEAKENED -> "큰소리치다 발표를 미룬 천재";
                case BEHIND -> "기술 1위를 뺏겨 잠 못 드는 천재";
                case CLOSE -> "연구실 불이 꺼지지 않는 회사";
                case AHEAD -> "또 새 모델 자랑 중인 천재";
            };
            case "popular" -> switch (situation) {
                case ATTACKING -> "전국에 할인 쿠폰을 뿌리는 큰손";
                case WEAKENED -> "사과문을 쓰느라 바쁜 국민 앱";
                case BEHIND -> "손님을 뺏겨 속이 타는 국민 앱";
                case CLOSE -> "광고를 하나 더 거는 국민 앱";
                case AHEAD -> "모르는 사람이 없는 국민 앱";
            };
            default -> switch (situation) {
                case ATTACKING -> "공짜 보안 점검으로 문을 두드리는 모범생";
                case WEAKENED -> "시험을 다시 보게 된 모범생";
                case BEHIND -> "조용히 오답 노트를 쓰는 모범생";
                case CLOSE -> "한 칸씩 착실히 올라오는 모범생";
                case AHEAD -> "대기업이 먼저 찾는 모범생";
            };
        };
    }

    /** 우리를 보는 눈. 인터뷰에 답한 뒤 석 달은 그 답에 대한 반응이 나온다. */
    public static String attitude(CompanyCompetitor rival, Situation situation, int month) {
        if (situation != Situation.ATTACKING && rival.pressStanceWithin(month, 3) != null) {
            return pressReaction(rival.getCompetitorKey(), rival.pressStanceWithin(month, 3));
        }
        return switch (situation) {
            case ATTACKING -> "우리를 정면으로 겨누는 중";
            case WEAKENED -> "제 코가 석 자라 우리를 볼 틈이 없음";
            case BEHIND -> "우리를 가장 경계하는 중";
            case CLOSE -> "슬슬 신경 쓰는 중";
            case AHEAD -> rival.getDuelWins() > rival.getDuelLosses() ? "공세를 막아 낸 우리를 벼르는 중" : "아직 안중에 없음";
        };
    }

    static String pressReaction(String key, String stance) {
        return switch (stance) {
            case "BOLD_CHALLENGE" -> switch (key) {
                case "frontier" -> "우리 인터뷰를 보고 연구실에 불을 더 켬";
                case "popular" -> "우리 인터뷰에 발끈해 광고비를 다시 계산하는 중";
                default -> "우리 인터뷰를 듣고 말없이 자료를 모으는 중";
            };
            case "CALM_CONFIDENCE" -> switch (key) {
                case "frontier" -> "우리가 너무 차분해서 오히려 불안해함";
                case "popular" -> "우리가 안 받아쳐서 머쓱해함";
                default -> "우리의 점잖은 답에 조금 놀람";
            };
            default -> switch (key) {
                case "frontier" -> "우리 신기술이 궁금해 안달하는 중";
                case "popular" -> "우리 신기술 소식에 회의를 새로 잡음";
                default -> "우리 신기술이 안전한지부터 따져 보는 중";
            };
        };
    }

    /** 기자 인터뷰에 실리는 상대 대표의 말. */
    static String provocation(PlayerCompany company, CompanyCompetitor rival, Situation situation) {
        String us = company.getCompanyName();
        String usEul = CompanyRivalPolicy.josa(us, "을", "를");
        String usEun = CompanyRivalPolicy.josa(us, "은", "는");
        List<String> quotes = switch (rival.getCompetitorKey()) {
            case "frontier" -> switch (situation) {
                case ATTACKING -> List.of(
                        "새 모델을 써 보면 " + usEul + " 잊게 될 것",
                        "이번 발표 하나로 격차를 다시 벌리겠다",
                        "직접 써 보면 누가 진짜 1등인지 바로 안다");
                case WEAKENED -> List.of(
                        "늦어질 뿐이다. 나오면 판이 바뀐다",
                        "완벽하게 다듬느라 조금 늦었을 뿐이다",
                        "잠깐 숨 고르는 중일 뿐, 실력은 그대로다");
                case BEHIND -> List.of(
                        us + "의 기술 1위? 잠깐 빌려준 것",
                        "다음 모델이 나오면 자리는 바로 돌아온다",
                        "일시적인 순위에 들뜨지 마라. 곧 뒤집는다");
                case CLOSE -> List.of(
                        us + "도 제법이지만 우리 연구실은 못 따라온다",
                        "여기까지 따라온 건 인정한다. 하지만 끝은 여기다",
                        "비슷해 보일 뿐, 핵심 기술은 우리가 한 수 위다");
                case AHEAD -> List.of(
                        usEun + " 아직 우리 상대가 아니다",
                        "우리가 가는 길에 " + usEun + " 보이지도 않는다",
                        "따라오려면 몇 년은 더 공부해야 할 것");
            };
            case "popular" -> switch (situation) {
                case ATTACKING -> List.of(
                        "값으로 붙어 보자. " + us + " 손님까지 모시겠다",
                        "이번 달 혜택, 아끼지 않고 다 푼다",
                        "가격표만 봐도 다들 우리 앱으로 올 것");
                case WEAKENED -> List.of(
                        "잠깐 넘어졌지만 손님은 다시 돌아온다",
                        "불편을 드린 만큼 두 배로 돌려드리겠다",
                        "한 번 흔들렸다고 떠날 단골들이 아니다");
                case BEHIND -> List.of(
                        us + "의 인기는 한때 유행일 뿐",
                        "반짝 관심은 금방 식는다. 결국 우리 앱을 쓴다",
                        "잠깐 앞서간 것뿐, 손님 마음은 우리 편이다");
                case CLOSE -> List.of(
                        us + "? 요즘 이름은 자주 들린다",
                        "제법 쫓아왔군. 광고를 좀 더 키워 볼까",
                        "재미있어졌다. 누가 더 많은 손님을 잡나 보자");
                case AHEAD -> List.of(
                        "길에서 물어보라. 다들 우리를 쓴다",
                        "아침에 눈 뜨면 제일 먼저 여는 앱이 우리다",
                        "손님 수로 따지면 아직 비교가 안 된다");
            };
            default -> switch (situation) {
                case ATTACKING -> List.of(
                        us + "에 맡긴 자료, 안전한지 무료로 봐 드리겠다",
                        "화려한 말보다 꼼꼼한 점검으로 보여 드리겠다",
                        "중요한 일을 맡길수록 우리를 찾게 되어 있다");
                case WEAKENED -> List.of(
                        "늦더라도 제대로 내놓겠다",
                        "부족한 점을 고치고 있다. 조금만 기다려 달라",
                        "서두르다 실수하지 않겠다. 기본부터 다시 챙긴다");
                case BEHIND -> List.of(
                        "빨리 큰 회사일수록 빈틈이 많다. " + us + "도 살펴봐야 한다",
                        "조급하지 않다. 오래 버티는 쪽이 결국 이긴다",
                        "화려한 순위보다 사고 없는 신뢰가 먼저다");
                case CLOSE -> List.of(
                        us + "의 성장을 지켜보고 있다",
                        "좋은 자극이 된다. 우리도 조용히 준비하겠다",
                        "속도는 빠르지만, 단단함은 우리가 앞선다");
                case AHEAD -> List.of(
                        "믿고 맡길 곳을 찾는다면 답은 정해져 있다",
                        "큰 기업들이 왜 우리만 쓰는지 이유가 있다",
                        "요란하게 알리지 않아도 고객은 알아서 찾아온다");
            };
        };
        int month = company.getMarketMonthsProcessed();
        String quote = quotes.get(Math.floorMod(month, quotes.size()));
        return rival.getName() + " 대표, \"" + quote + "\"";
    }

    /** 순위가 바뀐 달에 단체방에서 오가는 말. {비서 키, 말}. */
    static List<String[]> rankChat(boolean up, String news, int month) {
        if (up) {
            return switch (Math.floorMod(month, 3)) {
                case 0 -> List.of(
                        new String[]{"secretary-3", "속보예요!! " + news + "! 방금 소리 질렀더니 옆 팀이 다 쳐다봤어요 😆"},
                        new String[]{"secretary-2", "밤새운 보람이 있네요… 오늘은 진짜 일찍 잘게요."},
                        new String[]{"secretary-5", "숫자로 다시 확인했어요. 맞아요. 간식 예산 승인할게요."},
                        new String[]{"secretary-6", "대표님 덕분이에요. 이제 지키는 일도 같이 해 봐요!"});
                case 1 -> List.of(
                        new String[]{"secretary-6", "대표님, 좋은 소식이에요. " + news + "."},
                        new String[]{"secretary-1", "와, 운영팀 단체로 박수쳤어요 👏"},
                        new String[]{"secretary-4", "사내 게시판에 바로 올릴게요. 다들 어깨가 으쓱하겠어요!"},
                        new String[]{"secretary-3", "저쪽 영업팀 표정이 궁금하네요 😎"});
                default -> List.of(
                        new String[]{"secretary-4", "대표님, 방금 속보 보셨어요? " + news + "!"},
                        new String[]{"secretary-2", "개발팀 채팅방이 지금 난리예요. 다들 뿌듯해해요."},
                        new String[]{"secretary-1", "오늘 들어오는 문의도 분위기 좋네요. 잘 챙길게요."},
                        new String[]{"secretary-5", "흐름이 좋아요. 다음 달 지표도 제가 바로 챙겨 볼게요."});
            };
        }
        return switch (Math.floorMod(month, 3)) {
            case 0 -> List.of(
                    new String[]{"secretary-3", news + "… 아, 분해요 😤"},
                    new String[]{"secretary-2", "다음 업데이트에서 꼭 되찾아 올게요."},
                    new String[]{"secretary-5", "차이가 크지 않아요. 돈 쓸 곳만 잘 고르면 돼요."},
                    new String[]{"secretary-6", "대표님, 어디부터 손볼지 같이 정해요."});
            case 1 -> List.of(
                    new String[]{"secretary-6", "대표님, 아쉬운 소식이에요. " + news + "."},
                    new String[]{"secretary-1", "저희는 흔들리지 않게 서비스부터 꽉 잡고 있을게요."},
                    new String[]{"secretary-4", "다들 분해서 회의실에 모였어요. 의욕은 충분해요!"},
                    new String[]{"secretary-3", "금방 다시 올라갈 거예요. 두고 보세요!"});
            default -> List.of(
                    new String[]{"secretary-5", news + ". 어디서 밀렸는지 바로 정리해 뒀어요."},
                    new String[]{"secretary-2", "아쉽지만 원인이 보여요. 다음 달엔 다르게 준비할게요."},
                    new String[]{"secretary-3", "저쪽이 오래 웃진 못할 거예요. 바로 따라잡아요!"},
                    new String[]{"secretary-6", "한 번 밀렸다고 끝 아니에요. 다시 올라가죠, 대표님."});
        };
    }

    private CompanyRivalLines() {
    }
}
