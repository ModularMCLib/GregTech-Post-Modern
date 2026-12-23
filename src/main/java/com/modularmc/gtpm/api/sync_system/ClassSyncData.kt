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
import com.modularmc.gtpm.api.sync_system.serialization.CollectionCodecs

import net.minecraft.Util
import net.minecraft.resources.ResourceLocation
import net.neoforged.fml.ModList

import com.mojang.serialization.Codec
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet

import java.lang.annotation.ElementType
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Comparator
import java.util.concurrent.CompletableFuture

/**
 * Static data for [com.modularmc.gtpm.api.sync_system.managed.ISyncManaged] classes.
 */
class ClassSyncData private constructor(clazz: Class<*>) {
	private val managedFields: MutableList<FieldSyncData> = ObjectArrayList()
	private val clientSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val serverSaveFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val itemSaveFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val serverSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val bothSyncFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val serverUpdateFields: MutableSet<FieldSyncData> = ObjectOpenHashSet()
	private val orderedClientSyncFields: Array<FieldSyncData>
	private val orderedServerUpdateFields: Array<FieldSyncData>
	internal val savedFields: Array<FieldSyncData>
	internal val storages: Array<FieldSyncData>
	internal val serverIndex: IntArray

	init {
		val isManaged = ISyncManaged::class.java.isAssignableFrom(clazz)
		val isAnnotated = ISyncAnnotated::class.java.isAssignableFrom(clazz)

		if (!isManaged && !isAnnotated) {
			throw IllegalArgumentException("Cannot create class sync data for non-sync class")
		}
		if (isManaged && isAnnotated) {
			throw IllegalArgumentException("Class ${clazz.name} cannot inherit both ISyncAnnotated and ISyncManaged")
		}

		val privateLookup = try {
			MethodHandles.privateLookupIn(clazz, LOOKUP)
		} catch (e: IllegalAccessException) {
			GTPM.LOGGER.error("Sync: Failed to create method handle lookup for class {}", clazz)
			throw e
		}

		val changeListeners = HashMap<String, MutableList<MethodHandle>>()
		val clientListenerTargets = HashSet<String>()
		val serverNormalizerMethods = HashMap<String, Method>()
		val serverChangeListenerMethods = HashMap<String, Method>()

		for (method in clazz.declaredMethods) {
			val clientListener = method.getAnnotation(ClientFieldChangeListener::class.java)
			if (clientListener != null) {
				if (Modifier.isStatic(method.modifiers)) {
					throw IllegalArgumentException("Cannot apply syncdata annotation to static method: ${clazz.name}.${method.name}")
				}

				val handle = try {
					privateLookup.unreflect(method)
				} catch (e: IllegalAccessException) {
					GTPM.LOGGER.error("Sync: Failed to acquire method handle for method {} {}", method.name, clazz.name)
					GTPM.LOGGER.error(e)
					continue
				}

				for (fieldName in clientListener.fieldName) {
					changeListeners.computeIfAbsent(fieldName) { ObjectArrayList() }.add(handle)
					clientListenerTargets.add(fieldName)
				}
			}

			val normalizer = method.getAnnotation(ServerFieldNormalizer::class.java)
			if (normalizer != null) {
				validateServerMethodDeclaration(clazz, method, "@ServerFieldNormalizer")
				for (fieldName in normalizer.fieldName) {
					val previous = serverNormalizerMethods.put(fieldName, method)
					if (previous != null) {
						throw IllegalArgumentException(
							"Duplicate @ServerFieldNormalizer for ${clazz.name}.$fieldName: ${previous.name}, ${method.name}",
						)
					}
				}
			}

			val serverListener = method.getAnnotation(ServerFieldChangeListener::class.java)
			if (serverListener != null) {
				validateServerMethodDeclaration(clazz, method, "@ServerFieldChangeListener")
				for (fieldName in serverListener.fieldName) {
					val previous = serverChangeListenerMethods.put(fieldName, method)
					if (previous != null) {
						throw IllegalArgumentException(
							"Duplicate @ServerFieldChangeListener for ${clazz.name}.$fieldName: ${previous.name}, ${method.name}",
						)
					}
				}
			}
		}

		val localFieldsByName = HashMap<String, FieldSyncData>()
		val localSaveKeys = HashSet<String>()
		val localItemKeys = HashSet<String>()
		val localClientSyncKeys = HashSet<String>()
		val localServerSyncKeys = HashSet<String>()

		for (field in clazz.declaredFields) {
			val hasSaveField = field.isAnnotationPresent(SaveField::class.java)
			val hasItemSave = field.isAnnotationPresent(ItemSave::class.java)
			val hasClientSync = field.isAnnotationPresent(SyncToClient::class.java)
			val hasServerSync = field.isAnnotationPresent(SyncToServer::class.java)
			val hasSyncBoth = field.isAnnotationPresent(SyncBoth::class.java)
			if (!hasSaveField && !hasItemSave && !hasClientSync && !hasServerSync && !hasSyncBoth) continue

			if (Modifier.isStatic(field.modifiers)) {
				throw IllegalArgumentException("Cannot apply syncdata annotations to static field: ${field.declaringClass.name}.${field.name}")
			}
			if ((hasServerSync || hasSyncBoth) && Modifier.isFinal(field.modifiers) && !CollectionCodecs.isContainer(field.genericType)) {
				throw IllegalArgumentException(
					"@SyncToServer and @SyncBoth require a writable field: ${field.declaringClass.name}.${field.name}",
				)
			}

			val handle = try {
				privateLookup.unreflectVarHandle(field)
			} catch (e: IllegalAccessException) {
				GTPM.LOGGER.error("Sync: Failed to acquire variable handle for field {} {}", field.name, clazz.name)
				throw e
			}

			val normalizerMethod = serverNormalizerMethods.remove(field.name)
			val serverChangeListenerMethod = serverChangeListenerMethods.remove(field.name)
			if (normalizerMethod != null && !hasSyncBoth) {
				throw IllegalArgumentException(
					"@ServerFieldNormalizer requires @SyncBoth for authoritative acknowledgements: ${clazz.name}.${field.name}",
				)
			}
			if (serverChangeListenerMethod != null && !hasServerSync && !hasSyncBoth) {
				throw IllegalArgumentException(
					"@ServerFieldChangeListener requires @SyncToServer or @SyncBoth: ${clazz.name}.${field.name}",
				)
			}
			val normalizerHandle = normalizerMethod?.let {
				validateNormalizerSignature(clazz, field, it)
				unreflectServerMethod(privateLookup, clazz, it, "@ServerFieldNormalizer")
			}
			val serverChangeListenerHandle = serverChangeListenerMethod?.let {
				validateServerListenerSignature(clazz, field, it)
				val listener = unreflectServerMethod(privateLookup, clazz, it, "@ServerFieldChangeListener")
				if (it.parameterCount == 0) MethodHandles.dropArguments(listener, 1, field.type, field.type) else listener
			}

			val syncData = FieldSyncData(
				field,
				handle,
				changeListeners.getOrDefault(field.name, listOf()),
				normalizerHandle,
				serverChangeListenerHandle,
			)
			if (localFieldsByName.put(syncData.fieldName, syncData) != null) {
				throw IllegalArgumentException("Duplicate managed field name in ${clazz.name}: ${syncData.fieldName}")
			}
			managedFields.add(syncData)
			if (hasClientSync) {
				checkDuplicateKey(localClientSyncKeys, syncData.nbtSaveKey, clazz, "client sync")
				clientSyncFields.add(syncData)
			}
			if (hasSaveField) {
				checkDuplicateKey(localSaveKeys, syncData.nbtSaveKey, clazz, "save")
				serverSaveFields.add(syncData)
			}
			if (hasItemSave) {
				checkDuplicateKey(localItemKeys, syncData.nbtSaveKey, clazz, "item")
				itemSaveFields.add(syncData)
			}
			if (hasServerSync) {
				checkDuplicateKey(localServerSyncKeys, syncData.fieldName, clazz, "server sync")
				serverSyncFields.add(syncData)
				serverUpdateFields.add(syncData)
			}
			if (hasSyncBoth) {
				checkDuplicateKey(localClientSyncKeys, syncData.nbtSaveKey, clazz, "client sync")
				checkDuplicateKey(localServerSyncKeys, syncData.fieldName, clazz, "server sync")
				bothSyncFields.add(syncData)
				clientSyncFields.add(syncData)
				serverSyncFields.add(syncData)
				serverUpdateFields.add(syncData)
			}
		}

		if (serverNormalizerMethods.isNotEmpty()) {
			val fieldName = serverNormalizerMethods.keys.minOf { it }
			throw IllegalArgumentException("@ServerFieldNormalizer targets unknown field: ${clazz.name}.$fieldName")
		}
		if (serverChangeListenerMethods.isNotEmpty()) {
			val fieldName = serverChangeListenerMethods.keys.minOf { it }
			throw IllegalArgumentException("@ServerFieldChangeListener targets unknown field: ${clazz.name}.$fieldName")
		}

		val parent = clazz.superclass
		if (parent != null && (ISyncManaged::class.java.isAssignableFrom(parent) || ISyncAnnotated::class.java.isAssignableFrom(parent))) {
			val parentHandles = CACHE.get(parent)
			managedFields.addAll(parentHandles.managedFields)
			clientSyncFields.addAll(parentHandles.clientSyncFields)
			serverSaveFields.addAll(parentHandles.serverSaveFields)
			itemSaveFields.addAll(parentHandles.itemSaveFields)
			serverSyncFields.addAll(parentHandles.serverSyncFields)
			bothSyncFields.addAll(parentHandles.bothSyncFields)
			serverUpdateFields.addAll(parentHandles.serverUpdateFields)
		}
		validateUniqueServerUpdateComponentKeys(clazz, serverUpdateFields)

		for (fieldName in clientListenerTargets) {
			val localField = localFieldsByName[fieldName]
			if (localField != null && !localField.hasSyncToClient && !localField.hasSyncBoth) {
				throw IllegalArgumentException("@ClientFieldChangeListener targets a field that never syncs to client: ${clazz.name}.$fieldName")
			}
			if (localField == null && clientSyncFields.stream().noneMatch { field -> field.fieldName == fieldName }) {
				throw IllegalArgumentException("@ClientFieldChangeListener targets unknown field: ${clazz.name}.$fieldName")
			}
		}

		orderedClientSyncFields = clientSyncFields.stream()
			.sorted(Comparator.comparing { field: FieldSyncData -> field.nbtSaveKey })
			.toArray { size -> arrayOfNulls<FieldSyncData>(size) }
		orderedServerUpdateFields = serverUpdateFields.stream()
			.sorted(Comparator.comparing { field: FieldSyncData -> field.fieldName })
			.toArray { size -> arrayOfNulls<FieldSyncData>(size) }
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

	fun getServerUpdateFields(): Set<FieldSyncData> = serverUpdateFields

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
		managedFields.stream()
			.filter { f -> f.fieldName == fieldName }
			.findFirst()
			.ifPresent { fieldData -> fieldData.setCodec(codec) }
	}

