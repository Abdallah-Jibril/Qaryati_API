/** Local photographs with their Wikimedia Commons credits and reuse licenses. */
const commonsPhotographs = [
    [null, "Sebastia", "سبسطية",
        "sebastia.ff6c85946019.webp", "sebastia-thumb.1fe6db0cff0e.webp",
        "Sebastia_vill.jpg", "Shuki", "licenses/by-sa/3.0", "CC BY-SA 3.0",
        ["سبسطية من السفح المقابل، 2009", "Sebastia from the opposite hillside, 2009"]],
    [null, "Aboud", "عابود",
        "aboud.e0fc21fc915f.webp", "aboud-thumb.94c9b12bf2c9.webp",
        "Abud-132243.jpg", "Bukvoed", "licenses/by/4.0", "CC BY 4.0",
        ["عابود من جهة كنيسة القديسة بربارة، 2017", "Aboud from near St Barbara’s Church, 2017"]],
    [null, "Taybeh", "الطيبة",
        "taybeh.e456aa67121f.webp", "taybeh-thumb.fd0b7312ebc9.webp",
        "Taybeh2.jpg", "Magister", "licenses/by-sa/3.0", "CC BY-SA 3.0",
        ["بيوت الطيبة على التلّ", "Homes on Taybeh’s hillside"]],
    [null, "Abasan al Kabira", "عبسان الكبيرة",
        "abasan-kabira.a4bf303f7b0f.webp", "abasan-kabira-thumb.06ecd7cae7b9.webp",
        "Landscape_of_the_village_of_Abasan.jpg", "Anwar Abu Zarifa", "publicdomain/mark/1.0", "Public domain",
        ["عبسان الكبيرة وحقولها، صيف 2006", "Abasan al Kabira and its fields, summer 2006"]],
    [null, "Lifta", "لفتا",
        "lifta.b2efd8d294c3.webp", "lifta-thumb.f742736f0470.webp",
        "Lifta_houses_-_panoramio.jpg", "Mujaddara", "licenses/by-sa/3.0", "CC BY-SA 3.0",
        ["بيوت لفتا الحجرية ومدرّجاتها، 2011", "Lifta’s stone houses and terraces, 2011"]],
    [null, "Suba", "صوبا",
        "suba.36e4e7f8d374.webp", "suba-thumb.3c9d66d21fb0.webp",
        "SubaRuins.jpg", "Doron", "licenses/by-sa/3.0", "CC BY-SA 3.0",
        ["بقايا البيوت الحجرية في موقع صوبا", "Stone house remains at the historic site of Suba"]],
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

/** Village photographs served by their public archives. */
const archivePhotographs = [
    [null, "Al-Abbasiyya", "العباسية", {
        src: "https://pal48.ps/images/articles/441/151728598755.webp",
        source: "https://pal48.ps/ar/article/441/العباسية",
        author: "Palestine Our Home", beforeNakba: true,
    }],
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

/** Locally identified Gaza village photographs served by the Palestinian Villages Encyclopedia. */
const gazaPhotographs = [
    ["Al Qarara", "القرارة", 1298, "101701688116.jpg", ["منظر عام للقرارة", "View of Al Qarara"]],
    ["Khuza'a", "خزاعة", 1165, "161705378478_1.jpg", ["منظر لخزاعة قبل الحرب", "Khuza’a before the war"]],
    ["Abasan al Jadida", "عبسان الجديدة", 1187, "131705831172.jpg", ["منظر عام لعبسان الجديدة", "View of Abasan al Jadida"]],
    ["Al Musaddar", "المصدر", 1174, "151686672494_3.jpg", ["إطلالة على بيوت المصدر وأراضيها", "Homes and fields in Al Musaddar"]],
    ["Juhor ad Dik", "جحر الديك", 1170, "141705981128.jpg", ["منظر عام لجحر الديك", "View of Juhor ad Dik"]],
    ["Umm an Naser", "أم النصر", 1296, "9dfc7518-779b-424a-bc9b-2242fb05ac43 (1).jfif",
        ["إطلالة على أم النصر عند الغروب، 2021", "Umm an Naser at sunset, 2021"]],
];

const creditById = new Map();
const creditBySeedName = new Map();
const seedName = (english, arabic) => `${english?.trim().toLowerCase()}|${arabic?.trim()}`;
const localPhotographs = commonsPhotographs.map(([id, english, arabic, filename, thumbnail, sourceFile, author,
    license = "licenses/by-sa/4.0", licenseName = "CC BY-SA 4.0", caption]) => [id, english, arabic, {
    src: "/ui/assets/media/" + filename, thumbnail: "/ui/assets/media/" + thumbnail,
    source: "https://commons.wikimedia.org/wiki/File:" + sourceFile,
    author, license: `https://creativecommons.org/${license}/`, licenseName, caption,
}]);
for (const [id, english, arabic, photo] of [...localPhotographs, ...archivePhotographs]) {
    if (id) creditById.set(id, photo);
    creditBySeedName.set(seedName(english, arabic), photo);
}
for (const [english, arabic, article, filename, caption] of gazaPhotographs) {
    const encyclopedia = "https://www.palqura.com";
    creditBySeedName.set(seedName(english, arabic), {
        src: `${encyclopedia}/images/article/${article}/${encodeURIComponent(filename)}`,
        source: `${encyclopedia}/ar/article/${article}#village-images-slider`,
        archive: ["موسوعة القرى الفلسطينية", "Palestinian Villages Encyclopedia"],
        caption,
    });
}
creditBySeedName.set(seedName("Kafr Rumman", "كفر رمان"), {
    src: "/ui/assets/media/kafr-rumman.2ec9b2d8ea5f.webp",
    thumbnail: "/ui/assets/media/kafr-rumman-thumb.103a4e7e217f.webp",
    author: "مهند قدارة",
});
creditBySeedName.set(seedName("Al-Shaykh Muwannis", "الشيخ مونس"), {
    src: "https://www.palqura.com/images/article/300/131652263305_4.jpg",
    source: "https://www.palqura.com/ar/article/300#village-images-slider",
    archive: ["موسوعة القرى الفلسطينية", "Palestinian Villages Encyclopedia"],
    beforeNakba: true,
    caption: ["منظر عام لقرية الشيخ مونس قبل النكبة", "Al-Shaykh Muwannis village before the Nakba"],
    landmark: {
        src: "/ui/assets/media/shaykh-muwannis-green-house.b64287c674bd.webp",
        source: "https://commons.wikimedia.org/wiki/File:Casa_verde_157.jpg",
        author: "Ori~",
        license: "https://commons.wikimedia.org/wiki/Template:Attribution",
        licenseName: "Attribution",
        caption: ["البيت الأخضر في موقع الشيخ مونس، 2009", "The Green House at the village site, 2009"],
    },
});

/** Matches a photo by village ID, with a bilingual match for independently seeded development databases. */
export function villagePhotograph(village) {
    return creditById.get(village.id) ?? creditBySeedName.get(seedName(village.englishName, village.arabicName));
}
