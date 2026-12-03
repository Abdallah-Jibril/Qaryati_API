import {localizedName, number, t} from "../core/i18n.mjs";

const PALESTINE_BOUNDS = [[31.19, 34.19], [32.56, 35.57]];
const OVERVIEW_PADDING = [34, 48];
const ZOOM_STEP = .25;
const IMAGERY = "https://a.tiles.maps.eox.at";
const SENTINEL_LAYER = "s2cloudless-2025_3857";
const TILE_URL = IMAGERY + "/wmts/1.0.0/" + SENTINEL_LAYER + "/default/g/{z}/{y}/{x}.jpg";
const IMAGERY_CREDIT = '<a href="https://cloudless.eox.at/" target="_blank" rel="noopener noreferrer">EOxCloudless</a>'
    + ' by <a href="https://maps.eox.at/" target="_blank" rel="noopener noreferrer">EOX IT Services GmbH</a>'
    + ' (Contains modified Copernicus Sentinel data 2025)';
const REGIONS = [
    [[31.41, 34.34], "قطاع غزة", "Gaza Strip"],
    [[32.46, 35.30], "جنين", "Jenin"],
    [[32.31, 35.03], "طولكرم", "Tulkarm"],
    [[32.22, 35.25], "نابلس", "Nablus"],
    [[31.90, 35.20], "رام الله", "Ramallah"],
    [[31.86, 35.46], "أريحا", "Jericho"],
    [[31.78, 35.23], "القدس", "Jerusalem"],
    [[31.70, 35.20], "بيت لحم", "Bethlehem"],
    [[31.53, 35.10], "الخليل", "Hebron"],
];

/** Checks that a village has a finite latitude and longitude before it is plotted. */
export function hasCoordinates(village) {
    return village?.latitude != null && village.longitude != null
        && Number.isFinite(Number(village.latitude)) && Number.isFinite(Number(village.longitude));
}

