package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

@ModuleInfo(
        name = "Mace Helper",
        desc = "Булава: авто-взятие и удар",
        category = Category.MOVEMENT
)
public final class MaceHelper extends Module {

    public final BooleanSetting autoTake = new BooleanSetting(this, "Авто-взятие", true);
    public final SliderSetting takeHeight = new SliderSetting(this, "Высота взятия", 2.0F, 1.0F, 10.0F, 0.1F)
            .setVisible(() -> autoTake.getValue());
    public final BooleanSetting onlyWithTarget = new BooleanSetting(this, "Только с целью", false)
            .setVisible(() -> autoTake.getValue());
    public final BooleanSetting swapBack = new BooleanSetting(this, "Возврат слота", false)
            .setVisible(() -> autoTake.getValue());
    public final SliderSetting earlyStrike = new SliderSetting(this, "Досрочный удар", 2.0F, 0.5F, 6.0F, 0.1F);
    public final SliderSetting minFall = new SliderSetting(this, "Мин. падение", 1.5F, 0.0F, 6.0F, 0.1F);
    public final SliderSetting chargeThreshold = new SliderSetting(this, "Порог заряда", 1.0F, 0.5F, 1.0F, 0.01F);
    public final BooleanSetting waitCharge = new BooleanSetting(this, "Ждать заряд", true);
    public final BooleanSetting checkCooldown = new BooleanSetting(this, "Учитывать кулдаун", true);
    public final SliderSetting swapDelay = new SliderSetting(this, "Задержка кд", 250.0F, 0.0F, 1000.0F, 10.0F)
            .setVisible(() -> checkCooldown.getValue());

    private int previousSlot = -1;
    private boolean swapped = false;
    private boolean hitPerformed = false;
    private long lastSwapTime = 0L;
    private double apexDistanceToGround = 0.0;

    public static MaceHelper getInstance() {
        return Instance.get(MaceHelper.class);
    }

    public static MaceHelper get() {
        return Instance.get(MaceHelper.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (swapped && swapBack.getValue() && previousSlot != -1 && previousSlot >= 0 && previousSlot < 9) {
            selectSlot(previousSlot);
        }
        resetState();
    }

    private void resetState() {
        previousSlot = -1;
        swapped = false;
        hitPerformed = false;
        lastSwapTime = 0L;
        apexDistanceToGround = 0.0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null) {
            resetState();
            return;
        }

        if (player.isOnGround()) {
            if (swapped) {
                if (swapBack.getValue() && previousSlot != -1 && previousSlot >= 0 && previousSlot < 9) {
                    selectSlot(previousSlot);
                }
                swapped = false;
                previousSlot = -1;
            }
            hitPerformed = false;
            apexDistanceToGround = 0.0;
            return;
        }

        double distToGround = getDistanceToGround(player);
        if (distToGround > apexDistanceToGround) {
            apexDistanceToGround = distToGround;
        }

        if (!isHoldingMace()) {
            if (autoTake.getValue() && mc.currentScreen == null && isAirborneValid(player)) {
                // Игрок должен падать вниз, а высота/падение должны превышать обычный прыжок на ровной поверхности
                boolean isRealFall = player.getVelocity().y < 0.0
                        && apexDistanceToGround > 1.35
                        && (apexDistanceToGround >= minFall.getValue() || player.fallDistance >= minFall.getValue());

                if (isRealFall && (!onlyWithTarget.getValue() || AttackAura.target != null)) {
                    if (distToGround <= takeHeight.getValue()) {
                        int maceSlot = findMaceSlot(player);
                        if (maceSlot != -1) {
                            if (!swapped) {
                                previousSlot = player.getInventory().getSelectedSlot();
                                swapped = true;
                            }
                            selectSlot(maceSlot);
                            lastSwapTime = System.currentTimeMillis();
                        }
                    }
                }
            }
        }
    }

