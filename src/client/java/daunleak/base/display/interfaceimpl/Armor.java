package daunleak.base.display.interfaceimpl;

import daunleak.base.display.InterFace;
import daunleak.base.manager.event_impl.EventDisplay;
import daunleak.base.manager.event_impl.MousePressEvent;
import daunleak.base.module.api.settings.impl.DragSetting;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.render.ItemRender;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class Armor implements IMinecraft {

    private final Animation animation1 = new EaseInOutQuad(250, 1);

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private List<ItemStack> previewStacks;

    public boolean onMouseClick(MousePressEvent event) {
        return false;
    }

    public Armor() {
    }

    private List<ItemStack> getPreviewStacks() {
        if (previewStacks == null) {
            previewStacks = new ArrayList<>();

            ItemStack helm = new ItemStack(Items.NETHERITE_HELMET);
            // Undamaged -> no bar!

            ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
            chest.setDamageValue((int) (chest.getMaxDamage() * 0.20F)); // 20% damage -> green bar!

            ItemStack legs = new ItemStack(Items.NETHERITE_LEGGINGS);
            legs.setDamageValue((int) (legs.getMaxDamage() * 0.55F)); // 55% damage -> yellow bar!

            ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
            boots.setDamageValue((int) (boots.getMaxDamage() * 0.85F)); // 85% damage -> red bar!

            previewStacks.add(helm);
            previewStacks.add(chest);
            previewStacks.add(legs);
            previewStacks.add(boots);
        }
        return previewStacks;
    }

    private boolean isAllArmorEmpty() {
        if (mc.player == null) return true;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!mc.player.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
        if (mc.player == null || mc.level == null) return;

        float S = InterFace.getInstance().sizeHud.getValue() * 1.06F;

        float ITEM_SIZE = 16.0F * S;
        float ITEM_GAP = 3.5F * S;

        boolean isPreviewMode = (mc.gui.screen() instanceof ChatScreen) && isAllArmorEmpty();
        boolean allEmpty = isAllArmorEmpty();
        boolean closeCondition = allEmpty && !(mc.gui.screen() instanceof ChatScreen);

        animation1.setDirection(closeCondition ? Direction.BACKWARDS : Direction.FORWARDS);
        float animAlpha = animation1.getOutput();

        if (closeCondition && animAlpha <= 0.005F) {
            dragSetting.active = false;
            return;
        }

        dragSetting.active = !closeCondition;

        // Collect visible armor stacks
        List<ItemStack> visibleStacks = new ArrayList<>();
        if (isPreviewMode) {
            visibleStacks.addAll(getPreviewStacks());
        } else {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    visibleStacks.add(stack);
                }
            }
        }

        int count = visibleStacks.size();
        if (count == 0) return;

        float totalW = count * ITEM_SIZE + (count - 1) * ITEM_GAP;
        float totalH = ITEM_SIZE;

        float screenWidth = (float) mc.getWindow().getScreenWidth() / 2.0F;
        float screenHeight = (float) mc.getWindow().getScreenHeight() / 2.0F;

        float currentScale = (float) mc.getWindow().getGuiScale();
        float scaleFix = currentScale > 0.0F ? (2.0F / currentScale) : 1.0F;

        // Position modes
        boolean isNextToHotbar = interFace == null
                || interFace.armorPosition.getValue().equalsIgnoreCase("Рядом с хотбаром")
                || interFace.armorPosition.getValue().equalsIgnoreCase("Как на скрине")
                || interFace.armorPosition.getValue().toLowerCase().contains("хотбар");

        boolean isAboveHunger = interFace != null && (
                interFace.armorPosition.getValue().equalsIgnoreCase("Над иконками голода")
                        || interFace.armorPosition.getValue().equalsIgnoreCase("Над голодом")
                        || interFace.armorPosition.getValue().toLowerCase().contains("голод"));

        boolean isCustomHotbar = interFace != null && interFace.element.getValue("Hotbar");

        float targetX;
        float targetY;

        if (isNextToHotbar) {
            if (isCustomHotbar) {
                targetX = interFace.hotbar.position.x + interFace.hotbar.size.x + 4.0F * S;
                targetY = interFace.hotbar.position.y + (interFace.hotbar.size.y - totalH) / 2.0F;
            } else {
                float vanillaHalfHotbar = 91.0F * scaleFix;
                targetX = screenWidth / 2.0F + vanillaHalfHotbar + 5.0F * S;
                targetY = screenHeight - 19.5F * scaleFix;
            }
            dragSetting.structure = true;
            dragSetting.position.set(targetX, targetY);
            dragSetting.targetPosition.set(targetX, targetY);
        } else if (isAboveHunger) {
            float hungerLeft = screenWidth / 2.0F + 10.0F * scaleFix;
            float hungerRight = screenWidth / 2.0F + 91.0F * scaleFix;
            float hungerCenterX = (hungerLeft + hungerRight) / 2.0F;

            targetX = hungerCenterX - totalW / 2.0F;
            if (isCustomHotbar) {
                targetY = interFace.hotbar.position.y - totalH - 20.0F * S;
            } else {
                targetY = screenHeight - 48.0F * scaleFix - totalH;
            }
            dragSetting.structure = true;
            dragSetting.position.set(targetX, targetY);
            dragSetting.targetPosition.set(targetX, targetY);
        } else {
            dragSetting.structure = false;
            targetX = dragSetting.position.x;
            targetY = dragSetting.position.y;
        }

        dragSetting.size.set(totalW, totalH);

        float x = targetX;
        float y = targetY;

        float armorAlphaValue = interFace != null ? interFace.armorAlphaValue : 1.0F;
        float totalAlpha = animAlpha * armorAlphaValue;

        if (totalAlpha <= 0.005F) return;

        // Render each armor item with its inventory overlay (durability bar on top when damaged, no bar if undamaged)
        for (int i = 0; i < count; i++) {
            ItemStack stack = visibleStacks.get(i);
            float itemX = x + i * (ITEM_SIZE + ITEM_GAP);
            float itemY = y;

            float centerX = itemX + ITEM_SIZE / 2.0F;
            float centerY = itemY + ITEM_SIZE / 2.0F;

            ItemRender.drawItemWithOverlay(eventDisplay.getDrawContext(), stack, centerX, centerY, ITEM_SIZE, totalAlpha);
        }
    }
}
