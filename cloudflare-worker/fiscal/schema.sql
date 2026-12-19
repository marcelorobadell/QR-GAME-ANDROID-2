CREATE TABLE IF NOT EXISTS fiscal_claims (
  claim_id TEXT PRIMARY KEY NOT NULL,
  owner_hash TEXT,
  key_hash TEXT NOT NULL,
  access_key TEXT,
  declared_cents INTEGER NOT NULL CHECK(declared_cents BETWEEN 1 AND 10000000000),
  confirmed_cents INTEGER CHECK(confirmed_cents IS NULL OR (typeof(confirmed_cents)='integer' AND confirmed_cents BETWEEN 1 AND 10000000000)),
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS one_fiscal_award ON fiscal_claims(key_hash) WHERE confirmed_cents IS NOT NULL;
CREATE TABLE IF NOT EXISTS fiscal_closed_owners (owner_hash TEXT PRIMARY KEY NOT NULL);

CREATE INDEX IF NOT EXISTS claims_by_owner ON fiscal_claims(owner_hash);
CREATE TRIGGER IF NOT EXISTS immutable_fiscal_award BEFORE UPDATE ON fiscal_claims
WHEN OLD.confirmed_cents IS NOT NULL AND (
  NEW.confirmed_cents IS NOT OLD.confirmed_cents OR NEW.claim_id != OLD.claim_id OR NEW.key_hash != OLD.key_hash
  OR (NEW.owner_hash IS NOT NULL AND NEW.owner_hash IS NOT OLD.owner_hash))
BEGIN SELECT RAISE(ABORT, 'approved fiscal award is immutable'); END;
CREATE TRIGGER IF NOT EXISTS retain_fiscal_award BEFORE DELETE ON fiscal_claims
WHEN OLD.confirmed_cents IS NOT NULL
BEGIN SELECT RAISE(ABORT, 'approved fiscal award is retained'); END;

CREATE TABLE IF NOT EXISTS fiscal_push (
  claim_id TEXT PRIMARY KEY REFERENCES fiscal_claims(claim_id) ON DELETE CASCADE,
  token TEXT NOT NULL
);
