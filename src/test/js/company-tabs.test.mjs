import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { test } from "node:test";
import { setupCompanyTabs, showCompanyTab } from "../../main/resources/static/company-tabs.js";

const NAMES = ["run", "delegate", "growth", "records"];

function element(dataset, attributes = {}) {
    const listeners = [];
    return {
        dataset, hidden: false, textContent: "",
        getAttribute: (name) => attributes[name],
        setAttribute: (name, value) => { attributes[name] = value; },
        addEventListener: (type, listener) => listeners.push(listener),
        getBoundingClientRect: () => ({ top: 10 }),
        scrollIntoView() {},
        click: () => listeners.forEach((listener) => listener())
    };
}

function page(stored = {}) {
    const storage = new Map(Object.entries(stored));
    const tabs = NAMES.map((name) => element({ companyTab: name }));
    const panels = NAMES.map((name) => element({ companyTabPanel: name }));
    const urgent = element({});
    const more = element({ keepOpen: "decisions", openLabel: "접기", closedLabel: "나머지 2건 보기" }, { "aria-controls": "more" });
    const rest = element({});
    globalThis.window = { sessionStorage: { getItem: (key) => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value) } };
    globalThis.document = {
        getElementById: () => rest,
        querySelector: (selector) => (selector === "[data-company-urgent-line]" ? urgent : tabs[0]),
        querySelectorAll: (selector) => (selector === "[data-keep-open]" ? [more]
            : selector === "[data-company-tab-panel]" ? panels : tabs)
    };
    return { storage, tabs, urgent, more, rest, open: () => panels.filter((panel) => !panel.hidden).map((panel) => panel.dataset.companyTabPanel) };
}

test("one panel is open at a time and the choice survives a reload", () => {
    const first = page();
    setupCompanyTabs();
    assert.deepEqual(first.open(), ["run"]);
    assert.equal(first.urgent.hidden, true);
    first.tabs[1].click();
    assert.deepEqual(first.open(), ["delegate"]);
    assert.equal(first.urgent.hidden, false);

    const second = page(Object.fromEntries(first.storage));
    setupCompanyTabs();
    assert.deepEqual(second.open(), ["delegate"]);
});

test("an unknown tab name leaves the screen as it is", () => {
    const view = page();
    setupCompanyTabs();
    showCompanyTab("missing");
    assert.deepEqual(view.open(), ["run"]);
});

test("the opened list stays open after a reload", () => {
    const first = page();
    setupCompanyTabs();
    assert.equal(first.rest.hidden, true);
    first.more.click();
    assert.equal(first.rest.hidden, false);

    const second = page(Object.fromEntries(first.storage));
    setupCompanyTabs();
    assert.equal(second.rest.hidden, false);
    assert.equal(second.more.textContent, "접기");
    second.more.click();
    assert.equal(second.rest.hidden, true);
});

test("work-queue navigation opens the records tab first", () => {
    const source = fs.readFileSync(path.resolve(import.meta.dirname, "../../main/resources/static/app.js"), "utf8");
    const branch = source.match(/rawTargetKey === "work-queue"\) \{([\s\S]*?)return;/)[1];
    assert.ok(branch.indexOf('showCompanyTab("records")') >= 0 && branch.indexOf('showCompanyTab("records")') < branch.indexOf("scrollIntoView"));
});
