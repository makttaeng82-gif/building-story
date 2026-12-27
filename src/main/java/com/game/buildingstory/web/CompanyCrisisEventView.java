package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyServiceIncident;
import com.game.buildingstory.domain.CompanyServiceIncidentSeverity;
import com.game.buildingstory.domain.CompanyServiceIncidentStatus;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 사옥 무대용 위기·운영중단·재가동 이벤트 및 상단 사옥 상태 사진 뷰.
 * - 기존 세이브에서 이미 장애 중이거나 운영중단인 경우(이벤트 컬럼 null)는 장면을 만들지 않는다.
 */
public final class CompanyCrisisEventView {
    private static final String OPS_SECRETARY_KEY = "secretary-1";
    private static final String[] RESUME_LINES = {
            "대표님, 밀린 정리 마치고 모두 자리로 돌아왔습니다.",
            "대표님, 서버 점검 끝났습니다. 지금부터 다시 열어 둘게요.",
            "대표님, 다들 준비됐습니다. 오늘부터 다시 시작하죠."
    };

    private CompanyCrisisEventView() {}

    public record CrisisScene(
            String key,
            String mode,
            int hqLevel,
            String companyName,
            int periodIndex,
            String chip,
            String title,
            String sub,
            String next,
            String who,
            String face,
            String say
    ) {
        public String toJson() {
            StringBuilder sb = new StringBuilder(220);
            sb.append("{\"key\":\"").append(escape(key)).append('"')
                    .append(",\"mode\":\"").append(escape(mode)).append('"')
                    .append(",\"hqLevel\":").append(hqLevel)
                    .append(",\"name\":\"").append(escape(companyName)).append('"');
            if (periodIndex > 0) sb.append(",\"periodIndex\":").append(periodIndex);
            sb.append(",\"chip\":\"").append(escape(chip)).append('"')
                    .append(",\"title\":\"").append(escape(title)).append('"')
                    .append(",\"sub\":\"").append(escape(sub)).append('"');
            if (next != null && !next.isEmpty()) sb.append(",\"next\":\"").append(escape(next)).append('"');
            if (who != null && !who.isEmpty()) sb.append(",\"who\":\"").append(escape(who)).append('"');
            if (face != null && !face.isEmpty()) sb.append(",\"face\":\"").append(escape(face)).append('"');
            if (say != null && !say.isEmpty()) sb.append(",\"say\":\"").append(escape(say)).append('"');
            sb.append('}');
            return sb.toString();
        }
    }

    public record HqPhotoState(
            int level,
            int usedSlots,
            int slotLimit,
            String state,
            String imagePath,
            String alt,
            String title
    ) {}

    public static HqPhotoState photoState(
            PlayerCompany company,
            int hqLevel,
            String hqDisplayName,
            int usedSlots,
            int slotLimit,
            Optional<CompanyServiceIncident> activeIncident
    ) {
        int lv = Math.max(1, Math.min(5, hqLevel));
        String state;
        String desc;
        if (company != null && company.isOperationsSuspended()) {
            state = "SUSPENDED";
            desc = "운영 중단 · 사옥 소등";
        } else if (activeIncident.filter(i -> i.getSeverity() == CompanyServiceIncidentSeverity.CRITICAL).isPresent()) {
            state = "CRITICAL";
            desc = "치명 장애 발생 · 비상등 점등";
        } else {
            state = "NORMAL";
            desc = "회사 전체 슬롯 " + Math.max(0, usedSlots) + " / " + Math.max(1, slotLimit) + " 사용 중";
        }
        String label = (hqDisplayName == null || hqDisplayName.isBlank() ? "본사" : hqDisplayName) + " · " + desc;
        return new HqPhotoState(
                lv,
                Math.max(0, usedSlots),
                Math.max(1, slotLimit),
                state,
                "/assets/hq/night" + lv + ".webp",
                label,
                label
        );
    }

    public static List<CrisisScene> scenesFor(
            Player player,
            PlayerCompany company,
            int hqLevel,
            Optional<CompanyServiceIncident> activeIncident,
            Map<String, OwnedSecretary> secMap,
            String opsSecretaryName,
            String opsSecretaryFace,
            MoneyText moneyText
    ) {
        if (company == null) return List.of();
        int lv = Math.max(1, Math.min(5, hqLevel));
        String name = company.getCompanyName() == null ? "내 기업" : company.getCompanyName();
        List<CrisisScene> out = new ArrayList<>(2);

        String opRaw = company.getLatestOperationEvent();
        if (opRaw != null) {
            CrisisScene op = parseOperation(opRaw, player, company, lv, name, opsSecretaryName, opsSecretaryFace, secMap, moneyText);
            if (op != null) out.add(op);
        }

        String incRaw = company.getLatestIncidentEvent();
        if (incRaw != null && !company.isOperationsSuspended()) {
            CrisisScene inc = parseIncident(incRaw, company, lv, name, activeIncident);
            if (inc != null) out.add(inc);
        }

        return out;
    }

