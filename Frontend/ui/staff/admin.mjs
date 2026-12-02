import {apiPath, request} from "../core/api.mjs";
import {date, label, number, t} from "../core/i18n.mjs";
import {badge, closeDialog, dialogView, e, failure, fields, formAction, icon, input, loading, notify, present, select, textarea} from "../core/ui.mjs";
import {actionDialog, ALL, dashboardFeed, facts, operationForm, recentActivity, SAVE, shortcut, stat, tableView, timeCell} from "./workspace-ui.mjs";
import {VILLAGES} from "../visitor/catalog.mjs";

const SUGGESTIONS = "/api/v1/admin/new-village-suggestions";
const USERS = "/api/v1/admin/users";
const ALERTS = "/api/v1/admin/alerts";
const STAFF_ROLES = ["ADMIN", "EDITOR", "REVISOR"];
const ACCOUNT_STATES = ["ACTIVE", "SUSPENDED", "DISABLED"];
const ALERT_STATES = ["OPEN", "UNDER_REVIEW", "CLOSED"];

/** Loads administrative counts and shortcuts into the dashboard. */
export async function adminOverview(container) {
    container.innerHTML = `<div class="stat-grid" data-metrics aria-live="polite">${loading()}</div>
        <div class="workspace-links">
            ${shortcut("people", t("إدارة الموظفين", "Manage staff"), t("أضف حسابًا أو حدّث صلاحياته.", "Create an account or update its access."), "users")}
            ${shortcut("file", t("سجل العمليات", "Audit log"), t("فلتر العمليات وصدّرها إلى Excel.", "Filter events and export them to Excel."), "audit")}
            ${shortcut("map", t("حالة القرى", "Village status"), t("أرشف قرية أو استعدها.", "Archive or restore a village."), "villages")}
        </div>
        <div class="dashboard-feeds"><div data-suggestions></div><div data-activity></div></div>`;
    dashboardFeed(container.querySelector("[data-suggestions]"), {
        title: t("اقتراحات بانتظار المراجعة", "Suggestions awaiting review"), iconName: "pin",
        tab: "suggestions", path: SUGGESTIONS, query: {status: "SUBMITTED"},
        emptyText: t("ما في اقتراحات بانتظارك.", "No suggestions are waiting for review."),
        render: item => `<li><span class="dashboard-entry"><strong dir="auto">${e(suggestionName(item))}</strong>
            <span>${timeCell(item.submittedAt)}</span></span>${badge(item.status)}</li>`,
    });
    recentActivity(container.querySelector("[data-activity]"));

    const [summary, villages, staff] = await Promise.allSettled([
        request("/api/v1/admin/dashboard"),
        request(VILLAGES, {query: {size: 1}}),
        request(USERS, {query: {status: "ACTIVE", size: 1}}),
    ]);
    if (!container.isConnected) return;
    container.querySelector("[data-metrics]").innerHTML = [
        stat("pin", t("اقتراحات تنتظر المراجعة", "Pending village suggestions"), summary.value?.pendingNewVillageSuggestions, "suggestions"),
        stat("bell", t("تنبيهات مفتوحة", "Open alerts"), summary.value?.openSystemAlerts, "alerts"),
        stat("map", t("قرى منشورة", "Published villages"), villages.value?.totalElements, "villages"),
        stat("people", t("موظفون نشطون", "Active staff"), staff.value?.totalElements, "users"),
    ].join("");
}

/** Lists new-village proposals and opens the administrative review actions. */
export function adminSuggestions(container) {
    tableView(container, {
        path: SUGGESTIONS,
        filters: select(t("الحالة", "Status"), "status", ["SUBMITTED", "ACCEPTED", "REJECTED"], "SUBMITTED"),
        headings: [t("القرية", "Village"), t("المصدر", "Source"), t("الحالة", "Status"), t("تاريخ التقديم", "Submitted")],
        cells: suggestion => [
            `<strong dir="auto">${e(suggestionName(suggestion))}</strong>`,
            e(suggestion.sourceTitle || label(suggestion.sourceType)),
            badge(suggestion.status), timeCell(suggestion.submittedAt),
        ],
        open: openSuggestion,
    });
}

function suggestionName(suggestion) {
    return t(suggestion.suggestedArabicName || suggestion.suggestedEnglishName,
        suggestion.suggestedEnglishName || suggestion.suggestedArabicName);
}

