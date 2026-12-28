package daunleak.base.mixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cape;

import daunleak.base.module.impl.render.CustomSkins;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerListEntryMixin {

    @Unique
    private static final Identifier CAPE_ID = Identifier.of("client", "cape");
    @Unique
    private static final AssetInfo.TextureAssetInfo CAPE_ASSET = new AssetInfo.TextureAssetInfo(CAPE_ID);

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void replaceSkinAndCape(CallbackInfoReturnable<SkinTextures> cir) {
        Cape capeModule = Cape.getInstance();
        if (capeModule == null || !capeModule.isEnabled()) return;

        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player == null || cir.getReturnValue() == null) return;

        boolean isLocal  = player.getUuid().equals(client.player.getUuid());
        boolean isFriend = Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(player.getName().getString());

        if (capeModule.shouldRenderCape(isLocal, isFriend)) {
            SkinTextures old = cir.getReturnValue();
            AssetInfo.TextureAsset bodyAsset = old.body();
            PlayerSkinType model = old.model();

            cir.setReturnValue(new SkinTextures(
                    bodyAsset,
                    CAPE_ASSET,
                    CAPE_ASSET,
                    model,
                    old.secure()
            ));
        }
    }
}
