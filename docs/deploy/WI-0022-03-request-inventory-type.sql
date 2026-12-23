-- WI-0022 step 03: inventory type on the Purchase Quotation Request
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           ("build section 10"; inventory type: "Yes, add the column").
-- Purpose : IR-REQ-001 / IR-BR-002 / IR-FR-002: the request carries an
--           inventory type (Inv_Type.sInvTypCd); the item search is limited
--           to items of that type (IR-BR-007, IR-SF-004).
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-22. NOT run on production;
--           production needs a backup, its own approval and the release gate.
-- Also    : the client's metadata file must have the column too, or the model
--           neither loads nor saves it:
--           <config>/metadata/new/Model_PO_Quotation_Request_Master.xml
--           (column entry for sInvTypCd, DATA_TYPE 12, NULLABLE 1, LENGTH 4).
--           Deploy that file with the program.
-- Additive: a NULL column; existing requests keep it empty and are not blocked
--           (the field is required only on new or still-open requests).

-- Check before running (expect 0):
-- SELECT COUNT(*) FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PO_Quotation_Request_Master' AND COLUMN_NAME = 'sInvTypCd';

ALTER TABLE PO_Quotation_Request_Master
  ADD COLUMN sInvTypCd varchar(4) NULL AFTER sCategCd2;

-- Check after running (expect 1): the query above.

-- Backout (drops whatever was entered in the column):
-- ALTER TABLE PO_Quotation_Request_Master DROP COLUMN sInvTypCd;
