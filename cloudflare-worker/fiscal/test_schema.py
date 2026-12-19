import concurrent.futures
from pathlib import Path
import sqlite3
import tempfile
import threading
import unittest


class FiscalApprovalTest(unittest.TestCase):
    def test_competing_accounts_and_retries(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "review.sqlite"
            db = sqlite3.connect(path)
            self.addCleanup(db.close)
            db.executescript(Path(__file__).with_name("schema.sql").read_text())
            for account in ("a", "b"):
                db.execute("INSERT INTO fiscal_claims(claim_id,owner_hash,key_hash,declared_cents) VALUES(?,?,?,?)",
                           (account, account, "same-key", 180))
            db.commit()
            gate = threading.Barrier(2)

            def approve(account):
                connection = sqlite3.connect(path)
                try:
                    gate.wait()
                    with connection:
                        connection.execute("UPDATE fiscal_claims SET confirmed_cents=319 WHERE claim_id=?", (account,))
                    return True
                except sqlite3.IntegrityError:
                    return False
                finally:
                    connection.close()

            with concurrent.futures.ThreadPoolExecutor(2) as pool:
                self.assertCountEqual(pool.map(approve, ("a", "b")), [True, False])
            winner, total = db.execute("SELECT claim_id,confirmed_cents FROM fiscal_claims WHERE confirmed_cents IS NOT NULL").fetchone()
            self.assertEqual(319, total)
            for sql in ("UPDATE fiscal_claims SET confirmed_cents=180 WHERE claim_id=?",
                        "DELETE FROM fiscal_claims WHERE claim_id=?"):
                with self.assertRaises(sqlite3.IntegrityError):
                    db.execute(sql, (winner,))
            db.execute("UPDATE fiscal_claims SET owner_hash=NULL,access_key=NULL WHERE claim_id=?", (winner,))
            with self.assertRaises(sqlite3.IntegrityError):
                db.execute("UPDATE fiscal_claims SET confirmed_cents=319 WHERE claim_id<>?", (winner,))


if __name__ == "__main__":
    unittest.main()
