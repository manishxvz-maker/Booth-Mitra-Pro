# Booth Mitra Pro — isolated Android starter

Separate application ID `com.boothmitra.pro`. Java, Android SDK 35, AGP 8.7.2, Gradle 8.9, JDK 17. A small fictional parliamentary/assembly/part catalogue shows one authorized demo segment and rejects the other; repeated part numbers have distinct full paths.

The original `Booth-Mitra-Pro-Final-Complete.zip` is preserved in the repository as reference. Its proposed modules are not represented as verified: QR trusts local payloads, external keys would be embedded into the APK, and live data scoping needs review. This starter has no Internet permission, credentials or real voter records. No production endpoint, sync, or real QR is enabled. No old Booth Mitra or Sip-Up code is modified.

Build locally: `gradle testDebugUnitTest assembleDebug`. GitHub Actions workflow is manual only and should be run after checking free capacity. Android toolchain and phone verification are still required.

The first review batch adds a fictional aggregate round summary and user-selected A4 PDF export. See `docs/PRO_MODULE_AUDIT.md` for source audit findings and verification limits.
