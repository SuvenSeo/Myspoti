package app.myspoti.spotify

import app.myspoti.api.ArtistRef
import app.myspoti.api.CreditRole
import kotlinx.serialization.json.JsonElement

/** One row of `creditsTrait.contributors.items`, read before grouping. */
internal data class CreditItem(val name: String, val role: String, val group: String, val uri: String)

/**
 * The credits card's grouping: one entry per role, people in the order the server listed them,
 * the same person named twice under one role once. Spotify's role strings are localised, and a
 * contributor's own `role` ("Piano") is finer than its group ("Musicians"), so the role string is
 * kept as written and the group is only the fallback when the server sent no role.
 */
internal object CreditsGrouping {
    const val OTHER = "Other"

    fun group(items: List<CreditItem>): List<CreditRole> {
        val byRole = LinkedHashMap<String, LinkedHashSet<ArtistRef>>()
        for (item in items) {
            val name = item.name.trim()
            if (name.isBlank()) continue
            val role = item.role.trim().ifBlank { item.group.trim() }.ifBlank { OTHER }
            byRole.getOrPut(role) { LinkedHashSet() } += ArtistRef(item.uri.trim(), name)
        }
        return byRole.map { (role, people) -> CreditRole(role, people.toList()) }
    }
}

/** [json] is the whole `queryTrackCreditsGroupedModal` answer. */
internal fun creditsFrom(json: JsonElement): List<CreditRole> =
    CreditsGrouping.group(
        json.list("data.trackUnion.creditsTrait.contributors.items").map { c ->
            CreditItem(
                name = c.str("name") ?: "",
                role = c.str("role") ?: "",
                group = c.str("roleGroup.name") ?: "",
                uri = c.str("uri") ?: "",
            )
        },
    )
