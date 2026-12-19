PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS app_meta (
  meta_key TEXT PRIMARY KEY,
  meta_value TEXT NOT NULL,
  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS incidents (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  title TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude REAL,
  longitude REAL,
  severity TEXT NOT NULL CHECK(severity IN ('LOW','MODERATE','HIGH','CRITICAL')),
  status TEXT NOT NULL DEFAULT 'OPEN' CHECK(status IN ('OPEN','UNDER_REVIEW','RESOLVED','DUPLICATE')),
  source TEXT NOT NULL,
  description TEXT NOT NULL,
  occurred_at TEXT NOT NULL,
  is_demo INTEGER NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS field_reports (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  reporter TEXT NOT NULL,
  contact TEXT,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude REAL,
  longitude REAL,
  report_type TEXT NOT NULL,
  description TEXT NOT NULL,
  confidence TEXT NOT NULL CHECK(confidence IN ('LOW','MEDIUM','HIGH')),
  captured_at TEXT NOT NULL,
  sync_status TEXT NOT NULL DEFAULT 'LOCAL' CHECK(sync_status IN ('LOCAL','QUEUED','SYNCED','DEMO')),
  is_demo INTEGER NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS hotspots (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  community TEXT NOT NULL,
  latitude REAL NOT NULL,
  longitude REAL NOT NULL,
  capacity INTEGER CHECK(capacity IS NULL OR capacity > 0),
  water_risk TEXT NOT NULL DEFAULT 'UNKNOWN',
  access_status TEXT NOT NULL DEFAULT 'UNKNOWN',
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED' CHECK(verification_status IN ('UNVERIFIED','UNDER_REVIEW','VERIFIED','REJECTED')),
  source TEXT NOT NULL,
  notes TEXT NOT NULL,
  verified_by TEXT,
  verified_at TEXT,
  is_demo INTEGER NOT NULL DEFAULT 0 CHECK(is_demo IN (0,1)),
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS acquisitions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  product_id TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  platform TEXT NOT NULL,
  product_type TEXT NOT NULL,
  sensing_start TEXT NOT NULL,
  content_bytes INTEGER NOT NULL DEFAULT 0,
  local_path TEXT,
  source TEXT NOT NULL DEFAULT 'COPERNICUS',
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS alerts (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  title TEXT NOT NULL,
  region TEXT NOT NULL,
  district TEXT NOT NULL,
  severity TEXT NOT NULL CHECK(severity IN ('LOW','MODERATE','HIGH','CRITICAL')),
  message TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'DRAFT' CHECK(status IN ('DRAFT','AUTHORISED','CANCELLED')),
  authorised_by TEXT,
  delivery_state TEXT NOT NULL DEFAULT 'NOT_SENT' CHECK(delivery_state IN ('NOT_SENT','SUBMISSION_IN_PROGRESS','SUBMITTED_TO_PROVIDER','SUBMISSION_UNCONFIRMED')),
  recipient TEXT,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
  authorised_at TEXT,
  state_updated_at TEXT
);

CREATE TABLE IF NOT EXISTS audit_log (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  actor TEXT NOT NULL,
  action TEXT NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT,
  details TEXT NOT NULL,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS app_settings (
  setting_key TEXT PRIMARY KEY,
  setting_value TEXT NOT NULL,
  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_incidents_region ON incidents(region);
CREATE INDEX IF NOT EXISTS idx_incidents_time ON incidents(occurred_at);
CREATE INDEX IF NOT EXISTS idx_incidents_severity ON incidents(severity);
CREATE INDEX IF NOT EXISTS idx_reports_region_time ON field_reports(region,captured_at);
CREATE INDEX IF NOT EXISTS idx_reports_sync ON field_reports(sync_status);
CREATE INDEX IF NOT EXISTS idx_hotspots_region ON hotspots(region);
CREATE INDEX IF NOT EXISTS idx_hotspots_verification ON hotspots(verification_status);
CREATE INDEX IF NOT EXISTS idx_alerts_status ON alerts(status);
CREATE INDEX IF NOT EXISTS idx_audit_time ON audit_log(created_at);
