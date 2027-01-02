package com.modularmc.gtpm.core.mixins.client;

import com.modularmc.gtpm.api.machine.MetaMachine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryLookingAt;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(DebugEntryLookingAt.DebugEntryLookingAtState.class)
public abstract class DebugEntryLookingAtMixin {

    @Inject(method = "extractInfo", at = @At("RETURN"))
    private void gtpm$appendMachineInfo(List<String> lines, Level level, BlockPos pos, CallbackInfo ci) {
        if ((Object) this instanceof DebugEntryLookingAt.BlockStateInfo &&
                Minecraft.getInstance().debugEntries.isOverlayVisible() &&
                level.getBlockEntity(pos) instanceof MetaMachine machine) {
            lines.add("");
            machine.addDebugOverlayText(lines::add);
        }
    }
}
