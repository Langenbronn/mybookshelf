package com.mybookshelf.app.scanner

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Big enough to read small barcodes, small enough not to run out of memory. */
private const val MAX_PHOTO_SIDE = 3000

/**
 * Android: opens the phone's camera app to take a photo (no camera permission needed),
 * then reads every barcode in it with ML Kit (works offline, model included in the app).
 * The photo is saved in the app cache (see res/xml/photo_paths.xml and the FileProvider in the manifest).
 */
@Composable
actual fun BarcodePhotoHost(active: Boolean, onResult: (PhotoScanResult) -> Unit) {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    // Saveable: Android may recreate the app while the camera app is open
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = photoUri
        if (!saved || uri == null) {
            currentOnResult(PhotoScanResult.Cancelled)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            // Reading a big photo is slow: done off the main thread
            val image = withContext(Dispatchers.IO) { runCatching { loadPhoto(context, uri) }.getOrNull() }
            if (image == null) {
                currentOnResult(PhotoScanResult.Error("Could not open the photo"))
            } else {
                readBarcodes(image) { currentOnResult(it) }
            }
        }
    }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val folder = File(context.cacheDir, "photos").apply { mkdirs() }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(folder, "books.jpg"))
        photoUri = uri
        try {
            camera.launch(uri)
        } catch (e: ActivityNotFoundException) {
            currentOnResult(PhotoScanResult.Error("No camera app found on this phone"))
        }
    }
}

/** Opens the photo, shrunk to [MAX_PHOTO_SIDE] at most, with the right rotation. */
private fun loadPhoto(context: Context, uri: Uri): InputImage? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // Only reads the size (decodeStream returns null in this mode)
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_PHOTO_SIDE) sampleSize *= 2

    val bitmap = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    } ?: return null
    val rotation = resolver.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } ?: 0
    return InputImage.fromBitmap(bitmap, rotation)
}

private fun readBarcodes(image: InputImage, onResult: (PhotoScanResult) -> Unit) {
    val options = BarcodeScannerOptions.Builder()
        // Book barcodes are EAN-13 (ISBN); the others are common on older books
        .setBarcodeFormats(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_UPC_E,
        )
        .build()
    val scanner = BarcodeScanning.getClient(options)
    scanner.process(image)
        .addOnSuccessListener { barcodes ->
            onResult(PhotoScanResult.Success(barcodes.mapNotNull { it.rawValue }.distinct()))
        }
        .addOnFailureListener { e -> onResult(PhotoScanResult.Error(e.message ?: "Could not read the photo")) }
        .addOnCompleteListener { scanner.close() }
}
