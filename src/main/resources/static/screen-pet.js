import { playPetHappySound } from "./game-audio.js?v=14";
import { choosePetSave, nextSavedAt } from "./pet-save.js?v=1";
import { isFrontPage } from "./front-page.js?v=1";

/*
 * 화면 하단을 산책·그루밍·놀이·수면하며 육성할 수 있는 펫 3종(렉돌 고양이 · 포메라니안 · 아기 돼지) 엔진.
 * - 일반 클릭: 쓰다듬기 (하트 +1, 경험치 +2, 울음소리 + 상황별 꿀팁 대사)
 * - 우클릭 또는 호버 시 나타나는 🐾 버튼: 펫 케어 미니 카드 (이름 짓기, 간식 주기, 놀아주기, 재우기, Lv.3 특기, Lv.5 행운, Lv.10 황금 왕관)
 */
const PREF_SCREEN_PET = "buildingStory.pref.screenPet";
const PREF_PET_TYPE = "buildingStory.pref.petType";
const STORAGE_PET_V1 = "buildingStory.petState.v1";
const STORAGE_PET_V2 = "buildingStory.petState.v2";

const MAX_LEVEL = 10;
// Lv.1 → Lv.10 누적 경험치 테이블 (매일 쓰다듬기 + 3일마다 간식/놀이 기준 약 게임 1년 소요)
const LEVEL_EXP_THRESHOLDS = [0, 60, 140, 240, 360, 500, 650, 820, 1000, 1200];
const ACTION_COOLDOWN_DAYS = 3;

