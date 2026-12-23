/*
 * app-ui.js는 메인 화면 여러 곳에서 재사용하는 UI 상호작용을 모은 모듈이다.
 *
 * app.js가 게임 시간, 주식, 건물 선택처럼 화면별 기능을 담당한다면,
 * 이 파일은 확인 모달, 이미지 모달, 도움말 팝오버, 선물 수량 입력처럼
 * 여러 화면 요소가 공통으로 쓰는 동작을 초기화한다.
 */
export function setupUiInteractions({ syncGamePauseState }) {
    const imageModal = document.querySelector("#imageModal");
    const imageModalImg = document.querySelector("#imageModalImg");
    const imageModalTitle = document.querySelector("#imageModalTitle");
    const imageModalClose = document.querySelector("#imageModalClose");
    const secretaryListButton = document.querySelector("#secretaryListButton");
    const secretaryModal = document.querySelector("#secretaryModal");
    const secretaryModalClose = document.querySelector("#secretaryModalClose");
    const confirmModal = document.querySelector("#confirmModal");
    const confirmTitle = document.querySelector("#confirmTitle");
    const confirmMessage = document.querySelector("#confirmMessage");
    const confirmDetail = document.querySelector("#confirmDetail");
    const confirmCancel = document.querySelector("#confirmCancel");
    const confirmSubmit = document.querySelector("#confirmSubmit");
    let pendingConfirmForm = null;
    let confirmTrigger = null;

    if (confirmModal) document.body.append(confirmModal);

    function closeConfirmModal() {
        // 확인 모달이 닫히면 보류 중인 form 참조를 반드시 비운다. 그렇지 않으면 이전 form이 다시 제출될 수 있다.
        pendingConfirmForm = null;
        if (confirmModal) {
            confirmModal.hidden = true;
        }
        confirmTrigger?.focus();
        confirmTrigger = null;
        syncGamePauseState();
    }

    function closeListGiftPopovers(container) {
        document.querySelectorAll(".gift-select-popover:not([hidden])").forEach((picker) => {
            if (!container.contains(giftOrigins.get(picker))) return;
            closeGiftPopover(picker, { restoreFocus: false });
            if (picker.contains(pendingConfirmForm)) closeConfirmModal();
        });
    }

    const confirmForm = (event) => {
        const form = event.currentTarget;
        // 첫 submit은 막고 확인 모달을 띄운다. 사용자가 확인하면 dataset.confirmed를 표시하고 다시 submit한다.
        if (!confirmModal || form.dataset.confirmed === "true") {
            form.dataset.confirmed = "";
            return;
        }
        event.preventDefault();
        pendingConfirmForm = form;
        confirmTrigger = event.submitter;
        const quantityInput = form.querySelector('input[name="quantity"]');
        const giftActions = form.querySelector("[data-gift-experience]");
        const purchase = form.querySelector("[data-buy-summary]");
        const isGift = !!giftActions;
        const quantityText = quantityInput ? ` · ${quantityInput.value || 1}개` : "";
        if (confirmTitle) {
            confirmTitle.textContent = form.dataset.confirmTitle || "확인";
        }
        if (confirmMessage) {
            confirmMessage.textContent = `${form.dataset.confirmMessage || "진행?"}${quantityText}`;
        }
        if (confirmDetail) {
            confirmDetail.hidden = !isGift && !purchase;
            if (purchase) {
                const rows = Array.from(purchase.querySelectorAll(".gift-summary-row"));
                const summary = rows.length
                    ? rows.map((row) => `${row.children[0].textContent} ${row.children[1].textContent}`).join(" · ")
                    : purchase.textContent;
                confirmDetail.textContent = giftPurchaseConfirmationDetail(
                    summary,
                    document.querySelector("#cashValue")?.dataset.cashRaw,
                    form.dataset.giftPrice,
                    quantityInput?.value
                );
            }
            if (isGift) {
                const outcome = giftOutcome(giftActions, quantityInput.valueAsNumber);
                confirmDetail.textContent = [outcome.gain, outcome.result, outcome.remaining].filter(Boolean).join(" · ");
            }
        }
        if (confirmSubmit) {
            const label = confirmSubmit.querySelector("[data-confirm-label]");
            const labelText = isGift ? "선물 보내기" : "확인";
            if (label) {
                label.textContent = labelText;
            } else {
                confirmSubmit.textContent = labelText;
            }
        }
        confirmModal.hidden = false;
        // 확인창의 기본 동작은 확인이다. 취소에 포커스를 두면 Enter가 취소로 동작해 건물 판매 확인과 반대가 된다.
        confirmSubmit?.focus();
        syncGamePauseState();
    };
    const setupConfirmForms = (root) => root.querySelectorAll(".confirm-form[data-confirm-message]")
        .forEach((form) => form.addEventListener("submit", confirmForm));
    setupConfirmForms(document);
    document.addEventListener("submit", (event) => {
        const form = event.target;
        if (!(form instanceof HTMLFormElement) || !form.matches("[data-secretary-training-form]")) return;
        if (!markSecretaryTrainingFormPending(form)) event.preventDefault();
    }, true);

    if (confirmCancel) {
        confirmCancel.addEventListener("click", closeConfirmModal);
    }

    if (confirmSubmit) {
        confirmSubmit.addEventListener("click", () => {
            if (!pendingConfirmForm) {
                closeConfirmModal();
                return;
            }
            const form = pendingConfirmForm;
            form.dataset.confirmed = "true";
            closeConfirmModal();
            if (typeof form.requestSubmit === "function") {
                form.requestSubmit();
            } else {
                form.submit();
            }
        });
    }

    if (confirmModal) {
        confirmModal.addEventListener("click", (event) => {
            if (event.target === confirmModal) {
                closeConfirmModal();
            }
        });
    }

    setupImageModal({ imageModal, imageModalImg, imageModalTitle, imageModalClose });
    setupHelpPopovers();
    setupSecretaryModal({
        secretaryListButton, secretaryModal, secretaryModalClose, syncGamePauseState, setupConfirmForms, closeListGiftPopovers
    });
    setupAbilityModals(syncGamePauseState);
    setupGiftPopovers(syncGamePauseState);
    setupQuantityInputs();
    setupEscapeClose({ closeConfirmModal, confirmModal, syncGamePauseState });
    setupDecisionEnterKeys();
    setupAuctionDialogue();
}

