package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.service.VoiceCommandRouter;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;

public final class MainShell extends BorderPane {
    private final AppContext context;
    private final StackPane pageHost = new StackPane();
    private final Label pageName = new Label("National overview");
    private final Label pageHint = new Label("A local workspace for observation, evidence and coordinated response");
    private final Label voiceState = new Label("Voice ready");
    private final Button voiceButton = new Button("🎙 Speak to FloodAct");
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final VoiceCommandRouter voiceCommands = new VoiceCommandRouter();
    private final java.util.concurrent.atomic.AtomicInteger voiceRestartAttempts = new java.util.concurrent.atomic.AtomicInteger();
    private volatile boolean voiceSessionRequested;
    private volatile String currentPageKey = "dashboard";

    private static final String[][] PAGES = {
            {"dashboard", "◈", "Overview", "National picture and workspace status"},
            {"map", "⌖", "Situational map", "Geographic view of saved observations and candidate places"},
            {"incidents", "◎", "Incident register", "Create, review and classify local incident records"},
            {"acquisition", "◌", "Satellite catalogue", "Search and download Sentinel-1 acquisitions over Ghana"},
            {"processing", "⌁", "Processing lab", "Run SNAP preprocessing and GDAL candidate extraction"},
            {"environment", "≈", "Environmental observations", "Review rainfall, river-level and drainage field reports"},
            {"reports", "▤", "Community reports", "Capture observations locally, including during offline work"},
            {"hotspots", "⌂", "Safe-place candidates", "Review candidate locations and their verification history"},
            {"alerts", "◉", "Alerts & messaging", "Draft, authorise and submit messages through configured channels"},
            {"analysis", "⌗", "Risk triage", "Transparent prioritisation of recent local records"},
            {"history", "▥", "Historical analysis", "Explore monthly incident and community-report trends"},
            {"audit", "≡", "Reports & audit", "Export records, back up the database and review actions"},
            {"settings", "⚙", "System settings", "Voice assistant, integrations and local data readiness"}
    };

    public MainShell(AppContext context) {
        this.context = context;
        getStyleClass().add("app-root");
        setLeft(buildSidebar());
        setTop(buildTopbar());
        setCenter(pageHost);
        voiceState.getStyleClass().add("voice-status");
        updateVoiceButton();
        navigate("dashboard");
        // Voice welcome/listening is opt-out and persisted in the local settings table.
        // Start after the first JavaFX pulse so the shell and audio devices are ready.
        Platform.runLater(() -> {
            try {
                boolean autoStart = Boolean.parseBoolean(context.repository().setting("voice.autoStart", "true"));
                if (autoStart) startVoiceSession(true);
            } catch (Exception ex) {
                voiceState.setText("Voice startup unavailable · " + ex.getMessage());
            }
        });
    }

