(() => {
    "use strict";

    const API_BASE = "/api/v1/financial-transactions";
    const currencyFormatter = new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
    const dateFormatter = new Intl.DateTimeFormat("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric"
    });

    function byId(id) {
        return document.getElementById(id);
    }

    function localDateString(date) {
        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, "0");
        const day = String(date.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function monthString(date) {
        return localDateString(date).slice(0, 7);
    }

    function monthDateRange(value) {
        const [year, month] = value.split("-").map(Number);
        const lastDay = new Date(year, month, 0).getDate();
        return {
            from: `${value}-01`,
            to: `${value}-${String(lastDay).padStart(2, "0")}`
        };
    }

    function humanize(value) {
        return String(value || "")
            .toLowerCase()
            .split("_")
            .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
            .join(" ");
    }

    function formatCurrency(amount) {
        const value = Number(amount);
        return Number.isFinite(value) ? currencyFormatter.format(value) : "—";
    }

    function formatDate(value) {
        if (!value) {
            return "—";
        }
        const [year, month, day] = value.split("-").map(Number);
        return dateFormatter.format(new Date(year, month - 1, day));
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

    function getErrorMessage(body, fallback) {
        if (body && body.errors && typeof body.errors === "object") {
            return Object.values(body.errors).filter(Boolean).join(" ");
        }
        return body && (body.detail || body.message) ? body.detail || body.message : fallback;
    }

    async function apiRequest(url, options = {}) {
        let response;
        try {
            response = await fetch(url, {
                ...options,
                headers: {
                    Accept: "application/json",
                    ...(options.body ? { "Content-Type": "application/json" } : {}),
                    ...options.headers
                }
            });
        } catch {
            throw new Error("Could not reach the server. Check that the application is running and try again.");
        }

        const body = await readResponse(response);
        if (!response.ok) {
            throw new Error(getErrorMessage(body, `Request failed (${response.status}).`));
        }
        return body;
    }

    function initialize(config) {
        const state = {
            config,
            editingId: null,
            categoriesLoaded: false,
            toastTimeout: null
        };

        setupMobileNavigation();
        initializeDates();
        bindEvents(state);
        loadCategories(state);
        refreshDashboard(state);
    }

    function initializeDates() {
        const now = new Date();
        const month = monthString(now);
        const range = monthDateRange(month);
        byId("summary-month").value = month;
        byId("filter-from-date").value = range.from;
        byId("filter-to-date").value = range.to;
        byId("transaction-date").value = localDateString(now);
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

    function bindEvents(state) {
        byId("summary-month").addEventListener("change", () => {
            const value = byId("summary-month").value;
            if (!value) {
                return;
            }
            const range = monthDateRange(value);
            byId("filter-from-date").value = range.from;
            byId("filter-to-date").value = range.to;
            refreshDashboard(state);
        });

        byId("apply-filters").addEventListener("click", () => loadHistory(state));
        byId("filter-category").addEventListener("change", () => loadHistory(state));
        byId("reset-filters").addEventListener("click", () => {
            initializeDates();
            byId("filter-category").value = "";
            refreshDashboard(state);
        });
        byId("finance-form").addEventListener("submit", (event) => submitTransaction(event, state));
        byId("cancel-edit").addEventListener("click", () => resetForm(state));
        byId("transaction-list").addEventListener("click", (event) => handleTableAction(event, state));
    }

    async function loadCategories(state) {
        const categorySelect = byId("category");
        const filterSelect = byId("filter-category");
        try {
            const categories = await apiRequest(`${API_BASE}/categories?type=${state.config.type}`);
            categorySelect.replaceChildren(new Option("Select a category", ""));
            filterSelect.replaceChildren(new Option("All categories", ""));
            categories.forEach((category) => {
                categorySelect.add(new Option(humanize(category), category));
                filterSelect.add(new Option(humanize(category), category));
            });
            state.categoriesLoaded = true;
            byId("submit-button").disabled = false;
        } catch (error) {
            categorySelect.replaceChildren(new Option("Categories unavailable", ""));
            showFormError(error.message);
            notify(error.message, "error");
        }
    }

    async function refreshDashboard(state) {
        await Promise.all([
            loadSummary(state),
            loadAllTimeTotal(state),
            loadHistory(state)
        ]);
    }

    async function loadSummary(state) {
        const value = byId("summary-month").value;
        if (!value) {
            return;
        }
        const [year, month] = value.split("-");
        byId("monthly-total").textContent = "…";
        byId("monthly-count").textContent = "…";
        byId("monthly-caption").textContent = new Intl.DateTimeFormat("en", {
            month: "long",
            year: "numeric"
        }).format(new Date(Number(year), Number(month) - 1, 1));

        try {
            const summary = await apiRequest(`${API_BASE}/summary/monthly?year=${year}&month=${month}`);
            const total = state.config.type === "INCOME" ? summary.income : summary.expense;
            const count = state.config.type === "INCOME" ? summary.incomeCount : summary.expenseCount;
            byId("monthly-total").textContent = formatCurrency(total);
            byId("monthly-count").textContent = String(count);
        } catch (error) {
            byId("monthly-total").textContent = "—";
            byId("monthly-count").textContent = "—";
            notify(`Could not load monthly summary: ${error.message}`, "error");
        }
    }

    async function loadAllTimeTotal(state) {
        byId("all-time-total").textContent = "…";
        try {
            // The server totals with exact decimals; summing in the browser drifts.
            const summary = await apiRequest(`${API_BASE}/summary/period`);
            const total = state.config.type === "INCOME" ? summary.income : summary.expense;
            byId("all-time-total").textContent = formatCurrency(total);
        } catch (error) {
            byId("all-time-total").textContent = "—";
            notify(`Could not load total: ${error.message}`, "error");
        }
    }

    async function loadHistory(state) {
        const list = byId("transaction-list");
        const emptyState = byId("empty-state");
        const errorBox = byId("list-error");
        const params = new URLSearchParams({ type: state.config.type });
        const fromDate = byId("filter-from-date").value;
        const toDate = byId("filter-to-date").value;
        const category = byId("filter-category").value;

        errorBox.hidden = true;
        emptyState.hidden = true;
        if (fromDate && toDate && fromDate > toDate) {
            list.replaceChildren();
            byId("result-count").textContent = "0 entries";
            errorBox.textContent = "The start date must be on or before the end date.";
            errorBox.hidden = false;
            return;
        }

        if (fromDate) {
            params.set("fromDate", fromDate);
        }
        if (toDate) {
            params.set("toDate", toDate);
        }
        if (category) {
            params.set("category", category);
        }

        const requestId = (state.historyRequestId || 0) + 1;
        state.historyRequestId = requestId;
        list.replaceChildren(createMessageRow("Loading transactions…", true));
        try {
            const transactions = await apiRequest(`${API_BASE}?${params.toString()}`);
            if (requestId !== state.historyRequestId) {
                return; // A newer filter change is already loading.
            }
            byId("result-count").textContent = `${transactions.length} ${transactions.length === 1 ? "entry" : "entries"}`;
            if (transactions.length === 0) {
                list.replaceChildren();
                emptyState.hidden = false;
                return;
            }
            list.replaceChildren(...transactions.map((transaction) => createTransactionRow(transaction, state)));
        } catch (error) {
            if (requestId !== state.historyRequestId) {
                return;
            }
            list.replaceChildren();
            byId("result-count").textContent = "— entries";
            errorBox.textContent = error.message;
            errorBox.hidden = false;
        }
    }

    function createMessageRow(message, loading) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 6;
        cell.className = "table-message";
        if (loading) {
            const spinner = document.createElement("span");
            spinner.className = "loading-spinner";
            spinner.setAttribute("aria-hidden", "true");
            cell.append(spinner, document.createTextNode(` ${message}`));
        } else {
            cell.textContent = message;
        }
        row.append(cell);
        return row;
    }

    function createTransactionRow(transaction, state) {
        const row = document.createElement("tr");
        const descriptionCell = document.createElement("td");
        descriptionCell.className = "transaction-description-cell";
        const description = document.createElement("span");
        description.className = "transaction-description";
        description.textContent = transaction.description;
        descriptionCell.append(description);
        if (transaction.notes) {
            const note = document.createElement("span");
            note.className = "transaction-note";
            note.textContent = transaction.notes;
            descriptionCell.append(note);
        }

        const categoryCell = document.createElement("td");
        const badge = document.createElement("span");
        badge.className = `category-badge ${state.config.type === "INCOME" ? "category-income" : "category-expense"}`;
        badge.textContent = humanize(transaction.category);
        categoryCell.append(badge);

        const dateCell = document.createElement("td");
        dateCell.className = "date-cell";
        dateCell.textContent = formatDate(transaction.transactionDate);

        const accountCell = document.createElement("td");
        accountCell.className = "account-cell";
        const account = document.createElement("span");
        account.textContent = transaction.accountName || "—";
        const payment = document.createElement("span");
        payment.className = "payment-method";
        payment.textContent = transaction.paymentMethod ? humanize(transaction.paymentMethod) : "";
        accountCell.append(account, payment);

        const amountCell = document.createElement("td");
        amountCell.className = `amount-cell ${state.config.type === "INCOME" ? "income-text" : "expense-text"}`;
        amountCell.textContent = `${state.config.type === "INCOME" ? "+" : "−"}${formatCurrency(transaction.amount)}`;

        const actionsCell = document.createElement("td");
        actionsCell.className = "actions-cell";
        const editButton = document.createElement("button");
        editButton.type = "button";
        editButton.className = "icon-button";
        editButton.dataset.action = "edit";
        editButton.dataset.id = transaction.id;
        editButton.setAttribute("aria-label", `Edit ${transaction.description}`);
        editButton.title = "Edit";
        editButton.textContent = "✎";
        const deleteButton = document.createElement("button");
        deleteButton.type = "button";
        deleteButton.className = "icon-button delete-action";
        deleteButton.dataset.action = "delete";
        deleteButton.dataset.id = transaction.id;
        deleteButton.setAttribute("aria-label", `Delete ${transaction.description}`);
        deleteButton.title = "Delete";
        deleteButton.textContent = "×";
        actionsCell.append(editButton, deleteButton);

        row.append(descriptionCell, categoryCell, dateCell, accountCell, amountCell, actionsCell);
        return row;
    }

    async function handleTableAction(event, state) {
        const button = event.target.closest("button[data-action]");
        if (!button) {
            return;
        }
        const id = button.dataset.id;
        if (button.dataset.action === "edit") {
            await editTransaction(id, state);
        } else if (button.dataset.action === "delete") {
            await deleteTransaction(id, state);
        }
    }

    async function editTransaction(id, state) {
        try {
            const transaction = await apiRequest(`${API_BASE}/${encodeURIComponent(id)}`);
            state.editingId = id;
            byId("description").value = transaction.description || "";
            byId("amount").value = transaction.amount || "";
            byId("transaction-date").value = transaction.transactionDate || "";
            byId("category").value = transaction.category || "";
            byId("payment-method").value = transaction.paymentMethod || "";
            byId("account-name").value = transaction.accountName || "";
            byId("notes").value = transaction.notes || "";
            byId("form-heading").textContent = `Edit ${state.config.label}`;
            byId("submit-label").textContent = `Update ${state.config.label}`;
            byId("cancel-edit").hidden = false;
            clearFormErrors();
            showFormError("");
            byId("transaction-form").scrollIntoView({ behavior: "smooth", block: "start" });
            byId("description").focus({ preventScroll: true });
        } catch (error) {
            notify(`Could not load this transaction: ${error.message}`, "error");
        }
    }

    async function deleteTransaction(id, state) {
        const confirmed = window.confirm("Delete this transaction? This action cannot be undone.");
        if (!confirmed) {
            return;
        }
        try {
            await apiRequest(`${API_BASE}/${encodeURIComponent(id)}`, { method: "DELETE" });
            if (String(state.editingId) === String(id)) {
                resetForm(state);
            }
            notify(`${humanize(state.config.label)} deleted.`, "success");
            await refreshDashboard(state);
        } catch (error) {
            notify(`Could not delete transaction: ${error.message}`, "error");
        }
    }

    function validateForm(form) {
        clearFormErrors();
        const formData = new FormData(form);
        const errors = {};
        const description = String(formData.get("description") || "").trim();
        const amount = String(formData.get("amount") || "").trim();
        const date = String(formData.get("transactionDate") || "").trim();
        const category = String(formData.get("category") || "").trim();

        if (!description) {
            errors.description = "Enter a description.";
        } else if (description.length > 150) {
            errors.description = "Description must be 150 characters or fewer.";
        }
        if (!amount || !Number.isFinite(Number(amount)) || Number(amount) <= 0) {
            errors.amount = "Enter an amount greater than zero.";
        } else if (!/^\d{1,17}(\.\d{1,2})?$/.test(amount)) {
            errors.amount = "Use up to 17 whole digits and 2 decimal places.";
        }
        if (!date) {
            errors.transactionDate = "Select a transaction date.";
        }
        if (!category) {
            errors.category = "Select a category.";
        }

        Object.entries(errors).forEach(([field, message]) => {
            const target = document.querySelector(`[data-error-for="${field}"]`);
            if (target) {
                target.textContent = message;
                const input = byId(field === "transactionDate" ? "transaction-date" : field);
                if (input) {
                    input.setAttribute("aria-invalid", "true");
                }
            }
        });
        return { valid: Object.keys(errors).length === 0, formData, errors };
    }

    async function submitTransaction(event, state) {
        event.preventDefault();
        const form = event.currentTarget;
        const result = validateForm(form);
        if (!result.valid) {
            const firstInvalid = form.querySelector('[aria-invalid="true"]');
            if (firstInvalid) {
                firstInvalid.focus();
            }
            showFormError("Check the highlighted fields and try again.");
            return;
        }
        if (!state.categoriesLoaded) {
            showFormError("Categories are still unavailable. Please try again later.");
            return;
        }

        const payload = {
            transactionType: state.config.type,
            category: result.formData.get("category"),
            description: String(result.formData.get("description")).trim(),
            amount: String(result.formData.get("amount")),
            transactionDate: result.formData.get("transactionDate"),
            paymentMethod: result.formData.get("paymentMethod") || null,
            accountName: String(result.formData.get("accountName") || "").trim() || null,
            notes: String(result.formData.get("notes") || "").trim() || null
        };
        const button = byId("submit-button");
        button.disabled = true;
        button.classList.add("is-loading");
        showFormError("");
        try {
            const editing = state.editingId !== null;
            const url = editing
                ? `${API_BASE}/${encodeURIComponent(state.editingId)}`
                : API_BASE;
            await apiRequest(url, {
                method: editing ? "PUT" : "POST",
                body: JSON.stringify(payload)
            });
            resetForm(state);
            notify(`${humanize(state.config.label)} ${editing ? "updated" : "added"} successfully.`, "success");
            await refreshDashboard(state);
        } catch (error) {
            showFormError(error.message);
        } finally {
            button.classList.remove("is-loading");
            button.disabled = !state.categoriesLoaded;
        }
    }

    function clearFormErrors() {
        document.querySelectorAll(".field-error").forEach((element) => {
            element.textContent = "";
        });
        document.querySelectorAll("#finance-form [aria-invalid]").forEach((element) => {
            element.removeAttribute("aria-invalid");
        });
    }

    function showFormError(message) {
        const box = byId("form-error");
        box.textContent = message || "";
        box.hidden = !message;
    }

    function resetForm(state) {
        byId("finance-form").reset();
        state.editingId = null;
        byId("transaction-date").value = localDateString(new Date());
        byId("form-heading").textContent = `Add ${state.config.label}`;
        byId("submit-label").textContent = `Save ${state.config.label}`;
        byId("cancel-edit").hidden = true;
        clearFormErrors();
        showFormError("");
    }

    function notify(message, type) {
        const region = byId("toast-region");
        window.clearTimeout(byId("toast-region")._timeout);
        region.replaceChildren();
        const toast = document.createElement("div");
        toast.className = `toast toast-${type}`;
        toast.setAttribute("role", type === "error" ? "alert" : "status");
        toast.textContent = message;
        region.append(toast);
        region._timeout = window.setTimeout(() => {
            toast.classList.add("toast-leaving");
            window.setTimeout(() => toast.remove(), 220);
        }, 4200);
    }

    window.FinanceDashboard = { initialize };
})();
