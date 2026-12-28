package daunleak.base.display.interfaceimpl;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameMode;

import java.util.*;
import java.util.regex.Pattern;

public class StaffList implements IMinecraft {

    private static final int STATUS_VANISH_COLOR = 0xFFFF465A;
    private static final int STATUS_GM3_COLOR    = 0xFFFFDC46;
    private static final int STATUS_ONLINE_COLOR = 0xFF64FF78;
    private static final int STATUS_NEAR_COLOR   = 0xFF64CFFF;

    private final daunleak.base.utils.animation.satoshi.Animation openAnimation = new EaseInOutQuad(200, 1);
    private final daunleak.base.utils.animation.satoshi.Animation previewAnimation = new EaseInOutQuad(200, 1);

    private final Map<String, StaffData> displayedStaffs = new LinkedHashMap<>();

    private final Pattern namePattern = Pattern.compile("^\\w{3,16}$");
    private final Pattern botPattern  = Pattern.compile("^\\d+$");

    private final Set<String> validStaffPrefixes = new HashSet<>();
    private long lastStaffUpdate = 0;

    public StaffList() {
        validStaffPrefixes.addAll(Arrays.asList(
                "supp", "ꜱupp", "mod", "der", "adm", "wne", "мод", "помо", "адм",
                "владе", "отри", "таф", "taf", "curat", "курато", "dev", "раз",
                "сапп", "yt", "ютуб", "стажер", "сотрудник", "Admin", "Админ", "Owner", "стаж", "ꕠ", "ꔗ", "ꔓ", "ꔁ", "ꔉ", "ꔷꔸ", "ꔷ"
        ));
    }

    public boolean onMouseClick(MousePressEvent event) {
        return false;
    }

    private static class PrefixSegment {
        final String text;
        final int color;
        float width;
        PrefixSegment(String text, int color) {
            this.text = text;
            this.color = color;
        }
    }

    private static class StaffData {
        String status;
        List<PrefixSegment> segments;
        float prefixWidth;
        float nameWidth;
        String prevStatus;
        final Animation digitAnim = new Animation();
        final Animation animation = new Animation();
        boolean active;
        boolean isPreview;

