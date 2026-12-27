/** 유상증자 뒤 지분. 서버(CompanyFinanceService.applyPlayerContribution)와 같이 1주 단위로 버림한다. */
export function contributionResult({ issued, player, price }, amount) {
    const shares = amount / price;
    const [totalAfter, playerAfter] = [issued + shares, player + shares];
    const percent = (own, all) => Number(own) * 100 / Number(all);
    return { shares, before: percent(player, issued), after: percent(playerAfter, totalAfter) };
}

/** 서버의 경영권 구간(50% 초과, 33.4% 이상, 20% 이상)과 같은 순서의 설명에서 고른다. */
export function governanceImpact(percent, steps) {
    return steps[percent > 50 ? 0 : percent >= 33.4 ? 1 : percent >= 20 ? 2 : 3];
}

export function moneyText(won) {
    const [jo, eok, man] = [won / 1000000000000n, won % 1000000000000n / 100000000n, won % 100000000n / 10000n];
    if (won < 10000n) return won + "원";
    return (jo ? jo + "조" : "") + (eok ? eok + "억" : "") + (man && !jo ? man + "만" : "") + "원";
}

const DRAFT_KEY = "buildingStory.fundingDraft";

export function setupCompanyOwnership(root = document) {
    const panel = root.querySelector("[data-company-ownership]");
    const form = panel?.querySelector("[data-ownership-funding]");
    if (!form) return;
    const input = form.elements.amount;
    const result = panel.querySelector("[data-ownership-preview]");
    const shares = { issued: BigInt(panel.dataset.issuedShares), player: BigInt(panel.dataset.playerShares), price: BigInt(panel.dataset.sharePrice) };
    const steps = panel.dataset.governanceSteps.split("|");
    // 날짜가 바뀌어 화면을 다시 받아도 입력하던 금액을 남긴다. 주식 수가 바뀌면(출자 완료) 처음 값으로 시작한다.
    const draftStamp = input.defaultValue + ":" + panel.dataset.issuedShares;
    try {
        const draft = JSON.parse(window.sessionStorage.getItem(DRAFT_KEY));
        if (draft?.stamp === draftStamp) input.value = draft.value;
    } catch {}
    const update = () => {
        try {
            window.sessionStorage.setItem(DRAFT_KEY, JSON.stringify({ stamp: draftStamp, value: input.value }));
        } catch {}
        // 주식창에서 입출금하면 화면을 다시 열지 않고 현금만 바뀐다.
        const cash = BigInt(root.querySelector("#cashValue").dataset.cashRaw);
        const amount = /^\d+$/.test(input.value) ? BigInt(input.value) : 0n;
        const { shares: bought, before, after } = contributionResult(shares, amount);
        let message = "";
        if (amount > cash) message = "개인 현금이 " + moneyText(amount - cash) + " 부족합니다";
        else if (bought < 1n) message = "1주 가격 " + shares.price.toLocaleString("ko-KR") + "원 이상 넣어야 합니다";
        input.setCustomValidity(message);
        result.classList.toggle("is-short", !!message);
        result.replaceChildren();
        if (message) {
            result.textContent = message;
            delete form.dataset.companyCost;
            delete form.dataset.companyRisk;
            return;
        }
        const change = shares.issued === shares.player ? "지분 100% 유지" : before.toFixed(1) + "% → " + after.toFixed(1) + "%";
        const [strong, span] = [document.createElement("b"), document.createElement("span")];
        strong.textContent = change;
        span.textContent = moneyText(amount) + " 출자 · 남는 개인 현금 " + moneyText(cash - amount);
        result.append(strong, span);
        const impact = governanceImpact(after, steps);
        if (impact !== governanceImpact(before, steps)) {
            const note = document.createElement("em");
            note.textContent = impact;
            result.append(note);
        }
        form.dataset.companyCost = "개인 현금 지출 -" + moneyText(amount);
        form.dataset.companyRisk = "새 주식 " + bought.toLocaleString("ko-KR") + "주를 받습니다. 내 지분 " + change
            + ". 회사에 넣은 돈은 다시 꺼낼 수 없습니다.";
    };
    input.addEventListener("input", update);
    update();
}
