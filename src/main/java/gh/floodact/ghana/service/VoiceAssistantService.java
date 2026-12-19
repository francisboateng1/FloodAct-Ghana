package gh.floodact.ghana.service;

import gh.floodact.ghana.core.AppConfig;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Desktop voice I/O. When configured, microphone input uses local whisper.cpp
 * transcription; otherwise the built-in Windows System.Speech recognizer is
 * retained as a fallback. Piper remains an optional local TTS engine.
 * Speech runs outside the JavaFX application thread.
 */
public final class VoiceAssistantService implements AutoCloseable {
    private final AppConfig config;
    private final ThreadPoolExecutor queue = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(24), r -> {
        Thread t = new Thread(r, "floodact-voice-output");
        t.setDaemon(true);
        return t;
    }, new ThreadPoolExecutor.AbortPolicy());
    private final AtomicBoolean enabled = new AtomicBoolean(false);
    private final WindowsSpeechRecognitionService recognition = new WindowsSpeechRecognitionService();
    private final WhisperCppSpeechRecognitionService whisperRecognition;
    private volatile boolean whisperActive;
    private volatile String status;
    private volatile double volume = 0.75;
    private volatile Process activeProcess;
    private volatile Clip activeClip;

    public VoiceAssistantService(AppConfig config) {
        this.config = config;
        this.whisperRecognition = new WhisperCppSpeechRecognitionService(config);
        this.status = canSpeak()
                ? "READY · local speech output available; voice is off"
                : "UNAVAILABLE · install Piper or a supported system speech engine";
    }

    public boolean isEnabled() { return enabled.get(); }
    public boolean isListening() { return whisperActive ? whisperRecognition.isListening() : recognition.isListening(); }
    public double volume() { return volume; }
    public String status() { return status; }
    public boolean configured() { return canSpeak(); }
    public boolean canListen() { return WindowsSpeechRecognitionService.isWindows(); }

    public void setVolume(double value) {
        if (!Double.isFinite(value) || value < 0 || value > 1)
            throw new IllegalArgumentException("Voice volume must be between 0 and 1.");
        volume = value;
    }

    public synchronized void setEnabled(boolean on) {
        if (on && !canSpeak()) {
            enabled.set(false);
            status = "UNAVAILABLE · install Piper or a supported system speech engine";
            return;
        }
        enabled.set(on);
        if (!on) {
            recognition.stop();
            whisperRecognition.stop();
            whisperActive = false;
            for (Runnable queued : queue.getQueue()) {
                if (queued instanceof SpeechTask task) task.cancel();
            }
            queue.getQueue().clear();
            Process process = activeProcess;
            if (process != null) process.destroyForcibly();
            Clip clip = activeClip;
            if (clip != null) try { if (clip.isOpen()) clip.stop(); } catch (Exception ignored) { }
            status = "OFF · visual alerts remain active";
        } else {
            status = "ON · voice responses and announcements enabled";
        }
    }

    /** Begin microphone recognition and deliver completed English transcripts. */
    public void startListening(Consumer<String> onTranscript, Consumer<String> onStatus) throws Exception {
        if (!canListen()) throw new IllegalStateException("Microphone speech recognition is currently implemented for Windows.");
        if (!canSpeak()) throw new IllegalStateException("Speech output is unavailable. Install a Windows speech voice or configure Piper.");
        if (!enabled.get()) setEnabled(true);
        Consumer<String> statusSink = message -> {
            status = message;
            if (onStatus != null) onStatus.accept(message);
        };
        if (config.whisperConfigured()) {
            whisperActive = true;
            whisperRecognition.start(onTranscript, statusSink);
        } else {
            whisperActive = false;
            statusSink.accept("Whisper.cpp not configured · using Windows Speech fallback");
            recognition.start(onTranscript, statusSink);
        }
    }

    /** Resume a paused conversation without closing and reopening the audio device. */
    public void resumeListening() throws Exception {
        if (!enabled.get()) throw new IllegalStateException("Voice assistance is turned off.");
        if (whisperActive) whisperRecognition.resume();
        else recognition.resume();
        status = "ON · listening for your next request";
    }

    public boolean isListeningPaused() { return whisperActive ? whisperRecognition.isPaused() : recognition.isPaused(); }

    public void stopListening() {
        if (whisperActive) whisperRecognition.stop();
        else recognition.stop();
        if (enabled.get()) status = "ON · microphone stopped; voice responses remain enabled";
    }

    public String speechInputEngine() {
        return config.whisperConfigured() ? "Whisper.cpp · local offline English transcription" : "Windows System.Speech · fallback recognizer";
    }

    /** Speak an interactive answer and complete when playback has ended. */
    public CompletableFuture<Void> speak(String message) {
        if (message == null || message.isBlank()) return CompletableFuture.completedFuture(null);
        if (!enabled.get()) setEnabled(true);
        if (!enabled.get()) return CompletableFuture.failedFuture(new IllegalStateException(status));
        CompletableFuture<Void> result = new CompletableFuture<>();
        String safe = normalizeSpeech(message);
        try {
            queue.execute(new SpeechTask(safe, result));
        } catch (java.util.concurrent.RejectedExecutionException full) {
            status = "VOICE QUEUE FULL · try again in a moment";
            result.completeExceptionally(full);
        }
        return result;
    }


    private final class SpeechTask implements Runnable {
        private final String message;
        private final CompletableFuture<Void> result;

        private SpeechTask(String message, CompletableFuture<Void> result) {
            this.message = message;
            this.result = result;
        }

        @Override public void run() {
            if (!enabled.get()) {
                cancel();
                return;
            }
            try {
                speakNow(message);
                result.complete(null);
            } catch (Exception ex) {
                status = "VOICE ERROR · " + safeMessage(ex);
                result.completeExceptionally(ex);
            }
        }

        private void cancel() {
            result.completeExceptionally(new CancellationException("Voice output was turned off before this response played."));
        }
    }

    /** Event-driven system announcements; no speech is produced while voice is off. */
    public void announce(String message) {
        if (enabled.get()) speak(message);
    }

    private void speakNow(String message) throws Exception {
        if (!enabled.get()) return;
        status = "SPEAKING · FloodAct response";
        if (config.piperConfigured()) {
            try {
                speakWithPiper(message);
                status = enabled.get() ? "ON · ready" : "OFF · visual alerts remain active";
                return;
            } catch (Exception piperFailure) {
                if (!hasNativeOutput()) throw piperFailure;
                status = "Piper unavailable · using system voice";
            }
        }
        speakWithNativeEngine(message);
        status = enabled.get() ? "ON · ready" : "OFF · visual alerts remain active";
    }

    private void speakWithPiper(String message) throws Exception {
        Path wav = Files.createTempFile("floodact-voice-", ".wav");
        try {
            Process process = new ProcessBuilder(config.piperExecutable(), "--model", config.piperModel(), "--output_file", wav.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            activeProcess = process;
            try {
                try (OutputStream stdin = process.getOutputStream()) {
                    stdin.write(message.getBytes(StandardCharsets.UTF_8));
                    stdin.write('\n');
                }
                if (!process.waitFor(90, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    throw new IllegalStateException("Piper timed out while generating speech.");
                }
            } finally { activeProcess = null; }
            if (!enabled.get()) return;
            if (process.exitValue() != 0 || !Files.isRegularFile(wav) || Files.size(wav) == 0)
                throw new IllegalStateException("Piper did not generate a valid audio file.");
            try (AudioInputStream audio = AudioSystem.getAudioInputStream(wav.toFile())) {
                Clip clip = AudioSystem.getClip();
                activeClip = clip;
                try {
                    clip.open(audio);
                    if (!enabled.get()) return;
                    if (clip.isControlSupported(javax.sound.sampled.FloatControl.Type.MASTER_GAIN)) {
                        javax.sound.sampled.FloatControl gain = (javax.sound.sampled.FloatControl) clip.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
                        float db = volume <= 0 ? gain.getMinimum() : (float) (20.0 * Math.log10(volume));
                        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
                    }
                    clip.start();
                    while (clip.isRunning() && enabled.get()) Thread.sleep(100);
                } finally { activeClip = null; clip.close(); }
            }
        } finally { Files.deleteIfExists(wav); }
    }

    private void speakWithNativeEngine(String message) throws Exception {
        if (WindowsSpeechRecognitionService.isWindows()) {
            String encoded = WindowsSpeechRecognitionService.encodePowerShell(
                    WindowsSpeechRecognitionService.powershellSpeakScript(message, (int) Math.round(volume * 100)));
            Process process = new ProcessBuilder(WindowsSpeechRecognitionService.findPowerShell(), "-NoLogo", "-NoProfile",
                    "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            activeProcess = process;
            try {
                if (!process.waitFor(90, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    throw new IllegalStateException("Windows speech synthesis timed out.");
                }
                if (process.exitValue() != 0) throw new IllegalStateException("Windows System.Speech could not produce audio. Check that a Windows speech voice is installed.");
            } finally { activeProcess = null; }
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        ProcessBuilder builder;
        if (os.contains("mac")) builder = new ProcessBuilder("say", message);
        else if (findExecutable("espeak-ng") != null) builder = new ProcessBuilder(findExecutable("espeak-ng"), "-a", Integer.toString((int) Math.round(volume * 200)), message);
        else if (findExecutable("espeak") != null) builder = new ProcessBuilder(findExecutable("espeak"), "-a", Integer.toString((int) Math.round(volume * 200)), message);
        else throw new IllegalStateException("No supported local speech output engine was found. Configure Piper.");
        Process process = builder.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        activeProcess = process;
        try {
            if (!process.waitFor(90, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("System speech engine timed out.");
            }
            if (process.exitValue() != 0) throw new IllegalStateException("System speech engine exited with code " + process.exitValue());
        } finally { activeProcess = null; }
    }

    private boolean canSpeak() { return config.piperConfigured() || hasNativeOutput(); }

    private boolean hasNativeOutput() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return true; // Windows PowerShell + System.Speech; verified at runtime.
        if (os.contains("mac")) return findExecutable("say") != null;
        return findExecutable("espeak-ng") != null || findExecutable("espeak") != null;
    }

    private static String findExecutable(String name) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        for (String entry : path.split(java.io.File.pathSeparator)) {
            Path candidate = Path.of(entry, name);
            if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) return candidate.toString();
        }
        return null;
    }

    private static String normalizeSpeech(String text) {
        String safe = text.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s{2,}", " ").trim();
        return safe.length() > 1400 ? safe.substring(0, 1400) : safe;
    }

    private static String safeMessage(Exception ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }

    @Override public void close() {
        setEnabled(false);
        recognition.close();
        whisperRecognition.close();
        queue.shutdownNow();
    }
}
