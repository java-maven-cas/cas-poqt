# WI-0022 SQL log (cas-poqt, Purchase Quotation Request / Internal Request)

Every SQL statement WI-0022 needs or has run, in the order to run it. Paths are relative to this `docs/` folder. Each file has a check to run before it, a check to run after it, and its undo (backout) at the bottom.

## Run when deploying

Run these when the new cas-poqt / cas-po / cas-app jars are installed, in this order. Steps 1-3 do not need each other; step 4 is numbered 06 because 04 and 05 are test-data scripts.

| Order | File | Type | Where it may run | Local test DB `gcasys_dbf` |
|---|---|---|---|---|
| 1 | `deploy/WI-0022-01-request-status-codes.sql` | **Data conversion**: the request's status codes change to the workbook codes (old 2 APPROVED -> 1, 5 POSTED -> 2, 9 RETURNED -> 0) in PO_Quotation_Request_Master and its Transaction_Status_History rows. Run it at the same time as the new program: the old program reads the old codes. **No simple undo**: restore from the backup | Test, staging, production (backup, approval and release gate first) | Run 2026-12-22: master 0 x3, 1 x5, 3 x5; history 1 x22, 3 x5 |
| 2 | `deploy/WI-0022-02-request-menus.sql` | Configuration: Quotation Request menus (New, Confirm, Approve, History, Approval - History: 2500000007 / 08 / 09 / 10 / 46) for the 15 industry / category pairs that have PO menus, copied from the General 09 / 0000007 rows (75 rows). Needs the WI-0020 industry and module steps (cas-po `docs/DEPLOY-LOG.md`) on the same database. Undo: rows with sModified 'WI0022' | Test, staging; production only with the data owner's approval | Run 2026-12-22: 75 rows |
| 3 | `deploy/WI-0022-03-request-inventory-type.sql` | **Schema**: adds PO_Quotation_Request_Master.sInvTypCd varchar(4) NULL after sCategCd2 (the request's inventory type, IR-REQ-001). Then every workstation: `deploy/metadata/Model_PO_Quotation_Request_Master.xml` (database first, then the file). Existing requests keep it empty; they must be given a type before they can be saved again. Undo: drop the column | Test, staging, production (backup and approval first) | Run 2026-12-22: column added after sCategCd2 |
| 4 | `deploy/WI-0022-06-report-menu.sql` | Configuration: Others > Reports > Quotation Request (menu 2500000210) for the same 15 industry / category pairs as step 2, copied from the 09 / 0000007 row (15 rows), and the Others module (OTH) switched on for 00, 03, 04, 05, 06 and 11 (6 rows; cas-app shows no menu of a module that is off). Undo: rows with sModified 'WI0022-06' | Test, staging; production only with the data owner's approval | Run 2026-12-22 (owner: "add the report menu for the other industries"): first try stopped at the module insert (ERROR 1267 collation, nothing written); fixed with CONVERT(... USING latin1) and re-run: 6 module rows, 15 menu rows. cas-app menu query: 00, 02, 03, 11 show Quotation Request as their only Others item; 09 unchanged |

Before running each step on production:
- Take a backup.
- Run the file's "Check before" query and stop if the result is not as expected: step 2 must show 0 rows, step 3 must show 0 (column missing), step 4 must show the source row and no rows outside 08 / 09 (the module count may differ per database). Step 1 has no expected count: record its result, so the after check can be compared.
- Run steps 1 and 3 after hours.
- Record the date, who ran it, and the "Check after" results in this log.

## Production approval

- Not yet requested. As for WI-0020: the technical approver is **Michael Cuison, Lead Developer**. Production changes to configuration and data also need the **data owner** (finance head, Rex Adversalo), and deployment needs the **release authority** (company management, not yet named).
- Until those approvals are recorded here, production stays **NOT CLEARED**.

## Files outside SQL (every workstation, with the program)

| File | Copy to | Why |
|---|---|---|
| `deploy/metadata/Model_PO_Quotation_Request_Master.xml` | `<sys.default.path.metadata>` (on the developer PC: `D:\GGC_Maven_Systems\config\metadata\new`) | Adds the sInvTypCd column. Without it the request cannot read or save the inventory type. Copy it only after step 3. Compare it with the database's PO_Quotation_Request_Master first, since the table may differ per database |
| `reports/POQuotationRequest.jrxml` | `<sys.default.path.config>/Reports/` | Prints the Prepared by and Approved by lines on the request form |

Not SQL either:
- **Screen action ATTACH** (add or remove attachments on Entry and Confirm): no script is needed. User Manager adds it to xxxSysAction through its action sync, with all levels allowed, like the other screen actions. Restrict it there if needed.
- **Report scope:** in industries other than the main and general ones, the report locks Company, Industry, Category and Branch to the user's own (existing behaviour of the report screen).

## WI-0023 (Supplier Quotation)

| Order | File | Type | Where it may run | Local test DB `gcasys_dbf` |
|---|---|---|---|---|
| 5 | `deploy/WI-0023-01-quotation-report-menu.sql` | Configuration: a new menu item 2500000302 "Supplier Quotation" under Others > Reports (group 2500000211, order 7), placed for the same industry / category pairs as the request report (its 2500000210 rows copied with the new screen's object `ph.com.guanzongroup.integsys.views.POQuotationReportController`). Needs step 4 first. Undo: rows with sModified 'WI0023-01' | Test, staging; production only with the data owner's approval | Run 2026-12-22 (owner: "Run it on test DB"): before-check 0, 0, 17; after-check 1 menu row, 17 placement rows. Menu query (module check as cas-app): shows for all 17 industry / category pairs (00, 01 x3, 02 x4, 03, 04, 05 x2, 06 x2, 08, 09, 11). Not run on staging or production |

Not SQL: the quotation printout (History screen, Print) and the four reports are built in code; no report file is copied. The History screen's new PRINT action is added to xxxSysAction by User Manager's action sync, like the other actions.

## Test environments only (never production)

| Order | File | Type | Local test DB `gcasys_dbf` |
|---|---|---|---|
| T1 | `test-data/WI-0022-04-test-data-other-industries.sql` | Dummy data: 12 TEST level-2 categories (one per industry / category pair that has ZZ test items, inventory type 0002), with the 21 `ZZ%-TEST-%` items from the WI-0020 test data linked to them. Needs the WI-0020 T1-T6 test data. Undo: at the bottom of the file (categories with sModified 'WI0022') | Run 2026-12-22: 12 categories, 21 items linked |
| T2 | `test-data/WI-0022-05-test-data-overdue-request.sql` | Dummy request M00126000004: General (09) Supplies, CONFIRMED, expected purchase 2026-12-10, 2 unserved lines, for the overdue test steps (QL-15, RP-04; QL-12 before the 2026-12-22 update of the test file). Undo: at the bottom of the file | Run 2026-12-22: 1 request, 2 lines |
