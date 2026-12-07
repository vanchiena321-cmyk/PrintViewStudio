// PrintView Studio additions for the OrcaStudio Android project.
// SPDX-License-Identifier: AGPL-3.0-or-later
package app.orcaandroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

@Composable
private fun pvVietnamese(): Boolean = LocalConfiguration.current.locales[0].language == "vi"
private fun pvText(vi: Boolean, vn: String, en: String) = if (vi) vn else en
private fun pvNumber(value: String): Double? = value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
private fun pvInput(value: Double?): String = value?.takeIf { it.isFinite() && it >= 0.0 }?.let { String.format(Locale.ROOT, "%.2f", it) } ?: ""

// This hub lives in the original More tab; existing tabs, file intents and JNI are untouched.
@Composable
fun PrintViewHomePanel(vm: AppViewModel) {
    val vi = pvVietnamese()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PrintView Studio", style = MaterialTheme.typography.headlineSmall)
            Text(pvText(vi, "Công cụ in 3D", "3D printing tools"))
            Button(onClick = { vm.setScreen(Screen.PREPARE) }, modifier = Modifier.fillMaxWidth()) {
                Text(pvText(vi, "Mở không gian làm việc 3D", "Open 3D workspace"))
            }
            OutlinedButton(onClick = { vm.setScreen(Screen.PREVIEW) }, modifier = Modifier.fillMaxWidth()) {
                Text(pvText(vi, "Xem kết quả cắt lớp", "Slicing preview"))
            }
            OutlinedButton(onClick = { vm.setScreen(Screen.DEVICE) }, modifier = Modifier.fillMaxWidth()) {
                Text(pvText(vi, "Máy in", "Printers"))
            }
            PrintViewCostButton()
        }
    }
}

@Composable
fun PrintViewCostButton(grams: Double? = null, seconds: Double? = null) {
    val vi = pvVietnamese()
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(pvText(vi, "Tính giá thành và giá bán", "Print cost & sale price"))
    }
    if (open) PrintViewCostDialog(grams, seconds, vi) { open = false }
}

@Composable
private fun PrintViewCostDialog(grams: Double?, seconds: Double?, vi: Boolean, close: () -> Unit) {
    val auto = grams != null && seconds != null
    var weight by rememberSaveable(grams) { mutableStateOf(pvInput(grams)) }
    var hours by rememberSaveable(seconds) { mutableStateOf(pvInput(seconds?.div(3600.0))) }
    var resin by rememberSaveable { mutableStateOf("250000") }
    var watts by rememberSaveable { mutableStateOf("100") }
    var electricity by rememberSaveable { mutableStateOf("3500") }
    var machine by rememberSaveable { mutableStateOf("3000") }
    var other by rememberSaveable { mutableStateOf("5000") }
    var markup by rememberSaveable { mutableStateOf("50") }
    var quantity by rememberSaveable { mutableStateOf("1") }
    val values = listOf(weight, hours, resin, watts, electricity, machine, other, markup).map(::pvNumber)
    val count = quantity.trim().toIntOrNull()?.takeIf { it > 0 }
    val fmt = NumberFormat.getNumberInstance(if (vi) Locale.forLanguageTag("vi-VN") else Locale.US).apply { maximumFractionDigits = 0 }
    fun money(n: Double) = fmt.format(n) + " VND"
    AlertDialog(onDismissRequest = close, title = { Text(pvText(vi, "Tính chi phí in 3D", "3D print costing")) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (auto) pvText(vi, "Thời gian và nhựa lấy từ kết quả Slice đang xem; có thể sửa.", "Time and filament come from the current slice; editable.") else pvText(vi, "Nhập thông số thủ công cho cả bàn in.", "Enter totals for the whole print plate manually."))
                PvField(pvText(vi, "Tổng nhựa (g)", "Total filament (g)"), weight) { weight = it }
                PvField(pvText(vi, "Thời gian (giờ, dạng thập phân)", "Duration (decimal hours)"), hours) { hours = it }
                PvField(pvText(vi, "Giá nhựa bình quân (VND/kg)", "Average filament price (VND/kg)"), resin) { resin = it }
                PvField(pvText(vi, "Công suất trung bình (W)", "Average power (W)"), watts) { watts = it }
                PvField(pvText(vi, "Giá điện (VND/kWh)", "Electricity (VND/kWh)"), electricity) { electricity = it }
                PvField(pvText(vi, "Chi phí máy (VND/giờ)", "Machine cost (VND/hour)"), machine) { machine = it }
                PvField(pvText(vi, "Chi phí khác cả bàn (VND)", "Other cost per plate (VND)"), other) { other = it }
                PvField(pvText(vi, "Lãi trên giá vốn (%)", "Markup on cost (%)"), markup) { markup = it }
                PvField(pvText(vi, "Số sản phẩm trên bàn", "Items on plate"), quantity, true) { quantity = it }
                HorizontalDivider()
                if (values.any { it == null } || count == null) {
                    Text(pvText(vi, "Nhập số hợp lệ, không âm; số sản phẩm ít nhất 1.", "Enter valid non-negative values and at least one item."), color = MaterialTheme.colorScheme.error)
                } else {
                    val v = values.filterNotNull()
                    val material = v[0] / 1000 * v[2]
                    val power = v[1] * v[3] / 1000 * v[4]
                    val depreciation = v[1] * v[5]
                    val total = material + power + depreciation + v[6]
                    val sale = total * (1 + v[7] / 100)
                    if (listOf(material, power, depreciation, total, sale).all { it.isFinite() }) {
                        Text(pvText(vi, "Tiền nhựa: ", "Filament: ") + money(material))
                        Text(pvText(vi, "Tiền điện: ", "Electricity: ") + money(power))
                        Text(pvText(vi, "Chi phí máy: ", "Machine: ") + money(depreciation))
                        Text(pvText(vi, "Giá vốn cả bàn: ", "Total plate cost: ") + money(total))
                        Text(pvText(vi, "Giá bán cả bàn: ", "Plate sale price: ") + money(sale))
                        Text(pvText(vi, "Giá bán mỗi sản phẩm: ", "Sale price per item: ") + money(sale / count), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(pvText(vi, "Lãi dự kiến cả bàn: ", "Expected plate profit: ") + money(sale - total))
                    } else Text(pvText(vi, "Giá trị vượt giới hạn.", "Values out of range."), color = MaterialTheme.colorScheme.error)
                }
                Text(pvText(vi, "Giá và công suất mặc định chỉ minh họa. Nhập tổng nhựa thực tế (kể cả xả màu/support nếu chưa được tính). Chưa tính phí sàn, thuế hoặc tỷ lệ in lỗi trừ khi nhập vào chi phí khác.", "Default prices and power are examples. Use total filament, adding purge/support if not included. Taxes, marketplace fees and failed prints are excluded unless entered as other costs."), style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = { TextButton(onClick = close) { Text(pvText(vi, "Đóng", "Close")) } })
}

@Composable
private fun PvField(label: String, value: String, integer: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal))
}
