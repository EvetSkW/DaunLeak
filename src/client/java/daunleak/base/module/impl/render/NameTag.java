package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.TextFactoryEvent;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.manager.events.orbit.EventPriority;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.player.WorldTracker;
import daunleak.base.module.impl.utils.NameProtect;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.ServerUtil;
import daunleak.base.utils.other.Instance;
import daunleak.base.utils.other.Projection;
import daunleak.base.utils.render.Draw;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Fonts;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import org.joml.Vector4d;

import java.util.*;

@ModuleInfo(
        name = "Name Tag",
        desc = "Кастомные и информативные никнеймы над игроками",
        category = Category.RENDER
)
public class NameTag extends Module {

    public static NameTag get() {
        return Instance.get(NameTag.class);
    }

    public SliderSetting bgAlpha       = new SliderSetting(this, "Прозрачность", 150.0f, 0.0f, 255.0f, 1.0f);
    public SliderSetting size          = new SliderSetting(this, "Размер", 1.0F, 0.5F, 2.0F, 0.05F);
    public BooleanSetting player       = new BooleanSetting(this, "Отображения игроков", true);
    public BooleanSetting ignoreNaked  = new BooleanSetting(this, "Игнорировать голых", false)
            .setVisible(() -> player.getValue());
    public BooleanSetting armor        = new BooleanSetting(this, "Броня", true)
            .setVisible(() -> player.getValue());
    public BooleanSetting handItems    = new BooleanSetting(this, "Предметы в руках", true)
            .setVisible(() -> player.getValue());
    public BooleanSetting hurtTint     = new BooleanSetting(this, "Краснеть при ударе", true)
            .setVisible(() -> player.getValue());
    public BooleanSetting mobs         = new BooleanSetting(this, "Отображения мобов", true);
    public BooleanSetting animals      = new BooleanSetting(this, "Отображения животных", true);
    public BooleanSetting items        = new BooleanSetting(this, "Отображения предметов", true);
    public BooleanSetting show3DBox    = new BooleanSetting(this, "Боксы", true);
    public BooleanSetting boxFilled    = new BooleanSetting(this, "Заполнить бокс", true)
            .setVisible(() -> show3DBox.getValue());
    public ModeSetting boxFillMode     = new ModeSetting(this, "Мод заливки", "Обычный", "Обычный", "Волны", "Нитки")
            .setVisible(() -> show3DBox.getValue() && boxFilled.getValue());
    public BooleanSetting show2DBoxes  = new BooleanSetting(this, "2D Боксы", false);
    public ModeSetting boxType2D       = new ModeSetting(this, "Тип 2D боксов", "Углы", "Обычный", "Углы")
            .setVisible(() -> show2DBoxes.getValue());
    public BooleanSetting showHealthBar = new BooleanSetting(this, "Полоска HP", false);
    public BooleanSetting viewEffects  = new BooleanSetting(this, "Зелья", false)
            .setVisible(() -> player.getValue());
    public BooleanSetting viewEnchants = new BooleanSetting(this, "Зачарования", false)
            .setVisible(() -> player.getValue());

    private final List<Entity> entities = new ArrayList<>();
    private final List<ItemEntity> itemEntities = new ArrayList<>();

