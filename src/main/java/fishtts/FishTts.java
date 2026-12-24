package fishtts;

import com.mojang.brigadier.arguments.StringArgumentType;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

public class FishTts implements ClientModInitializer, VoicechatPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("fishtts");
    private static final List<String> MODELS = List.of("s3-pro-free", "s3-pro", "drama-3", "s2.1-pro", "s2-pro");
    private static final int PREBUFFER_FRAMES = 16; // 320 ms

    private static final Object FRAMES_LOCK = new Object();
    private static final Object LOCAL_LOCK = new Object();
    private static final ConcurrentLinkedQueue<short[]> FRAMES = new ConcurrentLinkedQueue<>();
    private static final AtomicLong PLAYBACK_GENERATION = new AtomicLong();
    private static volatile LocalPlayer activeLocalPlayer;
    private static volatile boolean chatTtsEnabled = false;
    private static volatile boolean onlyWhenUnmuted = true;

    @Override
    public void onInitializeClient() {
        try {
            FishTtsConfig.load();
        } catch (IOException e) {
            LOGGER.warn("Fish TTS could not prepare config: {}", e.getMessage());
        }
        FishTtsKeybind.register();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("fish")
                .then(literal("toggle").executes(ctx -> {
                    toggleChatTts(ctx.getSource());
                    return 1;
                }))
                .then(literal("model")
                    .executes(ctx -> {
                        showModel(ctx.getSource());
                        return 1;
                    })
                    .then(argument("name", StringArgumentType.word()).executes(ctx ->
                        setModel(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(literal("quality")
                    .executes(ctx -> {
                        showQuality(ctx.getSource());
                        return 1;
                    })
                    .then(argument("level", StringArgumentType.word()).executes(ctx ->
                        setQuality(ctx.getSource(), StringArgumentType.getString(ctx, "level")))))
                .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                    String text = StringArgumentType.getString(ctx, "message").trim();
                    FabricClientCommandSource source = ctx.getSource();
                    if (text.isEmpty()) {
                        source.sendError(Component.literal("Fish TTS: write a message after /fish"));
                        return 0;
                    }
                    speakAsync(text, source);
                    return 1;
                }))));

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (!chatTtsEnabled || message.isBlank()) {
                return true;
            }
            speakAsync(message.trim(), null);
            try {
                return FishTtsConfig.load().sendToChat();
            } catch (IOException e) {
                LOGGER.warn("Fish TTS could not read config: {}", e.getMessage());
                return true;
            }
        });
    }

    private static void toggleChatTts(FabricClientCommandSource source) {
        chatTtsEnabled = !chatTtsEnabled;
        source.sendFeedback(Component.literal("Toggled!").withStyle(ChatFormatting.GREEN));
    }

    private static FishTtsConfig loadConfig(FabricClientCommandSource source) {
        try {
            return FishTtsConfig.load();
        } catch (IOException e) {
            source.sendError(Component.literal("Fish TTS could not read config: " + e.getMessage()));
            return null;
        }
    }

    private static void showModel(FabricClientCommandSource source) {
        FishTtsConfig config = loadConfig(source);
        if (config == null) return;
        source.sendFeedback(Component.literal("Fish TTS model: " + config.model() + ". Change it with /fish model <name>. Models: " + String.join(", ", MODELS)));
    }

    private static int setModel(FabricClientCommandSource source, String input) {
        String name = input.trim().toLowerCase(Locale.ROOT);
        if (!MODELS.contains(name)) {
            source.sendError(Component.literal("Unknown model. Pick one of: " + String.join(", ", MODELS)));
            return 0;
        }
        FishTtsConfig config = loadConfig(source);
        if (config == null) return 0;
        try {
            new FishTtsConfig(config.apiKey(), config.voiceId(), config.hearSelf(), config.hearSounds(), config.sendToChat(), config.onlyWhenUnmuted(), name, config.latency(), config.volume()).save();
        } catch (IOException e) {
            source.sendError(Component.literal("Fish TTS could not save config: " + e.getMessage()));
            return 0;
        }
        String note = name.equals(FishTtsConfig.DEFAULT_MODEL) ? " (free)" : " (uses Fish Audio credit)";
        source.sendFeedback(Component.literal("Fish TTS model set to " + name + note).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static String qualityLabel(String latency) {
        return switch (latency) {
            case "low" -> "fast";
            case "normal" -> "best";
            default -> "balanced";
        };
    }

    private static void showQuality(FabricClientCommandSource source) {
        FishTtsConfig config = loadConfig(source);
        if (config == null) return;
        source.sendFeedback(Component.literal("Fish TTS quality: " + qualityLabel(config.latency()) + " (latency: " + config.latency() + "). Change it with /fish quality <fast|balanced|best>"));
    }

    private static int setQuality(FabricClientCommandSource source, String input) {
        String level = input.trim().toLowerCase(Locale.ROOT);
        String latency;
        switch (level) {
            case "fast", "low" -> latency = "low";
            case "balanced", "normal" -> latency = "balanced";
            case "best" -> latency = "normal";
            default -> {
                source.sendError(Component.literal("Unknown quality. Pick one of: fast, balanced, best"));
                return 0;
            }
        }
        FishTtsConfig config = loadConfig(source);
        if (config == null) return 0;
        try {
            new FishTtsConfig(config.apiKey(), config.voiceId(), config.hearSelf(), config.hearSounds(), config.sendToChat(), config.onlyWhenUnmuted(), config.model(), latency, config.volume()).save();
        } catch (IOException e) {
            source.sendError(Component.literal("Fish TTS could not save config: " + e.getMessage()));
            return 0;
        }
        source.sendFeedback(Component.literal("Fish TTS quality set to " + qualityLabel(latency) + " (latency: " + latency + ")").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static void speakAsync(String text, FabricClientCommandSource source) {
        Thread.ofVirtual().start(() -> {
            try {
                speak(text);
            } catch (Exception e) {
                if (source == null) {
                    LOGGER.warn("Fish TTS failed: {}", e.getMessage());
                } else {
                    source.getClient().execute(() ->
                        source.sendError(Component.literal("Fish TTS: " + e.getMessage())));
                }
            }
        });
    }

    private static synchronized void speak(String text) throws Exception {
        FishTtsConfig config = FishTtsConfig.load();
        if (!config.isComplete()) {
            throw new IOException("fill in the API key and Voice ID in config/fishtts/fishtts.properties or in Mod Menu");
        }
        onlyWhenUnmuted = config.onlyWhenUnmuted();
        long generation = PLAYBACK_GENERATION.incrementAndGet();
        StreamPlayback playback = new StreamPlayback(generation, config.volume(), config.hearSelf());
        try {
            FishAudio.stream(config.apiKey(), config.model(), config.voiceId(), text, config.latency(), playback::accept);
        } finally {
            playback.finish();
        }
    }

    static void playSound(short[] samples) {
        int volume = FishTtsConfig.DEFAULT_VOLUME;
        boolean hearSounds = false;
        try {
            FishTtsConfig config = FishTtsConfig.load();
            volume = config.volume();
            hearSounds = config.hearSounds();
            onlyWhenUnmuted = config.onlyWhenUnmuted();
        } catch (IOException e) {
            LOGGER.warn("Fish TTS could not read config: {}", e.getMessage());
        }
        short[] scaled = FishAudio.scale(samples, volume);
        synchronized (FRAMES_LOCK) {
            PLAYBACK_GENERATION.incrementAndGet();
            FRAMES.clear();
            enqueueFrames(scaled);
        }
        stopLocalPlayback();
        if (hearSounds) {
            playLocally(scaled);
        }
    }

    private static void enqueueFrames(short[] samples) {
        for (int offset = 0; offset < samples.length; offset += FishAudio.FRAME_SAMPLES) {
            int count = Math.min(FishAudio.FRAME_SAMPLES, samples.length - offset);
            short[] frame = new short[FishAudio.FRAME_SAMPLES];
            System.arraycopy(samples, offset, frame, 0, count);
            FRAMES.add(frame);
        }
    }

    private static void playLocally(short[] samples) {
        LocalPlayer player = openLocalPlayer();
        if (player == null) {
            return;
        }
        for (int offset = 0; offset < samples.length; offset += FishAudio.FRAME_SAMPLES) {
            int count = Math.min(FishAudio.FRAME_SAMPLES, samples.length - offset);
            short[] frame = new short[FishAudio.FRAME_SAMPLES];
            System.arraycopy(samples, offset, frame, 0, count);
            player.write(frame);
        }
        player.finish();
    }

    private static LocalPlayer openLocalPlayer() {
        stopLocalPlayback();
        try {
            LocalPlayer player = new LocalPlayer();
            synchronized (LOCAL_LOCK) {
                activeLocalPlayer = player;
            }
            return player;
        } catch (Exception e) {
            LOGGER.warn("Fish TTS: could not play audio locally: {}", e.getMessage());
            return null;
        }
    }

    private static void stopLocalPlayback() {
        LocalPlayer player;
        synchronized (LOCAL_LOCK) {
            player = activeLocalPlayer;
            activeLocalPlayer = null;
        }
        if (player != null) {
            player.close();
        }
    }

    private static void clearActiveLocal(LocalPlayer player) {
        synchronized (LOCAL_LOCK) {
            if (activeLocalPlayer == player) {
                activeLocalPlayer = null;
            }
        }
    }

    private static final class StreamPlayback {
        private final long generation;
        private final int volume;
        private final boolean hearSelf;
        private final List<short[]> pending = new ArrayList<>();
        private final short[] carry = new short[FishAudio.FRAME_SAMPLES];
        private int carryLength;
        private boolean started;
        private LocalPlayer local;

        private StreamPlayback(long generation, int volume, boolean hearSelf) {
            this.generation = generation;
            this.volume = volume;
            this.hearSelf = hearSelf;
        }

        boolean accept(short[] samples) throws InterruptedException {
            if (!isCurrent()) {
                cancel();
                return false;
            }
            short[] scaled = FishAudio.scale(samples, volume);
            int offset = 0;
            if (carryLength > 0) {
                int take = Math.min(FishAudio.FRAME_SAMPLES - carryLength, scaled.length);
                System.arraycopy(scaled, 0, carry, carryLength, take);
                carryLength += take;
                offset = take;
                if (carryLength == FishAudio.FRAME_SAMPLES) {
                    emit(carry.clone());
                    carryLength = 0;
                }
            }
            while (offset + FishAudio.FRAME_SAMPLES <= scaled.length) {
                short[] frame = new short[FishAudio.FRAME_SAMPLES];
                System.arraycopy(scaled, offset, frame, 0, FishAudio.FRAME_SAMPLES);
                emit(frame);
                offset += FishAudio.FRAME_SAMPLES;
            }
            if (offset < scaled.length) {
                System.arraycopy(scaled, offset, carry, carryLength, scaled.length - offset);
                carryLength += scaled.length - offset;
            }
            return isCurrent();
        }

        void finish() {
            if (isCurrent()) {
                if (carryLength > 0) {
                    short[] frame = new short[FishAudio.FRAME_SAMPLES];
                    System.arraycopy(carry, 0, frame, 0, carryLength);
                    carryLength = 0;
                    emit(frame);
                }
                if (!started && !pending.isEmpty()) {
                    start();
                }
            } else {
                pending.clear();
            }
            LocalPlayer player = local;
            local = null;
            if (player != null) {
                if (isCurrent()) {
                    player.finish();
                } else {
                    player.close();
                }
                try {
                    player.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                clearActiveLocal(player);
            }
        }

        private boolean isCurrent() {
            return generation == PLAYBACK_GENERATION.get();
        }

        private void emit(short[] frame) {
            if (!isCurrent()) {
                cancel();
                return;
            }
            if (!started) {
                pending.add(frame);
                if (pending.size() >= PREBUFFER_FRAMES) {
                    start();
                }
                return;
            }
            deliver(frame);
        }

        private void start() {
            started = true;
            if (hearSelf) {
                LocalPlayer player = openLocalPlayer();
                if (!isCurrent()) {
                    if (player != null) {
                        clearActiveLocal(player);
                        player.close();
                    }
                    pending.clear();
                    return;
                }
                local = player;
            }
            for (short[] frame : pending) {
                deliver(frame);
            }
            pending.clear();
        }

        private void deliver(short[] frame) {
            synchronized (FRAMES_LOCK) {
                if (!isCurrent()) {
                    return;
                }
                FRAMES.add(frame);
            }
            if (local != null) {
                local.write(frame);
            }
        }

        private void cancel() {
            pending.clear();
            carryLength = 0;
            LocalPlayer player = local;
            local = null;
            if (player != null) {
                clearActiveLocal(player);
                player.close();
            }
        }
    }

    private static final class LocalPlayer {
        private static final short[] END = new short[0];
        private final BlockingQueue<short[]> queue = new LinkedBlockingQueue<>();
        private final SourceDataLine line;
        private final Thread thread;
        private volatile boolean closed;

        private LocalPlayer() throws LineUnavailableException {
            AudioFormat format = new AudioFormat(FishAudio.SAMPLE_RATE, 16, 1, true, false);
            SourceDataLine opened = AudioSystem.getSourceDataLine(format);
            try {
                opened.open(format);
                opened.start();
            } catch (LineUnavailableException e) {
                opened.close();
                throw e;
            }
            this.line = opened;
            this.thread = Thread.ofVirtual().start(this::run);
        }

        void write(short[] frame) {
            if (!closed) {
                queue.offer(frame);
            }
        }

        void finish() {
            if (!closed) {
                queue.offer(END);
            }
        }

        void await() throws InterruptedException {
            thread.join();
        }

        void close() {
            if (closed) {
                return;
            }
            closed = true;
            queue.clear();
            queue.offer(END);
            try {
                line.stop();
                line.close();
            } catch (Exception ignored) {
            }
        }

        private void run() {
            byte[] buffer = new byte[FishAudio.FRAME_SAMPLES * 2];
            try {
                while (true) {
                    short[] frame = queue.take();
                    if (frame == END || closed) {
                        break;
                    }
                    int count = Math.min(frame.length, FishAudio.FRAME_SAMPLES);
                    for (int i = 0; i < count; i++) {
                        short sample = frame[i];
                        buffer[i * 2] = (byte) sample;
                        buffer[i * 2 + 1] = (byte) (sample >> 8);
                    }
                    line.write(buffer, 0, count * 2);
                }
                if (!closed) {
                    line.drain();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                if (!closed) {
                    LOGGER.warn("Fish TTS: could not play audio locally: {}", e.getMessage());
                }
            } finally {
                try {
                    line.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    @Override
    public String getPluginId() {
        return "fishtts";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MergeClientSoundEvent.class, event -> {
            short[] frame = FRAMES.poll();
            if (frame == null) return;
            boolean inGroup = event.getVoicechat().getGroup() != null;
            if (!inGroup && onlyWhenUnmuted && event.getVoicechat().isMuted()) return;
            event.mergeAudio(frame);
        });
    }
}
