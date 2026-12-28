package daunleak.base.screen;

import com.mojang.authlib.GameProfile;
import daunleak.base.utils.math.InputCodes;
import daunleak.base.Client;
import daunleak.base.lang.Lang;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.preview.ModulePreview;
import daunleak.base.module.api.preview.PreviewContext;
import daunleak.base.module.api.preview.PreviewSettings;
import daunleak.base.screen.editor.EditorButton;
import daunleak.base.screen.editor.EditorWidgets;
import daunleak.base.screen.editor.OverlayEditor;
import daunleak.base.screen.editor.Rect;
import daunleak.base.screen.editor.SettingsPanel;
import daunleak.base.utils.animation.Animation;
import daunleak.base.utils.animation.Easings;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;

import java.util.UUID;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static daunleak.base.screen.editor.EditorTheme.PANEL_W;
import static daunleak.base.screen.editor.EditorTheme.ROW_H;

public final class PreviewEditor implements OverlayEditor, IMinecraft {

    private static final PreviewEditor INSTANCE = new PreviewEditor();

    private static final UUID DUMMY_UUID = UUID.fromString("32d0a964-137a-2c03-7cc9-df6700000101");
    private static final String DUMMY_NAME = "NIGHT_PREVIEW";

    private final EditorWidgets widgets = new EditorWidgets();
    private final SettingsPanel panel = new SettingsPanel();
    private final PreviewContext context = new PreviewContext();

    private final EditorButton saveButton = new EditorButton("Выйти и сохранить", true);
    private final EditorButton spawnButton = new EditorButton("Показать сейчас", false);

    private final Animation visibility = new Animation();

    private boolean active;
    private Module module;
    private ModulePreview preview;
    private boolean restoreEnabled;

    private RemotePlayer dummy;
    private long nextSpawnAt;

    private boolean freeCamera;
    private Rect freeCameraBounds = Rect.EMPTY;
    private boolean draggingCamera;
    private float lastCameraMouseX;
    private float lastCameraMouseY;

    private Vec3 frozenOrigin;
    private double frozenForwardX;
    private double frozenForwardZ;
    private float frozenFacingYaw;

    private PreviewEditor() {
    }

