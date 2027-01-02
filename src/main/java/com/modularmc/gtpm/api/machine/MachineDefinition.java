package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.data.RotationState;
import com.modularmc.gtpm.api.gui.editor.EditableMachineUI;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifier;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;

import com.modularmc.mmclutils.api.collection.map.enums.Enum2ObjectMap;

import com.lowdragmc.lowdraglib2.utils.ShapeUtils;

import net.minecraft.core.Direction;
import net.minecraft.core.IdMapper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.*;

/**
 * Representing basic information of a machine.
 */
public class MachineDefinition implements Supplier<MetaMachineBlock> {

    public static final IdMapper<MachineRenderState> RENDER_STATE_REGISTRY = new IdMapper<>(512);

    private final Identifier id;
    // This is only stored here for KJS use.
    @Getter
    @Setter
    @Nullable
    private String langValue;
    @Setter
    private Supplier<? extends Block> blockSupplier;
    @Setter
    private Supplier<? extends MetaMachineItem> itemSupplier;
    @Setter
    private Supplier<BlockEntityType<? extends MetaMachine>> blockEntityTypeSupplier;
    @Getter
    @Setter
    private @NotNull GTRecipeType @NotNull [] recipeTypes;
    @Setter
    private int tier = -1;
    @Getter
    @Setter
    private int defaultPaintingColor;
    @Getter
    @Setter
    private BiFunction<ItemStack, Integer, Integer> itemColor;
    @Getter
    @Setter
    private RecipeModifier recipeModifier;
    @Setter(onMethod_ = @ApiStatus.Internal)
    private @Nullable Supplier<? extends RecipeLogic> recipeLogicFactory;
    @Getter
    @Setter
    private boolean alwaysTryModifyRecipe;
    @NotNull
    @Getter
    @Setter
    private BeforeWorkingPredicate beforeWorking = (machine, recipe) -> null;
    @NotNull
    @Getter
    @Setter
    private Predicate<IRecipeLogicMachine> onWorking = (machine) -> true;
    @NotNull
    @Getter
    @Setter
    private Consumer<IRecipeLogicMachine> onWaiting = (machine) -> {};
    @NotNull
    @Getter
    @Setter
    private Consumer<IRecipeLogicMachine> afterWorking = (machine) -> {};
    @Getter
    @Setter
    private boolean regressWhenWaiting = true;
    /** Whether this machine can be rotated or face upwards. */
    @Getter
    @Setter
    private boolean allowExtendedFacing;

    @Getter
    @Setter
    private RotationState rotationState;
    @Setter
    private VoxelShape shape;
    @Getter
    @Setter
    private boolean renderWorldPreview;
    @Getter
    @Setter
    private boolean renderXEIPreview;
    private final Enum2ObjectMap<Direction, VoxelShape> cache = new Enum2ObjectMap<>(Direction.class);
    @Getter
    @Setter
    private BiConsumer<ItemStack, List<Component>> tooltipBuilder;
    @Setter
    private TipSpec tips = TipSpec.EMPTY;
    @Getter
    @Setter
    private Supplier<BlockState> appearance;
    @Getter
    @Setter
    private boolean allowCoverOnFront;
    @Nullable
    @Getter
    @Setter
    private EditableMachineUI editableUI;
    @Getter
    @Setter
    private Reference2IntMap<RecipeCapability<?>> recipeOutputLimits = new Reference2IntOpenHashMap<>();

    @Getter
    @Setter(onMethod_ = @ApiStatus.Internal)
    private StateDefinition<MachineDefinition, MachineRenderState> stateDefinition;
    @Accessors(fluent = true)
    @Getter
    private MachineRenderState defaultRenderState;

    /** Creates the instance's work logic once. Constructor and registration are mutually exclusive owners. */
    public RecipeLogic createRecipeLogic(@Nullable RecipeLogic explicit) {
        if (recipeLogicFactory == null) return explicit == null ? new RecipeLogic() : explicit;
        if (explicit != null) throw new IllegalArgumentException("Two recipe logics supplied for " + id);
        return recipeLogicFactory.get();
    }

    public MachineDefinition(Identifier id) {
        this.id = id;
    }

    public int getTier() {
        return getTierOrDefault(0);
    }

    /** Only machines without a registered tier inherit a runtime tier. ULV is an explicit tier. */
    public int getTierOrDefault(int fallback) {
        return tier < 0 ? fallback : tier;
    }

    /**
     * Exposes the machine identifier to callers compiled before Lombok-generated methods are available.
     *
     * @return the machine identifier
     */
    public Identifier getId() {
        return id;
    }

    public final void registerDefaultState(MachineRenderState state) {
        this.defaultRenderState = state;
    }

    public Block getBlock() {
        return blockSupplier.get();
    }

    public MetaMachineItem getItem() {
        return itemSupplier.get();
    }

    public BlockEntityType<? extends MetaMachine> getBlockEntityType() {
        return blockEntityTypeSupplier.get();
    }

    public ItemStack asStack() {
        return new ItemStack(getItem());
    }

    public ItemStack asStack(int count) {
        return new ItemStack(getItem(), count);
    }

    public VoxelShape getShape(Direction direction) {
        if (shape.isEmpty() || shape == Shapes.block() || direction == Direction.NORTH) return shape;
        var rotated = cache.get(direction);
        if (rotated == null) {
            rotated = ShapeUtils.rotate(shape, direction);
            cache.put(direction, rotated);
        }
        return rotated;
    }

    @Override
    public MetaMachineBlock get() {
        return (MetaMachineBlock) blockSupplier.get();
    }

    public String getName() {
        return id.getPath();
    }

    @Override
    public String toString() {
        return id.toString();
    }

    public String getDescriptionId() {
        return getBlock().getDescriptionId();
    }

    public BlockState defaultBlockState() {
        return getBlock().defaultBlockState();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        MachineDefinition that = (MachineDefinition) o;

        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    static final ThreadLocal<MachineDefinition> STATE = new ThreadLocal<>();

    public static MachineDefinition getBuilt() {
        return STATE.get();
    }

    public static void setBuilt(MachineDefinition state) {
        STATE.set(state);
    }

    public static void clearBuilt() {
        STATE.remove();
    }

    @FunctionalInterface
    public interface BeforeWorkingPredicate {

        @Nullable
        Component apply(IRecipeLogicMachine machine, @Nullable GTRecipe recipe);
    }

    public void appendTooltips(TipSpec.Context context, List<Component> lines) {
        tips.append(context, lines);
    }
}