    private record DonateSegment(String text, int color) {}
    private record TagData(List<DonateSegment> donateSegments, int nameColor) {}
    private static class TagCache {
        TagData data;
        long nextUpdateAt;
    }
    private final Map<UUID, TagCache> tagCache = new HashMap<>();

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        entities.clear();
        itemEntities.clear();
        tagCache.clear();
    }

    @EventHandler
    public void onTick(EventTick e) {
        entities.clear();
        itemEntities.clear();
        if (mc.world != null) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof PlayerEntity p) {
                    if (player.getValue()
                            && (p.getCustomName() == null || !p.getCustomName().getString().startsWith("Ghost_"))
                            && (!ignoreNaked.getValue() || hasArmor(p))) {
                        entities.add(entity);
                    }
                } else if (entity instanceof LivingEntity) {
                    if (mobs.getValue()) entities.add(entity);
                } else if (entity instanceof ItemEntity item) {
                    if (items.getValue() && !item.getStack().isEmpty()) {
                        itemEntities.add(item);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTick(EventDisplay e) {
        DrawContext context = e.getDrawContext();
        float tickDelta = e.getPartialTicks();

        if (mc.world == null || mc.player == null) return;

        float scale = size.getValue();

        for (Entity entity : entities) {
            Vector4d vec4d = Projection.getVector4D(entity, tickDelta);
            if (Projection.cantSee(vec4d)) continue;

            float distance = (float) mc.gameRenderer.getCamera().getCameraPos().distanceTo(entity.getBoundingBox().getCenter());
            if (distance < 1) continue;

            if (show2DBoxes.getValue()) {
                render2DBox(vec4d, entity);
            }

            if (showHealthBar.getValue() && entity instanceof LivingEntity le) {
                render2DHealthBar(vec4d, le);
            }

            float x = (float) Projection.centerX(vec4d);
            float bgY = (float) vec4d.y - 15 * scale;

            if (entity instanceof PlayerEntity p) {
                renderPlayerTag(context, p, x, bgY, scale, tickDelta);
                if (armor.getValue()) {
                    renderArmor(context, p, x, bgY, scale);
                }
                if (handItems.getValue()) {
                    renderHandItems(context, p, x, (float) vec4d.w, scale);
                }
                WorldTracker.get().render(context, p, x, bgY);
            } else if (entity instanceof LivingEntity le) {
                renderLivingTag(context, le, x, bgY, scale);
            }
        }

        if (items.getValue()) {
            renderItemTags(context, tickDelta, scale);
        }
    }

    private void render2DBox(Vector4d vec, Entity entity) {
        float x = (float) vec.x;
        float y = (float) vec.y;
        float w = (float) (vec.z - vec.x);
        float h = (float) (vec.w - vec.y);

        boolean isFriend = entity instanceof PlayerEntity p && Client.get().friendManager().isFriend(p.getName().getString());
        int color = isFriend ? 0xFF55FF55 : ThemeColor.getAccent();
        int outline = 0xFF000000;

        if (boxType2D.getValue().equalsIgnoreCase("Углы")) {
            float lenX = w * 0.25f;
            float lenY = h * 0.2f;
            float t = 1.0f;

            Draw.rect(x - t, y - t, lenX + t, t * 2, outline, 0);
            Draw.rect(x - t, y - t, t * 2, lenY + t, outline, 0);
            Draw.rect(x, y, lenX, t, color, 0);
            Draw.rect(x, y, t, lenY, color, 0);

            Draw.rect(x + w - lenX - t, y - t, lenX + t * 2, t * 2, outline, 0);
            Draw.rect(x + w - t, y - t, t * 2, lenY + t, outline, 0);
            Draw.rect(x + w - lenX, y, lenX, t, color, 0);
            Draw.rect(x + w - t, y, t, lenY, color, 0);

            Draw.rect(x - t, y + h - t, lenX + t, t * 2, outline, 0);
            Draw.rect(x - t, y + h - lenY - t, t * 2, lenY + t * 2, outline, 0);
            Draw.rect(x, y + h - t, lenX, t, color, 0);
            Draw.rect(x, y + h - lenY, t, lenY, color, 0);

            Draw.rect(x + w - lenX - t, y + h - t, lenX + t * 2, t * 2, outline, 0);
            Draw.rect(x + w - t, y + h - lenY - t, t * 2, lenY + t, outline, 0);
            Draw.rect(x + w - lenX, y + h - t, lenX, t, color, 0);
            Draw.rect(x + w - t, y + h - lenY, t, lenY, color, 0);
        } else {

            Draw.rect(x - 1, y - 1, w + 2, 1, outline, 0);
            Draw.rect(x - 1, y + h, w + 2, 1, outline, 0);
            Draw.rect(x - 1, y, 1, h, outline, 0);
            Draw.rect(x + w, y, 1, h, outline, 0);

            Draw.rect(x, y, w, 0.7f, color, 0);
            Draw.rect(x, y + h - 0.7f, w, 0.7f, color, 0);
            Draw.rect(x, y, 0.7f, h, color, 0);
            Draw.rect(x + w - 0.7f, y, 0.7f, h, color, 0);
        }
    }

    private void render2DHealthBar(Vector4d vec, LivingEntity le) {
        float x = (float) vec.x - 4.5f;
        float y = (float) vec.y;
        float h = (float) (vec.w - vec.y);
        float w = 2.0f;

        float hp = MathHelper.clamp(getHealth(le) / le.getMaxHealth(), 0f, 1f);
        float filledH = h * hp;

        Draw.rect(x - 0.5f, y - 0.5f, w + 1f, h + 1f, 0xFF000000, 1.0f);
        Draw.rect(x, y, w, h, 0x80000000, 0.5f);

        int hpColor = ColorUtil.interpolateColor(0xFFFF3333, 0xFF33FF33, hp);
        Draw.rect(x, y + h - filledH, w, filledH, hpColor, 0.5f);
    }

    private void renderPlayerTag(DrawContext context, PlayerEntity player, float x, float bgY, float scale, float tickDelta) {
        boolean isFriend = Client.get().friendManager().isFriend(player.getName().getString());
        TagData tagData = getPlayerTagData(player);
        List<DonateSegment> donateSegments = tagData.donateSegments();
        int nameColor = tagData.nameColor();
        String nameText = getProtectedName(player);
        float hp = getHealth(player);
        String hpValText = String.valueOf(Math.round(hp));

        float fontSize = 6.2f * scale;
        float spaceW = Fonts.gt_regular.getWidth(" ", fontSize);

        float donateWidth = 0.0f;
        List<DonateSegment> activeDonate = new ArrayList<>();
        if (donateSegments != null) {
            for (DonateSegment segment : donateSegments) {
                String t = segment.text().trim();
                if (!t.isEmpty()) {
                    activeDonate.add(new DonateSegment(t, segment.color()));
                    donateWidth += Fonts.gt_regular.getWidth(t, fontSize) + spaceW;
                }
            }
        }

        float nameWidth = Fonts.gt_regular.getWidth(nameText, fontSize);
        String hpOpen = "[";
        String hpClose = "]";
        float hpOpenW = Fonts.gt_regular.getWidth(hpOpen, fontSize);
        float hpNumW = Fonts.gt_regular.getWidth(hpValText, fontSize);
        float hpCloseW = Fonts.gt_regular.getWidth(hpClose, fontSize);
        float hpWidth = hpOpenW + hpNumW + hpCloseW;

        float totalContentWidth = (donateWidth > 0 ? donateWidth : 0.0f)
                + nameWidth
                + spaceW
                + hpWidth;

        float paddingX = 3.5f * scale;
        float panelWidth = totalContentWidth + paddingX * 2.0f;
        float panelHeight = 11.5f * scale;

        float bgX = x - panelWidth * 0.5f;

        drawDefaultTagPanel(bgX, bgY, panelWidth, panelHeight, 2.0f * scale, isFriend, player);

        float drawX = bgX + paddingX;
        float textY = bgY + (panelHeight - Fonts.gt_regular.getHeight(fontSize)) * 0.5f - 0.2f * scale;

        // 1. Donate prefix
        if (donateWidth > 0) {
            for (DonateSegment seg : activeDonate) {
                Fonts.gt_regular.draw(seg.text(), drawX, textY, fontSize, seg.color());
                drawX += Fonts.gt_regular.getWidth(seg.text(), fontSize) + spaceW;
            }
        }

        // 2. Player name
        Fonts.gt_regular.draw(nameText, drawX, textY, fontSize, nameColor);
        drawX += nameWidth + spaceW;

        // 3. [HP]
        float maxHp = player.getMaxHealth();
        float hpRatio = MathHelper.clamp(hp / maxHp, 0.0f, 1.0f);
        int hpColor = ColorUtil.interpolateColor(0xFFFF3333, 0xFF33FF33, hpRatio);

        int bracketColor = 0xFFAAAAAA;
        Fonts.gt_regular.draw(hpOpen, drawX, textY, fontSize, bracketColor);
        drawX += hpOpenW;
        Fonts.gt_regular.draw(hpValText, drawX, textY, fontSize, hpColor);
        drawX += hpNumW;
        Fonts.gt_regular.draw(hpClose, drawX, textY, fontSize, bracketColor);
    }

    private void renderLivingTag(DrawContext context, LivingEntity entity, float x, float bgY, float scale) {
        String nameText = entity.getType().getName().getString();
        String hpValText = String.valueOf(Math.round(getHealth(entity)));

        float fontSize = 6.2f * scale;
        float spaceW = Fonts.gt_regular.getWidth(" ", fontSize);
        float nameWidth = Fonts.gt_regular.getWidth(nameText, fontSize);
        String hpOpen = "[";
        String hpClose = "]";
        float hpOpenW = Fonts.gt_regular.getWidth(hpOpen, fontSize);
        float hpNumW = Fonts.gt_regular.getWidth(hpValText, fontSize);
        float hpCloseW = Fonts.gt_regular.getWidth(hpClose, fontSize);
        float hpWidth = hpOpenW + hpNumW + hpCloseW;

        float totalTextWidth = nameWidth + spaceW + hpWidth;
        float paddingX = 3.5f * scale;
        float wr = totalTextWidth + paddingX * 2.0f;
        float h = 11.5f * scale;
        float bgX = x - wr * 0.5f;

        drawDefaultTagPanel(bgX, bgY, wr, h, 2.0f * scale, false, entity);

        float drawX = bgX + paddingX;
        float textY = bgY + (h - Fonts.gt_regular.getHeight(fontSize)) * 0.5f - 0.2f * scale;

        Fonts.gt_regular.draw(nameText, drawX, textY, fontSize, ColorUtil.WHITE);
        drawX += nameWidth + spaceW;

        float maxHp = entity.getMaxHealth();
        float hpRatio = MathHelper.clamp(getHealth(entity) / maxHp, 0.0f, 1.0f);
        int hpColor = ColorUtil.interpolateColor(0xFFFF3333, 0xFF33FF33, hpRatio);
        int bracketColor = 0xFFAAAAAA;

        Fonts.gt_regular.draw(hpOpen, drawX, textY, fontSize, bracketColor);
        drawX += hpOpenW;
        Fonts.gt_regular.draw(hpValText, drawX, textY, fontSize, hpColor);
        drawX += hpNumW;
        Fonts.gt_regular.draw(hpClose, drawX, textY, fontSize, bracketColor);
    }

    private void renderArmor(DrawContext context, PlayerEntity player, float centerX, float tagBgY, float scale) {
        List<ItemStack> armorItems = new ArrayList<>();
        ItemStack mainHand = player.getMainHandStack();
        ItemStack offHand = player.getOffHandStack();
        if (!mainHand.isEmpty()) armorItems.add(mainHand);
        if (!offHand.isEmpty()) armorItems.add(offHand);

        EquipmentSlot[] armorSlots = {
                EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.FEET
        };
        for (EquipmentSlot slot : armorSlots) {
            ItemStack stack = player.getEquippedStack(slot);
            if (!stack.isEmpty()) armorItems.add(stack);
        }

        if (armorItems.isEmpty()) return;

        float cellSize = 12.0f * scale;
        float gap = 1.0f * scale;
        float totalW = armorItems.size() * cellSize + (armorItems.size() - 1) * gap;
        float startX = centerX - totalW * 0.5f;
        float y = tagBgY - cellSize - 2.5f * scale;

        int alphaVal = MathHelper.clamp((int) bgAlpha.getValue().floatValue(), 0, 255);
        int slotAlpha = (int) (190 * (alphaVal / 255.0f));

        for (int i = 0; i < armorItems.size(); i++) {
            ItemStack stack = armorItems.get(i);
            float cellX = startX + i * (cellSize + gap);

            int slotBg = getDurabilityColor(stack, slotAlpha);

            Draw.rect(cellX, y, cellSize, cellSize, slotBg, 1.0f * scale);

            ItemRender.drawItemWithOverlay(context, stack, cellX + cellSize * 0.5f, y + cellSize * 0.5f, cellSize * 0.85f, 1.0f);
        }
    }

    private int getDurabilityColor(ItemStack stack, int alpha) {
        if (stack.isDamageable() && stack.getMaxDamage() > 0) {
            float durRatio = MathHelper.clamp((float) (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage(), 0.0f, 1.0f);
            int durRgb;
            if (durRatio > 0.5f) {
                float t = (durRatio - 0.5f) * 2.0f;
                durRgb = ColorUtil.interpolateColor(0xFFDDCC22, 0xFF2EB83C, t);
            } else {
                float t = durRatio * 2.0f;
                durRgb = ColorUtil.interpolateColor(0xFFC82828, 0xFFDDCC22, t);
            }
            return ColorUtil.getColor((durRgb >> 16) & 0xFF, (durRgb >> 8) & 0xFF, durRgb & 0xFF, alpha);
        }

        if (stack.getItem() == net.minecraft.item.Items.TOTEM_OF_UNDYING || stack.getName().getString().toLowerCase().contains("сфера")) {
            return ColorUtil.getColor(125, 25, 25, alpha);
        }
        return ColorUtil.getColor(45, 45, 52, alpha);
    }

    private void drawDefaultTagPanel(float x, float y, float width, float height, float radius, boolean isFriend, Entity entity) {
        int alphaVal = MathHelper.clamp((int) bgAlpha.getValue().floatValue(), 0, 255);
        int bgColor = isFriend
                ? ColorUtil.getColor(20, 110, 40, Math.min(210, Math.max(120, alphaVal)))
                : ColorUtil.getColor(18, 18, 20, (int) (alphaVal * 0.85f));

        if (hurtTint.getValue() && entity instanceof LivingEntity le && le.hurtTime > 0) {
            bgColor = ColorUtil.interpolateColor(bgColor, 0x90FF2222, le.hurtTime / 10.0f);
        }

        Draw.rect(x, y, width, height, bgColor, radius);
    }

    private TagData getPlayerTagData(PlayerEntity player) {
        boolean isLocal = (mc.player != null && player.getUuid().equals(mc.player.getUuid()))
                || player == mc.player
                || (mc.getSession() != null && player.getName().getString().equalsIgnoreCase(mc.getSession().getUsername()));

        boolean isFriend = Client.get().friendManager().isFriend(player.getName().getString());
        int defaultNameColor = isFriend ? 0xFF55FF55 : 0xFFFFFFFF;

        if (isLocal && NameProtect.INSTANCE != null && NameProtect.INSTANCE.shouldProtectNameTag()) {
            if (NameProtect.INSTANCE.server.is("ReallyWorld")) {
                char symbol = NameProtect.DONATE_TO_SYMBOL.getOrDefault(NameProtect.INSTANCE.rwRank.getValue(), 'ꔷ');
                return new TagData(List.of(new DonateSegment(String.valueOf(symbol) + " ", 0xFFFFFFFF)), defaultNameColor);
            } else {
                String targetRank = NameProtect.INSTANCE.rank.getValue();
                int targetColor = NameProtect.INSTANCE.getRankColorInt(targetRank);
                return new TagData(List.of(new DonateSegment(targetRank + " ", targetColor)), defaultNameColor);
            }
        }

        long now = System.currentTimeMillis();
        TagCache cache = tagCache.computeIfAbsent(player.getUuid(), uuid -> new TagCache());
        if (now < cache.nextUpdateAt && cache.data != null) {
            if (isFriend && cache.data.nameColor() != 0xFF55FF55) {
                return new TagData(cache.data.donateSegments(), 0xFF55FF55);
            }
            return cache.data;
        }

        PlayerListEntry entry = findTabEntry(player);
        String[] nameVariants = getNameVariants(player);

        List<DonateSegment> allSegments = new ArrayList<>();
        int parsedNameColor = -1;

        if (entry != null && entry.getDisplayName() != null) {
            ParsedText parsed = parseTextWithVariants(entry.getDisplayName(), nameVariants);
            if (!parsed.segmentsBeforeName().isEmpty() || parsed.nameColor() != -1) {
                allSegments.addAll(parsed.segmentsBeforeName());
                if (parsed.nameColor() != -1) {
                    parsedNameColor = parsed.nameColor();
                }
            }
        }

        if (allSegments.isEmpty()) {
            net.minecraft.scoreboard.Team team = player.getScoreboardTeam();
            if (team == null && entry != null) {
                team = entry.getScoreboardTeam();
            }
            if (team == null && mc.world != null) {
                team = mc.world.getScoreboard().getScoreHolderTeam(player.getNameForScoreboard());
                if (team == null) {
                    team = mc.world.getScoreboard().getScoreHolderTeam(player.getName().getString());
                }
            }
            if (team != null && team.getPrefix() != null && !team.getPrefix().getString().trim().isEmpty()) {
                appendTextSegments(allSegments, team.getPrefix());
            }
        }

        if (allSegments.isEmpty() && player.getDisplayName() != null) {
            ParsedText parsed = parseTextWithVariants(player.getDisplayName(), nameVariants);
            if (!parsed.segmentsBeforeName().isEmpty() || parsed.nameColor() != -1) {
                allSegments.addAll(parsed.segmentsBeforeName());
                if (parsedNameColor == -1 && parsed.nameColor() != -1) {
                    parsedNameColor = parsed.nameColor();
                }
            }
        }

        if (allSegments.isEmpty() && player.getCustomName() != null) {
            ParsedText parsed = parseTextWithVariants(player.getCustomName(), nameVariants);
            if (!parsed.segmentsBeforeName().isEmpty() || parsed.nameColor() != -1) {
                allSegments.addAll(parsed.segmentsBeforeName());
                if (parsedNameColor == -1 && parsed.nameColor() != -1) {
                    parsedNameColor = parsed.nameColor();
                }
            }
        }

        if (parsedNameColor == -1) {
            net.minecraft.scoreboard.Team team = player.getScoreboardTeam();
            if (team == null && entry != null) {
                team = entry.getScoreboardTeam();
            }
            if (team == null && mc.world != null) {
                team = mc.world.getScoreboard().getScoreHolderTeam(player.getNameForScoreboard());
                if (team == null) {
                    team = mc.world.getScoreboard().getScoreHolderTeam(player.getName().getString());
                }
            }
            if (team != null && team.getColor() != null && team.getColor().getColorValue() != null) {
                parsedNameColor = 0xFF000000 | team.getColor().getColorValue();
            }
        }

        if (parsedNameColor == -1) {
            int teamVal = player.getTeamColorValue();
            if (teamVal != 16777215 && teamVal != 0) {
                parsedNameColor = 0xFF000000 | teamVal;
            }
        }

        List<DonateSegment> cleanedPrefix = cleanPrefixSegments(allSegments, nameVariants);
        int finalNameColor = isFriend ? 0xFF55FF55 : (parsedNameColor != -1 ? parsedNameColor : 0xFFFFFFFF);

        TagData tagData = new TagData(cleanedPrefix, finalNameColor);
        cache.data = tagData;
        cache.nextUpdateAt = now + 1000L;
        return tagData;
    }

    private record ParsedText(List<DonateSegment> segmentsBeforeName, int nameColor) {}

    private ParsedText parseTextWithVariants(Text text, String[] nameVariants) {
        List<DonateSegment> allSegments = new ArrayList<>();
        appendTextSegments(allSegments, text);

        if (allSegments.isEmpty()) {
            return new ParsedText(Collections.emptyList(), -1);
        }

        StringBuilder fullText = new StringBuilder();
        for (DonateSegment seg : allSegments) {
            fullText.append(seg.text());
        }

        int nameIndex = findAnyNameIndex(fullText.toString(), nameVariants);
        if (nameIndex < 0) {
            return new ParsedText(allSegments, -1);
        }

        if (nameIndex == 0) {
            int nameColor = allSegments.get(0).color();
            return new ParsedText(Collections.emptyList(), nameColor);
        }

        List<DonateSegment> prefixSegments = new ArrayList<>();
        int remaining = nameIndex;
        int nameColor = -1;

        for (DonateSegment seg : allSegments) {
            if (remaining <= 0) {
                if (nameColor == -1) {
                    nameColor = seg.color();
                }
                break;
            }

            if (seg.text().length() <= remaining) {
                prefixSegments.add(seg);
                remaining -= seg.text().length();
            } else {
                String prefixPart = seg.text().substring(0, remaining);
                if (!prefixPart.isEmpty()) {
                    prefixSegments.add(new DonateSegment(prefixPart, seg.color()));
                }
                nameColor = seg.color();
                remaining = 0;
            }
        }

        return new ParsedText(prefixSegments, nameColor);
    }

    private List<DonateSegment> cleanPrefixSegments(List<DonateSegment> segments, String[] nameVariants) {
        if (segments == null || segments.isEmpty()) {
            return Collections.emptyList();
        }

        StringBuilder combined = new StringBuilder();
        for (DonateSegment seg : segments) {
            combined.append(seg.text());
        }
        int donateNameIndex = findAnyNameIndex(combined.toString(), nameVariants);
        if (donateNameIndex >= 0) {
            if (donateNameIndex == 0) {
                return Collections.emptyList();
            }
            trimSegmentsToLength(segments, donateNameIndex);
        }

        if (segments.isEmpty() || combined.toString().trim().isEmpty()) {
            return Collections.emptyList();
        }

        DonateSegment last = segments.get(segments.size() - 1);
        String lastText = last.text().replaceAll("\\s+$", "") + " ";
        segments.set(segments.size() - 1, new DonateSegment(lastText, last.color()));

        List<DonateSegment> cleaned = new ArrayList<>();
        for (DonateSegment seg : segments) {
            String t = seg.text().replace("[", "").replace("]", "").replace("【", "").replace("】", "");
            if (!t.isEmpty()) {
                cleaned.add(new DonateSegment(t, seg.color()));
            }
        }
        return cleaned.isEmpty() ? Collections.emptyList() : List.copyOf(cleaned);
    }

    private PlayerListEntry findTabEntry(PlayerEntity player) {
        if (mc.getNetworkHandler() == null) return null;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        if (entry != null) return entry;

        String name = player.getName().getString();
        entry = mc.getNetworkHandler().getPlayerListEntry(name);
        if (entry != null) return entry;

        if (player.getGameProfile() != null && player.getGameProfile().name() != null) {
            entry = mc.getNetworkHandler().getPlayerListEntry(player.getGameProfile().name());
            if (entry != null) return entry;
        }

        for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
            if (e.getProfile() != null && (
                    e.getProfile().id().equals(player.getUuid()) ||
                    e.getProfile().name().equalsIgnoreCase(name) ||
                    e.getProfile().name().equalsIgnoreCase(player.getNameForScoreboard()))) {
                return e;
            }
        }
        return null;
    }

    private String[] getNameVariants(PlayerEntity player) {
        String name = player.getName().getString();
        String scoreboardName = player.getNameForScoreboard();
        String protectedScoreboardName = getProtectedName(player);
        return new String[]{
                name,
                protectedScoreboardName,
                scoreboardName
        };
    }

    private int findAnyNameIndex(String text, String[] names) {
        if (text == null || text.isEmpty() || names == null) return -1;
        int best = -1;
        for (String name : names) {
            if (name == null || name.isEmpty()) continue;
            int idx = indexOfIgnoreCase(text, name);
            if (idx >= 0 && (best == -1 || idx < best)) {
                best = idx;
            }
        }
        return best;
    }

    private int indexOfIgnoreCase(String text, String search) {
        if (text == null || search == null || search.isEmpty()) return -1;
        int limit = text.length() - search.length();
        for (int i = 0; i <= limit; i++) {
            if (text.regionMatches(true, i, search, 0, search.length())) {
                return i;
            }
        }
        return -1;
    }

    private void trimSegmentsToLength(List<DonateSegment> segments, int maxLength) {
        int remaining = Math.max(0, maxLength);
        List<DonateSegment> trimmed = new ArrayList<>();
        for (DonateSegment seg : segments) {
            if (remaining <= 0) break;
            String text = seg.text();
            if (text.length() <= remaining) {
                trimmed.add(seg);
                remaining -= text.length();
            } else {
                trimmed.add(new DonateSegment(text.substring(0, remaining), seg.color()));
                remaining = 0;
            }
        }
        segments.clear();
        segments.addAll(trimmed);
    }

    private void appendTextSegments(List<DonateSegment> out, Text text) {
        text.visit((style, string) -> {
            if (string == null || string.isEmpty()) {
                return Optional.empty();
            }

            int baseColor = style.getColor() != null ? (0xFF000000 | style.getColor().getRgb()) : 0xFFFFFFFF;
            appendColoredSegments(out, string.replace('\n', ' ').replace('\r', ' '), baseColor);
            return Optional.empty();
        }, net.minecraft.text.Style.EMPTY);
    }

    private void appendColoredSegments(List<DonateSegment> out, String text, int baseColor) {
        if (text == null || text.isEmpty()) return;
        int currentColor = baseColor;
        StringBuilder chunk = new StringBuilder();
        int chunkColor = currentColor;

        int length = text.length();
        for (int offset = 0; offset < length; ) {
            if (text.charAt(offset) == '\u00A7' && offset + 1 < length) {
                if (offset + 7 < length && text.charAt(offset + 1) == '#') {
                    String hexStr = text.substring(offset + 2, offset + 8);
                    try {
                        int hexRgb = Integer.parseInt(hexStr, 16);
                        flushSegment(out, chunk, chunkColor);
                        currentColor = 0xFF000000 | hexRgb;
                        chunkColor = currentColor;
                        offset += 8;
                        continue;
                    } catch (NumberFormatException ignored) {}
                }

                if (offset + 13 < length && Character.toLowerCase(text.charAt(offset + 1)) == 'x') {
                    boolean isBungeeHex = true;
                    StringBuilder hexBuilder = new StringBuilder();
                    for (int i = 0; i < 6; i++) {
                        if (text.charAt(offset + 2 + i * 2) != '\u00A7') {
                            isBungeeHex = false;
                            break;
                        }
                        hexBuilder.append(text.charAt(offset + 3 + i * 2));
                    }
                    if (isBungeeHex) {
                        try {
                            int hexRgb = Integer.parseInt(hexBuilder.toString(), 16);
                            flushSegment(out, chunk, chunkColor);
                            currentColor = 0xFF000000 | hexRgb;
                            chunkColor = currentColor;
                            offset += 14;
                            continue;
                        } catch (NumberFormatException ignored) {}
                    }
                }

                char code = Character.toLowerCase(text.charAt(offset + 1));
                Integer mappedColor = sectionColorToRgb(code);
                if (mappedColor != null) {
                    flushSegment(out, chunk, chunkColor);
                    currentColor = mappedColor;
                    chunkColor = currentColor;
                    offset += 2;
                    continue;
                } else if (code == 'r') {
                    flushSegment(out, chunk, chunkColor);
                    currentColor = baseColor;
                    chunkColor = currentColor;
                    offset += 2;
                    continue;
                } else if (code == 'k' || code == 'l' || code == 'm' || code == 'n' || code == 'o') {
                    offset += 2;
                    continue;
                }
            }

            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);

            if (chunk.length() > 0 && chunkColor != currentColor) {
                flushSegment(out, chunk, chunkColor);
            }
            chunkColor = currentColor;
            chunk.appendCodePoint(codePoint);
            offset += charCount;
        }

        flushSegment(out, chunk, chunkColor);
    }

    private void flushSegment(List<DonateSegment> out, StringBuilder chunk, int color) {
        if (chunk.length() == 0) return;
        out.add(new DonateSegment(chunk.toString(), color));
        chunk.setLength(0);
    }

    private Integer sectionColorToRgb(char code) {
        return switch (code) {
            case '0' -> 0xFF000000;
            case '1' -> 0xFF0000AA;
            case '2' -> 0xFF00AA00;
            case '3' -> 0xFF00AAAA;
            case '4' -> 0xFFAA0000;
            case '5' -> 0xFFAA00AA;
            case '6' -> 0xFFFFAA00;
            case '7' -> 0xFFAAAAAA;
            case '8' -> 0xFF555555;
            case '9' -> 0xFF5555FF;
            case 'a' -> 0xFF55FF55;
            case 'b' -> 0xFF55FFFF;
            case 'c' -> 0xFFFF5555;
            case 'd' -> 0xFFFF55FF;
            case 'e' -> 0xFFFFFF55;
            case 'f' -> 0xFFFFFFFF;
            default -> null;
        };
    }

    private String getProtectedName(PlayerEntity p) {
        String name = p.getNameForScoreboard();
        NameProtect protect = NameProtect.INSTANCE;
        if (protect != null && protect.isEnabled()) {
            if (protect.friends.getValue() && Client.get().friendManager().isFriend(name)) {
                return "Exclusive Client";
            }
            if (mc.player != null && (p.getUuid().equals(mc.player.getUuid()) || p == mc.player || (mc.getSession() != null && name.equalsIgnoreCase(mc.getSession().getUsername())))) {
                return "Exclusive";
            }
            if (mc.player != null) {
                return name.replace(mc.player.getName().getString(), "Exclusive");
            }
        }
        return name;
    }

    private void renderItemTags(DrawContext context, float tickDelta, float scale) {
        if (itemEntities.isEmpty()) return;

        List<ItemEntity> validItems = new ArrayList<>();
        for (ItemEntity item : itemEntities) {
            if (item != null && !item.isRemoved() && !item.getStack().isEmpty()) {
                validItems.add(item);
            }
        }
        if (validItems.isEmpty()) return;

        int size = validItems.size();
        boolean[] visited = new boolean[size];
        List<List<ItemEntity>> clusters = new ArrayList<>();
        double radiusSq = 4.0;

        for (int i = 0; i < size; i++) {
            if (visited[i]) continue;
            List<ItemEntity> cluster = new ArrayList<>();
            List<ItemEntity> queue = new ArrayList<>();
            visited[i] = true;
            queue.add(validItems.get(i));

            int head = 0;
            while (head < queue.size()) {
                ItemEntity current = queue.get(head++);
                cluster.add(current);
                Vec3d currentPos = current.getLerpedPos(tickDelta);
                for (int j = 0; j < size; j++) {
                    if (!visited[j]) {
                        ItemEntity other = validItems.get(j);
                        Vec3d otherPos = other.getLerpedPos(tickDelta);
                        if (currentPos.squaredDistanceTo(otherPos) <= radiusSq) {
                            visited[j] = true;
                            queue.add(other);
                        }
                    }
                }
            }
            clusters.add(cluster);
        }

        for (List<ItemEntity> cluster : clusters) {
            if (cluster.isEmpty()) continue;

            Box clusterBox = null;
            for (ItemEntity item : cluster) {
                Vec3d interp = item.getLerpedPos(tickDelta);
                Vec3d entityPos = item.getEntityPos();
                Box b = item.getBoundingBox().offset(interp.subtract(entityPos));
                clusterBox = (clusterBox == null) ? b : clusterBox.union(b);
            }

            if (clusterBox == null) continue;

            float distance = (float) mc.gameRenderer.getCamera().getCameraPos().distanceTo(clusterBox.getCenter());
            if (distance < 1) continue;

            Vector4d vec4d = Projection.getVector4D(clusterBox);
            if (Projection.cantSee(vec4d)) continue;

            List<StackedItem> stackedItems = new ArrayList<>();
            for (ItemEntity item : cluster) {
                ItemStack stack = item.getStack();
                if (stack.isEmpty()) continue;

                boolean merged = false;
                for (StackedItem si : stackedItems) {
                    if (ItemStack.areItemsAndComponentsEqual(si.stack, stack)) {
                        si.count += stack.getCount();
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    stackedItems.add(new StackedItem(stack.copy(), stack.getCount()));
                }
            }

            if (stackedItems.isEmpty()) continue;

            stackedItems.sort((a, b) -> Integer.compare(b.count, a.count));

            List<ClusterRow> rows = new ArrayList<>();
            int maxDisplay = 10;
            int total = stackedItems.size();
            int countToShow = Math.min(total, maxDisplay);

            for (int i = 0; i < countToShow; i++) {
                StackedItem si = stackedItems.get(i);
                String line = si.stack.getFormattedName().getString() + Formatting.GRAY + " x" + Formatting.WHITE + si.count;
                TextFactoryEvent nameEvent = new TextFactoryEvent(line);
                nameEvent.hook();
                rows.add(new ClusterRow(si.stack, nameEvent.getText()));
            }

            if (total > maxDisplay) {
                rows.add(new ClusterRow(null, Formatting.GRAY + "+ ещё " + Formatting.WHITE + (total - maxDisplay)));
            }

            renderItemClusterPlate(context, rows, (float) Projection.centerX(vec4d), (float) vec4d.y, scale);
        }
    }

    private void renderItemClusterPlate(DrawContext context, List<ClusterRow> rows, float centerX, float topY, float scale) {
        if (rows.isEmpty()) return;

        float fontSize = 6.5f * scale;
        float iconSize = 8.5f * scale;
        float iconSpacing = 3 * scale;
        float paddingX = 4 * scale;
        float paddingY = 3.5F * scale;
        float rowHeight = 11 * scale;

        float maxContentWidth = 0;
        for (ClusterRow row : rows) {
            float textW = Fonts.gt_regular.getWidth(row.text(), fontSize);
            float contentW = (iconSize + iconSpacing + textW);
            if (contentW > maxContentWidth) {
                maxContentWidth = contentW;
            }
        }

        float wr = maxContentWidth + paddingX * 2;
        float h = rows.size() == 1 ? 15 * scale : paddingY * 2 + rows.size() * rowHeight;

        float bgX = centerX - wr / 2f;
        float bgY = topY - h;

        drawDefaultTagPanel(bgX, bgY, wr, h, 3.5f * scale, false, null);

        for (int i = 0; i < rows.size(); i++) {
            ClusterRow row = rows.get(i);
            float rowCenterY = (rows.size() == 1) ? (bgY + h / 2f) : (bgY + paddingY + i * rowHeight + rowHeight / 2f);

            if (row.stack() != null && !row.stack().isEmpty()) {
                float iconCenterX = bgX + paddingX + iconSize / 2f;
                float iconCenterY = rowCenterY - 0.5F * scale;
                ItemRender.drawItemCenteredWithContext(context, row.stack(), iconCenterX, iconCenterY, iconSize, 1.0F);
            }

            float textX = bgX + paddingX + iconSize + iconSpacing;
            float textY = rowCenterY - Fonts.gt_regular.getHeight(fontSize) / 2f - 0.1F * scale;
            Fonts.gt_regular.draw(row.text(), textX, textY, fontSize, ColorUtil.WHITE);
        }
    }

    private record ClusterRow(ItemStack stack, String text) {}

    private static class StackedItem {
        final ItemStack stack;
        int count;

        StackedItem(ItemStack stack, int count) {
            this.stack = stack;
            this.count = count;
        }
    }

    private void renderHandItems(DrawContext context, PlayerEntity entity, float centerX, float feetY, float scale) {
        ItemStack offHand = entity.getOffHandStack();
        ItemStack mainHand = entity.getMainHandStack();

        List<ItemStack> hands = new ArrayList<>();
        if (!offHand.isEmpty()) hands.add(offHand);
        if (!mainHand.isEmpty()) hands.add(mainHand);
        if (hands.isEmpty()) return;

        float fontSize = 5.8f * scale;
        float paddingX = 3.5f * scale;
        float rowH = 11.0f * scale;
        float gap = 1.5f * scale;

        boolean isFriend = Client.get().friendManager().isFriend(entity.getName().getString());
        float y = feetY + 2.0f * scale;

        for (ItemStack stack : hands) {
            String name = toColoredString(stack.getFormattedName());
            if (stack.getCount() > 1) {
                name += " §7x" + stack.getCount();
            }
            float textWidth = Fonts.gt_regular.getWidth(name, fontSize);
            float wr = textWidth + paddingX * 2.0f;
            float bgX = centerX - wr / 2.0f;

            drawDefaultTagPanel(bgX, y, wr, rowH, 2.0f * scale, isFriend, entity);

            float textX = bgX + paddingX;
            float textY = y + (rowH - Fonts.gt_regular.getHeight(fontSize)) * 0.5f - 0.2f * scale;
            Fonts.gt_regular.draw(name, textX, textY, fontSize, ColorUtil.WHITE);

            y += rowH + gap;
        }
    }

    public static boolean hasArmor(PlayerEntity p) {
        return !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                || !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                || !p.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                || !p.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private float getHealth(LivingEntity entity) {
        float hp = entity.getHealth() + entity.getAbsorptionAmount();
        if (entity instanceof PlayerEntity player && mc.world != null) {
            ScoreboardObjective scoreBoard = mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
            if (scoreBoard != null) {
                MutableText text = ReadableScoreboardScore.getFormattedScore(
                        mc.world.getScoreboard().getScore(player, scoreBoard),
                        scoreBoard.getNumberFormatOr(StyledNumberFormat.EMPTY)
                );
                try {
                    hp = Float.parseFloat(ColorUtil.removeFormatting(text.getString()));
                } catch (Exception ignored) {}
            }
        }
        return ServerUtil.isCopyTime() ? entity.getHealth() : MathHelper.clamp(hp, 0, entity.getMaxHealth() + entity.getAbsorptionAmount());
    }

    private static String toColoredString(Text text) {
        StringBuilder sb = new StringBuilder();
        text.visit((style, str) -> {
            TextColor tc = style.getColor();
            if (tc != null) sb.append("§#").append(String.format("%06X", tc.getRgb()));
            sb.append(str);
            return Optional.empty();
        }, net.minecraft.text.Style.EMPTY);
        return sb.toString();
    }
}
