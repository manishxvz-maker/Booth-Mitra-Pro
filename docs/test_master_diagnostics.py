from pathlib import Path
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1];java=r/'app/src/main/java/com/boothmitra/pro'
s=(java/'ui/master/MasterDiagnosticsPreviewActivity.java').read_text()
main=(java/'ui/shell/MainShellActivity.java').read_text()+'\n'+(java/'ui/master/MasterDashboardCards.java').read_text()
assert 'DemoBoundary.requireIsolated' in s and '"MASTER_ADMIN".equals(getIntent().getStringExtra(ROLE))' in s
assert 'SQLiteDatabase.OPEN_READONLY' in s and 'PRAGMA quick_check(1)' in s
assert 'SELECT COUNT(*) FROM centre_sync_queue_v4 WHERE synced=0' in s
assert 'booth_mitra_pro_public_centres.db' in s
for forbidden in ('getWritableDatabase','execSQL(','insert(','delete(','update(','BiometricPrompt','connect()','HttpURLConnection'):
 assert forbidden not in s,forbidden
assert 'isDeviceSecure()' in s and 'no authentication performed' in s
assert 'NET_CAPABILITY_VALIDATED' in s and 'backend not tested' in s
assert 'No authenticated session' in s and 'NOT TESTED' in s
assert 'run==generation' in s
assert '5  App Diagnostic' in main and '6  Login Diagnostic' in main
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(r/'app/src/main/AndroidManifest.xml').getroot()
assert any(v.get(a+'name')=='.ui.master.MasterDiagnosticsPreviewActivity' and v.get(a+'exported')=='false' for v in manifest.findall('application/activity'))
print('PASS: two secured diagnostic routes; demo database read-only/counts, local network and lock configuration status, no actual auth/backend')
