import { buildToastTypeControls, classifyToastType, toastTypeLabel } from "./toast-types.js?v=3";

const DURATION_BY_TONE = {
    danger: 7000,
    highlight: 5200,
    info: 4200
};
const MAX_VISIBLE = 5;
const MAX_AGE_MS = 25000;
const TOAST_MODE_KEY = "buildingStory.pref.toastMode";
const TOAST_TYPES_KEY = "buildingStory.pref.toastHiddenTypes";

const DANGER_RE = /퇴거|연체|강제매각|압류|폭락|파산|부족|실패|백지화|중단|위험(?! -\d)|위약금|미지급|계약 종료|장애/;
const HIGHLIGHT_RE = /특수임대|임대 제안|월간 정산|월세 \+|정착지원금|폭등|재개발|리모델링|배당|상장|매각|구매|고용|체결|급매|승급|완공|\d주 (?:매수|매도)|주주가 됐습니다|주주총회 투표/;
const NOISE_RE = /비서 관리 평판 \+\d+$/;
const SETTLEMENT_PART_RE = /^(월간 정산|월세 [+-]|평판 [+-]|이자 [+-]|대출 이자|비서 급여|관리비|운영비|순수익|급여 [+-]|법인세)/;

function readToastMode() {
    try {
        const val = window.localStorage.getItem(TOAST_MODE_KEY);
        if (["all", "important", "custom", "off"].includes(val)) return val;
    } catch {}
    return "all";
}

function readHiddenTypes() {
    try {
        const stored = JSON.parse(window.localStorage.getItem(TOAST_TYPES_KEY));
        if (Array.isArray(stored)) return new Set(stored.filter(toastTypeLabel));
    } catch {}
    return new Set();
}

function classifyTone(text) {
    if (DANGER_RE.test(text)) return "danger";
    if (HIGHLIGHT_RE.test(text)) return "highlight";
    return "info";
}

function formatCompactKoreanWon(amount) {
    const abs = Math.floor(Math.abs(amount));
    if (abs < 10_000) {
        return `${abs.toLocaleString("ko-KR")}원`;
    }
    const jo = Math.floor(abs / 1_000_000_000_000);
    const eok = Math.floor((abs % 1_000_000_000_000) / 100_000_000);
    const man = Math.floor((abs % 100_000_000) / 10_000);
    const parts = [];
    if (jo > 0) parts.push(`${jo.toLocaleString("ko-KR")}조`);
    if (eok > 0) parts.push(`${eok.toLocaleString("ko-KR")}억`);
    if (man > 0) parts.push(`${man.toLocaleString("ko-KR")}만`);
    return `${parts.join(" ")}원`;
}

function formatRawWonNumbers(text) {
    return String(text || "").replace(/(?<![,\d])(?:\d{1,3}(?:,\d{3})+|\d{4,})원/g, (raw) => {
        const num = Number(raw.slice(0, -1).replace(/,/g, ""));
        return Number.isFinite(num) ? formatCompactKoreanWon(num) : raw;
    });
}

const LIMIT_ORDER_HEAD_RE = /^예약\s*(?:일부\s*체결|체결|미체결(?:\(취소\))?)(?:\s*:|$)/;
const LIMIT_ORDER_LEGACY_HEAD_RE = /^예약\s*(?:일부\s*체결|체결|미체결(?:\(취소\))?)$/;
const LIMIT_ORDER_REMAINING_RE = /^\d+주\s*대기$/;

function groupLimitOrderParts(rawParts) {
    const grouped = [];
    for (let i = 0; i < rawParts.length; i += 1) {
        const part = rawParts[i];
        if (LIMIT_ORDER_LEGACY_HEAD_RE.test(part) && i + 1 < rawParts.length && !LIMIT_ORDER_HEAD_RE.test(rawParts[i + 1])) {
            let combined = `${part} · ${rawParts[i + 1]}`;
            i += 1;
            if (i + 1 < rawParts.length && LIMIT_ORDER_REMAINING_RE.test(rawParts[i + 1])) {
                combined += ` · ${rawParts[i + 1]}`;
                i += 1;
            }
            grouped.push(combined);
            continue;
        }
        grouped.push(part);
    }
    return grouped;
}

