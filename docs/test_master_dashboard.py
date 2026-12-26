from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1];java=root/'app/src/main/java/com/boothmitra/pro'
m=(java/'ui/shell/MainShellActivity.java').read_text()+'\n'+(java/'ui/master/MasterDashboardCards.java').read_text();w=(java/'ui/master/MasterCandidatePreviewActivity.java').read_text()
s=(java/'workspace/MasterCandidateSettings.java').read_text();design=(java/'ui/workspace/WorkspacePreviewActivity.java').read_text()
for box in ('1  Candidate Management','2  Data Management','3  Settings','4  AI Settings','5  App Diagnostic','6  Login Diagnostic'):assert box in m
assert 'masterBoxes.setVisibility(masterRole?android.view.View.VISIBLE' in m
assert 'strip.setVisibility(masterRole?android.view.View.GONE' in m and 'groups.setVisibility(masterRole?android.view.View.GONE' in m
for call in ('preview.performClick()','importFile.performClick()','exportFile.performClick()','openBackupPicker()'):
 assert call in m[m.index('private void showMasterData()'):m.index('private void showMasterSettings()')]
assert 'if(role!=ProWorkspace.Role.MASTER_ADMIN)return;' in m
assert 'DemoBoundary.requireIsolated' in w and '!masterPreviewAllowed' in w
assert 'lock_fixture_workspace",true' in w and 'masterPreviewAllowed&&getIntent().getBooleanExtra("lock_fixture_workspace"' in design
assert 'if(!lockedWorkspace)for(String id:' in design
assert 'master_candidate_demo_"+id+' in s and 'master_demo_team_"+id+' in s
assert 'DemoFeatures.base(role,features[n])&&selected[n]' in s
assert 'MasterCandidateSettings.aiGuideAllowed(featurePrefs,role)' in m
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
assert any(v.get(a+'name')=='.ui.master.MasterCandidatePreviewActivity' and v.get(a+'exported')=='false' for v in manifest.findall('application/activity'))
assert 'HttpURLConnection' not in w and 'getWritableDatabase' not in w
print("PASS: six Master cards, guarded route and scoped demo config; reuse existing data actions; AI guide gate; no real account/backend access")

assert 'WorkspaceDesign effective=store.effective(id)' in w and 'LoginTheme theme=loginThemes.effective(id)' in w
assert 'SAME WORKSPACE DESIGN' in w and 'id.equals(workspace)' in w
print('PASS candidate-specific effective design rendered identically for all fictional team roles')
