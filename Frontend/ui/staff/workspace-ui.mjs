import {request} from "../core/api.mjs";
import {date, label, number, t} from "../core/i18n.mjs";
import {closeDialog, dialogView, e, empty, failure, fields, formAction, formError, icon, loading, notify, rows} from "../core/ui.mjs";

/** Default number of rows per staff-list request. */
export const PAGE_SIZE = 12;
/** Creates the localized option representing a cleared filter. */
export const ALL = () => ["", t("الكل", "All")];
/** Returns the save label in the active language. */
export const SAVE = () => t("احفظ التعديل", "Save changes");

/** Displays a dashboard count with an optional link to its queue. */
export function stat(symbol, heading, count, tab) {
    const content = `<div class="stat-top"><span class="section-icon">${icon(symbol, 21)}</span>
        ${tab ? icon("chevron", 16) : ""}</div>
        <strong>${number(count)}</strong><span class="stat-label">${e(heading)}</span>`;
    return tab
        ? `<a class="stat" data-symbol="${symbol}" href="#staff/${tab}">${content}</a>`
        : `<div class="stat" data-symbol="${symbol}">${content}</div>`;
}

/** Builds a link from the dashboard to a staff workflow. */
export function shortcut(symbol, heading, description, tab) {
    return `<a class="shortcut" href="#staff/${tab}"><span class="section-icon">${icon(symbol)}</span>
        <div><strong>${e(heading)}</strong><p>${e(description)}</p></div>${icon("chevron", 16)}</a>`;
}

/** Loads a short list from an existing staff queue and links to its full view. */
export async function dashboardFeed(container, {title, iconName, tab, path, query, emptyText, render}) {
    container.innerHTML = `<section class="panel dashboard-feed">
        <div class="dashboard-feed-heading"><h2>${icon(iconName, 19)}${title}</h2>
            <a class="btn small text-btn" href="#staff/${tab}">${t("عرض الكل", "View all")}</a>
        </div>
        <div class="dashboard-feed-body" aria-live="polite">${loading()}</div>
    </section>`;
    const body = container.querySelector(".dashboard-feed-body");
    try {
        const page = await request(path, {query: {...query, size: 4}});
        if (!body.isConnected) return;
        body.innerHTML = page.content.length
            ? `<ul>${page.content.map(render).join("")}</ul>` : empty(emptyText);
    } catch (error) {
        if (body.isConnected) body.innerHTML = failure(error);
    }
}

/** Displays the latest events visible to the active staff session. */
export function recentActivity(container) {
    return dashboardFeed(container, {
        title: t("آخر العمليات", "Recent activity"), iconName: "clock", tab: "audit", path: "/api/v1/audit-logs",
        emptyText: t("ما في عمليات مسجّلة حاليًا.", "No activity has been recorded yet."),
        render: event => `<li><span class="dashboard-entry">
            <strong dir="auto">${e(label(event.action).replaceAll("_", " "))}</strong>
            <span class="muted">${e(label(event.actorRole || event.actorType))}</span></span>${timeCell(event.occurredAt)}</li>`,
    });
}

