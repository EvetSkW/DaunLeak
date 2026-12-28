package daunleak.base.module.impl.combat.aura.rotation.neuro;

import daunleak.base.utils.math.ChatUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Environment(value = EnvType.CLIENT)
public final class PythonRuntimeInstaller {
    private static volatile boolean installing = false;

    private static final List<String> PYTHON_URLS = List.of(
            "https://www.python.org/ftp/python/3.11.9/python-3.11.9-embed-amd64.zip",
            "https://registry.npmmirror.com/-/binary/python/3.11.9/python-3.11.9-embed-amd64.zip"
    );
    private static final String GET_PIP_URL = "https://bootstrap.pypa.io/get-pip.py";
    private static final String TORCH_WHEEL_URL = "https://download.pytorch.org/whl/cpu";
    private static final String PYPI_URL = "https://pypi.org/simple";

    private PythonRuntimeInstaller() {
    }

    public static boolean isInstalling() {
        return installing;
    }

    public static Path getRuntimeDir() {
        return NeuroModel.getNeuroDir().resolve("runtime");
    }

    public static File getRuntimePython() {
        Path dir = getRuntimeDir();
        File f1 = dir.resolve("python.exe").toFile();
        if (f1.isFile()) return f1;
        File f2 = dir.resolve("python/python.exe").toFile();
        if (f2.isFile()) return f2;
        return null;
    }

