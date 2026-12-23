import {
    playCashGainSound,
    playCashLossSound,
    playAuctionSound,
    playUiClickSound,
    playPetHappySound,
    playAnnualFanfareSound
} from "./game-audio.js?v=12";
import {
    BGM_CATALOG,
    PREF_BGM_PLAYLIST,
    PREF_BGM_VOL,
    getBgmVolume,
    isBgmShuffle,
    setBgmShuffle,
    getBgmPlaylist,
    saveBgmPlaylist
} from "./bgm-tracks.js?v=3";

const CODE_PATTERN = /^(Key[A-Z]|Digit[0-9])$/;
const labelFor = (code) => code?.slice(-1) || "";
const codeFor = (label) => (/^[0-9]$/.test(label) ? "Digit" : "Key") + label;

const KEYBOARD_ROWS = [
    [
        { label: "`", decorative: true },
        ..."1234567890".split("").map((label) => ({ label, code: `Digit${label}` })),
        { label: "-", decorative: true },
        { label: "=", decorative: true },
        { label: "⌫", action: "unbind", wide: "key-wide-md", title: "선택한 기능의 단축키 해제" }
    ],
    [
        { label: "Tab", decorative: true, wide: "key-wide-sm" },
        ..."QWERTYUIOP".split("").map((label) => ({ label, code: `Key${label}` })),
        { label: "[", decorative: true },
        { label: "]", decorative: true }
    ],
    [
        { label: "Caps", decorative: true, wide: "key-wide-md" },
        ..."ASDFGHJKL".split("").map((label) => ({ label, code: `Key${label}` })),
        { label: ";", decorative: true },
        { label: "'", decorative: true },
        { label: "Enter", decorative: true, wide: "key-wide-md" }
    ],
    [
        { label: "Shift", decorative: true, wide: "key-wide-lg" },
        ..."ZXCVBNM".split("").map((label) => ({ label, code: `Key${label}` })),
        { label: ",", decorative: true },
        { label: ".", decorative: true },
        { label: "/", decorative: true },
        { label: "Shift", decorative: true, wide: "key-wide-lg" }
    ],
    [
        { label: "Ctrl", decorative: true, wide: "key-wide-sm" },
        { label: "Alt", decorative: true, wide: "key-wide-sm" },
        { label: "Space", fixedAction: "진행 / 정지", wide: "key-space", title: "게임 시간 진행/일시정지 (고정)" },
        { label: "Esc", fixedAction: "창 닫기", wide: "key-wide-md", title: "열린 창 닫기 (고정)" }
    ]
];

