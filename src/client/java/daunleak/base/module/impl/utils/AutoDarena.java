package daunleak.base.module.impl.utils;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.utils.other.TimerUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

@ModuleInfo(
        name = "Auto Darena",
        desc = "Фармит энд на фантайм",
        category = Category.OTHER
)
public class AutoDarena extends Module {

    private final TimerUtil timerUtil = new TimerUtil();
    private final BooleanSetting checkPlayers = new BooleanSetting(this, "Проверять игроков", true);
    private final SliderSetting checkRadius = new SliderSetting(this, "Радиус проверки", 10.0f, 5.0f, 50.0f, 1.0f);
    private boolean hasMessageSent = false;

    public AutoDarena() {
    }

    @Override
    public void onEnable() {
        hasMessageSent = false;
        timerUtil.reset();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        hasMessageSent = false;
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.world == null) return;

        if (!isPlayerInPvP() && !hasMessageSent) {
            mc.player.networkHandler.sendChatCommand("darena");
            hasMessageSent = true;
        }

        ScreenHandler container = mc.player.currentScreenHandler;
        if (container != null && container != mc.player.playerScreenHandler) {
            if (container instanceof GenericContainerScreenHandler) {
                if (timerUtil.finished(250)) {
                    for (Slot slot : container.slots) {
                        ItemStack itemStack = slot.getStack();
                        if (!itemStack.isEmpty() && (itemStack.isOf(Items.PUFFERFISH) || itemStack.getItem().toString().contains("pufferfish"))) {
                            if (mc.interactionManager != null) {
                                mc.interactionManager.clickSlot(
                                        container.syncId,
                                        slot.id,
                                        0,
                                        SlotActionType.QUICK_MOVE,
                                        mc.player
                                );
                            }
                            break;
                        }
                    }
                    timerUtil.reset();
                }
            }
        }
    }

    private boolean isPlayerInPvP() {
        if (!checkPlayers.getValue()) {
            return false;
        }

        if (mc.player == null || mc.world == null) {
            return false;
        }

        double radius = checkRadius.getValue();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            if (player.isSpectator() || player.isCreative()) continue;

            if (Client.get().friendManager() != null && Client.get().friendManager().isFriend(player.getName().getString())) {
                continue;
            }

            double distance = mc.player.squaredDistanceTo(player);
            if (distance <= radius * radius) {
                return true;
            }
        }

        return false;
    }
}
