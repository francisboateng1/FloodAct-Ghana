package gh.floodact.ghana.service;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioSystem;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WhisperCppSpeechRecognitionServiceTest {
    @Test
    void resamples44100HzPcmTo16000HzMonoPcm() {
        byte[] source = new byte[44_100 / 10 * 2]; // 100 ms of 44.1 kHz mono PCM
        byte[] converted = WhisperCppSpeechRecognitionService.resampleTo16k(source, 44_100);
        assertEquals(1_600 * 2, converted.length);
    }

    @Test
    void writesWhisperCompatible16KhzMonoWave() throws Exception {
        Path wav = Files.createTempFile("floodact-whisper-test-", ".wav");
        try {
            byte[] pcm = new byte[44_100 / 5 * 2];
            WhisperCppSpeechRecognitionService.writeWav16k(pcm, 44_100, wav);
            AudioFileFormat format = AudioSystem.getAudioFileFormat(wav.toFile());
            assertEquals(AudioFileFormat.Type.WAVE, format.getType());
            assertEquals(16_000f, format.getFormat().getSampleRate());
            assertEquals(1, format.getFormat().getChannels());
            assertEquals(16, format.getFormat().getSampleSizeInBits());
        } finally {
            Files.deleteIfExists(wav);
        }
    }

    @Test
    void keepsMicrophoneVadThresholdWithinSafeBounds() throws Exception {
        var method = WhisperCppSpeechRecognitionService.class.getDeclaredMethod("readThreshold", String.class);
        method.setAccessible(true);
        assertEquals(430.0, (double) method.invoke(null, "430"));
        assertEquals(100.0, (double) method.invoke(null, "1"));
        assertEquals(5000.0, (double) method.invoke(null, "9000"));
    }
}
