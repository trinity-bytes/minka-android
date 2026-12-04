package com.trinitybytes.minka.features.exchanges.presentation.closing

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Finding 34: while the code shows, the window goes to full brightness and the screen stays on. Both are set on
 * the Activity window for as long as this is composed and put back as they were when it leaves.
 */
@Composable
fun KeepScreenBright() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val previousBrightness = window.attributes.screenBrightness
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.attributes = window.attributes.apply { screenBrightness = previousBrightness }
        }
    }
}

/** The QR of [payload], drawn module by module in [color] (on the light card it sits on). */
@Composable
fun QrCode(payload: String, description: String, color: Color, modifier: Modifier = Modifier) {
    val matrix = remember(payload) { encodeQr(payload) }
    Canvas(modifier.semantics { contentDescription = description }) {
        val cell = size.minDimension / matrix.width
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) drawRect(color, Offset(x * cell, y * cell), Size(cell, cell))
            }
        }
    }
}

private fun encodeQr(payload: String): BitMatrix = QRCodeWriter().encode(
    payload,
    BarcodeFormat.QR_CODE,
    0,
    0,
    mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M),
)

/**
 * D2: the Google code scanner reads the QR in Play services' own screen (6.41), so the app needs no CAMERA
 * permission. Returns the action that opens it; [onScanned] gets the raw text, [onUnavailable] fires when Play
 * services cannot open it. Closing the scanner calls neither.
 */
@Composable
fun rememberCodeScanner(onScanned: (String) -> Unit, onUnavailable: () -> Unit): () -> Unit {
    val context = LocalActivity.current ?: LocalContext.current
    val scanned = rememberUpdatedState(onScanned)
    val unavailable = rememberUpdatedState(onUnavailable)
    val scanner = remember(context) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options)
    }
    return remember(scanner) {
        {
            scanner.startScan()
                .addOnSuccessListener { barcode -> barcode.rawValue?.let(scanned.value) }
                .addOnFailureListener { unavailable.value() }
        }
    }
}
