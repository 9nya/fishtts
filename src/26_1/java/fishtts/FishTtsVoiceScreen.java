package fishtts;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FishTtsVoiceScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static final int TITLE_COLOR = 0xFFFFFFFF;
    private static final int LABEL_COLOR = 0xFFA0A0A0;
    private static final int ERROR_COLOR = 0xFFFF5555;
    private static final int WIDTH = 310;
    private static final int ROWS = 4;

    private final Screen parent;
    private final String apiKey;
    private final Consumer<String> onPick;
    private EditBox searchField;
    private Button sourceButton;
    private final Button[] rowButtons = new Button[ROWS];
    private final Button[] previewButtons = new Button[ROWS];
    private List<FishVoiceLibrary.Voice> voices = List.of();
    private boolean mineOnly = false;
    private boolean loading = false;
    private boolean hasMore = false;
    private boolean statusIsError = false;
    private int page = 1;
    private int requestId = 0;
    private Component status = Component.empty();
    private Component previewStatus = Component.empty();
    private boolean previewIsError = false;

    public FishTtsVoiceScreen(Screen parent, String apiKey, Consumer<String> onPick) {
        super(Component.literal("Voice Library"));
        this.parent = parent;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - WIDTH / 2;
        int centerY = this.height / 2;

        this.searchField = new EditBox(this.font, left, centerY - 98, WIDTH - 104, 20, Component.literal("Search"));
        this.searchField.setMaxLength(80);
        this.searchField.setHint(Component.literal("Search voices"));
        this.addRenderableWidget(this.searchField);

        this.addRenderableWidget(Button.builder(Component.literal("Search"), button -> {
            this.page = 1;
            this.fetch();
        }).bounds(left + WIDTH - 100, centerY - 98, 100, 20).build());

        this.sourceButton = Button.builder(sourceLabel(), button -> {
            this.mineOnly = !this.mineOnly;
            this.page = 1;
            button.setMessage(sourceLabel());
            this.fetch();
        }).bounds(left, centerY - 74, WIDTH, 20).build();
        this.addRenderableWidget(this.sourceButton);

        for (int i = 0; i < ROWS; i++) {
            final int index = i;
            this.rowButtons[i] = Button.builder(Component.literal(""), button -> this.pick(index))
                .bounds(left, centerY - 30 + i * 22, WIDTH - 60, 20).build();
            this.addRenderableWidget(this.rowButtons[i]);
            this.previewButtons[i] = Button.builder(Component.literal("Play"), button -> this.preview(index))
                .bounds(left + WIDTH - 56, centerY - 30 + i * 22, 56, 20).build();
            this.addRenderableWidget(this.previewButtons[i]);
        }

        this.addRenderableWidget(Button.builder(Component.literal("Previous"), button -> {
            if (this.page > 1) {
                this.page--;
                this.fetch();
            }
        }).bounds(this.width / 2 - 155, this.height - 32, 100, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Back"), button -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 32, 100, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Next"), button -> {
            if (this.hasMore) {
                this.page++;
                this.fetch();
            }
        }).bounds(this.width / 2 + 55, this.height - 32, 100, 20).build());

        this.fetch();
    }

    private Component sourceLabel() {
        return Component.literal(this.mineOnly ? "My voices (click for public)" : "Public voices (click for mine)");
    }

    private void fetch() {
        if (this.mineOnly && this.apiKey.isEmpty()) {
            this.requestId++;
            this.loading = false;
            this.voices = List.of();
            this.hasMore = false;
            this.setStatus("Enter your API key in settings to see your voices", false);
            this.updateButtons();
            return;
        }
        final int id = ++this.requestId;
        final String query = this.searchField.getValue().trim();
        final boolean mine = this.mineOnly;
        final int pageNumber = this.page;
        this.loading = true;
        this.voices = List.of();
        this.hasMore = false;
        this.setStatus("Loading...", false);
        this.updateButtons();
        Thread.ofVirtual().start(() -> {
            FishVoiceLibrary.Result result = FishVoiceLibrary.search(this.apiKey, query, mine, pageNumber, ROWS);
            this.minecraft.execute(() -> {
                if (id != this.requestId) return;
                this.loading = false;
                this.apply(result);
            });
        });
    }

    private void setStatus(String text, boolean error) {
        this.status = Component.literal(text);
        this.statusIsError = error;
    }

    private void apply(FishVoiceLibrary.Result result) {
        if (result.error != null) {
            this.voices = List.of();
            this.hasMore = false;
            this.setStatus("Could not load voices: " + result.error, true);
            this.updateButtons();
            return;
        }
        this.voices = result.voices;
        this.hasMore = result.hasMore;
        if (this.voices.isEmpty()) {
            this.setStatus(this.page > 1 ? "No more voices on this page" : "No voices found", false);
        } else {
            this.setStatus("Page " + this.page + (this.hasMore ? " (more results)" : ""), false);
        }
        this.updateButtons();
    }

    private void updateButtons() {
        for (int i = 0; i < ROWS; i++) {
            boolean has = i < this.voices.size();
            this.rowButtons[i].setMessage(Component.literal(has && !this.loading ? label(this.voices.get(i)) : ""));
        }
        this.sourceButton.setMessage(sourceLabel());
    }

    private static String label(FishVoiceLibrary.Voice voice) {
        String text = voice.title();
        if (!voice.author().isEmpty()) text = text + " - " + voice.author();
        text = text.replace('\u00A7', ' ').replaceAll("\\s+", " ").trim();
        if (text.length() > 36) text = text.substring(0, 33) + "...";
        return text;
    }

    private void pick(int index) {
        if (this.loading || index < 0 || index >= this.voices.size()) return;
        FishTtsPreview.stop();
        this.onPick.accept(this.voices.get(index).id());
        this.onClose();
    }

    private void preview(int index) {
        if (this.loading || index < 0 || index >= this.voices.size()) return;
        this.previewStatus = Component.literal("Loading preview...");
        this.previewIsError = false;
        FishTtsPreview.play(this.voices.get(index).id(), (message, error) -> {
            this.previewStatus = message == null || message.isEmpty() ? Component.empty() : Component.literal(message);
            this.previewIsError = error != null && error;
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        graphics.centeredText(this.font, this.title, centerX, centerY - 114, TITLE_COLOR);
        if (!this.status.getString().isEmpty()) {
            graphics.centeredText(this.font, this.status, centerX, centerY - 46, this.statusIsError ? ERROR_COLOR : LABEL_COLOR);
        }
        if (!this.previewStatus.getString().isEmpty()) {
            graphics.centeredText(this.font, this.previewStatus, centerX, centerY + 66, this.previewIsError ? ERROR_COLOR : LABEL_COLOR);
        }
    }

    @Override
    public void onClose() {
        FishTtsPreview.stop();
        // 26.2 moved setScreen to Minecraft.gui. Older 26.x versions keep it on Minecraft.
        try {
            Field guiField = this.minecraft.getClass().getDeclaredField("gui");
            guiField.setAccessible(true);
            Object gui = guiField.get(this.minecraft);
            gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, this.parent);
            return;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        try {
            this.minecraft.getClass().getMethod("setScreen", Screen.class).invoke(this.minecraft, this.parent);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Fish TTS: could not return to the previous screen: {}", e.getMessage());
        }
    }
}
