import { setupStockHost } from "./stock-window-host.js?v=2";
import {
    BGM_CATALOG,
    PREF_BGM,
    PREF_BGM_VOL,
    PREF_BGM_PLAYLIST,
    PREF_AMBIENT,
    PREF_SOUND_VOL,
    SCENE_DUCK_FACTOR,
    getBgmTrackScale,
    isBgmEnabled,
    isBgmShuffle,
    getBgmVolume,
    getBgmPlaylist,
    ambientContext,
    resolveAmbientKey
} from "./bgm-tracks.js?v=5";
import { createAmbientPlayer } from "./ambient-player.js?v=2";

/*
 * 무중단 배경음악(BGM)·현장 소리 + 더블 버퍼링(깜빡임 없는) 프레임 스왑 호스트 (/play 외곽 쉘 전용).
 * - 바깥 <audio>는 절대 끊기지 않는다.
 * - 날짜 진행(/tick) 시 숨겨진 백버퍼 iframe에 새 화면을 완전히 렌더·스크롤 복원한 뒤
 *   단일 프레임에 원자적으로 교체해 깜빡임(화면 리로드 플리커)을 없앤다.
 */
const frameA = document.getElementById("frameA");
const frameB = document.getElementById("frameB");
const reloadFailure = document.getElementById("gameReloadFailure");
const trackById = new Map(BGM_CATALOG.map((t) => [t.id, t]));

let activeFrame = frameA;
let backFrame = frameB;
let swapInProgress = false;
let swapFallbackTimer = 0;
let phoneWaitTimer = 0;
let swapTarget = "";
let lastPage = "";
let swapFromTick = false;

const audio = new Audio();
audio.preload = "auto";
const ambient = createAmbientPlayer();

let currentTrackId = null;
let awaitingGesture = false;
let sceneDucked = false;
let currentDuckFactor = 1;
let duckRaf = 0;

function sanitizeTarget(raw) {
    if (!raw || typeof raw !== "string") return "/main";
    if (!raw.startsWith("/") || raw.startsWith("//") || raw.startsWith("/play")) return "/main";
    const url = new URL(raw, window.location.origin);
    return url.origin === window.location.origin ? url.pathname + url.search + url.hash : "/main";
}

function targetBgmVolume() {
    return Math.max(0, Math.min(1, getBgmVolume() * getBgmTrackScale(currentTrackId) * currentDuckFactor));
}

function applyVolume() {
    audio.volume = targetBgmVolume();
}

function setSceneDuck(ducked) {
    const next = Boolean(ducked);
    if (sceneDucked === next) return;
    sceneDucked = next;
    ambient.setDuck(next);
    const from = currentDuckFactor;
    const to = next ? SCENE_DUCK_FACTOR : 1;
    if (duckRaf) window.cancelAnimationFrame(duckRaf);
    const startAt = performance.now();
    const duration = 350;
    const step = (now) => {
        const t = Math.min(1, (now - startAt) / duration);
        currentDuckFactor = from + (to - from) * t;
        applyVolume();
        if (t < 1) {
            duckRaf = window.requestAnimationFrame(step);
        } else {
            duckRaf = 0;
        }
    };
    duckRaf = window.requestAnimationFrame(step);
}

/** 앞으로 나온 화면에 맞춘다. 이전 화면의 낮춤은 남지 않고, 새 화면이 장면으로 시작하면 낮춘 채 이어진다. */
function syncSoundFromFrame(frame) {
    try {
        const page = frame?.contentDocument;
        setSceneDuck(Boolean(page?.documentElement.hasAttribute("data-scene-duck")));
        const context = ambientContext(page);
        if (!context.viewMode) return;
        void ambient.setTrack(resolveAmbientKey(context.viewMode, context.month, context));
    } catch {}
}

function tryPlay() {
    if (!isBgmEnabled()) return;
    applyVolume();
    const p = audio.play();
    if (p && typeof p.catch === "function") {
        p.catch(() => {
            attachGestureUnlock();
        });
    }
}