const PET_SPECIES = {
    ragdoll: {
        name: "렉돌 고양이",
        pixelArt: true,
        animated: true,
        trickLabel: "춤추기",
        trickMode: "play",
        feedMode: "happy",
        sprite: "/assets/pets/ragdoll-walk-right.gif",
        sprites: {
            walkRight: "/assets/pets/ragdoll-walk-right.gif",
            walkLeft: "/assets/pets/ragdoll-walk-left.gif",
            happy: "/assets/pets/ragdoll-happy-petting.gif",
            play: "/assets/pets/ragdoll-dance.gif",
            idle: "/assets/pets/ragdoll-grooming.gif",
            sleep: "/assets/pets/ragdoll-curled-sleep.gif"
        },
        moodLines: {
            play: "♪ 신난다냥~ ♪",
            idle: "그루밍 중이다냥~",
            sleep: "Zzz... 냥..."
        },
        lines: [
            "월세 들어올 시간이다냥~ 현금 흐름을 확인하라냥!",
            "건물을 1년·2년 장기 보유하면 중개수수료 할인에 월세 보너스까지 붙는다냥!",
            "노후화가 쌓인 건물은 리모델링하면 가치랑 월세가 쑥 올라간다냥!",
            "반전세(보증금)로 바꾸면 목돈을 당겨서 다음 건물을 더 빨리 살 수 있다냥!",
            "쓰다듬어 줘서 기분 좋다냥 ♥ 우클릭하면 간식도 줄 수 있다냥!",
            "숫자키 1~9랑 스페이스바 단축키를 쓰면 훨씬 쾌적하다냥!",
            "우측 상단 2x 버튼으로 배속을 올리면 날짜가 쌩쌩 지나간다냥!",
            "부자 건물주 집사 최고다냥! 오늘도 만실 가자냥!"
        ],
        contextLines: {
            repair: "수리 대기 건물이 보인다냥! 오래 방치하면 임차인이 떠난다냥!",
            bargain: "85% 급매 떴다냥! 현금 있으면 지금이 절호의 찬스다냥!",
            richCash: "현금이 꽤 두둑하다냥! 새 건물 매입이나 주식 예약 매수 어떻냥?",
            stocks: [
                "예약 탭에 원하는 가격을 걸어 두면 그 값이 될 때 알아서 거래된다냥!",
                "기사는 답을 안 알려준다냥! 회사 실적이랑 같이 읽어보라냥!",
                "차트 위 신호에 밑줄이 있으면 눌러 보라냥! 무슨 뜻인지 알려준다냥!"
            ],
            company: "기업 경영 파이팅이다냥! 현금 흐름과 배당 정책도 꼼꼼히 보라냥!",
            hungry: "배가 좀 고프다냥... 우클릭해서 간식 하나만 달라냥!"
        }
    },
    pomeranian: {
        name: "포메라니안",
        pixelArt: true,
        animated: true,
        trickLabel: "하울링",
        trickMode: "happy",
        feedMode: "play",
        sprite: "/assets/pets/pomeranian-walk-right.gif",
        sprites: {
            walkRight: "/assets/pets/pomeranian-walk-right.gif",
            walkLeft: "/assets/pets/pomeranian-walk-left.gif",
            happy: "/assets/pets/pomeranian-howl.gif",
            play: "/assets/pets/pomeranian-play.gif",
            idle: "/assets/pets/pomeranian-rest.gif",
            sleep: "/assets/pets/pomeranian-sleep.gif"
        },
        moodLines: {
            play: "놀자멍! 신난다개~ ♪",
            idle: "잠깐 쉬어갈개~",
            sleep: "Zzz... 멍..."
        },
        lines: [
            "아우~ ♪ 오늘도 월세 만실 가자개!",
            "도시 폭락 뉴스가 떴을 때가 오히려 싼값에 매집할 기회다개!",
            "자산 흐름 창에서 내 자산 구성 도넛 차트를 한눈에 볼 수 있개!",
            "매년 1월 1일엔 연간 결산 성적표가 나온다멍! S등급 노려보개!",
            "쓰다듬어 주면 더 힘내서 산책할개 ♥ 우클릭하면 케어 창이 열리개!",
            "재개발 속보 뜬 건물은 끝까지 들고 있으면 대박 날 수도 있다멍!",
            "상단 ♪ 버튼으로 BGM 음소거랑 다음 곡 넘기기를 바로 할 수 있개!",
            "임대료를 너무 연속으로 올리면 임차인이 나갈 수 있으니 조심하개!"
        ],
        contextLines: {
            repair: "멍멍! 수리 요청이 와있개! 바로 고쳐주개!",
            bargain: "급매 포착이다멍! 전광판 확인하고 얼른 달려가개!",
            richCash: "현금이 아주 넉넉하개! 다음 도시 해금이나 주식 투자 준비해보개!",
            stocks: [
                "종목 탐색에서 '소식'을 누르면 일이 생긴 회사만 모아 볼 수 있개!",
                "「결과 대기」가 붙은 회사는 곧 결론이 나온다멍! 어느 쪽일지는 아무도 모른개!",
                "보유 요약 '더보기'에서 내 업종 분산이랑 예상 분기 배당을 확인하개!"
            ],
            company: "우리 회사 대표님 최고다멍! 신제품이랑 인력 배치도 챙겨보개!",
            hungry: "꼬르륵... 배고프다멍! 우클릭해서 맛있는 간식 주개!"
        }
    },
    piglet: {
        name: "아기 돼지",
        pixelArt: true,
        animated: true,
        trickLabel: "배 두드리기",
        trickMode: "happy",
        feedMode: "play",
        sprite: "/assets/pets/piglet-walk-right.gif",
        sprites: {
            walkRight: "/assets/pets/piglet-walk-right.gif",
            walkLeft: "/assets/pets/piglet-walk-left.gif",
            happy: "/assets/pets/piglet-belly-pat.gif",
            play: "/assets/pets/piglet-eat.gif",
            idle: "/assets/pets/piglet-rest.gif",
            sleep: "/assets/pets/piglet-sleep.gif"
        },
        moodLines: {
            play: "냠냠 맛있다꿀~",
            idle: "배불러서 쉰다꿀~",
            sleep: "Zzz... 꿀..."
        },
        lines: [
            "배 통통~ 현금 복덩이가 굴러온다꿀!",
            "복돼지 쓰다듬으면 급매랑 대박 뉴스가 찾아온다꿀 ♥",
            "경매는 시장가보다 싸게 잡을 수 있지만 확률을 잘 보고 입찰해꿀!",
            "담당 비서가 합류한 도시는 수리 요청을 자동으로 챙겨줘서 편하다꿀!",
            "우클릭하면 나한테 간식도 주고 이름도 지어줄 수 있다꿀!",
            "대출은 이자 부담을 보면서 수익률 좋은 급매에만 똑똑하게 써꿀!",
            "Lv.10까지 키우면 내 머리 위에 황금 왕관이 생긴다꿀~ 👑",
            "건물 하나 더 사서 월세 부자 되자꿀!"
        ],
        contextLines: {
            repair: "수리 밀린 건물 있다꿀! 방치 패널티 먹기 전에 수리해꿀!",
            bargain: "꿀꿀! 85% 급매 떴다꿀! 지금 잡으면 바로 시세차익이다꿀!",
            richCash: "현금이 산더미처럼 쌓였다꿀! 놀리지 말고 굴려보자꿀!",
            stocks: [
                "공모주 청약이 열리면 적정가치랑 할인율 꼭 확인하고 들어가꿀!",
                "물타기할 땐 매수창 아래 '예상 평단가' 미리보기를 참고해꿀!",
                "업종 필터로 관심 있는 섹터만 쏙쏙 골라볼 수 있다꿀!"
            ],
            company: "기업 상장까지 가면 진짜 대기업 회장님이다꿀!",
            hungry: "배고프다꿀~ 우클릭해서 맛있는 간식 먹여줘꿀!"
        }
    }
};

