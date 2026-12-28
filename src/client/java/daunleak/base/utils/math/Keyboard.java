package daunleak.base.utils.math;

import lombok.AllArgsConstructor;
import lombok.Getter;
import daunleak.base.utils.math.InputCodes;

import java.util.HashMap;
import java.util.Map;

@Getter
@AllArgsConstructor
public enum Keyboard {

    KEY_SPACE("SPACE", InputCodes.KEY_SPACE),
    KEY_APOSTROPHE("APOSTROPHE", InputCodes.KEY_APOSTROPHE),
    KEY_COMMA("COMMA", InputCodes.KEY_COMMA),
    KEY_MINUS("MINUS", InputCodes.KEY_MINUS),
    KEY_PERIOD("PERIOD", InputCodes.KEY_PERIOD),
    KEY_SLASH("SLASH", InputCodes.KEY_SLASH),
    KEY_0("0", InputCodes.KEY_0),
    KEY_1("1", InputCodes.KEY_1),
    KEY_2("2", InputCodes.KEY_2),
    KEY_3("3", InputCodes.KEY_3),
    KEY_4("4", InputCodes.KEY_4),
    KEY_5("5", InputCodes.KEY_5),
    KEY_6("6", InputCodes.KEY_6),
    KEY_7("7", InputCodes.KEY_7),
    KEY_8("8", InputCodes.KEY_8),
    KEY_9("9", InputCodes.KEY_9),
    KEY_SEMICOLON("SEMICOLON", InputCodes.KEY_SEMICOLON),
    KEY_EQUAL("EQUAL", InputCodes.KEY_EQUAL),
    KEY_A("A", InputCodes.KEY_A),
    KEY_B("B", InputCodes.KEY_B),
    KEY_C("C", InputCodes.KEY_C),
    KEY_D("D", InputCodes.KEY_D),
    KEY_E("E", InputCodes.KEY_E),
    KEY_F("F", InputCodes.KEY_F),
    KEY_G("G", InputCodes.KEY_G),
    KEY_H("H", InputCodes.KEY_H),
    KEY_I("I", InputCodes.KEY_I),
    KEY_J("J", InputCodes.KEY_J),
    KEY_K("K", InputCodes.KEY_K),
    KEY_L("L", InputCodes.KEY_L),
    KEY_M("M", InputCodes.KEY_M),
    KEY_N("N", InputCodes.KEY_N),
    KEY_O("O", InputCodes.KEY_O),
    KEY_P("P", InputCodes.KEY_P),
    KEY_Q("Q", InputCodes.KEY_Q),
    KEY_R("R", InputCodes.KEY_R),
    KEY_S("S", InputCodes.KEY_S),
    KEY_T("T", InputCodes.KEY_T),
    KEY_U("U", InputCodes.KEY_U),
    KEY_V("V", InputCodes.KEY_V),
    KEY_W("W", InputCodes.KEY_W),
    KEY_X("X", InputCodes.KEY_X),
    KEY_Y("Y", InputCodes.KEY_Y),
    KEY_Z("Z", InputCodes.KEY_Z),
    KEY_LEFT_BRACKET("LBRACKET", InputCodes.KEY_LEFT_BRACKET),
    KEY_BACKSLASH("BACKSLASH", InputCodes.KEY_BACKSLASH),
    KEY_RIGHT_BRACKET("RBRACKET", InputCodes.KEY_RIGHT_BRACKET),
    KEY_GRAVE("GRAVE", InputCodes.KEY_GRAVE_ACCENT),
    KEY_WORLD_1("WORLD1", InputCodes.KEY_WORLD_1),
    KEY_WORLD_2("WORLD2", InputCodes.KEY_WORLD_2),

