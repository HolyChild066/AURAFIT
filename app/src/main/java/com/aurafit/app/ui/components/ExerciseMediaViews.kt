package com.aurafit.app.ui.components

import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aurafit.app.ui.theme.AuraBackground
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val MediaLightBackdrop = Color(0xFFF3F5F2)

private object ExerciseStillCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(id: String): ImageBitmap? = cache.get(id)

    fun put(id: String, bitmap: ImageBitmap) {
        cache.put(id, bitmap)
    }
}

/**
 * Displays the bundled WebP still thumbnail (`still/<exerciseId>.webp`) from the catalogue folder
 * with an in-memory LRU cache for smooth LazyColumn scrolling and a clean icon fallback for custom exercises.
 */
@Composable
fun ExerciseStillThumbnail(
    exerciseId: String,
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(exerciseId) { mutableStateOf(ExerciseStillCache.get(exerciseId)) }

    LaunchedEffect(exerciseId) {
        if (bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("still/$exerciseId.webp").use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                ExerciseStillCache.put(exerciseId, loaded)
                bitmap = loaded
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val img = bitmap
    if (img != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(MediaLightBackdrop)
                .border(1.dp, AuraOutlineVariant.copy(alpha = 0.4f), shape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(AuraPrimary.copy(alpha = 0.12f))
                .border(1.dp, AuraOutlineVariant.copy(alpha = 0.4f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = AuraPrimary,
                modifier = Modifier.size(size * 0.44f)
            )
        }
    }
}

/**
 * Plays the bundled looping MP4 exercise demonstration (`clip/<exerciseId>.mp4`) muted inside a
 * rounded TextureView, layered over the still thumbnail so there is never a black frame on load.
 * Tap anywhere on the player to pause or resume.
 */
@Composable
fun ExerciseLoopingClipPlayer(
    exerciseId: String,
    height: Dp = 220.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasClip by remember(exerciseId) { mutableStateOf(false) }
    var isPaused by remember(exerciseId) { mutableStateOf(false) }
    val playerHolder = remember(exerciseId) { arrayOfNulls<MediaPlayer>(1) }

    LaunchedEffect(exerciseId) {
        hasClip = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.openFd("clip/$exerciseId.mp4").close()
                true
            }.getOrDefault(false)
        }
    }

    DisposableEffect(exerciseId) {
        onDispose {
            runCatching {
                playerHolder[0]?.stop()
                playerHolder[0]?.release()
            }
            playerHolder[0] = null
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(MediaLightBackdrop)
            .border(1.dp, AuraPrimary.copy(alpha = 0.35f), shape)
            .clickable(enabled = hasClip) {
                val mp = playerHolder[0] ?: return@clickable
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                        isPaused = true
                    } else {
                        mp.start()
                        isPaused = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Always render still thumbnail underneath as instant preview & fallback
        ExerciseStillThumbnail(
            exerciseId = exerciseId,
            size = height - 12.dp,
            cornerRadius = 12.dp
        )

        if (hasClip) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        val textureView = this
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var activeSurface: Surface? = null

                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, heightPx: Int) {
                                val surface = Surface(st)
                                activeSurface = surface
                                runCatching {
                                    val afd = ctx.assets.openFd("clip/$exerciseId.mp4")
                                    val mp = MediaPlayer().apply {
                                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                        afd.close()
                                        setSurface(surface)
                                        isLooping = true
                                        setVolume(0f, 0f)
                                        setOnVideoSizeChangedListener { _, videoW, videoH ->
                                            if (videoW > 0 && videoH > 0 && width > 0 && heightPx > 0) {
                                                applyCenterInsideTransform(textureView, width, heightPx, videoW, videoH)
                                            }
                                        }
                                        setOnPreparedListener { prepared ->
                                            if (!isPaused) {
                                                prepared.start()
                                            }
                                        }
                                        prepareAsync()
                                    }
                                    playerHolder[0] = mp
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, heightPx: Int) {
                                val mp = playerHolder[0] ?: return
                                runCatching {
                                    if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                        applyCenterInsideTransform(textureView, width, heightPx, mp.videoWidth, mp.videoHeight)
                                    }
                                }
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                runCatching {
                                    playerHolder[0]?.stop()
                                    playerHolder[0]?.release()
                                }
                                playerHolder[0] = null
                                activeSurface?.release()
                                activeSurface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                }
            )

            // Subtle play/pause indicator pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(AuraBackground.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (isPaused) "Play animation" else "Pause animation",
                    tint = AuraPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun applyCenterInsideTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int
) {
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
    var scaleX = 1f
    var scaleY = 1f
    if (videoAspect > viewAspect) {
        scaleY = viewAspect / videoAspect
    } else {
        scaleX = videoAspect / viewAspect
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.setTransform(matrix)
}
