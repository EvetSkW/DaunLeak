package daunleak.base.module.impl.utils;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.ScoreboardEvent;
import daunleak.base.manager.event_impl.TextFactoryEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ColorSetting;
import daunleak.base.module.api.settings.impl.ModeSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ModuleInfo(
        name = "Name Protect",
        desc = "Скрывает ваш никнейм и ники других игроков",
        category = Category.OTHER
)
public class NameProtect extends Module {

    public static NameProtect INSTANCE;

    public static final Map<Character, String> REPLACEMENT_MAP = new HashMap<>();
    public static final Map<String, Character> DONATE_TO_SYMBOL = new HashMap<>();

    private static final Pattern RANK_PATTERN = Pattern.compile("Ранг\\s*[:]\\s*([ꔀ-\\uFFFF])");

    static {
        REPLACEMENT_MAP.put('ꔉ', "HELPER");
        REPLACEMENT_MAP.put('ꔓ', "ML.MODER");
        REPLACEMENT_MAP.put('ꔗ', "MODER");
        REPLACEMENT_MAP.put('ꔡ', "MODER+");
        REPLACEMENT_MAP.put('ꔥ', "ST.MODER");
        REPLACEMENT_MAP.put('ꔩ', "GL.MODER");
        REPLACEMENT_MAP.put('ꔳ', "ML.ADMIN");
        REPLACEMENT_MAP.put('ꔷ', "ADMIN");
        REPLACEMENT_MAP.put('ꔁ', "MEDIA");

        REPLACEMENT_MAP.forEach((symbol, donate) -> DONATE_TO_SYMBOL.put(donate, symbol));
        DONATE_TO_SYMBOL.put("YOUTUBE", 'ꔅ');
    }

    public BooleanSetting friends = new BooleanSetting(this, "Скрывать друзей", true);
    public BooleanSetting anarhy = new BooleanSetting(this, "Анархию", false);
    public StringSetting anarchyName = new StringSetting(this, "Название анархии", "Exclusive.fun")
            .setVisible(() -> anarhy.getValue());

    public MultiBooleanSetting elements = new MultiBooleanSetting(
            this,
            "Элементы подмены",
            new BooleanSetting("Ранг", true),
            new BooleanSetting("Монеты", true),
            new BooleanSetting("Токены", true)
    );

    public ModeSetting server = new ModeSetting(
            this,
            "Сервер",
            "VonTam",
            "VonTam", "ReallyWorld"
    ).setVisible(() -> elements.getValue("Ранг"));

    public ModeSetting rank = new ModeSetting(
            this,
            "Выберите привилегию",
            "Игрок",
            "Игрок", "Барон", "Страж", "Герой", "Аспид", "Сквид", "Глава", "Элита", "Титан", "Принц", "Князь", "Герцог"
    ).setVisible(() -> elements.getValue("Ранг") && server.is("VonTam"));

    public ModeSetting rwRank = new ModeSetting(
            this,
            "Донат",
            "GL.MODER",
            "MEDIA", "YOUTUBE", "HELPER", "ML.MODER", "MODER", "MODER+", "ST.MODER", "GL.MODER", "ML.ADMIN", "ADMIN"
    ).setVisible(() -> elements.getValue("Ранг") && server.is("ReallyWorld"));

    public ModeSetting colorMode = new ModeSetting(
            this,
            "Цвет ранга",
            "Оригинал",
            "Оригинал", "Кастом"
    ).setVisible(() -> elements.getValue("Ранг") && server.is("VonTam"));

    public ColorSetting customRankColor = new ColorSetting(
            this,
            "Кастомный цвет ранга",
            0xFFFFFFFF
    ).setVisible(() -> elements.getValue("Ранг") && server.is("VonTam") && colorMode.is("Кастом"));

    public StringSetting coins = new StringSetting(
            this,
            "Число монет",
            "0"
    ).setVisible(() -> elements.getValue("Монеты"));

    public StringSetting tokens = new StringSetting(
            this,
            "Число токенов",
            "0"
    ).setVisible(() -> elements.getValue("Токены"));

    private char currentRankSymbol = 0;

    public NameProtect() {
        INSTANCE = this;
    }

    public boolean shouldProtectTab() {
        return isEnabled() && elements.getValue("Ранг");
    }

    public boolean shouldProtectNameTag() {
        return isEnabled() && elements.getValue("Ранг");
    }

    public boolean shouldProtectScoreboard() {
        return isEnabled() && elements.getValue("Ранг");
    }

