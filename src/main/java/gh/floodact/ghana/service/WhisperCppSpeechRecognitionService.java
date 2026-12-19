package gh.floodact.ghana.service;

import gh.floodact.ghana.core.AppConfig;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Local, offline speech input powered by whisper.cpp. Java Sound captures the
 * default microphone, a lightweight energy gate detects utterance boundaries,
 * and whisper-cli transcribes each completed utterance from a temporary WAV.
 * The microphone remains open between conversation turns and is paused while
 * the assistant speaks so that the reply is not fed back into recognition.
 */
public final class WhisperCppSpeechRecognitionService implements AutoCloseable {
    private static final int TARGET_RATE = 16_000;
    private static final int SAMPLE_BITS = 16;
    private static final int CHANNELS = 1;
    private static final int CHUNK_MILLIS = 100;
    private static final int PRE_ROLL_CHUNKS = 3;
    private static final int SILENCE_CHUNKS_TO_END = 8;
    private static final int MIN_SPEECH_CHUNKS = 4;
    private static final int MAX_SPEECH_CHUNKS = 220;
    private static final double DEFAULT_RMS_THRESHOLD = 430.0;

    private final AppConfig config;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean listening = new AtomicBoolean(false);
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private volatile TargetDataLine line;
    private volatile Thread captureThread;
    private volatile Consumer<String> transcriptConsumer;
    private volatile Consumer<String> statusConsumer;
    private volatile int captureRate = TARGET_RATE;

    public WhisperCppSpeechRecognitionService(AppConfig config) {
        this.config = config;
    }

    public boolean isListening() { return listening.get(); }
    public boolean isPaused() { return paused.get(); }

    public synchronized void start(Consumer<String> onTranscript, Consumer<String> onStatus) throws Exception {
        if (!WindowsSpeechRecognitionService.isWindows()) {
            throw new IllegalStateException("The bundled Whisper setup in this release targets Windows. The recognizer itself is local and does not require a cloud account.");
        }
        if (!config.whisperConfigured()) {
            throw new IllegalStateException("Whisper.cpp is not installed or configured. Run scripts\\setup-whisper-windows.ps1 from the FloodAct project folder, then restart FloodAct.");
        }
        if (running.get() && captureThread != null && captureThread.isAlive()) {
            if (paused.get()) resume();
            return;
        }

        this.transcriptConsumer = onTranscript;
        this.statusConsumer = onStatus;
        TargetDataLine opened = openDefaultMicrophone();
        line = opened;
        opened.start();
        captureRate = Math.round(opened.getFormat().getSampleRate());
        running.set(true);
        paused.set(false);
        listening.set(true);
        notifyStatus("Listening · Whisper.cpp local recognition · English · microphone ready");

        Thread worker = new Thread(this::captureLoop, "floodact-whisper-microphone");
        worker.setDaemon(true);
        captureThread = worker;
        worker.start();
    }

    private TargetDataLine openDefaultMicrophone() throws LineUnavailableException {
        List<Float> rates = List.of(16_000f, 44_100f, 48_000f);
        Exception last = null;
        for (float rate : rates) {
            AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, SAMPLE_BITS, CHANNELS,
                    CHANNELS * (SAMPLE_BITS / 8), rate, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            if (!AudioSystem.isLineSupported(info)) continue;
            try {
                TargetDataLine candidate = (TargetDataLine) AudioSystem.getLine(info);
                candidate.open(format, Math.max((int) (rate * 2 * 2), (int) (rate * 2 * 0.5)));
                return candidate;
            } catch (Exception ex) {
                last = ex;
            }
        }
        LineUnavailableException failure = new LineUnavailableException(
                "Could not open the default microphone in 16 kHz, 44.1 kHz or 48 kHz mono PCM. Check Windows microphone privacy, the default input device and whether another application has exclusive control.");
        if (last != null) failure.initCause(last);
        throw failure;
    }

