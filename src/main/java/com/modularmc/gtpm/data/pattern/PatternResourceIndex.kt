package com.modularmc.gtpm.data.pattern

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.data.pattern.binary.PatternBinaryCodec
import com.modularmc.gtpm.data.pattern.json.PatternJsonCodec

import net.minecraft.resources.Identifier
import net.neoforged.fml.jarcontents.JarContents
import net.neoforged.fml.jarcontents.JarResource

import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectSet

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

import kotlin.io.path.invariantSeparatorsPathString

/** A published mod file owns its key. A disk mirror is never scanned for definitions or promoted to a source. */
internal class PatternResourceIndex(private val roots: ObjectSet<JarContents>, private val mirror: Path, private val executor: Executor) {
	class Entry(val type: StructureDefinitionType, val source: String, val definition: PatternDefinition, val digest: ByteArray)

	data class Selection(val type: StructureDefinitionType? = null, val machine: Identifier? = null, val key: StructurePatternKey? = null) {
		fun includes(format: StructureDefinitionType, candidate: StructurePatternKey): Boolean = (type == null || format == type) && (machine == null || candidate.machineId == machine) && (key == null || candidate == key)
	}

	private data class Resource(val type: StructureDefinitionType, val source: String, val file: JarResource)

	fun load(previous: Object2ObjectMap<StructurePatternKey, Entry>, selection: Selection): Object2ObjectMap<StructurePatternKey, Entry> {
		val resources = Object2ObjectOpenHashMap<StructurePatternKey, Resource>()
		val entries = Object2ObjectOpenHashMap<StructurePatternKey, Entry>()
		for ((key, entry) in previous) {
			if (!selection.includes(entry.type, key)) entries[key] = entry
		}
		for (root in roots) {
			index(root, selection) { key, resource ->
				val conflict = entries[key]?.source ?: resources.putIfAbsent(key, resource)?.source
				check(conflict == null) { "Duplicate structure key '$key' in ${resource.source} and $conflict" }
			}
		}
		if (resources.isEmpty() && (selection.machine != null || selection.key != null)) {
			for ((key, entry) in previous) {
				if (selection.includes(entry.type, key)) removeMirror(key, entry)
			}
			error("Missing ${selection.type} structure definition for ${selection.key ?: selection.machine}")
		}

		// Finish all I/O before publication. Failed loads leave the previous definitions and matchers usable.
		val iterator = Object2ObjectMaps.fastIterator(resources)
		val tasks = Array(resources.size) {
			// Capture both values before advancing the reusable FastUtil entry.
			val (key, resource) = iterator.next()
			CompletableFuture.supplyAsync({ read(key, resource, previous[key]) }, executor)
		}
		CompletableFuture.allOf(*tasks).join()
		for (task in tasks) {
			val entry = task.join()
			entries[entry.definition.key] = entry
		}
		for ((key, entry) in previous) {
			if (entries[key]?.type != entry.type) removeMirror(key, entry)
		}
		return Object2ObjectMaps.unmodifiable(entries)
	}

	private fun index(root: JarContents, selection: Selection, accept: (StructurePatternKey, Resource) -> Unit) {
		val folder = Path.of("multiblock")
		if (selection.key != null && selection.type != null) {
			val path = selection.type.file(folder, selection.key).invariantSeparatorsPathString
			val file = root[path] ?: return
			accept(selection.key, Resource(selection.type, "${root.primaryPath}!/$path", file))
			return
		}
		val directory = if (selection.machine != null && selection.type != null) {
			selection.type.file(folder, StructurePatternKey.main(selection.machine)).parent
		} else {
			folder
		}
		root.visitContent(directory.invariantSeparatorsPathString) { path, file ->
			val relative = folder.relativize(Path.of(path))
			if (relative.nameCount < 3) return@visitContent
			val type = StructureDefinitionType.fromDirectoryName(relative.getName(1).toString()) ?: return@visitContent
			if ((selection.type != null && type != selection.type) || !type.matchesFileName(relative.fileName.toString())) return@visitContent
			val key = type.key(relative)
			// FML reuses the visitor's resource for the next entry. Decoding runs after traversal.
			if (selection.includes(type, key)) accept(key, Resource(type, "${root.primaryPath}!/$path", file.retain()))
		}
	}

	private fun read(key: StructurePatternKey, resource: Resource, previous: Entry?): Entry {
		val (type, source, file) = resource
		try {
			val bytes = PatternFiles.read(file, limit(type))
			val digest = digest(bytes)
			val unchanged = previous != null && previous.type == type && previous.digest.contentEquals(digest)
			val definition = if (unchanged) {
				previous.definition
			} else {
				when (type) {
					StructureDefinitionType.JSON -> PatternJsonCodec.decode(key, bytes)
					StructureDefinitionType.BINARY_ZSTD -> PatternBinaryCodec.decode(key, bytes)
				}
			}
			val target = type.file(mirror, key)
			if (!unchanged || !Files.isRegularFile(target, NOFOLLOW_LINKS)) {
				checkMirror(target, type, key)
				if (!Files.exists(target) || Files.size(target) != bytes.size.toLong() || !bytes.contentEquals(PatternFiles.read(target, limit(type)))) {
					PatternFiles.write(target, bytes)
				}
			}
			return Entry(type, source, definition, digest)
		} catch (e: IOException) {
			throw IOException("Failed to load structure $key at $source: ${e.message}", e)
		}
	}

	private fun removeMirror(key: StructurePatternKey, previous: Entry) {
		val target = previous.type.file(mirror, key)
		if (!Files.isRegularFile(target, NOFOLLOW_LINKS)) return
		checkMirror(target, previous.type, key)
		val limit = limit(previous.type)
		if (Files.size(target) in 1..limit.toLong() && previous.digest.contentEquals(digest(PatternFiles.read(target, limit)))) {
			Files.deleteIfExists(target)
		}
	}

	private fun checkMirror(target: Path, type: StructureDefinitionType, key: StructurePatternKey) {
		check(target.startsWith(mirror) && type.key(mirror.relativize(target)) == key) { "Invalid structure mirror for $key at $target" }
		var path = target
		while (true) {
			if (Files.exists(path, NOFOLLOW_LINKS)) {
				val valid = if (path == target) Files.isRegularFile(path, NOFOLLOW_LINKS) else Files.isDirectory(path, NOFOLLOW_LINKS)
				check(valid && !Files.isSymbolicLink(path)) { "Unsafe structure mirror path at $path" }
			}
			if (path == mirror) break
			path = path.parent
		}
	}

	private fun limit(type: StructureDefinitionType): Int = if (type == StructureDefinitionType.JSON) PatternFiles.MAX_BYTES else PatternBinaryCodec.maxFileBytes

	private fun digest(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}
