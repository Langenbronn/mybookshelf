package com.mybookshelf.app.scanner

import androidx.compose.runtime.Composable

/** What came back from a photo of several books. */
sealed interface PhotoScanResult {
    /** Every barcode read in the photo (can be empty), without duplicates. */
    data class Success(val codes: List<String>) : PhotoScanResult
    data object Cancelled : PhotoScanResult
    data class Error(val message: String) : PhotoScanResult
}

/**
 * Takes ONE photo while [active] is true, reads ALL the barcodes in it,
 * then calls [onResult] once. Used to add several books at once
 * (books laid flat, barcodes up).
 *
 * Each platform has its own version ("actual"):
 *  - Android: androidMain/.../scanner/BarcodePhoto.android.kt (camera app + ML Kit)
 *  - iOS:     iosMain/.../scanner/BarcodePhoto.ios.kt (UIImagePickerController + Vision)
 */
@Composable
expect fun BarcodePhotoHost(active: Boolean, onResult: (PhotoScanResult) -> Unit)
