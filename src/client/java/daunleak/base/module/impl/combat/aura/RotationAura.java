package daunleak.base.module.impl.combat.aura;

import net.minecraft.entity.LivingEntity;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.utils.annotation.IMinecraft;

public interface RotationAura extends IMinecraft {

    void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack);

    default void onAttack() {}
}
