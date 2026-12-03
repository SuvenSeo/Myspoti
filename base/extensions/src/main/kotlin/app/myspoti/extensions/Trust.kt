package app.myspoti.extensions

/**
 * How much the store can vouch for a package, decided only by where it was listed.
 *
 * - [VERIFIED]: the owner-published index names the extension in its `verified` list (one pull
 *   request per extension, the package's hash in the same signed-by-the-repository listing).
 * - [COMMUNITY]: listed in the owner-published index without that line, or found on GitHub by the
 *   topic search: a real author's release, read by the app, checked by nobody.
 * - [UNREVIEWED]: any other repository the user added themselves. Its index is not the owner's,
 *   so nothing in it can vouch for anything.
 *
 * This is a label for the install prompt, never a grant: every tier gets the same install prompt,
 * the same actions checked against the same manifest, and the same "install at your own risk" box.
 */
enum class Trust { VERIFIED, COMMUNITY, UNREVIEWED }

object TrustTiers {
    /**
     * [indexUrl] is the repository the entry came from: [Catalog.OFFICIAL] for the owner's list,
     * [Discovery.SOURCE] for the GitHub topic search (rated by other people, never reviewed).
     */
    fun of(indexUrl: String, id: String, catalog: Catalog?): Trust = when {
        indexUrl == Discovery.SOURCE -> Trust.COMMUNITY
        indexUrl != Catalog.OFFICIAL -> Trust.UNREVIEWED
        catalog?.verified?.contains(id) == true -> Trust.VERIFIED
        else -> Trust.COMMUNITY
    }
}
