(() => {
    "use strict";

    const API = "/api/v1";
    const state = {
        accounts: [],
        rows: [],
        activeCategory: "BANK",
        categories: { INCOME: [], EXPENSE: [] }
    };

    function byId(id) {
        return document.getElementById(id);
    }

    function updateAccountTypeFields() {
        const type = byId("bank-account-type").value;
        const isCash = type === "CASH";
        const isFixedDeposit = type === "FIXED_DEPOSIT";
        byId("last-four-field").hidden = isCash;
        byId("bank-last-four").required = !isCash;
        byId("opening-balance-field").hidden = type === "BANK";
        byId("annual-interest-rate").closest("label").hidden = !isFixedDeposit;
        byId("maturity-date").closest("label").hidden = !isFixedDeposit;
        byId("annual-interest-rate").required = isFixedDeposit;
        byId("maturity-date").required = isFixedDeposit;
        if (isCash && !byId("bank-name").value.trim()) {
            byId("bank-name").value = "Cash";
        } else if (!isCash && byId("bank-name").value.trim().toLowerCase() === "cash") {
            byId("bank-name").value = "";
        }
        const activity = byId("ledger-entry-type");
        const selected = activity.value;
        activity.replaceChildren(new Option("Deposit", "DEPOSIT"));
        activity.add(new Option("Withdrawal", "WITHDRAWAL"));
        if (isFixedDeposit) {
            activity.add(new Option("Interest", "INTEREST"));
        }
        activity.value = [...activity.options].some((option) => option.value === selected)
            ? selected
            : "DEPOSIT";
    }

    function setActiveCategory(category) {
        if (!["BANK", "FIXED_DEPOSIT", "CASH"].includes(category)) {
            return;
        }
        state.activeCategory = category;
        byId("bank-account-type").value = category;
        document.querySelectorAll("[data-bank-category]").forEach((tab) => {
            const active = tab.dataset.bankCategory === category;
            tab.classList.toggle("is-active", active);
            tab.setAttribute("aria-selected", String(active));
        });
        byId("bank-category-content").setAttribute(
            "aria-labelledby",
            category === "BANK" ? "bank-tab-bank"
                : category === "FIXED_DEPOSIT" ? "bank-tab-fixed-deposit" : "bank-tab-cash"
        );
        byId("account-panel-title").textContent = category === "BANK"
            ? "Bank accounts"
            : category === "FIXED_DEPOSIT" ? "Fixed deposits" : "Cash accounts";
        byId("statement-panel").hidden = category !== "BANK";
        byId("bank-history-panel").hidden = category !== "BANK";
        byId("ledger-panel").hidden = category === "BANK";
        byId("statement-preview").hidden = category !== "BANK" || state.rows.length === 0;
        byId("ledger-panel-title").textContent = category === "FIXED_DEPOSIT"
            ? "Fixed deposit balance and activity"
            : "Cash balance and activity";
        updateAccountTypeFields();
        renderAccounts();
        if (category !== "BANK") {
            loadLedger();
        }
    }

    function renderLedger(entries) {
        const tbody = byId("ledger-rows");
        tbody.replaceChildren();
        if (!entries.length) {
            const row = tbody.insertRow();
            const message = row.insertCell();
            message.className = "table-message";
            message.colSpan = 5;
            message.textContent = "No activity recorded for this account yet.";
            return;
        }
        entries.forEach((entry) => {
            const row = tbody.insertRow();
            row.insertCell().textContent = formatDate(entry.transactionDate);
            row.insertCell().textContent = display(entry.entryType);
            row.insertCell().textContent = entry.description;
            row.insertCell().textContent = formatCurrency(entry.amount, "INR");
            row.insertCell().textContent = formatCurrency(entry.balance, "INR");
        });
    }

    async function loadLedger() {
        const accountId = byId("ledger-account").value;
        if (!accountId) {
            byId("ledger-balance").textContent = "Choose a fixed deposit or cash account.";
            renderLedger([]);
            byId("ledger-rows").firstElementChild.firstElementChild.textContent =
                "Choose a fixed deposit or cash account.";
            return;
        }
        try {
            const entries = await request(
                `${API}/bank-accounts/${encodeURIComponent(accountId)}/ledger`
            );
            const account = state.accounts.find((item) => String(item.id) === String(accountId));
            byId("ledger-balance").textContent =
                `Current balance: ${formatCurrency(account ? account.currentBalance : 0, "INR")}`;
            renderLedger(entries);
        } catch (error) {
            byId("ledger-balance").textContent = error.message;
            renderLedger([]);
        }
    }

    async function addLedgerEntry(event) {
        event.preventDefault();
        const accountId = byId("ledger-account").value;
        if (!accountId) {
            setNotice("Choose a fixed deposit or cash account first.", false);
            return;
        }
        const button = byId("add-ledger-entry");
        button.disabled = true;
        try {
            await request(`${API}/bank-accounts/${encodeURIComponent(accountId)}/ledger`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    entryType: byId("ledger-entry-type").value,
                    transactionDate: byId("ledger-date").value,
                    description: byId("ledger-description").value,
                    amount: byId("ledger-amount").value
                })
            });
            byId("ledger-description").value = "";
            byId("ledger-amount").value = "";
            await loadAccounts();
            await loadLedger();
            setNotice("Account activity added and balance updated.", true);
        } catch (error) {
            setNotice(error.message, false);
        } finally {
            button.disabled = false;
        }
    }

    function setNotice(message, success) {
        const notice = byId("bank-notice");
        notice.textContent = message || "";
        notice.classList.toggle("is-success", Boolean(success));
        notice.hidden = !message;
    }

    async function request(url, options) {
        const response = await fetch(url, options);
        const text = await response.text();
        let body = null;
        if (text) {
            try {
                body = JSON.parse(text);
            } catch {
                body = { message: text };
            }
        }
        if (!response.ok) {
            const fieldErrors = body && body.errors && typeof body.errors === "object"
                ? Object.values(body.errors).filter(Boolean).join(" ")
                : "";
            throw new Error(fieldErrors || body && (body.detail || body.message)
                || `Request failed (${response.status}).`);
        }
        return body;
    }

    function display(value) {
        return String(value || "")
            .toLowerCase()
            .replaceAll("_", " ")
            .replace(/\b\w/g, (letter) => letter.toUpperCase());
    }

    function renderAccounts() {
        const select = byId("statement-account");
        const previous = select.value;
        const bankAccounts = state.accounts.filter((account) => account.accountType === "BANK");
        select.replaceChildren(new Option(
            bankAccounts.length ? "Choose an account" : "Save a bank account first",
            ""
        ));
        bankAccounts.forEach((account) => select.add(new Option(account.displayName, account.id)));
        const list = byId("bank-account-list");
        list.replaceChildren();
        const categoryAccounts = state.accounts.filter(
            (account) => account.accountType === state.activeCategory
        );
        if (!categoryAccounts.length) {
            list.append(Object.assign(document.createElement("p"), {
                className: "table-message",
                textContent: state.activeCategory === "BANK"
                    ? "No bank accounts saved yet."
                    : state.activeCategory === "FIXED_DEPOSIT"
                        ? "No fixed deposits saved yet."
                        : "No cash accounts saved yet."
            }));
        }
        categoryAccounts.forEach((account) => {
            const item = document.createElement("div");
            item.className = "bank-account-item";
            const label = document.createElement("div");
            const name = document.createElement("strong");
            name.textContent = account.accountName;
            const bank = document.createElement("span");
            const typeLabel = display(account.accountType);
            bank.textContent = account.lastFourDigits
                ? `${typeLabel} ····${account.lastFourDigits}`
                : typeLabel;
            label.append(name, bank);
            const balance = document.createElement("span");
            balance.textContent = account.accountType === "BANK"
                ? `Balance from recorded transactions: ${formatCurrency(account.currentBalance, "INR")}`
                : `Balance: ${formatCurrency(account.currentBalance, "INR")}`;
            balance.classList.add("privacy-sensitive");
            label.append(balance);
            if (account.accountType === "FIXED_DEPOSIT") {
                const details = document.createElement("span");
                details.textContent =
                    `${account.annualInterestRate}% · matures ${formatDate(account.maturityDate)}`;
                label.append(details);
            }
            item.append(label);
            list.append(item);
        });
        if (bankAccounts.some((account) => String(account.id) === previous)) {
            select.value = previous;
        } else if (bankAccounts.length === 1) {
            select.value = String(bankAccounts[0].id);
        }

        const ledgerSelect = byId("ledger-account");
        const previousLedger = ledgerSelect.value;
        const ledgerAccounts = state.accounts.filter(
            (account) => account.accountType === state.activeCategory
                && account.accountType !== "BANK"
        );
        ledgerSelect.replaceChildren(new Option(
            ledgerAccounts.length ? "Choose a fixed deposit or cash account" : "Add an FD or cash account first",
            ""
        ));
        ledgerAccounts.forEach((account) =>
            ledgerSelect.add(new Option(account.displayName, account.id))
        );
        if (ledgerAccounts.some((account) => String(account.id) === previousLedger)) {
            ledgerSelect.value = previousLedger;
        } else if (ledgerAccounts.length === 1) {
            ledgerSelect.value = String(ledgerAccounts[0].id);
        }
        updateAccountTypeFields();
    }

    function renderHistory(transactions) {
        const tbody = byId("bank-history-rows");
        tbody.replaceChildren();
        if (!transactions.length) {
            const row = tbody.insertRow();
            const message = row.insertCell();
            message.className = "table-message";
            message.colSpan = 5;
            message.textContent = "No transactions saved for this bank account yet.";
            byId("history-caption").textContent = "0 transactions";
            return;
        }
        transactions.forEach((transaction) => {
            const row = tbody.insertRow();
            row.insertCell().textContent = formatDate(transaction.transactionDate);
            row.insertCell().textContent = transaction.description;
            const type = row.insertCell();
            type.textContent = transaction.transactionType === "INCOME" ? "Credit" : "Debit";
            type.className = transaction.transactionType === "INCOME" ? "income-text" : "expense-text";
            row.insertCell().textContent = display(transaction.category);
            const amount = row.insertCell();
            amount.className = "amount-column";
            amount.textContent = formatCurrency(transaction.amount, transaction.currencyCode);
        });
        byId("history-caption").textContent =
            `${transactions.length} transaction${transactions.length === 1 ? "" : "s"}`;
    }

    function formatDate(value) {
        if (!value) {
            return "—";
        }
        const [year, month, day] = value.split("-").map(Number);
        return new Intl.DateTimeFormat("en-IN", {
            day: "numeric", month: "short", year: "numeric"
        }).format(new Date(year, month - 1, day));
    }

    function formatCurrency(amount, currency) {
        const value = Number(amount);
        if (!Number.isFinite(value)) {
            return "—";
        }
        try {
            return new Intl.NumberFormat("en-IN", {
                style: "currency",
                currency: currency || "INR",
                maximumFractionDigits: 2
            }).format(value);
        } catch {
            return `${currency || "INR"} ${value.toLocaleString("en-IN")}`;
        }
    }

    async function loadHistory() {
        const accountId = byId("statement-account").value;
        if (!accountId) {
            byId("history-caption").textContent = "Choose a bank account to view its saved transactions.";
            renderHistory([]);
            byId("history-caption").textContent = "Choose a bank account to view its saved transactions.";
            return;
        }
        const button = byId("refresh-bank-history");
        button.disabled = true;
        try {
            const transactions = await request(
                `${API}/bank-accounts/${encodeURIComponent(accountId)}/transactions`
            );
            renderHistory(transactions);
        } catch (error) {
            const tbody = byId("bank-history-rows");
            tbody.replaceChildren();
            const row = tbody.insertRow();
            const message = row.insertCell();
            message.className = "table-message";
            message.colSpan = 5;
            message.textContent = error.message;
            byId("history-caption").textContent = "Could not load transaction history.";
        } finally {
            button.disabled = false;
        }
    }

    function validateRow(row) {
        const errors = [...row.sourceErrors];
        if (!row.transactionDate) {
            errors.push("Date is required.");
        }
        if (!row.description.trim() || row.description.length > 150) {
            errors.push("Enter a description up to 150 characters.");
        }
        const amount = Number(row.amount);
        if (!Number.isFinite(amount) || amount <= 0 || !/^\d+(\.\d{1,2})?$/.test(row.amount)) {
            errors.push("Enter an amount greater than zero with up to 2 decimals.");
        }
        const categories = state.categories[row.transactionType] || [];
        if (!categories.includes(row.category)) {
            errors.push("Choose a category matching the credit or debit.");
        }
        return [...new Set(errors)];
    }

    function clearSourceErrors(row, prefixes) {
        row.sourceErrors = row.sourceErrors.filter((error) =>
            !prefixes.some((prefix) => error.startsWith(prefix))
        );
    }

    function renderValidation(cell, row, errors) {
        cell.className = errors.length ? "bank-row-errors" : "bank-row-valid";
        cell.textContent = errors.length ? errors.join(" ") : "Ready";
        row.valid = errors.length === 0;
        if (row.checkbox) {
            row.checkbox.disabled = !row.valid;
            if (!row.valid) {
                row.selected = false;
                row.checkbox.checked = false;
            }
        }
    }

    function categorySelect(row, onChange) {
        const select = document.createElement("select");
        select.setAttribute("aria-label", "Transaction category");
        (state.categories[row.transactionType] || []).forEach((category) => {
            select.add(new Option(display(category), category));
        });
        select.value = row.category;
        select.addEventListener("change", () => {
            row.category = select.value;
            onChange();
        });
        return select;
    }

    function renderRows() {
        const tbody = byId("statement-rows");
        tbody.replaceChildren();
        state.rows.forEach((row) => {
            const errors = validateRow(row);
            row.valid = errors.length === 0;
            const tr = document.createElement("tr");

            const includeCell = tr.insertCell();
            const include = document.createElement("input");
            include.type = "checkbox";
            include.className = "bank-import-select";
            include.checked = row.selected && row.valid;
            include.disabled = !row.valid;
            row.checkbox = include;
            include.setAttribute("aria-label", `Include statement row ${row.rowNumber}`);
            include.addEventListener("change", () => {
                row.selected = include.checked;
                updateImportButton();
            });
            includeCell.append(include);

            const dateCell = tr.insertCell();
            const date = document.createElement("input");
            date.type = "date";
            date.value = row.transactionDate || "";
            date.setAttribute("aria-label", "Transaction date");
            date.addEventListener("change", () => {
                row.transactionDate = date.value;
                clearSourceErrors(row, ["Date"]);
                renderValidation(validationCell, row, validateRow(row));
                updateImportButton();
            });
            dateCell.append(date);

            const descriptionCell = tr.insertCell();
            const description = document.createElement("input");
            description.type = "text";
            description.maxLength = 150;
            description.className = "bank-description-input";
            description.value = row.description;
            description.setAttribute("aria-label", "Transaction description");
            description.addEventListener("input", () => {
                row.description = description.value;
                clearSourceErrors(row, ["Description"]);
                renderValidation(validationCell, row, validateRow(row));
                updateImportButton();
            });
            descriptionCell.append(description);

            const typeCell = tr.insertCell();
            const type = document.createElement("select");
            type.setAttribute("aria-label", "Credit or debit");
            type.add(new Option("Credit · income", "INCOME"));
            type.add(new Option("Debit · expense", "EXPENSE"));
            type.value = row.transactionType;
            type.addEventListener("change", () => {
                row.transactionType = type.value;
                row.category = type.value === "INCOME" ? "OTHER_INCOME" : "OTHER_EXPENSE";
                renderRows();
            });
            typeCell.append(type);

            const categoryCell = tr.insertCell();
            categoryCell.append(categorySelect(row, renderRows));

            const amountCell = tr.insertCell();
            const amount = document.createElement("input");
            amount.type = "number";
            amount.min = "0.01";
            amount.step = "0.01";
            amount.value = row.amount === null ? "" : row.amount;
            amount.setAttribute("aria-label", "Transaction amount");
            amount.addEventListener("input", () => {
                row.amount = amount.value;
                clearSourceErrors(row, ["Debit", "Credit", "Enter an amount", "Amount"]);
                renderValidation(validationCell, row, validateRow(row));
                updateImportButton();
            });
            amountCell.append(amount);

            const validationCell = tr.insertCell();
            renderValidation(validationCell, row, errors);
            tbody.append(tr);
        });
        byId("statement-preview").hidden = state.rows.length === 0;
        updateImportButton();
    }

    function updateImportButton() {
        const selected = state.rows.filter((row) => row.selected && validateRow(row).length === 0).length;
        byId("confirm-statement").disabled = selected === 0;
        byId("confirm-statement").textContent = selected
            ? `Import selected (${selected})`
            : "Import selected";
    }

    async function loadAccounts() {
        state.accounts = await request(`${API}/bank-accounts`);
        renderAccounts();
    }

    async function saveAccount(event) {
        event.preventDefault();
        const button = byId("save-bank-account");
        button.disabled = true;
        try {
            await request(`${API}/bank-accounts`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    bankName: byId("bank-name").value,
                    accountName: byId("bank-account-name").value,
                    lastFourDigits: byId("bank-last-four").value,
                    accountType: byId("bank-account-type").value,
                    openingBalance: byId("opening-balance").value || "0",
                    annualInterestRate: byId("annual-interest-rate").value || null,
                    maturityDate: byId("maturity-date").value || null
                })
            });
            event.currentTarget.reset();
            byId("bank-account-type").value = state.activeCategory;
            await loadAccounts();
            await loadHistory();
            await loadLedger();
            setNotice("Bank account saved. Only its last four digits are stored.", true);
        } catch (error) {
            setNotice(error.message, false);
        } finally {
            button.disabled = false;
        }
    }

    async function loadCategories() {
        const [income, expenses] = await Promise.all(["INCOME", "EXPENSE"].map((type) =>
            request(`${API}/financial-transactions/categories?type=${type}`)
        ));
        state.categories = { INCOME: income, EXPENSE: expenses };
    }

    async function previewStatement(event) {
        event.preventDefault();
        const file = byId("statement-file").files[0];
        const accountId = byId("statement-account").value;
        if (!file || !accountId) {
            setNotice("Choose a saved bank account and a CSV statement.", false);
            return;
        }
        const button = byId("preview-statement");
        button.disabled = true;
        button.textContent = "Reading statement…";
        try {
            const form = new FormData();
            form.append("file", file);
            const preview = await request(`${API}/bank-statements/preview`, {
                method: "POST",
                body: form
            });
            state.rows = preview.rows.map((row) => ({
                ...row,
                transactionDate: row.transactionDate || "",
                description: row.description || "",
                amount: row.amount === null ? "" : String(row.amount),
                sourceErrors: row.validationErrors || [],
                selected: !(row.validationErrors || []).length
            }));
            byId("preview-caption").textContent =
                `${preview.fileName} · ${state.rows.length} transactions found. Review or edit rows before importing.`;
            renderRows();
            setNotice("", false);
            byId("statement-preview").scrollIntoView({ behavior: "smooth", block: "start" });
        } catch (error) {
            setNotice(error.message, false);
        } finally {
            button.disabled = false;
            button.textContent = "Preview transactions";
        }
    }

    async function importSelected() {
        const selected = state.rows.filter((row) => row.selected && validateRow(row).length === 0);
        if (!selected.length) {
            return;
        }
        const bankAccountId = Number(byId("statement-account").value);
        const button = byId("confirm-statement");
        button.disabled = true;
        button.textContent = "Importing…";
        try {
            const result = await request(`${API}/bank-statements/confirm`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    bankAccountId,
                    transactions: selected.map((row) => ({
                        transactionDate: row.transactionDate,
                        description: row.description.trim(),
                        amount: Number(row.amount).toFixed(2),
                        transactionType: row.transactionType,
                        category: row.category
                    }))
                })
            });
            const duplicateMessage = result.duplicateCount
                ? ` ${result.duplicateCount} duplicate transaction(s) were skipped.`
                : "";
            setNotice(
                `Imported ${result.importedCount} transaction(s).${duplicateMessage}`,
                true
            );
            await loadHistory();
            state.rows = [];
            byId("statement-preview").hidden = true;
            byId("statement-file").value = "";
        } catch (error) {
            setNotice(error.message, false);
            renderRows();
        } finally {
            button.disabled = false;
            button.textContent = "Import selected";
        }
    }

    async function initialize() {
        setupMobileNavigation();
        byId("bank-account-form").addEventListener("submit", saveAccount);
        byId("bank-account-type").addEventListener("change", (event) =>
            setActiveCategory(event.currentTarget.value)
        );
        document.querySelectorAll("[data-bank-category]").forEach((tab) => {
            tab.addEventListener("click", () => setActiveCategory(tab.dataset.bankCategory));
        });
        byId("statement-form").addEventListener("submit", previewStatement);
        byId("confirm-statement").addEventListener("click", importSelected);
        byId("statement-account").addEventListener("change", loadHistory);
        byId("refresh-bank-history").addEventListener("click", loadHistory);
        byId("ledger-account").addEventListener("change", loadLedger);
        byId("ledger-form").addEventListener("submit", addLedgerEntry);
        try {
            await Promise.all([loadAccounts(), loadCategories()]);
            await loadHistory();
        } catch (error) {
            setNotice(error.message, false);
        }
    }

    function setupMobileNavigation() {
        const sidebar = byId("app-sidebar");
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
            const isOpen = sidebar.classList.toggle("is-open");
            backdrop.classList.toggle("is-visible", isOpen);
            menuButton.setAttribute("aria-expanded", String(isOpen));
        });
        backdrop.addEventListener("click", close);
        sidebar.querySelectorAll("a").forEach((link) => link.addEventListener("click", close));
    }

    document.addEventListener("DOMContentLoaded", initialize);
})();
