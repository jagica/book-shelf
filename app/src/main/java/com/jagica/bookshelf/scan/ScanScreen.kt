package com.jagica.bookshelf.scan

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.ui.MainViewModel
import com.jagica.bookshelf.ui.ScreenScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Composable
fun ScanScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onScanned: () -> Unit,
    onExisting: (Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var quickAdd by rememberSaveable { mutableStateOf(false) }
    var added by remember { mutableIntStateOf(0) }
    var lastCode by remember { mutableStateOf<String?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) permission.launch(Manifest.permission.CAMERA) }

    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }
    val executor = remember { Executors.newSingleThreadExecutor() }

    // Shared by live barcodes and photos. Returns true if the screen was left.
    suspend fun handle(result: ScanResult, quick: Boolean): Boolean {
        if (result is ScanResult.Existing) {
            if (quick) {
                message = "Already in your collection: ${result.title}"
                return false
            }
            vm.toast("Already in your collection.")
            onExisting(result.id)
            return true
        }
        val draft = (result as ScanResult.New).draft
        if (quick && draft.found) {
            vm.repo.save(draft.item)
            added++
            message = "Added: ${draft.item.label()}"
            return false
        }
        vm.setDraft(draft)
        onScanned()
        return true
    }

    // The analyzer lives as long as the screen; it calls the latest handler.
    val handler = remember { arrayOf<(String) -> Unit>({}) }
    val analyzer = remember { BarcodeAnalyzer { handler[0](it) } }
    handler[0] = { code ->
        if (code != lastCode && !busy) {
            lastCode = code
            analyzer.paused = true
            busy = true
            message = "$code: looking it up…"
            scope.launch {
                val left = try {
                    handle(Scanner.fromCode(code, vm.repo), quickAdd)
                } catch (e: Exception) {
                    message = "Error: ${e.message}"; false
                }
                if (!left) {
                    busy = false
                    delay(700)
                    analyzer.paused = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            analyzer.close()
            executor.shutdown()
        }
    }

    fun processPhoto(load: suspend () -> Bitmap) {
        analyzer.paused = true
        busy = true; message = "Reading the photo…"
        scope.launch {
            val left = try {
                handle(Scanner.fromPhoto(load(), vm.repo), quick = false)
            } catch (e: Exception) {
                message = "Could not read the photo: ${e.message}"; false
            }
            if (!left) { busy = false; analyzer.paused = false }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) processPhoto { Scanner.load(context, uri) }
    }

    ScreenScaffold(title = "Scan a ${Kind.ONE}", onBack = onBack) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(Color.Black)) {
            if (granted) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).also { view ->
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                val provider = future.get()
                                val preview = Preview.Builder().build()
                                preview.setSurfaceProvider(view.surfaceProvider)
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                analysis.setAnalyzer(executor, analyzer)
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview, imageCapture, analysis,
                                )
                            }, ContextCompat.getMainExecutor(ctx))
                        }
                    },
                )
                // Aim box for the barcode.
                Box(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.8f).height(150.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                )
            } else {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("The camera is needed to scan barcodes.", color = Color.White)
                    Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                }
            }

            // Quick-add switch at the top.
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color(0x99000000))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Quick add", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (quickAdd) "Each ${Kind.ONE} found online is saved at once. Added: $added"
                        else "Off: check each ${Kind.ONE} before saving.",
                        color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = quickAdd, onCheckedChange = { quickAdd = it; lastCode = null })
            }

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    message ?: "Point at the barcode (${Kind.CODE}). No barcode? Take a photo of the cover.",
                    color = Color.White, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(8.dp)).padding(10.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null, tint = Color.White)
                        Text("  Gallery", color = Color.White)
                    }
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(64.dp))
                    } else {
                        FilledIconButton(
                            enabled = granted,
                            onClick = {
                                imageCapture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val rotation = image.imageInfo.rotationDegrees
                                            val raw = image.toBitmap()
                                            image.close()
                                            processPhoto {
                                                withContext(Dispatchers.Default) { Scanner.prepare(raw, rotation) }
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            message = "Camera error: ${exception.message}"
                                        }
                                    },
                                )
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White),
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(Icons.Filled.PhotoCamera, "Photo of the cover", tint = Kind.primary)
                        }
                    }
                }
            }
        }
    }
}
