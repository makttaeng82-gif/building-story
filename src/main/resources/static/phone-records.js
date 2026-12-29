/**
 * 휴대폰 쇼케이스 · 나의 기록 / 발자취 / 경제지 기사 다시 보기.
 *
 * - 기록을 열지 않은 일반 화면에서는 네트워크 요청을 보내지 않는다.
 * - 실제 화면에 표시된 버전(key:version)만 읽음 처리하며, 화면이 닫혀 있거나 다른 탭이면 읽음 처리하지 않는다.
 * - 기사를 읽는 동안에도 게임 시간은 멈추지 않는다.
 */

export const RECORD_CATEGORIES = ["자산", "부동산", "경매", "주식", "인터뷰", "기업"];

function storageKeyForPlayer(playerKey) {
    return `buildingStory.phoneShowcaseState:${playerKey || "default"}`;
}

function escapeHtml(text) {
    return String(text ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
}

function renderTrustDots(level) {
    const n = Math.max(0, Math.min(5, Number(level) || 0));
    return `<span class="phone-record-dots" aria-hidden="true">${[1, 2, 3, 4, 5].map((i) => `<i class="${i <= n ? "on" : ""}"></i>`).join("")}</span>`;
}

/** 안 읽은 기록 총 건수, 최신 1건, 분야별 미읽음 건수를 집계한다. */
export function collectUnreadByCategory(records) {
    const list = Array.isArray(records) ? records : [];
    const byCategory = {};
    let total = 0;
    let latest = null;
    for (const rec of list) {
        if (!rec || !rec.unread) continue;
        total += 1;
        if (!latest) latest = rec;
        if (rec.category) {
            byCategory[rec.category] = (byCategory[rec.category] || 0) + 1;
        }
    }
    return { total, latest, byCategory };
}

/** 현재 화면에 실제로 표시한 안 읽은 기록의 key:version 목록만 추린다. */
export function pickSeenTokens(records, mode, category = "", pinnedPreviewKey = "") {
    const list = Array.isArray(records) ? records : [];
    let visible = [];
    if (mode === "preview") {
        const target = (pinnedPreviewKey && list.find((r) => r && r.key === pinnedPreviewKey && r.unread))
            || list.find((r) => r && r.unread);
        if (target) visible = [target];
    } else if (mode === "unread") {
        visible = list.filter((r) => r && r.unread);
    } else if (mode === "category" && category) {
        visible = list.filter((r) => r && r.unread && r.category === category);
    }
    return visible
        .filter((r) => r.key && r.version != null && String(r.version) !== "")
        .map((r) => `${r.key}:${r.version}`);
}

/** 발자취를 연도별(최신 연도 우선)과 날짜 미상 그룹으로 나눈다. */
export function groupMilestonesByYear(milestones) {
    const list = Array.isArray(milestones) ? milestones : [];
    const datedMap = new Map();
    const undated = [];
    for (const item of list) {
        if (!item || !item.title) continue;
        const date = String(item.date || "").trim();
        if (!date || date === "미상") {
            undated.push(item);
            continue;
        }
        const match = /^(\d+년)/.exec(date);
        const yearLabel = match ? match[1] : "기록";
        const yearNum = match ? Number(match[1].replace("년", "")) : -1;
        if (!datedMap.has(yearLabel)) {
            datedMap.set(yearLabel, { year: yearLabel, yearNum, items: [] });
        }
        datedMap.get(yearLabel).items.push(item);
    }
    const datedGroups = [...datedMap.values()].sort((a, b) => b.yearNum - a.yearNum);
    return { datedGroups, undated };
}

export function renderRecordCardHtml(rec, { isPreview = false } = {}) {
    const toneClass = rec.tone === "up" ? "is-up" : rec.tone === "down" ? "is-down" : "is-plain";
    const hasValue = Boolean(rec.value && String(rec.value).trim() !== "");
    const metaParts = [rec.detail, rec.date].filter((v) => v && String(v).trim() !== "");
    const eyebrow = isPreview
        ? `<span class="phone-record-eyebrow">새 기록 · ${escapeHtml(rec.category || "")}</span>`
        : (rec.unread ? `<span class="phone-record-eyebrow">새 기록</span>` : "");
    return `
        <article class="phone-record-card ${rec.unread || isPreview ? "is-unread" : ""} ${hasValue ? "" : "is-empty"}" data-record-key="${escapeHtml(rec.key || "")}">
            ${eyebrow}
            <div class="phone-record-head">
                <strong class="phone-record-title">${escapeHtml(rec.title || "")}</strong>
                ${hasValue ? `<span class="phone-record-value ${toneClass}">${escapeHtml(rec.value)}</span>` : ""}
            </div>
            ${metaParts.length ? `<p class="phone-record-meta">${escapeHtml(metaParts.join(" · "))}</p>` : ""}
            ${rec.previous ? `<p class="phone-record-prev">${escapeHtml(rec.previous)}</p>` : ""}
            ${rec.note ? `<p class="phone-record-note">${escapeHtml(rec.note)}</p>` : ""}
            ${rec.article ? `<div class="phone-record-actions"><button type="button" class="phone-record-article-btn" data-record-open-article="${escapeHtml(rec.key || "")}">그날 기사 보기</button></div>` : ""}
        </article>
    `;
}

export function renderArticleModalHtml(article) {
    if (!article) return "";
    return `
        <div class="phone-record-article-sheet" role="dialog" aria-modal="true" aria-label="보관된 경제지 기사">
            <div class="phone-record-article-mast">
                <b>건물주경제</b>
                <span>${escapeHtml(article.stockName || "")} 특집</span>
            </div>
            <h3>${escapeHtml(article.headline || "")}</h3>
            <p class="phone-record-article-sub">${escapeHtml(article.subhead || "")}</p>
            <dl class="phone-record-article-dl">
                <dt>내가 한 말</dt><dd>${escapeHtml(article.saidText || "")}</dd>
                <dt>내가 판 날</dt><dd>${escapeHtml(article.sellTimingText || "")}</dd>
                <dt>실제 결과</dt><dd>${escapeHtml(article.actualResultText || "")}</dd>
                <dt>${escapeHtml(article.profitLabel || "번 돈")}</dt>
                <dd class="${article.profitPositive ? "is-up" : "is-dn"}">${escapeHtml(article.profitText || "")}</dd>
            </dl>
            <div class="phone-record-article-trust">
                <span>내 말에 대한 믿음</span>
                <span class="phone-record-article-trust-val">${renderTrustDots(article.trustLevelAfter)}<b>${escapeHtml(article.trustChangeLabel || "")}</b></span>
                <small>${escapeHtml(article.trustNote || "")}</small>
            </div>
            <div class="phone-record-article-actions">
                <button type="button" class="phone-record-article-close" data-record-article-close>닫기</button>
            </div>
        </div>
    `;
}

export function initPhoneRecords(phoneShell, { playerKey = "" } = {}) {
    const noop = {
        onOpenShowcase() {},
        onLeaveShowcase() {},
        onClosePhone() {},
        captureState() { return null; },
        restoreState() {}
    };
    if (!phoneShell) return noop;
    const showcaseSec = phoneShell.querySelector('[data-phone-app="showcase"]');
    if (!showcaseSec) return noop;

    const resolvedPlayer = playerKey
        || document.body?.dataset?.shortcutPlayer
        || document.body?.dataset?.achievementPlayer
        || "default";
    const storageKey = storageKeyForPlayer(resolvedPlayer);

    const tabBtns = [...showcaseSec.querySelectorAll("[data-showcase-tab]")];
    const panes = [...showcaseSec.querySelectorAll("[data-showcase-pane]")];
    const recordsMount = showcaseSec.querySelector("[data-phone-records-mount]");
    const milestonesMount = showcaseSec.querySelector("[data-phone-milestones-mount]");

    let unreadCount = Math.max(0, Number(phoneShell.dataset.phoneRecordUnread) || 0);
    let data = null;
    let loading = false;
    let loadFailed = false;
    let activeTab = "achievements";
    let recordMode = "preview"; // "preview" | "unread" | "category"
    let activeCategory = "";
    let pinnedPreviewKey = "";
    let pinnedUnreadKeys = [];
    let openArticleKey = "";
    let openArticleData = null;
    let articleOverlay = null;
    let pendingScrollTop = null;
    let primedRestore = null;
    let sessionSeq = 0;
    let needsRefresh = true;
    const sentTokens = new Set();

    function isRecordsTabVisible() {
        return !phoneShell.hidden
            && phoneShell.dataset.phoneScreen === "showcase"
            && !showcaseSec.hidden
            && activeTab === "records";
    }

    function readSavedState() {
        try {
            const raw = window.sessionStorage.getItem(storageKey);
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    }

    function snapshotState() {
        return {
            activeTab,
            recordMode,
            activeCategory,
            pinnedPreviewKey,
            pinnedUnreadKeys,
            openArticleKey,
            openArticleData,
            scrollTop: showcaseSec.scrollTop || 0
        };
    }

    function persistState() {
        try {
            window.sessionStorage.setItem(storageKey, JSON.stringify(snapshotState()));
        } catch {}
    }

    function applyPendingScroll() {
        if (pendingScrollTop == null) return;
        const targetTop = pendingScrollTop;
        pendingScrollTop = null;
        window.requestAnimationFrame(() => {
            showcaseSec.scrollTop = targetTop;
        });
    }

    function syncUnreadDots(count) {
        unreadCount = Math.max(0, Number(count) || 0);
        phoneShell.dataset.phoneRecordUnread = String(unreadCount);
        document.querySelectorAll("[data-phone-record-dot]").forEach((dot) => {
            dot.hidden = unreadCount <= 0;
        });
    }

    async function markTokensRead(tokens, reqSeq) {
        if (reqSeq !== sessionSeq || !isRecordsTabVisible()) return;
        const fresh = tokens.filter((t) => t && !sentTokens.has(t));
        if (fresh.length === 0) return;
        fresh.forEach((t) => sentTokens.add(t));
        const body = new URLSearchParams();
        fresh.forEach((t) => body.append("seen", t));
        try {
            const res = await fetch("/api/phone/records/read", {
                method: "POST",
                headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8", "X-Requested-With": "fetch" },
                body
            });
            if (!res.ok) return;
            const payload = await res.json();
            if (typeof payload.unread === "number") {
                syncUnreadDots(payload.unread);
            }
            if (data?.records) {
                const freshSet = new Set(fresh);
                data.records = data.records.map((r) => freshSet.has(`${r.key}:${r.version}`) ? { ...r, unread: false } : r);
                updateCategoryDots();
            }
        } catch {
            fresh.forEach((t) => sentTokens.delete(t));
        }
    }

    function updateCategoryDots() {
        if (!recordsMount || !data) return;
        const { byCategory } = collectUnreadByCategory(data.records);
        recordsMount.querySelectorAll("[data-record-cat]").forEach((btn) => {
            const dot = btn.querySelector(".phone-record-cat-dot");
            if (dot) dot.hidden = !(byCategory[btn.dataset.recordCat] > 0);
        });
    }

    function renderRecords(reqSeq = sessionSeq) {
        if (!recordsMount) return;
        if (loading && !data) {
            recordsMount.innerHTML = `<p class="phone-record-status">기록을 불러오는 중입니다…</p>`;
            return;
        }
        if (loadFailed && !data) {
            recordsMount.innerHTML = `
                <div class="phone-record-status">
                    <p>기록을 불러오지 못했습니다.</p>
                    <button type="button" class="company-phone-action-btn secondary" data-record-retry>다시 불러오기</button>
                </div>
            `;
            recordsMount.querySelector("[data-record-retry]")?.addEventListener("click", () => fetchRecords(true));
            return;
        }
        const records = data?.records || [];
        const { total: unreadTotal, latest, byCategory } = collectUnreadByCategory(records);

        // 보고 있던 미리보기 카드가 읽음 처리되거나 날짜가 바뀌어도 화면에서 사라지지 않게 유지한다.
        let previewCard = null;
        if (recordMode === "preview") {
            if (pinnedPreviewKey) {
                previewCard = records.find((r) => r && r.key === pinnedPreviewKey) || null;
            }
            if (!previewCard && latest) {
                previewCard = latest;
                pinnedPreviewKey = latest.key || "";
            }
        }

        let previewHtml = "";
        if (recordMode === "preview" && previewCard) {
            const unreadMoreCount = Math.max(unreadTotal, pinnedUnreadKeys.length);
            previewHtml = `
                <div class="phone-record-preview-wrap">
                    ${renderRecordCardHtml(previewCard, { isPreview: true })}
                    ${unreadMoreCount > 1 ? `<button type="button" class="phone-record-unread-all-btn" data-record-show-unread>새 기록 ${unreadMoreCount}건 보기</button>` : ""}
                </div>
            `;
        }

        const catGridHtml = `
            <div class="phone-record-cat-grid" role="tablist" aria-label="기록 분야">
                ${RECORD_CATEGORIES.map((cat) => {
                    const isSelected = recordMode === "category" && activeCategory === cat;
                    const hasUnread = (byCategory[cat] || 0) > 0;
                    return `
                        <button type="button"
                                class="phone-record-cat-btn ${isSelected ? "is-active" : ""}"
                                data-record-cat="${escapeHtml(cat)}"
                                aria-pressed="${isSelected}">
                            <span>${escapeHtml(cat)}</span>
                            <i class="phone-record-cat-dot" ${hasUnread ? "" : "hidden"} aria-hidden="true"></i>
                        </button>
                    `;
                }).join("")}
            </div>
        `;

        let listHtml = "";
        if (recordMode === "unread") {
            const liveUnread = records.filter((r) => r && r.unread);
            if (pinnedUnreadKeys.length === 0 && liveUnread.length > 0) {
                pinnedUnreadKeys = liveUnread.map((r) => r.key);
            }
            const pinnedSet = new Set(pinnedUnreadKeys);
            const unreadItems = pinnedUnreadKeys.length > 0
                ? records.filter((r) => r && (r.unread || pinnedSet.has(r.key)))
                : liveUnread;
            listHtml = `
                <div class="phone-record-list-head">
                    <strong>새 기록 모아 보기</strong>
                    <button type="button" class="phone-record-clear-btn" data-record-close-list>접기</button>
                </div>
                <div class="phone-record-list">
                    ${unreadItems.length ? unreadItems.map((r) => renderRecordCardHtml(r)).join("") : `<p class="phone-record-status">새로 바뀐 기록을 모두 확인했습니다.</p>`}
                </div>
            `;
        } else if (recordMode === "category" && activeCategory) {
            const catItems = records.filter((r) => r && r.category === activeCategory);
            listHtml = `
                <div class="phone-record-list-head">
                    <strong>${escapeHtml(activeCategory)} 기록</strong>
                </div>
                <div class="phone-record-list">
                    ${catItems.length ? catItems.map((r) => renderRecordCardHtml(r)).join("") : `<p class="phone-record-status">아직 기록이 없습니다.</p>`}
                </div>
            `;
        } else if (!previewHtml) {
            listHtml = `<p class="phone-record-hint">분야를 누르면 최고 기록을 확인할 수 있습니다.</p>`;
        }

        const prevScroll = showcaseSec.scrollTop;
        recordsMount.innerHTML = `${previewHtml}${catGridHtml}${listHtml}`;
        if (pendingScrollTop != null) {
            applyPendingScroll();
        } else {
            showcaseSec.scrollTop = prevScroll;
        }

        recordsMount.querySelector("[data-record-show-unread]")?.addEventListener("click", () => {
            recordMode = "unread";
            activeCategory = "";
            pinnedPreviewKey = "";
            pinnedUnreadKeys = records.filter((r) => r && r.unread).map((r) => r.key);
            persistState();
            const tokens = pickSeenTokens(records, "unread");
            renderRecords(sessionSeq);
            markTokensRead(tokens, sessionSeq);
        });

        recordsMount.querySelector("[data-record-close-list]")?.addEventListener("click", () => {
            recordMode = "preview";
            activeCategory = "";
            pinnedPreviewKey = "";
            pinnedUnreadKeys = [];
            persistState();
            renderRecords(sessionSeq);
        });

        recordsMount.querySelectorAll("[data-record-cat]").forEach((btn) => {
            btn.addEventListener("click", () => {
                const cat = btn.dataset.recordCat || "";
                if (recordMode === "category" && activeCategory === cat) {
                    recordMode = "preview";
                    activeCategory = "";
                    pinnedPreviewKey = "";
                    persistState();
                    renderRecords(sessionSeq);
                    return;
                }
                recordMode = "category";
                activeCategory = cat;
                pinnedPreviewKey = "";
                pinnedUnreadKeys = [];
                persistState();
                const tokens = pickSeenTokens(records, "category", cat);
                renderRecords(sessionSeq);
                markTokensRead(tokens, sessionSeq);
            });
        });

        recordsMount.querySelectorAll("[data-record-open-article]").forEach((btn) => {
            btn.addEventListener("click", () => {
                openArticleModal(btn.dataset.recordOpenArticle || "");
            });
        });

        // 실제 화면이 보이고 있는 상태에서만 현재 표시된 미리보기 1건을 읽음 처리한다.
        if (recordMode === "preview" && previewCard && previewCard.unread && isRecordsTabVisible()) {
            markTokensRead(pickSeenTokens(records, "preview", "", pinnedPreviewKey), reqSeq);
        }
    }

    function renderMilestones() {
        if (!milestonesMount) return;
        if (loading && !data) {
            milestonesMount.innerHTML = `<p class="phone-record-status">발자취를 불러오는 중입니다…</p>`;
            return;
        }
        if (loadFailed && !data) {
            milestonesMount.innerHTML = `
                <div class="phone-record-status">
                    <p>발자취를 불러오지 못했습니다.</p>
                    <button type="button" class="company-phone-action-btn secondary" data-milestone-retry>다시 불러오기</button>
                </div>
            `;
            milestonesMount.querySelector("[data-milestone-retry]")?.addEventListener("click", () => fetchRecords(true));
            return;
        }
        const { datedGroups, undated } = groupMilestonesByYear(data?.milestones || []);
        if (datedGroups.length === 0 && undated.length === 0) {
            milestonesMount.innerHTML = `<p class="phone-record-status">아직 기록된 발자취가 없습니다.</p>`;
            return;
        }
        const datedHtml = datedGroups.map((g) => `
            <div class="phone-milestone-group">
                <strong class="phone-milestone-year">${escapeHtml(g.year)}</strong>
                <ul class="phone-milestone-list">
                    ${g.items.map((m) => `<li><span>${escapeHtml(m.title)}</span><small>${escapeHtml(m.date)}</small></li>`).join("")}
                </ul>
            </div>
        `).join("");
        const undatedHtml = undated.length ? `
            <div class="phone-milestone-group is-undated">
                <strong class="phone-milestone-year">날짜가 남지 않은 기록</strong>
                <ul class="phone-milestone-list">
                    ${undated.map((m) => `<li><span>${escapeHtml(m.title)}</span><small>이전 달성</small></li>`).join("")}
                </ul>
            </div>
        ` : "";
        const prevScroll = showcaseSec.scrollTop;
        milestonesMount.innerHTML = `${datedHtml}${undatedHtml}`;
        if (pendingScrollTop != null) {
            applyPendingScroll();
        } else {
            showcaseSec.scrollTop = prevScroll;
        }
    }

    async function fetchRecords(force = false) {
        if (loading || (!force && !needsRefresh && data)) return;
        const reqSeq = sessionSeq;
        loading = true;
        loadFailed = false;
        if (activeTab === "records") renderRecords(reqSeq);
        if (activeTab === "milestones") renderMilestones();
        try {
            const res = await fetch("/api/phone/records", {
                headers: { "X-Requested-With": "fetch" },
                cache: "no-store"
            });
            if (!res.ok) throw new Error(`records ${res.status}`);
            const incoming = await res.json();
            if (reqSeq !== sessionSeq) return;
            data = incoming;
            needsRefresh = false;
            const { total } = collectUnreadByCategory(data.records);
            syncUnreadDots(total);
        } catch {
            if (reqSeq !== sessionSeq) return;
            loadFailed = true;
        } finally {
            if (reqSeq === sessionSeq) {
                loading = false;
                if (activeTab === "records") renderRecords(reqSeq);
                if (activeTab === "milestones") renderMilestones();
            }
        }
    }

    function closeArticleModal() {
        openArticleKey = "";
        openArticleData = null;
        persistState();
        if (articleOverlay) {
            articleOverlay.remove();
            articleOverlay = null;
        }
    }

    async function openArticleModal(recordKey, cachedArticle = null) {
        if (!recordKey) return;
        openArticleKey = recordKey;
        openArticleData = cachedArticle || null;
        persistState();
        if (articleOverlay) articleOverlay.remove();
        articleOverlay = document.createElement("div");
        articleOverlay.className = "phone-record-article-overlay";
        articleOverlay.dataset.phoneRecordArticleOverlay = "";
        document.body.append(articleOverlay);
        articleOverlay.addEventListener("click", (ev) => {
            if (ev.target === articleOverlay) closeArticleModal();
        });
        if (cachedArticle) {
            articleOverlay.innerHTML = renderArticleModalHtml(cachedArticle);
            articleOverlay.querySelector("[data-record-article-close]")?.addEventListener("click", closeArticleModal);
            return;
        }
        articleOverlay.innerHTML = `<div class="phone-record-article-loading">기사를 불러오는 중입니다…</div>`;
        try {
            const res = await fetch(`/api/phone/records/article/${encodeURIComponent(recordKey)}`, {
                headers: { "X-Requested-With": "fetch" },
                cache: "no-store"
            });
            if (!res.ok) throw new Error(`article ${res.status}`);
            const article = await res.json();
            if (!articleOverlay || openArticleKey !== recordKey) return;
            openArticleData = article;
            persistState();
            articleOverlay.innerHTML = renderArticleModalHtml(article);
            articleOverlay.querySelector("[data-record-article-close]")?.addEventListener("click", closeArticleModal);
        } catch {
            if (!articleOverlay || openArticleKey !== recordKey) return;
            articleOverlay.innerHTML = `
                <div class="phone-record-article-loading">
                    <p>보관된 기사를 불러오지 못했습니다.</p>
                    <button type="button" class="phone-record-article-close" data-record-article-close>닫기</button>
                </div>
            `;
            articleOverlay.querySelector("[data-record-article-close]")?.addEventListener("click", closeArticleModal);
        }
    }

    document.addEventListener("keydown", (ev) => {
        if (ev.key === "Escape" && articleOverlay) {
            ev.preventDefault();
            closeArticleModal();
        }
    });

    function switchTab(tabKey, persist = true) {
        const valid = ["achievements", "records", "milestones"].includes(tabKey) ? tabKey : "achievements";
        activeTab = valid;
        tabBtns.forEach((b) => {
            const active = b.dataset.showcaseTab === valid;
            b.classList.toggle("is-active", active);
            b.setAttribute("aria-selected", String(active));
        });
        panes.forEach((p) => {
            p.hidden = p.dataset.showcasePane !== valid;
        });
        if (persist) persistState();
        if (valid === "records" || valid === "milestones") {
            if (needsRefresh || !data) {
                fetchRecords(true);
            } else if (valid === "records") {
                renderRecords(sessionSeq);
            } else {
                renderMilestones();
            }
        } else if (pendingScrollTop != null) {
            applyPendingScroll();
        }
    }

    tabBtns.forEach((btn) => {
        btn.addEventListener("click", () => switchTab(btn.dataset.showcaseTab, true));
    });

    showcaseSec.addEventListener("scroll", () => {
        if (phoneShell.dataset.phoneScreen === "showcase") persistState();
    }, { passive: true });

    syncUnreadDots(unreadCount);

    function applyRestoredState(saved) {
        if (!saved) return;
        recordMode = saved.recordMode || "preview";
        activeCategory = saved.activeCategory || "";
        pinnedPreviewKey = saved.pinnedPreviewKey || "";
        pinnedUnreadKeys = Array.isArray(saved.pinnedUnreadKeys) ? saved.pinnedUnreadKeys : [];
        pendingScrollTop = typeof saved.scrollTop === "number" ? saved.scrollTop : null;
        needsRefresh = true;
        switchTab(saved.activeTab || "achievements", false);
        if (saved.openArticleKey) {
            openArticleModal(saved.openArticleKey, saved.openArticleData || null);
        }
    }

    function resetRequest() {
        sessionSeq += 1;
        loading = false;
        needsRefresh = true;
    }

    return {
        onOpenShowcase(restoring = false) {
            resetRequest();
            if (restoring) {
                const saved = primedRestore || readSavedState();
                primedRestore = null;
                if (saved) {
                    applyRestoredState(saved);
                    return;
                }
            }
            primedRestore = null;
            // 새 진입 시 이전 캐시를 재사용하지 않고 최신 기록을 다시 조회한다.
            pinnedPreviewKey = "";
            pinnedUnreadKeys = [];
            pendingScrollTop = null;
            if (unreadCount > 0) {
                recordMode = "preview";
                activeCategory = "";
                switchTab("records", true);
            } else {
                recordMode = "preview";
                activeCategory = "";
                switchTab("achievements", true);
            }
        },
        onLeaveShowcase: resetRequest,
        onClosePhone() {
            resetRequest();
            pinnedPreviewKey = "";
            pinnedUnreadKeys = [];
        },
        captureState() {
            return snapshotState();
        },
        primeRestore(saved) {
            primedRestore = saved || null;
        }
    };
}