function readSfxVolume() {
    try {
        const enabled = window.localStorage.getItem("buildingStory.pref.soundFx");
        if (enabled === "off" || enabled === "false") return 0;
        const raw = Number(window.localStorage.getItem("buildingStory.pref.soundVolume") || 65);
        const normalized = raw > 1 ? raw / 100 : raw;
        return Math.max(0, Math.min(1, Number.isFinite(normalized) ? normalized : 0.65));
    } catch {
        return 0.65;
    }
}

function setupAuctionDialogue() {
    setupAuctionChat();
    document.querySelectorAll("[data-auction-signature]").forEach((form) => {
        const canvas = form.querySelector("canvas");
        const input = form.querySelector("[data-auction-typed-signature]");
        const signed = form.querySelector("[data-auction-signed]");
        const confirm = form.querySelector("[data-auction-confirm]");
        const clear = form.querySelector("[data-auction-clear]");
        if (!canvas || !signed || !confirm) {
            return;
        }
        const ctx = canvas.getContext("2d");
        let drawing = false;
        let distance = 0;
        let lastPoint = null;
        let penAudio = null;
        let penStopTimer = null;
        const stopPenSound = () => {
            clearTimeout(penStopTimer);
            penStopTimer = null;
            if (penAudio && !penAudio.paused) {
                penAudio.pause();
                penAudio.currentTime = 0;
            }
        };
        const startPenSound = () => {
            const volume = readSfxVolume() * 0.8;
            if (volume <= 0) {
                return;
            }
            if (!penAudio) {
                penAudio = new Audio("/assets/sfx/pen-sign.mp3");
                penAudio.loop = true;
            }
            penAudio.volume = Math.max(0, Math.min(1, volume));
            if (penAudio.paused) {
                penAudio.play().catch(() => {});
            }
            clearTimeout(penStopTimer);
            penStopTimer = window.setTimeout(stopPenSound, 160);
        };
        const canSign = form.dataset.canSign !== "false";
        const sync = () => {
            const hasSignature = distance >= 20 || (input && input.value.trim().length >= 2);
            signed.value = String(hasSignature);
            confirm.disabled = !hasSignature || !canSign;
        };
        const pointOf = (event) => {
            const bounds = canvas.getBoundingClientRect();
            return [
                (event.clientX - bounds.left) * canvas.width / bounds.width,
                (event.clientY - bounds.top) * canvas.height / bounds.height
            ];
        };
        if (ctx) {
            ctx.strokeStyle = "#1c1917";
            ctx.lineWidth = 3.2;
            ctx.lineCap = "round";
            ctx.lineJoin = "round";
            canvas.addEventListener("pointerdown", (event) => {
                if (event.button !== 0) {
                    return;
                }
                drawing = true;
                lastPoint = pointOf(event);
                canvas.setPointerCapture(event.pointerId);
            });
            canvas.addEventListener("pointermove", (event) => {
                if (!drawing) {
                    return;
                }
                const next = pointOf(event);
                const segment = Math.hypot(next[0] - lastPoint[0], next[1] - lastPoint[1]);
                distance += segment;
                ctx.beginPath();
                ctx.moveTo(...lastPoint);
                ctx.lineTo(...next);
                ctx.stroke();
                lastPoint = next;
                if (segment > 1.5) {
                    startPenSound();
                }
                sync();
            });
            const stop = () => {
                drawing = false;
                stopPenSound();
            };
            canvas.addEventListener("pointerup", stop);
            canvas.addEventListener("pointercancel", stop);
            canvas.addEventListener("lostpointercapture", stop);
            form.addEventListener("submit", (event) => {
                stopPenSound();
                if (form.dataset.stamped === "true") {
                    return;
                }
                // 도장을 찍는 연출을 먼저 보여 주고 실제 제출은 잠시 뒤에 한다.
                event.preventDefault();
                confirm.disabled = true;
                const seal = form.querySelector(".auction-seal");
                seal?.classList.add("is-stamping");
                window.setTimeout(() => {
                    form.dataset.stamped = "true";
                    if (typeof form.requestSubmit === "function") {
                        form.requestSubmit();
                    } else {
                        form.submit();
                    }
                }, 320);
            });
        }
        input?.addEventListener("input", sync);
        input?.addEventListener("keydown", (event) => {
            if (event.key === "Enter") {
                event.preventDefault();
            }
        });
        clear?.addEventListener("click", () => {
            ctx?.clearRect(0, 0, canvas.width, canvas.height);
            distance = 0;
            if (input) {
                input.value = "";
            }
            sync();
        });
        sync();
    });
}

