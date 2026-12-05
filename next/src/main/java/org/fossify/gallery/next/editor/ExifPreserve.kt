package org.fossify.gallery.next.editor

import androidx.exifinterface.media.ExifInterface
import java.io.FileDescriptor

/**
 * EXIF kept across an edit.
 *
 * The working bitmap is rotated and mirrored so it matches [TAG_ORIENTATION] at open.
 * Saved files therefore store [ORIENTATION_NORMAL]; other non-dimension tags are copied
 * back unchanged. Dimension tags stay with the encoded bitmap.
 */
const val TAG_ORIENTATION = "Orientation"
const val ORIENTATION_NORMAL = "1"
const val TAG_MAKE = "Make"
const val TAG_MODEL = "Model"
const val TAG_DATETIME = "DateTime"
const val TAG_DATETIME_ORIGINAL = "DateTimeOriginal"
const val TAG_GPS_LATITUDE = "GPSLatitude"
const val TAG_GPS_LONGITUDE = "GPSLongitude"
const val TAG_IMAGE_WIDTH = "ImageWidth"
const val TAG_IMAGE_LENGTH = "ImageLength"
const val TAG_PIXEL_X_DIMENSION = "PixelXDimension"
const val TAG_PIXEL_Y_DIMENSION = "PixelYDimension"

val DIMENSION_EXIF_TAGS: List<String> = listOf(
    TAG_IMAGE_WIDTH,
    TAG_IMAGE_LENGTH,
    TAG_PIXEL_X_DIMENSION,
    TAG_PIXEL_Y_DIMENSION,
)

/** Attribute names accepted by [ExifInterface.setAttribute], excluding size and orientation. */
val PRESERVED_EXIF_TAGS: List<String> = listOf(
    "ImageDescription",
    TAG_MAKE,
    TAG_MODEL,
    "Software",
    "Artist",
    "Copyright",
    TAG_DATETIME,
    "XResolution",
    "YResolution",
    "ResolutionUnit",
    "Gamma",
    "TransferFunction",
    "WhitePoint",
    "PrimaryChromaticities",
    "YCbCrCoefficients",
    "YCbCrPositioning",
    "YCbCrSubSampling",
    "ReferenceBlackWhite",
    "ColorSpace",
    "FlashpixVersion",
    "ExifVersion",
    "ComponentsConfiguration",
    "CompressedBitsPerPixel",
    "UserComment",
    "RelatedSoundFile",
    TAG_DATETIME_ORIGINAL,
    "DateTimeDigitized",
    "OffsetTime",
    "OffsetTimeOriginal",
    "OffsetTimeDigitized",
    "SubSecTime",
    "SubSecTimeOriginal",
    "SubSecTimeDigitized",
    "ExposureTime",
    "FNumber",
    "ExposureProgram",
    "SpectralSensitivity",
    "PhotographicSensitivity",
    "OECF",
    "SensitivityType",
    "StandardOutputSensitivity",
    "RecommendedExposureIndex",
    "ISOSpeed",
    "ISOSpeedLatitudeyyy",
    "ISOSpeedLatitudezzz",
    "ShutterSpeedValue",
    "ApertureValue",
    "BrightnessValue",
    "ExposureBiasValue",
    "MaxApertureValue",
    "SubjectDistance",
    "MeteringMode",
    "LightSource",
    "Flash",
    "SubjectArea",
    "FocalLength",
    "FlashEnergy",
    "SpatialFrequencyResponse",
    "FocalPlaneXResolution",
    "FocalPlaneYResolution",
    "FocalPlaneResolutionUnit",
    "SubjectLocation",
    "ExposureIndex",
    "SensingMethod",
    "FileSource",
    "SceneType",
    "CFAPattern",
    "CustomRendered",
    "ExposureMode",
    "WhiteBalance",
    "DigitalZoomRatio",
    "FocalLengthIn35mmFilm",
    "SceneCaptureType",
    "GainControl",
    "Contrast",
    "Saturation",
    "Sharpness",
    "DeviceSettingDescription",
    "SubjectDistanceRange",
    "ImageUniqueID",
    "CameraOwnerName",
    "BodySerialNumber",
    "LensSpecification",
    "LensMake",
    "LensModel",
    "LensSerialNumber",
    "GPSVersionID",
    "GPSLatitudeRef",
    TAG_GPS_LATITUDE,
    "GPSLongitudeRef",
    TAG_GPS_LONGITUDE,
    "GPSAltitudeRef",
    "GPSAltitude",
    "GPSTimeStamp",
    "GPSSatellites",
    "GPSStatus",
    "GPSMeasureMode",
    "GPSDOP",
    "GPSSpeedRef",
    "GPSSpeed",
    "GPSTrackRef",
    "GPSTrack",
    "GPSImgDirectionRef",
    "GPSImgDirection",
    "GPSMapDatum",
    "GPSDestLatitudeRef",
    "GPSDestLatitude",
    "GPSDestLongitudeRef",
    "GPSDestLongitude",
    "GPSDestBearingRef",
    "GPSDestBearing",
    "GPSDestDistanceRef",
    "GPSDestDistance",
    "GPSProcessingMethod",
    "GPSAreaInformation",
    "GPSDateStamp",
    "GPSDifferential",
    "GPSHPositioningError",
    "InteroperabilityIndex",
    "Xmp",
)

