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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        if (mc.player == null || mc.level == null) return;

        if (!isPlayerInPvP() && !hasMessageSent) {
            mc.player.connection.sendCommand("darena");
            hasMessageSent = true;
        }

        AbstractContainerMenu container = mc.player.containerMenu;
        if (container != null && container != mc.player.inventoryMenu) {
            if (container instanceof ChestMenu) {
                if (timerUtil.finished(250)) {
                    for (Slot slot : container.slots) {
                        ItemStack itemStack = slot.getItem();
                        if (!itemStack.isEmpty() && (itemStack.is(Items.PUFFERFISH) || itemStack.getItem().toString().contains("pufferfish"))) {
                            if (mc.gameMode != null) {
                                mc.gameMode.handleContainerInput(
                                        container.containerId,
                                        slot.index,
                                        0,
                                        ContainerInput.QUICK_MOVE,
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

        if (mc.player == null || mc.level == null) {
            return false;
        }

        double radius = checkRadius.getValue();

        for (Player player : mc.level.players()) {
            if (player == mc.player) continue;
            if (player.isSpectator() || player.isCreative()) continue;

            if (Client.get().friendManager() != null && Client.get().friendManager().isFriend(player.getName().getString())) {
                continue;
            }

            double distance = mc.player.distanceToSqr(player);
            if (distance <= radius * radius) {
                return true;
            }
        }

        return false;
    }
}
