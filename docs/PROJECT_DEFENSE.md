# Project defense notes

## Problem
Communities and response teams can receive flood-related information from different sources: field observations, satellite products, local records and infrastructure reports. Without a consistent workflow, data can be difficult to compare, trace or hand over.

## Proposed contribution
FloodAct Ghana provides a modular Java desktop workspace for collecting, reviewing and organising this evidence. It combines local incident and field-report capture, Sentinel-1 catalogue access, a configurable preprocessing workflow, exploratory candidate-mask generation, candidate-place review, transparent triage and human-authorised communication adapters.

## Design decisions
- Java is the primary implementation language; JavaFX provides the desktop presentation.
- SQLite makes the academic/local build runnable without a database server. An optional PostGIS runtime and local Docker Compose service demonstrate the spatial database path; switching modes does not migrate or replicate records.
- Copernicus OData is used for catalogue search; SNAP and GDAL are invoked as controlled external processing tools.
- Potential water is kept separate from confirmed flood events.
- Candidate places and road routes are never automatically described as safe.
- Public communication requires a named human authorisation step.
- Demo records are marked and excluded from triage; resolved and duplicate incidents are also excluded from active incident triage.

## What can be demonstrated today
- Launch local workspace and inspect seeded synthetic records.
- Add an incident and field report; update incident status.
- Add a candidate place and record a reviewer decision.
- Search Sentinel-1 products through CDSE when internet is available.
- Download a product when valid CDSE credentials are configured.
- Run SNAP/GDAL after installing and configuring those tools.
- Draft, authorise and submit a test alert to configured providers with explicit confirmation.
- Run local risk triage, view audit history, export CSV and back up SQLite.

## What must not be claimed
Do not claim that this archive is a nationwide deployed service, that Ghana regions are monitored live, that flood footprints are scientifically validated, that shelter locations are certified safe, that routes are flood-safe, or that a message is delivered merely because an API request succeeded. Explain the data, authority and field-validation steps needed to move from an academic prototype to an operational service.
