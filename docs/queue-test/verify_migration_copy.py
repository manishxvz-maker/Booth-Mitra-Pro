"""File-based synthetic neutral survey v3 -> v4 migration contract, not Android execution."""
import hashlib, json, pathlib, re, sqlite3, shutil, tempfile
BASE=pathlib.Path(__file__).resolve().parent
ROOT=BASE.parents[1]
HELPER=ROOT/'app/src/main/java/com/boothmitra/pro/db/SyncQueueHelper.java'
STORE=ROOT/'app/src/main/java/com/boothmitra/pro/survey/NeutralSurveyStore.java'
src=HELPER.read_text();store=STORE.read_text()
ddl=re.findall(r'db\.execSQL\("(CREATE TABLE IF NOT EXISTS [^"\\]+)"\);',src)
old_ddl=re.findall(r'db\.execSQL\("(CREATE TABLE [^"\\]+)"\);',store)
assert len(ddl)==3 and len(old_ddl)==5
tables=('survey_responses','sync_queue','vote_audit_log')
fields={t:{'neutral_event_id':'TEXT'} for t in tables}
fields['survey_responses'].update(workspace_id='TEXT',booth_id='TEXT',form_revision='INTEGER',response_count='INTEGER',operator_nickname='TEXT',role='TEXT',updated_at='INTEGER')
fields['vote_audit_log'].update(booth_id='TEXT',action_type='TEXT',operator_nickname='TEXT',role='TEXT',updated_at='INTEGER')
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def cols(d,t):return [r[1] for r in d.execute(f'PRAGMA table_info({t})')]
def open_db(p):
    d=sqlite3.connect(p,isolation_level=None);d.execute('PRAGMA foreign_keys=ON');return d
def fixture(path,kind):
    d=open_db(path)
    try:
        d.execute('BEGIN')
        for sql in old_ddl:d.execute(sql)
        d.executescript('''
        INSERT INTO form_revisions VALUES('A',1),('B',1);
        INSERT INTO questions VALUES('A',1,'DEMO-QUESTION',0,'SINGLE',1),('B',1,'DEMO-QUESTION',0,'SINGLE',1);
        INSERT INTO question_choices VALUES('A',1,'DEMO-QUESTION',1),('B',1,'DEMO-QUESTION',1);
        INSERT INTO anonymous_responses(id,workspace_id,revision) VALUES(11,'A',1),(22,'B',1);
        INSERT INTO answers VALUES(11,'A',1,'DEMO-QUESTION',1),(22,'B',1,'DEMO-QUESTION',1);
        CREATE TABLE untouched(id INTEGER PRIMARY KEY,value BLOB);
        INSERT INTO untouched VALUES(1,X'00FF'),(2,X'1122');
        CREATE TABLE survey_responses(id INTEGER PRIMARY KEY,opaque TEXT NOT NULL);
        INSERT INTO survey_responses VALUES(11,'FICTIONAL-OLD-SURVEY-A'),(22,'FICTIONAL-OLD-SURVEY-B');
        CREATE TABLE vote_audit_log(id INTEGER PRIMARY KEY,opaque TEXT NOT NULL);
        INSERT INTO vote_audit_log VALUES(11,'FICTIONAL-OLD-AUDIT-A'),(22,'FICTIONAL-OLD-AUDIT-B');
        ''')
        if kind=='legacy':
            d.executescript("""CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,event_type TEXT NOT NULL,payload_json TEXT NOT NULL,created_at INTEGER NOT NULL,synced INTEGER DEFAULT 0);
            INSERT INTO sync_queue VALUES(7,'OPAQUE','{"fixture":1}',100,0),(9,'OPAQUE','{"fixture":2}',200,1);""")
        else:
            prefix,payload=('entity','payload_json') if kind=='entity' else ('record','payload')
            d.executescript(f"""CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,{prefix}_type TEXT,{prefix}_id TEXT,{payload} TEXT,status TEXT,retry_count INTEGER,created_at INTEGER);
            INSERT INTO sync_queue VALUES(7,'OPAQUE','DEMO-OLD-1','fixture-1','FAILED',3,100),(9,'OPAQUE','DEMO-OLD-2','fixture-2','PENDING',2,200);""")
        d.execute('PRAGMA user_version=3')
    finally:d.close()
