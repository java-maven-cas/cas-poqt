-- WI-0022 step 06: Reports > Quotation Request for the other industries
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           ("add the report menu for the other industries").
-- Purpose : the report menu 2500000210 (Others > Reports > Quotation Request)
--           had rows only for 08 / 0000007 and 09 / 0000007. This copies the
--           09 / 0000007 row to the same 15 industry / category pairs as the
--           request screens (step 02).
--           The Others module (OTH) is switched on only for 01, 02, 08 and 09,
--           and cas-app shows no menu of a module that is off for the
--           industry, so OTH is added for 00, 03, 04, 05, 06 and 11. On the
--           test DB no other Others item has a row for those industries, so
--           only this report appears there (cas-app hides items without a row
--           and groups without a visible item).
-- Status  : see docs/DEPLOY-LOG.md.
-- Collation: the literal lists are utf8 and the tables latin1, so the
--           comparisons use CONVERT(... USING latin1) (as WI-0020 step 09).
-- Additive only: inserts new rows; skips module rows that already exist;
--           the menu insert fails on a duplicate key instead of overwriting.

-- Check before running (on the test DB: 6 and 0):
-- SELECT COUNT(*) FROM (SELECT '00' c UNION ALL SELECT '03' UNION ALL SELECT '04'
--        UNION ALL SELECT '05' UNION ALL SELECT '06' UNION ALL SELECT '11') i
--  WHERE NOT EXISTS (SELECT 1 FROM xxxSysModulesIndustry m WHERE m.sSysMdlCD = 'OTH' AND m.sIndstCdx = CONVERT(i.c USING latin1));
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000210' AND sIndstCdx NOT IN ('08', '09');
-- Also needs the source row (expect 1):
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000210' AND sIndstCdx = '09' AND sCategrCd = '0000007';

INSERT INTO xxxSysModulesIndustry (sSysMdlCD, sIndstCdx, cRecdStat, sModified, dModified)
SELECT 'OTH', CONVERT(i.sIndstCdx USING latin1), '1', 'WI0022-06', NOW()
  FROM (SELECT '00' sIndstCdx UNION ALL SELECT '03' UNION ALL SELECT '04'
        UNION ALL SELECT '05' UNION ALL SELECT '06' UNION ALL SELECT '11') i
 WHERE NOT EXISTS (SELECT 1 FROM xxxSysModulesIndustry m
                    WHERE m.sSysMdlCD = 'OTH' AND m.sIndstCdx = CONVERT(i.sIndstCdx USING latin1));

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT m.sMenuCDxx, p.sIndstCdx, p.sCategrCd, m.sCmdTypex, m.sCommandx, m.sFormName, m.sObjectNm,
       m.nUserRght, CURDATE(), '1', 'WI0022-06', NOW()
  FROM xxxSysMenuOthers m
  JOIN (SELECT '00' sIndstCdx, '0000001' sCategrCd
        UNION ALL SELECT '01', '0000001' UNION ALL SELECT '01', '0000003' UNION ALL SELECT '01', '0000004'
        UNION ALL SELECT '02', '0000003' UNION ALL SELECT '02', '0000004' UNION ALL SELECT '02', '0000005'
        UNION ALL SELECT '02', '0000006' UNION ALL SELECT '03', '0000009' UNION ALL SELECT '04', '0000008'
        UNION ALL SELECT '05', '0000005' UNION ALL SELECT '05', '0000006' UNION ALL SELECT '06', '0000005'
        UNION ALL SELECT '06', '0000006' UNION ALL SELECT '11', '0000002') p
 WHERE m.sMenuCDxx = '2500000210'
   AND m.sIndstCdx = '09' AND m.sCategrCd = '0000007';

-- Check after running (on the test DB: 6 and 15):
-- SELECT COUNT(*) FROM xxxSysModulesIndustry WHERE sModified = 'WI0022-06';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sModified = 'WI0022-06';

-- Backout:
-- DELETE FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000210' AND sModified = 'WI0022-06';
-- DELETE FROM xxxSysModulesIndustry WHERE sSysMdlCD = 'OTH' AND sModified = 'WI0022-06';