function attachGestureUnlock() {
    if (awaitingGesture) return;
    awaitingGesture = true;
    const unlock = () => {
        awaitingGesture = false;
        window.removeEventListener("pointerdown", unlock, true);
        window.removeEventListener("keydown", unlock, true);
        [frameA, frameB].forEach((f) => {
            try {
                f?.contentWindow?.removeEventListener("pointerdown", unlock, true);
                f?.contentWindow?.removeEventListener("keydown", unlock, true);
            } catch {}
        });
        if (isBgmEnabled() && audio.src) {
            audio.play().catch(() => {});
        }
        ambient.unlock();
    };
    window.addEventListener("pointerdown", unlock, true);
    window.addEventListener("keydown", unlock, true);
    [frameA, frameB].forEach((f) => {
        try {
            f?.contentWindow?.addEventListener("pointerdown", unlock, true);
            f?.contentWindow?.addEventListener("keydown", unlock, true);
        } catch {}
    });
}

function broadcastBgmState() {
    const track = trackById.get(currentTrackId);
    const payload = {
        type: "buildingStory:bgmState",
        trackId: currentTrackId,
        trackLabel: track ? track.label : "",
        enabled: isBgmEnabled()
    };
    [frameA, frameB].forEach((f) => {
        try {
            if (f?.contentWindow && f.contentWindow.location?.origin === window.location.origin) {
                f.contentWindow.postMessage(payload, window.location.origin);
            }
        } catch {}
    });
}

function loadAndPlay(trackId, shouldPlay = true) {
    const track = trackById.get(trackId) || BGM_CATALOG[0];
    if (!track) return;
    currentTrackId = track.id;
    audio.src = track.url;
    applyVolume();
    if (shouldPlay && isBgmEnabled()) {
        tryPlay();
    }
    broadcastBgmState();
}

function nextTrackId() {
    const playlist = getBgmPlaylist();
    if (playlist.length === 0) return BGM_CATALOG[0].id;
    if (isBgmShuffle() && playlist.length > 1) {
        const candidates = playlist.filter((id) => id !== currentTrackId);
        return candidates[Math.floor(Math.random() * candidates.length)] || playlist[0];
    }
    const idx = playlist.indexOf(currentTrackId);
    if (idx === -1) return playlist[0];
    return playlist[(idx + 1) % playlist.length];
}

audio.addEventListener("ended", () => {
    loadAndPlay(nextTrackId(), true);
});

function syncUrlFromFrame(frame) {
    try {
        const loc = frame.contentWindow.location;
        if (!loc || loc.href === "about:blank") return;
        const path = loc.pathname + loc.search;
        if (path.startsWith("/") && !path.startsWith("/play")) {
            lastPage = path;
            window.history.replaceState(null, "", "/play?target=" + encodeURIComponent(path));
        }
        if (frame.contentDocument?.title) {
            document.title = frame.contentDocument.title;
        }
    } catch {}
}

function gameFrameIsComplete(frame, targetUrl) {
    if (!frame || frame.location.href === "about:blank") return false;
    const page = frame.document;
    if (page.querySelector("[data-game-load-error]")) return false;
    if (frame.location.pathname !== "/main") return page.readyState === "complete";
    if (!page.querySelector("[data-game-page-complete]")) return false;
    const target = new URL(targetUrl, window.location.origin);
    if (target.searchParams.get("view") !== "stocks") return true;
    const selected = page.querySelector("[data-selected-stock-key]")?.dataset.selectedStockKey;
    const requested = target.searchParams.get("stockKey");
    return Boolean(selected && (!requested || selected === requested)
            && page.querySelector("[data-stock-detail]")?.dataset.stockDetail === selected
            && page.querySelector("[data-stock-order-context]")?.dataset.stockOrderContext === selected);
}

function showReloadFailure() {
    const target = new URL(swapTarget, window.location.origin);
    reloadFailure.querySelector("[data-game-reset-stock]").hidden = target.searchParams.get("view") !== "stocks";
    reloadFailure.hidden = false;
}

function abortSwap() {
    if (!swapInProgress) return;
    swapInProgress = false;
    window.clearInterval(phoneWaitTimer);
    window.clearTimeout(swapFallbackTimer);
    backFrame.src = "about:blank";
    showReloadFailure();
    activeFrame.contentWindow?.postMessage({ type: "buildingStory:softReloadFailed" }, window.location.origin);
}

/** 미뤄 둔 교체를 최신 화면으로 다시 한다. 앞서 불러 둔 화면이 스크롤 값을 이미 썼으므로 지금 위치를 다시 맡긴다. */
function reloadLatest() {
    swapInProgress = false;
    if (swapFromTick) {
        try {
            window.sessionStorage.setItem("buildingStory.scrollY", String(activeFrame.contentWindow.scrollY));
        } catch {}
    }
    startSoftReload(swapTarget, swapFromTick);
}