function currentElapsedDay() {
    return Math.max(1, Math.floor(Number(document.body.dataset.elapsedDays) || 1));
}

function defaultSpeciesState() {
    const today = currentElapsedDay();
    return {
        customName: "",
        exp: 0,
        hearts: 4,
        fullness: 85,
        lastPetDay: 0,
        lastFeedDay: 0,
        lastPlayDay: 0,
        lastSimDay: today
    };
}

function petStorageKey() {
    const playerId = document.body.dataset.achievementPlayer || "default";
    return `${STORAGE_PET_V2}.${playerId}`;
}

function loadAllPetStates(serverText) {
    let localText = null;
    try {
        // 계정별 기록이 없으면 기존 단일 키(v2)에서 현재 계정으로 1회 자동 이관
        localText = window.localStorage.getItem(petStorageKey()) || window.localStorage.getItem(STORAGE_PET_V2);
    } catch {}
    const { data, sendToServer } = choosePetSave(serverText, localText);
    restorePetType(data.type);
    const today = currentElapsedDay();
    for (const key of Object.keys(PET_SPECIES)) {
        const cur = data[key] || defaultSpeciesState();
        const lastSimDay = Number.isFinite(Number(cur.lastSimDay)) ? Number(cur.lastSimDay) : today;
        const passedDays = Math.max(0, today - lastSimDay);
        const baseFullness = Number.isFinite(Number(cur.fullness)) ? Number(cur.fullness) : 85;
        const decayedFullness = Math.max(15, Math.round(baseFullness - passedDays * 3.5));
        const rawPetDay = Math.max(0, Math.floor(Number(cur.lastPetDay) || 0));
        const rawFeedDay = Math.max(0, Math.floor(Number(cur.lastFeedDay) || 0));
        const rawPlayDay = Math.max(0, Math.floor(Number(cur.lastPlayDay) || 0));
        data[key] = {
            customName: typeof cur.customName === "string" ? cur.customName.slice(0, 10) : "",
            exp: Math.max(0, Math.floor(Number(cur.exp) || 0)),
            hearts: Math.max(0, Math.floor(Number(cur.hearts) || 0)),
            fullness: Math.min(100, decayedFullness),
            lastPetDay: rawPetDay > today ? 0 : rawPetDay,
            lastFeedDay: rawFeedDay > today ? 0 : rawFeedDay,
            lastPlayDay: rawPlayDay > today ? 0 : rawPlayDay,
            lastSimDay: today
        };
    }
    if (sendToServer) {
        saveAllPetStates(data);
    } else {
        writeLocalPetStates(data);
    }
    return data;
}

/** 저장파일의 펫 기록은 접속할 때 한 번만 읽는다. 그 뒤에는 저장할 때마다 양쪽에 남으므로 브라우저 기록이면 충분하고, 브라우저 기록이 없으면 다시 읽는다. */
async function readServerPetOnce() {
    const syncedKey = `${petStorageKey()}.synced`;
    let synced = false;
    try {
        synced = !!window.sessionStorage.getItem(syncedKey) && window.localStorage.getItem(petStorageKey()) !== null;
    } catch {}
    if (synced) return null;
    try {
        const response = await fetch("/pet-state", { cache: "no-store" });
        if (!response.ok) return null;
        const text = await response.text();
        try {
            window.sessionStorage.setItem(syncedKey, "1");
        } catch {}
        return text;
    } catch {
        return null;
    }
}

/** 다른 주소로 접속했거나 다른 주소에서 펫을 바꿨어도 마지막에 고른 펫이 나오게 한다. */
function restorePetType(type) {
    try {
        if (PET_SPECIES[type]) {
            window.localStorage.setItem(PREF_PET_TYPE, type);
        }
    } catch {}
}

function writeLocalPetStates(data) {
    try {
        window.localStorage.setItem(petStorageKey(), JSON.stringify(data));
    } catch {}
}

function saveAllPetStates(data) {
    data.type = currentPetType();
    data.savedAt = nextSavedAt(data.savedAt, Date.now());
    writeLocalPetStates(data);
    // 저장 직후 날짜가 넘어가 화면이 바뀌어도 요청이 끊기지 않게 한다. 실패하면 다음 저장이나 다음 화면에서 다시 보낸다.
    fetch("/pet-state", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(data),
        keepalive: true
    }).catch(() => {});
}

