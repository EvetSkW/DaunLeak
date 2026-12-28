package daunleak.base.command.impl;

import daunleak.base.Client;
import daunleak.base.command.Command;
import daunleak.base.manager.event_impl.EventTick;
import daunleak.base.manager.event_impl.WorldLoadEvent;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.ChatUtils;
import daunleak.base.utils.player.Spectator;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class SpecCommand extends Command implements IMinecraft {

    private static final List<String> ACTIONS = List.of("off", "next", "prev", "info");
    private static final int CHECK_RADIUS = 2;
    private boolean lastTerrainOk = true;

    public SpecCommand() {
        super("spec", ".spec [ник|id|off|next|prev|info]", "Вселиться в сущность (только клиент)");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] args) {
        if (mc.player == null || mc.world == null) return;

        if (args.length == 0) {
            if (Spectator.isActive()) {
                stop();
                return;
            }
            Entity looked = mc.targetedEntity;
            if (looked == null || looked == mc.player) {
                ChatUtils.addChatMessage("§cПосмотрите на сущность или укажите ник: §f.spec <ник>");
                return;
            }
            attach(looked);
            return;
        }

        String arg = args[0].toLowerCase(Locale.ROOT);

        switch (arg) {
            case "off", "stop", "exit" -> {
                if (!Spectator.isActive()) {
                    ChatUtils.addChatMessage("§cРежим спектатора не активен.");
                    return;
                }
                stop();
            }
            case "next" -> cycle(1);
            case "prev" -> cycle(-1);
            case "info" -> info();
            default -> {
                Entity found = find(args[0]);
                if (found == null) {
                    ChatUtils.addChatMessage("§cСущность или игрок §f" + args[0] + " §cне найдены!");
                    return;
                }
                attach(found);
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (Spectator.validate()) {
            lastTerrainOk = true;
            return;
        }
        if (!Spectator.isActive()) return;

        boolean ok = Spectator.isTerrainLoaded(Spectator.getTarget());
        if (ok != lastTerrainOk) {
            lastTerrainOk = ok;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        Spectator.reset();
        lastTerrainOk = true;
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String prefix = subPrefix.toLowerCase(Locale.ROOT);
        Stream<String> names = mc.world == null
                ? Stream.empty()
                : mc.world.getPlayers().stream()
                    .filter(p -> p != mc.player)
                    .map(p -> p.getName().getString());

        return Stream.concat(names, ACTIONS.stream())
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix))
                .distinct()
                .collect(Collectors.toList());
    }

    private void attach(Entity entity) {
        if (entity == mc.player) {
            return;
        }
        if (!Spectator.start(entity)) {
            ChatUtils.addChatMessage("§cНе удалось начать наблюдение за " + entity.getName().getString());
            return;
        }
        lastTerrainOk = Spectator.isTerrainLoaded(entity);
        ChatUtils.addChatMessage("§aНаблюдение за §f" + entity.getName().getString() + " §7(" + terrainStatus(entity) + "§7)");
    }

    private String terrainStatus(Entity entity) {
        int total = Spectator.chunksInSquare(CHECK_RADIUS);
        int loaded = Spectator.loadedChunksAround(entity, CHECK_RADIUS);
        String color = loaded == total ? "§a" : loaded == 0 ? "§c" : "§e";
        return color + loaded + "§7/§f" + total + " §7чанков";
    }

    private void info() {
        Entity entity = Spectator.getTarget();
        if (entity == null) {
            ChatUtils.addChatMessage("§cРежим спектатора не активен.");
            return;
        }
        ChatUtils.addChatMessage("§7Спектатор за: §a" + entity.getName().getString() + " §7(" + terrainStatus(entity) + "§7)");
    }

    private void stop() {
        Entity old = Spectator.getTarget();
        Spectator.stop();
        ChatUtils.addChatMessage("§7Режим спектатора §cвыключен§7.");
    }

    private Entity find(String query) {
        String lower = query.toLowerCase(Locale.ROOT);

        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            if (player.getName().getString().equalsIgnoreCase(query)) return player;
        }
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            if (player.getName().getString().toLowerCase(Locale.ROOT).startsWith(lower)) return player;
        }

        try {
            Entity byId = mc.world.getEntityById(Integer.parseInt(query));
            if (byId != null && byId != mc.player) return byId;
        } catch (NumberFormatException ignored) {
        }

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player) continue;
            if (entity.getName().getString().toLowerCase(Locale.ROOT).startsWith(lower)) return entity;
        }
        return null;
    }

    private void cycle(int direction) {
        List<Entity> candidates = new ArrayList<>(mc.world.getPlayers().stream()
                .filter(p -> p != mc.player)
                .sorted(Comparator.comparingDouble(p -> p.squaredDistanceTo(mc.player)))
                .collect(Collectors.toList()));

        if (candidates.isEmpty()) {
            return;
        }

        int index = candidates.indexOf(Spectator.getTarget());
        int next = index < 0
                ? (direction > 0 ? 0 : candidates.size() - 1)
                : Math.floorMod(index + direction, candidates.size());

        attach(candidates.get(next));
    }

    private void showHelp() {
        ChatUtils.addChatMessage("§6Помощь по команде .spec:");
        ChatUtils.addChatMessage("§7.spec §8- §fНаблюдать за сущностью под прицелом (или выйти)");
        ChatUtils.addChatMessage("§7.spec <ник|id> §8- §fНаблюдать за игроком/сущностью");
        ChatUtils.addChatMessage("§7.spec off §8- §fВыйти из режима наблюдения");
        ChatUtils.addChatMessage("§7.spec next / prev §8- §fПереключить на следующего/предыдущего игрока");
        ChatUtils.addChatMessage("§7.spec info §8- §fИнформация о текущей цели");
    }
}
