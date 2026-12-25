package com.modularmc.gtpm.common.computation;

import com.modularmc.gtpm.api.computation.ComputationConsumer;
import com.modularmc.gtpm.api.machine.trait.ComputationPortTrait;
import com.modularmc.gtpm.common.machine.multiblock.electric.research.NetworkSwitchMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.OpticalComputationHatchMachine;
import com.modularmc.gtpm.common.pipelike.optical.OpticalPipeNet;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** World-thread topology. Only connection changes rebuild the groups, never a recipe probe. */
@NullMarked
public final class ComputationNetworkManager {

    private static final Reference2ObjectOpenHashMap<ServerLevel, ComputationNetworkManager> MANAGERS = new Reference2ObjectOpenHashMap<>();

    public static ComputationNetworkManager get(ServerLevel level) {
        return MANAGERS.computeIfAbsent(level, ComputationNetworkManager::new);
    }

    public static void tick(ServerLevel level) {
        var manager = MANAGERS.get(level);
        if (manager == null) return;
        if (manager.topologyDirty) manager.rebuildNetworks();
        for (int i = 0; i < manager.networks.size(); i++) manager.networks.get(i).solve();
    }

    public static void unload(ServerLevel level) {
        MANAGERS.remove(level);
    }

    private final ServerLevel level;
    private final ReferenceOpenHashSet<ComputationPortTrait> ports = new ReferenceOpenHashSet<>();
    private final ObjectArrayList<ComputationSolver> networks = new ObjectArrayList<>();
    private final Reference2ObjectOpenHashMap<ComputationPortTrait, ComputationSolver> byPort = new Reference2ObjectOpenHashMap<>();
    private final Reference2ObjectOpenHashMap<ComputationConsumer, ComputationSolver> byConsumer = new Reference2ObjectOpenHashMap<>();
    private boolean topologyDirty;

    private ComputationNetworkManager(ServerLevel level) {
        this.level = level;
    }

    public void registerPort(ComputationPortTrait port) {
        topologyDirty |= ports.add(port);
    }

    public void unregisterPort(ComputationPortTrait port) {
        topologyDirty |= ports.remove(port);
    }

    public void markTopologyDirty() {
        topologyDirty = true;
    }

    public boolean canStart(ComputationConsumer consumer, long amount, boolean simulate) {
        var network = byConsumer.get(consumer);
        return network != null && network.canStart(amount, simulate);
    }

    public long requestCWUt(ComputationPortTrait port, long amount, boolean simulate) {
        var network = byPort.get(port);
        return network == null ? 0 : network.requestCWUt(amount, simulate);
    }

    public long getMaxCWUt(ComputationPortTrait port) {
        var network = byPort.get(port);
        return network == null ? 0 : network.getTotalOfferedCWUt();
    }

    public long getUsedCWUt(ComputationPortTrait port) {
        var network = byPort.get(port);
        return network == null ? 0 : network.getAllocatedCWUt();
    }

    public long getAvailableCWUt(ComputationPortTrait port) {
        var network = byPort.get(port);
        return network == null ? 0 : network.getSpareCWUt();
    }

