package daunleak.base.module.impl.player;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BindSetting;
import daunleak.base.module.impl.combat.AttackAura;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

@ModuleInfo(
        name = "ClickFriend",
        desc = "Добавление в друзья кликом колёсика мыши",
        category = Category.PLAYER
)
public class ClickFriend extends Module {

    public static ClickFriend INSTANCE = new ClickFriend();

    private final BindSetting key = new BindSetting(this,"Кнопка", -1);

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() != key.get()) {
            return;
        }

        handleClick();
    }

    private void handleClick() {
        if (mc.player == null || mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) {
            return;
        }

        EntityHitResult entityHit = (EntityHitResult) mc.crosshairTarget;
        Entity target = entityHit.getEntity();

        if (!(target instanceof PlayerEntity player)) {
            return;
        }

        if (player == mc.player) {
            return;
        }

        String playerName = player.getName().getString();

        if (AttackAura.target != null) return;

        HitResult hitResult = mc.crosshairTarget;
        if (hitResult == null || hitResult.getType() != HitResult.Type.ENTITY) return;

        Entity entity = ((EntityHitResult) hitResult).getEntity();
        if (!(entity instanceof PlayerEntity player1)) return;

        String name = player1.getName().getString();
        if (Client.get().friendManager().isFriend(name)) {
            Client.get().friendManager().remove(name);
            mc.player.sendMessage(Text.literal("Игрок " + name + " удален из друзей").formatted(Formatting.RED), true);
        } else {
            Client.get().friendManager().add(name);
            mc.player.sendMessage(Text.literal("Игрок " + name + " добавлен в друзья").formatted(Formatting.GREEN), true);
        }
    }
}
