package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.party.PartyManager;
import daunleak.base.rpc.RPC;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorFormatting;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import daunleak.base.utils.math.InputCodes;

import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Party",
        desc = "Отображение участников пати, стрелок и меток на карте",
        category = Category.RENDER
)
public class Party extends Module {

    public static Party INSTANCE;

    public final BooleanSetting markers = new BooleanSetting(this, "Метки", true);
    public final BindSetting markerBind = new BindSetting(this, "Бинд метки", InputCodes.KEY_M);
    public final SliderSetting markerDuration = new SliderSetting(this, "Время жизни метки (сек)", 15, 3, 60, 1);
    public final BooleanSetting partyArrows = new BooleanSetting(this, "Стрелки участников", true);
    public final SliderSetting arrowRadius = new SliderSetting(this, "Радиус стрелок", 55, 20, 80, 1);
    public final BooleanSetting worldMarks = new BooleanSetting(this, "Метки в мире", true);

    private static final Identifier ARROW_TEX = Identifier.fromNamespaceAndPath("client", "textures/arrow.png");
    private static final int PURPLE_COLOR = 0xFFD042FF;
    private static final int MEMBER_COLOR = 0xFFA855F7;

    public Party() {
        INSTANCE = this;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player == null || mc.gui.screen() != null) return;
        if (!markers.getValue()) return;
        if (markerBind.getValue() > 0 && event.getKey() == markerBind.getValue()) {
            triggerMarkerPlacement();
        }
    }

    @EventHandler
    public void onMouse(MousePressEvent event) {
        if (mc.player == null || mc.gui.screen() != null) return;
        if (!markers.getValue()) return;
        if (markerBind.allowMouse && markerBind.getValue() > 0 && event.getButton() == markerBind.getValue()) {
            triggerMarkerPlacement();
        }
    }

    private void triggerMarkerPlacement() {
        if (mc.player == null || mc.level == null) return;

        Vec3 targetPos;
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
            targetPos = bhr.getLocation();
        } else {
            HitResult ray = mc.player.pick(120.0, 1.0F, false);
            if (ray != null && ray.getType() != HitResult.Type.MISS) {
                targetPos = ray.getLocation();
            } else {
                Vec3 eye = mc.player.getEyePosition();
                Vec3 rot = mc.player.getViewVector(1.0F);
                targetPos = eye.add(rot.scale(25.0));
            }
        }

        PartyManager.getInstance().placeMarker(
                targetPos.x,
                targetPos.y,
                targetPos.z,
                (long) (float) markerDuration.getValue()
        );
    }

    @EventHandler(priority = -450)
    public void onDisplay(EventDisplay e) {
        if (mc.player == null || mc.level == null) return;
        if (mc.gui.hud.isHidden()) return;

        PartyManager pm = PartyManager.getInstance();
        List<PartyManager.PartyMarker> activeMarkers = pm.getMarkers();
        List<PartyManager.PartyMember> members = pm.getMembers();

        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix = targetScale / currentScale;

        int screenWidth = (int) (mc.getWindow().getGuiScaledWidth() / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);
        float middleW = screenWidth / 2f;
        float middleH = screenHeight / 2f;

        Vec3 camPos = mc.gameRenderer.mainCamera().position();
        String currentDim = mc.level.dimension().identifier().getPath();

        // 1. RENDER PURPLE MARKER ARROWS (drawn slightly higher than normal arrows, first-person only)
        if (markers.getValue() && !activeMarkers.isEmpty() && mc.options.getCameraType().equals(CameraType.FIRST_PERSON)) {
            float markerMiddleH = middleH - 35F; // Slightly higher than normal arrows
            float markerRadius = arrowRadius.getValue();
            float markerSize = 22F;
            float posY = markerMiddleH - markerRadius;
            float offset = posY + markerSize / 2f - markerMiddleH;

            for (PartyManager.PartyMarker marker : activeMarkers) {
                if (marker.isExpired()) continue;
                if (!PartyManager.isSameDimension(currentDim, marker.dimension)) continue;

                double dx = marker.x - mc.player.getX();
                double dz = marker.z - mc.player.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);

                float angleToTarget = (float) -(Math.atan2(dx, dz) * (180.0 / Math.PI));
                float realYaw = angleToTarget - mc.gameRenderer.mainCamera().yRot();
                float rad = (float) Math.toRadians(realYaw);

                float cx = middleW - offset * (float) Math.sin(rad);
                float cy = markerMiddleH + offset * (float) Math.cos(rad);

                Client.get().render2D().getTexturePipeline().drawGlowTexture(
                        ARROW_TEX,
                        cx - markerSize / 2f, cy - markerSize / 2f, markerSize, markerSize,
                        0f, 0f, 1f, 1f,
                        new int[]{PURPLE_COLOR, PURPLE_COLOR, PURPLE_COLOR, PURPLE_COLOR},
                        new float[]{0f, 0f, 0f, 0f},
                        1f,
                        realYaw
                );

                Fonts.sf_medium.drawCentered(
                        (int) dist + "м",
                        cx,
                        cy + markerSize / 2f + 3.5f,
                        6.0f,
                        0xFFE0E0E0
                );
            }
        }

        // 2. RENDER 3D WORLD MARKERS (Exact WayCommand Style: Background Plate with UID and Username)
        if (worldMarks.getValue() && markers.getValue() && !activeMarkers.isEmpty()) {
            Font font = Fonts.sf_medium;
            float fontSize = 8.0F;
            float maxRenderDist = Math.max(64, mc.options.renderDistance().get() * 16 - 16);

            for (PartyManager.PartyMarker marker : activeMarkers) {
                if (marker.isExpired()) continue;
                if (!PartyManager.isSameDimension(currentDim, marker.dimension)) continue;

                Vec3 markerPos = new Vec3(marker.x, marker.y, marker.z);
                float dist = (float) camPos.distanceTo(markerPos);

                Vec3 renderPos = markerPos;
                boolean clamped = dist > maxRenderDist;
                if (clamped) {
                    renderPos = camPos.add(markerPos.subtract(camPos).normalize().scale(maxRenderDist));
                }

                Vec3 screen = Projection.worldSpaceToScreenSpace(renderPos);
                if (screen.z <= 0 || screen.z >= 1) continue;

                String text = marker.creatorUsername + " " + ColorFormatting.getColor(ThemeColor.getDarkTextColor(1)) + "[" + marker.creatorUid + "] " + (int) dist + "м";

                float wr = font.getWidth(text, fontSize) + 10F;
                float h = 13F;
                float x = (float) screen.x - wr / 2F;
                float y = (float) screen.y - h - 6F;

                RenderUtil.Blur.blur(x, y, wr, h, 1, 4, ColorUtil.getRectColor(1));
                RenderUtil.Render2D.outline(x, y, wr, h, 0.5F, ThemeColor.getOutlineColor(1), 4);

                font.drawCentered(text, x + wr / 2F, y + 1.8F, fontSize, ThemeColor.getTextColor(1));

                if (!clamped) {
                    RenderUtil.Render2D.rect((float) screen.x - 1.5F, (float) screen.y - 1.5F, 3F, 3F,
                            PURPLE_COLOR, 1.5F);
                }
            }
        }

        // 3. RENDER PARTY MEMBERS ARROWS (slightly smaller than standard arrows, with small username on top)
        if (partyArrows.getValue() && !members.isEmpty() && mc.options.getCameraType().equals(CameraType.FIRST_PERSON)) {
            String myUsername = pm.getLeaderUsername(); // fallback
            if (RPC.getResolvedUsername() != null && !RPC.getResolvedUsername().isEmpty()) {
                myUsername = RPC.getResolvedUsername();
            } else if (mc.player != null) {
                myUsername = mc.player.getName().getString();
            }

            float memberArrowSize = 14F; // slightly smaller than standard arrows
            float memberRadius = arrowRadius.getValue();
            float posY = middleH - memberRadius;
            float offset = posY + memberArrowSize / 2f - middleH;

            for (PartyManager.PartyMember member : members) {
                if (member.username.equalsIgnoreCase(myUsername)) continue;
                if (member.x == 0 && member.y == 0 && member.z == 0) continue;
                if (!PartyManager.isSameDimension(currentDim, member.dimension)) continue;

                double dx = member.x - mc.player.getX();
                double dz = member.z - mc.player.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);

                float angleToTarget = (float) -(Math.atan2(dx, dz) * (180.0 / Math.PI));
                float realYaw = angleToTarget - mc.gameRenderer.mainCamera().yRot();
                float rad = (float) Math.toRadians(realYaw);

                float cx = middleW - offset * (float) Math.sin(rad);
                float cy = middleH + offset * (float) Math.cos(rad);

                Client.get().render2D().getTexturePipeline().drawGlowTexture(
                        ARROW_TEX,
                        cx - memberArrowSize / 2f, cy - memberArrowSize / 2f, memberArrowSize, memberArrowSize,
                        0f, 0f, 1f, 1f,
                        new int[]{MEMBER_COLOR, MEMBER_COLOR, MEMBER_COLOR, MEMBER_COLOR},
                        new float[]{0f, 0f, 0f, 0f},
                        1f,
                        realYaw
                );

                // Small username written on top of arrow
                Fonts.sf_medium.drawCentered(
                        member.username,
                        cx,
                        cy - memberArrowSize / 2f - 7.5f,
                        6.0f,
                        0xFFFFFFFF
                );

                // Distance below arrow
                Fonts.sf_medium.drawCentered(
                        (int) dist + "м",
                        cx,
                        cy + memberArrowSize / 2f + 2.5f,
                        5.5f,
                        ColorUtil.fade(1)
                );
            }
        }
    }
}
