/*
 * 날짜가 바뀌어 화면을 새로 그려도 휴대폰을 보던 그대로 이어 준다.
 *
 * /play에서는 다음 화면을 뒤에서 그린 뒤 바꾼다. 그 사이에도 휴대폰을 계속 만질 수 있으므로
 * 바꾸는 순간의 모습을 남기고(leaving), 새 화면이 앞에 나온 바로 그때 되살린다(shown).
 */
const SCROLLERS = "[data-phone-app], [data-phone-chat-scroll], .phone-chat-dm-scroll, .phone-chat-inbox, .phone-sec-profile-list";
const BOTTOM_GAP = 4;

const scrollerKey = (el) => el.dataset.phoneApp || el.classList[0];

export function isAtBottom(el) {
    return el.scrollHeight - el.clientHeight - el.scrollTop < BOTTOM_GAP;
}

/** 스크롤, 펼친 목록, 저장하지 않은 목표가처럼 화면에만 있는 상태를 모은다. */
export function captureSurface(root) {
    const scroll = {};
    root.querySelectorAll(SCROLLERS).forEach((el) => {
        if (el.scrollTop > 0) scroll[scrollerKey(el)] = isAtBottom(el) ? -1 : Math.round(el.scrollTop);
    });
    const targets = {};
    root.querySelectorAll("[data-watch-card]").forEach((card) => {
        targets[card.dataset.watchCard] = [
            card.querySelector("[data-watch-target]").value,
            card.querySelector("[data-watch-dir]").value
        ];
    });
    return {
        scroll,
        targets,
        details: [...root.querySelectorAll("details")].map((el) => el.open),
        stock: root.querySelector("[data-phone-stock-select]")?.value || "",
        focus: root.ownerDocument.activeElement?.dataset?.watchTarget || ""
    };
}

export function restoreSurface(root, surface) {
    root.querySelectorAll("details").forEach((el, index) => { el.open = !!surface.details[index]; });
    root.querySelectorAll("[data-watch-card]").forEach((card) => {
        const saved = surface.targets[card.dataset.watchCard];
        if (!saved) return;
        card.querySelector("[data-watch-target]").value = saved[0];
        card.querySelector("[data-watch-dir]").value = saved[1];
        if (surface.focus === card.dataset.watchCard) card.querySelector("[data-watch-target]").focus({ preventScroll: true });
    });
    const stock = root.querySelector("[data-phone-stock-select]");
    if (stock && surface.stock) stock.value = surface.stock;
    root.querySelectorAll(SCROLLERS).forEach((el) => {
        const top = surface.scroll[scrollerKey(el)] || 0;
        el.scrollTop = top < 0 ? el.scrollHeight : top;
    });
}

/** 뒤에서 그리는 중이거나 이미 물러난 화면은 보던 모습을 덮어쓰면 안 된다. */
function isFrontPage() {
    const frame = window.frameElement;
    return !frame || frame.classList.contains("is-active");
}

export function setupPhoneKeep({ storageKey, capture, restore }) {
    const save = () => {
        if (!isFrontPage()) return;
        try { window.sessionStorage.setItem(storageKey, JSON.stringify(capture())); } catch {}
    };
    const load = () => {
        let state = null;
        try { state = JSON.parse(window.sessionStorage.getItem(storageKey) || "null"); } catch {}
        if (state) restore(state);
    };
    window.addEventListener("buildingStory:leaving", save);
    window.addEventListener("pagehide", save);
    if (isFrontPage()) load();
    else window.addEventListener("buildingStory:shown", load, { once: true });
}
