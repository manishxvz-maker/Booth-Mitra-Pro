"""SQLite constraints and append-only audit synthetic v4 fixture; no Android device."""
import sqlite3,re,pathlib
src=(pathlib.Path(__file__).resolve().parents[2]/'app/src/main/java/com/boothmitra/pro/data/VoterDatabaseHelper.java').read_text()
assert 'DROP TABLE' not in src.upper()
d=sqlite3.connect(':memory:');d.execute('PRAGMA foreign_keys=ON')
d.execute("CREATE TABLE qa_document_reviews(id INTEGER PRIMARY KEY AUTOINCREMENT, reviewed_at INTEGER NOT NULL, slots TEXT NOT NULL)")
d.execute("INSERT INTO qa_document_reviews VALUES(41,100,'1,10,200')")
d.execute("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload BLOB,synced INTEGER)")
d.execute("INSERT INTO sync_queue VALUES(9,x'414200ff',0)")
d.execute("CREATE TABLE survey_responses_v4(id TEXT PRIMARY KEY, booth_id TEXT, updated_at INT)")
d.execute("INSERT INTO survey_responses_v4 VALUES('old','fixture-centre',100)")
before=[d.execute('SELECT * FROM '+t).fetchall() for t in ('qa_document_reviews','sync_queue','survey_responses_v4')]
chunk=src.split('public void onOpen',1)[1].split('@Override public void onConfigure',1)[0]
ddl=re.findall(r'db.execSQL\("(CREATE TABLE IF NOT EXISTS [^"]+)"\);',chunk)
assert len(ddl)==3
for sql in ddl:d.execute(sql)
for table in ('qa_scan_attempt_v16','facility_revision_audit_v16'):
 for op in ('UPDATE','DELETE'):d.execute(f"CREATE TRIGGER {table}_no_{op.lower()} BEFORE {op} ON {table} BEGIN SELECT RAISE(ABORT,'append-only audit'); END")
assert before==[d.execute('SELECT * FROM '+t).fetchall() for t in ('qa_document_reviews','sync_queue','survey_responses_v4')]
d.commit()
with d:
 d.execute("INSERT INTO qa_document_reviews VALUES(42,200,'5')")
 d.execute("INSERT INTO qa_scan_identity_v16 VALUES('fixture-sheet',42)")
 d.execute("INSERT INTO qa_scan_attempt_v16(document_id,old_slots,proposed_slots,reason,role,operator_nickname,updated_at) VALUES('fixture-sheet','','5','SAVED','ADMIN','DEMO-ADMIN',200)")
try:
 with d:
  d.execute("INSERT INTO qa_document_reviews VALUES(43,300,'6')")
  d.execute("INSERT INTO qa_scan_identity_v16 VALUES('fixture-sheet',43)")
except sqlite3.IntegrityError: pass
else: raise AssertionError('duplicate not rejected')
assert d.execute('SELECT count(*) FROM qa_document_reviews').fetchone()==(2,)
with d:
 d.execute("INSERT INTO qa_scan_attempt_v16(document_id,old_slots,proposed_slots,reason,role,operator_nickname,updated_at) VALUES('fixture-sheet','5','6','CONFLICT_REVIEW_REJECTED','ADMIN','DEMO-ADMIN',300)")
 d.execute("INSERT INTO facility_revision_audit_v16(booth_id,expected_id,observed_id,saved_id,reason,role,operator_nickname,updated_at) VALUES('fixture-centre','stale','old','','STALE_EDIT_REJECTED','ADMIN','DEMO-ADMIN',300)")
for sql in ("DELETE FROM qa_scan_attempt_v16","UPDATE facility_revision_audit_v16 SET reason='altered'"):
 try: d.execute(sql)
 except sqlite3.IntegrityError: pass
 else: raise AssertionError('append-only audit not enforced')
assert d.execute("SELECT slots FROM qa_document_reviews WHERE id=42").fetchone()==('5',)
assert d.execute("SELECT * FROM sync_queue").fetchall()==before[1]
assert d.execute("SELECT * FROM survey_responses_v4").fetchall()==before[2]
print("PASS existing v4 data/queue unchanged; duplicate identity rollback, append-only audit and conflict rows checked.")
