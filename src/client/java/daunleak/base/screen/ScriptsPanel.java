package daunleak.base.screen;

import daunleak.base.Client;
import daunleak.base.display.ClickGui;
import daunleak.base.script.ScriptManager;
import daunleak.base.theme.ThemeColor;
import daunleak.base.utils.animation.satoshi.Animation;
import daunleak.base.utils.animation.satoshi.Direction;
import daunleak.base.utils.animation.satoshi.EaseInOutQuad;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.math.MathUtil;
import daunleak.base.utils.other.GuiSounds;
import daunleak.base.utils.render.RenderUtil;
import daunleak.base.utils.render.Scissor;
import daunleak.base.utils.render.font.Fonts;
import org.joml.Vector4f;
import daunleak.base.utils.math.InputCodes;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

public class ScriptsPanel {
    private final Vector4f bounds = new Vector4f(0.0f, 0.0f, 175.0f, 295.0f);
    private boolean codeEditing = false;
    private float editorScroll = 0;
    private final HashMap<String, Animation> anims = new HashMap<>();

    public Vector4f getBounds() {
        return bounds;
    }

    public boolean isEditingCode() {
        return codeEditing;
    }

    public void setEditingCode(boolean codeEditing) {
        this.codeEditing = codeEditing;
    }

    private float getScale() {
        ClickGui clickGui = Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(ClickGui.class) : null;
        return clickGui != null ? clickGui.size.getValue() : 1.0f;
    }

    private Animation getAnim(String key) {
        return anims.computeIfAbsent(key, k -> new EaseInOutQuad(220, 1, Direction.BACKWARDS));
    }

