package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.math.InvUtil;
import daunleak.base.utils.other.TimerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

@ModuleInfo(
        name = "Auto Clan Upgrade",
        desc = "Автоматическая прокачка клана через факела",
        category = Category.OTHER
)
public class AutoClanUpgrade extends Module {

    private final TimerUtil timer = new TimerUtil();

    private boolean slowBreak = false;

    @EventHandler
    public void onUpdate(EventUpdate event) {

        int slot = InvUtil.getItemInHotBar(Items.TORCH);

        if (mc.level.dimension().identifier().getPath().equals("lobby")) {
            if (mc.player.tickCount % 200 == 0) {

            }
            return;
        }

        if (slot == -1) {
            if (mc.player.tickCount % 200 == 0) {

            }
            return;
        }

        BlockPos pos = mc.player.blockPosition().below();
        BlockPos torchPos = pos.above();

        if (!mc.level.getBlockState(pos).isRedstoneConductor(mc.level, pos)) return;

        if (mc.player.tickCount % 1 == 0) {
            float yaw = 25;
            float pitch = 87.5f ;

            RotationProcess.update(new Rotation(yaw, pitch), 255, 255, 0, 100);
        }

        int delay = 5;
        if (!timer.hasReached(delay)) return;
        timer.reset();

        if (mc.level.getBlockState(torchPos).isAir()) {

            mc.gameMode.useItemOn(
                    mc.player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(
                            new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
                            Direction.UP,
                            pos,
                            false
                    )
            );

        }

        if (mc.level.getBlockState(torchPos).getBlock() == Blocks.TORCH) {
            mc.gameMode.startDestroyBlock(torchPos, Direction.WEST);
            mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);

        }

    }
}