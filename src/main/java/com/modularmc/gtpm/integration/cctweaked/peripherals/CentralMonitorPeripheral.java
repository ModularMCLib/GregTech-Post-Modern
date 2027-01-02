package com.modularmc.gtpm.integration.cctweaked.peripherals;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.item.ComponentItem;
import com.modularmc.gtpm.api.item.component.IItemComponent;
import com.modularmc.gtpm.api.item.component.IMonitorModuleItem;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.datacomponents.TextLineList;
import com.modularmc.gtpm.common.item.modules.ImageModuleBehaviour;
import com.modularmc.gtpm.common.item.modules.TextModuleBehaviour;
import com.modularmc.gtpm.common.machine.multiblock.electric.CentralMonitorMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemUtil;

import dan200.computercraft.api.lua.*;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public class CentralMonitorPeripheral implements GenericPeripheral {

    @Override
    public String id() {
        return "gtpm:central_monitor";
    }

    @LuaFunction(mainThread = true)
    public static MethodResult getGroups(CentralMonitorMachine centralMonitor) {
        return MethodResult.of(centralMonitor.getMonitorGroups().stream()
                .map(group -> new LuaMonitorGroup(centralMonitor, group))
                .toList());
    }

    public static class LuaMonitorGroup {

        private final CentralMonitorMachine centralMonitor;
        private final MonitorGroup group;

        public LuaMonitorGroup(CentralMonitorMachine centralMonitor, MonitorGroup group) {
            this.centralMonitor = centralMonitor;
            this.group = group;
        }

        @LuaFunction
        public String getName() {
            return group.getName();
        }

        @LuaFunction(mainThread = true)
        public LuaMonitorModule getModule() {
            return new LuaMonitorModule(centralMonitor, group, ItemUtil.getStack(group.getItemStackHandler(), 0));
        }

        // TODO item transfer (setModule, etc.)
    }

    public static class LuaMonitorModule {

        private final CentralMonitorMachine centralMonitor;
        private final ItemStack stack;
        private final UUID groupIdentity;
        private final UUID moduleSlotIncarnation;
        private long expectedTextConfigurationRevision;

        public LuaMonitorModule(CentralMonitorMachine centralMonitor, MonitorGroup group, ItemStack stack) {
            this.centralMonitor = centralMonitor;
            this.stack = stack;
            this.groupIdentity = group.getIdentity();
            this.moduleSlotIncarnation = group.getModuleSlotIncarnation();
            this.expectedTextConfigurationRevision = group.getTextConfigurationRevision();
        }

        private @Nullable IMonitorModuleItem getModuleItem() {
            if (stack.getItem() instanceof ComponentItem componentItem) {
                for (IItemComponent component : componentItem.getComponents()) {
                    if (component instanceof IMonitorModuleItem moduleItem) {
                        return moduleItem;
                    }
                }
            }
            return null;
        }

        @LuaFunction
        public String getType() {
            if (stack.isEmpty()) return "none";
            IMonitorModuleItem moduleItem = getModuleItem();
            if (moduleItem != null) return moduleItem.getType();
            return "invalid";
        }

        @LuaFunction(mainThread = true)
        public MethodResult getCurrentText() {
            var current = centralMonitor.resolveCentralMonitorTextModuleForOpening(groupIdentity, moduleSlotIncarnation);
            if (current != null && getModuleItem() instanceof TextModuleBehaviour textModule) {
                return MethodResult.of(textModule.getText(current).toString());
            } else return MethodResult.of();
        }

        @LuaFunction(mainThread = true)
        public void setPlaceholderText(String text) throws LuaException {
            if (getModuleItem() instanceof TextModuleBehaviour textModule) {
                applyTextConfiguration(textModule.createPlaceholderConfiguration(stack, text));
            }
        }

        private void applyTextConfiguration(TextLineList configuration) throws LuaException {
            if (configuration.equals(stack.get(GTDataComponents.FORMAT_STRING_LIST))) return;
            if (!centralMonitor.setCentralMonitorTextModuleConfiguration(groupIdentity, moduleSlotIncarnation,
                    expectedTextConfigurationRevision, TextModuleBehaviour.captureExpectedModule(stack), configuration)) {
                throw new LuaException("Central Monitor text module changed before the configuration was applied");
            }
            stack.set(GTDataComponents.FORMAT_STRING_LIST, configuration);
            expectedTextConfigurationRevision++;
        }

        @LuaFunction(mainThread = true)
        public MethodResult getScale() {
            var current = centralMonitor.resolveCentralMonitorTextModuleForOpening(groupIdentity, moduleSlotIncarnation);
            if (current != null && getModuleItem() instanceof TextModuleBehaviour textModule) {
                return MethodResult.of(textModule.getScale(current));
            } else return MethodResult.of();
        }

        @LuaFunction(mainThread = true)
        public void setScale(float scale) throws LuaException {
            if (getModuleItem() instanceof TextModuleBehaviour) {
                if (!Float.isFinite(scale)) throw new LuaException("Text scale must be finite");
                applyTextConfiguration(stack.getOrDefault(GTDataComponents.FORMAT_STRING_LIST, TextLineList.EMPTY)
                        .withScale(scale));
            }
        }

        @LuaFunction(mainThread = true)
        public MethodResult getImageUrl() {
            var current = centralMonitor.resolveCentralMonitorImageModuleForOpening(groupIdentity, moduleSlotIncarnation);
            if (current != null && getModuleItem() instanceof ImageModuleBehaviour imageModule) {
                return MethodResult.of(imageModule.getUrl(current));
            } else return MethodResult.of();
        }

        @LuaFunction(mainThread = true)
        public void setImageUrl(String url) throws LuaException {
            if (getModuleItem() instanceof ImageModuleBehaviour imageModule) {
                String expectedUrl = imageModule.getUrl(stack);
                if (url.equals(expectedUrl)) return;
                if (!centralMonitor.setCentralMonitorImageModuleUrl(groupIdentity, moduleSlotIncarnation,
                        ImageModuleBehaviour.captureExpectedModule(stack), expectedUrl, url)) {
                    throw new LuaException("Central Monitor image module changed before the URL was applied");
                }
                imageModule.setUrl(stack, url);
            }
        }
    }
}
