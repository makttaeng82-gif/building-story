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
        String quote = switch (rival.getCompetitorKey()) {
            case "frontier" -> switch (situation) {
                case ATTACKING -> "새 모델을 써 보면 " + CompanyRivalPolicy.josa(us, "을", "를") + " 잊게 될 것";
                case WEAKENED -> "늦어질 뿐이다. 나오면 판이 바뀐다";
                case BEHIND -> us + "의 기술 1위? 잠깐 빌려준 것";
                case CLOSE -> us + "도 제법이지만 우리 연구실은 못 따라온다";
                case AHEAD -> CompanyRivalPolicy.josa(us, "은", "는") + " 아직 우리 상대가 아니다";
            };
            case "popular" -> switch (situation) {
                case ATTACKING -> "값으로 붙어 보자. " + us + " 손님까지 모시겠다";
                case WEAKENED -> "잠깐 넘어졌지만 손님은 다시 돌아온다";
                case BEHIND -> us + "의 인기는 한때 유행일 뿐";
                case CLOSE -> us + "? 요즘 이름은 자주 들린다";
                case AHEAD -> "길에서 물어보라. 다들 우리를 쓴다";
            };
            default -> switch (situation) {
                case ATTACKING -> us + "에 맡긴 자료, 안전한지 무료로 봐 드리겠다";
                case WEAKENED -> "늦더라도 제대로 내놓겠다";
                case BEHIND -> "빨리 큰 회사일수록 빈틈이 많다. " + us + "도 살펴봐야 한다";
                case CLOSE -> us + "의 성장을 지켜보고 있다";
                case AHEAD -> "믿고 맡길 곳을 찾는다면 답은 정해져 있다";
            };
        };
        return rival.getName() + " 대표, \"" + quote + "\"";
    }

    /** 순위가 바뀐 달에 단체방에서 오가는 말. {비서 키, 말}. */
    static List<String[]> rankChat(boolean up, String news, int month) {
        if (up) {
            return month % 2 == 0
                    ? List.of(new String[]{"secretary-3", "속보예요!! " + news + "! 방금 소리 질렀더니 옆 팀이 다 쳐다봤어요 😆"},
                            new String[]{"secretary-2", "밤새운 보람이 있네요… 오늘은 진짜 일찍 자겠습니다."},
                            new String[]{"secretary-5", "숫자로 다시 확인했습니다. 맞습니다. 간식 예산 승인할게요."},
                            new String[]{"secretary-6", "대표님 덕분이에요. 이제 지키는 일도 같이 해 봐요!"})
                    : List.of(new String[]{"secretary-6", "대표님, 좋은 소식이에요. " + news + "."},
                            new String[]{"secretary-1", "와, 운영팀 단체로 박수쳤어요 👏"},
                            new String[]{"secretary-4", "사내 게시판에 바로 올릴게요. 다들 어깨가 으쓱하겠어요!"},
                            new String[]{"secretary-3", "저쪽 영업팀 표정이 궁금하네요 😎"});
        }
        return month % 2 == 0
                ? List.of(new String[]{"secretary-3", news + "… 아, 분해요 😤"},
                        new String[]{"secretary-2", "다음 업데이트에서 되찾아 오겠습니다."},
                        new String[]{"secretary-5", "차이가 크지 않아요. 돈 쓸 곳만 잘 고르면 됩니다."},
                        new String[]{"secretary-6", "대표님, 어디부터 손볼지 같이 정해요."})
                : List.of(new String[]{"secretary-6", "대표님, 아쉬운 소식이에요. " + news + "."},
                        new String[]{"secretary-1", "저희는 흔들리지 않게 서비스부터 꽉 잡고 있을게요."},
                        new String[]{"secretary-4", "다들 분해서 회의실에 모였어요. 의욕은 충분합니다!"},
                        new String[]{"secretary-3", "금방 다시 올라갈 거예요. 두고 보세요!"});
    }

    private CompanyRivalLines() {
    }
}
