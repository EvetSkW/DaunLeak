package daunleak.base.module.impl.render;

import daunleak.base.Client;
import daunleak.base.manager.event_impl.AttackEvent;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.manager.event_impl.EventRender3D;
import daunleak.base.manager.event_impl.EventUpdate;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.ModuleInfo;
import daunleak.base.module.api.settings.impl.BooleanSetting;
import daunleak.base.module.api.settings.impl.ButtonSetting;
import daunleak.base.module.api.settings.impl.MultiBooleanSetting;
import daunleak.base.module.api.settings.impl.SliderSetting;
import daunleak.base.module.impl.render.models.FpvDroneController;
import daunleak.base.module.impl.render.models.FpvDroneModel;
import daunleak.base.module.impl.render.models.WheelchairModel;
import daunleak.base.screen.CosmeticsGuiScreen;
import daunleak.base.utils.other.Instance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.lang.reflect.Field;
import java.util.*;

@ModuleInfo(
        name = "Cosmetics",
        desc = "Кастомные 3D аксессуары и косметика",
        category = Category.RENDER
)
public class Cosmetics extends Module {

    public static boolean isPulseLoaded() {
        return true;
    }


    public final BooleanSetting pulseFriends = new BooleanSetting(this, "cosmetics на друзей", true);

    public final MultiBooleanSetting cosmetics = new MultiBooleanSetting(this, "Кастомная косметика",
            new BooleanSetting("Инвалидная коляска", false),
            new BooleanSetting("FPV-Drun", false),
            new BooleanSetting("Figura", false)
    );

    public final BooleanSetting wheelchairFriends = new BooleanSetting(this, "Коляска на друзей", true)
            .setVisible(() -> isCosmeticActive("инвалидная коляска"));

    public final BooleanSetting fpvDroneFriends = new BooleanSetting(this, "Дрон на друзей", true)
            .setVisible(() -> isCosmeticActive("fpv-drun"));
    public final SliderSetting fpvDroneSize = new SliderSetting(this, "Размер дрона", 1.0f, 0.2f, 2.5f, 0.05f)
            .setVisible(() -> isCosmeticActive("fpv-drun"));
    public final SliderSetting fpvDroneHeight = new SliderSetting(this, "Высота дрона", 0.0f, -1.0f, 2.0f, 0.05f)
            .setVisible(() -> isCosmeticActive("fpv-drun"));
    public final BooleanSetting fpvDroneKamikaze = new BooleanSetting(this, "При смерти", true)
            .setVisible(() -> isCosmeticActive("fpv-drun"));
    public final SliderSetting fpvDroneKamikazeHp = new SliderSetting(this, "ХП для атаки", 3.0f, 1.0f, 10.0f, 0.5f)
            .setVisible(() -> isCosmeticActive("fpv-drun") && fpvDroneKamikaze.getValue());

    public final BooleanSetting figuraAutoLoad = new BooleanSetting(this, "Автозагрузка Figura", true)
            .setVisible(() -> isCosmeticActive("figura"));
    public final BooleanSetting figuraShowToFriends = new BooleanSetting(this, "Figura у друзей", true)
            .setVisible(() -> isCosmeticActive("figura"));

    private WheelchairModel wheelchairModel;
    private FpvDroneModel fpvDroneModel;
    private final FpvDroneController droneController = new FpvDroneController();

    private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();

    public Cosmetics() {
    }

