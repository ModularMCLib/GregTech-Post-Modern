@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.api.sync_system.serialization.CollectionCodecs
import com.modularmc.gtpm.api.sync_system.serialization.FieldNetwork
import com.modularmc.gtpm.api.sync_system.serialization.FieldOps
import com.modularmc.gtpm.api.sync_system.serialization.SyncCodec
import com.modularmc.gtpm.api.sync_system.serialization.Types

import com.modularmc.mmclutils.api.data.TriState

import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack

import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.DynamicOps
import it.unimi.dsi.fastutil.bytes.ByteArrayList
import it.unimi.dsi.fastutil.bytes.ByteList
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import org.jetbrains.annotations.Nullable

import java.lang.invoke.MethodHandles
import java.lang.reflect.GenericArrayType
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import java.util.Arrays
import java.util.HashMap
import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier
import java.util.stream.IntStream
import java.util.stream.LongStream

import java.lang.Enum as JavaEnum
import java.lang.reflect.Array as ReflectArray

object FieldCodecs {
	private val detached = ObjectOpenHashSet<Type>()
	private val immutable = ConcurrentHashMap.newKeySet<Type>()
	private data class Binding(val codec: Codec<*>, val stream: StreamCodec<in RegistryFriendlyByteBuf, *>?)

	private val REGISTERED = ConcurrentHashMap<Type, Binding>()
	private val REGISTERED_SUPPLIERS = ConcurrentHashMap<Class<*>, Supplier<Codec<*>>>()
	private val FACTORIES = ConcurrentHashMap<Class<*>, Supplier<*>>()
	private val CONTEXTUAL_REGISTERED = ConcurrentHashMap<Type, ContextualFieldCodec<*>>()

	@Volatile
	private var typeCache = ConcurrentHashMap<Type, Optional<Codec<*>>>()

	@Volatile
	private var networkCache = ConcurrentHashMap<Type, Optional<StreamCodec<RegistryFriendlyByteBuf, Any>>>()

	@Volatile
	private var contextualCache = ConcurrentHashMap<Type, Optional<ContextualFieldCodec<*>>>()

	private val PRIMITIVE_TO_BOXED: Map<Type, Type> = mapOf(
		Boolean::class.javaPrimitiveType!! to Boolean::class.javaObjectType,
		Byte::class.javaPrimitiveType!! to Byte::class.javaObjectType,
		Char::class.javaPrimitiveType!! to Char::class.javaObjectType,
		Short::class.javaPrimitiveType!! to Short::class.javaObjectType,
		Int::class.javaPrimitiveType!! to Int::class.javaObjectType,
		Long::class.javaPrimitiveType!! to Long::class.javaObjectType,
		Float::class.javaPrimitiveType!! to Float::class.javaObjectType,
		Double::class.javaPrimitiveType!! to Double::class.javaObjectType,
		Void.TYPE to Void::class.java,
	)

	/** Immutable values can be compared as elements even if their network codec needs the owning registry. */
	@JvmStatic
	fun <T : Any> registerImmutable(type: Class<T>, codec: Codec<T>, stream: StreamCodec<in RegistryFriendlyByteBuf, T>) {
		register(type, codec, stream)
		immutable.add(type)
	}

	internal fun canCompare(type: Type): Boolean = canDetach(type) || isStableKey(type) || type == ItemStack::class.java || type == FluidStack::class.java

	/** Immutable entries cannot change behind a collection accessor through a retained reference. */
	internal fun isImmutableElement(type: Type) = (PRIMITIVE_TO_BOXED[type] ?: type) in immutable || Types.raw(type)?.isEnum == true

	internal fun isStableKey(type: Type): Boolean {
		val raw = Types.raw(type) ?: return false
		return raw.isEnum || type in immutable || (!raw.isArray && !CollectionCodecs.isContainer(type) && canDetach(type))
	}

	/** Custom container bindings define their own semantics. Only derive patches for standard streams. */
	internal fun supportsElements(type: Type, raw: Class<*>): Boolean = type in detached || (REGISTERED[type] == null && REGISTERED[raw] == null)

	/** Only built-in values and containers made entirely of them can use their ordinary codec off-thread. */
	internal fun canDetach(type: Type): Boolean {
		val key = PRIMITIVE_TO_BOXED[type] ?: type
		if (CONTEXTUAL_REGISTERED.containsKey(key)) return false
		if (key in detached) return true
		if (!CollectionCodecs.isContainer(type) || REGISTERED.containsKey(type)) return false
		val raw = Types.raw(type) ?: return false
		if (CONTEXTUAL_REGISTERED.containsKey(raw) || REGISTERED.containsKey(raw)) return false
		val contract = if (Map::class.java.isAssignableFrom(raw)) Map::class.java else Collection::class.java
		return Types.arguments(type, contract)?.all(::canDetach) == true
	}

