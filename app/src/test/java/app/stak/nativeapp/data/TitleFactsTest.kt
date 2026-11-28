package app.stak.nativeapp.data
import org.junit.Assert.*
import org.junit.Test
import app.stak.nativeapp.data.catalog.titleFactsLine
class TitleFactsTest {
    @Test fun yearRuntimeAndRatingAreOneLine(){
        assertEquals("2008 · 152 min · PG-13",titleFactsLine("2008","152 min","PG-13"))
    }
    @Test fun seasonCountTakesTheRuntimesPlace(){
        assertEquals("2024 · 5 seasons · TV-MA",titleFactsLine("2024","5 seasons","TV-MA"))
    }
    @Test fun missingPartsNeverLeaveADanglingSeparator(){
        assertEquals("2024 · 57 min",titleFactsLine("2024","57 min",null))
        assertEquals("TV-MA",titleFactsLine("","  ","tv-ma"))
        assertEquals("",titleFactsLine(null,null,null))
        assertEquals("",titleFactsLine("   ","","  "))
    }
    @Test fun theRatingIsUppercasedOnceHere(){
        assertEquals("PG-13",titleFactsLine(null,null,"pg-13"))
        assertEquals("TV-MA",titleFactsLine(null,null," Tv-Ma "))
    }
}
