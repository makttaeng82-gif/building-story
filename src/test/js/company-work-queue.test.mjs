import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { test } from "node:test";
import { setupCompanyFold } from "../../main/resources/static/company-fold.js";

const appJsPath = path.resolve(import.meta.dirname, "../../main/resources/static/app.js");

function extractWorkQueueBranch() {
    const source = fs.readFileSync(appJsPath, "utf8");
    const match = source.match(/if\s*\(\s*rawTargetKey\s*===\s*"work-queue"\s*\)\s*\{([\s\S]*?)return;\s*\}/);
    assert.ok(match, "app.js must contain work-queue branch in navigateToCompanyTarget");
    return new Function("dashboard", "pulseFocusElement", match[1]);
}

function createFakeDom(initialFoldStorage = "") {
    const storage = new Map();
    if (initialFoldStorage) storage.set("buildingStory.companyFolds", initialFoldStorage);

    const makeClassList = (initial = []) => {
        const set = new Set(initial);
        return {
            add: (c) => set.add(c),
            remove: (c) => set.delete(c),
            contains: (c) => set.has(c),
            toggle: (c, force) => {
                if (force === undefined) {
                    if (set.has(c)) { set.delete(c); return false; }
                    set.add(c); return true;
                }
                if (force) { set.add(c); return true; }
                set.delete(c); return false;
            }
        };
    };

    const toggleListeners = [];
    const toggleBtn = {
        attrs: {},
        textContent: "접기 ▴",
        setAttribute(k, v) { this.attrs[k] = v; },
        getAttribute(k) { return this.attrs[k]; },
        addEventListener(type, fn) { if (type === "click") toggleListeners.push(fn); },
        click() { toggleListeners.forEach((fn) => fn({ target: toggleBtn })); }
    };

    const allListeners = [];
    const allBtn = {
        hidden: true,
        textContent: "모두 접기",
        addEventListener(type, fn) { if (type === "click") allListeners.push(fn); },
        click() { allListeners.forEach((fn) => fn({ target: allBtn })); }
    };

    const scrolled = [];
    const recordsSection = {
        id: "",
        dataset: { fold: "records", foldName: "업무·뉴스·보고" },
        classList: makeClassList(["company-records"]),
        querySelector(sel) {
            if (sel === "[data-fold-toggle]") return toggleBtn;
            return null;
        },
        scrollIntoView(opts) { scrolled.push(opts); }
    };

    const dashboard = {
        querySelector(sel) {
            const parts = sel.split(",").map((s) => s.trim());
            if (parts.includes(".company-records")) return recordsSection;
            return null;
        }
    };

    const prevWindow = globalThis.window;
    const prevDocument = globalThis.document;
    globalThis.window = {
        localStorage: {
            getItem: (k) => storage.has(k) ? storage.get(k) : null,
            setItem: (k, v) => storage.set(k, String(v))
        }
    };
    globalThis.document = {
        querySelectorAll(sel) {
            if (sel === "[data-fold]") return [recordsSection];
            return [];
        },
        querySelector(sel) {
            if (sel === "[data-fold-all]") return allBtn;
            return null;
        },
        addEventListener() {}
    };

    const restore = () => {
        globalThis.window = prevWindow;
        globalThis.document = prevDocument;
    };

    return { recordsSection, toggleBtn, allBtn, dashboard, storage, scrolled, restore };
}

test("work-queue navigation unfolds folded .company-records via company-fold and scrolls to it", () => {
    const env = createFakeDom("records");
    try {
        setupCompanyFold();
        assert.equal(env.recordsSection.classList.contains("is-folded"), true);
        assert.equal(env.toggleBtn.getAttribute("aria-expanded"), "false");
        assert.equal(env.toggleBtn.textContent, "펼치기 ▾");

        const pulsed = [];
        const runWorkQueue = extractWorkQueueBranch();
        runWorkQueue(env.dashboard, (el) => pulsed.push(el));

        assert.equal(env.recordsSection.classList.contains("is-folded"), false);
        assert.equal(env.toggleBtn.getAttribute("aria-expanded"), "true");
        assert.equal(env.toggleBtn.textContent, "접기 ▴");
        assert.equal(env.allBtn.textContent, "모두 접기");
        assert.equal(env.storage.get("buildingStory.companyFolds"), "");
        assert.equal(env.scrolled.length, 1);
        assert.equal(pulsed[0], env.recordsSection);
    } finally {
        env.restore();
    }
});

test("work-queue navigation keeps already-expanded .company-records open and scrolls to it", () => {
    const env = createFakeDom("");
    try {
        setupCompanyFold();
        assert.equal(env.recordsSection.classList.contains("is-folded"), false);

        const pulsed = [];
        const runWorkQueue = extractWorkQueueBranch();
        runWorkQueue(env.dashboard, (el) => pulsed.push(el));

        assert.equal(env.recordsSection.classList.contains("is-folded"), false);
        assert.equal(env.toggleBtn.getAttribute("aria-expanded"), "true");
        assert.equal(env.toggleBtn.textContent, "접기 ▴");
        assert.equal(env.scrolled.length, 1);
        assert.equal(pulsed[0], env.recordsSection);
    } finally {
        env.restore();
    }
});
