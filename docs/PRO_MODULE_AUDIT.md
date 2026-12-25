# Source-only module audit — 25 December 2026

Input `Booth-Mitra-Pro-Final-Complete.zip` (32 files; SHA-256 266c9ff4d905e51bc31c8c0502dc807a508017dc3207bcf4a6fc78375098557a). Original retained unchanged. The separate starter is not the original prototype APK or production system.

| Module / source | Finding and next gate |
|---|---|
| Gradle, manifest, resources, workflow, README | Original automatic push builds and embeds credentials using BuildConfig; starter is manual-only, no network permission, no production keys. XML parses. |
| MainActivity, ConstituencyHierarchy | Prototype presents menus but no enforced catalog scope; compact path drops state/LS. Starter uses fictional repeated Part 1 in two segments, denies extra segment. |
| VoterSearchActivity, VoterDatabaseHelper, FamilyMappingHelper | Hardcoded sample records, bare EPIC replace and booth-house grouping can collide. No real data import or search from this prototype. |
| VoterAttendanceStore, VoterSurveyStore, SurveyActivity | Per-person voting, preference and contact state, plaintext local storage and unsafely scoped sync. These are not activated; do not import real individual preferences or tracking. |
| MasterQrAccess, OperatorQrDeviceKey, QrActivationActivity | Prefix validation is not authentication; builder path differs from expected prefix; expiry/device proof and signed authorization absent. No active QR login or privileges until secure design and tests. |
| ThermalSlipPrinter, PrinterActivity | Original catch clause mixes SecurityException with RuntimeException (subclass), likely compilation failure; Hindi raw UTF-8 often not rendered by ESC/POS; test button only updates UI, HTML is not a verified PDF. Added separate local A4 PDF with fictional aggregate results. Bluetooth printing not implemented or tested. |
| CountingDayActivity, WarRoomReportHelper | Repeated rounds can double-count and invalid input can crash, no persistence. New fictional aggregate report uses a unique round ID, rejects invalid counts, and requires explicit correction. No live official results. |
| BackupReportHelper | Exports individual data, weak JSON construction and filenames; not activated. |
| BoothAiActivity, GeminiVoiceClient | Text interface/direct key in client, no verified voice/backend; no real data sent. Keep AI offline/unconfigured until explicit secure backend setup. |
| SyncWebhookClient, ProNotificationHelper, Supabase SQL | Unauthenticated webhook can send sensitive state; notification permission/runtime unverified; schema enables RLS but lacks scoped policies, bare IDs. No provisioning, deployment, notification or remote writes. |

## Verified locally (no CI minutes)
Using Java 21 compiler module with source and target 17, compiled the two pure model classes and ran 13 assertions: four scoped catalogue checks and nine aggregate count checks. JUnit tests are supplied for the later Android pipeline. Android SDK and Gradle are not installed here; no Android compile or real PDF/phone/printer smoke test yet. PDF export requires the user to choose a file with Android's document picker; test cancel and saved two-round totals separately.
