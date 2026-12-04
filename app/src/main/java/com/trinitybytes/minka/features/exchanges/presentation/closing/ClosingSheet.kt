package com.trinitybytes.minka.features.exchanges.presentation.closing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trinitybytes.minka.R
import com.trinitybytes.minka.core.designsystem.component.MinkaBottomSheet
import com.trinitybytes.minka.features.exchanges.presentation.thread.SheetRow

/** 6.38: "Cerrar el intercambio" offers the three ways in to closing (T4 builds the screens). */
@Composable
fun ClosingSheet(
    counterpart: String,
    onDismiss: () -> Unit,
    onShowCode: () -> Unit,
    onScan: () -> Unit,
    onType: () -> Unit,
) {
    MinkaBottomSheet(title = stringResource(R.string.close_sheet_title), onDismiss = onDismiss) {
        Text(
            stringResource(R.string.close_sheet_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SheetRow(Icons.Rounded.QrCode2, stringResource(R.string.close_show_code), stringResource(R.string.close_show_code_body, counterpart), onShowCode)
        SheetRow(Icons.Rounded.QrCodeScanner, stringResource(R.string.close_scan, counterpart), stringResource(R.string.close_scan_body), onScan)
        SheetRow(Icons.Rounded.Keyboard, stringResource(R.string.close_type), stringResource(R.string.close_type_body, counterpart), onType)
    }
}
