import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { COMPANY_TERMS } from "../../main/resources/static/company-terms.js";

const helpSource = readFileSync(
    new URL("../../main/resources/static/help-modal.js", import.meta.url),
    "utf8"
);

test("기업 낱말 풀이는 5개 주제에 51개 낱말을 담고 중복이 없다", () => {
    assert.deepEqual(COMPANY_TERMS.map((group) => group.id), [
        "glossary-money",
        "glossary-users-service",
        "glossary-tech-compute",
        "glossary-org",
        "glossary-invest-ipo"
    ]);
    assert.deepEqual(COMPANY_TERMS.map((group) => group.terms.length), [8, 11, 14, 6, 12]);
    const names = COMPANY_TERMS.flatMap((group) => group.terms.map((item) => item.term));
    assert.equal(names.length, 51);
    assert.equal(new Set(names).size, 51);
});

test("낱말 풀이는 세 문장 이내의 쉬운 글이고 어려운 말이나 주제 화살표를 쓰지 않는다", () => {
    for (const group of COMPANY_TERMS) {
        for (const item of group.terms) {
            const sentences = (item.text.match(/\./g) || []).length;
            assert.ok(sentences >= 1 && sentences <= 3, `${item.term}: 문장 수 ${sentences}`);
            assert.ok(item.text.length <= 100, `${item.term}: 길이 ${item.text.length}`);
            assert.doesNotMatch(
                item.text,
                /EV|MRR|스탯|딥테크|스위칭|처리수요|매출배수|프로·맥스|→/,
                `${item.term}: 어려운 말`
            );
            assert.ok(!/별도 수치|별도의 수치/.test(item.text), `${item.term}: 수치 없음만으로 끝냄`);
        }
    }
});

test("낱말 풀이의 연결 주제 id는 모두 실제 도움말 주제이고 도움말이 이 파일을 가져다 쓴다", () => {
    const topicIds = new Set([...helpSource.matchAll(/\bid: "([^"]+)",/g)].map((match) => match[1]));
    for (const group of COMPANY_TERMS) {
        for (const item of group.terms) {
            assert.ok(topicIds.has(item.topicId), `${item.term}: 없는 주제 ${item.topicId}`);
        }
    }
    assert.match(helpSource, /import \{ COMPANY_TERMS \} from "\.\/company-terms\.js/);
    assert.match(helpSource, /COMPANY_GLOSSARY_CATEGORY,/);
    assert.match(helpSource, /help-modal-term-link/);
    assert.ok(!helpSource.includes('id: "annual-report-asset-flow"'));
});
