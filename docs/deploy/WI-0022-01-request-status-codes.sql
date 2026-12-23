-- WI-0022 step 01: convert the Purchase Quotation Request's old status codes
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           (mapping "Yes, use the mapping"; test DB run "3. yes").
-- Purpose : the request now uses the workbook codes 0 OPEN, 1 CONFIRMED,
--           2 POSTED, 3 CANCELLED, 4 VOID (A = waiting for approval).
--           Old codes: 1 CONFIRMED (stays 1), 2 APPROVED -> 1, 5 POSTED -> 2,
--           9 RETURNED -> 0. 0, 3 and 4 keep their meaning.
-- Scope   : PO_Quotation_Request_Master.cTranStat and the request's rows in
--           Transaction_Status_History.cRefrStat (so the history shows the
--           new names). Pending letters (B = old 2, E = old 5, I = old 9) are
--           left as stored.
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-22. NOT run on production;
--           production needs a backup, its own approval and the release gate.
-- Order   : one CASE per table, so 2 -> 1 and 5 -> 2 cannot chain.

-- Check before running:
-- SELECT cTranStat, COUNT(*) FROM PO_Quotation_Request_Master GROUP BY cTranStat;
-- SELECT cRefrStat, COUNT(*) FROM Transaction_Status_History
--  WHERE sTableNme = 'PO_Quotation_Request_Master' GROUP BY cRefrStat;

UPDATE PO_Quotation_Request_Master
   SET cTranStat = CASE cTranStat WHEN '2' THEN '1' WHEN '5' THEN '2' WHEN '9' THEN '0' END
 WHERE cTranStat IN ('2', '5', '9');

UPDATE Transaction_Status_History
   SET cRefrStat = CASE cRefrStat WHEN '2' THEN '1' WHEN '5' THEN '2' WHEN '9' THEN '0' END
 WHERE sTableNme = 'PO_Quotation_Request_Master'
   AND cRefrStat IN ('2', '5', '9');

-- Check after running: no 5 or 9 left; 2 only for requests posted after this change.

-- Backout: not a simple reverse (old 1 and old 2 both become 1). Restore from the
-- backup taken before running (test DB: the rows were saved before the run, see
-- the WI-0022 checkpoint).
