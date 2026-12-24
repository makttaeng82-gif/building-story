import { isSceneEnabled, reducedMotion } from "./scene-kit.js?v=1";

/* 주주 명패 창과, 주주 등급이 올랐을 때 명패를 다는 장면. */
const STORE_KEY = "buildingStory.shareholderPromotion";

export const promotionCaption = ({ to }) => `${to}가 됐습니다`;

/** 새로 고친 화면에서 보여 줄 장면을 맡겨 둔다. 장면을 보여 주지 않을 설정이면 false. */
export function keepShareholderPromotion(promotion) {
    if (!isSceneEnabled() || reducedMotion()) return false;
    try {
        window.sessionStorage.setItem(STORE_KEY, JSON.stringify(promotion));
        return true;
    } catch {
        return false;
    }
}

export async function showShareholderPromotion({ playSfx, syncGamePauseState }) {
    const promotion = JSON.parse(window.sessionStorage.getItem(STORE_KEY));
    if (!promotion) return;
    window.sessionStorage.removeItem(STORE_KEY);
    const { playPlaque } = await import("./plaque-scene.js?v=1");
    const scene = playPlaque({ ...promotion, caption: promotionCaption(promotion) }, { playSfx, onOpen: syncGamePauseState });
    await scene.finally(syncGamePauseState);
}

export function setupShareholderPlaques() {
    const dialog = document.getElementById("shareholder-dialog");
    if (!dialog) return;
    const slot = dialog.querySelector("[data-report-slot]");
    let latest = 0;
    const load = async (url, options) => {
        const request = ++latest;
        slot.setAttribute("aria-busy", "true");
        try {
            const response = await fetch(url, { cache: "no-store", ...options });
            if (!response.ok) throw new Error(`Shareholder plaques HTTP ${response.status}`);
            const page = new DOMParser().parseFromString(await response.text(), "text/html");
            const content = page.querySelector("[data-report-content]");
            if (!content) throw new Error("Shareholder plaques are missing");
            if (request !== latest || !dialog.open) return;
            slot.replaceChildren(content);
            const heading = content.querySelector(".shareholder-goal h3");
            heading.tabIndex = -1;
            heading.focus({ preventScroll: true });
            heading.closest(".shareholder-goal").scrollIntoView({ block: "nearest" });
        } catch (error) {
            console.debug("[shareholder-plaques]", error);
            if (request !== latest) return;
            const message = document.createElement("p");
            message.className = "shareholder-error";
            message.setAttribute("role", "alert");
            message.textContent = "불러오지 못했습니다. 다시 눌러 주세요.";
            slot.querySelector(".shareholder-error")?.remove();
            slot.prepend(message);
        } finally {
            if (request === latest) slot.removeAttribute("aria-busy");
        }
    };
    slot.addEventListener("click", (event) => {
        // 이미 그 종목을 보고 있으면 화면이 바뀌지 않으므로 창을 직접 닫는다.
        if (event.target.closest(".shareholder-buy")) dialog.close();
        const plaque = event.target.closest("[data-shareholder-pick]");
        if (plaque) void load(`/stocks/shareholder-plaques?${new URLSearchParams({ stockKey: plaque.dataset.shareholderPick })}`);
    });
    slot.addEventListener("submit", (event) => {
        const form = event.target.closest("[data-shareholder-vote]");
        if (!form) return;
        event.preventDefault();
        if (slot.hasAttribute("aria-busy")) return;
        void load(form.action, { method: "POST", body: new URLSearchParams({ choice: event.submitter.value }) });
    });
}
