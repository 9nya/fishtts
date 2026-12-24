package fishtts;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;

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

    interface Listener {
        boolean onSamples(short[] samples) throws InterruptedException;
    }

    static void stream(String apiKey, String model, String voiceId, String text, String latency, Listener listener)
            throws IOException, InterruptedException {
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
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream pcm = response.body()) {
            if (response.statusCode() != 200) {
                String detail = new String(pcm.readAllBytes(), StandardCharsets.UTF_8).trim();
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
            PcmStream converter = new PcmStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = pcm.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException();
                }
                short[] samples = converter.accept(buffer, read);
                if (samples.length > 0 && !listener.onSamples(samples)) {
                    return;
                }
            }
            short[] tail = converter.finish();
            if (tail.length > 0) {
                listener.onSamples(tail);
            }
        }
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

    static final class PcmStream {
        private static final double STEP = (double) API_SAMPLE_RATE / SAMPLE_RATE;
        private boolean hasByte;
        private byte pendingByte;
        private short[] carry = new short[0];
        private long inputOffset;
        private long inputSamples;
        private long outputSamples;

        short[] accept(byte[] data, int length) {
            if (length <= 0) {
                return new short[0];
            }
            byte[] bytes;
            int total;
            if (hasByte) {
                bytes = new byte[length + 1];
                bytes[0] = pendingByte;
                System.arraycopy(data, 0, bytes, 1, length);
                total = length + 1;
                hasByte = false;
            } else {
                bytes = data;
                total = length;
            }
            int sampleCount = total / 2;
            if ((total & 1) != 0) {
                hasByte = true;
                pendingByte = bytes[total - 1];
            }
            if (sampleCount == 0) {
                return new short[0];
            }
            short[] raw = new short[sampleCount];
            for (int i = 0; i < sampleCount; i++) {
                int lo = bytes[i * 2] & 0xFF;
                int hi = bytes[i * 2 + 1];
                raw[i] = (short) ((hi << 8) | lo);
            }
            inputSamples += sampleCount;
            return resample(raw);
        }

        short[] finish() {
            long target = inputSamples * SAMPLE_RATE / API_SAMPLE_RATE;
            if (outputSamples >= target || carry.length == 0) {
                return new short[0];
            }
            int remaining = (int) Math.min(target - outputSamples, 4);
            short[] out = new short[remaining];
            int outCount = 0;
            while (outputSamples < target && outCount < out.length && carry.length > 0) {
                double position = position(outputSamples);
                long a = (long) position;
                int relative = (int) (a - inputOffset);
                if (relative < 0 || relative >= carry.length) {
                    break;
                }
                int b = Math.min(relative + 1, carry.length - 1);
                double fraction = position - a;
                out[outCount++] = interpolate(carry[relative], carry[b], fraction);
                outputSamples++;
            }
            return Arrays.copyOf(out, outCount);
        }

        private short[] resample(short[] raw) {
            int count = carry.length + raw.length;
            if (count == 0) {
                return new short[0];
            }
            short[] buf = new short[count];
            System.arraycopy(carry, 0, buf, 0, carry.length);
            System.arraycopy(raw, 0, buf, carry.length, raw.length);
            int maxOut = (int) (count / STEP) + 2;
            short[] out = new short[maxOut];
            int outCount = 0;
            while (true) {
                double position = position(outputSamples);
                long a = (long) position;
                int relative = (int) (a - inputOffset);
                if (relative + 1 >= count) {
                    break;
                }
                double fraction = position - a;
                out[outCount++] = interpolate(buf[relative], buf[relative + 1], fraction);
                outputSamples++;
            }
            long drop = (long) position(outputSamples) - inputOffset;
            if (drop < 0) {
                drop = 0;
            } else if (drop > count) {
                drop = count;
            }
            carry = Arrays.copyOfRange(buf, (int) drop, count);
            inputOffset += drop;
            return Arrays.copyOf(out, outCount);
        }

        private static double position(long outputSample) {
            return outputSample * API_SAMPLE_RATE / (double) SAMPLE_RATE;
        }

        private static short interpolate(short a, short b, double fraction) {
            return (short) (a + (b - a) * fraction);
        }
    }
}
