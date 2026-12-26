# Booth Mitra Pro v1.7.6-source-test
Isolated app ID com.boothmitra.pro. Private test source snapshot, not production
deployment or a signed production APK. The Android app remains a fictional offline
public-centre, neutral forms and general document QA preview. New workspace
design controls open via Candidate Workspace / Design in MainActivity.
See docs/V17_SCOPE.md, docs/NEUTRAL_SURVEY_V17.md and prior V16_SCOPE.md.
Android JDK 17 / pinned Gradle 8.9: ./gradlew testDebugUnitTest assembleDebug. Windows: gradlew.bat testDebugUnitTest assembleDebug.
The static web dashboard and separate loopback aggregate/reference backends
remain disconnected from real user accounts. Booth-Mitra and Sip-Up are
independent; no real voter data or signing credentials are included.

Additive queue patch: docs/V171_SAFE_QUEUE.md. Run sh docs/queue-test/run.sh.

Release preparation and no-key policy: docs/RELEASE_CHECKLIST.md.

UI grouping / release audit: docs/AUDIT_RELEASE.md. Both build types are demo-only.

Phone feedback patch: docs/V173_UI_FEEDBACK.md. The v1.7.5 source archive built successfully in run 51919656664; the organized tree has not yet been built.

War Room reference: docs/V174_WAR_ROOM.md. Phone view is offline; the web reference is loopback-only.

Safe additive War Room add-on adaptation: docs/V175_ADDON_MERGE.md. No actual electorate or live feeds.

Canonical source: app/, backend/, web/, docs/, supabase/ and root Gradle files.
One manual workflow: .github/workflows/build-pro-demo.yml. Older source ZIPs are historical snapshots, not the build input.

New guardrails (v1.7.6): explicit demo consent before opening, Operator default, process-wide demo boundary, no production auth or live backend. See docs/V176_DEMO_GUARDRAILS.md.
