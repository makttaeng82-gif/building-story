const SOUND_PREF_KEY = "buildingStory.pref.soundFx";
const SOUND_VOL_KEY = "buildingStory.pref.soundVolume";

function readSfxVolume() {
    try {
        if (window.localStorage.getItem(SOUND_PREF_KEY) === "false") return 0;
        const raw = Number(window.localStorage.getItem(SOUND_VOL_KEY) || 65);
        const normalized = raw > 1 ? raw / 100 : raw;
        return Math.max(0, Math.min(1, Number.isFinite(normalized) ? normalized : 0.65));
    } catch {
        return 0.65;
    }
}

function playLeaseSfx(src, volumeScale = 1.0) {
    const vol = readSfxVolume() * volumeScale;
    if (vol <= 0) return;
    try {
        const audio = new Audio(src);
        audio.volume = Math.max(0, Math.min(1, vol));
        audio.play().catch(() => {});
    } catch {}
}

function formatWon(amount) {
    const rounded = Math.max(0, Math.round(Number(amount || 0)));
    const eok = Math.floor(rounded / 100_000_000);
    const man = Math.floor((rounded % 100_000_000) / 10_000);
    const won = rounded % 10_000;
    if (eok > 0) return `${eok}억${man > 0 ? `${man.toLocaleString("ko-KR")}만` : ""}원`;
    if (man > 0) return `${man.toLocaleString("ko-KR")}만${won > 0 ? won.toLocaleString("ko-KR") : ""}원`;
    return `${rounded.toLocaleString("ko-KR")}원`;
}

