package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropTooltips")
public final class CropTooltips {
    private final CropInstanceState state;

    public CropTooltips(CropInstanceState state) {
        this.state = state;
    }

    @ZenMethod
    public void set(String key, String text) {
        state.setTooltip(key, text);
    }

    @ZenMethod
    public String get(String key) {
        if (key == null) return null;
        return state.getTooltips().get(key.trim());
    }

    @ZenMethod
    public boolean has(String key) {
        if (key == null) return false;
        return state.getTooltips().containsKey(key.trim());
    }

    @ZenMethod
    public boolean remove(String key) {
        return state.removeTooltip(key);
    }

    @ZenMethod
    public void clear() {
        state.clearTooltips();
    }

    @ZenGetter("empty")
    public boolean isEmpty() {
        return state.getTooltips().isEmpty();
    }
}
