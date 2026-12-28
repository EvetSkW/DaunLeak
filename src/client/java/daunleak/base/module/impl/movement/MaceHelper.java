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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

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
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            resetState();
            return;
        }

        if (player.onGround()) {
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
            if (autoTake.getValue() && mc.gui.screen() == null && isAirborneValid(player)) {
                // Игрок должен падать вниз, а высота/падение должны превышать обычный прыжок на ровной поверхности
                boolean isRealFall = player.getDeltaMovement().y < 0.0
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

    public double getDistanceToGround(LocalPlayer player) {
        if (mc.level == null || player == null) return 12.0;
        AABB box = player.getBoundingBox();
        Iterable<VoxelShape> collisions = mc.level.getBlockCollisions(player, box.expandTowards(0.0, -12.0, 0.0));
        double maxOffset = Shapes.collide(Direction.Axis.Y, box, collisions, -12.0);
        return -maxOffset;
    }

    public boolean isAirborneValid(LocalPlayer player) {
        if (player == null) return false;
        return !player.onGround()
                && !player.isFallFlying()
                && !player.isPassenger()
                && !player.getAbilities().flying
                && !player.onClimbable()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isEyeInFluid(FluidTags.LAVA);
    }

    public boolean isHoldingMace() {
        return mc.player != null && isMace(mc.player.getMainHandItem());
    }

    public static boolean isMace(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) return true;
        String name = stack.getHoverName().getString().toLowerCase();
        return name.contains("булава") || name.contains("mace");
    }

    public boolean isItemOnCooldown(LocalPlayer player) {
        if (!checkCooldown.getValue()) return false;
        if (lastSwapTime != 0L && System.currentTimeMillis() - lastSwapTime < (long) (float) swapDelay.getValue()) {
            return true;
        }
        return player.getCooldowns().getCooldownPercent(player.getMainHandItem(), 0.0F) > 0.0F;
    }

    public boolean isAttackNotCharged(LocalPlayer player) {
        return player.getAttackStrengthScale(0.5F) < chargeThreshold.getValue();
    }

    public boolean isMaceAirborneValid() {
        LocalPlayer player = mc.player;
        return isEnabled() && player != null && isHoldingMace() && isAirborneValid(player);
    }

    public boolean isMaceStrikeReady() {
        LocalPlayer player = mc.player;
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
        LocalPlayer player = mc.player;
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
        LocalPlayer player = mc.player;
        if (player != null && slot >= 0 && slot <= 8) {
            if (player.getInventory().getSelectedSlot() != slot) {
                player.getInventory().setSelectedSlot(slot);
                if (player.connection != null) {
                    player.connection.send(new ServerboundSetCarriedItemPacket(slot));
                }
                if (mc.gameMode != null) {
                    mc.gameMode.ensureHasSentCarriedItem();
                }
            }
        }
    }

    public int findMaceSlot(LocalPlayer player) {
        if (player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isMace(stack)) {
                return i;
            }
        }
        return -1;
    }

    public void onWindChargeUsed(int originalSlot) {
        if (!isEnabled()) return;
        LocalPlayer player = mc.player;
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
