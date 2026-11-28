package app.stak.nativeapp

import app.stak.nativeapp.data.*
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.MediaItem
import app.stak.nativeapp.data.rules.WatcherCodec
import app.stak.nativeapp.data.rules.WatchModes
import app.stak.nativeapp.data.settings.QualityChoice
import app.stak.nativeapp.data.settings.QualityPresets
import app.stak.nativeapp.data.settings.summary
import app.stak.nativeapp.data.settings.warnings
import app.stak.nativeapp.data.settings.toRule

class QualitySettingsTest {
    private fun movie()=MediaItem(id="tt1234567",imdbId="tt1234567",type="movie",name="A Movie")

    @Test fun theDefaultChoicePrefersDynamicRangeWithoutBlockingSdr(){
        val choice=QualityChoice()
        assertEquals(WatchModes.MODE_PREFERRED,choice.hdr)
        assertEquals(WatchModes.MODE_PREFERRED,choice.dv)
        val summary=choice.summary("movie")
        assertTrue(summary,summary.contains("4K preferred"))
        assertTrue(summary,summary.contains("DV > HDR > SDR preferred"))
        assertTrue(summary,summary.contains("1080p after 3 days"))
        assertFalse(choice.warnings().any{it.contains("rejects most releases")})
    }

    @Test fun presetsAreRecognisedAndKeepTheScope(){
        assertEquals("4K first",QualityPresets.nameFor(QualityChoice()))
        val scoped=QualityChoice(allSeasons=false,seasons=setOf(2,3),includeSpecials=true)
        val applied=QualityPresets.apply("HDR/DV first",scoped)
        assertTrue(applied.preferDynamicRange)
        assertFalse(applied.allSeasons)
        assertEquals(setOf(2,3),applied.seasons)
        assertTrue(applied.includeSpecials)
        assertEquals("HDR/DV first",QualityPresets.nameFor(applied))
    }

    @Test fun aCustomCombinationIsCalledCustom(){
        assertEquals("Custom",QualityPresets.nameFor(QualityChoice(waitHours=6)))
    }

    @Test fun warningsMirrorTheServerRules(){
        val strict=QualityChoice(hdr=WatchModes.MODE_MANDATORY,dv=WatchModes.MODE_MANDATORY,maxGb=1.5,atmos=WatchModes.MODE_MANDATORY)
        val warnings=strict.warnings()
        assertTrue(warnings.any{it.contains("HDR and Dolby Vision")})
        assertTrue(warnings.any{it.contains("Atmos")})
        assertTrue(QualityChoice(releases=emptySet()).warnings().any{it.contains("release type")})
    }

    @Test fun aMovieRuleCarriesKindAndTheDynamicRangePriority(){
        val rule=QualityChoice(preferDynamicRange=true).toRule(movie(),"movie")
        assertNotNull(rule)
        assertEquals("movie",rule!!.kind)
        assertTrue(rule.preferDynamicRange)
        assertEquals("tt1234567",rule.seriesImdb)
        assertTrue(rule.watchedSeasons.isEmpty())
        assertTrue(WatcherCodec.payloadFor(rule,true).get("preferDynamicRange").asBoolean)
    }

    @Test fun aSeriesRuleKeepsTheSelectedSeasons(){
        val media=MediaItem(id="tt7654321",imdbId="tt7654321",type="series",name="A Series")
        val rule=QualityChoice(allSeasons=false,seasons=setOf(1,2),onlyNew=true).toRule(media,"series")
        assertNotNull(rule)
        assertEquals("series",rule!!.kind)
        assertEquals(listOf(1,2),rule.watchedSeasons)
        assertTrue(rule.onlyNewEpisodes)
    }

    @Test fun aTitleWithoutAnImdbIdCannotBeFollowed(){
        val media=MediaItem(id="local-1",type="movie",name="No Id")
        assertNull(QualityChoice().toRule(media,"movie"))
    }
}
