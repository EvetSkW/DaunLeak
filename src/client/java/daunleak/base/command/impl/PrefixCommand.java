package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.utils.math.ChatUtils;

import java.util.List;

public class PrefixCommand extends Command {

    public PrefixCommand() {
        super("prefix", ".prefix <символ>", "Изменить префикс команд");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0 || args[0].isEmpty()) {
            char cur = Client.get().commandManager().getPrefix();
            ChatUtils.addChatMessage("§7Текущий префикс команд: §a" + cur);
            ChatUtils.addChatMessage("§7Чтобы изменить, введите: §f" + cur + "prefix <символ>");
            return;
        }
        char newPrefix = args[0].charAt(0);
        Client.get().commandManager().setPrefix(newPrefix);
        ChatUtils.addChatMessage("§aПрефикс команд успешно изменен на: §f" + newPrefix);
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        return List.of();
    }
}