	/**
	 * Allows for a field codec that needs the owning object/current value context.
	 *
	 * @param fieldName The field name
	 * @param codec The custom contextual codec
	 */
	fun setCustomContextualCodecForField(fieldName: String, codec: ContextualFieldCodec<*>) {
		managedFields.stream()
			.filter { f -> f.fieldName == fieldName }
			.findFirst()
			.ifPresent { fieldData -> fieldData.setContextualCodec(codec) }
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

		private fun validateServerMethodDeclaration(clazz: Class<*>, method: Method, annotationName: String) {
			if (Modifier.isStatic(method.modifiers)) {
				throw IllegalArgumentException("$annotationName cannot target a static method: ${clazz.name}.${method.name}")
			}
		}

		private fun validateNormalizerSignature(clazz: Class<*>, field: Field, method: Method) {
			if (method.parameterCount != 1 || method.parameterTypes[0] != field.type || method.returnType != field.type) {
				throw IllegalArgumentException(
					"@ServerFieldNormalizer must have signature ${field.type.typeName} ${method.name}(${field.type.typeName}) for ${clazz.name}.${field.name}",
				)
			}
		}

		private fun validateServerListenerSignature(clazz: Class<*>, field: Field, method: Method) {
			if (
				method.returnType != Void.TYPE ||
				(method.parameterCount != 0 && !method.parameterTypes.contentEquals(arrayOf(field.type, field.type)))
			) {
				throw IllegalArgumentException(
					"@ServerFieldChangeListener must return void and accept no arguments or (${field.type.typeName}, ${field.type.typeName}) for ${clazz.name}.${field.name}",
				)
			}
		}

		private fun unreflectServerMethod(privateLookup: MethodHandles.Lookup, clazz: Class<*>, method: Method, annotationName: String): MethodHandle = try {
			privateLookup.unreflect(method)
		} catch (e: IllegalAccessException) {
			GTPM.LOGGER.error("Sync: Failed to acquire $annotationName method handle for {} {}", method.name, clazz.name, e)
			throw e
		}

		private fun validateUniqueServerUpdateComponentKeys(owner: Class<*>, fields: Set<FieldSyncData>) {
			val fieldsByKey = HashMap<ResourceLocation, FieldSyncData>()
			for (field in fields) {
				val previous = fieldsByKey.put(field.componentKey, field)
				if (previous != null) {
					throw IllegalArgumentException(
						"Duplicate server update component key ${field.componentKey} in ${owner.name}: " +
							"${describeServerUpdateField(previous)} conflicts with ${describeServerUpdateField(field)}",
					)
				}
			}
		}

		private fun describeServerUpdateField(field: FieldSyncData): String = "${field.handle.coordinateTypes().first().name}.${field.fieldName}"

		private fun checkDuplicateKey(keys: MutableSet<String>, key: String, owner: Class<*>, kind: String) {
			if (!keys.add(key)) {
				throw IllegalArgumentException("Duplicate $kind key in ${owner.name}: $key")
			}
		}
	}
}
