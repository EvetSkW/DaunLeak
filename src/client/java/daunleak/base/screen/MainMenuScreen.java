package daunleak.base.screen;

import daunleak.base.alt.AltManager;
import daunleak.base.lang.Lang;
import daunleak.base.manager.MenuMusicManager;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.Render2D;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.ScreenBlur;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class MainMenuScreen extends Screen implements IMinecraft {

    private static final Identifier BG_TEX = Identifier.fromNamespaceAndPath("client", "textures/mainmenu/background.png");
    private static final Identifier SINGLEPLAYER_TEX = Identifier.fromNamespaceAndPath("client", "textures/mainmenu/singleplayer.png");
    private static final Identifier MULTIPLAYER_TEX = Identifier.fromNamespaceAndPath("client", "textures/mainmenu/multiplayer.png");
    private static final Identifier ACCOUNT_TEX = Identifier.fromNamespaceAndPath("client", "textures/mainmenu/accountmanager.png");
    private static final Identifier LOGO_TEX = Identifier.fromNamespaceAndPath("client", "textures/hud/logo.png");

    public final Animation alpha = new Animation();

    private final List<HeroCard> heroCards = new ArrayList<>();
    private final List<BottomPill> bottomPills = new ArrayList<>();

    private HeroCard singleplayerCard;
    private HeroCard multiplayerCard;
    private HeroCard accountCard;

    private BottomPill settingsPill;
    private BottomPill exitPill;

    private static String cachedSingleplayerSubRu = "Локальные миры";
    private static String cachedSingleplayerSubEn = "Local worlds";

    private static String cachedMultiplayerSubRu = "SpookyTime • Загрузка...";
    private static String cachedMultiplayerSubEn = "SpookyTime • Loading...";
    private static long lastOnlineFetchTime = 0;
    private static boolean isFetchingOnline = false;

    private float scaleFix = 1F;
    private double lastMouseX;
    private double lastMouseY;
    private boolean exit = false;

    public MainMenuScreen() {
        super(Component.literal("MainMenuScreen"));
    }

    @Override
    protected void init() {
        exit = false;
        alpha.set(0);
        alpha.run(1, 0.45F, Easings.CUBIC_OUT);

        ScreenBlur.invalidate();
        AltManager.get().bootstrap();

        buildComponents();
        loadLastWorldInfo();
        fetchSpookyTimeOnline();
        MenuMusicManager.get().start();
    }

    private void buildComponents() {
        heroCards.clear();
        bottomPills.clear();

        singleplayerCard = new HeroCard(
                SINGLEPLAYER_TEX,
                "Одиночная игра", "Singleplayer",
                cachedSingleplayerSubRu, cachedSingleplayerSubEn,
                "k",
                "Играть →", "Play →",
                false,
                () -> mc.gui.setScreen(new SelectWorldScreen(this))
        );

        multiplayerCard = new HeroCard(
                MULTIPLAYER_TEX,
                "Сетевая игра", "Multiplayer",
                cachedMultiplayerSubRu, cachedMultiplayerSubEn,
                "j",
                "Играть →", "Play →",
                true,
                () -> mc.gui.setScreen(new JoinMultiplayerScreen(this))
        );

        String username = getPlayerUsername();
        int accCount = Math.max(1, AltManager.get().getAccounts().size());
        String accSubtitleRu = username + " • " + accCount + " сохранено";
        String accSubtitleEn = username + " • " + accCount + " saved";

        accountCard = new HeroCard(
                ACCOUNT_TEX,
                "Аккаунты", "Accounts",
                accSubtitleRu, accSubtitleEn,
                "m",
                "Выбрать →", "Select →",
                false,
                () -> mc.gui.setScreen(new AltManagerScreen(this))
        );

        heroCards.add(singleplayerCard);
        heroCards.add(multiplayerCard);
        heroCards.add(accountCard);

        settingsPill = new BottomPill("Настройки", "Settings", "l", false,
                () -> mc.gui.setScreen(new OptionsScreen(this, mc.options)));
        bottomPills.add(settingsPill);

        exitPill = new BottomPill("Выход", "Exit", "i", true, () -> mc.stop());
        bottomPills.add(exitPill);
    }

    private void loadLastWorldInfo() {
        if (mc == null) return;
        try {
            LevelStorageSource storage = mc.getLevelSource();
            if (storage == null) return;
            LevelStorageSource.LevelCandidates levelList = storage.findLevelCandidates();
            if (levelList.isEmpty()) {
                cachedSingleplayerSubRu = "Нет миров • Создать";
                cachedSingleplayerSubEn = "No worlds • Create";
                if (singleplayerCard != null) {
                    singleplayerCard.setSubtitles(cachedSingleplayerSubRu, cachedSingleplayerSubEn);
                }
                return;
            }

            storage.loadLevelSummaries(levelList).thenAccept(summaries -> {
                if (summaries != null && !summaries.isEmpty()) {
                    List<LevelSummary> sorted = new ArrayList<>(summaries);
                    sorted.sort((a, b) -> Long.compare(b.getLastPlayed(), a.getLastPlayed()));
                    LevelSummary latest = sorted.get(0);

                    String worldName = latest.getLevelName();
                    if (worldName == null || worldName.trim().isEmpty()) {
                        worldName = latest.getLevelId();
                    }
                    if (worldName == null || worldName.trim().isEmpty()) {
                        worldName = "Мир";
                    }
                    if (worldName.length() > 14) {
                        worldName = worldName.substring(0, 12) + "…";
                    }

                    long lastPlayed = latest.getLastPlayed();
                    String timeAgoRu = formatTimeAgoRu(lastPlayed);
                    String timeAgoEn = formatTimeAgoEn(lastPlayed);

                    cachedSingleplayerSubRu = worldName + " • " + timeAgoRu;
                    cachedSingleplayerSubEn = worldName + " • " + timeAgoEn;

                    if (singleplayerCard != null) {
                        singleplayerCard.setSubtitles(cachedSingleplayerSubRu, cachedSingleplayerSubEn);
                    }
                } else {
                    cachedSingleplayerSubRu = "Нет миров • Создать";
                    cachedSingleplayerSubEn = "No worlds • Create";
                    if (singleplayerCard != null) {
                        singleplayerCard.setSubtitles(cachedSingleplayerSubRu, cachedSingleplayerSubEn);
                    }
                }
            }).exceptionally(e -> {
                cachedSingleplayerSubRu = "Локальные миры";
                cachedSingleplayerSubEn = "Local worlds";
                return null;
            });
        } catch (Exception ignored) {}
    }

    private static String formatTimeAgoRu(long timestamp) {
        if (timestamp <= 0) return "недавно";
        long now = System.currentTimeMillis();
        long diffMs = Math.max(0, now - timestamp);
        long diffSec = diffMs / 1000L;
        long diffMin = diffSec / 60L;
        long diffHours = diffMin / 60L;
        long diffDays = diffHours / 24L;
        long diffMonths = diffDays / 30L;

        if (diffMin < 1) {
            return "только что";
        } else if (diffMin < 60) {
            return diffMin + " мин. назад";
        } else if (diffHours < 24) {
            return diffHours + " ч. назад";
        } else if (diffDays < 30) {
            return diffDays + " дн. назад";
        } else {
            return diffMonths + " мес. назад";
        }
    }

    private static String formatTimeAgoEn(long timestamp) {
        if (timestamp <= 0) return "recently";
        long now = System.currentTimeMillis();
        long diffMs = Math.max(0, now - timestamp);
        long diffSec = diffMs / 1000L;
        long diffMin = diffSec / 60L;
        long diffHours = diffMin / 60L;
        long diffDays = diffHours / 24L;
        long diffMonths = diffDays / 30L;

        if (diffMin < 1) {
            return "just now";
        } else if (diffMin < 60) {
            return diffMin + "m ago";
        } else if (diffHours < 24) {
            return diffHours + "h ago";
        } else if (diffDays < 30) {
            return diffDays + "d ago";
        } else {
            return diffMonths + "mo ago";
        }
    }

    private void fetchSpookyTimeOnline() {
        long now = System.currentTimeMillis();
        if (now - lastOnlineFetchTime < 60_000L && !cachedMultiplayerSubRu.contains("Загрузка")) {
            if (multiplayerCard != null) {
                multiplayerCard.setSubtitles(cachedMultiplayerSubRu, cachedMultiplayerSubEn);
            }
            return;
        }

        if (isFetchingOnline) return;
        isFetchingOnline = true;

        CompletableFuture.runAsync(() -> {
            int online = -1;
            String[] endpoints = new String[]{
                    "https://api.mcsrvstat.us/3/play.spookytime.net",
                    "https://api.mcsrvstat.us/3/spookytime.net",
                    "https://api.mcsrvstat.us/3/mc.spookytime.ru"
            };

            for (String urlStr : endpoints) {
                try {
                    java.net.URI uri = java.net.URI.create(urlStr);
                    java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                            .connectTimeout(java.time.Duration.ofSeconds(3))
                            .build();
                    java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                            .uri(uri)
                            .header("User-Agent", "Mozilla/5.0")
                            .timeout(java.time.Duration.ofSeconds(4))
                            .GET()
                            .build();

                    java.net.http.HttpResponse<String> response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200) {
                        String body = response.body();
                        JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
                        if (obj.has("players") && obj.getAsJsonObject("players").has("online")) {
                            online = obj.getAsJsonObject("players").get("online").getAsInt();
                            if (online >= 0) {
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }

            lastOnlineFetchTime = System.currentTimeMillis();
            isFetchingOnline = false;

            if (online >= 0) {
                String formatted = String.format(java.util.Locale.US, "%,d", online).replace(',', ' ');
                cachedMultiplayerSubRu = "SpookyTime • " + formatted + " онлайн";
                cachedMultiplayerSubEn = "SpookyTime • " + formatted + " online";
            } else {
                if (cachedMultiplayerSubRu.contains("Загрузка")) {
                    cachedMultiplayerSubRu = "SpookyTime • Серверы";
                    cachedMultiplayerSubEn = "SpookyTime • Servers";
                }
            }

            if (multiplayerCard != null) {
                multiplayerCard.setSubtitles(cachedMultiplayerSubRu, cachedMultiplayerSubEn);
            }
        });
    }

    private String getPlayerUsername() {
        if (mc.getUser() != null && mc.getUser().getName() != null && !mc.getUser().getName().isEmpty()) {
            return mc.getUser().getName();
        }
        return "del1very";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        closeCheck();
        mouseX = (int) (mouseX / scaleFix);
        mouseY = (int) (mouseY / scaleFix);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        alpha.update();

        MenuMusicManager.get().tick();

        renderOverlay(context);
    }

    public void renderOverlay(GuiGraphicsExtractor context) {
        float targetScale = 2F;
        float currentScale = (float) mc.getWindow().getGuiScale();
        scaleFix = targetScale / currentScale;

        int screenWidth  = (int) (mc.getWindow().getGuiScaledWidth()  / scaleFix);
        int screenHeight = (int) (mc.getWindow().getGuiScaledHeight() / scaleFix);

        if (context != null) context.pose().pushMatrix();
        Render2D.beginOverlay();

        float alphaVal = this.alpha.get();

        // 1. Fullscreen background texture with proportional cover
        RenderUtil.Render2D.rect(0, 0, screenWidth, screenHeight, ColorUtil.getColor(6, 8, 12, 1F));
        RenderUtil.Images.textureCover(BG_TEX, 0, 0, screenWidth, screenHeight, ColorUtil.getColor(240, 245, 255, alphaVal));
        Draw.flush();

        // Atmospheric background darkening and cinematic vignette
        Draw.rect(0, 0, screenWidth, screenHeight, ColorUtil.getColor(5, 8, 14, (int) (45 * alphaVal)));

        // Seamless fullscreen vertical gradient from top to bottom (no horizontal cutoff lines)
        int topFade = ColorUtil.getColor(3, 5, 8, (int) (45 * alphaVal));
        int botFade = ColorUtil.getColor(3, 5, 8, (int) (95 * alphaVal));
        Draw.gradientRect(0, 0, screenWidth, screenHeight,
                new int[]{topFade, topFade, botFade, botFade}, 0F);

        ScreenBlur.capture(2);

        // Center Greeting Header & Cards positioning
        float appearOffset = (1F - alphaVal) * 24F;
        float cardH = 162F;
        float cardsY = screenHeight * 0.5F - cardH / 2F + 14F + appearOffset;

        float headerY = cardsY - 38F;
        drawGreetingHeader(screenWidth, headerY, alphaVal);

        // Hero Cards (Singleplayer, Multiplayer, Accounts)
        for (HeroCard card : heroCards) {
            card.update(lastMouseX, lastMouseY);
        }
        drawHeroCards(screenWidth, cardsY, alphaVal);

        // Bottom Action Pills (Settings, Exit)
        for (BottomPill pill : bottomPills) {
            pill.update(lastMouseX, lastMouseY);
        }
        drawBottomPills(screenWidth, cardsY, cardH, alphaVal);

        // Top-left branding (Logo + "Exclusive")
        drawTopLeftBranding(alphaVal);

        Render2D.endOverlay();
        if (context != null) context.pose().popMatrix();
    }

    private void drawTopLeftBranding(float alphaVal) {
        float x = 14F;
        float y = 12F;
        float logoSize = 13.5F;

        // Logo
        RenderUtil.Images.texture(LOGO_TEX, x, y, logoSize, logoSize, ColorUtil.getColor(255, 255, 255, alphaVal));
        Draw.flush();

        // "Exclusive" text
        float textX = x + logoSize + 5F;
        float textY = y + logoSize / 2F - 3.8F;
        float fontSize = 8.8F;

        int shadowCol = ColorUtil.getColor(0, 0, 0, (int) (180 * alphaVal));
        int textCol = ColorUtil.getColor(255, 255, 255, (int) (245 * alphaVal));

        Fonts.sf_bold.draw("Exclusive", textX + 0.6F, textY + 0.6F, fontSize, shadowCol);
        Fonts.sf_bold.draw("Exclusive", textX, textY, fontSize, textCol);
    }

    private void drawGreetingHeader(int screenWidth, float y, float alphaVal) {
        String username = getPlayerUsername();
        String title = Lang.pick("С возвращением, " + username, "Welcome back, " + username);
        String sub = Lang.pick("Выбери, с чего начать", "Choose where to start");

        float titleSize = 11.5F;
        float subSize = 5.8F;

        int titleColor = ColorUtil.getColor(255, 255, 255, alphaVal * 0.98F);
        Fonts.sf_bold.drawCentered(title, screenWidth / 2F, y, titleSize, titleColor);

        int subColor = ColorUtil.getColor(200, 215, 235, alphaVal * 0.85F);
        Fonts.sf_medium.drawCentered(sub, screenWidth / 2F, y + 16.5F, subSize, subColor);
    }

    private void drawHeroCards(int screenWidth, float y, float alphaVal) {
        float cardW = 126F;
        float cardH = 162F;
        float gap = 12F;
        float totalW = 3 * cardW + 2 * gap;

        float startX = screenWidth / 2F - totalW / 2F;

        float currentX = startX;
        for (HeroCard card : heroCards) {
            card.draw(currentX, y, cardW, cardH, alphaVal);
            currentX += cardW + gap;
        }
    }

    private void drawBottomPills(int screenWidth, float cardsY, float cardH, float alphaVal) {
        float y = cardsY + cardH + 16F;

        float gap = 8F;
        float totalW = 0;
        for (BottomPill pill : bottomPills) {
            totalW += pill.calculateWidth() + gap;
        }
        totalW -= gap;

        float x = screenWidth / 2F - totalW / 2F;
        for (BottomPill pill : bottomPills) {
            float w = pill.calculateWidth();
            pill.draw(x, y, w, 18F, alphaVal);
            x += w + gap;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        float mouseX = (float) (click.x() / scaleFix);
        float mouseY = (float) (click.y() / scaleFix);
        int button = click.button();

        if (button == 0) {
            // 1. Check if the active action button was clicked
            for (HeroCard card : heroCards) {
                if (card.isSelected() && card.isButtonHovered()) {
                    card.onClick();
                    return true;
                }
            }

            // 2. Check if a card itself was clicked to select it
            for (HeroCard card : heroCards) {
                if (card.isHovered()) {
                    for (HeroCard c : heroCards) {
                        c.setSelected(c == card);
                    }
                    return true;
                }
            }

            // 3. Bottom pills
            for (BottomPill pill : bottomPills) {
                if (pill.isHovered()) {
                    pill.onClick();
                    return true;
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        return super.mouseReleased(click);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean shouldCloseOnEsc() {
        if (!exit) {
            exit = false;
        }
        return false;
    }

    @Override
    public void removed() {
        MenuMusicManager.get().stop();
        super.removed();
    }

    private void closeCheck() {
        if (exit && alpha.isFinished()) {
            MenuMusicManager.get().stop();
            onClose();
            alpha.run(0, 0.4F, Easings.SINE_OUT);
            exit = false;
        }
    }

    private static class HeroCard {
        private final Identifier texture;
        private final String titleRu, titleEn;
        private String subRu, subEn;
        private final String icon;
        private final String btnTextRu, btnTextEn;
        private final Runnable action;

        private final Animation hoverAnim = new Animation();
        private final Animation selectAnim = new Animation();
        private final Animation btnHoverAnim = new Animation();
        private boolean selected;
        private boolean hovered;
        private boolean btnHovered;
        private float lastX, lastY, lastW, lastH;
        private float lastBtnX = -1000, lastBtnY = -1000, lastBtnW, lastBtnH;

        public void setSubtitles(String subRu, String subEn) {
            this.subRu = subRu;
            this.subEn = subEn;
        }

        public HeroCard(Identifier texture, String titleRu, String titleEn,
                        String subRu, String subEn, String icon,
                        String btnTextRu, String btnTextEn,
                        boolean initialSelected, Runnable action) {
            this.texture = texture;
            this.titleRu = titleRu;
            this.titleEn = titleEn;
            this.subRu = subRu;
            this.subEn = subEn;
            this.icon = icon;
            this.btnTextRu = btnTextRu;
            this.btnTextEn = btnTextEn;
            this.selected = initialSelected;
            this.action = action;
            this.hoverAnim.set(0);
            this.selectAnim.set(initialSelected ? 1 : 0);
            this.btnHoverAnim.set(0);
        }

        public void update(double mouseX, double mouseY) {
            hovered = MathUtil.isHovered((float) mouseX, (float) mouseY, lastX, lastY, lastW, lastH);
            hoverAnim.update();
            hoverAnim.run(hovered ? 1 : 0, 0.22F, Easings.CUBIC_OUT);

            selectAnim.update();
            selectAnim.run(selected ? 1 : 0, 0.25F, Easings.CUBIC_OUT);

            if (selectAnim.get() > 0.1F) {
                btnHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, lastBtnX, lastBtnY, lastBtnW, lastBtnH);
            } else {
                btnHovered = false;
            }
            btnHoverAnim.update();
            btnHoverAnim.run(btnHovered ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        }

        public boolean isHovered() {
            return hovered;
        }

        public boolean isSelected() {
            return selected;
        }

        public void setSelected(boolean selected) {
            this.selected = selected;
        }

        public boolean isButtonHovered() {
            return btnHovered && selectAnim.get() > 0.35F;
        }

        public void onClick() {
            if (action != null) action.run();
        }

        public void draw(float x, float y, float width, float height, float globalAlpha) {
            float hp = hoverAnim.get();
            float sp = selectAnim.get();
            float btnHp = btnHoverAnim.get();

            // Smooth scale expansion on hover instead of lifting upwards
            float scale = 1.0F + 0.035F * hp;
            float drawW = width * scale;
            float drawH = height * scale;
            float drawX = x - (drawW - width) / 2F;
            float drawY = y - (drawH - height) / 2F;

            lastX = drawX;
            lastY = drawY;
            lastW = drawW;
            lastH = drawH;

            float radius = 8F;

            int a = (int) (255 * globalAlpha);

            // 1. Texture background
            if (texture != null) {
                int texTint = ColorUtil.getColor(235, 240, 250, a);
                RenderUtil.Images.textureCover(texture, drawX, drawY, drawW, drawH, radius, texTint);
                Draw.flush();
            }

            // 2. Full-card subtle dark tint overlay
            Draw.rect(drawX, drawY, drawW, drawH, ColorUtil.getColor(5, 8, 14, (int) (18 * globalAlpha)), radius);

            // 3. Seamless full-card vertical gradient (transparent at top, gently darkening towards bottom)
            int transparent = ColorUtil.getColor(0, 0, 0, 0);
            int darkBottom = ColorUtil.getColor(4, 6, 10, (int) ((130 + 35 * sp) * globalAlpha));
            Draw.gradientRect(drawX, drawY, drawW, drawH,
                    new int[]{transparent, transparent, darkBottom, darkBottom}, radius);

            // 5. Card outline
            int outlineCol = ColorUtil.getColor(125, 180, 255, (int) ((0.08F + 0.32F * sp + 0.18F * hp) * a));
            Draw.outline(drawX, drawY, drawW, drawH, 0.75F, outlineCol, radius);

            float contentPadX = 11F;

            // Smooth vertical shift when selected to make room for button
            float shiftY = sp * 22F;

            // Icon squircle badge
            float iconBadgeSize = 17F;
            float iconBadgeX = drawX + contentPadX;
            float iconBadgeY = drawY + drawH - 46F - shiftY;

            if (sp > 0.01F) {
                // Blue accent squircle when selected
                Draw.rect(iconBadgeX, iconBadgeY, iconBadgeSize, iconBadgeSize,
                        ColorUtil.getColor(85, 150, 255, (int) (240 * sp * globalAlpha)), 4F);
            }
            if (sp < 0.99F) {
                // Frosted grey glass squircle when unselected (without outline)
                Draw.blur(iconBadgeX, iconBadgeY, iconBadgeSize, iconBadgeSize, globalAlpha * (1F - sp), 4F,
                        ColorUtil.getColor(160, 175, 195, (int) (65 * (1F - sp) * globalAlpha)));
            }
            Fonts.icon.drawCentered(icon, iconBadgeX + iconBadgeSize / 2F, iconBadgeY + iconBadgeSize / 2F - 2.0F,
                    6.2F, ColorUtil.getColor(255, 255, 255, a));

            // Title (with subtle shadow for 100% crisp visibility)
            float titleY = drawY + drawH - 25F - shiftY;
            String titleText = Lang.pick(titleRu, titleEn);
            int titleShadowCol = ColorUtil.getColor(0, 0, 0, (int) (190 * globalAlpha));
            int titleCol = ColorUtil.getColor(255, 255, 255, a);
            Fonts.sf_bold.draw(titleText, drawX + contentPadX + 0.6F, titleY + 0.6F, 8.6F, titleShadowCol);
            Fonts.sf_bold.draw(titleText, drawX + contentPadX, titleY, 8.6F, titleCol);

            // Subtitle (crisp bright font with shadow)
            float subY = drawY + drawH - 13F - shiftY;
            String subText = Lang.pick(subRu, subEn);
            int subShadowCol = ColorUtil.getColor(0, 0, 0, (int) (190 * globalAlpha));
            int subCol = ColorUtil.getColor(225, 235, 248, (int) (245 * globalAlpha));
            Fonts.sf_medium.draw(subText, drawX + contentPadX + 0.5F, subY + 0.5F, 5.8F, subShadowCol);
            Fonts.sf_medium.draw(subText, drawX + contentPadX, subY, 5.8F, subCol);

            // Action Button ("Играть →") smoothly slides and fades in on selection
            if (sp > 0.01F) {
                float btnPad = 8F;
                float btnX = drawX + btnPad;
                float btnW = drawW - btnPad * 2F;
                float btnH = 15.5F;
                float btnSlide = (1F - sp) * 6F;
                float btnY = drawY + drawH - btnH - 7F + btnSlide;
                float btnRadius = 5.0F;

                lastBtnX = btnX;
                lastBtnY = btnY;
                lastBtnW = btnW;
                lastBtnH = btnH;

                int btnA = (int) (255 * sp * globalAlpha);
                int btnBgCol = ColorUtil.getColor(142, 192, 255, btnA);
                Draw.rect(btnX, btnY, btnW, btnH, btnBgCol, btnRadius);

                // Button Glow on hover
                if (btnHp > 0.01F) {
                    Draw.glow(btnX, btnY, btnW, btnH,
                            ColorUtil.getColor(140, 190, 255, (int) (0.35F * btnHp * sp * globalAlpha)), btnRadius, 4F, 1F);
                }

                String btnLabel = Lang.pick(btnTextRu, btnTextEn);
                int btnTextCol = ColorUtil.getColor(14, 24, 46, btnA);
                Fonts.sf_bold.drawCentered(btnLabel, btnX + btnW / 2F, btnY + btnH / 2F - 3.4F, 6.4F, btnTextCol);
            } else {
                lastBtnX = -1000;
                lastBtnY = -1000;
                lastBtnW = 0;
                lastBtnH = 0;
            }
        }
    }

    private static class BottomPill {
        private static final float PAD_X = 7.5F;
        private static final float ICON_GAP = 4.5F;

        private final String textRu, textEn;
        private final String icon;
        private final boolean danger;
        private final Runnable action;

        private final Animation hoverAnim = new Animation();
        private boolean hovered;
        private float lastX, lastY, lastW, lastH;

        public BottomPill(String textRu, String textEn, String icon, boolean danger, Runnable action) {
            this.textRu = textRu;
            this.textEn = textEn;
            this.icon = icon;
            this.danger = danger;
            this.action = action;
            this.hoverAnim.set(0);
        }

        public void update(double mouseX, double mouseY) {
            hovered = MathUtil.isHovered((float) mouseX, (float) mouseY, lastX, lastY, lastW, lastH);
            hoverAnim.update();
            hoverAnim.run(hovered ? 1 : 0, 0.18F, Easings.QUAD_OUT);
        }

        public boolean isHovered() {
            return hovered;
        }

        public void onClick() {
            if (action != null) action.run();
        }

        public float calculateWidth() {
            String label = Lang.pick(textRu, textEn);
            float textW = Fonts.sf_medium.getWidth(label, 6.2F);
            float iconW = Fonts.icon.getWidth(icon, 5.8F);
            return PAD_X + iconW + ICON_GAP + textW + PAD_X;
        }

        public void draw(float x, float y, float width, float height, float globalAlpha) {
            lastX = x;
            lastY = y;
            lastW = width;
            lastH = height;

            float hp = hoverAnim.get();
            float radius = 5.5F;

            String label = Lang.pick(textRu, textEn);
            float iconW = Fonts.icon.getWidth(icon, 5.8F);
            float iconX = x + PAD_X;
            float textX = iconX + iconW + ICON_GAP;

            if (danger) {
                if (hp > 0.01F) {
                    Draw.glow(x, y, width, height,
                            ColorUtil.getColor(245, 75, 130, globalAlpha * hp * 0.30F), radius, 3F, 1F);
                }

                Draw.blur(x, y, width, height, globalAlpha, radius,
                        ColorUtil.getColor(205, 50, 105, globalAlpha * (0.65F + 0.18F * hp)));

                int iconCol = ColorUtil.getColor(255, 255, 255, globalAlpha * (0.95F + 0.05F * hp));
                Fonts.icon.draw(icon, iconX, y + height / 2F - 2.0F, 5.8F, iconCol);

                int textCol = ColorUtil.getColor(255, 255, 255, globalAlpha * (0.95F + 0.05F * hp));
                Fonts.sf_medium.draw(label, textX, y + height / 2F - 3.3F, 6.2F, textCol);
            } else {
                if (hp > 0.01F) {
                    Draw.glow(x, y, width, height,
                            ColorUtil.getColor(255, 255, 255, globalAlpha * hp * 0.12F), radius, 3F, 1F);
                }

                Draw.blur(x, y, width, height, globalAlpha, radius,
                        ColorUtil.getColor(16, 20, 28, globalAlpha * (0.50F + 0.15F * hp)));

                int iconCol = ColorUtil.getColor(200, 215, 235, globalAlpha * (0.75F + 0.25F * hp));
                Fonts.icon.draw(icon, iconX, y + height / 2F - 2.0F, 5.8F, iconCol);

                int textCol = ColorUtil.getColor(235, 240, 250, globalAlpha * (0.85F + 0.15F * hp));
                Fonts.sf_medium.draw(label, textX, y + height / 2F - 3.3F, 6.2F, textCol);
            }
        }
    }
}