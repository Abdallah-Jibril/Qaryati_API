import {apiPath, request} from "../core/api.mjs";
import {label, localizedName, number, t, year} from "../core/i18n.mjs";
import {closeDialog, dialogView, e, empty, failure, fields, icon, loading, options, rows} from "../core/ui.mjs";
import {suggestCorrection, suggestVillage} from "./contributions.mjs";
import {createMap, hasCoordinates} from "./map.mjs";
import {profileTranslations} from "./profile-translations.mjs";
import {villagePhotograph} from "./village-photos.mjs";

/** Base catalog path used by directory and village navigation. */
export const VILLAGES = "/api/v1/geography/villages";
const BROWSE_SIZE = 8;
const API_PAGE_SIZE = 100;
const state = {
    name: "", governorateId: "", mode: "catalog", page: 0,
    nearbyOrigin: "village", nearbyInputs: {villageId: "", latitude: "", longitude: "", radiusKm: "10"},
    nearbyQuery: null, nearbyCenter: null,
};

/** Resolves the selected village's details link. */
export function villagePath(item) {
    return apiPath(item._links?.self, VILLAGES + "/" + encodeURIComponent(item.id));
}

/** Pages the directory independently of the map, which shows every matching village. */
export function mountCatalog(container) {
    container.innerHTML = `
        <div class="page-width">
            <section class="hero" aria-labelledby="hero-title">
                <picture class="hero-art" aria-hidden="true">
                    <source media="(max-width: 680px)" srcset="/ui/assets/media/qaryati-hero-mobile.bcc1b05d599f.webp">
                    <img src="/ui/assets/media/qaryati-hero.b038a6d9ff7a.webp" alt="" fetchpriority="high">
                </picture>
                <div class="hero-content">
                    <p class="hero-label">${icon("map", 19)} ${t("دليل القرى الفلسطينية", "Palestinian Village Atlas")}</p>
                    <h1 id="hero-title">${t("اكتشف قرى فلسطين", "Discover the villages of Palestine")}</h1>
                    <p class="hero-intro">${t("تصفّح القرى على الخريطة، واقرأ عن تاريخها وتراثها وحياة أهلها.", "Explore the map and discover the history, heritage, and everyday life of Palestinian villages.")}</p>
                    <button type="button" class="btn hero-link" data-open-directory>${icon("map", 18)}${t("تصفّح القرى", "Browse villages")}${icon("chevron", 16)}</button>
                </div>
            </section>
            <section class="explorer" aria-label="${t("استكشف القرى", "Explore villages")}">
                <aside class="directory">
                    <div class="directory-title">
                        <span class="section-icon">${icon("map")}</span>
                        <div><h2>${t("دليل القرى", "Village directory")}</h2>
                        <p>${t("اختر قرية لعرض تفاصيلها", "Select a village to explore its details")}</p></div>
                    </div>
                    <div class="segmented" aria-label="${t("نوع البحث", "Search mode")}">
                        <button type="button" data-mode="catalog">${icon("search", 17)}${t("البحث بالاسم", "By name")}</button>
                        <button type="button" data-mode="nearby">${icon("compass", 17)}${t("قرى قريبة", "Nearby")}</button>
                    </div>
                    <form id="catalog-filters" class="catalog-filters">
                        <label class="search-control">${icon("search", 19)}
                            <input name="name" type="search" aria-label="${t("اسم القرية", "Village name")}" placeholder="${t("ابحث عن قرية…", "Search for a village…")}" value="${e(state.name)}" maxlength="100">
                        </label>
                        <label class="sr-only" for="governorate-filter">${t("المنطقة", "Area")}</label>
                        <div class="select-control">
                            <select name="governorateId" id="governorate-filter"><option value="">${t("كل المناطق", "All areas")}</option></select>
                            ${icon("chevron", 17)}
                        </div>
                    </form>
                    <form id="nearby-filters" class="catalog-filters nearby-filters" hidden>
                        <fieldset class="nearby-origin">
                            <legend>${t("مركز البحث", "Search center")}</legend>
                            <div class="segmented">
                                <button type="button" data-origin="village">${icon("pin", 16)}${t("قرية", "Village")}</button>
                                <button type="button" data-origin="coordinates">${icon("compass", 16)}${t("إحداثيات", "Coordinates")}</button>
                            </div>
                        </fieldset>
                        <div class="nearby-village-picker">
                            <label>${t("القرية", "Village")}
                                <span class="select-control">
                                    <select name="villageId" required></select>
                                    ${icon("chevron", 17)}
                                </span>
                            </label>
                            <button type="button" class="btn small secondary" data-retry-centers hidden>${t("أعد تحميل القرى", "Reload villages")}</button>
                        </div>
                        <div class="form-grid coordinates">
                            <label>${t("دائرة العرض", "Latitude")}<input name="latitude" type="number" min="-90" max="90" step="any" required value="${e(state.nearbyInputs.latitude)}"></label>
                            <label>${t("خط الطول", "Longitude")}<input name="longitude" type="number" min="-180" max="180" step="any" required value="${e(state.nearbyInputs.longitude)}"></label>
                        </div>
                        <label>${t("المسافة بالكيلومتر", "Radius in km")}<input name="radiusKm" type="number" min="0.001" max="100" step="any" value="${e(state.nearbyInputs.radiusKm)}" required></label>
                        <button type="submit" class="btn primary">${icon("search", 17)}${t("اعرض القرى القريبة", "Find nearby villages")}</button>
                    </form>
                    <div id="village-list" class="village-list" aria-live="polite">${loading()}</div>
                    <div id="village-pager" class="pager"></div>
                </aside>
                <div class="map-card">
                    <div class="map-toolbar"><div class="map-title">${icon("pin", 19)}<h2>${t("خريطة فلسطين", "Map of Palestine")}</h2></div>
                        <div class="map-actions">
                            <span id="map-count" aria-live="polite"></span>
                            <button type="button" class="icon-btn" data-map-reset aria-label="${t("إعادة ضبط الخريطة", "Reset map view")}" title="${t("إعادة ضبط الخريطة", "Reset map view")}">${icon("compass", 18)}</button>
                        </div>
                    </div>
                    <div id="village-map" class="map-canvas" aria-label="${t("خريطة تفاعلية للقرى الفلسطينية", "Interactive map of Palestinian villages")}"></div>
                </div>
            </section>
            <footer class="site-footer"><span>${t("قريتي · دليل القرى الفلسطينية", "Qaryati · Palestinian Village Atlas")}</span>
                <button type="button" class="btn text-btn" data-suggest>${icon("plus", 18)}${t("اقترح قرية", "Suggest a village")}</button>
            </footer>
        </div>`;

    container.querySelector("[data-open-directory]").onclick = () => {
        container.querySelector(".explorer").scrollIntoView({block: "start"});
        container.querySelector('input[name="name"]').focus({preventScroll: true});
    };
    const list = container.querySelector("#village-list");
    list.addEventListener("error", event => {
        const image = event.target;
        if (image.matches(".village-thumbnail")) {
            image.hidden = true;
            image.nextElementSibling.hidden = false;
        }
    }, true);
    const pager = container.querySelector("#village-pager");
    const catalogForm = container.querySelector("#catalog-filters");
    const nearbyForm = container.querySelector("#nearby-filters");
    const villagePicker = nearbyForm.elements.villageId;
    const retryCenters = nearbyForm.querySelector("[data-retry-centers]");
    const nearbySubmit = nearbyForm.querySelector('[type="submit"]');
    const governorate = catalogForm.elements.governorateId;
    const mapCount = container.querySelector("#map-count");
    let governorates = new Map();
    let active = true;
    let search;
    let delay;
    let centerVillages;
    let centerRequest;
    let centersFailed = false;
    const map = createMap(container.querySelector("#village-map"), openVillage);
    container.querySelector("[data-map-reset]").onclick = () => map.reset();

    request("/api/v1/geography/governorates").then(items => {
        if (!active) return;
        governorates = new Map(items.map(item => [item.id, item]));
        governorate.innerHTML = options([["", t("كل المناطق", "All areas")],
            ...items.map(item => [item.id, localizedName(item)])], state.governorateId);
        renderPlaceNames();
        if (centerVillages) renderCenterChoices();
    }).catch(() => {
        if (active) governorate.options[0].textContent = t("المحافظات غير متاحة", "Governorates unavailable");
    });

    function renderPlaceNames() {
        list.querySelectorAll("[data-governorate]").forEach(node => {
            node.textContent = localizedName(governorates.get(node.dataset.governorate));
        });
    }

    /** Keeps the list of possible search centers independent of the current result filters. */
    function renderCenterChoices() {
        const coordinateMode = state.nearbyOrigin === "coordinates";
        const placeholder = centersFailed ? t("القائمة غير متاحة", "Village list unavailable")
            : !centerVillages ? t("جارٍ تحميل القرى…", "Loading villages…")
            : centerVillages.length ? t("اختر قرية", "Choose a village")
            : t("ما في قرى منشورة بإحداثيات.", "No published villages have coordinates.");
        const choices = (centerVillages || []).map(village => {
            const name = localizedName(village);
            const region = localizedName(governorates.get(village.governorateId));
            return [village.id, region ? `${name} · ${region}` : name];
        });
        villagePicker.innerHTML = options([["", placeholder], ...choices], state.nearbyInputs.villageId);
        villagePicker.disabled = coordinateMode || !centerVillages?.length;
        retryCenters.hidden = !centersFailed;
        nearbySubmit.disabled = !coordinateMode && !centerVillages?.length;
    }

    /** Loads published villages only when the village picker needs its options. */
    async function loadCenterChoices() {
        if (centerVillages || centerRequest) return;
        centersFailed = false;
        centerRequest = new AbortController();
        renderCenterChoices();
        try {
            centerVillages = (await loadMatches(VILLAGES, {}, centerRequest.signal)).filter(hasCoordinates);
        } catch {
            centersFailed = true;
        } finally {
            centerRequest = undefined;
            if (active) renderCenterChoices();
        }
    }

    function setMode() {
        const nearby = state.mode === "nearby";
        const coordinateMode = state.nearbyOrigin === "coordinates";
        catalogForm.hidden = nearby;
        nearbyForm.hidden = !nearby;
        nearbyForm.querySelector(".nearby-village-picker").hidden = coordinateMode;
        nearbyForm.querySelector(".coordinates").hidden = !coordinateMode;
        nearbyForm.elements.latitude.disabled = !coordinateMode;
        nearbyForm.elements.longitude.disabled = !coordinateMode;
        nearbyForm.querySelectorAll("[data-origin]").forEach(button => {
            button.setAttribute("aria-pressed", String(button.dataset.origin === state.nearbyOrigin));
        });
        renderCenterChoices();
        if (nearby && !coordinateMode && !centersFailed) loadCenterChoices();
        container.querySelectorAll("[data-mode]").forEach(button => {
            button.setAttribute("aria-pressed", String(button.dataset.mode === state.mode));
        });
    }

    async function load() {
        search?.abort();
        search = new AbortController();
        const signal = search.signal;
        const nearby = state.mode === "nearby";
        const center = nearby && state.nearbyOrigin === "village" ? state.nearbyCenter : null;
        pager.innerHTML = "";
        mapCount.textContent = "";
        map.draw([], {center});
        if (nearby && !state.nearbyQuery) {
            list.innerHTML = empty(state.nearbyOrigin === "village"
                ? t("اختر قرية وحدّد المسافة للبحث حولها.", "Choose a village and a radius to search around it.")
                : t("أدخل الإحداثيات والمسافة لعرض القرى القريبة.", "Enter coordinates and a radius to find nearby villages."));
            return;
        }
        list.innerHTML = loading();
        try {
            const query = nearby ? state.nearbyQuery : {name: state.name, governorateId: state.governorateId};
            const items = await loadMatches(nearby ? VILLAGES + "/nearby" : VILLAGES, query, signal);
            if (!active || signal.aborted) return;
            if (!nearby && !query.name && !query.governorateId) {
                centerVillages = items.filter(hasCoordinates);
                centersFailed = false;
            }
            renderPage(items);
            const pins = items.filter(hasCoordinates);
            map.draw(pins, {focus: Boolean(nearby || query.name || query.governorateId), center});
            mapCount.textContent = pins.length === items.length
                ? `${number(pins.length)} ${center ? t("قريبة", "nearby") : t("على الخريطة", "on the map")}`
                : t(`${number(pins.length)} من ${number(items.length)} على الخريطة`, `${number(pins.length)} of ${number(items.length)} on the map`);
        } catch (error) {
            if (active && !signal.aborted) list.innerHTML = failure(error);
        }
    }

    function renderPage(items) {
        const start = state.page * BROWSE_SIZE;
        const page = items.slice(start, start + BROWSE_SIZE);
        list.innerHTML = page.length ? page.map(item => `
            <button type="button" class="village-row" data-village>
                ${directoryThumbnail(item)}
                <span class="village-name"><strong>${e(localizedName(item))}</strong>
                    <span data-governorate="${e(item.governorateId)}"></span></span>
                ${item.distanceKm == null ? `<span class="village-row-arrow">${icon("chevron", 17)}</span>`
                    : `<span class="distance">${number(item.distanceKm, 2)} ${t("كم", "km")}</span>`}
            </button>`).join("") : empty(t("ما لقينا قرى حسب البحث الحالي.", "No villages match this search."));
        list.scrollTop = 0;
        renderPlaceNames();
        list.querySelectorAll("[data-village]").forEach((button, index) => {
            button.onclick = () => openVillage(page[index]);
        });
        rows(pager, {page: state.page, totalElements: items.length, totalPages: Math.ceil(items.length / BROWSE_SIZE)},
            next => { state.page = next; renderPage(items); });
    }

    async function openVillage(item) {
        if (!active) return;
        const view = dialogView(localizedName(item), loading(), true);
        try {
            const village = await request(villagePath(item));
            if (!view.active()) return;
            renderDetails(view.body, village, governorates.get(village.governorateId), () => {
                state.nearbyOrigin = "village";
                state.nearbyInputs.villageId = village.id;
                state.nearbyCenter = village;
                if (!nearbyForm.elements.radiusKm.validity.valid) {
                    state.nearbyInputs.radiusKm = "10";
                    nearbyForm.elements.radiusKm.value = "10";
                }
                state.nearbyQuery = {villageId: village.id, radiusKm: state.nearbyInputs.radiusKm};
                state.mode = "nearby";
                state.page = 0;
                closeDialog();
                setMode();
                load();
                nearbyForm.scrollIntoView({behavior: "smooth", block: "nearest"});
            });
            const timeline = view.body.querySelector("[data-timeline]");
            try {
                const result = await request(apiPath(village._links?.timeline, villagePath(item) + "/timeline"));
                if (view.active()) timeline.innerHTML = renderTimeline(result.events);
            } catch (error) {
                if (view.active()) timeline.innerHTML = failure(error);
            }
        } catch (error) {
            if (view.active()) view.body.innerHTML = failure(error);
        }
    }

    function searchCatalog(event) {
        event.preventDefault();
        clearTimeout(delay);
        Object.assign(state, fields(catalogForm), {page: 0});
        load();
    }
    catalogForm.onsubmit = searchCatalog;
    governorate.onchange = searchCatalog;
    catalogForm.elements.name.oninput = event => {
        clearTimeout(delay);
        delay = setTimeout(() => { if (state.mode === "catalog") searchCatalog(event); }, 300);
    };
    nearbyForm.oninput = () => Object.assign(state.nearbyInputs, fields(nearbyForm));
    /** Previews a new center immediately and clears results from the previous center. */
    villagePicker.onchange = () => {
        state.nearbyInputs.villageId = villagePicker.value;
        state.nearbyCenter = centerVillages?.find(village => village.id === villagePicker.value) ?? null;
        state.nearbyQuery = null;
        state.page = 0;
        load();
    };
    nearbyForm.onsubmit = event => {
        event.preventDefault();
        state.nearbyQuery = fields(nearbyForm);
        Object.assign(state.nearbyInputs, state.nearbyQuery);
        state.page = 0;
        load();
    };
    retryCenters.onclick = loadCenterChoices;
    nearbyForm.querySelectorAll("[data-origin]").forEach(button => {
        button.onclick = () => {
            if (state.nearbyOrigin === button.dataset.origin) return;
            state.nearbyOrigin = button.dataset.origin;
            state.nearbyQuery = null;
            state.page = 0;
            setMode();
            load();
        };
    });
    container.querySelectorAll("[data-mode]").forEach(button => {
        button.onclick = () => {
            if (state.mode === button.dataset.mode) return;
            clearTimeout(delay);
            state.mode = button.dataset.mode;
            state.page = 0;
            setMode();
            load();
        };
    });
    container.querySelector("[data-suggest]").onclick = suggestVillage;
    setMode();
    load();
    return () => { active = false; clearTimeout(delay); search?.abort(); centerRequest?.abort(); map.dispose(); };
}