    public static synchronized void installAsync(Runnable onComplete, Consumer<String> onError) {
        if (installing) {
            ChatUtils.addChatMessage("§e[Neuro] Установка Python уже выполняется в фоне...");
            return;
        }

        installing = true;
        Thread installThread = new Thread(() -> {
            try {
                Path runtimeDir = getRuntimeDir();
                Files.createDirectories(runtimeDir);

                File pyExe = getRuntimePython();
                if (pyExe == null || !pyExe.isFile()) {
                    ChatUtils.addChatMessage("§b[Neuro] §f1/3: Скачивание портативного Python 3.11 (~10 МБ)...");
                    Path zipFile = runtimeDir.resolve("python-embed.zip");

                    boolean downloaded = false;
                    for (String urlStr : PYTHON_URLS) {
                        try {
                            downloadFileWithProgress(urlStr, zipFile, percent -> {
                                if (percent % 25 == 0 || percent == 100) {
                                    ChatUtils.addChatMessage("§7[Neuro] Скачивание Python: §e" + percent + "%");
                                }
                            });
                            downloaded = true;
                            break;
                        } catch (Exception e) {
                            System.err.println("[Neuro] Ошибка скачивания с " + urlStr + ": " + e.getMessage());
                        }
                    }

                    if (!downloaded || !Files.isRegularFile(zipFile)) {
                        throw new IOException("Не удалось скачать архив Python.");
                    }

                    ChatUtils.addChatMessage("§b[Neuro] §fРаспаковка архива в runtime...");
                    unzip(zipFile, runtimeDir);
                    Files.deleteIfExists(zipFile);

                    pyExe = runtimeDir.resolve("python.exe").toFile();
                    if (!pyExe.isFile()) {
                        throw new IOException("python.exe не найден после распаковки");
                    }
                }

                // Enable site-packages in python311._pth
                Path pthFile = runtimeDir.resolve("python311._pth");
                if (Files.exists(pthFile)) {
                    String content = Files.readString(pthFile, StandardCharsets.UTF_8);
                    content = content.replace("#import site", "import site");
                    if (!content.contains("Lib/site-packages")) {
                        content = content + "\nLib/site-packages\nLib\n.\n";
                    }
                    Files.writeString(pthFile, content, StandardCharsets.UTF_8);
                }

                Path sitePackages = runtimeDir.resolve("Lib").resolve("site-packages");
                Files.createDirectories(sitePackages);

                boolean pipInstalled = false;
                try {
                    Process checkPip = new ProcessBuilder(pyExe.getAbsolutePath(), "-m", "pip", "--version")
                            .directory(runtimeDir.toFile())
                            .redirectErrorStream(true)
                            .start();
                    pipInstalled = checkPip.waitFor() == 0;
                } catch (Exception ignored) {
                }

                if (!pipInstalled) {
                    ChatUtils.addChatMessage("§b[Neuro] §f2/3: Установка менеджера пакетов pip...");
                    Path pipScript = runtimeDir.resolve("get-pip.py");
                    try {
                        downloadFile(GET_PIP_URL, pipScript);
                        Process p = new ProcessBuilder(pyExe.getAbsolutePath(), pipScript.toAbsolutePath().toString(), "--no-warn-script-location", "--disable-pip-version-check")
                                .directory(runtimeDir.toFile())
                                .redirectErrorStream(true)
                                .start();
                        p.waitFor();
                        Files.deleteIfExists(pipScript);
                    } catch (Exception e) {
                        System.err.println("[Neuro] Предупреждение pip setup: " + e.getMessage());
                    }
                }

                if (!NeuroTrainerRuntime.isReady()) {
                    ChatUtils.addChatMessage("§b[Neuro] §f3/3: Установка NumPy и PyTorch (~200 МБ, разово)...");
                    try {
                        Process p = new ProcessBuilder(
                                pyExe.getAbsolutePath(), "-m", "pip", "install",
                                "numpy", "torch",
                                "--index-url", TORCH_WHEEL_URL,
                                "--extra-index-url", PYPI_URL,
                                "--no-warn-script-location",
                                "--disable-pip-version-check"
                        ).directory(runtimeDir.toFile()).redirectErrorStream(true).start();
                        try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.isBlank()) continue;
                                System.out.println("[Neuro][pip] " + line.strip());
                            }
                        }
                        p.waitFor();
                    } catch (Exception e) {
                        System.err.println("[Neuro] Предупреждение torch install: " + e.getMessage());
                    }
                }

                ChatUtils.addChatMessage("§a[Neuro] §fПортативный Python успешно установлен и готов к обучению!");
                installing = false;

                if (onComplete != null) {
                    onComplete.run();
                }
            } catch (Throwable t) {
                installing = false;
                ChatUtils.addChatMessage("§c[Neuro] Ошибка автоматической установки Python: " + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
                if (onError != null) {
                    onError.accept(t.getMessage());
                }
            }
        }, "Neuro-Python-Installer");

        installThread.setDaemon(true);
        installThread.start();
    }

    private static void downloadFile(String urlStr, Path target) throws IOException {
        URL url = URI.create(urlStr).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        try (InputStream in = conn.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void downloadFileWithProgress(String urlStr, Path target, Consumer<Integer> onProgress) throws IOException {
        URL url = URI.create(urlStr).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        long contentLength = conn.getContentLengthLong();
        byte[] buffer = new byte[8192];
        long totalRead = 0;
        int lastReportedPercent = -1;

        try (InputStream in = conn.getInputStream();
             OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                totalRead += read;
                if (contentLength > 0) {
                    int percent = (int) (totalRead * 100 / contentLength);
                    if (percent != lastReportedPercent && percent % 25 == 0) {
                        lastReportedPercent = percent;
                        if (onProgress != null) onProgress.accept(percent);
                    }
                }
            }
        }
        if (onProgress != null) onProgress.accept(100);
    }

    private static void unzip(Path zipFile, Path destDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path newPath = destDir.resolve(entry.getName()).normalize();
                if (!newPath.startsWith(destDir)) {
                    throw new IOException("Запись zip выходит за пределы целевой папки: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(newPath);
                } else {
                    Files.createDirectories(newPath.getParent());
                    try (OutputStream os = Files.newOutputStream(newPath, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                        zis.transferTo(os);
                    } catch (Exception e) {
                        // ignore if file already exists/locked
                    }
                }
                zis.closeEntry();
            }
        }
    }
}
