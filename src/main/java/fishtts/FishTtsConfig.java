package fishtts;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class FishTtsConfig {
    public static final String DEFAULT_MODEL = "s3-pro-free";
    public static final String DEFAULT_LATENCY = "balanced";
    private static final String FILE_NAME = "fishtts.properties";
    private static final String KEY_API_KEY = "api_key";
    private static final String KEY_VOICE_ID = "voice_id";
    private static final String KEY_HEAR_SELF = "hear_self";
    private static final String KEY_SEND_TO_CHAT = "chat_mode_sends_to_chat";
    private static final String KEY_MODEL = "model";
    private static final String KEY_LATENCY = "latency";
    private static final String KEY_ONLY_WHEN_UNMUTED = "only_speak_when_unmuted";

    private final String apiKey;
    private final String voiceId;
    private final boolean hearSelf;
    private final boolean sendToChat;
    private final boolean onlyWhenUnmuted;
    private final String model;
    private final String latency;

    public FishTtsConfig(String apiKey, String voiceId, boolean hearSelf, boolean sendToChat, boolean onlyWhenUnmuted, String model, String latency) {
        this.apiKey = clean(apiKey);
        this.voiceId = clean(voiceId);
        this.hearSelf = hearSelf;
        this.sendToChat = sendToChat;
        this.onlyWhenUnmuted = onlyWhenUnmuted;
        String modelValue = clean(model);
        this.model = modelValue.isEmpty() ? DEFAULT_MODEL : modelValue;
        String latencyValue = clean(latency);
        this.latency = latencyValue.isEmpty() ? DEFAULT_LATENCY : latencyValue;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static FishTtsConfig load() throws IOException {
        Path file = file();
        if (!Files.exists(file)) {
            FishTtsConfig empty = new FishTtsConfig("", "", false, false, true, DEFAULT_MODEL, DEFAULT_LATENCY);
            empty.save();
            return empty;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        return new FishTtsConfig(
            properties.getProperty(KEY_API_KEY, ""),
            properties.getProperty(KEY_VOICE_ID, ""),
            Boolean.parseBoolean(properties.getProperty(KEY_HEAR_SELF, "false").trim()),
            Boolean.parseBoolean(properties.getProperty(KEY_SEND_TO_CHAT, "false").trim()),
            Boolean.parseBoolean(properties.getProperty(KEY_ONLY_WHEN_UNMUTED, "true").trim()),
            properties.getProperty(KEY_MODEL, DEFAULT_MODEL),
            properties.getProperty(KEY_LATENCY, DEFAULT_LATENCY));
    }

    public void save() throws IOException {
        Properties properties = new Properties();
        properties.setProperty(KEY_API_KEY, this.apiKey);
        properties.setProperty(KEY_VOICE_ID, this.voiceId);
        properties.setProperty(KEY_HEAR_SELF, Boolean.toString(this.hearSelf));
        properties.setProperty(KEY_SEND_TO_CHAT, Boolean.toString(this.sendToChat));
        properties.setProperty(KEY_ONLY_WHEN_UNMUTED, Boolean.toString(this.onlyWhenUnmuted));
        properties.setProperty(KEY_MODEL, this.model);
        properties.setProperty(KEY_LATENCY, this.latency);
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

    public boolean isComplete() {
        return !this.apiKey.isEmpty() && !this.voiceId.isEmpty();
    }
}