    KEY_ESCAPE("ESCAPE", InputCodes.KEY_ESCAPE),
    KEY_ENTER("ENTER", InputCodes.KEY_ENTER),
    KEY_TAB("TAB", InputCodes.KEY_TAB),
    KEY_BACKSPACE("BACKSPACE", InputCodes.KEY_BACKSPACE),
    KEY_INSERT("INSERT", InputCodes.KEY_INSERT),
    KEY_DELETE("DELETE", InputCodes.KEY_DELETE),
    KEY_RIGHT("RIGHT", InputCodes.KEY_RIGHT),
    KEY_LEFT("LEFT", InputCodes.KEY_LEFT),
    KEY_DOWN("DOWN", InputCodes.KEY_DOWN),
    KEY_UP("UP", InputCodes.KEY_UP),
    KEY_PAGE_UP("PAGEUP", InputCodes.KEY_PAGE_UP),
    KEY_PAGE_DOWN("PAGEDOWN", InputCodes.KEY_PAGE_DOWN),
    KEY_HOME("HOME", InputCodes.KEY_HOME),
    KEY_END("END", InputCodes.KEY_END),
    KEY_CAPS_LOCK("CAPSLOCK", InputCodes.KEY_CAPS_LOCK),
    KEY_SCROLL_LOCK("SCROLLLOCK", InputCodes.KEY_SCROLL_LOCK),
    KEY_NUM_LOCK("NUMLOCK", InputCodes.KEY_NUM_LOCK),
    KEY_PRINT_SCREEN("PRINTSCREEN", InputCodes.KEY_PRINT_SCREEN),
    KEY_PAUSE("PAUSE", InputCodes.KEY_PAUSE),
    KEY_F1("F1", InputCodes.KEY_F1),
    KEY_F2("F2", InputCodes.KEY_F2),
    KEY_F3("F3", InputCodes.KEY_F3),
    KEY_F4("F4", InputCodes.KEY_F4),
    KEY_F5("F5", InputCodes.KEY_F5),
    KEY_F6("F6", InputCodes.KEY_F6),
    KEY_F7("F7", InputCodes.KEY_F7),
    KEY_F8("F8", InputCodes.KEY_F8),
    KEY_F9("F9", InputCodes.KEY_F9),
    KEY_F10("F10", InputCodes.KEY_F10),
    KEY_F11("F11", InputCodes.KEY_F11),
    KEY_F12("F12", InputCodes.KEY_F12),
    KEY_F13("F13", InputCodes.KEY_F13),
    KEY_F14("F14", InputCodes.KEY_F14),
    KEY_F15("F15", InputCodes.KEY_F15),
    KEY_F16("F16", InputCodes.KEY_F16),
    KEY_F17("F17", InputCodes.KEY_F17),
    KEY_F18("F18", InputCodes.KEY_F18),
    KEY_F19("F19", InputCodes.KEY_F19),
    KEY_F20("F20", InputCodes.KEY_F20),
    KEY_F21("F21", InputCodes.KEY_F21),
    KEY_F22("F22", InputCodes.KEY_F22),
    KEY_F23("F23", InputCodes.KEY_F23),
    KEY_F24("F24", InputCodes.KEY_F24),
    KEY_F25("F25", InputCodes.KEY_F25),
    KEY_KP_0("NUMPAD0", InputCodes.KEY_KP_0),
    KEY_KP_1("NUMPAD1", InputCodes.KEY_KP_1),
    KEY_KP_2("NUMPAD2", InputCodes.KEY_KP_2),
    KEY_KP_3("NUMPAD3", InputCodes.KEY_KP_3),
    KEY_KP_4("NUMPAD4", InputCodes.KEY_KP_4),
    KEY_KP_5("NUMPAD5", InputCodes.KEY_KP_5),
    KEY_KP_6("NUMPAD6", InputCodes.KEY_KP_6),
    KEY_KP_7("NUMPAD7", InputCodes.KEY_KP_7),
    KEY_KP_8("NUMPAD8", InputCodes.KEY_KP_8),
    KEY_KP_9("NUMPAD9", InputCodes.KEY_KP_9),
    KEY_KP_DECIMAL("KPDECIMAL", InputCodes.KEY_KP_DECIMAL),
    KEY_KP_DIVIDE("KPDIVIDE", InputCodes.KEY_KP_DIVIDE),
    KEY_KP_MULTIPLY("KPMULTIPLY", InputCodes.KEY_KP_MULTIPLY),
    KEY_KP_SUBTRACT("KPSUBTRACT", InputCodes.KEY_KP_SUBTRACT),
    KEY_KP_ADD("KPADD", InputCodes.KEY_KP_ADD),
    KEY_KP_ENTER("KPENTER", InputCodes.KEY_KP_ENTER),
    KEY_KP_EQUAL("KPEQUAL", InputCodes.KEY_KP_EQUAL),
    KEY_LEFT_SHIFT("LSHIFT", InputCodes.KEY_LEFT_SHIFT),
    KEY_LEFT_CONTROL("LCONTROL", InputCodes.KEY_LEFT_CONTROL),
    KEY_LEFT_ALT("LALT", InputCodes.KEY_LEFT_ALT),
    KEY_LEFT_SUPER("LSUPER", InputCodes.KEY_LEFT_SUPER),
    KEY_RIGHT_SHIFT("RSHIFT", InputCodes.KEY_RIGHT_SHIFT),
    KEY_RIGHT_CONTROL("RCONTROL", InputCodes.KEY_RIGHT_CONTROL),
    KEY_RIGHT_ALT("RALT", InputCodes.KEY_RIGHT_ALT),
    KEY_RIGHT_SUPER("RSUPER", InputCodes.KEY_RIGHT_SUPER),
    KEY_MENU("MENU", InputCodes.KEY_MENU),
    KEY_LAST("LAST", InputCodes.KEY_LAST),

