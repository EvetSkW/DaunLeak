package daunleak.base.module.impl.movement;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.utils.player.MoveUtil;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
@ModuleInfo(
        name = "Sprint",
        desc = "Автоматический спринт",
        category = Category.MOVEMENT
)
public class Sprint extends Module {

    public static Sprint INSTANCE = new Sprint();
    private static final MinecraftClient CLIENT = MinecraftClient.getInstance();
    private final BooleanSetting keepInWater = new BooleanSetting("Сохранять в воде", true);
    private static long pauseUntilMs = 0L;

    private static boolean sprinting = true;

    public static boolean isSprinting() {
        return sprinting;
    }

    public static void setSprinting(boolean state) {
        sprinting = state;
    }

    @Getter
    @Setter
    private static long time = 0;
    private static int pauseDepth = 0;
    private static boolean restoreAfterPause = false;
    private ClientPlayerEntity lastPlayer;

    @Override
    public void onEnable() {
        resetPauseState();
        sprinting = true;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        resetPauseState();
        sprinting = true;
        lastPlayer = null;
        super.onDisable();
    }

    @EventHandler
    public void onEvent(final EventUpdate ignored) {
        if (mc.player == null) {
            lastPlayer = null;
            resetPauseState();
            if (mc.options != null) {
                mc.options.sprintKey.setPressed(false);
            }
            return;
        }

        if (lastPlayer != mc.player) {
            lastPlayer = mc.player;
            resetPauseState();
            sprinting = true;
        }

        if (!isEnabled()) {
            if (pauseDepth == 0 && System.currentTimeMillis() >= time) {
                if (mc.options != null && mc.options.sprintKey.isPressed() && MoveUtil.isMoving() &&
                    mc.player.input != null && mc.player.input.playerInput.forward()) {
                    mc.player.setSprinting(true);
                }
            }
            return;
        }

        boolean inWater = mc.player.isTouchingWater() || mc.player.isSubmergedInWater() || mc.player.isSwimming();
        boolean isMoving = MoveUtil.isMoving();
        boolean movingForward = mc.player.input != null && mc.player.input.playerInput.forward();

        boolean shouldSprint = pauseDepth == 0
                && System.currentTimeMillis() >= time
                && sprinting
                && isMoving
                && movingForward
                && !mc.player.isGliding()
                && !mc.player.isSneaking()
                && (mc.player.getHungerManager().getFoodLevel() > 6 || mc.player.getAbilities().allowFlying);

        if (inWater && keepInWater.getValue() && isMoving && pauseDepth == 0 && System.currentTimeMillis() >= time) {
            shouldSprint = true;
        }

        mc.options.sprintKey.setPressed(shouldSprint);
        mc.player.setSprinting(shouldSprint);
    }

    public boolean shouldKeepSprintInWater() {
        return keepInWater.getValue();
    }

    public static void pushPause(long delayMs) {
        restoreAfterPause |= shouldRestoreAfterPause();
        pauseDepth++;
        time = Math.max(time, System.currentTimeMillis() + Math.max(0L, delayMs));
        sprinting = false;

        if (CLIENT.options != null) {
            CLIENT.options.sprintKey.setPressed(false);
        }

        if (CLIENT.player != null) {
            CLIENT.player.setSprinting(false);
        }
    }

    public static void popPause() {
        if (pauseDepth > 0) {
            pauseDepth--;
        }

        if (pauseDepth > 0) {
            return;
        }

        time = 0;

        if (restoreAfterPause || shouldRestoreAfterPause()) {
            sprinting = true;
            restoreAfterPause = false;
            if (CLIENT.player != null && CLIENT.player.input != null && CLIENT.player.input.playerInput.forward()) {
                CLIENT.player.setSprinting(true);
            }
        } else {
            sprinting = true;
            restoreAfterPause = false;
        }
    }
    public static void pauseTicks(int ticks) {
        pause(ticks * 50L);
        Sprint sprint = Sprint.INSTANCE;
        if (sprint != null && sprint.isEnabled()) {
            long tickTime = System.currentTimeMillis() + (ticks * 50L);
            sprint.setTime(Math.max(sprint.getTime(), tickTime));
        }
    }
    public static void pause(long ms) {
        pauseUntilMs = Math.max(pauseUntilMs, System.currentTimeMillis() + ms);
    }

    private static boolean shouldRestoreAfterPause() {
        if (CLIENT.player != null && (CLIENT.player.isSprinting() ||
            (CLIENT.player.input != null && CLIENT.player.input.playerInput.forward()))) {
            return true;
        }

        if (CLIENT.options != null && CLIENT.options.sprintKey.isPressed()) {
            return true;
        }

        return (Sprint.INSTANCE != null && Sprint.INSTANCE.isEnabled()) || sprinting;
    }

    private static void resetPauseState() {
        pauseDepth = 0;
        restoreAfterPause = false;
        time = 0;
    }
}
