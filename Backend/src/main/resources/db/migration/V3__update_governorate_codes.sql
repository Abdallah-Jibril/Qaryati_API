UPDATE governorates
SET code = CASE english_name
               WHEN 'Jenin' THEN 'JEN'
               WHEN 'Tubas & Northern Valleys' THEN 'TUB'
               WHEN 'Tulkarm' THEN 'TLK'
               WHEN 'Nablus' THEN 'NBS'
               WHEN 'Qalqiliya' THEN 'QLQ'
               WHEN 'Salfit' THEN 'SLF'
               WHEN 'Ramallah & Al-Bireh' THEN 'RBA'
               WHEN 'Jericho & Al-Aghwar' THEN 'JRC'
               WHEN 'Jerusalem' THEN 'JRS'
               WHEN 'Bethlehem' THEN 'BTH'
               WHEN 'Hebron' THEN 'HBN'
               WHEN 'North Gaza' THEN 'NGZ'
               WHEN 'Gaza' THEN 'GZA'
               WHEN 'Deir Al-Balah' THEN 'DEB'
               WHEN 'Khan Yunis' THEN 'KYN'
               WHEN 'Rafah' THEN 'RFH'
    END;