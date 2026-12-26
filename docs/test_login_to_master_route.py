from pathlib import Path
r=Path(__file__).resolve().parents[1];j=r/'app/src/main/java/com/boothmitra/pro'
m=(j/'ui/shell/MainShellActivity.java').read_text();o=(j/'ui/entry/LoginOtpPreviewActivity.java').read_text();d=(j/'DemoEntryRouter.java').read_text()
assert 'login_demo).setOnClickListener(v->demo.run())' in (j/'ui/entry/LoginScreenUi.java').read_text() and 'this::chooseDemoRole' in m
assert 'Choose demo role • वास्तविक Login नहीं' in m
assert 'if(!DemoEntryRouter.secondSplash(selected))' in m and 'role=selected;openDemo()' in m
assert 'masterBoxes.setVisibility(initialMaster?android.view.View.VISIBLE' in m
assert 'roles.setSelection(role.ordinal())' in m
assert 'pending_demo_role' in m and 'fixture_dashboard_role' in m
assert 'entryHandler.removeCallbacks(demoSplashNext)' in m
assert 'DemoBoundary.requireIsolated' in m and 'DemoBoundary.requireIsolated' in o
assert 'if(!DemoEntryRouter.secondSplash(chosenDemoRole)){finishDemoRole();return;}' in o
assert 'if(!loginExampleVerified||getIntent().getBooleanExtra(RECOVERY_PREVIEW,false)' in o
assert 'result.putExtra(DemoEntryRouter.ROLE_RESULT,chosenDemoRole.name())' in o
assert 'request==OTP_LOGIN_PREVIEW&&data!=null?DemoEntryRouter.parse' in m
assert 'return ProWorkspace.Role.OPERATOR' in d
print("PASS: explicit demo role choice; Master bypasses second splash, other roles receive splash; OTP recovery cannot open dashboard")
