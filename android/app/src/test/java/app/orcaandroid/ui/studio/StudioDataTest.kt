// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.ui.studio
import org.junit.Assert.*
import org.junit.Test

class StudioDataTest {
    @Test fun quoteTotals() {
        val q = Quote(120.0, 5.0, 20.0, 100.0, 0.15, 0.20, 0.50, 10.0, 15.0)
        assertEquals(3.975, q.cost, 0.001)
        assertEquals(4.525, q.profit, 0.001)
        assertEquals(3.975 / 0.85, q.breakEven!!, 0.001)
    }
    @Test fun dataRoundTripAndDeduction() {
        val start = StudioData(spools = listOf(Spool("s","PLA","PLA","red",1000.0,20.0)))
        val end = start.deduct("s", 120.0, 2.0, "test")
        assertEquals(880.0, end.spools.single().grams, 0.001)
        assertEquals(2.4, end.usage.single().cost, 0.001)
        assertEquals(end, StudioData.decode(end.encode()))
        assertEquals(1000.0, start.spools.single().grams, 0.001)
    }
    @Test fun migrateLegacyMoney() {
        val legacy = StudioData(spools = listOf(Spool("s","PLA","PLA","red",1000.0,250000.0)),
            orders = listOf(StudioOrder("o","model","",2,100000.0,50000.0,10000.0)),
            usage = listOf(Usage("u","print","PLA",100.0,2.0,25000.0)), currency = "VND")
        val raw = org.json.JSONObject(legacy.encode()).put("schema", 1).apply { remove("currency") }.toString()
        val parsed = StudioData.decode(raw)
        assertEquals("VND", parsed.currency)
        val usd = parsed.toUsd(25000.0)
        assertEquals("USD", usd.currency)
        assertEquals(10.0, usd.spools.single().priceKg, 0.00001)
        assertEquals(1000.0, usd.spools.single().grams, 0.00001)
        assertEquals(4.0, usd.orders.single().sales, 0.00001)
        assertEquals(2.0, usd.orders.single().cost, 0.00001)
        assertEquals(0.4, usd.orders.single().fee, 0.00001)
        assertEquals(1.0, usd.usage.single().cost, 0.00001)
        assertEquals(usd, StudioData.decode(usd.encode()))
    }
    @Test(expected = IllegalArgumentException::class)
    fun refuseSecondConversion() { StudioData().toUsd(25000.0) }
    @Test(expected = IllegalArgumentException::class)
    fun noNegativeStock() {
        StudioData(spools = listOf(Spool("s","PLA","PLA","red",10.0,20.0))).deduct("s", 20.0, 1.0, "test")
    }
}
