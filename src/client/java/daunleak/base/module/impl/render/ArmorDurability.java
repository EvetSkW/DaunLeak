package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ColorHelper;

@ModuleInfo(
        name = "ArmorDurability",
        desc = "Меняет цвет брони в зависимости от её прочности",
        category = Category.RENDER
)
public class ArmorDurability extends Module {

    public static ArmorDurability getInstance() {
        if (Client.get() == null || Client.get().moduleManager() == null) return null;
        return Client.get().moduleManager().get(ArmorDurability.class);
    }

    public static boolean isEnabledStatic() {
        ArmorDurability module = getInstance();
        return module != null && module.isEnabled();
    }

    public static int getDurabilityColor(ItemStack stack, int originalColor) {
        if (!isEnabledStatic()) {
            return originalColor;
        }

        if (stack == null || stack.isEmpty()) {
            return originalColor;
        }

        float durability = 1.0f;
        if (stack.isDamaged() && stack.getMaxDamage() > 0) {
            int maxDamage = stack.getMaxDamage();
            int damage = stack.getDamage();
            durability = (float) (maxDamage - damage) / (float) maxDamage;
        }

        int interval = (int) (durability * 100.0f / 5.0f);
        float r, g, b;
        switch (interval) {
            case 20 -> { r = 1.0f; g = 1.0f; b = 1.0f; }
            case 19 -> { r = 0.8f; g = 1.0f; b = 0.8f; }
            case 18 -> { r = 0.6f; g = 1.0f; b = 0.6f; }
            case 17 -> { r = 0.4f; g = 1.0f; b = 0.4f; }
            case 16 -> { r = 0.2f; g = 1.0f; b = 0.2f; }
            case 15 -> { r = 0.0f; g = 1.0f; b = 0.0f; }
            case 14 -> { r = 0.0f; g = 0.9f; b = 0.0f; }
            case 13 -> { r = 0.0f; g = 0.8f; b = 0.0f; }
            case 12 -> { r = 0.0f; g = 0.7f; b = 0.0f; }
            case 11 -> { r = 0.0f; g = 0.6f; b = 0.0f; }
            case 10 -> { r = 0.5f; g = 1.0f; b = 0.0f; }
            case 9  -> { r = 0.7f; g = 1.0f; b = 0.0f; }
            case 8  -> { r = 0.9f; g = 1.0f; b = 0.0f; }
            case 7  -> { r = 1.0f; g = 1.0f; b = 0.0f; }
            case 6  -> { r = 1.0f; g = 0.8f; b = 0.0f; }
            case 5  -> { r = 1.0f; g = 0.6f; b = 0.0f; }
            case 4  -> { r = 1.0f; g = 0.4f; b = 0.0f; }
            case 3  -> { r = 1.0f; g = 0.2f; b = 0.0f; }
            case 2  -> { r = 1.0f; g = 0.0f; b = 0.0f; }
            case 1  -> { r = 0.8f; g = 0.0f; b = 0.0f; }
            case 0  -> { r = 1.0f; g = 1.0f; b = 1.0f; }
            default -> { r = 1.0f; g = 1.0f; b = 1.0f; }
        }

        return ColorHelper.fromFloats(1.0f, r, g, b);
    }
}
