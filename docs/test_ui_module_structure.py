from pathlib import Path
from xml.etree import ElementTree as ET
import re
r=Path(__file__).resolve().parents[1];root=r/'app/src/main/java';base=root/'com/boothmitra/pro'
java=list(base.rglob('*.java'))
classes={}
for p in java:
 s=p.read_text();pkg=re.search(r'^package\s+([\w.]+);',s,re.M)
 assert pkg,p
 assert p.relative_to(root).as_posix().rsplit('/',1)[0]==pkg.group(1).replace('.','/'),p
 classes[pkg.group(1)+'.'+p.stem]=p
 if re.search(r'\bclass\s+\w+\s+extends\s+Activity\b',s):
  assert '/ui/' in p.as_posix(),p
launcher=(base/'MainActivity.java').read_text()
assert 'extends com.boothmitra.pro.ui.shell.MainShellActivity' in launcher and len(launcher)<400
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(r/'app/src/main/AndroidManifest.xml').getroot()
for act in manifest.findall('application/activity'):
 name=act.get(a+'name');fqcn='com.boothmitra.pro'+name if name.startswith('.') else name
 assert fqcn in classes,fqcn
 assert (act.get(a+'exported')=='true')==(name=='.MainActivity'),name
assert 'ui.master.MasterDashboardCards' in (base/'ui/shell/MainShellActivity.java').read_text()
assert 'ui.common.CardMenuUi' in (base/'ui/shell/MainShellActivity.java').read_text()
assert 'ui.entry.LoginScreenUi' in (base/'ui/shell/MainShellActivity.java').read_text()
assert 'final class NeutralSurveyStore' in (base/'survey/NeutralSurveyStore.java').read_text()
assert 'private final NeutralSurveyStore store;' in (base/'survey/NeutralSurveyUiAccess.java').read_text()
for folder in ('entry','master','candidate','admin','operator','workspace','shared','common','shell'):
 assert (base/'ui'/folder).is_dir()
print('PASS: UI module/file packages, stable launcher, all manifest activity targets, internal exports, shared cards, domain store boundary')

# Guard compile regressions seen on the first organized-source Android CI run.
shell=(base/'ui/shell/MainShellActivity.java').read_text()
assert len(re.findall(r'void\s+onDestroy\s*\(',shell)) == 1
assert 'entryHandler.removeCallbacks(splashNext)' in shell and 'entryHandler.removeCallbacks(demoSplashNext)' in shell
assert 'if(database!=null)database.close()' in shell
assert 'import com.boothmitra.pro.map.*;' not in (base/'ui/shared/map/FieldSurveyMapActivity.java').read_text()
assert 'setTextAllCaps(' not in (base/'ui/entry/QrLoginUiPreviewActivity.java').read_text()
print('PASS: merged lifecycle cleanup, moved map package and Android Button API')

# Map presentation must not bypass existing access checks; live location stays local and foreground.
w=(base/'ui/workspace/WorkspacePreviewActivity.java').read_text()
m=(base/'ui/shared/map/FieldSurveyMapActivity.java').read_text()
assert 'Function Names / Map Theme' in w and 'MapPresentation.canEdit(role,target)' in w
assert 'mapPresentation.save(role,target' in w and 'globalOnly||!store.exists(target)' in w
assert 'com.boothmitra.pro.workspace.MapPresentation.assignedWorkspace(role.name())' in shell
assert 'refreshMapLabels();' in shell and 'if(demoAcknowledged)refreshMapLabels()' in shell
assert 'if(centre==null){finish();return;}' in m
assert 'if(!ProWorkspace.canPreviewImport(role)||!ProWorkspace.allowedDemo(role,selected))return;' in m
assert 'requestPermissions(new String[]' in m and 'if(!visible||map==null||watching)return' in m
assert 'if(visible&&watching)displayPosition(location)' in m
assert 'visible=false;stopGps();' in m and 'manager.removeUpdates(listener)' in m
assert 'lastPosition=null' in m and 'map.getOverlays().remove(ownPosition)' in m
assert 'Location.distanceBetween' in m and 'straight-line to centre' in m
assert 'ACCESS_BACKGROUND_LOCATION' not in (r/'app/src/main/AndroidManifest.xml').read_text()
display=m[m.index('private void displayPosition'):m.index('private void stopGps')]
assert not any(k in display for k in ('db.','SharedPreferences','sync_queue','savePin','HttpURLConnection'))
assert 'fresh(lastPosition)' in m and 'GPS signal is stale' in m
print('PASS: scoped Map settings, explicit public scope, foreground-only GPS, stale-state and cleanup guards')