function levelFromExp(exp) {
    const safe = Math.max(0, exp);
    for (let lv = MAX_LEVEL; lv >= 1; lv--) {
        if (safe >= LEVEL_EXP_THRESHOLDS[lv - 1]) {
            return lv;
        }
    }
    return 1;
}

function expProgressPercent(exp) {
    const lv = levelFromExp(exp);
    if (lv >= MAX_LEVEL) return 100;
    const prevReq = LEVEL_EXP_THRESHOLDS[lv - 1];
    const nextReq = LEVEL_EXP_THRESHOLDS[lv];
    return Math.max(0, Math.min(100, Math.round(((exp - prevReq) / (nextReq - prevReq)) * 100)));
}

function isPetEnabled() {
    try {
        return window.localStorage.getItem(PREF_SCREEN_PET) !== "off";
    } catch {
        return true;
    }
}

function currentPetType() {
    try {
        const saved = window.localStorage.getItem(PREF_PET_TYPE);
        return PET_SPECIES[saved] ? saved : "ragdoll";
    } catch {
        return "ragdoll";
    }
}

function readLiveTickerHeadlines() {
    const items = document.querySelectorAll(".news-ticker-track .news-ticker-item");
    const seen = new Set();
    const results = [];
    items.forEach((item) => {
        const tag = item.querySelector(".news-ticker-tag")?.textContent?.trim() || "";
        const text = item.querySelector("span")?.textContent?.trim() || "";
        if (!tag || !text || tag === "매물 갱신" || tag === "커리어" || tag === "주식 예약") return;
        const key = `${tag}:${text}`;
        if (seen.has(key)) return;
        seen.add(key);
        const shortText = text.length > 34 ? `${text.slice(0, 33)}…` : text;
        results.push({ tag, text: shortText });
    });
    return results;
}

function pickSmartLine(speciesKey, state) {
    const spec = PET_SPECIES[speciesKey];
    const ctx = spec.contextLines || {};
    const candidates = [];

    // LIVE 속보 전광판의 주요 뉴스를 펫 말투로 직접 브리핑!
    const liveNews = readLiveTickerHeadlines();
    if (liveNews.length > 0) {
        const pick = liveNews[Math.floor(Math.random() * liveNews.length)];
        const prefix = speciesKey === "ragdoll"
            ? `속보 떴다냥! [${pick.tag}] ${pick.text}`
            : (speciesKey === "pomeranian"
                ? `주인님 속보개! [${pick.tag}] ${pick.text}`
                : `꿀꿀 속보다꿀! [${pick.tag}] ${pick.text}`);
        candidates.push(prefix, prefix);
    }

    if (state.fullness <= 35 && ctx.hungry) {
        candidates.push(ctx.hungry, ctx.hungry);
    }
    if (document.querySelector(".repair-count-badge") && ctx.repair) {
        candidates.push(ctx.repair);
    }
    if (document.querySelector(".news-ticker-item.tone-bargain") && ctx.bargain) {
        candidates.push(ctx.bargain);
    }
    const cashRaw = Number(document.getElementById("cashValue")?.dataset.cashRaw || 0);
    if (cashRaw >= 100_000_000 && ctx.richCash) {
        candidates.push(ctx.richCash);
    }
    const viewMode = document.body.dataset.viewMode || "city";
    if (viewMode === "stocks" && Array.isArray(ctx.stocks)) {
        candidates.push(...ctx.stocks);
    } else if (viewMode === "company" && ctx.company) {
        candidates.push(ctx.company);
    }

    if (candidates.length > 0 && Math.random() < 0.62) {
        return candidates[Math.floor(Math.random() * candidates.length)];
    }
    return spec.lines[Math.floor(Math.random() * spec.lines.length)];
}

