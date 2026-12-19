# FloodAct Ghana — a day in the life

This narrative describes the intended operator workflow. It is a design scenario, not a claim that any live sensor, agency or community is currently connected.

## 06:00 — readiness check

A duty analyst opens FloodAct Ghana, confirms the local database is available, checks the integration-readiness panel and reviews yesterday's audit log. Demo samples are clearly marked and excluded from triage. The analyst confirms the time window and data sources that will be used for the day's work.

## 07:00 — observations arrive

A field coordinator calls in a drainage blockage and standing-water observation. The analyst creates an incident record with location, time, evidence source and confidence notes. A second report arrives from a community volunteer and is captured in the field-report module. When the laptop is offline, the report remains in the local SQLite store and can be exported later; this prototype does not yet synchronize automatically.

## 09:00 — satellite review

The analyst searches Sentinel-1 metadata over Ghana for the relevant dates, checks the footprint and product type, then downloads a selected product. The product and acquisition metadata are retained. The analyst checks whether the acquisition time is actually relevant to the reported event; the system does not pretend Sentinel-1 is a continuous sensor.

## 11:00 — processing and interpretation

SNAP preprocesses the GRD product. The analyst reviews the log, calibrated dB raster, orbit direction and terrain correction. GDAL creates an exploratory low-backscatter candidate mask, with permanent-water and slope exclusions when suitable reference layers are available. The analyst compares the output with prior scenes, topography and field reports. A candidate polygon is not labelled a confirmed flood until independent review supports that conclusion.

## 13:00 — candidate location review

A local assembly point is entered into the register and remains UNVERIFIED. A reviewer records the evidence needed for structural, elevation, capacity and access checks. The map helps locate the candidate relative to local records, but the map does not certify the site as safe.

## 15:00 — communication decision

The team prepares a draft community message. The authorising officer verifies the incident, target area, timing, wording and appropriate audience. Only after that human decision is entered can an operator submit the message to a configured SMS, voice or partner webhook provider. The provider's acceptance receipt is retained; a delivery callback or community acknowledgement must be checked separately.

## 17:00 — handover

The analyst exports the day's records, creates a database backup and records unresolved issues. The next shift can see which reports are new, which incidents are under review, which products were processed and which messages have only been submitted to providers. The analyst can also review monthly historical counts and filter locally reported rainfall, river-level and drainage observations without mistaking them for automated sensor feeds.

## Intended outcome

The value of FloodAct Ghana is not a dramatic dashboard. It is a traceable workflow that makes evidence, uncertainty, human authority and follow-up visible—so decisions can be challenged, improved and audited.
