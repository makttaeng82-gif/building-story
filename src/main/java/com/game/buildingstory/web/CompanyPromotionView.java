package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.service.CompanyCustomerContractService.ContractStep;

import java.util.List;

/** 승급한 뒤 한 번만 보여 주는 카드다. 달라진 규칙과 바로 할 일을 담는다. */
public record CompanyPromotionView(
        String fromName,
        String stageName,
        List<Rule> rules,
        ContractStep next,
        String settlementText
) {
    public record Rule(String label, String detail) {}

    static CompanyPromotionView of(CompanyGrowthStage stage, ContractStep next, CompanySettlementResultView settlement) {
        CompanyGrowthStage from = CompanyGrowthStage.values()[stage.ordinal() - 1];
        int workSlots = stage.getMajorWorkSlotLimit() - from.getMajorWorkSlotLimit();
        long salaryPercent = Math.round(
                (stage.getGeneralSalaryMultiplier() / from.getGeneralSalaryMultiplier() - 1) * 100);
        Rule unlocked = switch (stage) {
            case GROWTH -> new Rule("프로 요금제가 열렸습니다",
                    "제품 완성도 40부터 이용자 일부가 자동으로 옮겨 갑니다. 가격은 일반의 10배, 처리용량은 6배입니다."
                            + " 이용자 수가 줄어 보여도 매출은 늘 수 있습니다.");
            case MIDSIZE -> new Rule("본사 Lv.4와 런던 지사가 열렸습니다",
                    "사옥 화면에서 착공할 수 있습니다. 본사 Lv.4는 업무효율과 기업계약 단가를 높이고 계약 한도를 1건 더 늘립니다.");
            case LARGE -> new Rule("맥스 요금제가 열렸습니다",
                    "완성도 70, 안정성 75, 보안성 70과 시장 평균 이상의 기술력을 갖추면 자동으로 늘어납니다."
                            + " 가격은 일반의 50배, 처리용량은 20배입니다.");
            default -> new Rule("모든 성장단계를 달성했습니다", "가장 큰 전략계약까지 받을 수 있습니다.");
        };
        return new CompanyPromotionView(from.getDisplayName(), stage.getDisplayName(), List.of(
                unlocked,
                new Rule(stage == CompanyGrowthStage.MIDSIZE ? "중견 고객 6곳과 계약할 수 있습니다" : "더 많은 일을 동시에 할 수 있습니다",
                        "기업계약 한도 +" + (stage.getContractLimit() - from.getContractLimit()) + "건"
                                + (workSlots == 0 ? "" : ", 주요 업무 +" + workSlots + "개")),
                new Rule("일반직원 급여가 오릅니다",
                        "12개월에 걸쳐 " + salaryPercent + "% 오릅니다.")),
                next, settlement == null ? "" : settlement.period() + " · " + settlement.headline());
    }
}
