# FloodAct Ghana — Local Development Workspace

**Release:** 3.1.9.

**FloodAct Ghana** is a Java desktop decision-support application for local development and academic demonstration for collecting, reviewing and organizing flood-related observations, exploring Sentinel-1 acquisition metadata, running configurable satellite-processing tools, assessing local-record triage signals, maintaining candidate locations and preparing human-authorized public messages.

It is designed to start locally without a cloud account. The application creates its own SQLite database and loads clearly labelled synthetic sample records on first launch.

> **Important:** This is an academic/local decision-support implementation. It is not an operational national warning service, hydrological forecast, certified flood map, certified shelter register or evacuation authority. DEMO records are synthetic. Satellite candidate masks are not confirmed flood extents. Candidate safe places are not guaranteed safe. All public warnings and evacuation decisions require responsible human authority and independent evidence.

## What is implemented

| Module | Local implementation |
|---|---|
| National overview | Live counts from the local database, recent records and quick navigation |
| Situational map | Redesigned Leaflet map with street/light/dark/imagery basemaps, filters, search and saved incidents, field reports and candidate places |
| Incident register | Create records, filter the register and update status; demo records are protected |
| Satellite catalogue | Copernicus Data Space OData query for Sentinel-1 products intersecting Ghana; optional authenticated download |
| Processing lab | SNAP GPT process runner, bundled starter GRD graph, GDAL threshold candidate mask and GeoPackage polygonization |
| Environmental observations | Filterable rainfall, river-level, waterlogging and drainage observations from community reports; no sensor feed is implied |
| Community reports | Offline-first local form capture with reporter confidence and optional coordinates |
| Candidate places | Candidate location register, review decisions, reviewer name and evidence notes |
| Alerts & messaging | Draft → named human authorisation → explicit SMS, voice-call or signed HTTPS webhook submission; invalid phone numbers are blocked before the one-time send attempt |
| Risk triage | Transparent 72-hour summary of non-demo incident and field-report records, with limitations shown |
| Historical analysis | Twelve-month default monthly trend and incident severity distribution, with region and time-window filters |
| Reports & audit | CSV exports, database backup and recent audit history |
| System settings | Local data paths, native desktop speech input/output controls, optional Piper voice, and integration readiness checks |

## Technology

- Java 25 language baseline; intended to run on your **Oracle OpenJDK 27.0.1** installation. The project uses JavaFX 27.0.1.1, so keep IntelliJ and the Maven runner on JDK 27.
- JavaFX 27.0.1.1 desktop interface and WebView map.
- Maven build.
- SQLite local persistence by default; optional PostgreSQL/PostGIS runtime mode is also implemented, using the same repository operations.
- Jackson for JSON integration payloads.
- Copernicus Data Space OData, ESA SNAP GPT, GDAL, Twilio, signed partner webhooks and OSRM adapters.

