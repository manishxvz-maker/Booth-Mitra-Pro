"""Static release prerequisites for this demo source, no credentials or data read."""
from pathlib import Path
import re
import hashlib
import os
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[2]
def read(name): return (ROOT/name).read_text()
gradle = read('app/build.gradle')
assert "namespace 'com.boothmitra.pro'" in gradle
assert "applicationId 'com.boothmitra.pro'" in gradle
assert re.search(r"buildConfigField\s+'boolean',\s*'DEMO_ONLY',\s*'true'", gradle)
assert re.search(r"buildConfigField\s+'boolean',\s*'LIVE_BACKEND_ENABLED',\s*'false'", gradle)
assert re.search(r'debug\s*\{[^}]*signingConfig signingConfigs.debug',gradle)
assert re.search(r'release\s*\{[^}]*signingConfig null',gradle)
assert not re.search(r'\b(storeFile|storePassword|keyPassword|keyAlias)\b',gradle)
m = ET.parse(ROOT/'app/src/main/AndroidManifest.xml').getroot()
a = '{http://schemas.android.com/apk/res/android}'
permissions = {n.get(a+'name') for n in m.findall('uses-permission')}
assert permissions == {'android.permission.INTERNET','android.permission.ACCESS_NETWORK_STATE','android.permission.BLUETOOTH','android.permission.BLUETOOTH_ADMIN','android.permission.BLUETOOTH_CONNECT','android.permission.ACCESS_COARSE_LOCATION','android.permission.ACCESS_FINE_LOCATION'}
app=m.find('application')
assert app.get(a+'usesCleartextTraffic')=='false' and app.get(a+'allowBackup')=='false'
assert app.get(a+'name')=='.ProDemoApplication'
java_root=ROOT/'app/src/main/java/com/boothmitra/pro'
assert 'DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY, BuildConfig.LIVE_BACKEND_ENABLED)' in (java_root/'ProDemoApplication.java').read_text()
main=(java_root/'ui/shell/MainShellActivity.java').read_text()
create=main[main.index('public void onCreate(Bundle saved)'):main.index('private String savedLanguage')]; assert create.index('DemoBoundary.requireIsolated')<create.index('openDemo();')
entry=main[main.index('private void openDemo()'):];assert entry.index('DemoBoundary.requireIsolated')<entry.index('database=new VoterDatabaseHelper')
assert 'role = ProWorkspace.Role.OPERATOR;' in main
login = ET.parse(ROOT/'app/src/main/res/layout/activity_login.xml').getroot()
fields = {n.get(a+'id','').split('/')[-1]: n for n in login.iter() if n.get(a+'id')}
entryui=read('app/src/main/java/com/boothmitra/pro/ui/entry/LoginScreenUi.java')
assert 'showLoginPreview();' in main and 'setContentView(R.layout.activity_login)' in entryui
assert 'login_demo).setOnClickListener(v->demo.run())' in entryui and 'this::chooseDemoRole' in main
assert fields['login_status'].get(a+'text')=='@string/login_status_text'
assert 'DEMO ONLY' in read('app/src/main/res/values/login_strings.xml')
assert 'DEMO ONLY' in read('app/src/main/res/values-en/login_strings.xml')
for name in ('login_id', 'login_password', 'login_submit', 'login_qr'):
    assert fields[name].get(a+'enabled') == 'false', name
    assert not re.search(r'R\.id\.'+re.escape(name)+r'\b',main), name
for name in ('login_id','login_password'):
    assert fields[name].get(a+'saveEnabled') == 'false'
    assert fields[name].get(a+'importantForAutofill') == 'no'
assert 'login_fingerprint' not in fields
assert fields['login_fingerprint_note'].get(a+'text')=='@string/login_biometric_note'
assert fields['login_demo'].get(a+'text')=='@string/login_demo_text'
assert 'डेमो शुरू करें' in read('app/src/main/res/values/login_strings.xml')
assert 'showFirstSplash();' in main and 'showLanguageChooser();' in main
assert 'EntryLanguage.destination(savedLanguage())' in main
assert 'getBoolean("demo_acknowledged", false)' in main
assert 'masterPreviewAllowed && (lockedWorkspace || globalOnly || state.getBoolean' in (java_root/'ui/workspace/WorkspacePreviewActivity.java').read_text()
assert 'if(!masterPreviewAllowed && !"CANDIDATE".equals(role))' in (java_root/'ui/workspace/WorkspacePreviewActivity.java').read_text()
assert "providers.gradleProperty(key).orNull" in gradle
assert "throw new GradleException" in gradle
assert [n.get(a+'name') for n in app.findall('activity') if n.get(a+'exported')=='true']==['.MainActivity']
assert not any(n.tag in ('service','receiver','provider') and n.get(a+'exported')!='false' for n in app)
wf=read('.github/workflows/build-pro-demo.yml')
assert re.search(r'^on:\n  workflow_dispatch:\npermissions:\n  contents: read$',wf,re.M)
assert 'assembleDebug' in wf and 'assembleRelease' not in wf and 'secrets.' not in wf
assert "if-no-files-found: error" in wf
assert './gradlew testDebugUnitTest assembleDebug --no-daemon' in wf
assert 'test_demo_boundary.sh' in wf
assert 'unzip' not in wf
assert list((ROOT/'.github/workflows').glob('*.yml'))==[ROOT/'.github/workflows/build-pro-demo.yml']
assert not list((ROOT/'.github/workflows').glob('*.yaml'))
assert 'gradle-8.9-bin.zip' in read('gradle/wrapper/gradle-wrapper.properties')
assert 'distributionSha256Sum=d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab' in read('gradle/wrapper/gradle-wrapper.properties')
assert hashlib.sha256((ROOT/'gradle/wrapper/gradle-wrapper.jar').read_bytes()).hexdigest()=='498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17'
assert hashlib.sha256((ROOT/'gradlew').read_bytes()).hexdigest()=='9cbbb4d68ff7fb5211c4d58f598ac9d8664c05fdcd1e5f59b7f2c3ac1ee00af0'
assert hashlib.sha256((ROOT/'gradlew.bat').read_bytes()).hexdigest()=='0f3ed8f03b50934cb8c48b15a470d5c20a30a5385825e48b55bcc8ea3d8f8e18'
assert (ROOT/'gradlew').is_file() and os.access(ROOT/'gradlew',os.X_OK)
for rule in ('com.google.mlkit.','com.google.zxing.','org.osmdroid.'): assert rule in read('app/proguard-rules.pro')
for path in ROOT.rglob('*'):
    if not path.is_file() or any(x in path.parts for x in ('build','.gradle','.git','__pycache__','node_modules')): continue
    assert not re.search(r'\.(?:jks|keystore|p12|pfx|pem|key|pk8|db(?:-[^/]*)?|sqlite(?:3)?(?:-[^/]*)?|apk|aab|xlsx|csv|pdf)$',path.name,re.I),path.relative_to(ROOT)
print("PASS: app identity and both demo flags; debug-only signing; manifest boundaries; manual read-only CI; keep rules and source file hygiene")
