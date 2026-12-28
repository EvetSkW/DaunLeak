package daunleak.base.command.impl;

import daunleak.base.command.Command;
import daunleak.base.module.impl.combat.AttackAura;
import daunleak.base.module.impl.combat.aura.RotationType;
import daunleak.base.module.impl.combat.aura.rotation.neuro.NeuroDataRecorder;
import daunleak.base.module.impl.combat.aura.rotation.neuro.NeuroModel;
import daunleak.base.module.impl.combat.aura.rotation.neuro.NeuroRotation;
import daunleak.base.module.impl.combat.aura.rotation.neuro.NeuroTrainerRuntime;
import daunleak.base.module.impl.combat.aura.rotation.neuro.PythonRuntimeInstaller;
import daunleak.base.utils.math.ChatUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

import java.awt.Desktop;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Environment(value = EnvType.CLIENT)
public class NeuroCommand extends Command {
    private static volatile boolean training = false;
    private static final List<String> SUBCOMMANDS = List.of(
            "record", "stop", "data", "train", "load", "list", "dir", "status", "why", "install"
    );

    public NeuroCommand() {
        super("neuro", ".neuro <list|load|dir|train|record|stop|data|why|status> [имя] [эпохи|auto]", "Управление нейросетевой ротацией и обучением моделей");
    }

    private NeuroRotation getNeuroRotation() {
        if (RotationType.NEURO.getRotation() instanceof NeuroRotation neuro) {
            return neuro;
        }
        return null;
    }

    private NeuroDataRecorder getRecorder() {
        NeuroRotation rot = getNeuroRotation();
        return rot == null ? null : rot.getRecorder();
    }

    @Override
    public void execute(String[] args) {
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        String arg1 = args.length > 1 ? args[1] : null;
        String arg2 = args.length > 2 ? args[2] : null;

        switch (sub) {
            case "status" -> this.handleStatus();
            case "list" -> this.handleList();
            case "load" -> this.handleLoad(arg1);
            case "dir", "folder" -> this.handleDir();
            case "record", "rec" -> this.handleRecord(arg1);
            case "stop" -> this.handleStop();
            case "data" -> this.handleData();
            case "train" -> this.handleTrain(arg1, arg2);
            case "why" -> this.handleWhy();
            case "install", "download", "setup" -> this.handleInstall();
            default -> ChatUtils.addChatMessage("§cИспользование: .neuro <list|load|dir|train|record|stop|data|why> [имя] [эпохи|auto]");
        }
    }

    private void handleStatus() {
        NeuroModel model = NeuroModel.getActive();
        String activeName = NeuroModel.getActiveName();
        ChatUtils.addChatMessage("Модель §b" + activeName + "§r — "
                + (model == null ? "§cне загрузилась§r" : "готова")
                + ", всего " + NeuroModel.listProfiles().size() + ".");

        int totalTicks = NeuroDataRecorder.totalTicks();
        NeuroDataRecorder recorder = this.getRecorder();
        String rem = NeuroDataRecorder.remainingUntilTrain(totalTicks);

        ChatUtils.addChatMessage("Записано: §b" + NeuroDataRecorder.formatMinutes(totalTicks) + "§r боя ("
                + NeuroDataRecorder.gradeVolume(totalTicks) + ")"
                + (recorder != null && recorder.isRecording() ? " §c● пишется " + recorder.getName() + "§r" : ""));

        if (rem != null) {
            ChatUtils.addChatMessage("§7До обучения не хватает ещё " + rem + " записи.§r");
        }

        ChatUtils.addChatMessage("Тренер: " + describeTrainer());
    }

    private String describeTrainer() {
        File python = NeuroTrainerRuntime.findPython();
        if (python == null) {
            return "§7нет питон-рантайма§r";
        }
        if (NeuroTrainerRuntime.isReady()) {
            return "готов";
        }
        String missing = NeuroTrainerRuntime.isNumpyInstalled() ? "torch" : "numpy и torch";
        if (NeuroTrainerRuntime.isDownloading() || PythonRuntimeInstaller.isInstalling()) {
            return "§eкачается " + missing + " (~200 МБ, разово)§r";
        }
        String lastErr = NeuroTrainerRuntime.getLastError();
        return "§cнет " + missing + (lastErr == null ? "" : ": " + lastErr) + "§r";
    }

