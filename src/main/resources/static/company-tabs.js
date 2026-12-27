/* 기업 화면의 구역 탭. 한 번에 받은 화면에서 보이는 구역만 바꾸므로 서버에 다시 묻지 않는다. */
const TAB_KEY = "company-dashboard-tab";
const OPEN_KEY = "company-dashboard-open";

function read(key) {
    try {
        return window.sessionStorage.getItem(key) || "";
    } catch {
        return "";
    }
}

function write(key, value) {
    try {
        window.sessionStorage.setItem(key, value);
    } catch { /* 저장하지 못해도 이번 화면에서는 그대로 보인다. */ }
}

/** 구역을 열고, 탭 줄이 화면 위로 지나가 있으면 다시 보이게 한다. */
export function showCompanyTab(name) {
    const tabs = [...document.querySelectorAll("[data-company-tab]")];
    if (!tabs.some((tab) => tab.dataset.companyTab === name)) return;
    tabs.forEach((tab) => tab.setAttribute("aria-selected", String(tab.dataset.companyTab === name)));
    document.querySelectorAll("[data-company-tab-panel]").forEach((panel) => {
        panel.hidden = panel.dataset.companyTabPanel !== name;
    });
    const urgent = document.querySelector("[data-company-urgent-line]");
    if (urgent) urgent.hidden = name === "run";
    write(TAB_KEY, name);
    const bar = document.querySelector("[data-company-tabs]");
    if (bar.getBoundingClientRect().top < 0) bar.scrollIntoView({ block: "start" });
}

export function setupCompanyTabs() {
    if (!document.querySelector("[data-company-tabs]")) return;
    document.querySelectorAll("[data-company-tab], [data-company-tab-go]").forEach((button) => {
        button.addEventListener("click", () => showCompanyTab(button.dataset.companyTab || button.dataset.companyTabGo));
    });
    // 하루가 지나 화면을 다시 받아도 펼쳐 둔 목록이 접히지 않게 한다.
    const opened = new Set(read(OPEN_KEY).split(" ").filter(Boolean));
    document.querySelectorAll("[data-keep-open]").forEach((button) => {
        const target = document.getElementById(button.getAttribute("aria-controls"));
        const render = () => {
            const open = opened.has(button.dataset.keepOpen);
            target.hidden = !open;
            button.setAttribute("aria-expanded", String(open));
            button.textContent = open ? button.dataset.openLabel : button.dataset.closedLabel;
        };
        button.addEventListener("click", () => {
            if (!opened.delete(button.dataset.keepOpen)) opened.add(button.dataset.keepOpen);
            write(OPEN_KEY, [...opened].join(" "));
            render();
        });
        render();
    });
    showCompanyTab(read(TAB_KEY) || "run");
}
