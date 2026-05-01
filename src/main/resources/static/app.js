const state = {
    token: localStorage.getItem("walletapi.token"),
    user: JSON.parse(localStorage.getItem("walletapi.user") || "null"),
    wallet: null,
    transactions: []
};

const views = {
    dashboard: document.querySelector("#dashboardView"),
    money: document.querySelector("#moneyView"),
    history: document.querySelector("#historyView")
};

const titles = {
    dashboard: "Overview",
    money: "Money movement",
    history: "Ledger"
};

const authPanel = document.querySelector("#authPanel");
const appPanel = document.querySelector("#appPanel");
const authForm = document.querySelector("#authForm");
const fullNameField = document.querySelector("#fullNameField");
const authSubmit = document.querySelector("#authSubmit");
const alertBox = document.querySelector("#alertBox");

let authMode = "login";

document.querySelectorAll("[data-auth-mode]").forEach((button) => {
    button.addEventListener("click", () => {
        authMode = button.dataset.authMode;
        document.querySelectorAll("[data-auth-mode]").forEach((item) => item.classList.remove("active"));
        button.classList.add("active");
        fullNameField.classList.toggle("hidden", authMode === "login");
        authSubmit.textContent = authMode === "login" ? "Sign in" : "Create account";
    });
});

document.querySelectorAll("[data-view]").forEach((button) => {
    button.addEventListener("click", () => switchView(button.dataset.view));
});

authForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = new FormData(authForm);
    const payload = {
        email: String(form.get("email")).trim(),
        password: String(form.get("password"))
    };

    if (authMode === "register") {
        payload.fullName = String(form.get("fullName")).trim();
    }

    const response = await api(`/api/v1/auth/${authMode}`, {
        method: "POST",
        body: JSON.stringify(payload),
        anonymous: true
    });

    state.token = response.accessToken;
    state.user = response.user;
    localStorage.setItem("walletapi.token", state.token);
    localStorage.setItem("walletapi.user", JSON.stringify(state.user));
    authForm.reset();
    await loadApp();
});

document.querySelector("#logoutButton").addEventListener("click", () => {
    localStorage.removeItem("walletapi.token");
    localStorage.removeItem("walletapi.user");
    state.token = null;
    state.user = null;
    state.wallet = null;
    state.transactions = [];
    renderSession();
    authPanel.classList.remove("hidden");
    appPanel.classList.add("hidden");
});

document.querySelector("#refreshButton").addEventListener("click", loadDashboard);
document.querySelector("#refreshLedgerButton").addEventListener("click", loadTransactions);

document.querySelector("#depositForm").addEventListener("submit", (event) => {
    submitMoneyForm(event, "/api/v1/wallet/deposit", "Deposit completed");
});

document.querySelector("#withdrawForm").addEventListener("submit", (event) => {
    submitMoneyForm(event, "/api/v1/wallet/withdraw", "Withdrawal completed");
});

document.querySelector("#transferForm").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const payload = {
        recipientEmail: String(form.get("recipientEmail")).trim(),
        amount: moneyValue(form.get("amount")),
        idempotencyKey: idempotencyKey("transfer")
    };
    await api("/api/v1/wallet/transfer", {
        method: "POST",
        body: JSON.stringify(payload)
    });
    event.currentTarget.reset();
    showAlert("Transfer sent", "success");
    await loadDashboard();
});

async function submitMoneyForm(event, endpoint, successMessage) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const payload = {
        amount: moneyValue(form.get("amount")),
        idempotencyKey: idempotencyKey(endpoint.split("/").pop())
    };
    await api(endpoint, {
        method: "POST",
        body: JSON.stringify(payload)
    });
    event.currentTarget.reset();
    showAlert(successMessage, "success");
    await loadDashboard();
}

async function loadApp() {
    renderSession();
    authPanel.classList.add("hidden");
    appPanel.classList.remove("hidden");
    switchView("dashboard");
    await loadDashboard();
}