	@JvmStatic
	@Nullable
	fun get(type: Type): Codec<*>? {
		if (type is WildcardType) return get(type.upperBounds.single())
		val normalized = if (type is Class<*> && type.isPrimitive) PRIMITIVE_TO_BOXED[type] ?: type else type
		initialize(normalized)
		return cached(typeCache, normalized, FieldCodecs::generateOrGetCodec)
	}

	/** Registers persistence and the optional network fast path together during type initialization. */
	@JvmStatic
	@JvmOverloads
	fun <T : Any> register(type: Type, codec: Codec<T>, stream: StreamCodec<in RegistryFriendlyByteBuf, T>? = null) {
		REGISTERED.putIfAbsent(type, Binding(codec, stream))
		typeCache = ConcurrentHashMap()
		contextualCache = ConcurrentHashMap()
		networkCache = ConcurrentHashMap()
	}

	@Suppress("UNCHECKED_CAST") // This convenience lookup is for callers reading a field by its registered codec.
	internal fun <T : Any> network(codec: Codec<T>): StreamCodec<RegistryFriendlyByteBuf, T> {
		val binding = REGISTERED.values.firstOrNull { it.codec === codec }
		return binding?.stream as StreamCodec<RegistryFriendlyByteBuf, T>? ?: FieldOps.stream(codec)
	}

	internal fun network(type: Type): StreamCodec<RegistryFriendlyByteBuf, Any>? {
		val key = PRIMITIVE_TO_BOXED[type] ?: type
		initialize(key)
		return cached(networkCache, key, ::resolveNetwork)
	}

	@Suppress("UNCHECKED_CAST") // A binding pairs the stream with the same declared T as its codec.
	private fun resolveNetwork(type: Type): StreamCodec<RegistryFriendlyByteBuf, Any>? {
		val raw = Types.raw(type) ?: return null
		if (CONTEXTUAL_REGISTERED.containsKey(type) || CONTEXTUAL_REGISTERED.containsKey(raw)) return null
		val binding = REGISTERED[type] ?: REGISTERED[raw]
		if (binding != null) {
			return binding.stream as StreamCodec<RegistryFriendlyByteBuf, Any>?
				?: FieldOps.stream(binding.codec as Codec<Any>)
		}
		if (raw.isArray || CollectionCodecs.isContainer(type)) return FieldNetwork.container(type, raw)
		if (getContextual(type) != null) return null
		return mostSpecific(raw, REGISTERED)?.stream as StreamCodec<RegistryFriendlyByteBuf, Any>?
			?: getTyped<Any>(type)?.let(FieldOps::stream)
	}

	/** Creates a value through the supplied factory, then restores its annotated saved fields. */
	@JvmStatic
	fun <T : Any> createCodec(factory: Supplier<T>): Codec<T> = SyncCodec(factory)

	@JvmStatic
	fun <T : Any> registerFactory(type: Class<T>, factory: Supplier<T>) {
		FACTORIES[type] = factory
	}

	internal fun create(type: Class<*>): Any = requireNotNull(FACTORIES[type]) { "No sync factory registered for ${type.name}" }.get()

	@JvmStatic
	fun registerSupplier(type: Class<*>, supplier: Supplier<Codec<*>>) {
		REGISTERED_SUPPLIERS.putIfAbsent(type, supplier)
		typeCache = ConcurrentHashMap()
		networkCache = ConcurrentHashMap()
	}

	@JvmStatic
	@Nullable
	fun getContextual(type: Type): ContextualFieldCodec<*>? {
		if (type is WildcardType) return getContextual(type.upperBounds.single())
		val normalized = if (type is Class<*> && type.isPrimitive) PRIMITIVE_TO_BOXED[type] ?: type else type
		initialize(normalized)
		return cached(contextualCache, normalized, FieldCodecs::generateOrGetContextualCodec)
	}

	@Nullable
	private fun generateOrGetContextualCodec(type: Type): ContextualFieldCodec<*>? {
		var registered = CONTEXTUAL_REGISTERED[type]
		if (registered != null) return registered

		val declaration = TypeDeclaration(type)
		val clazz = declaration.classValue ?: return null
		registered = CONTEXTUAL_REGISTERED[clazz]
		if (registered != null) return registered
		if (REGISTERED.containsKey(type)) return null
		if (CollectionCodecs.isContainer(type)) return makeContextualContainerCodec(type)
		if (clazz.isArray) return makeContextualArrayCodec(clazz.componentType)
		return mostSpecific(clazz, CONTEXTUAL_REGISTERED)
	}

