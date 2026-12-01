import {t} from "./i18n.mjs";

/** The access token stays in this tab's memory and is used only on same-origin API routes. */
let session;

/** Returns the staff session for this tab after expiring it locally when necessary. */
export function currentSession() {
    if (session?.expiresAt <= Date.now()) session = undefined;
    return session;
}

/** Clears the tab's in-memory staff session. */
export function logout() {
    session = undefined;
}

/** Authenticates staff and stores the validated role, token, and expiry in memory. */
export async function login(email, password) {
    const result = await request("/api/v1/auth/login", {method: "POST", body: {email, password}});
    if (!result.accessToken || !["ADMIN", "EDITOR", "REVISOR"].includes(result.role)
        || !Number.isFinite(result.expiresIn) || result.expiresIn <= 0) {
        throw new Error("Invalid staff session.");
    }
    session = {token: result.accessToken, role: result.role, email, expiresAt: Date.now() + result.expiresIn * 1000};
    return session;
}

/** Uses a versioned API navigation link when available, with a route fallback for older responses. */
export function apiPath(link, fallback) {
    const path = link?.href;
    return typeof path === "string" && path.startsWith("/api/v1/") ? path : fallback;
}

/** Sends a same-origin API request, applies session authentication, and decodes data or Problem Details. */
export async function request(path, {method = "GET", body, query, signal, download = false} = {}) {
    const target = new URL(path, location.origin);
    if (target.origin !== location.origin || !target.pathname.startsWith("/api/v1/")) throw new Error("Invalid API path.");
    for (const [name, value] of Object.entries(query || {})) {
        if (value !== "" && value != null) target.searchParams.set(name, value);
    }
    const headers = new Headers({Accept: download ? "*/*" : "application/json"});
    const token = currentSession()?.token;
    if (token) headers.set("Authorization", "Bearer " + token);
    if (body != null) headers.set("Content-Type", "application/json");

    const response = await fetch(target, {
        method, headers, signal, body: body == null ? undefined : JSON.stringify(body),
        credentials: "omit", redirect: "error",
    });
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        if (response.status === 401 && token) {
            logout();
            dispatchEvent(new Event("qaryati-session-ended"));
        }
        throw new ApiError(response.status, problem);
    }
    if (download) return response;
    return response.status === 204 ? null : response.json();
}

class ApiError extends Error {
    constructor(status, problem) {
        super(problem.detail || "");
        this.status = status;
        this.problem = problem;
    }
}

/** Translates the API status or known problem code into a user-facing message. */
export function errorMessage(error) {
    const code = error.problem?.errorCode;
    if (code === "QRY-COR-004") {
        return t("تغيّرت القيمة الحالية. حدّث القائمة قبل مراجعة الاقتراح.", "The current value changed. Refresh the queue before reviewing again.");
    }
    const messages = {
        400: ["راجع القيم اللي أدخلتها وحاول مرة ثانية.", "Check the submitted values and try again."],
        401: ["تحقّق من بيانات الدخول أو سجّل دخولك من جديد.", "Check your credentials or sign in again."],
        403: ["حسابك ما عنده صلاحية لهالعملية.", "Your account does not have access to this action."],
        404: ["السجل المطلوب غير متاح.", "The requested record is unavailable."],
        409: ["في تعارض مع الحالة الحالية للسجل. حدّث البيانات وحاول مرة ثانية.", "This conflicts with the current record. Refresh it and try again."],
        423: ["الحساب مقفل. تواصل مع إدارة النظام.", "The account is locked. Contact your administrator."],
        429: ["جرّب مرة ثانية بعد شوي.", "Try again in a moment."],
    };
    return messages[error.status] ? t(...messages[error.status])
        : t("ما قدرنا نتصل بالخدمة. تأكد إن الـBackend شغّال وحاول مرة ثانية.", "Could not reach the service. Make sure the backend is running and try again.");
}

/** Formats validation messages for the fields rejected by the API. */
export function fieldErrors(error) {
    const fields = error.problem?.fieldErrors;
    if (!Array.isArray(fields)) return [];
    return fields.filter(item => typeof item?.message === "string")
        .map(item => item.field ? item.field + " — " + item.message : item.message);
}
