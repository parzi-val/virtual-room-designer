package com.example.arfurnituretrial

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.filament.Engine
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.TrackingFailureReason
import io.github.sceneview.ar.ARScene
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.getUpdatedPlanes
import io.github.sceneview.ar.arcore.isValid
import io.github.sceneview.ar.getDescription
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCollisionSystem
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberView
import kotlinx.coroutines.launch

class ArActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val modelFile = intent.getStringExtra("modelFile") ?: ""

        setContent {
            ArSceneScreen(modelFile = modelFile, onExit = { finish() })
        }
    }
}

@Composable
fun ArSceneScreen(modelFile: String, onExit: () -> Unit) {
    val context = LocalContext.current

    // Handle back button with DELAY to fix SceneView crash (GitHub issue #209)
    DisposableEffect(Unit) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // CRITICAL FIX: Add delay before navigation to let AR resources cleanup
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                    try {
                        // Give SceneView time to cleanup resources
                        kotlinx.coroutines.delay(250) // Increased delay
                        onExit()
                    } catch (e: Exception) {
                        android.util.Log.e("BACK_PRESS", "Back press navigation failed", e)
                        onExit() // Still exit on failure
                    }
                }
            }
        }
        // We are in an activity, so we can just add the callback to the dispatcher
        (context as? ComponentActivity)?.onBackPressedDispatcher?.addCallback(callback)

        onDispose {
            try {
                callback.remove()
            } catch (e: Exception) {
                // Don't care
            }
        }
    }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)
    val childNodes = rememberNodes()
    val view = rememberView(engine)
    val collisionSystem = rememberCollisionSystem(view)

    var planeRenderer by remember { mutableStateOf(true) }
    var trackingFailureReason by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var frame by remember { mutableStateOf<Frame?>(null) }
    var hasError by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        if (hasError) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("AR failed to load", color = Color.White)
            }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(2000)
                onExit()
            }
        } else {
            ARScene(
                modifier = Modifier.fillMaxSize(),
                childNodes = childNodes,
                engine = engine,
                view = view,
                modelLoader = modelLoader,
                collisionSystem = collisionSystem,
                sessionConfiguration = { session, config ->
                    config.depthMode = when (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                        true -> Config.DepthMode.AUTOMATIC
                        else -> Config.DepthMode.DISABLED
                    }
                    config.instantPlacementMode = Config.InstantPlacementMode.LOCAL_Y_UP
                    config.lightEstimationMode = Config.LightEstimationMode.ENVIRONMENTAL_HDR
                },
                cameraNode = cameraNode,
                planeRenderer = planeRenderer,
                onTrackingFailureChanged = {
                    trackingFailureReason = it
                },
                onSessionUpdated = { session, updatedFrame ->
                    frame = updatedFrame

                    if (childNodes.isEmpty()) {
                        updatedFrame.getUpdatedPlanes()
                            .firstOrNull { it.type == Plane.Type.HORIZONTAL_UPWARD_FACING }
                            ?.let { it.createAnchorOrNull(it.centerPose) }?.let { anchor ->
                                try {
                                    childNodes += createAnchorNode(
                                        engine = engine,
                                        modelLoader = modelLoader,
                                        materialLoader = materialLoader,
                                        anchor = anchor,
                                        modelFile = modelFile
                                    )
                                    planeRenderer = false
                                    Toast.makeText(context, "Model placed!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    android.util.Log.e("AR_PLACEMENT", "Error placing model", e)
                                    hasError = true
                                }
                            }
                    }
                }
            )
        }

        Text(
            modifier = Modifier
                .systemBarsPadding()
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 16.dp, start = 32.dp, end = 32.dp),
            textAlign = TextAlign.Center,
            fontSize = 20.sp,
            color = Color.White,
            text = trackingFailureReason?.getDescription(context) ?: "Point your phone down to find a surface"
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                childNodes.forEach { node ->
                    if (node is AnchorNode) {
                        try {
                            node.anchor?.detach()
                        } catch (e: Exception) {
                            android.util.Log.e("ANCHOR_DETACH", "Error detaching anchor", e)
                        }
                    }
                }
                childNodes.clear()
                frame = null
                Thread.sleep(100)
            } catch (e: Exception) {
                android.util.Log.e("AR_CLEANUP", "Manual cleanup error", e)
            }
        }
    }
}

fun createAnchorNode(
    engine: Engine,
    modelLoader: ModelLoader,
    materialLoader: MaterialLoader,
    anchor: Anchor,
    modelFile: String
): AnchorNode {
    val anchorNode = AnchorNode(engine = engine, anchor = anchor)
    val modelNode = ModelNode(
        modelInstance = modelLoader.createModelInstance(modelFile),
        scaleToUnits = 0.5f
    ).apply {
        isEditable = true
        editableScaleRange = 0.2f..0.75f
    }
    anchorNode.addChildNode(modelNode)
    return anchorNode
}
