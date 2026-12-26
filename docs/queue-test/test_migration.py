"""SQLite migration/transaction contract on synthetic schemas only.
Extract literal new table DDL from actual Android source. Mirrored column
addition and row mapping; no existing personal data or Android API exercised.
"""
import pathlib,re,sqlite3,unittest,uuid,tempfile,hashlib,shutil
ROOT=pathlib.Path(__file__).resolve().parents[2]
SRC=(ROOT/'app/src/main/java/com/boothmitra/pro/db/SyncQueueHelper.java').read_text()
DDL=re.findall(r'db\.execSQL\("(CREATE TABLE IF NOT EXISTS [^"\\]+)"\);',SRC)
assert len(DDL)==3
TABLES=('survey_responses','sync_queue','vote_audit_log')
KIND='NEUTRAL_AGGREGATE_V1'
def cols(db,table):
    return {r[1] for r in db.execute(f'PRAGMA table_info({table})')}
def check_index(db,t):
    index='idx_neutral_event_'+t
    assert any(r[1]==index and r[2]==1 and r[4]==0 for r in db.execute(f'PRAGMA index_list({t})')), 'wrong ownership index'
    assert [r[2].lower() for r in db.execute(f'PRAGMA index_info({index})')]==['neutral_event_id'], 'wrong index columns'
def migrate(db):
    with db:
        db.execute('BEGIN IMMEDIATE')
        for sql in DDL:db.execute(sql)
        fields={t:{'neutral_event_id':'TEXT'} for t in TABLES}
        fields['survey_responses'].update(workspace_id='TEXT',booth_id='TEXT',form_revision='INTEGER',response_count='INTEGER',operator_nickname='TEXT',role='TEXT',updated_at='INTEGER')
        fields['vote_audit_log'].update(booth_id='TEXT',action_type='TEXT',operator_nickname='TEXT',role='TEXT',updated_at='INTEGER')
        for t, additions in fields.items():
            for name,typ in additions.items():
                if name not in cols(db,t):db.execute(f'ALTER TABLE {t} ADD COLUMN {name} {typ}')
            db.execute(f'CREATE UNIQUE INDEX IF NOT EXISTS idx_neutral_event_{t} ON {t}(neutral_event_id)')
            check_index(db,t)
        db.execute('PRAGMA user_version=4')
def fixture(kind):
    d=sqlite3.connect(':memory:')
    d.execute('CREATE TABLE untouched(id INTEGER PRIMARY KEY, value BLOB)')
    d.execute('INSERT INTO untouched VALUES(1,?)',(b"\x00\xff",))
    if kind=='legacy':
        d.execute('CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,event_type TEXT NOT NULL,payload_json TEXT NOT NULL,created_at INTEGER NOT NULL,synced INTEGER DEFAULT 0)')
        d.execute("INSERT INTO sync_queue VALUES(7,'OPAQUE','unchanged',100,0)")
    elif kind=='entity':
        d.execute("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,entity_type TEXT,entity_id TEXT,payload_json TEXT,status TEXT,retry_count INTEGER,created_at INTEGER)")
        d.execute("INSERT INTO sync_queue VALUES(7,'OPAQUE','old','unchanged','FAILED',3,100)")
    elif kind=='record':
        d.execute("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,record_type TEXT,record_id TEXT,payload TEXT,status TEXT,retry_count INTEGER,created_at INTEGER)")
        d.execute("INSERT INTO sync_queue VALUES(7,'OPAQUE','old','unchanged','PENDING',2,100)")
    else:
        d.execute('CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,unknown TEXT NOT NULL)')
        d.execute("INSERT INTO sync_queue VALUES(7,'unchanged')")
    d.execute('PRAGMA user_version=3');d.commit();return d
