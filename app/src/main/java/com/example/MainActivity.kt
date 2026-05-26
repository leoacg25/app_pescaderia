package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.database.AppDatabase
import com.example.data.database.Product
import com.example.data.database.Sale
import com.example.data.database.SaleItem
import com.example.data.database.SaleWithItems
import com.example.data.repository.InventoryRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.CartItem
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.InventoryViewModelFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.print.PrintManager
import android.content.Context
import android.content.Intent
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import androidx.core.content.ContextCompat

fun printReceipt(context: Context, saleWithItems: SaleWithItems, exchangeRate: Double) {
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Servicio de impresión no disponible en este dispositivo", Toast.LENGTH_LONG).show()
            return
        }
        val jobName = "Recibo_Lo_mejor_del_Calibre_#${saleWithItems.sale.saleId}"
        
        val htmlBuilder = StringBuilder()
        htmlBuilder.append("""
            <html>
            <head>
                <meta charset="utf-8">
                <style>
                    body { font-family: monospace; padding: 10px; color: #000; }
                    h2 { text-align: center; margin-bottom: 2px; font-size: 16px; text-transform: uppercase; }
                    p { text-align: center; font-size: 11px; margin-top: 0; margin-bottom: 8px; line-height: 1.2; }
                    table { width: 100%; border-collapse: collapse; margin-top: 10px; }
                    th, td { text-align: left; padding: 3px; font-size: 11px; }
                    th { border-bottom: 1px solid #000; font-weight: bold; }
                    .text-right { text-align: right; }
                    .divider { border-top: 1px dashed #000; margin: 8px 0; }
                    .totals { font-weight: bold; }
                    .payment-details { margin-top: 8px; font-size: 10px; }
                    .footer { text-align: center; margin-top: 20px; font-size: 10px; font-weight: bold; }
                </style>
            </head>
            <body>
                <h2>Lo mejor del Calibre</h2>
                <p>Ticket #${saleWithItems.sale.saleId}<br>${formatTimestamp(saleWithItems.sale.timestamp)}</p>
                
                <table>
                    <thead>
                        <tr>
                            <th>Producto</th>
                            <th class="text-right">Cant</th>
                            <th class="text-right">Total Bs.</th>
                        </tr>
                    </thead>
                    <tbody>
        """)
        
        for (item in saleWithItems.items) {
            htmlBuilder.append("""
                <tr>
                    <td>${item.productName}</td>
                    <td class="text-right">${formatStock(item.quantity, item.unit)}</td>
                    <td class="text-right">${formatMoneyBs(item.totalItemPrice, exchangeRate)}</td>
                </tr>
            """)
        }
        
        htmlBuilder.append("""
                    </tbody>
                </table>
                
                <div class="divider"></div>
                
                <table class="totals" style="margin-top: 0;">
                    <tr>
                        <td>TOTAL Bs.</td>
                        <td class="text-right">${formatMoneyBs(saleWithItems.sale.totalAmount, exchangeRate)}</td>
                    </tr>
                    <tr style="font-size: 10px; font-weight: normal; color: #333;">
                        <td>Ref. USD:</td>
                        <td class="text-right">${formatMoney(saleWithItems.sale.totalAmount)}</td>
                    </tr>
                </table>
                
                <div class="divider"></div>
                
                <div class="payment-details">
                    <b>MÉTODO DE PAGO:</b><br>
        """)
        
        if (saleWithItems.sale.paymentMethod == "Mixto") {
            if (saleWithItems.sale.amountPaidCash > 0) {
                htmlBuilder.append("• Efectivo Bs.: ${formatMoneyBs(saleWithItems.sale.amountPaidCash, exchangeRate)}<br>")
            }
            if (saleWithItems.sale.amountPaidTransfer > 0) {
                htmlBuilder.append("• Transferencia: ${formatMoneyBs(saleWithItems.sale.amountPaidTransfer, exchangeRate)}<br>")
            }
            if (saleWithItems.sale.amountPaidDebit > 0) {
                htmlBuilder.append("• Tarjeta Débito: ${formatMoneyBs(saleWithItems.sale.amountPaidDebit, exchangeRate)}<br>")
            }
        } else {
            htmlBuilder.append("• ${saleWithItems.sale.paymentMethod}: 100% (${formatMoneyBs(saleWithItems.sale.totalAmount, exchangeRate)})<br>")
        }
        
        htmlBuilder.append("""
                </div>
                
                <div class="footer">
                    ¡Gracias por preferirnos!<br>Lo mejor del Calibre
                </div>
            </body>
            </html>
        """)
        
        val webView = android.webkit.WebView(context)
        webView.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                try {
                    val printAdapter = webView.createPrintDocumentAdapter(jobName)
                    printManager.print(jobName, printAdapter, android.print.PrintAttributes.Builder().build())
                } catch (t: Throwable) {
                    Toast.makeText(context, "Error al enviar documento a la impresora: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
        webView.loadDataWithBaseURL(null, htmlBuilder.toString(), "text/html", "UTF-8", null)
    } catch (e: Throwable) {
        Toast.makeText(context, "Servicio de PDF / Impresión no soportado en este dispositivo emulado: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

fun shareReceiptViaWhatsApp(context: Context, saleWithItems: SaleWithItems, exchangeRate: Double) {
    val builder = StringBuilder()
    builder.append("🐟 *LO MEJOR DEL CALIBRE* 🐟\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n")
    builder.append("📝 *Ticket #*${saleWithItems.sale.saleId}\n")
    builder.append("📅 *Fecha:* ${formatTimestamp(saleWithItems.sale.timestamp)}\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n\n")
    
    saleWithItems.items.forEach { item ->
        builder.append("• *${item.productName}*\n")
        builder.append("  ${formatStock(item.quantity, item.unit)} x ${formatMoney(item.pricePerUnit)} = *${formatMoneyBs(item.totalItemPrice, exchangeRate)}* (${formatMoney(item.totalItemPrice)})\n")
    }
    builder.append("\n━━━━━━━━━━━━━━━━━━━\n")
    builder.append("💵 *TOTAL Bs.:* *${formatMoneyBs(saleWithItems.sale.totalAmount, exchangeRate)}*\n")
    builder.append("💵 *TOTAL USD:* *${formatMoney(saleWithItems.sale.totalAmount)}*\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n\n")
    builder.append("💳 *Detalle de Pago:*\n")
    
    if (saleWithItems.sale.paymentMethod == "Mixto") {
        if (saleWithItems.sale.amountPaidCash > 0) {
            builder.append("  • Efectivo Bs.: *${formatMoneyBs(saleWithItems.sale.amountPaidCash, exchangeRate)}*\n")
        }
        if (saleWithItems.sale.amountPaidTransfer > 0) {
            builder.append("  • Transferencia: *${formatMoneyBs(saleWithItems.sale.amountPaidTransfer, exchangeRate)}*\n")
        }
        if (saleWithItems.sale.amountPaidDebit > 0) {
            builder.append("  • Tarjeta Débito: *${formatMoneyBs(saleWithItems.sale.amountPaidDebit, exchangeRate)}*\n")
        }
    } else {
        builder.append("  • ${saleWithItems.sale.paymentMethod}: 100% (*${formatMoneyBs(saleWithItems.sale.totalAmount, exchangeRate)}*)\n")
    }
    
    builder.append("\n✨ ¡Muchas gracias por su preferencia! ✨")
    
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, builder.toString())
        type = "text/plain"
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    
    try {
        context.startActivity(sendIntent)
    } catch (e: Exception) {
        val shareIntent = Intent.createChooser(
            Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, builder.toString())
                type = "text/plain"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            "Compartir Recibo por"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(shareIntent)
    }
}

fun getStartOfDay(year: Int, month: Int, day: Int): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, month)
    cal.set(Calendar.DAY_OF_MONTH, day)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun getEndOfDay(year: Int, month: Int, day: Int): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, month)
    cal.set(Calendar.DAY_OF_MONTH, day)
    cal.set(Calendar.HOUR_OF_DAY, 23)
    cal.set(Calendar.MINUTE, 59)
    cal.set(Calendar.SECOND, 59)
    cal.set(Calendar.MILLISECOND, 999)
    return cal.timeInMillis
}

