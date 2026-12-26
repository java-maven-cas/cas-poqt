-- WI-0022 step 04: TEST DATA for the Quotation Request user test, other industries
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat ("Yes, add test data").
-- Database: TEST ONLY (gcasys_dbf). Never run on production: these are dummy rows.
-- Purpose : On the test database only General (09) has level-2 categories with items, so a
--           request in another industry cannot get items (the request needs a level-2
--           category; the category list is filtered by the menu's industry and the item
--           search by main category + level-2 category + inventory type).
--           This adds one TEST level-2 category per industry / main category pair that
--           already has ZZ...-TEST items (from the WI-0020 PO test), and links those items
--           to it. Inventory type 0002 (Merchandise Related Inventory), the same as the items.
-- Not covered: pairs 01/0000001, 02/0000003 and 02/0000004 have no test items.
-- Leaves existing rows alone: the existing level-2 categories keep their industry codes.
-- Marker  : sModified = 'WI0022' on the new categories.

-- Check before running (expect 0 and 21):
-- SELECT COUNT(*) FROM Category_Level2 WHERE sCategrCd BETWEEN '0000020' AND '0000031' OR sModified = 'WI0022';
-- SELECT COUNT(*) FROM Inventory WHERE sBarCodex LIKE 'ZZ%-TEST-%' AND sCategCd2 IS NULL;

INSERT INTO Category_Level2 (sCategrCd, sDescript, sMainCatx, sIndstCdx, sInvTypCd, cRecdStat, sModified, dModified) VALUES
  ('0000020', 'TEST MP UNITS', '0000001', '00', '0002', '1', 'WI0022', NOW()),
  ('0000021', 'TEST MC UNITS', '0000003', '01', '0002', '1', 'WI0022', NOW()),
  ('0000022', 'TEST MC SPAREPARTS', '0000004', '01', '0002', '1', 'WI0022', NOW()),
  ('0000023', 'TEST CAR UNITS HONDA', '0000005', '02', '0002', '1', 'WI0022', NOW()),
  ('0000024', 'TEST CAR PARTS HONDA', '0000006', '02', '0002', '1', 'WI0022', NOW()),
  ('0000025', 'TEST MONARCH FOOD', '0000009', '03', '0002', '1', 'WI0022', NOW()),
  ('0000026', 'TEST LP FOOD', '0000008', '04', '0002', '1', 'WI0022', NOW()),
  ('0000027', 'TEST CAR UNITS NISSAN', '0000005', '05', '0002', '1', 'WI0022', NOW()),
  ('0000028', 'TEST CAR PARTS NISSAN', '0000006', '05', '0002', '1', 'WI0022', NOW()),
  ('0000029', 'TEST CAR UNITS ANY', '0000005', '06', '0002', '1', 'WI0022', NOW()),
  ('0000030', 'TEST CAR PARTS ANY', '0000006', '06', '0002', '1', 'WI0022', NOW()),
  ('0000031', 'TEST APPLIANCES', '0000002', '11', '0002', '1', 'WI0022', NOW());

-- Link each test item to the new category of its own industry and main category.
UPDATE Inventory i
  JOIN Category_Level2 c ON c.sModified = 'WI0022' AND c.sMainCatx = i.sCategCd1 AND c.sIndstCdx = i.sIndstCdx
   SET i.sCategCd2 = c.sCategrCd
 WHERE i.sBarCodex LIKE 'ZZ%-TEST-%' AND i.sCategCd2 IS NULL;

-- Check after running (expect 12 and 21):
-- SELECT COUNT(*) FROM Category_Level2 WHERE sModified = 'WI0022';
-- SELECT COUNT(*) FROM Inventory i JOIN Category_Level2 c ON c.sCategrCd = i.sCategCd2 AND c.sModified = 'WI0022';

-- Backout (the items had no level-2 category before):
-- UPDATE Inventory SET sCategCd2 = NULL
--  WHERE sBarCodex LIKE 'ZZ%-TEST-%' AND sCategCd2 IN (SELECT sCategrCd FROM Category_Level2 WHERE sModified = 'WI0022');
-- DELETE FROM Category_Level2 WHERE sModified = 'WI0022';
