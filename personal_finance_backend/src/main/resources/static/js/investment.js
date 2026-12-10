(() => {
    "use strict";

    const API = "/api/v1/investments";
    const pageKind = document.body.dataset.pageKind;
    const accountState = {
        accounts: [],
        platforms: [],
        editingId: null,
        dashboard: null,
        assetType: "INDIAN_STOCK",
        sipPlans: []
    };
    const assetTypeLabels = {
        INDIAN_STOCK: "Indian stocks",
        MUTUAL_FUND: "Mutual funds",
        US_STOCK: "US stocks",
        CRYPTO: "Crypto",
        BOND: "Bonds"
    };
    const holdingEditorState = { holdingId: null };
    const stockTransactionState = {
        holding: null,
        editingId: null,
        currencyCode: "INR",
        inlineHoldingId: null,
        dropdownCloseTimer: null
    };
    const formatterOptions = { day: "numeric", month: "short", year: "numeric" };
    const HOLDING_COLUMNS = 11;
    const LISTED_STOCK_TYPES = new Set(["INDIAN_STOCK", "US_STOCK"]);
    const priceState = {
        enabled: false,
        autoRefreshSeconds: 0,
        providers: [],
        timer: null,
        inFlight: false,
        lastRefreshedAt: null,
        lastError: null
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) {
            node.className = className;
        }
        if (text !== undefined && text !== null) {
            node.textContent = text;
        }
        return node;
    }

    function cell(row, value, className) {
        const td = element("td", className, value === null || value === undefined ? "—" : value);
        row.append(td);
        return td;
    }

    function setNotice(id, message, success) {
        const notice = byId(id);
        if (!notice) {
            return;
        }
        notice.textContent = message || "";
        notice.classList.toggle("is-success", Boolean(success));
        notice.hidden = !message;
    }

    async function readResponse(response) {
        if (response.status === 204) {
            return null;
        }
        const text = await response.text();
        if (!text) {
            return null;
        }
        try {
            return JSON.parse(text);
        } catch {
            return { detail: text };
        }
    }

    async function request(url, options) {
        const response = await fetch(url, options);
        const body = await readResponse(response);
        if (!response.ok) {
            throw new Error(body && (body.detail || body.message) || `Request failed (${response.status}).`);
        }
        return body;
    }

    function jsonOptions(method, body) {
        return {
            method,
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(body)
        };
    }

    function humanize(value) {
        return String(value || "")
            .toLowerCase()
            .split("_")
            .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
            .join(" ");
    }

    function formatMoney(value, currency) {
        if (value === null || value === undefined || value === "") {
            return "—";
        }
        const amount = Number(value);
        if (!Number.isFinite(amount)) {
            return "—";
        }
        try {
            return new Intl.NumberFormat("en-IN", {
                style: "currency",
                currency: currency || "INR",
                maximumFractionDigits: 2
            }).format(amount);
        } catch {
            return `${currency || ""} ${amount.toLocaleString("en-IN", { maximumFractionDigits: 2 })}`.trim();
        }
    }

    function formatQuantity(value) {
        const quantity = Number(value);
        return Number.isFinite(quantity)
            ? new Intl.NumberFormat("en-IN", { maximumFractionDigits: 8 }).format(quantity)
            : "—";
    }

    function formatDate(value, withTime) {
        if (!value) {
            return "—";
        }
        // "YYYY-MM-DD" alone parses as UTC midnight, which shows the previous day
        // west of UTC; build date-only values in local time instead.
        const dateOnly = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(value));
        const date = dateOnly
            ? new Date(Number(dateOnly[1]), Number(dateOnly[2]) - 1, Number(dateOnly[3]))
            : new Date(value);
        if (Number.isNaN(date.getTime())) {
            return String(value);
        }
        const options = withTime
            ? { ...formatterOptions, hour: "numeric", minute: "2-digit" }
            : formatterOptions;
        return new Intl.DateTimeFormat("en-IN", options).format(date);
    }

    function fillSelect(select, items, placeholder, codeKey, nameKey) {
        select.replaceChildren(new Option(placeholder, ""));
        items.forEach((item) => select.add(new Option(item[nameKey], item[codeKey])));
    }

    async function loadPlatforms() {
        const platforms = await request(`${API}/platforms`);
        if (platforms.length) {
            return platforms;
        }
        return [
            { code: "ZERODHA", displayName: "Zerodha" },
            { code: "KOTAK_NEO", displayName: "Kotak Neo" },
            { code: "INDMONEY", displayName: "INDmoney" },
            { code: "OTHER", displayName: "Other" }
        ];
    }

    async function loadAccounts(platform) {
        const query = platform ? `?platform=${encodeURIComponent(platform)}` : "";
        return request(`${API}/accounts${query}`);
    }

    function populateBrokerFilter(platforms) {
        const select = byId("broker-filter");
        fillSelect(select, platforms, "All brokers", "code", "displayName");
    }

    function populateAccountFilter(accounts, selectedId) {
        const select = byId("account-filter");
        const previous = selectedId === undefined ? select.value : String(selectedId);
        fillSelect(select, accounts, "All accounts", "id", "accountName");
        if (accounts.some((account) => String(account.id) === previous)) {
            select.value = previous;
        }
    }

    function renderCurrencyTotals(target, totals, field) {
        const container = byId(target);
        container.replaceChildren();
        const populated = totals.filter((total) => total[field] !== null && total[field] !== undefined);
        if (!populated.length) {
            container.append(element("p", "summary-amount", "—"));
            return;
        }
        populated.forEach((total) => {
            const amount = element("p", "summary-amount currency-total",
                formatMoney(total[field], total.currencyCode));
            const code = element("span", "currency-code", total.currencyCode);
            amount.append(code);
            container.append(amount);
        });
    }

    function renderHoldings(holdings) {
        const tbody = byId("holdings-list");
        const empty = byId("holdings-empty");
        tbody.replaceChildren();
        empty.hidden = holdings.length > 0;
        if (!holdings.length) {
            tbody.append(element("tr", "", ""));
            const message = tbody.firstElementChild.appendChild(
                element("td", "table-message", "No holdings match these filters.")
            );
            message.colSpan = HOLDING_COLUMNS;
            return;
        }
        holdings.forEach((holding) => {
            const row = element("tr");
            row.classList.add("holding-position-row");
            row.dataset.holdingId = holding.id;
            row.addEventListener("mouseenter", () => showInlineTransactions(holding));
            row.addEventListener("mouseleave", scheduleInlineTransactionsClose);
            row.addEventListener("focusin", () => showInlineTransactions(holding));
            const asset = cell(row, "");
            asset.append(element("span", "asset-symbol", holding.symbol));
            asset.append(element("span", "asset-name", holding.assetName || ""));
            cell(row, `${humanize(holding.assetType)} · ${holding.exchange}`);
            const account = cell(row, "");
            account.append(element("span", "asset-symbol", holding.otherBrokerName || holding.platformName));
            account.append(element("span", "secondary-text", holding.accountName));
            const quantityCell = cell(row, "");
            quantityCell.append(element("span", "", formatQuantity(holding.quantity)));
            cell(row, formatMoney(holding.averagePrice, holding.currencyCode));
            renderCurrentPriceCell(row, holding);
            cell(row, formatMoney(effectiveInvestment(holding), holding.currencyCode));
            cell(row, formatMoney(holding.marketValue, holding.currencyCode));
            renderProfitLossCell(row, holding);
            renderPriceAsOfCell(row, holding);
            const actions = cell(row, "");
            actions.classList.add("holding-row-actions");
            const edit = element("button", "button button-secondary", "Edit");
            edit.type = "button";
            edit.addEventListener("click", () => openHoldingEditor(holding));
            const remove = element("button", "button button-quiet", "Remove");
            remove.type = "button";
            remove.addEventListener("click", async () => {
                if (!window.confirm(
                    `Remove ${holding.symbol} from ${holding.accountName}? The previous snapshot will remain in history.`
                )) {
                    return;
                }
                remove.disabled = true;
                try {
                    await request(`${API}/holdings/${holding.id}`, { method: "DELETE" });
                    await loadDashboard();
                    setNotice("dashboard-error", `${holding.symbol} was removed from the current holdings snapshot.`, true);
                } catch (error) {
                    remove.disabled = false;
                    setNotice("dashboard-error", error.message, false);
                }
            });
            const addTransaction = element(
                "button",
                "button button-secondary holding-add-transaction",
                "Transactions"
            );
            addTransaction.type = "button";
            addTransaction.setAttribute("aria-label", `Show transactions for ${holding.symbol}`);
            addTransaction.setAttribute("aria-expanded", "false");
            addTransaction.addEventListener("click", () => {
                if (stockTransactionState.inlineHoldingId === holding.id
                        && window.matchMedia("(hover: none)").matches) {
                    closeInlineTransactions();
                } else if (stockTransactionState.inlineHoldingId !== holding.id) {
                    showInlineTransactions(holding);
                }
            });
            actions.append(edit, remove, addTransaction);
            tbody.append(row);
        });
    }

    function toNumber(value) {
        if (value === null || value === undefined || value === "") {
            return null;
        }
        const number = Number(value);
        return Number.isFinite(number) ? number : null;
    }

    /** Recorded invested amount, else quantity × average purchase price (matches the server). */
    function effectiveInvestment(holding) {
        const invested = toNumber(holding.investedAmount);
        if (invested !== null) {
            return invested;
        }
        const quantity = toNumber(holding.quantity);
        const average = toNumber(holding.averagePrice);
        return quantity !== null && average !== null
            ? Math.round(quantity * average * 100) / 100
            : null;
    }

    function formatSignedMoney(value, currency) {
        const formatted = formatMoney(Math.abs(value), currency);
        if (value > 0) {
            return `+${formatted}`;
        }
        return value < 0 ? `−${formatted}` : formatted;
    }

    function formatPercent(value) {
        if (value === null) {
            return "";
        }
        const sign = value > 0 ? "+" : value < 0 ? "−" : "";
        return `${sign}${Math.abs(value).toFixed(2)}%`;
    }

    function pnlClass(value) {
        if (value > 0) {
            return "pnl-positive";
        }
        return value < 0 ? "pnl-negative" : "pnl-flat";
    }

    function formatTime(value) {
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) {
            return "—";
        }
        const sameDay = date.toDateString() === new Date().toDateString();
        return new Intl.DateTimeFormat("en-IN", sameDay
            ? { hour: "numeric", minute: "2-digit" }
            : { day: "numeric", month: "short", hour: "numeric", minute: "2-digit" }).format(date);
    }

    function renderCurrentPriceCell(row, holding) {
        const td = cell(row, "");
        td.append(element("span", "", formatMoney(holding.currentPrice, holding.currencyCode)));
        if (holding.priceStatus === "STALE") {
            td.append(element("span", "price-flag price-flag-stale", "Stale"));
        } else if (holding.priceStatus === "UNAVAILABLE") {
            td.append(element("span", "price-flag price-flag-error", "No live price"));
        }
        if (holding.priceMessage) {
            td.title = holding.priceMessage;
        }
    }

    function renderProfitLossCell(row, holding) {
        const pnl = toNumber(holding.profitLoss);
        if (pnl === null) {
            cell(row, "—");
            return;
        }
        const td = cell(row, "", `pnl-cell ${pnlClass(pnl)}`);
        td.append(element("span", "pnl-amount", formatSignedMoney(pnl, holding.currencyCode)));
        const percent = toNumber(holding.profitLossPercent);
        if (percent !== null) {
            td.append(element("span", "pnl-percent", formatPercent(percent)));
        }
    }

    /**
     * Live quotes show their provider's latency label ("Delayed", "End of day", or
     * "Real-time" only when the server says so) and the quote time; otherwise the snapshot date.
     */
    function renderPriceAsOfCell(row, holding) {
        const td = cell(row, "");
        if ((holding.priceStatus === "QUOTED" || holding.priceStatus === "STALE") && holding.priceAsOf) {
            td.append(element("span", "", formatTime(holding.priceAsOf)));
            const details = [holding.priceLatencyLabel || "Delayed", holding.priceSource]
                .filter(Boolean).join(" · ");
            td.append(element("span", "secondary-text", details));
            if (holding.marketOpen === false) {
                td.append(element("span", "secondary-text", "Market closed"));
            }
            return;
        }
        td.append(element("span", "", formatDate(holding.snapshotDate)));
        td.append(element("span", "secondary-text", "Snapshot value"));
    }

    async function showInlineTransactions(holding) {
        window.clearTimeout(stockTransactionState.dropdownCloseTimer);
        stockTransactionState.holding = holding;
        stockTransactionState.currencyCode = holding.currencyCode;
        const tbody = byId("holdings-list");
        const currentDetails = tbody.querySelector(".holding-transactions-dropdown");
        if (stockTransactionState.inlineHoldingId === holding.id && currentDetails) {
            return;
        }
        closeInlineTransactions();
        stockTransactionState.inlineHoldingId = holding.id;

        const positionRow = [...tbody.querySelectorAll(".holding-position-row")]
            .find((row) => row.dataset.holdingId === String(holding.id));
        if (!positionRow) {
            stockTransactionState.inlineHoldingId = null;
            return;
        }

        const detailsRow = element("tr", "holding-transactions-dropdown");
        const detailsCell = cell(detailsRow, "");
        detailsCell.colSpan = HOLDING_COLUMNS;
        const panel = element("section", "holding-transactions-panel");
        panel.setAttribute("aria-label", `${holding.symbol} transactions`);
        panel.addEventListener("mouseenter", () => {
            window.clearTimeout(stockTransactionState.dropdownCloseTimer);
        });
        panel.addEventListener("mouseleave", scheduleInlineTransactionsClose);

        const heading = element("div", "holding-transactions-heading");
        if (!holding.transactionQuantityMatched) {
            const addButton = element("button", "button button-primary", "Add transaction");
            addButton.type = "button";
            addButton.addEventListener("click", () =>
                showInlineTransactionForm(list, holding, null));
            heading.append(addButton);
        }
        const list = element("div", "holding-transactions-list");
        list.append(element("p", "table-message", "Loading transactions…"));
        if (heading.childElementCount > 0) {
            panel.append(heading);
        }
        panel.append(list);
        detailsCell.append(panel);
        positionRow.after(detailsRow);
        positionRow.classList.add("is-transactions-open");
        const toggle = positionRow.querySelector(".holding-add-transaction");
        if (toggle) {
            toggle.setAttribute("aria-expanded", "true");
        }

        try {
            const transactionSummary = await request(
                `${API}/holdings/${holding.id}/transactions`
            );
            if (stockTransactionState.inlineHoldingId !== holding.id
                    || !detailsRow.isConnected) {
                return;
            }
            renderInlineTransactions(list, transactionSummary, holding);
        } catch (error) {
            list.replaceChildren(element("p", "table-message", error.message));
        }
    }

    function renderInlineTransactions(container, summary, holding) {
        container.replaceChildren();
        if (!summary.quantityMatched) {
            container.append(element(
                "p",
                "transaction-reconciliation-warning is-warning",
                `Quantity mismatch: holding is ${formatQuantity(summary.holdingQuantity)}; net buys minus sells is ${formatQuantity(summary.netTransactionQuantity)}.`
            ));
        }
        if (!summary.transactions.length) {
            container.append(element("p", "table-message", "No transactions recorded for this stock yet."));
            return;
        }

        const tableWrap = element("div", "table-wrap");
        const table = element("table", "transaction-table investment-table stock-transactions-table");
        const head = document.createElement("thead");
        const headerRow = document.createElement("tr");
        ["Date", "Type", "Quantity", "Price / share", "Total", "Actions"]
            .forEach((label) => {
                const th = element("th", "", label);
                th.scope = "col";
                headerRow.append(th);
            });
        head.append(headerRow);
        const body = document.createElement("tbody");
        summary.transactions.forEach((transaction) => {
            const row = document.createElement("tr");
            cell(row, formatDate(transaction.transactionDate));
            const type = cell(row, transaction.type);
            type.classList.add(transaction.type === "BUY" ? "transaction-buy" : "transaction-sell");
            cell(row, formatQuantity(transaction.quantity));
            cell(row, formatMoney(transaction.pricePerShare, holding.currencyCode));
            cell(row, formatMoney(transaction.totalAmount, holding.currencyCode));
            const actions = cell(row, "");
            actions.classList.add("holding-row-actions");
            const edit = element("button", "button button-secondary", "Edit");
            edit.type = "button";
            edit.addEventListener("click", () =>
                showInlineTransactionForm(container, holding, transaction));
            const remove = element("button", "button button-quiet", "Remove");
            remove.type = "button";
            remove.addEventListener("click", async () => {
                if (!window.confirm(`Remove this ${holding.symbol} transaction?`)) {
                    return;
                }
                remove.disabled = true;
                try {
                    await request(`${API}/transactions/${transaction.id}`, { method: "DELETE" });
                    await refreshInlineTransactions(holding);
                } catch (error) {
                    remove.disabled = false;
                    setNotice("dashboard-error", error.message, false);
                }
            });
            actions.append(edit, remove);
            body.append(row);
        });
        table.append(head, body);
        tableWrap.append(table);
        container.append(tableWrap);
    }

    function showInlineTransactionForm(container, holding, transaction) {
        container.querySelector(".inline-stock-transaction-form")?.remove();
        stockTransactionState.holding = holding;
        stockTransactionState.editingId = transaction ? transaction.id : null;
        const form = element("form", "inline-stock-transaction-form");
        form.addEventListener("submit", saveInlineTransaction);

        const typeField = element("label", "form-field", "Type");
        const typeInput = document.createElement("select");
        typeInput.name = "type";
        typeInput.required = true;
        typeInput.add(new Option("Buy", "BUY"));
        typeInput.add(new Option("Sell", "SELL"));
        typeInput.value = transaction ? transaction.type : "BUY";
        typeField.append(typeInput);

        const dateField = element("label", "form-field", "Date");
        const dateInput = document.createElement("input");
        dateInput.name = "transactionDate";
        dateInput.type = "date";
        dateInput.required = true;
        const today = new Date();
        dateInput.value = transaction
            ? transaction.transactionDate
            : `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
        dateField.append(dateInput);

        const quantityField = element("label", "form-field", "Quantity");
        const quantityInput = document.createElement("input");
        quantityInput.name = "quantity";
        quantityInput.type = "number";
        quantityInput.min = "0.00000001";
        quantityInput.step = "0.00000001";
        quantityInput.required = true;
        quantityInput.value = transaction ? transaction.quantity : "";
        quantityField.append(quantityInput);

        const priceField = element("label", "form-field", "Price per share");
        const priceInput = document.createElement("input");
        priceInput.name = "pricePerShare";
        priceInput.type = "number";
        priceInput.min = "0";
        priceInput.step = "0.00000001";
        priceInput.required = true;
        priceInput.value = transaction ? transaction.pricePerShare : "";
        priceField.append(priceInput);

        const fields = element("div", "inline-stock-transaction-fields");
        fields.append(typeField, dateField, quantityField, priceField);
        const error = element("p", "inline-stock-transaction-error");
        error.hidden = true;
        const actions = element("div", "inline-stock-transaction-actions");
        const cancel = element("button", "button button-quiet", "Cancel");
        cancel.type = "button";
        cancel.addEventListener("click", () => form.remove());
        const submit = element(
            "button",
            "button button-primary",
            transaction ? "Save changes" : "Add transaction"
        );
        submit.type = "submit";
        actions.append(cancel, submit);
        form.append(fields, error, actions);
        container.append(form);
        form.scrollIntoView({ behavior: "smooth", block: "nearest" });
        (transaction ? quantityInput : typeInput).focus();
    }

    async function saveInlineTransaction(event) {
        event.preventDefault();
        const form = event.currentTarget;
        if (!form.reportValidity() || !stockTransactionState.holding) {
            return;
        }
        const holding = stockTransactionState.holding;
        const error = form.querySelector(".inline-stock-transaction-error");
        const submit = form.querySelector('button[type="submit"]');
        const fields = new FormData(form);
        const requestBody = {
            type: fields.get("type"),
            transactionDate: fields.get("transactionDate"),
            quantity: fields.get("quantity"),
            pricePerShare: fields.get("pricePerShare")
        };
        submit.disabled = true;
        error.hidden = true;
        try {
            if (stockTransactionState.editingId) {
                await request(
                    `${API}/transactions/${stockTransactionState.editingId}`,
                    jsonOptions("PUT", requestBody)
                );
            } else {
                await request(
                    `${API}/holdings/${holding.id}/transactions`,
                    jsonOptions("POST", requestBody)
                );
            }
            await refreshInlineTransactions(holding);
        } catch (exception) {
            error.textContent = exception.message;
            error.hidden = false;
            submit.disabled = false;
        }
    }

    async function refreshInlineTransactions(holding) {
        const dashboard = await loadDashboard();
        const refreshedHolding = dashboard && dashboard.holdings
            .find((item) => item.id === holding.id);
        if (refreshedHolding) {
            await showInlineTransactions(refreshedHolding);
        }
    }

    function scheduleInlineTransactionsClose() {
        window.clearTimeout(stockTransactionState.dropdownCloseTimer);
        stockTransactionState.dropdownCloseTimer = window.setTimeout(
            closeInlineTransactions,
            500
        );
    }

    function closeInlineTransactions() {
        window.clearTimeout(stockTransactionState.dropdownCloseTimer);
        stockTransactionState.dropdownCloseTimer = null;
        const tbody = byId("holdings-list");
        if (!tbody) {
            return;
        }
        tbody.querySelector(".holding-transactions-dropdown")?.remove();
        tbody.querySelector(".holding-position-row.is-transactions-open")
            ?.classList.remove("is-transactions-open");
        tbody.querySelectorAll(".holding-add-transaction")
            .forEach((button) => button.setAttribute("aria-expanded", "false"));
        stockTransactionState.inlineHoldingId = null;
    }

    function dashboardQuery() {
        const platformFilter = byId("broker-filter").value;
        const accountId = byId("account-filter").value;
        const query = new URLSearchParams();
        if (platformFilter) {
            query.set("platform", platformFilter);
        }
        if (accountId) {
            query.set("accountId", accountId);
        }
        return query;
    }

    function renderDashboard(dashboard) {
        accountState.dashboard = dashboard;
        const holdings = dashboard.holdings.filter(
            (holding) => holding.assetType === accountState.assetType
        );
        const accountIds = new Set(holdings.map((holding) => holding.accountId));
        byId("account-count").textContent = accountIds.size;
        byId("position-count").textContent = holdings.length;
        const totals = new Map();
        holdings.forEach((holding) => {
            const currency = holding.currencyCode || "INR";
            if (!totals.has(currency)) {
                totals.set(currency, { currencyCode: currency, investedAmount: null, marketValue: null });
            }
            const total = totals.get(currency);
            if (holding.investedAmount !== null && holding.investedAmount !== undefined) {
                total.investedAmount = (total.investedAmount || 0) + Number(holding.investedAmount);
            }
            if (holding.marketValue !== null && holding.marketValue !== undefined) {
                total.marketValue = (total.marketValue || 0) + Number(holding.marketValue);
            }
            // P&L totals only count positions with both a cost and a current value.
            const pnl = toNumber(holding.profitLoss);
            const cost = effectiveInvestment(holding);
            if (pnl !== null && cost !== null) {
                total.profitLoss = (total.profitLoss || 0) + pnl;
                total.pnlCost = (total.pnlCost || 0) + cost;
            }
        });
        const summaries = [...totals.values()].sort((left, right) =>
            left.currencyCode.localeCompare(right.currencyCode)
        );
        renderCurrencyTotals("invested-totals", summaries, "investedAmount");
        renderCurrencyTotals("market-totals", summaries, "marketValue");
        renderProfitLossTotals(summaries);
        byId("holdings-heading").textContent = assetTypeLabels[accountState.assetType];
        byId("holdings-empty").querySelector("h3").textContent =
            `No ${assetTypeLabels[accountState.assetType].toLowerCase()} to show yet`;
        renderHoldings(holdings);
    }

    function renderProfitLossTotals(summaries) {
        const container = byId("pnl-totals");
        container.replaceChildren();
        const populated = summaries.filter((total) => total.profitLoss !== undefined);
        if (!populated.length) {
            container.append(element("p", "summary-amount", "—"));
            return;
        }
        populated.forEach((total) => {
            const pnl = Math.round(total.profitLoss * 100) / 100;
            const amount = element("p", `summary-amount currency-total ${pnlClass(pnl)}`,
                formatSignedMoney(pnl, total.currencyCode));
            if (total.pnlCost > 0) {
                amount.append(element("span", "pnl-total-percent", formatPercent(pnl / total.pnlCost * 100)));
            }
            amount.append(element("span", "currency-code", total.currencyCode));
            container.append(amount);
        });
    }

    function renderSipPlans(plans) {
        accountState.sipPlans = plans;
        const rows = byId("sip-plan-rows");
        rows.replaceChildren();
        const activePlans = plans.filter((plan) => plan.status === "ACTIVE");
        const pausedPlans = plans.filter((plan) => plan.status === "PAUSED");
        byId("sip-running-count").textContent = String(activePlans.length);
        byId("sip-paused-count").textContent = String(pausedPlans.length);

        const monthlyTotals = new Map();
        activePlans.forEach((plan) => {
            const currency = plan.currencyCode || "INR";
            monthlyTotals.set(
                currency,
                (monthlyTotals.get(currency) || 0) + Number(plan.monthlyEquivalentAmount)
            );
        });
        const totalContainer = byId("sip-monthly-total");
        totalContainer.replaceChildren();
        if (!monthlyTotals.size) {
            totalContainer.append(element("strong", "sip-monthly-amount", "—"));
        } else {
            [...monthlyTotals.entries()].sort(([left], [right]) => left.localeCompare(right))
                .forEach(([currency, amount]) => {
                    totalContainer.append(element(
                        "strong",
                        "sip-monthly-amount",
                        formatMoney(amount, currency)
                    ));
                });
        }

        if (!plans.length) {
            const row = element("tr");
            cell(row, "No SIP plans yet. Add one to start tracking recurring investments.", "table-message")
                .colSpan = 8;
            rows.append(row);
            return;
        }
        plans.forEach((plan) => {
            const row = element("tr", "sip-plan-row");
            cell(row, plan.schemeName, "sip-scheme-name");
            cell(row, formatMoney(plan.amount, plan.currencyCode));
            cell(row, humanize(plan.frequency));
            cell(row, plan.status === "ACTIVE"
                ? formatMoney(plan.monthlyEquivalentAmount, plan.currencyCode)
                : "—");
            cell(row, plan.nextInstallmentDate ? formatDate(plan.nextInstallmentDate) : "—");
            const duration = plan.endDate
                ? `${formatDate(plan.startDate)} – ${formatDate(plan.endDate)}`
                : `From ${formatDate(plan.startDate)}`;
            cell(row, duration);
            const statusCell = cell(row, "");
            const status = element("span", `sip-status sip-status-${plan.status.toLowerCase()}`,
                plan.status === "ACTIVE" ? "Running"
                    : plan.status === "PAUSED" ? "Paused" : "Completed");
            statusCell.append(status);
            const actions = cell(row, "");
            actions.classList.add("sip-actions");
            const edit = element("button", "button button-secondary", "Edit");
            edit.type = "button";
            edit.addEventListener("click", () => editSipPlan(plan));
            actions.append(edit);
            if (plan.status !== "COMPLETED") {
                const toggle = element(
                    "button",
                    "button button-quiet",
                    plan.status === "ACTIVE" ? "Pause" : "Resume"
                );
                toggle.type = "button";
                toggle.addEventListener("click", () => changeSipStatus(plan));
                actions.append(toggle);
            }
            const remove = element("button", "button button-quiet", "Delete");
            remove.type = "button";
            remove.addEventListener("click", () => deleteSipPlan(plan, remove));
            actions.append(remove);
            rows.append(row);
        });
    }

    function resetSipForm() {
        byId("sip-form").reset();
        byId("sip-id").value = "";
        byId("sip-status").value = "ACTIVE";
        byId("sip-form").hidden = true;
        byId("sip-form-error").hidden = true;
        byId("sip-save-button").textContent = "Save SIP plan";
        byId("sip-add-button").hidden = false;
    }

    function editSipPlan(plan) {
        byId("sip-id").value = String(plan.id);
        byId("sip-scheme-name").value = plan.schemeName;
        byId("sip-amount").value = plan.amount;
        byId("sip-currency").value = plan.currencyCode;
        byId("sip-frequency").value = plan.frequency;
        byId("sip-start-date").value = plan.startDate;
        byId("sip-end-date").value = plan.endDate || "";
        byId("sip-status").value = plan.status === "COMPLETED" ? "PAUSED" : plan.status;
        byId("sip-save-button").textContent = "Update SIP plan";
        byId("sip-add-button").hidden = true;
        byId("sip-form-error").hidden = true;
        byId("sip-form").hidden = false;
        byId("sip-scheme-name").focus();
    }

    async function loadSipPlans() {
        try {
            renderSipPlans(await request(`${API}/sip-plans`));
            setNotice("sip-load-error", "", false);
        } catch (error) {
            const rows = byId("sip-plan-rows");
            rows.replaceChildren();
            const row = element("tr");
            cell(row, "SIP plans could not be loaded.", "table-message").colSpan = 8;
            rows.append(row);
            setNotice("sip-load-error", error.message, false);
        }
    }

    async function saveSipPlan(event) {
        event.preventDefault();
        const form = byId("sip-form");
        if (!form.reportValidity()) {
            return;
        }
        const id = byId("sip-id").value;
        const save = byId("sip-save-button");
        save.disabled = true;
        byId("sip-form-error").hidden = true;
        const body = {
            schemeName: byId("sip-scheme-name").value.trim(),
            amount: byId("sip-amount").value,
            currencyCode: byId("sip-currency").value,
            frequency: byId("sip-frequency").value,
            startDate: byId("sip-start-date").value,
            endDate: byId("sip-end-date").value || null,
            status: byId("sip-status").value
        };
        try {
            await request(
                id ? `${API}/sip-plans/${encodeURIComponent(id)}` : `${API}/sip-plans`,
                jsonOptions(id ? "PUT" : "POST", body)
            );
            resetSipForm();
            await loadSipPlans();
        } catch (error) {
            byId("sip-form-error").textContent = error.message;
            byId("sip-form-error").hidden = false;
        } finally {
            save.disabled = false;
        }
    }

    async function changeSipStatus(plan) {
        try {
            await request(
                `${API}/sip-plans/${encodeURIComponent(plan.id)}`,
                jsonOptions("PUT", {
                    schemeName: plan.schemeName,
                    amount: plan.amount,
                    currencyCode: plan.currencyCode,
                    frequency: plan.frequency,
                    startDate: plan.startDate,
                    endDate: plan.endDate,
                    status: plan.status === "ACTIVE" ? "PAUSED" : "ACTIVE"
                })
            );
            await loadSipPlans();
        } catch (error) {
            setNotice("sip-load-error", error.message, false);
        }
    }

    async function deleteSipPlan(plan, button) {
        if (!window.confirm(`Delete the SIP plan for "${plan.schemeName}"?`)) {
            return;
        }
        button.disabled = true;
        try {
            await request(`${API}/sip-plans/${encodeURIComponent(plan.id)}`, { method: "DELETE" });
            await loadSipPlans();
        } catch (error) {
            button.disabled = false;
            setNotice("sip-load-error", error.message, false);
        }
    }

    function initializeSipManagement() {
        byId("sip-add-button").addEventListener("click", () => {
            byId("sip-form").reset();
            byId("sip-id").value = "";
            byId("sip-status").value = "ACTIVE";
            byId("sip-save-button").textContent = "Save SIP plan";
            byId("sip-form").hidden = false;
            byId("sip-add-button").hidden = true;
            byId("sip-form-error").hidden = true;
            byId("sip-scheme-name").focus();
        });
        byId("sip-cancel-button").addEventListener("click", resetSipForm);
        byId("sip-form").addEventListener("submit", saveSipPlan);
        void loadSipPlans();
    }

    function readAutoRefreshPreference() {
        try {
            return window.localStorage.getItem("pfh.priceAutoRefresh") !== "off";
        } catch {
            return true;
        }
    }

    function saveAutoRefreshPreference(enabled) {
        try {
            window.localStorage.setItem("pfh.priceAutoRefresh", enabled ? "on" : "off");
        } catch {
            // Storage can be unavailable (private mode); the toggle still works for this visit.
        }
    }

    async function loadMarketDataStatus() {
        try {
            const status = await request(`${API}/market-data/status`);
            priceState.enabled = Boolean(status.enabled);
            priceState.autoRefreshSeconds = Number(status.autoRefreshSeconds) || 0;
            priceState.providers = status.providers || [];
        } catch {
            priceState.enabled = false;
            priceState.autoRefreshSeconds = 0;
            priceState.providers = [];
        }
    }

    function notePriceRefresh(error) {
        priceState.lastRefreshedAt = new Date();
        priceState.lastError = error ? error.message : null;
        renderPriceStatus();
    }

    /** One-line summary of where prices came from. Never claims real-time unless the server does. */
    function renderPriceStatus() {
        const target = byId("price-status");
        if (!target) {
            return;
        }
        target.classList.remove("is-warning");
        if (!priceState.enabled) {
            target.textContent = "Live prices are off. Values are from your latest holdings snapshot.";
            return;
        }
        const holdings = (accountState.dashboard ? accountState.dashboard.holdings : [])
            .filter((holding) => LISTED_STOCK_TYPES.has(holding.assetType));
        if (priceState.lastError) {
            target.textContent = `Live prices could not be loaded (${priceState.lastError}). Showing snapshot values.`;
            target.classList.add("is-warning");
            return;
        }
        if (!holdings.length) {
            target.textContent = "No listed stocks to price. Mutual funds, crypto and bonds use the values you enter.";
            return;
        }
        const priced = holdings.filter((holding) =>
            holding.priceStatus === "QUOTED" || holding.priceStatus === "STALE");
        const sources = [...new Set(priced.map((holding) =>
            `${holding.priceLatencyLabel || "Delayed"} quotes from ${holding.priceSource}`))];
        const parts = [];
        parts.push(sources.length ? sources.join(", ") : "No live quotes yet");
        if (priceState.lastRefreshedAt) {
            parts.push(`checked ${formatTime(priceState.lastRefreshedAt)}`);
        }
        const stale = holdings.filter((holding) => holding.priceStatus === "STALE").length;
        const unavailable = holdings.filter((holding) => holding.priceStatus === "UNAVAILABLE").length;
        if (stale) {
            parts.push(`${stale} showing last known price`);
        }
        if (unavailable) {
            parts.push(`${unavailable} without a live price (snapshot value shown)`);
        }
        target.textContent = parts.join(" · ");
        target.classList.toggle("is-warning", Boolean(stale || unavailable));
    }

    async function loadDashboard() {
        const query = dashboardQuery();
        const suffix = query.size ? `?${query}` : "";
        try {
            let dashboard;
            if (priceState.enabled) {
                try {
                    dashboard = await request(
                        `${API}/holdings/refresh-market-values${suffix}`,
                        { method: "POST" }
                    );
                    priceState.lastError = null;
                    priceState.lastRefreshedAt = new Date();
                } catch (priceError) {
                    // Prices are optional: fall back to snapshot values rather than an empty table.
                    priceState.lastError = priceError.message;
                    dashboard = await request(`${API}/holdings${suffix}`);
                }
            } else {
                dashboard = await request(`${API}/holdings${suffix}`);
            }
            renderDashboard(dashboard);
            renderPriceStatus();
            setNotice("dashboard-error", "", false);
            return dashboard;
        } catch (error) {
            setNotice("dashboard-error", error.message, false);
            byId("holdings-list").replaceChildren();
            const row = element("tr");
            cell(row, "Holdings could not be loaded.", "table-message").colSpan = HOLDING_COLUMNS;
            byId("holdings-list").append(row);
            return null;
        }
    }

    async function refreshMarketValues(options) {
        const silent = Boolean(options && options.silent);
        if (priceState.inFlight) {
            return;
        }
        priceState.inFlight = true;
        const button = byId("refresh-market-values");
        button.disabled = true;
        button.classList.add("is-refreshing");
        button.setAttribute("aria-busy", "true");
        try {
            const query = dashboardQuery();
            const dashboard = await request(
                `${API}/holdings/refresh-market-values${query.size ? `?${query}` : ""}`,
                { method: "POST" }
            );
            renderDashboard(dashboard);
            notePriceRefresh(null);
            if (!silent) {
                setNotice("dashboard-error", "Prices checked. Quotes are reused for up to a minute.", true);
            }
        } catch (error) {
            notePriceRefresh(error);
            if (!silent) {
                setNotice("dashboard-error", error.message, false);
            }
        } finally {
            priceState.inFlight = false;
            button.disabled = false;
            button.classList.remove("is-refreshing");
            button.removeAttribute("aria-busy");
        }
    }

    function autoRefreshTick() {
        const dialog = byId("holding-editor-dialog");
        // Skip while the tab is hidden or the user is working in a row, so nothing is re-rendered under them.
        if (document.hidden || priceState.inFlight
                || stockTransactionState.inlineHoldingId !== null
                || (dialog && dialog.open)) {
            return;
        }
        void refreshMarketValues({ silent: true });
    }

    function scheduleAutoRefresh() {
        window.clearInterval(priceState.timer);
        priceState.timer = null;
        const checkbox = byId("price-auto-refresh");
        const label = byId("price-auto-refresh-label");
        if (!priceState.enabled || priceState.autoRefreshSeconds <= 0) {
            checkbox.checked = false;
            checkbox.disabled = true;
            label.textContent = "Auto-refresh off";
            return;
        }
        checkbox.disabled = false;
        label.textContent = `Auto-refresh every ${priceState.autoRefreshSeconds}s`;
        if (checkbox.checked) {
            priceState.timer = window.setInterval(autoRefreshTick, priceState.autoRefreshSeconds * 1000);
        }
    }

    function initializePriceRefresh() {
        const checkbox = byId("price-auto-refresh");
        checkbox.checked = readAutoRefreshPreference();
        checkbox.addEventListener("change", () => {
            saveAutoRefreshPreference(checkbox.checked);
            scheduleAutoRefresh();
        });
        document.addEventListener("visibilitychange", () => {
            if (document.hidden || !checkbox.checked || !priceState.enabled
                    || priceState.autoRefreshSeconds <= 0) {
                return;
            }
            const age = priceState.lastRefreshedAt ? Date.now() - priceState.lastRefreshedAt.getTime() : Infinity;
            if (age >= priceState.autoRefreshSeconds * 1000) {
                autoRefreshTick();
            }
        });
        scheduleAutoRefresh();
    }

    async function initializeDashboard() {
        initializeSipManagement();
        try {
            const [platforms, accounts] = await Promise.all([
                loadPlatforms(),
                loadAccounts(),
                loadMarketDataStatus()
            ]);
            accountState.accounts = accounts;
            populateBrokerFilter(platforms);
            populateAccountFilter(accounts);
            populateManualAccountSelect(accounts);
            byId("refresh-market-values").addEventListener(
                "click", () => refreshMarketValues({ silent: false }));
            initializePriceRefresh();
            byId("investment-asset-tabs").addEventListener("click", (event) => {
                const button = event.target.closest("[data-asset-type]");
                if (!button) {
                    return;
                }
                accountState.assetType = button.dataset.assetType;
                byId("investment-asset-tabs").querySelectorAll("[data-asset-type]")
                    .forEach((tab) => {
                        const active = tab === button;
                        tab.classList.toggle("is-active", active);
                        tab.setAttribute("aria-pressed", String(active));
                    });
                if (accountState.dashboard) {
                    renderDashboard(accountState.dashboard);
                }
            });
            byId("add-holding-button").addEventListener("click", () => openHoldingEditor());
            byId("add-another-holding").addEventListener("click", () => addHoldingEditorRow());
            byId("holding-editor-form").addEventListener("submit", saveHoldingEditor);
            byId("holding-editor-cancel").addEventListener("click", closeHoldingEditor);
            byId("holding-editor-close").addEventListener("click", closeHoldingEditor);
            byId("broker-filter").addEventListener("change", async (event) => {
                const selectedPlatform = event.currentTarget.value;
                try {
                    populateAccountFilter(await loadAccounts(selectedPlatform));
                    await loadDashboard();
                } catch (error) {
                    setNotice("dashboard-error", error.message, false);
                }
            });
            byId("account-filter").addEventListener("change", loadDashboard);
            await loadDashboard();
        } catch (error) {
            setNotice("dashboard-error", error.message, false);
        }
    }

    function populateManualAccountSelect(accounts) {
        const select = byId("manual-account");
        fillSelect(
            select,
            accounts.map((account) => ({
                id: account.id,
                accountName: `${account.accountName} · ${account.otherBrokerName || account.platformName}`
            })),
            accounts.length ? "Choose an account" : "No active accounts",
            "id",
            "accountName"
        );
        byId("add-holding-button").disabled = accounts.length === 0;
    }

    function addEditorField(container, labelText, name, value, options) {
        const field = element("label", "holding-editor-field");
        field.append(element("span", "", labelText));
        let control;
        if (options.choices) {
            control = element("select");
            control.name = name;
            control.required = options.required;
            options.choices.forEach(([choiceLabel, choiceValue]) => {
                control.add(new Option(choiceLabel, choiceValue));
            });
            if (value) {
                control.value = value;
            }
        } else {
            control = element("input");
            control.name = name;
            control.type = options.type || "text";
            control.required = options.required;
            if (options.type === "number") {
                control.min = options.min || "0";
                control.step = options.step || "any";
                control.inputMode = "decimal";
            }
            if (options.placeholder) {
                control.placeholder = options.placeholder;
            }
            if (value !== null && value !== undefined) {
                control.value = value;
            }
        }
        field.append(control);
        container.append(field);
        return control;
    }

    function addHoldingEditorRow(holding) {
        const rows = byId("holding-editor-rows");
        const row = element("fieldset", "holding-editor-row");
        row.append(element("legend", "", holding ? "Investment details" : `Holding ${rows.children.length + 1}`));
        const fields = element("div", "holding-editor-fields");
        const initialAssetType = holding && holding.assetType
            || (accountState.assetType !== "BOND" ? accountState.assetType : "INDIAN_STOCK");
        const assetType = addEditorField(fields, "Asset class", "assetType", initialAssetType, {
            required: true,
            choices: [
                ["Indian stock", "INDIAN_STOCK"],
                ["Mutual fund", "MUTUAL_FUND"],
                ["US stock", "US_STOCK"],
                ["Crypto", "CRYPTO"],
                ["Bond", "BOND"]
            ]
        });
        addEditorField(fields, "Symbol", "symbol", holding && holding.symbol, {
            required: true,
            placeholder: "e.g. INFY, fund name, BTC"
        });
        addEditorField(fields, "Investment name", "assetName", holding && holding.assetName, {
            placeholder: "Optional"
        });
        const exchange = addEditorField(fields, "Exchange / type", "exchange", holding && holding.exchange, {
            required: true,
            placeholder: "Set by asset class"
        });
        const market = addEditorField(fields, "Market / currency", "market", holding && holding.market, {
            required: true,
            choices: [["India · INR", "INDIA"], ["US · USD", "US"]]
        });
        const applyAssetDefaults = () => {
            const defaults = {
                INDIAN_STOCK: ["INDIA", "NSE"],
                MUTUAL_FUND: ["INDIA", "MUTUAL_FUND"],
                US_STOCK: ["US", "NASDAQ"],
                CRYPTO: ["US", "CRYPTO"],
                BOND: [market.value || "INDIA", "BOND"]
            };
            const [defaultMarket, defaultExchange] = defaults[assetType.value];
            market.value = defaultMarket;
            exchange.value = defaultExchange;
            exchange.readOnly = assetType.value !== "INDIAN_STOCK" && assetType.value !== "US_STOCK";
        };
        assetType.addEventListener("change", () => applyAssetDefaults());
        if (holding) {
            exchange.readOnly = assetType.value !== "INDIAN_STOCK" && assetType.value !== "US_STOCK";
        } else {
            applyAssetDefaults();
        }
        addEditorField(fields, "Quantity", "quantity", holding && holding.quantity, {
            required: true,
            type: "number",
            min: "0.00000001",
            step: "any"
        });
        addEditorField(fields, "Average price", "averagePrice", holding && holding.averagePrice, {
            type: "number",
            min: "0",
            step: "any"
        });
        addEditorField(fields, "Invested amount", "investedAmount", holding && holding.investedAmount, {
            type: "number",
            min: "0",
            step: "0.01"
        });
        addEditorField(fields, "Market value", "marketValue", holding && holding.marketValue, {
            type: "number",
            min: "0",
            step: "0.01"
        });
        row.append(fields);
        if (!holdingEditorState.holdingId) {
            const remove = element("button", "button button-quiet holding-row-remove", "Remove this row");
            remove.type = "button";
            remove.addEventListener("click", () => {
                row.remove();
                [...rows.children].forEach((item, index) => {
                    item.querySelector("legend").textContent = `Stock ${index + 1}`;
                });
            });
            row.append(remove);
        }
        rows.append(row);
    }

    function openHoldingEditor(holding) {
        const dialog = byId("holding-editor-dialog");
        if (!accountState.accounts.length) {
            setNotice("dashboard-error", "Create an investment account before adding stocks.", false);
            return;
        }
        holdingEditorState.holdingId = holding ? holding.id : null;
        byId("holding-editor-title").textContent = holding ? `Edit ${holding.symbol}` : "Add stock holdings";
        byId("holding-editor-submit").textContent = holding ? "Save changes" : "Save snapshot";
        byId("manual-account-field").hidden = Boolean(holding);
        byId("add-another-holding").hidden = Boolean(holding);
        byId("holding-editor-rows").replaceChildren();
        addHoldingEditorRow(holding);
        byId("holding-editor-error").hidden = true;
        if (holding) {
            byId("manual-account").value = String(holding.accountId);
        } else if (byId("account-filter").value) {
            byId("manual-account").value = byId("account-filter").value;
        }
        if (!dialog.open) {
            dialog.showModal();
        }
    }

    function closeHoldingEditor() {
        byId("holding-editor-dialog").close();
    }

    function holdingRequestFromRow(row) {
        const value = (name) => row.querySelector(`[name="${name}"]`).value.trim();
        const decimal = (name) => {
            const raw = value(name);
            return raw === "" ? null : raw;
        };
        return {
            assetType: value("assetType"),
            symbol: value("symbol"),
            assetName: value("assetName") || null,
            exchange: value("exchange"),
            market: value("market"),
            quantity: decimal("quantity"),
            averagePrice: decimal("averagePrice"),
            investedAmount: decimal("investedAmount"),
            marketValue: decimal("marketValue")
        };
    }

    async function saveHoldingEditor(event) {
        event.preventDefault();
        const form = event.currentTarget;
        if (!form.reportValidity()) {
            return;
        }
        const submit = byId("holding-editor-submit");
        submit.disabled = true;
        byId("holding-editor-error").hidden = true;
        const rows = [...byId("holding-editor-rows").querySelectorAll(".holding-editor-row")]
            .map(holdingRequestFromRow);
        try {
            if (holdingEditorState.holdingId) {
                await request(
                    `${API}/holdings/${holdingEditorState.holdingId}`,
                    jsonOptions("PUT", rows[0])
                );
            } else {
                await request(
                    `${API}/accounts/${byId("manual-account").value}/holdings`,
                    jsonOptions("POST", { holdings: rows })
                );
            }
            closeHoldingEditor();
            await loadDashboard();
            setNotice(
                "dashboard-error",
                holdingEditorState.holdingId
                    ? "Holding updated. The previous snapshot remains in history."
                    : `${rows.length} stock ${rows.length === 1 ? "holding was" : "holdings were"} added.`,
                true
            );
        } catch (error) {
            setNotice("holding-editor-error", error.message, false);
        } finally {
            submit.disabled = false;
        }
    }

    async function initializeUpload() {
        const accountSelect = byId("upload-account");
        try {
            const accounts = await loadAccounts();
            fillSelect(
                accountSelect,
                accounts.map((account) => ({
                    id: account.id,
                    accountName: `${account.accountName} · ${account.otherBrokerName || account.platformName}`
                })),
                accounts.length ? "Choose an account" : "No active accounts",
                "id",
                "accountName"
            );
            if (!accounts.length) {
                byId("upload-no-accounts").hidden = false;
                accountSelect.disabled = true;
                byId("snapshot-date").disabled = true;
                byId("holdings-file").disabled = true;
                byId("upload-submit").disabled = true;
            }
        } catch (error) {
            accountSelect.replaceChildren(new Option("Accounts could not be loaded", ""));
            setNotice("upload-message", error.message, false);
        }
        byId("holdings-upload-form").addEventListener("submit", async (event) => {
            event.preventDefault();
            if (!event.currentTarget.reportValidity()) {
                return;
            }
            const submit = byId("upload-submit");
            const data = new FormData();
            data.set("accountId", accountSelect.value);
            const date = byId("snapshot-date").value;
            if (date) {
                data.set("snapshotDate", date);
            }
            data.set("file", byId("holdings-file").files[0]);
            submit.disabled = true;
            submit.textContent = "Uploading…";
            setNotice("upload-message", "", false);
            try {
                const response = await request(`${API}/imports/preview`, {
                    method: "POST",
                    body: data
                });
                window.location.assign(`/investments/imports/${response.importId}/preview`);
            } catch (error) {
                setNotice("upload-message", error.message, false);
            } finally {
                submit.disabled = false;
                submit.textContent = "Upload and preview";
            }
        });
    }

    function addImportSummaryItem(grid, label, value) {
        const item = element("div", "import-summary-item");
        item.append(element("span", "", label));
        item.append(element("strong", "", value));
        grid.append(item);
    }

    function renderPreview(preview, importId, rowInputs) {
        const summary = byId("import-summary");
        summary.replaceChildren();
        const heading = element("div", "investment-panel-heading");
        const title = element("div");
        title.append(element("p", "eyebrow", `${preview.brokerName} · ${preview.accountName}`));
        title.append(element("h2", "", preview.fileName));
        heading.append(title);
        summary.append(heading);
        const grid = element("div", "import-summary-grid");
        addImportSummaryItem(grid, "Statement date", formatDate(preview.snapshotDate));
        addImportSummaryItem(grid, "Header detected on row", preview.headerRowNumber);
        addImportSummaryItem(grid, "Rows parsed", preview.totalRows);
        addImportSummaryItem(grid, "Valid / needs review", `${preview.validRows} / ${preview.errorRows}`);
        summary.append(grid);

        const tbody = byId("preview-rows");
        tbody.replaceChildren();
        preview.rows.forEach((item) => {
            const row = element("tr");
            cell(row, item.sourceRowNumber);
            const asset = cell(row, "");
            asset.append(element("span", "asset-symbol", item.symbol || "Unknown symbol"));
            asset.append(element("span", "asset-name", item.assetName || ""));
            cell(row, [humanize(item.market), item.exchange].filter(Boolean).join(" · ") || "—");
            cell(row, item.quantity);
            cell(row, formatMoney(item.averagePrice, item.currencyCode));
            cell(row, formatMoney(item.investedAmount, item.currencyCode));
            cell(row, formatMoney(item.marketValue, item.currencyCode));
            const statusCell = cell(row, "");
            statusCell.append(element(
                "span",
                `row-validity${item.valid ? "" : " row-invalid"}`,
                item.valid ? "Valid" : "Needs review"
            ));
            (item.errors || []).forEach((message) => {
                const error = element("span", "row-errors", message);
                statusCell.append(error);
            });
            const actions = element("div", "preview-row-actions");
            const edit = element("button", "button button-secondary", "Edit");
            edit.type = "button";
            edit.disabled = preview.status !== "PREVIEW";
            edit.addEventListener("click", () => renderEditablePreviewRow(
                item, row, preview, importId, rowInputs));
            actions.append(edit);
            statusCell.append(actions);
            row.classList.toggle("investment-row-invalid", !item.valid);
            tbody.append(row);
        });
        const confirm = byId("confirm-import");
        confirm.disabled = preview.status !== "PREVIEW" || preview.validRows === 0;
        confirm.textContent = preview.status === "CONFIRMED" ? "Already imported" : "Add valid holdings";
    }

    function renderEditablePreviewRow(item, row, preview, importId, rowInputs) {
        row.replaceChildren();
        cell(row, item.sourceRowNumber);

        const assetCell = cell(row, "");
        const symbolInput = createPreviewInput("symbol", item.symbol, "Stock symbol", "text");
        const nameInput = createPreviewInput("assetName", item.assetName, "Stock name", "text");
        assetCell.append(symbolInput, nameInput);
        rowInputs.set(item.sourceRowNumber, { symbolInput, nameInput });

        const marketCell = cell(row, "");
        const marketSelect = createPreviewSelect("market", "Market", [
            ["India", "INDIA"],
            ["US", "US"]
        ], item.market);
        const exchangeSelect = createPreviewSelect("exchange", "Exchange", [
            ["NSE", "NSE"],
            ["BSE", "BSE"],
            ["NASDAQ", "NASDAQ"],
            ["NYSE", "NYSE"]
        ], item.exchange);
        marketCell.append(marketSelect, exchangeSelect);
        rowInputs.get(item.sourceRowNumber).marketSelect = marketSelect;
        rowInputs.get(item.sourceRowNumber).exchangeSelect = exchangeSelect;

        const quantityInput = createPreviewInput("quantity", item.quantity, "Quantity", "number");
        const averagePriceInput = createPreviewInput("averagePrice", item.averagePrice, "Average price", "number");
        const investedInput = createPreviewInput("investedAmount", item.investedAmount, "Invested amount", "number");
        const marketValueInput = createPreviewInput("marketValue", item.marketValue, "Market value", "number");
        cell(row, "").append(quantityInput);
        cell(row, "").append(averagePriceInput);
        cell(row, "").append(investedInput);
        cell(row, "").append(marketValueInput);
        Object.assign(rowInputs.get(item.sourceRowNumber), {
            quantityInput,
            averagePriceInput,
            investedInput,
            marketValueInput
        });

        const statusCell = cell(row, "");
        (item.errors || []).forEach((message) => {
            statusCell.append(element("span", "row-errors", message));
        });
        const actions = element("div", "preview-row-actions");
        const save = element("button", "button button-primary", "Save row");
        save.type = "button";
        save.addEventListener("click", async () => {
            const fields = rowInputs.get(item.sourceRowNumber);
            const symbol = fields.symbolInput.value.trim();
            const exchange = fields.exchangeSelect.value;
            const market = fields.marketSelect.value;
            const quantity = fields.quantityInput.value.trim();
            if (!symbol || !exchange || !market || !quantity || Number(quantity) <= 0) {
                setNotice("preview-message", "Enter a symbol, matching market and exchange, and a quantity greater than zero.", false);
                return;
            }
            save.disabled = true;
            save.textContent = "Saving…";
            setNotice("preview-message", "", false);
            const optionalNumber = (input) => input.value.trim() === "" ? null : input.value.trim();
            try {
                const updated = await request(
                    `${API}/imports/${importId}/rows/${item.id}`,
                    jsonOptions("PUT", {
                        symbol,
                        assetName: fields.nameInput.value.trim() || null,
                        exchange,
                        market,
                        quantity,
                        averagePrice: optionalNumber(fields.averagePriceInput),
                        investedAmount: optionalNumber(fields.investedInput),
                        marketValue: optionalNumber(fields.marketValueInput)
                    })
                );
                renderPreview(updated, importId, rowInputs);
                setNotice(
                    "preview-message",
                    updated.rows.find((candidate) =>
                        candidate.sourceRowNumber === item.sourceRowNumber)?.valid
                        ? "Row corrected and now valid. It will be included when you add valid holdings."
                        : "Row saved, but it still needs review. Check the updated validation message.",
                    updated.rows.find((candidate) =>
                        candidate.sourceRowNumber === item.sourceRowNumber)?.valid
                );
            } catch (error) {
                save.disabled = false;
                save.textContent = "Save row";
                setNotice("preview-message", error.message, false);
            }
        });
        const cancel = element("button", "button button-quiet", "Cancel");
        cancel.type = "button";
        cancel.addEventListener("click", () => renderPreview(preview, importId, rowInputs));
        actions.append(save, cancel);
        statusCell.append(actions);
        row.classList.add("investment-row-invalid");
    }

    function createPreviewInput(name, value, label, type) {
        const input = element("input", "preview-cell-input");
        input.name = name;
        input.type = type;
        input.setAttribute("aria-label", label);
        if (type === "number") {
            input.min = name === "quantity" ? "0.00000001" : "0";
            input.step = name === "investedAmount" || name === "marketValue" ? "0.01" : "any";
            input.inputMode = "decimal";
        }
        if (name === "symbol" || name === "quantity") {
            input.required = true;
        }
        if (value !== null && value !== undefined) {
            input.value = value;
        }
        return input;
    }

    function createPreviewSelect(name, label, options, value) {
        const select = element("select", "preview-cell-input");
        select.name = name;
        select.setAttribute("aria-label", label);
        select.required = true;
        select.add(new Option(`Choose ${label.toLowerCase()}`, ""));
        options.forEach(([text, optionValue]) => {
            select.add(new Option(text, optionValue));
        });
        if (value) {
            select.value = value;
        }
        return select;
    }

    async function initializePreview() {
        const match = window.location.pathname.match(/\/investments\/imports\/(\d+)\/preview\/?$/);
        if (!match) {
            setNotice("preview-message", "Import identifier is missing from this page URL.", false);
            return;
        }
        const importId = match[1];
        let preview;
        const rowInputs = new Map();
        try {
            preview = await request(`${API}/imports/${importId}`);
            renderPreview(preview, importId, rowInputs);
        } catch (error) {
            setNotice("preview-message", error.message, false);
            byId("preview-rows").replaceChildren();
            const row = element("tr");
            cell(row, "The preview could not be loaded.", "table-message").colSpan = 8;
            byId("preview-rows").append(row);
            return;
        }
        byId("confirm-import").addEventListener("click", async (event) => {
            const button = event.currentTarget;
            button.disabled = true;
            button.textContent = "Saving snapshot…";
            try {
                const result = await request(`${API}/imports/${importId}/confirm`, { method: "POST" });
                setNotice(
                    "preview-message",
                    `${result.importedPositions} holdings added. ${result.skippedRows} rows still needing review were skipped. Opening your holdings…`,
                    true
                );
                window.setTimeout(() => window.location.assign("/investments"), 1200);
            } catch (error) {
                button.disabled = false;
                button.textContent = "Add valid holdings";
                setNotice("preview-message", error.message, false);
            }
        });
    }

    async function initializeBrokers() {
        try {
            const [platforms, accounts] = await Promise.all([loadPlatforms(), loadAccounts()]);
            const list = byId("broker-list");
            list.replaceChildren();
            platforms.forEach((platform) => {
                const count = accounts.filter((account) => account.platformCode === platform.code).length;
                const card = element("article", "panel broker-card");
                card.append(element("span", "broker-code", humanize(platform.code)));
                card.append(element("h2", "", platform.displayName));
                card.append(element(
                    "p",
                    "",
                    platform.code === "OTHER"
                        ? "Add a custom brokerage name when creating an account."
                        : "Import holdings statements for accounts on this broker."
                ));
                const footer = element("div", "broker-card-footer");
                footer.append(element("span", "secondary-text", `${count} active ${count === 1 ? "account" : "accounts"}`));
                const link = element("a", "text-link", "Manage accounts");
                link.href = "/investments/accounts";
                footer.append(link);
                card.append(footer);
                list.append(card);
            });
        } catch (error) {
            setNotice("brokers-error", error.message, false);
            byId("broker-list").replaceChildren(element("p", "investment-loading", "Supported brokers could not be loaded."));
        }
    }

    function updateOtherBrokerField() {
        const isOther = byId("account-platform").value === "OTHER";
        byId("other-broker-field").hidden = !isOther;
        byId("other-broker-name").required = isOther;
        if (!isOther) {
            byId("other-broker-name").value = "";
        }
    }

    function resetAccountForm() {
        accountState.editingId = null;
        byId("account-form").reset();
        byId("account-form-title").textContent = "Add an account";
        byId("account-submit").textContent = "Add account";
        byId("account-cancel").hidden = true;
        updateOtherBrokerField();
    }

    function renderAccounts(accounts) {
        accountState.accounts = accounts;
        const list = byId("account-list");
        list.replaceChildren();
        if (!accounts.length) {
            list.append(element("p", "investment-loading", "No active accounts yet. Add one to start importing holdings."));
            return;
        }
        accounts.forEach((account) => {
            const row = element("article", "account-row");
            const details = element("div");
            details.append(element("h3", "", account.accountName));
            details.append(element(
                "p",
                "",
                `${account.otherBrokerName || account.platformName} · ${humanize(account.platformCode)}`
            ));
            row.append(details);
            const actions = element("div", "account-row-actions");
            const edit = element("button", "button button-secondary", "Edit");
            edit.type = "button";
            edit.addEventListener("click", () => {
                accountState.editingId = account.id;
                byId("account-form-title").textContent = "Edit account";
                byId("account-submit").textContent = "Save changes";
                byId("account-cancel").hidden = false;
                byId("account-platform").value = account.platformCode;
                byId("account-name").value = account.accountName;
                byId("other-broker-name").value = account.otherBrokerName || "";
                updateOtherBrokerField();
                byId("account-name").focus();
                byId("account-form").scrollIntoView({ behavior: "smooth", block: "center" });
            });
            const deactivate = element("button", "button button-quiet", "Deactivate");
            deactivate.type = "button";
            deactivate.addEventListener("click", async () => {
                if (!window.confirm(`Deactivate ${account.accountName}? Existing snapshots will be retained.`)) {
                    return;
                }
                deactivate.disabled = true;
                try {
                    await request(`${API}/accounts/${account.id}`, { method: "DELETE" });
                    setNotice("accounts-message", "Investment account deactivated.", true);
                    await loadAccountsPage();
                } catch (error) {
                    deactivate.disabled = false;
                    setNotice("accounts-message", error.message, false);
                }
            });
            actions.append(edit, deactivate);
            row.append(actions);
            list.append(row);
        });
    }

    async function loadAccountsPage() {
        renderAccounts(await loadAccounts());
    }

    async function initializeAccounts() {
        try {
            const [platforms, accounts] = await Promise.all([loadPlatforms(), loadAccounts()]);
            accountState.platforms = platforms;
            fillSelect(
                byId("account-platform"),
                platforms,
                "Choose a broker",
                "code",
                "displayName"
            );
            renderAccounts(accounts);
            byId("account-platform").addEventListener("change", updateOtherBrokerField);
            byId("account-cancel").addEventListener("click", resetAccountForm);
            byId("account-form").addEventListener("submit", async (event) => {
                event.preventDefault();
                if (!event.currentTarget.reportValidity()) {
                    return;
                }
                const requestBody = {
                    platformCode: byId("account-platform").value,
                    accountName: byId("account-name").value.trim(),
                    otherBrokerName: byId("account-platform").value === "OTHER"
                        ? byId("other-broker-name").value.trim()
                        : null
                };
                const submit = byId("account-submit");
                submit.disabled = true;
                try {
                    await request(
                        accountState.editingId
                            ? `${API}/accounts/${accountState.editingId}`
                            : `${API}/accounts`,
                        jsonOptions(accountState.editingId ? "PUT" : "POST", requestBody)
                    );
                    setNotice(
                        "accounts-message",
                        accountState.editingId ? "Investment account updated." : "Investment account created.",
                        true
                    );
                    resetAccountForm();
                    await loadAccountsPage();
                } catch (error) {
                    setNotice("accounts-message", error.message, false);
                } finally {
                    submit.disabled = false;
                }
            });
        } catch (error) {
            setNotice("accounts-message", error.message, false);
            byId("account-list").replaceChildren(element("p", "investment-loading", "Accounts could not be loaded."));
        }
    }

    function initializeMobileNavigation() {
        const sidebar = document.querySelector(".sidebar");
        const backdrop = document.querySelector(".sidebar-backdrop");
        const menuButton = document.querySelector(".mobile-menu-button");
        if (!sidebar || !backdrop || !menuButton) {
            return;
        }
        const close = () => {
            sidebar.classList.remove("is-open");
            backdrop.classList.remove("is-visible");
            menuButton.setAttribute("aria-expanded", "false");
        };
        menuButton.setAttribute("aria-expanded", "false");
        menuButton.addEventListener("click", () => {
            const open = !sidebar.classList.contains("is-open");
            sidebar.classList.toggle("is-open", open);
            backdrop.classList.toggle("is-visible", open);
            menuButton.setAttribute("aria-expanded", String(open));
        });
        backdrop.addEventListener("click", close);
        sidebar.querySelectorAll("a").forEach((link) => link.addEventListener("click", close));
    }

    initializeMobileNavigation();
    if (pageKind === "investment-dashboard") {
        initializeDashboard();
    } else if (pageKind === "investment-upload") {
        initializeUpload();
    } else if (pageKind === "investment-preview") {
        initializePreview();
    } else if (pageKind === "investment-brokers") {
        initializeBrokers();
    } else if (pageKind === "investment-accounts") {
        initializeAccounts();
    }
})();
