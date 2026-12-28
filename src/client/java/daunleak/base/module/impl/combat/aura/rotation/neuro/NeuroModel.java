package daunleak.base.module.impl.combat.aura.rotation.neuro;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Getter
@Environment(value = EnvType.CLIENT)
public final class NeuroModel {
    public static final int FEATURES = 17;
    public static final String DEFAULT_NAME = "default";
    private static final float RHO_LIMIT = 0.95f;

    private static NeuroModel activeModel;
    private static boolean loaded = false;
    private static String activeName;

    private final float[][] gruWi;
    private final float[][] gruWh;
    private final float[][] outW;
    private final float[] gruBi;
    private final float[] gruBh;
    private final float[] outB;
    private final float[] errorCurve;
    private final int hiddenSize;
    private final int mixCount;
    private final int freezeCut;
    private final float limitYaw;
    private final float limitPitch;

    public NeuroModel(JsonObject jsonObject) {
        this.hiddenSize = jsonObject.get("hidden").getAsInt();
        this.mixCount = jsonObject.get("mix").getAsInt();
        this.freezeCut = jsonObject.has("freezeCut") ? jsonObject.get("freezeCut").getAsInt() : 12;

        JsonArray limits = jsonObject.getAsJsonArray("limits");
        this.limitYaw = limits.get(0).getAsFloat();
        this.limitPitch = limits.get(1).getAsFloat();

        this.errorCurve = jsonObject.has("error") ? parseArray(jsonObject.getAsJsonArray("error")) : new float[0];

        JsonObject gru = jsonObject.getAsJsonObject("gru");
        this.gruWi = parseMatrix(gru.getAsJsonArray("wi"));
        this.gruWh = parseMatrix(gru.getAsJsonArray("wh"));
        this.gruBi = parseArray(gru.getAsJsonArray("bi"));
        this.gruBh = parseArray(gru.getAsJsonArray("bh"));

        JsonObject out = jsonObject.getAsJsonObject("out");
        this.outW = parseMatrix(out.getAsJsonArray("w"));
        this.outB = parseArray(out.getAsJsonArray("b"));
    }

    private static float[][] parseMatrix(JsonArray jsonArray) {
        float[][] res = new float[jsonArray.size()][];
        for (int i = 0; i < jsonArray.size(); i++) {
            res[i] = parseArray(jsonArray.get(i).getAsJsonArray());
        }
        return res;
    }

    private static float[] parseArray(JsonArray jsonArray) {
        float[] res = new float[jsonArray.size()];
        for (int i = 0; i < jsonArray.size(); i++) {
            res[i] = jsonArray.get(i).getAsFloat();
        }
        return res;
    }

