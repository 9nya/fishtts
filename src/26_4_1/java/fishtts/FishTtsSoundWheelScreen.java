package fishtts;

import java.nio.file.Path;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class FishTtsSoundWheelScreen extends Screen {
    private final FishTtsSoundWheel wheel = new FishTtsSoundWheel();

    public FishTtsSoundWheelScreen(Screen parent) {
        super(Component.literal("Soundboard"));
    }

    @Override
    protected void init() {
        this.wheel.refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (FishTtsKeybind.isSoundboardKey(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (FishTtsKeybind.isSoundboardKey(event)) {
            this.playSelected();
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            this.wheel.updateSelection(event.x(), event.y(), this.width, this.height);
            if (this.wheel.selectedSound() != null) {
                this.playSelected();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && this.wheel.pageCount() > 1) {
            this.wheel.scroll(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void playSelected() {
        Path sound = this.wheel.selectedSound();
        this.openScreen(null);
        if (sound != null) {
            FishTtsSoundboard.play(sound);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        double mouseX = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
        double mouseY = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
        this.wheel.updateSelection(mouseX, mouseY, this.width, this.height);
        this.wheel.render(new FishTtsSoundWheel.Painter() {
            @Override
            public void fill(int x1, int y1, int x2, int y2, int color) {
                graphics.fill(x1, y1, x2, y2, color);
            }

            @Override
            public void centeredText(String text, int x, int y, int color) {
                graphics.centeredText(FishTtsSoundWheelScreen.this.font, Component.literal(text), x, y, color);
            }

            @Override
            public int textWidth(String text) {
                return FishTtsSoundWheelScreen.this.font.width(text);
            }
        }, this.width, this.height);
    }

    @Override
    public void onClose() {
        this.openScreen(null);
    }

    private void openScreen(Screen screen) {
        try {
            java.lang.reflect.Field guiField = this.minecraft.getClass().getDeclaredField("gui");
            guiField.setAccessible(true);
            Object gui = guiField.get(this.minecraft);
            gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, screen);
            return;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        try {
            this.minecraft.getClass().getMethod("setScreen", Screen.class).invoke(this.minecraft, screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
        }
    }
}
