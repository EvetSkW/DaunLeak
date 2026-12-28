package daunleak.base.manager.event_impl;

import com.mojang.blaze3d.vertex.PoseStack;
import daunleak.base.manager.events.Event;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

public class RenderItemEvent extends Event {
    private final PoseStack matrix;
    private final InteractionHand hand;
    private final HumanoidArm arm;

    public RenderItemEvent(PoseStack matrix, InteractionHand hand, HumanoidArm arm) {
        this.matrix = matrix;
        this.hand = hand;
        this.arm = arm;
    }

    public PoseStack getMatrix() {
        return matrix;
    }

    public InteractionHand getHand() {
        return hand;
    }

    public HumanoidArm getArm() {
        return arm;
    }

    public boolean isRightHand() {
        return arm == HumanoidArm.RIGHT;
    }
}
