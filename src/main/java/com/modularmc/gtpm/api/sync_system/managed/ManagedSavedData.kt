package com.modularmc.gtpm.api.sync_system.managed

import com.modularmc.gtpm.api.sync_system.FieldCodecs

import net.minecraft.resources.Identifier
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType

import java.util.function.Supplier

/** Server-owned saved fields use the same serialization as other annotated values. */
abstract class ManagedSavedData :
	SavedData(),
	ISyncAnnotated {
	companion object {
		@JvmStatic
		protected fun <T : ManagedSavedData> savedType(id: Identifier, factory: Supplier<T>): SavedDataType<T> =
			SavedDataType(id, factory, FieldCodecs.createCodec(factory))

		/** The factory receives the dimension that owns this storage. */
		@JvmStatic
		protected fun <T : ManagedSavedData> levelType(id: Identifier, factory: SavedDataType.Factory<T>): SavedDataType<T> =
			SavedDataType(id, factory) { level -> FieldCodecs.createCodec { factory.create(level) } }
	}
}
