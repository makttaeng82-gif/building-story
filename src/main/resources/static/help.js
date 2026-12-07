const index = document.querySelector("[data-help-index]");
if (index) {
    const search = index.querySelector("#help-search");
    const empty = index.querySelector("[data-help-empty]");
    const topics = [...index.querySelectorAll(".help-topics a")].map((link) => {
        const section = document.getElementById(link.hash.slice(1));
        return { link, section, text: `${link.textContent} ${section.textContent}`.toLocaleLowerCase("ko-KR") };
    });

    function filter() {
        const terms = search.value.trim().toLocaleLowerCase("ko-KR").split(/\s+/).filter(Boolean);
        let matches = 0;
        for (const topic of topics) {
            const found = terms.every((term) => topic.text.includes(term));
            topic.link.hidden = topic.section.hidden = !found;
            if (found) matches++;
        }
        empty.hidden = matches !== 0;
    }

    function open(topic) {
        if (!topic) return;
        if (topic.section.hidden) {
            search.value = "";
            filter();
        }
        topic.section.open = true;
    }

    function openHash() {
        open(topics.find(({ link }) => link.hash === location.hash));
    }

    topics.forEach((topic) => topic.link.addEventListener("click", () => {
        open(topic);
        topic.section.querySelector("summary").focus({ preventScroll: true });
    }));
    window.addEventListener("hashchange", openHash);
    search.addEventListener("input", filter);
    openHash();
}