/** 지금 화면이 요청을 보냈으면 그 전에 부른 뒤쪽 화면을 버린다. 옛 화면이 앞에 나와 요청 결과(매매 장면 등)를 지우지 않게 한다. */
function cancelSwap() {
    if (!swapInProgress) return;
    swapInProgress = false;
    window.clearInterval(phoneWaitTimer);
    window.clearTimeout(swapFallbackTimer);
    backFrame.src = "about:blank";
}

/** 하루가 지나 화면을 바꿔도 펼쳐 둔 칸이 접히지 않게, 바꾸기 직전 상태를 새 화면에 옮긴다. */
function keepOpenDetails(from, to) {
    const read = (page) => {
        const found = new Map();
        page.querySelectorAll("details").forEach((panel) => {
            const name = [panel.closest("[id]")?.id, panel.className, panel.dataset.key].join("|");
            let index = 0;
            while (found.has(`${name}|${index}`)) index += 1;
            found.set(`${name}|${index}`, panel);
        });
        return found;
    };
    const before = read(from.document);
    let changed = false;
    read(to.document).forEach((panel, name) => {
        const old = before.get(name);
        if (!old || old.open === panel.open) return;
        panel.open = old.open;
        changed = true;
    });
    if (changed) to.scrollTo({ top: from.scrollY, behavior: "instant" });
}

function commitSwap() {
    if (!swapInProgress) return;
    try {
        if (!gameFrameIsComplete(backFrame.contentWindow, swapTarget)) return;
        if (activeFrame.contentDocument?.body?.hasAttribute("data-form-submitting")) {
            window.setTimeout(commitSwap, 50);
            return;
        }
        // 뒤 화면을 부르는 사이 문자를 보냈거나, 선물을 고르거나, 휴대폰을 옮기거나, 기업 명령을 확인하고 있으면 끝난 뒤 최신 화면을 다시 불러 바꾼다.
        const phoneBusy = () => !!activeFrame.contentDocument?.querySelector('[data-phone-dm-streaming="1"], [data-company-phone-shell].is-dragging')
            || (swapFromTick && !!activeFrame.contentDocument?.querySelector("[data-phone-gift-drawer]:not([hidden]), [data-company-command-dialog][open]"));
        if (phoneBusy()) {
            window.clearTimeout(swapFallbackTimer);
            window.clearInterval(phoneWaitTimer);
            phoneWaitTimer = window.setInterval(() => {
                if (phoneBusy()) return;
                reloadLatest();
            }, 150);
            return;
        }
        if (swapFromTick && activeFrame.contentDocument?.querySelector("dialog[data-main-report][open]")) {
            window.clearTimeout(swapFallbackTimer);
            return;
        }
    } catch {
        abortSwap();
        return;
    }
    swapInProgress = false;
    window.clearTimeout(swapFallbackTimer);
    window.clearInterval(phoneWaitTimer);

    const prev = activeFrame;
    const next = backFrame;

    if (swapFromTick) {
        try {
            keepOpenDetails(prev.contentWindow, next.contentWindow);
        } catch {}
    }
    prev.contentWindow.dispatchEvent(new prev.contentWindow.Event("buildingStory:leaving"));
    next.classList.remove("is-back");
    next.classList.add("is-active");
    prev.classList.remove("is-active");
    prev.classList.add("is-back");
    next.contentWindow.dispatchEvent(new next.contentWindow.Event("buildingStory:shown"));

    activeFrame = next;
    backFrame = prev;
    window.stockHost.shown();
    reloadFailure.hidden = true;
    syncUrlFromFrame(activeFrame);
    syncSoundFromFrame(activeFrame);
    try {
        activeFrame.focus();
        activeFrame.contentWindow?.focus();
    } catch {}

    // 이전 프레임의 타이머·캔버스 리소스를 안전하게 해제
    window.setTimeout(() => {
        if (prev === backFrame && !swapInProgress) {
            try {
                prev.src = "about:blank";
            } catch {}
        }
    }, 60);
}

