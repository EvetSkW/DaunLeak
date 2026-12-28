package daunleak.base.module.impl.combat.aura;

import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.annotation.IMinecraft;
import net.minecraft.world.entity.LivingEntity;

public interface RotationAura extends IMinecraft {

    void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack);

    default void onAttack() {}
}
