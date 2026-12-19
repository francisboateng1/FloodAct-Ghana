# Deployment and provider configuration

FloodAct is currently a JavaFX desktop workspace. The checklist below prepares its external data and processing integrations; it does not turn the desktop application into a multi-user hosted service. A production agency deployment still needs identity and role controls, central hosting, encrypted transport/storage, backup/restore drills, monitoring, support procedures and operational validation.

## 1. Local secrets and configuration

1. Copy `.env.example` to `.env` in the project root.
2. Fill in only the providers you have actually registered for. Leave unused values blank.
3. Keep `.env` private. It is ignored by Git. Never commit it, attach it to bug reports, or place credentials in Java source, `floodact.properties`, screenshots or logs.
4. OS environment variables take precedence over `.env`. The application reads `.env` from its working directory; the supplied Windows launcher and IntelliJ run configuration use the project root.
5. Restart FloodAct after changing provider values. The System Settings readiness table reports local configuration, not a successful remote service test.

## 2. Copernicus Data Space Ecosystem (CDSE)

- Create and verify an account in the Copernicus Data Space Ecosystem.
- Set `FLOODACT_CDSE_USERNAME` and `FLOODACT_CDSE_PASSWORD` in `.env` or the operating-system environment.
- The Sentinel-1 catalogue query is public and does not require credentials. Full SAFE product download uses the CDSE identity token endpoint and requires account authentication and product access.
- Run a narrow catalogue search first, inspect product metadata and acquisition time, then download one product to validate the account and network. Large SAFE products can take substantial time and disk space.
- A quicklook is an optional provider preview. It is not a flood classification. Satellite acquisitions are periodic and published with latency; FloodAct does not receive continuous satellite video.

Official documentation: https://documentation.dataspace.copernicus.eu/APIs/OData.html

## 3. ESA SNAP GPT

Here, **GPT means ESA SNAP Graph Processing Tool**, not a generative AI or ChatGPT API. Install ESA SNAP on the workstation and verify its `gpt` executable from a terminal. Set these values in `.env`:

```dotenv
FLOODACT_SNAP_GPT=C:/Program Files/esa-snap/bin/gpt.exe
FLOODACT_SNAP_GRAPH=
```

Leave `FLOODACT_SNAP_GRAPH` blank to use the bundled `s1-grd-preprocess.xml` copied into the FloodAct data directory, or set it to a reviewed custom graph. On first launch, the bundled graph is installed at `~/.floodact-ghana/graphs/s1-grd-preprocess.xml` (Windows equivalent under the user profile). Do not overwrite a locally reviewed graph automatically.

The Settings screen now checks whether the GPT executable and graph file can be found. A positive path check is not a successful processing test: run SNAP on a representative Sentinel-1 SAFE product, inspect the `.snap.log`, and validate the resulting GeoTIFF, CRS, bands, nodata and geolocation before interpreting it.

## 4. GDAL

Install a compatible GDAL distribution and ensure `gdal_calc.py` and `gdal_polygonize.py` are on `PATH`, or set `FLOODACT_GDAL_CALC` and `FLOODACT_GDAL_POLYGONIZE` to their full paths. On Windows, use a GDAL installation whose Python bindings and Python interpreter match. Verify that GeoTIFF and GeoPackage drivers are available. Validate pixel alignment, CRS, nodata, units and permanent-water/slope masks before use.

## 5. Database and alert channels

SQLite is the default local store. Optional PostGIS uses `FLOODACT_POSTGRES_URL`, `FLOODACT_POSTGRES_USER` and `FLOODACT_POSTGRES_PASSWORD`; switching databases does not migrate or synchronize existing SQLite records. Twilio and signed webhook settings are optional and should only be configured after sender/recipient permissions, partner security, callbacks and human authorization procedures are agreed. Do not automate public emergency warnings without a responsible operator's approval.

## 6. What is not configured by SNAP GPT

SNAP GPT is a geospatial processing command-line program. It does not provide a language model, conversational reasoning or natural-language access to OpenAI. The current voice assistant is a local deterministic command interpreter and speaks about the local records it can access. Do not add an `OPENAI_API_KEY` expecting it to activate an AI chatbot; that provider integration is not implemented in this desktop release.

## 7. Go-live gate

Before operational use, require all of the following: Maven tests and JavaFX launch pass on the target JDK; repeated voice turns work with the target microphone and audio device; map basemap and record filters are visually reviewed; CDSE catalogue and authenticated SAFE download are tested; SNAP and GDAL run on representative products; all detections are independently validated; database backup restoration is demonstrated; alert routing is tested with non-emergency recipients; and the responsible agency approves operating procedures. Until then, label the deployment as a pilot/test workspace.
