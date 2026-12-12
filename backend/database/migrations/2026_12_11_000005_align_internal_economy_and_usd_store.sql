-- QR CASH GAME — Bloco de Correção: Migração idempotente para bases já inicializadas
-- 1. Remove definitivamente a tabela redemption_requests (proibição absoluta de resgate financeiro/PIX).
-- 2. Alinha economic_rule_versions removendo redemptions_enabled e padronizando internal_goal_usd_micros.
-- 3. Migra store_products de price_xp para price_usd_micros com preços v1.0 confirmados em U$-D.

DROP TABLE IF EXISTS redemption_requests;

SET @has_old_goal := (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'economic_rule_versions'
    AND COLUMN_NAME = 'redemption_goal_micros'
);
SET @sql_goal := IF(
  @has_old_goal > 0,
  'ALTER TABLE economic_rule_versions CHANGE COLUMN redemption_goal_micros internal_goal_usd_micros BIGINT UNSIGNED NOT NULL DEFAULT 500000000',
  'SELECT 1'
);
PREPARE stmt_goal FROM @sql_goal;
EXECUTE stmt_goal;
DEALLOCATE PREPARE stmt_goal;

SET @has_redemptions_enabled := (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'economic_rule_versions'
    AND COLUMN_NAME = 'redemptions_enabled'
);
SET @sql_drop_redemptions_enabled := IF(
  @has_redemptions_enabled > 0,
  'ALTER TABLE economic_rule_versions DROP COLUMN redemptions_enabled',
  'SELECT 1'
);
PREPARE stmt_drop_re FROM @sql_drop_redemptions_enabled;
EXECUTE stmt_drop_re;
DEALLOCATE PREPARE stmt_drop_re;

SET @has_price_xp := (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'store_products'
    AND COLUMN_NAME = 'price_xp'
);
SET @sql_store_col := IF(
  @has_price_xp > 0,
  'ALTER TABLE store_products CHANGE COLUMN price_xp price_usd_micros BIGINT UNSIGNED NOT NULL',
  'SELECT 1'
);
PREPARE stmt_store_col FROM @sql_store_col;
EXECUTE stmt_store_col;
DEALLOCATE PREPARE stmt_store_col;

UPDATE store_products
SET price_usd_micros = CASE code
  WHEN 'str-1' THEN 2000000
  WHEN 'str-2' THEN 1500000
  WHEN 'str-3' THEN 3000000
  WHEN 'str-4' THEN 4000000
  WHEN 'str-5' THEN 5000000
  ELSE price_usd_micros
END
WHERE code IN ('str-1', 'str-2', 'str-3', 'str-4', 'str-5');
