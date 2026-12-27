import assert from "node:assert/strict";
import { test } from "node:test";
import { buildGlossaryIndex, computePopoverPosition, findTermMatch } from "../../main/resources/static/company-glossary.js";

const { entries, patterns } = buildGlossaryIndex();

test("화면 풀이는 도움말 33개만 쓰고 비슷한 다른 지표는 건너뛴다", () => {
    assert.equal(entries.length, 33);
    for (const text of ["최근 월매출", "업무량", "인프라", "갱신", "거점", "이사회", "신용등급", "예측 신뢰도", "상장일", "공모가", "예상 공모가", "확정 공모가"]) {
        assert.equal(findTermMatch(text, patterns, new Set()), null);
    }
    assert.equal(findTermMatch("공모가와 공모", patterns, new Set()).idx, 5);
    assert.equal(findTermMatch("매달 구독 매출", patterns, new Set()).item.term, "매달 구독 매출");
    assert.equal(findTermMatch("시리즈 A · B", patterns, new Set(["시리즈 A·B"])), null);
});

test("390 화면 오른쪽 아래에서는 폰 위로 풀이를 옮긴다", () => {
    const rect = { left: 350, width: 40, top: 620, bottom: 646 };
    const pos = computePopoverPosition(rect, 320, 164, 390, 844 - 68);
    assert.equal(pos.placement, "top");
    assert.ok(pos.left >= 12 && pos.left + 320 <= 378);
});

test("영업이익은 금액 아래에 두되 가로 중심은 낱말에 맞춘다", () => {
    const label = { left: 600, width: 60, top: 100, bottom: 116 };
    const group = { top: 96, bottom: 148 };
    const pos = computePopoverPosition(label, 320, 164, 1440, 960, group);
    assert.deepEqual(pos, { left: 470, top: 156, placement: "bottom" });
});

test("390 화면에서 라벨 아래에만 공간이 남으면 값 묶음 위로 옮긴다", () => {
    const label = { left: 16, width: 60, top: 570, bottom: 586 };
    const group = { top: 562, bottom: 624 };
    const pos = computePopoverPosition(label, 320, 164, 390, 844 - 68, group);
    assert.equal(pos.placement, "top");
    assert.ok(pos.top + 164 < group.top);
    assert.equal(computePopoverPosition(label, 320, 164, 390, 844 - 68).top, 594);
});
