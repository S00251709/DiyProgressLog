package com.example.diyprogresslog

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

@Composable
fun ProgressCameraScreen(
    state: ProjectActionState,
    onCapture: (suspend (File) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraAllowed by remember(context) { mutableStateOf(hasCameraPermission(context)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraAllowed = granted
    }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cameraAllowed = hasCameraPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = state.isLocked) { }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val previewHeight = (maxHeight * 0.47f).coerceIn(140.dp, 340.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Take Progress Photo", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onBack, enabled = !state.isLocked) {
                Text("Back to project")
            }

            if (cameraAllowed) {
                CameraSensorFeedback()
                LiveProjectCamera(previewHeight, state, onCapture)
            } else {
                Text("Allow camera access to take a progress photo.")
                Button(onClick = {
                    permissionRequested = true
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }) {
                    Text("Allow camera")
                }
                if (permissionRequested) {
                    TextButton(onClick = {
                        val settings = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(settings)
                    }) {
                        Text("Open app settings")
                    }
                }
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun LiveProjectCamera(
    previewHeight: Dp,
    state: ProjectActionState,
    onCapture: (suspend (File) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var imageCapture by remember(lifecycleOwner) { mutableStateOf<ImageCapture?>(null) }
    var previewError by remember(lifecycleOwner) { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context.applicationContext)
        val preview = Preview.Builder().build()
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
        var boundProvider: ProcessCameraProvider? = null
        var disposed = false

        future.addListener({
            if (!disposed) {
                try {
                    val provider = future.get()
                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }

                    if (selector == null) {
                        previewError = "This device has no available camera."
                    } else {
                        preview.setSurfaceProvider(previewView.surfaceProvider)
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                        boundProvider = provider
                        imageCapture = capture
                    }
                } catch (_: Exception) {
                    previewError = "Could not open the camera. Go back and try again."
                }
            }
        }, executor)

        onDispose {
            disposed = true
            boundProvider?.unbind(preview, capture)
        }
    }

    val error = previewError
    if (error == null) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxWidth().height(previewHeight)
        )

        val capture = imageCapture
        if (capture == null) Text("Starting camera…")

        Button(
            onClick = {
                val readyCapture = imageCapture ?: return@Button
                readyCapture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
                onCapture { file -> readyCapture.takeProgressPhoto(file, executor) }
            },
            enabled = capture != null && !state.isLocked
        ) {
            Text(if (state.isRunning) "Saving photo…" else "Capture photo")
        }
    } else {
        Text(error, color = MaterialTheme.colorScheme.error)
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

private suspend fun ImageCapture.takeProgressPhoto(file: File, executor: Executor) =
    suspendCancellableCoroutine<Unit> { result ->
        if (!result.isActive) return@suspendCancellableCoroutine

        takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    if (result.isActive) result.resume(Unit) else file.delete()
                }

                override fun onError(error: ImageCaptureException) {
                    if (result.isActive) result.resumeWithException(error) else file.delete()
                }
            }
        )
    }