/** Shared filter and pagination behavior for staff lists. */
export function tableView(container, {path, filters = "", actions = "", headings, cells, open, afterPage}, transforms = {}) {
    container.innerHTML = `
        <section class="table-card">
            <div class="table-tools"${filters || actions ? "" : " hidden"}>
                <form class="filter-form"${filters ? "" : " hidden"}>${filters}
                    ${filters ? `<button type="submit" class="btn secondary">${icon("search", 17)}${t("طبّق الفلاتر", "Apply filters")}</button>` : ""}
                </form><div class="action-row" data-actions${actions ? "" : " hidden"}>${actions}</div>
            </div>
            <div data-list aria-live="polite">${loading()}</div>
            <div class="pager" data-pager></div>
        </section>`;
    const form = container.querySelector("form");
    const list = container.querySelector("[data-list]");
    const pager = container.querySelector("[data-pager]");
    const toolbar = container.querySelector("[data-actions]");
    let page = 0;
    const readFilters = () => Object.fromEntries(Object.entries(fields(form))
        .map(([key, value]) => [key, transforms[key] ? transforms[key](value) : value]));
    let appliedFilters = readFilters();
    let currentRequest;

    async function load() {
        currentRequest?.abort();
        currentRequest = new AbortController();
        const signal = currentRequest.signal;
        list.setAttribute("aria-busy", "true");
        list.innerHTML = loading();
        pager.innerHTML = "";
        const exportButton = toolbar.querySelector("[data-export]");
        if (exportButton) exportButton.disabled = true;
        try {
            const result = await request(path, {query: {...appliedFilters, page, size: PAGE_SIZE}, signal});
            if (signal.aborted || !list.isConnected) return;
            list.innerHTML = result.content.length ? `<div class="table-scroll"><table class="staff-table" role="table">
                <thead role="rowgroup"><tr role="row">${headings.map(heading => `<th scope="col" role="columnheader">${e(heading)}</th>`).join("")}
                ${open ? `<th scope="col" role="columnheader" class="table-action">${t("التفاصيل", "Details")}</th>` : ""}</tr></thead>
                <tbody role="rowgroup">${result.content.map((row, index) => `<tr role="row">
                    ${cells(row).map((cell, column) => `<td role="cell"><span class="table-cell-label" aria-hidden="true">${e(headings[column])}</span><div>${cell}</div></td>`).join("")}
                    ${open ? `<td class="table-action" role="cell"><button class="btn small secondary" type="button" data-row="${index}">${t("اعرض", "Open")}${icon("chevron", 14)}</button></td>` : ""}
                </tr>`).join("")}</tbody>
            </table></div>` : empty();
            list.querySelectorAll("[data-row]").forEach(button => {
                button.onclick = () => open(result.content[button.dataset.row], load);
            });
            rows(pager, result, index => { page = index; load(); });
            afterPage?.(result, toolbar, {...appliedFilters});
        } catch (error) {
            if (!signal.aborted && list.isConnected) list.innerHTML = failure(error);
        } finally {
            if (!signal.aborted) list.removeAttribute("aria-busy");
        }
    }
    form.onsubmit = event => {
        event.preventDefault();
        appliedFilters = readFilters();
        page = 0;
        load();
    };
    load();
    return {toolbar, refresh: load};
}

/** Renders label-value pairs as a description list. */
export function facts(entries) {
    return `<dl class="facts">${entries.filter(([, value]) => value !== "" && value != null)
        .map(([title, value]) => `<div><dt>${e(title)}</dt><dd dir="auto">${e(value)}</dd></div>`).join("")}</dl>`;
}

/** Formats a timestamp for a staff table or dashboard. */
export function timeCell(value) {
    return `<time>${e(date(value))}</time>`;
}

/** Formats strings and structured values for display in staff details. */
export function valueText(value) {
    if (value == null) return "—";
    if (typeof value === "object") return JSON.stringify(value, null, 2);
    return String(value);
}

/** Wraps supplied fields in the shared submit and error layout. */
export function operationForm(fieldsHtml, submitLabel, {danger = false} = {}) {
    return `<form class="form-grid">${fieldsHtml}${formError}
        <div class="form-actions"><button type="submit" class="btn ${danger ? "danger" : "primary"}">${submitLabel}</button></div></form>`;
}

/** Opens a staff action dialog and refreshes the view after a successful request. */
export function actionDialog({title, fieldsHtml, submit = SAVE(), danger = false, perform, refresh}) {
    const view = dialogView(title, operationForm(fieldsHtml, submit, {danger}));
    formAction(view.body.querySelector("form"), async form => {
        await perform(fields(form));
        if (view.active()) closeDialog();
        notify(t("تم حفظ العملية بنجاح.", "Changes saved successfully."));
        refresh?.();
    });
}
