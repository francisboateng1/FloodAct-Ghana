# Operator guide

## Start of a work session

1. Open FloodAct and read the DEMO ONLY banner.
2. Confirm the local database is available under System settings.
3. Recheck the integration readiness table. A `PATHS SET` or `CREDENTIALS SET` state is not a successful external test.
4. Confirm all observations have a source, location, timestamp and confidence/evidence note.
5. Keep demo samples out of operational reports and public messages.

## Record an incident

Open Incident register → Record incident. Enter the administrative location and evidence. Enter both coordinates or neither. The coordinates are checked against an approximate Ghana bounding box. Use `OPEN`, `UNDER_REVIEW`, `RESOLVED` or `DUPLICATE` as the record is reviewed.

## Capture a community report

Open Community reports → Capture report. Reporter, region, district, community and description are required. Coordinates are optional but must be entered as a pair. The record is saved locally with `LOCAL` sync state. No central office receives it until a future sync service is implemented.

## Review a candidate place

Open Safe-place candidates → Add candidate or Review selected. A new location is automatically `UNVERIFIED`. A local user may add a review decision only with a named reviewer and evidence notes. The `VERIFIED` value in this desktop register is not a national certification, safety guarantee or live evacuation recommendation.

## Satellite acquisition

1. Select a date range and search.
2. Check product name, sensing time and product type.
3. Download only when needed and when credentials/disk capacity are ready.
4. Keep the original product under the local `products` directory.

Sentinel-1 acquisition is periodic. A search result does not mean a new image is being captured continuously or that a flood has been detected.

## Processing lab

Use the downloaded Sentinel-1 ZIP as input to SNAP. The local graph is a GRD preprocessing starting point. Inspect the SNAP log and output raster. Then select the calibrated dB raster for GDAL candidate extraction. Add a permanent-water mask and slope raster only if you know their encoding, projection, resolution and alignment. Inspect the GeoTIFF and GeoPackage in a GIS before interpretation.

Do not use low backscatter alone to announce a flood. Urban geometry, radar shadow, roughness, vegetation, permanent water, tide/seasonality, incidence angle and preprocessing differences can create false positives or false negatives.

## Road-route geometry boundary

The included OSRM adapter is an integration foundation only; this desktop UI does not offer an evacuation route planner. A geometry result without complete, current flood and closure checks is `UNVERIFIED`. Never use road geometry alone to direct people during a flood.

## Alerts

- Drafting saves a message only.
- Authorisation requires a named person and a second confirmation.
- SMS/voice/webhook buttons become available only when the provider is configured and the record is authorised.
- Check the target geography, language, time, source, recipient list and approved wording before submitting.
- A successful HTTP response is a provider submission receipt, not proof the message was delivered, heard, understood or acted on.
- This prototype allows one provider-channel submission attempt per alert record. Use a distinct controlled test draft for each separate channel test; do not clone public warnings to evade the safeguard. Production multi-channel fan-out and channel-specific delivery-receipt aggregation still need implementation.
- Provider fees may apply. Test only with controlled recipients and explicit permission.

## Backups and exports

Use Reports & audit to export separate UTF-8 CSV files or back up the active database. SQLite creates a consistent snapshot with `VACUUM INTO`. PostgreSQL uses `pg_dump` custom format and requires the PostgreSQL client tools on PATH. Store backups in a protected location and periodically verify that a backup can be restored. CSV is not a replacement for a database backup.
