-- WI-0023 step 01: Others > Reports > Supplier Quotation (the quotation reports)
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           (D12 "Build the four reports under Reports, as for the request";
--           "Start slice 5").
-- Purpose : a new menu item 2500000302 "Supplier Quotation" in the Reports
--           group (2500000211) of the Others module, placed for the same
--           industry / category pairs as the request report (menu 2500000210):
--           its rows are copied with the new screen's form and object names.
--           cas-app opens the screen by the object name
--           ph.com.guanzongroup.integsys.views.POQuotationReportController
--           (cas-poqt QuotationScreens). The form name is for integsys only;
--           integsys has no such screen.
-- Needs   : WI-0022-06-report-menu.sql run first (the request report rows and
--           the Others module for the other industries).
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-22: 1 menu row, 17 placement rows.
--           NOT run on staging or production. See docs/DEPLOY-LOG.md.
-- Additive only: inserts new rows; fails on a duplicate key instead of overwriting.

-- Check before running (expect 0, 0 and 17 on the test DB; the last is the
-- number of request report rows, which is what this copies):
-- SELECT COUNT(*) FROM xxxSysMenu WHERE sMenuCDxx = '2500000302';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000302';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000210' AND cRecdStat = '1';

INSERT INTO xxxSysMenu
    (sMenuCDxx, sProdctID, sSysMdlCD, nMnuOrder, sMenuName, sMenuDesc, sRemarksx,
     sMenuGrpx, nUserRght, dCreatedx, cRecdStat, sModified, dModified)
VALUES
    ('2500000302', 'CAS', 'OTH', 7, 'Supplier Quotation', 'Supplier Quotation - Reports',
     'WI-0023: register, comparison, award summary, supplier price history',
     '2500000211', 255, CURDATE(), '1', 'WI0023-01', NOW());

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT '2500000302', m.sIndstCdx, m.sCategrCd, m.sCmdTypex, m.sCommandx,
       '/ph/com/guanzongroup/integsys/views/POQuotationReport.fxml',
       'ph.com.guanzongroup.integsys.views.POQuotationReportController',
       m.nUserRght, CURDATE(), '1', 'WI0023-01', NOW()
  FROM xxxSysMenuOthers m
 WHERE m.sMenuCDxx = '2500000210'
   AND m.cRecdStat = '1';

-- Check after running (expect 1 and the same number as the request report rows):
-- SELECT COUNT(*) FROM xxxSysMenu WHERE sModified = 'WI0023-01';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sModified = 'WI0023-01';

-- Backout:
-- DELETE FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000302' AND sModified = 'WI0023-01';
-- DELETE FROM xxxSysMenu WHERE sMenuCDxx = '2500000302' AND sModified = 'WI0023-01';