function startSoftReload(targetUrl, fromTick = false) {
    const safeUrl = sanitizeTarget(targetUrl);
    if (swapInProgress && safeUrl === swapTarget && swapFromTick === fromTick) return;
    swapTarget = safeUrl;
    swapInProgress = true;
    swapFromTick = fromTick;
    window.clearInterval(phoneWaitTimer);
    reloadFailure.hidden = true;
    window.clearTimeout(swapFallbackTimer);
    swapFallbackTimer = window.setTimeout(abortSwap, 8000);
    const loaded = backFrame.contentWindow.location;
    if (safeUrl.includes("#") && loaded.pathname + loaded.search === safeUrl.split("#")[0]) {
        // 이미 받아 둔 화면에 위치(#)만 다르면 브라우저가 새로 불러오지 않는다.
        loaded.replace(safeUrl);
        loaded.reload();
        return;
    }
    backFrame.src = safeUrl;
}

reloadFailure.querySelector("[data-game-retry]").addEventListener("click", () => startSoftReload(swapTarget));
reloadFailure.querySelector("[data-game-reset-stock]").addEventListener("click", () => startSoftReload("/main?view=stocks&stockKey="));
reloadFailure.querySelector("[data-game-return-city]").addEventListener("click", () => startSoftReload("/main?view=city"));

[frameA, frameB].forEach((frame) => {
    frame.addEventListener("load", () => {
        if (frame === activeFrame) window.stockHost.shown();
        try {
            const path = frame.contentWindow.location.pathname;
            if (path === "/login" || path === "/register") {
                audio.pause();
                ambient.stopImmediate();
                window.location.replace(path + frame.contentWindow.location.search);
                return;
            }
        } catch {}
        if (frame === activeFrame) {
            try {
                const current = frame.contentWindow;
                if (current.location.href === "about:blank") return;
                const path = current.location.pathname + current.location.search;
                if (!gameFrameIsComplete(current, path)) {
                    // 명령 주소(POST)를 다시 열면 계속 실패하므로, 화면 주소가 아니면 마지막으로 잘 나온 화면으로 돌아간다.
                    swapTarget = sanitizeTarget(current.location.pathname === "/main" ? path : lastPage || "/main");
                    showReloadFailure();
                    return;
                }
            } catch {
                showReloadFailure();
                return;
            }
            // 계약을 마치고 앞 화면이 스스로 새로 열렸으면, 기다리던 날짜 화면은 옛 화면이므로 버린다.
            if (swapFromTick) cancelSwap();
            reloadFailure.hidden = true;
            syncUrlFromFrame(frame);
            syncSoundFromFrame(frame);
            broadcastBgmState();
            try {
                activeFrame.focus();
                activeFrame.contentWindow?.focus();
            } catch {}
            if (awaitingGesture) attachGestureUnlock();
        } else if (frame === backFrame && swapInProgress) {
            try {
                const next = frame.contentWindow;
                if (next.location.href === "about:blank") return;
                if (next.document.querySelector("[data-game-load-error]")
                        || (next.location.pathname === "/main" && !next.document.querySelector("[data-game-page-complete]"))) {
                    abortSwap();
                    return;
                }
                commitSwap();
            } catch {
                abortSwap();
            }
        }
    });
});

// 초기 타겟 로드
const params = new URLSearchParams(window.location.search);
swapTarget = sanitizeTarget(params.get("target"));
setupStockHost(() => activeFrame, startSoftReload, () => swapInProgress);
activeFrame.src = swapTarget;

