package app.chesstier.lessons

import kotlin.math.max

/** Size in pixels a video must be drawn at so it covers the whole container. */
data class CoverSize(val width: Int, val height: Int)

/**
 * "Cover" fit for the intro video (#638): scales the video by the larger of the two ratios, so it fills the
 * container with no black band and the overflow is cropped evenly on both sides (the caller centers it and clips).
 * An unknown video size (not prepared yet, zero or negative) falls back to the container itself.
 */
fun coverSize(containerWidth: Int, containerHeight: Int, videoWidth: Float, videoHeight: Float): CoverSize {
    if (containerWidth <= 0 || containerHeight <= 0 || videoWidth <= 0f || videoHeight <= 0f) {
        return CoverSize(containerWidth.coerceAtLeast(0), containerHeight.coerceAtLeast(0))
    }
    val scale = max(containerWidth / videoWidth, containerHeight / videoHeight)
    return CoverSize(
        width = max(containerWidth, kotlin.math.ceil(videoWidth * scale).toInt()),
        height = max(containerHeight, kotlin.math.ceil(videoHeight * scale).toInt()),
    )
}

/** Scale factors for a view of the container's size that shows the video stretched into it; (1, 1) when the size is unknown. */
data class CoverScale(val x: Float, val y: Float)

/**
 * Centered scale that turns a video stretched into the container back to its own aspect and covers the container
 * (#638): applied around the view's center, the overflow is cropped evenly on both sides.
 */
fun coverScale(containerWidth: Int, containerHeight: Int, videoWidth: Float, videoHeight: Float): CoverScale {
    if (containerWidth <= 0 || containerHeight <= 0 || videoWidth <= 0f || videoHeight <= 0f) return CoverScale(1f, 1f)
    val cover = coverSize(containerWidth, containerHeight, videoWidth, videoHeight)
    return CoverScale(cover.width / containerWidth.toFloat(), cover.height / containerHeight.toFloat())
}
