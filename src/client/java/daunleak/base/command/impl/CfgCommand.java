package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.utils.math.ChatUtils;

import java.io.IOException;
import java.util.List;

public class CfgCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("save", "load", "list", "dir", "reset");

    public CfgCommand() {
        super("cfg", ".cfg <save|load|list|dir|reset> [name]", "Конфиги");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            showHelp();
            return;
        }

        switch (args[0].toLowerCase()) {
            case "save" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .cfg save <название>");
                    return;
                }
                Client.get().configManager().save(args[1]);
                ChatUtils.addChatMessage("§aКонфиг §f" + args[1] + " §aуспешно сохранён!");
            }
            case "load" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .cfg load <название>");
                    return;
                }
                boolean ok = Client.get().configManager().load(args[1]);
                if (ok) {
                    ChatUtils.addChatMessage("§aКонфиг §f" + args[1] + " §aуспешно загружен!");
                } else {
                    ChatUtils.addChatMessage("§cКонфиг §f" + args[1] + " §cне найден!");
                }
            }
            case "list" -> {
                List<String> configs = Client.get().configManager().listConfigs();
                if (configs.isEmpty()) {
                    ChatUtils.addChatMessage("§cСписок конфигов пуст!");
                } else {
                    ChatUtils.addChatMessage("§7Сохранённые конфиги: §a" + String.join("§7, §a", configs));
                }
            }
            case "dir" -> {
                String path = Client.get().configManager().getConfigDir().toAbsolutePath().toString();
                try {
                    new ProcessBuilder("explorer.exe", path).start();
                    ChatUtils.addChatMessage("§aПапка с конфигами открыта!");
                } catch (IOException e) {
                    ChatUtils.addChatMessage("§cНе удалось открыть папку с конфигами!");
                }
            }
            case "reset" -> {
                Client.get().configManager().reset();
                ChatUtils.addChatMessage("§aКонфигурация полностью сброшена!");
                ChatUtils.addChatMessage("§7Все модули выключены, бинды удалены, настройки возвращены по умолчанию.");
            }
            default -> showHelp();
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String[] parts = subPrefix.split(" ", 2);
        if (parts.length <= 1) {
            String p = parts[0].toLowerCase();
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(p))
                    .toList();
        }
        String first = parts[0].toLowerCase();
        String second = parts[1].toLowerCase();
        if (first.equals("load")) {
            return Client.get().configManager().listConfigs().stream()
                    .filter(c -> c.toLowerCase().startsWith(second))
                    .map(c -> first + " " + c)
                    .toList();
        }
        return List.of();
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .cfg:");
        ChatUtils.addChatMessage("§7.cfg save <имя> §8- §fСохранить текущий конфиг");
        ChatUtils.addChatMessage("§7.cfg load <имя> §8- §fЗагрузить конфиг");
        ChatUtils.addChatMessage("§7.cfg list §8- §fСписок сохранённых конфигов");
        ChatUtils.addChatMessage("§7.cfg dir §8- §fОткрыть папку с конфигами");
        ChatUtils.addChatMessage("§7.cfg reset §8- §fПолный сброс всех настроек, биндов и модулей");
    }
}
