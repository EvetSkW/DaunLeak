package daunleak.base.module.impl.combat.aura;

import daunleak.base.module.impl.combat.aura.rotation.*;
import daunleak.base.module.impl.combat.aura.rotation.neuro.NeuroRotation;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RotationType {

    FUNTIME("FunTime", new FunTimeRotation()),
    SPOOKYTIME("SpookyTime", new SpookyTimeRotation()),
    SLIMEWORLD("SlimeWorld", new SlimeWorldRotation()),
    ReallyWorld("ReallyWorld", new ReallyWorldRotation()),
    LONYGRIEF("LonyGrief", new LonyGriefRotation()),
    NEURO("Neuro", new NeuroRotation()),
    HVH("HvH", new HvHRotation()),
    WELLMINE("Shard", new WellMineRotation()),
    SLOTH("Sloth", new SlothRotation()),
    LEGIT("Legit", new LegitRotation());

    private final String name;
    private final RotationAura rotation;

}