        StaffData(String status) {
            this.status = status;
            this.prevStatus = status;
            this.segments = new ArrayList<>();
            this.active = true;
            this.animation.set(1.0F);
        }
    }

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null || mc.world == null) return;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.0F;
        float RADIUS = 4.5F * S;
        float GAP_Y = 2.5F * S;

        float FONT_SIZE = 5.0F * S;
        float STATUS_FONT_SIZE = 4.6F * S;
        float HEAD_SIZE = 7.0F * S;
        float ICON_SIZE = 5.5F * S;
        float ROW_H = 10.5F * S;
        float CARD_PAD_X = 4.0F * S;
        float CARD_PAD_Y = 3.0F * S;
        float SCROLL_OFFSET_Y = 3.0F * S;

        long now = System.currentTimeMillis();
        if (now - lastStaffUpdate > 500) {
            updateStaffCache(FONT_SIZE);
            lastStaffUpdate = now;
        }

        boolean isChat = mc.currentScreen instanceof ChatScreen;
        boolean hasRealStaff = displayedStaffs.values().stream().anyMatch(d -> !d.isPreview && (d.active || d.animation.get() > 0.01f));
        boolean isPreviewMode = isChat && !hasRealStaff;

        if (isPreviewMode) {
            addOrUpdatePreview("Steve", "[Admin] ", ColorUtil.getColor(255, 80, 80), "ONLINE", FONT_SIZE);
            addOrUpdatePreview("Alex", "[Mod] ", ColorUtil.getColor(100, 200, 255), "NEAR", FONT_SIZE);
        } else {
            displayedStaffs.entrySet().removeIf(e -> e.getValue().isPreview);
        }

        boolean isEmpty = displayedStaffs.values().stream().noneMatch(data -> data.active || data.animation.get() > 0.01f);

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        boolean closeCondition = isEmpty && !isChat;

        openAnimation.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        previewAnimation.setDirection((isChat && isEmpty) ? Direction.FORWARDS : Direction.BACKWARDS);

        dragSetting.active = !closeCondition;

        float alpha = openAnimation.getOutput();
        if (closeCondition && alpha <= 0.0F) return;

        float alphaPreview = previewAnimation.getOutput();
        float blurStrength = InterFace.getInstance().staffListBlurValue;
        float staffListAlpha = InterFace.getInstance().staffListAlphaValue;

        Font font = Fonts.sf_bold;
        Font iconFont = Fonts.nightix_2;

        List<Map.Entry<String, StaffData>> visibleStaffs = new ArrayList<>();
        List<String> toRemove = new ArrayList<>();

        for (Map.Entry<String, StaffData> entry : displayedStaffs.entrySet()) {
            StaffData data = entry.getValue();
            data.animation.update();
            data.animation.run(data.active ? 1f : 0f, 0.14f, Easings.QUAD_OUT, true);
            data.digitAnim.update();

            float a = data.animation.get();
            if (a <= 0.01f && !data.active) {
                toRemove.add(entry.getKey());
                continue;
            }
            visibleStaffs.add(entry);
        }
        toRemove.forEach(displayedStaffs::remove);

        if (!isPreviewMode) {
            visibleStaffs.sort(Comparator.comparing((Map.Entry<String, StaffData> entry) -> {
                String st = entry.getValue().status;
                return st.equals("VANISH") ? 0 : st.equals("GM3") ? 1 : st.equals("NEAR") ? 2 : 3;
            }));
        }

        // --- Расчёт максимальной ширины строк ---
        float maxCalculatedContentW = 0;
        float headNameGap = 3.5F * S;
        float nameStatusGap = 6.5F * S;

        for (Map.Entry<String, StaffData> entry : visibleStaffs) {
            StaffData data = entry.getValue();
            String statusLabel = getStatusLabel(data.status);
            float statusW = font.getWidth(statusLabel, STATUS_FONT_SIZE);
            float nameW = data.prefixWidth + (data.nameWidth > 0 ? data.nameWidth : font.getWidth(entry.getKey(), FONT_SIZE));
            float rowW = CARD_PAD_X * 2.0F + HEAD_SIZE + headNameGap + nameW + nameStatusGap + statusW;
            maxCalculatedContentW = Math.max(maxCalculatedContentW, rowW);
        }

        // --- 1. ШАПКА "StaffList" ---
        float headerPadX = 4.5F * S;
        float headerGap = 3.0F * S;
        float headerTitleSize = 5.2F * S;
        String titleText = "StaffList";
        float iconW = iconFont.getWidth("S", ICON_SIZE);
        float titleW = font.getWidth(titleText, headerTitleSize);
        float minHeaderW = headerPadX * 2.0F + iconW + headerGap + titleW;

        float W = Math.max(80.0F * S, Math.max(minHeaderW, maxCalculatedContentW));
        float p1H = 13.0F * S;

        float p1Alpha = isPreviewMode ? 1.0F : (isEmpty ? alphaPreview : alpha);
        float totalHeaderAlpha = p1Alpha * staffListAlpha;

        if (p1Alpha > 0.001F) {
            renderCardBackground(x, y, W, p1H, p1Alpha, totalHeaderAlpha, blurStrength, RADIUS, S);

            float iconY = y + (p1H - ICON_SIZE) / 2.0F;
            float textY = y + (p1H - font.getHeight(headerTitleSize)) / 2.0F;

            iconFont.draw("S", x + headerPadX, iconY, ICON_SIZE, ThemeColor.getHudColor(p1Alpha));
            font.draw(titleText, x + headerPadX + iconW + headerGap, textY, headerTitleSize, ThemeColor.getHudText(p1Alpha));
        }

        if (isEmpty && !isPreviewMode) {
            dragSetting.size.set(W, p1H);
            return;
        }

        // --- 2. ЕДИНАЯ КАРТОЧКА СО ВСЕМ ОСНОВНЫМ КОНТЕНТОМ ---
        float contentCardY = y + p1H + GAP_Y;

        float totalRowsH = 0;
        for (Map.Entry<String, StaffData> entry : visibleStaffs) {
            totalRowsH += ROW_H * entry.getValue().animation.get();
        }

        float p2H = CARD_PAD_Y * 2.0F + totalRowsH;
        float p2Alpha = isPreviewMode ? 1.0F : alpha;
        float totalContentAlpha = p2Alpha * staffListAlpha;

        if (p2Alpha > 0.001F && !visibleStaffs.isEmpty()) {
            renderCardBackground(x, contentCardY, W, p2H, p2Alpha, totalContentAlpha, blurStrength, RADIUS, S);

            float currentItemY = contentCardY + CARD_PAD_Y;

            for (Map.Entry<String, StaffData> entry : visibleStaffs) {
                String name = entry.getKey();
                StaffData data = entry.getValue();

                float a = data.animation.get();
                float rowAlpha = (isPreviewMode ? 1.0F : alpha) * a;
                if (rowAlpha <= 0.01F) continue;

                float headX = x + CARD_PAD_X;
                float headY = currentItemY + (ROW_H - HEAD_SIZE) / 2.0F;
                PlayerEntity playerEntity = getPlayerInWorld(name);
                drawPlayerHead(name, playerEntity, headX, headY, HEAD_SIZE, rowAlpha, S);

                // Префикс + Никнейм
                float textX = headX + HEAD_SIZE + headNameGap;
                float textY = currentItemY + (ROW_H - font.getHeight(FONT_SIZE)) / 2.0F;

                if (data.segments != null && !data.segments.isEmpty()) {
                    for (PrefixSegment seg : data.segments) {
                        int col = ColorUtil.replAlpha(seg.color, rowAlpha);
                        font.draw(seg.text, textX, textY, FONT_SIZE, col);
                        textX += font.getWidth(seg.text, FONT_SIZE);
                    }
                }

                font.draw(name, textX, textY, FONT_SIZE, ThemeColor.getHudText(rowAlpha));

                // Статус справа
                String statusLabel = getStatusLabel(data.status);
                float statusW = font.getWidth(statusLabel, STATUS_FONT_SIZE);
                float statusX = x + W - CARD_PAD_X - statusW;
                float statusY = currentItemY + (ROW_H - font.getHeight(STATUS_FONT_SIZE)) / 2.0F;
                int statusColor = ColorUtil.replAlpha(getStatusColor(data.status), rowAlpha);
                drawStatus(font, data, statusX, statusY, STATUS_FONT_SIZE, statusColor, SCROLL_OFFSET_Y);

                currentItemY += ROW_H * a;
            }
        }

        float totalH = (contentCardY + p2H) - y;
        dragSetting.size.set(W, Math.max(p1H, totalH));
    }

    private void renderCardBackground(float x, float y, float w, float h, float alpha, float totalAlpha, float blurStrength, float radius, float S) {
        int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalAlpha);

        // Glow, Blur, Background & Outline (в точности как в TargetHud)
        RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.getColor(0, 0.18F * totalAlpha), radius, 12, 1);
        if (blurStrength > 0.01F) {
            RenderUtil.Blur.blur(x, y, w, h, alpha * blurStrength, radius, cardBg);
        }
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, radius);
        RenderUtil.Render2D.outline(x, y, w, h, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalAlpha), radius);
    }

    private void addOrUpdatePreview(String name, String prefix, int prefixColor, String status, float fontSize) {
        Font font = Fonts.sf_bold;
        StaffData data = displayedStaffs.computeIfAbsent(name, k -> new StaffData(status));
        data.isPreview = true;
        data.status = status;
        data.active = true;
        data.segments.clear();
        if (prefix != null && !prefix.isEmpty()) {
            PrefixSegment seg = new PrefixSegment(prefix, prefixColor);
            seg.width = font.getWidth(prefix, fontSize);
            data.segments.add(seg);
            data.prefixWidth = seg.width;
        } else {
            data.prefixWidth = 0;
        }
        data.nameWidth = font.getWidth(name, fontSize);
    }

    private void updateStaffCache(float fontSize) {
        Set<String> activeStaff = new HashSet<>();
        if (mc.player == null || mc.world == null) return;

        String selfName = mc.player.getName().getString();

        // 1. Поиск по Scoreboard Teams
        for (Team team : mc.world.getScoreboard().getTeams()) {
            Text prefixText = team.getPrefix();
            String prefixStr = prefixText != null ? prefixText.getString() : "";
            boolean isStaffTeam = matchesStaffPrefix(prefixStr);

            for (String name : team.getPlayerList()) {
                if (!namePattern.matcher(name).matches() || isBot(name) || name.equalsIgnoreCase(selfName)) continue;

                PlayerListEntry info = getPlayerListEntry(name);
                PlayerEntity inWorld = getPlayerInWorld(name);
                if (info == null && inWorld == null) continue;

                if (isStaffTeam) {
                    activeStaff.add(name.toLowerCase());

                    boolean vanish = info == null;
                    boolean isGM3 = info != null && info.getGameMode() == GameMode.SPECTATOR;
                    boolean isNear = isPlayerWithinRadius(name, 50.0f);
                    String status = vanish ? "VANISH" : isGM3 ? "GM3" : isNear ? "NEAR" : "ONLINE";

                    StaffData existing = displayedStaffs.computeIfAbsent(name, n -> new StaffData(status));
                    existing.isPreview = false;

                    if (!existing.status.equals(status)) {
                        existing.prevStatus = existing.status;
                        existing.status = status;
                        existing.digitAnim.set(0);
                        existing.digitAnim.run(1, 0.18, Easings.QUAD_OUT, true);
                    }

                    if (prefixText != null) {
                        existing.segments = parsePrefix(prefixText, fontSize);
                    }
                    calculateWidths(existing, name, fontSize);
                    existing.active = true;
                }
            }
        }

        // 2. Поиск по TabList (PlayerListEntry DisplayName / Prefix)
        if (mc.getNetworkHandler() != null) {
            for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                String name = entry.getProfile().name();
                if (name == null || !namePattern.matcher(name).matches() || isBot(name) || name.equalsIgnoreCase(selfName)) continue;
                String lowerName = name.toLowerCase();
                if (activeStaff.contains(lowerName)) continue;

                Text displayName = entry.getDisplayName();
                Team team = entry.getScoreboardTeam();
                Text prefix = team != null ? team.getPrefix() : null;

                boolean staffMatch = false;
                Text staffPrefixText = null;

                if (displayName != null && matchesStaffPrefix(displayName.getString())) {
                    staffMatch = true;
                    staffPrefixText = displayName;
                } else if (prefix != null && matchesStaffPrefix(prefix.getString())) {
                    staffMatch = true;
                    staffPrefixText = prefix;
                }

                if (staffMatch) {
                    activeStaff.add(lowerName);
                    boolean isGM3 = entry.getGameMode() == GameMode.SPECTATOR;
                    boolean isNear = isPlayerWithinRadius(name, 50.0f);
                    String status = isGM3 ? "GM3" : isNear ? "NEAR" : "ONLINE";

                    StaffData existing = displayedStaffs.computeIfAbsent(name, n -> new StaffData(status));
                    existing.isPreview = false;

                    if (!existing.status.equals(status)) {
                        existing.prevStatus = existing.status;
                        existing.status = status;
                        existing.digitAnim.set(0);
                        existing.digitAnim.run(1, 0.18, Easings.QUAD_OUT, true);
                    }

                    if (staffPrefixText != null) {
                        existing.segments = parsePrefix(staffPrefixText, fontSize);
                    }
                    calculateWidths(existing, name, fontSize);
                    existing.active = true;
                }
            }
        }

        // 3. Поиск по списку добавленных стаффов (StaffManager)
        for (String staffName : Client.get().staffManager().getStaffs()) {
            String lowerName = staffName.toLowerCase();
            if (lowerName.equalsIgnoreCase(selfName) || isBot(staffName)) continue;

            PlayerListEntry info = getPlayerListEntry(staffName);
            PlayerEntity inWorld = getPlayerInWorld(staffName);

            if (info == null && inWorld == null) continue;

            if (activeStaff.contains(lowerName)) continue;

            activeStaff.add(lowerName);

            boolean vanish = info == null;
            boolean isGM3 = info != null && info.getGameMode() == GameMode.SPECTATOR;
            boolean isNear = isPlayerWithinRadius(staffName, 50.0f);
            String status = vanish ? "VANISH" : isGM3 ? "GM3" : isNear ? "NEAR" : "ONLINE";

            StaffData existing = displayedStaffs.get(staffName);
            if (existing == null) {
                existing = new StaffData(status);
                existing.segments = new ArrayList<>();
                calculateWidths(existing, staffName, fontSize);
                displayedStaffs.put(staffName, existing);
            } else {
                if (!existing.status.equals(status)) {
                    existing.prevStatus = existing.status;
                    existing.status = status;
                    existing.digitAnim.set(0);
                    existing.digitAnim.run(1, 0.18, Easings.QUAD_OUT, true);
                }
            }
            existing.isPreview = false;
            existing.active = true;
        }

        // Деактивация оффлайн стаффа
        for (Map.Entry<String, StaffData> entry : displayedStaffs.entrySet()) {
            if (entry.getValue().isPreview) continue;
            if (!activeStaff.contains(entry.getKey().toLowerCase())) {
                entry.getValue().active = false;
            }
        }
    }

    private boolean isBot(String name) {
        return botPattern.matcher(name).matches();
    }

    private boolean matchesStaffPrefix(String prefix) {
        if (prefix == null) return false;
        String lower = prefix.toLowerCase(Locale.ROOT);
        for (String p : validStaffPrefixes) {
            if (lower.contains(p.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private List<PrefixSegment> parsePrefix(Text prefix, float fontSize) {
        Font font = Fonts.sf_bold;
        List<PrefixSegment> segments = new ArrayList<>();
        prefix.visit((style, string) -> {
            if (string != null && !string.isEmpty()) {
                int color = style.getColor() != null ? style.getColor().getRgb() : 0xFFFFFF;
                PrefixSegment seg = new PrefixSegment(string, color);
                seg.width = font.getWidth(string, fontSize);
                segments.add(seg);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return segments;
    }

    private void calculateWidths(StaffData data, String name, float fontSize) {
        Font font = Fonts.sf_bold;
        data.prefixWidth = 0;
        if (data.segments != null) {
            for (PrefixSegment seg : data.segments) {
                data.prefixWidth += seg.width;
            }
        }
        data.nameWidth = font.getWidth(name, fontSize);
    }

    private PlayerListEntry getPlayerListEntry(String name) {
        if (mc.getNetworkHandler() == null) return null;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile().name().equalsIgnoreCase(name)) {
                return entry;
            }
        }
        return null;
    }

    private PlayerEntity getPlayerInWorld(String name) {
        if (mc.world == null) return null;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.getName().getString().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    private boolean isPlayerWithinRadius(String name, float radius) {
        if (mc.player == null) return false;
        PlayerEntity entity = getPlayerInWorld(name);
        if (entity == null) return false;
        return mc.player.distanceTo(entity) <= radius;
    }

    private int getStatusColor(String status) {
        return switch (status) {
            case "VANISH" -> STATUS_VANISH_COLOR;
            case "GM3" -> STATUS_GM3_COLOR;
            case "NEAR" -> STATUS_NEAR_COLOR;
            default -> STATUS_ONLINE_COLOR;
        };
    }

    private String getStatusLabel(String status) {
        return switch (status) {
            case "VANISH" -> "Vanish";
            case "GM3" -> "GM3";
            case "NEAR" -> "Near";
            default -> "Online";
        };
    }

    private void drawStatus(Font font, StaffData data, float x, float y, float size, int color, float scrollOffsetY) {
        float t = data.digitAnim.get();
        String now = getStatusLabel(data.status);
        String was = data.prevStatus == null ? now : getStatusLabel(data.prevStatus);

        if (was == null || t >= 1F || was.length() != now.length()) {
            font.draw(now, x, y, size, color);
            return;
        }

        float cx = x;
        for (int i = 0; i < now.length(); i++) {
            String ch = now.substring(i, i + 1);

            int j = was.length() - (now.length() - i);
            String old = j >= 0 && j < was.length() ? was.substring(j, j + 1) : null;

            if (ch.equals(old)) {
                font.draw(ch, cx, y, size, color);
            } else {
                font.draw(ch, cx, y + scrollOffsetY * (1 - t), size, ColorUtil.multAlpha(color, t));
                if (old != null) {
                    font.draw(old, cx, y - scrollOffsetY * t, size, ColorUtil.multAlpha(color, 1 - t));
                }
            }

            cx += font.getWidth(ch, size);
        }
    }

    private void drawPlayerHead(String name, PlayerEntity player, float x, float y, float size, float alpha, float S) {
        if (alpha <= 0.01f) return;

        float radius = 2.0F * S;
        RenderUtil.Render2D.rect(x, y, size, size, ColorUtil.getColor(25, 25, 30, (int) (180 * alpha)), radius);

        net.minecraft.entity.player.SkinTextures textures = getPlayerSkinTextures(name, player);
        if (textures != null && textures.body() != null) {
            Identifier skinId = textures.body().texturePath();
            if (skinId != null) {
                int color = ColorUtil.getColor(255, alpha);
                Draw.texture(skinId, x, y, size, size, 0.125f, 0.125f, 0.25f, 0.25f, color, 0f, radius);
                Draw.texture(skinId, x, y, size, size, 0.625f, 0.125f, 0.75f, 0.25f, color, 0f, radius);
                return;
            }
        }

        Identifier defSkin = net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(name.getBytes())).body().texturePath();
        if (defSkin != null) {
            int color = ColorUtil.getColor(255, alpha);
            Draw.texture(defSkin, x, y, size, size, 0.125f, 0.125f, 0.25f, 0.25f, color, 0f, radius);
            Draw.texture(defSkin, x, y, size, size, 0.625f, 0.125f, 0.75f, 0.25f, color, 0f, radius);
        }
    }

    private net.minecraft.entity.player.SkinTextures getPlayerSkinTextures(String name, PlayerEntity player) {
        try {
            if (player instanceof net.minecraft.client.network.AbstractClientPlayerEntity clientPlayer) {
                net.minecraft.entity.player.SkinTextures textures = clientPlayer.getSkin();
                if (textures != null) {
                    return textures;
                }
            }

            if (mc.getNetworkHandler() != null && name != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(name);
                if (entry != null && entry.getSkinTextures() != null) {
                    return entry.getSkinTextures();
                }
            }

            if (player != null && player.getGameProfile() != null) {
                return net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(player.getGameProfile());
            }

            if (name != null && !name.isEmpty()) {
                return net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(name.getBytes()));
            }
        } catch (Exception ignored) {
        }
        return net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(UUID.randomUUID());
    }
}
