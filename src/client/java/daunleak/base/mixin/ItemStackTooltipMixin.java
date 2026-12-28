package daunleak.base.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemLore;

@Mixin(ItemStack.class)
public abstract class ItemStackTooltipMixin {

    @Unique
    private static final Pattern PRICE_PATTERN = Pattern.compile("Цен[аaAАыЫ]?:?\\s*([\\d,\\s\\.]+)", Pattern.CASE_INSENSITIVE);

    @Inject(method = "getTooltipLines", at = @At("RETURN"), cancellable = true)
    private void appendUnitPrice(Item.TooltipContext context,
                                 Player player,
                                 TooltipFlag type,
                                 CallbackInfoReturnable<List<Component>> cir) {
        try {
            Minecraft mc = Minecraft.getInstance();

            if (!(mc.gui.screen() instanceof ContainerScreen)) {
                return;
            }

            ItemStack stack = (ItemStack) (Object) this;
            if (stack.isEmpty() || stack.getCount() <= 1) {
                return;
            }

            int totalPrice = parsePriceFromLore(stack);
            if (totalPrice <= 0) {
                return;
            }

            int unitPrice = totalPrice / stack.getCount();
            if (unitPrice <= 0) {
                unitPrice = 1;
            }

            List<Component> tooltip = new ArrayList<>(cir.getReturnValue());

            int priceLineIndex = findPriceLineIndex(tooltip);

            Component unitLine = Component.literal("")
                    .append(Component.literal("$ ").withStyle(ChatFormatting.DARK_GREEN))
                    .append(Component.literal("За 1 шт: ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(formatPrice(unitPrice)).withStyle(ChatFormatting.GREEN));

            if (priceLineIndex >= 0 && priceLineIndex + 1 <= tooltip.size()) {
                tooltip.add(priceLineIndex + 1, unitLine);
            } else {
                tooltip.add(unitLine);
            }

            cir.setReturnValue(tooltip);
        } catch (Exception e) {
        }
    }
    @Unique
    private static int parsePriceFromLore(ItemStack stack) {
        ItemLore loreComp = stack.get(DataComponents.LORE);
        if (loreComp == null) return 0;

        for (Component text : loreComp.lines()) {
            String line = ChatFormatting.stripFormatting(text.getString());
            if (line == null) continue;

            Matcher m = PRICE_PATTERN.matcher(line);
            if (m.find()) {
                try {
                    String priceStr = m.group(1).replaceAll("[,\\s\\.]", "");
                    return Integer.parseInt(priceStr);
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0;
    }
    @Unique
    private static int findPriceLineIndex(List<Component> tooltip) {
        for (int i = 0; i < tooltip.size(); i++) {
            String line = ChatFormatting.stripFormatting(tooltip.get(i).getString());
            if (line == null) continue;

            Matcher m = PRICE_PATTERN.matcher(line);
            if (m.find()) {
                return i;
            }

            String lowerLine = line.toLowerCase();
            if (lowerLine.contains("цена") || lowerLine.contains("price") || lowerLine.contains("цен")) {
                return i;
            }
        }
        return -1;
    }
    @Unique
    private static String formatPrice(int price) {
        String value = String.valueOf(price);
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            if (i > 0 && (value.length() - i) % 3 == 0) {
                builder.append('.');
            }
            builder.append(value.charAt(i));
        }
        return builder.toString();
    }
}