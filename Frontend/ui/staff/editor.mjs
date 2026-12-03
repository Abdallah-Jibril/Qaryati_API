import {apiPath, request} from "../core/api.mjs";
import {label, localizedName, number, t} from "../core/i18n.mjs";
import {badge, closeDialog, dialogView, e, empty, failure, fields, formAction, icon, input, loading, notify, select, textarea} from "../core/ui.mjs";
import {actionDialog, facts, operationForm, recentActivity, shortcut, stat, tableView, timeCell, valueText} from "./workspace-ui.mjs";
import {VILLAGES} from "../visitor/catalog.mjs";
import {villageFields} from "../visitor/contributions.mjs";

const EDITOR = "/api/v1/editor";
const DRAFTS = EDITOR + "/drafts";
const ASSIGNMENTS = EDITOR + "/new-village-assignments";
const SUBMISSIONS = EDITOR + "/submissions";
const SOURCES = "/api/v1/reference/sources";
const numericFields = new Set(["elevationMeters", "landAreaDunams", "latitude", "longitude"]);

/** Shows the editor's workload counters and links to the relevant queues. */
export async function editorOverview(container) {
    container.innerHTML = `<div class="stat-grid" data-metrics aria-live="polite">${loading()}</div>
        <div class="workspace-links">
            ${shortcut("file", t("كمّل مسوداتك", "Continue drafts"), t("افتح مسودة تعديل وكمّل المعلومات.", "Open an amendment draft and continue editing."), "drafts")}
            ${shortcut("map", t("القرى المعيّنة إليّ", "Assigned villages"), t("تابع القرى الجديدة اللي بتوثّقها.", "Track the new villages you are documenting."), "assignments")}
            ${shortcut("clock", t("سجل العمليات", "Audit log"), t("تتبّع أعمال حسابك وصدّرها إلى Excel.", "Review your account’s activity and export it to Excel."), "audit")}
        </div><div data-activity></div>`;
    const metrics = container.querySelector("[data-metrics]");
    recentActivity(container.querySelector("[data-activity]"));
    try {
        const summary = await request(EDITOR + "/dashboard");
        if (!metrics.isConnected) return;
        metrics.innerHTML = [
            stat("file", t("مسوداتي", "My drafts"), summary.drafts, "drafts"),
            stat("map", t("قرى جديدة معيّنة", "New village assignments"), summary.newVillageAssignments, "assignments"),
            stat("clock", t("طلبات قيد المراجعة", "Submissions in review"), summary.pendingSubmissions, "submissions"),
            stat("check", t("طلبات معتمدة", "Approved submissions"), summary.approvedSubmissions, "submissions"),
        ].join("");
    } catch (error) {
        if (metrics.isConnected) metrics.innerHTML = failure(error);
    }
}

/** Opens either the editor's change drafts or assigned new-village drafts. */
export function editorDrafts(container, assigned = false) {
    const base = assigned ? ASSIGNMENTS : DRAFTS;
    const table = tableView(container, {
        path: base,
        actions: assigned ? "" : `<button type="button" class="btn primary" data-new>${icon("plus", 17)}${t("مسودة تعديل", "New amendment draft")}</button>`,
        headings: [t("القرية", "Village"), t("الحالة", "Status"), t("آخر تحديث", "Last updated")],
        cells: item => [localizedName(item.village) ? `<strong dir="auto">${e(localizedName(item.village))}</strong>`
            : `<code>${e(item.villageId)}</code>`, badge(item.status), timeCell(item.updatedAt)],
        open: (item, refresh) => openDraft(apiPath(item._links?.self, base + "/" + encodeURIComponent(item.requestId)), assigned, refresh),
    });
    const create = table.toolbar.querySelector("[data-new]");
    if (create) create.onclick = () => pickVillage(table.refresh);
}

/** Lists reviewable submissions and restores access to pending or withdrawn work after a reload. */
export function editorSubmissions(container) {
    tableView(container, {
        path: SUBMISSIONS,
        headings: [t("الطلب", "Submission"), t("الحالة", "Status"), t("آخر تحديث", "Last updated")],
        cells: item => [e(item.title), badge(item.status), timeCell(item.updatedAt)],
        open: (item, refresh) => openReview(apiPath(item._links?.review, submissionPath(item.submissionId) + "/review"), refresh),
    });
}

