# Architecture

## System shape

FloodAct Ghana is a Java 25 / JavaFX 27 modular monolith. It intentionally keeps the local desktop build simple: JavaFX screens → application services → typed repository → SQLite (default) or PostgreSQL/PostGIS (optional). External capabilities are behind dedicated adapters and execute outside the UI thread.

```text
JavaFX Presentation
  ├─ Overview / Situational Map / Incident Register
  ├─ Copernicus Catalogue / SNAP-GDAL Processing Lab
  ├─ Environmental Observations / Community Reports / Candidate Places
  ├─ Alerts & Messaging / Risk Triage / Historical Analysis
  └─ Reports & Audit / System Settings
          │
          ▼
Application Context
  ├─ FloodRepository
  ├─ RiskAssessmentService / HistoricalAnalysisService / CsvExporter / IntegrationReadiness
  ├─ VoiceAssistantService (bounded speech-output queue)
  ├─ WindowsSpeechRecognitionService (Windows System.Speech microphone input)
  └─ VoiceCommandRouter (deterministic, offline command handling)
  └─ Integration adapters (background ExecutorService)
          │
          ├─ SQLite local database (default) OR PostgreSQL/PostGIS (optional)
          ├─ Copernicus Data Space OData API
          ├─ ESA SNAP GPT process
          ├─ GDAL candidate mask / polygonization processes
          ├─ Twilio SMS / TwiML voice request
          ├─ HMAC-signed HTTPS partner webhook
          └─ OSRM route geometry adapter (no hazard verifier bundled)
```

## Local data strategy

SQLite is the default desktop database. It is initialized and seeded on first launch. WAL mode, foreign-key checks, busy timeout and indexes are configured on the connection. Mutating repository methods write audit entries in the same transaction where practical. The database and external files live under `~/.floodact-ghana` (or `FLOODACT_DATA_DIR`).

An optional PostgreSQL/PostGIS runtime is implemented and selected when `FLOODACT_POSTGRES_URL`, `FLOODACT_POSTGRES_USER` and `FLOODACT_POSTGRES_PASSWORD` are all present. The same repository operations run against the PostGIS schema. This is a separate database mode, not a replication or migration service; no records are copied automatically between SQLite and PostGIS. Local PostGIS can be started with the included `docker-compose.yml`.

## Processing lifecycle

1. Search the Copernicus OData catalogue by acquisition date and Ghana bounding polygon.
2. Select a product and download it using a CDSE access token. Download uses a `.part` staging file, ZIP signature check, metadata size check and atomic rename where supported.
3. Run SNAP GPT using the copied/reviewed graph. The process writes a log and the application checks the configured output exists and is non-empty.
4. Optionally create a GDAL candidate mask from a calibrated dB raster. Optional permanent-water and slope masks can suppress some known false-positive classes.
5. Optionally polygonize the `DN=1` mask into GeoPackage.
6. Preserve original product, graph, logs, and intermediate outputs for traceability.

This is an extensible processing pipeline, not a scientifically validated flood-mapping model. It lacks an included temporal-change algorithm and ground-truth evaluation. The word `candidate` is intentional.

Environmental observations and historical trends are derived from local field-report and incident records. They do not imply live rainfall, river-gauge or IoT telemetry. Historical counts are descriptive and can reflect changes in reporting activity.

## Alert lifecycle

`DRAFT → AUTHORIZED → PROVIDER SUBMISSION`

The local operator must type an authoriser and confirm the draft contents. Only authorised alert records can be submitted to an enabled provider. A provider HTTP success is recorded as `SUBMITTED_TO_PROVIDER`, not `DELIVERED`. A later provider delivery status callback or partner acknowledgement would need a separately deployed receiver to record actual receipt. No warning is automatically generated from risk triage or satellite candidates.

## Concurrency

Copernicus HTTP, SNAP, GDAL, Twilio and webhook operations use a bounded application worker pool. Speech synthesis runs on a dedicated bounded queue; microphone recognition is isolated in a managed PowerShell/System.Speech subprocess and streams final transcripts to the application. Voice commands are resolved on an application worker and UI navigation is marshalled to the JavaFX Application Thread. Long-running integrations do not run synchronously on the UI thread.

## Interactive voice

On Windows, microphone input uses the installed Windows `System.Speech` recognizer and the default recording device. An English speech language must be installed and Windows microphone permission must be enabled. Audio is processed locally by the Windows recognizer; no audio is sent to a FloodAct cloud service. Spoken responses use the Windows `System.Speech` synthesizer by default; a configured Piper runtime can be preferred for speech output. The deterministic command router opens application modules and answers basic count/status questions from the local repository. It does not act as a generative disaster adviser, and it cannot approve or submit alerts. Voice input is currently Windows-specific; voice output supports Windows, macOS `say`, Linux `espeak`/`espeak-ng`, or Piper.

## Data trust / provenance

- Synthetic examples carry `is_demo=1` and are visually labelled.
- User-entered incident and report records retain source and captured timestamps.
- Satellite acquisition metadata is stored alongside the local file path.
- Processing logs are kept beside output artifacts.
- Human changes and alert authorisation/submission operations are audited.
- Unknown or missing inputs must not be treated as evidence of safety.
