import {label, t} from "../core/i18n.mjs";
import {e, icon} from "../core/ui.mjs";
import {adminAlerts, adminOverview, adminSuggestions, adminUsers, adminVillages} from "./admin.mjs";
import {editorDrafts, editorOverview, editorSubmissions} from "./editor.mjs";
import {citations, reviewRequests, revisorOverview, visitorCorrections} from "./revisor.mjs";
import {audit} from "./audit.mjs";
import {sources} from "./sources.mjs";

/** Chooses the navigation available to the current staff role. */
function tabs(role) {
    const common = ["audit", "clock", t("سجل العمليات", "Audit log"), node => audit(node, role)];
    if (role === "ADMIN") return [
        ["overview", "grid", t("لوحة الأدمن", "Admin dashboard"), adminOverview],
        ["suggestions", "pin", t("اقتراحات القرى", "Village suggestions"), adminSuggestions],
        ["users", "people", t("الموظفون", "Staff users"), adminUsers],
        ["alerts", "bell", t("تنبيهات النظام", "System alerts"), adminAlerts],
        ["villages", "map", t("إدارة القرى", "Village management"), adminVillages],
        common,
    ];
    if (role === "EDITOR") return [
        ["overview", "grid", t("لوحة المحرّر", "Editor dashboard"), editorOverview],
        ["drafts", "file", t("مسوداتي", "My drafts"), node => editorDrafts(node)],
        ["assignments", "map", t("القرى المعيّنة إليّ", "Village assignments"), node => editorDrafts(node, true)],
        ["submissions", "clock", t("طلباتي المرسلة", "My submissions"), editorSubmissions],
        common,
    ];
    return [
        ["overview", "grid", t("مساحة المراجع", "Reviewer workspace"), revisorOverview],
        ["review", "file", t("طلبات المراجعة", "Review queue"), reviewRequests],
        ["corrections", "pin", t("تصحيحات الزوّار", "Visitor corrections"), visitorCorrections],
        ["citations", "check", t("تقييم المراجع", "Citation assessment"), citations],
        ["sources", "file", t("كتالوج المصادر", "Reference sources"), sources],
        common,
    ];
}

/** Introduces the next action for the signed-in staff role. */
function overviewHeading(role, title) {
    const content = {
        ADMIN: [t("تابع اقتراحات القرى، التنبيهات، وحسابات الفريق من مكان واحد.",
            "Review village suggestions, system alerts, and staff accounts in one place."),
        "suggestions", t("راجع الاقتراحات", "Review suggestions")],
        EDITOR: [t("كمّل توثيق القرى المعيّنة إليك وتابع مسوداتك.", "Document your assigned villages and pick up your drafts."),
            "drafts", t("افتح مسوداتي", "Open my drafts")],
        REVISOR: [t("راجع تعديلات الفريق ومصادرها قبل نشرها في دليل القرى.",
            "Review changes and their evidence before they reach the village atlas."),
        "review", t("افتح طابور المراجعة", "Open review queue")],
    };
    const [description, tab, action] = content[role] || content.REVISOR;
    return `<div class="workspace-hero">
        <div class="workspace-hero-content">
            <h1>${title}</h1><p>${description}</p>
            <a href="#staff/${tab}" class="btn">${action}${icon("chevron", 16)}</a>
        </div>
        <div class="photo-credit"><a href="https://commons.wikimedia.org/wiki/File:Village_of_Battir.jpg" target="_blank" rel="noopener noreferrer">Labour Palestine</a>
            <a href="https://creativecommons.org/licenses/by/2.0/" target="_blank" rel="noopener noreferrer">CC BY 2.0</a></div>
    </div>`;
}

/** Keeps the name of the current section and a dashboard link above its controls. */
function sectionHeading(symbol, title, dashboard) {
    return `<header class="workspace-heading">
        <a class="workspace-back" href="#staff">${icon("chevron", 14)}${e(dashboard)}</a>
        <div class="workspace-title"><span class="section-icon">${icon(symbol, 23)}</span><h1>${e(title)}</h1></div>
    </header>`;
}

/** Mounts the requested workspace tab when the staff role can open it. */
export function mountWorkspace(container, session, tab, onLogout) {
    const links = tabs(session.role);
    const active = links.find(([key]) => key === tab) || links[0];
    container.innerHTML = `<div class="page-width workspace">
        <aside class="workspace-nav">
            <div class="workspace-identity"><span class="section-icon">${icon("shield", 21)}</span>
                <div><strong>${e(label(session.role))}</strong><bdi dir="ltr" title="${e(session.email)}">${e(session.email)}</bdi></div>
            </div>
            <nav aria-label="${t("مساحة العمل", "Workspace")}">${links.map(([key, symbol, title]) => `
                <a href="#staff/${key}" ${key === active[0] ? 'aria-current="page"' : ""}>${icon(symbol, 19)}${title}</a>`).join("")}</nav>
            <button class="btn text-btn workspace-logout" type="button" data-logout>${icon("login", 18)}${t("تسجيل الخروج", "Sign out")}</button>
        </aside>
        <section class="workspace-content">
            ${active[0] === "overview" ? overviewHeading(session.role, active[2]) : sectionHeading(active[1], active[2], links[0][2])}
            <div data-workspace-content></div>
        </section>
    </div>`;
    container.querySelector("[data-logout]").onclick = onLogout;
    active[3](container.querySelector("[data-workspace-content]"));
}
