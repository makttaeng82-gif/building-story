/*
 * 펫 육성 기록을 어디서 읽고 어디에 남길지 정한다.
 * 브라우저 저장소는 접속 주소가 바뀌면 비어 보이므로 저장파일(서버)에도 같은 내용을 둔다.
 */
function parseObject(text) {
    try {
        const value = JSON.parse(text || "null");
        return value && typeof value === "object" && !Array.isArray(value) ? value : null;
    } catch {
        return null;
    }
}

/**
 * 저장파일과 브라우저의 기록을 합친다. 나중에 저장한 쪽을 따르되,
 * 경험치는 줄지 않으므로 펫마다 더 많이 키운 기록을 남긴다. 저장파일을 고쳐야 하면 sendToServer가 참이다.
 */
export function choosePetSave(serverText, localText) {
    const local = parseObject(localText);
    // null은 이번 접속에서 이미 맞춰 봤거나 읽지 못했다는 뜻이다. 빈 글은 저장파일에 기록이 없다는 뜻이다.
    if (serverText === null) return { data: local || {}, sendToServer: false };
    const server = parseObject(serverText);
    if (!local) return { data: server || {}, sendToServer: false };
    if (!server) return { data: local, sendToServer: true };
    const localIsLater = (Number(local.savedAt) || 0) > (Number(server.savedAt) || 0);
    const [later, earlier] = localIsLater ? [local, server] : [server, local];
    const data = { ...later };
    let sendToServer = localIsLater;
    Object.entries(earlier).forEach(([key, pet]) => {
        if ((Number(pet?.exp) || 0) <= (Number(later[key]?.exp) || 0)) return;
        data[key] = pet;
        sendToServer = true;
    });
    data.savedAt = Math.max(Number(local.savedAt) || 0, Number(server.savedAt) || 0);
    return { data, sendToServer };
}

/** 시계가 뒤로 가도 새 기록이 옛 기록으로 보이지 않게 한다. */
export function nextSavedAt(previous, now) {
    return Math.max(now, (Number(previous) || 0) + 1);
}