// iframe 내부 메시지 수신
window.addEventListener("message", (event) => {
    if (event.origin !== window.location.origin) return;
    const data = event.data;
    if (!data || typeof data !== "object") return;

    if (data.type === "buildingStory:softReload" && event.source === activeFrame.contentWindow) {
        startSoftReload(data.url || "/main", data.fromTick === true);
    } else if (data.type === "buildingStory:formSubmitted" && event.source === activeFrame.contentWindow) {
        activeFrame.contentDocument?.body?.removeAttribute("data-form-submitting");
        cancelSwap();
    } else if (data.type === "buildingStory:reportClosed" && event.source === activeFrame.contentWindow && swapFromTick && swapInProgress) {
        // 창에서 협상 등을 했을 수 있으므로 기다리던 화면 대신 최신 화면을 다시 부른다.
        reloadLatest();
    } else if (data.type === "buildingStory:frameReady") {
        if (swapInProgress && event.source === backFrame.contentWindow && data.frameName === backFrame.name) {
            window.requestAnimationFrame(commitSwap);
        }
    } else if (data.type === "buildingStory:bgmSettings") {
        const key = data.key;
        if (key === PREF_BGM) {
            if (isBgmEnabled()) {
                if (!audio.src) {
                    loadAndPlay(getBgmPlaylist()[0], true);
                } else {
                    tryPlay();
                }
            } else {
                audio.pause();
            }
            broadcastBgmState();
        } else if (key === PREF_BGM_VOL) {
            applyVolume();
        } else if (key === PREF_BGM_PLAYLIST) {
            const playlist = getBgmPlaylist();
            if (playlist.length === 0) {
                audio.pause();
            } else if (!playlist.includes(currentTrackId)) {
                loadAndPlay(playlist[0], isBgmEnabled());
            }
        } else if (key === PREF_AMBIENT || key === PREF_SOUND_VOL) {
            ambient.syncSettings();
        }
    } else if (data.type === "buildingStory:ambientContext" && event.source === activeFrame.contentWindow) {
        void ambient.setTrack(resolveAmbientKey(data.viewMode, data.month, data));
    } else if (data.type === "buildingStory:sceneDuck" && event.source === activeFrame.contentWindow) {
        setSceneDuck(Boolean(data.ducked));
    } else if (data.type === "buildingStory:bgmPlayTrack" && data.trackId) {
        if (trackById.has(data.trackId)) {
            loadAndPlay(data.trackId, true);
        }
    } else if (data.type === "buildingStory:bgmNextTrack") {
        loadAndPlay(nextTrackId(), true);
    } else if (data.type === "buildingStory:bgmQueryState") {
        broadcastBgmState();
    } else if (data.type === "buildingStory:bgmGesture") {
        if (isBgmEnabled() && audio.paused && audio.src) {
            audio.play().catch(() => {});
        }
        ambient.unlock();
    }
});

// 바깥 쉘에 포커스가 남아있더라도 키보드 단축키가 즉시 현재 게임 프레임으로 전달되도록 포워딩
window.addEventListener("keydown", (event) => {
    try {
        const doc = activeFrame?.contentDocument;
        if (!doc) return;
        activeFrame.focus();
        activeFrame.contentWindow?.focus();
        const forwarded = new KeyboardEvent("keydown", {
            key: event.key,
            code: event.code,
            ctrlKey: event.ctrlKey,
            altKey: event.altKey,
            shiftKey: event.shiftKey,
            metaKey: event.metaKey,
            repeat: event.repeat,
            bubbles: true,
            cancelable: true
        });
        doc.dispatchEvent(forwarded);
        if (forwarded.defaultPrevented) {
            event.preventDefault();
        }
    } catch {}
});

// 중복 탭 방지 (BroadcastChannel): 새 탭에서 /play가 열리면 이전 탭의 BGM과 자동 진행을 즉시 정지한다.
const duplicateOverlay = document.getElementById("duplicateTabOverlay");
const duplicateResumeBtn = document.getElementById("duplicateTabResume");
const myTabId = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
let tabSuperseded = false;
let tabChannel = null;

function suspendForDuplicateTab() {
    if (tabSuperseded) return;
    tabSuperseded = true;
    audio.pause();
    ambient.suspendAll(true);
    window.clearTimeout(swapFallbackTimer);
    swapInProgress = false;
    try { frameA.src = "about:blank"; } catch {}
    try { frameB.src = "about:blank"; } catch {}
    if (duplicateOverlay) duplicateOverlay.hidden = false;
}

if (typeof window.BroadcastChannel === "function") {
    try {
        tabChannel = new window.BroadcastChannel("buildingStory.activeTab");
        tabChannel.addEventListener("message", (event) => {
            if (event.data?.type === "tabOpened" && event.data.tabId && event.data.tabId !== myTabId) {
                suspendForDuplicateTab();
            }
        });
        tabChannel.postMessage({ type: "tabOpened", tabId: myTabId });
    } catch {}
}

duplicateResumeBtn?.addEventListener("click", () => {
    tabSuperseded = false;
    if (duplicateOverlay) duplicateOverlay.hidden = true;
    try {
        tabChannel?.postMessage({ type: "tabOpened", tabId: myTabId });
    } catch {}
    const currentParams = new URLSearchParams(window.location.search);
    activeFrame.src = sanitizeTarget(currentParams.get("target"));
    ambient.suspendAll(false);
    if (isBgmEnabled()) {
        tryPlay();
    }
});

// 초기 BGM 시작
const initialPlaylist = getBgmPlaylist();
if (initialPlaylist.length > 0 && !tabSuperseded) {
    loadAndPlay(initialPlaylist[0], isBgmEnabled());
}
