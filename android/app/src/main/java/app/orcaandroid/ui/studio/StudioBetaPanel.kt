// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.ui.studio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.orcaandroid.ui.AppViewModel
import app.orcaandroid.ui.UiState
import app.orcaandroid.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

private class StudioStore(context: Context) {
    private val prefs = context.getSharedPreferences("printview_studio_beta", Context.MODE_PRIVATE)
    fun load(): StudioData = prefs.getString("data", null)?.let(StudioData::decode) ?: StudioData()
    fun save(data: StudioData): Boolean = runCatching {
        val encoded = data.encode()
        StudioData.decode(encoded)
        prefs.edit().putString("data", encoded).commit()
    }.getOrDefault(false)
}
private fun money(n: Double) = NumberFormat.getCurrencyInstance(Locale.US).format(n) + " USD"
private fun dec(n: Double) = String.format(Locale.ROOT, "%.2f", n)
private fun currentMonth(time: Long): Boolean {
    val a = Calendar.getInstance()
    val b = Calendar.getInstance().apply { timeInMillis = time }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.MONTH) == b.get(Calendar.MONTH)
}
private fun csvText(s: String): String {
    val safe = if (s.trimStart().firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r', '\n')) "'" + s else s
    return "\"" + safe.replace("\"", "\"\"") + "\""
}
private fun StudioData.csv(): String = buildString {
    append("\uFEFFtype,id,name,customer_or_material,quantity_or_grams,sales_${currency.lowercase(Locale.ROOT)},cost_${currency.lowercase(Locale.ROOT)},fee_${currency.lowercase(Locale.ROOT)},status,date\r\n")
    orders.forEach { o -> append(listOf("order", csvText(o.id), csvText(o.name), csvText(o.customer), o.count.toString(), o.sales.toString(), o.cost.toString(), o.fee.toString(), o.status, o.time.toString()).joinToString(",")).append("\r\n") }
    spools.forEach { s -> append(listOf("spool", csvText(s.id), csvText(s.name), csvText(s.material), s.grams.toString(), "", s.priceKg.toString(), "", "", "").joinToString(",")).append("\r\n") }
    usage.forEach { u -> append(listOf("usage", csvText(u.id), csvText(u.name), csvText(u.material), u.grams.toString(), "", u.cost.toString(), "", "", u.time.toString()).joinToString(",")).append("\r\n") }
}
@Composable
fun StudioBetaPanel(state: UiState, vm: AppViewModel, fromPreview: Boolean = false) {
    val vi = LocalConfiguration.current.locales[0].language == "vi"
    fun t(v: String, e: String) = if (vi) v else e
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    val store = remember(ctx) { StudioStore(ctx.applicationContext) }
    var data by remember(store, page) { mutableStateOf(runCatching { store.load() }.getOrNull()) }
    var error by remember { mutableStateOf<String?>(null) }
    fun save(next: StudioData): Boolean {
        if (data == null) return false
        if (!store.save(next)) { error = t("Không lưu được dữ liệu. Dữ liệu cũ được giữ nguyên.", "Save failed. Existing data retained."); return false }
        data = next
        return true
    }
    val shown = state.slicing.shownResult
    val grams = shown?.filamentGrams?.takeIf { it.isFinite() && it >= 0 }
    val hours = shown?.printTimeSeconds?.div(3600)?.takeIf { it.isFinite() && it >= 0 }
    if (fromPreview) {
        OutlinedButton(onClick = { page = "quote" }, modifier = Modifier.fillMaxWidth()) { Text(t("Tính lợi nhuận / tạo đơn từ Slice", "Quote / order from slice")) }
    } else {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Xưởng in 3D · Beta", "3D print workshop · Beta"), style = MaterialTheme.typography.titleLarge)
                val d = data
                if (d != null && d.currency == "USD") {
                    val paid = d.orders.filter { it.status == "PAID" && currentMonth(it.time) }
                    Text(t("Đơn đã thu tiền tháng này: ", "Paid orders this month: ") + money(paid.sumOf { it.sales }))
                    Text(t("Kho nhựa: ", "Stock: ") + dec(d.spools.sumOf { it.grams } / 1000) + " kg · " + d.spools.size)
                } else if (d?.currency == "VND") {
                    Text(t("Dữ liệu cũ bằng VND. Mở mục Tính giá để chuyển sang USD.", "Legacy VND data. Open Quote to convert to USD."))
                }
                WorkshopActions(t("Thư viện 3D", "3D library"), { page = "library" }, t("Tính giá", "Quote"), { page = "quote" })
                WorkshopActions(t("Kho nhựa", "Filament"), { page = "spools" }, t("Đơn hàng", "Orders"), { page = "orders" })
                WorkshopActions(t("Báo cáo", "Reports"), { page = "report" }, t("Lịch sử", "History"), { page = "history" })
                OutlinedButton(onClick = { page = "backup" }, modifier = Modifier.fillMaxWidth()) { Text(t("Sao lưu / xuất CSV", "Backup / export CSV")) }
            }
        }
    }
    val active = page
    if (active != null) Dialog(onDismissRequest = { page = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(8.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(when (active) {
                        "library" -> t("Thư viện tệp", "File library")
                        "quote" -> t("Giá thành / giá bán", "Cost / sale price")
                        "spools" -> t("Kho nhựa", "Filament inventory")
                        "orders" -> t("Đơn hàng", "Orders")
                        "report" -> t("Báo cáo", "Reports")
                        "history" -> t("Lịch sử", "History")
                        else -> t("Dữ liệu xưởng in", "Workshop data")
                    }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { page = null }) { Text(t("Đóng", "Close")) }
                }
                HorizontalDivider()
                val d = data
                if (d == null) {
                    Text(t("Không đọc được dữ liệu. Không ghi đè lên dữ liệu hiện có.", "Data could not be read. Existing data will not be overwritten."), color = MaterialTheme.colorScheme.error)
                } else if (d.currency == "VND" && active != "backup" && active != "library") {
                    CurrencyMigrationPage(d, vi, ::save) { page = "backup" }
                } else when (active) {
                    "library" -> LibraryPage(d, vi, ::save) { uri -> page = null; vm.files.openModels(listOf(uri)) }
                    "quote" -> QuotePage(d, vi, grams, hours, state.workspace.projectName, ::save) { page = "orders" }
                    "spools" -> SpoolPage(d, vi, grams, hours, ::save)
                    "orders" -> OrderPage(d, vi, ::save)
                    "report" -> ReportPage(d, vi)
                    "history" -> HistoryPage(d, state, vi)
                    "backup" -> BackupPage(d, vi, ::save)
                }
            }
        }
    }
    error?.let { message -> AlertDialog(onDismissRequest = { error = null }, title = { Text(t("Lỗi", "Error")) }, text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }) }
}

