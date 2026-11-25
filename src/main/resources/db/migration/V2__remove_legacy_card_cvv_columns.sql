-- =============================================================================
-- V2__remove_legacy_card_cvv_columns.sql
-- LUNVA Fashion E-Commerce — Non-Destructive Removal of Legacy Card/CVV Columns
--
-- Migrates safe non-PAN reference strings (e.g., COD, BANK_REF:..., PAYHERE_TXN:...)
-- into `payments.payment_reference` and removes legacy `card_number`, `cvv`, and
-- `expiry_date` columns so the database schema never stores raw card data or CVV.
-- Existing payment records and foreign keys are preserved intact.
-- =============================================================================

SET @has_pay_ref := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'payment_reference'
);
SET @sql := IF(@has_pay_ref = 0,
  'ALTER TABLE payments ADD COLUMN payment_reference VARCHAR(160) NULL',
  'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_card_num := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'card_number'
);
SET @sql := IF(@has_card_num > 0,
  'UPDATE payments SET payment_reference = COALESCE(NULLIF(payment_reference, ''''), NULLIF(external_reference, ''''), CASE WHEN card_number REGEXP ''^[0-9 ]{12,23}$'' THEN ''REDACTED_LEGACY_REF'' ELSE LEFT(card_number, 160) END, payment_method, ''COD'')',
  'UPDATE payments SET payment_reference = COALESCE(NULLIF(payment_reference, ''''), NULLIF(external_reference, ''''), payment_method, ''COD'')');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF(@has_card_num > 0, 'ALTER TABLE payments DROP COLUMN card_number', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_cvv := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'cvv'
);
SET @sql := IF(@has_cvv > 0, 'ALTER TABLE payments DROP COLUMN cvv', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @has_exp := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'expiry_date'
);
SET @sql := IF(@has_exp > 0, 'ALTER TABLE payments DROP COLUMN expiry_date', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
