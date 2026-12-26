# v1.7 source-only integration
Base: checksum-verified fixed v1.6 source; existing app ID, theme default,
SQLite v4 helper, sync queue and data migration retained verbatim.
User requested no permanent signing key before full testing. No signing
configuration added, no Actions run, no live deployment.

## Android fixture
MainActivity -> Candidate Workspace / Design -> A/B demo workspace; Master
can create C (latest simulated master revision and empty workspace history).
Master may advance master catalogue revision (revision marker only; no actual
catalogue refresh/import). Master sets global default and separately assigned
workspace default, Candidate edits a workspace override. Default publishing
does not silently erase an override; Master explicit reset uses latest assigned
default and retains prior design versions. Local preferences retained across
restart; distinct A/B/C keys. App header, neutral PDF save and manual share
preview use selected templates. Existing main dashboard, original print
presets and existing public catalogue are unchanged; live brand propagation
through all screens / actual backend is not connected.

Survey module: workspace-keyed, separate SQLite, immutable fixed neutral
public-facility form revisions, optional/required checkbox/multiple choice,
consent, no identifiable respondents or private coordinates, aggregated
revision history. No caste/support/contact voter profiling or targeting. No
GPS at respondent locations; existing public centre maps remain in v1.6.
Form builder selects trusted predefined questions and choices, not free text.
UI role selector and intent flags explicitly a fixture, not verified identity
or delegation; real auth and server integrations remain unconfigured.

## Backend and verification
New workspace reference is standalone and separate from the existing aggregate
reference. It is not a deployed service or a migration of the app DB.
See the backend workspace-reference README and tests.
No live per-Candidate full backup/restore, OAuth, Gemini, or Android sync.
No blanket authorization to modify other tenants or legacy SQLite/sync_queue.
Test suite uses fictional workspaces only. No real Android compilation or
phone instrumentation, Bluetooth, live web or actual in-place upgrade this stage.