fun captureExif(read: (String) -> String?): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (tag in PRESERVED_EXIF_TAGS) {
        val value = read(tag)?.takeIf { it.isNotEmpty() } ?: continue
        out[tag] = value
    }
    val orientation = read(TAG_ORIENTATION)?.takeIf { it.isNotEmpty() }
    if (orientation != null) out[TAG_ORIENTATION] = orientation
    return out
}

/** Tags to set on the encoded file. Orientation is normal because pixels were baked upright. */
fun exifToWriteBack(capturedAtOpen: Map<String, String>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (tag in PRESERVED_EXIF_TAGS) {
        if (tag in DIMENSION_EXIF_TAGS) continue
        val value = capturedAtOpen[tag] ?: continue
        out[tag] = value
    }
    out[TAG_ORIENTATION] = ORIENTATION_NORMAL
    return out
}

/**
 * Overlay [capturedAtOpen] onto tags already stored in the encoded file.
 * Dimension tags already on the destination are kept. Orientation becomes normal.
 */
fun mergeExifForSave(
    capturedAtOpen: Map<String, String>,
    destinationExisting: Map<String, String> = emptyMap(),
): Map<String, String> {
    val merged = LinkedHashMap<String, String>()
    for ((tag, value) in destinationExisting) {
        if (tag == TAG_ORIENTATION) continue
        merged[tag] = value
    }
    for ((tag, value) in exifToWriteBack(capturedAtOpen)) {
        if (tag in DIMENSION_EXIF_TAGS) continue
        merged[tag] = value
    }
    merged[TAG_ORIENTATION] = ORIENTATION_NORMAL
    return merged
}

fun orientationDegrees(orientation: String?): Int = when (orientation) {
    "3", "4" -> 180
    "5", "8" -> 270
    "6", "7" -> 90
    else -> 0
}

fun orientationMirrored(orientation: String?): Boolean =
    orientation == "2" || orientation == "4" || orientation == "5" || orientation == "7"

fun readExifAttributeMap(path: String): Map<String, String> {
    return try {
        val exif = ExifInterface(path)
        captureExif { exif.getAttribute(it) }
    } catch (_: Exception) {
        emptyMap()
    }
}

fun writeExifAttributeMap(path: String, capturedAtOpen: Map<String, String>): Boolean {
    return try {
        val exif = ExifInterface(path)
        applyWriteBack(exif, capturedAtOpen)
        true
    } catch (_: Exception) {
        false
    }
}

fun writeExifAttributeMap(descriptor: FileDescriptor, capturedAtOpen: Map<String, String>): Boolean {
    return try {
        val exif = ExifInterface(descriptor)
        applyWriteBack(exif, capturedAtOpen)
        true
    } catch (_: Exception) {
        false
    }
}

private fun applyWriteBack(exif: ExifInterface, capturedAtOpen: Map<String, String>) {
    for ((tag, value) in exifToWriteBack(capturedAtOpen)) {
        exif.setAttribute(tag, value)
    }
    exif.saveAttributes()
}
