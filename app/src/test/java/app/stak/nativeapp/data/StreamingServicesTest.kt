package app.stak.nativeapp.data

import app.stak.nativeapp.data.catalog.DiscoveryOption
import app.stak.nativeapp.data.catalog.SelectedService
import app.stak.nativeapp.data.catalog.StreamingServicesCodec
import app.stak.nativeapp.data.catalog.combinedProviderIds
import app.stak.nativeapp.data.catalog.featuredServices
import app.stak.nativeapp.data.catalog.serviceChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingServicesTest {
    private val providers = listOf(
        DiscoveryOption("8", "Netflix"),
        DiscoveryOption("1796", "Netflix Standard with Ads"),
        DiscoveryOption("1899", "HBO Max"),
        DiscoveryOption("350", "Apple TV+"),
        DiscoveryOption("337", "Disney Plus"),
        DiscoveryOption("9", "Amazon Prime Video"),
        DiscoveryOption("531", "Paramount+ with Showtime"),
        DiscoveryOption("62", "SkyShowtime"),
        DiscoveryOption("1234", "Local Indie Cinema"),
    )

    @Test fun featuredServicesGroupsRegionalVariantsInBrandOrder() {
        val featured = featuredServices(providers)
        assertEquals(
            listOf("Netflix", "HBO Max", "Apple TV+", "Disney+", "Prime Video", "Paramount+", "SkyShowtime"),
            featured.map { it.name },
        )
        assertEquals("8|1796", featured.first().id)
        assertEquals("62", featured.last().id)
    }

    @Test fun serviceChoicesPutBrandsBeforeUnknownProviders() {
        val names = serviceChoices(providers).map { it.name }
        assertEquals("Netflix", names.first())
        assertEquals("Local Indie Cinema", names.last())
        assertTrue("HBO Max" in names)
    }

    @Test fun combinedIdsUnionTheShelfWithoutDuplicates() {
        assertEquals("", combinedProviderIds(emptyList()))
        val selected = listOf(SelectedService("8|1796", "Netflix"), SelectedService("1796|350", "Apple TV+"))
        assertEquals("8|1796|350", combinedProviderIds(selected))
    }

    @Test fun codecRoundTripsAndToleratesBadData() {
        val list = listOf(SelectedService("8|1796", "Netflix"), SelectedService("350", "Apple TV+"))
        assertEquals(list, StreamingServicesCodec.decode(StreamingServicesCodec.encode(list)))
        assertEquals(emptyList<SelectedService>(), StreamingServicesCodec.decode(null))
        assertEquals(emptyList<SelectedService>(), StreamingServicesCodec.decode("not json"))
        assertEquals(emptyList<SelectedService>(), StreamingServicesCodec.decode("""[{"providerIds":"abc","name":"X"}]"""))
    }
}