    public static Path getNeuroDir() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Path runDir = mc != null && mc.runDirectory != null ? mc.runDirectory.toPath() : Path.of(".");
        return runDir.resolve("Exclusive").resolve("neuro");
    }

    public static Path getDataDir() {
        return getNeuroDir().resolve("data");
    }

    public static Path getProfilePath(String name) {
        return getNeuroDir().resolve(name + ".json");
    }

    public static String getActiveName() {
        if (activeName == null) {
            try {
                Path path = getNeuroDir().resolve("active.txt");
                activeName = Files.isRegularFile(path) ? Files.readString(path).trim() : DEFAULT_NAME;
            } catch (Exception e) {
                activeName = DEFAULT_NAME;
            }
            if (activeName == null || activeName.isEmpty()) {
                activeName = DEFAULT_NAME;
            }
        }
        return activeName;
    }

    public static List<String> listProfiles() {
        List<String> list = new ArrayList<>();
        list.add(DEFAULT_NAME);
        try (Stream<Path> stream = Files.list(getNeuroDir())) {
            stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .map(path -> path.getFileName().toString().replaceFirst("\\.json$", ""))
                    .filter(name -> !list.contains(name))
                    .sorted()
                    .forEach(list::add);
        } catch (Exception ignored) {
        }
        return list;
    }

    public static boolean profileExists(String name) {
        return DEFAULT_NAME.equals(name) || Files.isRegularFile(getProfilePath(name));
    }

    public static boolean setActive(String name) {
        if (!profileExists(name)) {
            return false;
        }
        activeName = name;
        try {
            Files.createDirectories(getNeuroDir());
            Files.writeString(getNeuroDir().resolve("active.txt"), name);
        } catch (Exception e) {
            System.err.println("[Neuro] Не записать активную модель: " + e.getMessage());
        }
        invalidate();
        return true;
    }

    public static NeuroModel getActive() {
        if (!loaded) {
            loaded = true;
            activeModel = load(getActiveName());
        }
        return activeModel;
    }

    public static void invalidate() {
        loaded = false;
        activeModel = null;
    }

    public static NeuroModel loadFromJsonString(String name, String jsonStr) {
        try {
            JsonObject jsonObject = JsonParser.parseString(jsonStr).getAsJsonObject();
            if (jsonObject.get("features").getAsInt() != FEATURES) {
                return null;
            }
            if (!jsonObject.has("mix")) {
                return null;
            }
            if (!jsonObject.has("units")) {
                return null;
            }
            if ("deg".equals(jsonObject.get("units").getAsString())) {
                return new NeuroModel(jsonObject);
            }
            return null;
        } catch (Exception e) {
            System.err.println("[Neuro] Модель " + name + " не читается: " + e.getMessage());
            return null;
        }
    }

    public static NeuroModel loadFromJsonString(String jsonStr) {
        return loadFromJsonString(DEFAULT_NAME, jsonStr);
    }

    private static NeuroModel load(String name) {
        try {
            Path path = getProfilePath(name);
            if (Files.isRegularFile(path)) {
                return loadFromJsonString(name, Files.readString(path));
            } else {
                if (!DEFAULT_NAME.equals(name)) {
                    return null;
                }
                InputStream is = NeuroModel.class.getClassLoader().getResourceAsStream("assets/client/neuro/default.json");
                if (is == null) {
                    is = NeuroModel.class.getClassLoader().getResourceAsStream("assets/rockstar/neuro/default.json");
                }
                if (is != null) {
                    try (InputStream in = is; Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        JsonObject jsonObject = JsonParser.parseReader(reader).getAsJsonObject();
                        if (jsonObject.get("features").getAsInt() != FEATURES) {
                            return null;
                        }
                        if (!jsonObject.has("mix")) {
                            return null;
                        }
                        if (!jsonObject.has("units")) {
                            return null;
                        }
                        if ("deg".equals(jsonObject.get("units").getAsString())) {
                            return new NeuroModel(jsonObject);
                        }
                        return null;
                    }
                } else {
                    return loadFromJsonString(DEFAULT_NAME, NeuroDefaultConfig.DEFAULT_CONFIG_JSON);
                }
            }
        } catch (Exception e) {
            System.err.println("[Neuro] Модель " + name + " не читается: " + e.getMessage());
            return null;
        }
    }

    public int getFreezeCut() {
        return this.freezeCut;
    }

    public float[] newHiddenState() {
        return new float[this.hiddenSize];
    }

    public float[] forward(float[] input, float[] hidden) {
        float[] gIn = new float[3 * this.hiddenSize];
        float[] gH = new float[3 * this.hiddenSize];

        for (int n = 0; n < 3 * this.hiddenSize; n++) {
            float fIn = this.gruBi[n];
            float[] wiRow = this.gruWi[n];
            for (int j = 0; j < wiRow.length && j < input.length; j++) {
                fIn += wiRow[j] * input[j];
            }
            gIn[n] = fIn;

            float fH = this.gruBh[n];
            float[] whRow = this.gruWh[n];
            for (int j = 0; j < whRow.length && j < hidden.length; j++) {
                fH += whRow[j] * hidden[j];
            }
            gH[n] = fH;
        }

        for (int n = 0; n < this.hiddenSize; n++) {
            float r = sigmoid(gIn[n] + gH[n]);
            float z = sigmoid(gIn[this.hiddenSize + n] + gH[this.hiddenSize + n]);
            float c = (float) Math.tanh(gIn[2 * this.hiddenSize + n] + r * gH[2 * this.hiddenSize + n]);
            hidden[n] = (1.0f - z) * c + z * hidden[n];
        }

        float[] output = new float[this.outW.length];
        for (int i = 0; i < this.outW.length; i++) {
            float sum = this.outB[i];
            float[] wRow = this.outW[i];
            for (int j = 0; j < wRow.length && j < hidden.length; j++) {
                sum += wRow[j] * hidden[j];
            }
            output[i] = sum;
        }
        return output;
    }

    public int sampleMixture(float[] output, float rand) {
        float maxLogit = output[1];
        for (int i = 1; i < this.mixCount; i++) {
            maxLogit = Math.max(maxLogit, output[1 + 6 * i]);
        }
        float sumExp = 0.0f;
        for (int i = 0; i < this.mixCount; i++) {
            sumExp += (float) Math.exp(output[1 + 6 * i] - maxLogit);
        }
        float threshold = rand * sumExp;
        for (int i = 0; i < this.mixCount; i++) {
            if ((threshold -= (float) Math.exp(output[1 + 6 * i] - maxLogit)) <= 0.0f) {
                return i;
            }
        }
        return this.mixCount - 1;
    }

    public float sampleErrorCurve(float rand) {
        if (this.errorCurve.length == 0) {
            return 0.0f;
        }
        float pos = Math.max(0.0f, Math.min(1.0f, rand)) * (float) (this.errorCurve.length - 1);
        int idx = (int) pos;
        if (idx >= this.errorCurve.length - 1) {
            return this.errorCurve[this.errorCurve.length - 1];
        }
        return this.errorCurve[idx] + (this.errorCurve[idx + 1] - this.errorCurve[idx]) * (pos - (float) idx);
    }

    public float computeStep(float mu, float logStd, boolean isYaw, float randGaussian, float fovLimit) {
        float std = (float) Math.exp(Math.max(-4.0f, Math.min(1.5f, logStd)));
        float raw = Math.max(-8.0f, Math.min(8.0f, mu + fovLimit * std * randGaussian));
        float limit = isYaw ? this.limitYaw : this.limitPitch;
        return Math.max(-limit, Math.min(limit, (float) Math.sinh(raw)));
    }

    public static float boundedTanh(float f) {
        return (float) Math.tanh(f) * RHO_LIMIT;
    }

    public static float sigmoid(float f) {
        return 1.0f / (1.0f + (float) Math.exp(-f));
    }
}
