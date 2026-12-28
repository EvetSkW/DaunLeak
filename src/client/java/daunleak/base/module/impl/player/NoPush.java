package daunleak.base.module.impl.player;

import daunleak.base.manager.event_impl.MotionEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.other.Instance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;

@ModuleInfo(
        name = "No Push",
        desc = "Отключает выталкивание игроками и блоками",
        category = Category.PLAYER
)
public class NoPush extends Module {

    public static NoPush get() {
        return Instance.get(NoPush.class);
    }

    public BooleanSetting block = new BooleanSetting(this,"Блоки",true);

    public BooleanSetting entity = new BooleanSetting(this,"Сущности",true);

    public BooleanSetting xyiOblamova = new BooleanSetting(this,"Вода [пузырьки]",false);

    @EventHandler
    public void onEvent(MotionEvent event) {
if (mc.player != null && mc.level != null && mc.player.isUnderWater() && xyiOblamova.getValue()) {

        BlockPos pos = mc.player.blockPosition();
        BlockState state = mc.level.getBlockState(pos);

        boolean isUpwardBubbles = state.getBlock() == Blocks.BUBBLE_COLUMN && !state.getValue(BubbleColumnBlock.DRAG_DOWN);

      if (isUpwardBubbles) {
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0, mc.player.getDeltaMovement().z);
            boolean isSneaking = mc.options.keyShift.isDown();
            boolean isJumping = mc.options.keyJump.isDown();
            float motionSpeed = 0.6F;

            if (isSneaking) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x,-motionSpeed,mc.player.getDeltaMovement().z);
            } else if (isJumping) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x,motionSpeed,mc.player.getDeltaMovement().z);
            }
        }
    }
}

}
