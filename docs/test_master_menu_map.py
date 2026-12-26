from pathlib import Path
import re
r=Path(__file__).resolve().parents[1];j=r/'app/src/main/java/com/boothmitra/pro'
m=(j/'ui/shell/MainShellActivity.java').read_text()+'\n'+(j/'ui/master/MasterDashboardCards.java').read_text();w=(j/'ui/workspace/WorkspacePreviewActivity.java').read_text()
c=(j/'ui/master/MasterCandidatePreviewActivity.java').read_text();d=(j/'ui/master/MasterDiagnosticsPreviewActivity.java').read_text()
boxes=re.findall(r'masterBox\([^\n]*?"([1-6])  ',m)
assert boxes==list('123456')
tools=re.findall(r'masterDataTools\.put\("([^"]+)"',m)
assert len(tools)==len(set(tools))==16,tools
s=m[m.index('private void showMasterSettings()'):m.index('private void showMasterCardMenu')]
for duplicate in ('Global demo feature permissions','Phone Screen Lock status','App version','catalogue refresh','provisionC'):
 assert duplicate not in s,duplicate
assert '"master_global_only",true' in s and 'if(globalOnly)' in w
assert 'Master catalogue refresh — demo revision' not in w
assert 'नया काल्पनिक Workspace C' not in w
assert '"CANDIDATE".equals(role)){lockedWorkspace=true;workspace="A";}' in w
assert 'GLOBAL_ROLE_DEFAULTS' in c and 'OFFLINE_GUIDE' in c
assert 'Open existing Printer Test' in d
assert 'masterDataTools.put("Bluetooth' not in m
assert 'role==ProWorkspace.Role.MASTER_ADMIN' in m
print('PASS: six canonical boxes, 16 distinct neutral data tools, candidate settings isolated and duplicate global/diagnostic actions removed')
