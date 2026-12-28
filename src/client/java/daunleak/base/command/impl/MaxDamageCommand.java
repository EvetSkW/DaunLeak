package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.utils.math.ChatUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;

public class MaxDamageCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("add", "delete", "remove", "list", "clear");

    public MaxDamageCommand() {
        super("maxdamage", ".maxdamage <add|delete|list|clear> [название]", "Управление списком предметов для Макс Дамаг");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            ChatUtils.addChatMessage("§7Использование: §f.maxdamage <add|delete|list|clear> [название]");
            return;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cУкажите название предмета! Например: §f.maxdamage add Сфера Ареса");
                    return;
                }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
                if (Client.get().maxDamageManager().add(name)) {
                    ChatUtils.addChatMessage("§aПредмет §f" + name + " §aдобавлен в список Макс Дамаг!");
                } else {
                    ChatUtils.addChatMessage("§cПредмет §f" + name + " §cуже в списке Макс Дамаг!");
                }
            }
            case "delete", "del", "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cУкажите название предмета! Например: §f.maxdamage delete Сфера Ареса");
                    return;
                }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
                if (Client.get().maxDamageManager().remove(name)) {
                    ChatUtils.addChatMessage("§aПредмет §f" + name + " §aудален из списка Макс Дамаг!");
                } else {
                    ChatUtils.addChatMessage("§cПредмет §f" + name + " §cне найден в списке Макс Дамаг!");
                }
            }
            case "list" -> {
                List<String> items = Client.get().maxDamageManager().getItems();
                if (items.isEmpty()) {
                    ChatUtils.addChatMessage("§7Список предметов Макс Дамаг пуст!");
                } else {
                    ChatUtils.addChatMessage("§7Предметы Макс Дамаг: §f" + String.join(", ", items));
                }
            }
            case "clear" -> {
                if (!Client.get().maxDamageManager().getItems().isEmpty()) {
                    Client.get().maxDamageManager().clear();
                    ChatUtils.addChatMessage("§aСписок предметов Макс Дамаг очищен!");
                } else {
                    ChatUtils.addChatMessage("§7Список предметов Макс Дамаг уже пуст!");
                }
            }
            default -> ChatUtils.addChatMessage("§7Использование: §f.maxdamage <add|delete|list|clear> [название]");
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String[] parts = subPrefix.split(" ", 2);
        String sub = parts[0].toLowerCase();

        if (parts.length <= 1 && !subPrefix.endsWith(" ")) {
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(sub))
                    .collect(Collectors.toList());
        }

        if (sub.equals("add")) {
            String query = parts.length > 1 ? parts[1].toLowerCase() : "";
            List<String> out = new ArrayList<>();
            for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
                String name = new net.minecraft.world.item.ItemStack(item).getHoverName().getString();
                if (name != null && name.toLowerCase().contains(query)) {
                    out.add("add " + name);
                    if (out.size() >= 25) break;
                }
            }
            return out;
        }

        if (sub.equals("delete") || sub.equals("del") || sub.equals("remove")) {
            String query = parts.length > 1 ? parts[1].toLowerCase() : "";
            List<String> out = new ArrayList<>();
            for (String itemName : Client.get().maxDamageManager().getItems()) {
                if (itemName.toLowerCase().contains(query)) {
                    out.add(sub + " " + itemName);
                }
            }
            return out;
        }

        return List.of();
    }
}
