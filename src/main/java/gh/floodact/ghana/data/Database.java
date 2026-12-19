package gh.floodact.ghana.data;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Local SQLite by default, with an optional direct PostgreSQL/PostGIS runtime. */
public final class Database {
    private final Path file;
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final boolean postgres;

    /** Backwards-compatible constructor used by local SQLite tests and local-only tooling. */
    public Database(Path dataDirectory) throws Exception {
        Files.createDirectories(dataDirectory);
        file = dataDirectory.resolve("floodact-local.db");
        jdbcUrl = "jdbc:sqlite:" + file.toAbsolutePath();
        username = ""; password = ""; postgres = false;
        Class.forName("org.sqlite.JDBC");
    }

    /** Uses PostGIS when a JDBC URL is configured; otherwise starts a self-contained SQLite workspace. */
    public Database(gh.floodact.ghana.core.AppConfig config) throws Exception {
        Files.createDirectories(config.dataDirectory());
        postgres = config.postgresConfigured();
        username = config.postgresUser(); password = config.postgresPassword();
        if (postgres) {
            String url = config.postgresUrl();
            if (!url.startsWith("jdbc:postgresql:")) throw new IllegalArgumentException("FLOODACT_POSTGRES_URL must be a jdbc:postgresql URL.");
            if (username == null || username.isBlank() || password == null || password.isBlank())
                throw new IllegalArgumentException("PostGIS mode needs FLOODACT_POSTGRES_USER and FLOODACT_POSTGRES_PASSWORD as well as FLOODACT_POSTGRES_URL. Remove the URL to use local SQLite.");
            jdbcUrl = url;
            file = null;
            Class.forName("org.postgresql.Driver");
        } else {
            file = config.dataDirectory().resolve("floodact-local.db");
            jdbcUrl = "jdbc:sqlite:" + file.toAbsolutePath();
            Class.forName("org.sqlite.JDBC");
        }
    }

