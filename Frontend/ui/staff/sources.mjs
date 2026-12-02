import {apiPath, request} from "../core/api.mjs";
import {label, t} from "../core/i18n.mjs";
import {dialogView, e, empty, failure, icon, input, loading, present, select} from "../core/ui.mjs";
import {actionDialog, facts} from "./workspace-ui.mjs";

const PATH = "/api/v1/reference/sources";
const TYPES = () => [["BOOK", t("كتاب", "Book")], ["OFFICIAL_REPORT", t("تقرير رسمي", "Official report")],
    ["RESEARCH_PAPER", t("بحث", "Research paper")], ["ARCHIVE", t("أرشيف", "Archive")],
    ["WEBSITE", t("موقع", "Website")], ["NEWS_ARTICLE", t("مقال إخباري", "News article")],
    ["ORAL_HISTORY", t("تاريخ شفوي", "Oral history")], "OTHER"];
const AUTHORITIES = () => [["OFFICIAL", t("رسمي", "Official")], ["ACADEMIC", t("أكاديمي", "Academic")],
    ["LOCAL_INSTITUTION", t("مؤسسة محلية", "Local institution")], ["NEWS", t("إخباري", "News")],
    ["COMMUNITY", t("مجتمعي", "Community")], ["PERSONAL", t("شخصي", "Personal")],
    ["UNKNOWN", t("غير محدّد", "Unknown")]];

/** Mounts the source catalog with its filters and permitted maintenance actions. */
export async function sources(container) {
    container.innerHTML = loading();
    try {
        const items = await request(PATH);
        if (!container.isConnected) return;
        container.innerHTML = `<section class="table-card"><div class="table-tools">
            <button class="btn primary" type="button" data-add>${icon("plus", 18)}${t("أضف مصدرًا", "Add source")}</button>
            </div><div class="source-list">${items.length ? items.map((item, index) =>
                `<button type="button" class="village-row" data-source="${index}">
                    <span class="village-icon">${icon("file", 18)}</span><span><strong dir="auto">${e(item.title)}</strong>
                        <span class="muted">${e(item.author || item.publisher || label(item.type))}</span></span>
                </button>`).join("") : empty()}</div></section>`;
        const refresh = () => sources(container);
        container.querySelector("[data-add]").onclick = () => editSource(null, refresh);
        container.querySelectorAll("[data-source]").forEach(button => {
            button.onclick = () => openSource(items[button.dataset.source], refresh);
        });
    } catch (error) {
        if (container.isConnected) container.innerHTML = failure(error);
    }
}

/** Reads the selected source and opens its details. */
async function openSource(item, refresh) {
    const view = dialogView(item.title, loading());
    try {
        const source = await request(apiPath(item._links?.self, PATH + "/" + encodeURIComponent(item.id)));
        if (!view.active()) return;
        view.body.innerHTML = `${facts([[t("النوع", "Type"), new Map(TYPES().filter(Array.isArray)).get(source.type) || label(source.type)],
            [t("المؤلف", "Author"), source.author], [t("الناشر", "Publisher"), source.publisher],
            [t("سنة النشر", "Publication year"), source.publicationYear], [t("الرابط", "URL"), source.url],
            [t("ملاحظات", "Notes"), source.notes]])}
            <button class="btn primary" type="button" data-edit>${t("عدّل المصدر", "Edit source")}</button>`;
        view.body.querySelector("[data-edit]").onclick = () => editSource(source, refresh);
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

/** Opens the form for creating or updating source metadata. */
function editSource(source, refresh) {
    const value = source || {};
    actionDialog({
        title: source ? t("عدّل المصدر", "Edit source") : t("أضف مصدرًا", "Add source"),
        fieldsHtml: input(t("العنوان", "Title"), "title", `required maxlength="100" value="${e(value.title)}"`) +
            select(t("النوع", "Type"), "type", TYPES(), value.type || "BOOK", true) +
            select(t("الجهة", "Authority"), "authorityType", AUTHORITIES(), value.authorityType || "UNKNOWN", true) +
            input(t("المؤلف", "Author"), "author", `maxlength="100" value="${e(value.author)}"`) +
            input(t("الناشر", "Publisher"), "publisher", `maxlength="100" value="${e(value.publisher)}"`) +
            input(t("سنة النشر", "Publication year"), "publicationYear", `type="number" min="1000" max="2200" value="${e(value.publicationYear)}"`) +
            input(t("الرابط", "URL"), "url", `type="url" dir="ltr" value="${e(value.url)}"`) +
            `<label>${t("ملاحظات", "Notes")}<textarea name="notes" rows="3">${e(value.notes)}</textarea></label>`,
        refresh,
        perform: ({publicationYear, ...data}) => request(source ? PATH + "/" + encodeURIComponent(source.id) : PATH, {
            method: source ? "PUT" : "POST",
            body: present({...data, publicationYear: publicationYear ? Number(publicationYear) : undefined}),
        }),
    });
}
