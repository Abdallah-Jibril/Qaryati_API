-- =====================================================
-- SEED 20 PCBS-REFERENCED LOCALITIES FOR DEVELOPMENT
-- Names and locality codes are based on PCBS locality records.
-- Published records also contain sourced geographic and historical details.
-- Geographic points and historical facts are dated observations in their
-- cited sources. Source evidence is pending editorial assessment.

-- =====================================================
-- PCBS references:
-- Jenin: https://www.pcbs.gov.ps/Portals/_PCBS/Class/English/Geography/localities-2017-class.pdf
-- Salfit: https://www.pcbs.gov.ps/Portals/_PCBS/Class/English/Geography/localities-2017-class.pdf
-- Bethlehem: https://www.pcbs.gov.ps/Portals/_PCBS/Class/English/Geography/localities-2007-class.pdf
-- Ramallah & Al-Bireh: https://microdata.pcbs.gov.ps/statisticsIndicatorsTables.aspx?lang=en&table_id=701
-- Nablus (locality names and codes): https://www.pcbs.gov.ps/Portals/_Rainbow/Documents/NablusA.html
-- Nablus (locality records): https://www.pcbs.gov.ps/Portals/_Rainbow/Documents/nabls.htm
-- Gaza (locality names and historical locality type): https://www.pcbs.gov.ps/Portals/_Rainbow/Documents/gza.htm
-- Gaza locality list and codes (2017): https://www.pcbs.gov.ps/Portals/_PCBS/Class/English/Geography/localities-2017-class.pdf
-- Note: PCBS's 2017 census states Gaza localities are not classified as rural;
-- Gaza rows below are draft locality records and need editorial review before publication.
-- https://www.pcbs.gov.ps/Downloads/book2498.pdf

-- Fail atomically rather than update an existing village or silently skip a
-- missing governorate. This is a one-time seed, not an import or merge tool.
DO $$
BEGIN
    IF (SELECT COUNT(*) FROM governorates WHERE english_name IN
        ('Jenin', 'Salfit', 'Bethlehem', 'Ramallah & Al-Bireh', 'Nablus', 'Gaza')) <> 6 THEN
        RAISE EXCEPTION 'V4 requires all six referenced governorates';
    END IF;
    IF EXISTS (
        SELECT 1 FROM villages v JOIN governorates g ON g.id = v.governorate_id
        WHERE (g.english_name, v.english_name) IN (
          ('Jenin','Zububa'), ('Jenin','Rummana'), ('Jenin','Arabbuna'), ('Jenin','Al Jalama'),
          ('Salfit','Deir Istiya'), ('Salfit','Qarawat Bani Hassan'), ('Salfit','Qira'), ('Salfit','Kifl Haris'), ('Salfit','Marda'),
          ('Bethlehem','Al Walaja'), ('Bethlehem','Battir'), ('Bethlehem','Dar Salah'), ('Bethlehem','Husan'), ('Bethlehem','Wadi Fukin'),
          ('Ramallah & Al-Bireh','Qarawat Bani Zeid'), ('Nablus','Bizzariya'), ('Nablus','Burqa'), ('Nablus','Yasid'),
          ('Gaza','Madinat Ezahra'), ('Gaza','Juhor ad Dik')
        )
    ) THEN
        RAISE EXCEPTION 'V4 seed contains villages that already exist; review before importing';
    END IF;
END $$;

INSERT INTO villages
    (governorate_id, arabic_name, english_name, status, latitude, longitude,
     name_origin, location_description, elevation_meters, land_area_dunams,
     historical_overview, local_authority_name, local_authority_type)
SELECT governorates.id, seed.arabic_name, seed.english_name, seed.status,
       details.latitude, details.longitude, details.name_origin,
       details.location_description, details.elevation_meters, details.land_area_dunams,
       details.historical_overview, details.local_authority_name, details.local_authority_type
