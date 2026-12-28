package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@ModuleInfo(
        name = "SP Joiner",
        desc = "Автоматический вход на СП",
        category = Category.OTHER
)
public class SPJoiner extends Module {

    @EventHandler
    public void onEvent(EventUpdate event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        Screen screen = mc.gui.screen();

        if (mc.player.getInventory().getSelectedSlot() == 0 && mc.player.getMainHandItem().getItem() == Items.COMPASS) {
            this.toggle();
            return;
        }

        if (screen instanceof AbstractContainerScreen<?> handledScreen) {
            AbstractContainerMenu handler = handledScreen.getMenu();

            for (int i = 0; i < handler.slots.size(); i++) {
                Slot slot = handler.slots.get(i);
                ItemStack stack = slot.getItem();

                if (stack.is(Items.NETHERITE_SWORD)) {
                    mc.gameMode.handleContainerInput(
                            handler.containerId,
                            i,
                            0,
                            ContainerInput.PICKUP,
                            mc.player
                    );
                    return;
                }
            }
        } else {
            selectCompass();
        }
    }

    public static void selectCompass() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        Inventory inv = mc.player.getInventory();
        int slot = -1;

        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(Items.COMPASS)) {
                slot = i;
                break;
            }
        }

        if (slot == -1) return;

        inv.setSelectedSlot(slot);

        mc.getConnection().send(
                new ServerboundSetCarriedItemPacket(slot)
        );

        mc.gameMode.useItem(
                mc.player,
                InteractionHand.MAIN_HAND
        );
    }
}