	/** Register persistence, contextual network encoding and save comparison together. */
	@JvmStatic
	fun <T : Any> registerContextual(type: Class<T>, factory: (ContextualFieldCodec.Context<T>) -> Codec<T>, network: (ContextualFieldCodec.Context<T>) -> StreamCodec<RegistryFriendlyByteBuf, T>, comparison: (T) -> Any?) {
		registerContextual(
			type,
			object : ContextualFieldCodec<T> {
				override fun codec(context: ContextualFieldCodec.Context<T>): Codec<T> = factory(context)

				override fun stream(context: ContextualFieldCodec.Context<T>): StreamCodec<RegistryFriendlyByteBuf, T> = network(context)

				override fun savedValue(value: T): Any? = comparison(value)
			},
		)
	}

	@JvmStatic
	fun registerContextual(type: Type, codec: ContextualFieldCodec<*>) {
		CONTEXTUAL_REGISTERED.putIfAbsent(type, codec)
		contextualCache = ConcurrentHashMap()
		networkCache = ConcurrentHashMap()
	}

	@Suppress("UNCHECKED_CAST")
	@JvmStatic
	@Nullable
	fun <T> getTyped(type: Type): Codec<T>? = get(type) as Codec<T>?

	@Nullable
	private fun generateOrGetCodec(type: Type): Codec<*>? {
		var registered = REGISTERED[type]?.codec
		if (registered != null) return registered

		if (type is ParameterizedType && type.rawType == Optional::class.java) {
			return get(type.actualTypeArguments[0])?.optionalFieldOf("value")?.codec()
		}

		val declaration = TypeDeclaration(type)
		val clazz = declaration.classValue ?: return null

		registered = REGISTERED[clazz]?.codec
		if (registered != null) return registered
		if (CollectionCodecs.isContainer(type)) {
			return CollectionCodecs.codec(type, null) { element, _, name ->
				@Suppress("UNCHECKED_CAST") // Element types are resolved from the actual container contract.
				(get(element) ?: throw IllegalArgumentException("Missing collection element Codec for $name: $element")) as Codec<Any?>
			}
		}

		if (clazz.isArray) return makeArrayCodec(clazz.componentType)
		if (clazz.isEnum) return makeEnumCodec(clazz)

		return mostSpecific(clazz, REGISTERED_SUPPLIERS)?.get() ?: mostSpecific(clazz, REGISTERED)?.codec
	}

	@Suppress("UNCHECKED_CAST")
	@Nullable
	private fun makeArrayCodec(componentType: Class<*>): Codec<*>? {
		val elementCodec = get(componentType) ?: return null
		return Codec.list(elementCodec as Codec<Any>).xmap(
			{ values ->
				val array = ReflectArray.newInstance(componentType, values.size)
				for (i in values.indices) {
					ReflectArray.set(array, i, values[i])
				}
				array
			},
			{ array ->
				val values = ObjectArrayList<Any>(ReflectArray.getLength(array))
				for (i in 0 until ReflectArray.getLength(array)) {
					values.add(ReflectArray.get(array, i))
				}
				values
			},
		)
	}

	private fun makeContextualContainerCodec(type: Type): ContextualFieldCodec<Any> = object : ContextualFieldCodec<Any> {
		override fun codec(context: ContextualFieldCodec.Context<Any>): Codec<Any> = requireNotNull(
			CollectionCodecs.codec(type, context.currentValue) { elementType, current, name ->
				elementCodec(elementType, current, context, "${context.fieldName}[$name]")
			},
		)
	}

