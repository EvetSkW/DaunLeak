package daunleak.base.module.impl.utils;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Scoreboard;

@ModuleInfo(
        name = "ScoreboardHP",
        desc = "Обход показа HP для серверов",
        category = Category.OTHER
)
public class ScoreboardHP extends Module {
    public static ScoreboardHP INSTANCE = new ScoreboardHP();

    public ScoreboardHP() {
        INSTANCE = this;
    }

    public static ScoreboardHP getInstance() {
        return Instance.get(ScoreboardHP.class);
    }

    public static boolean isHealthKnown(LivingEntity entity) {
        if (entity == null) {
            return false;
        } else if (!isModuleActive(entity)) {
            return true;
        } else if (getScoreboardScore(entity) != null) {
            return true;
        } else {
            float health = entity.getHealth();
            return health > 0.05F && health < 19.95F;
        }
    }

    public static float getHealth(LivingEntity entity) {
        if (entity == null) {
            return 0.0F;
        } else if (!isModuleActive(entity)) {
            return entity.getHealth();
        } else {
            ReadOnlyScoreInfo score = getScoreboardScore(entity);
            if (score != null) {
                return (float) score.value();
            } else {
                float health = entity.getHealth();
                return health > 0.05F && health < 19.95F ? health : 20.0F;
            }
        }
    }

    private static boolean isModuleActive(LivingEntity entity) {
        if (INSTANCE == null || !INSTANCE.isEnabled()) {
            return false;
        } else if (entity instanceof LocalPlayer) {
            return false;
        } else if (!(entity instanceof Player)) {
            return false;
        } else {
            return mc.getCurrentServer() != null;
        }
    }

    private static ReadOnlyScoreInfo getScoreboardScore(LivingEntity entity) {
        try {
            if (mc.level == null) return null;
            Scoreboard scoreboard = mc.level.getScoreboard();
            Objective objective = scoreboard.getDisplayObjective(DisplaySlot.BELOW_NAME);
            if (objective == null) {
                objective = scoreboard.getDisplayObjective(DisplaySlot.LIST);
            }

            if (objective == null) {
                objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
            }

            return objective == null ? null : scoreboard.getPlayerScoreInfo((Player) entity, objective);
        } catch (Exception e) {
            return null;
        }
    }

    public static float getHealthWithAbsorption(LivingEntity entity) {
        return Math.max(0.0F, getHealth(entity) + entity.getAbsorptionAmount());
    }

    public boolean isEnable() {
        return isEnabled();
    }
}
