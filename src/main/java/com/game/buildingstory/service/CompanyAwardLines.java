package com.game.buildingstory.service;

import java.util.List;

/** 올해의 AI 기업 시상식에서 오가는 말. */
public final class CompanyAwardLines {
    /** 상을 받은 날 비서의 한마디. */
    public static String won(int wins) {
        return switch (Math.min(wins, 3)) {
            case 1 -> "대표님, 우리 이름이 불렸어요! 첫 대상이에요!";
            case 2 -> "두 번째예요! 이제 다들 우리를 우연이라고 안 해요.";
            default -> "벌써 " + wins + "번째 트로피예요. 진열장을 새로 짜야겠어요!";
        };
    }

    /** 상을 놓친 날 비서의 한마디. */
    public static String lost(int rank, int gap) {
        if (gap <= 3) return gap == 0 ? "동점이었는데 제품 점수에서 밀렸어요… 내년엔 꼭 가져와요." : gap + "점 차이예요… 내년엔 꼭 가져와요.";
        return rank == 2 ? "바로 다음이 우리였어요. 내년엔 한 칸만 더 올라가요!"
                : "올해는 박수만 쳤네요. 내년엔 저 무대에 우리가 서요!";
    }

    /** 상을 받은 경쟁사 대표의 소감. */
    public static String speech(String key, int year) {
        List<String> lines = switch (key) {
            case "frontier" -> List.of(
                    "당연한 결과다. 내년에도 이 자리에 서겠다",
                    "이 트로피, 연구실에 불 켜 둔 값이다",
                    "실력이 증명됐다. 내년엔 더 크게 앞서겠다",
                    "기술은 거짓말을 안 한다. 그뿐이다");
            case "popular" -> List.of(
                    "온 국민이 준 상이다. 오늘은 할인 쿠폰을 쏘겠다",
                    "사랑받는 회사가 이긴다는 걸 보여 드렸다",
                    "모두가 써 준 덕분이다. 기념 혜택부터 열겠다",
                    "손님 마음을 얻는 곳이 상도 받는 법이다");
            default -> List.of(
                    "믿고 맡겨 주신 고객 덕분이다. 조용히 더 잘하겠다",
                    "안심하고 쓰는 서비스, 그게 우리의 자랑이다",
                    "기본을 지킨 보람이 있다. 내년에도 묵묵히 가겠다",
                    "화려하진 않아도 믿을 수 있는 회사로 남겠다");
        };
        return lines.get(Math.floorMod(year, lines.size()));
    }

    /** 시상식 달 단체방에서 오가는 말. {비서 키, 말}. */
    static List<String[]> chat(boolean won, String winner, String company, int year) {
        boolean even = Math.floorMod(year, 2) == 0;
        if (won) {
            return even
                    ? List.of(
                            new String[]{"secretary-3", "올해의 AI 기업 " + company + "!! 저 아직도 손 떨려요 🏆"},
                            new String[]{"secretary-2", "연구실 불 끄고 다 같이 봤어요. 울 뻔했네요…"},
                            new String[]{"secretary-1", "운영팀은 서버실에서 만세 불렀어요 🙌"},
                            new String[]{"secretary-6", "트로피는 대표님 방에 둘게요. 내년에도 지켜요!"})
                    : List.of(
                            new String[]{"secretary-6", "대표님, 축하해요! 올해의 주인공은 결국 우리네요!"},
                            new String[]{"secretary-4", "전 직원 단체 사진 찍자고 난리예요. 다들 너무 좋아해요!"},
                            new String[]{"secretary-5", "숫자로 봐도 올해 1등 맞아요. 회식 예산 넉넉히 잡을게요."},
                            new String[]{"secretary-2", "고생한 한 해였는데 이 상 하나로 다 풀리네요."});
        }
        return even
                ? List.of(
                        new String[]{"secretary-3", "대상은 " + winner + "… 박수는 쳤지만 분해요 😤"},
                        new String[]{"secretary-5", "점수표 받아 왔어요. 어디서 갈렸는지 보여요."},
                        new String[]{"secretary-4", "다들 내년엔 우리 차례라고 벼르고 있어요."},
                        new String[]{"secretary-6", "대표님, 성장·경쟁 화면에서 점수표 같이 봐요."})
                : List.of(
                        new String[]{"secretary-6", "올해 대상은 " + winner + " 쪽이네요. 아쉬워요, 대표님."},
                        new String[]{"secretary-1", "그래도 올해 잘 버텼어요. 내년엔 더 단단하게 가요."},
                        new String[]{"secretary-2", "저쪽 수상 소감 들으니까 오기가 생기네요. 바로 준비할게요."},
                        new String[]{"secretary-3", "내년 이맘때엔 우리가 무대에 서요. 꼭이요!"});
    }

    private CompanyAwardLines() {
    }
}
