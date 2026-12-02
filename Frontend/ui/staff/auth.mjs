import {login, request} from "../core/api.mjs";
import {t} from "../core/i18n.mjs";
import {dialogView, e, fields, formAction, formError, input, notify, icon, closeDialog} from "../core/ui.mjs";

const emailLabel = () => t("البريد الإلكتروني", "Email address");
const email = (value = "") => input(emailLabel(), "email", `type="email" maxlength="100" required autocomplete="username" dir="ltr" value="${e(value)}"`);

/** Prompts for staff credentials and opens the workspace after authentication. */
export function showLogin(onLogin) {
    const view = dialogView(t("تسجيل دخول الموظفين", "Staff sign in"), `
        <div class="auth-intro"><span class="section-icon">${icon("login", 23)}</span>
            <p>${t("سجّل بحساب قريتي للوصول إلى مساحة العمل الخاصة بدورك.", "Sign in with your Qaryati account to open your staff workspace.")}</p>
        </div>
        <form class="stack">
            ${email()}
            ${input(t("كلمة المرور", "Password"), "password", 'type="password" autocomplete="current-password" required')}
            ${formError}
            <button class="btn primary" type="submit">${t("سجّل الدخول", "Sign in")}</button>
            <button class="btn text-btn" type="button" data-reset>${t("نسيت كلمة المرور؟", "Forgot password?")}</button>
        </form>`);
    view.body.querySelector("[data-reset]").onclick = () => showReset(onLogin, view.body.querySelector("[name=email]").value);
    formAction(view.body.querySelector("form"), async form => {
        const button = form.querySelector('[type="submit"]');
        const signInLabel = button.textContent;
        button.textContent = t("جارٍ تسجيل الدخول…", "Signing in…");
        form.setAttribute("aria-busy", "true");
        try {
            const session = await login(form.elements.email.value.trim(), form.elements.password.value);
            closeDialog();
            onLogin(session);
        } finally {
            button.textContent = signInLabel;
            form.removeAttribute("aria-busy");
        }
    });
}

/** Requests a password setup or recovery code for the supplied email address. */
function showReset(onLogin, knownEmail) {
    const view = dialogView(t("استعادة كلمة المرور", "Reset your password"), `
        <form class="stack">
            ${email(knownEmail)}${formError}
            <button type="submit" class="btn primary">${t("اطلب رمز التحقق", "Request a verification code")}</button>
            <button type="button" class="btn text-btn" data-have-code>${t("عندي رمز تحقق", "I already have a code")}</button>
        </form>`);
    const form = view.body.querySelector("form");
    form.querySelector("[data-have-code]").onclick = () => confirmReset(onLogin, form.elements.email.value);
    formAction(form, async target => {
        const {email} = fields(target);
        await request("/api/v1/auth/password-reset/request", {method: "POST", body: {email}});
        notify(t("إذا كان البريد مؤهلًا، راجع صندوق الوارد للحصول على الرمز.", "If the email is eligible, check your inbox for the code."));
        confirmReset(onLogin, email);
    });
}

/** Submits the email code and replacement password, then returns to sign-in. */
function confirmReset(onLogin, knownEmail) {
    const view = dialogView(t("تعيين كلمة مرور جديدة", "Set a new password"), `
        <form class="stack">
            ${email(knownEmail)}
            ${input(t("رمز التحقق", "Verification code"), "code", 'inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6}" maxlength="6" dir="ltr" required')}
            ${input(t("كلمة المرور الجديدة", "New password"), "newPassword", 'type="password" autocomplete="new-password" minlength="8" maxlength="72" required')}
            ${input(t("تأكيد كلمة المرور", "Confirm password"), "confirmPassword", 'type="password" autocomplete="new-password" minlength="8" maxlength="72" required')}
            ${formError}
            <button type="submit" class="btn primary">${t("احفظ كلمة المرور", "Save password")}</button>
        </form>`);
    formAction(view.body.querySelector("form"), async form => {
        const {email, code} = fields(form);
        const newPassword = form.elements.newPassword.value;
        const confirmPassword = form.elements.confirmPassword.value;
        if (newPassword !== confirmPassword) {
            const error = form.querySelector("[data-error]");
            error.textContent = t("كلمتا المرور مختلفتان.", "The passwords do not match.");
            error.hidden = false;
            form.elements.confirmPassword.focus();
            return;
        }
        await request("/api/v1/auth/password-reset/confirm", {method: "POST", body: {email, code, newPassword, confirmPassword}});
        notify(t("تم تعيين كلمة المرور. سجّل الدخول بالبيانات الجديدة.", "Password set. Sign in with your new credentials."));
        showLogin(onLogin);
    });
}
