package daunleak.base.display.interfaceimpl;

import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.rpc.DiscordProfileCache;
import daunleak.base.rpc.RPC;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.RollingText;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import java.text.SimpleDateFormat;
import java.util.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;

public class WaterMark implements element {

    // Текстура лого
    private static final Identifier LOGO_TEXTURE = Identifier.fromNamespaceAndPath("client", "textures/hud/logo.png");

    /** Цифры прокручиваются при смене значения */
    private final RollingText fpsText = new RollingText(3F);
    private final RollingText pingText = new RollingText(3F);
    private final RollingText bpsText = new RollingText(3F);
    private final RollingText coordX = new RollingText(3F);
    private final RollingText coordY = new RollingText(3F);
    private final RollingText coordZ = new RollingText(3F);

    private final Animation yAnim = new Animation();
    private boolean initialized = false;

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm");

    // Анимации для плавного появления/исчезновения элементов watermark
    private final Animation discordAnim = new Animation();
    private final Animation pingAnim = new Animation();
    private final Animation fpsAnim = new Animation();
    private final Animation bpsAnim = new Animation();
    private final Animation serverAnim = new Animation();
    private final Animation timeAnim = new Animation();
    private final Animation coordsAnim = new Animation();

    // Состояние панельки настроек и анимации
    private boolean settingsOpen = false;
    private final Animation settingsAnim = new Animation();
    private final Map<String, Animation> switchAnims = new HashMap<>();

    // Сохраненные координаты для обработки кликов
    private float lastX, lastY, lastW, lastH;
    private float panelX, panelY, panelW, panelH;

    public static class SettingItem {
        public final String key;
        public final String name;
        public final String icon;
        public final Font iconFont;
        public final SettingType type;

        public SettingItem(String key, String name, String icon, Font iconFont) {
            this(key, name, icon, iconFont, SettingType.TOGGLE);
        }

        public SettingItem(String key, String name, String icon, Font iconFont, SettingType type) {
            this.key = key;
            this.name = name;
            this.icon = icon;
            this.iconFont = iconFont;
            this.type = type;
        }
    }

    public enum SettingType {
        TOGGLE,
        SLIDER_BLUR,
        SLIDER_ALPHA
    }

    private final List<SettingItem> settingItems = List.of(
            new SettingItem("Coordinates", "Координаты", "J", Fonts.nightix_2),
            new SettingItem("Discord", "Пользователь (UID)", "N", Fonts.nightix_2),
            new SettingItem("Ping", "Пинг", "k", Fonts.icon),
            new SettingItem("FPS", "FPS счетчик", "C", Fonts.nightix_2),
            new SettingItem("BPS", "Скорость (BPS)", "H", Fonts.nightix_2),
            new SettingItem("Time", "Время и дата", "U", Fonts.nightix_2),
            new SettingItem("Server", "Сервер", "S", Fonts.nightix_2)
    );

    public boolean isEnabled(String key, InterFace interFace) {
        if (interFace != null && interFace.watermarkElements != null) {
            BooleanSetting bs = interFace.watermarkElements.get(key);
            if (bs != null) {
                return bs.getValue();
            }
        }
        return true;
    }

    public void toggleSetting(String key, InterFace interFace) {
        if (interFace != null && interFace.watermarkElements != null) {
            BooleanSetting bs = interFace.watermarkElements.get(key);
            if (bs != null) {
                bs.set(!bs.getValue());
            }
        }
    }