/**
 * 경매 대화는 한 번에 쏟아지면 라운드감이 없다. 새로 추가된 말풍선만 순서대로 드러낸다.
 * 이미 본 줄 수는 세션 저장소에 남겨 두어, 다음 화면(투표 후 재렌더)에서 다시 재생하지 않는다.
 */
function setupAuctionChat() {
    document.querySelectorAll("[data-auction-chat]").forEach((chat) => {
        const bubbles = Array.from(chat.querySelectorAll(".auction-chat-bubble"));
        if (bubbles.length === 0) {
            return;
        }
        const storageKey = `buildingStory.auction.seen.${chat.dataset.auctionId || "0"}`;
        let seen = 0;
        try {
            seen = Number(window.sessionStorage.getItem(storageKey) || 0);
        } catch {
            seen = 0;
        }
        const store = () => {
            try {
                window.sessionStorage.setItem(storageKey, String(bubbles.length));
            } catch (error) { console.debug("[ignored]", error); }
        };
        const pending = bubbles.slice(Math.max(0, Math.min(seen, bubbles.length)));
        if (pending.length === 0) {
            chat.scrollTop = chat.scrollHeight;
            return;
        }
        if (seen === 0) {
            // 아직 내가 입찰하기 전 화면이다. 도입 대화는 바로 보여 준다.
            store();
            chat.scrollTop = chat.scrollHeight;
            return;
        }
        pending.forEach((bubble) => bubble.classList.add("is-pending"));
        chat.scrollTop = chat.scrollHeight;
        let index = 0;
        const reveal = () => {
            if (index >= pending.length) {
                store();
                return;
            }
            const bubble = pending[index++];
            bubble.classList.remove("is-pending");
            bubble.classList.add("is-entering");
            chat.scrollTop = chat.scrollHeight;
            window.setTimeout(reveal, 1000);
        };
        window.setTimeout(reveal, 180);
    });
}

