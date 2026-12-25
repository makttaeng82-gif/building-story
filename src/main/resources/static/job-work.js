/*
 * 재직 중 직장 업무(O/X 서류 판정) 창 제어.
 *
 * 창을 띄운 채로 게임 시간이 흐른다. 월급날이나 이벤트로 화면이 새로 그려지면 이어서 다시 연다.
 */
const OPEN_KEY = "buildingStory.jobWorkOpen";

function isReducedMotion() {
    return document.documentElement.dataset.reducedMotion === "true"
        || window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
}

function keepOpen(state) {
    try {
        if (state) window.sessionStorage.setItem(OPEN_KEY, JSON.stringify(state));
        else window.sessionStorage.removeItem(OPEN_KEY);
    } catch (error) { console.debug("[ignored]", error); }
}

function keptState() {
    try {
        return JSON.parse(window.sessionStorage.getItem(OPEN_KEY));
    } catch {
        return null;
    }
}

export function setupJobWork({ syncGamePauseState, playSfx, isBlocked } = {}) {
    const dialog = document.querySelector("[data-job-work-dialog]");
    const openButtons = [...document.querySelectorAll("[data-job-work-open]")];
    if (!dialog || openButtons.length === 0) {
        keepOpen(null);
        return;
    }

    const summaryNodes = [...document.querySelectorAll("[data-job-summary]")];
    const dateEl = dialog.querySelector("[data-job-work-date]");
    const progressEl = dialog.querySelector("[data-job-work-progress]");
    const ruleTitleEl = dialog.querySelector("[data-job-work-rule-title]");
    const ruleTextEl = dialog.querySelector("[data-job-work-rule-text]");
    const paperEl = dialog.querySelector("[data-job-work-paper]");
    const docTypeEl = dialog.querySelector("[data-job-work-doc-type]");
    const docNoEl = dialog.querySelector("[data-job-work-doc-no]");
    const docTitleEl = dialog.querySelector("[data-job-work-doc-title]");
    const detailsEl = dialog.querySelector("[data-job-work-details]");
    const stampEl = dialog.querySelector("[data-job-work-stamp]");
    const doneEl = dialog.querySelector("[data-job-work-done]");
    const doneTextEl = dialog.querySelector("[data-job-work-done-text]");
    const feedbackEl = dialog.querySelector("[data-job-work-feedback]");
    const actionsEl = dialog.querySelector("[data-job-work-actions]");
    const footerDoneEl = dialog.querySelector("[data-job-work-footer-done]");
    const decideButtons = [...dialog.querySelectorAll("[data-job-work-decide]")];
    const closeButtons = [...dialog.querySelectorAll("[data-job-work-close]")];

    let state = null;
    let busy = false;
    let advanceTimer = null;

    function clearAdvanceTimer() {
        if (advanceTimer !== null) {
            window.clearTimeout(advanceTimer);
            advanceTimer = null;
        }
    }

    function setFeedback(text, tone = "") {
        if (!feedbackEl) return;
        feedbackEl.textContent = text || "";
        feedbackEl.classList.remove("is-good", "is-warn");
        if (tone) feedbackEl.classList.add(tone);
    }

    function syncTopCard(nextState) {
        if (!nextState) return;
        summaryNodes.forEach((node) => {
            node.textContent = nextState.statusLine;
        });
        openButtons.forEach((btn) => {
            btn.classList.remove("is-hint");
            if (nextState.done) {
                btn.disabled = true;
                btn.textContent = "이번 달 업무 끝";
            } else {
                btn.disabled = false;
                btn.textContent = "업무 하기";
            }
        });
    }

    function setSubmitting(submitting) {
        busy = submitting;
        // 도장이 찍히는 동안에는 app.js가 화면을 새로 그리지 않는다.
        dialog.toggleAttribute("data-busy", submitting);
        setButtonsDisabled(submitting);
    }

    function renderState(nextState) {
        state = nextState;
        if (dialog.open) keepOpen(nextState);
        if (progressEl) progressEl.textContent = nextState.statusLine;
        if (ruleTitleEl) ruleTitleEl.textContent = `이번 달 기준 · ${nextState.ruleTitle}`;
        if (ruleTextEl) ruleTextEl.textContent = nextState.ruleText;

        if (stampEl) {
            stampEl.hidden = true;
            stampEl.classList.remove("is-approve", "is-reject");
        }

        if (nextState.done || !nextState.card) {
            if (paperEl) paperEl.hidden = true;
            if (doneEl) doneEl.hidden = false;
            if (doneTextEl) {
                doneTextEl.textContent = `${nextState.maxTasks}건을 모두 처리해 다음 달 1일에 ${nextState.expectedSalaryText}(150%)이 지급됩니다.`;
            }
            if (actionsEl) actionsEl.hidden = true;
            if (footerDoneEl) footerDoneEl.hidden = false;
            return;
        }

        if (paperEl) paperEl.hidden = false;
        if (doneEl) doneEl.hidden = true;
        if (actionsEl) actionsEl.hidden = false;
        if (footerDoneEl) footerDoneEl.hidden = true;

        const card = nextState.card;
        if (docTypeEl) docTypeEl.textContent = card.docType;
        if (docNoEl) docNoEl.textContent = `${card.cardIndex + 1}번 서류`;
        if (docTitleEl) docTitleEl.textContent = card.title;
        if (detailsEl) {
            detailsEl.replaceChildren();
            (card.details || []).forEach((row) => {
                const wrap = document.createElement("div");
                const dt = document.createElement("dt");
                const dd = document.createElement("dd");
                dt.textContent = row.label;
                dd.textContent = row.value;
                wrap.append(dt, dd);
                detailsEl.append(wrap);
            });
        }
    }

    function setButtonsDisabled(disabled) {
        decideButtons.forEach((btn) => {
            btn.disabled = disabled;
        });
    }

    async function loadState() {
        busy = true;
        setButtonsDisabled(true);
        setFeedback("");
        try {
            const response = await fetch("/api/job-work", { headers: { Accept: "application/json" } });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                setFeedback(data.error || "업무 정보를 불러오지 못했습니다.", "is-warn");
                return;
            }
            syncTopCard(data);
            renderState(data);
        } catch {
            setFeedback("네트워크 오류로 업무를 불러오지 못했습니다.", "is-warn");
        } finally {
            busy = false;
            setButtonsDisabled(false);
        }
    }

    async function submitDecision(approve) {
        if (busy || !state || state.done || !state.card) return;
        setSubmitting(true);
        clearAdvanceTimer();

        if (stampEl) {
            stampEl.textContent = approve ? "승인" : "반려";
            stampEl.classList.remove("is-approve", "is-reject");
            stampEl.classList.add(approve ? "is-approve" : "is-reject");
            stampEl.hidden = false;
        }
        if (typeof playSfx === "function") {
            playSfx("stamp-seal", 0.85);
        }

        try {
            const body = new URLSearchParams({
                monthIndex: String(state.card.monthIndex),
                cardIndex: String(state.card.cardIndex),
                approve: String(Boolean(approve))
            });
            const response = await fetch("/api/job-work/submit", {
                method: "POST",
                headers: { "Content-Type": "application/x-www-form-urlencoded", Accept: "application/json" },
                body
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                if (stampEl) stampEl.hidden = true;
                setFeedback(data.error || "서류를 처리하지 못했습니다.", "is-warn");
                setSubmitting(false);
                return;
            }
            // 창을 바로 닫아도 상단 카드는 이번 결과를 보여 준다.
            syncTopCard(data.state);
            const tone = data.correct ? "is-good" : "is-warn";
            setFeedback(data.message || "", tone);
            // 틀린 까닭은 읽을 시간을 주고, 다음 서류의 단서로 보이지 않게 지운다.
            const delay = data.correct ? (isReducedMotion() ? 0 : 280) : 1500;
            if (delay === 0) {
                renderState(data.state);
                setSubmitting(false);
            } else {
                advanceTimer = window.setTimeout(() => {
                    advanceTimer = null;
                    if (!data.correct) setFeedback("");
                    renderState(data.state);
                    setSubmitting(false);
                }, delay);
            }
        } catch {
            if (stampEl) stampEl.hidden = true;
            setFeedback("네트워크 오류로 처리하지 못했습니다.", "is-warn");
            setSubmitting(false);
        }
    }

    function openDialog() {
        if (dialog.open || document.querySelector("[data-spotlight-tutorial]:not([hidden])")) return;
        dialog.showModal();
        void loadState();
    }

    openButtons.forEach((btn) => {
        btn.addEventListener("click", () => {
            if (!btn.disabled) openDialog();
        });
    });

    decideButtons.forEach((btn) => {
        btn.addEventListener("click", () => {
            void submitDecision(btn.dataset.jobWorkDecide === "true");
        });
    });

    closeButtons.forEach((btn) => {
        btn.addEventListener("click", () => {
            if (dialog.open) dialog.close();
        });
    });

    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });

    // 화면이 새로 그려진 뒤에는 바깥 틀이 키 입력을 문서로 넘겨주므로 문서에서 듣는다.
    document.addEventListener("keydown", (event) => {
        if (!dialog.open || event.repeat || busy || !state || state.done) return;
        if (event.key === "ArrowLeft") {
            event.preventDefault();
            void submitDecision(false);
        } else if (event.key === "ArrowRight") {
            event.preventDefault();
            void submitDecision(true);
        }
    });

    dialog.addEventListener("close", () => {
        clearAdvanceTimer();
        setSubmitting(false);
        keepOpen(null);
        if (typeof syncGamePauseState === "function") syncGamePauseState();
    });

    const today = document.querySelector(".date-card strong");
    if (today && dateEl) {
        const showDate = () => { dateEl.textContent = today.textContent; };
        showDate();
        new MutationObserver(showDate).observe(today, { childList: true, characterData: true, subtree: true });
    }

    // 이벤트나 경매가 떠 있으면 그것이 끝나고 다시 그려질 때 이어서 연다.
    const kept = keptState();
    if (kept && !isBlocked?.()) {
        renderState(kept);
        openDialog();
    }
}