/** Formats visitor-supplied attributes or external evidence for inspection. */
function metadata(item) {
    return facts([
        [t("أصل التسمية", "Name origin"), item.nameOrigin],
        [t("الارتفاع بالمتر", "Elevation in meters"), item.elevationMeters],
        [t("المساحة بالدونم", "Area in dunams"), item.landAreaDunams],
        [t("نبذة تاريخية", "Historical overview"), item.historicalOverview],
        [t("الهيئة المحلية", "Local authority"), item.localAuthorityName],
        [t("دائرة العرض", "Latitude"), item.latitude], [t("خط الطول", "Longitude"), item.longitude],
        [t("تعداد السكان", "Population"), item.population ? `${number(item.population.value)} (${item.population.referenceYear})` : null],
        ["Wikidata", item.entityId], [t("تاريخ الجلب", "Retrieved"), item.retrievedAt ? date(item.retrievedAt) : null],
    ]);
}

/** Presents the original proposal and optional evidence alongside reject and assign actions. */
function openSuggestion(item, refresh) {
    const view = dialogView(suggestionName(item), `${badge(item.status)}
        ${facts([[t("المصدر", "Source"), item.sourceValue], [t("وصف الموقع", "Location"), item.locationDescription],
            [t("ملاحظات الزائر", "Visitor notes"), item.explanation], [t("سبب الرفض", "Rejection reason"), item.rejectionReason]])}
        <div class="compare-grid">
            ${item.visitorDetails ? `<section class="panel"><h3>${t("تفاصيل الزائر", "Visitor details")}</h3>${metadata(item.visitorDetails)}</section>` : ""}
            ${item.wikidataEvidence ? `<section class="panel"><h3>${t("بيانات Wikidata", "Wikidata evidence")}</h3>${metadata(item.wikidataEvidence)}</section>` : ""}
        </div>
        ${item.status === "SUBMITTED" ? `<div class="action-row">
            <button type="button" class="btn primary" data-assign>${t("عيّن لمحرّر", "Assign to editor")}</button>
            <button type="button" class="btn danger-outline" data-reject>${t("ارفض الاقتراح", "Reject suggestion")}</button>
        </div>` : ""}`, true);
    if (item.status !== "SUBMITTED") return;
    const path = apiPath(item._links?.review, SUGGESTIONS + "/" + encodeURIComponent(item.suggestionId) + "/review");
    const note = (required = false) => textarea(t("سبب القرار", "Decision note"), "note", `maxlength="500" rows="3" ${required ? "required" : ""}`);
    view.body.querySelector("[data-reject]").onclick = () => actionDialog({
        title: t("ارفض الاقتراح", "Reject suggestion"), fieldsHtml: note(true), danger: true,
        submit: t("أكد الرفض", "Confirm rejection"), refresh,
        perform: ({note}) => request(path, {method: "PATCH", body: {decision: "REJECT", note}}),
    });
    view.body.querySelector("[data-assign]").onclick = async () => {
        const assignment = dialogView(t("عيّن لمحرّر", "Assign to editor"), loading());
        try {
            const result = await request(USERS, {query: {role: "EDITOR", status: "ACTIVE", size: 100}});
            if (!assignment.active()) return;
            if (!result.content.length) {
                assignment.body.innerHTML = `<p class="message">${t("ما في محرّرين نشطين.", "No active editors are available.")}</p>`;
                return;
            }
            assignment.body.innerHTML = operationForm(select(t("المحرّر", "Editor"), "editorId",
                result.content.map(editor => [editor.id, editor.fullName]), "", true) + note(),
                t("أكد التعيين", "Confirm assignment"));
            formAction(assignment.body.querySelector("form"), async form => {
                await request(path, {method: "PATCH", body: {decision: "ASSIGN_TO_EDITOR", ...present(fields(form))}});
                if (assignment.active()) closeDialog();
                notify(t("تم تعيين الاقتراح وإنشاء مسودة للمحرّر.", "The suggestion was assigned and a draft was created for the editor."));
                refresh();
            });
        } catch (error) {
            if (assignment.active()) assignment.body.innerHTML = failure(error);
        }
    };
}

