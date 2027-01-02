package com.modularmc.gtpm.data.pack;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.IoSupplier;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Indexes dynamic resources by namespace. A reload replaces the index so an in-flight directory listing
 * can finish against the previous generation without following entries into the new one.
 *
 * @author embeddedt
 */
public class GTDynamicPackContents {

    private volatile Map<String, Map<Identifier, IoSupplier<InputStream>>> resources = new ConcurrentHashMap<>();

    public void addToData(Identifier location, byte[] bytes) {
        addToData(location, () -> new ByteArrayInputStream(bytes));
    }

    public void addToData(Identifier location, IoSupplier<InputStream> supplier) {
        resources.computeIfAbsent(location.getNamespace(), ignored -> new ConcurrentHashMap<>()).put(location, supplier);
    }

    public void clearData() {
        resources = new ConcurrentHashMap<>();
    }

    public @Nullable IoSupplier<InputStream> getResource(Identifier location) {
        return resources.getOrDefault(location.getNamespace(), Map.of()).get(location);
    }

    public void listResources(String namespace, String path, PackResources.ResourceOutput output) {
        String prefix = path.isEmpty() || path.endsWith("/") ? path : path + "/";
        resources.getOrDefault(namespace, Map.of()).forEach((id, supplier) -> {
            if (id.getPath().startsWith(prefix)) output.accept(id, supplier);
        });
    }
}