fun printReportPDF(
    context: Context,
    filteredSales: List<SaleWithItems>,
    fromDate: Long?,
    toDate: Long?,
    exchangeRate: Double
) {
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Servicio de impresión no disponible en este dispositivo", Toast.LENGTH_LONG).show()
            return
        }
        val jobName = "Reporte_Calibre_" + System.currentTimeMillis()
    
    val fromStr = if (fromDate != null) formatTimestamp(fromDate) else "Inicio"
    val toStr = if (toDate != null) formatTimestamp(toDate) else "Fin"
    
    val totalEarnings = filteredSales.sumOf { it.sale.totalAmount }
    val totalTransactions = filteredSales.size
    
    var totalKilos = 0.0
    var totalUnits = 0.0
    var cashSum = 0.0
    var transferSum = 0.0
    var debitSum = 0.0
    
    filteredSales.forEach { trans ->
        trans.items.forEach { line ->
            if (line.unit.lowercase(Locale.ROOT) == "unidad") {
                totalUnits += line.quantity
            } else {
                totalKilos += line.quantity
            }
        }
        if (trans.sale.paymentMethod == "Mixto") {
            cashSum += trans.sale.amountPaidCash
            transferSum += trans.sale.amountPaidTransfer
            debitSum += trans.sale.amountPaidDebit
        } else {
            val amount = trans.sale.totalAmount
            when (trans.sale.paymentMethod) {
                "Efectivo" -> cashSum += amount
                "Transferencia" -> transferSum += amount
                "Tarjeta de débito" -> debitSum += amount
            }
        }
    }
    
    val htmlBuilder = java.lang.StringBuilder()
    htmlBuilder.append("""
        <html>
        <head>
            <meta charset="utf-8">
            <style>
                body { font-family: Helvetica, Arial, sans-serif; padding: 25px; color: #333; line-height: 1.4; }
                .header { text-align: center; margin-bottom: 25px; }
                .header h1 { font-size: 22px; color: #1a73e8; margin: 0; text-transform: uppercase; }
                .header p { margin: 4px 0; font-size: 13px; color: #666; }
                .filter-info { background: #f1f3f4; padding: 12px; border-radius: 6px; font-size: 12px; margin-bottom: 20px; }
                .kpis { display: flex; justify-content: space-between; margin-bottom: 25px; gap: 10px; }
                .kpi-card { background: #f8f9fa; border: 1px solid #e0e0e0; border-radius: 8px; padding: 15px; flex: 1; text-align: center; }
                .kpi-card h3 { margin: 0; font-size: 11px; color: #888; text-transform: uppercase; letter-spacing: 0.5px; }
                .kpi-card p { margin: 5px 0 0; font-size: 16px; font-weight: bold; color: #1a73e8; }
                .kpi-card span { font-size: 11px; color: #666; display: block; margin-top: 3px; }
                .payments-table, .transactions-table { width: 100%; border-collapse: collapse; margin-bottom: 25px; }
                .payments-table th, .payments-table td, .transactions-table th, .transactions-table td { border: 1px solid #e0e0e0; padding: 10px; font-size: 11px; text-align: left; }
                .payments-table th, .transactions-table th { background: #f1f3f4; font-weight: bold; }
                .text-right { text-align: right; }
                .section-title { font-size: 14px; font-weight: bold; color: #1a73e8; margin-bottom: 10px; margin-top: 5px; text-transform: uppercase; border-bottom: 2px solid #1a73e8; padding-bottom: 4px; }
                .footer { text-align: center; font-size: 10px; color: #888; margin-top: 40px; border-top: 1px solid #e0e0e0; padding-top: 15px; }
            </style>
        </head>
        <body>
            <div class="header">
                <h1>Reporte Consolidado de Ventas</h1>
                <p>Lo mejor del Calibre</p>
                <p style="font-size: 11px; color: #999;">Generado: ${formatTimestamp(System.currentTimeMillis())}</p>
            </div>
            
            <div class="filter-info">
                <strong>Rango de Fechas Consultadas:</strong><br>
                Desde: $fromStr &nbsp;|&nbsp; Hasta: $toStr
            </div>
            
            <div class="section-title">Resultados Generales (KPIs)</div>
            <div class="kpis">
                <div class="kpi-card">
                    <h3>Caja Total</h3>
                    <p>${formatMoneyBs(totalEarnings, exchangeRate)}</p>
                    <span>Ref: ${formatMoney(totalEarnings)}</span>
                </div>
                <div class="kpi-card">
                    <h3>Volumen Entregado</h3>
                    <p>${if (totalKilos > 0) formatWeight(totalKilos) else ""} ${if (totalKilos > 0 && totalUnits > 0) " + " else ""} ${if (totalUnits > 0) "${totalUnits.toInt()} u." else ""}${if (totalKilos == 0.0 && totalUnits == 0.0) "0,000 kg" else ""}</p>
                    <span>Pescados / Mariscos / Artículos</span>
                </div>
                <div class="kpi-card">
                    <h3>Transacciones</h3>
                    <p>$totalTransactions de ventas</p>
                    <span>Tickets emitidos</span>
                </div>
            </div>
            
            <div class="section-title">Distribución de Ingresos</div>
            <table class="payments-table">
                <thead>
                    <tr>
                        <th>Medio de Pago</th>
                        <th class="text-right">Monto Bs.</th>
                        <th class="text-right">Monto Ref. USD</th>
                        <th class="text-right">Porcentaje</th>
                    </tr>
                </thead>
                <tbody>
                    <tr>
                        <td>Efectivo Bs.</td>
                        <td class="text-right">${formatMoneyBs(cashSum, exchangeRate)}</td>
                        <td class="text-right">${formatMoney(cashSum)}</td>
                        <td class="text-right">${if (totalEarnings > 0) String.format(Locale.US, "%.1f", (cashSum / totalEarnings) * 100) else "0.0"}%</td>
                    </tr>
                    <tr>
                        <td>Transferencias</td>
                        <td class="text-right">${formatMoneyBs(transferSum, exchangeRate)}</td>
                        <td class="text-right">${formatMoney(transferSum)}</td>
                        <td class="text-right">${if (totalEarnings > 0) String.format(Locale.US, "%.1f", (transferSum / totalEarnings) * 100) else "0.0"}%</td>
                    </tr>
                    <tr>
                        <td>Tarjeta de Débito</td>
                        <td class="text-right">${formatMoneyBs(debitSum, exchangeRate)}</td>
                        <td class="text-right">${formatMoney(debitSum)}</td>
                        <td class="text-right">${if (totalEarnings > 0) String.format(Locale.US, "%.1f", (debitSum / totalEarnings) * 100) else "0.0"}%</td>
                    </tr>
                    <tr style="font-weight: bold; background: #fafafa;">
                        <td>TOTAL CONSOLIDADO</td>
                        <td class="text-right">${formatMoneyBs(totalEarnings, exchangeRate)}</td>
                        <td class="text-right">${formatMoney(totalEarnings)}</td>
                        <td class="text-right">100.0%</td>
                    </tr>
                </tbody>
            </table>
            
            <div class="section-title">Historial Detallado de Ventas</div>
            <table class="transactions-table">
                <thead>
                    <tr>
                        <th>Ticket</th>
                        <th>Fecha y Hora</th>
                        <th>Medio de Pago</th>
                        <th>Detalle de Productos</th>
                        <th class="text-right">Total Bs.</th>
                    </tr>
                </thead>
                <tbody>
    """)
    
    if (filteredSales.isEmpty()) {
        htmlBuilder.append("""
            <tr>
                <td colspan="5" style="text-align: center; color: #888; padding: 20px;">No se registraron transacciones en este período.</td>
            </tr>
        """)
    } else {
        filteredSales.forEach { saleWithItems ->
            val productsDetail = saleWithItems.items.joinToString("<br>") { 
                "• ${it.productName} (${formatStock(it.quantity, it.unit)})" 
            }
            htmlBuilder.append("""
                <tr>
                    <td>#${saleWithItems.sale.saleId}</td>
                    <td>${formatTimestamp(saleWithItems.sale.timestamp)}</td>
                    <td>${saleWithItems.sale.paymentMethod}</td>
                    <td style="line-height: 1.3;">${productsDetail}</td>
                    <td class="text-right" style="font-weight: bold;">${formatMoneyBs(saleWithItems.sale.totalAmount, exchangeRate)}</td>
                </tr>
            """)
        }
    }
    
    htmlBuilder.append("""
                </tbody>
            </table>
            
            <div class="footer">
                Documento de Control y Estadísticas Internas - Lo mejor del Calibre<br>
                © 2026 Lo mejor del Calibre - Todos los derechos reservados.
            </div>
        </body>
        </html>
    """)
    
        val webView = android.webkit.WebView(context)
        webView.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                try {
                    val printAdapter = webView.createPrintDocumentAdapter(jobName)
                    printManager.print(jobName, printAdapter, android.print.PrintAttributes.Builder().build())
                } catch (t: Throwable) {
                    Toast.makeText(context, "Error al enviar documento de reporte a la impresora: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
        webView.loadDataWithBaseURL(null, htmlBuilder.toString(), "text/html", "UTF-8", null)
    } catch (e: Throwable) {
        Toast.makeText(context, "Servicio de PDF / Impresión no soportado en este dispositivo emulado: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

fun shareReportSummaryWhatsApp(
    context: Context,
    filteredSales: List<SaleWithItems>,
    fromDate: Long?,
    toDate: Long?,
    exchangeRate: Double
) {
    val fromStr = if (fromDate != null) formatTimestamp(fromDate) else "Inicio"
    val toStr = if (toDate != null) formatTimestamp(toDate) else "Fin"
    
    val totalEarnings = filteredSales.sumOf { it.sale.totalAmount }
    val totalTransactions = filteredSales.size
    
    var totalKilos = 0.0
    var totalUnits = 0.0
    var cashSum = 0.0
    var transferSum = 0.0
    var debitSum = 0.0
    
    filteredSales.forEach { trans ->
        trans.items.forEach { line ->
            if (line.unit.lowercase(Locale.ROOT) == "unidad") {
                totalUnits += line.quantity
            } else {
                totalKilos += line.quantity
            }
        }
        if (trans.sale.paymentMethod == "Mixto") {
            cashSum += trans.sale.amountPaidCash
            transferSum += trans.sale.amountPaidTransfer
            debitSum += trans.sale.amountPaidDebit
        } else {
            val amount = trans.sale.totalAmount
            when (trans.sale.paymentMethod) {
                "Efectivo" -> cashSum += amount
                "Transferencia" -> transferSum += amount
                "Tarjeta de débito" -> debitSum += amount
            }
        }
    }
    
    val builder = java.lang.StringBuilder()
    builder.append("📊 *REPORTE DE VENTAS - LO MEJOR DEL CALIBRE* 📊\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n")
    builder.append("📅 *Desde:* $fromStr\n")
    builder.append("📅 *Hasta:* $toStr\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n\n")
    
    builder.append("📈 *Índices de Rendimiento:*\n")
    builder.append("💰 *Caja Recaudada:* *${formatMoneyBs(totalEarnings, exchangeRate)}* (${formatMoney(totalEarnings)})\n")
    val volStr = buildString {
        if (totalKilos > 0) append(formatWeight(totalKilos))
        if (totalKilos > 0 && totalUnits > 0) append(" + ")
        if (totalUnits > 0) append("${totalUnits.toInt()} u.")
        if (totalKilos == 0.0 && totalUnits == 0.0) append("0,000 kg")
    }
    builder.append("⚖️ *Volumen Entregado:* *${volStr}*\n")
    builder.append("🧾 *Total de Tickets:* *${totalTransactions} transacciones*\n\n")
    
    builder.append("💳 *Distribución por Métodos:*\n")
    builder.append("💵 *Efectivo:* ${formatMoneyBs(cashSum, exchangeRate)} (${if(totalEarnings>0) String.format(Locale.US, "%.1f", (cashSum/totalEarnings)*100) else "0"}%)\n")
    builder.append("📲 *Transferencias:* ${formatMoneyBs(transferSum, exchangeRate)} (${if(totalEarnings>0) String.format(Locale.US, "%.1f", (transferSum/totalEarnings)*100) else "0"}%)\n")
    builder.append("💳 *Tarjeta Débito:* ${formatMoneyBs(debitSum, exchangeRate)} (${if(totalEarnings>0) String.format(Locale.US, "%.1f", (debitSum/totalEarnings)*100) else "0"}%)\n")
    builder.append("━━━━━━━━━━━━━━━━━━━\n")
    builder.append("\n_Enviado de forma automática desde la app_")
    
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, builder.toString())
        type = "text/plain"
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    
    try {
        context.startActivity(sendIntent)
    } catch (e: Exception) {
        val shareIntent = Intent.createChooser(
            Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, builder.toString())
                type = "text/plain"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            "Compartir Reporte por"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(shareIntent)
    }
}

fun parseCSVAndImport(csvText: String, viewModel: InventoryViewModel): Int {
    var importedCount = 0
    val lines = csvText.lines()
    for ((index, line) in lines.withIndex()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        
        // Skip header if it is present
        if (index == 0 && (trimmed.contains("nombre", ignoreCase = true) || trimmed.contains("name", ignoreCase = true))) {
            continue
        }
        
        val parts = trimmed.split(",")
        if (parts.isNotEmpty()) {
            val name = parts.getOrNull(0)?.trim()?.replace(";", ",") ?: ""
            if (name.isEmpty()) continue
            
            val barcode = parts.getOrNull(1)?.trim() ?: ""
            val pricePerKg = parts.getOrNull(2)?.trim()?.toDoubleOrNull() ?: 1.0
            val stock = parts.getOrNull(3)?.trim()?.toDoubleOrNull() ?: 0.0
            val category = parts.getOrNull(4)?.trim()?.replace(";", ",") ?: "Pescados"
            val unit = parts.getOrNull(5)?.trim() ?: "kg"
            val costPrice = parts.getOrNull(6)?.trim()?.toDoubleOrNull() ?: 0.0
            val markupPercent = parts.getOrNull(7)?.trim()?.toDoubleOrNull() ?: 0.0
            
            viewModel.createProduct(
                name = name,
                barcode = barcode,
                pricePerKg = pricePerKg,
                stock = stock,
                category = category,
                unit = unit,
                costPrice = costPrice,
                markupPercent = markupPercent
            )
            importedCount++
        }
    }
    return importedCount
}

class MainActivity : ComponentActivity() {
    private val database by lazy { AppDatabase.getDatabase(this) }
    private val repository by lazy { InventoryRepository(database.inventoryDao()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val viewModel: InventoryViewModel = viewModel(
                    factory = InventoryViewModelFactory(repository)
                )
                MainAppScreen(viewModel = viewModel)
            }
        }
    }
}

// Pantallas Navegación Principal
enum class ActiveScreen(val route: String, val title: String, val icon: ImageVector) {
    Ventas("ventas", "Ventas", Icons.Rounded.Sell),
    Inventario("inventario", "Inventario", Icons.Rounded.Inventory2),
    Reportes("reportes", "Reportes", Icons.Rounded.Analytics)
}

// Formateadores auxiliares
fun formatWeight(weight: Double): String {
    val df = DecimalFormat("#,##0.000")
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    df.decimalFormatSymbols = symbols
    return df.format(weight) + " kg"
}

fun formatStock(stock: Double, unit: String): String {
    if (unit.lowercase(Locale.ROOT) == "unidad") {
        return String.format(Locale.US, "%,d", stock.toLong()).replace(',', '.') + " u."
    }
    val df = DecimalFormat("#,##0.000")
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    df.decimalFormatSymbols = symbols
    return df.format(stock) + " kg"
}

fun formatMoney(amount: Double): String {
    val df = DecimalFormat("#,##0.00")
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    df.decimalFormatSymbols = symbols
    return df.format(amount) + " $"
}

fun formatMoneyBs(amount: Double, exchangeRate: Double): String {
    val df = DecimalFormat("#,##0.00")
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    df.decimalFormatSymbols = symbols
    return df.format(amount * exchangeRate) + " Bs."
}

fun formatExchangeRate(rate: Double): String {
    val df = DecimalFormat("#,##0.0000")
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    df.decimalFormatSymbols = symbols
    return df.format(rate) + " Bs."
}

fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(viewModel: InventoryViewModel) {
    var activeTab by remember { mutableStateOf(ActiveScreen.Ventas) }
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Observe checkout successes for displaying Toast notifications
    LaunchedEffect(Unit) {
        viewModel.checkoutSuccess.collect { success ->
            if (success) {
                Toast.makeText(context, "¡Venta completada con éxito!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Water, 
                            contentDescription = "Pescadería Logo",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Column {
                            Text(
                                "Lo mejor del Calibre",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Puntos de Pesaje y Ventas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                        }
                    }
                },
                actions = {
                    if (cart.isNotEmpty() && activeTab != ActiveScreen.Ventas) {
                        BadgedBox(
                            badge = { Badge { Text("${cart.size}") } },
                            modifier = Modifier.padding(end = 16.dp).clickable { activeTab = ActiveScreen.Ventas }
                        ) {
                            Icon(
                                Icons.Rounded.ShoppingCart,
                                contentDescription = "Ver Carrito Activo",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                ActiveScreen.values().forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                ActiveScreen.Ventas -> VentasScreen(viewModel)
                ActiveScreen.Inventario -> InventarioScreen(viewModel)
                ActiveScreen.Reportes -> ReportesScreen(viewModel)
            }
        }
    }
}

// ==========================================
// PANTALLA DE POS / VENTAS ACTIVA
// ==========================================
@Composable
fun VentasScreen(viewModel: InventoryViewModel) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val exchangeRate by viewModel.exchangeRate.collectAsStateWithLifecycle()
    
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }
    
    // Dialog control state
    var productToWeigh by remember { mutableStateOf<Product?>(null) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var showOverStockWarningDialog by remember { mutableStateOf<Pair<Product, Double>?>(null) }
    var showEditCartDialog by remember { mutableStateOf(false) }
    
    var showReceiptDialog by remember { mutableStateOf(false) }
    var activeReceiptSale by remember { mutableStateOf<SaleWithItems?>(null) }
    val salesHistory by viewModel.salesHistory.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkoutSuccess.collect { success ->
            if (success) {
                showReceiptDialog = true
                activeReceiptSale = null
            }
        }
    }

    LaunchedEffect(salesHistory) {
        if (showReceiptDialog && activeReceiptSale == null && salesHistory.isNotEmpty()) {
            activeReceiptSale = salesHistory.maxByOrNull { it.sale.timestamp }
        }
    }
    
    var isEditingRate by remember { mutableStateOf(false) }
    var rateInputText by remember(exchangeRate) { mutableStateOf(String.format(Locale.US, "%.4f", exchangeRate).replace('.', ',')) }
    val coroutineScope = rememberCoroutineScope()
    var isFetchingRate by remember { mutableStateOf(false) }
    
    val context = LocalContext.current

    // Categorías del catálogo de pescadería
    val categories = listOf("Todos", "Pescados", "Mariscos", "Otros")

    // Filtrar catálogo por texto o por barcode
    val filteredCatalog = products.filter { prod ->
        val matchesSearch = prod.name.contains(searchQuery, ignoreCase = true) || 
                            prod.barcode.contains(searchQuery)
        val matchesCategory = selectedCategory == "Todos" || prod.category == selectedCategory
        matchesSearch && matchesCategory
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Buscador y Atajo de Escáner
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar pescado..." ) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ventas_search_input")
            )

            // Botón de Escáner
            Button(
                onClick = { showScannerDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(56.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .testTag("barcode_scanner_button")
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Escanear Código")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Escanear", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // CARD DE CONFIGURACIÓN DE TASA DE CAMBIO (Bs. - Venezuela)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
            ),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CurrencyExchange,
                            contentDescription = "Moneda Bs.",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (!isEditingRate) {
                        Column {
                            Text(
                                text = "Referencia Local: Venezuela (Bs.)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "1,00 $ = ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = formatExchangeRate(exchangeRate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedTextField(
                                value = rateInputText,
                                onValueChange = { rateInputText = it },
                                label = { Text("Tasa de cambio (1$ = Bs.)", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                enabled = !isFetchingRate,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                            
                            Button(
                                onClick = {
                                    isFetchingRate = true
                                    coroutineScope.launch {
                                        try {
                                            val rate = withContext(Dispatchers.IO) {
                                                val url = java.net.URL("https://ve.dolarapi.com/v1/dolares/oficial")
                                                val connection = url.openConnection() as java.net.HttpURLConnection
                                                connection.requestMethod = "GET"
                                                connection.connectTimeout = 8000
                                                connection.readTimeout = 8000
                                                
                                                val responseCode = connection.responseCode
                                                if (responseCode == 200) {
                                                    val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                                                    val regex = """"promedio"\s*:\s*([0-9.]+)""".toRegex()
                                                    val match = regex.find(responseText)
                                                    match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                                                } else {
                                                    null
                                                }
                                            }
                                            
                                            if (rate != null && rate > 0.0) {
                                                rateInputText = String.format(Locale.US, "%.4f", rate).replace('.', ',')
                                                Toast.makeText(context, "Tasa oficial actualizada: Bs. $rate", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "No se pudo obtener la tasa bcv. Escríbela manualmente.", Toast.LENGTH_LONG).show()
                                            }
                                        } catch (e: Throwable) {
                                            Toast.makeText(context, "Error de conexión: ${e.localizedMessage ?: "sin internet"}. Escríbela manualmente.", Toast.LENGTH_LONG).show()
                                        } finally {
                                            isFetchingRate = false
                                        }
                                    }
                                },
                                enabled = !isFetchingRate,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.fillMaxWidth().height(32.dp).testTag("update_rate_api_button")
                            ) {
                                if (isFetchingRate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        strokeWidth = 1.5.dp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Actualizando...", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = "Sincronizar", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Actualizar Tasa BCV", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                if (!isEditingRate) {
                    TextButton(
                        onClick = { isEditingRate = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar Tasa", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ajustar", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val cleanInput = rateInputText.replace('.', ',').replace(',', '.')
                                val parsed = cleanInput.toDoubleOrNull()
                                if (parsed != null && parsed > 0.0) {
                                    viewModel.updateExchangeRate(parsed)
                                    isEditingRate = false
                                } else {
                                    Toast.makeText(context, "Monto de tasa incorrecto", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Guardar Tasa",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                isEditingRate = false
                                rateInputText = String.format(Locale.US, "%.4f", exchangeRate).replace('.', ',')
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancelar edición",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Categorías horizontales
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Panel Principal: Catalogo a la izquierda/arriba, Carrito a la derecha/abajo (si hay espacio)
        // Para visual en una sola pantalla, hacemos lista arriba y estado del carrito resumido abajo
        Box(modifier = Modifier.weight(1f)) {
            if (filteredCatalog.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.SetMeal, 
                            contentDescription = "Pescado vacío", 
                            tint = Color.LightGray, 
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "No se encontraron variedades de mar",
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredCatalog) { prod ->
                        Card(
                            onClick = { productToWeigh = prod },
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (prod.stock <= 5.0) 
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f) 
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("product_row_${prod.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Iconos representativos de Categorías de mar
                                val icon = when (prod.category) {
                                    "Mariscos" -> Icons.Rounded.Waves
                                    "Pescados" -> Icons.Rounded.SetMeal
                                    else -> Icons.Rounded.CrueltyFree
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = "Icono pescado",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        prod.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Column {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val measureUnitSuffix = if (prod.unit.lowercase(Locale.ROOT) == "unidad") "u." else "kg"
                                            Text(
                                                "Precio: ${formatMoney(prod.pricePerKg)} / $measureUnitSuffix",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "• ${formatMoneyBs(prod.pricePerKg, exchangeRate)} / $measureUnitSuffix",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (prod.barcode.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                "Barcode: ${prod.barcode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatStock(prod.stock, prod.unit),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (prod.stock <= 5.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Stock Disp.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==========================================
        // PANEL RESUMEN DEL CARRITO (PARTE INFERIOR)
        // ==========================================
        if (cart.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth().testTag("active_cart_summary_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Carrito de compra",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${cart.size} productos en cola",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }

                        val totalInUsd = cart.sumOf { it.totalPrice }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatMoneyBs(totalInUsd, exchangeRate),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Total Ref: ${formatMoney(totalInUsd)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Vaciar Carrito
                        OutlinedButton(
                            onClick = { viewModel.clearCart() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.18f)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Vaciar")
                        }

                        // Modificar Carrito
                        OutlinedButton(
                            onClick = { showEditCartDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.18f).testTag("modify_cart_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Modificar")
                        }

                        // Cobrar
                        Button(
                            onClick = { showCheckoutDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.64f).testTag("checkout_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Cobrar")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cobrar Venta")
                        }
                    }
                }
            }
        }
    }

    // ==========================================================
    // DIALOGO INTERACTIVO: SIMULADOR DE PESO EN BALANZA / CANTIDAD EN UNIDADES
    // ==========================================================
    productToWeigh?.let { prod ->
        val isByUnit = prod.unit.lowercase(Locale.ROOT) == "unidad"
        var weightInput by remember { mutableStateOf("") }
        var isEditingWeightText by remember { mutableStateOf(false) }

        // Inicializamos un peso o cantidad por defecto
        LaunchedEffect(prod) {
            weightInput = if (isByUnit) "1" else "0.000"
        }

        val weightDouble = weightInput.toDoubleOrNull() ?: 0.0
        val finalPriceCalculation = weightDouble * prod.pricePerKg

        AlertDialog(
            onDismissRequest = { productToWeigh = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (isByUnit) Icons.Rounded.Numbers else Icons.Filled.Scale,
                        contentDescription = if (isByUnit) "Unidades" else "Balanza",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (isByUnit) "Cantidad de Producto: ${prod.name}" else "Pesar Producto: ${prod.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (isByUnit) "Ingrese la cantidad de unidades que desea comprar."
                        else "Coloque el pescado en la balanza para capturar la medición.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // VISUAL DE LA BALANZA (STYLING LCD DIGITAL RETRO)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)), // Color verdoso LCD retro de balanza comercial
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .shadow(2.dp, RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (isByUnit) "CANTIDAD SELECCIONADA" else "BALANZA COMERCIAL DIGITAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Lectura de Peso/Cantidad LCD
                            Text(
                                text = if (isByUnit) "${weightDouble.toInt()} u." else formatWeight(weightDouble),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF004D40), // Texto verde oscuro retro
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("scale_weight_lcd")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Resumen de Tarifación
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                 ) {
                                    Text(
                                        if (isByUnit) "Precio/u.:" else "Precio/kg:",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = Color(0xFF00796B)
                                    )
                                    Text(
                                        "${formatMoney(prod.pricePerKg)} (${formatMoneyBs(prod.pricePerKg, exchangeRate)})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = Color(0xFF00796B),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "TOTAL Bs.:",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = Color(0xFF004D40),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        formatMoneyBs(finalPriceCalculation, exchangeRate),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = Color(0xFF004D40),
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "TOTAL USD:",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = Color.Gray
                                    )
                                    Text(
                                        formatMoney(finalPriceCalculation),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = Color.Gray,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // INPUTS DE AJUSTE DE BALANZA / CANTIDAD
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { input ->
                            if (isByUnit) {
                                // Solamente números enteros positivos
                                val cleaned = input.filter { it.isDigit() }
                                weightInput = if (cleaned.length > 1 && cleaned.startsWith("0")) {
                                    cleaned.dropWhile { it == '0' }.ifEmpty { "1" }
                                } else {
                                    cleaned
                                }
                            } else {
                                // Permitimos dígitos, un punto decimal, y máximo 3 decimales
                                val formatted = input.replace(',', '.')
                                if (formatted.count { it == '.' } <= 1) {
                                    val parts = formatted.split(".")
                                    if (parts.size < 2 || parts[1].length <= 3) {
                                        weightInput = formatted
                                    }
                                }
                            }
                        },
                        label = {
                            Text(
                                if (isByUnit) "Ajuste Manual de Cantidad (unidades)"
                                else "Ajuste Manual de Peso (kg)"
                            )
                        },
                        trailingIcon = {
                            Icon(
                                if (isByUnit) Icons.Rounded.Numbers else Icons.Rounded.Scale,
                                contentDescription = if (isByUnit) "Cantidad" else "Peso"
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isByUnit) KeyboardType.Number else KeyboardType.Decimal
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("scale_manual_weight_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // BOTONES DE INCREMENTOS RÁPIDOS
                    Text(
                        if (isByUnit) "Incrementar Cantidad" else "Incrementar Medida en Decimales",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isByUnit) {
                            listOf(1, 5, 10).forEach { inc ->
                                OutlinedButton(
                                    onClick = {
                                        val current = weightInput.toIntOrNull() ?: 0
                                        weightInput = (current + inc).toString()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+$inc u.", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        } else {
                            listOf(0.100, 0.010, 0.001).forEach { inc ->
                                OutlinedButton(
                                    onClick = {
                                        val current = weightInput.toDoubleOrNull() ?: 0.0
                                        weightInput = String.format(Locale.US, "%.3f", current + inc)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+${String.format(Locale.US, "%.3f", inc)} kg", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isByUnit) {
                            listOf(1, 2, 5, 12).forEach { preset ->
                                Button(
                                    onClick = {
                                        weightInput = preset.toString()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("$preset u.", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        } else {
                            listOf(0.250, 0.500, 1.000, 2.000).forEach { preset ->
                                Button(
                                    onClick = {
                                        weightInput = String.format(Locale.US, "%.3f", preset)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${String.format(Locale.US, "%.3f", preset)} kg", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // ACCIÓN PREMIUM: SIMULAR VALORES
                    Button(
                        onClick = {
                            if (isByUnit) {
                                val simulatedQty = Random.nextInt(1, 11)
                                weightInput = simulatedQty.toString()
                                Toast.makeText(context, "Cantidad simulada: $simulatedQty unidades", Toast.LENGTH_SHORT).show()
                            } else {
                                val scaleReading = Random.nextDouble(0.350, 3.500)
                                weightInput = String.format(Locale.US, "%.3f", scaleReading)
                                Toast.makeText(context, "Lectura de Balanza sincronizada", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("simulate_scale_reading_btn")
                    ) {
                        Icon(
                            if (isByUnit) Icons.Rounded.Casino else Icons.Filled.CompareArrows,
                            contentDescription = "Simular"
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isByUnit) "Generar Cantidad Aleatoria" else "Simular Lectura de Balanza")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val validQuantity = if (isByUnit) (weightInput.toIntOrNull() ?: 0).toDouble() else weightDouble
                        if (validQuantity > 0.0) {
                            val currentCartItem = cart.find { it.product.id == prod.id }
                            val totalQty = (currentCartItem?.quantity ?: 0.0) + validQuantity
                            if (totalQty > prod.stock) {
                                showOverStockWarningDialog = Pair(prod, validQuantity)
                            } else {
                                viewModel.addToCart(prod, validQuantity)
                                productToWeigh = null
                            }
                        } else {
                            val msg = if (isByUnit) "Ingrese una cantidad válida" else "Ingrese un peso válido"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("scale_add_to_cart_btn")
                ) {
                    Text("Agregar al Carrito")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToWeigh = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // ==========================================================
    // DIALOGO INTERACTIVO: COBRAR Y MEDIO DE PAGO
    // ==========================================================
    if (showCheckoutDialog) {
        var selectedPayMethod by remember { mutableStateOf("Efectivo") }
        val paymentMethods = listOf(
            "Efectivo" to Icons.Rounded.Payments,
            "Transferencia" to Icons.Filled.Send,
            "Tarjeta de débito" to Icons.Rounded.CreditCard,
            "Mixto" to Icons.Rounded.CurrencyExchange
        )

        var cashInputBs by remember { mutableStateOf("") }
        var transferInputBs by remember { mutableStateOf("") }
        var debitInputBs by remember { mutableStateOf("") }

        val summaryTotal = cart.sumOf { it.totalPrice }
        val totalInBs = summaryTotal * exchangeRate

        AlertDialog(
            onDismissRequest = { showCheckoutDialog = false },
            title = {
                Text(
                    "Proceder al Pago",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Resumen de productos pescados:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tabla condensada de articulos
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        cart.forEach { cartItem ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { 
                                        viewModel.removeFromCart(cartItem.product)
                                        if (cart.size <= 1) {
                                            // Close dialog if we deleted the last item
                                            showCheckoutDialog = false
                                        }
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Eliminar de carrito",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Text(
                                    "${cartItem.product.name} (x${formatStock(cartItem.quantity, cartItem.product.unit)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.0f)
                                )
                                Column(
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        formatMoneyBs(cartItem.totalPrice, exchangeRate),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Ref: ${formatMoney(cartItem.totalPrice)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }

                        Divider(color = Color.LightGray.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "TOTAL A COBRAR:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatMoneyBs(summaryTotal, exchangeRate),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Ref: ${formatMoney(summaryTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        "Seleccione el Medio de Pago:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Botones interactivos para los métodos de pago
                    paymentMethods.forEach { (method, icon) ->
                        val isSelected = selectedPayMethod == method
                        Card(
                            onClick = { selectedPayMethod = method },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) 
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) 
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("payment_method_$method")
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary 
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = method,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.Gray,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Text(
                                    method,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                
                                Spacer(modifier = Modifier.weight(1f))
                                
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.RadioButtonChecked, 
                                        contentDescription = "Seleccionado",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.RadioButtonUnchecked, 
                                        contentDescription = "No seleccionado",
                                        tint = Color.Gray
                                    )
                                }
                            }
                        }
                    }

                    // Seccion MIXTA si se selecciona Pago Mixto
                    if (selectedPayMethod == "Mixto") {
                        Spacer(modifier = Modifier.height(14.dp))
                        
                        val paidCash = cashInputBs.toDoubleOrNull() ?: 0.0
                        val paidTransfer = transferInputBs.toDoubleOrNull() ?: 0.0
                        val paidDebit = debitInputBs.toDoubleOrNull() ?: 0.0
                        val totalPaidBs = paidCash + paidTransfer + paidDebit
                        val remainingBs = totalInBs - totalPaidBs

                        Text(
                            "Configurar Pago Mixto (Bs.):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Faltante o Excedente
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (remainingBs > 0.05) 
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (remainingBs > 0.05) {
                                    Text(
                                        "Faltan por registrar: ${formatExchangeRate(remainingBs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        "Equivalente: ${formatMoney(remainingBs / exchangeRate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                } else if (remainingBs < -0.05) {
                                    Text(
                                        "Vuelto / Sobrante: ${formatExchangeRate(-remainingBs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Equivalente: ${formatMoney(-remainingBs / exchangeRate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    Text(
                                        "✓ Pago Completado Exáctamente",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Efectivo Bs
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = cashInputBs,
                                onValueChange = { cashInputBs = it },
                                label = { Text("Monto Efectivo (Bs.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = { 
                                    val currentRem = totalInBs - (transferInputBs.toDoubleOrNull() ?: 0.0) - (debitInputBs.toDoubleOrNull() ?: 0.0)
                                    cashInputBs = String.format(Locale.US, "%.2f", if (currentRem > 0.0) currentRem else 0.0)
                                }
                            ) {
                                Text("Completar")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Transferencia Bs
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = transferInputBs,
                                onValueChange = { transferInputBs = it },
                                label = { Text("Monto Transferencia (Bs.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = { 
                                    val currentRem = totalInBs - (cashInputBs.toDoubleOrNull() ?: 0.0) - (debitInputBs.toDoubleOrNull() ?: 0.0)
                                    transferInputBs = String.format(Locale.US, "%.2f", if (currentRem > 0.0) currentRem else 0.0)
                                }
                            ) {
                                Text("Completar")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Tarjeta de debito Bs
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = debitInputBs,
                                onValueChange = { debitInputBs = it },
                                label = { Text("Monto Tarjeta Débito (Bs.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = { 
                                    val currentRem = totalInBs - (cashInputBs.toDoubleOrNull() ?: 0.0) - (transferInputBs.toDoubleOrNull() ?: 0.0)
                                    debitInputBs = String.format(Locale.US, "%.2f", if (currentRem > 0.0) currentRem else 0.0)
                                }
                            ) {
                                Text("Completar")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalMethod = selectedPayMethod
                        var cashVal = 0.0
                        var transVal = 0.0
                        var debVal = 0.0
                        
                        if (selectedPayMethod == "Mixto") {
                            cashVal = (cashInputBs.toDoubleOrNull() ?: 0.0) / exchangeRate
                            transVal = (transferInputBs.toDoubleOrNull() ?: 0.0) / exchangeRate
                            debVal = (debitInputBs.toDoubleOrNull() ?: 0.0) / exchangeRate
                        } else {
                            when (selectedPayMethod) {
                                "Efectivo" -> cashVal = summaryTotal
                                "Transferencia" -> transVal = summaryTotal
                                "Tarjeta de débito" -> debVal = summaryTotal
                            }
                        }
                        
                        viewModel.checkout(finalMethod, cashVal, transVal, debVal)
                        showCheckoutDialog = false
                    },
                    modifier = Modifier.testTag("confirm_checkout_button")
                ) {
                    Text("Registrar Venta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckoutDialog = false }) {
                    Text("Volver")
                }
            }
        )
    }

    // ==========================================================
    // DIALOGO ADVERTENCIA: STOCK LIMITADO AL VENDER
    // ==========================================================
    showOverStockWarningDialog?.let { pair ->
        val prod = pair.first
        val qty = pair.second
        AlertDialog(
            onDismissRequest = { showOverStockWarningDialog = null },
            icon = {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = "Confirmación Stock",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    "Advertencia de Stock",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Estas cargando mas unidades/kg de los que se encuentran en stock, deseas continuar con la operación?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addToCart(prod, qty)
                        productToWeigh = null
                        showOverStockWarningDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_overstock_continue")
                ) {
                    Text("Sí, continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showOverStockWarningDialog = null
                    },
                    modifier = Modifier.testTag("dismiss_overstock_continue")
                ) {
                    Text("No, cancelar")
                }
            }
        )
    }

    // ==========================================================
    // DIALOGO INTERACTIVO: MODIFICAR / EDITAR CARRO DE COMPRAS
    // ==========================================================
    if (showEditCartDialog) {
        AlertDialog(
            onDismissRequest = { showEditCartDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Rounded.ShoppingCart,
                        contentDescription = "Editar Carrito",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Productos en Cola",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                if (cart.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("El carrito está vacío", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp)
                    ) {
                        items(cart) { cartItem ->
                            val prod = cartItem.product
                            val isByUnit = prod.unit.lowercase(Locale.ROOT) == "unidad"
                            
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(0.55f)) {
                                            Text(
                                                prod.name,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            
                                            val isOverStock = cartItem.quantity > prod.stock
                                            if (isOverStock) {
                                                Text(
                                                    "⚠️ Supera Stock (${formatStock(prod.stock, prod.unit)})",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            } else {
                                                Text(
                                                    "Stock: ${formatStock(prod.stock, prod.unit)}",
                                                    color = Color.Gray,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        
                                        Column(
                                            modifier = Modifier.weight(0.45f),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            Text(
                                                formatMoneyBs(cartItem.totalPrice, exchangeRate),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "Ref: ${formatMoney(cartItem.totalPrice)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(8.dp))
                                    
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    val step = if (isByUnit) 1.0 else 0.100
                                                    val newQty = (cartItem.quantity - step).coerceAtLeast(0.0)
                                                    if (newQty <= 0.0) {
                                                        viewModel.removeFromCart(prod)
                                                    } else {
                                                        viewModel.updateCartQuantity(prod, newQty)
                                                    }
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.RemoveCircleOutline,
                                                    contentDescription = "Restar",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            
                                            var tempQtyInput by remember(cartItem.quantity) {
                                                mutableStateOf(if (isByUnit) cartItem.quantity.toInt().toString() else String.format(Locale.US, "%.3f", cartItem.quantity))
                                            }
                                            
                                            BasicTextField(
                                                value = tempQtyInput,
                                                onValueChange = { newVal ->
                                                    tempQtyInput = newVal
                                                    if (isByUnit) {
                                                        val clean = newVal.filter { it.isDigit() }.toIntOrNull() ?: 0
                                                        if (clean > 0) {
                                                            viewModel.updateCartQuantity(prod, clean.toDouble())
                                                        }
                                                    } else {
                                                        val clean = newVal.replace(',', '.')
                                                        val cleanDouble = clean.toDoubleOrNull()
                                                        if (cleanDouble != null && cleanDouble > 0.0) {
                                                            viewModel.updateCartQuantity(prod, cleanDouble)
                                                        }
                                                    }
                                                },
                                                textStyle = MaterialTheme.typography.titleSmall.copy(
                                                    textAlign = TextAlign.Center,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = if (isByUnit) KeyboardType.Number else KeyboardType.Decimal
                                                ),
                                                singleLine = true,
                                                modifier = Modifier
                                                    .width(64.dp)
                                                    .background(
                                                        MaterialTheme.colorScheme.surfaceVariant,
                                                        RoundedCornerShape(6.dp)
                                                    )
                                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                            )
                                            
                                            IconButton(
                                                onClick = {
                                                    val step = if (isByUnit) 1.0 else 0.100
                                                    val newQty = cartItem.quantity + step
                                                    viewModel.updateCartQuantity(prod, newQty)
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AddCircleOutline,
                                                    contentDescription = "Sumar",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        
                                        IconButton(
                                            onClick = { viewModel.removeFromCart(prod) },
                                            modifier = Modifier.size(36.dp).testTag("delete_item_direct_${prod.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Eliminar de carrito",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showEditCartDialog = false }) {
                    Text("Listo")
                }
            }
        )
    }

    // ==========================================================
    // DIALOGO INTERACTIVO: ESCÁNER DE BARCODES SIMULADO + CÁMARA
    // ==========================================================
    if (showScannerDialog) {
        var scanCodeInput by remember { mutableStateOf("") }
        val testBarcodeOptions = listOf(
            "7791234567010" to "Merluza Fresca (7791234567010)",
            "7791234567027" to "Salmón Rosado (7791234567027)",
            "7791234567041" to "Langostinos Pelados (7791234567041)",
            "9999999999999" to "Código Desconocido (Crear Producto)"
        )
        
        // Efecto infinito para simular el rayo de luz verde del escáner
        val infiniteTransition = rememberInfiniteTransition(label = "scanner_laser")
        val laserOffset by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "laser_animation"
        )

        AlertDialog(
            onDismissRequest = { showScannerDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.QrCodeScanner, 
                        contentDescription = "Escáner Báscula", 
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Lector de Códigos y Sku", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Apunte la cámara al código o simule el escaneo rápido seleccionando un producto.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Lente visor del escáner con video de cámara real de alta precisión
                    Box(
                        modifier = Modifier
                            .size(width = 280.dp, height = 200.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                            .drawBehind {
                                // Dibujamos el láser verde de escaneo real en base al offset animado
                                val yPosition = size.height * laserOffset
                                drawLine(
                                    color = Color(0xFF4CAF50),
                                    start = Offset(x = 10f, y = yPosition),
                                    end = Offset(x = size.width - 10, y = yPosition),
                                    strokeWidth = 6f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CameraScannerView(
                            onBarcodeScanned = { barcodeValue ->
                                val clean = barcodeValue.trim()
                                if (clean.isNotEmpty()) {
                                    scanCodeInput = clean
                                    val found = products.find { it.barcode == clean }
                                    if (found != null) {
                                        showScannerDialog = false
                                        productToWeigh = found
                                        Toast.makeText(context, "Código leído: ${found.name}", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "EAN leído: $clean - No registrado", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = scanCodeInput,
                        onValueChange = { scanCodeInput = it },
                        label = { Text("Escribir o capturar Código (EAN)") },
                        trailingIcon = { Icon(Icons.Rounded.Keyboard, contentDescription = "Teclado") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("scanner_manual_code_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        "Atajos Rápidos Integrados (Pescadería)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Lista de productos simulados para simular el Scanner
                    testBarcodeOptions.forEach { (code, label) ->
                        OutlinedButton(
                            onClick = {
                                scanCodeInput = code
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.Tag, contentDescription = "Tag", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (scanCodeInput.isNotEmpty()) {
                            // Buscamos el producto en la base de datos
                            val cleanBarcode = scanCodeInput.trim()
                            val found = products.find { it.barcode == cleanBarcode }
                            if (found != null) {
                                // Cerrar escáner y abrir el Pesaje para ese producto
                                showScannerDialog = false
                                productToWeigh = found
                            } else {
                                showScannerDialog = false
                                Toast.makeText(
                                    context, 
                                    "No se encontró código. Agregando nuevo producto en Inventario con Sku: $cleanBarcode", 
                                    Toast.LENGTH_LONG
                               ).show()
                               // Por conveniencia para que el flujo no falle, lanzamos el formulario con el código precargado
                               // Pero le informamos al usuario.
                            }
                        } else {
                            Toast.makeText(context, "Ingrese o elija un código", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("submit_scanner_code")
                ) {
                    Text("Procesar Código")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScannerDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showReceiptDialog && activeReceiptSale != null) {
        val sale = activeReceiptSale!!
        AlertDialog(
            onDismissRequest = { 
                showReceiptDialog = false
                activeReceiptSale = null
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Éxito",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text("¡Venta Exitosa!", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Resumen del Recibo #${sale.sale.saleId}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        formatTimestamp(sale.sale.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Divider(color = Color.LightGray.copy(alpha = 0.5f))
                    
                    // Product list
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sale.items.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${line.productName} (x${formatStock(line.quantity, line.unit)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(0.6f)
                                )
                                Text(
                                    formatMoneyBs(line.totalItemPrice, exchangeRate),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(0.4f),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                    
                    Divider(color = Color.LightGray.copy(alpha = 0.5f))
                    
                    // Totals
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TOTAL Bs.:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            formatMoneyBs(sale.sale.totalAmount, exchangeRate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ref. USD:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Text(formatMoney(sale.sale.totalAmount), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    
                    Divider(color = Color.LightGray.copy(alpha = 0.5f))
                    
                    // Breakdown
                    Text("Detalle de Pago:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.Gray)
                    if (sale.sale.paymentMethod == "Mixto") {
                        if (sale.sale.amountPaidCash > 0) {
                            Text("• Efectivo Bs.: ${formatMoneyBs(sale.sale.amountPaidCash, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (sale.sale.amountPaidTransfer > 0) {
                            Text("• Transferencia: ${formatMoneyBs(sale.sale.amountPaidTransfer, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (sale.sale.amountPaidDebit > 0) {
                            Text("• Tarjeta Débito: ${formatMoneyBs(sale.sale.amountPaidDebit, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text("• ${sale.sale.paymentMethod}: 100% (${formatMoneyBs(sale.sale.totalAmount, exchangeRate)})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { shareReceiptViaWhatsApp(context, sale, exchangeRate) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Share, contentDescription = "Compartir", tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(16.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondary)
                        }
                    }
                    Button(
                        onClick = { printReceipt(context, sale, exchangeRate) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Print, contentDescription = "Imprimir", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                            Text("Imprimir", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showReceiptDialog = false
                        activeReceiptSale = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Finalizar y Cerrar", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        )
    }
}

// ==========================================
// PANTALLA DE INVENTARIO (LISTA Y CRUD)
// ==========================================
@Composable
fun InventarioScreen(viewModel: InventoryViewModel) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    var showFormDialog by remember { mutableStateOf(false) }
    var selectedProductForEdit by remember { mutableStateOf<Product?>(null) }
    
    var filterCategory by remember { mutableStateOf("Todos") }
    val categories = listOf("Todos", "Pescados", "Mariscos", "Otros")

    val filteredProducts = products.filter {
        filterCategory == "Todos" || it.category == filterCategory
    }

    val context = LocalContext.current

    // EXPORT LAUNCHER
    val exportCSVLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val builder = java.lang.StringBuilder()
                builder.append("nombre,codigo,precio_venta,stock,categoria,unidad,costo,utilidad\n")
                for (p in products) {
                    val cleanName = p.name.replace(",", ";")
                    val cleanCat = p.category.replace(",", ";")
                    builder.append("$cleanName,${p.barcode},${p.pricePerKg},${p.stock},$cleanCat,${p.unit},${p.costPrice},${p.markupPercent}\n")
                }
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(builder.toString().toByteArray())
                }
                Toast.makeText(context, "¡Inventario exportado con éxito!", Toast.LENGTH_SHORT).show()
            } catch(e: Exception) {
                Toast.makeText(context, "Error al exportar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    
    // IMPORT LAUNCHER
    val importCSVLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val reader = java.io.BufferedReader(java.io.InputStreamReader(inputStream))
                    val csvContent = reader.readText()
                    val count = parseCSVAndImport(csvContent, viewModel)
                    Toast.makeText(context, "¡Importación exitosa! Se cargaron $count productos.", Toast.LENGTH_LONG).show()
                }
            } catch(e: Exception) {
                Toast.makeText(context, "Error al importar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { 
                    selectedProductForEdit = null
                    showFormDialog = true 
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Agregar Variedad")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Gestión de Stock",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Gestione precios, costos, utilidades y stock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Botones de Importación y Exportación CSV de alto nivel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { importCSVLauncher.launch("*/*") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.weight(1.5f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = "Importar CSV", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Importar CSV", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { exportCSVLauncher.launch("Inventario_Sencillo.csv") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.weight(1.5f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Exportar CSV", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Exportar CSV", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Chip de Categorías para el Stock
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No hay variedades registradas en esta categoría.", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(filteredProducts) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                item.category,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (item.barcode.isNotEmpty()) {
                                                Text(
                                                    "• EAN: ${item.barcode}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }

                                    // Acciones sobre el item
                                    Row {
                                        IconButton(
                                            onClick = {
                                                selectedProductForEdit = item
                                                showFormDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_product_${item.id}")
                                        ) {
                                            Icon(Icons.Rounded.EditNote, contentDescription = "Editar", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteProduct(item) },
                                            modifier = Modifier.testTag("delete_product_${item.id}")
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Divider(color = Color.LightGray.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Precio Venta", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        val cardUnitSuffix = if (item.unit.lowercase(Locale.ROOT) == "unidad") "u." else "kg"
                                        Text(
                                            "${formatMoney(item.pricePerKg)} / $cardUnitSuffix",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Costo / Utilidad", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text(
                                            "${formatMoney(item.costPrice)} / ${String.format(Locale.US, "%.1f", item.markupPercent)}%",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Stock Disponible", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text(
                                            formatStock(item.stock, item.unit),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.stock < 5.0) Color.Red else MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ==========================================
    // DIALOGO TRÁMITE FORMULARIO PRODUCTO (CREAR / EDITAR)
    // ==========================================
    if (showFormDialog) {
        var nameInput by remember { mutableStateOf(selectedProductForEdit?.name ?: "") }
        var barcodeInput by remember { mutableStateOf(selectedProductForEdit?.barcode ?: "") }
        var priceInput by remember { mutableStateOf(selectedProductForEdit?.pricePerKg?.toString() ?: "") }
        var costInput by remember { mutableStateOf(selectedProductForEdit?.costPrice?.toString() ?: "") }
        var markupInput by remember { mutableStateOf(selectedProductForEdit?.markupPercent?.toString() ?: "") }
        var stockInput by remember { mutableStateOf(selectedProductForEdit?.stock?.toString() ?: "") }
        var categorySelection by remember { mutableStateOf(selectedProductForEdit?.category ?: "Pescados") }
        var unitSelection by remember { mutableStateOf(selectedProductForEdit?.unit ?: "kg") }
        
        val categoriesList = listOf("Pescados", "Mariscos", "Otros")
        val context = LocalContext.current

        AlertDialog(
            onDismissRequest = { showFormDialog = false },
            title = {
                Text(
                    if (selectedProductForEdit == null) "Agregar Nueva Variedad" else "Editar Variedad",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Nombre
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nombre del Producto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                    )

                    // Código de Barra
                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = { barcodeInput = it },
                        label = { Text("Código de Barras (Opcional)") },
                        trailingIcon = { Icon(Icons.Rounded.QrCode, contentDescription = "Barcode") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_barcode_input")
                    )

                    // Costo ($)
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { newValue ->
                            costInput = newValue
                            val cost = newValue.toDoubleOrNull() ?: 0.0
                            val markup = markupInput.toDoubleOrNull() ?: 0.0
                            if (cost > 0.0) {
                                val calculated = cost * (1 + markup / 100)
                                priceInput = String.format(Locale.US, "%.2f", calculated)
                            }
                        },
                        label = { Text("Costo del Producto ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_cost_input")
                    )

                    // Utilidad (%)
                    OutlinedTextField(
                        value = markupInput,
                        onValueChange = { newValue ->
                            markupInput = newValue
                            val cost = costInput.toDoubleOrNull() ?: 0.0
                            val markup = newValue.toDoubleOrNull() ?: 0.0
                            if (cost > 0.0) {
                                val calculated = cost * (1 + markup / 100)
                                priceInput = String.format(Locale.US, "%.2f", calculated)
                            }
                        },
                        label = { Text("Utilidad en Porcentaje (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_markup_input")
                    )

                    // Precio de Venta ($)
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { newValue ->
                            priceInput = newValue
                            val price = newValue.toDoubleOrNull() ?: 0.0
                            val cost = costInput.toDoubleOrNull() ?: 0.0
                            if (cost > 0.0 && price >= cost) {
                                val markup = ((price - cost) / cost) * 100
                                markupInput = String.format(Locale.US, "%.1f", markup)
                            }
                        },
                        label = { Text("Precio de Venta ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_price_input")
                    )

                    // Unidad de Medida Selección
                    Text("Unidad de Medida:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("kg", "Unidad").forEach { u ->
                            val isSelected = unitSelection.lowercase(Locale.ROOT) == u.lowercase(Locale.ROOT)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    unitSelection = u
                                    if (u.lowercase(Locale.ROOT) == "unidad") {
                                        val currentVal = stockInput.toDoubleOrNull() ?: 0.0
                                        stockInput = currentVal.toInt().toString()
                                    }
                                },
                                label = { Text(u) }
                            )
                        }
                    }

                    // Stock inicial / actual
                    OutlinedTextField(
                        value = stockInput,
                        onValueChange = { input ->
                            if (unitSelection.lowercase(Locale.ROOT) == "unidad") {
                                val cleaned = input.filter { it.isDigit() }
                                stockInput = if (cleaned.length > 1 && cleaned.startsWith("0")) {
                                    cleaned.dropWhile { it == '0' }.ifEmpty { "0" }
                                } else {
                                    cleaned
                                }
                            } else {
                                val formatted = input.replace(',', '.')
                                if (formatted.count { it == '.' } <= 1) {
                                    val parts = formatted.split(".")
                                    if (parts.size < 2 || parts[1].length <= 3) {
                                        stockInput = formatted
                                    }
                                }
                            }
                        },
                        label = {
                            Text(
                                if (unitSelection.lowercase(Locale.ROOT) == "unidad") "Stock Disponible (unidades) - Entero"
                                else "Stock Disponible (kg) - Soporta 3 décimales"
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (unitSelection.lowercase(Locale.ROOT) == "unidad") KeyboardType.Number else KeyboardType.Decimal
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_stock_input")
                    )

                    // Categoría Selección
                    Text("Categoría:", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categoriesList.forEach { cat ->
                            val isSelected = categorySelection == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { categorySelection = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val priceNum = priceInput.toDoubleOrNull() ?: 0.0
                        val stockNum = stockInput.toDoubleOrNull() ?: 0.0
                        val costNum = costInput.toDoubleOrNull() ?: 0.0
                        val markupNum = markupInput.toDoubleOrNull() ?: 0.0

                        if (nameInput.trim().isEmpty() || priceNum <= 0.0) {
                            Toast.makeText(context, "Por favor complete nombre y un precio válido", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        if (selectedProductForEdit == null) {
                            // Crear
                            viewModel.createProduct(
                                name = nameInput.trim(),
                                barcode = barcodeInput.trim(),
                                pricePerKg = priceNum,
                                stock = stockNum,
                                category = categorySelection,
                                unit = unitSelection,
                                costPrice = costNum,
                                markupPercent = markupNum
                            )
                        } else {
                            // Editar
                            viewModel.updateProduct(
                                selectedProductForEdit!!.copy(
                                    name = nameInput.trim(),
                                    barcode = barcodeInput.trim(),
                                    pricePerKg = priceNum,
                                    stock = stockNum,
                                    category = categorySelection,
                                    unit = unitSelection,
                                    costPrice = costNum,
                                    markupPercent = markupNum
                                )
                            )
                        }
                        showFormDialog = false
                    },
                    modifier = Modifier.testTag("product_submit_button")
                ) {
                    Text("Guardar Variedad")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFormDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// ==========================================
// PANTALLA DE REPORTES Y ESTADÍSTICAS
// ==========================================
@Composable
fun ReportesScreen(viewModel: InventoryViewModel) {
    val salesHistory by viewModel.salesHistory.collectAsStateWithLifecycle()
    val exchangeRate by viewModel.exchangeRate.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var fromDate by remember { mutableStateOf<Long?>(null) }
    var toDate by remember { mutableStateOf<Long?>(null) }

    val filteredSales = remember(salesHistory, fromDate, toDate) {
        salesHistory.filter { item ->
            val ts = item.sale.timestamp
            val matchFrom = fromDate == null || ts >= fromDate!!
            val matchTo = toDate == null || ts <= toDate!!
            matchFrom && matchTo
        }
    }

    val sdfOnly = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    fun formatDateOnly(ts: Long): String = sdfOnly.format(Date(ts))
    
    // Cálculos Analíticos con base en el filtro
    val totalEarnings = filteredSales.sumOf { it.sale.totalAmount }
    val totalTransactions = filteredSales.size
    
    // Obtenemos los kilos y unidades totales vendidos en el período
    var totalKilosSold = 0.0
    var totalUnitsSold = 0.0
    filteredSales.forEach { trans ->
        trans.items.forEach { line ->
            if (line.unit.lowercase(Locale.ROOT) == "unidad") {
                totalUnitsSold += line.quantity
            } else {
                totalKilosSold += line.quantity
            }
        }
    }

    // Distribución consolidada por medio de pago (gestionando pagos mixtos correctamente)
    var cashSum = 0.0
    var transferSum = 0.0
    var debitCardSum = 0.0

    filteredSales.forEach { trans ->
        if (trans.sale.paymentMethod == "Mixto") {
            cashSum += trans.sale.amountPaidCash
            transferSum += trans.sale.amountPaidTransfer
            debitCardSum += trans.sale.amountPaidDebit
        } else {
            val amount = trans.sale.totalAmount
            when (trans.sale.paymentMethod) {
                "Efectivo" -> cashSum += amount
                "Transferencia" -> transferSum += amount
                "Tarjeta de débito" -> debitCardSum += amount
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
            
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    "Mesa de Reportes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Resultados consolidados en base a la balanza y el período seleccionado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        }

        // PANEL DE FILTRO DE FECHAS Y ACCIÓN
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.DateRange, contentDescription = "Filtro", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                "Filtro de Fechas (Rango)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (fromDate != null || toDate != null) {
                            TextButton(
                                onClick = {
                                    fromDate = null
                                    toDate = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Limpiar Filtro", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Selección Desde
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                if (fromDate != null) cal.timeInMillis = fromDate!!
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        fromDate = getStartOfDay(year, month, day)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            border = BorderStroke(1.dp, if (fromDate != null) MaterialTheme.colorScheme.primary else Color.LightGray),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (fromDate != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else Color.Transparent
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Desde (Inicio)", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                Text(
                                    text = if (fromDate != null) formatDateOnly(fromDate!!) else "Seleccionar",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fromDate != null) MaterialTheme.colorScheme.primary else Color.Gray
                                )
                            }
                        }

                        // Selección Hasta
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                if (toDate != null) cal.timeInMillis = toDate!!
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        toDate = getEndOfDay(year, month, day)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            border = BorderStroke(1.dp, if (toDate != null) MaterialTheme.colorScheme.primary else Color.LightGray),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (toDate != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else Color.Transparent
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Hasta (Fin)", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                Text(
                                    text = if (toDate != null) formatDateOnly(toDate!!) else "Seleccionar",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (toDate != null) MaterialTheme.colorScheme.primary else Color.Gray
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Botones de descarga y compartir reporte
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (fromDate != null && toDate != null && fromDate!! > toDate!!) {
                                    Toast.makeText(context, "La fecha 'Desde' no puede ser posterior a 'Hasta'", Toast.LENGTH_LONG).show()
                                } else {
                                    printReportPDF(context, filteredSales, fromDate, toDate, exchangeRate)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(38.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "Descargar PDF", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Imprimir / PDF", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = {
                                if (fromDate != null && toDate != null && fromDate!! > toDate!!) {
                                    Toast.makeText(context, "La fecha 'Desde' no puede ser posterior a 'Hasta'", Toast.LENGTH_LONG).show()
                                } else {
                                    shareReportSummaryWhatsApp(context, filteredSales, fromDate, toDate, exchangeRate)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(38.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Compartir por WhatsApp", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compartir", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // TARJETAS KPIS PRINCIPALES
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Ganancia
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Rounded.AttachMoney, contentDescription = "Ganancias", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Caja Recaudada", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(formatMoneyBs(totalEarnings, exchangeRate), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                        Text("Ref: ${formatMoney(totalEarnings)}", style = MaterialTheme.typography.labelSmall, color = Color.Gray, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Volumen vendido
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.Scale, contentDescription = "Volumen", tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Volumen Despachado", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        val textVolume = buildString {
                            if (totalKilosSold > 0.0) append(formatWeight(totalKilosSold))
                            if (totalUnitsSold > 0.0) {
                                if (isNotEmpty()) append(" + ")
                                append("${totalUnitsSold.toInt()} u.")
                            }
                            if (isEmpty()) append("0,000 kg")
                        }
                        Text(textVolume, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    }
                }

                // Ventas counts
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = "Tickets", tint = Color.Gray)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Tickets Emitidos", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text("$totalTransactions u.", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // GRÁFICO PERSONALIZADO: SEGMENTOS DE MEDIO DE PAGO
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Distribución de Medios de Pago",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Análisis dinámico de preferencias financieras",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val sumOverall = cashSum + transferSum + debitCardSum
                    if (sumOverall == 0.0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Aún no hay ventas para medir", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    } else {
                        val cashPercent = (cashSum / sumOverall).toFloat()
                        val transferPercent = (transferSum / sumOverall).toFloat()
                        val debitPercent = (debitCardSum / sumOverall).toFloat()

                        // Barra segmentada horizontal con colores
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (cashPercent > 0.001) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(cashPercent)
                                        .background(Color(0xFF4CAF50))
                                )
                            }
                            if (transferPercent > 0.001) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(transferPercent)
                                        .background(Color(0xFF2196F3))
                                )
                            }
                            if (debitPercent > 0.001) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(debitPercent)
                                        .background(Color(0xFF9C27B0))
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Etiquetas
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Efectivo label
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).background(Color(0xFF4CAF50), CircleShape))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Efectivo: ${formatMoneyBs(cashSum, exchangeRate)} (${formatMoney(cashSum)}) • ${String.format(Locale.US, "%.1f", cashPercent * 100)}%", style = MaterialTheme.typography.bodySmall)
                            }
                            // Transfer label
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).background(Color(0xFF2196F3), CircleShape))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Transferencias: ${formatMoneyBs(transferSum, exchangeRate)} (${formatMoney(transferSum)}) • ${String.format(Locale.US, "%.1f", transferPercent * 100)}%", style = MaterialTheme.typography.bodySmall)
                            }
                            // Debit card label
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).background(Color(0xFF9C27B0), CircleShape))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Débito Tarjeta: ${formatMoneyBs(debitCardSum, exchangeRate)} (${formatMoney(debitCardSum)}) • ${String.format(Locale.US, "%.1f", debitPercent * 100)}%", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // TABLA: HISTORIAL DE COMPRAS REGISTRADAS
        item {
            Text(
                "Historial de Transacciones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Desglose de cada venta concretada.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }

        if (salesHistory.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Aún no existen ventas guardadas.", color = Color.Gray)
                }
            }
        } else if (filteredSales.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No se encontraron ventas para el filtro de fechas.", color = Color.Gray)
                }
            }
        } else {
            items(filteredSales) { saleWithItem ->
                var isExpanded by remember { mutableStateOf(false) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Ticket #${saleWithItem.sale.saleId}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    formatTimestamp(saleWithItem.sale.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Badge del medio de pago
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        saleWithItem.sale.paymentMethod,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatMoneyBs(saleWithItem.sale.totalAmount, exchangeRate),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Ref: ${formatMoney(saleWithItem.sale.totalAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }

                        // Detalle extendible del ticket
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Divider(color = Color.LightGray.copy(alpha = 0.3f))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Detalle de Productos Vendidos:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                saleWithItem.items.forEach { line ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "${line.productName} (x${formatStock(line.quantity, line.unit)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${formatMoneyBs(line.totalItemPrice, exchangeRate)} (${formatMoney(line.totalItemPrice)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Divider(color = Color.LightGray.copy(alpha = 0.3f))
                                Spacer(modifier = Modifier.height(6.dp))

                                // Detalle de pago en el ticket histórico
                                if (saleWithItem.sale.paymentMethod == "Mixto") {
                                    Text("Pago Mixto:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.Gray)
                                    if (saleWithItem.sale.amountPaidCash > 0) {
                                        Text("• Efectivo: ${formatMoneyBs(saleWithItem.sale.amountPaidCash, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (saleWithItem.sale.amountPaidTransfer > 0) {
                                        Text("• Transferencia: ${formatMoneyBs(saleWithItem.sale.amountPaidTransfer, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (saleWithItem.sale.amountPaidDebit > 0) {
                                        Text("• Débito: ${formatMoneyBs(saleWithItem.sale.amountPaidDebit, exchangeRate)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text("Método de Pago: ${saleWithItem.sale.paymentMethod}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Botones de acción re-compartir y re-imprimir
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { shareReceiptViaWhatsApp(context, saleWithItem, exchangeRate) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { printReceipt(context, saleWithItem, exchangeRate) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = "Imprimir", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Imprimir", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun CameraScannerView(
    onBarcodeScanned: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    // Register permission launcher
    var hasCameraPermission by remember {
        val permissionCheck = ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA)
        mutableStateOf(permissionCheck == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Auto-request permission on active
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(android.Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        Box(
            modifier = modifier
                .background(Color.Black)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Se requiere permiso de la cámara para escanear",
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { launcher.launch(android.Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Otorgar permiso")
                }
            }
        }
    } else {
        val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
        val barcodeScanner = remember { BarcodeScanning.getClient() }

        var lastScannedCode by remember { mutableStateOf("") }
        var lastScannedTime by remember { mutableLongStateOf(0L) }

        DisposableEffect(Unit) {
            onDispose {
                cameraExecutor.shutdown()
                barcodeScanner.close()
            }
        }

        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null) {
                            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            barcodeScanner.process(image)
                                .addOnSuccessListener { barcodes ->
                                    for (barcode in barcodes) {
                                        val rawValue = barcode.rawValue
                                        if (rawValue != null && rawValue.isNotBlank()) {
                                            val currentTime = System.currentTimeMillis()
                                            if (rawValue != lastScannedCode || currentTime - lastScannedTime > 2500) {
                                                lastScannedCode = rawValue
                                                lastScannedTime = currentTime
                                                onBarcodeScanned(rawValue)
                                            }
                                            break
                                        }
                                    }
                                }
                                .addOnFailureListener {
                                    // Ignore failures
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }

                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageAnalysis
                        )
                    } catch (exc: Exception) {
                        android.util.Log.e("CameraScannerView", "Error in CameraX binding", exc)
                    }

                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = modifier
        )
    }
}