export function setupSpecialLeaseSignature(content) {
    if (!content) return;
    setupNegotiator(content);

    const form = content.querySelector("[data-lease-signature]");
    if (!form) return;
    const canvas = form.querySelector("canvas");
    const ctx = canvas?.getContext("2d");
    const input = form.querySelector("[data-lease-typed-signature]");
    const signed = form.querySelector("[data-lease-signed]");
    const confirm = form.querySelector("[data-lease-confirm]");
    const decline = form.querySelector("[data-lease-decline]");
    const stampEl = content.querySelector("[data-lease-stamp]");
    let activePointer = null;
    let distance = 0;
    let lastPoint = null;
    let stamping = false;
    let penStopTimer = null;
    let penAudio = null;

    function startPenSound() {
        const vol = readSfxVolume() * 0.8;
        if (vol <= 0) return;
        if (!penAudio) {
            penAudio = new Audio("/assets/sfx/pen-sign.mp3");
            penAudio.loop = true;
        }
        penAudio.volume = Math.max(0, Math.min(1, vol));
        if (penAudio.paused) {
            penAudio.play().catch(() => {});
        }
        clearTimeout(penStopTimer);
        penStopTimer = window.setTimeout(stopPenSound, 160);
    }

    function stopPenSound() {
        clearTimeout(penStopTimer);
        penStopTimer = null;
        if (penAudio && !penAudio.paused) {
            penAudio.pause();
            penAudio.currentTime = 0;
        }
    }

    function sync() {
        const hasSignature = distance >= 20 || (input && input.value.trim().length >= 2);
        signed.value = String(hasSignature);
        if (confirm) confirm.disabled = !hasSignature || stamping;
    }

    function point(event) {
        const bounds = canvas.getBoundingClientRect();
        return [(event.clientX - bounds.left) * canvas.width / bounds.width,
            (event.clientY - bounds.top) * canvas.height / bounds.height];
    }

    if (ctx && canvas) {
        ctx.strokeStyle = "#1c1917";
        ctx.lineWidth = 3.2;
        ctx.lineCap = "round";
        ctx.lineJoin = "round";
        canvas.addEventListener("pointerdown", (event) => {
            if (event.button !== 0 || activePointer !== null) return;
            activePointer = event.pointerId;
            lastPoint = point(event);
            canvas.setPointerCapture(event.pointerId);
            startPenSound();
        });
        canvas.addEventListener("pointermove", (event) => {
            if (event.pointerId !== activePointer) return;
            const next = point(event);
            const seg = Math.hypot(next[0] - lastPoint[0], next[1] - lastPoint[1]);
            ctx.beginPath();
            ctx.moveTo(...lastPoint);
            ctx.lineTo(...next);
            ctx.stroke();
            distance += seg;
            lastPoint = next;
            if (seg > 1.5) startPenSound();
            sync();
        });
        canvas.addEventListener("pointerup", () => { activePointer = null; stopPenSound(); });
        canvas.addEventListener("pointercancel", () => { activePointer = null; stopPenSound(); });
        canvas.addEventListener("lostpointercapture", () => { activePointer = null; stopPenSound(); });
    }
    input?.addEventListener("input", () => {
        if (input.value.trim().length > 0) startPenSound();
        sync();
    });
    input?.addEventListener("keydown", (event) => {
        if (event.key === "Enter") event.preventDefault();
    });
    form.querySelector("[data-lease-clear]")?.addEventListener("click", () => {
        ctx?.clearRect(0, 0, canvas.width, canvas.height);
        distance = 0;
        if (input) input.value = "";
        sync();
    });

    const acceptUrl = content.dataset.acceptUrl;
    const declineUrl = content.dataset.declineUrl;
    const expiresDay = content.dataset.expiresDay;
    const resultOverlay = content.querySelector("[data-lease-result-overlay]");
    const resultCard = content.querySelector("[data-lease-result-card]");
    const resultIcon = content.querySelector("[data-lease-result-icon]");
    const resultTitle = content.querySelector("[data-lease-result-title]");
    const resultDesc = content.querySelector("[data-lease-result-desc]");
    const resultSummary = content.querySelector("[data-lease-result-summary]");
    const resultOkBtn = content.querySelector("[data-lease-result-ok]");

    resultOkBtn?.addEventListener("click", () => {
        window.location.reload();
    });

    function showResultOverlay({ tone, icon, title, desc, rows = [] }) {
        if (!resultOverlay || !resultCard) {
            window.location.reload();
            return;
        }
        resultCard.className = `lease-result-card is-${tone}`;
        if (resultIcon) resultIcon.textContent = icon;
        if (resultTitle) resultTitle.textContent = title;
        if (resultDesc) resultDesc.textContent = desc;
        if (resultSummary) {
            resultSummary.replaceChildren(...rows.map(([k, v]) => {
                const wrap = document.createElement("div");
                const dt = document.createElement("dt");
                dt.textContent = k;
                const dd = document.createElement("dd");
                dd.textContent = v;
                wrap.append(dt, dd);
                return wrap;
            }));
        }
        resultOverlay.hidden = false;
    }

    content._showLeaseResultOverlay = showResultOverlay;

    form.addEventListener("submit", async (event) => {
        if (stamping) return;
        const submitter = event.submitter;
        if (!submitter) {
            event.preventDefault();
            return;
        }
        if (submitter === confirm) {
            if (signed.value !== "true") {
                event.preventDefault();
                return;
            }
            event.preventDefault();
            stamping = true;
            confirm.disabled = true;
            stampEl?.classList.add("is-stamped");
            playLeaseSfx("/assets/sfx/stamp-seal.mp3", 1.0);

            try {
                const body = new URLSearchParams({
                    expiresDay: String(expiresDay || ""),
                    signed: "true"
                });
                const res = await fetch(acceptUrl, {
                    method: "POST",
                    headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
                    body: body.toString()
                });
                const data = res.ok ? await res.json() : null;
                window.setTimeout(() => {
                    if (data && data.ok) {
                        playLeaseSfx("/assets/sfx/lease-fanfare.mp3", 0.9);
                        const rows = [
                            ["임차 기업", data.tenantName],
                            ["최종 월세", `${formatWon(data.monthlyRent)} (${data.rentRate}%)`],
                            ["계약 기간", `${data.termMonths}개월 (퇴거 없음)`],
                            ["체결 평판", `+${data.reputationBonus}`]
                        ];
                        if (data.upfrontMonths > 0) {
                            rows.push(["선금 입금", `${formatWon(data.upfrontNetAmount)} (${data.upfrontMonths}개월분 즉시 지급)`]);
                        }
                        showResultOverlay({
                            tone: "success",
                            icon: "🎉",
                            title: "임대차 계약 체결 완료!",
                            desc: `${data.buildingName}의 기업 숙소 임대 계약이 정식으로 체결되었습니다.`,
                            rows
                        });
                    } else {
                        stamping = false;
                        confirm.disabled = false;
                        window.location.reload();
                    }
                }, 480);
            } catch {
                window.location.reload();
            }
            return;
        }
        if (submitter === decline && declineUrl) {
            event.preventDefault();
            stamping = true;
            decline.disabled = true;
            if (confirm) confirm.disabled = true;
            try {
                const body = new URLSearchParams({
                    expiresDay: String(expiresDay || "")
                });
                const res = await fetch(declineUrl, {
                    method: "POST",
                    headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
                    body: body.toString()
                });
                const data = res.ok ? await res.json() : null;
                if (data && data.ok && data.mocked) {
                    const counterBox = content.querySelector("[data-lease-counter-box]");
                    const walkoutFooter = content.querySelector("[data-lease-walkout-footer]");
                    const walkoutNote = content.querySelector("[data-lease-walkout-note]");
                    if (counterBox) counterBox.hidden = true;
                    form.hidden = true;
                    if (walkoutFooter) walkoutFooter.hidden = false;
                    if (walkoutNote) walkoutNote.textContent = data.systemNote || "합의가 파기되었습니다.";
                    if (typeof content._appendLeaseChatBubble === "function") {
                        const repSender = content.querySelector(".lease-chat-bubble.is-tenant .lease-chat-sender")?.textContent || "기업 담당자";
                        content._appendLeaseChatBubble("is-landlord", "나 (임대인)", "죄송하지만 방금 합의한 계약은 취소하겠습니다.");
                        content._appendLeaseChatBubble("is-tenant is-angry", repSender, data.message);
                        if (data.systemNote) content._appendLeaseChatBubble("is-system is-danger", "", data.systemNote);
                    }
                    playLeaseSfx("/assets/sfx/lease-rip.mp3", 0.95);
                    window.setTimeout(() => {
                        showResultOverlay({
                            tone: "fail",
                            icon: "😡",
                            title: "합의 파기 · 신뢰 추락",
                            desc: data.message,
                            rows: [
                                ["협상 결과", "합의된 계약 일방 거절 (제안 철회)"],
                                ["평판 변동", `-${data.reputationLost} (합의 파기 · 농락 소문)`]
                            ]
                        });
                    }, 650);
                } else {
                    window.location.reload();
                }
            } catch {
                window.location.reload();
            }
        }
    });
}

