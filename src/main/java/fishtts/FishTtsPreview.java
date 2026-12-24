package fishtts;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.minecraft.client.Minecraft;

public final class FishTtsPreview {
    private static final AtomicLong REQUEST = new AtomicLong();
    private static volatile SourceDataLine previewLine;

    private FishTtsPreview() {
    }

    public static void play(String voiceId, BiConsumer<String, Boolean> status) {
        stop();
        long request = REQUEST.incrementAndGet();
        Thread.ofVirtual().start(() -> {
            SourceDataLine line = null;
            try {
                FishTtsConfig config = FishTtsConfig.load();
                if (config.apiKey().isEmpty()) {
                    post(request, status, "Enter your API key in settings to hear a preview", true);
                    return;
                }
                AudioFormat format = new AudioFormat(FishAudio.SAMPLE_RATE, 16, 1, true, false);
                SourceDataLine opened = AudioSystem.getSourceDataLine(format);
                try {
                    opened.open(format);
                } catch (Exception e) {
                    opened.close();
                    throw e;
                }
                line = opened;
                previewLine = line;
                if (request != REQUEST.get()) {
                    return;
                }
                line.start();
                post(request, status, "Loading preview...", false);
                SourceDataLine activeLine = line;
                boolean[] playing = {false};
                FishAudio.stream(config.apiKey(), config.model(), voiceId,
                    "Hello! This is a preview of this voice.", config.latency(), samples -> {
                        if (request != REQUEST.get() || previewLine != activeLine) {
                            return false;
                        }
                        short[] scaled = FishAudio.scale(samples, config.volume());
                        if (!playing[0]) {
                            playing[0] = true;
                            post(request, status, "Playing preview...", false);
                        }
                        write(activeLine, scaled);
                        return request == REQUEST.get() && previewLine == activeLine;
                    });
                if (request != REQUEST.get() || previewLine != activeLine) {
                    return;
                }
                line.drain();
                if (!playing[0]) {
                    post(request, status, "Preview was empty", true);
                } else {
                    post(request, status, "", false);
                }
            } catch (Exception e) {
                if (request == REQUEST.get()) {
                    String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    post(request, status, "Could not play preview: " + message, true);
                }
            } finally {
                if (line != null) {
                    if (previewLine == line) {
                        previewLine = null;
                    }
                    try {
                        line.stop();
                        line.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        });
    }

    public static void stop() {
        REQUEST.incrementAndGet();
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

    private static void post(long request, BiConsumer<String, Boolean> status, String text, boolean error) {
        Minecraft.getInstance().execute(() -> {
            if (request == REQUEST.get()) {
                status.accept(text, error);
            }
        });
    }

    private static void write(SourceDataLine line, short[] samples) {
        byte[] buffer = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            short sample = samples[i];
            buffer[i * 2] = (byte) sample;
            buffer[i * 2 + 1] = (byte) (sample >> 8);
        }
        line.write(buffer, 0, buffer.length);
    }
}
