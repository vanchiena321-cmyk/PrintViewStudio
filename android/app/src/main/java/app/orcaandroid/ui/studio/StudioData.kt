// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.ui.studio

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal fun studioId() = UUID.randomUUID().toString()
internal fun studioNumber(s: String) = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it <= 1e12 }
internal data class LibraryFile(val id: String, val uri: String, val name: String, val category: String = "", val favorite: Boolean = false)
internal data class Spool(val id: String, val name: String, val material: String, val color: String, val grams: Double, val priceKg: Double)
internal data class StudioOrder(val id: String, val name: String, val customer: String, val count: Int, val sales: Double, val cost: Double, val fee: Double, val status: String = "NEW", val time: Long = System.currentTimeMillis())
internal data class Usage(val id: String, val name: String, val material: String, val grams: Double, val hours: Double, val cost: Double, val time: Long = System.currentTimeMillis())
internal data class Quote(val grams: Double, val hours: Double, val priceKg: Double, val watts: Double, val electricity: Double, val machine: Double, val other: Double, val sales: Double, val feePct: Double) {
    val material get() = grams * priceKg / 1000
    val energy get() = hours * watts * electricity / 1000
    val cost get() = material + energy + machine * hours + other
    val fee get() = sales * feePct / 100
    val profit get() = sales - cost - fee
    val breakEven get() = if (feePct < 100) cost / (1 - feePct / 100) else null
}
internal val studioStatuses = listOf("NEW", "PRINTING", "DONE", "PAID", "CANCELLED")
internal data class StudioData(val library: List<LibraryFile> = emptyList(), val spools: List<Spool> = emptyList(), val orders: List<StudioOrder> = emptyList(), val usage: List<Usage> = emptyList(), val currency: String = "USD") {
    fun toUsd(vndPerUsd: Double): StudioData {
        require(currency == "VND" && vndPerUsd.isFinite() && vndPerUsd >= 1 && vndPerUsd <= 1e12)
        return copy(currency = "USD", spools = spools.map { it.copy(priceKg = it.priceKg / vndPerUsd) },
            orders = orders.map { it.copy(sales = it.sales / vndPerUsd, cost = it.cost / vndPerUsd, fee = it.fee / vndPerUsd) },
            usage = usage.map { it.copy(cost = it.cost / vndPerUsd) })
    }
    fun deduct(id: String, grams: Double, hours: Double, name: String): StudioData {
        val s = spools.first { it.id == id }
        require(grams.isFinite() && grams > 0 && grams <= s.grams && hours.isFinite() && hours >= 0)
        return copy(spools = spools.map { if (it.id == id) it.copy(grams = it.grams - grams) else it },
            usage = listOf(Usage(studioId(), name, s.material, grams, hours, grams * s.priceKg / 1000)) + usage)
    }
    fun encode(): String {
        fun <T> arr(list: List<T>, item: (T) -> JSONObject) = JSONArray().apply { list.forEach { put(item(it)) } }
        return JSONObject().put("schema", 2).put("currency", currency)
            .put("library", arr(library) { JSONObject().put("id", it.id).put("uri", it.uri).put("name", it.name).put("category", it.category).put("favorite", it.favorite) })
            .put("spools", arr(spools) { JSONObject().put("id", it.id).put("name", it.name).put("material", it.material).put("color", it.color).put("grams", it.grams).put("priceKg", it.priceKg) })
            .put("orders", arr(orders) { JSONObject().put("id", it.id).put("name", it.name).put("customer", it.customer).put("count", it.count).put("sales", it.sales).put("cost", it.cost).put("fee", it.fee).put("status", it.status).put("time", it.time) })
            .put("usage", arr(usage) { JSONObject().put("id", it.id).put("name", it.name).put("material", it.material).put("grams", it.grams).put("hours", it.hours).put("cost", it.cost).put("time", it.time) }).toString()
    }
    companion object {
        fun decode(raw: String): StudioData {
            require(raw.length <= 4_000_000)
            val o = JSONObject(raw)
            val schema = o.getInt("schema")
            require(schema == 1 || schema == 2)
            val currency = if (schema == 1) "VND" else o.getString("currency")
            require(currency == "VND" || currency == "USD")
            fun JSONObject.str(k: String): String = getString(k).also { require(it.length <= 4096) }
            fun JSONObject.num(k: String): Double = getDouble(k).also { require(it.isFinite() && it >= 0 && it <= 1e12) }
            fun <T> rows(k: String, parse: (JSONObject) -> T): List<T> {
                val a = o.getJSONArray(k)
                require(a.length() <= 5000)
                val seen = mutableSetOf<String>()
                return (0 until a.length()).map { i -> a.getJSONObject(i).let { row ->
                    require(seen.add(row.str("id")) && row.str("id").isNotBlank())
                    parse(row)
                } }
            }
            return StudioData(
                rows("library") { LibraryFile(it.str("id"), it.str("uri").also { uri -> require(uri.startsWith("content://")) }, it.str("name"), it.str("category"), it.getBoolean("favorite")) },
                rows("spools") { Spool(it.str("id"), it.str("name"), it.str("material"), it.str("color"), it.num("grams"), it.num("priceKg")) },
                rows("orders") { StudioOrder(it.str("id"), it.str("name"), it.str("customer"), it.getInt("count").also { n -> require(n in 1..100000) }, it.num("sales"), it.num("cost"), it.num("fee"), it.str("status").also { s -> require(s in studioStatuses) }, it.getLong("time")) },
                rows("usage") { Usage(it.str("id"), it.str("name"), it.str("material"), it.num("grams"), it.num("hours"), it.num("cost"), it.getLong("time")) },
                currency = currency
            ).let { d -> if (d.currency == "VND" && d.spools.isEmpty() && d.orders.isEmpty() && d.usage.isEmpty()) d.copy(currency = "USD") else d }
        }
    }
}
