/** Local photographs with their Wikimedia Commons credits and reuse licenses. */
const commonsPhotographs = [
    ["1ba71a14-d0b4-4a5c-afdc-132f0b339a67", "Battir", "بتير",
        "battir.62a112c1f14e.webp", "battir-thumb.cec822ff6f6a.webp",
        "Village_of_Battir.jpg", "Labour Palestine", "licenses/by/2.0", "CC BY 2.0"],
    ["b5b9a1c4-2463-4f87-bbc2-5546c732b464", "Deir Istiya", "دير إستيا",
        "deir-istiya.55c385b58a86.webp", "deir-istiya-thumb.dfd63f3be2f0.webp",
        "Deir-Istiya-152347.jpg", "Bukvoed", "licenses/by/4.0", "CC BY 4.0"],
    ["91abd8da-8ad9-4e13-bb38-c18c2e66ddea", "Husan", "حوسان",
        "husan.28b9e213fb9b.webp", "husan-thumb.c18bf7c216ee.webp", "Hosan_Village.jpg", "Urjuwan Najjar"],
    ["888a275a-a615-42f8-bba9-006b61ea870f", "Kifl Haris", "كفل حارس",
        "kifl-haris.6eb3baff3dd2.webp", "kifl-haris-thumb.5100863852e7.webp",
        "KiflHaret44.jpg", "Yaakov", "licenses/by-sa/3.0", "CC BY-SA 3.0"],
    ["557b2cb8-6ffc-49d5-bdea-70d5f2393fb1", "Qarawat Bani Hassan", "قراوة بني حسان",
        "qarawat-bani-hassan.45ecd1c41652.webp", "qarawat-bani-hassan-thumb.3318d692d17e.webp",
        "Qarawat_Bani_Hassan.png", "CEuaJB8piyxC", "publicdomain/zero/1.0", "CC0"],
    ["f21a491f-428a-4dbd-a995-08682ad0bcf3", "Qarawat Bani Zeid", "قراوة بني زيد",
        "qarawat-bani-zeid.7cda99335f4f.webp", "qarawat-bani-zeid-thumb.bf3f20bee392.webp",
        "Qarawat0479.JPG", "Yaakov", "licenses/by-sa/3.0", "CC BY-SA 3.0"],
    ["214ae534-5f84-4fea-877b-ef1ea1135c7e", "Wadi Fukin", "وادي فوكين",
        "wadi-fukin.c4c492ea4dc8.webp", "wadi-fukin-thumb.9605e9c39024.webp", "Wadi_Fukin.jpg", "Davidbena"],
];

/** Attributed archive material for a historical locality. */
const abbasiyyaMap = {
    src: "/ui/assets/media/al-abbasiyya-map.7cfe395ac936.webp",
    thumbnail: "/ui/assets/media/al-abbasiyya-map-thumb.96126e5321fe.webp",
    source: "https://commons.wikimedia.org/wiki/File:Historical_map_series_for_the_area_of_al-%27Abbasiyya_(1940s).jpg",
    author: "Survey of Palestine", archive: true,
    license: "https://creativecommons.org/publicdomain/mark/1.0/", licenseName: "Public domain",
    historicalPhotograph: "https://www.palestineremembered.com/Jaffa/al-%27Abbasiyya/Picture119925.html",
};

/** Panoramas served by their original public archives. */
const archivePhotographs = [
    [null, "Al-Abbasiyya", "العباسية", abbasiyyaMap],
    ["f28bf0c0-e044-4fb7-be41-cff9bc7146ba", "Al Walaja", "الولجة", {
        src: "https://upload.wikimedia.org/wikipedia/commons/f/fa/Al-Walaja.jpg",
        source: "https://commons.wikimedia.org/wiki/File:Al-Walaja.jpg",
        author: "Shy halatzi", license: "https://www.gnu.org/licenses/fdl.html", licenseName: "GFDL",
    }],
    ["871d3b0e-efa2-4c10-8ec9-147f7c44a364", "Dar Salah", "دار صلاح", {
        src: "https://palqura.com/images/article/861/121655733675.jpg",
        source: "https://palqura.com/ar/article/861", author: "موسوعة القرى الفلسطينية",
    }],
    ["1a1a2fe9-099d-4ddb-bd1c-783b2dec42f4", "Zububa", "زبوبا", {
        src: "https://palqura.com/images/article/1406/121711360487.jpg",
        source: "https://palqura.com/ar/article/1406", author: "موسوعة القرى الفلسطينية",
    }],
];

const creditById = new Map();
const creditBySeedName = new Map();
const seedName = (english, arabic) => `${english?.trim().toLowerCase()}|${arabic?.trim()}`;
const localPhotographs = commonsPhotographs.map(([id, english, arabic, filename, thumbnail, sourceFile, author,
    license = "licenses/by-sa/4.0", licenseName = "CC BY-SA 4.0"]) => [id, english, arabic, {
    src: "/ui/assets/media/" + filename, thumbnail: "/ui/assets/media/" + thumbnail,
    source: "https://commons.wikimedia.org/wiki/File:" + sourceFile,
    author, license: `https://creativecommons.org/${license}/`, licenseName,
}]);
for (const [id, english, arabic, photo] of [...localPhotographs, ...archivePhotographs]) {
    if (id) creditById.set(id, photo);
    creditBySeedName.set(seedName(english, arabic), photo);
}

/** Matches a photo by village ID, with a bilingual match for independently seeded development databases. */
export function villagePhotograph(village) {
    return creditById.get(village.id) ?? creditBySeedName.get(seedName(village.englishName, village.arabicName));
}
