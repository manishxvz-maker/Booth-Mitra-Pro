# Booth Mitra Pro v1.7.2 full release-prep review
Input: exact private v1.7.1 ReleasePrep source archive SHA-256
f01896befff56e8e1bedfa063751368b173d22ab97b89473cc1b9f111e5554e0.
All 114 input archive entries were compared byte-for-byte to the saved
baseline before applying this patch. Isolated app only, com.boothmitra.pro.
No changes to old Booth Mitra or Sip-Up. No real voter records, no signing
key, no deployment, no purchase, no live communications.

## Section status
- **Release/Demo — Pass (source)**: Gradle namespace/app ID match versionCode
  10 and versionName 1.7.2-source-test. Both build types explicitly mark
  DEMO_ONLY=true and LIVE_BACKEND_ENABLED=false; no production mode.
  Debug uses the Android standard signer; release is explicitly unsigned.
  Manifest declares Internet/network-state and paired-Bluetooth permissions,
  launcher only exported, cleartext disabled, Android backup disabled.
  Barcode scanner is delegated; no direct camera or location permission.
  Manual-only CI with read-only contents, three-day artifact retention,
  no secrets and no release signing. Source ZIP contains a workflow for an
  extracted project; the private repository uses a separate checksum-pinned
  root manual workflow. No automatic CI.
- **Database — Pass (synthetic), Pending (real)**: see AUDIT_DB.md. No
  real database copy supplied; public catalogue database and neutral survey
  database are isolated, additive migrations. Three synthetic file-copy
  v3 migrations preserve 54/54 old records and all old projected values;
  existing opaque queues untouched. Improved shape/index/triplet checks.
  Same-signer Android upgrade and authorized redacted DB validation pending.
- **UI/wiring — See AUDIT_UI.md**: physical phone, real Bluetooth printer,
  image picker, QR/OMR scan, printed output and Android accessibility await
  device smoke testing. Neutral demo only, no individual political profiles.
- **Backend/Web — Pass (local reference), Pending (live)**: see
  AUDIT_BACKEND_WEB.md. Header Auth template inactive, no real tokens, no
  deployed Supabase instance. Exact centre grants and bounded read fixed.
  Static responsive layout and simulated DOM pass, browser/device pending.
- **Hygiene — Pass (source)**: .gitignore excludes local databases and
  raw exports, backups, builds, APKs, private credentials and keys; tested
  against representative ignored/retained paths. Source archive contains
  no private key, raw voter data, test databases or APK; fixture examples
  created temporarily. Credential-pattern scan is a limited check, not an
  audit of all Git history. ProGuard keeps ML Kit/ZXing/osmdroid; release
  minification/signed release build not exercised. Permanent signer
  deferred until explicit final approval.

## Next build gate
Run verify_release_boundaries.py, queue migration and all existing local
checks first, then only one manual GitHub Actions JDK 17 / Gradle 8.9
testDebugUnitTest assembleDebug workflow on the exact new source archive.
The prior v1.7.1 build is not evidence for this updated version. Inspect
run SHA, result, APK manifest, CRC and signature before distributing.
Debug signing may differ by runner; do not uninstall/clear an existing
app to prove upgrade. Real authorised anonymized copy and device tests
are separate acceptance gates; live backend and signed release are pending.
