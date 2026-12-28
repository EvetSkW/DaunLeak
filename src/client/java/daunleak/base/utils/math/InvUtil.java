package daunleak.base.utils.math;

import com.mojang.blaze3d.platform.InputConstants;
import daunleak.base.utils.annotation.IMinecraft;
import lombok.experimental.UtilityClass;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import daunleak.base.utils.math.InputCodes;

import java.util.stream.IntStream;

@UtilityClass
public class InvUtil implements IMinecraft {

    public int getItemInHotBar(Item item) {
        return IntStream.range(0, 9).filter(i -> mc.player.getInventory().getItem(i).getItem().equals(item)).findFirst().orElse(-1);
    }

    public static int getItemIndex(Item item) {
        if (mc.player == null) return -1;

        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            if (mc.player.getInventory().getItem(i).getItem() == item) {
                return i;
            }
        }
        return -1;
    }
    public static boolean isKeyPressed(long handle, int code) {
        return InputCodes.getKeyState(handle, code) == 1;
    }
    public void addTaskWithLock(Runnable task, long delayMs) {
        if (mc.player == null) return;

        setMovementKeys(false);

        new Thread(() -> {
            try {
                Thread.sleep(30);

                mc.execute(() -> {
                    if (task != null) {
                        task.run();
                    }
                });

                Thread.sleep(delayMs);

                mc.execute(() -> {
                    setMovementKeys(true);
                });

            } catch (InterruptedException e) {
                e.printStackTrace();

                mc.execute(() -> setMovementKeys(true));
            }
        }).start();
    }
    private void setMovementKeys(boolean state) {
        KeyMapping[] movementKeys = {
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight,
                mc.options.keyJump,
                mc.options.keySprint
        };

        long handle = mc.getWindow().handle();

        for (KeyMapping keyBinding : movementKeys) {
            boolean pressed = state && InputConstants.isKeyDown(keyBinding.getDefaultKey().getValue());
            keyBinding.setDown(pressed);
        }
    }
    public static boolean doesHotbarHaveItem(Item item) {
        if (mc.player == null) return false;

        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).getItem() == item) {
                return true;
            }
        }
        return false;
    }

    public static void inventorySwapClick(Item item, boolean rotation) {
        if (mc.player == null || mc.gameMode == null) return;

        int index = getItemIndex(item);
        if (index == -1) return;

        int currentSlot = mc.player.getInventory().getSelectedSlot();

        if (index < 9) {
            if (index != currentSlot) {
                mc.player.connection.send(
                        new ServerboundSetCarriedItemPacket(index)
                );
            }

            mc.player.connection.send(
                    new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0,mc.player.getYRot(),mc.player.getXRot())
            );

            if (index != currentSlot) {
                mc.player.connection.send(
                        new ServerboundSetCarriedItemPacket(currentSlot)
                );
            }
            return;
        }

        int swapSlot = currentSlot;

        mc.gameMode.handleContainerInput(
                mc.player.containerMenu.containerId,
                index,
                swapSlot,
                ContainerInput.SWAP,
                mc.player
        );

        mc.player.connection.send(
                new ServerboundSetCarriedItemPacket(swapSlot)
        );

        mc.player.connection.send(
                new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 0,mc.player.getYRot(),mc.player.getXRot())
        );

        mc.player.connection.send(
                new ServerboundSetCarriedItemPacket(currentSlot)
        );

        mc.gameMode.handleContainerInput(
                mc.player.containerMenu.containerId,
                index,
                swapSlot,
                ContainerInput.SWAP,
                mc.player
        );
    }

    public int find(Item item) {
        int slot = -1;

        for (int i = 0; i < 36; ++i) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() == item) {
                slot = i;
                break;
            }
        }

        if (slot < 9 && slot != -1) {
            slot += 36;
        }

        return slot;
    }
    public static int findnew(Item item, int start, int end) {
        if (mc.player != null) {
            for (int i = end; i >= start; --i) {
                if (mc.player.containerMenu.containerId != 0 && mc.player.containerMenu.getSlot(i).getItem().getItem() == item) {
                    return i;
                }

                if (mc.player.containerMenu.containerId == 0 && mc.player.getInventory().getItem(i).getItem() == item) {
                    return i;
                }
            }
        }
        return -1;
    }

    public int find(Item item, boolean ignoreEnchanted) {
        return find(item, ignoreEnchanted, false);
    }

    public int find(Item item, boolean ignoreEnchanted, boolean onlyEnchanted) {
        int slot = -1;

        if (onlyEnchanted) {
            for (int i = 0; i < 36; ++i) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (!stack.isEmpty() && stack.getItem() == item && stack.isEnchanted()) {
                    slot = i;
                    break;
                }
            }
        } else {

            for (int i = 0; i < 36; ++i) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (!stack.isEmpty() && stack.getItem() == item && !stack.isEnchanted()) {
                    slot = i;
                    break;
                }
            }

            if (slot == -1 && !ignoreEnchanted) {
                for (int i = 0; i < 36; ++i) {
                    ItemStack stack = mc.player.getInventory().getItem(i);
                    if (!stack.isEmpty() && stack.getItem() == item) {
                        slot = i;
                        break;
                    }
                }
            }
        }

        if (slot < 9 && slot != -1) {
            slot += 36;
        }

        return slot;
    }

}

