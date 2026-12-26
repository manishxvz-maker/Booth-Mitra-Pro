"""Exercise SQL statements copied from Android helper (Python sqlite, not Android runtime)."""
import sqlite3,re,pathlib
p=pathlib.Path(__file__).resolve().parents[2]/'app/src/main/java/com/boothmitra/pro/data/VoterDatabaseHelper.java'
src=p.read_text()
assert 'DROP TABLE' not in src.upper()
create=re.search(r'db.execSQL\("CREATE TABLE "\+TABLE\+"(.*?)"\);',src).group(1)
v4=src.split('private void prepareV4',1)[1].split('@Override public void onConfigure',1)[0]
ddl=re.findall(r'db.execSQL\("([^"]+)"\);',v4)
# Existing v3 plus unknown legacy sync_queue; verify rows, IDs, and payload bytes are unchanged.
db=sqlite3.connect(':memory:')
db.execute('PRAGMA foreign_keys=ON')
db.execute('CREATE TABLE centre_catalogue'+create)
db.execute("INSERT INTO centre_catalogue VALUES('DEMO-ST','DEMO-2026','DEMO-LS','DEMO-VS-A','SECTOR-1',1,'Centre',21.2,81.6,'content://demo/a')")
db.execute("CREATE TABLE qa_document_reviews(id INTEGER PRIMARY KEY AUTOINCREMENT, reviewed_at INTEGER NOT NULL, slots TEXT NOT NULL)")
db.execute("INSERT INTO qa_document_reviews VALUES(41,100,'1,10,200')")
db.execute("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload BLOB,synced INTEGER)")
db.execute("INSERT INTO sync_queue VALUES(9, x'414200ff', 0)")
before=[db.execute('SELECT * FROM '+t).fetchall() for t in ('centre_catalogue','qa_document_reviews','sync_queue')]
for col,definition in [('accuracy_m','REAL CHECK(accuracy_m>=0)'),('landmark',"TEXT NOT NULL DEFAULT ''")]:
 db.execute(f'ALTER TABLE centre_catalogue ADD COLUMN {col} {definition}')
for sql in ddl: db.execute(sql)
after=[db.execute('SELECT state,election,lok_sabha,vidhan_sabha,sector,part,centre,latitude,longitude,photo_drive_link FROM centre_catalogue').fetchall(),db.execute('SELECT * FROM qa_document_reviews').fetchall(),db.execute('SELECT * FROM sync_queue').fetchall()]
assert before==after
assert db.execute('SELECT accuracy_m,landmark FROM centre_catalogue').fetchone()==(None,'')
db.commit()
# Failed queue link rolls back new survey; older data remains.
try:
 with db:
  db.execute("INSERT INTO survey_responses_v4 VALUES('r1','centre-A','School','Ready',1,1,1,'DEMO-ADMIN','ADMIN',200)")
  db.execute("INSERT INTO centre_sync_queue_v4(event_id,response_id,booth_id,created_at) VALUES('e1','wrong','centre-A',200)")
except sqlite3.IntegrityError: pass
else: raise AssertionError('foreign key rejected')
assert db.execute('SELECT count(*) FROM survey_responses_v4').fetchone()==(0,)
with db:
 db.execute("INSERT INTO survey_responses_v4 VALUES('r1','centre-A','School','Ready',1,1,1,'DEMO-ADMIN','ADMIN',200)")
 db.execute("INSERT INTO centre_sync_queue_v4(event_id,response_id,booth_id,created_at) VALUES('e1','r1','centre-A',200)")
 db.execute("INSERT INTO centre_audit_v4(action,booth_id,operator_nickname,role,updated_at) VALUES('FACILITY_SURVEY','centre-A','DEMO-ADMIN','ADMIN',200)")
assert db.execute("SELECT synced FROM centre_sync_queue_v4").fetchone()==(0,)
assert db.execute('SELECT * FROM sync_queue').fetchall()==before[2]
for sql in ddl:db.execute(sql)
assert db.execute('SELECT count(*) FROM survey_responses_v4').fetchone()==(1,)
print("PASS v3 rows, photo URI, pin, QA and arbitrary legacy queue preserved; v4 linkage, rollback, pending state, audit and repeated DDL checked.")
