# Android UI/print audit

- Home uses five horizontal tabs (Search/Booth, Survey/Map, Print/Presets,
  Scan/OMR, Reports/Sync), a one-line Booth Mitra Pro header, common current
  centre and fixture role, and explicit local catalogue/CSV/SQLite demo
  labeling. Existing XML actions are moved into their tab groups, not
  duplicated. Workspace preview remains available. Quick mode chooses a
  permitted public centre, offers public information PDF and generic
  document QA only. It does not record personal turnout/campaign data.
- Existing five choices represent four neutral document categories: plain
  18/10 grid, public-centre photo, public-information postcard and fictional
  education specimen explicitly not a ballot. A4 aggregate report export
  and Android print adapter split actual newlines; no targeted reports.
  Bluetooth is an explicit test with paired-device selection, timeout and
  message distinguishing bytes submitted from confirmed paper output.
  Connection closes; start state not connected. Offline sync badge never
  claims real synchronization.
- QR scanner resolves authorized demo centres and rechecks feature/role at
  callback. Aggregate PDF and QA PDF picker callbacks recheck captured role.
  OMR is generic document QA: 200 slots, QR document ID and full-A4 corner
  checks; legacy sheet fingerprint fallback is not a reliable duplicate
  identifier across different photos of the same sheet. No individual
  attendance or voter identity. Public photo preview accepts selected
  content:// images only; click listener removed; no browser/link open.
- Local checks: Java 17 source parse; static XML/entrypoint grouping and
  wiring smoke; 8 pure JVM print preset assertions. These do not compile or
  render Android, test actual Bluetooth/printing/OCR, verify Android contact
  permissions or validate on-phone role behavior. No live backend activated,
  deployment, APK run or GitHub change performed.

- Added separate Voted/Pending **fictional aggregate totals** PDF with fixed sample counts, generation timestamp, role check at picker callback, optional explicit Android share chooser with read grant; no direct external send or individual list. Actual share/PDF output pending phone test.