function setupNegotiator(content) {
    const counterBox = content.querySelector("[data-lease-counter-box]");
    const chatLog = content.querySelector("[data-lease-chat-log]");
    if (!counterBox || !chatLog) return;

    const negotiateUrl = content.dataset.negotiateUrl;
    const expiresDay = Number(content.dataset.expiresDay || 0);
    const normalRent = Number(content.dataset.normalRent || 0);
    const initialRate = Number(content.dataset.initialRate || 85);
    const initialTerm = Number(content.dataset.initialTerm || 6);
    const tenantType = content.dataset.tenantType || "ENTERPRISE";
    const playerBonus = Number(content.dataset.playerBonus || 0);
    const buildingRentAdj = Number(content.dataset.buildingRentAdj || 0);

    let currentRate = Number(content.dataset.currentRate || initialRate);
    let currentTerm = Number(content.dataset.currentTerm || initialTerm);
    let lastProposedRate = Number(content.dataset.lastProposedRate || currentRate);
    let redLineDeclared = content.dataset.redLineDeclared === "true";
    let counteredByTenant = content.dataset.counteredByTenant === "true";
    let moodLevel = Number(content.dataset.moodLevel || 0);
    let remainingRounds = Number(content.dataset.remainingRounds || 0);
    let selectedRentDelta = 0;
    let selectedTermDelta = 0;
    let agreed = content.dataset.negotiationAgreed === "true";
    let busy = false;

    const rentPills = [...counterBox.querySelectorAll("[data-rent-delta]")];
    const termPills = [...counterBox.querySelectorAll("[data-term-delta]")];
    const summaryEl = counterBox.querySelector("[data-counter-summary]");
    const chanceBadge = counterBox.querySelector("[data-counter-chance]");
    const submitBtn = counterBox.querySelector("[data-counter-submit]");
    const moodPill = content.querySelector("[data-lease-mood-pill]");
    const redlinePill = content.querySelector("[data-lease-redline-pill]");
    const roundsLabel = content.querySelector("[data-lease-rounds-label]");
    const paperRate = content.querySelector("[data-paper-rate]");
    const paperMonthlyRent = content.querySelector("[data-paper-monthly-rent]");
    const paperTerm = content.querySelector("[data-paper-term]");
    const signatureForm = content.querySelector("[data-lease-signature]");
    const walkoutFooter = content.querySelector("[data-lease-walkout-footer]");
    const walkoutNote = content.querySelector("[data-lease-walkout-note]");
    const reloadBtn = content.querySelector("[data-lease-reload]");

    function isMeetInMiddle(proposedRate) {
        return counteredByTenant && proposedRate < lastProposedRate && proposedRate > currentRate;
    }

    function isStubbornHold(proposedRate) {
        return counteredByTenant && proposedRate === lastProposedRate && proposedRate > currentRate;
    }

    function isEscalatedAfterCounter(proposedRate) {
        return counteredByTenant && proposedRate > lastProposedRate;
    }

    function isConcession(proposedRate) {
        return isMeetInMiddle(proposedRate) || (moodLevel > 0 && (proposedRate <= lastProposedRate - 2 || proposedRate < currentRate));
    }

    function estimateChance(proposedRate, proposedTerm) {
        const rateDeltaFromInitial = proposedRate - initialRate;
        const termDeltaFromInitial = proposedTerm - initialTerm;
        const meetInMiddle = isMeetInMiddle(proposedRate);
        const stubbornHold = isStubbornHold(proposedRate);
        const conceded = isConcession(proposedRate);
        let chance = 68.0;
        if (rateDeltaFromInitial > 0) {
            const mild = Math.min(6, rateDeltaFromInitial);
            const steep = Math.max(0, rateDeltaFromInitial - 6);
            chance -= mild * 5.5 + steep * 8.0;
        } else if (rateDeltaFromInitial < 0) {
            chance += Math.min(18.0, -rateDeltaFromInitial * 3.0);
        }

        if (buildingRentAdj > 0) chance -= buildingRentAdj * 1.6;
        else if (buildingRentAdj < 0) chance += Math.min(12.0, -buildingRentAdj * 0.6);

        if (tenantType === "ENTERPRISE") chance += (termDeltaFromInitial / 3.0) * 4.0;
        else if (tenantType === "STARTUP") chance -= Math.abs(termDeltaFromInitial / 3.0) * 3.5;
        else chance += termDeltaFromInitial >= 0 ? (termDeltaFromInitial / 3.0) * 2.0 : (termDeltaFromInitial / 3.0) * 3.5;

        const effectiveMood = conceded ? Math.max(0, moodLevel - 1) : moodLevel;
        chance -= effectiveMood * 13.0;
        if (meetInMiddle) chance += 10.0;
        else if (conceded) chance += 6.0;
        if (stubbornHold) chance -= 6.0;
        chance += playerBonus;
        return Math.max(5, Math.min(90, Math.round(chance)));
    }

    function appendBubble(kind, sender, text) {
        const div = document.createElement("div");
        div.className = `lease-chat-bubble ${kind}`;
        if (sender) {
            const sp = document.createElement("span");
            sp.className = "lease-chat-sender";
            sp.textContent = sender;
            div.appendChild(sp);
        }
        const p = document.createElement("p");
        p.textContent = text;
        div.appendChild(p);
        chatLog.appendChild(div);
        chatLog.scrollTop = chatLog.scrollHeight;
    }

    content._appendLeaseChatBubble = appendBubble;

    function syncCounterUi() {
        const proposedRate = Math.max(60, Math.min(130, currentRate + selectedRentDelta));
        const proposedTerm = Math.max(3, Math.min(24, currentTerm + selectedTermDelta));
        const changed = proposedRate !== currentRate || proposedTerm !== currentTerm;

        rentPills.forEach((btn) => btn.classList.toggle("active", Number(btn.dataset.rentDelta) === selectedRentDelta));
        termPills.forEach((btn) => btn.classList.toggle("active", Number(btn.dataset.termDelta) === selectedTermDelta));

        if (agreed) {
            counterBox.classList.add("is-agreed");
            if (summaryEl) summaryEl.textContent = "✅ 제안이 성사되었습니다! 아래 계약서에 서명하고 도장을 찍어 체결을 완료하세요.";
            if (chanceBadge) chanceBadge.hidden = true;
            if (submitBtn) submitBtn.disabled = true;
            return;
        }

        if (remainingRounds <= 0) {
            counterBox.classList.add("is-exhausted");
            if (summaryEl) summaryEl.textContent = "협상 기회(3회)를 모두 사용했습니다. 현재 계약서로 수락하거나 거절하세요.";
            if (chanceBadge) chanceBadge.hidden = true;
            if (submitBtn) submitBtn.disabled = true;
            return;
        }

        if (!changed) {
            if (summaryEl) summaryEl.textContent = `현재 조건: 월세 ${currentRate}% · ${currentTerm}개월 (조정할 항목을 선택하세요)`;
            if (chanceBadge) chanceBadge.hidden = true;
            if (submitBtn) submitBtn.disabled = true;
            return;
        }

        const chance = estimateChance(proposedRate, proposedTerm);
        const jump = proposedRate - currentRate;
        const escalated = isEscalatedAfterCounter(proposedRate);
        const meetInMiddle = isMeetInMiddle(proposedRate);
        const stubbornHold = isStubbornHold(proposedRate);
        const conceded = isConcession(proposedRate);
        const redLinePush = redLineDeclared && proposedRate > currentRate;
        const highRentGreedy = (buildingRentAdj >= 15 && jump >= 6) || (buildingRentAdj >= 10 && jump >= 10);
        const instantRisk = escalated || (redLinePush && jump >= 3) || (!conceded && (jump >= 14 || highRentGreedy || chance < 16));
        const nextRent = Math.round(normalRent * proposedRate / 100);

        if (summaryEl) {
            if (meetInMiddle) {
                summaryEl.textContent = `중간 절충: 월세 ${proposedRate}% (${formatWon(nextRent)}) · ${proposedTerm}개월 (한 발 양보)`;
            } else if (stubbornHold) {
                summaryEl.textContent = `기존 요구 고수: 월세 ${proposedRate}% (${formatWon(nextRent)}) · ${proposedTerm}개월`;
            } else if (conceded) {
                summaryEl.textContent = `타협 제안: 월세 ${proposedRate}% (${formatWon(nextRent)}) · ${proposedTerm}개월 (불쾌감 완화 기대)`;
            } else {
                summaryEl.textContent = `역제안: 월세 ${proposedRate}% (${formatWon(nextRent)}) · ${proposedTerm}개월`;
            }
        }
        if (chanceBadge) {
            chanceBadge.hidden = false;
            if (escalated) {
                chanceBadge.className = "lease-chance-badge is-danger";
                chanceBadge.textContent = "🔴 절충안 무시 도발 · 즉시 결렬·평판 하락 위험";
            } else if (redLinePush) {
                chanceBadge.className = "lease-chance-badge is-danger";
                chanceBadge.textContent = jump >= 3
                    ? "🔴 마지노선 크게 초과 · 즉시 결렬 위험"
                    : "🟠 마지노선 돌파 시도 · 결렬 위험 높음";
            } else if (instantRisk) {
                chanceBadge.className = "lease-chance-badge is-danger";
                chanceBadge.textContent = "🔴 매우 무리 · 즉시 결렬·평판 하락 위험";
            } else if (chance >= 68) {
                chanceBadge.className = "lease-chance-badge is-good";
                chanceBadge.textContent = "🟢 수락 유력";
            } else if (chance >= 45) {
                chanceBadge.className = "lease-chance-badge is-warn";
                chanceBadge.textContent = "🟡 고민 · 절충 가능";
            } else {
                chanceBadge.className = "lease-chance-badge is-danger";
                chanceBadge.textContent = "🟠 까다로움 · 거절 위험";
            }
        }
        if (submitBtn) submitBtn.disabled = busy;
    }

    rentPills.forEach((btn) => {
        btn.addEventListener("click", () => {
            selectedRentDelta = Number(btn.dataset.rentDelta || 0);
            syncCounterUi();
        });
    });

    termPills.forEach((btn) => {
        btn.addEventListener("click", () => {
            selectedTermDelta = Number(btn.dataset.termDelta || 0);
            syncCounterUi();
        });
    });

    reloadBtn?.addEventListener("click", () => {
        window.location.reload();
    });

    submitBtn?.addEventListener("click", async () => {
        if (busy || remainingRounds <= 0) return;
        const proposedRate = Math.max(60, Math.min(130, currentRate + selectedRentDelta));
        const proposedTerm = Math.max(3, Math.min(24, currentTerm + selectedTermDelta));
        if (proposedRate === currentRate && proposedTerm === currentTerm) return;

        busy = true;
        submitBtn.disabled = true;
        const landlordLine = isMeetInMiddle(proposedRate)
            ? `한 발 양보해서 월세 ${proposedRate}%, 계약 기간 ${proposedTerm}개월로 절충하는 건 어떠신가요?`
            : (isStubbornHold(proposedRate)
                ? `죄송하지만 월세 ${proposedRate}%, ${proposedTerm}개월 조건은 양보하기 어렵습니다. 이대로 진행해 주시죠.`
                : `월세 ${proposedRate}%, 계약 기간 ${proposedTerm}개월 조건으로 진행해 주실 수 있을까요?`);
        appendBubble("is-landlord", "나 (임대인)", landlordLine);

        try {
            const body = new URLSearchParams({
                expiresDay: String(expiresDay),
                proposedRentRate: String(proposedRate),
                proposedTermMonths: String(proposedTerm)
            });
            const res = await fetch(negotiateUrl, {
                method: "POST",
                headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
                body: body.toString()
            });
            if (!res.ok) throw new Error();
            const reply = await res.json();
            if (reply.status === "ERROR") {
                appendBubble("is-system is-warn", "", reply.systemNote || "협상 처리 중 오류가 발생했습니다.");
                busy = false;
                syncCounterUi();
                return;
            }

            const repSender = content.querySelector(".lease-chat-bubble.is-tenant .lease-chat-sender")?.textContent || "기업 담당자";
            appendBubble(reply.walkedOut ? "is-tenant is-angry" : "is-tenant", repSender, reply.message);
            if (reply.systemNote) {
                const sysCls = reply.walkedOut || reply.status === "WARNING" ? "is-system is-danger"
                        : (reply.status === "ACCEPTED" ? "is-system is-good" : "is-system");
                appendBubble(sysCls, "", reply.systemNote);
            }

            currentRate = reply.currentRentRate;
            currentTerm = reply.currentTermMonths;
            lastProposedRate = proposedRate;
            moodLevel = reply.moodLevel;
            remainingRounds = reply.remainingRounds;
            if (reply.status === "COMPROMISE") counteredByTenant = true;
            if (reply.redLineDeclared) {
                redLineDeclared = true;
                if (redlinePill) {
                    redlinePill.hidden = false;
                    redlinePill.textContent = `⚠️ 마지노선 ${currentRate}%`;
                }
            }
            selectedRentDelta = 0;
            selectedTermDelta = 0;

            if (moodPill) {
                moodPill.className = `lease-mood-pill mood-${moodLevel}`;
                moodPill.textContent = moodLevel === 0 ? "😊 우호적" : (moodLevel === 1 ? "😐 고민 중" : (moodLevel === 2 ? "😠 불쾌" : "🚪 결렬"));
            }
            if (roundsLabel) roundsLabel.textContent = `남은 협상 ${remainingRounds}/3회`;
            if (paperRate) paperRate.textContent = `${currentRate}%`;
            if (paperMonthlyRent) paperMonthlyRent.textContent = formatWon(reply.currentMonthlyRent);
            if (paperTerm) paperTerm.textContent = `${currentTerm}개월`;

            if (reply.status === "ACCEPTED") {
                agreed = true;
            }

            if (reply.walkedOut) {
                counterBox.hidden = true;
                if (signatureForm) signatureForm.hidden = true;
                if (walkoutFooter) walkoutFooter.hidden = false;
                if (walkoutNote) walkoutNote.textContent = reply.systemNote || "협상이 결렬되었습니다.";
                playLeaseSfx("/assets/sfx/lease-rip.mp3", 0.95);
                if (typeof content._showLeaseResultOverlay === "function") {
                    content._showLeaseResultOverlay({
                        tone: "fail",
                        icon: "📄",
                        title: "임대 협상 결렬",
                        desc: reply.message,
                        rows: [
                            ["협상 결과", "임대 제안 철회 (일반 입주 재개)"],
                            ["평판 변동", reply.reputationLost > 0 ? `-${reply.reputationLost} (까다로운 건물주 소문)` : "변동 없음"]
                        ]
                    });
                }
            }
        } catch {
            appendBubble("is-system is-warn", "", "네트워크 오류로 역제안을 전달하지 못했습니다.");
        } finally {
            busy = false;
            syncCounterUi();
        }
    });

    syncCounterUi();
}
