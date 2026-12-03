import {apiPath, request} from "../core/api.mjs";
import {label, localizedName, t} from "../core/i18n.mjs";
import {badge, dialogView, e, empty, failure, loading, select, textarea} from "../core/ui.mjs";
import {actionDialog, dashboardFeed, facts, recentActivity, shortcut, stat, tableView, timeCell} from "./workspace-ui.mjs";
import {showChanges} from "./editor.mjs";
import {villageFields} from "../visitor/contributions.mjs";

const REVIEW = "/api/v1/revisor/review-requests";
const CORRECTIONS = "/api/v1/revisor/visitor-correction-suggestions";
const CITATIONS = "/api/v1/revisor/source-citations";

/** Shows review shortcuts, the current review queue, and recent activity. */
export async function revisorOverview(container) {
    container.innerHTML = `<div class="stat-grid" data-metrics aria-live="polite">${loading()}</div><div class="workspace-links">
        ${shortcut("file", t("طلبات المراجعة", "Review queue"), t("افتح الطلبات المعيّنة واقرأ نسخة التعديلات المرسلة.", "Open your assigned requests and inspect their submitted changes."), "review")}
        ${shortcut("pin", t("تصحيحات الزوّار", "Visitor corrections"), t("قارن المعلومة الحالية مع اقتراح الزائر ومصدره.", "Compare the current value with the visitor proposal and source."), "corrections")}
        ${shortcut("check", t("تقييم المراجع", "Citation assessment"), t("راجع المراجع المرتبطة بطلبات التعديل.", "Assess citations attached to changes."), "citations")}
        ${shortcut("clock", t("سجل العمليات", "Audit log"), t("اعرض قرارات حسابك وصدّر السجل.", "View your review activity and export it."), "audit")}
    </div><div class="dashboard-feeds"><div data-review-queue></div><div data-activity></div></div>`;
    dashboardFeed(container.querySelector("[data-review-queue]"), {
        title: t("أحدث الطلبات المعيّنة", "Latest assigned requests"), iconName: "file",
        tab: "review", path: REVIEW, query: {sort: "NEWEST"},
        emptyText: t("ما في طلبات معيّنة إليك حاليًا.", "You have no assigned requests."),
        render: item => `<li><span class="dashboard-entry"><strong dir="auto">${e(item.title)}</strong>
            <span dir="auto">${e(t(item.villageArabicName, item.villageEnglishName))}</span></span>${timeCell(item.submittedAt)}</li>`,
    });
    recentActivity(container.querySelector("[data-activity]"));
    const metrics = container.querySelector("[data-metrics]");
    try {
        const summary = await request("/api/v1/revisor/dashboard");
        if (!metrics.isConnected) return;
        metrics.innerHTML = [
            stat("file", t("طلبات مراجعة معيّنة", "Assigned reviews"), summary.assignedReviewRequests, "review"),
            stat("check", t("مصادر تنتظر التقييم", "Pending citation assessments"), summary.pendingCitationAssessments, "citations"),
            stat("pin", t("تصحيحات تنتظر المراجعة", "Pending visitor corrections"), summary.pendingVisitorCorrections, "corrections"),
            stat("bell", t("تعارضات مفتوحة", "Unresolved conflicts"), summary.unresolvedConflicts),
        ].join("");
    } catch (error) {
        if (metrics.isConnected) metrics.innerHTML = failure(error);
    }
}

/** Lists review requests assigned to the signed-in revisor. */
export function reviewRequests(container) {
    tableView(container, {
        path: REVIEW,
        filters: select(t("الترتيب", "Sort"), "sort", [["NEWEST", t("الأحدث أولًا", "Newest first")],
            ["OLDEST", t("الأقدم أولًا", "Oldest first")]], "NEWEST"),
        headings: [t("الطلب", "Request"), t("القرية", "Village"), t("النوع", "Type"), t("تاريخ الإرسال", "Submitted")],
        cells: item => [`<strong dir="auto">${e(item.title)}</strong>`, e(t(item.villageArabicName, item.villageEnglishName)),
            e(label(item.requestType)), timeCell(item.submittedAt)],
        open: openReview,
    });
}

