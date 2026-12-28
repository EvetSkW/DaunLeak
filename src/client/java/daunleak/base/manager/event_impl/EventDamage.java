package daunleak.base.manager.event_impl;

import daunleak.base.manager.events.Event;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import net.minecraft.world.damagesource.DamageSource;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class EventDamage extends Event {
    private DamageSource source;
    private float amount;
}
