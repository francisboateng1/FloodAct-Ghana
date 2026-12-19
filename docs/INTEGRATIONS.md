# Integration guide

## Copernicus Data Space

The application uses the official OData Products endpoint and the documented `OData.CSC.Intersects` function to scope Sentinel-1 catalogue results to an approximate Ghana polygon. Product downloads use the CDSE identity token endpoint and `/Products(<id>)/$value`. Catalogue queries are public; downloads need account authentication and product access. Current CDSE documentation: https://documentation.dataspace.copernicus.eu/APIs/OData.html

The connector currently requests the first 100 products for the selected time window and expands the product Assets metadata. Where CDSE exposes a QUICKLOOK image asset, FloodAct can fetch and preview that provider-supplied browse snapshot. A quicklook is a lower-resolution product preview, not a classified flood extent; not every acquisition exposes one. A very broad time range can therefore be truncated. Narrow the date range when conducting analysis. Review acquisition mode, polarization, product type, orbit direction, processing baseline, incidence angle and footprint before combining scenes. Sentinel acquisitions are periodic and product publication has latency: this is not a continuous live-video feed.

## SNAP

The graph is copied on first launch to the local data directory so the operator can inspect or replace it. The processor executes the configured GPT binary and passes `input` and `output` graph parameters. Check the `.snap.log` file if GPT returns an error. DEM/orbit downloads, SNAP toolbox versions, graph nodes and installed operators may vary; validate before using a graph for research results.

## GDAL

`gdal_calc.py` creates a byte mask using a user-selected dB threshold. It can optionally remove pixels labelled as permanent water and apply a slope threshold. The permanent-water reference is expected to use 1 for permanent water, 0 for other areas. The slope raster must be in degrees and correctly aligned to the SAR raster. Validate CRS, nodata, pixel alignment, resolution and band selection before processing. The app then uses `gdal_polygonize.py` to create GeoPackage polygons from DN=1. On Windows, a configured `.py` command is launched with `python`; ensure Python and the GDAL Python bindings are available in the same environment. `gdal_polygonize` is distributed as a Python utility in standard GDAL installations.

## Twilio

SMS uses the Messages endpoint. Automated voice uses the Calls endpoint with inline TwiML. Only `AUTHORISED` alert records are accepted by the adapter. Configure approved sender numbers, recipient permission, destination-country support, rate limits, account balance and callbacks before use. Twilio API references:
- https://www.twilio.com/docs/messaging/api/message-resource
- https://www.twilio.com/docs/voice/api/call-resource

The voice integration speaks a short approved announcement. It is not an IVR with keypad menus, caller verification, acknowledgement recording or escalation workflows.

## Road-route geometry (OSRM)

`OsrmRouteClient` can request a driving-route geometry and estimated distance/time. It does not verify flooded road segments, bridges, closures, road condition, water depth or real-time passability. No hazard-verifier implementation is bundled and there is no route-planning control in the desktop UI. The current result is therefore `UNVERIFIED`; do not use it for evacuation. A future verifier must inspect every route segment with sufficiently recent, authoritative hazard and closure data, fail closed on gaps, and still require human review.

## Signed partner webhook

The app sends JSON over HTTPS and includes `X-FloodAct-Signature: sha256=<hex HMAC-SHA256>`. The partner must compute the HMAC over the exact request body, compare signatures safely, deduplicate by `alertId`, authenticate its own users, return a useful acknowledgement and define retry/incident operations. The desktop app does not deploy the partner's server or infrastructure.

## PostgreSQL + PostGIS

The runtime repository supports SQLite (default) or PostgreSQL/PostGIS (optional). When the three `FLOODACT_POSTGRES_*` values are provided, `Database` selects the PostgreSQL JDBC driver and initializes `schema-postgres.sql`. A local PostGIS service is described in the root `docker-compose.yml`; the `database/postgis-schema.sql` script mirrors the runtime DDL for manual inspection/deployment.

This database switch is not a data migration: records remain in the database where they were created. There is no automatic SQLite-to-PostGIS replication, multi-user identity, role-based permissions, central synchronization, or production migration framework. A shared agency deployment still needs those controls, encrypted personal-data handling, backups/restore drills, access policies, operations monitoring and field validation.
