/*
 * Decompiled with CFR 0.152.
 */
package dev.pulse.cosmetics;

public enum CosmeticCategory {
    WINGS("\u041a\u0440\u044b\u043b\u044c\u044f"),
    CAPE("\u041f\u043b\u0430\u0449\u0438"),
    HAT("\u0413\u043e\u043b\u043e\u0432\u0430"),
    BODYWEAR("\u041d\u0430 \u0442\u0435\u043b\u043e"),
    PET("\u041f\u0438\u0442\u043e\u043c\u0446\u044b"),
    GRAFFITI("\u0413\u0440\u0430\u0444\u0444\u0438\u0442\u0438");

    private final String title;

    private CosmeticCategory(String title) {
        this.title = title;
    }

    public String title() {
        return this.title;
    }
}

