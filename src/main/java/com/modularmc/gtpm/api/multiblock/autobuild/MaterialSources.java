package com.modularmc.gtpm.api.multiblock.autobuild;

import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;

import com.modularmc.registrate.builders.base.NoConfigBuilder;

/** Registration of inventory and optional storage providers for automatic multiblock construction. */
public final class MaterialSources {

    private MaterialSources() {}

    /** A registered provider; lower priorities supply materials first and receive returned materials last. */
    public record Registration(int priority, MaterialRequestProvider provider) {}

    public record Builder(GTRegistrate registrate, String name, int priority) {

        public Builder priority(int priority) {
            return new Builder(registrate, name, priority);
        }

        public NoConfigBuilder<Registration, Registration, GTRegistrate> provider(MaterialRequestProvider provider) {
            return registrate.generic(name, GTRegistries.MATERIAL_SOURCE_REGISTRY,
                    () -> new Registration(priority, provider));
        }
    }
}
