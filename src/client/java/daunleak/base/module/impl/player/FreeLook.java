package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.FreeLookUtil;
import daunleak.base.module.impl.combat.AttackAura;
import net.minecraft.client.CameraType;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.utils.math.InputCodes;

@ModuleInfo(
        name = "Free Look",
        desc = "Свободный обзор камеры",
        category = Category.PLAYER
)
public class FreeLook extends Module {

    public ModeSetting type = new ModeSetting(this, "Режим", "Зажать", "Нажать");

    public BindSetting bind = new BindSetting(this, "Клавиша", -1);

    private boolean looking;

    @Override
    public void onDisable() {

        if (looking) stopLook();
    }

    @EventHandler
    public void onKey(EventKey event) {
        int key = bind.get();
        if (key <= 0 || event.getKey() != key) return;

        if (type.is("Нажать")) {

            if (looking) stopLook(); else startLook();
        } else if (!looking) {

            startLook();
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        int key = bind.get();
        if (key <= 0) {
            if (looking) stopLook();
            return;
        }

        if (type.is("Зажать")) {
            boolean down = mc.getWindow() != null
                    && InputCodes.getKeyState(mc.getWindow().handle(), key) == InputCodes.PRESS;
            if (down && !looking) startLook();
            else if (!down && looking) stopLook();
        }

        if (looking) FreeLookUtil.active = true;
    }

    private void startLook() {
        if (mc.player == null) return;
        looking = true;

        FreeLookUtil.freeYaw = mc.player.getYRot();
        FreeLookUtil.freePitch = mc.player.getXRot();

        FreeLookUtil.forced = true;
        FreeLookUtil.active = true;

        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    private void stopLook() {
        looking = false;
        FreeLookUtil.forced = false;

        AttackAura aura = AttackAura.get();
        if (aura == null || !aura.isEnabled()) {
            FreeLookUtil.active = false;
        }

        if (mc.options != null) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }
}
