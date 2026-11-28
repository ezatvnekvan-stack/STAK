package app.stak.nativeapp.data
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.catalog.completionFor
import app.stak.nativeapp.data.catalog.correctedQuery
import app.stak.nativeapp.data.catalog.providerSearchQuery
import app.stak.nativeapp.data.catalog.rankedSearch
import app.stak.nativeapp.data.catalog.SearchIndex
import app.stak.nativeapp.data.catalog.searchScore
class SmartSearchTest {
    @Test fun accentPunctuationAndWordPrefixesMatch(){
        val item=MediaItem("1",name="Árvíztűrő: Spider-Man",year="2026")
        assertTrue(searchScore(item,"arvizturo spider man")>0)
        assertTrue(searchScore(item,"spid arviz")>0)
        assertEquals(0,searchScore(item,"unrelated"))
    }
    @Test fun oneCharacterTyposMatchButShortNoiseDoesNot(){
        val item=MediaItem("1",name="Carrie")
        assertTrue(searchScore(item,"carie")>0)
        assertEquals(0,searchScore(item,"cat"))
        assertEquals(0,searchScore(item,"borre"))
    }
    @Test fun yearAndImdbUrlsDisambiguateRemakes(){
        val old=MediaItem("1","tt0074285",name="Carrie",year="1976")
        val new=MediaItem("2",name="Carrie",year="2013")
        assertEquals(listOf(new),rankedSearch(listOf(old,new),"Carrie (2013)"))
        assertEquals("tt0074285",providerSearchQuery("https://www.imdb.com/title/tt0074285/?ref_=a"))
        assertEquals(1000,searchScore(old,"tt0074285"))
    }
    @Test fun titleNumbersAndNonLatinNamesRemainSearchable(){
        assertTrue(searchScore(MediaItem("1",name="Blade Runner 2049",year="2017"),"Blade Runner 2049")>0)
        assertTrue(searchScore(MediaItem("2",name="進撃の巨人"),"進撃")>0)
    }
    @Test fun exactTitlesWinAndProviderMatchesKeepStableOrder(){
        val similar=MediaItem("1",name="Carrie Returns");val exact=MediaItem("2",name="Carrie");val other=MediaItem("3",name="Other")
        assertEquals(listOf(exact,similar),rankedSearch(listOf(similar,exact,other),"Carrie"))
        assertEquals(listOf(exact,similar,other),rankedSearch(listOf(similar,exact,other),"Carrie",true))
    }

    @Test fun transpositionsAndTwoEditsMatchLongTokens(){
        val item=MediaItem("1",name="Severance")
        assertTrue(searchScore(item,"severence")>0)
        assertTrue(searchScore(item,"sevreance")>0)
        assertTrue(searchScore(item,"severanse")>0)
        assertEquals(0,searchScore(item,"unrelatedtokens"))
    }
    @Test fun completionUsesAUniqueLocalPrefix(){
        SearchIndex.update(listOf(MediaItem("zz-complete",name="Zyxwv Severance")))
        assertEquals("Zyxwv Severance",completionFor("zyxwv sev"))
        assertNull(completionFor("qqq"))
    }
    @Test fun aTypoGetsASilentCorrectionFromTheIndex(){
        SearchIndex.update(listOf(MediaItem("zz-correct",name="Zyxwv Severance")))
        assertEquals("Zyxwv Severance",correctedQuery("zyxwv severence"))
        assertNull(correctedQuery("zyxwv sev"))
    }
    @Test fun libraryTitlesRankFirstAtEqualTextScore(){
        val library=MediaItem("zz-lib-a",name="Qwerty Film")
        val remote=MediaItem("zz-lib-b",name="Qwerty Film")
        SearchIndex.updateLibrary(listOf(library))
        assertEquals(library.id,rankedSearch(listOf(remote,library),"qwerty film").first().id)
    }
}
