package fishtts;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

final class FishAudio {
    static final int SAMPLE_RATE = 48000;
    static final int FRAME_SAMPLES = 960; // 20 ms at 48 kHz
    private static final String API_URL = "https://api.fish.audio/v1/tts";
    private static final int API_SAMPLE_RATE = 44100;
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build();

    private FishAudio() {
    }

    static short[] synthesize(String apiKey, String model, String voiceId, String text, String latency) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        body.addProperty("reference_id", voiceId);
        body.addProperty("format", "pcm");
        body.addProperty("sample_rate", API_SAMPLE_RATE);
        body.addProperty("latency", latency);
        HttpRequest request = HttpRequest.newBuilder(URI.create(API_URL))
            .timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .header("model", model)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        byte[] pcm = response.body();
        if (response.statusCode() != 200) {
            String detail = new String(pcm, StandardCharsets.UTF_8).trim();
            if (detail.length() > 300) {
                detail = detail.substring(0, 300);
            }
            String hint = switch (response.statusCode()) {
                case 401 -> " (invalid API key)";
                case 402 -> " (no API credit for this key)";
                default -> "";
            };
            throw new IOException("API error " + response.statusCode() + hint + (detail.isEmpty() ? "" : ": " + detail));
        }
        return convert(pcm);
    }

    static short[] scale(short[] samples, int volume) {
        int percent = Math.max(0, Math.min(100, volume));
        if (percent == 100) {
            return samples;
        }
        double factor = percent / 100.0;
        short[] output = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            output[i] = (short) Math.round(samples[i] * factor);
        }
        return output;
    }

    private static short[] convert(byte[] pcm) {
        if (pcm.length < 2) {
            return new short[0];
        }
        ShortBuffer input = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        short[] raw = new short[input.remaining()];
        input.get(raw);
        int length = (int) (raw.length * (long) SAMPLE_RATE / API_SAMPLE_RATE);
        short[] output = new short[length];
        for (int i = 0; i < length; i++) {
            double position = i * (double) API_SAMPLE_RATE / SAMPLE_RATE;
            int a = (int) position;
            int b = Math.min(a + 1, raw.length - 1);
            output[i] = (short) (raw[a] + (raw[b] - raw[a]) * (position - a));
        }
        return output;
    }
}