function submissionPath(id) {
    return SUBMISSIONS + "/" + encodeURIComponent(id);
}

/** Displays preserved review cycles and enables actions supported by the current submission state. */
async function openReview(path, refresh) {
    const view = dialogView(t("ملاحظات المراجعة", "Review feedback"), loading(), true);
    try {
        const review = await request(path);
        if (!view.active()) return;
        const draft = review._links?.correct ?? review._links?.draft;
        view.body.innerHTML = `${badge(review.status)}
            <div class="change-list">${review.reviewCycles.map(cycle => `
                <article class="panel">
                    <div class="panel-title"><h3>${t("دورة المراجعة", "Review cycle")} ${number(cycle.revision)}</h3>${badge(cycle.status)}</div>
                    <div class="review-cycle-meta muted">
                        ${cycle.reviewer?.fullName ? `<bdi>${e(cycle.reviewer.fullName)}</bdi>` : ""}
                        ${cycle.submittedAt ? `<span>${t("أُرسل", "Submitted")} <bdi>${timeCell(cycle.submittedAt)}</bdi></span>` : ""}
                        ${cycle.withdrawnAt ? `<span>${t("سُحب", "Withdrawn")} <bdi>${timeCell(cycle.withdrawnAt)}</bdi></span>` : ""}
                    </div>
                    ${cycle.reviewComment ? `<p dir="auto">${e(cycle.reviewComment)}</p>` : ""}
                    ${cycle.citationAssessments.length ? `<ul class="clean-list">${cycle.citationAssessments.map(assessment => `
                        <li>${badge(assessment.evidenceStatus)} <strong dir="auto">${e(assessment.sourceSnapshot?.title ?? assessment.sourceId)}</strong>
                            ${assessment.assessmentNote ? `<p dir="auto">${e(assessment.assessmentNote)}</p>` : ""}</li>`).join("")}</ul>` : ""}
                    ${cycle.assessmentHistoryComplete ? "" : `<p class="muted">${t("قد يكون سجل تقييمات هذه الدورة القديمة غير مكتمل.", "This older cycle may have incomplete assessment history.")}</p>`}
                </article>`).join("")}</div>
            <div class="action-row">
                ${draft ? `<button class="btn secondary" type="button" data-review-draft>${t("افتح المسودة", "Open draft")}</button>` : ""}
                ${review._links?.withdraw ? `<button class="btn danger-outline" type="button" data-withdraw>${t("اسحب الطلب", "Withdraw submission")}</button>` : ""}
            </div>`;
        const open = view.body.querySelector("[data-review-draft]");
        if (open) open.onclick = () => {
            const draftPath = apiPath(draft, DRAFTS + "/" + encodeURIComponent(review.submissionId));
            openDraft(draftPath, draftPath.startsWith(ASSIGNMENTS + "/"), refresh);
        };
        const withdraw = view.body.querySelector("[data-withdraw]");
        if (withdraw) withdraw.onclick = () => actionDialog({
            title: t("اسحب الطلب من المراجعة", "Withdraw from review"), danger: true,
            fieldsHtml: textarea(t("سبب السحب", "Reason for withdrawal"), "reason", 'required maxlength="2000" rows="3"'),
            submit: t("أكد السحب", "Confirm withdrawal"),
            perform: values => request(apiPath(review._links.withdraw, submissionPath(review.submissionId) + "/withdraw"), {
                method: "POST", body: {reason: values.reason, expectedVersion: review.version},
            }),
            refresh: () => { refresh(); openReview(path, refresh); },
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

function pickVillage(refresh) {
    const picker = dialogView(t("اختر قرية منشورة", "Choose a published village"), `
        <form class="filter-form">
            ${input(t("اسم القرية", "Village name"), "name", 'type="search" maxlength="100"')}
            <button class="btn secondary" type="submit">${t("ابحث", "Search")}</button>
        </form><div data-villages>${loading()}</div>`);
    const form = picker.body.querySelector("form");
    const list = picker.body.querySelector("[data-villages]");
    let latest;
    async function search() {
        latest?.abort();
        latest = new AbortController();
        const signal = latest.signal;
        list.innerHTML = loading();
        try {
            const page = await request(VILLAGES, {query: {name: fields(form).name, size: 15}, signal});
            if (!picker.active() || signal.aborted) return;
            list.innerHTML = page.content.length ? page.content.map((village, index) =>
                `<button type="button" class="village-row" data-pick="${index}">${icon("pin", 18)}<strong>${e(localizedName(village))}</strong></button>`).join("") : empty();
            list.querySelectorAll("[data-pick]").forEach(button => {
                button.onclick = () => {
                    const village = page.content[button.dataset.pick];
                    editDraft({villageId: village.id, title: localizedName(village)}, false, refresh);
                };
            });
        } catch (error) {
            if (picker.active() && !signal.aborted) list.innerHTML = failure(error);
        }
    }
    form.onsubmit = event => { event.preventDefault(); search(); };
    search();
}

/** Loads an owned draft and shows the actions available for its current state. */
async function openDraft(path, assigned, refresh) {
    const view = dialogView(t("تفاصيل المسودة", "Draft details"), loading(), true);
    try {
        const draft = await request(path);
        const village = draft.village ?? draft.suggestionEvidence;
        const [regions, sources] = await Promise.all([
            village?.governorateId ? request("/api/v1/geography/governorates").catch(() => []) : [],
            draft.changes.some(change => change.citations?.length) ? request(SOURCES).catch(() => []) : [],
        ]);
        if (!view.active()) return;
        const reload = () => openDraft(path, assigned, refresh);
        const editable = Boolean(draft._links?.update);
        const canSubmit = Boolean(draft._links?.submit);
        const canResubmit = Boolean(draft._links?.resubmit);
        const reviewPath = apiPath(draft._links?.review, submissionPath(draft.requestId) + "/review");
        const name = localizedName(village);
        const governorate = localizedName(regions.find(region => region.id === village?.governorateId));
        const sourceTitles = new Map(sources.map(source => [source.id, source.title]));
        view.body.innerHTML = `<section class="panel draft-village">
            <div class="panel-title"><h3 dir="auto">${e(name || t("القرية", "Village"))}</h3>${badge(draft.status)}</div>
            ${facts([[t("الاسم بالعربية", "Arabic name"), village?.arabicName],
                [t("الاسم بالإنجليزية", "English name"), village?.englishName],
                [t("المحافظة", "Governorate"), governorate],
                [t("الإصدار", "Version"), number(draft.version)],
                [t("معرّف القرية", "Village ID"), name ? null : draft.villageId],
                [t("الإحداثيات", "Coordinates"), village?.latitude == null || village?.longitude == null
                    ? null : `${number(village.latitude, 6)}, ${number(village.longitude, 6)}`],
                [t("الموقع", "Location"), village?.locationDescription]])}
            </section>
            ${visitorProposal(draft.suggestionEvidence, village?.locationDescription)}
            ${showChanges(draft.changes, !assigned, sourceTitles)}
            <div class="action-row">
                ${editable ? `<button type="button" class="btn primary" data-add>${icon("plus", 17)}${t("أضف تعديلًا", "Add a change")}</button>` : ""}
                ${canSubmit || canResubmit ? `<button type="button" class="btn secondary" data-submit>${canResubmit
                    ? t("أعد الإرسال", "Resubmit for review") : t("أرسل للمراجعة", "Submit for review")}</button>` : ""}
                ${draft._links?.review ? `<button type="button" class="btn secondary" data-feedback>${t("ملاحظات المراجعة", "Review feedback")}</button>` : ""}
                ${draft._links?.delete ? `<button type="button" class="btn danger-outline" data-delete>${t("احذف المسودة", "Delete draft")}</button>` : ""}
            </div>`;
        const add = view.body.querySelector("[data-add]");
        if (add) add.onclick = () => editDraft(draft, assigned, refresh);
        const submit = view.body.querySelector("[data-submit]");
        if (submit) submit.onclick = () => submitDraft(draft, path, reviewPath, refresh);
        const feedback = view.body.querySelector("[data-feedback]");
        if (feedback) feedback.onclick = () => openReview(reviewPath, refresh);
        const remove = view.body.querySelector("[data-delete]");
        if (remove) remove.onclick = () => actionDialog({
            title: t("احذف المسودة", "Delete draft"), fieldsHtml: "", danger: true,
            submit: t("أكد حذف المسودة", "Confirm draft deletion"),
            perform: () => request(apiPath(draft._links.delete, path), {method: "DELETE"}),
            refresh,
        });
        view.body.querySelectorAll("[data-remove-change]").forEach(button => {
            const change = draft.changes[button.dataset.removeChange];
            button.onclick = () => actionDialog({
                title: t("احذف التعديل المقترح", "Remove proposed change"), fieldsHtml: "", danger: true,
                submit: t("أكد حذف التعديل", "Confirm change removal"),
                perform: () => request(apiPath(change._links?.removeChange,
                    path + "/changes/" + encodeURIComponent(change.changeId)), {method: "DELETE", query: {expectedVersion: draft.version}}),
                refresh: () => { refresh(); reload(); },
            });
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

/** Displays the visitor's supporting information separately from the draft changes. */
function visitorProposal(proposal, location) {
    if (!proposal) return "";
    const details = proposal.visitorDetails;
    return `<section class="detail-section draft-proposal">
        <h3>${icon("file", 19)}${t("اقتراح الزائر الأصلي", "Original visitor proposal")}</h3>
        ${facts([[t("المصدر", "Source"), proposal.sourceTitle || label(proposal.sourceType)],
            [t("مرجع المصدر", "Source reference"), proposal.sourceValue],
            [t("الموقع المقترح", "Suggested location"), proposal.locationDescription === location ? null : proposal.locationDescription],
            [t("أصل التسمية", "Name origin"), details?.nameOrigin],
            [t("الارتفاع بالمتر", "Elevation (m)"), details?.elevationMeters],
            [t("المساحة بالدونم", "Land area (dunams)"), details?.landAreaDunams],
            [t("الهيئة المحلية", "Local authority"), details?.localAuthorityName],
            [t("عدد السكان", "Population"), details?.population ? `${number(details.population.value)} (${details.population.referenceYear})` : null]])}
        ${details?.historicalOverview ? `<p dir="auto">${e(details.historicalOverview)}</p>` : ""}
        ${proposal.explanation ? `<p class="muted" dir="auto">${e(proposal.explanation)}</p>` : ""}
    </section>`;
}

/** Renders proposed changes with their citations and optional remove controls. */
export function showChanges(changes, allowRemove = false, sourceTitles = new Map()) {
    if (!changes?.length) return empty(t("ما في تعديلات مسجّلة.", "No changes have been recorded."));
    const labels = new Map(villageFields());
    return `<div class="change-list">${changes.map((change, index) => `
        <article class="panel">
            <div class="panel-title"><h3>${e(labels.get(change.fieldName) || change.fieldName || label(change.targetType))}</h3>${badge(change.operation)}</div>
            <div class="compare-grid"><div><span>${t("القيمة السابقة", "Previous value")}</span><pre dir="auto">${e(valueText(change.oldValue))}</pre></div>
                <div><span>${t("القيمة المقترحة", "Proposed value")}</span><pre dir="auto">${e(valueText(change.newValue))}</pre></div></div>
            ${change.changeReason ? `<p class="muted" dir="auto">${e(change.changeReason)}</p>` : ""}
            ${change.citations?.length ? `<h4>${t("المراجع", "Citations")}</h4>
                <ul class="clean-list">${change.citations.map(source => `<li>
                    <strong dir="auto">${e(sourceTitles.get(source.sourceId) || source.title || source.sourceId)}</strong>
                    ${source.referenceNote ? `<p dir="auto">${e(source.referenceNote)}</p>` : ""}
                </li>`).join("")}</ul>` : ""}
            ${allowRemove && change._links?.removeChange ? `<button type="button" class="btn danger-outline small" data-remove-change="${index}">${t("احذف التعديل", "Remove change")}</button>` : ""}
        </article>`).join("")}</div>`;
}

async function editDraft(draft, assigned, refresh) {
    const editor = dialogView(t("أضف تعديلًا للمسودة", "Add a draft change"), loading());
    try {
        const sources = await request(SOURCES);
        if (!editor.active()) return;
        const fieldOptions = [...villageFields(), ["historicalOverview", t("النبذة التاريخية", "Historical overview")],
            ["localAuthorityName", t("اسم الهيئة المحلية", "Local authority name")]];
        editor.body.innerHTML = operationForm(
            select(t("المعلومة", "Field"), "fieldName", fieldOptions, "arabicName", true) +
            textarea(t("القيمة المقترحة", "Proposed value"), "newValue", 'required rows="3"') +
            textarea(t("سبب التعديل", "Reason for the change"), "changeReason", 'rows="2"') +
            select(t("المصدر", "Source"), "sourceId", [["", t("اختر مصدرًا", "Select a source")], ...sources.map(source => [source.id, source.title])], "") +
            input(t("ملاحظة المرجع", "Reference note"), "referenceNote"), t("احفظ المسودة", "Save draft"));
        formAction(editor.body.querySelector("form"), async form => {
            const values = fields(form);
            const change = {operation: "UPDATE", targetType: "VILLAGE", targetId: draft.villageId,
                fieldName: values.fieldName, newValue: numericFields.has(values.fieldName) ? Number(values.newValue) : values.newValue};
            if (numericFields.has(change.fieldName) && !Number.isFinite(change.newValue)) {
                notify(t("أدخل رقمًا صالحًا.", "Enter a valid number."));
                return;
            }
            if (values.changeReason) change.changeReason = values.changeReason;
            if (values.sourceId) change.citations = [{sourceId: values.sourceId, referenceNote: values.referenceNote || undefined}];
            const base = assigned ? ASSIGNMENTS + "/" + encodeURIComponent(draft.requestId) : EDITOR + "/villages/" + encodeURIComponent(draft.villageId);
            const body = {changes: [change]};
            if (draft.requestId) Object.assign(body, {requestId: draft.requestId, expectedVersion: draft.version});
            const saved = await request(apiPath(draft._links?.update, base), {method: "PATCH", body});
            notify(t("تم حفظ المسودة.", "Draft saved."));
            refresh();
            if (editor.active()) openDraft((assigned ? ASSIGNMENTS : DRAFTS) + "/" + encodeURIComponent(saved.requestId), assigned, refresh);
        });
    } catch (error) {
        if (editor.active()) editor.body.innerHTML = failure(error);
    }
}

/** Loads eligible revisors and submits the draft version to the selected reviewer. */
async function submitDraft(draft, path, reviewPath, refresh) {
    const resubmitting = Boolean(draft._links?.resubmit);
    const title = resubmitting ? t("أعد إرسال المسودة", "Resubmit the draft") : t("أرسل المسودة للمراجعة", "Submit draft for review");
    const submit = dialogView(title, loading());
    try {
        const result = await request(apiPath(draft._links?.revisors, EDITOR + "/revisors"));
        if (!submit.active()) return;
        const revisors = Array.isArray(result) ? result : result.content;
        if (!revisors?.length) {
            submit.body.innerHTML = empty(t("ما في مراجعين متاحين.", "No eligible reviewers are available."));
            return;
        }
        submit.body.innerHTML = operationForm(select(t("المراجع", "Reviewer"), "revisorId",
            revisors.map(item => [item.id, item.fullName]), "", true), t("أكد الإرسال", "Confirm submission"));
        formAction(submit.body.querySelector("form"), async form => {
            const target = resubmitting
                ? apiPath(draft._links.resubmit, submissionPath(draft.requestId) + "/resubmit")
                : apiPath(draft._links?.submit, path + "/submit");
            await request(target, {
                method: "POST", body: {expectedVersion: draft.version, revisorId: fields(form).revisorId},
            });
            notify(t("تم إرسال المسودة للمراجعة.", "Draft submitted for review."));
            refresh();
            if (submit.active()) openReview(reviewPath, refresh);
        });
    } catch (error) {
        if (submit.active()) submit.body.innerHTML = failure(error);
    }
}
