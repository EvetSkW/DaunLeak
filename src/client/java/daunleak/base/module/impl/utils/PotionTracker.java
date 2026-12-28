package daunleak.base.module.impl.utils;

import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.other.Instance;
import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@ModuleInfo(
        name = "PotionTracker",
        desc = "Оповещает о наложенных эффектах от взрывных зелий",
        category = Category.OTHER
)
public class PotionTracker extends Module {
    public static PotionTracker INSTANCE = new PotionTracker();
    private static final int GRAY = 13158600;

    private final BooleanSetting ignorirovatSebya = new BooleanSetting(this, "Игнорировать себя", false);
    private final Map<Integer, TrackedPotion> trackedPotions = new HashMap<>();
    private ClientLevel observedWorld;
    private long tick;

    public PotionTracker() {
        INSTANCE = this;
    }

    public static PotionTracker getInstance() {
        return Instance.get(PotionTracker.class);
    }

    @Override
    public void onDisable() {
        this.reset();
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.level != null && mc.player != null) {
            if (this.observedWorld != mc.level) {
                this.trackedPotions.clear();
                this.observedWorld = mc.level;
                this.tick = 0L;
            }

            ++this.tick;
            HashSet<Integer> currentPotions = new HashSet<>();

            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof AbstractThrownPotion potionEntity) {
                    ItemStack stack = potionEntity.getItem();
                    if (stack.is(Items.SPLASH_POTION)) {
                        PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                        if (contents.hasEffects()) {
                            currentPotions.add(potionEntity.getId());
                            this.trackedPotions.put(potionEntity.getId(), new TrackedPotion(stack.copy(), potionEntity.position(), this.tick));
                        }
                    }
                }
            }

            Iterator<Map.Entry<Integer, TrackedPotion>> iterator = this.trackedPotions.entrySet().iterator();

            while (iterator.hasNext()) {
                Map.Entry<Integer, TrackedPotion> entry = iterator.next();
                if (!currentPotions.contains(entry.getKey())) {
                    TrackedPotion tracked = entry.getValue();
                    iterator.remove();
                    if (this.tick - tracked.lastSeenTick() <= 2L) {
                        this.processPotionSplash(tracked);
                    }
                }
            }
        } else {
            this.reset();
        }
    }

    private static int getPercentColor(int percent) {
        float factor = Math.max(0.0F, Math.min(1.0F, (float) percent / 100.0F));
        int r;
        int g;
        if (factor < 0.5F) {
            r = 255;
            g = Math.round(factor * 2.0F * 255.0F);
        } else {
            r = Math.round((1.0F - factor) * 2.0F * 255.0F);
            g = 255;
        }

        return (r << 16) | (g << 8);
    }

    private void processPotionSplash(TrackedPotion trackedPotion) {
        PotionContents contents = trackedPotion.stack().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        List<MobEffectInstance> effects = new ArrayList<>();

        for (MobEffectInstance effect : contents.getAllEffects()) {
            effects.add(new MobEffectInstance(effect));
        }

        if (!effects.isEmpty() && mc.level != null) {
            Vec3 pos = trackedPotion.position();
            AABB box = new AABB(pos.x - 4.0, pos.y - 2.0, pos.z - 4.0, pos.x + 4.0, pos.y + 2.0, pos.z + 4.0);

            for (LivingEntity living : mc.level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                double distSq = living.distanceToSqr(pos);
                if (!(distSq >= 16.0) && (!this.ignorirovatSebya.getValue() || !(living instanceof Player) || living != mc.player)) {
                    double distanceFactor = 1.0 - Math.sqrt(distSq) / 4.0;
                    this.notifyPlayerEffects(living, trackedPotion.stack(), effects, distanceFactor);
                }
            }
        }
    }

    private void notifyPlayerEffects(LivingEntity living, ItemStack stack, List<MobEffectInstance> effects, double distanceFactor) {
        int actualDurationTotal = 0;
        int maxDurationTotal = 0;

        for (MobEffectInstance effect : effects) {
            actualDurationTotal += (int) ((double) effect.getDuration() * distanceFactor);
            maxDurationTotal += effect.getDuration();
        }

        int actualSec = actualDurationTotal / 20;
        int maxSec = maxDurationTotal / 20;
        int percentage = maxSec > 0 ? actualSec * 100 / maxSec : 100;
        MutableComponent effectsText = Component.empty();

        for (int i = 0; i < effects.size(); ++i) {
            MobEffectInstance effect = effects.get(i);
            int actualTicks = (int) ((double) effect.getDuration() * distanceFactor);
            int minutes = actualTicks / 20 / 60;
            int seconds = actualTicks / 20 % 60;
            if (i > 0) {
                effectsText.append("\n");
            }

            MutableComponent effectLine = effectsText.append(Component.literal("● ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
            String effectName = effect.getEffect().value().getDisplayName().getString();
            String roman = toRoman(effect.getAmplifier() + 1);
            String effectTitle = roman.isEmpty() ? effectName : effectName + " " + roman;

            effectLine.append(Component.literal(effectTitle)
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(16733525)).withBold(true)))
                    .append(Component.literal(String.format(" %d:%02d", minutes, seconds))
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        }

        MutableComponent tooltipText = this.buildTooltip(stack);
        HoverEvent hoverEvent = new HoverEvent.ShowText(tooltipText);
        MutableComponent message = Component.empty();
        message.append(Component.literal(living.getName().getString())
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(5636095)).withBold(true)));
        message.append(Component.literal(" получил эффекты из ")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        message.append(stack.getHoverName().copy());
        message.append(Component.literal("\n● Успешность ")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        message.append(Component.literal(percentage + "%")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(getPercentColor(percentage))).withBold(true)));
        message.append("\n");
        message.append(effectsText);
        message.setStyle(message.getStyle().withHoverEvent(hoverEvent));
        this.sendNotification(message);
    }

    private static String toRoman(int number) {
        if (number <= 1) {
            return "";
        } else {
            int[] values = new int[]{1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
            String[] numerals = new String[]{"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
            StringBuilder sb = new StringBuilder();
            int num = number;

            for (int i = 0; i < values.length; ++i) {
                while (num >= values[i]) {
                    sb.append(numerals[i]);
                    num -= values[i];
                }
            }

            return sb.toString();
        }
    }

    private MutableComponent buildTooltip(ItemStack stack) {
        MutableComponent tooltip = Component.empty();
        if (mc.level == null || mc.player == null) return tooltip;

        List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);

        for (int i = 0; i < lines.size(); ++i) {
            if (i > 0) {
                tooltip.append("\n");
            }
            tooltip.append(lines.get(i).copy());
        }

        return tooltip;
    }

    private void sendNotification(MutableComponent message) {
        if (mc.player != null) {
            MutableComponent prefix = Component.literal("");
            String displayName = this.getName();

            for (int i = 0; i < displayName.length(); ++i) {
                float progress = displayName.length() <= 1 ? 0.0F : (float) i / (float) (displayName.length() - 1);
                int color = ColorUtil.interpolateColor2(ThemeColor.getAccent(), ThemeColor.getMenuAccent2(), progress);
                prefix.append(Component.literal(String.valueOf(displayName.charAt(i)))
                        .setStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(color & 0xFFFFFF))));
            }

            prefix.append(Component.literal(" ⇨ ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
            prefix.append(message);
            mc.player.sendSystemMessage(prefix);
        }
    }

    private void reset() {
        this.trackedPotions.clear();
        this.observedWorld = null;
        this.tick = 0L;
    }

    private record TrackedPotion(ItemStack stack, Vec3 position, long lastSeenTick) {
    }
}
