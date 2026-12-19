-- FloodAct Ghana PostGIS schema shared by the desktop runtime and manual deployment.
-- Run as a database role allowed to create the PostGIS extension.
-- Desktop PostGIS mode uses the same logical tables as SQLite and adds spatial columns/indexes.

-- FloodAct Ghana PostgreSQL/PostGIS runtime schema.
-- Compatible columns support the desktop repository. Spatial columns and indexes are native PostGIS.
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS app_meta (
  meta_key TEXT PRIMARY KEY,
  meta_value TEXT NOT NULL,
  updated_at TEXT NOT NULL DEFAULT (now()::text)
);

CREATE TABLE IF NOT EXISTS communities (
  id BIGSERIAL PRIMARY KEY,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community_name TEXT NOT NULL,
  population_estimate INTEGER CHECK (population_estimate IS NULL OR population_estimate >= 0),
  centroid GEOMETRY(POINT,4326),
  source_name TEXT,
  source_date DATE,
  UNIQUE(region,district,community_name)
);

CREATE TABLE IF NOT EXISTS incidents (
  id BIGSERIAL PRIMARY KEY,
  title TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude DOUBLE PRECISION,
  longitude DOUBLE PRECISION,
  location GEOMETRY(POINT,4326) GENERATED ALWAYS AS (
    CASE WHEN latitude IS NULL OR longitude IS NULL THEN NULL::geometry
         ELSE ST_SetSRID(ST_MakePoint(longitude,latitude),4326) END
  ) STORED,
  severity TEXT NOT NULL CHECK(severity IN ('LOW','MODERATE','HIGH','CRITICAL')),
  status TEXT NOT NULL DEFAULT 'OPEN' CHECK(status IN ('OPEN','UNDER_REVIEW','RESOLVED','DUPLICATE')),
  source TEXT NOT NULL,
  description TEXT NOT NULL,
  occurred_at TEXT NOT NULL,
  is_demo SMALLINT NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK ((latitude IS NULL AND longitude IS NULL) OR (latitude BETWEEN 4.5 AND 11.5 AND longitude BETWEEN -3.6 AND 1.5))
);

CREATE TABLE IF NOT EXISTS field_reports (
  id BIGSERIAL PRIMARY KEY,
  reporter TEXT NOT NULL,
  contact TEXT,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude DOUBLE PRECISION,
  longitude DOUBLE PRECISION,
  location GEOMETRY(POINT,4326) GENERATED ALWAYS AS (
    CASE WHEN latitude IS NULL OR longitude IS NULL THEN NULL::geometry
         ELSE ST_SetSRID(ST_MakePoint(longitude,latitude),4326) END
  ) STORED,
  report_type TEXT NOT NULL,
  description TEXT NOT NULL,
  confidence TEXT NOT NULL CHECK(confidence IN ('LOW','MEDIUM','HIGH')),
  captured_at TEXT NOT NULL,
  sync_status TEXT NOT NULL DEFAULT 'LOCAL' CHECK(sync_status IN ('LOCAL','QUEUED','SYNCED','DEMO')),
  is_demo SMALLINT NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK ((latitude IS NULL AND longitude IS NULL) OR (latitude BETWEEN 4.5 AND 11.5 AND longitude BETWEEN -3.6 AND 1.5))
);

CREATE TABLE IF NOT EXISTS hotspots (
  id BIGSERIAL PRIMARY KEY,
  name TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude DOUBLE PRECISION NOT NULL,
  longitude DOUBLE PRECISION NOT NULL,
  location GEOMETRY(POINT,4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitude,latitude),4326)) STORED,
  capacity INTEGER CHECK(capacity IS NULL OR capacity > 0),
  water_risk TEXT NOT NULL DEFAULT 'UNKNOWN',
  access_status TEXT NOT NULL DEFAULT 'UNKNOWN',
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED' CHECK(verification_status IN ('UNVERIFIED','UNDER_REVIEW','VERIFIED','REJECTED')),
  source TEXT NOT NULL,
  notes TEXT NOT NULL,
  verified_by TEXT,
  verified_at TEXT,
  is_demo SMALLINT NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK(latitude BETWEEN 4.5 AND 11.5 AND longitude BETWEEN -3.6 AND 1.5)
);

