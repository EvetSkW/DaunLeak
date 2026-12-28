package daunleak.base.module.api;

import daunleak.base.Client;

import daunleak.base.manager.event_impl.EventKey;
import daunleak.base.manager.events.orbit.EventHandler;
import daunleak.base.module.impl.combat.*;
import daunleak.base.module.impl.movement.*;
import daunleak.base.module.impl.player.*;
import daunleak.base.module.impl.render.*;
import daunleak.base.module.impl.utils.*;
import daunleak.base.display.Arrows;
import daunleak.base.display.ClickGui;

import daunleak.base.display.InterFace;

import java.util.*;
import java.util.stream.Collectors;

public final class ModuleManager extends LinkedHashMap<Class<? extends Module>, Module> {

    public void init() {

        addSorted(

                new AttackAura(),
                new HitBox(),
                new Backtrack(),
                new AntiBot(),
                new AutoSwap(),
                new AutoTotem(),
                new AimBot(),
                new ProjectileAimBot(),
                new TriggerBot(),
                new MaceExploit(),
                new HitSound(),
                new TotemSounds(),
                new WorldSounds(),
                new ClientSounds(),

                new Sprint(),
                new AirStuck(),
                new MaceHelper(),

                new NoPacket(),

                new ClickGui(),
                new Arrows(),
                new Party(),
                new NameTag(),
                new NoRender(),
                new InterpolateF5(),
                new SwingAnimation(),
                new GlassHands(),
                new ShaderEsp(),
                new ShaderSky(),
                new WorldTweaks(),
                new Atmosphere(),
                new MotionBlur(),
                new Gamma(),
                new Particles(),
                new BlockEsp(),
                new BaseFriend(),
                new FriendMarkers(),
                new Chams(),
                new ChinaHat(),
                new SantaHat(),
                new CustomCar(),
                new Cape(),
                new CustomSkins(),
                new JumpCircle(),
                new Trajectories(),
                new TotemGhost(),
                new KillEffect(),
                new MaceSounds(),
                new ItemReplacer(),
                new ItemPhysics(),
                new Hands(),
                new ViewModel(),
                new ArmorDurability(),
                new InterFace(),
                new BetterMinecraft(),
                new CustomFog(),
                new SeeInvisibles(),
                new Cosmetics(),

                new NoPush(),
                new NoDelay(),
                new ServerAssistant(),
                new WorldTracker(),
                new InventoryMove(),
                new ElytraHelper(),
                new AutoLeave(),
                new AutoTool(),
                new AuctionHelper(),
                new LockSlot(),
                new FreeCamera(),
                new FreeLook(),
                new WindHop(),
                new Structures(),
                new GodMode()

                ,
                new UnHook(),
                new NameProtect(),
                new GlassFarmer(),
                new SPJoiner(),
                new FakePlayer(),
                new ChestStealer(),
                new AutoClanUpgrade(),
                new WardenHelper(),
                new AutoWarden(),
                new AutoResell(),
                new ItemScroller(),
                new AutoDarena(),
                new DanjHelper(),
                new AutoEZ(),
                new AutoInvest(),
                new ChatHelper(),
                new AutoMine(),
                new TargetEsp(),
                new Taksa(),
                new ClickFriend(),
                new ClickPearl(),
                new TargetPearl(),
                new TrapTimer(),
                new TNTTimer(),
                new TotemTracker(),
                new DonatItems(),
                new PotionTracker(),
                new ScoreboardHP(),
                new Script(),
                new WetWorld(),
                new GrimGlide(),
                new ElytraTarget(),
                new ElytraPredict(),
                new ElytraMotion(),
                new AutoAccept(),
                new NoFriendDamage(),
                new Trails()

        );

        this.values().stream()
                .filter(Module::isAutoEnabled)
                .forEach(module -> module.setEnabled(true, false));

        Client.eventHandler().subscribe(this);
    }

    public void addSorted(Module... modules) {
        Arrays.stream(modules)
                .forEach(module -> this.put(module.getClass(), module));
    }

    public void unregister(Module... modules) {
        Arrays.stream(modules).forEach(module -> this.remove(module.getClass()));
    }

    @EventHandler
    public void onKeyboardPress(EventKey event) {
        if (event.getKey() <= 0) return;
        this.values().stream()
                .filter(module -> module.getKey() > 0 && module.getKey() == event.getKey())

                .forEach(Module::toggle);
    }

    public <T extends Module> T get(final String name) {
        return this.values().stream()
                .filter(module -> module.getName().equalsIgnoreCase(name))
                .map(module -> (T) module)
                .findFirst()
                .orElse(null);
    }

    public <T extends Module> T get(final Class<T> clazz) {
        return this.values().stream()
                .filter(module -> clazz.isAssignableFrom(module.getClass()))
                .map(clazz::cast)
                .findFirst()
                .orElse(null);
    }

    public List<Module> get(final Category category) {
        return this.values().stream()
                .filter(module -> module.getCategory() == category)
                .collect(Collectors.toList());
    }

    public Module getModule(String name) {
        return this.values().stream()
                .filter(module -> module.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private final List<Module> customModules = new java.util.concurrent.CopyOnWriteArrayList<>();

    public void registerCustomModule(Module module) {
        if (module != null && !customModules.contains(module)) {
            customModules.add(module);
        }
    }

    public void unregisterCustomModule(Module module) {
        if (module != null) {
            module.setEnabled(false, false);
            customModules.remove(module);
        }
    }

    public void clearCustomModules() {
        for (Module m : customModules) {
            try {
                m.setEnabled(false, false);
            } catch (Throwable ignored) {}
        }
        customModules.clear();
    }

    public List<Module> getCustomModules() {
        return customModules;
    }

    @Override
    public Collection<Module> values() {
        List<Module> all = new ArrayList<>(super.values());
        all.addAll(customModules);
        return all.stream()
                .sorted(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }
}
