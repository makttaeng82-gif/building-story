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

function totalExp(data) {
    return Object.values(data).reduce((sum, pet) => sum + (Number(pet?.exp) || 0), 0);
}

/** 둘 중 나중에 저장한 기록을 고른다. 저장파일에 없거나 더 옛것이면 sendToServer가 참이다. */
export function choosePetSave(serverText, localText) {
    const server = parseObject(serverText);
    const local = parseObject(localText);
    if (!local) return { data: server || {}, sendToServer: false };
    if (!server) return { data: local, sendToServer: true };
    // 저장 시각이 없던 예전 기록은 더 많이 키운 쪽을 남긴다.
    const localIsNewer = local.savedAt
        ? Number(local.savedAt) > Number(server.savedAt)
        : totalExp(local) > totalExp(server);
    return { data: localIsNewer ? local : server, sendToServer: localIsNewer };
}

/** 시계가 뒤로 가도 새 기록이 옛 기록으로 보이지 않게 한다. */
export function nextSavedAt(previous, now) {
    return Math.max(now, (Number(previous) || 0) + 1);
}
