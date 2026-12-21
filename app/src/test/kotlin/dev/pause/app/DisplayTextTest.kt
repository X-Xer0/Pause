package dev.pause.app

import dev.pause.app.ui.backgroundHint
import dev.pause.app.ui.duration
import dev.pause.app.ui.visits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayTextTest {
    @Test fun countingHelpHandlesBrandAliasesAndUnknownManufacturers() {
        assertTrue(backgroundHint(" Samsung ", "galaxy").contains("Sleeping"))
        assertEquals(backgroundHint("xiaomi", ""), backgroundHint("unknown", "POCO"))
        assertEquals(backgroundHint("Xiaomi", ""), backgroundHint("", "Redmi"))
        assertEquals(backgroundHint("vivo", ""), backgroundHint("unknown", "iQOO"))
        assertEquals(backgroundHint("OnePlus", ""), backgroundHint("OPPO", "realme"))
        assertEquals(backgroundHint("Huawei", ""), backgroundHint("unknown", "HONOR"))
        assertTrue(backgroundHint("Other", "custom").contains("app info"))
    }

    @Test fun visitReadoutUsesTheSingularOnlyForOne() {
        assertEquals("0 visits", 0.visits())
        assertEquals("1 visit", 1.visits())
        assertEquals("2 visits", 2.visits())
    }

    @Test fun displayUsesCompactUnitsWithoutRoundingUp() {
        assertEquals("0 min", duration(0))
        assertEquals("59s", duration(59))
        assertEquals("1 min", duration(60))
        assertEquals("59 min", duration(3599))
        assertEquals("1h", duration(3600))
        assertEquals("1h 1m", duration(3661))
        assertEquals("26h 5m", duration(93900))
    }
}
