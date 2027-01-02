package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;
import com.modularmc.gtpm.api.gui.texture.GuiTextureMetadata;
import com.modularmc.gtpm.api.machine.trait.NotifiableFluidTank;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.content.SerializerFluidIngredient;
import com.modularmc.gtpm.api.recipe.delivery.OutputRoute;
import com.modularmc.gtpm.api.recipe.handler.InputRoute;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.SizedIngredientExtensions;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.AbstractMapIngredient;
import com.modularmc.gtpm.api.recipe.lookup.ingredient.fluid.*;
import com.modularmc.gtpm.api.recipe.ui.GTRecipeTypeUI;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.client.TooltipsHandler;
import com.modularmc.gtpm.common.valueprovider.*;
import com.modularmc.gtpm.integration.xei.GTRecipeXEIHelper;
import com.modularmc.gtpm.integration.xei.GTXEIHelper;
import com.modularmc.gtpm.integration.xei.entry.fluid.FluidEntryList;
import com.modularmc.gtpm.integration.xei.entry.fluid.FluidStackList;
import com.modularmc.gtpm.integration.xei.entry.fluid.FluidTagList;
import com.modularmc.gtpm.integration.xei.handlers.fluid.CycleFluidEntryHandler;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.*;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import it.unimi.dsi.fastutil.objects.*;
import lombok.experimental.ExtensionMethod;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnknownNullability;
import org.jetbrains.annotations.Unmodifiable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.*;
import java.util.stream.Collectors;

@TransKey("gtpm.gui.content.fluid_range")
@EnUS("%s-%smB")
@ZhCN("%s-%smB")
@ExtensionMethod(SizedIngredientExtensions.class)
public class FluidRecipeCapability extends RecipeCapability<SizedFluidIngredient> {

    @TransKey("recipe.capability.fluid.name")
    @EnUS("Fluid")
    @ZhCN("流体")
    public final static FluidRecipeCapability CAP = new FluidRecipeCapability();

    protected FluidRecipeCapability() {
        super("fluid", 0xFF3C70EE, true, 1, SerializerFluidIngredient.INSTANCE);
    }

    @Override
    public SizedFluidIngredient copyWithModifier(SizedFluidIngredient content, ContentModifier modifier) {
        if (content.ingredient().fluids().isEmpty()) return content;
        if (content.ingredient() instanceof IntProviderFluidIngredient provider) {
            IntProviderFluidIngredient copy = IntProviderFluidIngredient.of(provider.getInner(),
                    ModifiedIntProvider.of(provider.getCountProvider(), modifier));
            return new SizedFluidIngredient(copy, 1);
        }
        return content.copyWithAmount(modifier.apply(content.amount()));
    }

    public IntProviderFluidIngredient copyWithModifier(IntProviderFluidIngredient content, ContentModifier modifier) {
        if (content.fluids().isEmpty()) return content.copy();
        return IntProviderFluidIngredient.of(content.getInner(),
                ModifiedIntProvider.of(content.getCountProvider(), modifier));
    }

    @Override
    public List<Object> compressIngredients(@Unmodifiable Collection<Object> ingredients) {
        List<Object> list = new ObjectArrayList<>(ingredients.size());
        for (Object item : ingredients) {
            if (item instanceof SizedFluidIngredient fluid) {
                boolean isEqual = false;
                for (Object obj : list) {
                    if (obj instanceof SizedFluidIngredient SizedFluidIngredient) {
                        if (fluid.equals(SizedFluidIngredient)) {
                            isEqual = true;
                            break;
                        }
                    } else if (obj instanceof FluidStack fluidStack) {
                        if (fluid.ingredient().test(fluidStack)) {
                            isEqual = true;
                            break;
                        }
                    }
                }
                if (isEqual) continue;
                list.add(fluid);
            } else if (item instanceof FluidStack fluidStack) {
                boolean isEqual = false;
                for (Object obj : list) {
                    if (obj instanceof SizedFluidIngredient fluidIngredient) {
                        if (fluidIngredient.ingredient().test(fluidStack)) {
                            isEqual = true;
                            break;
                        }
                    } else if (obj instanceof FluidStack stack) {
                        if (FluidStack.isSameFluidSameComponents(fluidStack, stack)) {
                            isEqual = true;
                            break;
                        }
                    }
                }
                if (isEqual) continue;
                list.add(fluidStack);
            }
        }
        return list;
    }

