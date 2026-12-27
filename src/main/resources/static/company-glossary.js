import { isFrontPage } from "./front-page.js?v=1";
import { COMPANY_TERMS } from "./company-terms.js";

/*
 * 기업 화면 낱말 풀이(인라인 점선 밑줄 + 제자리 팝오버).
 * - 설명 글은 company-terms.js(도움말과 동일 원본)만 사용한다.
 * - 한 탭에서 같은 낱말은 처음 나오는 라벨/제목 1곳에만 밑줄을 긋는다.
 * - 버튼·링크·접힌 목록 제목(summary)·반복 표 행 안에는 긋지 않는다.
 * - 풀이가 열려 있어도 시간은 멈추지 않으며, 날짜가 바뀌어 새로 고쳐져도 유지된다.
 */

const OPEN_STORAGE_KEY = () => "buildingStory.companyGlossaryOpen." + document.body.dataset.achievementPlayer;
const CANDIDATE_SELECTOR = [
    "[data-co-label]",
    "dt",
    "th",
    "h2",
    "h3",
    "h4",
    ".cg-fstep > span",
    ".cg-fstep > em",
    ".company-operation-group > header > span"
].join(", ");

const SKIP_ANCESTOR_SELECTOR = "button, a, details, summary, label, input, select, textarea, [role='button'], .company-operation-row, .cd-row, tbody, dialog, [data-co-term-skip]";

/**
 * 기업 화면에 밑줄을 그을 낱말과 실제 화면 표기 매핑.
 * 제외 6개(업무량·인프라·갱신·거점·이사회·신용등급) 및 대화/주식/버튼 전용 단어는 포함하지 않는다.
 * "최근 월매출"은 "매달 구독 매출"과 값이 달라 매핑하지 않는다.
 */
const ALLOWED_MATCHERS = [
    ["영업이익", ["영업이익"]],
    ["매달 구독 매출", ["매달 구독 매출"]],
    ["법인세", ["법인세"]],
    ["회사채", ["회사채"]],
    ["차환", ["차환"]],
    ["배당", ["배당"]],
    ["운영중단 · 미지급", ["운영중단", "미지급"]],
    ["점유율", ["실제 이용 점유율", "점유율"]],
    ["안정성", ["안정성"]],
    ["완성도", ["완성도"]],
    ["보안성", ["보안성"]],
    ["브랜드", ["브랜드"]],
    ["마케팅효과", ["마케팅효과"]],
    ["약속 위반 (SLA)", ["약속 위반", "SLA"]],
    ["기술부채", ["기술부채"]],
    ["벤치마크", ["벤치마크"]],
    ["클라우드", ["클라우드"]],
    ["연산망", ["연산망"]],
    ["가동률", ["가동률"]],
    ["병목", ["병목"]],
    ["연산효율", ["연산효율"]],
    ["슬롯", ["슬롯"]],
    ["숙련", ["숙련"]],
    ["신뢰도", ["신뢰도"]],
    ["기업가치", ["기업가치"]],
    ["유상증자", ["유상증자"]],
    ["지분", ["지분"]],
    ["시리즈 A·B", ["시리즈 A·B", "시리즈 A · B", "시리즈 A", "시리즈 B"]],
    ["공모", ["공모"]],
    ["상장(IPO)", ["상장(IPO)", "IPO"]],
    ["자사주 매입·소각", ["자사주 매입·소각"]],
    ["구주 블록딜", ["구주 블록딜", "블록딜"]],
    ["시너지", ["시너지"]]
];

/** company-terms.js에서 허용된 낱말 사전을 만든다(단위 테스트 가능). */
export function buildGlossaryIndex() {
    const byTerm = new Map();
    for (const group of COMPANY_TERMS) {
        for (const item of group.terms) {
            byTerm.set(item.term, item);
        }
    }
    const entries = [];
    const patterns = [];
    for (const [termKey, aliases] of ALLOWED_MATCHERS) {
        const item = byTerm.get(termKey);
        if (!item) continue;
        entries.push(item);
        for (const alias of aliases) {
            patterns.push({ alias, item });
        }
    }
    patterns.sort((a, b) => b.alias.length - a.alias.length);
    return { byTerm, entries, patterns };
}

/** 텍스트에서 아직 이 탭에서 쓰이지 않은 첫 매칭 낱말을 찾는다. */
export function findTermMatch(text, patterns, seenTerms) {
    if (!text) return null;
    for (const { alias, item } of patterns) {
        if (seenTerms.has(item.term)) continue;
        if (alias === "신뢰도" && text.includes("예측")) continue;
        const idx = alias === "공모" ? text.search(/공모(?!가)/) : text.indexOf(alias);
        if (idx >= 0) {
            return { idx, length: alias.length, matchedText: alias, item };
        }
    }
    return null;
}