FROM (VALUES
          ('Jenin', 'زبوبا', 'Zububa', 'PUBLISHED', '010005'),
          ('Jenin', 'رمانة', 'Rummana', 'DRAFT', '010010'),
          ('Jenin', 'عربونة', 'Arabbuna', 'DRAFT', '010025'),
          ('Jenin', 'الجلمة', 'Al Jalama', 'DRAFT', '010030'),

          ('Salfit', 'دير إستيا', 'Deir Istiya', 'DRAFT', '251250'),
          ('Salfit', 'قراوة بني حسان', 'Qarawat Bani Hassan', 'PUBLISHED', '251275'),
          ('Salfit', 'قيرة', 'Qira', 'DRAFT', '251290'),
          ('Salfit', 'كفل حارس', 'Kifl Haris', 'DRAFT', '251295'),
          ('Salfit', 'مردا', 'Marda', 'DRAFT', '251300'),

          ('Bethlehem', 'الولجة', 'Al Walaja', 'DRAFT', '452170'),
          ('Bethlehem', 'بتير', 'Battir', 'PUBLISHED', '452175'),
          ('Bethlehem', 'دار صلاح', 'Dar Salah', 'DRAFT', '452225'),
          ('Bethlehem', 'حوسان', 'Husan', 'PUBLISHED', '452230'),
          ('Bethlehem', 'وادي فوكين', 'Wadi Fukin', 'DRAFT', '452235'),

          ('Ramallah & Al-Bireh', 'قراوة بني زيد', 'Qarawat Bani Zeid', 'PUBLISHED', '301455'),

          ('Nablus', 'بزارية', 'Bizzariya', 'DRAFT', '150660'),
          ('Nablus', 'برقة', 'Burqa', 'DRAFT', '150680'),
          ('Nablus', 'ياصيد', 'Yasid', 'DRAFT', '150695'),

          ('Gaza', 'مدينة الزهراء', 'Madinat Ezahra', 'DRAFT', '602900'),
          ('Gaza', 'جحر الديك', 'Juhor ad Dik', 'DRAFT', '603045')
     ) AS seed(governorate_name, arabic_name, english_name, status, pcbs_locality_code)
JOIN governorates ON governorates.english_name = seed.governorate_name
LEFT JOIN (VALUES
    ('Jenin', 'Zububa', 32.543460, 35.222740,
     'One account associates the name with the Canaanite word zubub; other interpretations exist.',
     'Palestinian locality in Jenin Governorate; ARIJ describes its land classification in 2025.', 103, 2630,
     'ARIJ records that the first phase of the separation barrier began at Zububa.',
     'Zububa Village Council', 'VILLAGE_COUNCIL'),
    ('Salfit', 'Qarawat Bani Hassan', 32.128000, 35.099000,
     'According to local accounts recorded by ARIJ, the name is connected with Abu Muhammad al Qarawani al Hassani.',
     'According to ARIJ (2013), 8.9 km northwest of Salfit.', 391, 9443,
     'The 2013 ARIJ profile records a local account connecting the town with Al Husniya tribes.',
     'Qarawat Bani Hassan Municipal Council', 'MUNICIPALITY'),
    ('Bethlehem', 'Battir', 31.727148, 35.139163,
     'ARIJ records more than one account of the name, including Batara and Beit At tair.',
     'According to ARIJ (2009), 6.4 km northwest of Bethlehem.', 761, 6795,
     'According to the ARIJ village profile, the locality has associations with Roman and Canaanite periods.',
     'Battir Village Council', 'VILLAGE_COUNCIL'),
    ('Bethlehem', 'Husan', 31.709801, 35.132487,
     'ARIJ records multiple explanations, including an Arabic term for goodness and an association with Hassan monastery.',
     'According to ARIJ (2009), 6.5 km west of Bethlehem.', 804, 7361,
     'The ARIJ village profile describes a long history and dates the village to the third century.',
     'Husan Village Council', 'VILLAGE_COUNCIL'),
    ('Ramallah & Al-Bireh', 'Qarawat Bani Zeid', 32.053480, 35.128310,
     'The ARIJ profile reports that the village was named after the Bani Zeid tribe.',
     'According to ARIJ (2012), 18.1 km northwest of Ramallah.', 318, 5087,
     'The 2012 ARIJ profile records a village council account that the settlement dates back more than 500 years.',
     'Qarawat Bani Zeid Village Council', 'VILLAGE_COUNCIL')
) AS details(governorate_name, village_name, latitude, longitude, name_origin,
             location_description, elevation_meters, land_area_dunams,
             historical_overview, local_authority_name, local_authority_type)
    ON details.governorate_name = seed.governorate_name
   AND details.village_name = seed.english_name;

