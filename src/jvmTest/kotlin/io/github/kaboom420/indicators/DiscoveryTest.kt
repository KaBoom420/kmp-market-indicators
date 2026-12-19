package io.github.kaboom420.indicators

import java.util.ServiceLoader
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoveryTest {
    @Test fun discoverableViaCatalogueInterface() {
        val provider = ServiceLoader.load(StudyLibrary::class.java).single()
        assertEquals(Studies.all, provider.all)
    }
}
