package daunleak.base.module.impl.combat.aura.rotation.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Environment(value = EnvType.CLIENT)
public final class NeuroTrainerRuntime {
    private static final String TORCH_WHEEL_URL = "https://download.pytorch.org/whl/cpu";
    private static final String PYPI_URL = "https://pypi.org/simple";

    private static volatile boolean setupRunning = false;
    private static volatile boolean downloading = false;
    private static volatile String lastError = null;

    private NeuroTrainerRuntime() {
    }

    public static void startSetup() {
        PythonRuntimeInstaller.installAsync(null, null);
    }

    private static void installPackages(File pythonExe) {
        downloading = true;
        try {
            if (!isNumpyInstalled() && !runPip(pythonExe, "numpy")) {
                return;
            }
            if (!isTorchInstalled()) {
                if (!runPip(pythonExe, "torch", "--index-url", TORCH_WHEEL_URL, "--extra-index-url", PYPI_URL)) {
                    return;
                }
            }
            if (isReady()) {
                lastError = null;
            }
        } finally {
            downloading = false;
            setupRunning = false;
        }
    }

    private static boolean runPip(File pythonExe, String... args) {
        List<String> command = new ArrayList<>(List.of(pythonExe.getAbsolutePath(), "-m", "pip", "install"));
        command.addAll(List.of(args));
        command.add("--no-warn-script-location");
        command.add("--disable-pip-version-check");
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank()) continue;
                    System.out.println("[Neuro][pip] " + line.strip());
                }
            }
            int code = process.waitFor();
            if (code == 0) {
                return true;
            }
            lastError = "pip " + args[0] + " вернул " + code;
        } catch (Exception e) {
            lastError = e.getMessage();
            System.err.println("[Neuro] Установка " + args[0] + " сорвалась: " + e.getMessage());
        }
        return false;
    }

    public static boolean isDownloading() {
        return downloading;
    }

    public static String getLastError() {
        return lastError;
    }

    public static boolean isReady() {
        return isNumpyInstalled() && isTorchInstalled();
    }

    public static boolean isNumpyInstalled() {
        return isPackageInstalled("numpy");
    }

    public static boolean isTorchInstalled() {
        return isPackageInstalled("torch");
    }

    private static boolean isPackageInstalled(String pkg) {
        File pythonExe = findPython();
        if (pythonExe == null) {
            return false;
        }
        File baseDir = pythonExe.getParentFile();
        if (baseDir != null) {
            if (new File(baseDir, "Lib/site-packages/" + pkg + "/__init__.py").isFile()
                    || new File(baseDir, "lib/python3.11/site-packages/" + pkg + "/__init__.py").isFile()
                    || new File(baseDir, "Lib/site-packages/" + pkg).isDirectory()) {
                return true;
            }
        }
        try {
            Process p = new ProcessBuilder(pythonExe.getAbsolutePath(), "-c", "import " + pkg).redirectErrorStream(true).start();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static Path getTrainerDir() {
        return NeuroModel.getNeuroDir().resolve("trainer");
    }

    public static File findPython() {
        File runtimePy = PythonRuntimeInstaller.getRuntimePython();
        if (runtimePy != null && runtimePy.isFile()) {
            return runtimePy;
        }

        // Search PATH or where.exe
        try {
            Process p = new ProcessBuilder("where.exe", "python").redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty()) {
                        File f = new File(line);
                        if (f.isFile()) return f;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            String[] exes = new String[]{"python.exe", "python3.exe", "py.exe", "python"};
            for (String dir : pathEnv.split(File.pathSeparator)) {
                for (String exe : exes) {
                    File candidate = new File(dir.trim(), exe);
                    if (candidate.isFile()) return candidate;
                }
            }
        }
        return null;
    }

    public static Process startTraining(File pythonExe, Path dataDir, Path outPath, String epochs, String session) throws Exception {
        Path trainerDir = getTrainerDir();
        Files.createDirectories(trainerDir);

        String commonSrc = readResourceOrFile("common.py");
        String trainSrc = readResourceOrFile("train_aura.py");

        Path commonFile = trainerDir.resolve("common.py");
        Path trainFile = trainerDir.resolve("train_aura.py");
        Files.writeString(commonFile, commonSrc, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        Files.writeString(trainFile, trainSrc, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

        String runnerScript = buildRunnerScript(commonSrc, trainSrc, trainerDir);

        List<String> command = new ArrayList<>(List.of(
                pythonExe.getAbsolutePath(),
                "-u",
                "-",
                "--data",
                dataDir.toAbsolutePath().toString(),
                "--out",
                outPath.toAbsolutePath().toString()
        ));
        if (epochs != null && !epochs.isBlank()) {
            command.add("--epochs");
            command.add(epochs);
        }

        ProcessBuilder processBuilder = new ProcessBuilder(command).directory(trainerDir.toFile()).redirectErrorStream(true);
        processBuilder.environment().put("PYTHONIOENCODING", "utf-8");
        processBuilder.environment().put("PYTHONDONTWRITEBYTECODE", "1");
        Process process = processBuilder.start();

        try (OutputStream os = process.getOutputStream()) {
            os.write(runnerScript.getBytes(StandardCharsets.UTF_8));
        }

        return process;
    }

    private static String buildRunnerScript(String commonCode, String trainCode, Path trainerDir) {
        String b64Common = Base64.getEncoder().encodeToString(commonCode.getBytes(StandardCharsets.UTF_8));
        String b64Train = Base64.getEncoder().encodeToString(trainCode.getBytes(StandardCharsets.UTF_8));
        String homePath = trainerDir.toAbsolutePath().toString().replace("\\", "\\\\");

        return ("import base64, sys, types\n" +
                "__rs_home = \"%s\"\n" +
                "__rs_common = types.ModuleType(\"common\")\n" +
                "__rs_common.__file__ = __rs_home + \"/common.py\"\n" +
                "exec(compile(base64.b64decode(\"%s\").decode(\"utf-8\"), \"common.py\", \"exec\"), __rs_common.__dict__)\n" +
                "sys.modules[\"common\"] = __rs_common\n" +
                "__rs_globals = {\"__name__\": \"__main__\", \"__file__\": __rs_home + \"/train_aura.py\"}\n" +
                "exec(compile(base64.b64decode(\"%s\").decode(\"utf-8\"), \"train_aura.py\", \"exec\"), __rs_globals)\n"
        ).formatted(homePath, b64Common, b64Train);
    }

    private static String readResourceOrFile(String name) throws IOException {
        InputStream stream = NeuroTrainerRuntime.class.getClassLoader().getResourceAsStream("assets/client/neuro/trainer/" + name);
        if (stream == null) {
            stream = NeuroTrainerRuntime.class.getClassLoader().getResourceAsStream("assets/rockstar/neuro/trainer/" + name);
        }
        if (stream != null) {
            try (InputStream in = stream) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        Path local = Path.of("tools/rotation-model/" + name);
        if (Files.isRegularFile(local)) {
            return Files.readString(local, StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("В jar и файлах нет " + name);
    }
}
