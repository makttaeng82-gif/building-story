package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;

/** 개인 현금 기록 한 줄이 순자산에서 무슨 일인지 나눈다. 자산 흐름과 월 기록이 같은 기준을 쓴다. */
enum AssetRecordKind {
    RENT, PAY, REPAIR, REMODEL,
    /** 돌려받지 못하는 경매 참가비·입찰 보증금과 강제매각 위약금. */
    BUILDING_COST,
    INTEREST, JOB, SUPPORT, LIVING,
    COMPANY_DIVIDEND, COMPANY_MOVE,
    /** 돈의 자리만 바뀌는 일. 건물 매매, 보증금, 대출 원금. */
    BUILDING_TRADE, DEPOSIT, LOAN_PRINCIPAL,
    IGNORED;

    static AssetRecordKind of(MonthlyRecord record) {
        if (record.getAmount() == null || record.getAmount() == 0L) {
            return IGNORED;
        }
        String title = record.getTitle() == null ? "" : record.getTitle();
        return switch (record.getType()) {
            case RENT_INCOME -> "반전세 보증금 수령".equals(title) ? DEPOSIT : RENT;
            case MOVE_OUT, TENANT_DEPOSIT -> DEPOSIT;
            case LOAN_PAYMENT -> "대출이자".equals(title) ? INTEREST : LOAN_PRINCIPAL;
            case PROPERTY_MANAGER -> title.contains("월급") ? PAY : REPAIR;
            // 법인이 낸 비서 월급도 개인 기록에 남지만 개인 현금은 줄지 않는다.
            case SECRETARY_SALARY -> record.getMemo() != null && record.getMemo().endsWith(" · 법인 지급") ? IGNORED : PAY;
            case REPAIR_COMPLETE -> title.startsWith("리모델링") || title.startsWith("유지보수 공사")
                    || title.startsWith("특화운영사업 전환") ? REMODEL : REPAIR;
            case SALARY_INCOME -> JOB;
            case GOVERNMENT_SUPPORT -> SUPPORT;
            case COMPANY -> COMPANY_MOVE;
            case COMPANY_DIVIDEND -> COMPANY_DIVIDEND;
            case DONATION, LUXURY_ITEM -> LIVING;
            case BUILDING_BUY -> switch (title) {
                case "사치품 구매", "비서 선물" -> LIVING;
                case "경매 참가비", "경매 패찰" -> BUILDING_COST;
                default -> BUILDING_TRADE;
            };
            case BUILDING_SELL -> switch (title) {
                case "선물 환급" -> LIVING;
                case "강제매각 · 특수임대 위약금" -> BUILDING_COST;
                default -> BUILDING_TRADE;
            };
            default -> IGNORED;
        };
    }
}
