package fishtts;

import java.io.IOException;
import java.lang.reflect.Field;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FishTtsConfigScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static final String API_KEY_URL = "https://fish.audio/app/developers/get-started/";
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int LABEL_COLOR = 0xFFA0A0A0;
    private static final int ERROR_COLOR = 0xFFFF5555;
    private static final int FIELD_WIDTH = 200;
    private static final int VOICE_WIDTH = 144;
    private static final int LIBRARY_WIDTH = 52;
    private static final int GET_KEY_WIDTH = 52;

    private final Screen parent;
    private EditBox apiKeyField;
    private EditBox voiceIdField;
    private boolean hearSelf;
    private boolean hearSounds;
    private boolean sendToChat;
    private boolean onlyWhenUnmuted;
    private String model = FishTtsConfig.DEFAULT_MODEL;
    private String latency = FishTtsConfig.DEFAULT_LATENCY;
    private int volume = FishTtsConfig.DEFAULT_VOLUME;
    private String apiKeyValue = "";
    private String voiceIdValue = "";
    private boolean stateLoaded = false;
    private Component status = Component.empty();
    private boolean statusIsError = true;

    public FishTtsConfigScreen(Screen parent) {
        super(Component.literal("Fish TTS Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        FishTtsConfig config = loadConfig();
        if (!this.stateLoaded) {
            this.apiKeyValue = config.apiKey();
            this.voiceIdValue = config.voiceId();
            this.hearSelf = config.hearSelf();
            this.hearSounds = config.hearSounds();
            this.sendToChat = config.sendToChat();
            this.onlyWhenUnmuted = config.onlyWhenUnmuted();
            this.model = config.model();
            this.latency = config.latency();
            this.volume = config.volume();
            this.stateLoaded = true;
        }
        int fieldX = this.width / 2 - FIELD_WIDTH / 2;
        int centerY = this.height / 2;
        int fieldY = centerY - 84;
        int voiceY = fieldY + 30;

        this.apiKeyField = new EditBox(this.font, fieldX, fieldY, VOICE_WIDTH, 20, Component.literal("API key"));
        this.apiKeyField.setMaxLength(512);
        this.apiKeyField.setValue(this.apiKeyValue);
        this.apiKeyField.setHint(Component.literal("sk-fish-..."));
        this.addRenderableWidget(this.apiKeyField);

        this.addRenderableWidget(Button.builder(Component.literal("Get key"), button -> this.openApiKeyPage())
            .bounds(fieldX + FIELD_WIDTH - GET_KEY_WIDTH, fieldY, GET_KEY_WIDTH, 20).build());

        this.voiceIdField = new EditBox(this.font, fieldX, voiceY, VOICE_WIDTH, 20, Component.literal("Voice ID"));
        this.voiceIdField.setMaxLength(128);
        this.voiceIdField.setValue(this.voiceIdValue);
        this.voiceIdField.setHint(Component.literal("Voice model id"));
        this.addRenderableWidget(this.voiceIdField);

        this.addRenderableWidget(Button.builder(Component.literal("Voices"), button -> this.openVoiceLibrary())
            .bounds(fieldX + FIELD_WIDTH - LIBRARY_WIDTH, voiceY, LIBRARY_WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(hearSelfLabel(), button -> {
            this.hearSelf = !this.hearSelf;
            button.setMessage(hearSelfLabel());
        }).bounds(fieldX, fieldY + 58, FIELD_WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(hearSoundsLabel(), button -> {
            this.hearSounds = !this.hearSounds;
            button.setMessage(hearSoundsLabel());
        }).bounds(fieldX, fieldY + 80, FIELD_WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(sendToChatLabel(), button -> {
            this.sendToChat = !this.sendToChat;
            button.setMessage(sendToChatLabel());
        }).bounds(fieldX, fieldY + 102, FIELD_WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(onlyWhenUnmutedLabel(), button -> {
            this.onlyWhenUnmuted = !this.onlyWhenUnmuted;
            button.setMessage(onlyWhenUnmutedLabel());
        }).bounds(fieldX, fieldY + 124, FIELD_WIDTH, 20).build());

        this.addRenderableWidget(new FishTtsVolumeSlider(fieldX, fieldY + 146, FIELD_WIDTH, 20, this.volume, value -> this.volume = value));

        this.addRenderableWidget(Button.builder(Component.literal("Save"), button -> this.save())
            .bounds(this.width / 2 - 102, this.height - 38, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> this.onClose())
            .bounds(this.width / 2 + 2, this.height - 38, 100, 20).build());
    }

    private void openVoiceLibrary() {
        this.apiKeyValue = this.apiKeyField.getValue().trim();
        this.voiceIdValue = this.voiceIdField.getValue().trim();
        this.openScreen(new FishTtsVoiceScreen(this, this.apiKeyValue, id -> this.voiceIdValue = id));
    }

    private void openApiKeyPage() {
        if (FishTtsLink.open(API_KEY_URL)) {
            this.setStatus("Fish Audio opened in your browser (create a key, then paste it here)", false);
        } else {
            this.setStatus("Could not open your browser. Go to fish.audio/app/developers/get-started/", true);
        }
    }

    private void setStatus(String text, boolean error) {
        this.status = Component.literal(text);
        this.statusIsError = error;
    }

    @Override
    protected void setInitialFocus() {
        this.setInitialFocus(this.apiKeyField);
    }

    private Component hearSelfLabel() {
        return Component.literal("Hear yourself: " + (this.hearSelf ? "On" : "Off"));
    }

    private Component hearSoundsLabel() {
        return Component.literal("Hear sounds yourself: " + (this.hearSounds ? "On" : "Off"));
    }

    private Component sendToChatLabel() {
        return Component.literal("Chat mode sends to chat: " + (this.sendToChat ? "On" : "Off"));
    }

    private Component onlyWhenUnmutedLabel() {
        return Component.literal("Only speak when not muted: " + (this.onlyWhenUnmuted ? "On" : "Off"));
    }

    private FishTtsConfig loadConfig() {
        try {
            return FishTtsConfig.load();
        } catch (IOException e) {
            this.setStatus("Could not read config: " + e.getMessage(), true);
            return new FishTtsConfig("", "", false, false, false, true, FishTtsConfig.DEFAULT_MODEL, FishTtsConfig.DEFAULT_LATENCY, FishTtsConfig.DEFAULT_VOLUME);
        }
    }

    private void save() {
        String key = this.apiKeyField.getValue().trim();
        String voice = this.voiceIdField.getValue().trim();
        if (key.isEmpty() != voice.isEmpty()) {
            this.setStatus("Enter both an API key and a Voice ID, or leave both empty", true);
            return;
        }
        try {
            new FishTtsConfig(key, voice, this.hearSelf, this.hearSounds, this.sendToChat, this.onlyWhenUnmuted, this.model, this.latency, this.volume).save();
        } catch (IOException e) {
            this.setStatus("Could not save: " + e.getMessage(), true);
            return;
        }
        this.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        graphics.centeredText(this.font, this.title, centerX, centerY - 112, TITLE_COLOR);
        graphics.text(this.font, Component.literal("API key"), this.apiKeyField.getX(), this.apiKeyField.getY() - 12, LABEL_COLOR);
        graphics.text(this.font, Component.literal("Voice ID"), this.voiceIdField.getX(), this.voiceIdField.getY() - 12, LABEL_COLOR);
        if (!this.status.getString().isEmpty()) {
            graphics.centeredText(this.font, this.status, centerX, centerY - 100, this.statusIsError ? ERROR_COLOR : LABEL_COLOR);
        }
        graphics.centeredText(this.font, Component.literal("by scep"), centerX, this.height - 14, LABEL_COLOR);
    }

    @Override
    public void onClose() {
        this.openScreen(this.parent);
    }

    private void openScreen(Screen screen) {
        try {
            Field guiField = this.minecraft.getClass().getDeclaredField("gui");
            guiField.setAccessible(true);
            Object gui = guiField.get(this.minecraft);
            gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, screen);
            return;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        try {
            this.minecraft.getClass().getMethod("setScreen", Screen.class).invoke(this.minecraft, screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Fish TTS: could not open the screen: {}", e.getMessage());
        }
    }
}