    MOUSE_1("MS1", InputCodes.MOUSE_BUTTON_1),
    MOUSE_2("MS2", InputCodes.MOUSE_BUTTON_2),
    MOUSE_3("MS3", InputCodes.MOUSE_BUTTON_3),
    MOUSE_4("MS4", InputCodes.MOUSE_BUTTON_4),
    MOUSE_5("MS5", InputCodes.MOUSE_BUTTON_5),
    MOUSE_6("MS6", InputCodes.MOUSE_BUTTON_6),
    MOUSE_7("MS7", InputCodes.MOUSE_BUTTON_7),
    MOUSE_8("MS8", InputCodes.MOUSE_BUTTON_8),
    MOUSE_LAST("MOUSELAST", InputCodes.MOUSE_BUTTON_LAST),
    MOUSE_LEFT("MOUSELEFT", InputCodes.MOUSE_BUTTON_LEFT),
    MOUSE_RIGHT("MOUSERIGHT", InputCodes.MOUSE_BUTTON_RIGHT),
    MOUSE_MIDDLE("MOUSEMIDDLE", InputCodes.MOUSE_BUTTON_MIDDLE),

    KEY_NONE("NONE", InputCodes.KEY_UNKNOWN);

    private final String name;
    private final int key;

    @Override
    public String toString() {
        return name;
    }

    private static final Map<Integer, Keyboard> KEY_CODE_MAP = new HashMap<>();
    private static final Map<String, Keyboard> KEY_NAME_MAP = new HashMap<>();