    public boolean onMouseClick(MousePressEvent event) {
        if (event.getAction() != 1) return false;
        if (!(mc.gui.screen() instanceof ChatScreen)) return false;

        float mouseX = (float) event.getMouseX();
        float mouseY = (float) event.getMouseY();

        InterFace interFace = InterFace.getInstance();

        // ПКМ (кнопка 1): Открытие / закрытие панели настроек
        if (event.getButton() == 1) {
            if (isHover(mouseX, mouseY, lastX, lastY, lastW, lastH)) {
                settingsOpen = !settingsOpen;
                return true;
            }
            if (settingsAnim.get() > 0.05f && isHover(mouseX, mouseY, panelX, panelY, panelW, panelH)) {
                settingsOpen = !settingsOpen;
                return true;
            }
        }

        // ЛКМ (кнопка 0): Переключение настроек внутри панели
        if (event.getButton() == 0) {
            if (settingsOpen && settingsAnim.get() > 0.1f) {
                float S = interFace != null ? interFace.sizeHud.getValue() : 1.0F;
                float headerH = 16F * S;
                float itemH = 14F * S;

                for (int i = 0; i < settingItems.size(); i++) {
                    SettingItem item = settingItems.get(i);
                    float rowX = panelX + 4F * S;
                    float rowY = panelY + headerH + i * itemH;
                    float rowW = panelW - 8F * S;
                    float rowH = itemH;

                    if (isHover(mouseX, mouseY, rowX, rowY, rowW, rowH)) {
                        toggleSetting(item.key, interFace);
                        return true;
                    }
                }

                // Клик вне панели и вотермарки закрывает панель
                if (!isHover(mouseX, mouseY, panelX, panelY, panelW, panelH)
                        && !isHover(mouseX, mouseY, lastX, lastY, lastW, lastH)) {
                    settingsOpen = false;
                }
            }
        }

        return false;
    }

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {
        // Закрываем настройки при выходе из чата
        if (!(mc.gui.screen() instanceof ChatScreen) && settingsOpen) {
            settingsOpen = false;
        }

        float S = InterFace.getInstance().sizeHud.getValue();

        float H = 20F * S;
        float RADIUS = 8F * S;
        float TEXT_SIZE = 6.5F * S;
        float ICON_SIZE = 5.2F * S;
        float PING_ICON_SIZE = 5.6F * S;
        float BPS_ICON_SIZE = 5.5F * S;
        float PAD_X = 6F * S;
        float PAD_Y = 3F * S;
        float GAP = 5F * S;
        float ICON_GAP = 3.2F * S;

        float textY = 6.1F * S;
        float nightixIconY = 7.7F * S;
        float pingIconY = 6.8F * S;
        float bpsIconY = 7.5F * S;

        Font font = Fonts.sf_bold;
        Font iconFont = Fonts.nightix_2;

        boolean showCoords = isEnabled("Coordinates", interFace);
        boolean showDiscord = isEnabled("Discord", interFace);
        boolean showPing = isEnabled("Ping", interFace);
        boolean showFps = isEnabled("FPS", interFace);
        boolean showBps = isEnabled("BPS", interFace);
        boolean showTime = isEnabled("Time", interFace);
        boolean showServer = isEnabled("Server", interFace);

        discordAnim.update();
        pingAnim.update();
        fpsAnim.update();
        bpsAnim.update();
        serverAnim.update();
        timeAnim.update();
        coordsAnim.update();

        discordAnim.run(showDiscord ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        pingAnim.run(showPing ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        fpsAnim.run(showFps ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        bpsAnim.run(showBps ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        serverAnim.run(showServer ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        timeAnim.run(showTime ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);
        coordsAnim.run(showCoords ? 1.0f : 0.0f, 0.25, Easings.QUAD_OUT, true);

        float discordAnimVal = discordAnim.get();
        float pingAnimVal = pingAnim.get();
        float fpsAnimVal = fpsAnim.get();
        float bpsAnimVal = bpsAnim.get();
        float serverAnimVal = serverAnim.get();
        float timeAnimVal = timeAnim.get();
        float coordsAnimVal = coordsAnim.get();

        // Discord & Site пользователь (Username и UID)
        String username = RPC.getResolvedUsername();
        if (username == null || username.isEmpty() || "None".equalsIgnoreCase(username)) {
            String dsUser = DiscordProfileCache.getUsername();
            username = (dsUser != null && !dsUser.isEmpty()) ? dsUser : (mc.player != null ? mc.player.getName().getString() : "CrushG3n");
        }
        String uid = RPC.getResolvedUid();
        if (uid == null || uid.isEmpty() || "None".equalsIgnoreCase(uid)) {
            uid = "#1";
        } else if (!uid.startsWith("#") && uid.matches("\\d+")) {
            uid = "#" + uid;
        }

        boolean hasDiscordAvatar = DiscordProfileCache.hasAvatar();
        Identifier discordAvatarTexture = DiscordProfileCache.getAvatarTexture();
        float avatarSize = 14F * S;
        float avatarRadius = avatarSize / 2F;

        // Лого
        float logoSize = 13F * S;

        // Подсчет ширины всех элементов
        float logoW = logoSize;
        float discordW = 0F;
        float userNameW = font.getWidth(username, TEXT_SIZE);
        float userUidW = font.getWidth(" | " + uid, TEXT_SIZE);
        float userTotalW = userNameW + userUidW;

        if (discordAnimVal > 0.01f) {
            if (hasDiscordAvatar && discordAvatarTexture != null) {
                discordW = (avatarSize + 3.2F * S + userTotalW) * discordAnimVal;
            } else {
                float discordIconW = iconFont.getWidth("N", ICON_SIZE);
                discordW = (discordIconW + ICON_GAP + userTotalW) * discordAnimVal;
            }
        }

        pingText.set(String.valueOf(getPing()));
        float pingValW = pingText.width(font, TEXT_SIZE);
        float pingSufW = font.getWidth(" ms", TEXT_SIZE);
        float pingIconW = Fonts.icon.getWidth("k", PING_ICON_SIZE);
        float pingW = pingAnimVal > 0.01f ? (pingIconW + ICON_GAP + pingValW + pingSufW) * pingAnimVal : 0F;

        fpsText.set(String.valueOf(mc.getFps()));
        float fpsValW = fpsText.width(font, TEXT_SIZE);
        float fpsSufW = font.getWidth(" FPS", TEXT_SIZE);
        float fpsIconW = iconFont.getWidth("C", ICON_SIZE);
        float fpsW = fpsAnimVal > 0.01f ? (fpsIconW + ICON_GAP + fpsValW + fpsSufW) * fpsAnimVal : 0F;

        double dx = mc.player != null ? mc.player.getX() - mc.player.xo : 0;
        double dz = mc.player != null ? mc.player.getZ() - mc.player.zo : 0;
        float bps = (float) (Math.sqrt(dx * dx + dz * dz) * 20.0F);
        bpsText.set(String.format(java.util.Locale.US, "%.1f", bps));
        float bpsValW = bpsText.width(font, TEXT_SIZE);
        float bpsSufW = font.getWidth(" bps", TEXT_SIZE);
        float bpsIconW = iconFont.getWidth("H", BPS_ICON_SIZE);
        float bpsW = bpsAnimVal > 0.01f ? (bpsIconW + ICON_GAP + bpsValW + bpsSufW) * bpsAnimVal : 0F;

        String serverName = ServerUtil.server;
        if (serverName == null || serverName.isEmpty() || serverName.equalsIgnoreCase("null")) {
            serverName = (mc.isLocalServer() ? "Одиночная" : "Сервер");
        }
        float serverIconW = iconFont.getWidth("S", ICON_SIZE);
        float serverNameW = font.getWidth(serverName, TEXT_SIZE);
        float serverW = serverAnimVal > 0.01f ? (serverIconW + ICON_GAP + serverNameW) * serverAnimVal : 0F;

        Date now = new Date();
        String timeStr = timeFormat.format(now);
        float dateIconW = iconFont.getWidth("U", ICON_SIZE);
        float timeW = font.getWidth(timeStr, TEXT_SIZE);
        float dateTimeW = timeAnimVal > 0.01f ? (dateIconW + ICON_GAP + timeW) * timeAnimVal : 0F;

        int posX = mc.player != null ? (int) mc.player.getX() : 0;
        int posY = mc.player != null ? (int) mc.player.getY() : 0;
        int posZ = mc.player != null ? (int) mc.player.getZ() : 0;
        coordX.set(String.valueOf(posX));
        coordY.set(String.valueOf(posY));
        coordZ.set(String.valueOf(posZ));
        float coordIconW = iconFont.getWidth("J", ICON_SIZE);
        float spaceW = font.getWidth(" ", TEXT_SIZE);
        float coordsContentW = coordX.width(font, TEXT_SIZE) + spaceW
                + coordY.width(font, TEXT_SIZE) + spaceW
                + coordZ.width(font, TEXT_SIZE);
        float coordsW = coordsAnimVal > 0.01f ? (coordIconW + ICON_GAP + coordsContentW) * coordsAnimVal : 0F;

        // Подсчет общей ширины
        float totalWidth = PAD_X + logoW + GAP;
        if (discordW > 0.01f) totalWidth += discordW + GAP;
        if (pingW > 0.01f) totalWidth += pingW + GAP;
        if (fpsW > 0.01f) totalWidth += fpsW + GAP;
        if (bpsW > 0.01f) totalWidth += bpsW + GAP;
        if (serverW > 0.01f) totalWidth += serverW + GAP;
        if (coordsW > 0.01f) totalWidth += coordsW + GAP;
        if (dateTimeW > 0.01f) totalWidth += dateTimeW + GAP;
        totalWidth += PAD_X - GAP;

        float screenWidth = (float) mc.getWindow().getGuiScaledWidth();
        float x = (screenWidth - totalWidth) / 2F;

        int bossBars = 0;
        if (mc.gui != null && mc.gui.hud.getBossOverlay() != null && mc.gui.hud.getBossOverlay().events != null) {
            bossBars = mc.gui.hud.getBossOverlay().events.size();
        }

        float defaultTop = 6F * S;
        float targetY = bossBars > 0
                ? (12F + bossBars * 19F) + 3F * S
                : defaultTop;

        if (!initialized) {
            yAnim.set(targetY);
            initialized = true;
        }

        yAnim.update();
        yAnim.run(targetY, 0.25, Easings.QUAD_OUT, true);
        float y = yAnim.get();

        lastX = x;
        lastY = y;
        lastW = totalWidth;
        lastH = H;

        dragSetting.structure = true;
        dragSetting.position.set(x, y);
        dragSetting.targetPosition.set(x, y);
        dragSetting.size.set(totalWidth, H);

        // Рисуем единую плашку в стиле TargetHud
        drawPill(x, y, totalWidth, H, RADIUS, S);

        float cursor = x + PAD_X;

        // Логотип (изображение) слева
        float logoX = cursor;
        float logoY = y + (H - logoSize) / 2F;
        RenderUtil.Images.texture(LOGO_TEXTURE, logoX, logoY, logoSize, logoSize, 1.0F, 0F, ThemeColor.getHudColor());
        cursor += logoSize + GAP;

        // Пользователь & UID (Site & Discord)
        if (discordAnimVal > 0.01f) {
            float a = discordAnimVal;
            if (hasDiscordAvatar && discordAvatarTexture != null) {
                float avY = y + (H - avatarSize * a) / 2F;
                RenderUtil.Images.texture(discordAvatarTexture, cursor, avY, avatarSize * a, avatarSize * a, a, avatarRadius * a,
                        ColorUtil.getColor(255, a));
                float tx = cursor + (avatarSize + 3.2F * S) * a;
                font.draw(username, tx, y + textY, TEXT_SIZE, ThemeColor.getHudText(a));
                font.draw(" | " + uid, tx + userNameW * a, y + textY, TEXT_SIZE, ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * a));
                cursor += (avatarSize + 3.2F * S + userTotalW) * a + GAP * a;
            } else {
                float discordIconW2 = iconFont.getWidth("N", ICON_SIZE);
                iconFont.draw("N", cursor, y + nightixIconY, ICON_SIZE * a, ThemeColor.getHudColor(a));
                float tx = cursor + (discordIconW2 + ICON_GAP) * a;
                font.draw(username, tx, y + textY, TEXT_SIZE, ThemeColor.getHudText(a));
                font.draw(" | " + uid, tx + userNameW * a, y + textY, TEXT_SIZE, ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * a));
                cursor += (discordIconW2 + ICON_GAP + userTotalW) * a + GAP * a;
            }
        }

        // Пинг
        if (pingAnimVal > 0.01f) {
            Fonts.icon.draw("k", cursor, y + pingIconY, PING_ICON_SIZE * pingAnimVal, ThemeColor.getHudColor(pingAnimVal));
            float tx = cursor + pingIconW * pingAnimVal + ICON_GAP * pingAnimVal;
            pingText.draw(font, tx, y + textY, TEXT_SIZE, ThemeColor.getHudText(pingAnimVal));
            font.draw(" ms", tx + pingValW, y + textY, TEXT_SIZE, ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * pingAnimVal));
            cursor += (pingIconW + ICON_GAP + pingValW + pingSufW) * pingAnimVal + GAP * pingAnimVal;
        }

        // FPS
        if (fpsAnimVal > 0.01f) {
            iconFont.draw("C", cursor, y + nightixIconY, ICON_SIZE * fpsAnimVal, ThemeColor.getHudColor(fpsAnimVal));
            float tx = cursor + fpsIconW * fpsAnimVal + ICON_GAP * fpsAnimVal;
            fpsText.draw(font, tx, y + textY, TEXT_SIZE, ThemeColor.getHudText(fpsAnimVal));
            font.draw(" FPS", tx + fpsValW, y + textY, TEXT_SIZE, ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * fpsAnimVal));
            cursor += (fpsIconW + ICON_GAP + fpsValW + fpsSufW) * fpsAnimVal + GAP * fpsAnimVal;
        }

        // BPS
        if (bpsAnimVal > 0.01f) {
            iconFont.draw("H", cursor, y + bpsIconY, BPS_ICON_SIZE * bpsAnimVal, ThemeColor.getHudColor(bpsAnimVal));
            float tx = cursor + bpsIconW * bpsAnimVal + ICON_GAP * bpsAnimVal;
            bpsText.draw(font, tx, y + textY, TEXT_SIZE, ThemeColor.getHudText(bpsAnimVal));
            font.draw(" bps", tx + bpsValW, y + textY, TEXT_SIZE, ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * bpsAnimVal));
            cursor += (bpsIconW + ICON_GAP + bpsValW + bpsSufW) * bpsAnimVal + GAP * bpsAnimVal;
        }

        // Сервер
        if (serverAnimVal > 0.01f) {
            iconFont.draw("S", cursor, y + nightixIconY, ICON_SIZE * serverAnimVal, ThemeColor.getHudColor(serverAnimVal));
            font.draw(serverName, cursor + serverIconW * serverAnimVal + ICON_GAP * serverAnimVal, y + textY, TEXT_SIZE, ThemeColor.getHudText(serverAnimVal));
            cursor += (serverIconW + ICON_GAP + serverNameW) * serverAnimVal + GAP * serverAnimVal;
        }

        // Координаты
        if (coordsAnimVal > 0.01f) {
            iconFont.draw("J", cursor, y + nightixIconY, ICON_SIZE * coordsAnimVal, ThemeColor.getHudColor(coordsAnimVal));
            float tx = cursor + coordIconW * coordsAnimVal + ICON_GAP * coordsAnimVal;
            int muted = ColorUtil.multAlpha(ThemeColor.getHudColor(), 0.85F * coordsAnimVal);
            int textCol = ThemeColor.getHudText(coordsAnimVal);
            coordX.draw(font, tx, y + textY, TEXT_SIZE, textCol);
            tx += coordX.width(font, TEXT_SIZE);
            font.draw(" ", tx, y + textY, TEXT_SIZE, muted);
            tx += spaceW;
            coordY.draw(font, tx, y + textY, TEXT_SIZE, textCol);
            tx += coordY.width(font, TEXT_SIZE);
            font.draw(" ", tx, y + textY, TEXT_SIZE, muted);
            tx += spaceW;
            coordZ.draw(font, tx, y + textY, TEXT_SIZE, textCol);
            cursor += (coordIconW + ICON_GAP + coordsContentW) * coordsAnimVal + GAP * coordsAnimVal;
        }

        // Время
        if (timeAnimVal > 0.01f) {
            iconFont.draw("U", cursor, y + nightixIconY, ICON_SIZE * timeAnimVal, ThemeColor.getHudColor(timeAnimVal));
            font.draw(timeStr, cursor + dateIconW * timeAnimVal + ICON_GAP * timeAnimVal, y + textY, TEXT_SIZE, ThemeColor.getHudText(timeAnimVal));
        }

        // === ОТРИСОВКА ПАНЕЛЬКИ НАСТРОЕК (ПРИ ПКМ) ===
        float mouseX = (float) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
        float mouseY = (float) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
        renderSettingsPanel(mouseX, mouseY, S, interFace);
    }