function setupImageModal({ imageModal, imageModalImg, imageModalTitle, imageModalClose }) {
    // data-full-image가 붙은 버튼을 누르면 작은 카드 이미지를 큰 모달 이미지로 보여준다.
    function closeImageModal() {
        if (!imageModal || !imageModalImg) {
            return;
        }
        imageModal.hidden = true;
        imageModalImg.src = "";
    }

    document.querySelectorAll(".image-open-button[data-full-image]").forEach((button) => {
        button.addEventListener("click", () => {
            if (!imageModal || !imageModalImg || !imageModalTitle) {
                return;
            }
            imageModalImg.src = button.dataset.fullImage;
            imageModalTitle.textContent = button.dataset.imageTitle || "이미지";
            imageModal.hidden = false;
        });
    });

    if (imageModalClose) {
        imageModalClose.addEventListener("click", closeImageModal);
    }

    if (imageModal) {
        imageModal.addEventListener("click", (event) => {
            if (event.target === imageModal) {
                closeImageModal();
            }
        });
    }
}

function setupHelpPopovers() {
    // 도움말 팝오버는 aria-controls로 연결된 요소를 열고 닫는다. 다른 곳을 클릭하면 모두 닫힌다.
    document.querySelectorAll(".help-dot[aria-controls]").forEach((button) => {
        button.addEventListener("click", (event) => {
            event.stopPropagation();
            const target = document.getElementById(button.getAttribute("aria-controls"));
            if (!target) {
                return;
            }
            const shouldOpen = target.hidden;
            document.querySelectorAll(".help-popover").forEach((popover) => {
                popover.hidden = true;
            });
            document.querySelectorAll(".help-dot.active").forEach((activeButton) => {
                activeButton.classList.remove("active");
            });
            if (!shouldOpen) {
                return;
            }
            const card = button.closest(".secretary-card") || button.closest(".panel");
            const cardRect = card.getBoundingClientRect();
            const buttonRect = button.getBoundingClientRect();
            target.hidden = false;
            button.classList.add("active");
            target.style.left = `${buttonRect.left - cardRect.left + buttonRect.width + 8}px`;
            target.style.top = `${buttonRect.top - cardRect.top}px`;
        });
    });

    document.addEventListener("click", (event) => {
        if (event.target.closest(".help-popover") || event.target.closest(".help-dot")) {
            return;
        }
        document.querySelectorAll(".help-popover").forEach((popover) => {
            popover.hidden = true;
        });
        document.querySelectorAll(".help-dot.active").forEach((button) => {
            button.classList.remove("active");
        });
    });
}

const REOPEN_SECRETARY_MODAL_KEY = "buildingStory.reopenSecretaryModal.v2";
const TRAINING_FEEDBACK_KEY = "buildingStory.secretaryTrainingFeedback.v1";

