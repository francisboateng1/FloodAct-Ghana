package gh.floodact.ghana.core;

import gh.floodact.ghana.data.Database;
import gh.floodact.ghana.data.FloodRepository;
import gh.floodact.ghana.integration.CopernicusClient;
import gh.floodact.ghana.integration.GdalCandidateAnalyzer;
import gh.floodact.ghana.integration.SnapProcessor;
import gh.floodact.ghana.integration.TwilioSmsGateway;
import gh.floodact.ghana.integration.TwilioVoiceGateway;
import gh.floodact.ghana.integration.WebhookAlertGateway;
import gh.floodact.ghana.service.VoiceAssistantService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Application-scoped dependencies. One context is created for the life of the desktop process. */
public final class AppContext implements AutoCloseable {
    private final AppConfig config;
    private final Database database;
    private final FloodRepository repository;
    private final CopernicusClient copernicus;
    private final SnapProcessor snap;
    private final GdalCandidateAnalyzer gdal;
    private final TwilioSmsGateway sms;
    private final TwilioVoiceGateway voiceCalls;
    private final WebhookAlertGateway webhook;
    private final VoiceAssistantService voiceAssistant;
    private final ExecutorService workers;

    private AppContext(AppConfig config, Database database) {
        this.config = config;
        this.database = database;
        this.repository = new FloodRepository(database);
        this.copernicus = new CopernicusClient(config);
        this.snap = new SnapProcessor(config);
        this.gdal = new GdalCandidateAnalyzer(config);
        this.sms = new TwilioSmsGateway(config);
        this.voiceCalls = new TwilioVoiceGateway(config);
        this.webhook = new WebhookAlertGateway(config);
        this.voiceAssistant = new VoiceAssistantService(config);
        this.workers = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "floodact-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public static AppContext create() throws Exception {
        AppConfig config = AppConfig.load();
        Files.createDirectories(config.dataDirectory().resolve("products"));
        Files.createDirectories(config.dataDirectory().resolve("processing"));
        Files.createDirectories(config.dataDirectory().resolve("exports"));
        Files.createDirectories(config.dataDirectory().resolve("graphs"));
        installBundledGraph(config.dataDirectory().resolve("graphs").resolve("s1-grd-preprocess.xml"));
        Database db = new Database(config);
        db.initialize();
        AppContext context = new AppContext(config, db);
        try { context.voiceAssistant.setVolume(Double.parseDouble(context.repository.setting("voice.volume", "0.75"))); }
        catch (Exception ignored) { context.voiceAssistant.setVolume(0.75); }
        return context;
    }

    private static void installBundledGraph(Path target) throws Exception {
        if (Files.exists(target)) return; // Never overwrite a locally reviewed graph.
        try (var in = AppContext.class.getResourceAsStream("/graphs/s1-grd-preprocess.xml")) {
            if (in == null) throw new IllegalStateException("Bundled SNAP graph is missing.");
            Files.copy(in, target);
        }
    }

    public AppConfig config() { return config; }
    public Database database() { return database; }
    public FloodRepository repository() { return repository; }
    public CopernicusClient copernicus() { return copernicus; }
    public SnapProcessor snap() { return snap; }
    public GdalCandidateAnalyzer gdal() { return gdal; }
    public TwilioSmsGateway sms() { return sms; }
    public TwilioVoiceGateway voiceCalls() { return voiceCalls; }
    public WebhookAlertGateway webhook() { return webhook; }
    public VoiceAssistantService voiceAssistant() { return voiceAssistant; }
    public ExecutorService workers() { return workers; }

    @Override public void close() {
        voiceAssistant.close();
        workers.shutdownNow();
    }
}