function splitAndCompactNotice(rawMessage) {
    const trimmed = formatRawWonNumbers((rawMessage || "").trim());
    if (!trimmed) return [];
    const rawParts = groupLimitOrderParts(
        trimmed.split(/\s*·\s*/).map((part) => part.trim()).filter(Boolean)
    );
    if (rawParts.length <= 1) {
        if (NOISE_RE.test(trimmed)) return [];
        return [{ text: trimmed, tone: classifyTone(trimmed) }];
    }

    const warnings = [];
    const settlementParts = [];
    const limitOrderItems = [];
    const highlights = [];
    const normals = [];
    let hasMonthlySettlement = rawParts.some((part) => part.includes("월간 정산"));

    for (const part of rawParts) {
        if (NOISE_RE.test(part)) continue;
        if (LIMIT_ORDER_HEAD_RE.test(part)) {
            const isCancel = /미체결|취소/.test(part);
            limitOrderItems.push({ text: part, tone: isCancel ? "danger" : "highlight" });
        } else if (DANGER_RE.test(part)) {
            warnings.push(part);
        } else if (hasMonthlySettlement && SETTLEMENT_PART_RE.test(part)) {
            settlementParts.push(part);
        } else if (HIGHLIGHT_RE.test(part)) {
            highlights.push(part);
        } else {
            normals.push(part);
        }
    }

    const items = [];
    for (const warning of warnings) {
        items.push({ text: warning, tone: "danger" });
    }
    for (const orderItem of limitOrderItems) {
        items.push(orderItem);
    }
    if (settlementParts.length > 0) {
        items.push({ text: settlementParts.slice(0, 4).join(" · "), tone: "highlight" });
    }
    if (highlights.length > 0) {
        items.push({ text: highlights.join(" · "), tone: "highlight" });
    }
    if (normals.length > 0) {
        items.push({ text: normals.join(" · "), tone: "info" });
    }
    return items;
}

function splitCustomNotice(rawMessage, type) {
    const text = formatRawWonNumbers(rawMessage.trim());
    if (toastTypeLabel(type)) return [{ text, type, tone: type === "warnings" ? "danger" : classifyTone(text) }];

    const parts = groupLimitOrderParts(text.split(/\s*·\s*/).filter(Boolean));
    const items = [];
    for (const part of parts) {
        if (NOISE_RE.test(part)) continue;
        if (part === "월간 정산" && parts.length > 1) continue;

        if (LIMIT_ORDER_HEAD_RE.test(part)) {
            const isCancel = /미체결|취소/.test(part);
            items.push({ text: part, type: "stock-orders", tone: isCancel ? "danger" : "highlight" });
            continue;
        }

        const tone = classifyTone(part);
        const classified = classifyToastType(part);
        const previous = items.at(-1);
        const listingDetail = previous?.type === "stock-ipo" && /^법인\s*조달금/.test(part);
        const previousIsLimitOrder = previous && LIMIT_ORDER_HEAD_RE.test(previous.text);
        if (previous && !previousIsLimitOrder && (listingDetail || classified === previous.type || (!classified && tone !== "danger"))) {
            previous.text += ` · ${part}`;
            if (tone === "danger" || (tone === "highlight" && previous.tone === "info")) previous.tone = tone;
        } else {
            items.push({ text: part, type: classified ?? (tone === "danger" ? "warnings" : "other"), tone });
        }
    }
    return items;
}

export function parseToastNotice(message, { mode = "all", type } = {}) {
    if (!message?.trim()) return [];
    return mode === "custom" ? splitCustomNotice(message, type) : splitAndCompactNotice(message);
}

function setupToastTypeControls(onChange) {
    const panel = document.querySelector("[data-toast-type-settings]");
    if (!panel) return;
    const groups = buildToastTypeControls(panel.querySelector("[data-toast-type-groups]"));
    const modeSelect = document.querySelector(`[data-pref-select="${TOAST_MODE_KEY}"]`);

    function sync(hiddenTypes) {
        const mode = readToastMode();
        if (modeSelect) modeSelect.value = mode;
        panel.hidden = mode !== "custom";
        for (const { groupInput, inputs } of groups) {
            const enabled = inputs.filter((input) => !hiddenTypes.has(input.value)).length;
            groupInput.checked = enabled === inputs.length;
            groupInput.indeterminate = enabled > 0 && enabled < inputs.length;
            inputs.forEach((input) => {
                input.checked = !hiddenTypes.has(input.value);
            });
        }
    }

    panel.addEventListener("change", (event) => {
        const input = event.target;
        const group = groups.find(({ groupInput }) => input === groupInput);
        const hiddenTypes = readHiddenTypes();
        for (const option of group?.inputs ?? [input]) {
            if (input.checked) hiddenTypes.delete(option.value);
            else hiddenTypes.add(option.value);
        }
        try {
            window.localStorage.setItem(TOAST_TYPES_KEY, JSON.stringify([...hiddenTypes]));
        } catch {}
        sync(hiddenTypes);
        onChange(hiddenTypes);
    });

    const refresh = () => sync(readHiddenTypes());
    window.addEventListener("buildingStory:settingsChanged", (event) => {
        if (event.detail.key === TOAST_MODE_KEY) refresh();
    });
    window.addEventListener("storage", (event) => {
        if (event.key === TOAST_MODE_KEY || event.key === TOAST_TYPES_KEY || event.key === null) refresh();
    });
    refresh();
}