    private void handleList() {
        List<String> list = NeuroModel.listProfiles();
        ChatUtils.addChatMessage("Моделей: §b" + list.size() + "§r");
        for (String name : list) {
            boolean active = name.equals(NeuroModel.getActiveName());
            boolean builtIn = !Files.isRegularFile(NeuroModel.getProfilePath(name));
            ChatUtils.addChatMessage((active ? "§b > " : "§7 · ")
                    + name
                    + (builtIn ? " §8(встроенная)" : "")
                    + (active ? " §8активна" : "")
                    + "§r");
        }
    }

    private void handleLoad(String name) {
        if (name == null || name.isBlank()) {
            ChatUtils.addChatMessage("§cИспользование: .neuro load <имя>");
            return;
        }
        if (!NeuroModel.profileExists(name)) {
            ChatUtils.addChatMessage("§cМодели " + name + " нет. Список: .neuro list");
            return;
        }
        NeuroModel.setActive(name);
        ChatUtils.addChatMessage(NeuroModel.getActive() == null
                ? "§cМодель " + name + " выбрана, но не читается§r"
                : "Модель §b" + name + "§r загружена.");
    }

    private void handleDir() {
        Path path = NeuroModel.getNeuroDir();
        try {
            Files.createDirectories(path);
        } catch (Exception ignored) {
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.keyboard != null) {
            mc.keyboard.setClipboard(path.toAbsolutePath().toString());
        }

        if (openFolderDesktop(path)) {
            ChatUtils.addChatMessage("Папка моделей открыта: " + path.toAbsolutePath());
        } else {
            ChatUtils.addChatMessage("Папка моделей: " + path.toAbsolutePath() + " §8(путь в буфере)§r");
        }
    }

