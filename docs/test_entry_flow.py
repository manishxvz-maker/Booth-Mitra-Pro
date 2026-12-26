from pathlib import Path
from xml.etree import ElementTree as ET
import re
root=Path(__file__).resolve().parents[1]
res=root/'app/src/main/res'
a='{http://schemas.android.com/apk/res/android}'
java=(root/'app/src/main/java/com/boothmitra/pro/ui/shell/MainShellActivity.java').read_text()
for p in res.rglob('*.xml'): ET.parse(p)
def strings(dir):
    return {e.get('name'):e.text for e in ET.parse(res/dir/'login_strings.xml').getroot()}
hi,en=strings('values'),strings('values-en')
assert hi.keys()==en.keys()
assert hi['login_demo_text']!=en['login_demo_text']
assert hi['login_biometric_note']!=en['login_biometric_note']
login=ET.parse(res/'layout/activity_login.xml').getroot()
for e in login.iter():
    for v in e.attrib.values():
        if v.startswith('@string/'): assert v.split('/')[-1] in hi
assert not any(e.get(a+'id')=='@+id/login_fingerprint' for e in login.iter())
assert any(e.get(a+'id')=='@+id/login_fingerprint_note' and e.tag=='TextView' for e in login.iter())
assert 'R.id.login_fingerprint)' not in java
assert 'android.permission.USE_BIOMETRIC' not in (root/'app/src/main/AndroidManifest.xml').read_text()
assert 'entryHandler.postDelayed(splashNext,1200L)' in java
assert 'showLanguageChooser();' in java and 'selectLanguage("hi")' in java and 'selectLanguage("en")' in java
assert 'putString(LANGUAGE,language).commit()' in java and 'recreate();' in java
assert 'entryHandler.removeCallbacks(splashNext)' in java
assert 'DemoBoundary.requireIsolated' in java
assert 'private ProWorkspace.Role role = ProWorkspace.Role.OPERATOR;' in java
print("PASS: bilingual string parity, first splash/chooser path, manual fingerprint button absent and no credential/backend changes")
