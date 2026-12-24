package fishtts;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishTtsKeybind {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static final int VOLUME_STEP = 10;
    private static KeyMapping openMenu;
    private static KeyMapping volumeUp;
    private static KeyMapping volumeDown;
    private static KeyMapping soundboard;

    private FishTtsKeybind() {
    }

    public static void register() {
        try {
            openMenu = createKeyMapping("key.fishtts.open_menu", "KEY_H", 72);
            registerKeyMapping(openMenu);
        } catch (Throwable e) {
            LOGGER.warn("Fish TTS: could not register the menu key bind: {}", e.toString());
            openMenu = null;
        }
        try {
            volumeUp = createKeyMapping("key.fishtts.volume_up", "KEY_EQUALS", 61);
            registerKeyMapping(volumeUp);
        } catch (Throwable e) {
            LOGGER.warn("Fish TTS: could not register the volume up key bind: {}", e.toString());
            volumeUp = null;
        }
        try {
            volumeDown = createKeyMapping("key.fishtts.volume_down", "KEY_MINUS", 45);
            registerKeyMapping(volumeDown);
        } catch (Throwable e) {
            LOGGER.warn("Fish TTS: could not register the volume down key bind: {}", e.toString());
            volumeDown = null;
        }
        try {
            soundboard = createKeyMapping("key.fishtts.soundboard", "KEY_B", 66);
            registerKeyMapping(soundboard);
        } catch (Throwable e) {
            LOGGER.warn("Fish TTS: could not register the soundboard key bind: {}", e.toString());
            soundboard = null;
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KeyMapping menu = openMenu;
            if (menu != null) {
                while (menu.consumeClick()) {
                    openScreen(new FishTtsConfigScreen(null));
                }
            }
            KeyMapping up = volumeUp;
            if (up != null) {
                while (up.consumeClick()) {
                    adjustVolume(client, VOLUME_STEP);
                }
            }
            KeyMapping down = volumeDown;
            if (down != null) {
                while (down.consumeClick()) {
                    adjustVolume(client, -VOLUME_STEP);
                }
            }
            KeyMapping board = soundboard;
            if (board != null) {
                while (board.consumeClick()) {
                    openScreen(new FishTtsSoundWheelScreen(null));
                }
            }
        });
    }

    public static boolean isSoundboardKey(KeyEvent event) {
        KeyMapping key = soundboard;
        return key != null && key.matches(event);
    }

    private static void adjustVolume(Minecraft client, int delta) {
        try {
            FishTtsConfig config = FishTtsConfig.load();
            int volume = Math.max(0, Math.min(100, config.volume() + delta));
            if (volume != config.volume()) {
                new FishTtsConfig(config.apiKey(), config.voiceId(), config.hearSelf(), config.hearSounds(), config.sendToChat(), config.onlyWhenUnmuted(), config.model(), config.latency(), volume).save();
            }
            showOverlay("Fish TTS volume: " + volume + "%");
        } catch (IOException e) {
            LOGGER.warn("Fish TTS could not save the volume: {}", e.getMessage());
        }
    }

    public static void showOverlay(String text) {
        Minecraft client = Minecraft.getInstance();
        Object player = client.player;
        if (player == null) return;
        Component message = Component.literal(text);
        try {
            player.getClass().getMethod("sendOverlayMessage", Component.class).invoke(player, message);
            return;
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            player.getClass().getMethod("displayClientMessage", Component.class, boolean.class).invoke(player, message, true);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static KeyMapping createKeyMapping(String translationKey, String constantName, int fallbackKeyCode) throws Exception {
        Class<?> inputConstants = Class.forName("com.mojang.blaze3d.platform.InputConstants");
        Class<?> typeClass = Class.forName("com.mojang.blaze3d.platform.InputConstants$Type");
        Object type = null;
        for (String name : new String[]{"KEYSYM", "KEYBOARD"}) {
            try {
                type = typeClass.getField(name).get(null);
                break;
            } catch (NoSuchFieldException ignored) {
            }
        }
        if (type == null) throw new IllegalStateException("no keyboard input type");
        int keyCode = fallbackKeyCode;
        try {
            keyCode = inputConstants.getField(constantName).getInt(null);
        } catch (NoSuchFieldException ignored) {
        }
        Object category;
        try {
            Class<?> categoryClass = Class.forName("net.minecraft.client.KeyMapping$Category");
            category = categoryClass.getField("MISC").get(null);
        } catch (ReflectiveOperationException e) {
            category = "key.categories.misc";
        }
        for (Constructor<?> ctor : KeyMapping.class.getConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 4 && params[0] == String.class && params[1] == typeClass && params[2] == int.class && params[3].isInstance(category)) {
                return (KeyMapping) ctor.newInstance(translationKey, type, keyCode, category);
            }
        }
        throw new IllegalStateException("no key mapping constructor");
    }

    private static void registerKeyMapping(KeyMapping mapping) throws Exception {
        try {
            Method method = Class.forName("net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper")
                .getMethod("registerKeyMapping", KeyMapping.class);
            method.invoke(null, mapping);
        } catch (ClassNotFoundException e) {
            Method method = Class.forName("net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper")
                .getMethod("registerKeyBinding", KeyMapping.class);
            method.invoke(null, mapping);
        }
    }

    private static void openScreen(Screen screen) {
        Minecraft client = Minecraft.getInstance();
        try {
            Field guiField = client.getClass().getDeclaredField("gui");
            guiField.setAccessible(true);
            Object gui = guiField.get(client);
            gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, screen);
            return;
        } catch (ReflectiveOperationException | RuntimeException e) {
        }
        try {
            client.getClass().getMethod("setScreen", Screen.class).invoke(client, screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Fish TTS: could not open the screen: {}", e.getMessage());
        }
    }
}
