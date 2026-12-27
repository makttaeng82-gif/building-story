package com.game.buildingstory.web;

import java.util.Map;

/** 회사 전체 슬롯과 부서 슬롯을 나란히 보여 준다. 새 업무는 두 슬롯이 모두 비어야 시작할 수 있다. */
public record CompanyWorkSlotsView(
        int used,
        int limit,
        int reducedByOwnership,
        String works,
        Map<String, DepartmentSlots> departments
) {
    public record DepartmentSlots(String name, int used, int limit) {
        public boolean full() {
            return used >= limit;
        }
    }

    public int free() {
        return Math.max(0, limit - used);
    }

    /** 회사 전체 슬롯이 모자랄 때만 이유를 알려 준다. */
    public String shortageText(int need) {
        if (free() >= need) return "";
        return (free() == 0 ? "회사 전체 슬롯이 모두 찼습니다."
                : "회사 전체 슬롯이 " + need + "개 필요한데 " + free() + "개 남았습니다.")
                + (works.isEmpty() ? "" : " 지금 쓰는 일: " + works + ".")
                + " " + (used + need - limit) + "개가 비면 시작할 수 있습니다.";
    }
}
