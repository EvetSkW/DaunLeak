package daunleak.base.utils.render;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.fog.FogRenderer;

public interface IGameRenderer {
    GuiRenderer daunleak$getGuiRenderer();
    FogRenderer daunleak$getFogRenderer();
    GuiRenderState daunleak$getGuiState();
    void daunleak$flushGui();
}