/** Uses the local thumbnail or lazy-loads the credited archive photograph. */
function directoryThumbnail(village) {
    const photograph = villagePhotograph(village);
    const source = photograph?.thumbnail ?? photograph?.src;
    return `${source ? `<img class="village-thumbnail" src="${e(source)}" width="54" height="40" alt="" loading="lazy" decoding="async" fetchpriority="low" referrerpolicy="no-referrer">` : ""}
        <span class="village-icon"${source ? " hidden" : ""}>${icon("pin", 19)}</span>`;
}

/** Collects every result page so the map reflects the whole filtered set. */
async function loadMatches(path, query, signal) {
    const items = new Map();
    let result;
    let page = 0;
    do {
        result = await request(path, {query: {...query, page, size: API_PAGE_SIZE}, signal});
        for (const item of result.content) items.set(item.id, item);
        page++;
    } while (page < result.totalPages);
    return [...items.values()];
}

/** Fills the published village dialog and wires the nearby and correction actions. */
function renderDetails(container, village, governorate, findNearby) {
    const facts = [
        [t("المنطقة", "Area"), localizedName(governorate)],
        [t("الارتفاع", "Elevation"), village.elevationMeters == null ? null : `${number(village.elevationMeters, 2)} ${t("متر", "m")}`],
        [t("المساحة", "Land area"), village.landAreaDunams == null ? null : `${number(village.landAreaDunams, 2)} ${t("دونم", "dunams")}`],
        [t("الهيئة المحلية", "Local authority"), profileText(village.localAuthorityName)],
    ].filter(([, value]) => value);
    const paragraphs = [[t("الموقع", "Location"), profileText(village.locationDescription)],
        [t("أصل التسمية", "Name origin"), profileText(village.nameOrigin)],
        [t("لمحة تاريخية", "Historical overview"), profileText(village.historicalOverview)]].filter(([, value]) => value);
    const photograph = villagePhotograph(village);
    container.innerHTML = `
        ${villageImage(village, photograph)}
        <dl class="facts">${facts.map(([name, value]) => `<div><dt>${name}</dt><dd dir="auto">${e(value)}</dd></div>`).join("")}</dl>
        ${paragraphs.map(([name, value]) => `<section class="detail-section"><h3>${name}</h3><p dir="auto">${e(value)}</p></section>`).join("")}
        ${renderPopulation(village.highlights?.populationHistory)}
        ${renderHighlights(village.highlights)}
        ${photograph?.landmark ? `<section class="detail-section">${villageImage(village, photograph.landmark, true)}</section>` : ""}
        <section class="detail-section"><h3>${icon("clock", 19)}${t("الخط الزمني", "Timeline")}</h3><div data-timeline>${loading()}</div></section>
        <div class="action-row">
            ${hasCoordinates(village) ? `<button class="btn primary" type="button" data-nearby>${icon("compass", 18)}${t("قرى قريبة", "Nearby villages")}</button>` : ""}
            <button class="btn secondary" type="button" data-correction>${t("اقترح تصحيحًا", "Suggest a correction")}</button>
        </div>`;
    container.querySelectorAll(".village-photo img").forEach(image => {
        const showImageUnavailable = () => {
            image.hidden = true;
            const frame = image.closest("figure");
            frame.querySelector("figcaption strong").textContent = frame.querySelector("figcaption a")
                ? t("اعرضها من المصدر", "View at the source")
                : t("الصورة غير متاحة حاليًا", "Photograph currently unavailable");
        };
        image.addEventListener("error", showImageUnavailable, {once: true});
        if (image.complete && !image.naturalWidth) showImageUnavailable();
    });
    const nearby = container.querySelector("[data-nearby]");
    if (nearby) nearby.onclick = findNearby;
    container.querySelector("[data-correction]").onclick = () => suggestCorrection(village);
}