-- Seed provenance: one clearly labelled initial content change per village.
-- PENDING means the citation has not been assessed in the review workflow.
DO $$
DECLARE
    item RECORD;
    village_row villages%ROWTYPE;
    source_id_value UUID;
    request_id_value UUID;
    change_id_value UUID;
BEGIN
    FOR item IN
        SELECT * FROM (VALUES
          ('Bethlehem', 'Battir', 'Battir Village Profile',
           'https://vprofile.arij.org/bethlehem/pdfs/VP/Battir_vp_en.pdf',
           'Pages 4, 5 and 10: location, altitude, council, accounts of name and history, area (2009).'),
          ('Salfit', 'Qarawat Bani Hassan', 'Qarawat Bani Hassan Town Profile',
           'https://www.palestineremembered.com/images/V2/Books/Arij/Nablus/Qarawat-Bani-Hasan/en/Qarawat-Bani-Hasan-vp-en.pdf',
           'Pages 4, 5 and 11: location, altitude, council, local accounts and land-use table (2012-2013).'),
          ('Ramallah & Al-Bireh', 'Qarawat Bani Zeid', 'Qarawat Bani Zeid Village Profile',
           'https://vprofile.arij.org/ramallah/pdfs/vprofile/Qarawat%20Bani%20Zeid_Vp_En.pdf',
           'Pages 4, 5 and 16: location, altitude, historical account, council and area (2011-2012).'),
          ('Bethlehem', 'Husan', 'Husan Village Profile',
           'https://www.palestineremembered.com/images/V2/Books/Arij/Bethlehem/Husan/en/Husan-vp-en.pdf',
           'Pages 4 and 5: location, altitude, council, accounts of name and history (2009).'),
          ('Jenin', 'Zububa', 'Israeli Order Targets Zububa Village Under Security Claims',
           'https://poica.org/2025/06/israeli-order-targets-zububa-village-under-security-claims/',
           'About Zububa Village: area 2,630 dunams, ARIJ 2025.')
        ) AS data(governorate_name, village_name, source_title, source_url, citation_note)
    LOOP
        SELECT v.* INTO STRICT village_row
        FROM villages v JOIN governorates g ON g.id = v.governorate_id
        WHERE g.english_name = item.governorate_name AND v.english_name = item.village_name;

        SELECT id INTO source_id_value FROM sources WHERE url = item.source_url ORDER BY created_at, id LIMIT 1;
        IF source_id_value IS NULL THEN
            INSERT INTO sources (type, title, authority_type, author, publisher, url)
            VALUES ('OFFICIAL_REPORT', item.source_title, 'ACADEMIC',
                    'Applied Research Institute - Jerusalem', 'ARIJ', item.source_url)
            RETURNING id INTO source_id_value;
        END IF;

        INSERT INTO village_content_requests (village_id, type, status, title, closed_at)
        VALUES (village_row.id, 'NEW_VILLAGE', 'CLOSED', 'Initial seed provenance', CURRENT_TIMESTAMP)
        RETURNING id INTO request_id_value;

        INSERT INTO content_changes
            (request_id, operation, target_type, target_record_id, new_value, change_reason, conflict_key, applied_at)
        VALUES (request_id_value, 'ADD', 'VILLAGE', village_row.id, to_jsonb(village_row),
                'Record the initial seed data and its sources.',
                'seed:village:' || village_row.id::text, CURRENT_TIMESTAMP)
        RETURNING id INTO change_id_value;

        INSERT INTO source_citations (source_id, content_change_id, reference_note, evidence_status)
        VALUES (source_id_value, change_id_value, item.citation_note, 'PENDING');
    END LOOP;
END $$;

DO $$
DECLARE
    item RECORD;
    source_id_value UUID;
    change_id_value UUID;
