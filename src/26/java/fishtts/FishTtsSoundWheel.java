package fishtts;

import java.nio.file.Path;
import java.util.List;

final class FishTtsSoundWheel {
    private static final int SLOTS = 8;
    private static final int OUTER = 128;
    private static final int INNER = 56;
    private static final int HUB = 46;

    interface Painter {
        void fill(int x1, int y1, int x2, int y2, int color);

        void centeredText(String text, int x, int y, int color);

        int textWidth(String text);
    }

    private List<Path> sounds = List.of();
    private int page = 0;
    private int selected = -1;

    void refresh() {
        sounds = FishTtsSoundboard.listSounds();
        if (page >= pageCount()) {
            page = 0;
        }
        selected = -1;
    }

    int pageCount() {
        return Math.max(1, (sounds.size() + SLOTS - 1) / SLOTS);
    }

    void scroll(int direction) {
        if (pageCount() <= 1) {
            return;
        }
        page = (page + direction) % pageCount();
        if (page < 0) {
            page += pageCount();
        }
        selected = -1;
    }

    Path soundAt(int slot) {
        int index = page * SLOTS + slot;
        return index >= 0 && index < sounds.size() ? sounds.get(index) : null;
    }

    Path selectedSound() {
        return selected < 0 ? null : soundAt(selected);
    }

    void updateSelection(double mouseX, double mouseY, int width, int height) {
        selected = -1;
        if (sounds.isEmpty()) {
            return;
        }
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        double scale = Math.max(0.55, Math.min(1.0, Math.min(width / 560.0, height / 380.0)));
        double deadZone = HUB * scale;
        if (dx * dx + dy * dy < deadZone * deadZone) {
            return;
        }
        double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
        angle = ((angle % 360.0) + 360.0) % 360.0;
        int slot = (int) Math.floor((angle + 22.5) / 45.0) % SLOTS;
        if (soundAt(slot) != null) {
            selected = slot;
        }
    }

    void render(Painter painter, int width, int height) {
        int cx = width / 2;
        int cy = height / 2;
        double scale = Math.min(1.0, Math.min(width / 560.0, height / 380.0));
        scale = Math.max(0.55, scale);
        int outer = (int) Math.round(OUTER * scale);
        int inner = (int) Math.round(INNER * scale);
        int hub = (int) Math.round(HUB * scale);

        painter.fill(0, 0, width, height, 0x66000000);
        drawDisk(painter, cx, cy, outer + 16, 0x55000000);
        drawRing(painter, cx, cy, outer, inner);
        drawDisk(painter, cx, cy, hub + 5, 0xCC354253);
        drawDisk(painter, cx, cy, hub, 0xF20C1118);

        int labelRadius = inner + (int) Math.round((outer - inner) * 0.53);
        int labelWidth = (int) Math.round(outer * 0.54);
        for (int slot = 0; slot < SLOTS; slot++) {
            Path sound = soundAt(slot);
            if (sound == null) {
                continue;
            }
            double angle = Math.toRadians(slot * 45.0 - 90.0);
            int x = cx + (int) Math.round(Math.cos(angle) * labelRadius);
            int y = cy + (int) Math.round(Math.sin(angle) * labelRadius);
            String name = fit(painter, FishTtsSoundboard.displayName(sound), labelWidth);
            painter.centeredText(name, x, y - 4, slot == selected ? 0xFF14181F : 0xFFE8EEF7);
        }

        Path picked = selectedSound();
        String center = picked == null ? "Soundboard" : fit(painter, FishTtsSoundboard.displayName(picked), (int) Math.round(hub * 1.8));
        painter.centeredText(center, cx, cy - 4, picked == null ? 0xFFE8EEF7 : 0xFFFFD84A);

        int lineY = cy + outer + (int) Math.round(18 * scale);
        int lineStep = Math.max(10, (int) Math.round(12 * scale));
        if (sounds.isEmpty()) {
            painter.centeredText("No sounds yet", cx, lineY, 0xFFFFFFFF);
            painter.centeredText("Put .wav, .ogg or .mp3 files in config/fishtts/sounds", cx, lineY + lineStep, 0xFFB8C2D0);
        } else {
            painter.centeredText("Move the mouse to pick a sound. Release to play.", cx, lineY, 0xFFD6DEE9);
            if (pageCount() > 1) {
                painter.centeredText("Page " + (page + 1) + "/" + pageCount() + " - scroll to change", cx, lineY + lineStep, 0xFF9FB0C4);
            }
        }
    }

    private void drawRing(Painter painter, int cx, int cy, int outer, int inner) {
        int maxOuter = outer + 5;
        int grid = 2;
        for (int y = cy - maxOuter; y < cy + maxOuter; y += grid) {
            int runStart = Integer.MIN_VALUE;
            int runColor = 0;
            for (int x = cx - maxOuter; x < cx + maxOuter; x += grid) {
                double dx = x + 1.0 - cx;
                double dy = y + 1.0 - cy;
                double distance = Math.hypot(dx, dy);
                int color = 0;
                if (distance >= inner - 1 && distance <= maxOuter) {
                    double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
                    angle = ((angle % 360.0) + 360.0) % 360.0;
                    int slot = (int) Math.floor((angle + 22.5) / 45.0) % SLOTS;
                    double middle = slot * 45.0;
                    double difference = Math.abs(((angle - middle + 540.0) % 360.0) - 180.0);
                    double limit = slot == selected ? outer + 5 : outer;
                    if (difference <= 18.5 && distance <= limit) {
                        if (soundAt(slot) == null) {
                            color = 0x99151A22;
                        } else if (slot == selected) {
                            color = 0xF2FFD84A;
                        } else {
                            color = 0xD11D2836;
                        }
                    }
                }
                if (color != runColor) {
                    if (runColor != 0) {
                        painter.fill(runStart, y, x, y + grid, runColor);
                    }
                    runStart = color != 0 ? x : Integer.MIN_VALUE;
                    runColor = color;
                }
            }
            if (runColor != 0) {
                painter.fill(runStart, y, cx + maxOuter, y + grid, runColor);
            }
        }
    }

    private void drawDisk(Painter painter, int cx, int cy, int radius, int color) {
        for (int y = -radius; y < radius; y += 2) {
            int half = (int) Math.sqrt((double) radius * radius - (double) y * y);
            if (half > 0) {
                painter.fill(cx - half, cy + y, cx + half, cy + y + 2, color);
            }
        }
    }

    private static String fit(Painter painter, String text, int maxWidth) {
        if (painter.textWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && painter.textWidth(cut + "...") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }
}
