package daunleak.base.mixin;

import daunleak.base.api.utils.render.item.ItemEntityRenderStateAccessor;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements ItemEntityRenderStateAccessor {

    @Unique
    private boolean itemPhysics$onGround;
    @Unique
    private ItemStack itemPhysics$stack = ItemStack.EMPTY;
    @Unique
    private Vec3d itemPhysics$velocity = Vec3d.ZERO;
    @Unique
    private boolean itemPhysics$submergedInWater;

    @Override
    public void itemPhysics$setOnGround(boolean onGround) {
        this.itemPhysics$onGround = onGround;
    }

    @Override
    public boolean itemPhysics$isOnGround() {
        return this.itemPhysics$onGround;
    }

    @Override
    public void itemPhysics$setStack(ItemStack stack) {
        this.itemPhysics$stack = stack;
    }

    @Override
    public ItemStack itemPhysics$getStack() {
        return this.itemPhysics$stack;
    }

    @Override
    public void itemPhysics$setVelocity(Vec3d velocity) {
        this.itemPhysics$velocity = velocity;
    }

    @Override
    public Vec3d itemPhysics$getVelocity() {
        return this.itemPhysics$velocity;
    }

    @Override
    public void itemPhysics$setSubmergedInWater(boolean submerged) {
        this.itemPhysics$submergedInWater = submerged;
    }

    @Override
    public boolean itemPhysics$isSubmergedInWater() {
        return this.itemPhysics$submergedInWater;
    }
}
