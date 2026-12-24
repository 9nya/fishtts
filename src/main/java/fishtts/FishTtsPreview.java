package fishtts;

import java.util.function.BiConsumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishTtsPreview {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static volatile SourceDataLine previewLine;

    private FishTtsPreview() {
    }

    public static void play(String voiceId, BiConsumer<String, Boolean> status) {
        Thread.ofVirtual().start(() -> {
            try {
                FishTtsConfig config = FishTtsConfig.load();
                if (config.apiKey().isEmpty()) {
                    post(status, "Enter your API key in settings to hear a preview", true);
                    return;
                }
                post(status, "Loading preview...", false);
                short[] samples = FishAudio.synthesize(config.apiKey(), config.model(), voiceId,
                    "Hello! This is a preview of this voice.", "balanced");
                if (samples.length == 0) {
                    post(status, "Preview was empty", true);
                    return;
                }
                samples = FishAudio.scale(samples, config.volume());
                post(status, "Playing preview...", false);
                playSamples(samples);
                post(status, "", false);
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                post(status, "Could not play preview: " + message, true);
            }
        });
    }

    public static void stop() {
        SourceDataLine line = previewLine;
        previewLine = null;
        if (line != null) {
            try {
                line.stop();
                line.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static void post(BiConsumer<String, Boolean> status, String text, boolean error) {
        Minecraft.getInstance().execute(() -> status.accept(text, error));
    }

    private static void playSamples(short[] samples) {
        stop();
        AudioFormat format = new AudioFormat(FishAudio.SAMPLE_RATE, 16, 1, true, false);
        SourceDataLine line = null;
        try {
            line = AudioSystem.getSourceDataLine(format);
            line.open(format);
            previewLine = line;
            line.start();
            byte[] buffer = new byte[FishAudio.FRAME_SAMPLES * 2];
            for (int offset = 0; offset < samples.length; offset += FishAudio.FRAME_SAMPLES) {
                if (previewLine != line) return;
                int count = Math.min(FishAudio.FRAME_SAMPLES, samples.length - offset);
                for (int i = 0; i < count; i++) {
                    short sample = samples[offset + i];
                    buffer[i * 2] = (byte) sample;
                    buffer[i * 2 + 1] = (byte) (sample >> 8);
                }
                line.write(buffer, 0, count * 2);
            }
            line.drain();
        } catch (Exception e) {
            if (previewLine == line) {
                LOGGER.warn("Fish TTS: could not play preview: {}", e.getMessage());
            }
        } finally {
            if (line != null) {
                if (previewLine == line) previewLine = null;
                try {
                    line.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
