# Offline encrypted public-centre snapshot (demo only)

Files under app/src/main and app/src/test preserve v1.5 sources and are additive.
No DB migration, restore, sync, cloud upload or voter data reads are performed.

- Role gate uses existing demo role + scope, and permits only the exact two
  builtin fixture centre keys. Names/landmarks/photos/URIs/coordinates,
  operator identity and raw/legacy queue are excluded.
- Use an explicit SAF ACTION_CREATE_DOCUMENT (application/json), suggested name
  Pro-public-fixture-backup.encrypted.json; never overwrite a chosen existing
  legacy backup automatically. Ask for and confirm a strong passphrase at export.
- Use PublicFacilitySnapshot.create(role, selectedCentres, latestFacilityRows,
  createdAtMilliseconds). Query only facility_type, condition, ramp, water,
  signage and updated_at from the authorized synthetic centre's latest survey;
  convert its two enumerated strings using FacilitySurvey.CATEGORY/CONDITION.
  Reject unknown values. Supply no row for a centre with no facility survey.
  Do not query any personal table, legacy queue, photo, free-form text, etc.
- On a background thread only call EncryptedSnapshotWriter.write(
  getContentResolver(), pickerResultUri, snapshot, passphraseChars). Always wipe
  passphrase array with Arrays.fill in finally. Report success only after the
  stream closes; error/cancellation must not delete existing records.
- Platform PBKDF2WithHmacSHA256 (600000 iterations; salt 16 bytes) and AES-256-GCM
  (nonce 12 bytes, tag 16 bytes), fixed authenticated format metadata and hex
  representation. Independent random salt/nonce every time; no plaintext file,
  network or password storage. Use a strong unique long passphrase. A missing
  KDF/provider fails closed (platform availability may vary on Android 24/25;
  test on actual devices before release). Verification only authenticates the
  envelope, never restores anything. No restore functionality yet.
- Scope is intentionally a **synthetic-demo public snapshot**, not a full SQLite
  / voter archive or legacy sync_queue backup. Existing data is untouched.
- JUnit unit tests are included; standalone JDK test below exercised encryption,
  decrypt verification, tamper rejection, role/scope and duplication; Android SAF
  picker/device integration is not tested by these JVM checks.
