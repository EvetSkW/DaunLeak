package daunleak.base.manager.event_impl;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.manager.events.CancellableEvent;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

@FieldDefaults(level = AccessLevel.PRIVATE)
@AllArgsConstructor
@Getter
@Setter
public class HandAnimationEvent extends CancellableEvent {
    PoseStack matrices;
    InteractionHand hand;
    float swingProgress;
    float equipProgress;
    HumanoidArm arm;

}

