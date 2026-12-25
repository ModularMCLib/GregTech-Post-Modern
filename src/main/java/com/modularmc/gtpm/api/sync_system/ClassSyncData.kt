package com.modularmc.gtpm.api.sync_system

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.ItemSave
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.annotations.SyncToServer
import com.modularmc.gtpm.api.sync_system.managed.ISyncAnnotated
import com.modularmc.gtpm.api.sync_system.managed.ISyncManaged
import com.modularmc.gtpm.api.sync_system.managed.ManagedStorage

import net.minecraft.Util
import net.minecraft.resources.ResourceLocation
import net.neoforged.fml.ModList

import com.mojang.serialization.Codec
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.lang.annotation.ElementType
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.util.concurrent.CompletableFuture

/**
 * Cached metadata for classes implementing either [ISyncManaged] or [ISyncAnnotated].
 * Annotations describe instance members. Declare callbacks alongside their target fields, using
 * the signatures on the annotations. Inherited fields keep their declaring class's bindings.
 */
class ClassSyncData private constructor(clazz: Class<*>) {
	private val managedFields: MutableList<FieldSyncData> = ObjectArrayList()
	private val clientSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val serverSaveFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val itemSaveFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val serverSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val bothSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val orderedClientSyncFields: Array<FieldSyncData>
	private val orderedServerUpdateFields: Array<FieldSyncData>
	internal val savedFields: Array<FieldSyncData>
	internal val storages: Array<FieldSyncData>
	internal val serverIndex: IntArray

	init {
		val lookup = MethodHandles.privateLookupIn(clazz, LOOKUP)
		val listeners = Object2ObjectOpenHashMap<String, ObjectArrayList<MethodHandle>>()
		val normalizers = Object2ObjectOpenHashMap<String, MethodHandle>()
		val serverListeners = Object2ObjectOpenHashMap<String, MethodHandle>()
		for (method in clazz.declaredMethods) {
			method.getAnnotation(ClientFieldChangeListener::class.java)?.let { annotation ->
				val handle = lookup.unreflect(method)
				for (name in annotation.fieldName) listeners.getOrPut(name) { ObjectArrayList() }.add(handle)
			}
			method.getAnnotation(ServerFieldNormalizer::class.java)?.let { annotation ->
				val handle = lookup.unreflect(method)
				for (name in annotation.fieldName) {
					require(normalizers.put(name, handle) == null) { "Duplicate normalizer for ${clazz.name}.$name" }
				}
			}
			method.getAnnotation(ServerFieldChangeListener::class.java)?.let { annotation ->
				val handle = lookup.unreflect(method)
				for (name in annotation.fieldName) serverListeners[name] = handle
			}
		}

		for (field in clazz.declaredFields) {
			val save = field.getAnnotation(SaveField::class.java)
			val item = field.isAnnotationPresent(ItemSave::class.java)
			val client = field.isAnnotationPresent(SyncToClient::class.java)
			val server = field.isAnnotationPresent(SyncToServer::class.java)
			val both = field.isAnnotationPresent(SyncBoth::class.java)
			if (save == null && !item && !client && !server && !both) continue

			val listener = serverListeners[field.name]?.let {
				// A no-argument listener's only parameter is its receiver.
				if (it.type().parameterCount() == 1) MethodHandles.dropArguments(it, 1, field.type, field.type) else it
			}
			val data = FieldSyncData(
				field, lookup.unreflectVarHandle(field), listeners[field.name].orEmpty(),
				if (both) normalizers.remove(field.name) else null, listener,
				saveField = save, hasItemSave = item, hasSyncToClient = client, hasSyncToServer = server, hasSyncBoth = both,
			)
			managedFields.add(data)
			if (save != null) serverSaveFields.add(data)
			if (item) itemSaveFields.add(data)
			if (client || both) clientSyncFields.add(data)
			if (server || both) serverSyncFields.add(data)
			if (both) bothSyncFields.add(data)
		}
		// Never accept client input if a declared normalizer would be skipped.
		require(normalizers.isEmpty()) { "Unbound @SyncBoth normalizers in ${clazz.name}: ${normalizers.keys}" }

		val parent = clazz.superclass
		if (parent != null && (ISyncManaged::class.java.isAssignableFrom(parent) || ISyncAnnotated::class.java.isAssignableFrom(parent))) {
			val parentHandles = CACHE.get(parent)
			managedFields.addAll(parentHandles.managedFields)
			clientSyncFields.addAll(parentHandles.clientSyncFields)
			serverSaveFields.addAll(parentHandles.serverSaveFields)
			itemSaveFields.addAll(parentHandles.itemSaveFields)
			serverSyncFields.addAll(parentHandles.serverSyncFields)
			bothSyncFields.addAll(parentHandles.bothSyncFields)
		}
		// Two fields sharing a key would overwrite a saved value or apply one packet to both fields.
		fun checkKeys(fields: Set<FieldSyncData>) {
			val keys = ObjectOpenHashSet<ResourceLocation>(fields.size)
			for (field in fields) require(keys.add(field.componentKey)) { "Duplicate key ${field.componentKey} in ${clazz.name}" }
		}
		checkKeys(serverSaveFields)
		checkKeys(itemSaveFields)
		checkKeys(clientSyncFields)
		checkKeys(serverSyncFields)

		orderedClientSyncFields = clientSyncFields.toTypedArray().apply { sortBy { it.nbtSaveKey } }
		orderedServerUpdateFields = serverSyncFields.toTypedArray().apply { sortBy { it.fieldName } }
		savedFields = serverSaveFields.toTypedArray()
		storages = savedFields.filter { ManagedStorage::class.java.isAssignableFrom(it.handle.varType()) }.toTypedArray()
		// Inherited descriptors are shared. Positions belong to this class, and the two directions sort differently.
		serverIndex = IntArray(orderedClientSyncFields.size) { index ->
			val field = orderedClientSyncFields[index]
			if (field.hasSyncBoth) orderedServerUpdateFields.indexOf(field) else -1
		}
	}

