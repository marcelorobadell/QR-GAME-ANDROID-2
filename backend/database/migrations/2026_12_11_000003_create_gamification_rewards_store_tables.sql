-- QR CASH GAME — Fases 08 & 09: Schema de Gamificação, Conquistas, Recompensas, Loja e Sinais Antifraude

CREATE TABLE IF NOT EXISTS missions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(32) NOT NULL UNIQUE,
  title VARCHAR(120) NOT NULL,
  description VARCHAR(255) NOT NULL,
  category ENUM('DAILY', 'WEEKLY', 'MONTHLY', 'PERMANENT', 'SPECIAL', 'SEASONAL') NOT NULL,
  progress_target INT UNSIGNED NOT NULL DEFAULT 1,
  reward_xp BIGINT UNSIGNED NOT NULL DEFAULT 0,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO missions (code, title, description, category, progress_target, reward_xp) VALUES
  ('mis-1', 'Leitura Relâmpago', 'Escaneie 1 nota fiscal hoje.', 'DAILY', 1, 150),
  ('mis-2', 'Rota de Supermercado', 'Registre 5 compras válidas nesta semana.', 'WEEKLY', 5, 450),
  ('mis-3', 'Alquimista Digital', 'Realize uma conversão de QR-COIN para U$-D.', 'PERMANENT', 1, 300),
  ('mis-4', 'Fechamento do Mês', 'Acumule 12 notas fiscais validadas no mês.', 'MONTHLY', 12, 900),
  ('mis-5', 'Temporada Cyber Dezembro', 'Participe da campanha especial de fim de ano.', 'SEASONAL', 3, 1200)
ON DUPLICATE KEY UPDATE title = VALUES(title), reward_xp = VALUES(reward_xp);

CREATE TABLE IF NOT EXISTS user_missions (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  mission_id BIGINT UNSIGNED NOT NULL,
  progress_current INT UNSIGNED NOT NULL DEFAULT 0,
  is_claimed TINYINT(1) NOT NULL DEFAULT 0,
  idempotency_key VARCHAR(64) NULL,
  claimed_at TIMESTAMP NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_user_mission (user_id, mission_id),
  CONSTRAINT fk_user_missions_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_user_missions_mission FOREIGN KEY (mission_id) REFERENCES missions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS achievements (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(32) NOT NULL UNIQUE,
  title VARCHAR(120) NOT NULL,
  description VARCHAR(255) NOT NULL,
  category VARCHAR(32) NOT NULL,
  reward_xp BIGINT UNSIGNED NOT NULL DEFAULT 0,
  target_value INT UNSIGNED NOT NULL DEFAULT 1,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO achievements (code, title, description, category, reward_xp, target_value) VALUES
  ('ach-1', 'Primeiro Código', 'Valide sua primeira NFC-e', 'SCANNING', 100, 1),
  ('ach-2', 'Sequência de Fogo', '7 dias seguidos de check-in', 'ACTIVITY', 250, 7),
  ('ach-3', 'Cofre Milionário', 'Acumule 1.000.000 QR-COIN', 'ECONOMY', 500, 1000000),
  ('ach-4', 'Primeira Conversão', 'Converta QR-COIN em U$-D', 'CONVERSION', 200, 1),
  ('ach-5', 'Ascensão Diamante', 'Alcance o Nível 05 Diamante', 'EVOLUTION', 600, 5),
  ('ach-6', 'Explorador de Módulos', 'Visite todas as centrais do app', 'EXPLORATION', 150, 1),
  ('ach-7', 'Embaixador Verificado', '3 indicações qualificadas', 'REFERRAL', 400, 3),
  ('ach-8', 'Guardião da Campanha', 'Conclua 1 evento sazonal', 'PARTICIPATION', 800, 1),
  ('ach-9', 'Lenda Supreme', 'Alcance o Nível 10 Supreme', 'SPECIAL', 2500, 10)
ON DUPLICATE KEY UPDATE title = VALUES(title), reward_xp = VALUES(reward_xp);

CREATE TABLE IF NOT EXISTS user_achievements (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  achievement_id BIGINT UNSIGNED NOT NULL,
  progress_percent TINYINT UNSIGNED NOT NULL DEFAULT 0,
  state ENUM('LOCKED', 'AVAILABLE', 'COMPLETED') NOT NULL DEFAULT 'LOCKED',
  unlocked_at TIMESTAMP NULL,
  UNIQUE KEY uq_user_achievement (user_id, achievement_id),
  CONSTRAINT fk_user_achievements_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_user_achievements_ach FOREIGN KEY (achievement_id) REFERENCES achievements(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reward_offers (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(32) NOT NULL UNIQUE,
  title VARCHAR(160) NOT NULL,
  partner_name VARCHAR(120) NOT NULL,
  origin ENUM('CAMPAIGN', 'COUPON', 'PROGRESSION', 'PARTNERSHIP', 'SEASONAL') NOT NULL,
  eligibility_rule VARCHAR(255) NOT NULL,
  validity_label VARCHAR(80) NOT NULL,
  benefit_badge VARCHAR(48) NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS store_products (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(32) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  description VARCHAR(255) NOT NULL,
  category ENUM('THEME', 'FRAME', 'EMBLEM', 'EFFECT', 'FEATURE') NOT NULL,
  price_usd_micros BIGINT UNSIGNED NOT NULL,
  accent_hex VARCHAR(16) NOT NULL DEFAULT '#00D9FF',
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_store_unlocks (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  idempotency_key VARCHAR(64) NOT NULL UNIQUE,
  unlocked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_user_product (user_id, product_id),
  CONSTRAINT fk_store_unlocks_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_store_unlocks_product FOREIGN KEY (product_id) REFERENCES store_products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fraud_signals (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NULL,
  signal_type VARCHAR(64) NOT NULL,
  severity ENUM('LOW', 'MEDIUM', 'HIGH') NOT NULL DEFAULT 'MEDIUM',
  payload_json JSON NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_fraud_user_type (user_id, signal_type),
  CONSTRAINT fk_fraud_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
