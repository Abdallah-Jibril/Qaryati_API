import {errorMessage, fieldErrors} from "./api.mjs";
import {label, number, t} from "./i18n.mjs";

const icons = {
    tree: '<path d="M12 22v-9M12 16C6 16 3 13 3 7c5 0 9 2 9 7M12 13c0-5 3-8 9-9 0 6-3 9-9 9M5 21h14"/>',
    search: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4.5 4.5"/>',
    pin: '<path d="M20 10c0 5.4-8 11-8 11S4 15.4 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.6"/>',
    map: '<path d="m3 6 6-3 6 3 6-3v15l-6 3-6-3-6 3V6Zm6-3v15m6-12v15"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    compass: '<circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2.1 4.9-4.9 2.1 2.1-4.9 4.9-2.1Z"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19m0-14-1.5 1.5m-11 11L5 19"/>',
    moon: '<path d="M20.4 14.2A8.5 8.5 0 0 1 9.8 3.6a8.6 8.6 0 1 0 10.6 10.6Z"/>',
    login: '<path d="M10 4h8a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-8M4 12h10m-4-4 4 4-4 4"/>',
    close: '<path d="m6 6 12 12M18 6 6 18"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    file: '<path d="M6 3h8l4 4v14H6V3Zm8 0v5h4M9 13h6m-6 4h6"/>',
    people: '<circle cx="9" cy="8" r="3"/><path d="M3 20v-2a6 6 0 0 1 12 0v2m3-16a3 3 0 0 1 0 6m-1 4a5 5 0 0 1 4 5v1"/>',
    bell: '<path d="M4 16h16l-2-3V9A6 6 0 0 0 6 9v4l-2 3Zm6 4a2 2 0 0 0 4 0"/>',
    grid: '<rect x="4" y="4" width="6" height="6" rx="1"/><rect x="14" y="4" width="6" height="6" rx="1"/><rect x="4" y="14" width="6" height="6" rx="1"/><rect x="14" y="14" width="6" height="6" rx="1"/>',
    download: '<path d="M12 4v11m-4-4 4 4 4-4M5 16v4h14v-4"/>',
    check: '<path d="m5 12 4 4L19 6"/>',
    chevron: '<path d="m7 10 5 5 5-5"/>',
    mail: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m4 7 8 6 8-6"/>',
    edit: '<path d="m14 5 5 5M4 20l4-1 12-12a2 2 0 0 0-3-3L5 16l-1 4Z"/>',
    shield: '<path d="M12 22s7-3 7-10V5l-7-3-7 3v7c0 7 7 10 7 10Z"/><path d="m9 12 2 2 4-4"/>',
    unlock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 7.5-2M12 15v2"/>',
};