    private void renderSettingsPanel(float mouseX, float mouseY, float S, InterFace interFace) {
        settingsAnim.update();
        settingsAnim.run(settingsOpen ? 1.0f : 0.0f, 0.22, Easings.QUAD_OUT, true);

        float anim = settingsAnim.get();
        if (anim <= 0.005f) return;

        float RADIUS = 6F * S;
        float headerH = 16F * S;
        float itemH = 14F * S;

        panelW = Math.max(65F * S, lastW / 2F);
        panelH = headerH + settingItems.size() * itemH + 4F * S;
        panelX = lastX + (lastW - panelW) / 2F;
        panelY = lastY + lastH + 4F * S;

        float blurStrength = interFace != null ? interFace.watermarkBlurValue : 1.0F;
        float alphaValue = interFace != null ? interFace.watermarkAlphaValue : 1.0F;
        float totalPanelAlpha = anim * alphaValue;

        int panelBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalPanelAlpha);
        RenderUtil.Render2D.glow(panelX, panelY, panelW, panelH, ColorUtil.getColor(0, 0.18F * totalPanelAlpha), RADIUS, 12, 1);
        if (blurStrength > 0.01F) {
            RenderUtil.Blur.blur(panelX, panelY, panelW, panelH, anim * blurStrength, RADIUS, panelBg);
        }
        RenderUtil.Render2D.rect(panelX, panelY, panelW, panelH, panelBg, RADIUS);
        RenderUtil.Render2D.outline(panelX, panelY, panelW, panelH, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalPanelAlpha), RADIUS);

        // Линия-разделитель под заголовком
        RenderUtil.Render2D.rect(panelX + 5F * S, panelY + headerH - 2F * S, panelW - 10F * S, 0.5F, ThemeColor.getHudOutline(0.30F * anim));

        // 1. Все прямоугольники настроек
        for (int i = 0; i < settingItems.size(); i++) {
            SettingItem item = settingItems.get(i);

            float rowX = panelX + 4F * S;
            float rowY = panelY + headerH + i * itemH;
            float rowW = panelW - 8F * S;
            float rowH = itemH - 1.5F * S;

            boolean hovered = isHover(mouseX, mouseY, rowX, rowY, rowW, rowH);
            if (hovered && anim > 0.5f) {
                RenderUtil.Render2D.rect(rowX, rowY, rowW, rowH, ColorUtil.getColor(255, 255, 255, (int) (12 * anim)), 3F * S);
            }

            // Тумблер
            boolean enabled = isEnabled(item.key, interFace);
            Animation swAnim = switchAnims.computeIfAbsent(item.key, k -> new Animation());
            swAnim.update();
            swAnim.run(enabled ? 1.0f : 0.0f, 0.18, Easings.QUAD_OUT, true);
            float swVal = swAnim.get();

            float swW = 16F * S;
            float swH = 8F * S;
            float swX = rowX + rowW - swW - 4F * S;
            float swY = rowY + (rowH - swH) / 2F;
            float swRadius = swH / 2F;

            int trackOff = ColorUtil.getColor(45, 45, 52, (int) (200 * anim));
            int trackOn = ThemeColor.getHudColor(anim);
            int trackColor = ColorUtil.interpolateColor(trackOff, trackOn, swVal);

            RenderUtil.Render2D.rect(swX, swY, swW, swH, trackColor, swRadius);
            RenderUtil.Render2D.outline(swX, swY, swW, swH, 0.5F, ThemeColor.getHudOutline(0.25F * anim), swRadius);

            float knobSize = 6F * S;
            float knobPad = 1F * S;
            float knobMinX = swX + knobPad;
            float knobMaxX = swX + swW - knobSize - knobPad;
            float knobX = knobMinX + (knobMaxX - knobMinX) * swVal;
            float knobY = swY + knobPad;

            RenderUtil.Render2D.rect(knobX, knobY, knobSize, knobSize, ColorUtil.getColor(255, 255, 255, (int) (255 * anim)), knobSize / 2F);
        }

        // 2. Заголовок панели (по центру)
        Font titleFont = Fonts.sf_bold;
        float titleY = panelY + 4.5F * S;
        titleFont.drawCentered("Настройки Watermark", panelX + panelW / 2F, titleY, 6F * S, ThemeColor.getHudText(anim));

        // 3. Все иконки опций
        for (int i = 0; i < settingItems.size(); i++) {
            SettingItem item = settingItems.get(i);
            float rowX = panelX + 4F * S;
            float rowY = panelY + headerH + i * itemH;

            float iconSize = 4.5F * S;
            float iconX = rowX + 4F * S;
            float optIconY = item.iconFont == Fonts.icon ? rowY + 3.7F * S : rowY + 4.2F * S;
            item.iconFont.draw(item.icon, iconX, optIconY, iconSize, ThemeColor.getHudColor(anim));
        }

        // 4. Все названия опций
        Font textFont = Fonts.sf_bold;
        for (int i = 0; i < settingItems.size(); i++) {
            SettingItem item = settingItems.get(i);
            float rowX = panelX + 4F * S;
            float rowY = panelY + headerH + i * itemH;

            float labelX = rowX + 13F * S;
            float labelY = rowY + 3.0F * S;
            textFont.draw(item.name, labelX, labelY, 5.5F * S, ThemeColor.getHudText(anim));
        }
    }

    private int getPing() {
        try {
            if (mc.player != null && mc.getConnection() != null) {
                PlayerInfo entry = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (entry != null) return Math.max(0, entry.getLatency());
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private void drawPill(float x, float y, float w, float h, float radius, float S) {
        float blurStrength = InterFace.getInstance().watermarkBlurValue;
        float hudAlpha = InterFace.getInstance().watermarkAlphaValue;
        int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * hudAlpha);

        RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.getColor(0, 0.18F * hudAlpha), radius, 12, 1);
        if (blurStrength > 0.01F) {
            RenderUtil.Blur.blur(x, y, w, h, blurStrength, radius, cardBg);
        }
        RenderUtil.Render2D.rect(x, y, w, h, cardBg, radius);
        RenderUtil.Render2D.outline(x, y, w, h, 0.5F * S, ThemeColor.getHudOutline(0.35F * hudAlpha), radius);
    }

    public static boolean isHover(double mouseX, double mouseY, double x, double y, double width, double height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }
}
