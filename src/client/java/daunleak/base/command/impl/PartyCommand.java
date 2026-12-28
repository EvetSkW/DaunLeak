package daunleak.base.command.impl;

import daunleak.base.command.Command;
import daunleak.base.party.PartyManager;
import daunleak.base.utils.math.ChatUtils;

import java.util.List;
import java.util.stream.Collectors;

public class PartyCommand extends Command {

    private static final List<String> SUBCOMMANDS = List.of("create", "join", "leave", "clear", "list");

    public PartyCommand() {
        super("party", ".party <create|join|leave|clear|list> [код]", "Управление пати игроков");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            showHelp();
            return;
        }

        PartyManager pm = PartyManager.getInstance();

        switch (args[0].toLowerCase()) {
            case "create" -> {
                pm.createParty();
            }
            case "join" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§6[Party] §cИспользуйте: .party join <код>");
                    return;
                }
                pm.joinParty(args[1]);
            }
            case "leave" -> {
                pm.leaveParty();
            }
            case "clear" -> {
                pm.clearParty();
            }
            case "list" -> {
                pm.listParty();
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
        ChatUtils.addChatMessage("§6Помощь по команде .party:");
        ChatUtils.addChatMessage("§7.party create §8- §fСоздать новое пати с 6-значным кодом");
        ChatUtils.addChatMessage("§7.party join <код> §8- §fПрисоединиться к существующему пати");
        ChatUtils.addChatMessage("§7.party leave §8- §fПокинуть текущее пати");
        ChatUtils.addChatMessage("§7.party clear §8- §fУдалить созданное пати и распустить всех участников");
        ChatUtils.addChatMessage("§7.party list §8- §fПоказать список участников пати");
    }
}
