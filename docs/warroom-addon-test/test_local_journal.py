"""Execute Java literal DDL and mirror local issue transaction with SQLite; not Android runtime."""
import re,sqlite3,tempfile,unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
SOURCE=(ROOT/"app/src/main/java/com/boothmitra/pro/warroom/WarRoomCommandStore.java").read_text()
DDL=re.findall(r'db\.execSQL\("([^"]+)"\)',SOURCE)
class Journal(unittest.TestCase):
 def test_additive_and_atomic(self):
  self.assertEqual(10,len(DDL));self.assertNotIn("CONFLICT_REPLACE",SOURCE);self.assertNotIn("DROP TABLE",SOURCE)
  with tempfile.TemporaryDirectory() as tmp:
   con=sqlite3.connect(Path(tmp)/"fictional.db")
   con.execute("PRAGMA foreign_keys=ON")
   con.executescript("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload TEXT);INSERT INTO sync_queue VALUES(1,'opaque old');")
   for _ in range(2):
    con.execute("BEGIN IMMEDIATE")
    for ddl in DDL:con.execute(ddl)
    con.commit()
   seed=("DEMO-ISSUE-1-1","DEMO-1-1",1,"DEMO-MAIN-1","DEMO-ADMIN-1","MACHINE_FAULT","HIGH","OPEN",1,1000,0)
   with con:
    con.execute("INSERT INTO w19_local_issue VALUES(?,?,?,?,?,?,?,?,?,?,?)",seed)
    con.execute("INSERT INTO w19_local_issue_audit(issue_id,actor_nickname,old_status,new_status,revision,updated_at) VALUES(?,?,?,?,?,?)",(seed[0],"DEMO-MAIN-1",None,"OPEN",1,1000))
   # Mirror role/scope and updated_at guarded local transaction.
   with con:
    self.assertEqual(0,con.execute("UPDATE w19_local_issue SET status='ACKNOWLEDGED' WHERE id=? AND sector=2",(seed[0],)).rowcount)
    con.execute("INSERT INTO w19_local_scope_denial(actor_nickname,sector,reason,logged_at) VALUES(?,?,?,?)",("DEMO-ADMIN-2",2,"SCOPE_DENIED",1001))
    self.assertEqual(0,con.execute("UPDATE w19_local_issue SET status='ACKNOWLEDGED' WHERE id=? AND sector=1 AND revision=1 AND updated_at=999",(seed[0],)).rowcount)
    con.execute("INSERT INTO w19_local_issue_conflict(issue_id,actor_nickname,reason,expected_revision,observed_revision,expected_updated_at,observed_updated_at,logged_at) VALUES(?,?,?,?,?,?,?,?)",(seed[0],"DEMO-ADMIN-1","STALE_EDIT",1,1,999,1000,1001))
   self.assertEqual(("OPEN",1,1000),con.execute("SELECT status,revision,updated_at FROM w19_local_issue").fetchone())
   self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w19_local_scope_denial").fetchone()[0])
   self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w19_local_issue_conflict").fetchone()[0])
   # Explicitly inject audit failure; issue revision/state must roll back.
   con.execute("CREATE TRIGGER injected BEFORE INSERT ON w19_local_issue_audit WHEN NEW.revision=2 BEGIN SELECT RAISE(ABORT,'test'); END");con.commit()
   with self.assertRaises(sqlite3.IntegrityError):
    with con:
     self.assertEqual(1,con.execute("UPDATE w19_local_issue SET status='ACKNOWLEDGED',revision=2 WHERE id=? AND sector=1 AND revision=1",(seed[0],)).rowcount)
     con.execute("INSERT INTO w19_local_issue_audit(issue_id,actor_nickname,old_status,new_status,revision,updated_at) VALUES(?,?,?,?,?,?)",(seed[0],"DEMO-ADMIN-1","OPEN","ACKNOWLEDGED",2,1001))
   self.assertEqual(("OPEN",1),con.execute("SELECT status,revision FROM w19_local_issue").fetchone())
   self.assertEqual([("opaque old",)],con.execute("SELECT payload FROM sync_queue").fetchall())
   self.assertEqual("ok",con.execute("PRAGMA integrity_check").fetchone()[0]);con.close()
if __name__=="__main__":unittest.main(verbosity=2)
