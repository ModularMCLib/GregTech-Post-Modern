package com.modularmc.gtpm.common.machine.multiblock.electric.monitor;

import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.NullMarked;

/**
 * Presents one resolved Central Monitor group as its nine-slot inventory.
 *
 * <p>
 * Offsets {@code 0..7} address the placeholder slots and offset {@code 8} addresses the module slot. Each instance
 * belongs to one resolved group snapshot; dynamic menu resolvers must create a fresh instance whenever they resolve a
 * group UUID so client field synchronization cannot leave a route attached to replaced handlers.
 * </p>
 */
@NullMarked
public final class CentralMonitorGroupItemHandler extends CombinedResourceHandler<ItemResource> {

    public static final int PLACEHOLDER_SLOT_COUNT = 8;
    public static final int MODULE_SLOT_OFFSET = PLACEHOLDER_SLOT_COUNT;
    public static final int SLOT_COUNT = MODULE_SLOT_OFFSET + 1;

    public CentralMonitorGroupItemHandler(MonitorGroup group) {
        super(group.getPlaceholderSlotsHandler(), group.getItemStackHandler());
    }
}
