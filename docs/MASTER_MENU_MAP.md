# Master Admin six-card canonical menu
Each administrative action has one parent card. Status text on diagnostics does not duplicate a configuration action. Other demo roles retain their existing permitted workflows.

| Card | Canonical actions |
|---|---|
| Candidate Management | Candidate directory/create fixture; candidate team/delegation, Admin and operator slots, scoped QR invitation preview, activate/revoke, team audit; candidate-specific role/booth/device permissions; global role ceiling defaults; candidate-scoped design (app/banner/splash, login colors, print/share presets), team default preview, candidate workspace survey form/neutral sample, workspace history; neutral aggregate War Room operational alerts preview. |
| Data Management | Existing local catalogue, CSV sample/import/export, master catalogue revision refresh, encrypted demo backup, cloud/OAuth/sync status; neutral public-centre selection/QR lookup, map/manual pin/photo/facility history, public information share and A4 print presets, QA review sheet and OMR document scan, aggregate preview/share/print/PDF (totals only), counting day preview. |
| Settings | Global neutral fallback design and login colors only (no candidate navigation/edit, candidate provisioning or data refresh), language, local assistance banner. |
| AI Settings | Provider/proxy and chat/voice/model status; offline AI guide access by role; existing offline guide. No API key or cloud calls. |
| App Diagnostic | App version, device network, read-only demo database schema/integrity and pending queue count; backend/backup/print/OCR/map readiness; existing Printer Test entry. |
| Login Diagnostic | Language preference readout, phone lock configuration check, email/mobile/QR/OTP/recovery/session status and backend auth readiness. No login credentials or device secrets. |

Deduplication:
- Candidate design is inside that candidate only; Settings hosts the neutral Master fallback, not candidate controls.
- Provision candidate and delegate/create/revoke teams exclusively within Candidate Management.
- Master catalogue revision refresh only in Data Management.
- App version and device lock status only on corresponding diagnostic pages, not separate Settings actions.
- Printer testing only under App Diagnostic; actual document print actions under Data Management.
- Offline AI guide only under AI Settings for Master. Legacy buttons remain for other role previews.
- Quick lookup convenience is not a second Master card/action: public centre selection, shares, printing and review are individual canonical Data tools.
- Existing search/tabs are retained for non-Master roles; Master home presents only the six icons.
- All operations remain fictional/read-only or local neutral demo; production auth/role enforcement, actual candidate data and cloud services are not connected.
