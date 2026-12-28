package daunleak.base.display.interfaceimpl;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.display.InterFace;
import daunleak.base.module.impl.player.ClickPearl;
import daunleak.base.module.impl.player.ServerAssistant;
import daunleak.base.module.impl.player.ServerAssistant.HelperBind;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.Keyboard;
import daunleak.base.utils.render.DrawBatcher;
import daunleak.base.utils.render.ItemRender;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.font.Font;
import daunleak.base.utils.render.font.Fonts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ItemHud implements IMinecraft {

    private static float S = 1.0F;

    private final Animation animation1 = new EaseInOutQuad(300, 1);
    private final Map<String, ItemStack> lastKnownStacks = new LinkedHashMap<>();

    private record DisplayItem(String id, ItemStack stack, int key, int count) {}

    public void onMouseClick(MousePressEvent event) {
    }

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null) return;

        S = InterFace.getInstance().sizeHud.getValue();

        float blurValue = interFace.itemHudBlurValue;
        float alphaValue = interFace.itemHudAlphaValue;

        boolean isChat = mc.gui.screen() instanceof ChatScreen;

        List<DisplayItem> items = new ArrayList<>();


        // 2. ServerAssistant helper binds
        ServerAssistant assistant = ServerAssistant.INSTANCE != null
                ? ServerAssistant.INSTANCE
                : Client.get().moduleManager().get(ServerAssistant.class);
        if (assistant != null && assistant.isEnabled()) {
            for (HelperBind bind : assistant.getActiveHelperBinds()) {
                if (bind.bind() != null && bind.bind().get() > 0) {
                    int count = assistant.getItemCountForBind(bind);
                    if (count > 0 || isChat) {
                        ItemStack st = assistant.findStackForBind(bind);
                        if (st == null || st.isEmpty()) {
                            st = lastKnownStacks.getOrDefault(bind.name(), bind.stack());
                        } else {
                            lastKnownStacks.put(bind.name(), st.copy());
                        }
                        items.add(new DisplayItem(bind.name(), st, bind.bind().get(), isChat && count == 0 ? 4 : count));
                    }
                }
            }
        }

        // 3. Fallback preview if empty in ChatScreen
        if (items.isEmpty() && isChat) {
            setupPreviewItems(items);
        }

        boolean isEmpty = items.isEmpty();
        boolean closeCondition = isEmpty && !isChat;

        animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        dragSetting.active = !closeCondition;

        float alpha = animation1.getOutput();
        if (closeCondition && alpha <= 0.01F) return;

        float hudAlpha = interFace.alphaHUD.getValue();
        float cardAlpha = (isChat ? 1.0F : alpha) * alphaValue;

        // Perfect geometric proportions
        float BAR_H = 14.5F * S;
        float RADIUS = 4.5F * S;
        float PAD_X = 5.5F * S;
        float ITEM_GAP = 5.2F * S;
        float ICON_SIZE = 8.5F * S;
        float KEY_FONT_SIZE = 5.2F * S;
        float COUNT_FONT_SIZE = 3.6F * S;
        float ICON_KEY_GAP = 2.8F * S;

        Font keyFont = Fonts.sf_bold;
        Font countFont = Fonts.sf_bold;

        // Calculate total width with proper spacing
        float totalItemsW = 0F;
        for (int i = 0; i < items.size(); i++) {
            DisplayItem item = items.get(i);
            String keyName = formatKeyName(item.key);
            float keyW = keyFont.getWidth(keyName, KEY_FONT_SIZE);
            totalItemsW += ICON_SIZE + ICON_KEY_GAP + keyW;
            if (i < items.size() - 1) {
                totalItemsW += ITEM_GAP;
            }
        }

        float totalW = Math.max(30.0F * S, PAD_X * 2F + totalItemsW);

        float x = dragSetting.position.x;
        float y = dragSetting.position.y;

        // Unified background plate for the entire bar
        int bg = ColorUtil.getColor(18, 20, 24, cardAlpha * 0.85F);
        RenderUtil.Render2D.glow(x, y, totalW, BAR_H - 0.5F, ColorUtil.replAlpha(ColorUtil.getColor(0), cardAlpha * 0.12F), RADIUS, 7, 1);
        RenderUtil.Blur.blur(x, y, totalW, BAR_H, cardAlpha * blurValue, RADIUS, ColorUtil.replAlpha(ColorUtil.background(), cardAlpha * hudAlpha * 0.6F));
        RenderUtil.Render2D.rect(x, y, totalW, BAR_H, bg, RADIUS);

        // Flush background plate so it is drawn behind items
        DrawBatcher.flushPending();

        float centerY = y + BAR_H / 2F;

        // Pass 1: Draw item icons
        float curX = x + PAD_X;
        for (DisplayItem item : items) {
            String keyName = formatKeyName(item.key);
            float keyW = keyFont.getWidth(keyName, KEY_FONT_SIZE);

            float iconCenterX = curX + ICON_SIZE / 2F;
            float iconCenterY = centerY;

            if (ItemRender.needsContextRender(item.stack)) {
                ItemRender.drawItemCenteredNoOverlay(eventDisplay.getDrawContext(), item.stack, iconCenterX, iconCenterY, ICON_SIZE, cardAlpha);
            } else {
                net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = ItemRender.getSpriteForStack(item.stack);
                if (sprite != null) {
                    ItemRender.drawItemCentered(item.stack, iconCenterX, iconCenterY, ICON_SIZE / 16F, cardAlpha);
                } else {
                    ItemRender.drawItemCenteredNoOverlay(eventDisplay.getDrawContext(), item.stack, iconCenterX, iconCenterY, ICON_SIZE, cardAlpha);
                }
            }

            curX += ICON_SIZE + ICON_KEY_GAP + keyW + ITEM_GAP;
        }

        // Flush items (both 2D sprite pipeline and Minecraft DrawContext item pipeline)
        DrawBatcher.flushPending();
        ItemRender.flushGui();

        // Pass 2: Draw custom count numbers and key labels (rendered on top of items)
        curX = x + PAD_X;
        for (DisplayItem item : items) {
            String keyName = formatKeyName(item.key);
            float keyW = keyFont.getWidth(keyName, KEY_FONT_SIZE);

            float iconCenterX = curX + ICON_SIZE / 2F;

            // 1. Count overlay in custom font Fonts.sf_bold (guaranteed on top of item)
            // Displays count for all items, including count == 1
            if (item.count >= 1) {
                String countStr = String.valueOf(item.count);
                float countW = countFont.getWidth(countStr, COUNT_FONT_SIZE);
                float countX = (iconCenterX + ICON_SIZE / 2F) - countW + 0.3F * S;
                float countY = (centerY + ICON_SIZE / 2F) - 3.8F * S;
                int shadowCol = ColorUtil.getColor(0, 0, 0, (int) (220 * cardAlpha));
                countFont.draw(countStr, countX + 0.4F * S, countY + 0.4F * S, COUNT_FONT_SIZE, shadowCol);
                countFont.draw(countStr, countX, countY, COUNT_FONT_SIZE, ColorUtil.getColor(255, 255, 255, (int) (255 * cardAlpha)));
            }

            // 2. Key label with exact vertical centering
            float keyX = curX + ICON_SIZE + ICON_KEY_GAP;
            float keyY = y + (BAR_H - KEY_FONT_SIZE) / 2F - 0.2F * S;
            keyFont.draw(keyName, keyX, keyY, KEY_FONT_SIZE, ColorUtil.getColor(235, 235, 240, (int) (250 * cardAlpha)));

            curX += ICON_SIZE + ICON_KEY_GAP + keyW + ITEM_GAP;
        }

        dragSetting.size.set(totalW, BAR_H);
    }

    private void setupPreviewItems(List<DisplayItem> items) {
        items.add(new DisplayItem("pearl", new ItemStack(Items.ENDER_PEARL), Keyboard.MOUSE_3.getKey(), 5));
        items.add(new DisplayItem("eye", new ItemStack(Items.ENDER_EYE), Keyboard.KEY_X.getKey(), 4));
        items.add(new DisplayItem("snowball", new ItemStack(Items.SNOWBALL), Keyboard.KEY_U.getKey(), 4));
        items.add(new DisplayItem("scrap", new ItemStack(Items.NETHERITE_SCRAP), Keyboard.KEY_Y.getKey(), 14));
        items.add(new DisplayItem("kelp", new ItemStack(Items.DRIED_KELP), Keyboard.KEY_Z.getKey(), 18));
        items.add(new DisplayItem("sugar", new ItemStack(Items.SUGAR), Keyboard.KEY_F6.getKey(), 63));
        items.add(new DisplayItem("membrane", new ItemStack(Items.PHANTOM_MEMBRANE), Keyboard.MOUSE_4.getKey(), 15));
        items.add(new DisplayItem("wrath", ServerAssistant.createPotionStack(0xFF5555), Keyboard.MOUSE_5.getKey(), 6));
        items.add(new DisplayItem("assassin", ServerAssistant.createPotionStack(0xFF55FF), Keyboard.KEY_N.getKey(), 6));
        items.add(new DisplayItem("paladin", ServerAssistant.createPotionStack(0x55FFFF), Keyboard.KEY_C.getKey(), 1));
        items.add(new DisplayItem("radiation", ServerAssistant.createPotionStack(0x55FF55), Keyboard.KEY_V.getKey(), 8));
        items.add(new DisplayItem("sleep", ServerAssistant.createPotionStack(0x5555FF), Keyboard.KEY_B.getKey(), 1));
    }

    private String formatKeyName(int key) {
        if (key <= 0) return "-";
        String name = Keyboard.keyName(key);
        if (name == null || name.isEmpty() || name.equalsIgnoreCase("NONE")) {
            return "-";
        }
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.startsWith("MS") && upper.length() > 2 && Character.isDigit(upper.charAt(2))) {
            return "M" + upper.substring(2);
        }
        return switch (upper) {
            case "LEFT", "ARROW_LEFT" -> "LEFT";
            case "RIGHT", "ARROW_RIGHT" -> "RIGHT";
            case "UP", "ARROW_UP" -> "UP";
            case "DOWN", "ARROW_DOWN" -> "DOWN";
            case "LEFT_SHIFT", "LSHIFT", "LSH" -> "LS";
            case "RIGHT_SHIFT", "RSHIFT", "RSH" -> "RS";
            case "LEFT_CONTROL", "LCONTROL", "LCTRL" -> "LC";
            case "RIGHT_CONTROL", "RCONTROL", "RCTRL" -> "RC";
            case "LEFT_ALT", "LMENU", "LALT" -> "ALT";
            case "RIGHT_ALT", "RMENU", "RALT" -> "RALT";
            case "SPACE", "SPC" -> "SPC";
            case "MOUSE_1", "BUTTON_1" -> "M1";
            case "MOUSE_2", "BUTTON_2" -> "M2";
            case "MOUSE_3", "BUTTON_3" -> "M3";
            case "MOUSE_4", "BUTTON_4" -> "M4";
            case "MOUSE_5", "BUTTON_5" -> "M5";
            case "INSERT" -> "INS";
            case "DELETE" -> "DEL";
            case "PAGE_UP", "PGUP" -> "PGU";
            case "PAGE_DOWN", "PGDN" -> "PGD";
            case "CAPS_LOCK", "CAPS" -> "CAPS";
            case "ESCAPE", "ESC" -> "ESC";
            default -> upper;
        };
    }
}