    @Override
    public @Nullable List<AbstractMapIngredient> getDefaultMapIngredient(Object object) {
        if (object instanceof FluidIngredient fluidIngredient) {
            return CustomFluidMapIngredient.from(fluidIngredient);
        } else if (object instanceof SizedFluidIngredient ingredient) {
            return getDefaultMapIngredient(ingredient.ingredient());
        } else {
            return Collections.emptyList();
        }
    }

    @Override
    public boolean isRecipeSearchFilter() {
        return true;
    }

    @Override
    public long limitMaxParallelByOutput(IRecipeCapabilityHolder holder, GTRecipe recipe, long multiplier,
                                         boolean tick) {
        return OutputRoute.limit(holder, recipe, this, multiplier, tick);
    }

    @Override
    public long getMaxParallelByInput(IRecipeCapabilityHolder holder, GTRecipe recipe, long limit, boolean tick) {
        return InputRoute.limit(holder, recipe, this, limit, tick);
    }

    @Override
    public @NotNull List<Object> createXEIContainerContents(List<Content> contents, GTRecipeDefinition recipe, IO io) {
        List<Object> entryLists = contents.stream()
                .map(Content::getContent)
                .map(this::of)
                .map(FluidRecipeCapability::mapFluid)
                .collect(Collectors.toList());

        while (entryLists.size() < getXEIContainerSlotCount(recipe, io)) entryLists.add(null);
        return entryLists;
    }

    public Object createXEIContainer(List<?> contents) {
        // cast is safe if you don't pass the wrong thing.
        // noinspection unchecked
        return new CycleFluidEntryHandler((List<FluidEntryList>) contents);
    }

    @NotNull
    @Override
    public GTFluidSlotElement createElement() {
        return new GTFluidSlotElement().setShowAmount(true);
    }

    @NotNull
    @Override
    public Class<? extends UIElement> getElementClass() {
        return GTFluidSlotElement.class;
    }

    @Override
    public Element createXmlElement(Document document) {
        Element element = document.createElement(GTPM.MOD_ID + "-fluid-slot");
        element.setAttribute("draw-hover-overlay", "true");
        element.setAttribute("draw-hover-tips", "true");
        element.setAttribute("show-amount", "true");
        element.setAttribute("legacy-allow-click-filled", "true");
        element.setAttribute("legacy-allow-click-drained", "true");
        element.setAttribute("fill-direction", "DOWN_TO_UP");
        element.setAttribute("legacy-background", GuiTextureMetadata.styleTexture(Sprite.FLUID_SLOT));
        return element;
    }

