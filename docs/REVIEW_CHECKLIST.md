# Implementation review checklist

## Local application
- [x] Maven project and JavaFX entry point use a plain class main name (no missing module declaration).
- [x] JavaFX target is aligned with JDK 27 through JavaFX 27.0.1.1 and Java release 25.
- [x] JavaFX Maven runtime uses classpath mode to avoid the `jdk.jsobject` omission in plugin 0.0.8 on JDK 26/27.
- [x] Windows Maven bootstrapper downloads Maven only when needed and checks its SHA-512 before use.
- [x] Startup creates data, product, processing, export and graph directories.
- [x] SQLite schema initializes on first run and demo seeding is idempotent.
- [x] Environmental observations filter local community reports by region and type; demo records are visibly labelled and excluded from headline counts.
- [x] Historical analysis aggregates non-demo records into UTC monthly trends with region/time filters and severity breakdown; it does not forecast flooding.
- [x] Local incidents, field reports, candidate places, draft alerts, audit log and acquisition metadata have typed repository operations.
- [x] Create/review/authorise mutations record audit events transactionally where implemented.
- [x] CSV export quotes text and neutralises spreadsheet formula prefixes.
- [x] SQLite backup uses `VACUUM INTO` for a consistent snapshot; PostgreSQL backup uses `pg_dump` custom format when the client utility is installed.

## External adapters
- [x] Copernicus catalogue filter includes Ghana bounding polygon and date constraints.
- [x] Download uses authenticated request, staging file, SAFE ZIP structure/manifest validation and a catalogue size check when available.
- [x] SNAP process checks configured graph, input file, timeout, exit code and non-empty output; child processes are stopped on cancellation/timeout.
- [x] GDAL process checks inputs, arguments, timeout, exit code and output file; child processes are stopped on cancellation/timeout.
- [x] SMS/call/webhook adapters reject unauthorised alert records.
- [x] Webhook requires HTTPS and signs request body with HMAC-SHA256.
- [x] OSRM returns route geometry as unverified without a hazard verifier.
- [x] Speech output runs asynchronously on a bounded queue; Piper is preferred when configured, with native OS speech-engine fallback.
- [x] Windows speech input uses the default microphone and local System.Speech dictation recognition.
- [x] Deterministic voice commands support workspace navigation and repository count/status queries; emergency warning authorisation/transmission is explicitly blocked from speech-only commands.
- [x] Voice risk queries use the same 72-hour non-demo triage rules as the Risk Triage screen and summarize top regional evidence.
- [x] Voice startup and settings opt-in use a common welcome-and-listen flow; unexpected recognizer exits trigger bounded recovery attempts.
- [x] Sentinel catalogue search expands provider Assets and can download/preview an available quicklook image with image-signature and size checks.
- [x] SMS/voice submissions require a valid E.164 recipient before the one-time submission lock is claimed.

## Remaining external validation
- [ ] Execute Maven dependency resolution and a full JavaFX build on a JDK 27 Windows machine. (Not executable in this environment: JDK 21 only, Maven absent, outbound DNS unavailable.)
- [ ] Start the included local PostGIS Docker Compose service, initialize schema and test repository CRUD/backup against it.
- [ ] Launch JavaFX UI on target Windows version and check all screens visually.
- [ ] Open/CRUD/backup/restore a new SQLite database on target Windows.
- [ ] Validate the OData query against live CDSE results and a known Ghana acquisition.
- [ ] Verify CDSE authentication/download with a permitted test product and checksum.
- [ ] Open the bundled graph in installed SNAP and validate representative products.
- [ ] Validate GDAL executable compatibility, masks, nodata, pixel alignment and polygon output.
- [ ] Verify Twilio account settings and controlled SMS/voice test delivery callbacks.
- [ ] Validate partner webhook signature handling with an actual partner endpoint.
- [ ] Verify Windows microphone recognition with an installed English Speech language and actual microphone.
- [ ] Verify Windows System.Speech spoken output on the target audio device.
- [ ] Verify optional Piper output with an installed Piper model and actual audio device.
- [ ] Field-validate all flood interpretation and safe-place assessment rules.

The unchecked items cannot honestly be marked complete from this build container: external network access and local Windows application dependencies are not available here.
