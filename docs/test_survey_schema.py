"""Fixture-only SQLite schema checks; no device DB access."""
import sqlite3, pathlib, re, unittest
SRC=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/com/boothmitra/pro/survey/NeutralSurveyStore.java"
class Schema(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(":memory:")
  self.db.execute("PRAGMA foreign_keys=ON")
  ddl=re.findall(r'db\.execSQL\("(CREATE TABLE [^"]+)"\);',SRC.read_text())
  self.assertEqual(len(ddl),5)
  for sql in ddl:self.db.execute(sql)
  self.db.executemany("INSERT INTO form_revisions VALUES (?,?)",[("A",1),("A",2),("B",1)])
  self.db.executemany("INSERT INTO questions VALUES (?,?,?,?,?,?)",[("A",1,"WATER",0,"SINGLE",1),("A",2,"WATER",0,"SINGLE",1),("B",1,"WATER",0,"SINGLE",1)])
  self.db.executemany("INSERT INTO question_choices VALUES (?,?,?,?)",[("A",1,"WATER",0),("A",2,"WATER",1),("B",1,"WATER",0)])
  self.db.executemany("INSERT INTO anonymous_responses VALUES (?,?,?)",[(1,"A",1),(2,"A",2),(3,"B",1)])
 def tearDown(self):self.db.close()
 def test_old_revision_kept_separate(self):
  self.db.executemany("INSERT INTO answers VALUES (?,?,?,?,?)",[(1,"A",1,"WATER",0),(2,"A",2,"WATER",1),(3,"B",1,"WATER",0)])
  self.assertEqual(self.db.execute("SELECT COUNT(*) FROM answers WHERE workspace_id='A' AND revision=1 AND choice=0").fetchone()[0],1)
  self.assertEqual(self.db.execute("SELECT COUNT(*) FROM answers WHERE workspace_id='A'").fetchone()[0],2)
  self.assertEqual(self.db.execute("SELECT COUNT(*) FROM answers WHERE workspace_id='B'").fetchone()[0],1)
 def test_fk_scope_and_choice(self):
  for bad in [(1,"A",2,"WATER",1),(1,"B",1,"WATER",0),(1,"A",1,"WATER",99)]:
   with self.assertRaises(sqlite3.IntegrityError):self.db.execute("INSERT INTO answers VALUES (?,?,?,?,?)",bad)
if __name__=="__main__":unittest.main()
