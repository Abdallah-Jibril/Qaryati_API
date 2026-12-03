const preferences = window.localStorage;

/** Stores the language and theme preferences used when mounting the UI. */
export const settings = {
    language: preferences.getItem("qaryati.language") === "en" ? "en" : "ar",
    theme: preferences.getItem("qaryati.theme") === "dark" ? "dark" : "light",
};

/** Selects the Arabic or English text for the active language. */
export function t(ar, en) {
    return settings.language === "ar" ? ar : en;
}

/** Applies and persists the browser language, direction, and theme. */
export function applySettings() {
    document.documentElement.lang = settings.language;
    document.documentElement.dir = t("rtl", "ltr");
    document.documentElement.dataset.theme = settings.theme;
    document.querySelector("meta[name=theme-color]").content = settings.theme === "dark" ? "#142521" : "#f6f5f0";
    document.querySelector(".skip").textContent = t("انتقل إلى المحتوى", "Skip to content");
    document.title = t("قريتي | دليل القرى الفلسطينية", "Qaryati | Palestinian Village Atlas");
    preferences.setItem("qaryati.language", settings.language);
    preferences.setItem("qaryati.theme", settings.theme);
}

/** Selects an item's display name, falling back to the other language when needed. */
export function localizedName(item) {
    if (!item) return "";
    return t(item.arabicName || item.englishName, item.englishName || item.arabicName) || "";
}

/** Formats numeric values using the site's current language. */
export function number(value, digits = 0) {
    return value == null ? "—" : new Intl.NumberFormat(settings.language, {maximumFractionDigits: digits}).format(value);
}

/** Formats a calendar year without a thousands separator. */
export function year(value) {
    return new Intl.NumberFormat(settings.language, {useGrouping: false}).format(value);
}

/** Formats a valid timestamp in the current language. */
export function date(value) {
    if (!value) return "—";
    return new Intl.DateTimeFormat(settings.language, {dateStyle: "medium", timeStyle: "short"}).format(new Date(value));
}

const labels = {
    ADMIN: ["أدمن", "Administrator"], EDITOR: ["محرّر", "Editor"], REVISOR: ["مراجع", "Reviewer"],
    SUBMITTED: ["بانتظار المراجعة", "Submitted"], ACCEPTED: ["مقبول", "Accepted"],
    REJECTED: ["مرفوض", "Rejected"], PENDING: ["معلّق", "Pending"],
    DRAFT: ["مسودة", "Draft"], IN_REVIEW: ["قيد المراجعة", "In review"],
    WITHDRAWN: ["مسحوب", "Withdrawn"], UPDATE_VILLAGE: ["تعديل قرية", "Village amendment"],
    PENDING_REVIEW: ["قيد المراجعة", "In review"],
    APPROVED: ["معتمد", "Approved"], PUBLISHED: ["منشورة", "Published"],
    ARCHIVED: ["مؤرشفة", "Archived"], ACTIVE: ["نشط", "Active"],
    SUSPENDED: ["موقوف", "Suspended"], DISABLED: ["معطّل", "Disabled"],
    OPEN: ["مفتوح", "Open"], ACKNOWLEDGED: ["تم الاطلاع", "Acknowledged"],
    RESOLVED: ["تمت المعالجة", "Resolved"], DISMISSED: ["تم التجاهل", "Dismissed"],
    CLOSED: ["مغلق", "Closed"], UNDER_REVIEW: ["قيد المعالجة", "Under review"],
    NO_ACTION: ["بدون إجراء", "No action"], PASSWORD_RESET_COMPLETED: ["تم تغيير كلمة المرور", "Password reset completed"],
    ACCOUNT_UNLOCKED: ["فُتح الحساب", "Account unlocked"], WARNING_ISSUED: ["تم إصدار تحذير", "Warning issued"],
    ACCOUNT_SUSPENDED: ["تم إيقاف الحساب", "Account suspended"],
    NEW_VILLAGE: ["قرية جديدة", "New village"], UPDATE: ["تعديل", "Update"],
    ADD: ["إضافة", "Add"], URL: ["رابط", "Web link"], BOOK: ["كتاب", "Book"],
    DOCUMENT: ["وثيقة", "Document"], OTHER: ["أخرى", "Other"],
    VILLAGE_COUNCIL: ["مجلس قروي", "Village council"], MUNICIPALITY: ["بلدية", "Municipality"],
    JOINT_COUNCIL: ["مجلس مشترك", "Joint council"],
    CENSUS: ["تعداد", "Census"], OFFICIAL_ESTIMATE: ["تقدير رسمي", "Official estimate"],
    RESEARCH_ESTIMATE: ["تقدير بحثي", "Research estimate"],
    SCHOOL: ["مدرسة", "School"], KINDERGARTEN: ["روضة", "Kindergarten"],
    CLINIC: ["عيادة", "Clinic"], HOSPITAL: ["مستشفى", "Hospital"],
    MOSQUE: ["مسجد", "Mosque"], CHURCH: ["كنيسة", "Church"], COMMUNITY_CENTER: ["مركز مجتمعي", "Community center"],
    ARCHAEOLOGICAL_SITE: ["موقع أثري", "Archaeological site"], HERITAGE_SITE: ["موقع تراثي", "Heritage site"],
    RELIGIOUS_SITE: ["موقع ديني", "Religious site"], TRADITIONAL_BUILDING: ["مبنى تراثي", "Traditional building"],
    SPRING: ["عين ماء", "Spring"], VIEWPOINT: ["مطل", "Viewpoint"], NATURAL_SITE: ["موقع طبيعي", "Natural site"],
    TRADITIONAL_CRAFT: ["حرفة تقليدية", "Traditional craft"], TRADITIONAL_FOOD: ["أكلة شعبية", "Traditional food"],
    TRADITIONAL_CLOTHING: ["لباس تراثي", "Traditional clothing"], AGRICULTURAL_PRACTICE: ["ممارسة زراعية", "Agricultural practice"],
    CUSTOM_OR_TRADITION: ["عادة أو تقليد", "Custom or tradition"], ORAL_HERITAGE: ["تراث شفوي", "Oral heritage"],
    FESTIVAL_OR_CELEBRATION: ["مهرجان أو احتفال", "Festival or celebration"],
    AGRICULTURE: ["زراعة", "Agriculture"], LIVESTOCK: ["تربية المواشي", "Livestock"],
    CRAFT: ["حرفة", "Craft"], INDUSTRY: ["صناعة", "Industry"], TRADE: ["تجارة", "Trade"],
    SERVICES: ["خدمات", "Services"], TOURISM: ["سياحة", "Tourism"],
};

/** Converts a known API code to its localized display label. */
export function label(value) {
    return labels[value] ? t(...labels[value]) : (value || "—");
}