function setupSecretaryModal({
    secretaryListButton, secretaryModal, secretaryModalClose, syncGamePauseState, setupConfirmForms, closeListGiftPopovers
}) {
    let modalDirty = false;
    let modalActionPending = false;
    let trainingFeedbackPendingReload = false;

    function closeSecretaryModal() {
        if (!secretaryModal) return;
        secretaryModal.hidden = true;
        closeListGiftPopovers(secretaryModal);
        if (modalDirty) {
            if (trainingFeedbackPendingReload) {
                const feedback = document.querySelector("[data-secretary-panel-training-feedback]")?.textContent.trim();
                if (feedback) {
                    try { window.sessionStorage.setItem(TRAINING_FEEDBACK_KEY, feedback); } catch (error) { console.debug("[ignored]", error); }
                }
            }
            modalDirty = false;
            trainingFeedbackPendingReload = false;
            window.location.reload();
            return;
        }
        syncGamePauseState();
    }

    if (secretaryListButton && secretaryModal) {
        secretaryListButton.addEventListener("click", () => {
            secretaryModal.hidden = false;
            document.body.classList.add("game-paused");
        });
    }

    if (secretaryModal) {
        secretaryModal.addEventListener("submit", async (event) => {
            const form = event.target;
            if (!(form instanceof HTMLFormElement)) return;
            event.preventDefault();
            if (modalActionPending) return;
            modalActionPending = true;
            const training = form.matches("[data-secretary-training-form]");
            const cardId = form.closest("[data-secretary-card-id]")?.dataset.secretaryCardId || "";
            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) submitBtn.disabled = true;
            try {
                const params = new URLSearchParams(new FormData(form));
                const actionResponse = await fetch(form.action, {
                    method: (form.method || "POST").toUpperCase(),
                    headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
                    body: params.toString(),
                    credentials: "same-origin"
                });
                const pageRes = training ? actionResponse
                    : await fetch(window.location.href, { cache: "no-store", credentials: "same-origin" });
                if (pageRes.ok) {
                    const html = await pageRes.text();
                    const parsed = new DOMParser().parseFromString(html, "text/html");
                    const freshModal = parsed.querySelector("#secretaryModal");
                    const curBanner = secretaryModal.querySelector(".secretary-readiness-banner");
                    const freshBanner = freshModal?.querySelector(".secretary-readiness-banner");
                    if (curBanner && freshBanner) curBanner.replaceWith(freshBanner);
                    const curList = secretaryModal.querySelector(".secretary-list");
                    const freshList = freshModal?.querySelector(".secretary-list");
                    if (curList && freshList) {
                        const prevScroll = curList.scrollTop;
                        closeListGiftPopovers(curList);
                        curList.replaceWith(freshList);
                        freshList.scrollTop = prevScroll;
                        setupConfirmForms(freshList);
                        setupQuantityInputs(freshList);
                        modalDirty = true;
                        const updatedCard = freshList.querySelector(`[data-secretary-card-id="${CSS.escape(cardId)}"]`);
                        if (updatedCard) {
                            if (training) {
                                const notice = parsed.querySelector('[data-action-notice-type="secretary-training"]')?.dataset.actionNotice;
                                const feedback = updatedCard.querySelector("[data-secretary-training-feedback]");
                                if (notice) {
                                    if (feedback) feedback.textContent = notice;
                                    const panelFeedback = document.querySelector("[data-secretary-panel-training-feedback]");
                                    if (panelFeedback) panelFeedback.textContent = notice;
                                    trainingFeedbackPendingReload = true;
                                }
                            }
                            updatedCard.classList.remove("is-focus-pulse");
                            void updatedCard.offsetWidth;
                            updatedCard.classList.add("is-focus-pulse");
                            window.setTimeout(() => updatedCard.classList.remove("is-focus-pulse"), 1900);
                        }
                        return;
                    }
                }
            } catch (error) {
                console.debug("[ignored]", error);
            } finally {
                modalActionPending = false;
            }
            // 폴백: 네트워크 오류 시 기존 리로드 방식
            try {
                window.sessionStorage.setItem(REOPEN_SECRETARY_MODAL_KEY, cardId || "open");
            } catch (error) { console.debug("[ignored]", error); }
            window.location.reload();
        });

        try {
            const panelFeedback = document.querySelector("[data-secretary-panel-training-feedback]");
            const savedFeedback = window.sessionStorage.getItem(TRAINING_FEEDBACK_KEY);
            if (savedFeedback && panelFeedback) {
                panelFeedback.textContent = savedFeedback;
                window.sessionStorage.removeItem(TRAINING_FEEDBACK_KEY);
            }
            const reopenId = secretaryModal.dataset.reopenSecretaryModalId
                || window.sessionStorage.getItem(REOPEN_SECRETARY_MODAL_KEY);
            if (reopenId) {
                window.sessionStorage.removeItem(REOPEN_SECRETARY_MODAL_KEY);
                secretaryModal.hidden = false;
                document.body.classList.add("game-paused");
                if (reopenId !== "open") {
                    const targetCard = secretaryModal.querySelector(`[data-secretary-card-id="${CSS.escape(reopenId)}"]`);
                    if (targetCard) {
                        window.requestAnimationFrame(() => {
                            targetCard.scrollIntoView({ block: "center", behavior: "smooth" });
                            targetCard.classList.remove("is-focus-pulse");
                            void targetCard.offsetWidth;
                            targetCard.classList.add("is-focus-pulse");
                            window.setTimeout(() => targetCard.classList.remove("is-focus-pulse"), 1900);
                        });
                    }
                }
            }
        } catch (error) { console.debug("[ignored]", error); }
    }

    if (secretaryModalClose && secretaryModal) {
        secretaryModalClose.addEventListener("click", closeSecretaryModal);
    }

    if (secretaryModal) {
        secretaryModal.addEventListener("click", (event) => {
            if (event.target === secretaryModal) {
                closeSecretaryModal();
            }
        });
    }
}