/** Selects a reviewed translation when the published text is in the other language. */
function profileText(value, untranslated = t("الترجمة العربية غير متاحة بعد.", "English translation is not available yet.")) {
    const text = value?.trim();
    if (!text) return "";
    const hasArabic = /\p{Script=Arabic}/u.test(text);
    const needsTranslation = t(!hasArabic && /\p{Script=Latin}/u.test(text), hasArabic);
    return needsTranslation ? (profileTranslations.get(text) ?? untranslated) : text;
}

/** Renders the village photograph with a link to its source and available license. */
function villageImage(village, photograph, lazy = false) {
    if (!photograph) return "";
    const caption = photograph.caption ? t(...photograph.caption) : photograph.beforeNakba
        ? t("العباسية قبل النكبة", "Al-Abbasiyya before the Nakba")
        : t("صورة للقرية", "Village photograph");
    const credit = photograph.archive ? t(...photograph.archive) : photograph.author;
    return `<figure class="village-photo${photograph.beforeNakba ? " village-archive" : ""}">
        <img src="${e(photograph.src)}" alt="${e(localizedName(village) + " · " + caption)}"${lazy ? ' loading="lazy"' : ""} decoding="async" referrerpolicy="no-referrer">
        <figcaption><strong>${caption}</strong><span>
            ${photograph.source
                ? `<a href="${e(photograph.source)}" target="_blank" rel="noopener noreferrer">${e(credit)}</a>`
                : e(credit)}
            ${photograph.license ? ` · <a href="${e(photograph.license)}" target="_blank" rel="noopener noreferrer">${e(photograph.licenseName)}</a>` : ""}
            ${photograph.thumbnail ? " · " + t("مضغوطة للعرض", "Resized for display") : ""}
        </span></figcaption>
    </figure>`;
}

