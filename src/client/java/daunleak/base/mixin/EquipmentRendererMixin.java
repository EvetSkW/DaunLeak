package daunleak.base.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.module.impl.render.ArmorDurability;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentRendererMixin {

    @Shadow
    private static int getColorForLayer(EquipmentClientInfo.Layer layer, int dyeColor) {
        throw new AssertionError();
    }

    @Redirect(
            method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/EquipmentLayerRenderer;getColorForLayer(Lnet/minecraft/client/resources/model/EquipmentClientInfo$Layer;I)I"
            )
    )
    private int daunleak$modifyArmorDurabilityColor(
            EquipmentClientInfo.Layer layer,
            int dyeColor,
            EquipmentClientInfo.LayerType layerType,
            ResourceKey<EquipmentAsset> assetKey,
            Model<?> model,
            Object state,
            ItemStack stack,
            PoseStack matrices,
            SubmitNodeCollector queue,
            int light,
            Identifier texture,
            int outline,
            int baseBatchId
    ) {
        int color = getColorForLayer(layer, dyeColor);
        if (color == 0) return 0;

        if (layer.dyeable().isEmpty() && ArmorDurability.isEnabledStatic()) {
            return ArmorDurability.getDurabilityColor(stack, color);
        }
        return color;
    }
}
