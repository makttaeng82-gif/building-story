import {
    BGM_CATALOG,
    PREF_BGM,
    PREF_BGM_VOL,
    PREF_BGM_PLAYLIST,
    isBgmEnabled,
    isBgmShuffle,
    getBgmVolume,
    getBgmPlaylist
} from "./bgm-tracks.js?v=3";

/*
 * 무중단 배경음악(BGM) + 더블 버퍼링(깜빡임 없는) 프레임 스왑 호스트 (/play 외곽 쉘 전용).
 * - 바깥 <audio>는 절대 끊기지 않는다.
 * - 날짜 진행(/tick) 시 숨겨진 백버퍼 iframe에 새 화면을 완전히 렌더·스크롤 복원한 뒤
 *   단일 프레임에 원자적으로 교체해 깜빡임(화면 리로드 플리커)을 없앤다.
 */
const frameA = document.getElementById("frameA");
const frameB = document.getElementById("frameB");
const trackById = new Map(BGM_CATALOG.map((t) => [t.id, t]));

let activeFrame = frameA;
let backFrame = frameB;
let swapInProgress = false;
let swapFallbackTimer = 0;

const audio = new Audio();
audio.preload = "auto";

let currentTrackId = null;
let awaitingGesture = false;

function sanitizeTarget(raw) {
    if (!raw || typeof raw !== "string") return "/main";
    if (!raw.startsWith("/") || raw.startsWith("//") || raw.startsWith("/play")) return "/main";
    return raw;
}

function applyVolume() {
    audio.volume = Math.max(0, Math.min(1, getBgmVolume() * 0.72));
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
            window.history.replaceState(null, "", "/play?target=" + encodeURIComponent(path));
        }
        if (frame.contentDocument?.title) {
            document.title = frame.contentDocument.title;
        }
    } catch {}
}

function commitSwap() {
    if (!swapInProgress) return;
    swapInProgress = false;
    window.clearTimeout(swapFallbackTimer);

    const prev = activeFrame;
    const next = backFrame;

    next.classList.remove("is-back");
    next.classList.add("is-active");
    prev.classList.remove("is-active");
    prev.classList.add("is-back");

    activeFrame = next;
    backFrame = prev;
    syncUrlFromFrame(activeFrame);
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

function startSoftReload(targetUrl) {
    if (swapInProgress) return;
    const safeUrl = sanitizeTarget(targetUrl);
    swapInProgress = true;
    window.clearTimeout(swapFallbackTimer);
    // 혹시 frameReady 메시지가 누락되어도 최대 1.2초 내 자동 전환
    swapFallbackTimer = window.setTimeout(commitSwap, 1200);
    backFrame.src = safeUrl;
}

[frameA, frameB].forEach((frame) => {
    frame.addEventListener("load", () => {
        try {
            const path = frame.contentWindow.location.pathname;
            if (path === "/login" || path === "/register") {
                audio.pause();
                window.location.replace(path + frame.contentWindow.location.search);
                return;
            }
        } catch {}
        if (frame === activeFrame) {
            syncUrlFromFrame(frame);
            broadcastBgmState();
            try {
                activeFrame.focus();
                activeFrame.contentWindow?.focus();
            } catch {}
            if (awaitingGesture) attachGestureUnlock();
        } else if (frame === backFrame && swapInProgress) {
            try {
                const path = frame.contentWindow.location.pathname;
                if (path !== "/main") {
                    commitSwap();
                } else {
                    window.clearTimeout(swapFallbackTimer);
                    swapFallbackTimer = window.setTimeout(commitSwap, 220);
                }
            } catch {
                commitSwap();
            }
        }
    });
});

// 초기 타겟 로드
const params = new URLSearchParams(window.location.search);
activeFrame.src = sanitizeTarget(params.get("target"));

// iframe 내부 메시지 수신
window.addEventListener("message", (event) => {
    if (event.origin !== window.location.origin) return;
    const data = event.data;
    if (!data || typeof data !== "object") return;

    if (data.type === "buildingStory:softReload") {
        startSoftReload(data.url || "/main");
    } else if (data.type === "buildingStory:frameReady") {
        if (swapInProgress && data.frameName === backFrame.name) {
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
        }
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
    if (isBgmEnabled()) {
        tryPlay();
    }
});

// 초기 BGM 시작
const initialPlaylist = getBgmPlaylist();
if (initialPlaylist.length > 0 && !tabSuperseded) {
    loadAndPlay(initialPlaylist[0], isBgmEnabled());
}
