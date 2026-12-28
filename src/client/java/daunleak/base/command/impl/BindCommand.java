package daunleak.base.command.impl;

import com.mojang.blaze3d.platform.InputConstants;
import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.module.api.Module;
import daunleak.base.utils.math.ChatUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class BindCommand extends Command {

    public BindCommand() {
        super("bind", ".bind <модуль> <клавиша|none>", "Биндить модуль на клавишу");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            showHelp();
            return;
        }

        if (args[0].equalsIgnoreCase("list")) {
            List<Module> bound = Client.get().moduleManager().values().stream()
                    .filter(m -> m.getKey() > 0)
                    .collect(Collectors.toList());
            if (bound.isEmpty()) {
                ChatUtils.addChatMessage("§cСписок активных биндов пуст!");
            } else {
                String names = bound.stream()
                        .map(m -> "§a" + m.getName() + "§7[" + keyName(m.getKey()) + "§7]")
                        .collect(Collectors.joining("§7, "));
                ChatUtils.addChatMessage("§7Бинды: " + names);
            }
            return;
        }

        if (args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("clear") || args[0].equalsIgnoreCase("delete")) {
            if (args.length < 2) {
                ChatUtils.addChatMessage("§cИспользуйте: .bind remove <модуль>");
                return;
            }
            Module module = Client.get().moduleManager().getModule(args[1]);
            if (module == null) {
                ChatUtils.addChatMessage("§cМодуль §f" + args[1] + " §cне найден!");
                return;
            }
            module.setKey(-1);
            ChatUtils.addChatMessage("§aБинд с модуля §f" + module.getName() + " §aудален!");
            return;
        }

        Module module = Client.get().moduleManager().getModule(args[0]);
        if (module == null) {
            ChatUtils.addChatMessage("§cМодуль §f" + args[0] + " §cне найден!");
            return;
        }

        if (args.length < 2) {
            if (module.getKey() > 0) {
                ChatUtils.addChatMessage("§7Модуль §f" + module.getName() + " §7привязан к клавише §a" + keyName(module.getKey()));
            } else {
                ChatUtils.addChatMessage("§7Модуль §f" + module.getName() + " §7не забинден.");
            }
            return;
        }

        String keyArg = args[1].toLowerCase();
        if (keyArg.equals("none") || keyArg.equals("reset") || keyArg.equals("remove") || keyArg.equals("clear") || keyArg.equals("-")) {
            module.setKey(-1);
            ChatUtils.addChatMessage("§aБинд с модуля §f" + module.getName() + " §aудален!");
            return;
        }

        int code = parseKey(keyArg);
        if (code <= 0) {
            ChatUtils.addChatMessage("§cНе удалось распознать клавишу: §f" + keyArg);
            return;
        }

        module.setKey(code);
        ChatUtils.addChatMessage("§aМодуль §f" + module.getName() + " §aзабинден на клавишу §f" + keyName(code).toUpperCase());
    }

    private static int parseKey(String name) {
        try {
            InputConstants.Key key = InputConstants.getKey("key.keyboard." + name);
            return key.getValue();
        } catch (Exception e) {
            return -1;
        }
    }

    private static String keyName(int code) {
        try {
            return InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
        } catch (Exception e) {
            return "?";
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String[] parts = subPrefix.split(" ", 2);

        if (parts.length <= 1) {
            String p = parts[0].toLowerCase();
            List<String> out = new ArrayList<>();
            if ("list".startsWith(p)) out.add("list");
            if ("remove".startsWith(p)) out.add("remove");
            Client.get().moduleManager().values().stream()
                    .map(Module::getName)
                    .filter(n -> n.toLowerCase().startsWith(p))
                    .forEach(out::add);
            return out;
        }

        String firstArg = parts[0];
        String secondPrefix = parts[1].toLowerCase();

        if (firstArg.equalsIgnoreCase("remove")) {
            return Client.get().moduleManager().values().stream()
                    .map(Module::getName)
                    .filter(n -> n.toLowerCase().startsWith(secondPrefix))
                    .map(n -> firstArg + " " + n)
                    .collect(Collectors.toList());
        }

        return KEY_SUGGESTIONS.stream()
                .filter(k -> k.startsWith(secondPrefix))
                .map(k -> firstArg + " " + k)
                .collect(Collectors.toList());
    }

    private static final List<String> KEY_SUGGESTIONS = new ArrayList<>();
    static {
        KEY_SUGGESTIONS.add("none");
        KEY_SUGGESTIONS.add("remove");
        for (char c = 'a'; c <= 'z'; c++) KEY_SUGGESTIONS.add(String.valueOf(c));
        for (char c = '0'; c <= '9'; c++) KEY_SUGGESTIONS.add(String.valueOf(c));
        KEY_SUGGESTIONS.add("space");
        KEY_SUGGESTIONS.add("left.shift");
        KEY_SUGGESTIONS.add("right.shift");
        KEY_SUGGESTIONS.add("left.control");
        KEY_SUGGESTIONS.add("left.alt");
        for (int i = 1; i <= 12; i++) KEY_SUGGESTIONS.add("f" + i);
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .bind:");
        ChatUtils.addChatMessage("§7.bind <модуль> <клавиша> §8- §fПривязать модуль к клавише");
        ChatUtils.addChatMessage("§7.bind <модуль> none §8- §fСнять бинд с модуля");
        ChatUtils.addChatMessage("§7.bind list §8- §fПоказать все активные бинды");
        ChatUtils.addChatMessage("§7.bind remove <модуль> §8- §fУдалить бинд");
    }
}