    private void rebuildNetworks() {
        topologyDirty = false;
        for (var consumer : byConsumer.keySet()) consumer.allocateMinimum(0);
        networks.clear();
        byPort.clear();
        byConsumer.clear();
        edges.clear();
        if (ports.isEmpty()) return;

        var ordered = new ObjectArrayList<>(ports);
        ordered.sort(null);
        var links = new Links();
        var positions = new Long2ObjectOpenHashMap<ComputationPortTrait>(ordered.size());
        var owners = new Reference2ObjectOpenHashMap<Object, ComputationPortTrait>();
        for (var port : ordered) {
            links.parent.put(port, port);
            positions.put(port.getPortPos().asLong(), port);
            // Multiple ports exposing one machine must not multiply its production or demand.
            port.getComputationProducer().ifPresent(p -> links.joinOwner(owners, p, port));
            port.getComputationConsumer().ifPresent(c -> links.joinOwner(owners, c, port));
            if (port.getMachine() instanceof OpticalComputationHatchMachine hatch && hatch.isFormed()) {
                for (var controller : hatch.getControllers()) {
                    if (controller instanceof NetworkSwitchMachine bridge && bridge.isBridgeActive()) {
                        links.joinOwner(owners, bridge, port);
                    }
                }
            }
        }
        for (var port : ordered) {
            var policy = port.getComputationPortPolicy();
            for (var side : GTUtil.DIRECTIONS) {
                if (!port.hasCapability(side)) continue;
                var pos = port.getPortPos().relative(side);
                if (policy.acceptsAdjacent()) {
                    var other = positions.get(pos.asLong());
                    if (other != null && other.getComputationPortPolicy().acceptsAdjacent() &&
                            other.hasCapability(side.getOpposite()))
                        links.join(port, other);
                }
                if (!policy.acceptsOptical()) continue;
                var path = OpticalPipeNet.route(level, pos, side.getOpposite());
                if (path == null || !(path.getComputationPort(level) instanceof ComputationPortTrait other) ||
                        !ports.contains(other) || !other.getComputationPortPolicy().acceptsOptical())
                    continue;
                if (canConnect(port, other)) links.join(port, other);
            }
        }
        var groups = new Reference2ObjectOpenHashMap<ComputationPortTrait, ObjectArrayList<ComputationPortTrait>>();
        for (var port : ordered) {
            groups.computeIfAbsent(links.root(port), ignored -> new ObjectArrayList<>()).add(port);
        }
        for (var group : groups.values()) {
            var solver = new ComputationSolver(group);
            networks.add(solver);
            for (var port : group) {
                byPort.put(port, solver);
                port.getComputationConsumer().ifPresent(consumer -> byConsumer.put(consumer, solver));
            }
        }
        edges = links.edges;
    }

    private static boolean canConnect(ComputationPortTrait a, ComputationPortTrait b) {
        if (a.getMachine() instanceof OpticalComputationHatchMachine first &&
                b.getMachine() instanceof OpticalComputationHatchMachine second &&
                first.isTransmitter() == second.isTransmitter())
            return false;
        return canBridge(a, b) && canBridge(b, a);
    }

    private static boolean canBridge(ComputationPortTrait port, ComputationPortTrait source) {
        if (!(port.getMachine() instanceof OpticalComputationHatchMachine hatch) || !hatch.isFormed()) return true;
        for (var controller : hatch.getControllers()) {
            if (controller instanceof NetworkSwitchMachine) {
                var producer = source.getComputationProducer().orElse(null);
                return producer == null || producer.canBridgeComputation();
            }
        }
        return true;
    }

    private static final class Links {

        private final Reference2ObjectOpenHashMap<ComputationPortTrait, ComputationPortTrait> parent = new Reference2ObjectOpenHashMap<>();
        private final ObjectLinkedOpenHashSet<DebugEdge> edges = new ObjectLinkedOpenHashSet<>();

        private ComputationPortTrait root(ComputationPortTrait port) {
            var next = parent.get(port);
            while (port != next) {
                parent.put(port, parent.get(next));
                port = next;
                next = parent.get(port);
            }
            return port;
        }

        private void joinOwner(Reference2ObjectOpenHashMap<Object, ComputationPortTrait> owners,
                               Object owner, ComputationPortTrait port) {
            var first = owners.putIfAbsent(owner, port);
            if (first != null) join(first, port);
        }

        private void join(ComputationPortTrait a, ComputationPortTrait b) {
            if (a == b) return;
            var first = root(a);
            var second = root(b);
            if (first != second) parent.put(second, first);
            edges.add(a.compareTo(b) < 0 ? new DebugEdge(a.getPortPos(), b.getPortPos()) :
                    new DebugEdge(b.getPortPos(), a.getPortPos()));
        }
    }

    private ObjectLinkedOpenHashSet<DebugEdge> edges = new ObjectLinkedOpenHashSet<>();

    public List<DebugTopology> getDebugTopologies() {
        var groups = new Reference2ObjectOpenHashMap<ComputationSolver, DebugTopology>();
        var positions = new Long2ObjectOpenHashMap<DebugTopology>();
        for (var entry : byPort.reference2ObjectEntrySet()) {
            var group = groups.computeIfAbsent(entry.getValue(),
                    ignored -> new DebugTopology(new ObjectArrayList<>(), new ObjectArrayList<>()));
            var pos = entry.getKey().getPortPos();
            group.nodes.add(pos);
            positions.put(pos.asLong(), group);
        }
        for (var edge : edges) positions.get(edge.first.asLong()).edges.add(edge);
        return new ObjectArrayList<>(groups.values());
    }

    public record DebugTopology(List<BlockPos> nodes, List<DebugEdge> edges) {}

    public record DebugEdge(BlockPos first, BlockPos second) {}
}