function setupAbilityModals(syncGamePauseState) {
    document.addEventListener("click", (event) => {
        const openButton = event.target.closest(".ability-modal-open[data-ability-modal]");
        if (!openButton) {
            return;
        }
        const target = document.getElementById(openButton.dataset.abilityModal);
        if (!target) {
            return;
        }
        target.hidden = false;
        syncGamePauseState();
    });

    document.querySelectorAll(".ability-modal-close").forEach((button) => {
        button.addEventListener("click", () => {
            const target = button.closest(".ability-modal-backdrop");
            if (!target) {
                return;
            }
            target.hidden = true;
            syncGamePauseState();
        });
    });

    document.querySelectorAll(".ability-modal-backdrop").forEach((modal) => {
        modal.addEventListener("click", (event) => {
            if (event.target !== modal) {
                return;
            }
            modal.hidden = true;
            syncGamePauseState();
        });
    });
}

const giftOrigins = new WeakMap();

function closeGiftPopover(picker, { restoreFocus = true } = {}) {
    picker.hidden = true;
    giftOrigins.get(picker)?.append(picker);
    giftOrigins.delete(picker);
    if (restoreFocus) document.querySelector(`[data-gift-modal="${picker.id}"]`)?.focus();
}

function setupGiftPopovers(syncGamePauseState) {
    document.addEventListener("click", (event) => {
        const button = event.target.closest(".gift-modal-open[data-gift-modal]");
        if (button) {
            const target = document.getElementById(button.dataset.giftModal);
            if (target?.hidden) {
                giftOrigins.set(target, target.parentElement);
                document.body.append(target);
                target.querySelectorAll("[data-gift-quantity]").forEach(restoreGiftQuantity);
                target.hidden = false;
                target.querySelector(".gift-modal-close")?.focus();
                syncGamePauseState();
            }
            return;
        }
        const picker = event.target.closest(".gift-modal-close")?.closest(".gift-select-popover");
        if (picker) {
            closeGiftPopover(picker);
            syncGamePauseState();
        }
    });
}

function giftOutcome(actions, quantity) {
    const picker = actions.closest(".gift-select-popover");
    const currentLevel = Number(picker.dataset.affinityLevel);
    const costs = JSON.parse(picker.dataset.affinityCosts);
    const gain = quantity * Number(actions.dataset.giftExperience);
    let experience = Number(picker.dataset.affinityExperience) + gain;
    let levels = 0;
    while (levels < costs.length && experience >= costs[levels]) experience -= costs[levels++];
    const nextLevel = currentLevel + levels;
    const level = levels > 0 ? `호감도 ${currentLevel} → ${nextLevel}` : `호감도 ${currentLevel} 유지`;
    const required = costs[levels] ?? 0;
    return {
        gain: `획득 경험치 +${required ? gain : gain - experience}`,
        result: required ? `${level} · 경험치 ${experience} / ${required}` : `${level} · 최대 호감도 달성`,
        remaining: required ? `다음 호감도 ${nextLevel + 1}까지 경험치 ${required - experience} 필요` : "",
        experience,
        required
    };
}

function giftQuantityKey(input) {
    const form = input.form;
    const giftKey = form.elements.namedItem("giftKey")?.value ?? "";
    return `buildingStory.giftQuantity:${document.body.dataset.shortcutPlayer || "default"}:${new URL(form.action).pathname}:${giftKey}`;
}

function restoreGiftQuantity(input) {
    try {
        const stored = Number(window.sessionStorage.getItem(giftQuantityKey(input)));
        if (stored > 0) input.value = String(Math.min(Number(input.max), stored));
    } catch (error) { console.debug("[ignored]", error); }
    input.dispatchEvent(new Event("input"));
}

function formatKoreanMoneyUnits(amount) {
    let remaining = BigInt(amount);
    const sign = remaining < 0n ? "-" : "";
    if (remaining < 0n) remaining = -remaining;
    const groups = [[1_000_000_000_000n, "조"], [100_000_000n, "억"], [10_000n, "만"]];
    const parts = [];
    for (const [scale, unit] of groups) {
        const group = remaining / scale;
        if (group > 0n) parts.push(`${group.toLocaleString("ko-KR")}${unit}`);
        remaining %= scale;
    }
    if (remaining > 0n) parts.push(`${remaining.toLocaleString("ko-KR")}원`);
    else if (parts.length > 0) parts[parts.length - 1] += "원";
    else parts.push("0원");
    return sign + parts.join(" ");
}