	fun getManagedFields(): List<FieldSyncData> = managedFields

	fun getClientSyncFields(): Set<FieldSyncData> = clientSyncFields

	fun getServerSaveFields(): Set<FieldSyncData> = serverSaveFields

	fun getItemSaveFields(): Set<FieldSyncData> = itemSaveFields

	fun getServerSyncFields(): Set<FieldSyncData> = serverSyncFields

	fun getBothSyncFields(): Set<FieldSyncData> = bothSyncFields

	fun getServerUpdateFields(): Set<FieldSyncData> = serverSyncFields

	fun getOrderedClientSyncFields(): Array<FieldSyncData> = orderedClientSyncFields

	fun getOrderedServerUpdateFields(): Array<FieldSyncData> = orderedServerUpdateFields

	fun getWorldSaveFields(): Set<FieldSyncData> = serverSaveFields

	/**
	 * Allows for a custom codec to be used for a specific field, ignoring the default codec lookup.
	 *
	 * @param fieldName The field name
	 * @param codec The custom codec
	 */
	fun setCustomCodecForField(fieldName: String, codec: Codec<*>) {
		managedFields.firstOrNull { it.fieldName == fieldName }?.setCodec(codec)
	}

	/**
	 * Allows for a field codec that needs the owning object/current value context.
	 *
	 * @param fieldName The field name
	 * @param codec The custom contextual codec
	 */
	fun setCustomContextualCodecForField(fieldName: String, codec: ContextualFieldCodec<*>) {
		managedFields.firstOrNull { it.fieldName == fieldName }?.setContextualCodec(codec)
	}

	companion object {
		private val LOOKUP: MethodHandles.Lookup = MethodHandles.lookup()
		private val CACHE: ClassValue<ClassSyncData> = object : ClassValue<ClassSyncData>() {
			override fun computeValue(type: Class<*>): ClassSyncData = ClassSyncData(type)
		}

		@JvmStatic
		fun init() {
			val scan = ModList.get().getModFileById(GTPM.MOD_ID).file.scanResult
			val ae2 = GTPM.MODS.AE2.isLoaded
			CompletableFuture.runAsync({
				val names = ObjectOpenHashSet<String>()
				for (marker in arrayOf(SaveField::class.java, ItemSave::class.java, SyncToClient::class.java, SyncToServer::class.java, SyncBoth::class.java)) {
					for (field in scan.getAnnotatedBy(marker, ElementType.FIELD)) {
						val name = field.clazz().className
						if (ae2 || ".integration.ae2." !in name) names.add(name)
					}
				}
				val loader = ClassSyncData::class.java.classLoader
				for (name in names) {
					getClassData(loader.loadClass(name))
				}
				GTPM.LOGGER.info("Prepared sync fields for {} classes", names.size)
			}, Util.backgroundExecutor()).exceptionally { error ->
				GTPM.LOGGER.error("Failed to prepare sync fields", error)
				null
			}
		}

		/**
		 * Gets the [ClassSyncData] object for a specific class
		 */
		@JvmStatic
		fun getClassData(cls: Class<*>): ClassSyncData = CACHE.get(cls)
	}
}
