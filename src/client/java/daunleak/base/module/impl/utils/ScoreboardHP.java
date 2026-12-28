package daunleak.base.module.impl.utils;

import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;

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
            ReadableScoreboardScore score = getScoreboardScore(entity);
            if (score != null) {
                return (float) score.getScore();
            } else {
                float health = entity.getHealth();
                return health > 0.05F && health < 19.95F ? health : 20.0F;
            }
        }
    }

    private static boolean isModuleActive(LivingEntity entity) {
        if (INSTANCE == null || !INSTANCE.isEnabled()) {
            return false;
        } else if (entity instanceof ClientPlayerEntity) {
            return false;
        } else if (!(entity instanceof PlayerEntity)) {
            return false;
        } else {
            return mc.getCurrentServerEntry() != null;
        }
    }

    private static ReadableScoreboardScore getScoreboardScore(LivingEntity entity) {
        try {
            if (mc.world == null) return null;
            Scoreboard scoreboard = mc.world.getScoreboard();
            ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
            if (objective == null) {
                objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
            }

            if (objective == null) {
                objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
            }

            return objective == null ? null : scoreboard.getScore((PlayerEntity) entity, objective);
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
