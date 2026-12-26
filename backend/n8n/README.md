# Deployment gate — not live
The workflow is an inactive source template, adapted from the supplied ZIP.
Configure an n8n Header Auth credential named X-Booth-Secret on the server; do not
put the secret in an APK. Before deploying, define authenticated accounts and
server-side centre scopes, request limits, CSV schema validation, idempotent
event handling and a documented retention policy. Do not import personal voter
data through this prototype. The template has not been imported into an n8n
instance or tested with its runtime. The Android app has no configured sync
endpoint. Gemini must remain behind an authenticated server proxy with a
server-only API key and restricted request schema. No live API is called.