    private Node buildSidebar() {
        VBox side = new VBox(20);
        side.getStyleClass().add("sidebar");
        side.setPrefWidth(252);
        side.setPadding(new Insets(22, 14, 18, 14));
        HBox brand = new HBox(11);
        brand.setAlignment(Pos.CENTER_LEFT);
        StackPane icon = new StackPane(new Label("F"));
        icon.getStyleClass().add("brand-icon");
        VBox identity = new VBox(3, new Label("FLOODACT"), new Label("GHANA · INTELLIGENCE"));
        identity.getStyleClass().add("brand-text");
        brand.getChildren().addAll(icon, identity);
        Label label = new Label("WORKSPACE");
        label.getStyleClass().add("nav-section-label");
        VBox links = new VBox(6);
        for (String[] page : PAGES) {
            Button button = new Button(page[1] + "   " + page[2]);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setAlignment(Pos.CENTER_LEFT);
            button.getStyleClass().add("sidebar-link");
            button.setOnAction(e -> navigate(page[0]));
            navButtons.put(page[0], button);
            links.getChildren().add(button);
        }
        ScrollPane scroll = new ScrollPane(links);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("nav-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox localCard = new VBox(7, new Label("LOCAL WORKSPACE"), new Label("Records are stored on this computer. Synthetic samples are clearly marked and excluded from risk triage."));
        localCard.getStyleClass().add("sidebar-note");
        side.getChildren().addAll(brand, new VBox(10, label, scroll), localCard);
        VBox.setVgrow(side.getChildren().get(1), Priority.ALWAYS);
        return side;
    }

    private Node buildTopbar() {
        HBox bar = new HBox(12);
        bar.getStyleClass().add("topbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(14, 22, 12, 22));
        VBox title = new VBox(3, pageName, pageHint);
        pageName.getStyleClass().add("topbar-title");
        pageHint.getStyleClass().add("topbar-hint");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        voiceButton.getStyleClass().add("button-primary");
        voiceButton.setOnAction(e -> toggleListening());
        voiceState.setMaxWidth(230);
        voiceState.setEllipsisString("…");
        voiceState.setWrapText(false);
        Label mode = Ui.badge("LOCAL-FIRST · LIVE FEEDS REQUIRE CONNECTION", "badge-neutral");
        Label timezone = new Label("GHANA · GMT / UTC");
        timezone.getStyleClass().add("topbar-hint");
        bar.getChildren().addAll(title, spacer, voiceButton, voiceState, mode, timezone);
        return bar;
    }

    private void toggleListening() {
        if (context.voiceAssistant().isListening() || context.voiceAssistant().isListeningPaused()) {
            voiceSessionRequested = false;
            context.voiceAssistant().stopListening();
            try { context.repository().saveSetting("voice.autoStart", "false"); } catch (Exception ignored) { }
            voiceState.setText("Voice listening paused · enable it again in System settings");
            updateVoiceButton();
            return;
        }
        voiceSessionRequested = true;
        voiceRestartAttempts.set(0);
        try { context.repository().saveSetting("voice.autoStart", "true"); } catch (Exception ignored) { }
        startContinuousListening();
    }

    private void onVoiceTranscript(String transcript) {
        // The recognizer worker has already gated itself after the final utterance.
        // Keep the same process and microphone device alive while FloodAct speaks.
        Platform.runLater(() -> {
            voiceState.setText("You said: “" + transcript + "”");
            updateVoiceButton();
        });
        try {
            context.workers().submit(() -> {
                try {
                    VoiceCommandRouter.Response response = voiceCommands.handle(transcript, context.repository(), currentPageKey);
                    Platform.runLater(() -> {
                        if (response.navigationKey() != null) navigate(response.navigationKey());
                        voiceState.setText("FloodAct: " + response.text());
                        updateVoiceButton();
                    });
                    context.voiceAssistant().speak(response.text()).whenComplete((ignored, error) -> Platform.runLater(() -> {
                        if (error != null) voiceState.setText("Reply shown on screen · speech output unavailable");
                        if (context.voiceAssistant().isEnabled()) resumeConversation();
                    }));
                } catch (Exception ex) {
                    String reply = "I could not read the local workspace: " + (ex.getMessage() == null ? "database error" : ex.getMessage());
                    Platform.runLater(() -> voiceState.setText("FloodAct: " + reply));
                    context.voiceAssistant().speak(reply).whenComplete((ignored, error) -> Platform.runLater(() -> {
                        if (context.voiceAssistant().isEnabled()) resumeConversation();
                    }));
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            Platform.runLater(() -> voiceState.setText("The workspace is shutting down; please try again."));
        }
    }

    /** Starts the welcome flow used at startup and when voice is enabled in Settings. */
    private void startVoiceSession(boolean welcome) {
        voiceSessionRequested = true;
        voiceRestartAttempts.set(0);
        if (!context.voiceAssistant().canListen() || !context.voiceAssistant().configured()) {
            voiceState.setText("Voice unavailable · check Windows speech input and output settings");
            return;
        }
        context.voiceAssistant().setEnabled(true);
        if (welcome) {
            context.voiceAssistant().speak("Welcome to FloodAct Ghana. I am your voice assistant. I can guide you through the dashboard, map, Sentinel satellite catalogue, community reports and risk triage. Ask me what you would like to see.")
                    .whenComplete((ok, error) -> Platform.runLater(() -> {
                        if (error == null && context.voiceAssistant().isEnabled()) startContinuousListening();
                        else voiceState.setText("Welcome message could not play. Check the Windows speech voice and audio output.");
                    }));
        } else {
            startContinuousListening();
        }
    }

    private void startContinuousListening() {
        if (!voiceSessionRequested || !context.voiceAssistant().isEnabled() || context.voiceAssistant().isListening()) return;
        try {
            context.voiceAssistant().startListening(this::onVoiceTranscript, message -> Platform.runLater(() -> {
                voiceState.setText(message);
                if (message.startsWith("Listening ·")) voiceRestartAttempts.set(0);
                if (message.startsWith("Speech recognition process ended unexpectedly")
                        || message.startsWith("Speech recognition stopped unexpectedly")
                        || message.startsWith("Voice input unavailable ·")
                        || message.startsWith("Speech input error:")) scheduleVoiceRestart();
                updateVoiceButton();
            }));
            voiceState.setText("Listening · speak naturally; I will respond and continue listening");
        } catch (Exception ex) {
            context.voiceAssistant().stopListening();
            voiceState.setText("Voice input unavailable · " + ex.getMessage());
            scheduleVoiceRestart();
        }
        updateVoiceButton();
    }

    private void resumeConversation() {
        if (!voiceSessionRequested || !context.voiceAssistant().isEnabled()) return;
        try {
            if (context.voiceAssistant().isListeningPaused()) {
                context.voiceAssistant().resumeListening();
                voiceState.setText("Listening · continue speaking; FloodAct is ready for your next question");
                updateVoiceButton();
            } else if (!context.voiceAssistant().isListening()) {
                startContinuousListening();
            }
        } catch (Exception ex) {
            context.voiceAssistant().stopListening();
            voiceState.setText("Microphone session interrupted · recovering: " + ex.getMessage());
            scheduleVoiceRestart();
        }
    }

    private void scheduleVoiceRestart() {
        if (!voiceSessionRequested || !context.voiceAssistant().isEnabled()) return;
        int attempt = voiceRestartAttempts.incrementAndGet();
        if (attempt > 8) {
            voiceState.setText("Microphone recovery paused after repeated errors · check Windows speech and microphone permissions, then press Speak to FloodAct");
            return;
        }
        long delaySeconds = Math.min(15L, 2L * attempt);
        voiceState.setText("Microphone interrupted · attempting recovery " + attempt + " of 8 in " + delaySeconds + " seconds…");
        java.util.concurrent.CompletableFuture.delayedExecutor(delaySeconds, java.util.concurrent.TimeUnit.SECONDS)
                .execute(() -> Platform.runLater(() -> {
                    if (voiceSessionRequested && context.voiceAssistant().isEnabled() && !context.voiceAssistant().isListening())
                        startContinuousListening();
                }));
    }

    private void stopVoiceSession() {
        voiceSessionRequested = false;
        context.voiceAssistant().setEnabled(false);
        updateVoiceButton();
    }

    private void updateVoiceButton() {
        boolean listening = context.voiceAssistant().isListening() || context.voiceAssistant().isListeningPaused();
        voiceButton.setText(listening ? "■ Stop conversation" : "🎙 Speak to FloodAct");
        voiceButton.setDisable(!context.voiceAssistant().canListen());
    }

    public void navigate(String key) {
        String[] selected = null;
        for (String[] page : PAGES) if (page[0].equals(key)) { selected = page; break; }
        if (selected == null) return;
        currentPageKey = key;
        pageName.setText(selected[2]);
        pageHint.setText(selected[3]);
        navButtons.forEach((id, button) -> {
            button.getStyleClass().remove("sidebar-link-active");
            if (id.equals(key)) button.getStyleClass().add("sidebar-link-active");
        });
        Node view = switch (key) {
            case "dashboard" -> new DashboardView(context, this);
            case "map" -> new MapView(context);
            case "incidents" -> new IncidentsView(context);
            case "acquisition" -> new AcquisitionView(context);
            case "processing" -> new ProcessingView(context);
            case "environment" -> new EnvironmentalView(context, () -> navigate("reports"));
            case "reports" -> new FieldReportsView(context);
            case "hotspots" -> new HotspotsView(context);
            case "alerts" -> new AlertsView(context);
            case "analysis" -> new AnalysisView(context);
            case "history" -> new HistoricalAnalysisView(context);
            case "audit" -> new AuditView(context);
            case "settings" -> new SettingsView(context, () -> startVoiceSession(true), this::stopVoiceSession);
            default -> new DashboardView(context, this);
        };
        pageHost.getChildren().setAll(view);
    }
}
