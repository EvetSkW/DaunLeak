package daunleak.base.api.utils.render.item;

import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

public interface ItemEntityRenderStateAccessor {
    void itemPhysics$setOnGround(boolean onGround);
    boolean itemPhysics$isOnGround();

    void itemPhysics$setStack(ItemStack stack);
    ItemStack itemPhysics$getStack();

    void itemPhysics$setVelocity(Vec3d velocity);
    Vec3d itemPhysics$getVelocity();

    void itemPhysics$setSubmergedInWater(boolean submerged);
    boolean itemPhysics$isSubmergedInWater();
}