export function calculateGiftPurchasePreview(cashRaw, priceRaw, quantity, maxQuantity = 99) {
    const cash = BigInt(cashRaw);
    const price = BigInt(priceRaw);
    const quantityLimit = Number(maxQuantity);
    const count = Number(quantity);
    const maximum = price > 0n ? Math.max(0, Math.min(quantityLimit, Number(cash / price))) : 0;
    if (!Number.isInteger(count) || count < 1 || count > quantityLimit) {
        return { valid: false, maximum };
    }
    const total = price * BigInt(count);
    const balance = cash - total;
    const balanceLabel = balance < 0n ? "부족액" : "구매 후 잔액";
    const balanceText = formatKoreanMoneyUnits(balance < 0n ? -balance : balance);
    return {
        valid: true,
        maximum,
        totalText: formatKoreanMoneyUnits(total),
        balanceLabel,
        balanceText,
        affordable: balance >= 0n,
        confirmationDetail: `총액 ${formatKoreanMoneyUnits(total)} · ${balanceLabel} ${balanceText}`
    };
}

export function giftPurchaseConfirmationDetail(summaryText, cashRaw, priceRaw, quantity) {
    const summary = String(summaryText || "").trim();
    if (summary) return summary;
    if (cashRaw == null || priceRaw == null || quantity == null) return "구매 내용을 확인할 수 없습니다.";
    const preview = calculateGiftPurchasePreview(cashRaw, priceRaw, quantity);
    return preview.valid ? preview.confirmationDetail : "구매 내용을 확인할 수 없습니다.";
}

export function markSecretaryTrainingFormPending(form) {
    if (form.dataset.trainingPending === "true") return false;
    form.dataset.trainingPending = "true";
    const submit = form.querySelector('[type="submit"]');
    if (submit) submit.disabled = true;
    return true;
}

function giftSummaryRow(label, amount) {
    const row = document.createElement("span");
    row.className = "gift-summary-row";
    const labelNode = document.createElement("span");
    labelNode.textContent = label;
    const amountNode = document.createElement("strong");
    amountNode.textContent = amount;
    row.append(labelNode, amountNode);
    return row;
}

export function refreshGiftPurchases() {
    document.querySelectorAll("[data-gift-price]").forEach(updateGiftPurchase);
}

function updateGiftPurchase(form) {
    const input = form.elements.namedItem("quantity");
    const cash = BigInt(document.getElementById("cashValue").dataset.cashRaw);
    const price = BigInt(form.dataset.giftPrice);
    const preview = calculateGiftPurchasePreview(cash, price, input.value, input.max);
    const maxButton = form.querySelector("[data-buy-max]");
    maxButton.disabled = preview.maximum === 0;
    maxButton.dataset.quantity = String(preview.maximum);
    const summary = form.querySelector("[data-buy-summary]");
    const submit = form.querySelector('[type="submit"]');
    if (!input.validity.valid) {
        summary.textContent = `1~${input.max}개 사이의 정수를 입력하세요.`;
        submit.disabled = true;
        submit.textContent = "구매";
        return;
    }
    summary.replaceChildren(
        giftSummaryRow("총액", preview.totalText),
        giftSummaryRow(preview.balanceLabel, preview.balanceText)
    );
    submit.disabled = !preview.affordable;
    submit.textContent = submit.disabled ? "현금 부족" : "구매";
}

