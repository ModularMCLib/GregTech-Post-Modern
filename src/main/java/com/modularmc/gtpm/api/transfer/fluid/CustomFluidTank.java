package com.modularmc.gtpm.api.transfer.fluid;

import com.modularmc.gtpm.api.item.datacomponents.LargeFluidContent;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.modularmc.gtpm.api.transfer.ResourceStorage;
import com.mojang.serialization.Codec;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;

import java.util.function.Predicate;

@NullMarked
public class CustomFluidTank extends ResourceStorage<FluidResource> {

    static {
        FieldCodecs.registerContextual(CustomFluidTank.class, context -> context.currentValue().codec(),
                context -> LargeFluidContent.STREAM_CODEC.map(context.currentValue()::replaceContents, CustomFluidTank::contents),
                handler -> handler.isEmpty() ? Boolean.TRUE : null);
    }

    protected final long capacity;
    @Setter
    private Predicate<FluidStack> filter;

    public CustomFluidTank(long capacity) {
        this(capacity, e -> true);
    }

    public CustomFluidTank(long capacity, Predicate<FluidStack> validator) {
        super(1, FluidResource.EMPTY);
        this.capacity = capacity;
        filter = validator;
    }

    public CustomFluidTank(FluidStack stack) {
        this(stack.getAmount());
        set(stack);
    }

    @Override
    protected long getCapacity(int index, FluidResource resource) {
        return capacity;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return resource.test(filter);
    }

    public void set(FluidStack stack) {
        set(0, FluidResource.of(stack), stack.getAmount());
    }

    public Codec<CustomFluidTank> codec() {
        return LargeFluidContent.CODEC.xmap(this::replaceContents, CustomFluidTank::contents);
    }

    private LargeFluidContent contents() {
        return new LargeFluidContent(getResource(0).toStack(FluidType.BUCKET_VOLUME), getAmountAsLong(0));
    }

    private CustomFluidTank replaceContents(LargeFluidContent contents) {
        set(0, FluidResource.of(contents.stored()), contents.amount());
        return this;
    }
}
