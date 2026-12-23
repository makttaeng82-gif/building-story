export function setupAchievements({ playSfx }) {
    const dialog = document.getElementById("achievement-dialog");
    const notices = document.querySelector("[data-achievement-notices]");
    if (!dialog || !notices) return;

    dialog.addEventListener("click", (event) => {
        const selected = event.target.closest("[data-achievement-filter]");
        if (!selected) return;
        const key = selected.dataset.achievementFilter;
        dialog.querySelectorAll("[data-achievement-filter]").forEach((button) => {
            button.setAttribute("aria-pressed", String(button === selected));
        });
        dialog.querySelectorAll("[data-achievement-group]").forEach((group) => {
            group.hidden = group.dataset.achievementGroup !== key;
        });
    });

    const storageKey = `buildingStory.achievementNotice.${document.body.dataset.achievementPlayer}`;
    let timeout;
    function show({ titles, until }) {
        const remaining = until - Date.now();
        if (remaining <= 0) return;
        clearTimeout(timeout);
        const notice = document.createElement("div");
        notice.className = "achievement-notice";
        const mark = dialog.ownerDocument.querySelector('[aria-controls="achievement-dialog"] svg').cloneNode(true);
        const text = document.createElement("div");
        const label = document.createElement("small");
        label.textContent = "업적 달성";
        const title = document.createElement("strong");
        title.textContent = titles.length === 1 ? titles[0] : `${titles[0]} 외 ${titles.length - 1}개`;
        text.append(label, title);
        notice.append(mark, text);
        notices.replaceChildren(notice);
        timeout = setTimeout(() => notices.replaceChildren(), remaining);
    }

    let previous;
    try {
        previous = JSON.parse(sessionStorage.getItem(storageKey));
        if (previous?.until > Date.now()) show(previous);
    } catch {
        // Notifications still work if session storage is unavailable.
    }
    if (document.body.dataset.checkAchievements !== "true") return;
    fetch("/achievements/check", { method: "POST" })
        .then((response) => response.ok ? response.json() : [])
        .then((titles) => {
            if (!titles.length) return;
            const pending = {
                titles: previous?.until > Date.now() ? [...previous.titles, ...titles] : titles,
                until: Date.now() + 4200
            };
            try { sessionStorage.setItem(storageKey, JSON.stringify(pending)); } catch {}
            show(pending);
            playSfx("achieve", 0.7);
        })
        .catch(() => {});
}
