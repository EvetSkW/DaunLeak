package daunleak.base.command.impl;

import daunleak.base.command.Command;
import daunleak.base.module.impl.render.BlockEsp;
import daunleak.base.utils.math.ChatUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class BlockEspCommand extends Command {

    public BlockEspCommand() {
        super("blockesp", ".blockesp <add|remove|list|clear> [блок]", "Управление Block ESP");
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 1) {
            showHelp();
            return;
        }

        BlockEsp esp = BlockEsp.getInstance();
        if (esp == null) {
            ChatUtils.addChatMessage("§cМодуль BlockEsp не найден!");
            return;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .blockesp add <блок>");
                    return;
                }
                Block block = findBlock(args[1]);
                if (block == null) {
                    ChatUtils.addChatMessage("§cБлок §f" + args[1] + " §cне найден!");
                    return;
                }
                if (esp.addBlock(block)) {
                    ChatUtils.addChatMessage("§aБлок §f" + BuiltInRegistries.BLOCK.getKey(block).getPath() + " §aдобавлен в ESP!");
                    esp.rescan();
                } else {
                    ChatUtils.addChatMessage("§cБлок §f" + BuiltInRegistries.BLOCK.getKey(block).getPath() + " §cуже в списке ESP!");
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§cИспользуйте: .blockesp remove <блок>");
                    return;
                }
                Block block = findBlock(args[1]);
                if (block == null) {
                    ChatUtils.addChatMessage("§cБлок §f" + args[1] + " §cне найден!");
                    return;
                }
                if (esp.removeBlock(block)) {
                    ChatUtils.addChatMessage("§aБлок §f" + BuiltInRegistries.BLOCK.getKey(block).getPath() + " §aудален из ESP!");
                    esp.rescan();
                } else {
                    ChatUtils.addChatMessage("§cБлок §f" + BuiltInRegistries.BLOCK.getKey(block).getPath() + " §cне найден в списке ESP!");
                }
            }
            case "list" -> {
                if (esp.getTargetBlocks().isEmpty()) {
                    ChatUtils.addChatMessage("§7Список блоков ESP пуст!");
                } else {
                    String names = esp.getTargetBlocks().stream()
                            .map(b -> BuiltInRegistries.BLOCK.getKey(b).getPath())
                            .collect(Collectors.joining("§7, §a"));
                    ChatUtils.addChatMessage("§7Блоки в ESP: §a" + names);
                }
            }
            case "clear" -> {
                int count = esp.clearBlocks();
                ChatUtils.addChatMessage("§aОчищено блоков из ESP: §f" + count);
                esp.rescan();
            }
            default -> showHelp();
        }
    }

    private Block findBlock(String name) {
        String raw = name.toLowerCase();
        Identifier id = Identifier.tryParse(raw.contains(":") ? raw : "minecraft:" + raw);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return null;
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        if (block == Blocks.AIR && !raw.equals("air") && !raw.equals("minecraft:air")) return null;
        return block;
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String[] parts = subPrefix.split(" ", 2);
        String sub = parts[0].toLowerCase();

        if (parts.length <= 1) {
            return List.of("add", "remove", "list", "clear").stream()
                    .filter(s -> s.startsWith(sub))
                    .collect(Collectors.toList());
        }

        if (sub.equals("add") || sub.equals("remove")) {
            String blockPrefix = parts[1].toLowerCase();
            List<String> out = new ArrayList<>();
            for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
                String path = id.getPath();
                if (path.startsWith(blockPrefix)) {
                    out.add(sub + " " + path);
                    if (out.size() >= 30) break;
                }
            }
            return out;
        }

        return List.of();
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .blockesp:");
        ChatUtils.addChatMessage("§7.blockesp add <блок> §8- §fДобавить блок в ESP");
        ChatUtils.addChatMessage("§7.blockesp remove <блок> §8- §fУдалить блок из ESP");
        ChatUtils.addChatMessage("§7.blockesp list §8- §fСписок отслеживаемых блоков");
        ChatUtils.addChatMessage("§7.blockesp clear §8- §fОчистить список блоков ESP");
    }
}