@Composable
private fun CurrencyMigrationPage(data: StudioData, vi: Boolean, save: (StudioData) -> Boolean, backup: () -> Unit) {
    fun t(v: String, e: String) = if (vi) v else e
    var rate by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val n = studioNumber(rate)?.takeIf { it >= 1.0 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t("Chuyển dữ liệu VND sang USD", "Convert VND data to USD"), style = MaterialTheme.typography.titleLarge)
        Text(t("Bản cũ lưu số tiền bằng VND. Hãy sao lưu trước, sau đó nhập tỷ giá VND cho 1 USD do bạn chọn. Tất cả giá nhựa, đơn hàng và chi phí tiêu hao cũ sẽ được chia cho tỷ giá này. Không có tỷ giá tự động.", "Previous versions stored money in VND. Back up first, then enter your chosen VND per USD rate. Old spool prices, orders and usage costs will be divided by that rate. No automatic exchange rate is used."))
        OutlinedButton(onClick = backup, modifier = Modifier.fillMaxWidth()) { Text(t("Sao lưu dữ liệu cũ", "Back up old data")) }
        OutlinedTextField(rate, { rate = it.take(32) }, label = { Text(t("1 USD = ? VND", "VND per 1 USD")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = { confirm = true }, enabled = n != null, modifier = Modifier.fillMaxWidth()) { Text(t("Chuyển sang USD", "Convert to USD")) }
        Text(t("Khối lượng, số lượng và tệp mô hình không thay đổi.", "Weights, quantities and model links are unchanged."))
    }
    if (confirm && n != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(t("Xác nhận chuyển đổi một lần?", "Confirm one-time conversion?")) },
        text = { Text("1 USD = " + n + " VND") },
        confirmButton = { TextButton(onClick = { if (save(data.toUsd(n))) confirm = false }) { Text(t("Xác nhận", "Confirm")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(t("Hủy", "Cancel")) } })
}

@Composable
private fun LibraryPage(data: StudioData, vi: Boolean, save: (StudioData) -> Boolean, open: (Uri) -> Unit) {
    fun t(v: String, e: String) = if (vi) v else e
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var onlyFav by rememberSaveable { mutableStateOf(false) }
    var edit by remember { mutableStateOf<LibraryFile?>(null) }
    var msg by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val added = uris.distinct().filter { it.scheme == "content" && data.library.none { f -> f.uri == it.toString() } }.mapNotNull { uri ->
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val name = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "Model"
                LibraryFile(studioId(), uri.toString(), name.take(512))
            }.getOrNull()
        }
        if (added.isNotEmpty()) save(data.copy(library = added + data.library))
        msg = t("Đã thêm: ", "Added: ") + added.size + t(" · Tệp gốc không bị thay đổi.", " · Original files unchanged.")
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(t("Thêm tệp từ điện thoại", "Add files from phone")) }
        OutlinedTextField(query, { query = it }, label = { Text(t("Tìm tên / nhóm", "Search name / category")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(onlyFav, { onlyFav = it }); Text(t("Chỉ yêu thích", "Favorites only")) }
        if (msg.isNotBlank()) Text(msg, style = MaterialTheme.typography.bodySmall)
        Text(t("Lưu liên kết tệp, không sao chép tệp. Ảnh phụ thuộc trình cung cấp tệp.", "Stores file links, not copies. Thumbnails depend on the file provider."), style = MaterialTheme.typography.bodySmall)
        val rows = data.library.filter { (!onlyFav || it.favorite) && (it.name.contains(query, true) || it.category.contains(query, true)) }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(rows, key = { it.id }) { f ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val bitmap by produceState<android.graphics.Bitmap?>(null, f.uri) { value = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.loadThumbnail(Uri.parse(f.uri), Size(96, 96), null) }.getOrNull() } }
                            bitmap?.let { Image(it.asImageBitmap(), null, Modifier.size(56.dp)) }
                            Column(Modifier.weight(1f)) {
                                Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(f.category, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { save(data.copy(library = data.library.map { if (it.id == f.id) it.copy(favorite = !it.favorite) else it })) }) { Text(if (f.favorite) "★" else "☆") }
                        }
                        Row {
                            TextButton(onClick = { scope.launch {
                                val uri = Uri.parse(f.uri)
                                val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { true } ?: false }.getOrDefault(false) }
                                if (ok) open(uri) else msg = t("Không mở được tệp. Hãy thêm lại từ điện thoại.", "File inaccessible. Add it again from your phone.")
                            } }) { Text(t("Mở", "Open")) }
                            TextButton(onClick = { edit = f }) { Text(t("Sửa", "Edit")) }
                            TextButton(onClick = { save(data.copy(library = data.library.filterNot { it.id == f.id })) }) { Text(t("Bỏ khỏi thư viện", "Remove link")) }
                        }
                    }
                }
            }
        }
    }
    edit?.let { f -> FormDialog(t("Sửa thông tin tệp", "Edit file details"), listOf(t("Tên hiển thị", "Display name") to f.name, t("Nhóm", "Category") to f.category), vi, { edit = null }) { values ->
        values[0].isNotBlank() && save(data.copy(library = data.library.map { if (it.id == f.id) it.copy(name = values[0], category = values[1]) else it }))
    } }
}
@Composable
private fun FormDialog(title: String, fields: List<Pair<String, String>>, vi: Boolean, dismiss: () -> Unit, submit: (List<String>) -> Boolean) {
    val values = remember(fields) { mutableStateListOf<String>().apply { addAll(fields.map { it.second }) } }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fields.forEachIndexed { i, f -> OutlinedTextField(values[i], { values[i] = it.take(512) }, label = { Text(f.first) }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
            if (invalid) Text(if (vi) "Thông số không hợp lệ hoặc không lưu được." else "Invalid values or save failed.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton(onClick = { if (submit(values.map { it.trim() })) dismiss() else invalid = true }) { Text(if (vi) "Lưu" else "Save") } }, dismissButton = { TextButton(onClick = dismiss) { Text(if (vi) "Hủy" else "Cancel") } })
}
@Composable
private fun QuotePage(data: StudioData, vi: Boolean, grams: Double?, hours: Double?, project: String?, save: (StudioData) -> Boolean, orders: () -> Unit) {
    fun t(v: String, e: String) = if (vi) v else e
    val labels = listOf(t("Nhựa (g)", "Filament (g)"), t("Thời gian in (giờ)", "Hours"), t("Giá nhựa (USD/kg)", "Material USD/kg"), t("Công suất (W)", "Power (W)"), t("Điện (USD/kWh)", "Electricity USD/kWh"), t("Máy (USD/giờ)", "Machine USD/hour"), t("Chi phí khác (USD)", "Other USD"), t("Tổng giá bán (USD)", "Total sale USD"), t("Phí sàn (%)", "Fee (%)"))
    val defaults = listOf(grams?.let(::dec) ?: "", hours?.let(::dec) ?: "", "20.00", "100", "0.15", "0.20", "0.50", "10.00", "15")
    val values = remember { mutableStateListOf<String>().apply { addAll(defaults) } }
    val n = values.map(::studioNumber)
    val q = if (n.all { it != null } && n[8]!! <= 100) n.filterNotNull().let { Quote(it[0],it[1],it[2],it[3],it[4],it[5],it[6],it[7],it[8]) }.takeIf { it.cost <= 1e12 && it.fee <= 1e12 } else null
    var create by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(if (grams != null && hours != null) t("Đã nạp dữ liệu bản cắt lớp đang xem; có thể sửa.", "Current slice values loaded; editable.") else t("Nhập tổng dữ liệu của cả đơn hoặc bàn in.", "Enter totals for the order or plate."))
        Text(t("Giá mặc định chỉ minh họa; dùng USD.", "Example default rates; currency USD."), style = MaterialTheme.typography.bodySmall)
        labels.forEachIndexed { i, label -> OutlinedTextField(values[i], { values[i] = it.take(32) }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        if (q != null) {
            Text(t("Tiền nhựa: ", "Material: ") + money(q.material))
            Text(t("Tiền điện: ", "Energy: ") + money(q.energy))
            Text(t("Giá vốn: ", "Cost: ") + money(q.cost))
            Text(t("Phí sàn: ", "Fees: ") + money(q.fee))
            Text(t("Lợi nhuận dự kiến: ", "Estimated profit: ") + money(q.profit), style = MaterialTheme.typography.titleLarge)
            Text(t("Giá hòa vốn: ", "Break-even: ") + (q.breakEven?.let(::money) ?: "—"))
            Button(onClick = { create = true }, modifier = Modifier.fillMaxWidth()) { Text(t("Tạo đơn từ báo giá", "Create order from quote")) }
        } else Text(t("Nhập số hợp lệ; phí sàn từ 0 đến 100%.", "Enter valid numbers; fee from 0 to 100%."), color = MaterialTheme.colorScheme.error)
    }
    if (create && q != null) FormDialog(t("Đơn hàng mới", "New order"), listOf(t("Sản phẩm", "Product") to (project ?: ""), t("Khách hàng", "Customer") to "", t("Số lượng sản phẩm", "Quantity") to "1"), vi, { create = false }) { v ->
        val count = v[2].toIntOrNull()
        if (v[0].isBlank() || count == null || count !in 1..100000) false else {
            val ok = save(data.copy(orders = listOf(StudioOrder(studioId(), v[0], v[1], count, q.sales, q.cost, q.fee)) + data.orders))
            if (ok) orders()
            ok
        }
    }
}
@Composable
private fun SpoolPage(data: StudioData, vi: Boolean, grams: Double?, hours: Double?, save: (StudioData) -> Boolean) {
    fun t(v: String, e: String) = if (vi) v else e
    var edit by remember { mutableStateOf<Spool?>(null) }
    var use by remember { mutableStateOf<Spool?>(null) }
    var remove by remember { mutableStateOf<Spool?>(null) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { edit = Spool("", "", "PLA", "", 1000.0, 20.0) }, modifier = Modifier.fillMaxWidth()) { Text(t("Thêm cuộn nhựa", "Add spool")) }
        Text(t("Trừ kho chỉ khi bạn xác nhận lượng thực tế từng cuộn. Không tự động trừ theo Slice.", "Deduct only after confirming actual use per spool. No automatic deduction on slicing."), style = MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(data.spools, key = { it.id }) { s -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) {
                Text(s.name + " · " + s.material + " · " + s.color)
                Text(dec(s.grams) + " g · " + money(s.priceKg) + "/kg")
                if (s.grams <= 100) Text(t("Sắp hết nhựa", "Low stock"), color = MaterialTheme.colorScheme.error)
                Row {
                    TextButton(onClick = { edit = s }) { Text(t("Sửa", "Edit")) }
                    TextButton(onClick = { use = s }, enabled = s.grams > 0) { Text(t("Ghi tiêu hao", "Log usage")) }
                    TextButton(onClick = { remove = s }) { Text(t("Xóa", "Delete")) }
                }
            } } }
        }
    }
    edit?.let { s -> FormDialog(t("Cuộn nhựa", "Spool"), listOf(t("Tên cuộn", "Name") to s.name, t("Loại nhựa", "Material") to s.material, t("Màu sắc", "Color") to s.color, t("Còn lại (g)", "Remaining (g)") to dec(s.grams), t("Giá (USD/kg)", "Price USD/kg") to dec(s.priceKg)), vi, { edit = null }) { v ->
        val g = studioNumber(v[3]); val price = studioNumber(v[4])
        if (v[0].isBlank() || v[1].isBlank() || g == null || price == null) false else {
            val x = Spool(s.id.ifBlank { studioId() }, v[0], v[1], v[2], g, price)
            save(data.copy(spools = if (s.id.isBlank()) listOf(x) + data.spools else data.spools.map { if (it.id == s.id) x else it }))
        }
    } }
    use?.let { s -> FormDialog(t("Xác nhận tiêu hao thực tế", "Confirm actual usage"), listOf(t("Tên lần in", "Print name") to "", t("Nhựa thực tế cuộn này (g)", "Actual spool use (g)") to "", t("Thời gian (giờ)", "Hours") to (hours?.let(::dec) ?: "0")), vi, { use = null }) { v ->
        val g = studioNumber(v[1]); val h = studioNumber(v[2])
        if (g == null || h == null || g <= 0 || g > s.grams || v[0].isBlank()) false else runCatching { save(data.deduct(s.id, g, h, v[0])) }.getOrDefault(false)
    } }
    remove?.let { s -> AlertDialog(onDismissRequest = { remove = null }, title = { Text(t("Xóa cuộn này?", "Delete this spool?")) }, text = { Text(s.name) }, confirmButton = { TextButton(onClick = { if (save(data.copy(spools = data.spools.filterNot { it.id == s.id }))) remove = null }) { Text(t("Xóa", "Delete")) } }, dismissButton = { TextButton(onClick = { remove = null }) { Text(t("Hủy", "Cancel")) } }) }
}
private fun statusLabel(s: String, vi: Boolean) = if (!vi) s else when(s) { "NEW" -> "Mới"; "PRINTING" -> "Đang in"; "DONE" -> "Đã hoàn thành"; "PAID" -> "Đã thu tiền"; else -> "Đã hủy" }
@Composable
private fun OrderPage(data: StudioData, vi: Boolean, save: (StudioData) -> Boolean) {
    fun t(v: String, e: String) = if (vi) v else e
    var edit by remember { mutableStateOf<StudioOrder?>(null) }
    var status by remember { mutableStateOf<StudioOrder?>(null) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { edit = StudioOrder("", "", "", 1, 0.0, 0.0, 0.0) }, modifier = Modifier.fillMaxWidth()) { Text(t("Tạo đơn hàng", "New order")) }
        Text(t("Chỉ đơn đã thu tiền được tính vào báo cáo. Các chi phí là số bạn nhập.", "Reports include paid orders only. Costs are user-entered estimates."), style = MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(data.orders, key = { it.id }) { o -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text(o.name + " × " + o.count, style = MaterialTheme.typography.titleMedium)
                Text(o.customer + " · " + statusLabel(o.status, vi))
                Text(money(o.sales) + " · " + t("Lãi dự kiến ", "Est. profit ") + money(o.sales - o.cost - o.fee))
                Row {
                    TextButton(onClick = { edit = o }) { Text(t("Sửa", "Edit")) }
                    TextButton(onClick = { status = o }) { Text(t("Trạng thái", "Status")) }
                }
            } } }
        }
    }
    edit?.let { o -> FormDialog(t("Thông tin đơn", "Order details"), listOf(t("Sản phẩm", "Product") to o.name, t("Khách hàng", "Customer") to o.customer, t("Số lượng", "Quantity") to o.count.toString(), t("Tổng giá bán (USD)", "Total sales USD") to dec(o.sales), t("Tổng giá vốn (USD)", "Total cost USD") to dec(o.cost), t("Tổng phí (USD)", "Total fees USD") to dec(o.fee)), vi, { edit = null }) { v ->
        val count = v[2].toIntOrNull(); val sale = studioNumber(v[3]); val cost = studioNumber(v[4]); val fee = studioNumber(v[5])
        if (v[0].isBlank() || count == null || count !in 1..100000 || sale == null || cost == null || fee == null) false else {
            val x = o.copy(id = o.id.ifBlank { studioId() }, name = v[0], customer = v[1], count = count, sales = sale, cost = cost, fee = fee)
            save(data.copy(orders = if (o.id.isBlank()) listOf(x) + data.orders else data.orders.map { if (it.id == o.id) x else it }))
        }
    } }
    status?.let { o -> AlertDialog(onDismissRequest = { status = null }, title = { Text(t("Cập nhật trạng thái", "Update status")) }, text = { Column { studioStatuses.forEach { s -> TextButton(onClick = {
        if (save(data.copy(orders = data.orders.map { if (it.id == o.id) it.copy(status = s, time = if (s == "PAID" && it.status != "PAID") System.currentTimeMillis() else it.time) else it }))) status = null
    }) { Text(statusLabel(s, vi)) } } } }, confirmButton = { TextButton(onClick = { status = null }) { Text(t("Đóng", "Close")) } }) }
}
@Composable
private fun ReportPage(data: StudioData, vi: Boolean) {
    fun t(v: String, e: String) = if (vi) v else e
    var month by remember { mutableStateOf(true) }
    val paid = data.orders.filter { it.status == "PAID" && (!month || currentMonth(it.time)) }
    val used = data.usage.filter { !month || currentMonth(it.time) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(month, { month = it }); Text(t("Chỉ tháng hiện tại", "Current month only")) }
        Text(t("Doanh thu đã thu: ", "Paid revenue: ") + money(paid.sumOf { it.sales }), style = MaterialTheme.typography.titleLarge)
        Text(t("Giá vốn đơn: ", "Order costs: ") + money(paid.sumOf { it.cost }))
        Text(t("Phí sàn: ", "Fees: ") + money(paid.sumOf { it.fee }))
        Text(t("Lợi nhuận dự kiến: ", "Estimated profit: ") + money(paid.sumOf { it.sales - it.cost - it.fee }), style = MaterialTheme.typography.titleLarge)
        Text(t("Số đơn đã thu: ", "Paid orders: ") + paid.size)
        HorizontalDivider()
        Text(t("Nhựa tiêu hao đã ghi: ", "Logged usage: ") + dec(used.sumOf { it.grams }) + " g")
        Text(t("Giá nhựa tiêu hao: ", "Logged material cost: ") + money(used.sumOf { it.cost }))
        Text(t("Tiêu hao là thống kê riêng, không trừ lần hai vào lợi nhuận đơn.", "Usage is reported separately, not deducted twice from order profit."), style = MaterialTheme.typography.bodySmall)
    }
}
@Composable
private fun HistoryPage(data: StudioData, state: UiState, vi: Boolean) {
    fun t(v: String, e: String) = if (vi) v else e
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(t("Tiêu hao đã xác nhận", "Confirmed material usage"), style = MaterialTheme.typography.titleMedium) }
        items(data.usage, key = { "usage:" + it.id }) { u -> Text(u.name + " · " + u.material + " · " + dec(u.grams) + " g · " + money(u.cost) + "\n" + DateFormat.getDateTimeInstance().format(Date(u.time))) }
        item { HorizontalDivider(); Text(t("Lệnh đã gửi đến máy in (không phải xác nhận in xong)", "Jobs sent to printer (not proof of completion)"), style = MaterialTheme.typography.titleMedium) }
        items(state.device.printHistory, key = { "printer:" + it.id }) { r -> Text(r.name + " · " + r.printer + " · " + dec(r.grams) + " g · " + dec(r.seconds / 3600) + " h") }
    }
}
@Composable
private fun BackupPage(data: StudioData, vi: Boolean, save: (StudioData) -> Boolean) {
    fun t(v: String, e: String) = if (vi) v else e
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var restore by remember { mutableStateOf<StudioData?>(null) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { msg = if (withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(data.encode()) } }.isSuccess }) t("Đã xuất sao lưu.", "Backup exported.") else t("Xuất thất bại.", "Export failed.") }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { msg = if (withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(data.csv()) } }.isSuccess }) t("Đã xuất CSV.", "CSV exported.") else t("Xuất thất bại.", "Export failed.") }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            restore = withContext(Dispatchers.IO) { runCatching {
                val raw = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { reader ->
                    val out = StringBuilder(); val buf = CharArray(8192)
                    while (true) { val n = reader.read(buf); if (n < 0) break; require(out.length + n <= 4_000_000); out.append(buf, 0, n) }
                    out.toString()
                }
                StudioData.decode(raw)
            }.getOrNull() }
            if (restore == null) msg = t("Tệp sao lưu không hợp lệ.", "Invalid backup.")
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(t("Sao lưu chỉ chứa dữ liệu xưởng, không chứa mật khẩu, tệp mô hình hoặc cấu hình Slicer. Tệp chứa thông tin khách hàng, hãy lưu riêng tư.", "Backup includes workshop data, not passwords, model files or slicer settings. Keep customer information private."))
        Button(onClick = { backup.launch("PrintView-workshop.json") }, modifier = Modifier.fillMaxWidth()) { Text(t("Xuất sao lưu JSON", "Export JSON backup")) }
        OutlinedButton(onClick = { importer.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(t("Khôi phục sao lưu", "Restore backup")) }
        OutlinedButton(onClick = { csv.launch("PrintView-workshop.csv") }, modifier = Modifier.fillMaxWidth()) { Text(t("Xuất CSV", "Export CSV")) }
        Text(msg)
    }
    restore?.let { d -> AlertDialog(onDismissRequest = { restore = null }, title = { Text(t("Thay thế dữ liệu xưởng?", "Replace workshop data?")) }, text = { Text(t("Dữ liệu hiện tại sẽ bị thay thế. Liên kết tệp có thể phải cấp quyền lại.", "Current workshop data will be replaced. File links may need permission again.")) }, confirmButton = { TextButton(onClick = { if (save(d)) { restore = null; msg = t("Đã khôi phục.", "Restored.") } }) { Text(t("Khôi phục", "Restore")) } }, dismissButton = { TextButton(onClick = { restore = null }) { Text(t("Hủy", "Cancel")) } }) }
}

@Composable
private fun WorkshopActions(first: String, onFirst: () -> Unit, second: String, onSecond: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 300.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onFirst, modifier = Modifier.weight(1f)) { Text(first) }
                OutlinedButton(onClick = onSecond, modifier = Modifier.weight(1f)) { Text(second) }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onFirst, modifier = Modifier.fillMaxWidth()) { Text(first) }
                OutlinedButton(onClick = onSecond, modifier = Modifier.fillMaxWidth()) { Text(second) }
            }
        }
    }
}
