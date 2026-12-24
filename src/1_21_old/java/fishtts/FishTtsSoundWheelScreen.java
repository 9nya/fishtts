package fishtts;

import java.nio.file.Path;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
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
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (FishTtsKeybind.isSoundboardKey(keyCode, scanCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (FishTtsKeybind.isSoundboardKey(keyCode, scanCode)) {
            this.playSelected();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.wheel.updateSelection(mouseX, mouseY, this.width, this.height);
            if (this.wheel.selectedSound() != null) {
                this.playSelected();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
        this.minecraft.setScreen(null);
        if (sound != null) {
            FishTtsSoundboard.play(sound);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.wheel.updateSelection(mouseX, mouseY, this.width, this.height);
        this.wheel.render(new FishTtsSoundWheel.Painter() {
            @Override
            public void fill(int x1, int y1, int x2, int y2, int color) {
                graphics.fill(x1, y1, x2, y2, color);
            }

            @Override
            public void centeredText(String text, int x, int y, int color) {
                graphics.drawCenteredString(FishTtsSoundWheelScreen.this.font, Component.literal(text), x, y, color);
            }

            @Override
            public int textWidth(String text) {
                return FishTtsSoundWheelScreen.this.font.width(text);
            }
        }, this.width, this.height);
    }
}
