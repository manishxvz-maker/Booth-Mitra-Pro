# v1.7.3 — phone feedback UI fix (source only)
- Input: v1.7.2 build 51912924458; user screenshots show grouped dashboard.
- Print tab uses a short visible label, wrap-content sizing, 13sp type and
  explicit padding/minimum-width resets. Accessibility description remains
  Print / Presets; full preset list unchanged. Horizontal scroll retained.
- Admin / Workspace is a dedicated sixth group. Permission configuration
  and Candidate Workspace/Design have exactly one placement, in Admin.
  Original role and access checks remain in the demo.
- Home status is compact: prominently labeled DEMO, authorized local
  catalogue count from SQLite, offline and disconnected-printer badges.
  Count refreshes after a successful permitted CSV import or role change.
  The real/live mode does not exist in this build; importing a local
  catalogue file never implies production access. Actual loaded coordinates
  are retained and displayed. Missing public-centre pin is a compact
  "लोकेशन: —" badge with full accessible description; no-centre badge is
  hidden. No DB/queue schema or migration change, no private records.
- Source versionCode 11 / 1.7.3-source-test. No release key or new APK build.
  Static grouping tests, XML and Java syntax pass; Android rendering and
  phone accessibility still require the next Debug build and device check.