    public static PreviewEditor getInstance() {
        return INSTANCE;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    public boolean isEditing(Module candidate) {
        return active && module == candidate;
    }

    public Module module() {
        return module;
    }

    public void open(Module target) {
        if (!(target instanceof ModulePreview modulePreview)) return;
        if (active) deactivate();

        active = true;
        module = target;
        preview = modulePreview;

        restoreEnabled = target.isEnabled();
        if (!target.isEnabled()) target.setEnabled(true, false);

        context.reset();
        panel.reset();
        panel.unplace();
        setFreeCamera(false);

        updateAnchor();
        if (modulePreview.previewNeedsDummy()) spawnDummy();
        context.setDummy(dummy);
        modulePreview.previewStart(context);

        nextSpawnAt = System.currentTimeMillis() + 250L;
        visibility.set(0);
        visibility.run(1, 0.24F, Easings.EXPO_OUT);
    }

    @Override
    public void saveAndExit() {
        if (!active) return;
        if (Client.get() != null && Client.get().configManager() != null) {
            Client.get().configManager().autoSave();
        }
        deactivate();
    }

    @Override
    public void closeFromMenuRemoval() {
        saveAndExit();
    }

    private void deactivate() {
        if (preview != null) preview.previewStop();
        setFreeCamera(false);
        removeDummy();

        if (module != null && module.isEnabled() != restoreEnabled) {
            module.setEnabled(restoreEnabled, false);
        }

        panel.releaseDrag();
        panel.closePickers();

        active = false;
        module = null;
        preview = null;
        context.reset();
    }

    private void spawnDummy() {
        if (mc.level == null || mc.player == null) return;

        removeDummy();

        RemotePlayer entity =
                new RemotePlayer(mc.level, new GameProfile(DUMMY_UUID, DUMMY_NAME));

        Vec3 anchor = context.anchor();
        entity.snapTo(anchor.x, anchor.y, anchor.z, facingYaw(), 0F);
        entity.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        entity.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        entity.setHealth(20F);
        entity.setAbsorptionAmount(0F);

        mc.level.addEntity(entity);
        dummy = entity;
        context.setDummy(entity);
    }

    private void removeDummy() {
        if (dummy != null) {
            dummy.discard();
            dummy = null;
        }
        context.setDummy(null);
    }

    private float facingYaw() {
        if (frozenOrigin != null) return frozenFacingYaw;
        return mc.player == null ? 0F : Mth.wrapDegrees(mc.player.getYRot() + 180F);
    }

    private void updateAnchor() {
        if (module == null || preview == null || mc.player == null) return;

        PreviewSettings settings = preview.previewSettings();
        float distance = settings.distance(4F);
        float height = settings.height(0F);

        Vec3 origin = frozenOrigin != null ? frozenOrigin : mc.player.position();
        double forwardX;
        double forwardZ;

        if (frozenOrigin != null) {
            forwardX = frozenForwardX;
            forwardZ = frozenForwardZ;
        } else {
            double rad = Math.toRadians(mc.player.getYRot());
            forwardX = -Math.sin(rad);
            forwardZ = Math.cos(rad);
        }

        context.setDistance(distance);
        context.setHeight(height);
        context.setAnchor(new Vec3(
                origin.x + forwardX * distance,
                origin.y + height,
                origin.z + forwardZ * distance
        ));
    }

    private void setFreeCamera(boolean enabled) {
        freeCamera = enabled;
        draggingCamera = false;

        if (!enabled || mc.player == null) {
            frozenOrigin = null;
            return;
        }

        double rad = Math.toRadians(mc.player.getYRot());
        frozenOrigin = mc.player.position();
        frozenForwardX = -Math.sin(rad);
        frozenForwardZ = Math.cos(rad);
        frozenFacingYaw = Mth.wrapDegrees(mc.player.getYRot() + 180F);
    }

    private void rotateCamera(float mouseX, float mouseY) {
        if (mc.player == null) return;

        float dx = (mouseX - lastCameraMouseX) * 0.6F;
        float dy = (mouseY - lastCameraMouseY) * 0.6F;
        lastCameraMouseX = mouseX;
        lastCameraMouseY = mouseY;

        float yaw = mc.player.getYRot() + dx;
        float pitch = Mth.clamp(mc.player.getXRot() + dy, -90F, 90F);

        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
    }

    private void updatePreview() {
        if (!active || preview == null) return;
        if (mc.level == null || mc.player == null) return;

        updateAnchor();

        if (preview.previewNeedsDummy()) {
            if (dummy == null || dummy.isRemoved()) {
                spawnDummy();
            } else if (!preview.previewControlsDummy()) {
                Vec3 anchor = context.anchor();

                dummy.setPos(anchor.x, anchor.y, anchor.z);
                float yaw = facingYaw();
                dummy.setYRot(yaw);
                dummy.setYBodyRot(yaw);
                dummy.setYHeadRot(yaw);
                dummy.setXRot(0F);
            }
        }

        preview.previewTick(context);

        if (!preview.previewSettings().repeats()) return;

        long now = System.currentTimeMillis();
        if (now >= nextSpawnAt) {
            preview.previewSpawn(context);
            context.nextPhase();
            nextSpawnAt = now + Math.max(200L, preview.previewSettings().intervalMs());
        }
    }

    @Override
    public void render(float width, float height, float mouseX, float mouseY, float parentAlpha) {
        if (!active || module == null) return;

        widgets.setMouse(mouseX, mouseY);
        updatePreview();

        panel.layout(module, module.getBigName(), width - PANEL_W - 16F, 14F, width, height, widgets);

        boolean repeats = preview.previewSettings().repeats();

        layoutButtons(width, height, repeats);
        saveButton.update(mouseX, mouseY);
        if (repeats) spawnButton.update(mouseX, mouseY);

        visibility.update();
        float alpha = visibility.get() * parentAlpha;

        drawBand(0F, 0F, width, 62F, alpha, true);
        drawBand(0F, height - 62F, width, 62F, alpha, false);

        Client.get().render2D().flushAll();

        Fonts.gt_regular.drawCentered(Lang.tr("Предпоказ") + " — " + module.getBigName(),
                width / 2F, 16F, 8F, ColorUtil.getColor(240, alpha));
        Fonts.gt_regular.drawCentered(
                Lang.tr(repeats ? "Эффект повторяется сам — крутите настройки справа"
                        : "Эффект виден постоянно — крутите настройки справа"),
                width / 2F, 29F, 6F, ColorUtil.getColor(255, alpha * 0.45F));
        Fonts.gt_regular.drawCentered(
                Lang.tr(freeCamera ? "Тащите по пустому месту, чтобы осмотреться"
                        : "Настройки предпоказа — в самом низу панели") + "   •   " + Lang.tr("Esc — выйти"),
                width / 2F, 39F, 5.5F, ColorUtil.getColor(255, alpha * 0.3F));

        widgets.drawToggleRow(freeCameraBounds, Lang.tr("Свободная камера"), freeCamera,
                "preview:freecamera", alpha);

        if (repeats) widgets.drawButton(spawnButton, alpha);
        widgets.drawButton(saveButton, alpha);

        panel.draw(widgets, alpha);
    }

    private void drawBand(float x, float y, float width, float height, float alpha, boolean fadeDown) {
        int solid = ColorUtil.getColor(0, 0.55F * alpha);
        int clear = ColorUtil.getColor(0, 0F);
        int top = fadeDown ? solid : clear;
        int bottom = fadeDown ? clear : solid;
        RenderUtil.Render2D.gradientRect(x, y, width, height, new int[]{top, top, bottom, bottom}, 0);
    }

    private void layoutButtons(float width, float height, boolean repeats) {
        float buttonH = 18F;
        float saveW = 120F;
        float spawnW = 118F;
        float bottomY = height - 30F;

        saveButton.set(width / 2F - saveW / 2F, bottomY, saveW, buttonH);
        spawnButton.set(width / 2F - spawnW / 2F, bottomY - 24F, spawnW, repeats ? buttonH : 0F);

        float rowY = bottomY - 24F - (repeats ? 22F : 0F);
        freeCameraBounds = new Rect(width / 2F - 80F, rowY, 160F, ROW_H);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!active) return false;

        if (button == InputCodes.MOUSE_BUTTON_LEFT || button == InputCodes.MOUSE_BUTTON_RIGHT) {
            if (panel.handleClick(mouseX, mouseY, button)) return true;
        }

        if (button == InputCodes.MOUSE_BUTTON_LEFT) {
            if (freeCameraBounds.contains(mouseX, mouseY)) {
                setFreeCamera(!freeCamera);
            } else if (saveButton.contains(mouseX, mouseY)) {
                saveButton.press();
                saveAndExit();
            } else if (spawnButton.contains(mouseX, mouseY)) {
                spawnButton.press();
                spawnNow();
            }
        }

        return true;
    }

