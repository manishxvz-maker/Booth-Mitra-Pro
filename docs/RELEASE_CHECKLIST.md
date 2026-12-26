# Booth Mitra Pro — release readiness checklist (v1.7.6 source)
Scope: isolated com.boothmitra.pro, versionCode 14 / 1.7.6-source-test,
manishxvz-maker/Booth-Mitra-Pro only; the current remote is Public and writes are paused until owner approval. Old Booth Mitra / Sip-Up
untouched. No permanent signing key until all testing and explicit release
approval. This is a checklist, not proof of a signed or uploaded release.

## Source/CI
- [x] Existing VoterDatabaseHelper retained verbatim; additive separate neutral survey store.
- [x] Gradle BuildConfig explicitly defines DEMO_ONLY=true and LIVE_BACKEND_ENABLED=false for both variants. Debug uses the standard ephemeral debug signer; release has no signingConfig. Manifest allows only Internet/network state and paired Bluetooth; only the launcher is exported; cleartext traffic and OS backup disabled.
- [x] No production credentials, real-data path, release build or automatic CI enabled by this snapshot.
- [x] Wrapper JAR and Gradle 8.9 distribution checksum pinned; workflow compiles unpacked source directly.
- [x] Process-wide fail-closed demo boundary and explicit demo entry; default Operator. Real account authentication remains unimplemented.
- [x] Queue mapping + synthetic SQLite rollback tests included.
- [x] .gitignore excludes keystores, secret/config files, build artifacts,
      local raw DB/backup/export files. Gitignore does not protect already-tracked
      credentials; manually verify staged files and zip contents before committing.
- [ ] Verify selected private repo/account and source SHA256. Upload only
      verified source snapshot, no SQL data files, apk, credentials or real data.
- [ ] Run one manual GitHub Actions Debug workflow (JDK 17, Gradle 8.9),
      with migration preflight then `./gradlew testDebugUnitTest assembleDebug --no-daemon`.
- [ ] Inspect exact run conclusion, job logs, APK artifact digest, application ID,
      version, debug signature, and file CRC. Report actual build failures.
- [ ] Never trigger release signing, publishing, billing or automatic CI.
- [ ] Keep current installed app and old DB intact; never uninstall/reset it.

## Device and privacy
- [ ] Test in an isolated disposable emulator/device with entirely fictional data.
- [ ] For upgrade testing, first verify old and new APK application IDs, version
      and signing certificate; different ephemeral Debug cert prevents in-place
      upgrade. Do not force installation or overwrite the user's real data.
- [ ] Use SQLite sample copies and verified backups; check before/after row
      counts, integrity, foreign keys, pending queue, rollback and old values.
- [ ] Check offline neutral form revision, aggregate queue/audit, design inheritance,
      public-centre map/photo, QR/OMR review, A4 PDF, 58/80 print and failures.
- [ ] Verify role scope, account isolation, QR invite quota/revoke, and template
      propagation only against an isolated neutral server. No personal electoral
      profiles, individual voter tracking or targeted contact/print lists.
- [ ] Confirm real backend auth, live sync security, isolated backup/restore,
      server-side proxy and public aggregate dashboard before claiming online ready.

## Release signing — deferred
- [ ] Only after Aryan's explicit approval and full device/offline/online test:
      choose separate secured keystore/environment for Pro, never MAIN's signer.
- [ ] Keep private key and password outside source, GitHub tracked files and ZIP.
      Provide secrets through secure environment/keystore workflow; verify
      secret references without exposing values. Independent secure backup/recovery.
- [ ] Verify signer fingerprint and release APK package/version; retain approved
      checksum and source commit, test same-signer upgrade and data preservation.
- [ ] Independently test release shrinker/ProGuard and signoff. No release until ready.

## Synthetic sample evidence
- [x] Three physical fictional v3 database copies (legacy, entity, record)
      each 18→18 original rows across nine tables, including two queue rows.
- [x] Original-file SHA256 and projected old-row value hashes unchanged.
- [x] Integrity check OK and foreign-key violations zero. Repeated migration
      identical; injected partial-DDL failure rolls back schema, rows and v3.
- [ ] Android execution against a same-signer disposable fixture still required.
      Python SQLite testing mirrors actual Java DDL, not Android instrumentation.