/** Keeps navigation around Palestine and displays pins for the complete matching set. */
export function createMap(element, selectVillage) {
    const leaflet = window.L;
    if (!leaflet) {
        element.innerHTML = '<p class="map-unavailable"></p>';
        element.firstElementChild.textContent = t("الخريطة غير متاحة حاليًا. تقدر تفتح القرى من القائمة.", "The map is unavailable. You can still open villages from the list.");
        return {draw() {}, reset() {}, dispose() {}};
    }

    const palestine = leaflet.latLngBounds(PALESTINE_BOUNDS);
    const map = leaflet.map(element, {zoomControl: false, scrollWheelZoom: true, minZoom: 7, maxZoom: 17,
        maxBounds: palestine.pad(.18), maxBoundsViscosity: 1, zoomSnap: ZOOM_STEP, zoomDelta: 1});
    let overviewBounds = palestine;
    let focusBounds = null;
    const frame = (bounds = overviewBounds) => {
        map.fitBounds(bounds, {padding: OVERVIEW_PADDING, maxZoom: 12, animate: false, reset: true});
    };

    /** Recalculates the widest allowed view from the available map dimensions. */
    function updateOverviewZoom() {
        const atOverview = map.getZoom() === map.getMinZoom();
        // Keep the projected tiles and vectors aligned when the search panel changes the map size.
        map.invalidateSize({animate: false});
        const size = map.getSize().subtract(leaflet.point(OVERVIEW_PADDING).multiplyBy(2));
        if (size.x <= 0 || size.y <= 0) return;
        const extent = map.project(overviewBounds.getSouthEast(), 0)
            .subtract(map.project(overviewBounds.getNorthWest(), 0));
        const scale = Math.min(size.x / extent.x, size.y / extent.y);
        const zoom = Math.floor(map.getScaleZoom(scale, 0) / ZOOM_STEP) * ZOOM_STEP;
        map.setMinZoom(Math.max(7, zoom));
        if (atOverview) frame(focusBounds || overviewBounds);
    }

    updateOverviewZoom();
    frame();
    leaflet.tileLayer(TILE_URL, {maxZoom: 17, maxNativeZoom: 14, noWrap: true, attribution: IMAGERY_CREDIT}).addTo(map);
    leaflet.control.zoom({position: "topright", zoomInTitle: t("تكبير", "Zoom in"),
        zoomOutTitle: t("تصغير", "Zoom out")}).addTo(map);
    leaflet.control.scale({imperial: false, position: "bottomleft"}).addTo(map);
    map.attributionControl.setPrefix(false);

    const north = leaflet.control({position: "topleft"});
    north.onAdd = () => {
        const direction = leaflet.DomUtil.create("div", "map-north");
        direction.setAttribute("aria-label", t("الشمال", "North"));
        direction.textContent = t("ش", "N");
        return direction;
    };
    north.addTo(map);

    const boundaries = new AbortController();
    fetch("/ui/assets/palestine.geojson", {signal: boundaries.signal})
        .then(response => response.ok ? response.json() : null)
        .then(data => {
            if (!data || boundaries.signal.aborted) return;
            leaflet.geoJSON(data, {interactive: false, style: {color: "#faf4d5", weight: 4,
                opacity: .74, fillColor: "#f0e5bb", fillOpacity: .38}}).addTo(map);
            leaflet.geoJSON(data, {interactive: false, style: {color: "#356148", weight: 2,
                opacity: .95, dashArray: "6 4", fill: false}}).addTo(map);
            map.attributionControl.addAttribution('<a href="https://www.naturalearthdata.com/downloads/10m-cultural-vectors/10m-admin-0-details/" target="_blank" rel="noopener noreferrer">Natural Earth</a>');
        }).catch(() => {});

    const labels = leaflet.layerGroup().addTo(map);
    for (const [point, arabic, english, water] of [
        ...REGIONS, [[32.04, 34.38], "البحر المتوسط", "Mediterranean Sea", true],
    ]) {
        const label = document.createElement("span");
        label.textContent = t(arabic, english);
        leaflet.marker(point, {interactive: false, keyboard: false, zIndexOffset: -1000,
            icon: leaflet.divIcon({className: water ? "map-region water" : "map-region", html: label,
                iconSize: [0, 0]})}).addTo(labels);
    }
    map.on("zoomend", () => {
        if (map.getZoom() > 12) labels.remove();
        else labels.addTo(map);
    });

    const markers = leaflet.layerGroup().addTo(map);
    const searchCenter = leaflet.layerGroup().addTo(map);
    let villages = [];
    const position = village => [village.latitude, village.longitude];

    /** Marks the chosen village separately from its nearby results. */
    function drawSearchCenter(center) {
        searchCenter.clearLayers();
        if (!center) return;
        const title = t("مركز البحث", "Search center") + " · " + localizedName(center);
        const tooltip = document.createElement("span");
        tooltip.textContent = title;
        leaflet.marker(position(center), {title, zIndexOffset: 1000, icon: leaflet.divIcon({
            className: "village-marker search-center-marker", html: "<span></span>", iconSize: [32, 36], iconAnchor: [16, 36],
        })}).bindTooltip(tooltip, {permanent: true, direction: "top", offset: [0, -36], className: "search-center-label"})
            .on("click", () => selectVillage(center)).addTo(searchCenter);
    }

    function drawMarkers() {
        markers.clearLayers();
        const groups = [];
        for (const village of villages) {
            const point = map.project(position(village));
            const group = groups.find(item => item.point.distanceTo(point) < 31);
            if (group) group.villages.push(village);
            else groups.push({point, villages: [village]});
        }
        for (const group of groups) {
            if (group.villages.length === 1) {
                const [village] = group.villages;
                const name = localizedName(village);
                const tooltip = document.createElement("span");
                tooltip.textContent = name;
                leaflet.marker(position(village), {title: name, icon: leaflet.divIcon({
                    className: "village-marker", html: '<span></span>', iconSize: [26, 30], iconAnchor: [13, 30],
                })}).bindTooltip(tooltip).on("click", () => selectVillage(village)).addTo(markers);
                continue;
            }
            const bounds = leaflet.latLngBounds(group.villages.map(position));
            const title = `${number(group.villages.length)} ${t("قرى قريبة من بعضها", "villages close together")}`;
            const marker = leaflet.marker(bounds.getCenter(), {title, icon: leaflet.divIcon({
                className: "village-cluster", html: number(group.villages.length), iconSize: [34, 34],
            })}).addTo(markers);
            marker.on("click", () => {
                if (map.getZoom() < map.getMaxZoom()) {
                    const zoom = Math.min(map.getMaxZoom(), Math.max(map.getZoom() + 2, map.getBoundsZoom(bounds, false, [96, 96])));
                    map.setView(bounds.getCenter(), zoom);
                    return;
                }
                const names = document.createElement("div");
                names.className = "map-village-choices";
                for (const village of group.villages) {
                    const button = document.createElement("button");
                    button.type = "button";
                    button.textContent = localizedName(village);
                    button.onclick = () => selectVillage(village);
                    names.append(button);
                }
                leaflet.popup().setLatLng(bounds.getCenter()).setContent(names).openOn(map);
            });
        }
    }

    map.on("zoomend", drawMarkers);
    const resizeObserver = new ResizeObserver(updateOverviewZoom);
    resizeObserver.observe(element);
    return {
        draw(items, {focus = false, center = null} = {}) {
            villages = items.filter(village => hasCoordinates(village) && village.id !== center?.id);
            const points = focus ? villages.map(position) : [];
            if (center) points.push(position(center));
            focusBounds = points.length ? leaflet.latLngBounds(points) : null;
            if (!focusBounds) {
                overviewBounds = leaflet.latLngBounds(PALESTINE_BOUNDS);
                for (const village of villages) overviewBounds.extend(position(village));
                updateOverviewZoom();
            }
            frame(focusBounds || overviewBounds);
            drawMarkers();
            drawSearchCenter(center);
        },
        reset() { frame(focusBounds || overviewBounds); },
        dispose() {
            boundaries.abort();
            resizeObserver.disconnect();
            map.remove();
        },
    };
}
