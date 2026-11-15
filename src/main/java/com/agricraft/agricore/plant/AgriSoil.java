/*
 */
package com.agricraft.agricore.plant;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.json.AgriSerializable;
import com.agricraft.agricore.util.TypeHelper;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 *
 * @author RlonRyan
 */
public class AgriSoil implements AgriSerializable {

    private String path;
    
    private boolean enabled;

    private String id;
    private String name;
    private List<AgriStack> varients;

    public AgriSoil() {
        this.enabled = true;
        this.id = "dirt_soil";
        this.name = "Dirt";
        this.varients = TypeHelper.asList(new AgriStack());
    }

    public AgriSoil(String id, String name, List<AgriStack> varients) {
        this.enabled = true;
        this.id = id;
        this.name = name;
        this.varients = varients;
    }

    public AgriSoil(String id, String name, List<AgriStack> varients, String path, boolean enabled) {
        this.enabled = enabled;
        this.id = id;
        this.name = name;
        this.varients = varients;
        this.path = path;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return AgriCore.getTranslator().translateKeyOrDefault("agricraft.soil." + id.replace(':', '.') + ".name", name);
    }

    public <T> List<T> getVarients(Class<T> token) {
        return this.varients.stream()
                .map(t -> t.toStack(token))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    public List<AgriStack> getVarientStacks() {
        return new java.util.ArrayList<>(this.varients);
    }

    public String getDefaultName() {
        return this.name;
    }

    public boolean validate() {
        this.varients.removeIf(block -> {
            if (!block.validate()) {
                AgriCore.getCoreLogger().info("Invalid Soil Varient: {0}\nRemoving!", block);
                return true;
            } else {
                return false;
            }
        });
        return !this.varients.isEmpty();
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append("\nSoil:\n");
        sb.append("\t- Id: ").append(id).append("\n");
        sb.append("\t- Name: ").append(name).append("\n");
        this.varients.forEach((e) -> {
            sb.append("\t- Block: ").append(e).append("\n");
        });
        return sb.toString();
    }

    @Override
    public boolean isEnabled() {
        return this.enabled;
    }

    @Override
    public String getPath() {
        return this.path;
    }

    @Override
    public void setPath(String path) {
        this.path = path;
    }

}
