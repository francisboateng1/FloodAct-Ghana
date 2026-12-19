package gh.floodact.ghana.service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Local Windows microphone input using System.Speech.
 *
 * The PowerShell worker uses the blocking Recognize(TimeSpan) API in a loop
 * instead of a PowerShell event subscription. This avoids runspace/event
 * dispatch differences between Windows PowerShell versions. Both a high-
 * priority command grammar and the general dictation grammar are loaded. Final
 * recognitions are forwarded regardless of confidence: the application shows
 * the transcript and only performs safe, deterministic workspace actions.
 */
public final class WindowsSpeechRecognitionService implements AutoCloseable {
    private final AtomicBoolean listening = new AtomicBoolean(false);
    private volatile Process process;
    private volatile Thread outputThread;
    private volatile BufferedWriter controlWriter;
    private final AtomicBoolean paused = new AtomicBoolean(false);

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public boolean isListening() { return listening.get(); }
    public boolean isPaused() { return paused.get(); }

    public synchronized void start(Consumer<String> onTranscript, Consumer<String> onStatus) throws IOException {
        if (!isWindows()) {
            throw new IllegalStateException("Built-in microphone recognition is currently available on Windows. Use a Windows speech recognizer or configure an alternative provider.");
        }
        Process existing = process;
        if (existing != null && existing.isAlive()) {
            if (paused.get()) resume();
            return;
        }
        if (listening.get()) return;

        String encodedScript = encodePowerShell(recognitionScript());
        ProcessBuilder builder = new ProcessBuilder(findPowerShell(), "-NoLogo", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass", "-EncodedCommand", encodedScript);
        builder.redirectErrorStream(true);
        Process started = builder.start();
        process = started;
        controlWriter = new BufferedWriter(new OutputStreamWriter(started.getOutputStream(), StandardCharsets.UTF_8));
        paused.set(false);
        listening.set(false);
        CountDownLatch startup = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<String> startupFailure = new java.util.concurrent.atomic.AtomicReference<>();
        notify(onStatus, "Starting Windows speech recognition and opening the microphone…");

        Thread reader = new Thread(() -> readRecognitionOutput(started, onTranscript, onStatus, startup, startupFailure),
                "floodact-speech-input");
        reader.setDaemon(true);
        outputThread = reader;
        reader.start();

        // Do not report the microphone as active merely because PowerShell launched.
        // Wait until System.Speech has selected a recognizer, opened the audio device,
        // and loaded both grammars. This exposes startup failures instead of presenting
        // a false Listening state while the worker is already exiting.
        try {
            if (!startup.await(15, TimeUnit.SECONDS)) {
                stop();
                throw new IOException("Windows speech recognizer did not become ready within 15 seconds. Check the installed Windows speech recognition language and microphone privacy permissions.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            stop();
            throw new IOException("Interrupted while starting the Windows microphone.", ex);
        }
        String failure = startupFailure.get();
        if (failure != null) {
            stop();
            throw new IOException(failure);
        }
        if (process != started || !started.isAlive()) {
            stop();
            throw new IOException("Windows speech recognition exited during microphone startup. Check Windows speech recognition and microphone access.");
        }
    }

    private void readRecognitionOutput(Process started, Consumer<String> onTranscript, Consumer<String> onStatus,
                                       CountDownLatch startup, java.util.concurrent.atomic.AtomicReference<String> startupFailure) {
        boolean ready = false;
        String speechError = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(started.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("LISTENING_READY")) {
                    ready = true;
                    listening.set(true);
                    String locale = line.contains(":") ? line.substring(line.indexOf(':') + 1).trim() : "Windows speech";
                    notify(onStatus, "Listening · " + locale + " · microphone ready; say ‘open dashboard’ or ‘help’");
                    startup.countDown();
                } else if (line.startsWith("TRANSCRIPT_B64:")) {
                    String encoded = line.substring("TRANSCRIPT_B64:".length()).trim();
                    try {
                        String transcript = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8).trim();
                        if (!transcript.isBlank()) {
                            paused.set(true);
                            listening.set(false);
                            onTranscript.accept(transcript);
                        }
                    } catch (IllegalArgumentException ignored) {
                        notify(onStatus, "A speech result could not be decoded. Please try again.");
                    }
                    // The worker waits for RESUME after each final utterance. Keep the
                    // recognizer process and microphone device alive between turns.
                } else if (line.equals("VOICE_NOTICE:NO_MATCH")) {
                    notify(onStatus, "I heard audio but could not transcribe it. Try ‘open dashboard’ or ‘help’.");
                } else if (line.startsWith("VOICE_ERROR_B64:")) {
                    try {
                        speechError = new String(Base64.getDecoder().decode(line.substring("VOICE_ERROR_B64:".length()).trim()), StandardCharsets.UTF_8);
                    } catch (IllegalArgumentException ignored) {
                        speechError = "Windows speech recognition could not start.";
                    }
                    notify(onStatus, "Voice input unavailable · " + speechError);
                    startupFailure.compareAndSet(null, speechError);
                    startup.countDown();
                }
            }
            int exit = started.waitFor();
            if (process == started) {
                if (speechError != null) {
                    notify(onStatus, "Voice input unavailable · " + speechError);
                } else {
                    notify(onStatus, "Speech recognition process ended unexpectedly (exit " + exit + "). Check Windows Speech settings and microphone access.");
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            if (listening.get()) notify(onStatus, "Speech input error: " + safeMessage(ex));
        } finally {
            if (!ready && startupFailure.get() == null) {
                startupFailure.compareAndSet(null, speechError != null ? speechError :
                        "Speech recognizer stopped before becoming ready. Check Windows speech recognition language components and microphone permissions.");
            }
            startup.countDown();
            if (process == started) {
                process = null;
                controlWriter = null;
                listening.set(false);
                paused.set(false);
            }
        }
    }

    /** Resume the same recognizer after TTS; avoids repeatedly reopening the microphone. */
    public synchronized void resume() throws IOException {
        Process current = process;
        BufferedWriter writer = controlWriter;
        if (current == null || !current.isAlive() || writer == null) {
            throw new IllegalStateException("The microphone session is no longer available.");
        }
        if (!paused.get()) return;
        writer.write("RESUME");
        writer.newLine();
        writer.flush();
        paused.set(false);
        listening.set(true);
    }

    public synchronized void stop() {
        listening.set(false);
        paused.set(false);
        Process current = process;
        process = null;
        controlWriter = null;
        if (current != null) {
            current.destroy();
            try {
                if (!current.waitFor(2, TimeUnit.SECONDS)) current.destroyForcibly();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                current.destroyForcibly();
            }
        }
        Thread reader = outputThread;
        outputThread = null;
        if (reader != null && reader != Thread.currentThread()) reader.interrupt();
    }

    /** Exposed package-private so tests can guard the worker protocol and command vocabulary. */
    static String recognitionScript() {
        return """
                $ErrorActionPreference = 'Stop'
                [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
                $engine = $null
                function Write-FloodActError([string]$message) {
                    $bytes = [Text.Encoding]::UTF8.GetBytes($message)
                    $encoded = [Convert]::ToBase64String($bytes)
                    [Console]::Out.WriteLine('VOICE_ERROR_B64:' + $encoded)
                    [Console]::Out.Flush()
                }
                try {
                    Add-Type -AssemblyName System.Speech
                    $installed = [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()
                    if ($null -eq $installed -or $installed.Count -eq 0) {
                        throw 'No Windows speech recognizer is installed. Install an English Speech component in Windows Settings.'
                    }

                    # Prefer a configured locale, then en-GB (often a closer starting point
                    # for Ghanaian English), then en-US, then any installed English model.
                    $preferred = $env:FLOODACT_SPEECH_CULTURE
                    $selected = $null
                    if (-not [string]::IsNullOrWhiteSpace($preferred)) {
                        $selected = $installed | Where-Object { $_.Culture.Name -ieq $preferred } | Select-Object -First 1
                    }
                    if ($null -eq $selected) { $selected = $installed | Where-Object { $_.Culture.Name -ieq 'en-GB' } | Select-Object -First 1 }
                    if ($null -eq $selected) { $selected = $installed | Where-Object { $_.Culture.Name -ieq 'en-US' } | Select-Object -First 1 }
                    if ($null -eq $selected) { $selected = $installed | Where-Object { $_.Culture.Name -like 'en-*' } | Select-Object -First 1 }
                    if ($null -eq $selected) { $selected = $installed[0] }

                    $engine = [System.Speech.Recognition.SpeechRecognitionEngine]::new($selected)
                    $engine.SetInputToDefaultAudioDevice()
                    $engine.InitialSilenceTimeout = [TimeSpan]::FromSeconds(12)
                    $engine.BabbleTimeout = [TimeSpan]::FromSeconds(5)
                    $engine.EndSilenceTimeout = [TimeSpan]::FromMilliseconds(950)
                    $engine.EndSilenceTimeoutAmbiguous = [TimeSpan]::FromMilliseconds(1400)
                    $engine.MaxAlternates = 5

                    # A constrained grammar makes the application's supported commands
                    # easier to recognize. General dictation remains enabled as a fallback.
                    $phrases = @(
                        'help', 'what can you do', 'what commands do you understand', 'explain this page', 'what does this page show', 'guide me through this page', 'start guided tour', 'guide me through floodact', 'take me through the system', 'next section', 'continue the tour', 'previous section',
                        'hello', 'hello floodact', 'good morning', 'good afternoon', 'thank you', 'thanks',
                        'open dashboard', 'open the dashboard', 'show dashboard', 'show the dashboard', 'go to dashboard',
                        'open map', 'open the map', 'show the map', 'open ghana map', 'guide me through the map', 'explain the map',
                        'open incidents', 'open the incident register', 'show incidents', 'open incident register',
                        'open satellite catalogue', 'open the satellite catalogue', 'open satellite catalog', 'open sentinel catalogue', 'show satellite catalogue',
                        'open processing lab', 'open the processing lab', 'open processing',
                        'open environmental observations', 'show environmental observations', 'open environment',
                        'open community reports', 'open reports', 'show field reports',
                        'open candidate safe places', 'show candidate safe places', 'open safe places', 'open hotspots',
                        'open alerts', 'open alerts and messaging', 'show alerts',
                        'open risk triage', 'show risk triage', 'open risk assessment',
                        'open historical analysis', 'open history', 'show historical trends',
                        'open reports and audit', 'open audit', 'open system settings', 'open settings',
                        'how many incidents', 'count incidents', 'how many reports', 'how many field reports',
                        'how many safe places', 'what is the system status', 'system status',
                        'what is the flood risk', 'give me the flood risk', 'give me the flood risk detected by my voice',
                        'risk detected', 'show risk triage', 'high risk incidents',
                        'send an alert', 'issue a warning', 'broadcast a warning'
                    )
                    $choices = [System.Speech.Recognition.Choices]::new()
                    foreach ($phrase in $phrases) { $choices.Add([string]$phrase) }
                    $builder = [System.Speech.Recognition.GrammarBuilder]::new($selected.Culture)
                    $builder.Append($choices)
                    $commandGrammar = [System.Speech.Recognition.Grammar]::new($builder)
                    $commandGrammar.Name = 'FloodActCommandPhrases'
                    $commandGrammar.Priority = 10
                    $engine.LoadGrammar($commandGrammar)

                    $dictation = [System.Speech.Recognition.DictationGrammar]::new()
                    $dictation.Name = 'FloodActGeneralDictation'
                    $dictation.Priority = 0
                    $engine.LoadGrammar($dictation)

                    [Console]::Out.WriteLine('LISTENING_READY:' + $selected.Culture.Name)
                    [Console]::Out.Flush()

                    # Blocking recognition loop is more predictable in Windows PowerShell
                    # than script-block event callbacks. It emits only final utterances.
                    while ($true) {
                        $result = $engine.Recognize([TimeSpan]::FromSeconds(30))
                        if ($null -eq $result) {
                            [Console]::Out.WriteLine('VOICE_NOTICE:NO_MATCH')
                            [Console]::Out.Flush()
                            continue
                        }
                        $text = [string]$result.Text
                        if (-not [string]::IsNullOrWhiteSpace($text) -and $text.Trim().Length -ge 2) {
                            # Do not suppress low-confidence final results. The UI displays
                            # the transcript, and only safe local navigation/query actions run.
                            $encoded = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($text.Trim()))
                            [Console]::Out.WriteLine('TRANSCRIPT_B64:' + $encoded)
                            [Console]::Out.Flush()
                            # Half-duplex gate: retain the same recognizer/device while
                            # Java plays TTS, then resume only on an explicit signal.
                            $control = [Console]::In.ReadLine()
                            if ($control -ne 'RESUME') { break }
                        } else {
                            [Console]::Out.WriteLine('VOICE_NOTICE:NO_MATCH')
                            [Console]::Out.Flush()
                        }
                    }
                }
                catch {
                    Write-FloodActError $_.Exception.Message
                    exit 4
                }
                finally {
                    if ($engine -ne $null) { $engine.Dispose() }
                }
                """;
    }

    static String powershellSpeakScript(String text, int volume) {
        String payload = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        return "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Speech; " +
                "$text=[Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('" + payload + "'));" +
                "$speaker=[System.Speech.Synthesis.SpeechSynthesizer]::new();" +
                "$speaker.Volume=" + Math.max(0, Math.min(100, volume)) + ";" +
                "$speaker.Speak($text); $speaker.Dispose();";
    }

    static String encodePowerShell(String script) {
        return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
    }

    static String findPowerShell() {
        String root = System.getenv("SystemRoot");
        if (root != null && !root.isBlank()) {
            java.nio.file.Path candidate = java.nio.file.Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            if (java.nio.file.Files.isRegularFile(candidate)) return candidate.toString();
        }
        return "powershell.exe";
    }

    private static void notify(Consumer<String> callback, String message) {
        if (callback != null) try { callback.accept(message); } catch (RuntimeException ignored) { }
    }

    private static String safeMessage(Exception ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }

    @Override public void close() { stop(); }
}
