/*
 * Decompiled with CFR 0.152.
 */
package dev.pulse.cosmetics;

import dev.pulse.cosmetics.CosmeticCategory;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.CosmeticKind;
import dev.pulse.cosmetics.CosmeticSelection;
import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CosmeticWarmup {
    private static final Set<Integer> QUEUED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "pulse-cosmetic-model-warmup");
        thread.setDaemon(true);
        thread.setPriority(1);
        return thread;
    });

    public static void warmLocalSelections() {
        for (CosmeticCategory category : new CosmeticCategory[]{CosmeticCategory.WINGS, CosmeticCategory.HAT, CosmeticCategory.BODYWEAR, CosmeticCategory.PET}) {
            CosmeticWarmup.warm(CosmeticSelection.getEntry(category));
        }
    }

    public static void warm(CosmeticEntry entry) {
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY || !QUEUED.add(entry.id())) {
            return;
        }
        WORKER.execute(() -> PulseSourceModelLoader.preload(entry));
    }

    private CosmeticWarmup() {
    }
}

