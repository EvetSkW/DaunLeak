package daunleak.base.module.impl.combat;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;

@ModuleInfo(
        name = "NoFriendDamage",
        desc = "Убирает удары по друзьям",
        category = Category.COMBAT
)
public class NoFriendDamage extends Module {


    @EventHandler
    public void onEvent(AttackEvent event) {

        if(Client.get().friendManager().isFriend(event.getTarget().getName().getString())) {
            event.cancel();
        }

    }


}