function toneBadgeLabel(tone) {
    if (tone === "danger") return "주의";
    if (tone === "highlight") return "알림";
    return "안내";
}

export function setupGameToasts(root, isBlocked) {
    if (!root) {
        setupToastTypeControls(() => {});
        return { push() {}, refresh() {} };
    }
    const storageKey = `buildingStory.gameToasts.${document.body.dataset.achievementPlayer || "default"}`;
    let items = [];
    let pollTimer = null;
    let idSeq = 1;
    let hiddenTypes = readHiddenTypes();
    const hoveredIds = new Set();
    let stageStarted = null;
    let draining = false;
    window.addEventListener("buildingStory:stageStarted", () => {
        if (stageStarted !== null) return;
        stageStarted = Date.now();
        hoveredIds.clear();
        render();
    });
    window.addEventListener("buildingStory:stageEnded", () => {
        if (stageStarted === null) return;
        const now = Date.now();
        for (const item of items) item.createdAt += now - Math.max(stageStarted, item.createdAt);
        stageStarted = null;
        draining = items.length > MAX_VISIBLE;
        render();
    });

    root.classList.add("toast-stack");
    root.innerHTML = "";

    function restore() {
        try {
            const saved = JSON.parse(sessionStorage.getItem(storageKey));
            if (Array.isArray(saved)) {
                items = saved.map((entry) => ({
                    id: idSeq++,
                    message: entry.message,
                    tone: entry.tone || classifyTone(entry.message),
                    type: toastTypeLabel(entry.type) ? entry.type : undefined,
                    customOnly: Boolean(entry.customOnly),
                    createdAt: entry.createdAt || Date.now(),
                    remaining: entry.remaining || DURATION_BY_TONE[entry.tone] || 4200,
                    until: entry.until || 0,
                    shown: Boolean(entry.shown)
                }));
            }
        } catch {}
    }

    function persist() {
        try {
            if (items.length) {
                sessionStorage.setItem(storageKey, JSON.stringify(items.map(({ message, tone, type, customOnly, createdAt, remaining, until, shown }) => ({
                    message, tone, type, customOnly, createdAt, remaining, until, shown
                }))));
            } else {
                sessionStorage.removeItem(storageKey);
            }
        } catch {}
    }

    function dismissById(id) {
        hoveredIds.delete(id);
        items = items.filter((item) => item.id !== id);
        persist();
        render();
    }

    function pruneAndTick() {
        const now = Date.now();
        const mode = readToastMode();
        if (mode === "off") {
            items = [];
            persist();
            return;
        }
        items = items.filter((item) => {
            if (stageStarted === null && !draining && now - item.createdAt >= MAX_AGE_MS && !hoveredIds.has(item.id)) return false;
            if (item.until && item.until <= now && !hoveredIds.has(item.id)) return false;
            return true;
        });
    }

    function render() {
        clearTimeout(pollTimer);
        pruneAndTick();
        const mode = readToastMode();
        if (mode === "custom") {
            items = items.flatMap((item) => {
                if (item.type) return [item];
                return parseToastNotice(item.message, { mode }).map((entry, index) => ({
                    ...item, id: index === 0 ? item.id : idSeq++, message: entry.text, tone: entry.tone, type: entry.type
                }));
            });
            items = items.filter((item) => !hiddenTypes.has(item.type));
        } else {
            items = items.filter((item) => !item.customOnly && (mode !== "important" || item.tone !== "info"));
        }
        trimQueue();
        const now = Date.now();
        const blocked = items.length > 0 && (stageStarted !== null || isBlocked());
        if (blocked) {
            items.forEach((item) => {
                if (item.until) {
                    item.remaining = Math.max(600, item.until - now);
                    item.until = 0;
                }
            });
            root.innerHTML = "";
            root.classList.remove("show");
            persist();
            pollTimer = setTimeout(render, 250);
            return;
        }

        const visibleItems = items.slice(0, MAX_VISIBLE);
        root.classList.toggle("show", visibleItems.length > 0);
        if (visibleItems.length === 0) {
            root.innerHTML = "";
            persist();
            return;
        }

        let nextWakeMs = Infinity;
        const fragment = document.createDocumentFragment();
        visibleItems.forEach((item) => {
            if (!item.until && !hoveredIds.has(item.id)) {
                item.until = now + item.remaining;
            }
            if (!hoveredIds.has(item.id) && item.until) {
                nextWakeMs = Math.min(nextWakeMs, Math.max(120, item.until - now));
            }

            const card = document.createElement("div");
            card.className = `toast-item toast-tone-${item.tone}${item.shown ? " is-restored" : ""}`;
            item.shown = true;
            card.setAttribute("role", item.tone === "danger" ? "alert" : "status");
            card.setAttribute("aria-atomic", "true");
            card.title = "클릭하여 닫기";

            const badge = document.createElement("span");
            badge.className = "toast-tone-badge";
            const typeLabel = mode === "custom" ? toastTypeLabel(item.type) : undefined;
            badge.textContent = typeLabel && item.tone !== "danger"
                ? typeLabel : [toneBadgeLabel(item.tone), typeLabel].filter(Boolean).join(" · ");

            const textEl = document.createElement("p");
            textEl.textContent = item.message;

            const closeBtn = document.createElement("button");
            closeBtn.type = "button";
            closeBtn.setAttribute("aria-label", "알림 닫기");
            closeBtn.innerHTML = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"></path></svg>';

            card.addEventListener("mouseenter", () => {
                hoveredIds.add(item.id);
                if (item.until) {
                    item.remaining = Math.max(800, item.until - Date.now());
                    item.until = 0;
                }
            });
            card.addEventListener("mouseleave", () => {
                hoveredIds.delete(item.id);
                item.until = Date.now() + item.remaining;
                render();
            });
            card.addEventListener("click", () => dismissById(item.id));
            closeBtn.addEventListener("click", (event) => {
                event.stopPropagation();
                dismissById(item.id);
            });

            card.append(badge, textEl, closeBtn);
            fragment.appendChild(card);
        });

        root.innerHTML = "";
        root.appendChild(fragment);
        persist();

        if (Number.isFinite(nextWakeMs)) {
            pollTimer = setTimeout(render, nextWakeMs);
        }
    }

    function trimQueue() {
        if (stageStarted !== null) return;
        if (draining && items.length) return;
        draining = false;
        while (items.length > MAX_VISIBLE) {
            const evictIdx = items.findIndex((item) => item.tone !== "danger");
            items.splice(evictIdx >= 0 ? evictIdx : 0, 1);
        }
    }

    function push(message, { defer = false, type, customOnly = false, repeat = false } = {}) {
        const mode = readToastMode();
        if (mode === "off" || (customOnly && mode !== "custom") || !message?.trim()) return;
        const parsed = parseToastNotice(message, { mode, type });
        const now = Date.now();

        for (const entry of parsed) {
            if (mode === "important" && entry.tone === "info") continue;
            if (mode === "custom" && hiddenTypes.has(entry.type)) continue;
            const duplicate = !repeat && items.some((existing) => existing.message === entry.text
                && (!existing.type || !entry.type || existing.type === entry.type)
                && (!existing.until || existing.until > now));
            if (duplicate) continue;

            items.push({
                id: idSeq++,
                message: entry.text,
                tone: entry.tone,
                type: entry.type,
                customOnly,
                createdAt: now,
                remaining: DURATION_BY_TONE[entry.tone] || 4200,
                until: 0,
                shown: false
            });
        }

        trimQueue();

        if (defer) persist();
        else render();
    }

    window.addEventListener("pageshow", (event) => {
        if (event.persisted) {
            items = [];
            restore();
            render();
        }
    });
    window.addEventListener("storage", (event) => {
        if (event.key === TOAST_TYPES_KEY || event.key === null) hiddenTypes = readHiddenTypes();
        if (event.key === TOAST_MODE_KEY || event.key === TOAST_TYPES_KEY || event.key === null) render();
    });
    window.addEventListener("buildingStory:settingsChanged", (event) => {
        if (event.detail.key === TOAST_MODE_KEY) render();
    });
    setupToastTypeControls((nextHiddenTypes) => {
        hiddenTypes = nextHiddenTypes;
        render();
    });

    restore();
    push(root.dataset.supportNotice, { defer: true, type: "support" });
    push(root.dataset.actionNotice, { defer: true, type: root.dataset.actionNoticeType });
    render();
    return { push, refresh: render };
}
