"""Static wiring smoke checks, not Android rendering tests."""
from pathlib import Path
from xml.etree import ElementTree as ET
import re
ROOT=Path(__file__).resolve().parents[1]
JAVA=ROOT/'app/src/main/java/com/boothmitra/pro'
s=(JAVA/'ui/shell/MainShellActivity.java').read_text()+'\n'+(JAVA/'ui/common/DashboardBannerUi.java').read_text()+'\n'+(JAVA/'ui/common/DashboardTabsUi.java').read_text()+'\n'+(JAVA/'ui/entry/LoginScreenUi.java').read_text()
xml=ET.parse(ROOT/'app/src/main/res/layout/activity_main.xml')
ids={v.get('{http://schemas.android.com/apk/res/android}id','').split('/')[-1] for v in xml.getroot().iter()}
ids.discard('')
moves=re.findall(r'moveAction\(moduleActions,R.id.(\w+),(\d)\)',s)
assert len(moves)==len(ids)==len({key for key,group in moves})
assert {key for key,group in moves}==ids
assert dict(moves)=={'tv_sos_banner':'4','btn_sos_raise':'4','btn_qr_scan':'3','btn_live_report':'4','btn_import_local_cloud':'0','btn_field_map':'1','btn_centre_photo':'1','btn_counting_day':'4'}
for group in ('Search / Booth','Survey / Map','Print','Scan / OMR','Reports / Sync','Admin / Workspace'):
 assert group in s
assert 'title.setSingleLine(true)' in s and 'showSection(0)' in s
assert 'String[] tabLabels={"Search / Booth","Survey / Map","Print","Scan / OMR","Reports / Sync","Admin"}' in s
assert 'tabs[n].setTextSize(13)' in s and 'tabs[n].setMinWidth(0)' in s
assert 'tabs[n].setContentDescription(tabDescriptions[n])' in s and 'LayoutParams.WRAP_CONTENT' in s
assert s.count('sections[5].addView(config)')==1 and s.count('sections[5].addView(workspacePreview)')==1
assert 'sections[0].addView(config)' not in s and 'sections[0].addView(workspacePreview)' not in s
assert 'dataBadge.setText("DEMO • Local DB • "+authorized.size()' in s
assert 'DEMO ONLY • कोई वास्तविक मतदाता रिकॉर्ड नहीं' not in s
assert 'DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY, BuildConfig.LIVE_BACKEND_ENABLED)' in s
assert 'private ProWorkspace.Role role = ProWorkspace.Role.OPERATOR;' in s
assert 'roles.setSelection(role.ordinal())' in s
assert 'DemoEntryRouter.choice(n)' in s
assert 'R.id.login_demo' in s and 'वास्तविक login नहीं' in s
assert '@string/login_demo_text' in (ROOT/'app/src/main/res/layout/activity_login.xml').read_text()
assert 'डेमो शुरू करें' in (ROOT/'app/src/main/res/values/login_strings.xml').read_text()
detail=(JAVA/'ui/VoterDetailPanel.java').read_text()
assert 'locationBadge.setText(absent?"लोकेशन: —"+suffix:"लोकेशन: "+value)' in detail
assert 'locationBadge.setVisibility(allowed?View.VISIBLE:View.GONE)' in detail
assert 'detail.setText(allowed ? centre.display()' in detail
panel=ET.parse(ROOT/'app/src/main/res/layout/layout_voter_detail_panel.xml')
assert any(v.get('{http://schemas.android.com/apk/res/android}id')=='@+id/tv_centre_location_status' for v in panel.getroot().iter())
for token in ('WarRoomPreviewActivity.class','PrintPresets.LABELS','ReviewScanActivity.class','PrinterTestActivity.class','FieldSurveyMapActivity.class','SingleQrOmrPdfPrinter.create()','AggregateA4Print.open','WorkspacePreviewActivity.class','Booth Agent / document counter','Sync: OFFLINE','Printer: not connected'):
 assert token in s,token
assert 'scannedRole!=role||!isFeatureAllowed(DemoFeatures.Feature.QR)' in s
assert 'reviewPickerRole==role' in s and 'reportPickerRole!=role' in s
assert 'CREATE_TURNOUT_PDF' in s and 'Example voted total: 240' in s and 'Example pending total: 260' in s
assert 'FLAG_GRANT_READ_URI_PERMISSION' in s and 'Intent.EXTRA_STREAM,output' in s
photo=(JAVA/'data/VoterPhotoDriveHelper.java').read_text()
assert 'view.setClickable(false)' in photo and 'view.setOnClickListener(null)' in photo
assert 'content://' in photo and 'ACTION_VIEW' not in photo
assert 'report.display().split("\\n")' in s
assert 'report.split("\\n")' in (JAVA/'AggregateA4Print.java').read_text()
war=(JAVA/'ui/shared/warroom/WarRoomPreviewActivity.java').read_text()
assert 'store.updateIssueStatus(role,scope,issue.id,issue.revision,issue.updatedAt,next)' in war
assert 'currentScope!=scope' in war and 'BoothTurnoutStatus' in war and 'maskedContact()' in war
print('UI grouping smoke passed: six tabs, short Print/admin separation and compact honest status, eight XML actions, print/scan/workspace/status wiring, picker/QR guards, photo view-only')