JavaFX 27 requires JDK 25 or later; JDK 27 is recommended. The project pins JavaFX 27.0.1.1 and compiles with `--release 25`. See the official [OpenJFX 27 getting-started guide](https://openjfx.io/openjfx-docs/) and [JavaFX 27 release notes](https://docs.oracle.com/en/java/java-components/javafx/27/release-notes/). The JavaFX Maven plugin is configured to use its classpath runtime mode because plugin version 0.0.8 omits JavaFX 24+’s `jdk.jsobject` dependency from the module path in non-modular projects; this prevents the JDK 26/27 error `Module jdk.jsobject not found` while keeping the project non-modular.

## Run it in IntelliJ IDEA (keep JDK 27)

1. Extract the ZIP archive to a normal folder. Do not open the ZIP itself.
2. In IntelliJ IDEA, choose **File → Open** and select the extracted `FloodAct-Ghana-Complete` folder — the folder containing `pom.xml`.
3. Open **File → Project Structure → Project** and keep **Project SDK = Oracle OpenJDK 27.0.1**. Set language level to **25** or **SDK default**.
4. Open **Settings → Build, Execution, Deployment → Build Tools → Maven → Runner** and set the JRE to **Project JDK (Oracle OpenJDK 27.0.1)**.
5. When prompted, trust the project. IntelliJ should detect Maven from `pom.xml`. Open the Maven tool window and click **Reload All Maven Projects**. The first import requires internet access so Maven can download JavaFX, SQLite, Jackson and test dependencies.
6. In the Maven tool window, expand **Plugins → javafx** and double-click **javafx:run**.

You can run from PowerShell without installing Maven globally. The project includes a checksum-verified Maven bootstrap script; from the project root run:

```powershell
.\mvnw.cmd clean test javafx:run
```

The first run downloads Apache Maven 3.10.3 into your user-level Maven cache and verifies its SHA-512 checksum. It then downloads the project's Maven dependencies. You do not need `mvn` on your Windows PATH. The launcher detects JDK 27 from its `release` metadata rather than parsing the `java -version` stderr banner, avoiding PowerShell native-command errors. The IntelliJ run configuration also works with IntelliJ's bundled Maven.

On macOS/Linux, run `./mvnw clean test javafx:run` from the project root. The Unix launcher bootstraps the same pinned Maven distribution and verifies the SHA-512 checksum before execution. Both launchers require JDK 25 or later.

**Important IntelliJ note:** use the shared **FloodAct Ghana - Local** configuration, not a generic configuration named **Maven**. If the log says `No goals have been specified` and `maven.multiModuleProjectDirectory` points to IntelliJ's `bin` directory, that generic configuration is empty and is not the FloodAct project. In that case, run `.\mvnw.cmd clean test javafx:run` from the project root or double-click `run-windows.bat`.

The application creates its local data folder automatically:

- Windows: `C:\Users\<you>\.floodact-ghana\`
- macOS/Linux: `~/.floodact-ghana/`

The SQLite database is `floodact-local.db`. Product downloads, processing outputs, exports and the copied SNAP graph are stored in subfolders there. Your local records are not stored inside the project folder.

## First launch

The first launch creates the database and seeds a handful of **DEMO ONLY** incidents, one sample field report and sample candidate places. This makes the dashboard usable immediately. They are marked as synthetic, shown as such in the UI, excluded from risk triage, and protected from status/review edits. They are not live Ghana events.

You can use the incident, report, candidate, risk, audit and CSV-export modules without installing SNAP, GDAL, Copernicus credentials, PostGIS, Twilio or Piper.

## Optional integration setup

### 1. Copernicus Data Space

Catalogue search is public and requires internet. Product downloads require a Copernicus Data Space account. Set these environment variables in IntelliJ's Run Configuration or your operating system:

```text
FLOODACT_CDSE_USERNAME=your-account-email
FLOODACT_CDSE_PASSWORD=your-account-password
```

The catalogue search uses an approximate Ghana bounding polygon. It returns product metadata; it does not download or process a product until you select one and request it.

### 2. ESA SNAP GPT

Install ESA SNAP with the Sentinel-1 toolbox. The application copies `s1-grd-preprocess.xml` into `.floodact-ghana/graphs/` on first launch. Set:

```text
FLOODACT_SNAP_GPT=C:/path/to/SNAP/bin/gpt.exe
# Optional override. If not set, the copied local graph is used.
FLOODACT_SNAP_GRAPH=C:/Users/you/.floodact-ghana/graphs/s1-grd-preprocess.xml
```

The bundled graph is a **starter GRD preprocessing workflow** (orbit file, thermal-noise removal, sigma0 calibration in dB, speckle filtering, terrain correction and GeoTIFF write). Validate it with your installed SNAP build and a known product before research use. SNAP may need internet to fetch orbit files and DEM data. Processing success is reported only after the expected output file exists.

### 3. GDAL

Install GDAL with the Python utilities available. Configure executable names or full paths:

```text
FLOODACT_GDAL_CALC=gdal_calc.py
FLOODACT_GDAL_POLYGONIZE=gdal_polygonize.py
```

The threshold mask is a **low-backscatter candidate layer only**. If supplied, the permanent-water raster is assumed to encode permanent water as `1` and other pixels as `0`; the slope raster is expected to be in degrees. These assumptions must match the actual input datasets. Use temporal change detection, reference-water context, terrain constraints and independent validation before making a flood interpretation.

### 4. Interactive voice assistant

The desktop workspace includes a microphone control in the top bar. On Windows, the preferred speech input is local `whisper.cpp` with the `small.en` model; the older Windows `System.Speech` engine remains the fallback when Whisper has not been installed. Spoken replies use Windows `System.Speech` by default; Piper is optional. No cloud subscription or speech API key is required.

To install Whisper, open PowerShell in the project root and run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\setup-whisper-windows.ps1`. The installer downloads the official Windows x64 CLI and the approximately 466 MiB `small.en` model, verifies a pinned SHA-256 digest for the Windows archive and the upstream model SHA-1, and writes the local executable/model paths into the ignored project `.env` file. Restart FloodAct after installation. The first install requires internet access; recognition runs locally afterwards. See `docs/VOICE_ASSISTANT.md` for microphone permissions, sensitivity tuning and troubleshooting.

On supported Windows installations, FloodAct welcomes the operator and starts listening at startup by default; turn Voice OFF in System settings to opt out. Click **Speak to FloodAct** to start or stop a session manually. Version 3.1.9 adds continuous Java Sound microphone capture, utterance detection, local Whisper transcription, and pause/resume during spoken replies. The configured `small.en` model is English-only: it is intended for Ghanaian-accented English, not Twi/English code-switching. Accent accuracy must be measured with real users and recordings; this setup does not guarantee that every Ghanaian speaker will be transcribed correctly. Try “start guided tour”, “next section”, “guide me through the map”, or “explain this page”. Sentinel catalogue results include available provider quicklook assets for image snapshots; they are browse previews, not classified flood extents. Examples:

- “Open the dashboard.”
- “Show the Ghana map.”
- “Open the satellite catalogue.”
- “How many incidents are recorded?”
- “How many field reports are saved?”
- “Show candidate safe places.”
- “What is the system status?”
- “Help.”

FloodAct displays the transcript, navigates to the requested workspace and speaks its response. With Whisper configured, input uses the local English model; if Whisper is absent, the fallback recognizer locale is shown in the listening status. Voice answers only from locally saved records and clearly distinguishes local counts from live national intelligence. Voice commands cannot authorise or transmit emergency warnings. Voice can be disabled from **System settings**; visual alerts remain available whenever voice is off.

Piper is optional and can be selected as the preferred local speech-output engine for a custom voice:

```text
FLOODACT_PIPER_EXE=C:/path/to/piper.exe
FLOODACT_PIPER_MODEL=C:/path/to/voice.onnx
```

### 5. Twilio SMS and voice calls

Only set these after sender setup, destination permissions, consent/legal authority and operating arrangements are in place:

```text
FLOODACT_TWILIO_ACCOUNT_SID=AC...
FLOODACT_TWILIO_AUTH_TOKEN=...
FLOODACT_TWILIO_FROM_NUMBER=+1...
```

The application sends only alerts with a named `AUTHORISED` status, and asks for explicit confirmation before a provider request. This local prototype permits one provider-channel submission attempt per alert record; production multi-channel fan-out and channel-specific delivery-receipt aggregation are not included. The voice adapter reads an approved message using TwiML; it is an outbound announcement call, not a full interactive IVR. Provider acceptance is not proof of delivery or acknowledgement. Provider fees may apply.

### 6. Partner webhook

For an established radio, public-address or agency integration, configure an HTTPS endpoint and shared HMAC secret:

```text
FLOODACT_ALERT_WEBHOOK_URL=https://partner.example/alerts
FLOODACT_ALERT_WEBHOOK_SECRET=replace-with-a-long-random-secret
```

The request includes an `X-FloodAct-Signature: sha256=...` header. Your partner must verify the signature, deduplicate event IDs, acknowledge receipt, and define its own operational procedures. This adapter does not establish partnerships or activate public-address infrastructure.

### 7. PostgreSQL + PostGIS (optional local runtime)

SQLite remains the default zero-setup local mode. A PostGIS runtime is also implemented; when all three `FLOODACT_POSTGRES_*` variables are present, the desktop repository connects directly to PostgreSQL and auto-initializes `schema-postgres.sql`. This is an alternate database, not a replication layer: SQLite records are not copied or synchronized into PostGIS when you switch modes.

To start the optional local PostGIS service with Docker Desktop:

1. From the project root, run `docker compose up -d postgis`. The service binds only to `127.0.0.1:5432`.
2. In IntelliJ's **Run → Edit Configurations → FloodAct Ghana - Local → Environment variables**, set:

```text
FLOODACT_POSTGRES_URL=jdbc:postgresql://localhost:5432/floodact
FLOODACT_POSTGRES_USER=floodact
FLOODACT_POSTGRES_PASSWORD=local-development-only-change-me
```

3. Run FloodAct again. The Settings page should show PostgreSQL + PostGIS as the active database. If the database extension cannot be created, use a role with permission to install PostGIS or ask the database administrator to enable it.
4. PostgreSQL backups use `pg_dump`; install PostgreSQL client tools and ensure `pg_dump` is on PATH.

The Compose password is a local-development convenience only. Change it before using the service beyond your own machine. To return to SQLite, remove the three variables from the IntelliJ run configuration and restart. The two databases remain separate. `database/postgis-schema.sql` is the manual SQL copy of the runtime schema.

## Local configuration

The project includes a ready-to-use IntelliJ Maven run configuration at `.run/FloodAct-Ghana-Local.run.xml`. Select **FloodAct Ghana - Local** or use `javafx:run`. On Windows, `.\mvnw.cmd` provides Maven when the `mvn` command is not installed globally. The default first launch needs no `.env` file, Docker, database server or provider credentials.

Under **System settings**, choose **Create config template** to create `~/.floodact-ghana/floodact.properties`. Use it for non-secret executable paths. Store passwords, API tokens and webhook signing secrets in environment variables, not in source code or Git.

Environment variables override values in the properties file. Restart FloodAct after changing either configuration source.

## Known boundaries / not yet production-ready

- No live rainfall, river-level, weather, gauge, IoT or community sensor feed is included.
- Sentinel-1 acquisition is periodic. The map is not a live satellite video feed.
- No complete temporal flood-change model, permanent-water reference dataset, terrain/exposure model, ground-truth dataset or validation metrics are bundled.
- The map baselayer depends on online OpenStreetMap tiles and their public usage policy; it is not an offline or SLA-backed basemap.
- Offline field reports are saved locally; there is no public/mobile client or central synchronization service in this desktop archive.
- No national authority accounts, RBAC, OTP, multi-tenant server, central event bus, disaster recovery, delivery-receipt service, or regional deployment infrastructure is included.
- Candidate places and road routes are not certified safe. There is no live flood/closure hazard verifier in this build, so OSRM geometry is not an evacuation route.
- All external providers require credentials, accounts, network access, permissions and integration testing. None of the external services are pre-authenticated by this archive.

Read `START_HERE.md` for local launch, `docs/VOICE_ASSISTANT.md` for microphone setup and commands, plus `docs/ARCHITECTURE.md`, `docs/OPERATOR_GUIDE.md`, `docs/INTEGRATIONS.md`, `docs/SAFETY_AND_VALIDATION.md`, `docs/BUILD_VERIFICATION.md` and `docs/DAY_IN_THE_LIFE.md` before presenting the project as operational.


## Provider and deployment setup

See `docs/DEPLOYMENT_CONFIGURATION.md` for the `.env` setup, Copernicus Data Space credentials, ESA SNAP GPT executable/graph, GDAL, database and go-live verification checklist.
