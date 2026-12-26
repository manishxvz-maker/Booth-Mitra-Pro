from pathlib import Path
import re
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1]
java=r/'app/src/main/java/com/boothmitra/pro'
s=(java/'ui/entry/QrLoginUiPreviewActivity.java').read_text()
main=(java/'ui/shell/MainShellActivity.java').read_text()
rules=(java/'QrEntryPreviewRules.java').read_text()
assert 'DemoBoundary.requireIsolated' in s
assert 'QrEntryPreviewRules.issuerPreview(role)' in s and 'QrEntryPreviewRules.profilePreview(role)' in s
assert 'sampleFilled||!QrEntryPreviewRules.sampleValid' in s
assert 'handler.postDelayed(finishSplash,1200L)' in s and 'handler.removeCallbacks(finishSplash)' in s
assert 'f.setEnabled(false)' in s and 'f.setSaveEnabled(false)' in s
for token in ('GmsBarcodeScanning','CameraManager','BiometricPrompt','HttpURLConnection','getSharedPreferences("pro_v17'):
    assert token not in s, token
assert '"MASTER_ADMIN".equals(role)' not in rules.split('public static boolean issuerPreview',1)[0]
assert 'request==QR_ENTRY_PREVIEW' in main
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(r/'app/src/main/AndroidManifest.xml').getroot()
assert any(v.get(a+'name')=='.ui.entry.QrLoginUiPreviewActivity' and v.get(a+'exported')=='false' for v in manifest.findall('application/activity'))
assert not any(v.get(a+'name') in ('android.permission.CAMERA','android.permission.USE_BIOMETRIC') for v in manifest.findall('uses-permission'))
print('PASS: isolated QR preview, sample profile only, role checks, no camera/biometric/new live credential use')