    private boolean openFolderDesktop(Path path) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(path.toFile());
                return true;
            }
        } catch (Exception ignored) {
        }
        try {
            new ProcessBuilder("explorer.exe", path.toAbsolutePath().toString()).start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void handleRecord(String name) {
        NeuroDataRecorder recorder = this.getRecorder();
        if (recorder == null) {
            ChatUtils.addChatMessage("§cМодуль Aura не найден");
            return;
        }
        if (recorder.isRecording()) {
            ChatUtils.addChatMessage("§cУже пишется " + recorder.getName() + ". Останови: .neuro stop");
            return;
        }
        if (name == null || name.isBlank()) {
            ChatUtils.addChatMessage("§cИспользование: .neuro record <имя>");
            return;
        }
        String sanitized = name.replaceAll("[^\\p{L}\\p{N}_.-]", "");
        if (sanitized.isEmpty()) {
            ChatUtils.addChatMessage("§cПлохое имя датасета.");
            return;
        }

        int existingTicks = NeuroDataRecorder.countTicksOf(sanitized);
        String err = recorder.start(sanitized);
        if (err != null) {
            ChatUtils.addChatMessage("§c" + err);
        } else {
            ChatUtils.addChatMessage("Пишу §b" + sanitized + "§r"
                    + (existingTicks > 0 ? " (дозапись, там уже " + NeuroDataRecorder.formatMinutes(existingTicks) + ")" : "")
                    + ". Бей руками, ауру и аим-ассист выключи. Стоп — .neuro stop");
            String rem = NeuroDataRecorder.remainingUntilTrain(NeuroDataRecorder.totalTicks());
            if (rem != null) {
                ChatUtils.addChatMessage("§7До обучения нужно ещё " + rem + " боя.§r");
            }
        }
    }

    private void handleStop() {
        NeuroDataRecorder recorder = this.getRecorder();
        if (recorder == null) {
            ChatUtils.addChatMessage("§cМодуль Aura не найден");
        } else {
            ChatUtils.addChatMessage(recorder.stop());
        }
    }

    private void handleData() {
        List<String> datasets = NeuroDataRecorder.listDatasets();
        if (datasets.isEmpty()) {
            ChatUtils.addChatMessage("Датасетов нет. Записать — .neuro record <имя>");
            return;
        }
        int totalTicks = NeuroDataRecorder.totalTicks();
        ChatUtils.addChatMessage("Датасетов §b" + datasets.size() + "§r, всего §b"
                + NeuroDataRecorder.formatMinutes(totalTicks) + "§r боя ("
                + NeuroDataRecorder.gradeVolume(totalTicks) + ")");

        for (String ds : datasets) {
            ChatUtils.addChatMessage("§8 · §7" + ds + "§r");
        }

        int broken = NeuroDataRecorder.totalBrokenRows();
        if (broken > 0) {
            ChatUtils.addChatMessage("§7Битые строки (следы вылетов во время записи) тренер пропускает сам.§r");
        }

        String rem = NeuroDataRecorder.remainingUntilTrain(totalTicks);
        if (rem != null) {
            ChatUtils.addChatMessage("§7До обучения не хватает ещё " + rem + " записи.§r");
        }
    }

    private void handleTrain(String modelName, String epochsArg) {
        if (training) {
            ChatUtils.addChatMessage("§cОбучение уже идёт.");
            return;
        }

        String targetName = (modelName == null || modelName.isBlank()) ? NeuroModel.getActiveName() : modelName;
        String epochs = epochsArg == null ? null : (epochsArg.equalsIgnoreCase("auto") ? "0" : (epochsArg.matches("\\d+") ? epochsArg : null));

        if (epochsArg != null && epochs == null) {
            ChatUtils.addChatMessage("§cЭпохи — число или auto.");
            return;
        }

        if (!NeuroTrainerRuntime.isReady()) {
            if (PythonRuntimeInstaller.isInstalling()) {
                ChatUtils.addChatMessage("§e[Neuro] §fЕщё идёт установка компонентов (Python/PyTorch). Дождись завершения.");
                return;
            }
            ChatUtils.addChatMessage("§b[Neuro] §fКомпоненты обучения не готовы. Запускаю установку в фоне...");
            PythonRuntimeInstaller.installAsync(() -> handleTrain(modelName, epochsArg), null);
            return;
        }

        int totalTicks = NeuroDataRecorder.totalTicks();
        if (totalTicks < NeuroDataRecorder.REQUIRED_TICKS) {
            ChatUtils.addChatMessage("§cМало записи: " + NeuroDataRecorder.formatMinutes(totalTicks)
                    + " боя, запиши хотя бы несколько секунд: .neuro record <имя>§r");
            return;
        }

        File python = NeuroTrainerRuntime.findPython();
        training = true;
        ChatUtils.addChatMessage("Обучение модели §b" + targetName + "§r пошло ("
                + ("0".equals(epochs) ? "авто, пока падает val" : (epochs == null ? "400" : epochs) + " эпох")
                + "). Игра не замрёт, прогресс будет тут.");

        final String finalEpochs = epochs;
        Thread trainThread = new Thread(() -> {
            try {
                Path dataDir = NeuroModel.getDataDir();
                Path outFile = NeuroModel.getProfilePath(targetName);
                Files.createDirectories(outFile.getParent());

                Process process = NeuroTrainerRuntime.startTraining(python, dataDir, outFile, finalEpochs, null);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String clean = line.strip();
                        if (clean.isEmpty()) continue;
                        if (clean.startsWith("!! ")) {
                            ChatUtils.addChatMessage("§c" + clean.substring(3) + "§r");
                        } else if (clean.startsWith("! ")) {
                            ChatUtils.addChatMessage("§e" + clean.substring(2) + "§r");
                        } else {
                            ChatUtils.addChatMessage("§7" + clean + "§r");
                        }
                    }
                }

                int code = process.waitFor();
                if (code == 2) {
                    return;
                }
                if (code == 0) {
                    ChatUtils.addChatMessage("§aГотово. Включаю " + targetName + ".§r");
                    MinecraftClient.getInstance().execute(() -> NeuroModel.setActive(targetName));
                } else {
                    ChatUtils.addChatMessage("§cТренер упал, код " + code + ".§r");
                }
            } catch (Exception e) {
                ChatUtils.addChatMessage("§cОбучение сорвалось: " + e.getMessage() + "§r");
            } finally {
                training = false;
            }
        }, "neuro-train");

        trainThread.setDaemon(true);
        trainThread.start();
    }

    private void handleWhy() {
        ChatUtils.addChatMessage("§7Пока нечего показать — подерись немного с включённой аурой.§r");
    }

    private void handleInstall() {
        File py = NeuroTrainerRuntime.findPython();
        if (py != null && NeuroTrainerRuntime.isReady()) {
            ChatUtils.addChatMessage("§a[Neuro] Python и PyTorch уже установлены и готовы: §e" + py.getAbsolutePath());
            return;
        }
        ChatUtils.addChatMessage("§b[Neuro] §fЗапуск автоматической установки Python и PyTorch...");
        PythonRuntimeInstaller.installAsync(null, null);
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        if (subPrefix == null || subPrefix.isEmpty()) {
            return SUBCOMMANDS;
        }
        return SUBCOMMANDS.stream().filter(s -> s.startsWith(subPrefix.toLowerCase(Locale.ROOT))).toList();
    }
}
