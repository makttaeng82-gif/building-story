const DURATION_BY_TONE = {
    danger: 7000,
    highlight: 5200,
    info: 4200
};
const MAX_VISIBLE = 5;
const MAX_AGE_MS = 25000;
const TOAST_MODE_KEY = "buildingStory.pref.toastMode";

const DANGER_RE = /퇴거|연체|강제매각|압류|폭락|파산|부족|실패|백지화|중단|위험|위약금|미지급|계약 종료|장애/;
const HIGHLIGHT_RE = /특수임대|임대 제안|월간 정산|월세 \+|정착지원금|폭등|재개발|리모델링|배당|상장|매각|구매|고용|체결|급매|승급|완공/;
const NOISE_RE = /비서 관리 평판 \+\d+$/;
const SETTLEMENT_PART_RE = /^(월간 정산|월세 [+-]|평판 [+-]|이자 [+-]|대출 이자|비서 급여|관리비|운영비|순수익|급여 [+-]|법인세)/;

function readToastMode() {
    try {
        const val = window.localStorage.getItem(TOAST_MODE_KEY);
        if (val === "important" || val === "off" || val === "all") return val;
    } catch {}
    return "all";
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
    return String(text || "").replace(/(?<![,\d])(\d{1,3}(?:,\d{3})+|\d{4,})(?=원)/g, (raw) => {
        const num = Number(raw.replace(/,/g, ""));
        return Number.isFinite(num) ? formatCompactKoreanWon(num) : raw;
    });
}

function splitAndCompactNotice(rawMessage) {
    const trimmed = formatRawWonNumbers((rawMessage || "").trim());
    if (!trimmed) return [];
    const rawParts = trimmed.split(/\s*·\s*/).map((part) => part.trim()).filter(Boolean);
    if (rawParts.length <= 1) {
        if (NOISE_RE.test(trimmed)) return [];
        return [{ text: trimmed, tone: classifyTone(trimmed) }];
    }

    const warnings = [];
    const settlementParts = [];
    const highlights = [];
    const normals = [];
    let hasMonthlySettlement = rawParts.some((part) => part.includes("월간 정산"));

    for (const part of rawParts) {
        if (NOISE_RE.test(part)) continue;
        if (DANGER_RE.test(part)) {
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

function toneBadgeLabel(tone) {
    if (tone === "danger") return "주의";
    if (tone === "highlight") return "알림";
    return "안내";
}

export function setupGameToasts(root, isBlocked) {
    if (!root) return { push() {}, refresh() {} };
    const storageKey = `buildingStory.gameToasts.${document.body.dataset.achievementPlayer || "default"}`;
    let items = [];
    let pollTimer = null;
    let idSeq = 1;
    const hoveredIds = new Set();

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
                sessionStorage.setItem(storageKey, JSON.stringify(items.map(({ message, tone, createdAt, remaining, until, shown }) => ({
                    message, tone, createdAt, remaining, until, shown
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
            if (now - item.createdAt >= MAX_AGE_MS && !hoveredIds.has(item.id)) return false;
            if (item.until && item.until <= now && !hoveredIds.has(item.id)) return false;
            return true;
        });
    }

    function render() {
        clearTimeout(pollTimer);
        pruneAndTick();
        const now = Date.now();
        const blocked = items.length > 0 && isBlocked();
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
            badge.textContent = toneBadgeLabel(item.tone);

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

    function push(message, { defer = false } = {}) {
        const mode = readToastMode();
        if (mode === "off" || !message?.trim()) return;
        const parsed = splitAndCompactNotice(message);
        const now = Date.now();

        for (const entry of parsed) {
            if (mode === "important" && entry.tone === "info") continue;
            const duplicate = items.some((existing) => existing.message === entry.text && (!existing.until || existing.until > now));
            if (duplicate) continue;

            items.push({
                id: idSeq++,
                message: entry.text,
                tone: entry.tone,
                createdAt: now,
                remaining: DURATION_BY_TONE[entry.tone] || 4200,
                until: 0,
                shown: false
            });
        }

        while (items.length > MAX_VISIBLE) {
            const evictIdx = items.findIndex((item) => item.tone !== "danger");
            items.splice(evictIdx >= 0 ? evictIdx : 0, 1);
        }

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
        if (event.key === TOAST_MODE_KEY) render();
    });

    restore();
    push(root.dataset.supportNotice, { defer: true });
    push(root.dataset.actionNotice, { defer: true });
    render();
    return { push, refresh: render };
}
