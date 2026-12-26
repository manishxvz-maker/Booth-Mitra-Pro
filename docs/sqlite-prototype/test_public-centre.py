"""Local SQLite prototype: fictional public polling-centre records, not Android app DB."""
import sqlite3
from pathlib import Path
root = Path(__file__).parent
db = sqlite3.connect(":memory:")
db.executescript((root / "public-centre-schema.sql").read_text())
key_a=("DEMO-ST","DEMO-2026","DEMO-LS","DEMO-VS-A","SECTOR-1",1)
key_b=("DEMO-ST","DEMO-2026","DEMO-LS","DEMO-VS-B","SECTOR-1",1)
db.executemany("INSERT INTO centre_catalogue VALUES(?,?,?,?,?,?,?)",[( *key_a,"काल्पनिक केंद्र A"),(*key_b,"काल्पनिक केंद्र B")])
db.commit()
def check(flag,desc):
    assert flag,desc
    print("PASS",desc)
where="state=? AND election=? AND lok_sabha=? AND vidhan_sabha=? AND sector=? AND part=?"
before=db.execute("SELECT * FROM centre_catalogue ORDER BY vidhan_sabha").fetchall()
with db:
    for stmt in (root / "public-centre-v2.sql").read_text().split(";"):
        if stmt.strip(): db.execute(stmt)
after=db.execute("SELECT * FROM centre_catalogue ORDER BY vidhan_sabha").fetchall()
check([r[:7] for r in after]==before,"additive v1 to v2 migration preserves both existing rows")
check(all(r[7:]==(None,None) for r in after),"missing location stays unknown, not 0,0")
with db:
    db.execute("UPDATE centre_catalogue SET latitude=?,longitude=? WHERE "+where,(21.0,81.0,*key_a))
def row(key):
    return db.execute("SELECT centre,latitude,longitude FROM centre_catalogue WHERE "+where,key).fetchone()
check(row(key_b)==("काल्पनिक केंद्र B",None,None),"same part number in another constituency remains separate")
upsert="""INSERT INTO centre_catalogue(state,election,lok_sabha,vidhan_sabha,sector,part,centre)
VALUES(?,?,?,?,?,?,?)
ON CONFLICT(state,election,lok_sabha,vidhan_sabha,sector,part) DO UPDATE SET centre=excluded.centre"""
with db: db.execute(upsert,(*key_a,"काल्पनिक केंद्र A संशोधित"))
check(row(key_a)==("काल्पनिक केंद्र A संशोधित",21.0,81.0),"re-import updates name and preserves separately established pin")
try:
    with db:
        db.execute(upsert,(*key_a,"bad partial"))
        db.execute(upsert,(*key_b[:-1],0,"invalid"))
    raise AssertionError("invalid batch accepted")
except sqlite3.IntegrityError:
    pass
check(row(key_a)==("काल्पनिक केंद्र A संशोधित",21.0,81.0),"invalid batch rolls back entirely")
check(db.execute("SELECT COUNT(*) FROM centre_catalogue").fetchone()[0]==2,"no duplicate or lost centres")
print("6 SQLite checks passed; public metadata prototype only.")
