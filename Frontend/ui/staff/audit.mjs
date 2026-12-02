import {apiPath, errorMessage, request} from "../core/api.mjs";
import {label, t} from "../core/i18n.mjs";
import {dialogView, e, icon, input, notify, select} from "../core/ui.mjs";
import {ALL, facts, tableView, timeCell} from "./workspace-ui.mjs";

const PATH = "/api/v1/audit-logs";
const EXPORT = PATH + "/export";

/** Displays audit filters and export actions appropriate to the active staff role. */
export function audit(container, role) {
    tableView(container, {
        path: PATH,
        filters: input(t("رمز العملية", "Action code"), "action", 'pattern="[A-Z][A-Z0-9_]{0,59}" dir="ltr" maxlength="60"') +
            input(t("معرّف القرية", "Village ID"), "villageId", 'dir="ltr"') +
            input(t("من", "From"), "from", 'type="date"') +
            input(t("إلى", "To"), "to", 'type="date"') +
            (role === "ADMIN" ? select(t("الدور", "Role"), "role", [ALL(), "ADMIN", "EDITOR", "REVISOR"], "") +
                input(t("معرّف الموظف", "Staff ID"), "actorId", 'dir="ltr"') : ""),
        actions: `<button class="btn primary" type="button" data-export disabled>${icon("download", 18)}${t("صدّر Excel", "Export Excel")}</button>`,
        headings: [t("العملية", "Action"), t("الدور", "Role"), t("النتيجة", "Outcome"), t("التاريخ", "Time")],
        cells: item => [`<strong dir="auto">${e(item.action)}</strong>`, e(label(item.actorRole || item.actorType)), e(label(item.outcome)), timeCell(item.occurredAt)],
        open: item => dialogView(t("تفاصيل العملية", "Event details"),
            facts([[t("العملية", "Action"), item.action], [t("الموظف", "Actor"), item.actorId],
                [t("القرية", "Village"), item.villageId], [t("النتيجة", "Outcome"), item.outcome],
                [t("نوع السجل", "Resource type"), item.resourceType], [t("معرّف السجل", "Resource ID"), item.resourceId]])),
        afterPage: (page, toolbar) => {
            const button = toolbar.querySelector("[data-export]");
            button.disabled = button.hasAttribute("aria-busy");
            button.onclick = () => download(button, apiPath(page._links?.export, EXPORT));
        },
    }, {
        from: value => value ? new Date(value + "T00:00:00").toISOString() : "",
        to: value => value ? new Date(value + "T23:59:59.999").toISOString() : "",
    });
}

/** Downloads the filtered audit workbook returned by the API and releases the temporary URL. */
async function download(button, path) {
    const label = button.innerHTML;
    button.disabled = true;
    button.setAttribute("aria-busy", "true");
    button.textContent = t("جارٍ تجهيز Excel…", "Preparing Excel…");
    try {
        const response = await request(path, {download: true});
        const file = URL.createObjectURL(await response.blob());
        const link = document.createElement("a");
        link.href = file;
        link.download = "qaryati-audit-logs.xlsx";
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(file), 1000);
        notify(t("تم تجهيز ملف Excel للتنزيل.", "Your Excel file is ready to download."));
    } catch (error) {
        notify(errorMessage(error));
    } finally {
        button.innerHTML = label;
        button.removeAttribute("aria-busy");
        button.disabled = false;
    }
}