def snapshot(d,old=None):
    names=[r[0] for r in d.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")]
    old=old or {t:cols(d,t) for t in names}
    return {t:{"columns":c,"rows":[list(r) for r in d.execute('SELECT '+','.join('"'+k+'"' for k in c)+' FROM "'+t+'" ORDER BY rowid')]} for t,c in old.items()}
def integrity(d):
    return {'integrity':[r[0] for r in d.execute('PRAGMA integrity_check')],'foreign_key_violations':list(d.execute('PRAGMA foreign_key_check'))}
def canonical(s):return json.dumps(s,sort_keys=True,default=lambda x:{"blob_hex":x.hex()},ensure_ascii=True,separators=(',',':'))
def migrate(d,fail=False):
    # SQLiteOpenHelper wraps upgrade in a transaction. Explicit BEGIN correctly
    # includes DDL (sqlite3 context manager alone does not start DDL transaction).
    d.execute('BEGIN IMMEDIATE')
    try:
        for sql in ddl:d.execute(sql)
        for t,additions in fields.items():
            for name,typ in additions.items():
                if name not in {c.lower() for c in cols(d,t)}:d.execute(f'ALTER TABLE {t} ADD COLUMN {name} {typ}')
        for t in tables:
            d.execute(f'CREATE UNIQUE INDEX IF NOT EXISTS idx_neutral_event_{t} ON {t}(neutral_event_id)')
            if fail and t=='sync_queue':raise RuntimeError('injected error after additive DDL and two indexes')
        d.execute('PRAGMA user_version=4')
        d.execute('COMMIT')
    except BaseException:
        d.execute('ROLLBACK');raise
def schema(d):return list(d.execute("SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name"))
def run():
    report={'method':'Actual Java literal table DDL and mirrored prepareV4 column/index rules using file-based Python SQLite; not Android runtime.',
            'helper_sha256':digest(HELPER),'store_sha256':digest(STORE),'sqlite':sqlite3.sqlite_version,'fixtures':[]}
    # Unique folder each run; never overwrite original fixture files from earlier runs.
    folder=pathlib.Path(tempfile.mkdtemp(prefix='booth-pro-synthetic-run-'))
    report['fixture_dir']=folder.name
    for kind in ('legacy','entity','record'):
        original=folder/f'{kind}-v3-original.sqlite';fixture(original,kind);orig_hash=digest(original)
        ro=sqlite3.connect(original.as_uri()+'?mode=ro',uri=True);ro.execute('PRAGMA foreign_keys=ON');before=snapshot(ro);old={t:v['columns'] for t,v in before.items()};before_schema=schema(ro);before_check=integrity(ro);ro.close()
        copy=folder/f'{kind}-v4-copy.sqlite';shutil.copyfile(original,copy)
        d=open_db(copy);migrate(d);after=snapshot(d,old);check=integrity(d)
        assert before==after and check==before_check=={'integrity':['ok'],'foreign_key_violations':[]}
        assert d.execute('PRAGMA user_version').fetchone()[0]==4
        assert all(d.execute(f'SELECT COUNT(*) FROM {t} WHERE neutral_event_id IS NOT NULL').fetchone()[0]==0 for t in tables)
        after_schema=schema(d);migrate(d);assert after_schema==schema(d) and snapshot(d,old)==before and integrity(d)==check
        d.close()
        fail=folder/f'{kind}-rollback-copy.sqlite';shutil.copyfile(original,fail);d=open_db(fail)
        try:migrate(d,True);raise AssertionError('expected failure')
        except RuntimeError:pass
        assert schema(d)==before_schema and snapshot(d)==before and d.execute('PRAGMA user_version').fetchone()[0]==3 and integrity(d)==before_check
        d.close()
        assert digest(original)==orig_hash
        counts={t:[len(v['rows']),len(after[t]['rows'])] for t,v in before.items()}
        report['fixtures'].append({'layout':kind,'row_counts_before_after':counts,'total_before_after':[sum(x[0] for x in counts.values()),sum(x[1] for x in counts.values())],
            'original_sha256_before_after':[orig_hash,digest(original)],'v4_copy_sha256':digest(copy),
            'old_projected_row_values_sha256_before_after':[hashlib.sha256(canonical(v).encode()).hexdigest() for v in (before,after)],
            'original_file_unchanged':True,'all_old_values_exact':True,'old_queue_rows_owned_by_new_adapter':0,'integrity_before_after':[before_check,check],
            'repeat_migration_identical_schema_and_rows':True,'injected_partial_ddl_failure_rolled_back_schema_rows_version3':True})
    shutil.rmtree(folder)
    print(json.dumps(report,indent=2))
if __name__=='__main__':run()
