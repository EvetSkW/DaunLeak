package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.utils.math.ChatUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class StaffCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("add", "remove", "list", "clear");

    public StaffCommand() {
        super("staff", ".staff <add|remove|list|clear> [name]", "Список стаффов");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            ChatUtils.addChatMessage("§7Использование: §f.staff <add|remove|list|clear> [name]");
            return;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cУкажите ник игрока!");
                    return;
                }
                String name = args[1];
                if (Client.get().staffManager().add(name)) {
                    ChatUtils.addChatMessage("§aИгрок §f" + name + " §aдобавлен в список стаффов!");
                } else {
                    ChatUtils.addChatMessage("§cИгрок §f" + name + " §cуже в списке стаффов!");
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cУкажите ник игрока!");
                    return;
                }
                String name = args[1];
                if (Client.get().staffManager().remove(name)) {
                    ChatUtils.addChatMessage("§aИгрок §f" + name + " §aудалён из списка стаффов!");
                } else {
                    ChatUtils.addChatMessage("§cИгрок §f" + name + " §cне найден в списке стаффов!");
                }
            }
            case "list" -> {
                Set<String> staffs = Client.get().staffManager().getStaffs();
                if (staffs.isEmpty()) {
                    ChatUtils.addChatMessage("§7Список стаффов пуст!");
                } else {
                    ChatUtils.addChatMessage("§7Стаффы: §f" + String.join(", ", staffs));
                }
            }
            case "clear" -> {
                if (!Client.get().staffManager().isEmpty()) {
                    Client.get().staffManager().clear();
                    ChatUtils.addChatMessage("§aСписок стаффов очищен!");
                } else {
                    ChatUtils.addChatMessage("§7Список стаффов уже пуст!");
                }
            }
            default -> ChatUtils.addChatMessage("§7Использование: §f.staff <add|remove|list|clear> [name]");
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        return SUBCOMMANDS.stream()
                .filter(s -> s.startsWith(subPrefix.toLowerCase()))
                .collect(Collectors.toList());
    }
}