/** Opens the submitted review snapshot and available decision actions. */
async function openReview(item, refresh) {
    const path = apiPath(item._links?.self, REVIEW + "/" + encodeURIComponent(item.requestId));
    const villageName = localizedName({arabicName: item.villageArabicName, englishName: item.villageEnglishName});
    const view = dialogView(villageName || item.title || t("تفاصيل الطلب", "Request details"), loading(), true);
    try {
        const detail = await request(path);
        if (!view.active()) return;
        const references = detail.sourceSnapshot?.citations || [];
        const sourceTitles = new Map(references.map(source => [source.sourceId, source.title]));
        view.body.innerHTML = `<section class="panel draft-village">
            <div class="panel-title"><h3>${t("ملخص الطلب", "Request summary")}</h3>${badge(detail.requestStatus)}</div>
            ${facts([[t("الاسم بالعربية", "Arabic name"), detail.village?.arabicName],
                [t("الاسم بالإنجليزية", "English name"), detail.village?.englishName],
                [t("نوع الطلب", "Request type"), label(detail.requestType)],
                [t("دورة المراجعة", "Review cycle"), detail.cycleNumber]])}</section>
            ${showChanges(detail.contentSnapshot?.changes, false, sourceTitles)}
            <section class="detail-section"><h3>${t("المراجع المرفقة", "Citations")}</h3>
                ${references.length ? `<ul class="clean-list">${references.map(source =>
                    `<li><strong dir="auto">${e(source.title)}</strong><p class="muted" dir="auto">${e(source.referenceNote)}</p></li>`).join("")}</ul>` : empty()}
            </section>
            <div class="action-row">
                <button type="button" class="btn primary" data-review="approve">${t("وافق على الطلب", "Approve request")}</button>
                <button type="button" class="btn danger-outline" data-review="reject">${t("ارفض الطلب", "Reject request")}</button>
            </div>`;
        view.body.querySelectorAll("[data-review]").forEach(button => {
            const decision = button.dataset.review;
            const rejecting = decision === "reject";
            const title = rejecting ? t("ارفض الطلب", "Reject request") : t("وافق على الطلب", "Approve request");
            button.onclick = () => actionDialog({
                title,
                fieldsHtml: textarea(t("ملاحظة المراجعة", "Review comment"), "reviewComment",
                    `rows="3" maxlength="500" ${rejecting ? "required" : ""}`),
                submit: title, danger: rejecting, refresh,
                perform: ({reviewComment}) => request(apiPath(detail._links?.[decision], path + "/" + decision),
                    {method: rejecting ? "PATCH" : "PUT", body: {reviewCycleId: detail.reviewCycleId, reviewComment: reviewComment || undefined}}),
            });
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

/** Lists visitor correction proposals for reviewer assessment. */
export function visitorCorrections(container) {
    const fields = new Map(villageFields());
    tableView(container, {
        path: CORRECTIONS,
        filters: select(t("الحالة", "Status"), "status", ["SUBMITTED", "ACCEPTED", "REJECTED"], "SUBMITTED"),
        headings: [t("القرية", "Village"), t("المعلومة", "Field"), t("القيمة المقترحة", "Proposed value"), t("الحالة", "Status")],
        cells: item => [e(t(item.villageArabicName, item.villageEnglishName)), e(fields.get(item.fieldName) || item.fieldName),
            e(item.proposedValue), badge(item.status)],
        open: openCorrection,
    });
}

function openCorrection(item, refresh) {
    const pending = item.status === "SUBMITTED";
    const path = apiPath(item._links?.review, CORRECTIONS + "/" + encodeURIComponent(item.suggestionId) + "/review");
    const view = dialogView(t("تصحيح زائر", "Visitor correction"), `${badge(item.status)}
        ${facts([[t("القرية", "Village"), t(item.villageArabicName, item.villageEnglishName)],
            [t("القيمة الحالية", "Current value"), item.currentValue ?? "—"],
            [t("القيمة المقترحة", "Proposed value"), item.proposedValue],
            [t("المصدر", "Source"), item.sourceValue], [t("ملاحظات", "Notes"), item.explanation],
            [t("سبب الرفض", "Rejection reason"), item.rejectionReason]])}
        ${pending ? `<div class="action-row">
            <button type="button" class="btn primary" data-decision="APPROVE">${t("اعتمد التصحيح", "Approve correction")}</button>
            <button type="button" class="btn danger-outline" data-decision="REJECT">${t("ارفض التصحيح", "Reject correction")}</button>
        </div>` : ""}`);
    view.body.querySelectorAll("[data-decision]").forEach(button => {
        const decision = button.dataset.decision;
        const rejecting = decision === "REJECT";
        const title = rejecting ? t("ارفض التصحيح", "Reject correction") : t("اعتمد التصحيح", "Approve correction");
        button.onclick = () => actionDialog({
            title, submit: title, danger: rejecting, refresh,
            fieldsHtml: textarea(t("سبب القرار", "Decision note"), "note", `maxlength="500" rows="3" ${rejecting ? "required" : ""}`),
            perform: ({note}) => request(path, {method: "PATCH", body: {
                decision, note: note || undefined, expectedCurrentValue: rejecting ? undefined : item.currentValue ?? null,
            }}),
        });
    });
}

/** Lists the citations available to assess in the reviewer workspace. */
export function citations(container) {
    tableView(container, {
        path: CITATIONS,
        filters: select(t("الحالة", "Status"), "status", ["PENDING", "ACCEPTED", "REJECTED"], "PENDING"),
        headings: [t("المصدر", "Source"), t("ملاحظة المرجع", "Reference note"), t("الحالة", "Status"), t("تاريخ الإضافة", "Created")],
        cells: item => [e(item.source?.title), e(item.referenceNote || "—"), badge(item.evidenceStatus), timeCell(item.createdAt)],
        open: openCitation,
    });
}

async function openCitation(item, refresh) {
    const path = apiPath(item._links?.self, CITATIONS + "/" + encodeURIComponent(item.citationId));
    const view = dialogView(item.source?.title || t("تفاصيل المرجع", "Citation details"), loading());
    try {
        const citation = await request(path);
        if (!view.active()) return;
        view.body.innerHTML = `${badge(citation.evidenceStatus)}
            ${facts([[t("الصفحة", "Page"), citation.pageNumber], [t("القسم", "Section"), citation.sectionName],
                [t("ملاحظة المرجع", "Reference note"), citation.referenceNote],
                [t("رابط المصدر", "Source URL"), citation.source?.url],
                [t("ملاحظة التقييم", "Assessment note"), citation.assessmentNote]])}
            <button type="button" class="btn primary" data-assess>${t("قيّم المرجع", "Assess citation")}</button>`;
        view.body.querySelector("[data-assess]").onclick = () => actionDialog({
            title: t("قيّم المرجع", "Assess citation"),
            fieldsHtml: select(t("القرار", "Decision"), "evidenceStatus", ["ACCEPTED", "REJECTED"], "ACCEPTED", true) +
                textarea(t("الملاحظة (مطلوبة للرفض)", "Note (required for rejection)"), "assessmentNote", 'rows="3"'),
            refresh,
            perform: ({evidenceStatus, assessmentNote}) => request(apiPath(citation._links?.assess, path + "/assessment"),
                {method: "PUT", body: {evidenceStatus, assessmentNote: assessmentNote || undefined}}),
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}