async function loadDashboard() {
    state.wallet = await api("/api/v1/wallet");
    await loadTransactions();
    renderWallet();
}

async function loadTransactions() {
    state.transactions = await api("/api/v1/wallet/transactions");
    renderTransactions();
}

async function api(path, options = {}) {
    const headers = {
        "Content-Type": "application/json",
        ...(options.headers || {})
    };

    if (!options.anonymous && state.token) {
        headers.Authorization = `Bearer ${state.token}`;
    }

    const response = await fetch(path, {
        method: options.method || "GET",
        headers,
        body: options.body
    });

    const text = await response.text();
    const data = text ? JSON.parse(text) : null;

    if (!response.ok) {
        const message = data?.message || "Request failed";
        showAlert(message);
        throw new Error(message);
    }

    return data;
}

function switchView(name) {
    Object.values(views).forEach((view) => view.classList.remove("active"));
    views[name].classList.add("active");
    document.querySelector("#viewTitle").textContent = titles[name];
    document.querySelectorAll("[data-view]").forEach((button) => {
        button.classList.toggle("active", button.dataset.view === name);
    });
}

function renderSession() {
    document.querySelector("#sessionDot").classList.toggle("active", Boolean(state.token));
    document.querySelector("#sessionName").textContent = state.user?.fullName || "Guest session";
    document.querySelector("#sessionEmail").textContent = state.user?.email || "Sign in to connect";
}

function renderWallet() {
    document.querySelector("#walletBalance").textContent = formatMoney(state.wallet.balance, state.wallet.currency);
    document.querySelector("#walletCurrency").textContent = state.wallet.currency;
    document.querySelector("#walletMeta").textContent = `Wallet ID ${state.wallet.walletId}`;
    document.querySelector("#ledgerCount").textContent = state.transactions.length;
    document.querySelector("#apiState").textContent = "Connected";
}

function renderTransactions() {
    const table = document.querySelector("#ledgerTable");
    const empty = document.querySelector("#emptyLedger");
    const body = document.querySelector("#ledgerBody");
    body.replaceChildren();

    if (!state.transactions.length) {
        table.classList.add("hidden");
        empty.classList.remove("hidden");
        return;
    }

    table.classList.remove("hidden");
    empty.classList.add("hidden");

    state.transactions.forEach((transaction) => {
        const row = document.createElement("tr");
        const signedAmount = signedMoney(transaction);
        row.innerHTML = `
            <td>${transaction.type.replaceAll("_", " ")}</td>
            <td class="${signedAmount.startsWith("-") ? "amount-negative" : "amount-positive"}">${signedAmount}</td>
            <td>${formatMoney(transaction.balanceAfter, transaction.currency)}</td>
            <td>${transaction.reference}</td>
            <td>${new Date(transaction.createdAt).toLocaleString()}</td>
        `;
        body.appendChild(row);
    });
}

function showAlert(message, tone = "error") {
    alertBox.textContent = message;
    alertBox.classList.remove("hidden", "success");
    alertBox.classList.toggle("success", tone === "success");
    window.setTimeout(() => alertBox.classList.add("hidden"), 4200);
}

function moneyValue(value) {
    return Number.parseFloat(value).toFixed(2);
}

function idempotencyKey(prefix) {
    return `${prefix}-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

function signedMoney(transaction) {
    const sign = ["WITHDRAWAL", "TRANSFER_OUT"].includes(transaction.type) ? "-" : "+";
    return `${sign}${formatMoney(transaction.amount, transaction.currency)}`;
}

function formatMoney(value, currency = "USD") {
    return new Intl.NumberFormat("en-US", {
        style: "currency",
        currency
    }).format(Number(value));
}

if (state.token) {
    loadApp().catch(() => {
        localStorage.removeItem("walletapi.token");
        localStorage.removeItem("walletapi.user");
        state.token = null;
        state.user = null;
        renderSession();
        authPanel.classList.remove("hidden");
        appPanel.classList.add("hidden");
    });
} else {
    fullNameField.classList.add("hidden");
    renderSession();
}
