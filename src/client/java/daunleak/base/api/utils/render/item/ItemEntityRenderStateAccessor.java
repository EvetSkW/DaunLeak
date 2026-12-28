package daunleak.base.api.utils.render.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public interface ItemEntityRenderStateAccessor {
    void itemPhysics$setOnGround(boolean onGround);
    boolean itemPhysics$isOnGround();

    void itemPhysics$setStack(ItemStack stack);
    ItemStack itemPhysics$getStack();

    void itemPhysics$setVelocity(Vec3 velocity);
    Vec3 itemPhysics$getVelocity();

    void itemPhysics$setSubmergedInWater(boolean submerged);
    boolean itemPhysics$isSubmergedInWater();
}
