package fishtts;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FishTtsKeybind {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static KeyMapping openMenu;

    private FishTtsKeybind() {
    }

    public static void register() {
        try {
            openMenu = createKeyMapping();
            registerKeyMapping(openMenu);
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                KeyMapping key = openMenu;
                if (key == null) return;
                while (key.consumeClick()) {
                    openConfigScreen();
                }
            });
        } catch (Throwable e) {
            LOGGER.warn("Fish TTS: could not register the key bind: {}", e.toString());
        }
    }

    // Key mapping constructors differ between Minecraft versions, so build it with reflection.
    private static KeyMapping createKeyMapping() throws Exception {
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
        int keyCode = inputConstants.getField("KEY_H").getInt(null);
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
                return (KeyMapping) ctor.newInstance("key.fishtts.open_menu", type, keyCode, category);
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

    private static void openConfigScreen() {
        Minecraft client = Minecraft.getInstance();
        Screen screen = new FishTtsConfigScreen(null);
        // 26.2 moved setScreen from Minecraft to Gui; older versions have it on Minecraft.
        try {
            Field guiField = client.getClass().getDeclaredField("gui");
            guiField.setAccessible(true);
            Object gui = guiField.get(client);
            gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, screen);
            return;
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Try the old place below.
        }
        try {
            client.getClass().getMethod("setScreen", Screen.class).invoke(client, screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Fish TTS: could not open the settings screen: {}", e.getMessage());
        }
    }
}
