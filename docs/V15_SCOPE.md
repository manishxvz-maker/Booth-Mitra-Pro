# V1.5 reviewed development snapshot
Base is exact v1.4 snapshot. Android ID remains com.boothmitra.pro; new
versionCode 6. Theme preserved, no old application replacement.

* SQLite helper now DB v4 with additive accuracy_m and public landmark.
  The actual tested previous v3 database is booth_mitra_pro_public_centres.db,
  not the legacy private voter database. Prior catalogue, photo URI, map pin
  and document QA records remain unchanged. No existing sync_queue is
  redefined or deleted; v4 uses its own centre_sync_queue_v4 linked through
  response_id to survey_responses_v4. An explicit transaction saves survey,
  pending event and audit atomically. Never set synced based on a local save.
  Migration test is Python SQLite executing helper DDL, not Android on-device migration.
* Public facility survey: fixed building type/state Q&A, checkboxes for
  accessibility ramp, water and signage, readback and pending count. Demo roles,
  including read-only Candidate, with exact synthetic A/B scopes and synthetic
  nickname; not actual authenticated accounts. Centre photo is approved file
  picker view only, not a retrieved arbitrary remote sharing link. Public map
  pin records manual coordinates and landmark; accuracy unknown (NULL).
* Public centre share opens Android chooser; chooser launch logged, not a
  sent message. Aggregate demo report share text; no direct outreach.
* Existing QR resolves exact public centre; synthetic 200-slot OMR QA and
  real Bluetooth test path retained. New local QA history allows verify
  save/reopen. PDF save of generic review grid / aggregate counts retained.
* No personal voter attendance, caste/category, political preference,
  private/home position, family profiling or targeted contact lists.
* No configured server sessions, direct WhatsApp messages, live worker,
  live GPS, live Gemini, actual account provisioning or signed release.
  Authenticated backend/reference web source are separate demo components;
  inspect their own READMEs and tests. Do not set keys in the APK.
* Debug signer differs across GitHub runners. Do not uninstall an installed
  previous version to test migration. Stable dedicated Pro test signer and
  a disposable v3→v4 fixture are required for actual phone migration proof.

## Local components
- web/index.html is the static responsive aggregate fixture; no hosting or API
  connected. Node uses a dependency-free DOM-contract harness, not a real browser.
- backend/aggregate-reference is a loopback-only Python/SQLite reference with
  scoped server-owned role and nickname, exact grants, bearer token hash, audit
  and idempotent receipt. Read its README. It never opens the Android DB.
  Android queue is intentionally not drained: a future authenticated client may
  map only the local facility booleans to {ramp,drinking_water,signage} with stable
  event UUID and exact server centre grant, then mark only matching acknowledgements.
  Local demo role is not an authenticated identity and cannot authorize upload.
- Aggregate Android A4 print opens system print manager; physical output untested.

## Print presets added in the same batch
Neutral public centre A4 templates: 18/page (3×6), 10/page (2×5), 6/photo
cards/page with chosen public centre image or unavailable placeholder,
2/public information postcards/page, and one educational fictional example
with equal unlabeled sample options. No candidate image/symbol, real voter
slip or marked vote list. Generic thermal ASCII public info / education samples
only; paired ESC/POS test path, no actual physical printer proof. Android A4
save to document picker and generic aggregate system print dialog. No direct
automated outbound messages. Source UI and layout arithmetic tested, not
physical rendering, image access, actual sizes or thermal output.