    private void captureLoop() {
        int chunkBytes = Math.max(2, (captureRate * CHUNK_MILLIS / 1000) * 2);
        byte[] chunk = new byte[chunkBytes];
        ArrayDeque<byte[]> preRoll = new ArrayDeque<>();
        ByteArrayOutputStream utterance = new ByteArrayOutputStream();
        boolean speechActive = false;
        int quietChunks = 0;
        int speechChunks = 0;
        double threshold = readThreshold(config.whisperVadRms());

        try {
            while (running.get()) {
                if (paused.get()) {
                    Thread.sleep(60);
                    continue;
                }
                TargetDataLine activeLine = line;
                if (activeLine == null || !activeLine.isOpen()) throw new IllegalStateException("The microphone device was closed unexpectedly.");
                int offset = 0;
                while (offset < chunk.length && running.get() && !paused.get()) {
                    int read = activeLine.read(chunk, offset, chunk.length - offset);
                    if (read < 0) throw new IllegalStateException("The microphone stream ended unexpectedly.");
                    offset += read;
                }
                if (!running.get()) break;
                if (paused.get() || offset < chunk.length) continue;

                byte[] sample = chunk.clone();
                double rms = rms(sample);
                if (!speechActive) {
                    preRoll.addLast(sample);
                    while (preRoll.size() > PRE_ROLL_CHUNKS) preRoll.removeFirst();
                    if (rms >= threshold) {
                        speechActive = true;
                        quietChunks = 0;
                        speechChunks = 1;
                        for (byte[] prior : preRoll) utterance.write(prior);
                        preRoll.clear();
                    }
                } else {
                    utterance.write(sample);
                    speechChunks++;
                    if (rms < threshold) quietChunks++;
                    else quietChunks = 0;

                    if (quietChunks >= SILENCE_CHUNKS_TO_END || speechChunks >= MAX_SPEECH_CHUNKS) {
                        byte[] completed = utterance.toByteArray();
                        boolean longEnough = speechChunks >= MIN_SPEECH_CHUNKS;
                        utterance.reset();
                        preRoll.clear();
                        speechActive = false;
                        quietChunks = 0;
                        speechChunks = 0;
                        if (longEnough) {
                            paused.set(true);
                            listening.set(false);
                            notifyStatus("Processing your speech locally · Whisper.cpp · no audio is uploaded");
                            transcribeAndDeliver(completed);
                            waitUntilResumed();
                            if (running.get()) {
                                TargetDataLine current = line;
                                if (current != null && current.isOpen()) current.flush();
                                listening.set(true);
                                notifyStatus("Listening · Whisper.cpp · ready for your next question");
                            }
                        }
                    }
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            if (running.get()) notifyStatus("Speech input error: " + safeMessage(ex));
        } finally {
            listening.set(false);
            TargetDataLine current = line;
            line = null;
            if (current != null) {
                try { current.stop(); } catch (Exception ignored) { }
                try { current.close(); } catch (Exception ignored) { }
            }
            running.set(false);
            paused.set(false);
        }
    }

    private void transcribeAndDeliver(byte[] pcm) {
        Path working = null;
        try {
            Path voiceDirectory = config.dataDirectory().resolve("voice");
            Files.createDirectories(voiceDirectory);
            working = Files.createTempDirectory(voiceDirectory, "whisper-");
            Path wav = working.resolve("utterance.wav");
            Path outputPrefix = working.resolve("transcript");
            Path transcriptFile = working.resolve("transcript.txt");
            Path logFile = working.resolve("whisper.log");
            writeWav16k(pcm, captureRate, wav);

            List<String> command = List.of(
                    config.whisperExecutable(),
                    "-m", config.whisperModel(),
                    "-f", wav.toString(),
                    "-l", "en",
                    "-nt",
                    "-np",
                    "-t", Integer.toString(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1))),
                    "-otxt",
                    "-of", outputPrefix.toString(),
                    "--prompt", "FloodAct Ghana, Accra, Kumasi, Tamale, Cape Coast, Sentinel-1, Sentinel-2, flood risk, community report, evacuation candidate."
            );
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(logFile.toFile())
                    .start();
            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IOException("Whisper transcription exceeded 120 seconds. Try a shorter utterance or the base.en model.");
            }
            if (process.exitValue() != 0) {
                String log = Files.isRegularFile(logFile) ? Files.readString(logFile, StandardCharsets.UTF_8) : "";
                throw new IOException("Whisper.cpp exited with code " + process.exitValue() + (log.isBlank() ? ". Check the executable and model files." : ": " + tail(log, 900)));
            }
            if (!Files.isRegularFile(transcriptFile)) throw new IOException("Whisper.cpp completed without producing its transcript file.");
            String transcript = Files.readString(transcriptFile, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
            if (transcript.isBlank()) {
                paused.set(false);
                listening.set(true);
                notifyStatus("I heard speech but Whisper could not transcribe it clearly. Please try again, closer to the microphone.");
                return;
            }
            Consumer<String> callback = transcriptConsumer;
            if (callback != null) callback.accept(transcript);
        } catch (Exception ex) {
            notifyStatus("Speech input error: " + safeMessage(ex));
        } finally {
            if (working != null) {
                try (var paths = Files.walk(working)) {
                    paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                        try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                    });
                } catch (IOException ignored) { }
            }
        }
    }

    private void waitUntilResumed() throws InterruptedException {
        while (running.get() && paused.get()) Thread.sleep(60);
    }

    public synchronized void resume() {
        if (!running.get() || line == null || !line.isOpen()) {
            throw new IllegalStateException("The Whisper microphone session is no longer available.");
        }
        if (!paused.get()) return;
        line.flush();
        paused.set(false);
        listening.set(true);
    }

    public synchronized void stop() {
        running.set(false);
        listening.set(false);
        paused.set(false);
        TargetDataLine current = line;
        line = null;
        if (current != null) {
            try { current.stop(); } catch (Exception ignored) { }
            try { current.close(); } catch (Exception ignored) { }
        }
        Thread worker = captureThread;
        captureThread = null;
        if (worker != null && worker != Thread.currentThread()) worker.interrupt();
    }

    private void notifyStatus(String message) {
        Consumer<String> callback = statusConsumer;
        if (callback != null) {
            try { callback.accept(message); } catch (RuntimeException ignored) { }
        }
    }

    private static double readThreshold(String configuredValue) {
        if (configuredValue == null || configuredValue.isBlank()) return DEFAULT_RMS_THRESHOLD;
        try { return Math.max(100.0, Math.min(5000.0, Double.parseDouble(configuredValue.trim()))); }
        catch (NumberFormatException ex) { return DEFAULT_RMS_THRESHOLD; }
    }

    private static double rms(byte[] pcm) {
        long sumSquares = 0;
        int count = pcm.length / 2;
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int sample = (short) ((pcm[i + 1] << 8) | (pcm[i] & 0xff));
            sumSquares += (long) sample * sample;
        }
        return count == 0 ? 0 : Math.sqrt((double) sumSquares / count);
    }

    static byte[] resampleTo16k(byte[] sourcePcm, int sourceRate) {
        if (sourceRate <= 0) throw new IllegalArgumentException("Source sample rate must be positive.");
        int inputSamples = sourcePcm.length / 2;
        if (sourceRate == TARGET_RATE) return sourcePcm.clone();
        if (inputSamples == 0) return new byte[0];
        int outputSamples = Math.max(1, (int) Math.round(inputSamples * (double) TARGET_RATE / sourceRate));
        byte[] output = new byte[outputSamples * 2];
        for (int i = 0; i < outputSamples; i++) {
            double sourcePosition = i * (double) sourceRate / TARGET_RATE;
            int left = Math.min(inputSamples - 1, (int) sourcePosition);
            int right = Math.min(inputSamples - 1, left + 1);
            double fraction = sourcePosition - left;
            short a = readShort(sourcePcm, left * 2);
            short b = readShort(sourcePcm, right * 2);
            int value = (int) Math.round(a + (b - a) * fraction);
            short bounded = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
            output[i * 2] = (byte) (bounded & 0xff);
            output[i * 2 + 1] = (byte) ((bounded >>> 8) & 0xff);
        }
        return output;
    }

    private static short readShort(byte[] bytes, int offset) {
        return (short) ((bytes[offset + 1] << 8) | (bytes[offset] & 0xff));
    }

    static void writeWav16k(byte[] sourcePcm, int sourceRate, Path destination) throws IOException {
        byte[] pcm16k = resampleTo16k(sourcePcm, sourceRate);
        AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, TARGET_RATE, SAMPLE_BITS, CHANNELS, 2, TARGET_RATE, false);
        try (ByteArrayInputStream bytes = new ByteArrayInputStream(pcm16k);
             AudioInputStream audio = new AudioInputStream(bytes, format, pcm16k.length / 2L)) {
            int written = AudioSystem.write(audio, javax.sound.sampled.AudioFileFormat.Type.WAVE, destination.toFile());
            if (written <= 0) throw new IOException("Java Sound could not write the temporary WAV recording.");
        } catch (IllegalArgumentException ex) {
            throw new IOException("Could not encode the captured audio as a 16 kHz WAV file.", ex);
        }
    }

    private static String tail(String text, int maxChars) {
        String normalized = text == null ? "" : text.trim();
        return normalized.length() <= maxChars ? normalized : normalized.substring(normalized.length() - maxChars);
    }

    private static String safeMessage(Exception ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }

    @Override public void close() { stop(); }
}
