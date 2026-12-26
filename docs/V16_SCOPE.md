# v1.6-test: reliability controls for public-centre fixtures
Base v1.5 package com.boothmitra.pro, versionCode 7. Theme and print presets
unchanged. No full political operations or per-person profiling/attendance.

- DB_VERSION stays 4; v3→v4 remains additive. Writable onOpen adds only
  new v16-owned QA identity/attempt and facility revision-history tables and
  UPDATE/DELETE-blocking triggers. Existing catalogue, QA, facility tables,
  queue, and legacy sync_queue remain untouched. Local SQLite constraints
  are not immutable against the database owner/root. New facility edits
  append against observed row revision, reject stale writes without queuing
  or replacing the former row, and log expected/observed/new/reason.
- New review-sheet QR encodes an opaque v4 UUID for generic document QA.
  A repeat ID (same/different marks) is blocked in one DB transaction
  and logged with old/proposed marks and fixture role/nickname. Previous
  v1 static QR remains usable; only identical decoded image fingerprint
  can be detected, not all recaptures or earlier untracked reviews.
  No voter number, attendance or election marking. Duplicate guard local
  only, not deployed multi-device sync.
- Local demo feature switches limited by fixed role ceilings; Master may
  disable/restore the permitted fixture features of Admin/Operator/Candidate.
  This is not real authentication. Backend aggregate reference has server-side
  configurable role registry, capability allowlist and explicit centre grants,
  revocation/replay tests and capability endpoint. No server/API configured.
- Encrypted JSON snapshot from chosen Android SAF output, two synthetic
  centre IDs and authorized latest typed public facility check rows ONLY.
  AES-256-GCM PBKDF2 SHA-256 600k with random salt/nonce and user passphrase.
  No old SQLite/raw sync_queue, free text, contact, photo or location.
  No restore or migration from archive; does not claim full-data backup.
- Offline sync badge, printer connection/permission/failure/submission states
  and quick public-centre helper (lookup/neutral PDF/share, not vote lists).
  Authenticated sync remains offline and no real X-Booth-Secret configured.
- Web local demonstration: stale-data warning, separate local fixture snapshot
  timestamp/age, pause/disconnect simulation, last accepted totals retained.
  No server or real feed; browser layout/physical share and print not tested.
- Main/test APK has a different ephemeral signer until a stable separate
  Pro signing key is configured. Do not uninstall to force upgrade. Real
  Android same-signer migration, SAF backup, image/photo, print and scan
  still need device validation. No paid hosting, production data or account
  changes from this work.