    public String patchReallyWorld(String text) {
        if (!isEnabled() || text == null || text.isEmpty()) {
            return text;
        }

        Matcher matcher = RANK_PATTERN.matcher(text);
        if (matcher.find()) {
            currentRankSymbol = matcher.group(1).charAt(0);
        }

        if (currentRankSymbol == 0) {
            return text;
        }

        char targetSymbol = DONATE_TO_SYMBOL.getOrDefault(rwRank.getValue(), 'ꔷ');

        if (currentRankSymbol == targetSymbol) {
            return text;
        }

        return text.replace(currentRankSymbol, targetSymbol);
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        currentRankSymbol = 0;
    }

    @EventHandler
    public void onEvent(TextFactoryEvent e) {
        if (!isEnabled()) return;

        if (anarhy.getValue()) {
            String replacement = anarchyName.getValue().trim();
            if (replacement.isEmpty()) replacement = "Exclusive";
            e.replaceRegex("(?ui)Анархия-(?:(?:1\\d{3})|(?:[1-9]\\d{0,2})|2000)", replacement);
        }

        e.replaceText(mc.getSession().getUsername(), "Exclusive");

        e.replaceRegex("funtime", "Панамкатайм");
        e.replaceRegex("spookytime", "Скуфтайм");

        e.replaceRegex("FunTime.su", "Панамкатайм");
        e.replaceRegex("SpookyTime.net", "Скуфтайм");
        e.replaceRegex("Анархия", "HvH");
        e.replaceRegex("/spooky", "/Скуф");

        if (friends.getValue()) {
            replaceFriendNames(e);
        }

        if (server.is("ReallyWorld") && elements.getValue("Ранг")) {
            e.setText(patchReallyWorld(e.getText()));
        }
    }

    @EventHandler
    public void onScoreboard(ScoreboardEvent event) {
        if (!isEnabled()) return;

        Text title = event.getText();
        if (title == null) return;

        if (shouldProtectScoreboard() && server.is("VonTam")) {
            title = replaceLabel(title, "Ранг: ", rank.getValue());
        }
        if (elements.getValue("Монеты")) {
            String coinStr = coins.getValue().trim();
            if (!coinStr.isEmpty()) {
                try {
                    long coinVal = Long.parseLong(coinStr);
                    coinStr = String.format(Locale.US, "%,d", coinVal);
                } catch (Exception ignored) {}
            } else {
                coinStr = "0";
            }
            title = replaceLabel(title, "Монет: ", coinStr);
        }
        if (elements.getValue("Токены")) {
            String tokStr = tokens.getValue().trim();
            title = replaceLabel(title, "Токенов: ", tokStr.isEmpty() ? "0" : tokStr);
        }
        event.setText(title);
    }

    private void replaceFriendNames(TextFactoryEvent e) {
        Client.get().friendManager().getFriends().forEach(friend -> e.replaceText(friend, "Exclusive Client"));
    }

    private Text replaceLabel(Text text, String label, String newValue) {
        MutableText rebuilt = Text.empty();
        StringBuilder seen = new StringBuilder();
        text.visit((style, part) -> {
            int previousLength = seen.length();
            seen.append(part);
            int labelIndex = seen.indexOf(label);
            if (labelIndex == -1 || labelIndex + label.length() <= previousLength) {
                rebuilt.append(Text.literal(part).setStyle(style));
                return Optional.empty();
            }
            rebuilt.append(Text.literal(part.substring(0, (labelIndex + label.length()) - previousLength)).setStyle(style));

            Style valueStyle;
            if ("Ранг: ".equals(label)) {
                valueStyle = getRankStyle(newValue);
            } else {
                valueStyle = style;
            }

            rebuilt.append(Text.literal(newValue).setStyle(valueStyle));
            return Optional.of(true);
        }, Style.EMPTY);
        return rebuilt.getSiblings().isEmpty() ? text : rebuilt;
    }

    public Formatting getRankFormatting(String rankName) {
        return switch (rankName) {
            case "Страж" -> Formatting.YELLOW;
            case "Барон", "Сквид" -> Formatting.AQUA;
            case "Герой" -> Formatting.GREEN;
            case "Аспид" -> Formatting.DARK_AQUA;
            case "Глава", "Титан" -> Formatting.GOLD;
            case "Элита" -> Formatting.DARK_PURPLE;
            case "Принц", "Князь" -> Formatting.RED;
            case "Герцог" -> Formatting.DARK_RED;
            case "Игрок" -> Formatting.GRAY;
            default -> Formatting.WHITE;
        };
    }

