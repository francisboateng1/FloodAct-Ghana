# Build and verification record — FloodAct Ghana 3.1.9

## Repository package checks — 19 December 2026

The Java project archive was inspected and cleaned for source-control use.

- Confirmed the primary application source is Java under `src/main/java/gh/floodact/ghana/`.
- Confirmed the project uses Maven (`pom.xml`), JavaFX, SQLite, optional PostgreSQL/PostGIS, Jackson and JUnit.
- Confirmed the source tree contains 45 main Java source files and 8 JUnit test files.
- Parsed `pom.xml` as XML after updating the dependency and build-plugin pins.
- Removed local `.env`, IntelliJ workspace metadata and prebuilt `target/` output from the distributable repository package.
- Added a checksum-verified Unix Maven bootstrap and a GitHub Actions build workflow.

## Not verified in this environment

The packaging environment has OpenJDK 21 and does not have Maven installed. This project targets Java release 25 and uses JavaFX 27, which requires JDK 25 or later. Outbound package downloads are unavailable in this environment. Therefore the following checks have **not** been run here:

- Full `mvn clean verify` on JDK 25 or later.
- JavaFX application startup and visual inspection on Windows, macOS or Linux.
- Windows microphone capture, Whisper model installation, voice turn recovery and text-to-speech.
- Live Copernicus authentication/download, SNAP processing, GDAL processing, Twilio delivery or signed webhook delivery.
- PostgreSQL/PostGIS integration and backup/restore acceptance.

The repository now includes a GitHub Actions workflow that runs `./mvnw -B clean verify` on Temurin JDK 25 for pushes and pull requests. A green workflow run is still required before describing the refreshed source package as build-verified.

## Required local acceptance test

1. Install JDK 25 or later. JDK 27 is recommended for the JavaFX 27 desktop runtime.
2. Open the repository root (the folder containing `pom.xml`) in IntelliJ IDEA and select the installed JDK for both the project and Maven runner.
3. Run `./mvnw clean verify` on macOS/Linux, or `.\mvnw.cmd clean verify` in Windows PowerShell.
4. Start the interface with `./mvnw javafx:run` or `.\mvnw.cmd javafx:run` and review each workspace module.
5. Run optional integrations only with test data and non-emergency recipients until the relevant services and safety procedures have been validated.

FloodAct is an academic/local decision-support workspace. It is not a certified national flood-warning service. DEMO records are synthetic, candidate satellite masks are not confirmed flood extents, candidate places are not guaranteed safe, and public warning or evacuation decisions require responsible human authority and independent evidence.
