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
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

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
    private ClientWorld observedWorld;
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
        if (mc.world != null && mc.player != null) {
            if (this.observedWorld != mc.world) {
                this.trackedPotions.clear();
                this.observedWorld = mc.world;
                this.tick = 0L;
            }

            ++this.tick;
            HashSet<Integer> currentPotions = new HashSet<>();

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof PotionEntity potionEntity) {
                    ItemStack stack = potionEntity.getStack();
                    if (stack.isOf(Items.SPLASH_POTION)) {
                        PotionContentsComponent contents = stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT);
                        if (contents.hasEffects()) {
                            currentPotions.add(potionEntity.getId());
                            this.trackedPotions.put(potionEntity.getId(), new TrackedPotion(stack.copy(), potionEntity.getEntityPos(), this.tick));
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
        PotionContentsComponent contents = trackedPotion.stack().getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT);
        List<StatusEffectInstance> effects = new ArrayList<>();

        for (StatusEffectInstance effect : contents.getEffects()) {
            effects.add(new StatusEffectInstance(effect));
        }

        if (!effects.isEmpty() && mc.world != null) {
            Vec3d pos = trackedPotion.position();
            Box box = new Box(pos.x - 4.0, pos.y - 2.0, pos.z - 4.0, pos.x + 4.0, pos.y + 2.0, pos.z + 4.0);

            for (LivingEntity living : mc.world.getEntitiesByClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                double distSq = living.squaredDistanceTo(pos);
                if (!(distSq >= 16.0) && (!this.ignorirovatSebya.getValue() || !(living instanceof PlayerEntity) || living != mc.player)) {
                    double distanceFactor = 1.0 - Math.sqrt(distSq) / 4.0;
                    this.notifyPlayerEffects(living, trackedPotion.stack(), effects, distanceFactor);
                }
            }
        }
    }

    private void notifyPlayerEffects(LivingEntity living, ItemStack stack, List<StatusEffectInstance> effects, double distanceFactor) {
        int actualDurationTotal = 0;
        int maxDurationTotal = 0;

        for (StatusEffectInstance effect : effects) {
            actualDurationTotal += (int) ((double) effect.getDuration() * distanceFactor);
            maxDurationTotal += effect.getDuration();
        }

        int actualSec = actualDurationTotal / 20;
        int maxSec = maxDurationTotal / 20;
        int percentage = maxSec > 0 ? actualSec * 100 / maxSec : 100;
        MutableText effectsText = Text.empty();

        for (int i = 0; i < effects.size(); ++i) {
            StatusEffectInstance effect = effects.get(i);
            int actualTicks = (int) ((double) effect.getDuration() * distanceFactor);
            int minutes = actualTicks / 20 / 60;
            int seconds = actualTicks / 20 % 60;
            if (i > 0) {
                effectsText.append("\n");
            }

            MutableText effectLine = effectsText.append(Text.literal("● ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
            String effectName = effect.getEffectType().value().getName().getString();
            String roman = toRoman(effect.getAmplifier() + 1);
            String effectTitle = roman.isEmpty() ? effectName : effectName + " " + roman;

            effectLine.append(Text.literal(effectTitle)
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(16733525)).withBold(true)))
                    .append(Text.literal(String.format(" %d:%02d", minutes, seconds))
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        }

        MutableText tooltipText = this.buildTooltip(stack);
        HoverEvent hoverEvent = new HoverEvent.ShowText(tooltipText);
        MutableText message = Text.empty();
        message.append(Text.literal(living.getName().getString())
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(5636095)).withBold(true)));
        message.append(Text.literal(" получил эффекты из ")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        message.append(stack.getName().copy());
        message.append(Text.literal("\n● Успешность ")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
        message.append(Text.literal(percentage + "%")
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

    private MutableText buildTooltip(ItemStack stack) {
        MutableText tooltip = Text.empty();
        if (mc.world == null || mc.player == null) return tooltip;

        List<Text> lines = stack.getTooltip(Item.TooltipContext.create(mc.world), mc.player, TooltipType.BASIC);

        for (int i = 0; i < lines.size(); ++i) {
            if (i > 0) {
                tooltip.append("\n");
            }
            tooltip.append(lines.get(i).copy());
        }

        return tooltip;
    }

    private void sendNotification(MutableText message) {
        if (mc.player != null) {
            MutableText prefix = Text.literal("");
            String displayName = this.getName();

            for (int i = 0; i < displayName.length(); ++i) {
                float progress = displayName.length() <= 1 ? 0.0F : (float) i / (float) (displayName.length() - 1);
                int color = ColorUtil.interpolateColor2(ThemeColor.getAccent(), ThemeColor.getMenuAccent2(), progress);
                prefix.append(Text.literal(String.valueOf(displayName.charAt(i)))
                        .setStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(color & 0xFFFFFF))));
            }

            prefix.append(Text.literal(" ⇨ ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(GRAY))));
            prefix.append(message);
            mc.player.sendMessage(prefix, false);
        }
    }

    private void reset() {
        this.trackedPotions.clear();
        this.observedWorld = null;
        this.tick = 0L;
    }

    private record TrackedPotion(ItemStack stack, Vec3d position, long lastSeenTick) {
    }
}
