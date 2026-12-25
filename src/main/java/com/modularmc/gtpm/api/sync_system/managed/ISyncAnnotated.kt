package com.modularmc.gtpm.api.sync_system.managed

/**
 * A value owned by a managed field. The codec created by FieldCodecs.createCodec uses its saved
 * fields and updates mutable containers in place on the caller's thread. Missing keys keep the
 * factory defaults. Only the owning managed object participates in synchronization and callbacks.
 */
interface ISyncAnnotated