	@Suppress("UNCHECKED_CAST") // Array element nulls use the same optional slots as other containers.
	private fun makeContextualArrayCodec(componentType: Class<*>): ContextualFieldCodec<*>? {
		val element = getContextual(componentType) as? ContextualFieldCodec<Any>? ?: return null
		return object : ContextualFieldCodec<Any> {
			override fun savedValue(value: Any): Any? {
				if (value !is Array<*>) return null
				val values = ObjectArrayList<Any?>(value.size)
				for (entry in value) values.add(if (entry == null) null else element.savedValue(entry) ?: return null)
				return values
			}

			override fun stream(context: ContextualFieldCodec.Context<Any>) = FieldNetwork.array(componentType) { index ->
				val current = (context.currentValue as? Array<*>)?.getOrNull(index)
				val child = nestedContext(context, componentType, current, "${context.fieldName}[$index]")
				FieldNetwork.nullable(element.stream(child) ?: FieldOps.stream(element.codec(child)))
			}

			override fun codec(context: ContextualFieldCodec.Context<Any>): Codec<Any> = sequenceCodec { index ->
				val current = context.currentValue?.takeIf { index < ReflectArray.getLength(it) }?.let { ReflectArray.get(it, index) }
				nullable(elementCodec(componentType, current, context, "${context.fieldName}[$index]") as Codec<Any>)
			}.xmap(
				{ values -> ReflectArray.newInstance(componentType, values.size).also { array -> values.forEachIndexed { index, value -> ReflectArray.set(array, index, value) } } },
				{ array -> (0 until ReflectArray.getLength(array)).map { ReflectArray.get(array, it) } },
			)
		}
	}

	@Suppress("UNCHECKED_CAST")
	private fun elementCodec(type: Type, current: Any?, parent: ContextualFieldCodec.Context<*>, fieldName: String): Codec<Any?> {
		val contextual = getContextual(type) as ContextualFieldCodec<Any>?
		val codec = contextual?.codec(nestedContext(parent, type, current, fieldName)) ?: getTyped(type)
			?: throw IllegalArgumentException("Sync: missing element Codec for $fieldName: $type")
		return codec as Codec<Any?>
	}

	@JvmStatic
	fun <T : Any> nullable(codec: Codec<T>): Codec<T?> = codec.optionalFieldOf("value").codec()
		.xmap({ it.orElse(null) }, { Optional.ofNullable(it) })

	private fun <T> nestedContext(parent: ContextualFieldCodec.Context<*>, type: Type, currentValue: T?, fieldName: String): ContextualFieldCodec.Context<T> = ContextualFieldCodec.Context(
		parent.holder, TypeDeclaration(type), currentValue, fieldName, parent.isClientSync, parent.isClientFullSyncUpdate,
		parent.lookup, parent.parseExplicitNull, parent.notifyUnchangedOnFullSync, parent.readOnly,
	)

	private fun <T> sequenceCodec(element: (Int) -> Codec<T>): Codec<List<T>> = object : Codec<List<T>> {
		override fun <D> decode(ops: DynamicOps<D>, input: D): DataResult<Pair<List<T>, D>> = ops.getStream(input).flatMap { stream ->
			val result = ObjectArrayList<T>()
			var decoded: DataResult<List<T>> = DataResult.success(result)
			stream.forEachOrdered { value ->
				val index = result.size
				decoded = decoded.flatMap { list ->
					element(index).parse(ops, value).map {
						result.add(it)
						list
					}
				}
			}
			decoded.map { Pair.of(it, ops.empty()) }
		}

		override fun <D> encode(input: List<T>, ops: DynamicOps<D>, prefix: D): DataResult<D> {
			val builder = ops.listBuilder()
			input.forEachIndexed { index, value -> builder.add(element(index).encodeStart(ops, value)) }
			return builder.build(prefix)
		}
	}

	@Suppress("UNCHECKED_CAST", "rawtypes")
	private fun makeEnumCodec(clazz: Class<*>): Codec<*> {
		if (StringRepresentable::class.java.isAssignableFrom(clazz)) {
			val valuesByName = HashMap<String, Enum<*>>()
			for (value in clazz.enumConstants) {
				valuesByName[(value as StringRepresentable).serializedName] = value as Enum<*>
			}
			return Codec.STRING.xmap(
				{ name ->
					var value = valuesByName[name]
					if (value == null) {
						value = JavaEnum.valueOf(clazz as Class<out Enum<*>>, name)
					}
					value ?: throw IllegalArgumentException("No enum constant ${clazz.name}.$name")
				},
				{ value -> (value as StringRepresentable).serializedName },
			)
		}
		return Codec.STRING.xmap(
			{ name -> JavaEnum.valueOf(clazz as Class<out Enum<*>>, name) },
			{ value -> (value as Enum<*>).name },
		)
	}

	/** Codec generation may resolve other types recursively. Publish only into the cache generation we read. */
	private fun <T : Any> cached(cache: ConcurrentHashMap<Type, Optional<T>>, type: Type, generate: (Type) -> T?): T? {
		val found = cache[type]
		if (found != null) return found.orElse(null)
		val value = Optional.ofNullable(generate(type))
		return (cache.putIfAbsent(type, value) ?: value).orElse(null)
	}

