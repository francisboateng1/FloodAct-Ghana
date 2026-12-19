# Changelog

## Repository refresh — 2026-12-19
- Confirmed the project is a Java 25+/JavaFX 27 Maven application; removed the prior Node/Express scaffold from the intended repository package.
- Updated JavaFX, Jackson, SQLite JDBC, PostgreSQL JDBC, SLF4J, JUnit and Maven build-plugin versions to current stable releases checked for this refresh.
- Added checksum-verified Maven bootstrap support for macOS/Linux and GitHub Actions CI on JDK 25.
- Removed local `.env`, IntelliJ workspace files, obsolete hotfix note and compiled `target/` output from the source package.
- Added a repository migration note explaining why the embedded WebView map JavaScript remains part of the Java desktop application.

## 3.1.9 — Local Whisper speech input

- Added a local `whisper.cpp` speech-recognition path using Java Sound microphone capture and utterance-boundary detection.
- The microphone remains open between turns and pauses while FloodAct plays its spoken response, then resumes automatically.
- Added a Windows setup script that downloads the official x64 CLI and English `small.en` model, verifies checksums, and writes ignored `.env` paths.
- Retained Windows `System.Speech` as a fallback when Whisper is not configured.
- Added voice-input readiness reporting, microphone sensitivity configuration, updated troubleshooting and acceptance guidance.
- English-only model: Ghanaian-accented English is the target test case; Twi/English code-switching is not supported by this configuration.


## 3.1.8 — speech startup handshake and diagnostics
- Wait for the Windows System.Speech worker to confirm that a recognizer was selected, the default microphone opened, and grammars loaded before reporting the session as listening.
- Surface recognizer startup errors directly instead of marking a newly launched PowerShell process as an active microphone session.
- Add `scripts/test-windows-speech.ps1` to independently verify installed recognizers, microphone access and a short speech transcription on the target Windows PC.


## 3.1.7 — persistent voice conversation, guided navigation and map redesign

- Reworked Windows speech turn handling to keep the same recognizer process and microphone device alive. The worker gates recognition after each utterance and waits for an explicit resume signal after TTS, instead of repeatedly destroying and reopening the microphone.
- Added explicit paused-session handling to the top-bar conversation control and automatic resumption after spoken replies.
- Increased bounded microphone recovery to eight attempts with increasing delays; an explicit stop cancels recovery.
- Added voice page guidance for all workspace modules. Commands such as “guide me through the map” navigate to the module and explain its purpose, controls, evidence and limitations; “explain this page” describes the current module.
- Rebuilt the map as a layered operations workspace with record counts, filter checkboxes, local record search, marker popups, Ghana-wide view, fit-to-records and street/light/dark/satellite imagery basemaps. It continues to label markers as local records rather than live flood extents.
- Added project-root `.env` loading for local configuration, with OS environment variables taking precedence. Added deployment configuration guidance for Copernicus CDSE, ESA SNAP GPT, GDAL, database and go-live checks.
- Strengthened SNAP readiness checks: the executable and graph must be found before the integration is labelled configured.
- Added regression coverage for persistent worker resume protocol and spoken page explanation/navigation.
- Full Maven/JDK 25+ build, Windows microphone/audio, provider authentication and real SNAP/GDAL processing remain target-machine verification requirements.


## 3.1.6 — voice recovery, evidence-based voice triage and Sentinel quicklook snapshots

- Added bounded microphone recovery attempts after unexpected Windows recognizer exits.
- Enabling Voice in System Settings now starts the same welcome-and-listen session used at application startup.
- Voice flood-risk answers now summarize the current 72-hour, non-demo regional triage evidence and explicitly distinguish missing local evidence from safety.
- High/critical dashboard metric excludes demonstration records and closed incidents.
- Sentinel-1 catalogue searches now request Copernicus Assets metadata and expose a provider quicklook snapshot preview when an image asset is available. Snapshot downloads validate image signatures, enforce a size limit and use staged atomic file replacement.
- Map banner explicitly states that no live flood-extent layer is connected.
- Added regression tests for risk-query evidence handling and quicklook asset selection.
- Build and Windows hardware verification remain pending on the target JDK 27/Windows environment.