/** Lists staff with identity filters and account-management actions. */
export function adminUsers(container) {
    const view = tableView(container, {
        path: USERS,
        filters: input(t("بحث", "Search"), "search", 'maxlength="100"') +
            select(t("الدور", "Role"), "role", [ALL(), ...STAFF_ROLES], "") +
            select(t("الحالة", "Status"), "status", [ALL(), ...ACCOUNT_STATES], ""),
        actions: `<button type="button" class="btn primary" data-create>${icon("plus", 17)}${t("أضف موظفًا", "Add staff member")}</button>`,
        headings: [t("الاسم", "Name"), t("الدور", "Role"), t("الحالة", "Status")],
        cells: user => [`<strong dir="auto">${e(user.fullName)}</strong>`, e(label(user.role)), badge(user.status)],
        open: openUser,
    });
    view.toolbar.querySelector("[data-create]").onclick = () => actionDialog({
        title: t("أضف موظفًا", "Add staff member"), fieldsHtml: userFields() +
            select(t("الدور", "Role"), "role", STAFF_ROLES, "EDITOR", true),
        submit: t("أنشئ الحساب", "Create account"), refresh: view.refresh,
        perform: body => request(USERS, {method: "POST", body}),
    });
}

function userFields(user = {}) {
    return input(t("الاسم الكامل", "Full name"), "fullName", `required maxlength="70" value="${e(user.fullName)}"`) +
        input(t("البريد الإلكتروني", "Email address"), "email", `type="email" required maxlength="100" dir="ltr" value="${e(user.email)}"`);
}