    public static String toJson(List<CrisisScene> scenes) {
        if (scenes == null || scenes.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(256 * scenes.size());
        sb.append('[');
        for (int i = 0; i < scenes.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(scenes.get(i).toJson());
        }
        sb.append(']');
        return sb.toString();
    }

    private static CrisisScene parseIncident(
            String raw,
            PlayerCompany company,
            int lv,
            String name,
            Optional<CompanyServiceIncident> activeIncident
    ) {
        String[] parts = raw.split(":");
        if (parts.length < 4) return null;
        String type = parts[0];
        long id;
        int periodIndex;
        try {
            id = Long.parseLong(parts[1]);
            periodIndex = Integer.parseInt(parts[3]);
        } catch (NumberFormatException ex) {
            return null;
        }
        String kind = parts[2];

        if ("incident".equals(type)) {
            if (activeIncident.isEmpty()) return null;
            CompanyServiceIncident inc = activeIncident.get();
            if (inc.getId() == null || inc.getId() != id
                    || inc.getSeverity() != CompanyServiceIncidentSeverity.CRITICAL) {
                return null;
            }
            String title = switch (kind) {
                case "SECURITY" -> "보안사고가 났습니다";
                case "COMPUTE" -> "연산장비 장애가 났습니다";
                default -> "서비스 장애가 났습니다";
            };
            String sub = switch (kind) {
                case "COMPUTE" -> "연산장비 성능이 떨어졌습니다. 놔두면 이용자와 고객계약이 계속 줄어듭니다.";
                default -> "놔두면 이용자와 고객계약이 계속 줄어듭니다.";
            };
            String next = inc.getStatus() == CompanyServiceIncidentStatus.RESPONSE_REQUIRED
                    ? "아래 [장애 대응하기]에서 바로 결정하세요"
                    : (inc.getStatus() == CompanyServiceIncidentStatus.RESPONSE_IN_PROGRESS
                    ? "AI개발팀과 서비스운영팀이 긴급 대응을 시작했습니다"
                    : "");
            return new CrisisScene(
                    "incident:" + id,
                    "incident",
                    lv,
                    name,
                    periodIndex,
                    "치명 장애",
                    title,
                    sub,
                    next,
                    "",
                    "",
                    ""
            );
        }

        if ("fixed".equals(type)) {
            if (activeIncident.filter(i -> i.getId() != null && i.getId() == id).isPresent()) {
                return null;
            }
            // 두 달 넘게 지난 해결 장면은 오래 지난 일이라 재생하지 않는다.
            if (company.getMarketMonthsProcessed() - periodIndex > 2) {
                return null;
            }
            String title = switch (kind) {
                case "SECURITY" -> "보안 대응을 마쳤습니다";
                case "COMPUTE" -> "연산장비가 돌아왔습니다";
                default -> "서비스가 돌아왔습니다";
            };
            return new CrisisScene(
                    "fixed:" + id,
                    "fixed",
                    lv,
                    name,
                    periodIndex,
                    "장애 해결",
                    title,
                    "긴급 대응이 끝나 다시 정상으로 운영합니다.",
                    "",
                    "",
                    "",
                    ""
            );
        }

        return null;
    }

    private static CrisisScene parseOperation(
            String raw,
            Player player,
            PlayerCompany company,
            int lv,
            String name,
            String opsSecretaryName,
            String opsSecretaryFace,
            Map<String, OwnedSecretary> secMap,
            MoneyText moneyText
    ) {
        String[] parts = raw.split(":");
        if (parts.length < 3) return null;
        String type = parts[0];
        if ("stop".equals(type)) {
            if (!company.isOperationsSuspended()) return null;
            int periodIndex;
            long unpaid;
            try {
                periodIndex = Integer.parseInt(parts[1]);
                unpaid = Long.parseLong(parts[2]);
            } catch (NumberFormatException ex) {
                return null;
            }
            long actualUnpaid = company.getUnpaidSettlementAmount() > 0 ? company.getUnpaidSettlementAmount() : unpaid;
            String sub = actualUnpaid > 0
                    ? "못 낸 돈 " + moneyText.format(actualUnpaid) + "이 남았습니다."
                    : "운영 자금이 부족해 회사 운영이 멈췄습니다.";
            return new CrisisScene(
                    "stop:" + periodIndex,
                    "stop",
                    lv,
                    name,
                    periodIndex,
                    "운영 중단",
                    "회사가 멈췄습니다",
                    sub,
                    "유상증자로 다시 시작할 수 있습니다",
                    "",
                    "",
                    ""
            );
        }

        if ("resume".equals(type)) {
            if (company.isOperationsSuspended()) return null;
            int day;
            try {
                day = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ex) {
                return null;
            }
            // 두 달(60일) 넘게 지난 재가동 장면은 재생하지 않는다.
            if (player != null && player.getElapsedDays() - day > 60) {
                return null;
            }
            String who = "";
            String face = "";
            String say = "";
            if (secMap != null && secMap.containsKey(OPS_SECRETARY_KEY)
                    && opsSecretaryName != null && !opsSecretaryName.isBlank()) {
                who = opsSecretaryName + " · 운영 담당";
                face = opsSecretaryFace == null ? "" : opsSecretaryFace;
                say = RESUME_LINES[Math.floorMod(day, RESUME_LINES.length)];
            }
            return new CrisisScene(
                    "resume:" + day,
                    "resume",
                    lv,
                    name,
                    0,
                    "다시 운영 시작",
                    "회사가 다시 움직입니다",
                    "못 낸 돈을 모두 갚고 다시 문을 열었습니다.",
                    "",
                    who,
                    face,
                    say
            );
        }
        return null;
    }

    private static String escape(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<' -> out.append("\\u003c");
                case '>' -> out.append("\\u003e");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