    static {
        for (Keyboard key : Keyboard.values()) {
            KEY_CODE_MAP.put(key.key, key);
            KEY_NAME_MAP.put(key.name.toLowerCase(), key);
        }
        KEY_NAME_MAP.put("\\", KEY_BACKSLASH);
        KEY_NAME_MAP.put("/", KEY_SLASH);
        KEY_NAME_MAP.put("[", KEY_LEFT_BRACKET);
        KEY_NAME_MAP.put("]", KEY_RIGHT_BRACKET);
        KEY_NAME_MAP.put("'", KEY_APOSTROPHE);
        KEY_NAME_MAP.put(";", KEY_SEMICOLON);
        KEY_NAME_MAP.put("-", KEY_MINUS);
        KEY_NAME_MAP.put(".", KEY_PERIOD);
        KEY_NAME_MAP.put(",", KEY_COMMA);
        KEY_NAME_MAP.put("=", KEY_EQUAL);
        KEY_NAME_MAP.put("`", KEY_GRAVE);
        KEY_NAME_MAP.put("bs", KEY_BACKSPACE);
        KEY_NAME_MAP.put("spc", KEY_SPACE);
        KEY_NAME_MAP.put("esc", KEY_ESCAPE);
        KEY_NAME_MAP.put("del", KEY_DELETE);
        KEY_NAME_MAP.put("ins", KEY_INSERT);
        KEY_NAME_MAP.put("lsh", KEY_LEFT_SHIFT);
        KEY_NAME_MAP.put("rsh", KEY_RIGHT_SHIFT);
        KEY_NAME_MAP.put("lctrl", KEY_LEFT_CONTROL);
        KEY_NAME_MAP.put("rctrl", KEY_RIGHT_CONTROL);
    }

    public static String keyName(int keyCode) {
        Keyboard key = KEY_CODE_MAP.getOrDefault(keyCode, Keyboard.KEY_NONE);
        return switch (key) {
            case KEY_BACKSLASH -> "\\";
            case KEY_SLASH, KEY_KP_DIVIDE -> "/";
            case KEY_LEFT_BRACKET -> "[";
            case KEY_RIGHT_BRACKET -> "]";
            case KEY_APOSTROPHE -> "'";
            case KEY_SEMICOLON -> ";";
            case KEY_MINUS, KEY_KP_SUBTRACT -> "-";
            case KEY_PERIOD, KEY_KP_DECIMAL -> ".";
            case KEY_COMMA -> ",";
            case KEY_EQUAL, KEY_KP_EQUAL -> "=";
            case KEY_GRAVE -> "`";
            case KEY_BACKSPACE -> "BS";
            case KEY_SPACE -> "SPC";
            case KEY_CAPS_LOCK -> "CAPS";
            case KEY_LEFT_SHIFT -> "LSH";
            case KEY_RIGHT_SHIFT -> "RSH";
            case KEY_LEFT_CONTROL -> "LCTRL";
            case KEY_RIGHT_CONTROL -> "RCTRL";
            case KEY_LEFT_ALT -> "LALT";
            case KEY_RIGHT_ALT -> "RALT";
            case KEY_LEFT_SUPER, KEY_RIGHT_SUPER -> "WIN";
            case KEY_PAGE_UP -> "PGUP";
            case KEY_PAGE_DOWN -> "PGDN";
            case KEY_PRINT_SCREEN -> "PRNT";
            case KEY_SCROLL_LOCK -> "SCRL";
            case KEY_NUM_LOCK -> "NUM";
            case KEY_ESCAPE -> "ESC";
            case KEY_INSERT -> "INS";
            case KEY_DELETE -> "DEL";
            case KEY_ENTER, KEY_KP_ENTER -> "RET";
            case KEY_KP_MULTIPLY -> "*";
            case KEY_KP_ADD -> "+";
            case KEY_KP_0 -> "N0";
            case KEY_KP_1 -> "N1";
            case KEY_KP_2 -> "N2";
            case KEY_KP_3 -> "N3";
            case KEY_KP_4 -> "N4";
            case KEY_KP_5 -> "N5";
            case KEY_KP_6 -> "N6";
            case KEY_KP_7 -> "N7";
            case KEY_KP_8 -> "N8";
            case KEY_KP_9 -> "N9";
            default -> key.name;
        };
    }

    public static int keyCode(String keyName) {
        Keyboard key = KEY_NAME_MAP.getOrDefault(keyName.toLowerCase(), Keyboard.KEY_NONE);
        return key.key;
    }

    public static Keyboard findByKeyCode(int keyCode) {
        return KEY_CODE_MAP.getOrDefault(keyCode, Keyboard.KEY_NONE);
    }

    public boolean isKey(int keyCode) {
        return keyCode == getKey();
    }

}
