// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.ui.studio
import org.junit.Assert.*
import org.junit.Test

class StudioDataTest {
    @Test fun quoteTotals() {
        val q = Quote(120.0, 5.0, 250000.0, 100.0, 3500.0, 3000.0, 5000.0, 100000.0, 15.0)
        assertEquals(51750.0, q.cost, 0.001)
        assertEquals(33250.0, q.profit, 0.001)
        assertEquals(51750.0 / 0.85, q.breakEven!!, 0.001)
    }
    @Test fun dataRoundTripAndDeduction() {
        val start = StudioData(spools = listOf(Spool("s","PLA","PLA","red",1000.0,250000.0)))
        val end = start.deduct("s", 120.0, 2.0, "test")
        assertEquals(880.0, end.spools.single().grams, 0.001)
        assertEquals(30000.0, end.usage.single().cost, 0.001)
        assertEquals(end, StudioData.decode(end.encode()))
        assertEquals(1000.0, start.spools.single().grams, 0.001)
    }
    @Test(expected = IllegalArgumentException::class)
    fun noNegativeStock() {
        StudioData(spools = listOf(Spool("s","PLA","PLA","red",10.0,250000.0))).deduct("s", 20.0, 1.0, "test")
    }
}