    public static String getClipboardString() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.keyboardHandler != null) {
                String str = mc.keyboardHandler.getClipboard();
                if (str != null && !str.isEmpty()) return str;
            }
        } catch (Throwable ignored) {}
        try {
            String clipboard = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
            if (clipboard != null && !clipboard.isEmpty()) return clipboard;
        } catch (Throwable ignored) {}
        return "";
    }

    public static void setClipboardString(String text) {
        if (text == null) text = "";
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.keyboardHandler != null) {
                mc.keyboardHandler.setClipboard(text);
            }
        } catch (Throwable ignored) {}
        try {
            java.awt.datatransfer.StringSelection selection = new java.awt.datatransfer.StringSelection(text);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
        } catch (Throwable ignored) {}
    }

    public void pasteFromClipboard() {
        String clip = getClipboardString();
        if (clip != null && !clip.isEmpty()) {
            ScriptManager mgr = ScriptManager.get();
            clip = clip.replace("\r\n", "\n").replace("\r", "\n");
            if (mgr.getScriptText().trim().isEmpty() || mgr.getScriptText().equals(ScriptManager.DEFAULT_LUA_TEMPLATE)) {
                mgr.setScriptText(clip);
            } else {
                mgr.setScriptText(mgr.getScriptText() + "\n" + clip);
            }
            codeEditing = true;
            GuiSounds.editCommit();
        }
    }

    public void render(GuiGraphicsExtractor context, double mouseX, double mouseY, float delta, float globalAlpha) {
        float scale = getScale();
        float x = bounds.x;
        float y = bounds.y;
        float w = bounds.z;
        float h = bounds.w;

        ScriptManager mgr = ScriptManager.get();
        int hudColor = ThemeColor.getHudColor(globalAlpha);
        float panelRadius = 7.0f * scale;

        int panelBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * globalAlpha);
        RenderUtil.Render2D.glow(x, y, w, h, ColorUtil.getColor(0, 0.18f * globalAlpha), panelRadius, 12, 1);
        RenderUtil.Blur.blur(x, y, w, h, 1.0f * globalAlpha, panelRadius, panelBg);
        RenderUtil.Render2D.rect(x, y, w, h, panelBg, panelRadius);

        int borderColor = ThemeColor.getHudOutline(globalAlpha * 0.35f);
        RenderUtil.Render2D.outline(x, y, w, h, 0.5f * scale, borderColor, panelRadius);

        float headerBoxX = x + 5.0f * scale;
        float headerBoxY = y + 5.0f * scale;
        float headerBoxW = w - 10.0f * scale;
        float headerBoxH = 18.0f * scale;

        float headerCenterY = headerBoxY + (headerBoxH / 2.0f);
        float titleX = headerBoxX + 4.0f * scale;
        Fonts.gt_regular.draw("Script", titleX, headerCenterY - Fonts.gt_regular.getHeight(6.2f * scale) / 2.0f + 0.3f * scale, 6.2f * scale, hudColor);
        float titleW = Fonts.gt_regular.getWidth("Script", 6.2f * scale);

        float iconSize = 9.0f * scale;
        float iconX = headerBoxX + headerBoxW - iconSize - 4.0f * scale;
        Fonts.clickgui.draw("D", iconX, headerCenterY - Fonts.clickgui.getHeight(iconSize) / 2.0f + 0.4f * scale, iconSize, hudColor);

        if (mgr.getStatusMessage() != null && !mgr.getStatusMessage().isEmpty()) {
            int statusColor = mgr.isHasErrors()
                    ? ColorUtil.getColor(255, 110, 110, (int) (globalAlpha * 255))
                    : (mgr.isModified()
                    ? ColorUtil.getColor(255, 195, 110, (int) (globalAlpha * 255))
                    : ColorUtil.getColor(110, 255, 160, (int) (globalAlpha * 255)));

            float statusX = titleX + titleW + 8.0f * scale;
            float maxStatusW = Math.max(0, iconX - statusX - 6.0f * scale);
            float statusFontSize = 4.8f * scale;
            String status = mgr.getStatusMessage();

            if (maxStatusW > 30.0f * scale) {
                while (status.length() > 4 && Fonts.gt_regular.getWidth(status + "...", statusFontSize) > maxStatusW) {
                    status = status.substring(0, status.length() - 2);
                }
                if (status.length() < mgr.getStatusMessage().length()) {
                    status += "...";
                }
                Fonts.gt_regular.draw(status, statusX, headerCenterY - Fonts.gt_regular.getHeight(statusFontSize) / 2.0f + 0.2f * scale, statusFontSize, statusColor);
            }
        }

        float pad = 5.0f * scale;
        float contentW = w - pad * 2.0f;
        float contentX = x + pad;

        float startY = y + 26.0f * scale;
        float endY = y + h - pad;

        float compileH = 16.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 14.0f * scale;

        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY;
        float editorH = btnY - spacing - editorY;

        int editorBg = ColorUtil.replAlpha(ColorUtil.background(), 0.55f * globalAlpha);
        float editorRadius = 7.0f * scale;
        RenderUtil.Render2D.glow(contentX, editorY, contentW, editorH, ColorUtil.getColor(0, 0.18f * globalAlpha), editorRadius, 12, 1);
        RenderUtil.Blur.blur(contentX, editorY, contentW, editorH, 1.0f * globalAlpha, editorRadius, editorBg);
        RenderUtil.Render2D.rect(contentX, editorY, contentW, editorH, editorBg, editorRadius);

        int outlineColor = codeEditing ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.9f) : ThemeColor.getHudOutline(globalAlpha * 0.3f);
        RenderUtil.Render2D.outline(contentX, editorY, contentW, editorH, 0.5f * scale, outlineColor, editorRadius);

        String[] lines = mgr.getScriptText().split("\n", -1);
        float lineH = 7.8f * scale;
        float codeFontSize = 5.4f * scale;
        float lineNumW = 18.0f * scale;

        float totalLinesHeight = lines.length * lineH + 6.0f * scale;
        float maxScroll = Math.max(0, totalLinesHeight - editorH);
        if (editorScroll > maxScroll) editorScroll = maxScroll;
        if (editorScroll < 0) editorScroll = 0;

        Scissor.enable(contentX + 1.0f * scale, editorY + 2.0f * scale, contentW - 2.0f * scale, editorH - 4.0f * scale, 2);

        float lineY = editorY + 3.5f * scale - editorScroll;
        for (int i = 0; i < lines.length; i++) {
            if (lineY + lineH >= editorY && lineY <= editorY + editorH) {
                String lineNum = String.valueOf(i + 1);
                Fonts.gt_regular.draw(lineNum, contentX + 4.0f * scale, lineY, codeFontSize * 0.92f, ThemeColor.getHudText(globalAlpha * 0.4f));

                String text = lines[i];
                int codeTextColor;
                String trimmed = text.trim();
                if (trimmed.startsWith("--") || trimmed.startsWith("//")) {
                    codeTextColor = ColorUtil.getColor(120, 185, 120, (int) (globalAlpha * 220));
                } else if (trimmed.startsWith("local ") || trimmed.startsWith("function ") || trimmed.equals("end")
                        || trimmed.startsWith("if ") || trimmed.startsWith("return") || trimmed.startsWith("then")
                        || trimmed.startsWith("else") || trimmed.startsWith("elseif") || trimmed.startsWith("for ")
                        || trimmed.startsWith("while ") || trimmed.startsWith("var ") || trimmed.startsWith("let ")
                        || trimmed.startsWith("const ") || trimmed.startsWith("import ") || trimmed.equals("true")
                        || trimmed.equals("false") || trimmed.equals("nil") || trimmed.equals("null")) {
                    codeTextColor = ColorUtil.getColor(255, 185, 110, (int) (globalAlpha * 255));
                } else {
                    codeTextColor = ThemeColor.getHudText(globalAlpha * 0.95f);
                }

                Fonts.gt_regular.draw(text, contentX + lineNumW + 4.0f * scale, lineY, codeFontSize, codeTextColor);
            }
            lineY += lineH;
        }

        if (codeEditing && (System.currentTimeMillis() / 400) % 2 == 0) {
            float caretY = editorY + 3.5f * scale - editorScroll + (lines.length - 1) * lineH;
            if (caretY >= editorY && caretY <= editorY + editorH - lineH) {
                String lastLine = lines.length > 0 ? lines[lines.length - 1] : "";
                float lw = Fonts.gt_regular.getWidth(lastLine, codeFontSize);
                RenderUtil.Render2D.rect(contentX + lineNumW + 4.0f * scale + lw + 1.0f * scale, caretY, 0.7f * scale, 5.5f * scale, hudColor, 0.2f * scale);
            }
        }

        Scissor.disable();

        float btnW = (contentW - spacing) / 2.0f;

        float pasteX = contentX;
        boolean pasteHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, pasteX, btnY, btnW, btnH);
        Animation pasteAnim = getAnim("paste");
        pasteAnim.setDirection(pasteHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float pHover = (float) pasteAnim.getOutput();
        int pasteBg = ThemeColor.getHudBg((0.4f + 0.2f * pHover) * globalAlpha);
        RenderUtil.Render2D.rect(pasteX, btnY, btnW, btnH, pasteBg, 4.0f * scale);
        RenderUtil.Render2D.outline(pasteX, btnY, btnW, btnH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * (0.25f + 0.2f * pHover)), 4.0f * scale);
        Fonts.gt_regular.drawCentered("Вставить", pasteX + btnW / 2.0f, btnY + (btnH - Fonts.gt_regular.getHeight(5.2f * scale)) / 2.0f + 0.2f * scale, 5.2f * scale, ColorUtil.getColor(120, 220, 255, (int) (globalAlpha * 255)));

        float clearX = contentX + btnW + spacing;
        boolean clearHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, clearX, btnY, btnW, btnH);
        Animation clearAnim = getAnim("clear");
        clearAnim.setDirection(clearHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float cHover = (float) clearAnim.getOutput();
        int clearBg = ThemeColor.getHudBg((0.4f + 0.2f * cHover) * globalAlpha);
        RenderUtil.Render2D.rect(clearX, btnY, btnW, btnH, clearBg, 4.0f * scale);
        RenderUtil.Render2D.outline(clearX, btnY, btnW, btnH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * (0.2f + 0.2f * cHover)), 4.0f * scale);
        Fonts.gt_regular.drawCentered("Очистить", clearX + btnW / 2.0f, btnY + (btnH - Fonts.gt_regular.getHeight(5.2f * scale)) / 2.0f + 0.2f * scale, 5.2f * scale, ThemeColor.getHudText(globalAlpha * (0.85f + 0.15f * cHover)));

        float compileX = contentX;
        float compileW = contentW;
        boolean compileHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, compileX, compileY, compileW, compileH);
        Animation compileAnim = getAnim("compile");
        compileAnim.setDirection(compileHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float compHover = (float) compileAnim.getOutput();
        int compileBg = mgr.isModified()
                ? ColorUtil.multAlpha(hudColor, globalAlpha * (0.85f + 0.15f * compHover))
                : ThemeColor.getHudBg((0.45f + 0.2f * compHover) * globalAlpha);

        RenderUtil.Render2D.rect(compileX, compileY, compileW, compileH, compileBg, 5.0f * scale);
        RenderUtil.Render2D.outline(compileX, compileY, compileW, compileH, 0.4f * scale, ThemeColor.getHudOutline(globalAlpha * (0.35f + 0.2f * compHover)), 5.0f * scale);
        Fonts.gt_regular.drawCentered("Скомпилировать", compileX + compileW / 2.0f, compileY + (compileH - Fonts.gt_regular.getHeight(5.6f * scale)) / 2.0f + 0.2f * scale, 5.6f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float scale = getScale();
        float x = bounds.x;
        float y = bounds.y;
        float w = bounds.z;
        float h = bounds.w;
        float pad = 5.0f * scale;
        float contentW = w - pad * 2.0f;
        float contentX = x + pad;

        float startY = y + 26.0f * scale;
        float endY = y + h - pad;

        float compileH = 16.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 14.0f * scale;

        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY;
        float editorH = btnY - spacing - editorY;

        float btnW = (contentW - spacing) / 2.0f;
        float pasteX = contentX;
        float clearX = contentX + btnW + spacing;
        float compileX = contentX;
        float compileW = contentW;

        ScriptManager mgr = ScriptManager.get();

        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, contentX, editorY, contentW, editorH)) {
            codeEditing = true;
            GuiSounds.editStart();
            return true;
        } else if (button == 0) {
            codeEditing = false;
        }

        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, pasteX, btnY, btnW, btnH)) {
            pasteFromClipboard();
            return true;
        }

        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, clearX, btnY, btnW, btnH)) {
            mgr.setScriptText("");
            GuiSounds.erase();
            return true;
        }

        if (button == 0 && MathUtil.isHovered((float) mouseX, (float) mouseY, compileX, compileY, compileW, compileH)) {
            boolean ok = mgr.compile();
            if (ok) GuiSounds.editCommit();
            else GuiSounds.erase();
            return true;
        }

        return false;
    }

    public boolean keyPressed(KeyEvent input) {
        int key = input.key();
        boolean isControl = (input.modifiers() & 2) != 0 || (input.modifiers() & 8) != 0
                || InputCodes.getKeyState(Minecraft.getInstance().getWindow().handle(), InputCodes.KEY_LEFT_CONTROL) == InputCodes.PRESS
                || InputCodes.getKeyState(Minecraft.getInstance().getWindow().handle(), InputCodes.KEY_RIGHT_CONTROL) == InputCodes.PRESS;

        if ((key == 86 || key == InputCodes.KEY_V) && isControl) {
            String clip = getClipboardString();
            if (clip != null && !clip.isEmpty()) {
                clip = clip.replace("\r\n", "\n").replace("\r", "\n");
                ScriptManager mgr = ScriptManager.get();
                if (!codeEditing && (mgr.getScriptText().trim().isEmpty() || mgr.getScriptText().equals(ScriptManager.DEFAULT_LUA_TEMPLATE))) {
                    mgr.setScriptText(clip);
                } else {
                    mgr.setScriptText(mgr.getScriptText() + clip);
                }
                codeEditing = true;
                GuiSounds.editCommit();
            }
            return true;
        }

        if (!codeEditing) return false;

        ScriptManager mgr = ScriptManager.get();
        String currentText = mgr.getScriptText();

        if (key == 256) {
            codeEditing = false;
            return true;
        }

        if (key == 257 || key == 335) {
            mgr.setScriptText(currentText + "\n");
            GuiSounds.type();
            return true;
        }

        if (key == 259 && !currentText.isEmpty()) {
            mgr.setScriptText(currentText.substring(0, currentText.length() - 1));
            GuiSounds.erase();
            return true;
        }

        if (key == 258) {
            mgr.setScriptText(currentText + "    ");
            GuiSounds.type();
            return true;
        }

        if ((key == 67 || key == 65 || key == InputCodes.KEY_C || key == InputCodes.KEY_A) && isControl) {
            setClipboardString(currentText);
            GuiSounds.type();
            return true;
        }

        if ((key == 88 || key == InputCodes.KEY_X) && isControl) {
            setClipboardString(currentText);
            mgr.setScriptText("");
            GuiSounds.erase();
            return true;
        }

        if ((key == 83 || key == InputCodes.KEY_S) && isControl) {
            mgr.saveCurrentScript();
            GuiSounds.editCommit();
            return true;
        }

        return false;
    }

    public boolean charTyped(CharacterEvent input) {
        if (!codeEditing) return false;
        if (input.isAllowedChatCharacter()) {
            ScriptManager mgr = ScriptManager.get();
            mgr.setScriptText(mgr.getScriptText() + input.codepointAsString());
            GuiSounds.type();
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        float scale = getScale();
        float pad = 5.0f * scale;
        float contentX = bounds.x + pad;
        float contentW = bounds.z - pad * 2.0f;
        float startY = bounds.y + 26.0f * scale;
        float endY = bounds.y + bounds.w - pad;

        float compileH = 16.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 14.0f * scale;

        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY;
        float editorH = btnY - spacing - editorY;

        if (MathUtil.isHovered((float) mouseX, (float) mouseY, contentX, editorY, contentW, editorH)) {
            ScriptManager mgr = ScriptManager.get();
            String[] lines = mgr.getScriptText().split("\n", -1);
            float lineH = 7.8f * scale;
            float totalLinesHeight = lines.length * lineH + 6.0f * scale;
            float maxScroll = Math.max(0, totalLinesHeight - editorH);
            editorScroll = MathUtil.clamp(editorScroll - (float) amount * 16.0f * scale, 0, maxScroll);
            return true;
        }
        return false;
    }
}

