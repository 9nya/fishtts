package fishtts;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishTtsSoundboard {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static final Map<Path, Cached> CACHE = new ConcurrentHashMap<>();

    private record Cached(long modified, long size, short[] samples) {
    }

    private FishTtsSoundboard() {
    }

    public static List<Path> listSounds() {
        List<Path> sounds = new ArrayList<>();
        try {
            Path dir = FishTtsConfig.soundsDir();
            Files.createDirectories(dir);
            try (Stream<Path> stream = Files.list(dir)) {
                stream.filter(Files::isRegularFile).filter(FishTtsSoundboard::supported).forEach(sounds::add);
            }
        } catch (IOException e) {
            LOGGER.warn("Fish TTS could not read the sounds folder: {}", e.getMessage());
        }
        sounds.sort(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)));
        return sounds;
    }

    private static boolean supported(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".wav") || name.endsWith(".ogg");
    }

    public static String displayName(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.replace('_', ' ').trim();
    }

    public static void play(Path path) {
        Thread.ofVirtual().start(() -> {
            try {
                short[] samples = load(path);
                if (samples.length == 0) {
                    throw new IOException("no audio data");
                }
                FishTts.playSound(samples);
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                LOGGER.warn("Fish TTS could not play {}: {}", path.getFileName(), message);
                FishTtsKeybind.showOverlay("Fish TTS: could not play " + path.getFileName() + " (" + message + ")");
            }
        });
    }

    private static short[] load(Path path) throws Exception {
        long modified = Files.getLastModifiedTime(path).toMillis();
        long size = Files.size(path);
        Cached cached = CACHE.get(path);
        if (cached != null && cached.modified == modified && cached.size == size) {
            return cached.samples;
        }
        short[] samples = decode(path);
        CACHE.put(path, new Cached(modified, size, samples));
        return samples;
    }

    private static short[] decode(Path path) throws Exception {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".ogg")) {
            return decodeOgg(path);
        }
        return decodeWav(path);
    }

    private static short[] decodeWav(Path path) throws Exception {
        try (AudioInputStream source = AudioSystem.getAudioInputStream(path.toFile())) {
            AudioFormat base = source.getFormat();
            int channels = Math.max(1, base.getChannels());
            float rate = base.getSampleRate();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, channels, channels * 2, rate, false);
            try (AudioInputStream input = AudioSystem.getAudioInputStream(pcm, source)) {
                byte[] bytes = input.readAllBytes();
                int frameSize = channels * 2;
                int frames = bytes.length / frameSize;
                short[] mono = new short[frames];
                for (int i = 0; i < frames; i++) {
                    int sum = 0;
                    int offset = i * frameSize;
                    for (int c = 0; c < channels; c++) {
                        int lo = bytes[offset + c * 2] & 0xFF;
                        int hi = bytes[offset + c * 2 + 1];
                        sum += (short) ((hi << 8) | lo);
                    }
                    mono[i] = (short) (sum / channels);
                }
                return resample(mono, rate);
            }
        }
    }

    private static short[] decodeOgg(Path path) throws Exception {
        try (InputStream file = Files.newInputStream(path);
             JOrbisAudioStream stream = new JOrbisAudioStream(file)) {
            AudioFormat format = stream.getFormat();
            int channels = Math.max(1, format.getChannels());
            float rate = format.getSampleRate();
            FloatArrayList samples = new FloatArrayList();
            while (stream.readChunk(value -> samples.add(value))) {
                if (samples.size() > FishAudio.SAMPLE_RATE * 600) {
                    break;
                }
            }
            int frames = samples.size() / channels;
            short[] mono = new short[frames];
            for (int i = 0; i < frames; i++) {
                float sum = 0;
                for (int c = 0; c < channels; c++) {
                    sum += samples.getFloat(i * channels + c);
                }
                float value = sum / channels;
                if (value > 1f) {
                    value = 1f;
                } else if (value < -1f) {
                    value = -1f;
                }
                mono[i] = (short) Math.round(value * 32767.0);
            }
            return resample(mono, rate);
        }
    }

    private static short[] resample(short[] input, float rate) {
        if (input.length == 0 || rate <= 0 || Math.abs(rate - FishAudio.SAMPLE_RATE) < 1.0) {
            return input;
        }
        int length = (int) Math.round(input.length * (double) FishAudio.SAMPLE_RATE / rate);
        if (length <= 0) {
            return new short[0];
        }
        short[] output = new short[length];
        double step = (double) rate / FishAudio.SAMPLE_RATE;
        for (int i = 0; i < length; i++) {
            double position = i * step;
            int a = (int) position;
            if (a >= input.length - 1) {
                output[i] = input[input.length - 1];
                continue;
            }
            int b = a + 1;
            double fraction = position - a;
            output[i] = (short) Math.round(input[a] + (input[b] - input[a]) * fraction);
        }
        return output;
    }
}
