let channel;

function updateFeed(articleId) {
    document.querySelectorAll("[data-stock-news-open]").forEach(item => {
        if (item.dataset.stockNewsOpen !== articleId) return;
        item.classList.remove("unread");
        item.querySelector(".stock-news-new")?.remove();
    });
}

function readChannel() {
    if (!channel && typeof BroadcastChannel === "function") {
        channel = new BroadcastChannel("buildingStory.stockNewsRead");
        channel.addEventListener("message", event => {
            if (typeof event.data === "string") updateFeed(event.data);
        });
    }
    return channel;
}

export function syncStockNewsRead() {
    readChannel();
}

export async function markStockNewsRead(articleId, url) {
    try {
        const response = await fetch(url, { method: "POST" });
        if (!response.ok || !(await response.json()).read) return;
        const id = String(articleId);
        updateFeed(id);
        readChannel()?.postMessage(id);
    } catch {
        // Retain the unread indicator when saving fails.
    }
}
