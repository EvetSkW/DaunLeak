package daunleak.base.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import daunleak.base.Client;
import daunleak.base.module.impl.render.Cape;

import daunleak.base.module.impl.render.CustomSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

@Mixin(AbstractClientPlayer.class)
public abstract class PlayerListEntryMixin {

    @Unique
    private static final Identifier CAPE_ID = Identifier.fromNamespaceAndPath("client", "cape");
    @Unique
    private static final ClientAsset.ResourceTexture CAPE_ASSET = new ClientAsset.ResourceTexture(CAPE_ID);

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void replaceSkinAndCape(CallbackInfoReturnable<PlayerSkin> cir) {
        Cape capeModule = Cape.getInstance();
        if (capeModule == null || !capeModule.isEnabled()) return;

        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        Minecraft client = Minecraft.getInstance();

        if (client.player == null || cir.getReturnValue() == null) return;

        boolean isLocal  = player.getUUID().equals(client.player.getUUID());
        boolean isFriend = Client.get() != null && Client.get().friendManager() != null && Client.get().friendManager().isFriend(player.getName().getString());

        if (capeModule.shouldRenderCape(isLocal, isFriend)) {
            PlayerSkin old = cir.getReturnValue();
            ClientAsset.Texture bodyAsset = old.body();
            PlayerModelType model = old.model();

            cir.setReturnValue(new PlayerSkin(
                    bodyAsset,
                    CAPE_ASSET,
                    CAPE_ASSET,
                    model,
                    old.secure()
            ));
        }
    }
}