/** 뷰포트 가장자리와 390px 폭에서 잘리지 않도록 팝오버 좌표를 계산한다. */
export function computePopoverPosition(triggerRect, popWidth, popHeight, vw, vh, groupRect = triggerRect) {
    const pad = 12;
    const gap = 8;
    const maxW = Math.min(popWidth, vw - pad * 2);
    let left = triggerRect.left + triggerRect.width / 2 - maxW / 2;
    left = Math.max(pad, Math.min(left, vw - maxW - pad));

    // 가로 중심은 누른 낱말에 맞추고 세로로는 값까지 비워 둔다.
    let top = Math.max(pad, groupRect.bottom + gap);
    let placement = "bottom";
    if (top + popHeight > vh - pad && groupRect.top - gap - popHeight >= pad) {
        top = Math.min(groupRect.top - gap - popHeight, vh - pad - popHeight);
        placement = "top";
    } else if (top + popHeight > vh - pad) {
        top = Math.max(pad, vh - popHeight - pad);
    }
    return { left: Math.round(left), top: Math.round(top), placement };
}

function readOpenTerm() {
    try {
        return window.sessionStorage.getItem(OPEN_STORAGE_KEY()) || "";
    } catch {
        return "";
    }
}

function writeOpenTerm(term) {
    try {
        if (!term) window.sessionStorage.removeItem(OPEN_STORAGE_KEY());
        else window.sessionStorage.setItem(OPEN_STORAGE_KEY(), term);
    } catch {}
}

function isTriggerVisible(el) {
    if (!el || !el.isConnected) return false;
    if (el.closest("[hidden]")) return false;
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
}