BEGIN
    FOR item IN SELECT * FROM (VALUES
       ('Zububa', 'GeoNames: Zububah', 'https://www.geonames.org/281207/zububah.html', 'GeoNames', 'Coordinates 32.543460, 35.222740; approximate elevation 103 m.'),
       ('Qarawat Bani Hassan', 'GeoNames: Qarawat Bani Hassan', 'https://www.geonames.org/7870324/qarawat-bani-hassan.html', 'GeoNames', '32.128000, 35.099000'),
       ('Battir', 'Community Project Completion and Impact Report', 'https://d29l0tur8ol1gj.cloudfront.net/sites/default/files/final-report-111464.pdf', 'Project report', 'Community center coordinates: 31.727148, 35.139163'),
       ('Husan', 'Community Project Completion and Impact Report', 'https://d29l0tur8ol1gj.cloudfront.net/sites/default/files/final-report-111464.pdf', 'Project report', 'Community center coordinates: 31.709801, 35.132487'),
       ('Qarawat Bani Zeid', 'OpenStreetMap: Qarawat Bani Zeid', 'https://www.openstreetmap.org/node/332789825', 'OpenStreetMap contributors', 'Village representative point: 32.053480, 35.128310.'),
       ('Zububa', 'Palestinian Villages Encyclopedia: Zububa', 'https://palqura.com/ar/article/1406/youtube', 'Palestinian Villages Encyclopedia', 'One reported interpretation of the name.'),
       ('Zububa', 'Local Authorities Voting in 2021', 'https://www.elections.ps/Portals/0/Authorities.pdf', 'Central Elections Commission', 'The 2021 list identifies Zububa Village Council.'),
       ('Husan', 'Biodiversity Conservation Plan', 'https://www.palestinenature.org/conservation/Final-Biodiversity-Conservation-Plan-for-WHP-23-December-2019--by-Roubina-Ghattas.pdf', 'Palestine Nature', 'Table 3.1: Husan area 7,361 dunams; cites ARIJ 2010.')
    ) AS points(village_name, source_title, source_url, source_author, reference_note)
    LOOP
        SELECT cc.id INTO STRICT change_id_value
        FROM content_changes cc
        JOIN village_content_requests r ON r.id = cc.request_id
        JOIN villages v ON v.id = r.village_id
        WHERE v.english_name = item.village_name AND r.title = 'Initial seed provenance';

        SELECT id INTO source_id_value FROM sources WHERE url = item.source_url ORDER BY created_at, id LIMIT 1;
        IF source_id_value IS NULL THEN
            INSERT INTO sources (type, title, authority_type, author, url)
            VALUES ('WEBSITE', item.source_title, 'COMMUNITY', item.source_author, item.source_url)
            RETURNING id INTO source_id_value;
        END IF;

        INSERT INTO source_citations (source_id, content_change_id, reference_note, evidence_status)
        VALUES (source_id_value, change_id_value, item.reference_note, 'PENDING');
    END LOOP;
END $$;

-- Reference the PCBS locality catalogue for each seeded locality.
DO $$
DECLARE
    item RECORD;
    village_row villages%ROWTYPE;
    source_id_value UUID;
    request_id_value UUID;
    change_id_value UUID;
