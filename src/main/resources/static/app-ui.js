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
    const confirmCancel = document.querySelector("#confirmCancel");
    const confirmSubmit = document.querySelector("#confirmSubmit");
    let pendingConfirmForm = null;

    function closeConfirmModal() {
        // 확인 모달이 닫히면 보류 중인 form 참조를 반드시 비운다. 그렇지 않으면 이전 form이 다시 제출될 수 있다.
        pendingConfirmForm = null;
        if (confirmModal) {
            confirmModal.hidden = true;
        }
        syncGamePauseState();
    }

    document.querySelectorAll(".confirm-form[data-confirm-message]").forEach((form) => {
        form.addEventListener("submit", (event) => {
            // 첫 submit은 막고 확인 모달을 띄운다. 사용자가 확인하면 dataset.confirmed를 표시하고 다시 submit한다.
            if (!confirmModal || form.dataset.confirmed === "true") {
                form.dataset.confirmed = "";
                return;
            }
            event.preventDefault();
            pendingConfirmForm = form;
            if (confirmTitle) {
                confirmTitle.textContent = form.dataset.confirmTitle || "확인";
            }
            if (confirmMessage) {
                const quantityInput = form.querySelector('input[name="quantity"]');
                const quantityText = quantityInput ? ` · ${quantityInput.value || 1}개` : "";
                confirmMessage.textContent = `${form.dataset.confirmMessage || "진행?"}${quantityText}`;
            }
            confirmModal.hidden = false;
            syncGamePauseState();
        });
    });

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
    setupSecretaryModal({ secretaryListButton, secretaryModal, secretaryModalClose, syncGamePauseState });
    setupAbilityModals(syncGamePauseState);
    setupGiftPopovers(syncGamePauseState);
    setupQuantityInputs();
    setupEscapeClose({ closeConfirmModal, syncGamePauseState });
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

const REOPEN_SECRETARY_MODAL_KEY = "buildingStory.reopenSecretaryModal";

function setupSecretaryModal({ secretaryListButton, secretaryModal, secretaryModalClose, syncGamePauseState }) {
    let modalDirty = false;

    function closeSecretaryModal() {
        if (!secretaryModal) return;
        secretaryModal.hidden = true;
        if (modalDirty) {
            modalDirty = false;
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
            // 선물 확인 모달(.confirm-form)은 기존 확인창 흐름을 따른다.
            if (form.classList.contains("confirm-form")) {
                const card = form.closest("[data-secretary-card-id]");
                try {
                    window.sessionStorage.setItem(REOPEN_SECRETARY_MODAL_KEY, card?.dataset.secretaryCardId || "open");
                } catch {}
                return;
            }
            event.preventDefault();
            const cardId = form.closest("[data-secretary-card-id]")?.dataset.secretaryCardId || "";
            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) submitBtn.disabled = true;
            try {
                const params = new URLSearchParams(new FormData(form));
                await fetch(form.action, {
                    method: (form.method || "POST").toUpperCase(),
                    headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
                    body: params.toString(),
                    credentials: "same-origin"
                });
                const pageRes = await fetch(window.location.href, { cache: "no-store", credentials: "same-origin" });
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
                        curList.replaceWith(freshList);
                        freshList.scrollTop = prevScroll;
                        setupGiftPopovers(syncGamePauseState);
                        setupQuantityInputs();
                    }
                    modalDirty = true;
                    if (cardId) {
                        const updatedCard = secretaryModal.querySelector(`[data-secretary-card-id="${CSS.escape(cardId)}"]`);
                        if (updatedCard) {
                            updatedCard.classList.remove("is-focus-pulse");
                            void updatedCard.offsetWidth;
                            updatedCard.classList.add("is-focus-pulse");
                            window.setTimeout(() => updatedCard.classList.remove("is-focus-pulse"), 1900);
                        }
                    }
                    return;
                }
            } catch {}
            // 폴백: 네트워크 오류 시 기존 리로드 방식
            try {
                window.sessionStorage.setItem(REOPEN_SECRETARY_MODAL_KEY, cardId || "open");
            } catch {}
            window.location.reload();
        });

        try {
            const reopenId = window.sessionStorage.getItem(REOPEN_SECRETARY_MODAL_KEY);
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
        } catch {}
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

function setupGiftPopovers(syncGamePauseState) {
    document.querySelectorAll(".gift-modal-open[data-gift-modal]").forEach((button) => {
        button.addEventListener("click", () => {
            const target = document.getElementById(button.dataset.giftModal);
            if (target) {
                target.hidden = false;
                syncGamePauseState();
            }
        });
    });

    document.querySelectorAll(".gift-modal-close").forEach((button) => {
        button.addEventListener("click", () => {
            const target = button.closest(".gift-select-popover");
            if (target) {
                target.hidden = true;
                syncGamePauseState();
            }
        });
    });
}

function setupQuantityInputs() {
    document.querySelectorAll(".quantity-input").forEach((input) => {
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
}

function setupEscapeClose({ closeConfirmModal, syncGamePauseState }) {
    document.addEventListener("keydown", (event) => {
        if (event.key !== "Escape") {
            return;
        }
        document.querySelectorAll(".gift-select-popover").forEach((popover) => {
            popover.hidden = true;
        });
        document.querySelectorAll(".ability-modal-backdrop").forEach((modal) => {
            modal.hidden = true;
        });
        syncGamePauseState();
        closeConfirmModal();
    });
}