CREATE TABLE IF NOT EXISTS acquisitions (
  id BIGSERIAL PRIMARY KEY,
  product_id TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  platform TEXT NOT NULL,
  product_type TEXT NOT NULL,
  sensing_start TEXT NOT NULL,
  content_bytes BIGINT NOT NULL DEFAULT 0 CHECK(content_bytes >= 0),
  local_path TEXT,
  source TEXT NOT NULL DEFAULT 'COPERNICUS',
  footprint GEOMETRY(MULTIPOLYGON,4326),
  checksum_sha256 TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS alerts (
  id BIGSERIAL PRIMARY KEY,
  title TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  severity TEXT NOT NULL CHECK(severity IN ('LOW','MODERATE','HIGH','CRITICAL')),
  message TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'DRAFT' CHECK(status IN ('DRAFT','AUTHORISED','CANCELLED')),
  authorised_by TEXT,
  delivery_state TEXT NOT NULL DEFAULT 'NOT_SENT' CHECK(delivery_state IN ('NOT_SENT','SUBMISSION_IN_PROGRESS','SUBMITTED_TO_PROVIDER','SUBMISSION_UNCONFIRMED')),
  recipient TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  authorised_at TEXT,
  state_updated_at TEXT
);

CREATE TABLE IF NOT EXISTS alert_deliveries (
  id BIGSERIAL PRIMARY KEY,
  alert_id BIGINT NOT NULL REFERENCES alerts(id),
  provider TEXT NOT NULL,
  channel TEXT NOT NULL CHECK(channel IN ('SMS','VOICE','WEBHOOK','RADIO','PUBLIC_ADDRESS')),
  destination_reference TEXT,
  provider_message_id TEXT,
  submission_state TEXT NOT NULL,
  delivery_state TEXT NOT NULL DEFAULT 'UNKNOWN',
  provider_receipt JSONB NOT NULL DEFAULT '{}'::jsonb,
  submitted_at TIMESTAMPTZ,
  delivered_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(provider,provider_message_id)
);

CREATE TABLE IF NOT EXISTS processing_runs (
  id BIGSERIAL PRIMARY KEY,
  product_id TEXT REFERENCES acquisitions(product_id),
  algorithm_name TEXT NOT NULL,
  algorithm_version TEXT,
  graph_checksum TEXT,
  parameters JSONB NOT NULL DEFAULT '{}'::jsonb,
  status TEXT NOT NULL CHECK(status IN ('QUEUED','RUNNING','SUCCEEDED','FAILED','CANCELLED')),
  output_uri TEXT,
  log_uri TEXT,
  started_at TIMESTAMPTZ,
  finished_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS hazard_areas (
  id BIGSERIAL PRIMARY KEY,
  processing_run_id BIGINT REFERENCES processing_runs(id),
  geometry GEOMETRY(MULTIPOLYGON,4326) NOT NULL,
  classification TEXT NOT NULL CHECK(classification IN ('POTENTIAL_WATER','REVIEWED_FLOOD','CONFIRMED_FLOOD','EXCLUDED')),
  confidence NUMERIC(5,4) CHECK(confidence IS NULL OR (confidence >= 0 AND confidence <= 1)),
  valid_from TIMESTAMPTZ,
  valid_to TIMESTAMPTZ,
  evidence JSONB NOT NULL DEFAULT '{}'::jsonb,
  review_status TEXT NOT NULL DEFAULT 'UNREVIEWED' CHECK(review_status IN ('UNREVIEWED','UNDER_REVIEW','APPROVED','REJECTED')),
  reviewed_by TEXT,
  reviewed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS road_segments (
  id BIGSERIAL PRIMARY KEY,
  source_id TEXT,
  name TEXT,
  road_class TEXT,
  geometry GEOMETRY(LINESTRING,4326) NOT NULL,
  closure_state TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK(closure_state IN ('OPEN','CLOSED','RESTRICTED','UNKNOWN')),
  flood_state TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK(flood_state IN ('CLEAR','AFFECTED','UNKNOWN')),
  observed_at TIMESTAMPTZ,
  source_name TEXT,
  source_reference TEXT
);

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key TEXT PRIMARY KEY,
  setting_value TEXT NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS audit_log (
  id BIGSERIAL PRIMARY KEY,
  actor TEXT NOT NULL,
  action TEXT NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT,
  details TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_incidents_region ON incidents(region);
CREATE INDEX IF NOT EXISTS idx_incidents_time ON incidents(occurred_at);
CREATE INDEX IF NOT EXISTS idx_incidents_severity ON incidents(severity);
CREATE INDEX IF NOT EXISTS idx_incidents_location ON incidents USING GIST(location);
CREATE INDEX IF NOT EXISTS idx_reports_region_time ON field_reports(region,captured_at);
CREATE INDEX IF NOT EXISTS idx_reports_location ON field_reports USING GIST(location);
CREATE INDEX IF NOT EXISTS idx_reports_sync ON field_reports(sync_status);
CREATE INDEX IF NOT EXISTS idx_hotspots_region ON hotspots(region);
CREATE INDEX IF NOT EXISTS idx_hotspots_verification ON hotspots(verification_status);
CREATE INDEX IF NOT EXISTS idx_hotspots_location ON hotspots USING GIST(location);
CREATE INDEX IF NOT EXISTS idx_acquisitions_sensing ON acquisitions(sensing_start DESC);
CREATE INDEX IF NOT EXISTS idx_alerts_status ON alerts(status);
CREATE INDEX IF NOT EXISTS idx_audit_time ON audit_log(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_hazard_geometry ON hazard_areas USING GIST(geometry);
CREATE INDEX IF NOT EXISTS idx_roads_geometry ON road_segments USING GIST(geometry);
CREATE INDEX IF NOT EXISTS idx_communities_centroid ON communities USING GIST(centroid);
