package com.modularmc.gtpm.data.lang

import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE

import com.modularmc.registrate.localization.MinecraftLocale.ZH_CN
import com.modularmc.registrate.localization.TranslationKey
import com.modularmc.registrate.localization.annotation.TransPrefix

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModList
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.data.event.GatherDataEvent

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import org.objectweb.asm.Type

import java.lang.annotation.ElementType
import java.util.Locale

/** Declares text for an enum entry under its class's [TransPrefix.namePrefix]. */
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FIELD)
internal annotation class EnumText(val source: String, val zhCN: String)

internal fun enumKey(prefix: String, name: String) = "$prefix.${name.lowercase(Locale.ROOT)}"

@EventBusSubscriber(modid = GTPM.MOD_ID)
internal object EnumTranslations {
	@JvmStatic
	@SubscribeEvent
	fun gather(event: GatherDataEvent) {
		if (!event.includeClient() || GTPM.MOD_ID !in event.mods) return
		val scan = ModList.get().getModFileById(GTPM.MOD_ID).file.scanResult
		val prefixes = Object2ObjectOpenHashMap<Type, String>()
		for ((val clazz, val annotationData) in scan.getAnnotatedBy(TransPrefix::class.java, ElementType.TYPE)) {
			val prefix = annotationData[TransPrefix::namePrefix.name] as? String ?: continue
			prefixes[clazz] = prefix
		}
		for ((val clazz, val memberName, val annotationData) in scan.getAnnotatedBy(EnumText::class.java, ElementType.FIELD)) {
			val prefix = prefixes[clazz]
			check(!prefix.isNullOrBlank()) { "Missing @TransPrefix(namePrefix) on ${clazz.className}" }
			REGISTRATE.addLocalization(TranslationKey(REGISTRATE.modid, enumKey(prefix, memberName))) {
				it.source(annotationData.getValue(EnumText::source.name) as String).translation(ZH_CN, annotationData.getValue(EnumText::zhCN.name) as String)
			}
		}
	}
}
