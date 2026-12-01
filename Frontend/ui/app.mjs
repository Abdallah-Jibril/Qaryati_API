import {currentSession, logout} from "./core/api.mjs";
import {applySettings, settings, t} from "./core/i18n.mjs";
import {closeDialog, icon, notify} from "./core/ui.mjs";
import {mountWorkspace} from "./staff/workspace.mjs";
import {showLogin} from "./staff/auth.mjs";
import {mountCatalog} from "./visitor/catalog.mjs";
import {suggestVillage} from "./visitor/contributions.mjs";

const main = document.querySelector("#main");
const header = document.querySelector("#site-header");
let disposeView;

/** Updates the theme toggle so its icon and label describe the available action. */
function refreshThemeButton() {
    const button = header.querySelector("[data-theme-button]");
    const light = settings.theme === "light";
    const title = light ? t("الثيم الداكن", "Dark theme") : t("الثيم الفاتح", "Light theme");
    button.innerHTML = icon(light ? "moon" : "sun", 20);
    button.setAttribute("aria-label", title);
    button.title = title;
    button.setAttribute("aria-pressed", String(!light));
}

/** Builds the localized site navigation and staff entry point for the current route. */
function renderHeader(staff, session) {
    header.innerHTML = `<div class="page-width topbar">
        <a class="brand" href="#explore" aria-label="${t("قريتي، استكشف القرى", "Qaryati, explore villages")}">
            <span class="brand-icon" aria-hidden="true"></span>
            <span class="brand-name">${t("قريتي", "Qaryati")}</span>
        </a>
        <nav class="public-nav" aria-label="${t("التنقل الرئيسي", "Main navigation")}">
            <a href="#explore" ${staff ? "" : 'aria-current="page"'}>${icon("map", 18)}${t("استكشف القرى", "Explore villages")}</a>
            <button class="btn text-btn" type="button" data-contribute>${t("اقترح قرية", "Suggest a village")}</button>
        </nav>
        <div class="header-actions">
            <button class="icon-btn" type="button" data-theme-button></button>
            <button class="btn language-btn" type="button" data-language aria-label="${t("Switch to English", "التبديل إلى العربية")}">${t("EN", "عربي")}</button>
            <button class="btn primary header-login" type="button" data-staff>${icon(session ? "grid" : "login", 18)}
                <span>${session ? t("مساحة العمل", "Workspace") : t("دخول الموظفين", "Staff sign in")}</span></button>
        </div>
    </div>`;
    refreshThemeButton();
    header.querySelector("[data-theme-button]").onclick = () => {
        settings.theme = settings.theme === "dark" ? "light" : "dark";
        applySettings();
        refreshThemeButton();
    };
    header.querySelector("[data-language]").onclick = () => {
        settings.language = settings.language === "ar" ? "en" : "ar";
        render();
        header.querySelector("[data-language]").focus();
    };
    header.querySelector("[data-contribute]").onclick = suggestVillage;
    header.querySelector("[data-staff]").onclick = () => {
        if (currentSession()) openWorkspace();
        else showLogin(openWorkspace);
    };
}

/** Opens the staff workspace after a valid session is available. */
function openWorkspace() {
    if (location.hash === "#staff") render();
    else location.hash = "#staff";
}

/** Renders the active hash route and disposes of the previous view. */
function render() {
    closeDialog();
    disposeView?.();
    disposeView = undefined;
    applySettings();
    const session = currentSession();
    const hash = location.hash;
    const staff = Boolean(session && (hash === "#staff" || hash.startsWith("#staff/")));
    renderHeader(staff, session);
    if (staff) {
        mountWorkspace(main, session, hash.split("/")[1], () => {
            logout();
            location.hash = "#explore";
            notify(t("تم تسجيل الخروج.", "You have signed out."));
        });
    } else {
        disposeView = mountCatalog(main);
        if (hash === "#staff" || hash.startsWith("#staff/")) showLogin(() => {
            if (location.hash === hash) render();
            else location.hash = "#staff";
        });
    }
}

document.querySelector(".skip").onclick = event => { event.preventDefault(); main.focus(); };
window.addEventListener("hashchange", render);
window.addEventListener("qaryati-session-ended", () => {
    render();
    notify(t("انتهت الجلسة. سجّل دخولك من جديد.", "Your session expired. Sign in again."));
});
render();
