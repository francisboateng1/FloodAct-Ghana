# Repository migration note

The canonical application implementation in this source package is Java, built with Maven and JavaFX. The old GitHub default branch previously contained a Node.js/Express scaffold (`server.js`, `package.json`, `package-lock.json`, `node_modules/`, and JavaScript service/controller/route folders). Those files are not the application source represented by this package.

When applying this package to the GitHub repository, replace the old Node/Express project files rather than merging both application structures. Keep the `.git` directory so the repository history is preserved, but remove the old tracked Node files from the branch. Do not copy `.env`, `.idea/`, or `target/` into GitHub.

The JavaFX map is intentionally delivered as `src/main/resources/maps/ghana-map.html`; its embedded HTML/CSS/JavaScript is a WebView resource used by the Java desktop application. It is not a Node.js backend and does not make this a JavaScript application.

Recommended repository summary:

> FloodAct Ghana is a Java 25+/JavaFX desktop flood-intelligence and early-warning decision-support workspace, with local SQLite storage and optional Copernicus, SNAP, GDAL, PostGIS and alert-provider integrations.

Before merging this package into `main`, run the GitHub Actions workflow and confirm the build/test job passes. Full provider, Windows speech, geospatial processing and operational safety checks still require their respective target environments.
