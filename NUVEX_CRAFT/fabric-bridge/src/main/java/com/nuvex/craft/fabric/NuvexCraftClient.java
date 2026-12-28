package com.nuvex.craft.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client-side bridge. Network I/O runs off the render/tick thread;
 * every Minecraft mutation is scheduled back onto the client thread.
 *
 * Configure with JVM properties:
 * -Dnuvex.endpoint=http://127.0.0.1:8765
 * -Dnuvex.token=<token shown by the Android companion app>
 */
public final class NuvexCraftClient implements ClientModInitializer {
    private static final String BASE = System.getProperty("nuvex.endpoint", "http://127.0.0.1:8765");
    private static final String TOKEN = System.getProperty("nuvex.token", "");
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(3)).build();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "NUVEX-Craft-Bridge"); t.setDaemon(true); return t;
    });
    private static final AtomicBoolean POLLING = new AtomicBoolean(false);
    private static int tickCounter = 0;
    private static int moveTicks = 0;
    private static String moveDirection = "";

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            applyMovement(client);
            if (++tickCounter % 5 == 0) pollCommand(client);
            if (tickCounter % 20 == 0) publishState(client);
        });
    }

    private static void pollCommand(MinecraftClient client) {
        if (TOKEN.isBlank() || !POLLING.compareAndSet(false, true)) return;
        IO.execute(() -> {
            try {
                JsonObject response = request("GET", "/bridge/poll", null);
                if (response.has("command") && response.get("command").isJsonObject()) {
                    JsonObject command = response.getAsJsonObject("command");
                    client.execute(() -> executeCommand(client, command));
                }
            } catch (Exception ignored) {
                // The companion app may be stopped; retry on the next poll.
            } finally { POLLING.set(false); }
        });
    }

    private static void publishState(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null || TOKEN.isBlank()) return;
        JsonObject state = new JsonObject();
        state.addProperty("connected", true);
        state.addProperty("player", p.getName().getString());
        state.addProperty("x", p.getX()); state.addProperty("y", p.getY()); state.addProperty("z", p.getZ());
        state.addProperty("yaw", p.getYaw()); state.addProperty("pitch", p.getPitch());
        state.addProperty("health", p.getHealth()); state.addProperty("food", p.getHungerManager().getFoodLevel());
        state.addProperty("dimension", client.world.getRegistryKey().getValue().toString());
        IO.execute(() -> { try { request("POST", "/bridge/state", state); } catch (Exception ignored) {} });
    }

    private static void executeCommand(MinecraftClient client, JsonObject c) {
        String name = c.has("name") ? c.get("name").getAsString() : "";
        JsonObject a = c.has("arguments") && c.get("arguments").isJsonObject()
            ? c.getAsJsonObject("arguments") : new JsonObject();
        ClientPlayerEntity p = client.player;
        if (p == null) return;

        switch (name) {
            case "move_player" -> {
                moveDirection = a.has("direction") ? a.get("direction").getAsString() : "forward";
                double seconds = a.has("seconds") ? a.get("seconds").getAsDouble() : 1.0;
                moveTicks = (int)Math.max(1, Math.min(100, seconds * 20));
            }
            case "look" -> {
                if (a.has("yaw")) p.setYaw(a.get("yaw").getAsFloat());
                if (a.has("pitch")) p.setPitch(Math.max(-90f, Math.min(90f, a.get("pitch").getAsFloat())));
            }
            case "capture_screen" -> captureAndUpload(client);
            case "break_block" -> {
                if (client.crosshairTarget instanceof BlockHitResult hit && client.interactionManager != null)
                    client.interactionManager.attackBlock(hit.getBlockPos(), hit.getSide());
            }
            case "place_block" -> {
                if (client.crosshairTarget instanceof BlockHitResult hit && client.interactionManager != null)
                    client.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
            }
            default -> { }
        }
    }


    /** Capture the current game framebuffer on the Minecraft client thread and upload a JPEG. */
    private static void captureAndUpload(MinecraftClient client) {
        try {
            var framebuffer = client.getFramebuffer();
            int width = framebuffer.textureWidth;
            int height = framebuffer.textureHeight;
            if (width <= 0 || height <= 0) return;

            framebuffer.beginRead();
            ByteBuffer pixels = ByteBuffer.allocateDirect(width * height * 4);
            int oldAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
            try {
                GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
                GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            } finally {
                GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, oldAlignment);
                framebuffer.endRead();
            }
            pixels.rewind();

            int scale = Math.max(1, (int)Math.ceil(Math.max(width / 960.0, height / 540.0)));
            int outWidth = Math.max(1, width / scale);
            int outHeight = Math.max(1, height / scale);
            BufferedImage raw = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int i = (y * width + x) * 4;
                    int red = pixels.get(i) & 0xff;
                    int green = pixels.get(i + 1) & 0xff;
                    int blue = pixels.get(i + 2) & 0xff;
                    raw.setRGB(x, height - 1 - y, (red << 16) | (green << 8) | blue);
                }
            }
            BufferedImage output = raw;
            if (outWidth != width || outHeight != height) {
                output = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_RGB);
                var graphics = output.createGraphics();
                graphics.drawImage(raw, 0, 0, outWidth, outHeight, null);
                graphics.dispose();
                raw.flush();
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(output, "jpg", bytes);
            output.flush();

            JsonObject payload = new JsonObject();
            payload.addProperty("mimeType", "image/jpeg");
            payload.addProperty("width", outWidth);
            payload.addProperty("height", outHeight);
            payload.addProperty("data", Base64.getEncoder().encodeToString(bytes.toByteArray()));
            IO.execute(() -> {
                try { request("POST", "/bridge/screenshot", payload); }
                catch (Exception ignored) { }
            });
        } catch (Exception ignored) {
            // A screenshot failure must not interrupt the Minecraft render/tick loop.
        }
    }

    private static void applyMovement(MinecraftClient client) {
        if (moveTicks <= 0) return;
        var options = client.options;
        options.forwardKey.setPressed("forward".equals(moveDirection));
        options.backKey.setPressed("back".equals(moveDirection));
        options.leftKey.setPressed("left".equals(moveDirection));
        options.rightKey.setPressed("right".equals(moveDirection));
        if (--moveTicks == 0) {
            options.forwardKey.setPressed(false); options.backKey.setPressed(false);
            options.leftKey.setPressed(false); options.rightKey.setPressed(false);
            moveDirection = "";
        }
    }

    private static JsonObject request(String method, String path, JsonObject body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
            .timeout(Duration.ofSeconds(4)).header("Authorization", "Bearer " + TOKEN);
        if ("POST".equals(method)) b.header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body == null ? "{}" : body.toString(), StandardCharsets.UTF_8));
        else b.GET();
        HttpResponse<String> response = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new IllegalStateException("Bridge HTTP " + response.statusCode());
        return JsonParser.parseString(response.body().isBlank() ? "{}" : response.body()).getAsJsonObject();
    }
}
