package com.modularmc.gtpm.api.sync_system.managed

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.sync_system.ContextualFieldCodec
import com.modularmc.gtpm.api.sync_system.FieldCodecs
import com.modularmc.gtpm.api.sync_system.SyncDataHolder
import com.modularmc.gtpm.api.sync_system.SyncFieldData
import com.modularmc.gtpm.api.sync_system.rpc.ManagedRPC
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethodMeta
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender

import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.ChunkPos
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.network.PacketDistributor

import com.mojang.serialization.Codec
import org.jetbrains.annotations.Nullable

/**
 * Represents a class with fields that have sync annotations. <br></br>
 * Differs from [ISyncAnnotated] in that more control is provided over syncing. <br></br>
 * An [ISyncManaged] class manages the sync status of itself and its fields,
 * while a [ISyncAnnotated] must be managed by a field in an [ISyncManaged] class.
 *
 *
 * A field of type `T` can be marked with sync annotations if:
 * <ul>
 * <li>`T` is primitive</li>
 * <li>`T` has a [com.modularmc.gtpm.api.sync_system.FieldCodecs] codec registered</li>
 * <li>`T` is an [ISyncManaged] or [ISyncAnnotated] class</li>
 * </ul>
 *
 * @see com.modularmc.gtpm.api.sync_system.SyncDataHolder
 * @see ISyncAnnotated
 */
interface ISyncManaged {
	fun getSyncDataHolder(): SyncDataHolder

	/** Root storage follows the same parent chain as dirty propagation and field synchronization. */
	fun getRootStorage(): SyncDataHolder = getParentSyncObject()?.getRootStorage() ?: getSyncDataHolder()

	/** Network roots supply the transport; addon roots override this factory without a central type list. */
	fun createRPCPacket(data: ManagedRPC): CustomPacketPayload = requireNotNull(getParentSyncObject()) { "Managed object has no RPC transport" }.createRPCPacket(data)

	fun getServerLevel(): ServerLevel = requireNotNull(getParentSyncObject()).getServerLevel()

	fun getTrackingPos(): ChunkPos = requireNotNull(getParentSyncObject()).getTrackingPos()

	private fun call(methodName: String, args: Array<out Any>): ManagedRPC {
		val index = getRootStorage().getManaged().indexOfFirst { it === this }
		require(index >= 0) { "No such RPC managed object: $methodName" }
		val method = RPCMethodMeta.getMethods(javaClass).getValue(methodName)
		return ManagedRPC(index, methodName, method.arguments(args))
	}

	/** Invokes a server method on this object through its owning root. */
	fun rpcToServer(methodName: String, vararg args: Any) = ClientPacketDistributor.sendToServer(createRPCPacket(call(methodName, args)))

	/** Sends a client method to one player on the server game thread. */
	fun rpcToPlayer(player: ServerPlayer, methodName: String, vararg args: Any) = PacketDistributor.sendToPlayer(player, createRPCPacket(call(methodName, args)))

	/** Sends a client method to every player tracking this object's block. */
	fun rpcToTracking(methodName: String, vararg args: Any) = PacketDistributor.sendToPlayersTrackingChunk(getServerLevel(), getTrackingPos(), createRPCPacket(call(methodName, args)))

	fun handleRPCPacket(sender: RPCSender, call: ManagedRPC) {
		val managed = getRootStorage().getManaged().getOrNull(call.index) ?: return
		try {
			RPCMethodMeta.getMethods(managed.javaClass).getValue(call.name).invoke(managed, sender, call.arguments)
		} catch (exception: Exception) {
			GTPM.LOGGER.error("RPC {} on {} from {} failed", call.name, this, sender, exception)
		}
	}

	/**
	 * Gets the parent sync object of this sync object
	 *
	 * @return The parent sync object, can only return null if this object does not have a parent sync object and both
	 * [scheduleRenderUpdate] and [markAsChanged] are overriden
	 */
	@Nullable
	fun getParentSyncObject(): ISyncManaged?

	/**
	 * Reports a committed content or network change on the owning game thread.
	 * Notifications reach the root without forcing a field into the next delta. Detached children
	 * have no parent and will be captured when attached.
	 */
	fun onFieldWrite(sync: Boolean, persist: Boolean) {
		val parent = getParentSyncObject() ?: return
		if (sync) getSyncDataHolder().requested = true
		parent.onFieldWrite(sync, persist)
	}

	/**
	 * Function called when a synced field requests a rerender
	 */
	fun scheduleRenderUpdate() {
		getParentSyncObject()?.scheduleRenderUpdate()
	}

	/**
	 * Function called to notify the server that this object has been updated and must be synced to clients
	 */
	fun markAsChanged() {
		val parent = getParentSyncObject() ?: return
		getSyncDataHolder().requested = true
		parent.markAsChanged()
	}

	companion object {
		val CODEC: ContextualFieldCodec<ISyncManaged> = object : ContextualFieldCodec<ISyncManaged> {
			override fun savedValue(value: ISyncManaged): Any? = value.getSyncDataHolder().savedValues()

			override fun codec(context: ContextualFieldCodec.Context<ISyncManaged>): Codec<ISyncManaged> = SyncFieldData.CODEC.xmap(
				{ data ->
					val value = context.currentValue ?: FieldCodecs.create(requireNotNull(context.type.classValue)) as ISyncManaged
					value.getSyncDataHolder().deserializeFieldData(context.lookup, data, context.isClientSync, true, context.isClientFullSyncUpdate, false)
					value
				},
				{ value ->
					if (context.isClientSync && context.readOnly) {
						value.getSyncDataHolder().getClientData(context.lookup)
					} else {
						value.getSyncDataHolder().serializeToFieldData(context.lookup, context.isClientSync, context.isClientFullSyncUpdate)
					}
				},
			)
		}

		init {
			FieldCodecs.registerContextual(ISyncManaged::class.java, CODEC)
		}
	}
}
