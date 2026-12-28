package daunleak.base.screen.csgui;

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
import daunleak.base.utils.math.InputCodes;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

public class CsScriptRenderer {

    private boolean codeEditing = false;
    private float editorScroll = 0;
    private final Map<String, Animation> anims = new HashMap<>();

    private Animation getAnim(String key) {
        return anims.computeIfAbsent(key, k -> new EaseInOutQuad(220, 1, Direction.BACKWARDS));
    }

    public boolean isEditingCode() {
        return codeEditing;
    }

    public void setEditingCode(boolean editing) {
        this.codeEditing = editing;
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
            StringSelection selection = new StringSelection(text);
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

    public void render(GuiGraphicsExtractor context, float startX, float startY, float width, float height,
                       float scrollOffset, String searchQuery,
                       double mouseX, double mouseY, float delta, float globalAlpha, float scale) {

        ScriptManager mgr = ScriptManager.get();
        int hudColor = ThemeColor.getHudColor(globalAlpha);
        float radius = 6.0f * scale;

        // Top Status Header
        float titleX = startX + 4.0f * scale;
        float headerY = startY + 2.0f * scale;
        Fonts.sf_bold.draw("Lua Scripts", titleX, headerY, 5.2f * scale, ColorUtil.getColor(240, 238, 250, (int) (globalAlpha * 255)));

        if (mgr.getStatusMessage() != null && !mgr.getStatusMessage().isEmpty()) {
            int statusColor = mgr.isHasErrors()
                    ? ColorUtil.getColor(255, 110, 110, (int) (globalAlpha * 255))
                    : (mgr.isModified()
                    ? ColorUtil.getColor(255, 195, 110, (int) (globalAlpha * 255))
                    : ColorUtil.getColor(110, 255, 160, (int) (globalAlpha * 255)));

            float statusX = titleX + Fonts.sf_bold.getWidth("Lua Scripts", 5.2f * scale) + 10.0f * scale;
            Fonts.gt_regular.draw(mgr.getStatusMessage(), statusX, headerY + 0.5f * scale, 4.4f * scale, statusColor);
        }

        // Layout calculations
        float compileH = 14.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 12.0f * scale;

        float endY = startY + height;
        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY + 12.0f * scale;
        float editorH = btnY - spacing - editorY;

        // Editor Box
        int editorBg = ColorUtil.getColor(16, 15, 21, (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(startX, editorY, width, editorH, editorBg, radius);

        int outlineColor = codeEditing ? ColorUtil.multAlpha(hudColor, globalAlpha * 0.8f) : ColorUtil.getColor(36, 34, 48, (int) (globalAlpha * 220));
        RenderUtil.Render2D.outline(startX, editorY, width, editorH, 0.5f * scale, outlineColor, radius);

        String[] lines = mgr.getScriptText().split("\n", -1);
        float lineH = 7.0f * scale;
        float codeFontSize = 4.8f * scale;
        float lineNumW = 16.0f * scale;

        float totalLinesHeight = lines.length * lineH + 6.0f * scale;
        float maxScroll = Math.max(0, totalLinesHeight - editorH);
        if (editorScroll > maxScroll) editorScroll = maxScroll;
        if (editorScroll < 0) editorScroll = 0;

        Scissor.enable(startX + 1.0f * scale, editorY + 2.0f * scale, width - 2.0f * scale, editorH - 4.0f * scale, 2);

        float lineY = editorY + 3.5f * scale - editorScroll;
        for (int i = 0; i < lines.length; i++) {
            if (lineY + lineH >= editorY && lineY <= editorY + editorH) {
                String lineNum = String.valueOf(i + 1);
                Fonts.gt_regular.draw(lineNum, startX + 4.0f * scale, lineY, codeFontSize * 0.9f, ColorUtil.getColor(80, 78, 98, (int) (globalAlpha * 255)));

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
                    codeTextColor = ColorUtil.getColor(220, 218, 235, (int) (globalAlpha * 255));
                }

                Fonts.gt_regular.draw(text, startX + lineNumW + 4.0f * scale, lineY, codeFontSize, codeTextColor);
            }
            lineY += lineH;
        }

        // Caret
        if (codeEditing && (System.currentTimeMillis() / 400) % 2 == 0) {
            float caretY = editorY + 3.5f * scale - editorScroll + (lines.length - 1) * lineH;
            if (caretY >= editorY && caretY <= editorY + editorH - lineH) {
                String lastLine = lines.length > 0 ? lines[lines.length - 1] : "";
                float lw = Fonts.gt_regular.getWidth(lastLine, codeFontSize);
                RenderUtil.Render2D.rect(startX + lineNumW + 4.0f * scale + lw + 1.0f * scale, caretY, 0.7f * scale, 5.0f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)), 0.2f * scale);
            }
        }

        Scissor.disable();

        // Bottom Action Buttons
        float btnW = (width - spacing) / 2.0f;

        // Paste Button
        float pasteX = startX;
        boolean pasteHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, pasteX, btnY, btnW, btnH);
        Animation pasteAnim = getAnim("paste");
        pasteAnim.setDirection(pasteHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float pHover = (float) pasteAnim.getOutput();
        int pasteBg = ColorUtil.getColor(26 + (int) (6 * pHover), 25, 34, (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(pasteX, btnY, btnW, btnH, pasteBg, 3.5f * scale);
        RenderUtil.Render2D.outline(pasteX, btnY, btnW, btnH, 0.4f * scale, ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 3.5f * scale);
        Fonts.gt_regular.drawCentered("Вставить из буфера", pasteX + btnW / 2.0f, btnY + 2.5f * scale, 4.4f * scale, ColorUtil.getColor(120, 220, 255, (int) (globalAlpha * 255)));

        // Clear Button
        float clearX = startX + btnW + spacing;
        boolean clearHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, clearX, btnY, btnW, btnH);
        Animation clearAnim = getAnim("clear");
        clearAnim.setDirection(clearHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float cHover = (float) clearAnim.getOutput();
        int clearBg = ColorUtil.getColor(26 + (int) (6 * cHover), 25, 34, (int) (globalAlpha * 255));
        RenderUtil.Render2D.rect(clearX, btnY, btnW, btnH, clearBg, 3.5f * scale);
        RenderUtil.Render2D.outline(clearX, btnY, btnW, btnH, 0.4f * scale, ColorUtil.getColor(48, 46, 62, (int) (globalAlpha * 200)), 3.5f * scale);
        Fonts.gt_regular.drawCentered("Очистить скрипт", clearX + btnW / 2.0f, btnY + 2.5f * scale, 4.4f * scale, ColorUtil.getColor(200, 198, 215, (int) (globalAlpha * 240)));

        // Compile Button
        float compileX = startX;
        float compileW = width;
        boolean compileHovered = MathUtil.isHovered((float) mouseX, (float) mouseY, compileX, compileY, compileW, compileH);
        Animation compileAnim = getAnim("compile");
        compileAnim.setDirection(compileHovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float compHover = (float) compileAnim.getOutput();

        int compileBg = mgr.isModified()
                ? ColorUtil.multAlpha(hudColor, globalAlpha * (0.85f + 0.15f * compHover))
                : ColorUtil.getColor(28 + (int) (8 * compHover), 27, 36, (int) (globalAlpha * 255));

        RenderUtil.Render2D.rect(compileX, compileY, compileW, compileH, compileBg, 4.0f * scale);
        RenderUtil.Render2D.outline(compileX, compileY, compileW, compileH, 0.4f * scale,
                mgr.isModified() ? ColorUtil.multAlpha(hudColor, globalAlpha) : ColorUtil.getColor(50, 48, 65, (int) (globalAlpha * 220)), 4.0f * scale);
        Fonts.sf_bold.drawCentered("Скомпилировать скрипт", compileX + compileW / 2.0f, compileY + 3.0f * scale, 4.8f * scale, ColorUtil.getColor(255, 255, 255, (int) (globalAlpha * 255)));
    }

    public boolean mouseClicked(float mouseX, float mouseY, int button, float startX, float startY, float width, float height,
                                float scrollOffset, float scale) {
        float compileH = 14.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 12.0f * scale;

        float endY = startY + height;
        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY + 12.0f * scale;
        float editorH = btnY - spacing - editorY;

        float btnW = (width - spacing) / 2.0f;
        float pasteX = startX;
        float clearX = startX + btnW + spacing;
        float compileX = startX;
        float compileW = width;

        ScriptManager mgr = ScriptManager.get();

        if (button == 0 && MathUtil.isHovered(mouseX, mouseY, startX, editorY, width, editorH)) {
            codeEditing = true;
            GuiSounds.editStart();
            return true;
        } else if (button == 0) {
            codeEditing = false;
        }

        if (button == 0 && MathUtil.isHovered(mouseX, mouseY, pasteX, btnY, btnW, btnH)) {
            pasteFromClipboard();
            return true;
        }

        if (button == 0 && MathUtil.isHovered(mouseX, mouseY, clearX, btnY, btnW, btnH)) {
            mgr.setScriptText("");
            GuiSounds.erase();
            return true;
        }

        if (button == 0 && MathUtil.isHovered(mouseX, mouseY, compileX, compileY, compileW, compileH)) {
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

    public boolean mouseScrolled(double mouseX, double mouseY, double amount, float startX, float startY, float width, float height, float scale) {
        float compileH = 14.0f * scale;
        float spacing = 4.0f * scale;
        float btnH = 12.0f * scale;

        float endY = startY + height;
        float compileY = endY - compileH;
        float btnY = compileY - spacing - btnH;
        float editorY = startY + 12.0f * scale;
        float editorH = btnY - spacing - editorY;

        if (MathUtil.isHovered((float) mouseX, (float) mouseY, startX, editorY, width, editorH)) {
            ScriptManager mgr = ScriptManager.get();
            String[] lines = mgr.getScriptText().split("\n", -1);
            float lineH = 7.0f * scale;
            float totalLinesHeight = lines.length * lineH + 6.0f * scale;
            float maxScroll = Math.max(0, totalLinesHeight - editorH);
            editorScroll = MathUtil.clamp(editorScroll - (float) amount * 16.0f * scale, 0, maxScroll);
            return true;
        }
        return false;
    }
}
