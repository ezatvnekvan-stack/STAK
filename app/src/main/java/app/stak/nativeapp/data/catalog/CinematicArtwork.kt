package app.stak.nativeapp.data.catalog
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

import com.google.gson.JsonObject
import app.stak.nativeapp.data.Episode
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.net.number
import app.stak.nativeapp.data.net.objects
import app.stak.nativeapp.data.net.text

/** Cinematic surfaces use independent artwork; never replace the catalogue/grid poster.
 * A neutral language tag is the provider's best textless hint, not OCR verification.
 */
internal object CinematicArtwork {
    fun original(url: String?): String? = url?.replace(
        Regex("^https://image\\.tmdb\\.org/t/p/(?:w\\d+|h\\d+|original)/"),
        "https://image.tmdb.org/t/p/original/")

    private fun best(rows: List<JsonObject>): JsonObject? = rows
        .filter { it.text("file_path")?.startsWith('/') == true }
        .maxWithOrNull(compareBy<JsonObject>(
            { (it.number("width") ?: 0.0) * (it.number("height") ?: 0.0) },
            { it.number("vote_average") ?: 0.0 }, { it.number("vote_count") ?: 0.0 }))

    private fun image(row: JsonObject?): String? = row?.text("file_path")?.let {
        "https://image.tmdb.org/t/p/original$it"
    }

    data class Choice(val url: String?, val textless: Boolean)

    fun choose(images: JsonObject?, fallback: String?): Choice {
        // Portrait art suits the tall Home/Details canvas without enlarging a landscape thumbnail.
        val posters = images?.objects("posters").orEmpty()
        val backdrops = images?.objects("backdrops").orEmpty()
        image(best(posters.filter { it.text("iso_639_1").isNullOrBlank() }))?.let { return Choice(it, true) }
        image(best(backdrops.filter { it.text("iso_639_1").isNullOrBlank() }))?.let { return Choice(it, true) }
        image(best(posters.filter { it.text("iso_639_1") == "en" }))?.let { return Choice(it, false) }
        image(best(posters))?.let { return Choice(it, false) }
        image(best(backdrops))?.let { return Choice(it, false) }
        return Choice(original(fallback), false)
    }

    fun logo(images: JsonObject?, fallback: String? = null): String? {
        // Deprecated: the hero, Details and Continue cards use a clean metahub wordmark; this
        // lockup-preferring helper stays only for older call sites.
        val logos = images?.objects("logos").orEmpty()
        val english = logos.filter { it.text("iso_639_1") == "en" }
        val neutral = logos.filter { it.text("iso_639_1").isNullOrBlank() }
        fun ratio(row: JsonObject): Double {
            val height = row.number("height") ?: 0.0
            val width = row.number("width") ?: 0.0
            return if (height > 0) width / height else 0.0
        }
        fun clean(group: List<JsonObject>) = group.filter { ratio(it) >= 2.5 }
        fun lockup(group: List<JsonObject>) = group.filter { ratio(it) in 1.1..3.0 }
        fun bestOf(group: List<JsonObject>) = best(group)
        return image(bestOf(lockup(english))) ?: image(bestOf(lockup(neutral)))
            ?: image(bestOf(clean(english))) ?: image(bestOf(clean(neutral)))
            ?: image(bestOf(english)) ?: image(bestOf(neutral)) ?: original(fallback)
    }

    /** Cinemeta's metahub wordmark, used only when TMDb has no logo at all. */
    fun metahubLogo(imdbId: String?): String? {
        val id = imdbId?.trim()?.takeIf { it.matches(Regex("tt\\d{6,}")) } ?: return null
        return "https://images.metahub.space/logo/medium/$id/img"
    }

    fun englishBackdrop(images: JsonObject?): String? = image(best(
        images?.objects("backdrops").orEmpty().filter { it.text("iso_639_1") == "en" }))

    /** Prefer a compact horizontal title over a stacked studio/title lockup when available.
     * Dimensions are a layout hint, not a guarantee that an image has no provider branding. */
    fun continueLogo(images: JsonObject?,fallback:String?):String? {
        val rows=images?.objects("logos").orEmpty()
        val english=rows.filter{it.text("iso_639_1")=="en"}
        val neutral=rows.filter{it.text("iso_639_1").isNullOrBlank()}
        fun compact(group:List<JsonObject>)=group.filter{
            val height=it.number("height")?:0.0
            height>0&&(it.number("width")?:0.0)/height>=3.0
        }
        return image(best(compact(english)))?:image(best(english))
            ?:image(best(compact(neutral)))?:image(best(neutral))?:original(fallback)
    }

    fun neutralBackdrop(images: JsonObject?,fallback: String?): String? = image(best(
        images?.objects("backdrops").orEmpty().filter { it.text("iso_639_1").isNullOrBlank() })) ?: original(fallback)
}

internal data class ContinueArtwork(val image:String?,val logo:String?=null,val embeddedTitle:Boolean=false)

/** Keep an episode's own still, using its parent backdrop only as an image-error fallback. */
internal val MediaItem.continueBackground: String?
    get() {
        val image=CinematicArtwork.original(background ?: poster)
        val url=image?.toHttpUrlOrNull() ?: return image
        val parts=url.pathSegments
        val index=parts.indexOfLast{it.equals("Items",ignoreCase=true)}
        if(index<0||jellyfinId==null||parts.getOrNull(index+1)!=jellyfinId||parts.getOrNull(index+2)!="Images")return image
        return url.newBuilder().apply{listOf("maxWidth","maxHeight","width","height","quality").forEach{removeAllQueryParameters(it)}}.build().toString()
    }

internal val MediaItem.continueImageFallback: String?
    get() {
        val image = continueBackground
        val parent = jellyfinSeriesId?.takeIf { isSeries && it.matches(Regex("[A-Za-z0-9-]+")) }
            ?: return poster?.takeIf { it != image }
        val url = image?.toHttpUrlOrNull() ?: return poster?.takeIf { it != image }
        val parts = url.pathSegments
        val index = parts.indexOfLast { it.equals("Items", ignoreCase = true) }
        if (index < 0 || parts.getOrNull(index + 1) != jellyfinId ||
            parts.drop(index + 2) != listOf("Images", "Primary")) return poster?.takeIf { it != image }
        return url.newBuilder().setPathSegment(index + 1, parent)
            .setPathSegment(index + 3, "Backdrop").addPathSegment("0")
            .apply { listOf("maxWidth", "maxHeight", "width", "height", "quality", "tag")
                .forEach { removeAllQueryParameters(it) } }.build().toString()
    }

/** Never reuse a resized TMDb cache entry on a cinematic surface. */
internal val MediaItem.cinematicImage: String?
    get() = CinematicArtwork.original(cinematicArtwork ?: background ?: poster)

internal val MediaItem.cinematicImageFallback: String?
    get() = CinematicArtwork.original(background ?: poster)?.takeIf { it != cinematicImage }