    public int getRankColorInt(String rankName) {
        if (colorMode.is("Кастом")) {
            return customRankColor.getValue();
        }
        return switch (rankName) {
            case "Страж" -> 0xFFFFFF55;
            case "Барон", "Сквид" -> 0xFF55FFFF;
            case "Герой" -> 0xFF55FF55;
            case "Аспид" -> 0xFF00AAAA;
            case "Глава", "Титан" -> 0xFFFFAA00;
            case "Элита" -> 0xFFAA00AA;
            case "Принц", "Князь" -> 0xFFFF5555;
            case "Герцог" -> 0xFFAA0000;
            case "Игрок" -> 0xFFAAAAAA;
            default -> 0xFFFFFFFF;
        };
    }

    public Style getRankStyle(String rankName) {
        if (colorMode.is("Кастом")) {
            return Style.EMPTY.withColor(customRankColor.getValue());
        }
        return Style.EMPTY.withFormatting(getRankFormatting(rankName));
    }

    public Text formatTabPlayerName(PlayerListEntry entry, Text original) {
        if (!isEnabled() || original == null || entry == null) return original;

        MinecraftClient client = MinecraftClient.getInstance();
        boolean isLocal = false;
        if (client.player != null && entry.getProfile() != null && entry.getProfile().id().equals(client.player.getUuid())) {
            isLocal = true;
        } else if (client.getSession() != null && entry.getProfile() != null && entry.getProfile().name().equalsIgnoreCase(client.getSession().getUsername())) {
            isLocal = true;
        }

        if (isLocal) {
            if (!shouldProtectTab()) return original;

            if (server.is("VonTam")) {
                String targetRank = rank.getValue();
                Style rankStyle = getRankStyle(targetRank);
                String raw = original.getString();
                String realName = client.getSession() != null ? client.getSession().getUsername() : (entry.getProfile() != null ? entry.getProfile().name() : "");

                int nameIdx = -1;
                int nameLen = 0;
                if (!realName.isEmpty()) {
                    nameIdx = raw.indexOf(realName);
                    if (nameIdx != -1) nameLen = realName.length();
                }
                if (nameIdx == -1) {
                    nameIdx = raw.indexOf("Exclusive");
                    if (nameIdx != -1) nameLen = "Exclusive".length();
                }

                MutableText result = Text.empty();
                result.append(Text.literal(targetRank + " ").setStyle(rankStyle));
                result.append(Text.literal("Exclusive").setStyle(Style.EMPTY.withFormatting(Formatting.WHITE)));

                if (nameIdx != -1) {
                    int suffixStart = nameIdx + nameLen;
                    if (suffixStart < raw.length()) {
                        Text suffixText = extractSuffix(original, suffixStart);
                        if (suffixText != null && !suffixText.getString().isEmpty()) {
                            result.append(suffixText);
                        }
                    }
                }
                return result;
            } else if (server.is("ReallyWorld")) {
                String realName = client.getSession() != null ? client.getSession().getUsername() : (entry.getProfile() != null ? entry.getProfile().name() : "");
                if (!realName.isEmpty()) {
                    return replaceTextInComponent(original, realName, "Exclusive");
                }
                return original;
            }
        }

        if (friends.getValue() && entry.getProfile() != null && Client.get() != null && Client.get().friendManager() != null) {
            String profileName = entry.getProfile().name();
            if (Client.get().friendManager().isFriend(profileName)) {
                return replaceTextInComponent(original, profileName, "Exclusive Client");
            }
        }

        return original;
    }

    private Text extractSuffix(Text original, int suffixStartIndex) {
        MutableText suffixText = Text.empty();
        int[] currentIndex = {0};

        original.visit((style, textPart) -> {
            int partLen = textPart.length();
            int partStart = currentIndex[0];
            int partEnd = partStart + partLen;
            currentIndex[0] = partEnd;

            if (partEnd <= suffixStartIndex) {
                return Optional.empty();
            }

            int sliceFrom = Math.max(0, suffixStartIndex - partStart);
            String sliced = textPart.substring(sliceFrom);
            if (!sliced.isEmpty()) {
                suffixText.append(Text.literal(sliced).setStyle(style));
            }
            return Optional.empty();
        }, Style.EMPTY);

        return suffixText;
    }

    private Text replaceTextInComponent(Text original, String target, String replacement) {
        MutableText rebuilt = Text.empty();
        original.visit((style, part) -> {
            if (part.contains(target)) {
                rebuilt.append(Text.literal(part.replace(target, replacement)).setStyle(style));
            } else {
                rebuilt.append(Text.literal(part).setStyle(style));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return rebuilt.getSiblings().isEmpty() ? original : rebuilt;
    }
}
