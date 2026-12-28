package daunleak.base.display.interfaceimpl;

import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.math.MathHelper;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.MediaTextureUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import daunleak.base.utils.taskript.StopWatch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MusicHud implements element {

    private static final MediaInfo EMPTY = new MediaInfo("Нет трека", "Неизвестный исполнитель", new byte[0], 0, 0, false);
    private static final MediaInfo PREVIEW = new MediaInfo("Example Track", "Example Artist", new byte[0], 180, 45, true);

    private ExecutorService executor;

    private synchronized ExecutorService executor() {
        if (executor == null || executor.isShutdown()) {
            executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "white-media-hud");
                t.setDaemon(true);
                return t;
            });
        }
        return executor;
    }

    private final StopWatch lastMedia = new StopWatch();
    private final Animation openAnimation = new Animation();
    private final List<MusicParticle> particles = new ArrayList<>();
    private long lastParticleSpawn = 0;

    private volatile MediaInfo mediaInfo = EMPTY;
    private volatile IMediaSession session;

    private float progressWidth;
    private float playX, playY, playW, playH;
    private float prevX, prevY, prevW, prevH;
    private float nextX, nextY, nextW, nextH;

    public void onTick() {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (mc.player.age % 5 != 0) {
            return;
        }

        executor().submit(() -> {
            try {
                IMediaSession current = MediaPlayerInfo.Instance.getMediaSessions().stream()
                        .max(Comparator.comparingInt(s -> s.getMedia().getPlaying() ? 1 : 0))
                        .orElse(null);

                session = current;
                if (current == null) {
                    return;
                }

                MediaInfo info = current.getMedia();
                if (info.getTitle().isEmpty() && info.getArtist().isEmpty()) {
                    return;
                }

                mediaInfo = info;
                lastMedia.reset();
                MediaTextureUtil.updateArtwork(info.getArtworkPng());
            } catch (Throwable ignored) {
            }
        });
    }

    public boolean onMouseClick(MousePressEvent event) {
        if (event.getButton() == 1) {
            return false;
        }

        if (event.getAction() != 1 || event.getButton() != 0) {
            return false;
        }
        if (openAnimation.get() <= 0.01f) {
            return false;
        }

        double mx = event.getMouseX();
        double my = event.getMouseY();

        IMediaSession active = session;
        if (active == null) {
            return false;
        }

        if (inRect(mx, my, prevX, prevY, prevW, prevH)) {
            active.previous();
            return true;
        }
        if (inRect(mx, my, playX, playY, playW, playH)) {
            active.playPause();
            return true;
        }
        if (inRect(mx, my, nextX, nextY, nextW, nextH)) {
            active.next();
            return true;
        }
        return false;
    }

    @Override
    public void onRender(DragSetting dragSetting, InterFace interFace) {
        boolean hasMedia = !lastMedia.finished(2000);
        boolean chatOpen = mc.currentScreen instanceof ChatScreen;
        boolean visible = hasMedia || chatOpen;

        openAnimation.update();
        openAnimation.run(visible ? 1 : 0, 0.14f, Easings.QUAD_OUT, true);
        float alpha = openAnimation.get();
        if (!visible && alpha <= 0.01f) {
            dragSetting.active = false;
            particles.clear();
            return;
        }

        dragSetting.active = true;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.0F;

        float RADIUS = 5.5F * S;
        float WIDTH = 92.0F * S;

        MediaInfo info = hasMedia ? mediaInfo : PREVIEW;
        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        float blurStrength = InterFace.getInstance().musicBlurValue;
        float musicAlpha = InterFace.getInstance().musicAlphaValue;
        float totalAlpha = alpha * musicAlpha;

        Font font = Fonts.sf_bold;
        Font mediumFont = Fonts.sf_medium;
        Font iconFont = Fonts.icon;

        int hudColor = ThemeColor.getHudColor();
        int themeColor = ColorUtil.replAlpha(hudColor, alpha);

        // Размеры контента
        float ART_SIZE = 18.0F * S;
        float ART_RADIUS = 3.5F * S;
        float titleSize = 5.2F * S;
        float artistSize = 4.5F * S;
        float timeSize = 4.2F * S;

        float padX = 4.5F * S;
        float padY = 4.0F * S;

        float artX = x + padX;
        float artY = y + padY;

        float textX = artX + ART_SIZE + 4.0F * S;
        float textW = x + WIDTH - padX - textX;

        float barY = artY + ART_SIZE + 3.5F * S;
        float barH = 2.8F * S;
        float barX = x + padX;
        float barW = WIDTH - padX * 2.0F;
        float barRadius = barH / 2F;

        float labelY = barY + barH + 1.8F * S;
        float controlsY = labelY + timeSize + 2.0F * S;
        float controlsH = 8.5F * S;

        float totalHeight = (controlsY + controlsH + padY) - y;

        dragSetting.size.set(WIDTH, totalHeight);

        // 1. Фоновая панель в стиле TargetHud
        int cardBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55F * totalAlpha);
        RenderUtil.Render2D.glow(x, y, WIDTH, totalHeight, ColorUtil.getColor(0, 0.18F * totalAlpha), RADIUS, 12, 1);
        if (blurStrength > 0.01F) {
            RenderUtil.Blur.blur(x, y, WIDTH, totalHeight, alpha * blurStrength, RADIUS, cardBg);
        }
        RenderUtil.Render2D.rect(x, y, WIDTH, totalHeight, cardBg, RADIUS);
        RenderUtil.Render2D.outline(x, y, WIDTH, totalHeight, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalAlpha), RADIUS);

        // 2. Обложка трека
        if (hasMedia && MediaTextureUtil.hasArtwork()) {
            RenderUtil.Images.texture(
                    MediaTextureUtil.ARTWORK_ID,
                    artX, artY, ART_SIZE, ART_SIZE,
                    1f, ART_RADIUS,
                    ColorUtil.getColor(255, alpha)
            );
        } else {
            RenderUtil.Render2D.rect(
                    artX, artY, ART_SIZE, ART_SIZE,
                    ColorUtil.getColor(255, 255, 255, (int) (14 * alpha)),
                    ART_RADIUS
            );
            RenderUtil.Render2D.outline(
                    artX, artY, ART_SIZE, ART_SIZE,
                    0.5F * S, ThemeColor.getHudOutline(0.25F * totalAlpha),
                    ART_RADIUS
            );
            Fonts.Exclusive.drawCentered("E", artX + ART_SIZE / 2F, artY + 3.0F * S, 7.0F * S, themeColor);
        }

        // 3. Название трека и исполнитель
        String trackTitle = info.getTitle().isEmpty() ? "Нет трека" : info.getTitle();
        String trackArtist = info.getArtist().isEmpty() ? "Неизвестный исполнитель" : info.getArtist();

        Scissor.enable(textX, artY, textW, ART_SIZE);
        font.drawFadingText(trackTitle, textX, artY + 0.8F * S, textW, ThemeColor.getHudText(alpha), titleSize);
        mediumFont.drawFadingText(trackArtist, textX, artY + 9.0F * S, textW, ColorUtil.getColor(180, 180, 195, alpha * 0.85F), artistSize);
        Scissor.disable();

        // 4. Прогресс-бар в точном стиле хитбара TargetHud
        long duration = Math.max(1, info.getDuration());
        long position = MathHelper.clamp(info.getPosition(), 0, duration);
        String posText = formatDuration(position);
        String durText = formatDuration(duration);

        float targetProgress = barW * (position / (float) duration);
        progressWidth = MathHelper.lerp(0.18f, progressWidth, MathHelper.clamp(targetProgress, 0, barW));

        // Подложка бара
        RenderUtil.Render2D.rect(barX, barY, barW, barH, ColorUtil.getColor(255, 255, 255, (int) (22 * alpha)), barRadius);

        // Градиентное заполнение с glow в акцентный цвет темы
        if (progressWidth > 0.5f) {
            float capW = Math.max(barH, Math.min(progressWidth, barW));

            RenderUtil.Render2D.glow(barX, barY, capW, barH, ColorUtil.replAlpha(hudColor, 0.35F * alpha), barRadius, 6 * S, 1);

            int colEnd = ColorUtil.replAlpha(hudColor, alpha);
            int colStart = ColorUtil.multDark(colEnd, 0.75F);
            RenderUtil.Render2D.gradientRect(barX, barY, capW, barH,
                    new int[]{colStart, colEnd, colEnd, colStart}, barRadius);
        }

        // Лейблы времени
        mediumFont.draw(posText, barX, labelY, timeSize, ColorUtil.getColor(190, 190, 200, (int) (180 * alpha)));
        float durW = mediumFont.getWidth(durText, timeSize);
        mediumFont.draw(durText, barX + barW - durW, labelY, timeSize, ColorUtil.getColor(190, 190, 200, (int) (180 * alpha)));

        // 5. Кнопки управления
        float centerX = x + WIDTH / 2F;
        float controlSpacing = 10.0F * S;
        int controlColor = themeColor;
        int controlColorDim = ColorUtil.getColor(210, 210, 220, alpha * 0.85F);

        float btnSize = 8.5F * S;
        float sideBtnSize = 7.0F * S;

        prevW = sideBtnSize;
        prevH = sideBtnSize;
        prevX = centerX - controlSpacing - prevW / 2F;
        prevY = controlsY + (controlsH - prevH) / 2F;

        playW = btnSize;
        playH = btnSize;
        playX = centerX - playW / 2F;
        playY = controlsY + (controlsH - playH) / 2F;

        nextW = sideBtnSize;
        nextH = sideBtnSize;
        nextX = centerX + controlSpacing - nextW / 2F;
        nextY = controlsY + (controlsH - nextH) / 2F;

        // Фон кнопки Play
        int playBg = ColorUtil.getColor(255, 255, 255, (int) (14 * alpha));
        RenderUtil.Render2D.rect(playX, playY, playW, playH, playBg, playW / 2F);
        RenderUtil.Render2D.outline(playX, playY, playW, playH, 0.5F * S, ThemeColor.getHudOutline(0.35F * totalAlpha), playW / 2F);

        float iconSideSize = 3.5F * S;
        float iconPlaySize = 4.2F * S;

        iconFont.drawCentered("O", prevX + prevW / 2F, prevY + (prevH - iconSideSize) / 2F - 0.2F * S, iconSideSize, controlColorDim);
        iconFont.drawCentered(info.getPlaying() ? "V" : "M", playX + playW / 2F, playY + (playH - iconPlaySize) / 2F - 0.2F * S, iconPlaySize, controlColor);
        iconFont.drawCentered("N", nextX + nextW / 2F, nextY + (nextH - iconSideSize) / 2F - 0.2F * S, iconSideSize, controlColorDim);

        // 6. Парящие искры/частицы в цвет темы
        updateAndRenderParticles(x, y, WIDTH, totalHeight, alpha, S);
    }

    private void updateAndRenderParticles(float x, float y, float w, float h, float alpha, float S) {
        long now = System.currentTimeMillis();
        if (now - lastParticleSpawn > 110 && particles.size() < 10) {
            float px = x + 3F * S + (float) Math.random() * (w - 6F * S);
            float py = y + (float) Math.random() * h;
            float vx = ((float) Math.random() - 0.5F) * 0.22F * S;
            float vy = -((float) Math.random() * 0.45F + 0.15F) * S;
            float size = ((float) Math.random() * 1.5F + 0.9F) * S;
            float maxA = (float) Math.random() * 0.7F + 0.3F;
            particles.add(new MusicParticle(px, py, vx, vy, size, maxA));
            lastParticleSpawn = now;
        }

        Iterator<MusicParticle> it = particles.iterator();
        int baseColor = ThemeColor.getHudColor();

        while (it.hasNext()) {
            MusicParticle p = it.next();
            p.x += p.vx;
            p.y += p.vy;

            if (p.alpha < p.maxAlpha) {
                p.alpha = Math.min(p.maxAlpha, p.alpha + 0.04F);
            } else {
                p.maxAlpha -= 0.015F;
                p.alpha = Math.max(0F, p.maxAlpha);
            }

            if (p.alpha <= 0.01F || p.y < y - 10F * S) {
                it.remove();
                continue;
            }

            int pCol = ColorUtil.replAlpha(baseColor, p.alpha * alpha);
            RenderUtil.Render2D.rect(p.x, p.y, p.size, p.size, pCol, p.size / 2F);
        }
    }

    public synchronized void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
        }
        MediaTextureUtil.reset();
    }

    private static boolean inRect(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static String formatDuration(long seconds) {
        long mins = seconds / 60;
        long secs = seconds % 60;
        return String.format("%d:%02d", mins, secs);
    }

    private static class MusicParticle {
        float x, y, vx, vy, size, alpha, maxAlpha;
        MusicParticle(float x, float y, float vx, float vy, float size, float alpha) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.size = size; this.alpha = 0; this.maxAlpha = alpha;
        }
    }
}