    private boolean overControls(float mouseX, float mouseY) {
        return panel.bounds().contains(mouseX, mouseY)
                || freeCameraBounds.contains(mouseX, mouseY)
                || saveButton.contains(mouseX, mouseY)
                || spawnButton.contains(mouseX, mouseY);
    }

    private void spawnNow() {
        if (preview == null || mc.player == null) return;
        if (!preview.previewSettings().repeats()) return;
        updateAnchor();
        preview.previewSpawn(context);
        context.nextPhase();
        nextSpawnAt = System.currentTimeMillis() + Math.max(200L, preview.previewSettings().intervalMs());
    }

    @Override
    public boolean mouseReleased(int button) {
        if (!active) return false;
        if (button == InputCodes.MOUSE_BUTTON_LEFT) {
            panel.releaseDrag();
            draggingCamera = false;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double verticalAmount) {
        if (!active) return false;
        panel.handleScroll(mouseX, mouseY, verticalAmount);
        return true;
    }

    @Override
    public void rawMouseButton(float mouseX, float mouseY, int button, boolean pressed) {
        if (!active) return;

        if (!pressed) {
            if (button == InputCodes.MOUSE_BUTTON_LEFT) {
                panel.releaseDrag();
                draggingCamera = false;
            }
            return;
        }

        if (freeCamera && button == InputCodes.MOUSE_BUTTON_LEFT && !overControls(mouseX, mouseY)) {
            draggingCamera = true;
            lastCameraMouseX = mouseX;
            lastCameraMouseY = mouseY;
        }
    }

    @Override
    public void rawMouseMoved(float mouseX, float mouseY) {
        if (!active) return;
        if (panel.rawMouseMoved(mouseX, mouseY)) return;

        if (draggingCamera) rotateCamera(mouseX, mouseY);
    }

    public Rect panelBounds() {
        return panel.bounds();
    }
}
