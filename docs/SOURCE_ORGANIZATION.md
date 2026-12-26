# Source organization (v1.7.5)

Canonical source is the unpacked tree from the previously verified v1.7.5 archive, SHA-256 `92d24310b6ca1244b518303b2bc333f973af0bb8949fb3104560e7e8b9a1bc87`.
Previous archive workflow build: run 51919656664 at 0504726311c65c2b3623c7ca581e20d82bb60afd.
The application remains DEMO_ONLY=true and LIVE_BACKEND_ENABLED=false. No authentication, secrets, actual polling data, release key, or production deployment was added.
Use only `.github/workflows/build-pro-demo.yml` (workflow_dispatch, read-only contents; Gradle 8.9, Java 17).
The workflow compiles the checked-out source directly, not a ZIP. The prior ZIP build remains valid evidence for the archive, not for this new tree.
Keep previous workflow and ZIP snapshots recoverable from the prior commit or a private archive branch. Do not overwrite other projects.
