package daunleak.base.utils.player;

import daunleak.base.manager.event_impl.EventDamage;
import daunleak.base.manager.event_impl.EventPacket;
import daunleak.base.utils.annotation.IMinecraft;
import daunleak.base.utils.math.StopWatchP;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;

public class DamageUtil implements IMinecraft {
    private final StopWatchP timer = new StopWatchP();
    private boolean normalDamage;
    private long time = 700L;

    public void time(long time) {
        this.time = time;
    }

    public boolean isNormalDamage() {
        if (mc.player == null) return false;
        if (normalDamage) {
            if (timer.hasTimeElapsed(time)) {
                normalDamage = false;
                return false;
            }
            return true;
        }
        return false;
    }

    public void processDamage(EventDamage damage) {
        normalDamage = true;
        timer.reset();
    }

    public void onPacketEvent(EventPacket packet) {
        if (mc.player == null) return;

        if (packet.getPacket() instanceof EntityVelocityUpdateS2CPacket velocityPacket) {
            if (velocityPacket.getEntityId() == mc.player.getId()) {
                normalDamage = true;
                timer.reset();
            }
        } else if (packet.getPacket() instanceof EntityDamageS2CPacket damagePacket) {
            if (damagePacket.entityId() == mc.player.getId()) {
                normalDamage = true;
                timer.reset();
            }
        } else if (packet.getPacket() instanceof ExplosionS2CPacket) {
            normalDamage = true;
            timer.reset();
        }
    }

    public void reset() {
        normalDamage = false;
        timer.reset();
    }
}