function setupQuantityInputs(root = document) {
    root.querySelectorAll("[data-gift-price]").forEach((form) => {
        const input = form.elements.namedItem("quantity");
        const maxButton = form.querySelector("[data-buy-max]");
        input.addEventListener("input", () => updateGiftPurchase(form));
        maxButton.addEventListener("click", () => {
            input.value = maxButton.dataset.quantity;
            input.dispatchEvent(new Event("input"));
        });
    });
    root.querySelectorAll("[data-gift-experience]").forEach((actions) => {
        const input = actions.querySelector(".quantity-input");
        const gain = actions.querySelector("[data-gift-preview-gain]");
        const result = actions.querySelector("[data-gift-preview-result]");
        const remaining = actions.querySelector("[data-gift-preview-remaining]");
        const progress = actions.querySelector("[data-gift-preview-progress]");
        const buttons = actions.querySelectorAll("[data-gift-step]");
        const updatePreview = () => {
            const quantity = input.valueAsNumber;
            const valid = input.validity.valid;
            const outcome = valid ? giftOutcome(actions, quantity) : null;
            gain.textContent = outcome?.gain ?? (input.validity.rangeOverflow
                ? `이번에는 최대 ${input.max}개까지 가능합니다` : "선물 수량을 입력하세요");
            result.textContent = outcome?.result ?? "";
            remaining.textContent = outcome?.remaining ?? "";
            progress.hidden = !outcome?.required;
            if (!progress.hidden) {
                progress.max = outcome.required;
                progress.value = outcome.experience;
            }
            buttons.forEach((button) => {
                const step = Number(button.dataset.giftStep);
                button.disabled = step < 0 ? !valid || quantity <= Number(input.min) : valid && quantity >= Number(input.max);
            });
        };
        buttons.forEach((button) => button.addEventListener("click", () => {
            if (Number(button.dataset.giftStep) > 0) input.stepUp();
            else input.stepDown();
            input.dispatchEvent(new Event("input"));
        }));
        input.addEventListener("input", updatePreview);
    });
    root.querySelectorAll(".quantity-input").forEach((input) => {
        if (input.closest("[data-gift-experience], [data-gift-price]")) return;
        input.addEventListener("input", () => {
            const min = Number(input.min) || 1;
            const max = Number(input.max) || 99;
            const value = Number(input.value);
            if (!Number.isFinite(value)) {
                return;
            }
            if (value > max) {
                input.value = String(max);
            }
            if (value < min) {
                input.value = String(min);
            }
        });
    });
    root.querySelectorAll("[data-gift-quantity]").forEach((input) => {
        input.addEventListener("input", () => {
            if (!input.validity.valid) return;
            try { window.sessionStorage.setItem(giftQuantityKey(input), input.value); } catch (error) { console.debug("[ignored]", error); }
        });
        restoreGiftQuantity(input);
    });
}

function setupDecisionEnterKeys() {
    // 확인·결정 모달에서 Enter는 주 버튼을 실행한다. 건물 판매 확인 다이얼로그와 같은 규칙이다.
    const resolvePrimary = () => {
        // 매매 장면이 준비되거나 나오는 동안에는 가려진 창의 버튼을 누르지 않는다.
        if (document.querySelector("[data-building-deal], [data-cp-opening]")) return null;
        const confirmModal = document.querySelector("#confirmModal:not([hidden])");
        if (confirmModal) {
            return confirmModal.querySelector("#confirmSubmit");
        }
        const eventBackdrop = document.querySelector(".event-modal-backdrop:not([hidden])");
        if (eventBackdrop) {
            // 버튼이 하나뿐인 이벤트·경매 결과만 대상으로 한다. 경매 입찰(3택)과 비서 고용 제안(2택)은 제외한다.
            const buttons = eventBackdrop.querySelectorAll(".event-copy button[type='submit']:not(:disabled)");
            return buttons.length === 1 ? buttons[0] : null;
        }
        const annual = document.querySelector(".annual-report-backdrop:not([hidden])");
        if (annual) {
            return annual.querySelector(".annual-report-actions button[type='submit']:not(:disabled)");
        }
        return null;
    };

    document.addEventListener("keydown", (event) => {
        if (event.key !== "Enter" || event.isComposing || event.repeat) {
            return;
        }
        if (event.ctrlKey || event.altKey || event.metaKey || event.shiftKey) {
            return;
        }
        const target = event.target;
        // 닫기·취소, 입력 중인 컨트롤, 자체 Enter 처리가 있는 보고서 다이얼로그는 건드리지 않는다.
        if (target?.closest?.("form[method='dialog'], [data-main-report][open], input, textarea, select, button, a")) {
            return;
        }
        const primary = resolvePrimary();
        if (!primary) {
            return;
        }
        event.preventDefault();
        primary.click();
    });

    // 확인창에서 Space가 확인 버튼을 누르지 않게 막는다. Space는 전역 시간 정지 키와 겹친다.
    document.addEventListener("keydown", (event) => {
        if (event.code !== "Space" || event.repeat) {
            return;
        }
        if (document.querySelector("#confirmModal:not([hidden])")) {
            event.preventDefault();
        }
    });
}

function setupEscapeClose({ closeConfirmModal, confirmModal, syncGamePauseState }) {
    document.addEventListener("keydown", (event) => {
        if (event.key !== "Escape") {
            return;
        }
        if (confirmModal && !confirmModal.hidden) {
            closeConfirmModal();
            return;
        }
        document.querySelectorAll(".gift-select-popover:not([hidden])").forEach((picker) => closeGiftPopover(picker));
        document.querySelectorAll(".ability-modal-backdrop").forEach((modal) => {
            modal.hidden = true;
        });
        syncGamePauseState();
        closeConfirmModal();
    });
}