    public void openCosmeticsScreen() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null) {
            mc.setScreen(new CosmeticsGuiScreen(mc.currentScreen));
        }
    }

    public static RenderLayer getLayer(Identifier texture) {
        return LAYERS.computeIfAbsent(texture, id -> RenderLayer.of(
                "cosmetic_model_" + id.getPath().replace('/', '_').replace('.', '_'),
                RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT_NO_CULL)
                        .texture("Sampler0", id)
                        .useLightmap()
                        .useOverlay()
                        .expectedBufferSize(1 << 20)
                        .build()
        ));
    }

    public static Cosmetics getInstance() {
        return Instance.get(Cosmetics.class);
    }

    public boolean isCosmeticActive(String name) {
        if (!isEnabled()) return false;
        BooleanSetting setting = cosmetics.get(name);
        return setting != null && setting.getValue();
    }

    public WheelchairModel getWheelchairModel() {
        if (wheelchairModel == null) {
            wheelchairModel = new WheelchairModel();
        }
        return wheelchairModel;
    }

    public FpvDroneModel getFpvDroneModel() {
        if (fpvDroneModel == null) {
            fpvDroneModel = new FpvDroneModel();
        }
        return fpvDroneModel;
    }

    public FpvDroneController getDroneController() {
        return droneController;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (droneController != null) {
            droneController.reset();
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (droneController != null && isCosmeticActive("fpv-drun")) {
            droneController.onUpdate(event, this);
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (droneController != null && isCosmeticActive("fpv-drun")) {
            droneController.onAttack(event);
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (droneController != null && isCosmeticActive("fpv-drun")) {
            droneController.onPacket(event);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (droneController != null && isCosmeticActive("fpv-drun")) {
            droneController.onRender3D(event, this);
        }
    }

    public boolean isWheelchairEnabled(PlayerEntity player) {
        if (!isEnabled() || !isCosmeticActive("инвалидная коляска")) return false;
        return shouldRenderCosmeticForPlayer(player, wheelchairFriends.getValue());
    }

    public boolean isDroneEnabled(PlayerEntity player) {
        if (!isEnabled() || !isCosmeticActive("fpv-drun")) return false;
        return shouldRenderCosmeticForPlayer(player, fpvDroneFriends.getValue());
    }

    public boolean isFiguraEnabled() {
        return isEnabled() && isCosmeticActive("figura");
    }

    public boolean isFiguraAutoLoadEnabled() {
        return isFiguraEnabled() && figuraAutoLoad.getValue();
    }

    public boolean isFiguraShowToFriendsEnabled() {
        return isFiguraEnabled() && figuraShowToFriends.getValue();
    }

    public boolean shouldRenderFiguraAvatarForPlayer(String playerName, UUID playerUuid) {
        if (!isFiguraEnabled()) {
            return true;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            String localName = mc.player.getName().getString();
            UUID localUuid = mc.player.getUuid();

            boolean isSelf = (playerUuid != null && localUuid.equals(playerUuid))
                    || (playerName != null && !playerName.isEmpty() && localName.equalsIgnoreCase(playerName.trim()));
            if (isSelf) {
                return true;
            }

            if (playerName == null && playerUuid != null && mc.world != null) {
                PlayerEntity player = mc.world.getPlayerByUuid(playerUuid);
                if (player != null) {
                    playerName = player.getName().getString();
                }
            }
        }

        if (figuraShowToFriends.getValue()) {
            if (playerName != null && !playerName.isEmpty() && Client.get() != null && Client.get().friendManager() != null) {
                return Client.get().friendManager().isFriend(playerName.trim());
            }
        }

        return false;
    }

    public static void applySittingPose(PlayerEntityRenderState state) {
        if (state == null) return;
        Class<?> clazz = state.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Field f : clazz.getDeclaredFields()) {
                if (f.getType() == boolean.class) {
                    String name = f.getName().toLowerCase();
                    if (name.contains("riding") || name.contains("vehicle") || name.contains("sit")) {
                        try {
                            f.setAccessible(true);
                            f.setBoolean(state, true);
                        } catch (Throwable ignored) {}
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
    }

    public boolean shouldRenderCosmeticForPlayer(PlayerEntity player, boolean friendsEnabled) {
        if (mc.player == null || player == null) return false;
        if (player == mc.player) return true;
        return friendsEnabled && Client.get() != null
                && Client.get().friendManager() != null
                && Client.get().friendManager().isFriend(player.getName().getString());
    }
}
