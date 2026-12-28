package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.rotation.Rotation;
import daunleak.base.manager.rotation.RotationProcess;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "Glass Farmer",
        desc = "Автоматический фарм панелей стекла",
        category = Category.OTHER
)
public class GlassFarmer extends Module {

    protected static final Minecraft mc = Minecraft.getInstance();

    private BlockPos startPos = null;
    private State currentState = State.BUILDING;
    private int currentX = -1;
    private int currentY = 0;
    private int currentZ = -1;

    private long actionTimer = 0L;
    private boolean isRotated = false;
    private BlockPos lastTargetPos = null;

    private final long clickDelayMs = 35L;
    private final int buildDelayTicks = 3;
    private int buildTickCounter = 0;

    private enum State {
        BUILDING,
        DIGGING
    }

    @Override
    public void onEnable() {
        if (mc.player == null) {
            this.toggle();
            return;
        }

        startPos = mc.player.blockPosition();
        currentState = State.BUILDING;
        currentX = -1;
        currentY = 0;
        currentZ = -1;
        buildTickCounter = 0;
        actionTimer = 0L;
        isRotated = false;
        lastTargetPos = null;
    }

    @Override
    public void onDisable() {
        startPos = null;
        mc.options.keyAttack.setDown(false);
        mc.options.keyUse.setDown(false);
        mc.options.keyJump.setDown(false);
        lastTargetPos = null;
    }

    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (mc.player == null || mc.gameMode == null || mc.level == null) return;

        if (currentState == State.BUILDING) {
            mc.options.keyAttack.setDown(false);

            if (buildTickCounter < buildDelayTicks) {
                buildTickCounter++;
                return;
            }
            doBuildingLogic();
        } else if (currentState == State.DIGGING) {
            mc.options.keyUse.setDown(false);
            mc.options.keyJump.setDown(false);

            doDiggingLogic();
        }
    }

    private void doBuildingLogic() {
        int sandSlot = findItemInHotbar(Items.SAND);

        if (sandSlot == -1) {
            currentY--;
            currentState = State.DIGGING;
            return;
        }

        BlockPos targetPos = startPos.offset(currentX, currentY, currentZ);

        if (mc.level.getBlockState(targetPos).getBlock() == Blocks.SAND) {
            advanceBuildPosition();
            resetActionState();
            return;
        }

        if (currentX == 0 && currentZ == 0 && mc.player.blockPosition().getY() <= targetPos.getY()) {
            if (mc.player.onGround()) {
                mc.options.keyJump.setDown(true);
                return;
            } else {
                mc.options.keyJump.setDown(false);
            }
        }

        mc.player.getInventory().setSelectedSlot(sandSlot);
        lookAt(targetPos);

        if (!isRotated || !targetPos.equals(lastTargetPos)) {
            actionTimer = System.currentTimeMillis();
            isRotated = true;
            lastTargetPos = targetPos;
            return;
        }

        if (System.currentTimeMillis() - actionTimer < clickDelayMs) {
            return;
        }

        BlockHitResult hitResult = new BlockHitResult(
                new Vec3(targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5),
                Direction.UP,
                targetPos,
                false
        );

        mc.options.keyUse.setDown(true);

        buildTickCounter = 0;
        advanceBuildPosition();
        resetActionState();
    }

    private void doDiggingLogic() {
        int shovelSlot = findShovelInHotbar();
        if (shovelSlot == -1) {
            this.toggle();
            return;
        }

        BlockPos targetPos = startPos.offset(0, currentY, 0);

        if (mc.level.getBlockState(targetPos).getBlock() == Blocks.SAND) {

            mc.player.getInventory().setSelectedSlot(shovelSlot);
            lookAt(targetPos);

            if (!isRotated || !targetPos.equals(lastTargetPos)) {
                actionTimer = System.currentTimeMillis();
                isRotated = true;
                lastTargetPos = targetPos;
                return;
            }

            if (System.currentTimeMillis() - actionTimer < clickDelayMs) {
                return;
            }

            if (mc.gameMode.continueDestroyBlock(targetPos, Direction.UP)) {

                if(!mc.options.keyAttack.isDown()) {
                    mc.options.keyAttack.setDown(true);
                }

                resetActionState();
            }
        } else {
            currentY--;
            resetActionState();

            if (currentY < 0) {
                this.toggle();
            }
        }
    }

    private void resetActionState() {
        isRotated = false;
        actionTimer = 0L;
    }

    private void advanceBuildPosition() {
        currentX++;
        if (currentX > 1) {
            currentX = -1;
            currentZ++;
            if (currentZ > 1) {
                currentZ = -1;
                currentY++;
            }
        }
    }

    private int findItemInHotbar(net.minecraft.world.item.Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    private int findShovelInHotbar() {
        for (int i = 0; i < 9; i++) {
            String name = mc.player.getInventory().getItem(i).getItem().getDescriptionId();
            if (name.contains("shovel")) {
                return i;
            }
        }
        return -1;
    }

    private void lookAt(BlockPos pos) {
        double diffX = pos.getX() + 0.5 - mc.player.getX();
        double diffY = pos.getY() + 0.5 - (mc.player.getY() + mc.player.getEyeHeight());
        double diffZ = pos.getZ() + 0.5 - mc.player.getZ();

        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float yaw = (float) (Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(diffY, diffXZ)));

        RotationProcess.update(new Rotation(yaw, pitch), 140, 140, 6, 1);
    }
}