export async function setupScreenPet() {
    const serverText = await readServerPetOnce();
    if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
        return;
    }
    const stage = document.createElement("div");
    stage.className = "screen-pet-stage";
    stage.setAttribute("aria-hidden", "false");

    const actor = document.createElement("button");
    actor.type = "button";
    actor.className = "screen-pet-actor is-walking";

    const crown = document.createElement("span");
    crown.className = "screen-pet-crown";
    crown.textContent = "👑";
    crown.hidden = true;

    const bubble = document.createElement("span");
    bubble.className = "screen-pet-bubble";
    bubble.hidden = true;

    const careLauncher = document.createElement("span");
    careLauncher.className = "screen-pet-care-trigger";
    careLauncher.textContent = "🐾";
    careLauncher.title = "펫 케어 열기 (우클릭 가능)";
    careLauncher.setAttribute("role", "button");
    careLauncher.setAttribute("aria-label", "펫 케어 열기");

    const visual = document.createElement("span");
    visual.className = "screen-pet-visual";

    actor.append(crown, bubble, careLauncher, visual);

    const card = document.createElement("section");
    card.className = "screen-pet-card";
    card.hidden = true;
    card.setAttribute("aria-label", "펫 케어");

    stage.append(actor, card);
    document.body.append(stage);

    const allStates = loadAllPetStates(serverText);
    let speciesKey = currentPetType();
    let x = Math.min(window.innerWidth - 90, Math.max(40, Math.round(window.innerWidth * 0.14)));
    let dir = 1;
    let mode = "walk"; // walk | idle | play | happy | sleep
    let modeUntil = performance.now() + 4500;
    // 앞 화면의 펫이 있던 자리와 하던 동작을 그대로 이어받는다.
    function restorePose() {
        let saved = null;
        try {
            saved = JSON.parse(window.sessionStorage.getItem("buildingStory.petPos.v1") || "null");
        } catch {}
        if (saved && Number.isFinite(saved.x)) x = Math.min(window.innerWidth - 76, Math.max(18, saved.x));
        if (saved?.dir === 1 || saved?.dir === -1) dir = saved.dir;
        if (saved?.mode) {
            mode = saved.mode;
            modeUntil = performance.now() + (Number(saved.left) || 0);
        }
        actor.style.transform = `translate3d(${Math.round(x)}px, 0, 0)`;
        return saved;
    }
    restorePose();
    let bubbleTimer = 0;
    let currentSpriteSrc = "";
    let spriteImgEl = null;

    function getState() {
        return allStates[speciesKey];
    }

    function displayName() {
        const st = getState();
        return st.customName || PET_SPECIES[speciesKey].name;
    }

    function resolvePoseSprite(spec) {
        if (!spec.sprites) {
            return { src: spec.sprite, flip: dir < 0 };
        }
        if (mode === "happy" && spec.sprites.happy) {
            return { src: spec.sprites.happy, flip: false };
        }
        if (mode === "sleep" && spec.sprites.sleep) {
            return { src: spec.sprites.sleep, flip: false };
        }
        if (mode === "idle" && spec.sprites.idle) {
            return { src: spec.sprites.idle, flip: false };
        }
        if ((mode === "dance" || mode === "play") && (spec.sprites.play || spec.sprites.dance)) {
            return { src: spec.sprites.play || spec.sprites.dance, flip: false };
        }
        if (dir < 0 && spec.sprites.walkLeft) {
            return { src: spec.sprites.walkLeft, flip: false };
        }
        return { src: spec.sprites.walkRight || spec.sprite, flip: dir < 0 && !spec.sprites.walkLeft };
    }

    function applySpritePose() {
        const spec = PET_SPECIES[speciesKey];
        if (!spriteImgEl) {
            visual.style.transform = dir < 0 ? "scaleX(-1)" : "scaleX(1)";
            return;
        }
        const { src, flip } = resolvePoseSprite(spec);
        if (currentSpriteSrc !== src) {
            currentSpriteSrc = src;
            spriteImgEl.src = src;
        }
        visual.style.transform = flip ? "scaleX(-1)" : "scaleX(1)";
    }

    function syncPetMeta() {
        const st = getState();
        const lv = levelFromExp(st.exp);
        crown.hidden = lv < MAX_LEVEL;
        const name = displayName();
        actor.setAttribute("aria-label", `${name} Lv.${lv} (클릭: 쓰다듬기 · 우클릭: 펫 케어)`);
        actor.title = `${name} · Lv.${lv} · ♥ ${st.hearts} (클릭: 쓰다듬기 / 우클릭: 펫 케어)`;
    }

    function showBubble(text, ms = 2500) {
        bubble.textContent = text;
        bubble.hidden = false;
        window.clearTimeout(bubbleTimer);
        bubbleTimer = window.setTimeout(() => {
            bubble.hidden = true;
        }, ms);
    }

    function spawnHearts(symbol = "♥", count = 3) {
        for (let i = 0; i < count; i++) {
            const heart = document.createElement("span");
            heart.className = "screen-pet-heart";
            heart.textContent = symbol;
            heart.style.setProperty("--hx", `${(i - Math.floor(count / 2)) * 14}px`);
            heart.style.animationDelay = `${i * 75}ms`;
            actor.append(heart);
            window.setTimeout(() => heart.remove(), 950);
        }
    }

    function positionCard() {
        const cardWidth = 248;
        const left = Math.max(12, Math.min(window.innerWidth - cardWidth - 12, Math.round(x - cardWidth / 2 + 32)));
        card.style.left = `${left}px`;
    }

    function gainExp(amount) {
        const st = getState();
        const beforeLv = levelFromExp(st.exp);
        st.exp += amount;
        const afterLv = levelFromExp(st.exp);
        saveAllPetStates(allStates);
        syncPetMeta();
        if (afterLv > beforeLv) {
            spawnHearts("★", 5);
            if (afterLv === 3) {
                showBubble(`🎉 Lv.3 달성! [${PET_SPECIES[speciesKey].trickLabel}] 특기 해금!`, 3400);
            } else if (afterLv === 5) {
                showBubble("🎉 Lv.5 달성! 산책 중 🍀 행운 발견 해금!", 3400);
            } else if (afterLv === MAX_LEVEL) {
                showBubble("👑 Lv.10 마스터! 황금 왕관을 획득했어요!", 3800);
            } else {
                showBubble(`🎉 ${displayName()} Lv.${afterLv} 레벨업!`, 2800);
            }
        }
    }

    function renderCareCard() {
        const spec = PET_SPECIES[speciesKey];
        const st = getState();
        const today = currentElapsedDay();
        const lv = levelFromExp(st.exp);
        const expPct = expProgressPercent(st.exp);
        const canTrick = lv >= 3;
        const feedWait = Math.max(0, (st.lastFeedDay + ACTION_COOLDOWN_DAYS) - today);
        const playWait = Math.max(0, (st.lastPlayDay + ACTION_COOLDOWN_DAYS) - today);
        const pettedToday = st.lastPetDay >= today;
        const feedDisabled = feedWait > 0 || st.hearts < 2 || st.fullness >= 100;
        const playDisabled = playWait > 0 || st.hearts < 2 || st.fullness < 15;

        card.innerHTML = `
            <header class="pet-card-head">
                <div class="pet-card-title">
                    <strong data-pet-name></strong>
                    <span class="pet-lv-pill">Lv.${lv}${lv >= MAX_LEVEL ? " 👑" : ""}</span>
                    <button type="button" class="pet-rename-btn" data-pet-rename title="이름 변경">✎</button>
                </div>
                <div class="pet-card-head-right">
                    <span class="pet-hearts-pill" title="하루 1회 쓰다듬기(♥+1)와 산책으로 모이는 하트">♥ ${st.hearts}</span>
                    <button type="button" class="pet-card-close" data-pet-close aria-label="닫기">×</button>
                </div>
            </header>
            <div class="pet-bars">
                <div class="pet-bar-row">
                    <span>친밀도</span>
                    <div class="pet-bar-track"><i class="is-exp" style="width:${expPct}%"></i></div>
                    <b>${lv >= MAX_LEVEL ? "MAX" : `${expPct}%`}</b>
                </div>
                <div class="pet-bar-row">
                    <span>포만감</span>
                    <div class="pet-bar-track"><i class="is-full" style="width:${st.fullness}%"></i></div>
                    <b>${st.fullness}%</b>
                </div>
            </div>
            <div class="pet-actions-grid">
                <button type="button" data-pet-action="feed" ${feedDisabled ? "disabled" : ""}>
                    <span>🍖 간식 주기</span>
                    <small>${feedWait > 0 ? `D-${feedWait} 대기` : "♥ 2 · 포만감↑"}</small>
                </button>
                <button type="button" data-pet-action="play" ${playDisabled ? "disabled" : ""}>
                    <span>🎾 놀아주기</span>
                    <small>${playWait > 0 ? `D-${playWait} 대기` : "♥ 2 · 친밀도↑"}</small>
                </button>
                <button type="button" data-pet-action="sleep">
                    <span>🌙 재우기</span>
                    <small>${pettedToday ? "오늘 교감 ✓" : "클릭 교감 가능"}</small>
                </button>
                <button type="button" data-pet-action="trick" ${canTrick ? "" : "disabled"}>
                    <span>✨ ${spec.trickLabel}</span>
                    <small>${canTrick ? "특기 발동" : "Lv.3 해금"}</small>
                </button>
            </div>
        `;

        card.querySelector("[data-pet-name]").textContent = displayName();
        card.querySelector("[data-pet-close]")?.addEventListener("click", () => {
            card.hidden = true;
        });
        card.querySelector("[data-pet-rename]")?.addEventListener("click", () => {
            const input = window.prompt("펫의 새 이름을 입력해 주세요 (최대 10자, 비우면 기본 이름):", st.customName || spec.name);
            if (input === null) return;
            st.customName = input.trim().slice(0, 10);
            saveAllPetStates(allStates);
            syncPetMeta();
            renderCareCard();
            showBubble(`이제 내 이름은 "${displayName()}"! ♥`, 2600);
        });
        card.querySelectorAll("[data-pet-action]").forEach((btn) => {
            btn.addEventListener("click", () => {
                const action = btn.dataset.petAction;
                const s = getState();
                const nowDay = currentElapsedDay();
                if (action === "feed") {
                    if (nowDay < s.lastFeedDay + ACTION_COOLDOWN_DAYS || s.hearts < 2 || s.fullness >= 100) return;
                    s.hearts -= 2;
                    s.fullness = Math.min(100, s.fullness + 35);
                    s.lastFeedDay = nowDay;
                    mode = spec.feedMode || "happy";
                    modeUntil = performance.now() + 3000;
                    playPetHappySound(speciesKey);
                    spawnHearts("🍖", 3);
                    showBubble(speciesKey === "piglet" ? "냠냠! 세상에서 제일 맛있다꿀 ♥" : "냠냠! 맛있는 간식 고맙다 ♥", 2600);
                    gainExp(5);
                } else if (action === "play") {
                    if (nowDay < s.lastPlayDay + ACTION_COOLDOWN_DAYS || s.hearts < 2 || s.fullness < 15) return;
                    s.hearts -= 2;
                    s.fullness = Math.max(0, s.fullness - 8);
                    s.lastPlayDay = nowDay;
                    mode = "play";
                    modeUntil = performance.now() + 3200;
                    playPetHappySound(speciesKey);
                    spawnHearts("♪", 3);
                    showBubble(spec.moodLines?.play || "신나게 놀았다! ♥", 2600);
                    gainExp(6);
                } else if (action === "sleep") {
                    s.fullness = Math.min(100, s.fullness + 5);
                    mode = "sleep";
                    modeUntil = performance.now() + 5000;
                    showBubble(spec.moodLines?.sleep || "Zzz...", 3200);
                    saveAllPetStates(allStates);
                } else if (action === "trick") {
                    if (levelFromExp(s.exp) < 3) return;
                    mode = spec.trickMode || "play";
                    modeUntil = performance.now() + 3200;
                    playPetHappySound(speciesKey);
                    spawnHearts("✨", 4);
                    showBubble(`${displayName()}의 특기 [${spec.trickLabel}]!`, 2600);
                }
                applySpritePose();
                renderCareCard();
            });
        });
    }

    function openCareCard() {
        positionCard();
        renderCareCard();
        card.hidden = false;
    }

    function renderSpecies() {
        speciesKey = currentPetType();
        const spec = PET_SPECIES[speciesKey];
        syncPetMeta();
        spriteImgEl = null;
        currentSpriteSrc = "";
        visual.innerHTML = "";
        if (spec.sprites) {
            Object.values(spec.sprites).forEach((url) => {
                const preload = new Image();
                preload.src = url;
            });
        }
        const initialPose = resolvePoseSprite(spec);
        const probe = new Image();
        probe.onload = () => {
            if (currentPetType() === speciesKey) {
                const img = document.createElement("img");
                img.className = "screen-pet-sprite"
                    + (spec.pixelArt ? " is-pixel" : "")
                    + (spec.animated ? " is-animated-gif" : "");
                img.alt = displayName();
                img.draggable = false;
                img.src = initialPose.src;
                spriteImgEl = img;
                currentSpriteSrc = initialPose.src;
                visual.replaceChildren(img);
                applySpritePose();
            }
        };
        probe.src = initialPose.src;
        if (!card.hidden) {
            renderCareCard();
        }
    }

    careLauncher.addEventListener("click", (event) => {
        event.stopPropagation();
        if (card.hidden) openCareCard();
        else card.hidden = true;
    });

    actor.addEventListener("contextmenu", (event) => {
        event.preventDefault();
        if (card.hidden) openCareCard();
        else card.hidden = true;
    });

    actor.addEventListener("click", () => {
        const st = getState();
        const today = currentElapsedDay();
        const firstPetToday = st.lastPetDay < today;
        const line = pickSmartLine(speciesKey, st);
        actor.classList.remove("is-sleeping", "is-dancing", "is-jump");
        void actor.offsetWidth;
        actor.classList.add("is-jump");
        mode = "happy";
        modeUntil = performance.now() + 2400;
        applySpritePose();
        playPetHappySound(speciesKey);
        spawnHearts("♥", firstPetToday ? 3 : 1);
        showBubble(line, 3400);
        if (firstPetToday) {
            st.lastPetDay = today;
            st.hearts += 1;
            gainExp(2);
        }
        if (!card.hidden) {
            renderCareCard();
        }
        window.setTimeout(() => actor.classList.remove("is-jump"), 520);
    });

    document.addEventListener("click", (event) => {
        if (!card.hidden && !card.contains(event.target) && !actor.contains(event.target)) {
            card.hidden = true;
        }
    });

    function syncVisibility() {
        stage.hidden = !isPetEnabled();
        if (stage.hidden) card.hidden = true;
        renderSpecies();
    }

    renderSpecies();
    syncVisibility();
    window.addEventListener("buildingStory:settingsChanged", (event) => {
        syncVisibility();
        if (event.detail?.key === PREF_PET_TYPE) saveAllPetStates(allStates);
    });

    // 뒤에서 미리 받은 화면이 앞으로 나올 때, 그 사이 앞 화면에서 바뀐 펫 기록과 자리를 다시 읽는다.
    window.addEventListener("buildingStory:shown", () => {
        let hasLocal = false;
        try {
            hasLocal = window.localStorage.getItem(petStorageKey()) !== null;
        } catch {}
        // 브라우저 기록을 읽지 못하면 이 화면이 서버에서 받아 둔 기록을 그대로 쓴다.
        if (hasLocal) Object.assign(allStates, loadAllPetStates(null));
        const saved = restorePose();
        if (stage.hidden === isPetEnabled() || currentPetType() !== speciesKey) syncVisibility();
        syncPetMeta();
        applySpritePose();
        if (saved?.card && !stage.hidden) openCareCard();
    });

    let lastTime = performance.now();
    function loop(now) {
        const dt = Math.min(0.05, (now - lastTime) / 1000);
        lastTime = now;

        // 뒤에서 그리는 화면의 펫까지 움직이면 앞 화면의 자리를 덮어써 바뀌는 순간 펫이 튄다.
        if (!stage.hidden && !document.hidden && isFrontPage()) {
            if (now >= modeUntil) {
                const spec = PET_SPECIES[speciesKey];
                const st = getState();
                const lv = levelFromExp(st.exp);
                const roll = Math.random();
                if (roll < 0.50) {
                    mode = "walk";
                    if (Math.random() < 0.35) dir *= -1;
                    modeUntil = now + 4000 + Math.random() * 5000;
                    // Lv.5 이상이면 산책 중 가끔 행운(하트 +3) 발견!
                    if (lv >= 5 && Math.random() < 0.18 && bubble.hidden) {
                        st.hearts += 3;
                        saveAllPetStates(allStates);
                        syncPetMeta();
                        spawnHearts("🍀", 3);
                        showBubble("🍀 산책 중 네잎클로버 발견! 하트 +3 ♥", 2800);
                        if (!card.hidden) renderCareCard();
                    }
                } else if (roll < 0.68) {
                    mode = "play";
                    modeUntil = now + 2800 + Math.random() * 2000;
                    if (bubble.hidden && spec?.moodLines?.play) showBubble(spec.moodLines.play, 2300);
                } else if (roll < 0.85) {
                    mode = "idle";
                    modeUntil = now + 2600 + Math.random() * 2200;
                    if (bubble.hidden && spec?.moodLines?.idle && Math.random() < 0.6) showBubble(spec.moodLines.idle, 2100);
                } else {
                    mode = "sleep";
                    modeUntil = now + 3800 + Math.random() * 3000;
                    if (bubble.hidden) showBubble(spec?.moodLines?.sleep || "Zzz...", 3200);
                }
            }

            if (mode === "walk" && card.hidden) {
                x += dir * 46 * dt;
                const minX = 18;
                const maxX = Math.max(80, window.innerWidth - 76);
                if (x <= minX) {
                    x = minX;
                    dir = 1;
                } else if (x >= maxX) {
                    x = maxX;
                    dir = -1;
                }
            }

            actor.classList.toggle("is-walking", mode === "walk" && card.hidden);
            actor.classList.toggle("is-dancing", mode === "play");
            actor.classList.toggle("is-sleeping", mode === "sleep");
            actor.style.transform = `translate3d(${Math.round(x)}px, 0, 0)`;
            try {
                window.sessionStorage.setItem("buildingStory.petPos.v1", JSON.stringify({
                    x: Math.round(x), dir, mode, left: Math.round(modeUntil - now), card: !card.hidden
                }));
            } catch {}
            applySpritePose();
        }

        window.requestAnimationFrame(loop);
    }
    window.requestAnimationFrame(loop);
}
