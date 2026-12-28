package daunleak.base.script;

import daunleak.base.Client;
import daunleak.base.module.api.Category;
import daunleak.base.module.api.Module;
import daunleak.base.module.api.settings.impl.*;
import daunleak.base.utils.colors.ColorUtil;
import daunleak.base.utils.notification.NotificationManager;
import org.luaj.vm2.*;
import org.luaj.vm2.lib.VarArgFunction;
import org.luaj.vm2.lib.ZeroArgFunction;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class LuaBridge {

    public static void setupEnvironment(Globals globals, ScriptContext scriptContext) {
        Minecraft mc = Minecraft.getInstance();

        LuaTable clientTable = new LuaTable();

        clientTable.set("registerModule", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                String catName = args.optjstring(off + 2, "Misc");
                String desc = args.optjstring(off + 3, "");

                Category category = Category.OTHER;
                for (Category c : Category.values()) {
                    if (c.name().equalsIgnoreCase(catName) || c.getName().equalsIgnoreCase(catName)) {
                        category = c;
                        break;
                    }
                }

                LuaCustomModule module = new LuaCustomModule(name, desc, category);
                Client.get().moduleManager().registerCustomModule(module);
                ScriptManager.get().trackCustomModule(module);

                return wrapModule(module);
            }
        });

        clientTable.set("print", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String text = args.checkjstring(off + 1);
                if (mc.player != null) {
                    mc.player.sendSystemMessage(Component.literal("§8[§bLua§8] §f" + text.replace("&", "§")));
                } else {
                    System.out.println("[Lua] " + text);
                }
                return LuaValue.NIL;
            }
        });

        clientTable.set("notify", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String title = args.checkjstring(off + 1);
                String desc = args.optjstring(off + 2, "");
                int duration = args.optint(off + 3, 3000);
                try {
                    NotificationManager.send(title + (desc.isEmpty() ? "" : ": " + desc), NotificationManager.Type.INFO, duration);
                } catch (Throwable ignored) {
                }
                return LuaValue.NIL;
            }
        });

        clientTable.set("getFps", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(Minecraft.getInstance().getFps());
            }
        });

        clientTable.set("getTime", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(System.currentTimeMillis());
            }
        });

        clientTable.set("isIngame", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.level != null);
            }
        });

        clientTable.set("getModule", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                Module m = Client.get().moduleManager().getModule(name);
                if (m instanceof LuaCustomModule lcm) {
                    return wrapModule(lcm);
                } else if (m != null) {
                    LuaTable modTable = new LuaTable();
                    modTable.set("name", LuaValue.valueOf(m.getName()));
                    modTable.set("isEnabled", new ZeroArgFunction() {
                        @Override
                        public LuaValue call() {
                            return LuaValue.valueOf(m.isEnabled());
                        }
                    });
                    modTable.set("setEnabled", new VarArgFunction() {
                        @Override
                        public Varargs invoke(Varargs a) {
                            int o = (a.istable(1) || a.isuserdata(1)) ? 1 : 0;
                            m.setEnabled(a.checkboolean(o + 1));
                            return LuaValue.NIL;
                        }
                    });
                    modTable.set("toggle", new ZeroArgFunction() {
                        @Override
                        public LuaValue call() {
                            m.toggle();
                            return LuaValue.NIL;
                        }
                    });
                    return modTable;
                }
                return LuaValue.NIL;
            }
        });

        clientTable.set("toggleModule", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                Module m = Client.get().moduleManager().getModule(name);
                if (m != null) {
                    m.toggle();
                    return LuaValue.valueOf(m.isEnabled());
                }
                return LuaValue.FALSE;
            }
        });

        globals.set("client", clientTable);
        globals.set("Script", clientTable);

        LuaTable playerTable = new LuaTable();

        playerTable.set("getX", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getX() : 0);
            }
        });

        playerTable.set("getY", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getY() : 0);
            }
        });

        playerTable.set("getZ", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getZ() : 0);
            }
        });

        playerTable.set("getYaw", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getYRot() : 0);
            }
        });

        playerTable.set("getPitch", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getXRot() : 0);
            }
        });

        playerTable.set("setYaw", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) mc.player.setYRot((float) args.checkdouble(off + 1));
                return LuaValue.NIL;
            }
        });

        playerTable.set("setPitch", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) mc.player.setXRot((float) args.checkdouble(off + 1));
                return LuaValue.NIL;
            }
        });

        playerTable.set("setRotation", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) {
                    mc.player.setYRot((float) args.checkdouble(off + 1));
                    mc.player.setXRot((float) args.checkdouble(off + 2));
                }
                return LuaValue.NIL;
            }
        });

        playerTable.set("getHealth", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getHealth() : 0);
            }
        });

        playerTable.set("getMaxHealth", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getMaxHealth() : 20);
            }
        });

        playerTable.set("getFood", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getFoodData().getFoodLevel() : 20);
            }
        });

        playerTable.set("getMotionX", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getDeltaMovement().x : 0);
            }
        });

        playerTable.set("getMotionY", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getDeltaMovement().y : 0);
            }
        });

        playerTable.set("getMotionZ", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null ? mc.player.getDeltaMovement().z : 0);
            }
        });

        playerTable.set("setMotion", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) {
                    double x = args.checkdouble(off + 1);
                    double y = args.checkdouble(off + 2);
                    double z = args.checkdouble(off + 3);
                    mc.player.setDeltaMovement(x, y, z);
                }
                return LuaValue.NIL;
            }
        });

        playerTable.set("addMotion", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) {
                    double x = args.checkdouble(off + 1);
                    double y = args.checkdouble(off + 2);
                    double z = args.checkdouble(off + 3);
                    mc.player.push(x, y, z);
                }
                return LuaValue.NIL;
            }
        });

        playerTable.set("jump", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player != null) mc.player.jumpFromGround();
                return LuaValue.NIL;
            }
        });

        playerTable.set("swing", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player != null) mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                return LuaValue.NIL;
            }
        });

        playerTable.set("attack", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (mc.player != null && mc.gameMode != null && arg.isuserdata(Entity.class)) {
                    Entity entity = (Entity) arg.touserdata(Entity.class);
                    mc.gameMode.attack(mc.player, entity);
                    mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                }
                return LuaValue.NIL;
            }
        });

        playerTable.set("sendChat", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String msg = args.checkjstring(off + 1);
                if (scriptContext != null) scriptContext.chat(msg);
                return LuaValue.NIL;
            }
        });

        playerTable.set("print", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String msg = args.checkjstring(off + 1);
                if (scriptContext != null) scriptContext.tell(msg);
                return LuaValue.NIL;
            }
        });

        playerTable.set("isSneaking", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isShiftKeyDown());
            }
        });

        playerTable.set("setSneaking", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) mc.player.setShiftKeyDown(args.checkboolean(off + 1));
                return LuaValue.NIL;
            }
        });

        playerTable.set("isSprinting", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isSprinting());
            }
        });

        playerTable.set("setSprinting", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player != null) mc.player.setSprinting(args.checkboolean(off + 1));
                return LuaValue.NIL;
            }
        });

        playerTable.set("isOnGround", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.onGround());
            }
        });

        playerTable.set("isInWater", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isInWater());
            }
        });

        playerTable.set("isAlive", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isAlive());
            }
        });

        playerTable.set("isMoving", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player == null) return LuaValue.FALSE;
                return LuaValue.valueOf(mc.player.input != null && (mc.player.input.getMoveVector().x != 0 || mc.player.input.getMoveVector().y != 0));
            }
        });

        playerTable.set("getSpeed", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player == null) return LuaValue.ZERO;
                double vx = mc.player.getDeltaMovement().x;
                double vz = mc.player.getDeltaMovement().z;
                return LuaValue.valueOf(Math.sqrt(vx * vx + vz * vz));
            }
        });

        playerTable.set("setSpeed", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player == null) return LuaValue.NIL;
                double speed = args.checkdouble(off + 1);
                float yaw = (float) Math.toRadians(mc.player.getYRot());
                double vx = -Math.sin(yaw) * speed;
                double vz = Math.cos(yaw) * speed;
                mc.player.setDeltaMovement(vx, mc.player.getDeltaMovement().y, vz);
                return LuaValue.NIL;
            }
        });

        playerTable.set("getDistanceTo", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.player == null) return LuaValue.ZERO;
                double x = args.checkdouble(off + 1);
                double y = args.checkdouble(off + 2);
                double z = args.checkdouble(off + 3);
                return LuaValue.valueOf(mc.player.distanceToSqr(x, y, z));
            }
        });

        playerTable.set("getHeldItemName", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player == null) return LuaValue.valueOf("air");
                ItemStack stack = mc.player.getMainHandItem();
                return LuaValue.valueOf(stack.getHoverName().getString());
            }
        });

        playerTable.set("getHeldItemCount", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player == null) return LuaValue.ZERO;
                return LuaValue.valueOf(mc.player.getMainHandItem().getCount());
            }
        });

        playerTable.set("getOffhandItemName", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                if (mc.player == null) return LuaValue.valueOf("air");
                ItemStack stack = mc.player.getOffhandItem();
                return LuaValue.valueOf(stack.getHoverName().getString());
            }
        });

        playerTable.set("isFallFlying", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isFallFlying());
            }
        });

        playerTable.set("isGliding", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.player != null && mc.player.isFallFlying());
            }
        });

        globals.set("player", playerTable);

        LuaTable worldTable = new LuaTable();

        worldTable.set("getPlayers", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                LuaTable table = new LuaTable();
                if (mc.level != null) {
                    int i = 1;
                    for (AbstractClientPlayer p : mc.level.players()) {
                        if (p != mc.player) {
                            table.set(i++, wrapEntity(p));
                        }
                    }
                }
                return table;
            }
        });

        worldTable.set("getEntities", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                LuaTable table = new LuaTable();
                if (mc.level != null) {
                    int i = 1;
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e != mc.player) {
                            table.set(i++, wrapEntity(e));
                        }
                    }
                }
                return table;
            }
        });

        worldTable.set("getClosestPlayer", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                double maxRange = args.optdouble(off + 1, 50.0);
                if (mc.level == null || mc.player == null) return LuaValue.NIL;

                Player closest = null;
                double closestDist = maxRange * maxRange;

                for (AbstractClientPlayer p : mc.level.players()) {
                    if (p != mc.player && p.isAlive()) {
                        double dist = mc.player.distanceToSqr(p);
                        if (dist < closestDist) {
                            closestDist = dist;
                            closest = p;
                        }
                    }
                }

                return closest != null ? wrapEntity(closest) : LuaValue.NIL;
            }
        });

        worldTable.set("getBlock", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (mc.level == null) return LuaValue.valueOf("air");
                int x = args.checkint(off + 1);
                int y = args.checkint(off + 2);
                int z = args.checkint(off + 3);
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = mc.level.getBlockState(pos);
                return LuaValue.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
            }
        });

        worldTable.set("spawnParticle", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                double x = args.checkdouble(off + 2);
                double y = args.checkdouble(off + 3);
                double z = args.checkdouble(off + 4);
                if (scriptContext != null) {
                    scriptContext.spawnParticle(name, x, y, z);
                }
                return LuaValue.NIL;
            }
        });

        worldTable.set("getTime", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(mc.level != null ? mc.level.getGameTime() : 0);
            }
        });

        globals.set("world", worldTable);

        LuaTable renderTable = new LuaTable();

        renderTable.set("drawLine", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x1 = args.checkdouble(off + 1);
                double y1 = args.checkdouble(off + 2);
                double z1 = args.checkdouble(off + 3);
                double x2 = args.checkdouble(off + 4);
                double y2 = args.checkdouble(off + 5);
                double z2 = args.checkdouble(off + 6);
                int r = args.optint(off + 7, 255);
                int g = args.optint(off + 8, 255);
                int b = args.optint(off + 9, 255);
                int a = args.optint(off + 10, 255);
                scriptContext.drawLine(x1, y1, z1, x2, y2, z2, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawGlow", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x = args.checkdouble(off + 1);
                double y = args.checkdouble(off + 2);
                double z = args.checkdouble(off + 3);
                double radius = args.optdouble(off + 4, 1.0);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 200);
                scriptContext.drawGlow(x, y, z, radius, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawBall", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x = args.checkdouble(off + 1);
                double y = args.checkdouble(off + 2);
                double z = args.checkdouble(off + 3);
                double radius = args.optdouble(off + 4, 1.0);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 200);
                scriptContext.drawBall(x, y, z, radius, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawSphere", renderTable.get("drawBall"));

        renderTable.set("drawCircle", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x = args.checkdouble(off + 1);
                double y = args.checkdouble(off + 2);
                double z = args.checkdouble(off + 3);
                double radius = args.optdouble(off + 4, 1.0);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 255);
                scriptContext.drawCircle(x, y, z, radius, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawRing", renderTable.get("drawCircle"));

        renderTable.set("drawCircleFilled", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x = args.checkdouble(off + 1);
                double y = args.checkdouble(off + 2);
                double z = args.checkdouble(off + 3);
                double radius = args.optdouble(off + 4, 1.0);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 120);
                scriptContext.drawCircleFilled(x, y, z, radius, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawBox", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double minX = args.checkdouble(off + 1);
                double minY = args.checkdouble(off + 2);
                double minZ = args.checkdouble(off + 3);
                double maxX = args.checkdouble(off + 4);
                double maxY = args.checkdouble(off + 5);
                double maxZ = args.checkdouble(off + 6);
                int r = args.optint(off + 7, 255);
                int g = args.optint(off + 8, 255);
                int b = args.optint(off + 9, 255);
                int a = args.optint(off + 10, 255);
                scriptContext.drawBox(minX, minY, minZ, maxX, maxY, maxZ, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawBoxFilled", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double minX = args.checkdouble(off + 1);
                double minY = args.checkdouble(off + 2);
                double minZ = args.checkdouble(off + 3);
                double maxX = args.checkdouble(off + 4);
                double maxY = args.checkdouble(off + 5);
                double maxZ = args.checkdouble(off + 6);
                int r = args.optint(off + 7, 255);
                int g = args.optint(off + 8, 255);
                int b = args.optint(off + 9, 255);
                int a = args.optint(off + 10, 80);
                scriptContext.drawBoxFilled(minX, minY, minZ, maxX, maxY, maxZ, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawQuad", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double x1 = args.checkdouble(off + 1);
                double y1 = args.checkdouble(off + 2);
                double z1 = args.checkdouble(off + 3);
                double x2 = args.checkdouble(off + 4);
                double y2 = args.checkdouble(off + 5);
                double z2 = args.checkdouble(off + 6);
                double x3 = args.checkdouble(off + 7);
                double y3 = args.checkdouble(off + 8);
                double z3 = args.checkdouble(off + 9);
                double x4 = args.checkdouble(off + 10);
                double y4 = args.checkdouble(off + 11);
                double z4 = args.checkdouble(off + 12);
                int r = args.optint(off + 13, 255);
                int g = args.optint(off + 14, 255);
                int b = args.optint(off + 15, 255);
                int a = args.optint(off + 16, 200);
                scriptContext.drawQuad(x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawText", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                String text = args.checkjstring(off + 1);
                double x = args.checkdouble(off + 2);
                double y = args.checkdouble(off + 3);
                double z = args.checkdouble(off + 4);
                double scale = args.optdouble(off + 5, 1.0);
                int r = args.optint(off + 6, 255);
                int g = args.optint(off + 7, 255);
                int b = args.optint(off + 8, 255);
                int a = args.optint(off + 9, 255);
                scriptContext.drawText(text, x, y, z, scale, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawTexture", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                String path = args.checkjstring(off + 1);
                double x = args.checkdouble(off + 2);
                double y = args.checkdouble(off + 3);
                double z = args.checkdouble(off + 4);
                double size = args.optdouble(off + 5, 1.0);
                int r = args.optint(off + 6, 255);
                int g = args.optint(off + 7, 255);
                int b = args.optint(off + 8, 255);
                int a = args.optint(off + 9, 255);
                scriptContext.drawTexture(path, x, y, z, size, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawHat", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double radius = args.optdouble(off + 1, 0.65);
                double height = args.optdouble(off + 2, 0.4);
                int r = args.optint(off + 3, 255);
                int g = args.optint(off + 4, 255);
                int b = args.optint(off + 5, 255);
                int a = args.optint(off + 6, 200);
                scriptContext.drawHat(radius, height, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawHatGradient", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                double radius = args.optdouble(off + 1, 0.65);
                double height = args.optdouble(off + 2, 0.4);
                double speed = args.optdouble(off + 3, 1.0);
                scriptContext.drawHatGradient(radius, height, speed);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawRect", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                float x = (float) args.checkdouble(off + 1);
                float y = (float) args.checkdouble(off + 2);
                float w = (float) args.checkdouble(off + 3);
                float h = (float) args.checkdouble(off + 4);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 255);
                scriptContext.drawRect2D(x, y, w, h, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawRoundedRect", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                float x = (float) args.checkdouble(off + 1);
                float y = (float) args.checkdouble(off + 2);
                float w = (float) args.checkdouble(off + 3);
                float h = (float) args.checkdouble(off + 4);
                float radius = (float) args.optdouble(off + 5, 4.0);
                int r = args.optint(off + 6, 255);
                int g = args.optint(off + 7, 255);
                int b = args.optint(off + 8, 255);
                int a = args.optint(off + 9, 255);
                scriptContext.drawRoundedRect2D(x, y, w, h, radius, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawOutline", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                float x = (float) args.checkdouble(off + 1);
                float y = (float) args.checkdouble(off + 2);
                float w = (float) args.checkdouble(off + 3);
                float h = (float) args.checkdouble(off + 4);
                float thick = (float) args.optdouble(off + 5, 1.0);
                int r = args.optint(off + 6, 255);
                int g = args.optint(off + 7, 255);
                int b = args.optint(off + 8, 255);
                int a = args.optint(off + 9, 255);
                scriptContext.drawOutline2D(x, y, w, h, thick, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("drawText2D", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                if (scriptContext == null) return LuaValue.NIL;
                String text = args.checkjstring(off + 1);
                float x = (float) args.checkdouble(off + 2);
                float y = (float) args.checkdouble(off + 3);
                float size = (float) args.optdouble(off + 4, 8.0);
                int r = args.optint(off + 5, 255);
                int g = args.optint(off + 6, 255);
                int b = args.optint(off + 7, 255);
                int a = args.optint(off + 8, 255);
                scriptContext.drawText2D(text, x, y, size, r, g, b, a);
                return LuaValue.NIL;
            }
        });

        renderTable.set("getScreenWidth", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(scriptContext != null ? scriptContext.getScreenWidth() : 960);
            }
        });

        renderTable.set("getScreenHeight", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(scriptContext != null ? scriptContext.getScreenHeight() : 540);
            }
        });

        globals.set("render", renderTable);
        globals.set("ctx", renderTable);
    }

    private static LuaTable wrapEntity(Entity entity) {
        LuaTable t = new LuaTable();
        t.set("name", LuaValue.valueOf(entity.getName().getString()));
        t.set("getX", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(entity.getX());
            }
        });
        t.set("getY", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(entity.getY());
            }
        });
        t.set("getZ", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(entity.getZ());
            }
        });
        t.set("getHealth", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(entity instanceof LivingEntity le ? le.getHealth() : 0);
            }
        });
        t.set("isAlive", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(entity.isAlive());
            }
        });
        t.set("raw", CoerceJavaToLua.coerce(entity));
        return t;
    }

    public static LuaTable wrapModule(LuaCustomModule module) {
        LuaTable t = new LuaTable();

        t.set("name", LuaValue.valueOf(module.getName()));
        t.set("category", LuaValue.valueOf(module.getCategory().getName()));

        t.set("isEnabled", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(module.isEnabled());
            }
        });

        t.set("setEnabled", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                module.setEnabled(args.checkboolean(off + 1));
                return LuaValue.NIL;
            }
        });

        t.set("toggle", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                module.toggle();
                return LuaValue.valueOf(module.isEnabled());
            }
        });

        t.set("addToggle", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                boolean def = args.optboolean(off + 2, false);
                BooleanSetting setting = module.addToggle(name, def);
                return wrapBooleanSetting(setting);
            }
        });

        t.set("addSlider", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                float def = (float) args.optdouble(off + 2, 1.0);
                float min = (float) args.optdouble(off + 3, 0.0);
                float max = (float) args.optdouble(off + 4, 10.0);
                float step = (float) args.optdouble(off + 5, 0.1);
                SliderSetting setting = module.addSlider(name, def, min, max, step);
                return wrapSliderSetting(setting);
            }
        });

        t.set("addMode", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                String def = args.checkjstring(off + 2);
                String[] options;
                if (args.istable(off + 3)) {
                    LuaTable tbl = args.checktable(off + 3);
                    int len = tbl.length();
                    options = new String[len];
                    for (int i = 1; i <= len; i++) {
                        options[i - 1] = tbl.get(i).tojstring();
                    }
                } else {
                    options = new String[]{def};
                }
                ModeSetting setting = module.addMode(name, def, options);
                return wrapModeSetting(setting);
            }
        });

        t.set("addString", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                String def = args.optjstring(off + 2, "");
                StringSetting setting = module.addString(name, def);
                return wrapStringSetting(setting);
            }
        });

        t.set("addColor", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                int r = args.optint(off + 2, 255);
                int g = args.optint(off + 3, 255);
                int b = args.optint(off + 4, 255);
                int a = args.optint(off + 5, 255);
                ColorSetting setting = module.addColor(name, r, g, b, a);
                return wrapColorSetting(setting);
            }
        });

        t.set("addBind", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                String name = args.checkjstring(off + 1);
                int key = args.optint(off + 2, 0);
                BindSetting setting = module.addBind(name, key);
                return wrapBindSetting(setting);
            }
        });

        t.set("onEnable", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnEnable((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onDisable", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnDisable((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onUpdate", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnUpdate((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onTick", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnUpdate((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onRender3D", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnRender3D((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onRender2D", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnRender2D((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onAttack", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnAttack((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onKey", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnKey((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onPacketSend", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnPacketSend((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onPacketReceive", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnPacketReceive((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        t.set("onMotion", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                LuaValue arg = args.arg(off + 1);
                if (arg.isfunction()) module.setOnMotion((LuaFunction) arg);
                return LuaValue.NIL;
            }
        });

        return t;
    }

    private static LuaTable wrapBooleanSetting(BooleanSetting setting) {
        LuaTable t = new LuaTable();
        t.set("get", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getValue());
            }
        });
        t.set("set", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                setting.set(args.checkboolean(off + 1));
                return LuaValue.NIL;
            }
        });
        t.set("toggle", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                setting.set(!setting.getValue());
                return LuaValue.valueOf(setting.getValue());
            }
        });
        return t;
    }

    private static LuaTable wrapSliderSetting(SliderSetting setting) {
        LuaTable t = new LuaTable();
        t.set("get", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getValue());
            }
        });
        t.set("set", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                setting.set((float) args.checkdouble(off + 1));
                return LuaValue.NIL;
            }
        });
        t.set("getMin", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.min);
            }
        });
        t.set("getMax", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.max);
            }
        });
        return t;
    }

    private static LuaTable wrapModeSetting(ModeSetting setting) {
        LuaTable t = new LuaTable();
        t.set("get", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getValue());
            }
        });
        t.set("set", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                setting.set(args.checkjstring(off + 1));
                return LuaValue.NIL;
            }
        });
        t.set("is", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                return LuaValue.valueOf(setting.is(args.checkjstring(off + 1)));
            }
        });
        return t;
    }

    private static LuaTable wrapStringSetting(StringSetting setting) {
        LuaTable t = new LuaTable();
        t.set("get", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getValue());
            }
        });
        t.set("set", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                setting.set(args.checkjstring(off + 1));
                return LuaValue.NIL;
            }
        });
        return t;
    }

    private static LuaTable wrapColorSetting(ColorSetting setting) {
        LuaTable t = new LuaTable();
        t.set("getColor", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getColor());
            }
        });
        t.set("set", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                int r = args.checkint(off + 1);
                int g = args.checkint(off + 2);
                int b = args.checkint(off + 3);
                int a = args.optint(off + 4, 255);
                setting.set(((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF));
                return LuaValue.NIL;
            }
        });
        return t;
    }

    private static LuaTable wrapBindSetting(BindSetting setting) {
        LuaTable t = new LuaTable();
        t.set("getKey", new ZeroArgFunction() {
            @Override
            public LuaValue call() {
                return LuaValue.valueOf(setting.getValue());
            }
        });
        t.set("setKey", new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs args) {
                int off = (args.istable(1) || args.isuserdata(1)) ? 1 : 0;
                setting.set(args.checkint(off + 1));
                return LuaValue.NIL;
            }
        });
        return t;
    }
}
