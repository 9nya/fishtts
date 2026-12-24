package fishtts;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

final class FishTtsVolumeSlider extends AbstractSliderButton {
    private final IntConsumer onChange;

    FishTtsVolumeSlider(int x, int y, int width, int height, int volume, IntConsumer onChange) {
        super(x, y, width, height, Component.empty(), volume / 100.0);
        this.onChange = onChange;
        this.updateMessage();
    }

    int volume() {
        return (int) Math.round(this.value * 100.0);
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Component.literal("Volume: " + this.volume() + "%"));
    }

    @Override
    protected void applyValue() {
        this.onChange.accept(this.volume());
    }
}