async function openUser(summary, refresh) {
    const view = dialogView(t("ملف الموظف", "Staff profile"), loading());
    const path = apiPath(summary._links?.self, USERS + "/" + encodeURIComponent(summary.id));
    try {
        const user = await request(path);
        if (!view.active()) return;
        view.body.innerHTML = staffProfile(user);
        const actions = {
            profile: [t("عدّل معلومات الموظف", "Edit staff profile"), userFields(user), path],
            role: [t("غيّر الدور", "Change role"), select(t("الدور", "Role"), "role", STAFF_ROLES, user.role, true), path + "/role"],
            status: [t("غيّر حالة الحساب", "Change account status"), select(t("الحالة", "Status"), "status", ACCOUNT_STATES, user.status, true), path + "/status"],
            unlock: [t("افتح قفل الحساب", "Unlock account"), textarea(t("السبب", "Reason"), "reason", 'required maxlength="500" rows="3"'), path + "/unlock"],
        };
        view.body.querySelectorAll("[data-user]").forEach(button => {
            const [title, fieldsHtml, uri] = actions[button.dataset.user];
            button.onclick = () => actionDialog({title, fieldsHtml, refresh, perform: body => request(uri, {method: "PATCH", body})});
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

/** Formats account identity, access, and the actions available to an administrator. */
function staffProfile(user) {
    const initials = user.fullName.trim().split(/\s+/u).slice(0, 2)
        .map(name => Array.from(name)[0]).join("").toLocaleUpperCase();
    const actions = [
        ["profile", "edit", t("عدّل المعلومات", "Edit profile"), t("الاسم والبريد الإلكتروني", "Name and email")],
        ["role", "shield", t("غيّر الدور", "Change role"), t("صلاحيات الموظف", "Staff permissions")],
        ["status", "check", t("غيّر الحالة", "Change status"), t("حالة الحساب", "Account status")],
    ];
    if (user.locked) actions.push(["unlock", "unlock", t("افتح القفل", "Unlock account"),
        t("استعد الوصول للحساب", "Restore account access")]);
    return `<div class="staff-profile">
        <div class="staff-profile-identity">
            <span class="staff-avatar" aria-hidden="true">${e(initials)}</span>
            <div class="staff-profile-name">
                <h3 dir="auto">${e(user.fullName)}</h3>
                <p>${icon("mail", 17)}<bdi>${e(user.email)}</bdi></p>
            </div>
        </div>
        <dl class="staff-profile-access">
            <div><dt>${t("الدور", "Role")}</dt><dd>${e(label(user.role))}</dd></div>
            <div><dt>${t("حالة الحساب", "Account status")}</dt><dd>${badge(user.status)}
                ${user.locked ? `<span class="badge amber">${t("مقفل", "Locked")}</span>` : ""}</dd></div>
            ${user.returnedWorkCount == null ? "" : `<div><dt>${t("الأعمال المعادة", "Returned work")}</dt>
                <dd>${number(user.returnedWorkCount)}</dd></div>`}
        </dl>
        <div class="staff-profile-actions">
            ${actions.map(([action, symbol, title, detail]) => `
                <button class="profile-action" type="button" data-user="${action}">
                    <span class="section-icon">${icon(symbol, 19)}</span>
                    <span><strong>${title}</strong><small>${detail}</small></span>
                </button>`).join("")}
        </div>
    </div>`;
}

/** Lists system alerts and opens their status actions. */
export function adminAlerts(container) {
    tableView(container, {
        path: ALERTS,
        filters: select(t("الحالة", "Status"), "status", [ALL(), ...ALERT_STATES], ""),
        headings: [t("نوع التنبيه", "Alert type"), t("الحالة", "Status"), t("التكرار", "Count"), t("الوقت", "Time")],
        cells: alert => [e(alert.type), badge(alert.status), number(alert.count), timeCell(alert.createdAt)],
        open: openAlert,
    });
}

function openAlert(alert, refresh) {
    const path = ALERTS + "/" + encodeURIComponent(alert.id) + "/status";
    const actions = ["NO_ACTION", "PASSWORD_RESET_COMPLETED", "ACCOUNT_UNLOCKED", "WARNING_ISSUED", "ACCOUNT_SUSPENDED"];
    const view = dialogView(t("تفاصيل التنبيه", "Alert details"), `
        ${facts([[t("النوع", "Type"), alert.type], [t("الحساب", "Staff account"), alert.userId], [t("الحالة", "Status"), label(alert.status)]])}
        ${alert.status === "CLOSED" ? "" : operationForm(
            select(t("الحالة الجديدة", "New status"), "status", ALERT_STATES, alert.status, true) +
            `<div class="stack span-all" data-resolution hidden>
                ${select(t("الإجراء", "Resolution action"), "resolutionAction", actions, actions[0])}
                ${textarea(t("ملاحظات الإغلاق", "Resolution note"), "resolutionNote", 'maxlength="500" rows="3"')}
            </div>`, SAVE())}`);
    const form = view.body.querySelector("form");
    if (!form) return;
    const setResolution = () => {
        const closing = form.elements.status.value === "CLOSED";
        form.querySelector("[data-resolution]").hidden = !closing;
        form.elements.resolutionNote.required = closing;
        form.elements.resolutionNote.disabled = !closing;
        form.elements.resolutionAction.disabled = !closing;
    };
    form.elements.status.onchange = setResolution;
    setResolution();
    formAction(form, async () => {
        await request(path, {method: "PATCH", body: present(fields(form))});
        if (view.active()) closeDialog();
        notify(t("تم تحديث التنبيه.", "Alert updated."));
        refresh();
    });
}

/** Shows villages and their available archive or restore actions. */
export function adminVillages(container) {
    const view = tableView(container, {
        path: VILLAGES,
        filters: input(t("اسم قرية منشورة", "Published village name"), "name", 'maxlength="100"'),
        actions: `<button type="button" class="btn secondary" data-restore>${t("استعد قرية برقمها", "Restore a village by ID")}</button>`,
        headings: [t("الاسم العربي", "Arabic name"), t("الاسم الإنجليزي", "English name")],
        cells: village => [e(village.arabicName), e(village.englishName)],
        open: (village, refresh) => changeVillageStatus(village.id, "ARCHIVED", refresh),
    });
    view.toolbar.querySelector("[data-restore]").onclick = () => changeVillageStatus(null, null, view.refresh);
}

function changeVillageStatus(id, status, refresh) {
    const archive = status === "ARCHIVED";
    const title = archive ? t("أرشف القرية", "Archive village") : t("استعد القرية", "Restore village");
    const reasonHint = archive ? t("اكتب سبب أرشفة القرية…", "Enter the reason for archiving this village…")
        : t("اكتب سبب استعادة القرية…", "Enter the reason for restoring this village…");
    actionDialog({
        title,
        fieldsHtml: (id ? facts([[t("معرّف القرية", "Village ID"), id]]) : input(t("معرّف القرية", "Village ID"), "id", 'required dir="ltr"')) +
            (archive ? "" : select(t("الحالة قبل الأرشفة", "Status before archiving"), "status", ["PUBLISHED", "DRAFT"], "PUBLISHED", true)) +
            textarea(t("سبب التعديل", "Reason for the change"), "reason", `required maxlength="500" rows="3" placeholder="${e(reasonHint)}"`),
        submit: title,
        danger: archive, refresh,
        perform: body => request("/api/v1/admin/villages/" + encodeURIComponent(id || body.id) + "/administrative-status",
            {method: "PATCH", body: {status: status || body.status, reason: body.reason}}),
    });
}
