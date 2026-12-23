-- WI-0022 step 02: Purchase Quotation Request menus for all industries
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           ("request screens are for all industry"; "Yes, add 75 rows").
-- Purpose : Entry / Confirmation / Approval / History / Approval History
--           (menus 2500000007 / 08 / 09 / 10 / 46) existed only for General
--           (09 / 0000007). Copies those 5 rows to the 15 industry / category
--           pairs that have PO menus: 00/0000001, 01/0000001, 01/0000003,
--           01/0000004, 02/0000003, 02/0000004, 02/0000005, 02/0000006,
--           03/0000009, 04/0000008, 05/0000005, 05/0000006, 06/0000005,
--           06/0000006, 11/0000002. Same screens (one shared screen per menu,
--           it takes the industry and category from the menu row).
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-22: 75 rows. NOT run on
--           production; production needs its own approval and goes in the
--           deploy list.
-- Additive only: inserts new rows; fails on a duplicate key instead of overwriting.

-- Check before running (expect 0):
-- SELECT COUNT(*) FROM xxxSysMenuOthers
--  WHERE sMenuCDxx IN ('2500000007', '2500000008', '2500000009', '2500000010', '2500000046')
--    AND sIndstCdx <> '09';

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT m.sMenuCDxx, p.sIndstCdx, p.sCategrCd, m.sCmdTypex, m.sCommandx, m.sFormName, m.sObjectNm,
       m.nUserRght, CURDATE(), '1', 'WI0022', NOW()
  FROM xxxSysMenuOthers m
  JOIN (SELECT '00' sIndstCdx, '0000001' sCategrCd
        UNION ALL SELECT '01', '0000001' UNION ALL SELECT '01', '0000003' UNION ALL SELECT '01', '0000004'
        UNION ALL SELECT '02', '0000003' UNION ALL SELECT '02', '0000004' UNION ALL SELECT '02', '0000005'
        UNION ALL SELECT '02', '0000006' UNION ALL SELECT '03', '0000009' UNION ALL SELECT '04', '0000008'
        UNION ALL SELECT '05', '0000005' UNION ALL SELECT '05', '0000006' UNION ALL SELECT '06', '0000005'
        UNION ALL SELECT '06', '0000006' UNION ALL SELECT '11', '0000002') p
 WHERE m.sMenuCDxx IN ('2500000007', '2500000008', '2500000009', '2500000010', '2500000046')
   AND m.sIndstCdx = '09' AND m.sCategrCd = '0000007';

-- Check after running (expect 75):
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sModified = 'WI0022';

-- Backout:
-- DELETE FROM xxxSysMenuOthers
--  WHERE sModified = 'WI0022'
--    AND sMenuCDxx IN ('2500000007', '2500000008', '2500000009', '2500000010', '2500000046');