/** Returns the local SVG markup for a named interface icon. */
export function icon(name, size = 20) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor"
        stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${icons[name]}</svg>`;
}

/** Escapes values interpolated into HTML text or quoted attributes. */
export function e(value) {
    return String(value ?? "").replace(/[&<>"']/g, char => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
    })[char]);
}

/** Builds escaped select options and marks the current value. */
export function options(items, selected) {
    return items.map(item => {
        const [value, text] = Array.isArray(item) ? item : [item, label(item)];
        return `<option value="${e(value)}" ${value === selected ? "selected" : ""}>${e(text)}</option>`;
    }).join("");
}

/** Builds a labeled select control from the supplied options. */
export function select(text, name, items, selected, required = false) {
    return `<label>${text}<span class="select-control"><select name="${name}" ${required ? "required" : ""}>${options(items, selected)}</select>${icon("chevron", 17)}</span></label>`;
}

/** Builds a labeled input with trusted attribute markup from the view. */
export function input(text, name, attributes = "") {
    return `<label>${text}<input name="${name}" ${attributes}></label>`;
}

/** Builds a labeled textarea with trusted attribute markup from the view. */
export function textarea(text, name, attributes = "") {
    return `<label>${text}<textarea name="${name}" ${attributes}></textarea></label>`;
}

/** Reads successful form controls from the submitted form. */
export function fields(form) {
    return Object.fromEntries([...new FormData(form)].map(([key, value]) => [key, String(value).trim()]));
}

/** Drops empty form values so optional request fields can be omitted. */
export function present(values) {
    return Object.fromEntries(Object.entries(values).filter(([, value]) => value !== "" && value != null));
}

/** Displays a localized status with its matching color treatment. */
export function badge(value) {
    const colors = {ACTIVE: "green", ACCEPTED: "green", APPROVED: "green", PUBLISHED: "green", RESOLVED: "green",
        REJECTED: "red", SUSPENDED: "red", DISABLED: "red", SUBMITTED: "amber", OPEN: "amber", PENDING: "amber", IN_REVIEW: "amber"};
    return `<span class="badge ${colors[value] || ""}">${e(label(value))}</span>`;
}

/** Provides a status message while a view waits for data. */
export function loading() {
    return `<div class="message" role="status"><span class="spinner"></span>${t("جاري التحميل", "Loading")}</div>`;
}

/** Renders the empty-state message for a list or dialog. */
export function empty(text = t("ما في نتائج لهالفلاتر.", "No results match these filters.")) {
    return `<div class="message">${icon("file")}${e(text)}</div>`;
}

/** Renders a localized message for an unsuccessful request. */
export function failure(error) {
    return `<div class="message error" role="alert">${e(errorMessage(error))}</div>`;
}

/** Renders pagination controls for the current result page. */
export function rows(container, page, changePage) {
    const {totalPages = 0, totalElements = 0} = page;
    const index = page.page ?? page.number ?? 0;
    container.innerHTML = `<span>${number(totalElements)} ${t("نتيجة", "results")}</span>
        <div class="pager-controls">
            <button type="button" class="btn small secondary" data-page="${index - 1}" ${index <= 0 ? "disabled" : ""}>${t("السابق", "Previous")}</button>
            <span>${number(index + 1)} / ${number(Math.max(totalPages, 1))}</span>
            <button type="button" class="btn small secondary" data-page="${index + 1}" ${index + 1 >= totalPages ? "disabled" : ""}>${t("التالي", "Next")}</button>
        </div>`;
    container.querySelectorAll("[data-page]").forEach(button => {
        button.onclick = () => changePage(Number(button.dataset.page));
    });
}

const dialog = document.querySelector("#dialog");
let dialogVersion = 0;

/** Replaces the dialog content and lets asynchronous views ignore an outdated response. */
export function dialogView(title, content, wide = false) {
    const version = ++dialogVersion;
    dialog.classList.toggle("wide", wide);
    dialog.setAttribute("aria-labelledby", "dialog-title");
    dialog.innerHTML = `<div class="dialog-heading"><h2 id="dialog-title">${e(title)}</h2>
        <form method="dialog"><button class="icon-btn" aria-label="${t("إغلاق", "Close")}">${icon("close")}</button></form></div>
        <div class="dialog-body">${content}</div>`;
    if (!dialog.open) dialog.showModal();
    return {body: dialog.querySelector(".dialog-body"), active: () => dialog.open && dialogVersion === version};
}

/** Closes the active dialog and releases its content. */
export function closeDialog() {
    dialogVersion++;
    if (dialog.open) dialog.close();
}

let noticeTimer;
/** Displays a transient message through the site's live region. */
export function notify(message) {
    const node = document.querySelector("#notice");
    node.textContent = message;
    node.hidden = false;
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => { node.hidden = true; }, 5000);
}

/** Keeps field errors visible and disables duplicate form submissions. */
export function formAction(form, action) {
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const button = event.submitter || form.querySelector('[type="submit"]');
        const error = form.querySelector("[data-error]");
        if (button) button.disabled = true;
        if (error) error.hidden = true;
        try {
            await action(form, event.submitter);
        } catch (problem) {
            if (!error) return notify(errorMessage(problem));
            error.textContent = [errorMessage(problem), ...fieldErrors(problem)].join("\n");
            error.hidden = false;
        } finally {
            if (button) button.disabled = false;
        }
    });
}

/** Provides the alert container used to surface form validation errors. */
export const formError = '<p class="form-error" data-error role="alert" hidden></p>';
