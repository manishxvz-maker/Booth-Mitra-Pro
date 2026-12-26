from pathlib import Path
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1]
a='{http://schemas.android.com/apk/res/android}'
res=r/'app/src/main/res'
otp=ET.parse(res/'layout/activity_otp_preview.xml').getroot()
def node(i):return next(n for n in otp.iter() if n.get(a+'id')=='@+id/'+i)
assert node('otp_code').get(a+'enabled')=='false' and node('otp_code').get(a+'saveEnabled')=='false'
assert node('otp_resend').get(a+'enabled')=='false'
assert node('otp_code').get(a+'maxLength')=='6'
java=r/'app/src/main/java/com/boothmitra/pro'
s=(java/'ui/entry/LoginOtpPreviewActivity.java').read_text()
assert 'DemoBoundary.requireIsolated' in s and '"000000".contentEquals' in s
assert 'openDemo(' not in s
assert 'showingSecondSplash&&loginExampleVerified&&!getIntent().getBooleanExtra(RECOVERY_PREVIEW,false)' in s
assert 'if(!recovery&&loginExampleVerified)new android.app.AlertDialog.Builder' in s
assert 'chosenDemoRole=DemoEntryRouter.choice(n);showSecondSplash()' in s
assert '!DemoEntryRouter.secondSplash(chosenDemoRole)' in s
assert node('otp_continue_demo').get(a+'visibility')=='gone'
assert 'loginExampleVerified=!recovery&&example' in s
assert 'R.layout.activity_second_splash' in s
assert 'startActivity(' not in s and 'getSharedPreferences' in s # locale only
manifest=ET.parse(r/'app/src/main/AndroidManifest.xml').getroot()
assert any(v.get(a+'name')=='.ui.entry.LoginOtpPreviewActivity' and v.get(a+'exported')=='false' for v in manifest.findall('application/activity'))
for folder in ('values','values-en'):
 strings={n.get('name'):n.text for n in ET.parse(res/folder/'login_strings.xml').getroot()}
 assert 'login_error_credentials' in strings and 'login_otp_verified' in strings
error=(java/'ui/entry/LoginErrorPreview.java').read_text()
assert 'CREDENTIALS_OR_ACCOUNT' in error and 'login_form_error' in error
print('PASS: OTP preview cannot authenticate or send OTP; explicit demo splash and inline error translations')
assert node('otp_reset_panel').get(a+'visibility')=='gone'
for ident in ('reset_new_password','reset_confirm_password'):
 assert node(ident).get(a+'enabled')=='false' and node(ident).get(a+'saveEnabled')=='false'
 assert node(ident).get(a+'importantForAutofill')=='no'
assert 'verified=recovery&&example' in s and 'reset.setVisibility(verified?View.VISIBLE:View.GONE)' in s
assert s.count('if(!verified)return;')==2
assert 'samplePasswords&&"DEMOONLY!".contentEquals' in s
assert 'RECOVERY_PREVIEW,true' in (java/'ui/shell/MainShellActivity.java').read_text()
print('PASS: reset panel hidden until fictional OTP, no password input/storage or real reset')
