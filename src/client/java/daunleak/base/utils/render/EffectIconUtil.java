package daunleak.base.utils.render;

import java.util.Locale;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

public class EffectIconUtil {

    public static Identifier getEffectTexture(ItemStack stack, String text) {
        if (text != null && !text.isEmpty()) {
            String lower = text.toLowerCase(Locale.ROOT);
            if (lower.contains("гнев") || lower.contains("силы") || lower.contains("сила") || lower.contains("strength")) {
                return Hud.getMobEffectSprite(MobEffects.STRENGTH);
            }
            if (lower.contains("ассасин") || lower.contains("скорост") || lower.contains("speed")) {
                return Hud.getMobEffectSprite(MobEffects.SPEED);
            }
            if (lower.contains("снотвор") || lower.contains("замедлен") || lower.contains("slowness")) {
                return Hud.getMobEffectSprite(MobEffects.SLOWNESS);
            }
            if (lower.contains("радиаци") || lower.contains("отравлен") || lower.contains("poison")) {
                return Hud.getMobEffectSprite(MobEffects.POISON);
            }
            if (lower.contains("палладин") || lower.contains("паладин") || lower.contains("сопротивлен") || lower.contains("resistance")) {
                return Hud.getMobEffectSprite(MobEffects.RESISTANCE);
            }
            if (lower.contains("святая") || lower.contains("святой") || lower.contains("регенерат") || lower.contains("регенераци") || lower.contains("исцелен") || lower.contains("healing")) {
                return Hud.getMobEffectSprite(MobEffects.REGENERATION);
            }
            if (lower.contains("огнестойк") || lower.contains("fire_res")) {
                return Hud.getMobEffectSprite(MobEffects.FIRE_RESISTANCE);
            }
            if (lower.contains("невидим") || lower.contains("invis")) {
                return Hud.getMobEffectSprite(MobEffects.INVISIBILITY);
            }
            if (lower.contains("поглощен") || lower.contains("absorp")) {
                return Hud.getMobEffectSprite(MobEffects.ABSORPTION);
            }
            if (lower.contains("иссушен") || lower.contains("wither")) {
                return Hud.getMobEffectSprite(MobEffects.WITHER);
            }
            if (lower.contains("ночн") || lower.contains("night_vis")) {
                return Hud.getMobEffectSprite(MobEffects.NIGHT_VISION);
            }
            if (lower.contains("свечен") || lower.contains("glow")) {
                return Hud.getMobEffectSprite(MobEffects.GLOWING);
            }
            if (lower.contains("прыгуч") || lower.contains("jump")) {
                return Hud.getMobEffectSprite(MobEffects.JUMP_BOOST);
            }
            if (lower.contains("спешк") || lower.contains("haste")) {
                return Hud.getMobEffectSprite(MobEffects.HASTE);
            }
            if (lower.contains("слепот") || lower.contains("blind")) {
                return Hud.getMobEffectSprite(MobEffects.BLINDNESS);
            }
            if (lower.contains("слабост") || lower.contains("weak")) {
                return Hud.getMobEffectSprite(MobEffects.WEAKNESS);
            }
            if (lower.contains("тошнот") || lower.contains("nausea")) {
                return Hud.getMobEffectSprite(MobEffects.NAUSEA);
            }
            if (lower.contains("левитаци") || lower.contains("levitation")) {
                return Hud.getMobEffectSprite(MobEffects.LEVITATION);
            }
        }

        if (stack != null && !stack.isEmpty()) {
            PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
            if (contents != null) {
                for (MobEffectInstance inst : contents.getAllEffects()) {
                    if (inst != null && inst.getEffect() != null) {
                        return Hud.getMobEffectSprite(inst.getEffect());
                    }
                }
            }
        }
        return null;
    }
}
