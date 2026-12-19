# Start Here — FloodAct Ghana

## Launch the local application (recommended)

1. Install IntelliJ IDEA and keep **Oracle OpenJDK 27.0.1** as the project SDK.
2. Extract this ZIP to a normal folder.
3. In IntelliJ choose **File → Open** and open this folder — the one containing `pom.xml`.
4. Trust the project and allow IntelliJ to import Maven dependencies. The first import needs internet access.
5. Open the Maven tool window and click **Reload All Maven Projects**.
6. Select the run configuration **FloodAct Ghana - Local** and click Run. It executes `clean`, `test`, then `javafx:run`.

Alternative: open PowerShell at the project root and run the included Maven bootstrapper (no global Maven installation required):

```powershell
.\mvnw.cmd clean test javafx:run
```

The first run downloads Maven 3.10.3 into your user cache and validates the archive checksum. The wrapper reads the JDK `release` metadata file to detect Java, so PowerShell does not mistake the normal `java -version` stderr banner for a fatal error.

For IntelliJ's bundled Maven, use the included **FloodAct Ghana - Local** run configuration. Do not select a generic run configuration named just **Maven**: if its goals are empty and its working directory points to `...\IntelliJ IDEA...\bin`, Maven will report `No goals have been specified`. Select **FloodAct Ghana - Local**, whose goals are `clean test javafx:run` and whose working directory is `$PROJECT_DIR$`. If that shared configuration is not visible, run the wrapper command in IntelliJ's terminal or double-click `run-windows.bat` from Explorer.

Do not change the SDK to Java 21. The project targets Java release 25 and uses JavaFX 27.0.1.1, which runs on your JDK 27 setup.

## What starts without extra services

The local SQLite workspace starts automatically, creates its database under `~/.floodact-ghana`, and inserts clearly labelled synthetic demo records once. You can explore the desktop navigation, create local incidents and field reports, manage candidate places, draft/authorise messages without transmitting them, run local-record triage, export CSV files, and make SQLite backups.

The map basemap and Copernicus catalogue require internet. Downloading Sentinel-1 products requires CDSE credentials. You may copy `.env.example` to `.env` in the project root; FloodAct reads it at launch (OS environment variables override it). Configure CDSE credentials, ESA SNAP GPT executable/graph and GDAL paths there. See `docs/DEPLOYMENT_CONFIGURATION.md` for the full setup and go-live checklist. SNAP GPT is ESA's Graph Processing Tool, not a ChatGPT API. SNAP, GDAL, Twilio and PostGIS are optional integrations that must be installed/configured before their live functions can be used. On Windows, run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\setup-whisper-windows.ps1` from the project root to install local whisper.cpp and the English `small.en` model. Restart FloodAct after installation; speech is then transcribed locally without an Azure subscription or API key. Windows System.Speech remains the fallback. Enable desktop microphone access. Version 3.1.9 adds local Whisper transcription and continuous microphone capture; see `docs/VOICE_ASSISTANT.md`. The `small.en` model targets English (including Ghanaian-accented English) but does not support Twi/English code-switching and must be tested with real speakers. Sentinel-1 catalogue results can expose provider quicklook image snapshots when available; these are previews, not flood classifications. Click the microphone, wait for `Listening`, then say a short command such as `open dashboard` or `help`. Piper is optional.

## Optional local PostGIS mode

With Docker Desktop running, open a terminal in this folder and run:

```powershell
docker compose up -d postgis
```

Then add these environment variables to the IntelliJ run configuration:

```text
FLOODACT_POSTGRES_URL=jdbc:postgresql://localhost:5432/floodact
FLOODACT_POSTGRES_USER=floodact
FLOODACT_POSTGRES_PASSWORD=local-development-only-change-me
```

Restart FloodAct. It will initialize the PostGIS runtime schema on that database. This is a separate data store; it does not migrate the records already created in SQLite. Change the sample password before using the database beyond your own computer.

## If the Run button fails

- If PowerShell reports `NativeCommandError` at `java.exe -version` in `scripts/maven-wrapper.ps1`, make sure you are using version 3.1.4 or later; its launcher no longer invokes `java -version` through PowerShell's native stderr pipeline.
- If Maven reports `No goals have been specified` and the log shows `maven.multiModuleProjectDirectory` ending in the IntelliJ `bin` folder, you launched IntelliJ's generic Maven configuration. Choose **FloodAct Ghana - Local** or run `.\mvnw.cmd clean test javafx:run` from the folder containing `pom.xml`.

- If Maven dependencies are missing, reload the Maven project and wait for download to finish.
- If Maven says `release version 25 not supported`, the Maven runner is using an older JDK. Set **Settings → Build Tools → Maven → Runner → JRE** to **Project JDK (Oracle OpenJDK 27.0.1)**.
- If the older JavaFX Maven runner reports `Module jdk.jsobject not found`, confirm the Maven `javafx-maven-plugin` is using `<runtimePathOption>CLASSPATH</runtimePathOption>` from this package. This is a known JavaFX Maven plugin 0.0.8 module-path issue on JDK 26/27.
- If JavaFX reports `Launcher class is required. Main-class cannot extend Application when running JavaFX application on CLASSPATH`, make sure the project uses `gh.floodact.ghana.FloodActLauncher` as the Maven JavaFX plugin main class. Version 3.1.3 and later include this non-Application launcher, which calls `Application.launch(FloodActApplication.class, args)`. Do not change the JavaFX runtime back to `MODULEPATH`; that reintroduces the `jdk.jsobject` failure on this non-modular JDK 27 setup.
- If voice input is unavailable, install a Windows English Speech language, check microphone privacy permissions, and confirm that the microphone is the default recording device.
- If JavaFX fails to load for another reason, confirm that Maven imported `javafx-controls` and `javafx-web` 27.0.1.1.
- If the database does not start, read the full error dialog and check the application data directory.

Read `README.md` for integration setup and `docs/SAFETY_AND_VALIDATION.md` before interpreting any flood-related output.
