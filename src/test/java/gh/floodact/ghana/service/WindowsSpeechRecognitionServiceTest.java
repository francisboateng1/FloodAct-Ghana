package gh.floodact.ghana.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WindowsSpeechRecognitionServiceTest {
    @Test
    void workerUsesBlockingRecognitionLoopAndDoesNotDropLowConfidenceFinalResults() {
        String script = WindowsSpeechRecognitionService.recognitionScript();
        assertTrue(script.contains("Recognize([TimeSpan]::FromSeconds(30))"));
        assertFalse(script.contains("Confidence -ge 0.30"));
        assertTrue(script.contains("TRANSCRIPT_B64:"));
        assertTrue(script.contains("VOICE_NOTICE:NO_MATCH"));
        assertTrue(script.contains("[Console]::In.ReadLine()"));
        assertTrue(script.contains("$control -ne 'RESUME'"));
    }

    @Test
    void javaWaitsForTheWorkerToOpenTheMicrophoneBeforeReportingListening() {
        String source;
        try {
            source = java.nio.file.Files.readString(java.nio.file.Path.of(
                    "src/main/java/gh/floodact/ghana/service/WindowsSpeechRecognitionService.java"));
        } catch (java.io.IOException ex) {
            throw new AssertionError("Could not read speech service source", ex);
        }
        assertTrue(source.contains("startup.await(15, TimeUnit.SECONDS)"));
        assertTrue(source.contains("listening.set(false);"));
        assertTrue(source.contains("listening.set(true);"));
        String script = WindowsSpeechRecognitionService.recognitionScript();
        assertTrue(script.indexOf("$engine.SetInputToDefaultAudioDevice()") < script.indexOf("LISTENING_READY:"));
    }

    @Test
    void workerLoadsBothCommandAndDictationGrammars() {
        String script = WindowsSpeechRecognitionService.recognitionScript();
        assertTrue(script.contains("FloodActCommandPhrases"));
        assertTrue(script.contains("$commandGrammar.Priority = 10"));
        assertTrue(script.contains("DictationGrammar"));
        assertTrue(script.contains("$dictation.Priority = 0"));
        assertTrue(script.contains("open satellite catalogue"));
        assertTrue(script.contains("how many incidents"));
        assertTrue(script.contains("explain this page"));
        assertTrue(script.contains("start guided tour"));
        assertTrue(script.contains("next section"));
    }

    @Test
    void workerReportsTheSelectedLocaleAndSupportsLocalePreference() {
        String script = WindowsSpeechRecognitionService.recognitionScript();
        assertTrue(script.contains("FLOODACT_SPEECH_CULTURE"));
        assertTrue(script.contains("LISTENING_READY:"));
        assertTrue(script.contains("en-GB"));
        assertTrue(script.contains("en-US"));
    }
}
