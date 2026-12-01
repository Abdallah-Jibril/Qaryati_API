import {request} from "../core/api.mjs";
import {localizedName, t} from "../core/i18n.mjs";
import {closeDialog, dialogView, e, failure, fields, formAction, formError, input, loading, notify, present, select, textarea} from "../core/ui.mjs";

const base = "/api/v1/contribution/visitor-suggestions";
const sourceTypes = ["URL", "DOCUMENT", "BOOK", "OTHER"];

/** Builds the shared village fields used when proposing or reviewing information. */
export function villageFields() {
    return [
        ["arabicName", t("الاسم العربي", "Arabic name")],
        ["englishName", t("الاسم الإنجليزي", "English name")],
        ["nameOrigin", t("أصل التسمية", "Name origin")],
        ["locationDescription", t("وصف الموقع", "Location description")],
        ["elevationMeters", t("الارتفاع بالمتر", "Elevation in meters")],
        ["landAreaDunams", t("المساحة بالدونم", "Area in dunams")],
        ["latitude", t("دائرة العرض", "Latitude")],
        ["longitude", t("خط الطول", "Longitude")],
    ];
}

/** Builds the required reference inputs for a visitor suggestion. */
function sourceFields() {
    return `${select(t("نوع المصدر", "Source type"), "sourceType", sourceTypes, "URL", true)}
        ${input(t("رابط المصدر أو مرجعه", "Source link or reference"), "sourceValue", "required")}
        ${input(t("عنوان المصدر", "Source title"), "sourceTitle", 'maxlength="100"')}
        ${textarea(t("ملاحظات", "Notes"), "explanation", 'rows="2"')}`;
}

/** Submits a sourced new-village suggestion with optional details and a Wikidata item ID. */
export async function suggestVillage() {
    const title = t("اقترح قرية جديدة", "Suggest a village");
    const view = dialogView(title, loading(), true);
    try {
        const governorates = await request("/api/v1/geography/governorates");
        if (!view.active()) return;
        view.body.innerHTML = `
            <p class="muted">${t("أضف اسم القرية ومرجعًا عنها حتى يراجعها فريق قريتي.", "Share the village name and a reference for the Qaryati team to review.")}</p>
            <form class="form-grid">
                ${input(t("الاسم العربي", "Arabic name"), "suggestedArabicName", 'required maxlength="100"')}
                ${input(t("الاسم الإنجليزي", "English name"), "suggestedEnglishName", 'required maxlength="100"')}
                ${select(t("المحافظة", "Governorate"), "governorateId", [["", t("اختر محافظة", "Select a governorate")], ...governorates.map(item => [item.id, localizedName(item)])], "", true)}
                ${input(t("وصف الموقع", "Location description"), "locationDescription")}
                ${input(t("دائرة العرض", "Latitude"), "latitude", 'type="number" step="0.000001" min="-90" max="90"')}
                ${input(t("خط الطول", "Longitude"), "longitude", 'type="number" step="0.000001" min="-180" max="180"')}
                ${sourceFields()}
                <details class="span-all form-details"><summary>${t("تفاصيل إضافية", "Additional details")}</summary><div class="form-grid">
                    ${input(t("أصل التسمية", "Name origin"), "nameOrigin", 'maxlength="1000"')}
                    ${input(t("معرّف Wikidata", "Wikidata item ID"), "wikidataId", 'pattern="Q[1-9][0-9]{0,11}" placeholder="Q2915285"')}
                    ${input(t("الارتفاع بالمتر", "Elevation in meters"), "elevationMeters", 'type="number" step="0.01" min="-500" max="10000"')}
                    ${input(t("المساحة بالدونم", "Area in dunams"), "landAreaDunams", 'type="number" step="0.01" min="0.01"')}
                    ${input(t("اسم الهيئة المحلية", "Local authority name"), "localAuthorityName", 'maxlength="50"')}
                    ${select(t("نوع الهيئة المحلية", "Local authority type"), "localAuthorityType", [["", "—"], "VILLAGE_COUNCIL", "MUNICIPALITY", "JOINT_COUNCIL", "OTHER"], "")}
                    ${input(t("عدد السكان", "Population"), "populationValue", 'type="number" min="1" step="1"')}
                    ${input(t("سنة التعداد", "Population year"), "referenceYear", 'type="number" min="1000" max="2200"')}
                    ${textarea(t("نبذة تاريخية", "Historical overview"), "historicalOverview", 'rows="3" maxlength="4000"')}
                </div></details>
                ${formError}
                <div class="form-actions"><button type="submit" class="btn primary">${t("أرسل الاقتراح", "Submit suggestion")}</button></div>
            </form>`;
        formAction(view.body.querySelector("form"), async form => {
            const {nameOrigin, elevationMeters, landAreaDunams, historicalOverview, localAuthorityName, localAuthorityType,
                populationValue, referenceYear, latitude, longitude, ...proposal} = fields(form);
            const details = present({nameOrigin, elevationMeters: numeric(elevationMeters), landAreaDunams: numeric(landAreaDunams),
                historicalOverview, localAuthorityName, localAuthorityType,
                population: populationValue || referenceYear ? {value: numeric(populationValue), referenceYear: numeric(referenceYear)} : undefined});
            const body = present({...proposal, latitude: numeric(latitude), longitude: numeric(longitude),
                details: Object.keys(details).length ? details : undefined});
            const result = await request(base + "/new-village", {method: "POST", body});
            submitted(result);
        });
    } catch (error) {
        if (view.active()) view.body.innerHTML = failure(error);
    }
}

/** Opens the correction form for the selected published village. */
export function suggestCorrection(village) {
    const title = t("اقترح تصحيحًا", "Suggest a correction");
    const view = dialogView(title, `<p class="muted">${e(localizedName(village))}</p>
        <form class="form-grid">
            ${select(t("المعلومة", "Field"), "fieldName", villageFields(), "arabicName", true)}
            ${input(t("القيمة المقترحة", "Proposed value"), "proposedValue", "required")}
            ${sourceFields()}${formError}
            <div class="form-actions"><button type="submit" class="btn primary">${t("أرسل التصحيح", "Submit correction")}</button></div>
        </form>`);
    formAction(view.body.querySelector("form"), async form => {
        const result = await request(base + "/correction", {method: "POST", body: {...present(fields(form)), villageId: village.id}});
        submitted(result);
    });
}

/** Converts a supplied form value to a number while preserving omitted values. */
function numeric(value) {
    return value === "" ? undefined : Number(value);
}

/** Closes the contribution form and displays the assigned submission reference. */
function submitted(result) {
    closeDialog();
    notify(t("تم إرسال اقتراحك للمراجعة. رقم الطلب ", "Your suggestion was submitted for review. Reference ") + result.id);
}
