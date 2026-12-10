(() => {
    "use strict";

    const FINANCE_API = "/api/v1/financial-transactions";
    const INVESTMENT_API = "/api/v1/investments";
    const state = {
        months: 6,
        summary: null,
        analytics: null,
        dashboard: null,
        historyPoints: [],
        history: [],
        selectedCurrency: "INR",

        loadId: 0
    };
    const moneyFormatters = new Map();
    const svgNamespace = "http://www.w3.org/2000/svg";

    function byId(id) {
        return document.getElementById(id);
    }

    async function request(url) {
        let response;
        try {
            response = await fetch(url, { headers: { Accept: "application/json" } });
        } catch {
            throw new Error("Could not reach the server. Check your connection and try again.");
        }
        const text = await response.text();
        let body = null;
        if (text) {
            try {
                body = JSON.parse(text);
            } catch {
                body = { detail: text };
            }
        }
        if (!response.ok) {
            throw new Error(body && (body.detail || body.message) || `Request failed (${response.status}).`);
        }
        return body;
    }

    function formatter(currency) {
        const code = currency || "INR";
        if (!moneyFormatters.has(code)) {
            try {
                moneyFormatters.set(code, new Intl.NumberFormat("en-IN", {
                    style: "currency",
                    currency: code,
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                }));
            } catch {
                moneyFormatters.set(code, new Intl.NumberFormat("en-IN", {
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                }));
            }
        }
        return moneyFormatters.get(code);
    }

    function compactMoney(value, currency) {
        if (!Number.isFinite(value)) return "—";
        try {
            return new Intl.NumberFormat("en-IN", {
                style: "currency",
                currency: currency || "INR",
                notation: "compact",
                maximumFractionDigits: 1
            }).format(value);
        } catch {
            return money(value, currency);
        }
    }

    function money(value, currency) {
        return Number.isFinite(value) ? formatter(currency).format(value) : "—";
    }

    function dateString(date) {
        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, "0");
        const day = String(date.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function rangeFor(monthCount) {
        const now = new Date();
        const start = new Date(now.getFullYear(), now.getMonth() - monthCount + 1, 1);
        const end = new Date(now.getFullYear(), now.getMonth(), now.getDate());
        const monthFormatter = new Intl.DateTimeFormat("en", { month: "short", year: "numeric" });
        const fromLabel = monthFormatter.format(start);
        const toLabel = monthFormatter.format(end);
        byId("period-caption").textContent = `${fromLabel} – ${toLabel}`;
        return { from: dateString(start), to: dateString(end), start };
    }

    function createSvg(tag, attributes = {}, tooltip) {
        const node = document.createElementNS(svgNamespace, tag);
        Object.entries(attributes).forEach(([name, value]) => node.setAttribute(name, String(value)));
        if (tooltip) {
            const title = document.createElementNS(svgNamespace, "title");
            title.textContent = tooltip;
            node.append(title);
        }
        return node;
    }

    function formatDay(value) {
        if (!value) return "—";
        const [year, month, day] = value.split("-").map(Number);
        return new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", year: "numeric" })
            .format(new Date(year, month - 1, day));
    }

    function percentText(value, digits = 1) {
        return value === null || value === undefined ? "—" : `${Number(value).toFixed(digits)}%`;
    }

    function svgText(svg, x, y, text, anchor = "middle") {
        const node = createSvg("text", { x, y, "text-anchor": anchor });
        node.textContent = text;
        svg.append(node);
        return node;
    }

    function setChartState(id, message) {
        const host = byId(id);
        host.replaceChildren();
        const text = document.createElement("p");
        text.className = "chart-state";
        text.textContent = message;
        host.append(text);
    }

    function monthEnd(key) {
        const [year, month] = key.split("-").map(Number);
        return dateString(new Date(year, month, 0));
    }

    function monthLabel(key) {
        const [year, month] = key.split("-").map(Number);
        return new Intl.DateTimeFormat("en", { month: "short" })
            .format(new Date(year, month - 1, 1));
    }

    function renderCashflowChart(buckets) {
        const host = byId("cashflow-chart");
        host.replaceChildren();
        const width = 720;
        const height = 235;
        const margin = { top: 12, right: 12, bottom: 34, left: 62 };
        const plotWidth = width - margin.left - margin.right;
        const plotHeight = height - margin.top - margin.bottom;
        const maxValue = Math.max(0, ...buckets.flatMap((bucket) => [bucket.income, bucket.expense]));
        if (!buckets.length || maxValue === 0) {
            setChartState("cashflow-chart", "No income or expense transactions in this period.");
            return;
        }

        const svg = createSvg("svg", {
            class: "overview-svg",
            viewBox: `0 0 ${width} ${height}`,
            role: "img",
            "aria-label": "Monthly income and expense comparison"
        });
        const rawStep = maxValue / 4;
        const magnitude = 10 ** Math.floor(Math.log10(rawStep));
        const normalizedStep = rawStep / magnitude;
        const niceStep = (normalizedStep <= 1 ? 1
            : normalizedStep <= 2 ? 2
                : normalizedStep <= 5 ? 5 : 10) * magnitude;
        const roundedMax = niceStep * 4;
        for (let tick = 0; tick <= 4; tick += 1) {
            const value = roundedMax * tick / 4;
            const y = margin.top + plotHeight - plotHeight * tick / 4;
            svg.append(createSvg("line", {
                x1: margin.left, y1: y, x2: width - margin.right, y2: y, class: "chart-gridline"
            }));
            svgText(svg, margin.left - 8, y + 3, compactMoney(value, "INR"), "end");
        }

        const groupWidth = plotWidth / buckets.length;
        const barWidth = Math.min(21, groupWidth * 0.28);
        buckets.forEach((bucket, index) => {
            const center = margin.left + groupWidth * (index + 0.5);
            const incomeHeight = bucket.income / roundedMax * plotHeight;
            const expenseHeight = bucket.expense / roundedMax * plotHeight;
            svg.append(createSvg("rect", {
                x: center - barWidth - 2,
                y: margin.top + plotHeight - incomeHeight,
                width: barWidth,
                height: incomeHeight,
                rx: 3,
                class: "chart-bar-income"
            }, `${bucket.label}: income ${money(bucket.income, "INR")}`));
            svg.append(createSvg("rect", {
                x: center + 2,
                y: margin.top + plotHeight - expenseHeight,
                width: barWidth,
                height: expenseHeight,
                rx: 3,
                class: "chart-bar-expense"
            }, `${bucket.label}: expenses ${money(bucket.expense, "INR")}`));
            svgText(svg, center, height - 11, bucket.label);
        });
        host.append(svg);
    }

    function summaryUrl(range) {
        const params = new URLSearchParams({ fromDate: range.from, toDate: range.to });
        return `${FINANCE_API}/summary/period?${params.toString()}`;
    }

    function historyUrl(range) {
        const params = new URLSearchParams({ fromDate: range.from, toDate: range.to });
        return `${INVESTMENT_API}/history?${params.toString()}`;
    }

    // Amounts come from the server as exact decimals; Number() is only for display.
    function renderMetrics() {
        const summary = state.summary;
        const income = Number(summary.income);
        const expenses = Number(summary.expense);
        const net = Number(summary.netCashFlow);
        byId("period-income").textContent = money(income, "INR");
        byId("period-expenses").textContent = money(expenses, "INR");
        byId("period-cashflow").textContent = money(net, "INR");
        byId("period-cashflow").classList.toggle("is-negative", net < 0);
        byId("savings-rate").textContent = summary.savingsRate !== null
            ? `${Number(summary.savingsRate).toFixed(1)}% savings rate for this period`
            : "No recorded income in this period";

        const buckets = (summary.months || []).map((month) => ({
            key: month.month,
            label: monthLabel(month.month),
            income: Number(month.income),
            expense: Number(month.expense)
        }));
        renderCashflowChart(buckets);
        const lastMonth = buckets[buckets.length - 1];
        byId("cashflow-chart").closest(".overview-panel").querySelector(".panel-description").textContent =
            lastMonth && state.range && state.range.to < monthEnd(lastMonth.key)
                ? `Monthly totals in INR; ${lastMonth.label} is month-to-date.`
                : "Monthly totals in INR for the selected period.";
        renderExpenseCategories(summary.expenseCategories || []);
        renderPulse(summary);
    }

    function humanize(value) {
        return String(value || "")
            .toLowerCase()
            .split("_")
            .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
            .join(" ");
    }

    function renderExpenseCategories(categoryTotals) {
        const container = byId("expense-categories");
        container.replaceChildren();
        const categories = categoryTotals.filter((item) => Number(item.amount) > 0).slice(0, 5);
        if (!categories.length) {
            const empty = document.createElement("p");
            empty.className = "category-empty";
            empty.textContent = "No expense categories to show for this period.";
            container.append(empty);
            return;
        }
        categories.forEach((item) => {
            const row = document.createElement("div");
            row.className = "category-row";
            const top = document.createElement("div");
            top.className = "category-top";
            const name = document.createElement("span");
            name.textContent = humanize(item.category);
            const amountLabel = document.createElement("strong");
            amountLabel.textContent = `${money(Number(item.amount), "INR")} · ${Number(item.sharePercent).toFixed(1)}%`;
            top.append(name, amountLabel);
            const track = document.createElement("div");
            track.className = "category-track";
            const fill = document.createElement("div");
            fill.className = "category-fill";
            fill.style.width = `${Math.max(3, Number(item.sharePercent))}%`;
            track.append(fill);
            row.append(top, track);
            container.append(row);
        });
    }

    function appendPulse(container, icon, title, description) {
        const item = document.createElement("div");
        item.className = "pulse-item";
        const iconNode = document.createElement("span");
        iconNode.className = "pulse-icon";
        iconNode.setAttribute("aria-hidden", "true");
        iconNode.textContent = icon;
        const copy = document.createElement("div");
        copy.className = "pulse-copy";
        const heading = document.createElement("strong");
        heading.textContent = title;
        const detail = document.createElement("span");
        detail.textContent = description;
        copy.append(heading, detail);
        item.append(iconNode, copy);
        container.append(item);
    }

    function renderPulse(summary) {
        const container = byId("financial-pulse");
        container.replaceChildren();
        const net = Number(summary.netCashFlow);
        if (summary.savingsRate !== null) {
            const rate = Number(summary.savingsRate);
            const message = rate < 0
                ? "Spending exceeded recorded income. Review recurring or discretionary costs."
                : rate < 20
                    ? "A modest share of income remains after expenses; look for a sustainable savings target."
                    : "A healthy share of recorded income remains after expenses.";
            appendPulse(container, rate < 0 ? "!" : "✓", `Savings rate: ${rate.toFixed(1)}%`, message);
        } else {
            appendPulse(container, "i", "Cash-flow insight", "Add income records to calculate a meaningful savings rate.");
        }
        const topCategory = (summary.expenseCategories || [])[0];
        if (topCategory) {
            appendPulse(
                container,
                "↗",
                `Largest category: ${humanize(topCategory.category)}`,
                `${money(Number(topCategory.amount), "INR")} (${Number(topCategory.sharePercent).toFixed(1)}%) of recorded expenses in this period.`
            );
        } else {
            appendPulse(container, "◌", "Spending pattern", "No expense records were found for this period.");
        }
        if (summary.averageMonthlyExpense !== null && summary.fullMonthCount > 0) {
            appendPulse(
                container,
                "≈",
                `Average month: ${money(Number(summary.averageMonthlyExpense), "INR")} spent`,
                `Against ${money(Number(summary.averageMonthlyIncome), "INR")} average monthly income over ${summary.fullMonthCount} complete month${summary.fullMonthCount === 1 ? "" : "s"}.`
            );
        }
        appendPulse(
            container,
            net < 0 ? "!" : "↔",
            net < 0 ? "Cash flow is negative" : "Cash flow is positive",
            `${money(Math.abs(net), "INR")} net ${net < 0 ? "outflow" : "inflow"} across recorded transactions.`
        );
    }

    function renderAllocation() {
        const container = byId("allocation-list");
        container.replaceChildren();
        const holdings = state.dashboard && state.dashboard.holdings || [];
        const currency = state.selectedCurrency;
        const matching = holdings.filter((holding) => holding.currencyCode === currency);
        const byType = new Map();
        matching.forEach((holding) => {
            if (holding.marketValue === null || holding.marketValue === undefined) return;
            const type = humanize(holding.assetType || "Other");
            byType.set(type, (byType.get(type) || 0) + Number(holding.marketValue));
        });
        const values = [...byType.entries()].filter(([, value]) => value > 0)
            .sort((a, b) => b[1] - a[1]);
        const total = values.reduce((sum, [, value]) => sum + value, 0);
        if (!values.length || total <= 0) {
            const empty = document.createElement("p");
            empty.className = "allocation-empty";
            empty.textContent = `No reported market values in ${currency || "the selected currency"}.`;
            container.append(empty);
            return;
        }
        values.forEach(([type, value]) => {
            const row = document.createElement("div");
            row.className = "allocation-row";
            const top = document.createElement("div");
            top.className = "allocation-top";
            const name = document.createElement("span");
            name.textContent = type;
            const label = document.createElement("strong");
            label.textContent = `${money(value, currency)} · ${(value / total * 100).toFixed(1)}%`;
            top.append(name, label);
            const track = document.createElement("div");
            track.className = "allocation-track";
            const fill = document.createElement("div");
            fill.className = "allocation-fill";
            fill.style.width = `${value / total * 100}%`;
            track.append(fill);
            row.append(top, track);
            container.append(row);
        });
    }

    function renderPerformance() {
        const summary = (state.dashboard && state.dashboard.totalsByCurrency || [])
            .find((item) => item.currencyCode === state.selectedCurrency);
        const holdings = state.dashboard && state.dashboard.holdings || [];
        const currency = state.selectedCurrency;
        const market = summary && Number(summary.marketValue);
        const invested = summary && Number(summary.investedAmount);
        const validMarket = summary && Number.isFinite(market)
            && summary.positionsWithMarketValue === holdings.filter((item) => item.currencyCode === currency).length;
        const validInvested = summary && Number.isFinite(invested)
            && summary.positionsWithInvestedAmount === holdings.filter((item) => item.currencyCode === currency).length;

        byId("portfolio-value").textContent = validMarket ? money(market, currency) : "—";
        const latestDate = holdings
            .filter((item) => item.currencyCode === currency && item.snapshotDate)
            .map((item) => item.snapshotDate)
            .sort()
            .slice(-1)[0];
        byId("portfolio-caption").textContent = latestDate
            ? `${holdings.filter((item) => item.currencyCode === currency).length} positions · reported ${formatDay(latestDate)}`
            : "No portfolio value reported";

        const gainNode = byId("portfolio-gain");
        const returnNode = byId("portfolio-return");
        gainNode.classList.remove("is-positive", "is-negative");
        returnNode.classList.remove("is-positive", "is-negative");
        if (validMarket && validInvested && invested > 0) {
            const gain = market - invested;
            const percentage = gain / invested * 100;
            gainNode.textContent = money(gain, currency);
            returnNode.textContent = `${percentage >= 0 ? "+" : ""}${percentage.toFixed(2)}%`;
            gainNode.classList.add(gain >= 0 ? "is-positive" : "is-negative");
            returnNode.classList.add(gain >= 0 ? "is-positive" : "is-negative");
        } else {
            gainNode.textContent = "—";
            returnNode.textContent = "—";
        }
        byId("return-currency-note").textContent =
            `Return uses reported cost basis and market value in ${currency || "the selected currency"}; it is cumulative, not period-specific. Currencies are not converted.`;
        renderAllocation();
    }

    function renderPortfolioChart() {
        const host = byId("portfolio-chart");
        host.replaceChildren();
        const points = state.history;
        if (!points.length) {
            setChartState("portfolio-chart", "No portfolio snapshots with reported values in this period.");
            return;
        }
        const width = 720;
        const height = 235;
        const margin = { top: 14, right: 16, bottom: 34, left: 66 };
        const plotWidth = width - margin.left - margin.right;
        const plotHeight = height - margin.top - margin.bottom;
        const values = points.map((point) => point.value);
        const minValue = Math.min(...values);
        const maxValue = Math.max(...values);
        const span = maxValue - minValue;
        const chartMin = Math.max(0, minValue - span * 0.12);
        const chartMax = maxValue + (span ? span * 0.12 : Math.max(maxValue * 0.1, 1));
        const yFor = (value) => margin.top + plotHeight - ((value - chartMin) / (chartMax - chartMin)) * plotHeight;
        const xFor = (index) => points.length === 1
            ? margin.left + plotWidth / 2
            : margin.left + index / (points.length - 1) * plotWidth;
        const svg = createSvg("svg", {
            class: "overview-svg",
            viewBox: `0 0 ${width} ${height}`,
            role: "img",
            "aria-label": `Portfolio value trend in ${state.selectedCurrency}`
        });
        for (let tick = 0; tick <= 3; tick += 1) {
            const value = chartMin + (chartMax - chartMin) * tick / 3;
            const y = yFor(value);
            svg.append(createSvg("line", {
                x1: margin.left, y1: y, x2: width - margin.right, y2: y, class: "chart-gridline"
            }));
            svgText(svg, margin.left - 8, y + 3, compactMoney(value, state.selectedCurrency), "end");
        }
        const coordinates = points.map((point, index) => `${xFor(index)},${yFor(point.value)}`);
        const linePath = `M ${coordinates.join(" L ")}`;
        const areaPath = `${linePath} L ${xFor(points.length - 1)},${margin.top + plotHeight} L ${xFor(0)},${margin.top + plotHeight} Z`;
        svg.append(createSvg("path", { d: areaPath, class: "chart-portfolio-area" }));
        svg.append(createSvg("path", { d: linePath, class: "chart-portfolio-line" }));
        points.forEach((point, index) => {
            const x = xFor(index);
            const y = yFor(point.value);
            svg.append(createSvg("circle", {
                cx: x, cy: y, r: 4, class: "chart-portfolio-point"
            }, `${formatDay(point.date)}: ${money(point.value, state.selectedCurrency)}`));
            if (points.length < 8 || index === 0 || index === points.length - 1 || index % 2 === 0) {
                const date = new Date(`${point.date}T00:00:00`);
                svgText(svg, x, height - 11, new Intl.DateTimeFormat("en", {
                    month: "short",
                    day: points.length <= 2 ? "numeric" : undefined
                }).format(date));
            }
        });
        host.append(svg);
    }

    function selectHistory() {
        // A point is only plotted when every position in it reports a market value,
        // so a partly valued snapshot never shows as a sudden drop.
        state.history = state.historyPoints
            .filter((point) => point.currencyCode === state.selectedCurrency
                && point.marketValue !== null
                && point.positionsWithMarketValue === point.positions)
            .map((point) => ({ date: point.date, value: Number(point.marketValue) }));
        renderPortfolioChart();
    }

    async function loadPortfolio(loadId, range) {
        const [dashboard, history] = await Promise.all([
            request(`${INVESTMENT_API}/holdings`),
            request(historyUrl(range))
        ]);
        if (loadId !== state.loadId) return;
        state.dashboard = dashboard;
        state.historyPoints = history || [];
        const currencies = (dashboard.totalsByCurrency || []).map((total) => total.currencyCode).filter(Boolean);
        if (!currencies.includes(state.selectedCurrency)) {
            state.selectedCurrency = currencies.includes("INR") ? "INR" : (currencies[0] || "");
        }
        const currencySelect = byId("portfolio-currency");
        currencySelect.replaceChildren();
        currencies.forEach((currency) => currencySelect.add(new Option(currency, currency)));
        currencySelect.value = state.selectedCurrency;
        currencySelect.disabled = currencies.length < 2;
        if (!currencies.length) {
            currencySelect.add(new Option("—", ""));
            currencySelect.disabled = true;
        }
        renderPerformance();
        selectHistory();
    }

    async function loadPeriod() {
        const loadId = ++state.loadId;
        const range = rangeFor(state.months);
        state.range = range;
        byId("overview-error").hidden = true;
        loadAnalytics(loadId, range);
        setChartState("cashflow-chart", "Loading cash-flow data…");
        setChartState("portfolio-chart", "Loading portfolio history…");
        byId("period-income").textContent = "…";
        byId("period-expenses").textContent = "…";
        byId("period-cashflow").textContent = "…";

        try {
            const summary = await request(summaryUrl(range));
            if (loadId !== state.loadId) return;
            state.summary = summary;
            renderMetrics();
        } catch (error) {
            if (loadId !== state.loadId) return;
            state.summary = null;
            ["period-income", "period-expenses", "period-cashflow"].forEach((id) => {
                byId(id).textContent = "—";
            });
            byId("savings-rate").textContent = "Income less expenses";
            setChartState("cashflow-chart", `Could not load cash flow: ${error.message}`);
            setChartState("expense-categories", "Spending insights unavailable.");
            setChartState("financial-pulse", "Financial insights unavailable.");
            byId("overview-error").textContent = `Cash-flow data could not be loaded: ${error.message}`;
            byId("overview-error").hidden = false;
        }

        try {
            await loadPortfolio(loadId, range);
        } catch (error) {
            if (loadId !== state.loadId) return;
            state.dashboard = null;
            state.history = [];
            state.historyPoints = [];
            byId("portfolio-value").textContent = "—";
            byId("portfolio-caption").textContent = "Portfolio data unavailable";
            byId("portfolio-gain").textContent = "—";
            byId("portfolio-return").textContent = "—";
            setChartState("portfolio-chart", `Could not load portfolio history: ${error.message}`);
            setChartState("allocation-list", "Portfolio allocation unavailable.");
            const errorBox = byId("overview-error");
            errorBox.textContent = `${errorBox.hidden ? "" : `${errorBox.textContent} `}Portfolio data could not be loaded: ${error.message}`;
            errorBox.hidden = false;
        }
    }

    // ---- Analytics -------------------------------------------------------------------

    function analyticsUrl(range) {
        const params = new URLSearchParams({ fromDate: range.from, toDate: range.to });
        return `/api/v1/analytics/overview?${params.toString()}`;
    }

    async function loadAnalytics(loadId, range) {
        ["income-change", "expense-change", "cashflow-change"].forEach((id) => { byId(id).hidden = true; });
        ["kpi-networth", "kpi-emergency", "kpi-essential", "kpi-investment-rate"].forEach((id) => {
            byId(id).textContent = "…";
        });
        setChartState("savings-chart", "Loading savings trend…");
        try {
            const analytics = await request(analyticsUrl(range));
            if (loadId !== state.loadId) return;
            state.analytics = analytics;
            renderAnalytics();
        } catch (error) {
            if (loadId !== state.loadId) return;
            state.analytics = null;
            ["kpi-networth", "kpi-emergency", "kpi-essential", "kpi-investment-rate"].forEach((id) => {
                byId(id).textContent = "—";
            });
            ["savings-chart", "spending-mix", "networth-breakdown", "movers", "sip-commitments"].forEach((id) =>
                setChartState(id, `Analytics unavailable: ${error.message}`));
        }
    }

    function renderAnalytics() {
        const analytics = state.analytics;
        renderComparison(analytics.comparison);
        renderKpis(analytics);
        renderSavingsChart(analytics.monthlySavingsRates || []);
        renderSpendingMix(analytics.spending);
        renderNetWorth(analytics.netWorth);
        renderMovers(analytics.movers);
        renderSipCommitments(analytics.investing);
    }

    /** Shows "▲ 8.2% vs 1 Jan – 9 Jun"; `upIsGood` decides the colour. */
    function setChange(id, change, upIsGood, comparison) {
        const node = byId(id);
        if (change === null || change === undefined) {
            node.hidden = true;
            return;
        }
        const value = Number(change);
        const arrow = value > 0 ? "▲" : value < 0 ? "▼" : "■";
        node.textContent = `${arrow} ${Math.abs(value).toFixed(1)}% vs previous period`;
        node.title = `Compared with ${formatDay(comparison.previousFromDate)} – ${formatDay(comparison.previousToDate)}`;
        node.classList.toggle("is-good", value !== 0 && (value > 0) === upIsGood);
        node.classList.toggle("is-bad", value !== 0 && (value > 0) !== upIsGood);
        node.hidden = false;
    }

    function renderComparison(comparison) {
        setChange("income-change", comparison.incomeChangePercent, true, comparison);
        setChange("expense-change", comparison.expenseChangePercent, false, comparison);
        setChange("cashflow-change", comparison.netCashFlowChangePercent, true, comparison);
    }

    function renderKpis(analytics) {
        const { netWorth, spending, investing } = analytics;
        byId("kpi-networth").textContent = money(Number(netWorth.totalInr), "INR");
        const other = (netWorth.otherCurrencyInvestments || [])
            .map((item) => money(Number(item.amount), item.currencyCode)).join(" + ");
        byId("kpi-networth-note").textContent = other
            ? `Plus ${other} in foreign holdings (not converted)`
            : "Bank, cash, deposits and INR investments today";

        const emergency = byId("kpi-emergency");
        emergency.classList.remove("is-warning", "is-good");
        if (netWorth.emergencyFundMonths === null) {
            emergency.textContent = "—";
            byId("kpi-emergency-note").textContent = "Needs a complete month of expenses in the period";
        } else {
            const months = Number(netWorth.emergencyFundMonths);
            emergency.textContent = `${months.toFixed(1)} months`;
            emergency.classList.add(months >= 6 ? "is-good" : months < 3 ? "is-warning" : "is-good");
            byId("kpi-emergency-note").textContent = months >= 6
                ? "Bank and cash cover 6+ months of spending"
                : months < 3 ? "Below the common 3–6 month guideline" : "Within the common 3–6 month guideline";
        }

        byId("kpi-essential").textContent = percentText(spending.essentialSharePercent);
        byId("kpi-essential-note").textContent = spending.essentialSharePercent === null
            ? "No expenses in this period"
            : `Avg daily spend ${money(Number(spending.averageDailyExpense), "INR")} over ${spending.days} days`;

        byId("kpi-investment-rate").textContent = percentText(investing.investmentRatePercent);
        byId("kpi-investment-note").textContent = investing.investmentRatePercent === null
            ? "Needs running INR SIPs and a complete month of income"
            : "Monthly INR SIPs as a share of average monthly income";
    }

    function renderSavingsChart(months) {
        const host = byId("savings-chart");
        host.replaceChildren();
        const rated = months.filter((month) => month.savingsRate !== null);
        if (!rated.length) {
            setChartState("savings-chart", "No income recorded in this period, so there is no savings rate to show.");
            return;
        }
        const width = 1000;
        const height = 170;
        const margin = { top: 18, right: 14, bottom: 28, left: 44 };
        const plotWidth = width - margin.left - margin.right;
        const plotHeight = height - margin.top - margin.bottom;
        const values = rated.map((month) => Number(month.savingsRate));
        const maxValue = Math.max(100, ...values);
        const minValue = Math.min(0, ...values);
        const yFor = (value) => margin.top + (maxValue - value) / (maxValue - minValue) * plotHeight;
        const svg = createSvg("svg", {
            class: "overview-svg",
            viewBox: `0 0 ${width} ${height}`,
            role: "img",
            "aria-label": "Monthly savings rate"
        });
        [minValue, 0, 50, maxValue].filter((v, i, all) => all.indexOf(v) === i).forEach((tick) => {
            svg.append(createSvg("line", {
                x1: margin.left, y1: yFor(tick), x2: width - margin.right, y2: yFor(tick),
                class: tick === 0 ? "chart-zero-line" : "chart-gridline"
            }));
            svgText(svg, margin.left - 8, yFor(tick) + 3, `${Math.round(tick)}%`, "end");
        });
        const groupWidth = plotWidth / months.length;
        const barWidth = Math.min(46, groupWidth * 0.5);
        months.forEach((month, index) => {
            const center = margin.left + groupWidth * (index + 0.5);
            const label = `${monthLabel(month.month)}${month.partial ? "*" : ""}`;
            svgText(svg, center, height - 9, label);
            if (month.savingsRate === null) return;
            const value = Number(month.savingsRate);
            const top = Math.min(yFor(value), yFor(0));
            const barHeight = Math.max(1, Math.abs(yFor(value) - yFor(0)));
            const classes = ["chart-bar-savings", value < 0 ? "is-negative" : "", month.partial ? "is-partial" : ""]
                .filter(Boolean).join(" ");
            svg.append(createSvg("rect", {
                x: center - barWidth / 2, y: top, width: barWidth, height: barHeight, rx: 3, class: classes
            }, `${monthLabel(month.month)}${month.partial ? " (month to date)" : ""}: ${value.toFixed(1)}% saved`));
            const text = svgText(svg, center, value < 0 ? top + barHeight + 11 : top - 5, `${value.toFixed(0)}%`);
            text.setAttribute("class", "chart-value");
        });
        svg.append(createSvg("line", {
            x1: margin.left, y1: yFor(20), x2: width - margin.right, y2: yFor(20), class: "chart-target-line"
        }, "20% savings target"));
        host.append(svg);
        const partial = months.some((month) => month.partial);
        const complete = rated.filter((month) => !month.partial);
        const below = complete.filter((month) => Number(month.savingsRate) < 20).length;
        let verdict = "";
        if (complete.length && below) {
            verdict = ` ${below} of ${complete.length} complete month${complete.length === 1 ? "" : "s"} fell below the 20% target.`;
        } else if (complete.length) {
            verdict = complete.length === 1
                ? " The complete month met the 20% target."
                : ` All ${complete.length} complete months met the 20% target.`;
        }
        byId("savings-trend-description").textContent =
            `Share of each month's income left after expenses.${verdict}${partial ? " * month to date." : ""}`;
    }

    function listRow(container, className, nameText, subText, rightNode) {
        const row = document.createElement("div");
        row.className = className;
        const name = document.createElement("div");
        name.className = className === "sip-row" ? "sip-name" : "mover-name";
        const strong = document.createElement("strong");
        strong.textContent = nameText;
        const sub = document.createElement("span");
        sub.textContent = subText;
        name.append(strong, sub);
        row.append(name, rightNode);
        container.append(row);
    }

    function barRow(container, label, valueText, percent, fillClass) {
        const row = document.createElement("div");
        row.className = "allocation-row";
        const top = document.createElement("div");
        top.className = "allocation-top";
        const name = document.createElement("span");
        name.textContent = label;
        const value = document.createElement("strong");
        value.textContent = valueText;
        top.append(name, value);
        const track = document.createElement("div");
        track.className = "allocation-track";
        const fill = document.createElement("div");
        fill.className = `allocation-fill ${fillClass || ""}`;
        fill.style.width = `${Math.max(0, Math.min(100, percent))}%`;
        track.append(fill);
        row.append(top, track);
        container.append(row);
    }

    function miniHeading(container, text) {
        const heading = document.createElement("p");
        heading.className = "mini-heading";
        heading.textContent = text;
        container.append(heading);
    }

    function renderSpendingMix(spending) {
        const container = byId("spending-mix");
        container.replaceChildren();
        if (spending.essentialSharePercent === null) {
            setChartState("spending-mix", "No expenses in this period.");
            return;
        }
        const needs = Number(spending.essentialSharePercent);
        const bar = document.createElement("div");
        bar.className = "split-bar";
        bar.setAttribute("role", "img");
        bar.setAttribute("aria-label", `Needs ${needs.toFixed(1)}%, wants ${(100 - needs).toFixed(1)}%`);
        const needsPart = document.createElement("span");
        needsPart.className = "split-needs";
        needsPart.style.width = `${needs}%`;
        const wantsPart = document.createElement("span");
        wantsPart.className = "split-wants";
        wantsPart.style.width = `${100 - needs}%`;
        bar.append(needsPart, wantsPart);
        const legend = document.createElement("div");
        legend.className = "split-legend";
        [["split-needs", "Needs", spending.essentialExpense, needs],
            ["split-wants", "Wants", spending.discretionaryExpense, 100 - needs]].forEach(([cls, label, amount, share]) => {
            const item = document.createElement("span");
            const swatch = document.createElement("i");
            swatch.className = cls;
            const value = document.createElement("strong");
            value.textContent = `${money(Number(amount), "INR")} · ${share.toFixed(1)}%`;
            item.append(swatch, document.createTextNode(`${label} `), value);
            legend.append(item);
        });
        container.append(bar, legend);

        miniHeading(container, "Paid with");
        const methods = document.createElement("div");
        methods.className = "allocation-list";
        (spending.paymentMethods || []).slice(0, 4).forEach((method) => {
            barRow(methods, method.method === "UPI" ? "UPI" : humanize(method.method), `${money(Number(method.amount), "INR")} · ${percentText(method.sharePercent)}`,
                Number(method.sharePercent), "method-fill");
        });
        container.append(methods);

        if (spending.largestExpense) {
            const box = document.createElement("div");
            box.className = "highlight-box";
            const caption = document.createElement("span");
            caption.textContent = "Largest single expense";
            const amount = document.createElement("strong");
            amount.textContent = money(Number(spending.largestExpense.amount), "INR");
            const detail = document.createElement("span");
            detail.textContent = `${spending.largestExpense.description} · ${humanize(spending.largestExpense.category)} · ${formatDay(spending.largestExpense.transactionDate)}`;
            box.append(caption, amount, detail);
            container.append(box);
        }
    }

    function renderNetWorth(netWorth) {
        const container = byId("networth-breakdown");
        container.replaceChildren();
        const total = Number(netWorth.totalInr);
        const parts = [
            ["Bank accounts", netWorth.bankBalance],
            ["Cash", netWorth.cashBalance],
            ["Fixed deposits", netWorth.fixedDeposits],
            ["Investments (INR)", netWorth.investmentsInr]
        ].filter(([, value]) => value !== null && Number(value) !== 0);
        if (!parts.length || total <= 0) {
            setChartState("networth-breakdown", "No balances or holdings recorded yet.");
            return;
        }
        parts.forEach(([label, value]) => {
            const amount = Number(value);
            barRow(container, label, `${money(amount, "INR")} · ${(amount / total * 100).toFixed(1)}%`,
                amount / total * 100);
        });
        if (netWorth.investmentsInr === null) {
            miniHeading(container, "Some INR holdings have no market value, so investments are left out of the total.");
        }
        (netWorth.otherCurrencyInvestments || []).forEach((item) => {
            miniHeading(container, `Plus ${money(Number(item.amount), item.currencyCode)} in ${item.currencyCode} holdings, not converted`);
        });
    }

    function renderMovers(movers) {
        const container = byId("movers");
        container.replaceChildren();
        if (!movers.gainers.length && !movers.losers.length) {
            setChartState("movers", "No holdings with both cost and market value yet.");
            return;
        }
        const group = (title, items) => {
            if (!items.length) return;
            const wrapper = document.createElement("div");
            wrapper.className = "mover-group";
            miniHeading(wrapper, title);
            items.forEach((item) => {
                const right = document.createElement("div");
                right.className = "mover-return";
                const pct = document.createElement("strong");
                const value = Number(item.returnPercent);
                pct.textContent = `${value >= 0 ? "+" : ""}${value.toFixed(2)}%`;
                pct.className = value >= 0 ? "is-positive" : "is-negative";
                const gain = document.createElement("span");
                gain.textContent = `${Number(item.gain) >= 0 ? "+" : ""}${money(Number(item.gain), item.currencyCode)}`;
                right.append(pct, gain);
                listRow(wrapper, "mover-row", item.symbol,
                    `${item.assetName || humanize(item.assetType)} · ${percentText(item.portfolioSharePercent)} of ${item.currencyCode} portfolio`,
                    right);
            });
            container.append(wrapper);
        };
        group("Top performers", movers.gainers);
        group("Weakest performers", movers.losers);
        if (movers.largestPosition && Number(movers.largestPosition.portfolioSharePercent) >= 25) {
            const box = document.createElement("div");
            box.className = "highlight-box";
            box.textContent = `Concentration: ${movers.largestPosition.symbol} is ${percentText(movers.largestPosition.portfolioSharePercent)} of your ${movers.largestPosition.currencyCode} portfolio.`;
            container.append(box);
        }
    }

    function renderSipCommitments(investing) {
        const container = byId("sip-commitments");
        container.replaceChildren();
        if (!investing.activePlans) {
            setChartState("sip-commitments", "No running SIP plans.");
            return;
        }
        const summary = document.createElement("div");
        summary.className = "sip-summary";
        const plans = document.createElement("span");
        plans.textContent = `${investing.activePlans} running plan${investing.activePlans === 1 ? "" : "s"}`;
        summary.append(plans);
        (investing.monthlyCommitments || []).forEach((item) => {
            const chip = document.createElement("span");
            chip.textContent = `${money(Number(item.amount), item.currencyCode)} / month`;
            summary.append(chip);
        });
        container.append(summary);
        miniHeading(container, "Due in the next 30 days");
        if (!investing.upcomingInstalments.length) {
            const empty = document.createElement("p");
            empty.className = "category-empty";
            empty.textContent = "No instalments due in the next 30 days.";
            container.append(empty);
            return;
        }
        investing.upcomingInstalments.forEach((item) => {
            const due = document.createElement("div");
            due.className = "sip-due";
            due.textContent = money(Number(item.amount), item.currencyCode);
            const when = document.createElement("small");
            when.textContent = formatDay(item.dueDate);
            due.append(when);
            listRow(container, "sip-row", item.schemeName, item.currencyCode === "INR" ? "Mutual fund SIP" : `${item.currencyCode} plan`, due);
        });
    }

    function bindEvents() {
        document.querySelectorAll("[data-period]").forEach((button) => {
            button.addEventListener("click", () => {
                state.months = Number(button.dataset.period);
                document.querySelectorAll("[data-period]").forEach((item) => {
                    const selected = item === button;
                    item.classList.toggle("is-selected", selected);
                    item.setAttribute("aria-pressed", String(selected));
                });
                loadPeriod();
            });
        });
        byId("portfolio-currency").addEventListener("change", (event) => {
            state.selectedCurrency = event.target.value;
            renderPerformance();
            selectHistory();
        });

        const sidebar = byId("app-sidebar");
        const backdrop = document.querySelector(".sidebar-backdrop");
        const menuButton = document.querySelector(".mobile-menu-button");
        if (sidebar && backdrop && menuButton) {
            const close = () => {
                sidebar.classList.remove("is-open");
                backdrop.classList.remove("is-visible");
                menuButton.setAttribute("aria-expanded", "false");
            };
            menuButton.setAttribute("aria-expanded", "false");
            menuButton.addEventListener("click", () => {
                const open = sidebar.classList.toggle("is-open");
                backdrop.classList.toggle("is-visible", open);
                menuButton.setAttribute("aria-expanded", String(open));
            });
            backdrop.addEventListener("click", close);
        }
    }

    bindEvents();
    loadPeriod();
})();
