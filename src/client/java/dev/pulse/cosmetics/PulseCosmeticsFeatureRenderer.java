/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.render.command.OrderedRenderCommandQueue
 *  net.minecraft.client.render.entity.feature.FeatureRenderer
 *  net.minecraft.client.render.entity.feature.FeatureRendererContext
 *  net.minecraft.client.render.entity.model.PlayerEntityModel
 *  net.minecraft.client.render.entity.state.PlayerEntityRenderState
 *  net.minecraft.client.util.math.MatrixStack
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticKind;
import dev.pulse.cosmetics.PulseCommandCapeRenderer;
import dev.pulse.cosmetics.PulseOnlineCosmetics;
import dev.pulse.cosmetics.VersionCompat;
import dev.pulse.cosmetics.pulserender.PulseCommandGeoRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

public final class PulseCosmeticsFeatureRenderer
extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final long START_NANOS = System.nanoTime();

    public PulseCosmeticsFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (state.invisible || state.spectator) {
            return;
        }
        float time = (float)((double)(System.nanoTime() - START_NANOS) / 1.0E9);
        boolean moving = Math.abs(limbDistance) > 0.01f;
        this.renderGeometry(CosmeticCategory.BODYWEAR, matrices, queue, light, state, moving, time);
        this.renderCape(matrices, queue, light, state, time);
        this.renderGeometry(CosmeticCategory.WINGS, matrices, queue, light, state, moving, time);
        this.renderGeometry(CosmeticCategory.HAT, matrices, queue, light, state, moving, time);
    }

    private void renderGeometry(CosmeticCategory category, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, boolean moving, float time) {
        CosmeticEntry entry = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, category);
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY) {
            return;
        }
        matrices.push();
        if (category == CosmeticCategory.HAT) {
            VersionCompat.applyModelPart(((PlayerEntityModel)this.getContextModel()).head, matrices);
            matrices.scale(1.08f, 1.08f, 1.08f);
            switch (entry.id()) {
                case 85: {
                    break;
                }
                case 92: {
                    matrices.translate(0.0, 0.0, -0.00625);
                    break;
                }
                case 96: {
                    matrices.translate(0.0, 0.0, -0.06875);
                    break;
                }
                case 88: 
                case 97: 
                case 125: {
                    matrices.translate(0.0, 0.0625, 0.0);
                    break;
                }
                case 98: {
                    break;
                }
                case 48: 
                case 49: 
                case 50: 
                case 53: 
                case 57: {
                    matrices.translate(0.0, -0.365, 0.0);
                    break;
                }
                case 80: {
                    matrices.translate(0.0, 0.06, 0.0);
                    break;
                }
                default: {
                    matrices.translate(0.0, -0.15, 0.0);
                    break;
                }
            }
        } else if (category == CosmeticCategory.BODYWEAR) {
            VersionCompat.applyModelPart(((PlayerEntityModel)this.getContextModel()).body, matrices);
            matrices.translate(0.0, 0.25, 0.0);
        } else if (category == CosmeticCategory.WINGS) {
            VersionCompat.applyModelPart(((PlayerEntityModel)this.getContextModel()).body, matrices);
            matrices.translate(0.0, 0.27, 0.0);
        }
        PulseCommandGeoRenderer.render(entry, matrices, queue, light, state.isGliding, state.isSwimming, state.isInSneakingPose, moving, time);
        matrices.pop();
    }

    private void renderCape(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float time) {
        CosmeticEntry cape = PulseOnlineCosmetics.getInstance().entryForEntity(state.id, CosmeticCategory.CAPE);
        if (cape == null || cape.kind() != CosmeticKind.CAPE) {
            return;
        }
        matrices.push();
        VersionCompat.applyModelPart(((PlayerEntityModel)this.getContextModel()).body, matrices);
        PulseCommandCapeRenderer.render(cape, matrices, queue, light, time, state);
        matrices.pop();
    }
}