BEGIN
    INSERT INTO sources (type, title, authority_type, author, publisher, publication_year, url)
    VALUES ('OFFICIAL_REPORT', 'Palestinian Localities Classification 2017', 'OFFICIAL',
            'Palestinian Central Bureau of Statistics', 'PCBS', 2017,
            'https://www.pcbs.gov.ps/Portals/_PCBS/Class/Arabic/Geography/localities-2017-class.pdf')
    RETURNING id INTO source_id_value;

    FOR item IN SELECT * FROM (VALUES
      ('Jenin','Zububa','010005'), ('Jenin','Rummana','010010'),
      ('Jenin','Arabbuna','010025'), ('Jenin','Al Jalama','010030'),
      ('Salfit','Deir Istiya','251250'), ('Salfit','Qarawat Bani Hassan','251275'),
      ('Salfit','Qira','251290'), ('Salfit','Kifl Haris','251295'), ('Salfit','Marda','251300'),
      ('Bethlehem','Al Walaja','452170'), ('Bethlehem','Battir','452175'),
      ('Bethlehem','Dar Salah','452225'), ('Bethlehem','Husan','452230'),
      ('Bethlehem','Wadi Fukin','452235'), ('Ramallah & Al-Bireh','Qarawat Bani Zeid','301455'),
      ('Nablus','Bizzariya','150660'), ('Nablus','Burqa','150680'), ('Nablus','Yasid','150695'),
      ('Gaza','Madinat Ezahra','602900'), ('Gaza','Juhor ad Dik','603045')
    ) AS seed(governorate_name, village_name, locality_code)
    LOOP
        SELECT v.* INTO STRICT village_row FROM villages v
        JOIN governorates g ON g.id = v.governorate_id
        WHERE g.english_name = item.governorate_name AND v.english_name = item.village_name;

        SELECT cc.id INTO change_id_value FROM content_changes cc
        JOIN village_content_requests r ON r.id = cc.request_id
        WHERE r.village_id = village_row.id AND r.title = 'Initial seed provenance'
          AND cc.target_type = 'VILLAGE' LIMIT 1;
        IF change_id_value IS NULL THEN
            INSERT INTO village_content_requests (village_id, type, status, title, closed_at)
            VALUES (village_row.id, 'NEW_VILLAGE', 'CLOSED', 'Initial seed provenance', CURRENT_TIMESTAMP)
            RETURNING id INTO request_id_value;
            INSERT INTO content_changes
                (request_id, operation, target_type, target_record_id, new_value, change_reason, conflict_key, applied_at)
            VALUES (request_id_value, 'ADD', 'VILLAGE', village_row.id, to_jsonb(village_row),
                    'Record initial development seed data and its sources.',
                    'seed:village:' || village_row.id::text, CURRENT_TIMESTAMP)
            RETURNING id INTO change_id_value;
        END IF;

        INSERT INTO source_citations (source_id, content_change_id, reference_note, evidence_status)
        VALUES (source_id_value, change_id_value,
                '2017 locality catalogue; code ' || item.locality_code || '.', 'PENDING');
    END LOOP;
END $$;

-- Documented alternative Arabic name for Zububa. This is separate from the
-- primary names in villages and has its own source citation.
DO $$
DECLARE
    village_id_value UUID;
    name_id_value UUID;
    source_id_value UUID;
    request_id_value UUID;
    change_id_value UUID;
BEGIN
    SELECT v.id INTO STRICT village_id_value
    FROM villages v JOIN governorates g ON g.id = v.governorate_id
    WHERE v.english_name = 'Zububa' AND g.english_name = 'Jenin';

    INSERT INTO village_names (village_id, name, language, type, note)
    VALUES (village_id_value, 'زبوبه', 'AR', 'ALTERNATIVE', 'Arabic form listed by GeoNames.')
    RETURNING id INTO name_id_value;

    SELECT id INTO STRICT source_id_value FROM sources
    WHERE url = 'https://www.geonames.org/281207/zububah.html'
    ORDER BY created_at, id LIMIT 1;

    INSERT INTO village_content_requests (village_id, type, status, title, closed_at)
    VALUES (village_id_value, 'UPDATE_VILLAGE', 'CLOSED', 'Initial seed: alternative name provenance', CURRENT_TIMESTAMP)
    RETURNING id INTO request_id_value;

    INSERT INTO content_changes
        (request_id, operation, target_type, target_record_id, new_value, change_reason, conflict_key, applied_at)
    SELECT request_id_value, 'ADD', 'VILLAGE_NAME', n.id, to_jsonb(n),
           'Record the initial alternative name and its source.',
           'seed:village-name:' || n.id::text, CURRENT_TIMESTAMP
    FROM village_names n WHERE n.id = name_id_value
    RETURNING id INTO change_id_value;

    INSERT INTO source_citations (source_id, content_change_id, reference_note, evidence_status)
    VALUES (source_id_value, change_id_value, 'Arabic name listed under Names in other languages.', 'PENDING');
END $$;
