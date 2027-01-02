package com.modularmc.gtpm.api.multiblock.autobuild;

import com.modularmc.gtpm.GTPM;

import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.ZhCN;

import java.util.function.IntPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import org.jspecify.annotations.Nullable;

/**
 * Supplies automatic-build materials from the player's ordered inventory and supported nested item handlers.
 */
public record PlayerInventoryMaterialSource(ResourceHandler<ItemResource> root, IntPredicate excludedSlot)
        implements MaterialSource {

    @EnUS("Materials in the player inventory changed before extraction.")
    @ZhCN("提取前玩家物品栏中的材料已变化。")
    private static final String MATERIAL_CHANGED_KEY = "gtpm.multiblock.autobuild.material_changed";

    public static MaterialRequest.Result request(ServerPlayer player, MaterialRequest request) {
        var excluded = request.getExcludedContainer();
        return request.fulfill(() -> new PlayerInventoryMaterialSource(PlayerInventoryWrapper.of(player),
                slot -> !excluded.isEmpty() && player.getInventory().getItem(slot) == excluded));
    }

    @Override
    public Session openSession() {
        return new PlayerInventorySession();
    }

    private final class PlayerInventorySession implements Session {

        private final ObjectList<SlotRef> slots = new ObjectArrayList<>();
        private final Object2ObjectMap<MaterialKey, ObjectList<SlotRef>> slotsByMaterial = new Object2ObjectOpenHashMap<>();
        private final Object2IntMap<MaterialKey> nextMaterialSlot = new Object2IntOpenHashMap<>();
        private final ObjectList<ResourceHandler<ItemResource>> insertionHandlers = new ObjectArrayList<>();
        private final ReferenceSet<ResourceHandler<ItemResource>> visitedHandlers = new ReferenceOpenHashSet<>();
        private final Reference2LongMap<SlotRef> reservations = new Reference2LongOpenHashMap<>();
        @Nullable
        private BuildProblem problem;

        private PlayerInventorySession() {
            collectSlots(root);
        }

        @Override
        public @Nullable BuildProblem problem() {
            return problem;
        }

        @Override
        public long available(MaterialKey key) {
            long available = 0;
            for (SlotRef slot : matchingSlots(key)) {
                long slotAvailable = slot.available(key, reservations.getLong(slot));
                try {
                    available = Math.addExact(available, slotAvailable);
                } catch (ArithmeticException exception) {
                    problem = new BuildProblem(null,
                            Component.translatable("gtpm.multiblock.autobuild.count_overflow"));
                    GTPM.LOGGER.error("Player automatic-build material availability overflow", exception);
                    return 0;
                }
            }
            return available;
        }

        @Override
        public @Nullable Reservation reserve(ObjectList<ItemStack> candidates) {
            for (ItemStack candidate : candidates) {
                if (candidate.isEmpty()) {
                    continue;
                }
                Reservation reservation = reserve(MaterialKey.of(candidate), 1);
                if (reservation != null) {
                    return reservation;
                }
            }
            return null;
        }

        @Override
        public @Nullable Reservation reserve(MaterialKey key, long amount) {
            long remaining = amount;
            ObjectList<SlotAllocation> allocations = new ObjectArrayList<>();
            ObjectList<SlotRef> matching = matchingSlots(key);
            for (int slotIndex = nextMaterialSlot.getInt(key); slotIndex < matching.size(); slotIndex++) {
                SlotRef slot = matching.get(slotIndex);
                long alreadyReserved = reservations.getLong(slot);
                long available = slot.available(key, alreadyReserved);
                if (available == 0) {
                    nextMaterialSlot.put(key, slotIndex + 1);
                    continue;
                }
                long allocated = Math.min(remaining, available);
                reservations.put(slot, Math.addExact(alreadyReserved, allocated));
                allocations.add(new SlotAllocation(slot, allocated));
                remaining -= allocated;
                if (allocated == available) nextMaterialSlot.put(key, slotIndex + 1);
                if (remaining == 0) {
                    break;
                }
            }
            long reserved = amount - remaining;
            return reserved == 0 ? null : new PlayerInventoryReservation(this, key, reserved, allocations);
        }

        private ObjectList<SlotRef> matchingSlots(MaterialKey key) {
            ObjectList<SlotRef> matching = slotsByMaterial.get(key);
            if (matching == null) {
                matching = new ObjectArrayList<>();
                for (SlotRef slot : slots) {
                    if (slot.handler().getResource(slot.slot()).equals(key.resource())) matching.add(slot);
                }
                slotsByMaterial.put(key, matching);
            }
            return matching;
        }

        @Override
        public ItemStack insert(ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return stack;
            long inserted = insert(ItemResource.of(stack), stack.getCount(), simulate);
            return stack.copyWithCount(stack.getCount() - (int) inserted);
        }

        private long insert(ItemResource resource, long amount, boolean simulate) {
            long remaining = amount;
            try (var transaction = Transaction.openRoot()) {
                for (var handler : insertionHandlers) {
                    for (int slot = 0; slot < handler.size() && remaining > 0; slot++) {
                        if (handler == root && excludedSlot.test(slot)) continue;
                        remaining -= GTTransferUtils.insert(handler, slot, resource, remaining, transaction);
                    }
                    if (remaining == 0) break;
                }
                if (!simulate) {
                    transaction.commit();
                    slotsByMaterial.clear();
                    nextMaterialSlot.clear();
                }
            }
            return amount - remaining;
        }

        private void release(ObjectList<SlotAllocation> allocations) {
            for (SlotAllocation allocation : allocations) {
                long reserved = reservations.getLong(allocation.slot());
                if (reserved < allocation.amount()) {
                    throw new IllegalStateException("Material reservation accounting is inconsistent");
                }
                long remaining = reserved - allocation.amount();
                if (remaining == 0) reservations.removeLong(allocation.slot());
                else reservations.put(allocation.slot(), remaining);
            }
        }

        private void collectSlots(ResourceHandler<ItemResource> handler) {
            if (!visitedHandlers.add(handler)) {
                return;
            }
            ObjectList<ResourceHandler<ItemResource>> children = new ObjectArrayList<>();
            for (int slot = 0; slot < handler.size(); slot++) {
                if (handler == root && excludedSlot.test(slot)) continue;
                var child = ItemAccess.forHandlerIndexStrict(handler, slot).getCapability(Capabilities.Item.ITEM);
                if (child != null) {
                    children.add(child);
                } else {
                    slots.add(new SlotRef(handler, slot));
                }
            }
            insertionHandlers.add(handler);
            for (ResourceHandler<ItemResource> child : children) {
                collectSlots(child);
            }
        }
    }

    private record SlotRef(ResourceHandler<ItemResource> handler, int slot) {

        private long available(MaterialKey key, long reserved) {
            long amount = handler.getAmountAsLong(slot) - reserved;
            if (amount <= 0) return 0;
            try (var transaction = Transaction.openRoot()) {
                return handler.extract(slot, key.resource(), 1, transaction) == 1 ? amount : 0;
            }
        }
    }

    private record SlotAllocation(SlotRef slot, long amount) {}

    private static final class PlayerInventoryReservation implements Reservation {

        private final PlayerInventorySession session;
        private final MaterialKey key;
        private final long reservedAmount;
        private final ObjectList<SlotAllocation> allocations;
        private boolean attempted;
        private long committed;
        private long restored;

        private PlayerInventoryReservation(PlayerInventorySession session, MaterialKey key, long reservedAmount,
                                           ObjectList<SlotAllocation> allocations) {
            this.session = session;
            this.key = key;
            this.reservedAmount = reservedAmount;
            this.allocations = new ObjectImmutableList<>(allocations);
        }

        @Override
        public ItemStack stack() {
            return key.prototype();
        }

        @Override
        public MaterialKey key() {
            return key;
        }

        @Override
        public long reservedAmount() {
            return reservedAmount;
        }

        @Override
        public boolean commit() {
            return commitExact().complete();
        }

        @Override
        public CommitResult commitExact() {
            if (attempted) {
                return commitResult();
            }
            attempted = true;
            try (var transaction = Transaction.openRoot()) {
                for (SlotAllocation allocation : allocations) {
                    var slot = allocation.slot();
                    if (GTTransferUtils.extract(slot.handler(), slot.slot(), key.resource(), allocation.amount(),
                            transaction) != allocation.amount()) {
                        return commitResult();
                    }
                }
                transaction.commit();
                committed = reservedAmount;
            } finally {
                session.release(allocations);
            }
            return commitResult();
        }

        @Override
        public RollbackResult rollback() {
            if (!attempted || restored == committed) {
                return new RollbackResult(committed, restored, null);
            }
            restored = Math.addExact(restored, session.insert(key.resource(), committed - restored, false));
            BuildProblem problem = restored == committed ? null : problem("gtpm.multiblock.autobuild.refund_failed");
            return new RollbackResult(committed, restored, problem);
        }

        @Override
        public ObjectList<ItemStack> rejectedStacks() {
            return ObjectList.of();
        }

        private CommitResult commitResult() {
            BuildProblem problem = committed == reservedAmount ? null : problem(MATERIAL_CHANGED_KEY);
            return new CommitResult(reservedAmount, committed, problem);
        }

        private static BuildProblem problem(String key) {
            return new BuildProblem(null, Component.translatable(key));
        }
    }
}
