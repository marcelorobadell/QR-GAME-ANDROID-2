-- QR CASH GAME — Fases 10 & 11: Configuração modular de Google AdMob e catálogo inicial de Recompensas & QR Store

CREATE TABLE IF NOT EXISTS ad_placement_configs (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  format_code ENUM('BANNER', 'NATIVE', 'INTERSTITIAL', 'REWARDED', 'REWARDED_INTERSTITIAL', 'APP_OPEN') NOT NULL UNIQUE,
  is_enabled TINYINT(1) NOT NULL DEFAULT 1,
  cooldown_seconds INT UNSIGNED NOT NULL DEFAULT 60,
  daily_cap INT UNSIGNED NOT NULL DEFAULT 10,
  reward_unit ENUM('QR_XP') NOT NULL DEFAULT 'QR_XP',
  reward_amount BIGINT UNSIGNED NOT NULL DEFAULT 0,
  test_unit_id VARCHAR(120) NOT NULL,
  prod_unit_id VARCHAR(120) NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO ad_placement_configs (
  format_code, is_enabled, cooldown_seconds, daily_cap, reward_unit, reward_amount, test_unit_id, prod_unit_id
) VALUES
  ('BANNER', 1, 0, 100, 'QR_XP', 0, 'ca-app-pub-3940256099942544/6300978111', NULL),
  ('NATIVE', 1, 0, 100, 'QR_XP', 0, 'ca-app-pub-3940256099942544/2247696110', NULL),
  ('INTERSTITIAL', 0, 180, 4, 'QR_XP', 0, 'ca-app-pub-3940256099942544/1033173712', NULL),
  ('REWARDED', 1, 60, 8, 'QR_XP', 80, 'ca-app-pub-3940256099942544/5224354917', NULL),
  ('REWARDED_INTERSTITIAL', 0, 120, 4, 'QR_XP', 80, 'ca-app-pub-3940256099942544/5354046379', NULL),
  ('APP_OPEN', 0, 300, 3, 'QR_XP', 0, 'ca-app-pub-3940256099942544/9257395921', NULL)
ON DUPLICATE KEY UPDATE
  cooldown_seconds = VALUES(cooldown_seconds),
  daily_cap = VALUES(daily_cap),
  reward_amount = VALUES(reward_amount),
  test_unit_id = VALUES(test_unit_id);

INSERT INTO reward_offers (
  code, title, partner_name, origin, eligibility_rule, validity_label, benefit_badge, is_active
) VALUES
  ('rew-1', 'Semana Supermercados +50% QR-XP', 'Rede Parceira', 'CAMPAIGN', 'Notas fiscais de supermercados acima de R$ 80,00.', 'Válido até 31/12/2026', '+50% QR-XP', 1),
  ('rew-2', 'Cupom 10% Cafeteria Express', 'Café Prisma', 'COUPON', 'Disponível a partir do Nível 03 Ouro.', 'Válido até 20/12/2026', '10% OFF', 1),
  ('rew-3', 'Bônus de Evolução Diamante', 'QR CASH GAME', 'PROGRESSION', 'Exclusivo para usuários Nível 05+.', 'Permanente', 'Moldura Especial', 1)
ON DUPLICATE KEY UPDATE
  title = VALUES(title),
  eligibility_rule = VALUES(eligibility_rule),
  validity_label = VALUES(validity_label),
  benefit_badge = VALUES(benefit_badge);

-- Valores iniciais em micros de U$-D (1 U$-D = 1.000.000 micros) meramente demonstrativos,
-- sujeitos à aprovação oficial da gestão do produto.
INSERT INTO store_products (
  code, name, description, category, price_usd_micros, accent_hex, is_active
) VALUES
  ('str-1', 'Tema Obsidian Gold', 'Acentos dourados de alto contraste', 'THEME', 2000000, '#FFC857', 1),
  ('str-2', 'Moldura Prisma Ciano', 'Aura luminosa ao redor do avatar', 'FRAME', 1500000, '#00D9FF', 1),
  ('str-3', 'Emblema Titã Cyber', 'Distintivo animado de perfil', 'EMBLEM', 3000000, '#7938F2', 1),
  ('str-4', 'Efeito Chuva de Moedas', 'Animação extra na recompensa', 'EFFECT', 4000000, '#00E6A0', 1),
  ('str-5', 'Analítica Avançada', 'Comparativo mensal estendido', 'FEATURE', 5000000, '#4268FF', 1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  description = VALUES(description),
  price_usd_micros = VALUES(price_usd_micros),
  accent_hex = VALUES(accent_hex);