## 3.0.0 — Complete local development package
- Rebuilt the project as a JavaFX 27 / Java 25 Maven application for JDK 27.
- Added a fully navigable local-first UI with 13 workspace modules.
- Added SQLite schema, idempotent demo seed, typed repository operations and audit logging.
- Added local CSV exports and consistent SQLite snapshot backup using `VACUUM INTO`.
- Added Copernicus Sentinel-1 Ghana-area catalogue search and staged ZIP download.
- Added SNAP GPT starter processing graph and process runner.
- Added GDAL low-backscatter candidate-mask and GeoPackage adapters.
- Added candidate location review, transparent local-record risk triage and human-authorised alerts.
- Added Twilio SMS, TwiML voice-call and HMAC-signed HTTPS partner webhook adapters.
- Added optional asynchronous Piper voice assistant.
- Added PostGIS deployment schema and architecture, operator, safety, integration and defense docs.
- Clearly labelled demo, candidate, unverified and provider-submission states.

## 3.0.1 — 2026-11-06
- Added optional PostGIS runtime selection with strict configuration checks and a Docker Compose local database.
- Aligned the manual PostGIS schema with the schema used by the running application.
- Added persistent local voice playback volume control.
- Improved Windows GDAL Python-script launching and integration-readiness path checks.
- Expanded local launch and PostGIS setup instructions for IntelliJ IDEA with Oracle JDK 27.
- Tightened risk triage to exclude resolved and duplicate incidents; added score-cap and status regression tests.
- Fixed a PostgreSQL schema comment that interfered with semicolon-delimited DDL execution.
- Prevented SMS/voice buttons from consuming the one-time send attempt when a recipient number is invalid.
- Made voice queue saturation explicit instead of silently discarding an older queued announcement; turning voice off now clears queued speech and stops active synthesis/playback.
- Added process cleanup when SNAP or GDAL work is cancelled or times out.
- Added explicit OSRM readiness and operator documentation: the route adapter returns geometry only and is not an evacuation planner.
- Documented that the current alert workflow is one provider-channel attempt per record; production multi-channel fan-out and receipt aggregation remain future work.

## 3.0.2 — 2026-11-06 final review
- Added a dedicated environmental-observation workspace based on locally captured community reports; no sensor connection is implied.
- Added historical analysis with UTC monthly trends, region/time filters, severity breakdown and explicit demo/duplicate exclusions.
- Added regression tests for historical aggregation and reviewed the full desktop workflow.
- Drained Piper subprocess output to prevent a blocked output pipe during speech generation.
- Strengthened SNAP/GDAL cancellation and timeout cleanup to terminate descendant processes as well as the launcher.


## 3.0.3 — 2026-11-06 compilation fixes
- Corrected `FileChooser` imports in the Processing and Audit screens; JavaFX defines `FileChooser` in `javafx.stage`, not `javafx.scene.control`.
- Changed incident-list refresh to update its owned `ObservableList<Incident>` source directly, avoiding the wildcard-capture type exposed by `FilteredList.getSource()`.
- Kept the Java 25 bytecode release target so the project remains compatible with the user's Oracle JDK 27.


## 3.1.0 — JDK 27 runtime and interactive voice
- Fixed the JavaFX 27 / JDK 26+ launch failure `Module jdk.jsobject not found` by configuring the non-modular JavaFX Maven launch in classpath mode, the documented workaround for javafx-maven-plugin 0.0.8.
- Added a Windows Maven bootstrap wrapper (`mvnw.cmd`) so local development does not require `mvn` on PATH; Maven 3.9.12 is downloaded once and SHA-512 verified.
- Added Windows microphone speech recognition using the built-in System.Speech dictation engine.
- Added spoken assistant replies using Windows System.Speech; Piper remains an optional preferred local TTS engine.
- Added top-bar talk/stop control, transcript display, deterministic offline voice commands for navigation and local record counts, and explicit safeguards against voice-only warning authorisation or transmission.
- Added voice-command regression tests and updated local launch, voice and troubleshooting documentation.