	private fun initialize(type: Type) {
		when (type) {
			is Class<*> -> if (type.isArray) {
				initialize(type.componentType)
			} else if (!type.isPrimitive) {
				val lookup = if (Modifier.isPublic(type.modifiers)) MethodHandles.publicLookup() else MethodHandles.privateLookupIn(type, MethodHandles.lookup())
				lookup.ensureInitialized(type)
			}

			is ParameterizedType -> {
				initialize(type.rawType)
				type.actualTypeArguments.forEach(::initialize)
			}

			is GenericArrayType -> initialize(type.genericComponentType)

			is WildcardType -> type.upperBounds.forEach(::initialize)
		}
	}

	private fun <T> mostSpecific(type: Class<*>, entries: Map<out Type, T>): T? {
		var selected: Class<*>? = null
		var result: T? = null
		for ((key, value) in entries) {
			if (key is Class<*> && key.isAssignableFrom(type) && (selected == null || selected.isAssignableFrom(key))) {
				selected = key
				result = value
			}
		}
		return result
	}

	private fun <T : Any> registerDetached(type: Class<T>, codec: Codec<T>, stream: StreamCodec<in RegistryFriendlyByteBuf, T>? = null, mutable: Boolean = false) {
		register(type, codec, stream)
		detached.add(type)
		if (!mutable && !type.isArray && !CollectionCodecs.isContainer(type)) immutable.add(type)
	}

	private fun <T : Any> registerList(type: Class<T>, concrete: Class<out T>, stream: StreamCodec<in RegistryFriendlyByteBuf, T>) {
		val codec = requireNotNull(getTyped<T>(type))
		registerDetached(type, codec, stream)
		register(concrete, codec, stream)
		detached.add(concrete)
	}

	init {
		registerDetached(Int::class.javaObjectType, Codec.INT, ByteBufCodecs.VAR_INT)
		registerDetached(Long::class.javaObjectType, Codec.LONG, ByteBufCodecs.VAR_LONG)
		registerDetached(Float::class.javaObjectType, Codec.FLOAT, ByteBufCodecs.FLOAT)
		registerDetached(Double::class.javaObjectType, Codec.DOUBLE, ByteBufCodecs.DOUBLE)
		registerDetached(Short::class.javaObjectType, Codec.SHORT, ByteBufCodecs.SHORT)
		registerDetached(Byte::class.javaObjectType, Codec.BYTE, ByteBufCodecs.BYTE)
		registerDetached(Boolean::class.javaObjectType, Codec.BOOL, ByteBufCodecs.BOOL)
		registerDetached(Char::class.javaObjectType, Codec.STRING.xmap({ value -> value[0] }, { value -> value.toString() }))

		registerDetached(IntArray::class.java, Codec.INT_STREAM.xmap(IntStream::toArray, Arrays::stream), FieldNetwork.ints)
		registerDetached(LongArray::class.java, Codec.LONG_STREAM.xmap(LongStream::toArray, Arrays::stream), FieldNetwork.longs)
		registerDetached(
			ByteArray::class.java,
			Codec.list(Codec.BYTE).xmap({ values -> ByteArray(values.size) { values[it] } }, ByteArrayList::wrap),
			ByteBufCodecs.BYTE_ARRAY,
		)

		registerDetached(Identifier::class.java, Identifier.CODEC, Identifier.STREAM_CODEC)
		registerDetached(String::class.java, Codec.STRING, ByteBufCodecs.STRING_UTF8)
		registerDetached(UUID::class.java, UUIDUtil.CODEC, UUIDUtil.STREAM_CODEC)
		registerDetached(TriState::class.java, TriState.CODEC)

		registerDetached(ChunkPos::class.java, ChunkPos.CODEC, ChunkPos.STREAM_CODEC)
		registerDetached(BlockPos::class.java, BlockPos.CODEC, BlockPos.STREAM_CODEC, mutable = true)
		registerList(ByteList::class.java, ByteArrayList::class.java, FieldNetwork.byteList)
		registerList(IntList::class.java, IntArrayList::class.java, FieldNetwork.intList)
		registerList(LongList::class.java, LongArrayList::class.java, FieldNetwork.longList)
		register(BlockState::class.java, BlockState.CODEC, ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY))
		register(Component::class.java, ComponentSerialization.CODEC, ComponentSerialization.STREAM_CODEC)
		register(ItemStack::class.java, ItemStack.OPTIONAL_CODEC, ItemStack.OPTIONAL_STREAM_CODEC)
		register(FluidStack::class.java, FluidStack.OPTIONAL_CODEC, FluidStack.OPTIONAL_STREAM_CODEC)
	}
}
