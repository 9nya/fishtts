package fishtts;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishTtsConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    public static final String DEFAULT_MODEL = "s3-pro-free";
    public static final String DEFAULT_LATENCY = "balanced";
    public static final int DEFAULT_VOLUME = 100;
    private static final String DIR_NAME = "fishtts";
    private static final String FILE_NAME = "fishtts.properties";
    private static final String SOUNDS_DIR_NAME = "sounds";
    private static final String KEY_API_KEY = "api_key";
    private static final String KEY_VOICE_ID = "voice_id";
    private static final String KEY_HEAR_SELF = "hear_self";
    private static final String KEY_HEAR_SOUNDS = "hear_sounds";
    private static final String KEY_SEND_TO_CHAT = "chat_mode_sends_to_chat";
    private static final String KEY_MODEL = "model";
    private static final String KEY_LATENCY = "latency";
    private static final String KEY_ONLY_WHEN_UNMUTED = "only_speak_when_unmuted";
    private static final String KEY_VOLUME = "volume";

    private final String apiKey;
    private final String voiceId;
    private final boolean hearSelf;
    private final boolean hearSounds;
    private final boolean sendToChat;
    private final boolean onlyWhenUnmuted;
    private final String model;
    private final String latency;
    private final int volume;

    public FishTtsConfig(String apiKey, String voiceId, boolean hearSelf, boolean hearSounds, boolean sendToChat, boolean onlyWhenUnmuted, String model, String latency, int volume) {
        this.apiKey = clean(apiKey);
        this.voiceId = clean(voiceId);
        this.hearSelf = hearSelf;
        this.hearSounds = hearSounds;
        this.sendToChat = sendToChat;
        this.onlyWhenUnmuted = onlyWhenUnmuted;
        String modelValue = clean(model);
        this.model = modelValue.isEmpty() ? DEFAULT_MODEL : modelValue;
        String latencyValue = clean(latency);
        this.latency = latencyValue.isEmpty() ? DEFAULT_LATENCY : latencyValue;
        this.volume = Math.max(0, Math.min(100, volume));
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir().resolve(DIR_NAME);
    }

    public static Path soundsDir() {
        return configDir().resolve(SOUNDS_DIR_NAME);
    }

    private static Path file() {
        return configDir().resolve(FILE_NAME);
    }

    public static void ensureDirs() throws IOException {
        Files.createDirectories(soundsDir());
    }

    private static void moveOldFile() {
        Path oldFile = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        Path newFile = file();
        if (Files.exists(newFile) || !Files.exists(oldFile)) {
            return;
        }
        try {
            Files.move(oldFile, newFile);
        } catch (IOException e) {
            LOGGER.warn("Fish TTS could not move the old config file: {}", e.getMessage());
        }
    }

    public static FishTtsConfig load() throws IOException {
        ensureDirs();
        moveOldFile();
        Path file = file();
        if (!Files.exists(file)) {
            FishTtsConfig empty = new FishTtsConfig("", "", false, false, false, true, DEFAULT_MODEL, DEFAULT_LATENCY, DEFAULT_VOLUME);
            empty.save();
            return empty;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        boolean hearSelf = Boolean.parseBoolean(properties.getProperty(KEY_HEAR_SELF, "false").trim());
        String hearSoundsValue = properties.getProperty(KEY_HEAR_SOUNDS);
        boolean hearSounds = hearSoundsValue == null ? hearSelf : Boolean.parseBoolean(hearSoundsValue.trim());
        return new FishTtsConfig(
            properties.getProperty(KEY_API_KEY, ""),
            properties.getProperty(KEY_VOICE_ID, ""),
            hearSelf,
            hearSounds,
            Boolean.parseBoolean(properties.getProperty(KEY_SEND_TO_CHAT, "false").trim()),
            Boolean.parseBoolean(properties.getProperty(KEY_ONLY_WHEN_UNMUTED, "true").trim()),
            properties.getProperty(KEY_MODEL, DEFAULT_MODEL),
            properties.getProperty(KEY_LATENCY, DEFAULT_LATENCY),
            parseVolume(properties.getProperty(KEY_VOLUME, "")));
    }

    public void save() throws IOException {
        ensureDirs();
        Properties properties = new Properties();
        properties.setProperty(KEY_API_KEY, this.apiKey);
        properties.setProperty(KEY_VOICE_ID, this.voiceId);
        properties.setProperty(KEY_HEAR_SELF, Boolean.toString(this.hearSelf));
        properties.setProperty(KEY_HEAR_SOUNDS, Boolean.toString(this.hearSounds));
        properties.setProperty(KEY_SEND_TO_CHAT, Boolean.toString(this.sendToChat));
        properties.setProperty(KEY_ONLY_WHEN_UNMUTED, Boolean.toString(this.onlyWhenUnmuted));
        properties.setProperty(KEY_MODEL, this.model);
        properties.setProperty(KEY_LATENCY, this.latency);
        properties.setProperty(KEY_VOLUME, Integer.toString(this.volume));
        try (Writer writer = Files.newBufferedWriter(file())) {
            properties.store(writer, "Fish TTS settings");
        }
    }

    public String apiKey() {
        return this.apiKey;
    }

    public String voiceId() {
        return this.voiceId;
    }

    public boolean hearSelf() {
        return this.hearSelf;
    }

    public boolean hearSounds() {
        return this.hearSounds;
    }

    public boolean sendToChat() {
        return this.sendToChat;
    }

    public boolean onlyWhenUnmuted() {
        return this.onlyWhenUnmuted;
    }

    public String model() {
        return this.model;
    }

    public String latency() {
        return this.latency;
    }

    public int volume() {
        return this.volume;
    }

    private static int parseVolume(String value) {
        try {
            return Math.max(0, Math.min(100, Integer.parseInt(value.trim())));
        } catch (NumberFormatException e) {
            return DEFAULT_VOLUME;
        }
    }

    public boolean isComplete() {
        return !this.apiKey.isEmpty() && !this.voiceId.isEmpty();
    }
}
