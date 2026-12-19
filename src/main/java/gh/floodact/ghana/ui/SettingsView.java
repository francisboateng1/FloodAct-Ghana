package gh.floodact.ghana.ui;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.service.IntegrationReadiness;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SettingsView extends BorderPane {
    private final AppContext context;
    private final Runnable startVoiceSession;
    private final Runnable stopVoiceSession;
    private final TableView<IntegrationReadiness.Check> readiness = new TableView<>();
    private final Label voiceStatus = Ui.muted("");
    private final ToggleButton voiceToggle = new ToggleButton("Voice OFF");
    private final Slider voiceVolume = new Slider(0, 100, 75);
    private final Label volumeValue = Ui.muted("75%");

    public SettingsView(AppContext context, Runnable startVoiceSession, Runnable stopVoiceSession) {
        this.context = context;
        this.startVoiceSession = startVoiceSession;
        this.stopVoiceSession = stopVoiceSession;
        setPadding(new Insets(20, 26, 24, 26));
        Ui.configureTable(readiness);
        readiness.setPrefHeight(430);
        readiness.getColumns().add(column("Integration", IntegrationReadiness.Check::name));
        readiness.getColumns().add(column("State", IntegrationReadiness.Check::state));
        readiness.getColumns().add(column("Details", IntegrationReadiness.Check::detail));

        voiceToggle.setSelected(context.voiceAssistant().isEnabled());
        voiceToggle.setText(context.voiceAssistant().isEnabled() ? "Voice ON" : "Voice OFF");
        voiceStatus.setText(voiceDescription());
        voiceStatus.setWrapText(true);
        voiceStatus.setMaxWidth(Double.MAX_VALUE);
        voiceVolume.setValue(context.voiceAssistant().volume() * 100);
        voiceVolume.setShowTickLabels(true);
        voiceVolume.setShowTickMarks(true);
        voiceVolume.setMajorTickUnit(25);
        voiceVolume.setBlockIncrement(5);
        volumeValue.setText(Math.round(voiceVolume.getValue()) + "%");
        voiceVolume.valueProperty().addListener((obs, old, value) -> {
            context.voiceAssistant().setVolume(value.doubleValue() / 100.0);
            volumeValue.setText(Math.round(value.doubleValue()) + "%");
        });
        voiceVolume.valueChangingProperty().addListener((obs, wasChanging, isChanging) -> {
            if (wasChanging && !isChanging) persistVoiceVolume();
        });
        voiceVolume.setOnMouseReleased(e -> persistVoiceVolume());
        voiceVolume.setOnKeyReleased(e -> persistVoiceVolume());

        voiceToggle.setOnAction(e -> {
            boolean enable = voiceToggle.isSelected();
            if (enable) startVoiceSession.run();
            else stopVoiceSession.run();
            try { context.repository().saveSetting("voice.autoStart", Boolean.toString(enable)); }
            catch (Exception ex) { voiceStatus.setText("Voice setting changed for this session but could not be saved: " + ex.getMessage()); }
            voiceToggle.setSelected(context.voiceAssistant().isEnabled());
            voiceToggle.setText(voiceToggle.isSelected() ? "Voice ON" : "Voice OFF");
            voiceStatus.setText(voiceDescription());
        });

        Button testVoice = Ui.secondary("Test spoken response");
        testVoice.setOnAction(e -> {
            if (!context.voiceAssistant().configured()) {
                Ui.showInfo("Speech output unavailable", "On Windows, install a Windows speech voice, or configure Piper using FLOODACT_PIPER_EXE and FLOODACT_PIPER_MODEL. Restart FloodAct after configuration.");
                return;
            }
            context.voiceAssistant().setEnabled(true);
            voiceToggle.setSelected(context.voiceAssistant().isEnabled());
            voiceToggle.setText(voiceToggle.isSelected() ? "Voice ON" : "Voice OFF");
            context.voiceAssistant().speak("FloodAct Ghana voice assistant is ready. You can speak to me using the microphone button at the top of the workspace. I can navigate modules and answer questions about saved local records.")
                    .whenComplete((ignored, error) -> javafx.application.Platform.runLater(() -> voiceStatus.setText(voiceDescription())));
            voiceStatus.setText(voiceDescription());
        });

        Button openData = Ui.secondary("Open local data folder");
        openData.setOnAction(e -> openDataFolder());
        Button makeConfig = Ui.secondary("Create config template");
        makeConfig.setOnAction(e -> createConfigTemplate());
        Button recheck = Ui.secondary("↻ Recheck integrations");
        recheck.setOnAction(e -> loadReadiness());

        TextArea variables = new TextArea("Database mode: configure FLOODACT_POSTGRES_URL, FLOODACT_POSTGRES_USER and FLOODACT_POSTGRES_PASSWORD to activate the PostGIS runtime. Without them, FloodAct automatically uses local SQLite.\n\nVOICE INPUT AND OUTPUT\nWindows: install local whisper.cpp and the ggml-small.en model with scripts\\setup-whisper-windows.ps1. Speech is transcribed on this computer; no subscription or speech API key is needed. Until configured, FloodAct uses the Windows System.Speech fallback. Allow desktop microphone access in Windows Settings.\nFLOODACT_WHISPER_CPP / FLOODACT_WHISPER_MODEL\nOptional microphone sensitivity: FLOODACT_WHISPER_VAD_RMS (default 430; raise it for background noise or lower it for quiet speech).\n\nOptional higher-quality local speech output:\nFLOODACT_PIPER_EXE / FLOODACT_PIPER_MODEL\n\nOTHER OPTIONAL INTEGRATIONS\nFLOODACT_CDSE_USERNAME / FLOODACT_CDSE_PASSWORD\nFLOODACT_SNAP_GPT / FLOODACT_SNAP_GRAPH\nFLOODACT_GDAL_CALC / FLOODACT_GDAL_POLYGONIZE\nFLOODACT_TWILIO_ACCOUNT_SID / FLOODACT_TWILIO_AUTH_TOKEN / FLOODACT_TWILIO_FROM_NUMBER\nFLOODACT_ALERT_WEBHOOK_URL / FLOODACT_ALERT_WEBHOOK_SECRET\nFLOODACT_POSTGRES_URL / FLOODACT_POSTGRES_USER / FLOODACT_POSTGRES_PASSWORD\n\nRestart FloodAct after changing environment variables or floodact.properties. Keep credentials in environment variables, not source code or Git.");
        variables.setEditable(false);
        variables.setWrapText(true);
        variables.setPrefRowCount(12);

        HBox volumeRow = new HBox(12, new Label("Playback volume"), voiceVolume, volumeValue);
        HBox.setHgrow(voiceVolume, Priority.ALWAYS);
        VBox voicePanel = new VBox(10,
                Ui.pageHeading("FloodAct Voice Assistant",
                        "Voice is enabled by default on supported Windows installations: FloodAct welcomes the operator at startup, listens continuously, pauses while speaking, then resumes. Turn Voice OFF here to disable automatic welcome and listening. Voice answers use saved records and never invent live flood observations.", null),
                new HBox(10, voiceToggle, testVoice), volumeRow, voiceStatus);
        VBox dataPanel = new VBox(10, new Label("DATA LOCATION / STORAGE"),
                Ui.muted("Database: " + context.database().description()),
                Ui.muted("Products, processing outputs and exports are stored under: " + context.config().dataDirectory()),
                new HBox(10, openData, makeConfig));
        VBox body = new VBox(15,
                Ui.pageHeading("System settings", "Inspect local storage and external integration readiness. A configured path or credential does not mean a provider has been field-tested.", recheck),
                Ui.panel("Voice assistant", null, voicePanel),
                Ui.panel("Local workspace", null, dataPanel),
                Ui.panel("Integration readiness", "Readiness labels indicate local configuration only; they are not production certification.", readiness),
                Ui.panel("Configuration reference", "Keep passwords and API tokens in OS environment variables, not in source code or Git.", variables));
        setCenter(Ui.scroll(body));
        loadReadiness();
    }

    private String voiceDescription() {
        String input = context.voiceAssistant().canListen()
                ? "Speech input: " + context.voiceAssistant().speechInputEngine() + ". Microphone access and transcript quality still need an acceptance test on this computer."
                : "Microphone speech input is currently supported on Windows.";
        return context.voiceAssistant().status() + "\n" + input;
    }

    private void loadReadiness() {
        try {
            readiness.getItems().setAll(new IntegrationReadiness().inspect(context.config(), context.database()));
            voiceStatus.setText(voiceDescription());
        } catch (Exception ex) {
            Ui.showError("Integration check failed", ex.getMessage());
        }
    }

    private void persistVoiceVolume() {
        try { context.repository().saveSetting("voice.volume", Double.toString(context.voiceAssistant().volume())); }
        catch (Exception ex) { voiceStatus.setText("Voice volume changed for this session, but could not be saved: " + ex.getMessage()); }
    }

    private void createConfigTemplate() {
        Path target = context.config().dataDirectory().resolve("floodact.properties");
        try {
            if (Files.exists(target)) {
                Ui.showInfo("Configuration exists", "The file already exists:\n" + target);
                return;
            }
            try (var in = getClass().getResourceAsStream("/config/floodact.properties.example")) {
                if (in == null) throw new IllegalStateException("Configuration template is missing from the application package.");
                Files.copy(in, target);
            }
            Ui.showInfo("Template created", "Created:\n" + target + "\n\nEdit executable paths, then restart FloodAct. Store credentials in environment variables, not this file.");
        } catch (Exception ex) { Ui.showError("Could not create template", ex.getMessage()); }
    }

    private void openDataFolder() {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(context.config().dataDirectory().toFile());
            else Ui.showInfo("Data directory", context.config().dataDirectory().toString());
        } catch (Exception ex) { Ui.showError("Could not open folder", ex.getMessage()); }
    }

    private <T> TableColumn<IntegrationReadiness.Check, String> column(String title, java.util.function.Function<IntegrationReadiness.Check, String> value) {
        TableColumn<IntegrationReadiness.Check, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue()) == null ? "" : value.apply(cell.getValue())));
        return column;
    }
}
