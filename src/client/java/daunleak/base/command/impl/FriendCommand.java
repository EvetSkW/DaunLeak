package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.utils.math.ChatUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class FriendCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("add", "remove", "list");

    public FriendCommand() {
        super("friend", ".friend <add|remove|list> [name]", "Список друзей");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            showHelp();
            return;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .friend add <ник>");
                    return;
                }
                String name = args[1];
                boolean ok = Client.get().friendManager().add(name);
                if (ok) {
                    ChatUtils.addChatMessage("§aИгрок §f" + name + " §aдобавлен в друзья!");
                } else {
                    ChatUtils.addChatMessage("§cИгрок §f" + name + " §cуже в списке друзей!");
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .friend remove <ник>");
                    return;
                }
                String name = args[1];
                boolean ok = Client.get().friendManager().remove(name);
                if (ok) {
                    ChatUtils.addChatMessage("§aИгрок §f" + name + " §aудален из друзей!");
                } else {
                    ChatUtils.addChatMessage("§cИгрок §f" + name + " §cне найден в списке друзей!");
                }
            }
            case "list" -> {
                Set<String> list = Client.get().friendManager().getFriends();
                if (list.isEmpty()) {
                    ChatUtils.addChatMessage("§7Список друзей пуст!");
                } else {
                    ChatUtils.addChatMessage("§7Друзья: §a" + String.join("§7, §a", list));
                }
            }
            default -> showHelp();
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        return SUBCOMMANDS.stream()
                .filter(s -> s.startsWith(subPrefix.toLowerCase()))
                .collect(Collectors.toList());
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .friend:");
        ChatUtils.addChatMessage("§7.friend add <ник> §8- §fДобавить игрока в друзья");
        ChatUtils.addChatMessage("§7.friend remove <ник> §8- §fУдалить игрока из друзей");
        ChatUtils.addChatMessage("§7.friend list §8- §fСписок друзей");
    }
}
