package gh.floodact.ghana.core;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Map;
import java.util.HashMap;

/** Loads configuration from OS environment, a project-local .env file, and non-secret properties. OS environment wins. */
public record AppConfig(
        Path dataDirectory,
        String cdseUsername, String cdsePassword,
        String snapExecutable, String snapGraph,
        String gdalCalc, String gdalPolygonize,
        String whisperExecutable, String whisperModel, String whisperVadRms,
        String piperExecutable, String piperModel,
        String twilioAccountSid, String twilioAuthToken, String twilioFromNumber,
        String alertWebhookUrl, String alertWebhookSecret,
        String postgresUrl, String postgresUser, String postgresPassword) {

    public static AppConfig load() throws Exception {
        Map<String, String> dotEnv = loadDotEnv(Path.of(".env"));
        String userHome = System.getProperty("user.home");
        String dataSetting = env("FLOODACT_DATA_DIR", "", dotEnv);
        Path data = dataSetting.isBlank()
                ? Path.of(userHome, ".floodact-ghana")
                : Path.of(dataSetting).toAbsolutePath().normalize();
        Files.createDirectories(data);

        Properties properties = new Properties();
        Path configFile = data.resolve("floodact.properties");
        if (Files.isRegularFile(configFile)) {
            try (InputStream in = Files.newInputStream(configFile)) { properties.load(in); }
        }
        String defaultGraph = data.resolve("graphs").resolve("s1-grd-preprocess.xml").toString();
        return new AppConfig(data,
                secret("FLOODACT_CDSE_USERNAME", "", dotEnv), secret("FLOODACT_CDSE_PASSWORD", "", dotEnv),
                value("FLOODACT_SNAP_GPT", properties, "snap.gpt", "", dotEnv),
                value("FLOODACT_SNAP_GRAPH", properties, "snap.graph", defaultGraph, dotEnv),
                value("FLOODACT_GDAL_CALC", properties, "gdal.calc", "gdal_calc.py", dotEnv),
                value("FLOODACT_GDAL_POLYGONIZE", properties, "gdal.polygonize", "gdal_polygonize.py", dotEnv),
                value("FLOODACT_WHISPER_CPP", properties, "whisper.executable", "", dotEnv),
                value("FLOODACT_WHISPER_MODEL", properties, "whisper.model", "", dotEnv),
                value("FLOODACT_WHISPER_VAD_RMS", properties, "whisper.vad.rms", "430", dotEnv),
                value("FLOODACT_PIPER_EXE", properties, "piper.exe", "", dotEnv),
                value("FLOODACT_PIPER_MODEL", properties, "piper.model", "", dotEnv),
                secret("FLOODACT_TWILIO_ACCOUNT_SID", "", dotEnv), secret("FLOODACT_TWILIO_AUTH_TOKEN", "", dotEnv), secret("FLOODACT_TWILIO_FROM_NUMBER", "", dotEnv),
                secret("FLOODACT_ALERT_WEBHOOK_URL", "", dotEnv), secret("FLOODACT_ALERT_WEBHOOK_SECRET", "", dotEnv),
                value("FLOODACT_POSTGRES_URL", properties, "postgres.url", "", dotEnv),
                secret("FLOODACT_POSTGRES_USER", properties.getProperty("postgres.user", ""), dotEnv),
                secret("FLOODACT_POSTGRES_PASSWORD", "", dotEnv));
    }

    private static String value(String envKey, Properties p, String propertyKey, String fallback, Map<String, String> dotEnv) {
        String environment = System.getenv(envKey);
        if (environment == null || environment.isBlank()) environment = dotEnv.get(envKey);
        if (environment != null && !environment.isBlank()) return environment.trim();
        String property = p.getProperty(propertyKey);
        return property == null || property.isBlank() ? fallback : property.trim();
    }

    private static String secret(String envKey, String fallback, Map<String, String> dotEnv) {
        String value = System.getenv(envKey);
        if (value == null || value.isBlank()) value = dotEnv.get(envKey);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String env(String key, String fallback, Map<String, String> dotEnv) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) value = dotEnv.get(key);
        return value == null ? fallback : value.trim();
    }

    /** Loads simple KEY=VALUE entries from a project-local .env file; OS env always wins. */
    private static Map<String, String> loadDotEnv(Path file) throws Exception {
        Map<String, String> values = new HashMap<>();
        if (!Files.isRegularFile(file)) return values;
        int lineNumber = 0;
        for (String raw : Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8)) {
            lineNumber++;
            String line = raw.replace("\uFEFF", "").trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("export ")) line = line.substring(7).trim();
            int separator = line.indexOf('=');
            if (separator <= 0) throw new IllegalArgumentException("Invalid .env entry on line " + lineNumber + ". Expected KEY=VALUE.");
            String key = line.substring(0, separator).trim();
            String value = line.substring(separator + 1).trim();
            if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))))
                value = value.substring(1, value.length() - 1);
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) throw new IllegalArgumentException("Invalid .env variable name on line " + lineNumber + ".");
            values.put(key, value);
        }
        return values;
    }

    public boolean cdseConfigured() { return !cdseUsername.isBlank() && !cdsePassword.isBlank(); }
    public boolean snapExecutableAvailable() {
        if (snapExecutable == null || snapExecutable.isBlank()) return false;
        try {
            Path candidate = Path.of(snapExecutable);
            if (candidate.isAbsolute() || snapExecutable.contains("/") || snapExecutable.contains("\\"))
                return Files.isRegularFile(candidate);
        } catch (Exception ignored) { return false; }
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String entry : path.split(java.io.File.pathSeparator)) {
            Path candidate = Path.of(entry).resolve(snapExecutable);
            if (Files.isRegularFile(candidate)) return true;
            if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
                if (Files.isRegularFile(Path.of(entry).resolve(snapExecutable + ".exe"))) return true;
                if (Files.isRegularFile(Path.of(entry).resolve(snapExecutable + ".bat"))) return true;
            }
        }
        return false;
    }
    public boolean snapGraphAvailable() {
        try { return snapGraph != null && !snapGraph.isBlank() && Files.isRegularFile(Path.of(snapGraph)); }
        catch (Exception ignored) { return false; }
    }
    public boolean snapConfigured() { return snapExecutableAvailable() && snapGraphAvailable(); }
    public boolean whisperExecutableAvailable() {
        if (whisperExecutable == null || whisperExecutable.isBlank()) return false;
        try {
            Path candidate = Path.of(whisperExecutable);
            if (candidate.isAbsolute() || whisperExecutable.contains("/") || whisperExecutable.contains("\\"))
                return Files.isRegularFile(candidate);
        } catch (Exception ignored) { return false; }
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String entry : path.split(java.io.File.pathSeparator)) {
            Path candidate = Path.of(entry).resolve(whisperExecutable);
            if (Files.isRegularFile(candidate)) return true;
            if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")
                    && Files.isRegularFile(Path.of(entry).resolve(whisperExecutable + ".exe"))) return true;
        }
        return false;
    }
    public boolean whisperModelAvailable() {
        try { return whisperModel != null && !whisperModel.isBlank() && Files.isRegularFile(Path.of(whisperModel)) && Files.size(Path.of(whisperModel)) > 50_000_000L; }
        catch (Exception ignored) { return false; }
    }
    public boolean whisperConfigured() { return whisperExecutableAvailable() && whisperModelAvailable(); }
    public boolean piperConfigured() { return !piperExecutable.isBlank() && !piperModel.isBlank(); }
    public boolean twilioConfigured() { return !twilioAccountSid.isBlank() && !twilioAuthToken.isBlank() && !twilioFromNumber.isBlank(); }
    public boolean webhookConfigured() { return !alertWebhookUrl.isBlank() && !alertWebhookSecret.isBlank(); }
    public boolean postgresConfigured() { return !postgresUrl.isBlank(); }
}
