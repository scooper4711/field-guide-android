package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryQuery
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.GameSystem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * A `Snapshot` as the text the system keeps for the app. The system limits how much that may be, so only the
 * entries left last are kept.
 */
internal object SnapshotText {
    const val KEPT_VISITS = 50

    fun write(snapshot: Snapshot): String = buildJsonObject {
        put("system", snapshot.system.id)
        put("category", snapshot.category?.id)
        put("isListOpen", snapshot.isListOpen)
        putJsonObject("query") { write(snapshot.query) }
        putJsonObject("search") {
            put("isOpen", snapshot.search.isOpen)
            put("text", snapshot.search.text)
            put("searchesText", snapshot.search.searchesText)
        }
        putJsonArray("visits") { snapshot.visits.takeLast(KEPT_VISITS).forEach { add(visit(it)) } }
    }.toString()

    /**
     * The snapshot `text` holds; null when it holds none this version can read, as after an update that changed
     * what is kept. The app then starts as on any launch, which is all that can be done about it.
     */
    fun read(text: String): Snapshot? = try {
        snapshot(Json.parseToJsonElement(text).jsonObject)
    } catch (_: IllegalArgumentException) {
        // Text that isn't JSON, or a value of another kind than expected.
        null
    } catch (_: NoSuchElementException) {
        // A value that isn't there.
        null
    }

    private fun JsonObjectBuilder.write(query: EntryQuery) {
        put("text", query.text)
        put("searchesText", query.searchesText)
        put("minimumLevel", query.minimumLevel)
        put("maximumLevel", query.maximumLevel)
        put("sort", query.sort.name)
        putJsonObject("chosen") {
            query.chosen.forEach { (facet, values) -> put(facet.id, JsonArray(values.map(::JsonPrimitive))) }
        }
        putJsonObject("matchAll") { query.matchAll.forEach { (facet, all) -> put(facet.id, all) } }
    }

    private fun visit(visit: EntryNavigator.Visit): JsonObject = buildJsonObject {
        put("id", visit.id)
        put("tab", visit.tab?.name)
        put("anchor", visit.anchor)
        put("scroll", visit.scroll)
    }

    private fun snapshot(saved: JsonObject): Snapshot {
        val search = saved.getValue("search").jsonObject
        return Snapshot(
            system = requireNotNull(GameSystem.of(saved.text("system"))),
            category = saved.textOrNull("category")?.let(EntryCategory::of),
            isListOpen = saved.flag("isListOpen"),
            query = query(saved.getValue("query").jsonObject),
            search = SearchState(search.flag("isOpen"), search.text("text"), search.flag("searchesText")),
            visits = saved.getValue("visits").jsonArray.map { visit(it.jsonObject) },
        )
    }

    private fun query(saved: JsonObject) = EntryQuery(
        text = saved.text("text"),
        searchesText = saved.flag("searchesText"),
        minimumLevel = saved.getValue("minimumLevel").jsonPrimitive.intOrNull,
        maximumLevel = saved.getValue("maximumLevel").jsonPrimitive.intOrNull,
        chosen = byFacet(saved.getValue("chosen").jsonObject) { values ->
            values.jsonArray.map { it.jsonPrimitive.content }.toSet()
        },
        matchAll = byFacet(saved.getValue("matchAll").jsonObject, ::flag),
        sort = EntryQuery.Sort.valueOf(saved.text("sort")),
    )

    private fun <Value> byFacet(saved: JsonObject, value: (JsonElement) -> Value): Map<Facet, Value> =
        saved.entries.associate { (id, element) -> requireNotNull(Facet.of(id)) to value(element) }

    private fun visit(saved: JsonObject) = EntryNavigator.Visit(
        id = saved.text("id"),
        tab = saved.textOrNull("tab")?.let(EntryTab::valueOf),
        anchor = saved.text("anchor"),
        scroll = saved.getValue("scroll").jsonPrimitive.int,
    )

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    private fun JsonObject.textOrNull(key: String): String? = getValue(key).jsonPrimitive.contentOrNull

    private fun JsonObject.flag(key: String): Boolean = flag(getValue(key))

    /** The library's own `boolean` fails in a way `read` doesn't expect, so it isn't used. */
    private fun flag(value: JsonElement): Boolean =
        requireNotNull(value.jsonPrimitive.booleanOrNull) { "Reading a saved screen: $value isn't true or false" }
}
