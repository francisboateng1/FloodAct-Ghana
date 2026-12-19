# Safety, validation and deployment boundaries

## Flood inference

Sentinel-1 SAR is useful in cloudy/night conditions, but a low-backscatter threshold is not a flood model. Candidate output can contain permanent water, smooth surfaces, radar shadow, vegetation effects, urban artifacts, terrain distortions and processing artifacts. It can also miss floods in vegetated, rough or built-up areas. A credible flood workflow needs scene-specific calibration, orbit and terrain correction, co-registration, temporal reference scenes, permanent-water context, slope/DEM constraints, hydrological interpretation and field/independent validation.

The application labels threshold output as candidate water. Do not rename it to confirmed flood extent or calculate population exposure from it without validated data and method documentation.

## Safe places and routes

A candidate location is not necessarily a shelter. Verification needs structural, elevation, access, road/bridge, capacity, sanitation, disability-access, water, power, security and real-time condition assessment by responsible organisations.

OSRM can return road geometry and travel estimates. Without a complete live flood/closure verifier, the route remains `UNVERIFIED` and must not be used for evacuation. Even a configured verifier is only decision support and needs human approval.

## Alerting

The system deliberately does not convert local risk scores into public warnings. It requires explicit human authorisation. Production warning operations need approved message templates, verified source evidence, language/localisation, target-area logic, recipient permissions, accessibility, per-channel fan-out and deduplication, callbacks/delivery receipts, provider failover and documented authority. The current local prototype intentionally permits only one provider-channel attempt per alert record.

## Privacy and security

The desktop prototype has no user login or role-based access control. Anyone with access to the local machine/profile can access its records. Protect the operating-system account, disk, exports and backups. Do not enter sensitive personal details that are not needed. Store API secrets as environment variables. Before deployment, add authentication, RBAC, encryption at rest, secrets management, tamper-evident audit, retention policies, privacy notices, consent/legal basis and incident response procedures.

## Minimum validation before a field pilot

1. Agree a data-governance plan with local authorities and communities.
2. Validate Ghana administrative boundaries, roads, hydrography, DEM, settlements, exposure and shelter datasets, including provenance and update frequency.
3. Test the Copernicus query footprint against known Ghana scenes; check acquisition metadata and download checksums.
4. Validate the SNAP graph against representative Sentinel-1 GRD products from different regions, seasons, orbit directions and surface conditions.
5. Build an evaluation dataset with independently mapped flood/non-flood areas. Report precision, recall, false alarm rate, missed flood rate, spatial overlap and uncertainty.
6. Test permanent-water, terrain and temporal-change handling; validate results with ground reports and hydrological experts.
7. Test SMS/calls/webhooks with controlled test recipients, consent and delivery receipts. Verify retry, deduplication, provider outage handling and escalation.
8. Run an exercise with local emergency services and community groups. Confirm that messages are understandable, accessible, timely and attributable.
9. Load-test the central service that would receive local records, test backup restore, and document RTO/RPO and support responsibilities.
10. Have responsible Ghanaian authorities approve operational policy and warning workflows.
