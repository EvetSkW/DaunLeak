/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  net.minecraft.client.MinecraftClient
 *  net.minecraft.client.gui.DrawContext
 *  net.minecraft.client.gui.screen.GameMenuScreen
 *  net.minecraft.client.gui.screen.Screen
 *  net.minecraft.client.renderer.OverlayTexture
 *  net.minecraft.client.renderer.VertexConsumer
 *  net.minecraft.client.renderer.VertexConsumerProvider
 *  net.minecraft.client.renderer.WorldRenderer
 *  net.minecraft.client.util.math.MatrixStack
 *  net.minecraft.text.Text
 *  net.minecraft.util.Identifier
 *  net.minecraft.util.hit.BlockHitResult
 *  net.minecraft.util.hit.HitResult
 *  net.minecraft.util.hit.HitResult$Type
 *  net.minecraft.util.BlockPos
 *  net.minecraft.util.Direction
 *  net.minecraft.util.Vec3d
 *  net.minecraft.world.BlockRenderView
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 */
package dev.pulse.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pulse.cosmetics.CosmeticCatalog;
import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticDisplaySettings;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.GraffitiRenderBridge;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import dev.pulse.cosmetics.SharedWorldKey;
import dev.pulse.cosmetics.VersionCompat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import daunleak.base.utils.render.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class GraffitiManager {
    private static final double RENDER_DISTANCE_SQUARED = 9216.0;
    private static final int MAX_RENDERED_PER_FRAME = 256;
    private static final Map<String, PlacedGraffiti> ONLINE = new LinkedHashMap<String, PlacedGraffiti>();
    private static int activeId = -1;
    private static boolean removalMode;
    private static String lastInteraction;
    private static long lastInteractionNanos;

    public static void beginPlacement(int id) {
        if (CosmeticCatalog.byId(id) == null || CosmeticCatalog.byId(id).category() != CosmeticCategory.GRAFFITI) {
            return;
        }
        activeId = id;
        removalMode = false;
    }

    public static void beginRemoval() {
        activeId = -1;
        removalMode = true;
    }

    public static boolean isActive() {
        return activeId >= 0 || removalMode;
    }

    public static void cancelMode() {
        activeId = -1;
        removalMode = false;
    }

    public static boolean handleUse(Minecraft client) {
        BlockHitResult hit;
        if (!GraffitiManager.isActive() || client.level == null) {
            return false;
        }
        HitResult hitResult = client.hitResult;
        if (!(hitResult instanceof BlockHitResult) || (hit = (BlockHitResult)hitResult).getType() != HitResult.Type.BLOCK) {
            return true;
        }
        String dimension = client.level.dimension().identifier().toString();
        String serverKey = SharedWorldKey.get(client);
        if (serverKey == null) {
            return true;
        }
        String surfaceKey = GraffitiManager.key(serverKey, dimension, hit.getBlockPos(), hit.getDirection());
        String interaction = surfaceKey + "|" + String.valueOf(removalMode ? "remove" : Integer.valueOf(activeId));
        long now = System.nanoTime();
        if (interaction.equals(lastInteraction) && now - lastInteractionNanos < 300000000L) {
            return true;
        }
        lastInteraction = interaction;
        lastInteractionNanos = now;
        PlacedGraffiti existing = GraffitiManager.find(serverKey, dimension, hit.getBlockPos(), hit.getDirection());
        if (removalMode) {
            if (existing != null) {
                if (!GraffitiManager.isLocalOwner(client, existing)) {
                    GraffitiManager.notify(client, "\u00a7c\u042d\u0442\u043e \u0447\u0443\u0436\u043e\u0435 \u0433\u0440\u0430\u0444\u0444\u0438\u0442\u0438 \u2014 \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u043d\u0435\u043b\u044c\u0437\u044f");
                    return true;
                }
                ONLINE.remove(GraffitiManager.key(serverKey, dimension, hit.getBlockPos(), hit.getDirection()));
                PulseOnlineCosmetics.getInstance().publishGraffiti("delete", serverKey, dimension, hit.getBlockPos(), hit.getDirection(), -1);
            }
        } else if (existing == null) {
            PlacedGraffiti placed = new PlacedGraffiti(serverKey, dimension, hit.getBlockPos(), hit.getDirection(), activeId, client.player == null ? null : client.player.getUUID().toString());
            ONLINE.put(GraffitiManager.key(serverKey, dimension, hit.getBlockPos(), hit.getDirection()), placed);
            PulseOnlineCosmetics.getInstance().publishGraffiti("upsert", serverKey, dimension, hit.getBlockPos(), hit.getDirection(), activeId);
        } else {
            GraffitiManager.notify(client, "\u00a7c\u041d\u0430 \u044d\u0442\u043e\u0439 \u043f\u043e\u0432\u0435\u0440\u0445\u043d\u043e\u0441\u0442\u0438 \u0443\u0436\u0435 \u0435\u0441\u0442\u044c \u0433\u0440\u0430\u0444\u0444\u0438\u0442\u0438");
        }
        return true;
    }

    public static void register() {
        GraffitiRenderBridge.register();
    }

    public static void renderHud(GuiGraphicsExtractor drawContext) {
        CosmeticEntry selected;
        if (!GraffitiManager.isActive()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() != null) {
            return;
        }
        CosmeticEntry cosmeticEntry = selected = activeId < 0 ? null : CosmeticCatalog.byId(activeId);
        String message = removalMode ? "\u00a7c\u041e\u0447\u0438\u0441\u0442\u0438\u0442\u0435\u043b\u044c \u0433\u0440\u0430\u0444\u0444\u0438\u0442\u0438: \u041f\u041a\u041c \u2014 \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u0433\u0440\u0430\u0444\u0444\u0438\u0442\u0438" : "\u00a7e" + (selected == null ? "\u0413\u0440\u0430\u0444\u0444\u0438\u0442\u0438" : selected.name()) + ": \u041f\u041a\u041c \u2014 \u043f\u043e\u0441\u0442\u0430\u0432\u0438\u0442\u044c \u043d\u0430 \u0431\u043b\u043e\u043a";
        int x = (client.getWindow().getGuiScaledWidth() - client.font.width(message)) / 2;
        int y = client.getWindow().getGuiScaledHeight() - 45;
        drawContext.text(client.font, message, x, y, 0xFFFFFF);
    }

    public static void renderWorld(PoseStack matrices, MultiBufferSource providers) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            return;
        }
        net.minecraft.world.phys.Vec3 cameraPos = VersionCompat.cameraPos(client);
        Vec3 camera = new Vec3(cameraPos.x, cameraPos.y, cameraPos.z);
        String dimension = PulseOnlineCosmetics.getInstance().renderDimension();
        String serverKey = PulseOnlineCosmetics.getInstance().renderServerKey();
        if (serverKey == null || dimension == null) {
            return;
        }
        int rendered = 0;
        for (PlacedGraffiti placed : ONLINE.values()) {
            CosmeticEntry entry;
            double dz;
            double dy;
            double dx;
            if (!Objects.equals(placed.serverKey, serverKey) || !placed.dimension.equals(dimension) || (dx = (double)placed.pos.getX() + 0.5 - client.player.getX()) * dx + (dy = (double)placed.pos.getY() + 0.5 - client.player.getY()) * dy + (dz = (double)placed.pos.getZ() + 0.5 - client.player.getZ()) * dz > 9216.0 || !CosmeticDisplaySettings.showOther(CosmeticCategory.GRAFFITI) && !GraffitiManager.isLocalOwner(client, placed) || (entry = CosmeticCatalog.byId(placed.id)) == null) continue;
            GraffitiManager.render(entry, placed.pos, placed.face, matrices, providers, camera, 255, VersionCompat.lightAt(client, placed.pos.relative(placed.face)));
            if (++rendered < 256) continue;
            break;
        }
        if (GraffitiManager.isActive() && client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            CosmeticEntry entry = activeId < 0 ? null : CosmeticCatalog.byId(activeId);
            if (entry != null) {
                GraffitiManager.render(entry, hit.getBlockPos(), hit.getDirection(), matrices, providers, camera, 128, VersionCompat.lightAt(client, hit.getBlockPos().relative(hit.getDirection())));
            }
        }
    }

    public static void handleEscape(Minecraft client) {
        if (GraffitiManager.isActive() && client.gui.screen() instanceof PauseScreen) {
            GraffitiManager.cancelMode();
        }
    }

    private static void render(CosmeticEntry entry, BlockPos pos, Direction face, PoseStack matrices, MultiBufferSource providers, Vec3 camera, int alpha, int light) {
        Identifier texture = entry.textureId();
        if (texture == null) {
            return;
        }
        float aspect = entry.textureWidth() > 0 && entry.textureHeight() > 0 ? (float)entry.textureWidth() / (float)entry.textureHeight() : 1.0f;
        float width = aspect >= 1.0f ? 0.9f : 0.9f * aspect;
        float height = aspect >= 1.0f ? 0.9f / aspect : 0.9f;
        float cx = (float)pos.getX() + 0.5f;
        float cy = (float)pos.getY() + 0.5f;
        float cz = (float)pos.getZ() + 0.5f;
        float offset = 0.01f;
        float[] u = new float[3];
        float[] v = new float[]{0.0f, 1.0f, 0.0f};
        switch (face) {
            case NORTH: {
                cz -= 0.5f + offset;
                u[0] = 1.0f;
                break;
            }
            case SOUTH: {
                cz += 0.5f + offset;
                u[0] = -1.0f;
                break;
            }
            case EAST: {
                cx += 0.5f + offset;
                u[2] = -1.0f;
                break;
            }
            case WEST: {
                cx -= 0.5f + offset;
                u[2] = 1.0f;
                break;
            }
            case UP: {
                cy += 0.5f + offset;
                u[0] = 1.0f;
                v = new float[]{0.0f, 0.0f, -1.0f};
                break;
            }
            case DOWN: {
                cy -= 0.5f + offset;
                u[0] = 1.0f;
                v = new float[]{0.0f, 0.0f, 1.0f};
            }
        }
        float hu = width / 2.0f;
        float hv = height / 2.0f;
        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4f matrix = matrices.last().pose();
        VertexConsumer vc = providers.getBuffer(VersionCompat.entityTranslucent(texture));
        GraffitiManager.vertex(vc, matrix, cx - u[0] * hu - v[0] * hv, cy - u[1] * hu - v[1] * hv, cz - u[2] * hu - v[2] * hv, 0.0f, 1.0f, alpha, light);
        GraffitiManager.vertex(vc, matrix, cx + u[0] * hu - v[0] * hv, cy + u[1] * hu - v[1] * hv, cz + u[2] * hu - v[2] * hv, 1.0f, 1.0f, alpha, light);
        GraffitiManager.vertex(vc, matrix, cx + u[0] * hu + v[0] * hv, cy + u[1] * hu + v[1] * hv, cz + u[2] * hu + v[2] * hv, 1.0f, 0.0f, alpha, light);
        GraffitiManager.vertex(vc, matrix, cx - u[0] * hu + v[0] * hv, cy - u[1] * hu + v[1] * hv, cz - u[2] * hu + v[2] * hv, 0.0f, 0.0f, alpha, light);
        matrices.popPose();
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int alpha, int light) {
        vc.addVertex((Matrix4fc)m, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
    }

    public static void replaceOnline(String serverKey, String dimension, JsonArray array) {
        ONLINE.entrySet().removeIf(entry -> {
            PlacedGraffiti value = (PlacedGraffiti)entry.getValue();
            return Objects.equals(value.serverKey, serverKey) && value.dimension.equals(dimension);
        });
        if (array != null) {
            for (JsonElement element : array) {
                try {
                    JsonObject o = element.getAsJsonObject();
                    int id = o.get("graffitiId").getAsInt();
                    CosmeticEntry cosmetic = CosmeticCatalog.byId(id);
                    Direction face = GraffitiManager.parseDirection(o.get("face").getAsString());
                    if (cosmetic == null || cosmetic.category() != CosmeticCategory.GRAFFITI || face == null) continue;
                    BlockPos pos = new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
                    PlacedGraffiti placed = new PlacedGraffiti(serverKey, dimension, pos, face, id, GraffitiManager.optionalPlayerUuid(o));
                    ONLINE.put(GraffitiManager.key(serverKey, dimension, pos, face), placed);
                }
                catch (Throwable throwable) {}
            }
        }
    }

    public static void acceptOnlineEvent(JsonObject o) {
        try {
            String serverKey = o.get("serverKey").getAsString();
            String dimension = o.get("dimension").getAsString();
            Direction face = GraffitiManager.parseDirection(o.get("face").getAsString());
            if (face == null) {
                return;
            }
            BlockPos pos = new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
            String key = GraffitiManager.key(serverKey, dimension, pos, face);
            if ("delete".equals(o.get("action").getAsString())) {
                ONLINE.remove(key);
                return;
            }
            int id = o.get("graffitiId").getAsInt();
            CosmeticEntry cosmetic = CosmeticCatalog.byId(id);
            if (cosmetic != null && cosmetic.category() == CosmeticCategory.GRAFFITI) {
                ONLINE.put(key, new PlacedGraffiti(serverKey, dimension, pos, face, id, GraffitiManager.optionalPlayerUuid(o)));
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static PlacedGraffiti find(String serverKey, String dimension, BlockPos pos, Direction face) {
        return ONLINE.get(GraffitiManager.key(serverKey, dimension, pos, face));
    }

    private static String key(String serverKey, String dimension, BlockPos pos, Direction face) {
        return String.valueOf(serverKey) + "|" + dimension + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ() + "|" + face.getSerializedName();
    }

    private static Direction parseDirection(String value) {
        try {
            return Direction.valueOf((String)value.toUpperCase(Locale.ROOT));
        }
        catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean isLocalOwner(Minecraft client, PlacedGraffiti placed) {
        return placed.playerUuid != null && client.player != null && placed.playerUuid.equalsIgnoreCase(client.player.getUUID().toString());
    }

    private static String optionalPlayerUuid(JsonObject object) {
        return object.has("playerUuid") && !object.get("playerUuid").isJsonNull() ? object.get("playerUuid").getAsString() : null;
    }

    private static void notify(Minecraft client, String message) {
        if (client.player != null) {
            client.player.sendSystemMessage((Component)Component.literal((String)message));
        }
    }

    private GraffitiManager() {
    }

    static {
        lastInteraction = "";
    }

    private record PlacedGraffiti(String serverKey, String dimension, BlockPos pos, Direction face, int id, String playerUuid) {
    }

    private record Vec3(double x, double y, double z) {
    }
}