export function setupNavigationShortcuts({ isBlocked, syncGamePauseState, onNavigate }) {
    const dialog = document.querySelector("[data-shortcut-dialog]");
    const opener = document.querySelector("[data-shortcut-open]");
    if (!dialog || !opener) return;

    const destinations = [...document.querySelectorAll("[data-shortcut-id]")];
    const defaults = Object.fromEntries(destinations.map((target) => [target.dataset.shortcutId, target.dataset.shortcutDefault]));
    const labelsById = Object.fromEntries(destinations.map((target) => [target.dataset.shortcutId, target.dataset.shortcutLabel]));
    const key = `buildingStory.navigationShortcuts.${document.body.dataset.shortcutPlayer}`;
    const defaultTitles = new Map(destinations.map((target) => [target, target.title]));
    const hints = new Map(destinations.map((target) => {
        const hint = document.createElement("kbd");
        hint.className = "workspace-shortcut-key";
        hint.setAttribute("aria-hidden", "true");
        target.append(hint);
        return [target, hint];
    }));

    const list = dialog.querySelector("[data-shortcut-list]");
    const keyboard = dialog.querySelector("[data-shortcut-keyboard]");
    const guide = dialog.querySelector("[data-shortcut-guide]");
    const status = dialog.querySelector("[data-shortcut-error]");
    const unbindBtn = dialog.querySelector("[data-shortcut-unbind]");
    const tabButtons = [...dialog.querySelectorAll("[data-settings-tab]")];
    const tabPanels = [...dialog.querySelectorAll("[data-settings-panel]")];
    const prefToggles = [...dialog.querySelectorAll("[data-pref-toggle]")];
    const prefSelects = [...dialog.querySelectorAll("[data-pref-select]")];
    const prefRanges = [...dialog.querySelectorAll("[data-pref-range]")];
    const soundPreviewBtns = [...dialog.querySelectorAll("[data-sound-preview]")];
    const bgmPlaylistEl = dialog.querySelector("[data-bgm-playlist]");
    const bgmCountEl = dialog.querySelector("[data-bgm-count]");
    const bgmShuffleBtn = dialog.querySelector("[data-bgm-shuffle]");
    const bgmSelectAllBtn = dialog.querySelector("[data-bgm-select-all]");
    const bgmOnlyCurrentBtn = dialog.querySelector("[data-bgm-only-current]");
    const closeDisplayBtn = dialog.querySelector("[data-settings-close]");
    let currentPlayingBgmId = "";

    function syncShuffleBtn() {
        if (!bgmShuffleBtn) return;
        const shuffle = isBgmShuffle();
        bgmShuffleBtn.classList.toggle("is-active", shuffle);
        bgmShuffleBtn.setAttribute("aria-pressed", String(shuffle));
        bgmShuffleBtn.textContent = shuffle ? "🔀 셔플 재생" : "🔁 순차 재생";
    }

    function updateBgmCount(selectedCount) {
        if (bgmCountEl) {
            bgmCountEl.textContent = `${BGM_CATALOG.length}곡 중 ${selectedCount}곡 선택`;
        }
    }

    function applyBgmPlaylistChange(nextIds) {
        const saved = saveBgmPlaylist(nextIds);
        renderBgmPlaylist();
        window.dispatchEvent(new CustomEvent("buildingStory:settingsChanged", {
            detail: { key: PREF_BGM_PLAYLIST, value: saved }
        }));
    }

    function renderBgmPlaylist() {
        if (!bgmPlaylistEl) return;
        const selected = new Set(getBgmPlaylist());
        updateBgmCount(selected.size);
        bgmPlaylistEl.innerHTML = "";
        BGM_CATALOG.forEach((track, idx) => {
            const isPlaying = currentPlayingBgmId === track.id;
            const chip = document.createElement("div");
            chip.className = "settings-bgm-chip"
                + (selected.has(track.id) ? " is-selected" : "")
                + (isPlaying ? " is-playing" : "");
            chip.dataset.bgmTrackId = track.id;

            const label = document.createElement("label");
            label.className = "settings-bgm-check";
            const checkbox = document.createElement("input");
            checkbox.type = "checkbox";
            checkbox.value = track.id;
            checkbox.checked = selected.has(track.id);
            checkbox.addEventListener("change", () => {
                const checkedIds = [...bgmPlaylistEl.querySelectorAll('input[type="checkbox"]:checked')].map((el) => el.value);
                if (checkedIds.length === 0) {
                    checkbox.checked = true;
                    return;
                }
                saveBgmPlaylist(checkedIds);
                chip.classList.toggle("is-selected", checkbox.checked);
                updateBgmCount(checkedIds.length);
                window.dispatchEvent(new CustomEvent("buildingStory:settingsChanged", {
                    detail: { key: PREF_BGM_PLAYLIST, value: checkedIds }
                }));
            });
            const numSpan = document.createElement("span");
            numSpan.className = "settings-bgm-num";
            numSpan.textContent = String(idx + 1).padStart(2, "0");

            const nameSpan = document.createElement("span");
            nameSpan.className = "settings-bgm-name";
            nameSpan.textContent = track.label;

            label.append(checkbox, numSpan, nameSpan);

            const metaRight = document.createElement("span");
            metaRight.className = "settings-bgm-right";
            if (track.duration) {
                const dur = document.createElement("small");
                dur.className = "settings-bgm-dur";
                dur.textContent = track.duration;
                metaRight.append(dur);
            }

            const playBtn = document.createElement("button");
            playBtn.type = "button";
            playBtn.className = "settings-bgm-play-btn" + (isPlaying ? " is-playing" : "");
            playBtn.title = isPlaying ? `${track.label} 재생 중` : `${track.label} 바로 재생`;
            playBtn.setAttribute("aria-label", `${track.label} 바로 재생`);
            playBtn.textContent = isPlaying ? "♪" : "▶";
            playBtn.addEventListener("click", () => {
                currentPlayingBgmId = track.id;
                renderBgmPlaylist();
                window.dispatchEvent(new CustomEvent("buildingStory:bgmPlayTrack", {
                    detail: { trackId: track.id }
                }));
            });

            metaRight.append(playBtn);
            chip.append(label, metaRight);
            bgmPlaylistEl.append(chip);
        });
    }

    bgmShuffleBtn?.addEventListener("click", () => {
        setBgmShuffle(!isBgmShuffle());
        syncShuffleBtn();
    });
    bgmSelectAllBtn?.addEventListener("click", () => {
        applyBgmPlaylistChange(BGM_CATALOG.map((t) => t.id));
    });
    bgmOnlyCurrentBtn?.addEventListener("click", () => {
        const keepId = currentPlayingBgmId || getBgmPlaylist()[0] || BGM_CATALOG[0]?.id;
        if (keepId) applyBgmPlaylistChange([keepId]);
    });
    window.addEventListener("buildingStory:bgmState", (event) => {
        const nextId = event.detail?.trackId || "";
        if (nextId && nextId !== currentPlayingBgmId) {
            currentPlayingBgmId = nextId;
            renderBgmPlaylist();
        }
    });

    syncShuffleBtn();
    renderBgmPlaylist();
    let activeSettingsTab = "display";

    function setSettingsTab(tabId) {
        activeSettingsTab = tabId;
        tabButtons.forEach((btn) => {
            const active = btn.dataset.settingsTab === tabId;
            btn.classList.toggle("active", active);
            btn.setAttribute("aria-selected", String(active));
        });
        tabPanels.forEach((panel) => {
            panel.hidden = panel.dataset.settingsPanel !== tabId;
        });
    }

    function syncPrefToggles() {
        prefToggles.forEach((input) => {
            const prefKey = input.dataset.prefToggle;
            try {
                input.checked = window.localStorage.getItem(prefKey) !== "off";
            } catch {
                input.checked = true;
            }
        });
        prefSelects.forEach((select) => {
            const prefKey = select.dataset.prefSelect;
            try {
                const saved = window.localStorage.getItem(prefKey);
                if (saved && [...select.options].some((o) => o.value === saved)) {
                    select.value = saved;
                }
            } catch {}
        });
        prefRanges.forEach((range) => {
            const prefKey = range.dataset.prefRange;
            if (prefKey === PREF_BGM_VOL) {
                range.value = String(Math.round(getBgmVolume() * 100));
                return;
            }
            try {
                const saved = Number(window.localStorage.getItem(prefKey));
                if (Number.isFinite(saved) && saved >= Number(range.min) && saved <= Number(range.max)) {
                    range.value = String(saved);
                }
            } catch {}
        });
    }

    tabButtons.forEach((btn) => {
        btn.addEventListener("click", () => setSettingsTab(btn.dataset.settingsTab));
    });
    prefToggles.forEach((input) => {
        input.addEventListener("change", () => {
            const prefKey = input.dataset.prefToggle;
            try {
                window.localStorage.setItem(prefKey, input.checked ? "on" : "off");
            } catch {}
            window.dispatchEvent(new CustomEvent("buildingStory:settingsChanged", {
                detail: { key: prefKey, enabled: input.checked }
            }));
        });
    });
    prefSelects.forEach((select) => {
        select.addEventListener("change", () => {
            const prefKey = select.dataset.prefSelect;
            try {
                window.localStorage.setItem(prefKey, select.value);
            } catch {}
            window.dispatchEvent(new CustomEvent("buildingStory:settingsChanged", {
                detail: { key: prefKey, value: select.value }
            }));
        });
    });
    prefRanges.forEach((range) => {
        range.addEventListener("input", () => {
            const prefKey = range.dataset.prefRange;
            try {
                window.localStorage.setItem(prefKey, range.value);
            } catch {}
            window.dispatchEvent(new CustomEvent("buildingStory:settingsChanged", {
                detail: { key: prefKey, value: Number(range.value) }
            }));
        });
    });
    soundPreviewBtns.forEach((btn) => {
        btn.addEventListener("click", () => {
            const kind = btn.dataset.soundPreview;
            if (kind === "loss") {
                playCashLossSound(true);
            } else if (kind === "auction") {
                playAuctionSound(true);
            } else if (kind === "click") {
                playUiClickSound(true);
            } else if (kind === "pet") {
                const petSelect = dialog.querySelector('[data-pref-select="buildingStory.pref.petType"]');
                const species = petSelect?.value || window.localStorage.getItem("buildingStory.pref.petType") || "ragdoll";
                playPetHappySound(species, true);
            } else if (kind === "annual") {
                playAnnualFanfareSound(true);
            } else {
                playCashGainSound(true);
            }
        });
    });
    closeDisplayBtn?.addEventListener("click", () => dialog.close());

    let bindings = {};
    try {
        const saved = JSON.parse(localStorage.getItem(key));
        for (const id of Object.keys(defaults)) {
            if (saved?.[id] === "" || CODE_PATTERN.test(saved?.[id])) bindings[id] = saved[id];
        }
    } catch {}
    const assigned = new Set(Object.values(bindings));
    for (const [id, code] of Object.entries(defaults)) {
        if (id in bindings) continue;
        bindings[id] = assigned.has(code) ? "" : code;
        assigned.add(bindings[id]);
    }

    let draft = { ...bindings };
    let selectedId = destinations[0]?.dataset.shortcutId || null;
    const chipMap = new Map();
    const keycapMap = new Map();

    function isLocked(target) {
        return target.disabled || target.getAttribute("aria-disabled") === "true";
    }

    function applyHints() {
        destinations.forEach((target) => {
            const label = labelFor(bindings[target.dataset.shortcutId]);
            const locked = isLocked(target);
            const hint = hints.get(target);
            hint.textContent = label;
            hint.hidden = !label;
            if (label && !locked) target.setAttribute("aria-keyshortcuts", label);
            else target.removeAttribute("aria-keyshortcuts");
            target.title = [defaultTitles.get(target), label ? `${locked ? "해금 후 단축키" : "단축키"}: ${label}` : ""].filter(Boolean).join(" · ");
        });
    }

    function setStatus(message, isError = false) {
        status.textContent = message;
        status.dataset.tone = isError ? "error" : "info";
    }

    function flashKeycap(code) {
        const keycap = keycapMap.get(code);
        if (!keycap) return;
        keycap.classList.remove("is-flash");
        void keycap.offsetWidth;
        keycap.classList.add("is-flash");
    }

    function assignKeyToSelected(code) {
        if (!selectedId || !CODE_PATTERN.test(code)) return;
        const label = labelFor(code);
        const currentOwner = Object.entries(draft).find(([id, boundCode]) => id !== selectedId && boundCode === code)?.[0];
        if (currentOwner) {
            const prevCode = draft[selectedId] || "";
            draft[currentOwner] = prevCode;
            setStatus(
                prevCode
                    ? `${label} 키를 ${labelsById[currentOwner]}과(와) 서로 맞바꿨습니다.`
                    : `${label} 키를 ${labelsById[currentOwner]}에서 ${labelsById[selectedId]}(으)로 옮겼습니다.`
            );
        } else {
            setStatus(`${labelsById[selectedId]} 단축키를 [${label}] 키로 지정했습니다.`);
        }
        draft[selectedId] = code;
        renderEditor();
        flashKeycap(code);
    }

    function unbindSelected() {
        if (!selectedId) return;
        if (!draft[selectedId]) {
            setStatus(`${labelsById[selectedId]}은(는) 이미 미지정 상태입니다.`);
            return;
        }
        draft[selectedId] = "";
        setStatus(`${labelsById[selectedId]} 단축키를 해제했습니다.`);
        renderEditor();
    }

    function buildChips() {
        const frag = document.createDocumentFragment();
        destinations.forEach((target) => {
            const id = target.dataset.shortcutId;
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "shortcut-action-chip";
            btn.dataset.actionId = id;

            const name = document.createElement("span");
            name.className = "shortcut-action-name";
            name.textContent = labelsById[id];

            const kbd = document.createElement("kbd");
            kbd.className = "shortcut-action-kbd";

            btn.append(name, kbd);
            btn.addEventListener("click", () => {
                selectedId = id;
                setStatus("");
                renderEditor();
            });
            chipMap.set(id, { btn, kbd });
            frag.append(btn);
        });
        list.replaceChildren(frag);
    }

    function buildKeyboard() {
        if (!keyboard) return;
        const frag = document.createDocumentFragment();
        KEYBOARD_ROWS.forEach((rowDef) => {
            const rowEl = document.createElement("div");
            rowEl.className = "kb-row";
            rowDef.forEach((keyDef) => {
                const btn = document.createElement("button");
                btn.type = "button";
                btn.className = "kb-key";
                if (keyDef.wide) btn.classList.add(keyDef.wide);
                if (keyDef.decorative) {
                    btn.classList.add("is-decorative");
                    btn.disabled = true;
                    btn.tabIndex = -1;
                }
                if (keyDef.fixedAction) {
                    btn.classList.add("is-fixed");
                    btn.disabled = true;
                    btn.tabIndex = -1;
                }
                if (keyDef.title) btn.title = keyDef.title;

                const main = document.createElement("span");
                main.className = "kb-key-label";
                main.textContent = keyDef.label;

                const sub = document.createElement("span");
                sub.className = "kb-key-sub";
                if (keyDef.fixedAction) {
                    sub.textContent = keyDef.fixedAction;
                }

                btn.append(main, sub);

                if (keyDef.code) {
                    btn.dataset.keyCode = keyDef.code;
                    btn.addEventListener("click", () => {
                        if (selectedId) {
                            assignKeyToSelected(keyDef.code);
                        } else {
                            const owner = Object.entries(draft).find(([, c]) => c === keyDef.code)?.[0];
                            if (owner) {
                                selectedId = owner;
                                renderEditor();
                            }
                        }
                    });
                    keycapMap.set(keyDef.code, btn);
                } else if (keyDef.action === "unbind") {
                    btn.classList.add("is-utility");
                    btn.addEventListener("click", unbindSelected);
                }

                rowEl.append(btn);
            });
            frag.append(rowEl);
        });
        keyboard.replaceChildren(frag);
    }

    function renderEditor() {
        const ownerByCode = new Map();
        for (const [id, code] of Object.entries(draft)) {
            if (code) ownerByCode.set(code, id);
        }

        chipMap.forEach(({ btn, kbd }, id) => {
            const boundCode = draft[id];
            const isSelected = id === selectedId;
            btn.classList.toggle("is-selected", isSelected);
            btn.classList.toggle("is-bound", Boolean(boundCode));
            kbd.textContent = boundCode ? labelFor(boundCode) : "미지정";
        });

        keycapMap.forEach((btn, code) => {
            const ownerId = ownerByCode.get(code);
            const isSelectedKey = ownerId && ownerId === selectedId;
            btn.classList.toggle("is-bound", Boolean(ownerId));
            btn.classList.toggle("is-selected-owner", Boolean(isSelectedKey));
            const sub = btn.querySelector(".kb-key-sub");
            sub.textContent = ownerId ? labelsById[ownerId] : "";
            btn.title = ownerId ? `${labelFor(code)} · ${labelsById[ownerId]}` : `${labelFor(code)} 키에 지정`;
        });

        if (guide && selectedId) {
            const current = draft[selectedId] ? labelFor(draft[selectedId]) : "미지정";
            guide.innerHTML = `<strong>${labelsById[selectedId]}</strong> (현재: <kbd>${current}</kbd>) — 원하는 키를 <strong>키보드에서 누르거나</strong> 아래 키캡을 클릭하세요.`;
        }
        if (unbindBtn) {
            unbindBtn.hidden = !selectedId || !draft[selectedId];
        }
    }

    buildChips();
    buildKeyboard();

    function fill(values) {
        draft = { ...values };
        if (!selectedId || !(selectedId in defaults)) {
            selectedId = destinations[0]?.dataset.shortcutId || null;
        }
        setStatus("");
        renderEditor();
    }

    dialog.addEventListener("keydown", (event) => {
        if (!dialog.open || activeSettingsTab !== "shortcuts" || event.ctrlKey || event.metaKey || event.altKey) return;
        if (CODE_PATTERN.test(event.code)) {
            event.preventDefault();
            event.stopPropagation();
            assignKeyToSelected(event.code);
            return;
        }
        if ((event.key === "Backspace" || event.key === "Delete") && selectedId) {
            event.preventDefault();
            event.stopPropagation();
            unbindSelected();
        }
    });

    if (unbindBtn) {
        unbindBtn.addEventListener("click", unbindSelected);
    }

    opener.addEventListener("click", () => {
        syncPrefToggles();
        setSettingsTab("display");
        fill(bindings);
        opener.closest("details").open = false;
        dialog.showModal();
        syncGamePauseState();
    });
    dialog.addEventListener("close", () => {
        syncGamePauseState();
        opener.closest("details").querySelector("summary").focus();
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });
    dialog.querySelector("[data-shortcut-reset]").addEventListener("click", () => {
        fill(defaults);
        setStatus("기본 단축키 배치로 되돌렸습니다. [저장]을 눌러 적용하세요.");
    });
    dialog.querySelector("[data-shortcut-form]").addEventListener("submit", (event) => {
        event.preventDefault();
        const proposed = {};
        const used = new Map();
        for (const id of Object.keys(defaults)) {
            const code = draft[id] || "";
            const label = labelFor(code);
            if (code && (!CODE_PATTERN.test(code) || used.has(label))) {
                setStatus(
                    used.has(label)
                        ? `${label} 키는 이미 ${used.get(label)}에 지정되어 있습니다.`
                        : "영문자 또는 숫자 키만 지정할 수 있습니다.",
                    true
                );
                return;
            }
            if (label) used.set(label, labelsById[id]);
            proposed[id] = code ? codeFor(label) : "";
        }
        try {
            localStorage.setItem(key, JSON.stringify(proposed));
        } catch {
            setStatus("브라우저에 단축키를 저장하지 못했습니다.", true);
            return;
        }
        bindings = proposed;
        applyHints();
        dialog.close();
    });

    let navigating = false;
    window.addEventListener("pageshow", () => { navigating = false; });
    document.addEventListener("keydown", (event) => {
        if (navigating || event.defaultPrevented || event.repeat || event.isComposing
                || event.ctrlKey || event.altKey || event.shiftKey || event.metaKey || isBlocked()
                || event.target.closest?.("input, textarea, select, [contenteditable]:not([contenteditable='false']), [role='textbox']")) return;
        const target = destinations.find((item) => bindings[item.dataset.shortcutId] === event.code);
        if (!target || isLocked(target)) return;
        event.preventDefault();
        if (target.getAttribute("aria-current") === "page") return;
        if (target.getAttribute("aria-haspopup") === "dialog") {
            target.click();
            return;
        }
        navigating = true;
        onNavigate();
        target.click();
    });
    applyHints();
}
