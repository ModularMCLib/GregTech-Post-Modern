package com.modularmc.gtpm.api.transfer.fluid;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.managed.ManagedStorage;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import com.mojang.serialization.Codec;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

public class CustomFluidTank extends FluidTank implements IFluidHandlerModifiable, ManagedStorage {

    static {
        FieldCodecs.registerContextual(CustomFluidTank.class, context -> context.currentValue().codec(),
                context -> FluidStack.OPTIONAL_STREAM_CODEC.map(stack -> context.currentValue().replaceContents(stack),
                        CustomFluidTank::getFluid),
                handler -> handler.isEmpty() ? Boolean.TRUE : null);
    }

    @Getter
    @Setter
    protected @NotNull Runnable onContentsChanged = () -> {};
    @Setter
    private Runnable changeListener = () -> {};

    public CustomFluidTank(int capacity) {
        this(capacity, e -> true);
    }

    public CustomFluidTank(int capacity, Predicate<FluidStack> validator) {
        super(capacity, validator);
    }

    public CustomFluidTank(FluidStack stack) {
        super(stack.getAmount());
        setFluid(stack);
    }

    @Override
    protected void onContentsChanged() {
        changeListener.run();
        onContentsChanged.run();
    }

    @Override
    public void setFluidInTank(int tank, FluidStack stack) {
        setFluid(stack);
    }

    @Override
    public void setFluid(FluidStack stack) {
        super.setFluid(stack);
        this.onContentsChanged();
    }

    public Codec<CustomFluidTank> codec() {
        return FluidStack.OPTIONAL_CODEC.xmap(this::replaceContents, tank -> tank.getFluid().copy());
    }

    private CustomFluidTank replaceContents(FluidStack stack) {
        setFluid(stack);
        return this;
    }
}
