package app.stak.nativeapp.data.net
import retrofit2.http.GET
import retrofit2.http.Query
import app.stak.nativeapp.data.SearchResponse
import app.stak.nativeapp.data.WatchlistDto

interface ApiService {

    @GET("metadata/search")
    suspend fun search(
        @Query("q") q: String,
        @Query("type") type: String? = null,
        @Query("page") page: Int = 1
    ): SearchResponse

    @GET("meta/certification")
    suspend fun certification(
        @Query("imdb_id") imdbId: String,
        @Query("type") type: String
    ): CertificationDto

    @GET("watchlist")
    suspend fun watchlist(): WatchlistDto

    @GET("account")
    suspend fun account(): AccountDto
}

data class LogoDto(val logo: String? = null)
data class CertificationDto(val certification: String? = null)
data class TrackingTitleDto(
    val progress: Double? = null,
    val played: Boolean? = null,
    val videos: List<TrackingVideoDto> = emptyList()
)
data class TrackingVideoDto(
    val season: Int? = null,
    val episode: Int? = null,
    val progress: Double? = null,
    val played: Boolean? = null
)
data class JellyfinConfigDto(val connected: Boolean = false)
data class WatchlistBody(
    val imdb_id: String,
    val type: String,
    val name: String,
    val year: String? = null,
    val poster: String? = null
)
data class AccountDto(
    val name: String? = null,
    val plan: String? = null,
    val connected: Boolean = false
)
