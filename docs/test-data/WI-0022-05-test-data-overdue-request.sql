-- WI-0022-05: backdated OVERDUE quotation request (TEST DATA ONLY)
-- Target: test DB gcasys_dbf. NEVER run on production.
-- Purpose: user test QL-12 (OVERDUE flag) and RP-03 (Overdue only report).
-- Creates request M00126000004 (the next number of branch M001 for 2026):
--   General (09) / Purchasing dept 033 / category 0000007 / Supplies 0000008,
--   inventory type 0003 (the type of both test items), destination M001,
--   CONFIRMED (cTranStat 1), expected purchase 2026-12-10 (before today, 2026-12-22),
--   two lines with no PO yet, so they stay unserved.
-- Every row is marked sModified = 'WI0022' so the backout can find it.

-- Pre-check: must return 0 rows.
SELECT sTransNox FROM PO_Quotation_Request_Master WHERE sTransNox = 'M00126000004';

INSERT INTO PO_Quotation_Request_Master
  (sTransNox, sIndstCdx, sBranchCd, sDeptIDxx, sCategrCd, dTransact, sCategCd2, sInvTypCd,
   sDestinat, sReferNox, sRemarksx, dExpPurch, nEntryNox, sPrepared, dPrepared, cTranStat,
   sModified, dModified)
VALUES
  ('M00126000004', '09', 'M001', '033', '0000007', '2026-12-01', '0000008', '0003',
   'M001', 'WI0022-OD', 'TEST WI-0022: overdue request for QL-12', '2026-12-10', 2,
   'M001260005', '2026-12-01 09:00:00', '1',
   'WI0022', '2026-12-02 09:00:00');

INSERT INTO PO_Quotation_Request_Detail
  (sTransNox, nEntryNox, sStockIDx, sDescript, nQuantity, nUnitPrce, cReversex, dModified)
VALUES
  ('M00126000004', 1, 'GCC326000008', 'Ecoball GreaseTrap FOG Remover 4pcs/pack', 5.00, 0.0000, '+', '2026-12-01 09:00:00'),
  ('M00126000004', 2, 'GCC326000044', 'Butterfly Electrode Holder 300A (piece)', 2.00, 0.0000, '+', '2026-12-01 09:00:00');

-- Post-check: 1 master row (status 1, due 2026-12-10) and 2 lines.
SELECT sTransNox, cTranStat, dExpPurch, nEntryNox FROM PO_Quotation_Request_Master WHERE sModified = 'WI0022';
SELECT sTransNox, nEntryNox, sStockIDx, nQuantity FROM PO_Quotation_Request_Detail WHERE sTransNox = 'M00126000004';

-- BACKOUT (run only to remove this test request):
-- DELETE FROM PO_Quotation_Request_Detail WHERE sTransNox = 'M00126000004';
-- DELETE FROM PO_Quotation_Request_Master WHERE sTransNox = 'M00126000004' AND sModified = 'WI0022';