/** Shows the published profile categories that contain available records. */
function renderHighlights(highlights) {
    const sections = [
        ["grid", t("المرافق والخدمات", "Facilities and services"), highlights?.publicFacilities],
        ["pin", t("المعالم", "Landmarks"), highlights?.landmarks],
        ["file", t("التراث والأكلات والحرف", "Heritage, food and crafts"), highlights?.heritageItems],
        ["tree", t("الزراعة والأنشطة الاقتصادية", "Agriculture and local economy"), highlights?.economicActivities],
    ];
    return sections.filter(([, , items]) => items?.length).map(([symbol, heading, items]) => `
        <section class="detail-section">
            <h3>${icon(symbol, 19)}${heading}</h3>
            <ul class="profile-items">${items.map(item => `<li>
                <strong dir="auto">${e(profileText(localizedName(item), label(item.type)))}</strong>
                <span class="profile-item-type">${e(label(item.type))}</span>
                ${item.description ? `<p dir="auto">${e(profileText(item.description))}</p>` : ""}
            </li>`).join("")}</ul>
        </section>`).join("");
}

/** Displays population figures with their recorded years and statistical categories. */
function renderPopulation(records) {
    if (!records?.length) return "";
    return `<section class="detail-section">
        <h3>${icon("people", 19)}${t("السكان", "Population")}</h3>
        <ul class="population-history">${records.map(record => `<li>
            <strong>${number(record.population)}</strong>
            <span><time>${year(record.referenceYear)}</time> · ${e(label(record.recordType))}</span>
        </li>`).join("")}</ul>
    </section>`;
}

/** Renders the supplied historical events in the order returned by the API. */
function renderTimeline(events) {
    if (!events?.length) return empty(t("ما في أحداث منشورة لهالقرية.", "No historical events have been published for this village."));
    return `<ol class="timeline">${events.map(event => `<li><time>${year(event.startYear)}${event.endYear == null ? "" : " – " + year(event.endYear)}</time>
        <div><strong dir="auto">${e(profileText(event.title, t("حدث تاريخي", "Historical event")))}</strong><p dir="auto">${e(profileText(event.description))}</p></div></li>`).join("")}</ol>`;
}