    @Override
    public void applyElementInfo(@NotNull UIElement element,
                                 int index,
                                 boolean isXEI,
                                 IO io,
                                 GTRecipeTypeUI.@UnknownNullability("null when storage == null") RecipeHolder recipeHolder,
                                 @NotNull GTRecipeType recipeType,
                                 @UnknownNullability("null when content == null") GTRecipeDefinition recipe,
                                 @Nullable Content content,
                                 @Nullable Object storage, int recipeTier, int chanceTier) {
        if (element instanceof GTFluidSlotElement tank) {
            ResourceHandler<FluidResource> fluidHandler = switch (storage) {
                case CycleFluidEntryHandler cycle -> cycle;
                case NotifiableFluidTank inventory -> inventory;
                case null, default -> null;
            };
            if (fluidHandler != null) {
                tank.setFluidTank(fluidHandler, index);
            }
            tank.setIngredientIO(io == IO.IN ? GTXEIHelper.input() : GTXEIHelper.output());
            tank.setAllowClickFilled(!isXEI);
            tank.setAllowClickDrained(!isXEI && io.support(IO.IN));
            if (isXEI) {
                tank.setShowAmount(false);
            }
            if (content != null) {
                SizedFluidIngredient ingredient = FluidRecipeCapability.CAP.of(content.content);
                boolean tick = isTickSlot(index, io, recipe);
                int boosted = recipeType.getChanceFunction().getBoostedChance(content, recipeTier, chanceTier);
                double selection = GTRecipeXEIHelper.selectionChance(recipe, content, io, tick);
                float chance = (float) (selection * boosted / content.maxChance);
                tank.setXEIChance(chance);
                if (recipeHolder == null) tank.setContentOverlay(content.createOverlay(tick, chance));
                tank.setXEIAmount(getXEIAmount(ingredient));
                tank.setXEIPossibleFluids(() -> mapFluid(ingredient).getStacks().stream());
                if (io == IO.IN && content.chance == 0) {
                    tank.setIngredientIO(GTXEIHelper.catalyst());
                }
                tank.setOnAddedTooltips((w, tooltips) -> {
                    if (!isXEI) {
                        RecipeHelper.fluidStacks(ingredient).findFirst().ifPresent(stack ->
                                TooltipsHandler.appendFluidTooltips(stack, tooltips::add,
                                        TooltipFlag.NORMAL, Item.TooltipContext.of(GTRegistries.builtinRegistry())));
                    }
                    if (ingredient.ingredient() instanceof IntProviderFluidIngredient provider) {
                        IntProvider countProvider = provider.getCountProvider();
                        tooltips.add(Component.translatable("gtpm.gui.content.fluid_range",
                                countProvider.minInclusive(), countProvider.maxInclusive())
                                .withStyle(ChatFormatting.GOLD));
                    }
                    GTRecipeXEIHelper.setConsumedChance(content, recipe.getChanceLogicForCapability(this, io, tick),
                            tooltips, boosted, selection);
                    if (tick) {
                        tooltips.add(Component.translatable("gtpm.gui.content.per_tick"));
                    }
                });
                if (isXEI) {
                    tank.xeiRecipeIngredient();
                    tank.xeiRecipeSlot();
                }
            }
        }
    }

    private int getXEIAmount(SizedFluidIngredient ingredient) {
        return ingredient.ingredient() instanceof IntProviderFluidIngredient ? 1 : Math.max(ingredient.amount(), 1);
    }

    /**
     * Projects a resolved ingredient using the same tag, component and ranged-count rules as XEI slots.
     * Internal recipe-viewer use; returned entries must not mutate the recipe ingredient.
     */
    @ApiStatus.Internal
    public static FluidEntryList mapFluid(final SizedFluidIngredient ingredient) {
        int amount;
        if (ingredient.ingredient() instanceof IntProviderFluidIngredient) {
            amount = 1;
        } else {
            amount = ingredient.amount();
        }

        if (ingredient.ingredient() instanceof IntersectionFluidIngredient intersection) {
            return mapIntersection(intersection, amount);
        } else if (ingredient.ingredient() instanceof SimpleFluidIngredient simple) {
            var key = simple.fluidSet().unwrapKey();
            if (key.isPresent()) return FluidTagList.of(key.get(), amount, DataComponentPatch.EMPTY);
        } else if (ingredient.ingredient() instanceof DataComponentFluidIngredient component) {
            var key = component.fluidSet().unwrapKey();
            if (key.isPresent()) return FluidTagList.of(key.get(), amount, component.components().asPatch());
        }
        return FluidStackList.of(RecipeHelper.fluidStacks(ingredient.ingredient())
                .map(stack -> stack.copyWithAmount(amount)).toList());
    }

    // Map intersection ingredients to the items inside, as recipe viewers don't support them.
    private static FluidEntryList mapIntersection(final IntersectionFluidIngredient intersection, int amount) {
        List<FluidIngredient> children = intersection.children();
        if (children.isEmpty()) return new FluidStackList();

        var childList = mapFluid(new SizedFluidIngredient(children.getFirst(), amount));
        FluidStackList stackList = new FluidStackList();
        for (var stack : childList.getStacks()) {
            if (children.stream().skip(1).allMatch(child -> child.test(stack))) {
                if (amount > 0) stackList.add(stack.copyWithAmount(amount));
                else stackList.add(stack.copy());
            }
        }
        return stackList;
    }

    // Fluids should be respected for distinct checks
    @Override
    public boolean shouldBypassDistinct() {
        return false;
    }
}
