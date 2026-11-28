package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropTooltips")
@ZenDoc("Synced per-crop keyed tooltip lines shown in crop info overlays (WAILA/HWYLA/TOP), accessed via event.crop.tooltips.")
public final class CropTooltips {
    private final CropInstanceState state;

    public CropTooltips(CropInstanceState state) {
        this.state = state;
    }

    @ZenMethod
    @ZenDoc("Sets or replaces the tooltip line stored under key.")
    public void set(String key, String text) {
        state.setTooltip(key, text);
    }

    @ZenMethod
    @ZenDoc("Returns the tooltip text stored under key, or null if absent.")
    public String get(String key) {
        if (key == null) return null;
        return state.getTooltips().get(key.trim());
    }

    @ZenMethod
    @ZenDoc("Returns true if a tooltip line exists for key.")
    public boolean has(String key) {
        if (key == null) return false;
        return state.getTooltips().containsKey(key.trim());
    }

    @ZenMethod
    @ZenDoc("Removes the tooltip line for key and returns true if it existed.")
    public boolean remove(String key) {
        return state.removeTooltip(key);
    }

    @ZenMethod
    @ZenDoc("Removes all custom tooltip lines on this crop.")
    public void clear() {
        state.clearTooltips();
    }

    @ZenGetter("empty")
    public boolean isEmpty() {
        return state.getTooltips().isEmpty();
    }
}