def save(d,kind,id=None):
    id=id or str(uuid.uuid4())
    with d:
        if kind not in ('legacy','entity','record'):raise ValueError('unsupported')
        d.execute('INSERT INTO survey_responses(neutral_event_id,workspace_id,booth_id,form_revision,response_count,operator_nickname,role,updated_at) VALUES(?,?,?,?,?,?,?,?)',(id,'A','DEMO-PUBLIC-A',1,3,'DEMO-ADMIN','ADMIN',11))
        if kind=='legacy':
            d.execute('INSERT INTO sync_queue(neutral_event_id,event_type,payload_json,created_at,synced) VALUES(?,?,?,?,?)',(id,KIND,'{}',11,0))
        else:
            prefix,payload=('entity','payload_json') if kind=='entity' else ('record','payload')
            d.execute(f'INSERT INTO sync_queue(neutral_event_id,{prefix}_type,{prefix}_id,{payload},status,retry_count,created_at) VALUES(?,?,?,?,?,?,?)',(id,KIND,id,'{}','PENDING',0,11))
        d.execute('INSERT INTO vote_audit_log(neutral_event_id,booth_id,action_type,operator_nickname,role,updated_at) VALUES(?,?,?,?,?,?)',(id,'DEMO-PUBLIC-A','NEUTRAL_AGGREGATE_SAVE','DEMO-ADMIN','ADMIN',11))
    return id
