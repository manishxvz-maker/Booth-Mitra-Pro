# Booth Mitra Pro: consolidated Android UI source
All native presentation classes live under `app/src/main/java/com/boothmitra/pro/ui/`. The single exported launcher `com.boothmitra.pro.MainActivity` retains its original component name and delegates to `ui.shell.MainShellActivity`. Manifest registrations for the relocated internal screens remain exported=false.

| Folder | Current purpose |
|---|---|
| ui/entry | Login view binder, identity method selection, color application, inline errors, QR and OTP / forgot-password previews |
| ui/master | Master six-card dashboard, Candidate management and diagnostics |
| ui/candidate | Candidate delegated team management; reserved for the wider Candidate dashboard |
| ui/admin | Reserved for the Admin dashboard; existing shared role tab view currently retained |
| ui/operator | Reserved for Operator dashboards; existing shared role tab view currently retained |
| ui/workspace | Candidate/neutral default branding, design previews |
| ui/common | Reusable header banner, icon card menu and shared dashboard tabs |
| ui/shared/map, scan, print, reports, survey, warroom | Existing presentation screens, moved without altering their underlying data/scan/print behaviors |
| ui/shell | Entry lifecycle, activity-result coordination, guarded legacy shared dashboard actions; future role screens should be extracted here in small tested steps |

Resources remain in Android-native `app/src/main/res/layout`, `drawable`, `values` and `values-en`. Domain rules and models (workspace, data, map, survey, QR, war room) and DB schemas stay outside `ui`. The original package-private NeutralSurveyStore remains unchanged; a narrow adapter delegates only its existing UI methods. No data or secrets added.

MainActivity is now a stable 204-byte launcher. The larger remaining shell still contains legacy action coordination and is not presented as a fully decoupled architecture. New modules should not expand it: add role-specific views and use shared components/callbacks. Login and Master verified demo routes preserve splash and role behavior; the new Candidate/Admin/Operator UI structure is ready for later additions, not claimed production-complete.

Do not unpack this as an additive patch over the old folder: internal UI files were moved. Use the complete organized source or a reviewed Git move diff, preserving unrelated existing files and exact archival SQL. No database migration, backend configuration, APK build, workflow execution, signing or repository commit is performed as part of this local organization.
