package app.stak.nativeapp.data

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.catalog.CinematicArtwork
import app.stak.nativeapp.data.library.filterJellyfinLibrary
import app.stak.nativeapp.data.library.LibraryFilters
import app.stak.nativeapp.data.net.DirectCatalog
import app.stak.nativeapp.data.catalog.ContinueArtwork
import app.stak.nativeapp.data.catalog.continueImageFallback

class ContinueArtworkTest {
    private fun json(s:String)=JsonParser.parseString(s).asJsonObject
    @Test fun textlessBackdropWinsOverEnglishAndProgressRemainsUnchanged()=runBlocking{
        val item=MediaItem("tmdb:42",name="Film",progress=.42f,positionMs=1000,durationMs=2000)
        val catalog=DirectCatalog({"fixture"}){_,params,_->
            assertEquals("en,null",params["include_image_language"])
            json("""{"images":{"backdrops":[{"file_path":"/neutral.jpg","width":8000,"height":4500},{"file_path":"/small-en.jpg","iso_639_1":"en","width":1920,"height":1080},{"file_path":"/large-en.jpg","iso_639_1":"en","width":3840,"height":2160}]}}""")
        }
        val art=catalog.continueArtwork(item)
        assertFalse(art.embeddedTitle);assertEquals("https://image.tmdb.org/t/p/original/neutral.jpg",art.image)
        assertEquals(.42f,item.progress);assertEquals(1000L,item.positionMs)
    }
    @Test fun movieReceivesARealOriginalResolutionLogo()=runBlocking{
        val c=DirectCatalog({"fixture"}){_,_,_->json("""{"external_ids":{"imdb_id":"tt1234567"},"images":{"backdrops":[{"file_path":"/neutral.jpg","width":3840,"height":2160}],"logos":[{"file_path":"/logo.png","iso_639_1":"en"}]}}""")}
        val art=c.continueArtwork(MediaItem("tmdb:42",name="Film"))
        assertFalse(art.embeddedTitle);assertTrue(art.image!!.endsWith("/original/neutral.jpg"));assertEquals("https://images.metahub.space/logo/medium/tt1234567/img",art.logo)
    }
    @Test fun missingKeyNeverMakesNetworkRequests()=runBlocking{
        val c=DirectCatalog({""}){_,_,_->error("No request expected")}
        assertEquals("existing",c.continueArtwork(MediaItem("tt1234567",name="Film",background="existing")).image)
    }
    @Test fun episodeUsesTheShowBackdropAndKeepsTheStillAsFallback()=runBlocking{
        val row=MediaItem("jellyfin:show-42",name="Show",type="series",jellyfinId="episode-9",jellyfinSeriesId="show-42",
            background="https://fixture.invalid/jellyfin/Items/episode-9/Images/Primary?maxWidth=780&tag=episode-tag",season=2,episode=3,positionMs=1200)
        val catalog=DirectCatalog({""}){_,_,_->error("No public request expected")}
        val art=catalog.continueArtwork(row)
        assertEquals("https://fixture.invalid/jellyfin/Items/show-42/Images/Backdrop/0",art.image)
        assertNull(art.logo)
        assertEquals("https://fixture.invalid/jellyfin/Items/show-42/Images/Backdrop/0",row.continueImageFallback)
        assertEquals("episode-9",row.jellyfinId);assertEquals(1200L,row.positionMs)
    }
    @Test fun explicitParentSuppliesTheBackdropAndACleanTitleLogo()=runBlocking{
        val row=MediaItem("jellyfin:show-42",name="Show",type="series",jellyfinId="episode-9",jellyfinSeriesId="show-42",season=2,episode=3,background="episode-still")
        val catalog=DirectCatalog({"fixture"}){url,_,_->
            assertTrue(url.endsWith("/tv/42"))
            json("""{"images":{"backdrops":[{"file_path":"/not-the-episode.jpg"}],"logos":[{"file_path":"/logo.png","iso_639_1":"en","width":1000,"height":200}]}}""")
        }
        var parentCalls=0
        val art=catalog.continueArtwork(row){id->
            parentCalls++;assertEquals("show-42",id)
            MediaItem("jellyfin:show-42",name="Show",type="series",jellyfinId=id,jellyfinProviderKeys=listOf("tmdb:42"))
        }
        assertEquals(1,parentCalls);assertEquals("https://image.tmdb.org/t/p/original/not-the-episode.jpg",art.image)
        assertNull(art.logo)
        assertNull(row.imdbId);assertEquals(3,row.episode);assertEquals("episode-9",row.jellyfinId)
    }
    @Test fun mismatchedParentCannotSupplyAnotherShowsLogo()=runBlocking{
        val catalog=DirectCatalog({"fixture"}){_,_,_->error("Mismatched parent must not reach TMDb")}
        val row=MediaItem("jellyfin:show-42",name="Show",type="series",jellyfinSeriesId="show-42",background="still")
        val art=catalog.continueArtwork(row){MediaItem("jellyfin:other",name="Other",type="series",jellyfinId="other",jellyfinProviderKeys=listOf("tmdb:99"))}
        assertEquals("still",art.image);assertNull(art.logo)
    }
    @Test fun compactContinueLogoStaysCompactWhileDetailsPrefersTheLockup(){
        val images=json("""{"logos":[{"file_path":"/stacked.png","iso_639_1":"en","width":2000,"height":1000},{"file_path":"/title.png","iso_639_1":"en","width":1200,"height":200},{"file_path":"/french.png","iso_639_1":"fr","width":3000,"height":200}]}""")
        assertEquals("https://image.tmdb.org/t/p/original/title.png",CinematicArtwork.continueLogo(images,null))
        assertEquals("https://image.tmdb.org/t/p/original/stacked.png",CinematicArtwork.logo(images))
    }
    @Test fun missingEpisodeArtDoesNotInventAnotherEpisodesStill()=runBlocking{
        val row=MediaItem("jellyfin:show-42",name="Show",type="series",jellyfinId="episode-9",jellyfinSeriesId="show-42",background="existing")
        val catalog=DirectCatalog({"fixture"}){_,_,_->error("Unrelated identity must not reach public provider")}
        assertEquals("existing",catalog.continueArtwork(row).image)
    }
    @Test fun conflictingIdentityCannotReceiveAnotherTitlesArtwork()=runBlocking{
        val c=DirectCatalog({"fixture"}){url,_,_->if(url.contains("/find/"))json("""{"movie_results":[{"id":42}]}""")else json("""{"external_ids":{"imdb_id":"tt7654321"},"images":{"backdrops":[{"file_path":"/wrong.jpg","iso_639_1":"en"}]}}""")}
        val result=c.continueArtwork(MediaItem("tt1234567",imdbId="tt1234567",name="Film",background="existing"))
        assertEquals("existing",result.image);assertFalse(result.embeddedTitle)
    }
    @Test fun reverseAlphabeticalLibrarySortRetainsSearchAndStableIdentity(){
        val items=listOf(MediaItem("a",name="Álpha"),MediaItem("z",name="Zulu"),MediaItem("b",name="Beta"))
        assertEquals(listOf("z","b","a"),filterJellyfinLibrary(items,LibraryFilters(sort="name_desc")).map{it.id})
        assertEquals(listOf("b"),filterJellyfinLibrary(items,LibraryFilters(query="beta",sort="name_desc")).map{it.id})
    }
}