## 3.1.1 — 2026-11-06 launch and voice hardening
- Hardened the Windows Maven bootstrapper: it detects a JDK 25+ installation (preferring Oracle JDK 27 where available), enables TLS 1.2 for Windows PowerShell 5.1 downloads, retries Maven distribution downloads and verifies SHA-512 before extraction.
- Preserved the actual PowerShell/Maven exit code and made the wrapper usable without a globally installed `mvn` command.
- Preserved specific Windows speech-recognizer and microphone errors instead of replacing them with a generic process-exited status.
- Ensured queued spoken replies are completed as cancelled when the user turns voice OFF, rather than leaving pending response futures unresolved.
- Added explicit voice command/setup documentation and refreshed the build-verification record.


## 3.1.2 — 2026-11-06 Windows launcher correction

- Fixed PowerShell bootstrapper Java detection: it now reads the JDK's `release` metadata file instead of piping `java -version` stderr into PowerShell. This prevents PowerShell 7/native-command error handling from aborting the launcher on a healthy JDK. Added a redirected-process fallback for JDK distributions without a `release` file.
- Clarified the difference between the bundled `FloodAct Ghana - Local` IntelliJ run configuration and IntelliJ's generic Maven configuration. The `No goals have been specified` output came from a generic Maven run launched with IntelliJ's `bin` folder as its working directory, not from the project's Maven build.
- Kept the checked Maven 3.9.16 bootstrap distribution, JavaFX classpath runtime workaround, Oracle JDK 27 compatibility, and local speech input/output implementation.


## 3.1.3 — 2026-11-06 JavaFX classpath launcher correction
- Fixed the exact startup failure reported on Windows: `Launcher class is required. Main-class cannot extend Application when running JavaFX application on CLASSPATH`.
- Added `gh.floodact.ghana.FloodActLauncher`, a plain Java entry-point class that does not extend `javafx.application.Application` and delegates to `Application.launch(FloodActApplication.class, args)`.
- Updated the JavaFX Maven plugin and executable JAR manifest to use the launcher class while retaining `runtimePathOption=CLASSPATH`, preserving the workaround for the separate JavaFX 27 `jdk.jsobject` module-path problem.
- Updated local-development documentation and release metadata.
- XML parsing, source-level launcher compilation against a minimal JavaFX API stub, and ZIP integrity checks were performed. A complete JavaFX runtime launch on Windows/JDK 27 remains a target-machine acceptance test.

## 3.1.4 — Voice input reliability

- Replaced the PowerShell speech-event callback loop with a blocking `Recognize(TimeSpan)` loop to avoid event dispatch/runspace differences.
- Added a high-priority constrained grammar for supported FloodAct commands alongside general dictation.
- Removed the hard `0.30` confidence cutoff that could silently discard accented or lower-confidence final transcripts.
- Added explicit no-match feedback and reports the recognizer locale in the listening status.
- Supports `FLOODACT_SPEECH_CULTURE` to select an installed Windows speech recognizer culture; falls back to en-GB, en-US, then another installed English recognizer.

## 3.1.5 — Voice continuity and map presentation
- Voice startup now welcomes the operator and starts listening by default on supported Windows installations when voice is enabled in System Settings.
- Voice sessions use half-duplex turn handling: pause recognition during spoken output, then resume listening after the reply. This avoids the one-utterance stop behaviour and reduces speaker-to-microphone feedback.
- The top-bar microphone control can pause listening; System Settings Voice OFF persists the opt-out and prevents automatic welcome/listening on the next launch.
- Expanded flood-risk voice intent matching so questions such as “give me the flood risk detected by my voice” open Risk Triage and explain the current saved-record basis.
- Improved the situational map presentation, bounds, controls, legend, popups and status treatment. The map still correctly distinguishes locally saved records from live hazard layers.
- No claim of Sentinel image snapshots or live hydrology is made in this release: current satellite integration is the Copernicus Sentinel-1 catalogue and SAFE product download path; SNAP/GDAL processing requires configured local tools. A live Sentinel Hub Process API snapshot and live meteorological/hydrological feed integration remain separate implementation work and require credentials/provider configuration and field verification.