class MigrationTests(unittest.TestCase):
    def test_three_existing_shapes_and_idempotent_migration(self):
        for kind in ('legacy','entity','record'):
            with self.subTest(kind=kind):
                d=fixture(kind);original=list(d.execute('SELECT * FROM sync_queue'));oldcols=[r[1] for r in d.execute('PRAGMA table_info(sync_queue)')]
                migrate(d);migrate(d)
                self.assertEqual(original,list(d.execute('SELECT '+','.join(oldcols)+' FROM sync_queue')))
                self.assertEqual([(1,b"\x00\xff")],list(d.execute('SELECT * FROM untouched')))
                self.assertEqual(4,d.execute('PRAGMA user_version').fetchone()[0])
                e=save(d,kind)
                for t in TABLES:self.assertEqual(1,d.execute(f'SELECT COUNT(*) FROM {t} WHERE neutral_event_id=?',(e,)).fetchone()[0])
                if kind=='legacy':res=d.execute('UPDATE sync_queue SET synced=1 WHERE neutral_event_id=? AND event_type=? AND synced=0',(e,KIND))
                else:res=d.execute(f"UPDATE sync_queue SET status='SYNCED' WHERE neutral_event_id=? AND {kind}_type=? AND status='PENDING'",(e,KIND))
                self.assertEqual(1,res.rowcount)
                self.assertEqual(original,list(d.execute('SELECT '+','.join(oldcols)+' FROM sync_queue WHERE id=7')))
    def test_index_name_collision_rolls_back_whole_migration(self):
        for wrong in ('CREATE INDEX idx_neutral_event_sync_queue ON sync_queue(id)',
                      'CREATE UNIQUE INDEX idx_neutral_event_sync_queue ON sync_queue(id)',
                      'CREATE UNIQUE INDEX idx_neutral_event_sync_queue ON untouched(id)'):
            d=fixture('legacy')
            d.execute(wrong);d.commit()
            before=list(d.execute("SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name"))
            old=list(d.execute("SELECT * FROM sync_queue"))
            with self.assertRaises(AssertionError):migrate(d)
            self.assertEqual(before,list(d.execute("SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name")))
            self.assertEqual(old,list(d.execute("SELECT * FROM sync_queue")))
            self.assertEqual(3,d.execute("PRAGMA user_version").fetchone()[0])
    def test_file_copy_original_hash_foreign_keys_and_repeat(self):
        for kind in ('legacy','entity','record'):
            with self.subTest(kind=kind), tempfile.TemporaryDirectory() as tmp:
                original=pathlib.Path(tmp)/'v3.sqlite'
                copy=pathlib.Path(tmp)/'copy.sqlite'
                d=fixture(kind)
                with sqlite3.connect(original) as out:d.backup(out)
                d.close()
                h=hashlib.sha256(original.read_bytes()).hexdigest()
                shutil.copyfile(original,copy)
                d=sqlite3.connect(copy); d.execute('PRAGMA foreign_keys=ON')
                oldcols=[r[1] for r in d.execute('PRAGMA table_info(sync_queue)')]
                old=list(d.execute('SELECT * FROM sync_queue'))
                migrate(d);migrate(d)
                self.assertEqual(old,list(d.execute('SELECT '+','.join(oldcols)+' FROM sync_queue')))
                self.assertEqual([('ok',)],list(d.execute('PRAGMA integrity_check')))
                self.assertEqual([],list(d.execute('PRAGMA foreign_key_check')))
                d.close()
                self.assertEqual(h,hashlib.sha256(original.read_bytes()).hexdigest())
    def test_acknowledgement_requires_complete_triplet(self):
        # Extract exact ownership guard SQL from Android code; not Android runtime.
        guard=re.search(r'db.rawQuery\("([^"]*SELECT COUNT\(\*\) FROM survey_responses[^"]+)"',SRC)[1]
        d=fixture('legacy');migrate(d)
        marker=str(uuid.uuid4())
        d.execute("INSERT INTO sync_queue(neutral_event_id,event_type,payload_json,created_at,synced) VALUES(?,?,?,?,?)",(marker,KIND,'{}',1,0))
        self.assertEqual(0,d.execute(guard,(marker,)).fetchone()[0])
        actual=save(d,'legacy')
        self.assertEqual(1,d.execute(guard,(actual,)).fetchone()[0])
        d.execute("UPDATE vote_audit_log SET role='WRONG' WHERE neutral_event_id=?",(actual,))
        self.assertEqual(0,d.execute(guard,(actual,)).fetchone()[0])
    def test_each_insert_failure_rolls_back(self):
        for table in TABLES:
            d=fixture('legacy');migrate(d)
            d.execute(f"CREATE TRIGGER reject_write BEFORE INSERT ON {table} BEGIN SELECT RAISE(ABORT,'forced failure'); END")
            with self.assertRaises(sqlite3.IntegrityError):save(d,'legacy')
            for t in TABLES:self.assertEqual(0,d.execute(f'SELECT COUNT(*) FROM {t} WHERE neutral_event_id IS NOT NULL').fetchone()[0])
            self.assertEqual('unchanged',d.execute('SELECT payload_json FROM sync_queue WHERE id=7').fetchone()[0])
    def test_unknown_and_required_person_id_fail_without_guess(self):
        d=fixture('unknown');migrate(d)
        with self.assertRaises(ValueError):save(d,'unknown')
        self.assertEqual('unchanged',d.execute('SELECT unknown FROM sync_queue WHERE id=7').fetchone()[0])
        d=fixture('legacy')
        d.execute('CREATE TABLE survey_responses(id INTEGER PRIMARY KEY,epic_no TEXT NOT NULL)')
        d.execute("INSERT INTO survey_responses VALUES(1,'OPAQUE-OLD')");d.commit();migrate(d)
        with self.assertRaises(sqlite3.IntegrityError):save(d,'legacy')
        self.assertEqual('OPAQUE-OLD',d.execute('SELECT epic_no FROM survey_responses WHERE id=1').fetchone()[0])
        self.assertEqual(1,d.execute('SELECT COUNT(*) FROM sync_queue').fetchone()[0])
    def test_duplicate_snapshot_id_fails_without_partial_write(self):
        d=fixture('legacy');migrate(d);e=save(d,'legacy')
        with self.assertRaises(sqlite3.IntegrityError):save(d,'legacy',e)
        for t in TABLES:self.assertEqual(1,d.execute(f'SELECT COUNT(*) FROM {t} WHERE neutral_event_id=?',(e,)).fetchone()[0])
if __name__=='__main__':unittest.main(verbosity=2)
