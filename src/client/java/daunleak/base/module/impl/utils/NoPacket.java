package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.other.Instance;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;

@ModuleInfo(
        name = "NoPacket",
        desc = "Блокировка отправки нежелательных пакетов",
        category = Category.OTHER
)
public class NoPacket extends Module {

    public static NoPacket get() {
        return Instance.get(NoPacket.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) return;

        Packet<?> packet = event.getPacket();
        if (packet instanceof ServerboundMovePlayerPacket
                || packet instanceof ServerboundInteractPacket
                || packet instanceof ServerboundUseItemOnPacket
                || packet instanceof ServerboundUseItemPacket
                || packet instanceof ServerboundPlayerActionPacket) {
            event.cancel();
        }
    }
}
