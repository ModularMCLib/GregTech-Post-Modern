package com.modularmc.gtpm.integration.emi.gui;

import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;

import com.modularmc.mmclutils.utils.MathUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;
import com.lowdragmc.lowdraglib2.integration.xei.emi.EMIUIEvents;
import com.lowdragmc.lowdraglib2.integration.xei.emi.LDLibEMIPlugin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;

import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.ListEmiIngredient;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Client-side ingredient event bindings. Load only after confirming EMI is available. */
@ApiStatus.Internal
@NullMarked
public final class EmiIngredient {

    private EmiIngredient() {}

    /** A favorite wraps its stack. Never choose an arbitrary alternative from a tag or recipe. */
    public static void ghostItem(GTItemSlotElement element) {
        bindGhost(element, EmiStack::getItemStack, element::canAcceptGhostItem, element::setItem);
    }

    /** Accept both fluid entries and filled containers without consuming the container. */
    public static void ghostFluid(GTFluidSlotElement element) {
        bindGhost(element, stack -> {
            if (stack.getKey() instanceof Fluid fluid) {
                int amount = stack.getAmount() > 0 ? MathUtils.saturatedCast(stack.getAmount()) :
                        FluidType.BUCKET_VOLUME;
                return new FluidStack(BuiltInRegistries.FLUID.wrapAsHolder(fluid), amount, stack.getComponentChanges());
            }
            return FluidUtil.getFluidContained(stack.getItemStack()).orElse(FluidStack.EMPTY);
        }, element::canAcceptGhostFluid, element::setFluid);
    }

    private static <T> void bindGhost(UIElement element, Function<EmiStack, T> read, Predicate<T> accepts,
                                      Consumer<T> place) {
        Predicate<List<EmiStack>> valid = stacks -> stacks.size() == 1 && accepts.test(read.apply(stacks.getFirst()));
        LDLibEMIPlugin.renderDragHandler(element, dragged -> valid.test(dragged.getEmiStacks()));
        // EMI receives the release before the container screen. LDLib2 checks the cached hovered element.
        element.addEventListener(EMIUIEvents.DROP_STACK_HANDLER, event -> {
            var ui = element.getModularUI();
            if (ui != null && element.isMouseOver(event.x, event.y)) {
                ui.refreshHoveredElementAtScreen(event.x, event.y);
            }
        }, true);
        LDLibEMIPlugin.dropStackHandler(element, dragged -> valid.test(dragged.getEmiStacks()),
                dragged -> place.accept(read.apply(dragged.getEmiStacks().getFirst())));
    }

    /** Supplies the current fluid alternatives when EMI collects recipe ingredients. */
    public static void recipeFluidIngredient(GTFluidSlotElement element, IngredientIO io,
                                             Supplier<Stream<FluidStack>> fluids) {
        LDLibEMIPlugin.recipeIngredient(element, io, () -> fluids.get()
                .map(fluid -> EmiStack.of(fluid.getFluid(), fluid.getComponentsPatch(), fluid.getAmount()))
                .collect(ObjectArrayList::new, ObjectArrayList::add, ObjectArrayList::addAll));
    }

    /** Binds current alternatives, amount and chance suppliers to a fluid recipe slot. */
    public static void recipeFluidSlot(GTFluidSlotElement element, Supplier<Float> chance, IntSupplier amount,
                                       Supplier<Stream<FluidStack>> fluids) {
        LDLibEMIPlugin.recipeSlot(element, () -> new ListEmiIngredient(
                fluids.get()
                        .map(fluid -> EmiStack.of(fluid.getFluid(), fluid.getComponentsPatch(), fluid.getAmount()))
                        .map(stack -> stack.setChance(chance.get()))
                        .collect(ObjectArrayList::new, ObjectArrayList::add, ObjectArrayList::addAll),
                amount.getAsInt()).setChance(chance.get()));
    }

    /** Binds a read-only item viewport to its current hovered item. */
    public static void recipeItemSlot(UIElement element, Supplier<ItemStack> hovered) {
        LDLibEMIPlugin.recipeSlot(element, () -> EmiStack.of(hovered.get()));
    }
}