export function setupCompanyGlossary({ openHelpTopic } = {}) {
    const root = document.querySelector(".company-dashboard");
    if (!root) {
        // 다른 화면으로 이동하면 떠 있던 기업 낱말 상태는 비운다.
        if (isFrontPage()) writeOpenTerm("");
        else window.addEventListener("buildingStory:shown", () => writeOpenTerm(""), { once: true });
        return;
    }

    const { byTerm, patterns } = buildGlossaryIndex();
    const occurrences = new Map();
    const scopeOf = (el) => el.closest("[data-company-tab-panel]") || el.closest(".company-band") || root;

    // 1) 후보 라벨/제목에 한 탭당 1회씩 점선 밑줄 버튼 삽입
    const candidates = root.querySelectorAll(CANDIDATE_SELECTOR);
    candidates.forEach((el) => {
        if (el.closest(SKIP_ANCESTOR_SELECTOR) || el.querySelector("a,button,input,select")) return;
        if (!el.closest(".company-band") && el.textContent.trim() === "영업이익") return;
        if (el.querySelector(".co-term-btn")) return;

        const scope = scopeOf(el);
        // 직접 자식 텍스트 노드만 대상으로 안전하게 치환한다.
        for (const node of [...el.childNodes]) {
            if (node.nodeType !== Node.TEXT_NODE) continue;
            const raw = node.nodeValue || "";
            const match = findTermMatch(raw, patterns, new Set());
            if (!match || (match.item.term === "점유율" && !el.closest(".company-band"))) continue;

            const before = raw.slice(0, match.idx);
            const after = raw.slice(match.idx + match.length);
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "co-term-btn";
            btn.dataset.coTerm = match.item.term;
            btn.dataset.coScope = scope.dataset.companyTabPanel || "band";
            btn.setAttribute("aria-expanded", "false");
            btn.setAttribute("aria-haspopup", "dialog");
            btn.textContent = match.matchedText;

            const frag = document.createDocumentFragment();
            if (before) frag.append(document.createTextNode(before));
            frag.append(btn);
            if (after) frag.append(document.createTextNode(after));
            node.replaceWith(frag);
            const key = btn.dataset.coScope + "|" + match.item.term;
            if (!occurrences.has(key)) occurrences.set(key, []);
            occurrences.get(key).push({ el, btn, text: document.createTextNode(btn.textContent) });
            break;
        }
    });

    // 같은 탭의 상세나 지표가 바뀌면 보이는 첫 라벨에만 버튼을 둔다.
    const duplicates = [...occurrences.values()].filter(group => group.length > 1);
    function syncTerms() {
        const first = duplicates.map(group => group.find(entry => isTriggerVisible(entry.el)));
        duplicates.forEach((group, i) => {
            for (const entry of group) {
                const { btn, text } = entry;
                if (entry === first[i]) text.replaceWith(btn);
                else btn.replaceWith(text);
            }
        });
        if (activeTrigger && !isTriggerVisible(activeTrigger)) close();
    }
    const observer = new MutationObserver(syncTerms);
    root.querySelectorAll("[data-company-tab-panel], [data-company-detail-section], .company-detail-view, .company-detail-metrics")
        .forEach(el => observer.observe(el, { attributeFilter: ["class", "hidden"] }));
    window.addEventListener("resize", syncTerms);

    // 2) 팝오버 DOM (시간을 멈추지 않는 일반 aside, 사옥 무대 z-index 48보다 아래인 44)
    const pop = document.createElement("aside");
    pop.className = "co-term-pop";
    pop.setAttribute("role", "dialog");
    pop.setAttribute("aria-label", "낱말 풀이");
    pop.hidden = true;
    pop.innerHTML = `
        <header class="co-term-head">
            <strong data-co-term-title></strong>
            <button type="button" class="co-term-close" data-co-term-close aria-label="풀이 닫기">×</button>
        </header>
        <p class="co-term-body" data-co-term-text></p>
        <footer class="co-term-foot">
            <button type="button" class="co-term-more" data-co-term-more>도움말에서 자세히 보기</button>
        </footer>
    `;
    document.body.append(pop);

    const titleEl = pop.querySelector("[data-co-term-title]");
    const textEl = pop.querySelector("[data-co-term-text]");
    const closeEl = pop.querySelector("[data-co-term-close]");
    const moreEl = pop.querySelector("[data-co-term-more]");

    let activeTrigger = null;
    let activeItem = null;

    const positionPopover = () => {
        if (pop.hidden || !activeTrigger || !isTriggerVisible(activeTrigger)) return;
        const rect = activeTrigger.getBoundingClientRect();
        const row = activeTrigger.closest("dt")?.parentElement;
        const group = row?.querySelector(":scope > dd") ? row : activeTrigger.closest(".cg-fstep");
        const popRect = pop.getBoundingClientRect();
        const { left, top } = computePopoverPosition(
            rect,
            popRect.width || 300,
            popRect.height || 130,
            window.innerWidth,
            window.innerHeight - (window.innerWidth < 600 ? 68 : 0),
            group?.getBoundingClientRect()
        );
        pop.style.left = `${left}px`;
        pop.style.top = `${top}px`;
    };

    const close = ({ restoreFocus = false } = {}) => {
        if (pop.hidden) return;
        const prev = activeTrigger;
        pop.hidden = true;
        if (prev) prev.setAttribute("aria-expanded", "false");
        activeTrigger = null;
        activeItem = null;
        writeOpenTerm("");
        if (restoreFocus && prev && isTriggerVisible(prev)) {
            prev.focus();
        }
    };

    const openFor = (trigger, { persist = true } = {}) => {
        const termKey = trigger?.dataset?.coTerm;
        const item = termKey ? byTerm.get(termKey) : null;
        if (!item) return;
        if (activeTrigger && activeTrigger !== trigger) {
            activeTrigger.setAttribute("aria-expanded", "false");
        }
        activeTrigger = trigger;
        activeItem = item;
        trigger.setAttribute("aria-expanded", "true");
        titleEl.textContent = item.term;
        textEl.textContent = item.text;
        moreEl.hidden = !(item.topicId && typeof openHelpTopic === "function");
        pop.hidden = false;
        positionPopover();
        if (persist) {
            closeEl.focus({ preventScroll: true });
            writeOpenTerm(trigger.dataset.coScope + "|" + item.term);
        }
    };

    root.addEventListener("click", (ev) => {
        const trigger = ev.target?.closest?.(".co-term-btn");
        if (!trigger) return;
        ev.preventDefault();
        ev.stopPropagation();
        if (activeTrigger === trigger && !pop.hidden) {
            close();
        } else {
            openFor(trigger);
        }
    });

    closeEl.addEventListener("click", () => close({ restoreFocus: true }));

    moreEl.addEventListener("click", () => {
        const topicId = activeItem?.topicId;
        close();
        if (topicId && typeof openHelpTopic === "function") {
            openHelpTopic(topicId);
        }
    });

    document.addEventListener("pointerdown", (ev) => {
        if (pop.hidden) return;
        if (pop.contains(ev.target) || ev.target?.closest?.(".co-term-btn")) return;
        close();
    });

    document.addEventListener("keydown", (ev) => {
        if (ev.key === "Escape" && !pop.hidden && !document.querySelector("dialog[open]")) {
            ev.preventDefault();
            close({ restoreFocus: true });
        }
    });

    syncTerms();
    window.addEventListener("resize", positionPopover);
    window.addEventListener("scroll", positionPopover, { passive: true, capture: true });

    // 탭 전환 시 현재 트리거가 숨겨지면 닫는다.
    document.querySelectorAll("[data-company-tab]").forEach((tabBtn) => {
        tabBtn.addEventListener("click", () => {
            window.requestAnimationFrame(() => {
                if (!pop.hidden && (!activeTrigger || !isTriggerVisible(activeTrigger))) {
                    close();
                }
            });
        });
    });

    // 날짜가 바뀌어 새로 고쳐져도 열려 있던 풀이를 그대로 복원한다.
    const restore = () => {
        syncTerms();
        const savedTerm = readOpenTerm();
        if (!savedTerm) return;
        const trigger = [...root.querySelectorAll(".co-term-btn")].find(b =>
            b.dataset.coScope + "|" + b.dataset.coTerm === savedTerm && isTriggerVisible(b));
        if (trigger) openFor(trigger, { persist: false });
        else writeOpenTerm("");
    };
    if (isFrontPage()) window.requestAnimationFrame(restore);
    else window.addEventListener("buildingStory:shown", restore, { once: true });
}
