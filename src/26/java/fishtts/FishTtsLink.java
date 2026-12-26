package fishtts;

import java.lang.reflect.Method;
import java.net.URI;

final class FishTtsLink {
    private FishTtsLink() {
    }

    static boolean open(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (openWithBlaze3D(uri)) {
            return true;
        }
        if (openWithUtil("net.minecraft.util.Util", uri)) {
            return true;
        }
        if (openWithUtil("net.minecraft.Util", uri)) {
            return true;
        }
        return openWithDesktop(uri);
    }

    private static boolean openWithBlaze3D(URI uri) {
        try {
            Class<?> blaze3D = Class.forName("com.mojang.blaze3d.Blaze3D");
            Method method = blaze3D.getMethod("openUri", URI.class);
            method.invoke(null, uri);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static boolean openWithUtil(String className, URI uri) {
        try {
            Class<?> util = Class.forName(className);
            Object platform = util.getMethod("getPlatform").invoke(null);
            if (platform == null) {
                return false;
            }
            platform.getClass().getMethod("openUri", URI.class).invoke(platform, uri);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static boolean openWithDesktop(URI uri) {
        try {
            if (!java.awt.Desktop.isDesktopSupported()) {
                return false;
            }
            java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
            if (!desktop.isSupported(java.awt.Desktop.Action.BROWSE)) {
                return false;
            }
            desktop.browse(uri);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