    public double getDistanceToGround(ClientPlayerEntity player) {
        if (mc.world == null || player == null) return 12.0;
        Box box = player.getBoundingBox();
        Iterable<VoxelShape> collisions = mc.world.getBlockCollisions(player, box.stretch(0.0, -12.0, 0.0));
        double maxOffset = VoxelShapes.calculateMaxOffset(Direction.Axis.Y, box, collisions, -12.0);
        return -maxOffset;
    }

    public boolean isAirborneValid(ClientPlayerEntity player) {
        if (player == null) return false;
        return !player.isOnGround()
                && !player.isGliding()
                && !player.hasVehicle()
                && !player.getAbilities().flying
                && !player.isClimbing()
                && !player.isTouchingWater()
                && !player.isInLava()
                && !player.isSubmergedIn(FluidTags.LAVA);
    }

    public boolean isHoldingMace() {
        return mc.player != null && isMace(mc.player.getMainHandStack());
    }

    public static boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isOf(Items.MACE) || stack.getItem() instanceof MaceItem) return true;
        String name = stack.getName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    public boolean isItemOnCooldown(ClientPlayerEntity player) {
        if (!checkCooldown.getValue()) return false;
        if (lastSwapTime != 0L && System.currentTimeMillis() - lastSwapTime < (long) (float) swapDelay.getValue()) {
            return true;
        }
        return player.getItemCooldownManager().getCooldownProgress(player.getMainHandStack(), 0.0F) > 0.0F;
    }

    public boolean isAttackNotCharged(ClientPlayerEntity player) {
        return player.getAttackCooldownProgress(0.5F) < chargeThreshold.getValue();
    }

    public boolean isMaceAirborneValid() {
        ClientPlayerEntity player = mc.player;
        return isEnabled() && player != null && isHoldingMace() && isAirborneValid(player);
    }

    public boolean isMaceStrikeReady() {
        ClientPlayerEntity player = mc.player;
        if (player == null || hitPerformed || !isMaceAirborneValid()) {
            return false;
        }
        if (isItemOnCooldown(player)) {
            return false;
        }
        if (isAttackNotCharged(player)) {
            return false;
        }
        if (player.fallDistance < minFall.getValue()) {
            return false;
        }
        return getDistanceToGround(player) <= earlyStrike.getValue();
    }

    public boolean shouldWaitMaceCharge() {
        ClientPlayerEntity player = mc.player;
        if (player == null || !isMaceAirborneValid()) {
            return false;
        }
        if (isItemOnCooldown(player)) {
            return true;
        }
        if (!waitCharge.getValue()) {
            return false;
        }
        if (isAttackNotCharged(player)) {
            return false;
        }
        return getDistanceToGround(player) > earlyStrike.getValue();
    }

    public void markHitPerformed() {
        if (isMaceAirborneValid()) {
            hitPerformed = true;
        }
    }

    public void selectSlot(int slot) {
        ClientPlayerEntity player = mc.player;
        if (player != null && slot >= 0 && slot <= 8) {
            if (player.getInventory().getSelectedSlot() != slot) {
                player.getInventory().setSelectedSlot(slot);
                if (player.networkHandler != null) {
                    player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
                }
                if (mc.interactionManager != null) {
                    mc.interactionManager.syncSelectedSlot();
                }
            }
        }
    }

    public int findMaceSlot(ClientPlayerEntity player) {
        if (player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (isMace(stack)) {
                return i;
            }
        }
        return -1;
    }

    public void onWindChargeUsed(int originalSlot) {
        if (!isEnabled()) return;
        ClientPlayerEntity player = mc.player;
        if (player == null) return;
        if (autoTake.getValue()) {
            int maceSlot = findMaceSlot(player);
            if (maceSlot != -1) {
                if (!swapped) {
                    previousSlot = (originalSlot >= 0 && originalSlot < 9) ? originalSlot : player.getInventory().getSelectedSlot();
                    swapped = true;
                }
                selectSlot(maceSlot);
                lastSwapTime = System.currentTimeMillis();
            }
        }
    }
}