    public synchronized void initialize() throws Exception {
        String resource = postgres ? "/schema-postgres.sql" : "/schema-sqlite.sql";
        String schema;
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("Database schema resource is missing: " + resource);
            schema = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            if (!postgres) statement.execute("PRAGMA journal_mode=WAL");
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) statement.execute(sql);
            }
        }
        seedDemoDataOnce();
    }

    public Connection connect() throws Exception {
        Connection connection = postgres
                ? DriverManager.getConnection(jdbcUrl, username, password)
                : DriverManager.getConnection(jdbcUrl);
        if (!postgres) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys=ON");
                statement.execute("PRAGMA busy_timeout=7000");
                statement.execute("PRAGMA synchronous=NORMAL");
            }
        } else {
            try (Statement statement = connection.createStatement()) { statement.execute("SET TIME ZONE 'UTC'"); }
        }
        return connection;
    }

    private void seedDemoDataOnce() throws Exception {
        try (Connection c = connect()) {
            try (PreparedStatement p = c.prepareStatement("SELECT meta_value FROM app_meta WHERE meta_key='demo_seed_v1'")) {
                try (ResultSet r = p.executeQuery()) { if (r.next()) return; }
            }
            c.setAutoCommit(false);
            String t = Instant.now().minus(3, ChronoUnit.HOURS).toString();
            try (PreparedStatement p = c.prepareStatement("INSERT INTO incidents(title,region,district,community,latitude,longitude,severity,status,source,description,occurred_at,is_demo) VALUES(?,?,?,?,?,?,?,'OPEN','DEMO ONLY',?,?,1)")) {
                addIncident(p,"Synthetic rainfall accumulation record","Greater Accra","Accra Metropolitan","Korle Gonno",5.535,-0.220,"MODERATE","Sample training record only. No live rainfall sensor is connected.",t);
                addIncident(p,"Synthetic river-level observation","Ashanti","Kumasi Metropolitan","Aboabo",6.680,-1.595,"LOW","Sample training record only. No river gauge is connected.",t);
                addIncident(p,"Synthetic drainage concern","Central","Cape Coast Metropolitan","Abura",5.105,-1.246,"HIGH","Sample training record only. This is not a verified incident.",t);
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO hotspots(name,region,district,community,latitude,longitude,capacity,water_risk,access_status,verification_status,source,notes,is_demo) VALUES(?,?,?,?,?,?,?,'UNKNOWN','UNKNOWN','UNVERIFIED','DEMO ONLY',?,1)")) {
                p.setString(1,"Illustrative assembly point");p.setString(2,"Greater Accra");p.setString(3,"Accra Metropolitan");p.setString(4,"Ridge");p.setDouble(5,5.565);p.setDouble(6,-0.205);p.setInt(7,150);p.setString(8,"Illustrative location only. Not a recommended shelter; field and authority verification required.");p.executeUpdate();
                p.setString(1,"Illustrative school compound");p.setString(2,"Ashanti");p.setString(3,"Kumasi Metropolitan");p.setString(4,"Adum");p.setDouble(5,6.692);p.setDouble(6,-1.624);p.setInt(7,300);p.setString(8,"Illustrative location only. No safety, access, structural or capacity assessment has been performed.");p.executeUpdate();
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO field_reports(reporter,contact,region,district,community,latitude,longitude,report_type,description,confidence,captured_at,sync_status,is_demo) VALUES(?,?,?,?,?,?,?,?,?,?,?,'DEMO',1)")) {
                p.setString(1,"Demo field volunteer");p.setString(2,"");p.setString(3,"Greater Accra");p.setString(4,"Accra Metropolitan");p.setString(5,"Korle Gonno");p.setDouble(6,5.535);p.setDouble(7,-0.220);p.setString(8,"WATERLOGGING");p.setString(9,"Synthetic sample report for interface demonstration.");p.setString(10,"LOW");p.setString(11,t);p.executeUpdate();
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO app_meta(meta_key,meta_value) VALUES('demo_seed_v1','done')")) { p.executeUpdate(); }
            c.commit();
        }
    }

    private static void addIncident(PreparedStatement p,String title,String region,String district,String community,
                                    double lat,double lon,String severity,String description,String time)throws Exception{
        p.setString(1,title);p.setString(2,region);p.setString(3,district);p.setString(4,community);p.setDouble(5,lat);p.setDouble(6,lon);p.setString(7,severity);p.setString(8,description);p.setString(9,time);p.executeUpdate();
    }

    public Path file() { return file; }
    public boolean isPostgres() { return postgres; }
    public String description() { return postgres ? "PostgreSQL + PostGIS (configured JDBC endpoint)" : file.toString(); }

    /** Creates a consistent snapshot (SQLite VACUUM INTO or PostgreSQL pg_dump). */
    public synchronized Path backupTo(Path target) throws Exception {
        if (target == null) throw new IllegalArgumentException("Choose a backup destination.");
        Path destination = target.toAbsolutePath().normalize();
        Files.createDirectories(destination.getParent());
        if (!postgres && destination.equals(file.toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("The backup destination cannot be the live database file.");
        }
        Path temporary = destination.resolveSibling(destination.getFileName() + ".snapshot-" + java.util.UUID.randomUUID());
        Path log = destination.resolveSibling(destination.getFileName() + ".pgdump.log");
        try {
            if (postgres) {
                ProcessBuilder builder = new ProcessBuilder("pg_dump", "--format=custom", "--no-owner", "--no-privileges",
                        "--username=" + username, "--file=" + temporary, jdbcUrl.substring("jdbc:".length()));
                if (password != null && !password.isBlank()) builder.environment().put("PGPASSWORD", password);
                Process process = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
                if (!process.waitFor(120, java.util.concurrent.TimeUnit.MINUTES)) {
                    process.destroyForcibly(); process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
                    throw new IllegalStateException("pg_dump timed out. Inspect " + log);
                }
                if (process.exitValue() != 0) throw new IllegalStateException("pg_dump failed with exit code " + process.exitValue() + ". Inspect " + log);
            } else {
                String escaped = temporary.toString().replace("'", "''");
                try (Connection c = connect(); Statement s = c.createStatement()) { s.execute("VACUUM INTO '" + escaped + "'"); }
            }
            if (!Files.isRegularFile(temporary) || Files.size(temporary) == 0) {
                throw new IllegalStateException("The database tool did not create a non-empty backup.");
            }
            try {
                Files.move(temporary, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temporary, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return destination;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
