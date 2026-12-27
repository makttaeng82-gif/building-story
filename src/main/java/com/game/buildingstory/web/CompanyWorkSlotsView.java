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

    /** 새 업무를 막는 쪽이 회사인지 부서인지 짧게 알려 준다. 맡을 부서는 쉼표로 잇는다. 막힌 곳이 없으면 빈 문자열이다. */
    public String blocker(int need, String departmentKeys) {
        if (free() < need) return "회사 전체 슬롯 부족";
        for (String key : departmentKeys.split(",")) {
            DepartmentSlots department = departments.get(key);
            if (department != null && department.full()) return department.name() + " 슬롯 부족";
        }
        return "";
    }

    /** 회사 전체 슬롯이 모자랄 때만 이유를 알려 준다. */
    public String shortageText(int need) {
        if (free() >= need) return "";
        if (limit < need) return "회사 전체 슬롯 한도가 " + limit + "개라 " + need + "개를 쓰는 업무는 시작할 수 없습니다.";
        return (free() == 0 ? "회사 전체 슬롯이 모두 찼습니다."
                : "회사 전체 슬롯이 " + need + "개 필요한데 " + free() + "개 남았습니다.")
                + (works.isEmpty() ? "" : " 지금 쓰는 일: " + works + ".")
                + " " + (used + need - limit) + "개가 비면 시작할 수 있습니다.";
    }
}
