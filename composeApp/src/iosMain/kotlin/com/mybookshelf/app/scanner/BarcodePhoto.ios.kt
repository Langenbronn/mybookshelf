@file:OptIn(ExperimentalForeignApi::class)

package com.mybookshelf.app.scanner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import platform.ImageIO.kCGImagePropertyOrientationDown
import platform.ImageIO.kCGImagePropertyOrientationDownMirrored
import platform.ImageIO.kCGImagePropertyOrientationLeft
import platform.ImageIO.kCGImagePropertyOrientationLeftMirrored
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.ImageIO.kCGImagePropertyOrientationRightMirrored
import platform.ImageIO.kCGImagePropertyOrientationUp
import platform.ImageIO.kCGImagePropertyOrientationUpMirrored
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.Vision.VNBarcodeObservation
import platform.Vision.VNBarcodeSymbologyEAN13
import platform.Vision.VNBarcodeSymbologyEAN8
import platform.Vision.VNBarcodeSymbologyUPCE
import platform.Vision.VNDetectBarcodesRequest
import platform.Vision.VNImageRequestHandler
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue

/**
 * iOS: opens Apple's camera screen to take one photo, then reads every barcode
 * in it with Vision (works offline).
 * On the simulator (no camera) it opens the photo library instead.
 * The camera permission text is in iosApp/iosApp/Info.plist (NSCameraUsageDescription).
 */
@Composable
actual fun BarcodePhotoHost(active: Boolean, onResult: (PhotoScanResult) -> Unit) {
    val currentOnResult by rememberUpdatedState(onResult)
    // Kept here: UIKit only holds a weak reference to the picker's delegate
    val picker = remember { PhotoPicker { result -> currentOnResult(result) } }
    LaunchedEffect(active) {
        if (active) picker.open()
    }
}

private class PhotoPicker(
    private val onResult: (PhotoScanResult) -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {

    fun open() {
        val presenter = topViewController()
            ?: return onResult(PhotoScanResult.Error("Cannot open the camera"))
        val camera = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        val controller = UIImagePickerController()
        controller.sourceType = if (UIImagePickerController.isSourceTypeAvailable(camera)) {
            camera
        } else {
            UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
        }
        controller.delegate = this
        presenter.presentViewController(controller, animated = true, completion = null)
    }

    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        if (image == null) return onResult(PhotoScanResult.Error("Could not open the photo"))
        readBarcodes(image, onResult)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onResult(PhotoScanResult.Cancelled)
    }
}

/** The screen currently on top, to show the camera over it. */
private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}

/** Reads all the barcodes in [image] (off the main thread), then calls [onResult] on the main thread. */
private fun readBarcodes(image: UIImage, onResult: (PhotoScanResult) -> Unit) {
    val cgImage = image.CGImage ?: return onResult(PhotoScanResult.Error("Could not open the photo"))
    val orientation = when (image.imageOrientation) {
        UIImageOrientation.UIImageOrientationDown -> kCGImagePropertyOrientationDown
        UIImageOrientation.UIImageOrientationLeft -> kCGImagePropertyOrientationLeft
        UIImageOrientation.UIImageOrientationRight -> kCGImagePropertyOrientationRight
        UIImageOrientation.UIImageOrientationUpMirrored -> kCGImagePropertyOrientationUpMirrored
        UIImageOrientation.UIImageOrientationDownMirrored -> kCGImagePropertyOrientationDownMirrored
        UIImageOrientation.UIImageOrientationLeftMirrored -> kCGImagePropertyOrientationLeftMirrored
        UIImageOrientation.UIImageOrientationRightMirrored -> kCGImagePropertyOrientationRightMirrored
        else -> kCGImagePropertyOrientationUp
    }
    dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
        val request = VNDetectBarcodesRequest()
        request.symbologies = listOf(VNBarcodeSymbologyEAN13, VNBarcodeSymbologyEAN8, VNBarcodeSymbologyUPCE)
        val handler = VNImageRequestHandler(cGImage = cgImage, orientation = orientation, options = emptyMap<Any?, Any?>())
        val ok = handler.performRequests(listOf(request), error = null)
        val codes = request.results.orEmpty()
            .filterIsInstance<VNBarcodeObservation>()
            .mapNotNull { it.payloadStringValue }
            .distinct()
        dispatch_async(dispatch_get_main_queue()) {
            onResult(if (ok) PhotoScanResult.Success(codes) else PhotoScanResult.Error("Could not read the photo"))
        }
    }
}
