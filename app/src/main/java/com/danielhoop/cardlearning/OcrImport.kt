package com.danielhoop.cardlearning

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.math.abs

private fun detectSheet(bitmap: android.graphics.Bitmap): List<Offset> {
    val sample = android.graphics.Bitmap.createScaledBitmap(bitmap, 160, 160, true)
    val points = mutableListOf<Offset>()
    for (y in 0 until 160) for (x in 0 until 160) {
        val pixel = sample.getPixel(x, y)
        if (android.graphics.Color.red(pixel) > 155 && android.graphics.Color.green(pixel) > 150 && android.graphics.Color.blue(pixel) > 135) points += Offset(x / 159f, y / 159f)
    }
    if (points.size < 500) return listOf(Offset(0f, 0f), Offset(1f, 0f), Offset(1f, 1f), Offset(0f, 1f))
    return listOf(points.minBy { it.x + it.y }, points.maxBy { it.x - it.y }, points.maxBy { it.x + it.y }, points.minBy { it.x - it.y })
}

private fun insideSelection(point: Offset, corners: List<Offset>): Boolean {
    var inside = false
    var j = corners.lastIndex
    for (i in corners.indices) {
        val a = corners[i]; val b = corners[j]
        if ((a.y > point.y) != (b.y > point.y) && point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        j = i
    }
    return inside
}

internal data class OcrLine(val text: String, val x: Float, val y: Float, val height: Float)

// OCR emits wrapped cell contents as separate lines. Join close lines sharing a column
// alignment before pairing left and right table cells into rows.
internal fun mergeWrappedLines(lines: List<OcrLine>): List<OcrLine> {
    if (lines.size < 2) return lines
    val medianHeight = lines.map { it.height }.sorted()[lines.size / 2].coerceAtLeast(1f)
    val maxVerticalDistance = medianHeight * 1.8f
    val maxHorizontalDistance = medianHeight * 2.5f
    // In straightened coordinates, distinct matches in the other column are
    // evidence of separate rows even when the line spacing is tight.
    fun oppositeMatch(line: OcrLine): OcrLine? = lines.asSequence()
        .filter { abs(it.x - line.x) > maxHorizontalDistance && abs(it.y - line.y) <= medianHeight * 0.65f }
        .minByOrNull { abs(it.y - line.y) }

    val merged = mutableListOf<OcrLine>()
    for (line in lines.sortedBy { it.y }) {
        val previousIndex = merged.indices.reversed().firstOrNull { index ->
            val previous = merged[index]
            line.y - previous.y <= maxVerticalDistance &&
                abs(line.x - previous.x) <= maxHorizontalDistance &&
                !hasSeparateMatches(oppositeMatch(previous), oppositeMatch(line))
        }
        if (previousIndex == null) {
            merged += line
        } else {
            val previous = merged[previousIndex]
            merged[previousIndex] = OcrLine(
                text = "${previous.text.trimEnd()} ${line.text.trimStart()}",
                x = minOf(previous.x, line.x),
                y = (previous.y + line.y) / 2f,
                height = maxOf(previous.height, line.height),
            )
        }
    }
    return merged.sortedBy { it.y }
}

private fun hasSeparateMatches(first: OcrLine?, second: OcrLine?): Boolean =
    first != null && second != null && first != second

private fun straightenTableLines(
    lines: List<OcrLine>,
    corners: List<Offset>,
    width: Int,
    height: Int,
): List<OcrLine>? {
    val source = corners.flatMap { listOf(it.x * width, it.y * height) }.toFloatArray()
    val target = floatArrayOf(0f, 0f, width.toFloat(), 0f, width.toFloat(), height.toFloat(), 0f, height.toFloat())
    val transform = Matrix()
    if (!transform.setPolyToPoly(source, 0, target, 0, 4)) return null
    val transformed = lines.map { line ->
        val points = floatArrayOf(line.x, line.y, line.x, line.y + line.height)
        transform.mapPoints(points)
        if (points.any { !it.isFinite() }) return null
        line.copy(x = points[0], y = points[1], height = abs(points[3] - points[1]))
    }
    return transformed
}

// Find two repeated columns and the skew that best aligns their rows. Isolated titles and
// footers do not have a matching line in the opposite column and are omitted.
internal fun tableRows(lines: List<OcrLine>, straightened: Boolean = false): List<Pair<String, String>> {
    if (lines.size < 4) return emptyList()
    val starts = lines.map { it.x }.sorted()
    var bestRows = emptyList<Pair<String, String>>()
    var bestSlope = Float.POSITIVE_INFINITY
    var bestError = Float.POSITIVE_INFINITY
    val tolerance = lines.map { it.height }.sorted()[lines.size / 2] * 0.85f
    val span = starts.last() - starts.first()
    for (split in starts.zipWithNext().map { (a, b) -> (a + b) / 2 }.distinct()) {
        val left = lines.filter { it.x < split }.sortedBy { it.y }
        val right = lines.filter { it.x >= split }.sortedBy { it.y }
        if (left.size < 2 || right.size < 2) continue
        for (step in -20..20) {
            val slope = step / 100f
            // Allow minor placement error, but do not use tilt to move an entire row.
            if (straightened && abs(slope) * span > tolerance) continue
            val available = right.toMutableList()
            val rows = mutableListOf<Pair<String, String>>()
            var totalError = 0f
            for (l in left) {
                val r = available.minByOrNull { abs((it.y - l.y) - slope * (it.x - l.x)) } ?: continue
                val error = abs((r.y - l.y) - slope * (r.x - l.x))
                if (error <= tolerance) {
                    rows.add(l.text to r.text)
                    totalError += error
                    available.remove(r)
                }
            }
            if (rows.size > bestRows.size ||
                (rows.size == bestRows.size && (abs(slope) < bestSlope ||
                    (abs(slope) == bestSlope && totalError < bestError)))
            ) {
                bestRows = rows
                bestSlope = abs(slope)
                bestError = totalError
            }
        }
    }
    return bestRows
}

internal fun cleanOcr(text: String, group: LearningGroup?): String {
    var result = text.replace(Regex("\\s*\\R\\s*"), " ")
    group?.ocrRules?.filter { it.text.isNotEmpty() }?.forEach { rule ->
        val options = if (rule.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val pattern = if (rule.regex) rule.text else Regex.escape(rule.text)
        result = result.replace(Regex(pattern, options), "")
    }
    return result.trim()
}

@Composable
fun OcrImportDialog(group: LearningGroup?, onDismiss: () -> Unit, onAdd: (List<Pair<String, String>>) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val photoName = rememberSaveable { "capture-${System.currentTimeMillis()}.jpg" }
    val photo = remember(photoName) { File(context.cacheDir, "ocr/$photoName").apply { parentFile?.mkdirs() } }
    val uri = remember(photo) { Uri.fromFile(photo) }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    var rows by rememberSaveable(stateSaver = listSaver<List<Pair<String, String>>, String>(
        save = { list -> list.flatMap { listOf(it.first, it.second) } },
        restore = { list -> list.chunked(2).map { it[0] to it[1] } },
    )) { mutableStateOf(emptyList()) }
    var excludedRows by rememberSaveable(stateSaver = listSaver<Set<Int>, Int>(
        save = { it.toList() }, restore = { it.toSet() },
    )) { mutableStateOf(emptySet()) }
    var reviewChanged by rememberSaveable { mutableStateOf(false) }
    var showLeaveConfirmation by remember { mutableStateOf(false) }
    var showShiftDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var captured by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var photoBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var textBoxes by remember { mutableStateOf<List<android.graphics.Rect>>(emptyList()) }
    var recognizedLines by remember { mutableStateOf<List<OcrLine>>(emptyList()) }
    var corners by rememberSaveable(stateSaver = listSaver<List<Offset>, Float>(
        save = { points -> points.flatMap { listOf(it.x, it.y) } },
        restore = { values -> values.chunked(2).map { Offset(it[0], it[1]) } },
    )) { mutableStateOf(listOf(Offset.Zero, Offset(1f, 0f), Offset(1f, 1f), Offset(0f, 1f))) }
    var selectionInitialized by rememberSaveable { mutableStateOf(false) }
    var swapped by rememberSaveable { mutableStateOf(false) }
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val cameraProvider = remember { ProcessCameraProvider.getInstance(context) }
    val capture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    val executor = remember { ContextCompat.getMainExecutor(context) }
    DisposableEffect(recognizer) { onDispose { recognizer.close() } }
    DisposableEffect(hasPermission, captured, lifecycleOwner) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        var preview: Preview? = null
        var bound = false
        var layoutListener: android.view.View.OnLayoutChangeListener? = null
        if (hasPermission && !captured) {
            cameraProvider.addListener({
                if (!disposed) {
                    try {
                        provider = cameraProvider.get()
                        preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val listener = object : android.view.View.OnLayoutChangeListener {
                            override fun onLayoutChange(
                                view: android.view.View,
                                left: Int,
                                top: Int,
                                right: Int,
                                bottom: Int,
                                oldLeft: Int,
                                oldTop: Int,
                                oldRight: Int,
                                oldBottom: Int,
                            ) {
                                if (view.width <= 0 || view.height <= 0 || disposed) return
                                previewView.removeOnLayoutChangeListener(this)
                                layoutListener = null
                                try {
                                    val viewPort = previewView.viewPort
                                        ?: error("Camera preview viewport is unavailable")
                                    val useCaseGroup = UseCaseGroup.Builder()
                                        .setViewPort(viewPort)
                                        .addUseCase(checkNotNull(preview))
                                        .addUseCase(capture)
                                        .build()
                                    provider?.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        useCaseGroup,
                                    )
                                    bound = true
                                } catch (_: Exception) {
                                    error = "Could not open the camera. Please try again."
                                }
                            }
                        }
                        layoutListener = listener
                        previewView.addOnLayoutChangeListener(listener)
                        if (previewView.width > 0 && previewView.height > 0) {
                            listener.onLayoutChange(
                                previewView,
                                previewView.left,
                                previewView.top,
                                previewView.right,
                                previewView.bottom,
                                previewView.left,
                                previewView.top,
                                previewView.right,
                                previewView.bottom,
                            )
                        }
                    } catch (_: Exception) {
                        error = "Could not open the camera. Please try again."
                    }
                }
            }, executor)
        }
        onDispose {
            disposed = true
            layoutListener?.let(previewView::removeOnLayoutChangeListener)
            if (bound) preview?.let { provider?.unbind(it, capture) }
        }
    }
    LaunchedEffect(captured) {
        if (captured) {
            busy = true
            try {
                val original = BitmapFactory.decodeFile(photo.path) ?: error("Invalid photo")
                val rotation = when (ExifInterface(photo.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                photoBitmap = if (rotation == 0f) original else android.graphics.Bitmap.createBitmap(
                    original, 0, 0, original.width, original.height, Matrix().apply { postRotate(rotation) }, true,
                )
                if (!selectionInitialized) {
                    corners = detectSheet(checkNotNull(photoBitmap))
                    selectionInitialized = true
                }
                recognizer.process(InputImage.fromFilePath(context, uri))
                    .addOnSuccessListener { result ->
                        textBoxes = result.textBlocks.flatMap { it.lines }.mapNotNull { it.boundingBox }
                        val lines = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                            line.boundingBox?.let { box -> OcrLine(line.text, box.left.toFloat(), box.centerY().toFloat(), box.height().toFloat()) }
                        }
                        recognizedLines = lines
                        if (!reviewing) {
                            rows = tableRows(mergeWrappedLines(lines)).map {
                                cleanOcr(it.first, group) to cleanOcr(it.second, group)
                            }
                            excludedRows = emptySet()
                            reviewChanged = false
                            error = if (rows.isEmpty()) "No matching table rows found. Try another photo." else null
                        }
                    }.addOnFailureListener { error = "Could not read the photo. Try again." }
                    .addOnCompleteListener { busy = false }
            } catch (_: Exception) { busy = false; error = "Could not open the photo. Try again." }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) error = "Camera permission is required. Enable it in app settings and try again."
    }
    fun requestCamera() {
        error = null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) hasPermission = true
        else permission.launch(Manifest.permission.CAMERA)
    }
    fun close() { photo.delete(); onDismiss() }
    fun requestClose() { if (reviewChanged) showLeaveConfirmation = true else close() }
    LaunchedEffect(Unit) { if (!hasPermission) requestCamera() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Dialog(onDismissRequest = { requestClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                if (captured) Text(if (reviewing) "Review scanned cards" else "Adjust the sheet corners", style = MaterialTheme.typography.headlineSmall)
                if (reviewing) Text("Edit mistakes and uncheck any cards you don't want to add.")
                if (busy && captured) CircularProgressIndicator()
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!captured && hasPermission) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                        val takePhoto = {
                            busy = true
                            error = null
                            capture.takePicture(ImageCapture.OutputFileOptions.Builder(photo).build(), executor, object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(result: ImageCapture.OutputFileResults) { busy = false; captured = true }
                                override fun onError(exception: ImageCaptureException) { busy = false; error = "Could not take the photo. Try again." }
                            })
                        }
                        if (landscape) {
                            listOf(Alignment.CenterStart, Alignment.CenterEnd).forEach { alignment ->
                                Button(
                                    onClick = takePhoto,
                                    enabled = !busy,
                                    modifier = Modifier.align(alignment).padding(12.dp).size(48.dp),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(0.dp),
                                ) { }
                            }
                        } else {
                            Button(onClick = takePhoto, enabled = !busy, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text("Take photo") }
                        }
                    }
                }
                if (captured && !reviewing) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        photoBitmap?.let { bitmap ->
                            Image(bitmap.asImageBitmap(), contentDescription = "Captured photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            var activeCorner by remember { mutableStateOf<Int?>(null) }
                            val currentCorners by rememberUpdatedState(corners)
                            Canvas(Modifier.fillMaxSize().pointerInput(bitmap) {
                                detectDragGestures(
                                    onDragStart = { position ->
                                        val scale = minOf(size.width.toFloat() / bitmap.width, size.height.toFloat() / bitmap.height)
                                        val x = (size.width - bitmap.width * scale) / 2f
                                        val y = (size.height - bitmap.height * scale) / 2f
                                        activeCorner = currentCorners.indices.minByOrNull { i ->
                                            (Offset(x + currentCorners[i].x * bitmap.width * scale, y + currentCorners[i].y * bitmap.height * scale) - position).getDistance()
                                        }
                                    },
                                    onDragEnd = { activeCorner = null },
                                    onDragCancel = { activeCorner = null },
                                    onDrag = { change, _ ->
                                        val scale = minOf(size.width.toFloat() / bitmap.width, size.height.toFloat() / bitmap.height)
                                        val x = (size.width - bitmap.width * scale) / 2f
                                        val y = (size.height - bitmap.height * scale) / 2f
                                        activeCorner?.let { index ->
                                            corners = currentCorners.toMutableList().also { it[index] = Offset(((change.position.x - x) / (bitmap.width * scale)).coerceIn(0f, 1f), ((change.position.y - y) / (bitmap.height * scale)).coerceIn(0f, 1f)) }
                                        }
                                        change.consume()
                                    },
                                )
                            }) {
                                val scale = minOf(size.width / bitmap.width, size.height / bitmap.height)
                                val x = (size.width - bitmap.width * scale) / 2f
                                val y = (size.height - bitmap.height * scale) / 2f
                                textBoxes.forEach { box ->
                                    drawRect(Color.Red, Offset(x + box.left * scale, y + box.top * scale), Size(box.width() * scale, box.height() * scale), style = Stroke(width = 2.dp.toPx()))
                                }
                                val vertices = corners.map { Offset(x + it.x * bitmap.width * scale, y + it.y * bitmap.height * scale) }
                                val frameColor = Color(0xFF64CFFF).copy(alpha = 0.7f)
                                vertices.indices.forEach { i ->
                                    drawLine(frameColor, vertices[i], vertices[(i + 1) % vertices.size], strokeWidth = 1.5.dp.toPx())
                                    drawCircle(frameColor, radius = 7.dp.toPx(), center = vertices[i])
                                }
                                activeCorner?.let { index ->
                                    val radius = minOf(54.dp.toPx(), size.width / 3f, size.height / 3f)
                                    val vertex = vertices[index]
                                    val horizontalOffset = radius + 32.dp.toPx()
                                    val center = Offset(
                                        (vertex.x + if (vertex.x < size.width / 2f) horizontalOffset else -horizontalOffset)
                                            .coerceIn(radius, size.width - radius),
                                        (vertex.y - radius - 32.dp.toPx()).coerceIn(radius, size.height - radius),
                                    )
                                    val sourceRadius = radius / (scale * 2.5f)
                                    val sourceX = corners[index].x * bitmap.width
                                    val sourceY = corners[index].y * bitmap.height
                                    val canvas = drawContext.canvas.nativeCanvas
                                    canvas.save()
                                    val clip = android.graphics.Path().apply { addCircle(center.x, center.y, radius, android.graphics.Path.Direction.CW) }
                                    canvas.clipPath(clip)
                                    canvas.drawColor(android.graphics.Color.BLACK)
                                    canvas.drawBitmap(
                                        bitmap,
                                        null,
                                        android.graphics.RectF(
                                            center.x - sourceX * radius / sourceRadius,
                                            center.y - sourceY * radius / sourceRadius,
                                            center.x + (bitmap.width - sourceX) * radius / sourceRadius,
                                            center.y + (bitmap.height - sourceY) * radius / sourceRadius,
                                        ),
                                        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
                                    )
                                    canvas.restore()
                                    drawCircle(Color.White, radius, center, style = Stroke(width = 2.dp.toPx()))
                                    val cross = 8.dp.toPx()
                                    drawLine(Color.Black, center - Offset(cross, 0f), center + Offset(cross, 0f), strokeWidth = 3.dp.toPx())
                                    drawLine(Color.Black, center - Offset(0f, cross), center + Offset(0f, cross), strokeWidth = 3.dp.toPx())
                                    drawLine(Color.White, center - Offset(cross, 0f), center + Offset(cross, 0f), strokeWidth = 1.dp.toPx())
                                    drawLine(Color.White, center - Offset(0f, cross), center + Offset(0f, cross), strokeWidth = 1.dp.toPx())
                                }
                            }
                        }
                    }
                }
                Row {
                    if (!captured && !hasPermission) TextButton(onClick = { requestCamera() }) { Text("Allow camera") }
                    if (captured) TextButton(onClick = { captured = false; reviewing = false; selectionInitialized = false; photoBitmap = null; textBoxes = emptyList(); rows = emptyList(); excludedRows = emptySet(); reviewChanged = false; error = null }, enabled = !busy) { Text("Retake photo") }
                    if (captured && !reviewing) Button(onClick = {
                        val bitmap = photoBitmap ?: return@Button
                        val selected = recognizedLines.filter { line -> insideSelection(Offset(line.x / bitmap.width, line.y / bitmap.height), corners) }
                        val straightened = straightenTableLines(selected, corners, bitmap.width, bitmap.height)
                        rows = tableRows(mergeWrappedLines(straightened ?: selected), straightened != null)
                            .map { cleanOcr(it.first, group) to cleanOcr(it.second, group) }
                        if (rows.isEmpty()) error = "No matching table rows found in the selected area." else { error = null; reviewing = true }
                    }, enabled = !busy && photoBitmap != null) { Text("OK") }
                    if (reviewing) TextButton(onClick = { reviewing = false }) { Text("Review photo") }
                    if (reviewing) TextButton(onClick = { showShiftDialog = true }, enabled = rows.isNotEmpty()) { Text("Shift") }
                    if (reviewing) TextButton(onClick = { rows = rows.map { it.second to it.first }; swapped = !swapped; reviewChanged = true }, enabled = rows.isNotEmpty()) {
                        Text(if (swapped) "Question: right" else "Question: left")
                    }
                }
                if (captured && reviewing) LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(rows) { index, row ->
                        Column {
                            OutlinedTextField(row.first, { value -> if (value != row.first) reviewChanged = true; rows = rows.toMutableList().also { it[index] = value to row.second } }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(row.second, { value -> if (value != row.second) reviewChanged = true; rows = rows.toMutableList().also { it[index] = row.first to value } }, label = { Text("Answer") }, modifier = Modifier.fillMaxWidth())
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(
                                    checked = index !in excludedRows,
                                    onCheckedChange = { checked ->
                                        excludedRows = if (checked) excludedRows - index else excludedRows + index
                                        reviewChanged = true
                                    },
                                )
                                Text("Include card above")
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { requestClose() }) { Text("Cancel") }
                    val selectedRows = rows.filterIndexed { index, _ -> index !in excludedRows }
                    if (reviewing) Button(onClick = { photo.delete(); onAdd(selectedRows) }, enabled = !busy && selectedRows.isNotEmpty() && selectedRows.all { it.first.isNotBlank() && it.second.isNotBlank() }) { Text("Add cards") }
                }
            }
        }
    }
    if (showShiftDialog) {
        AlertDialog(
            onDismissRequest = { showShiftDialog = false },
            title = { Text("Shift answers") },
            text = {
                Column {
                    TextButton(onClick = {
                        rows = listOf("" to rows.first().second) + rows.mapIndexed { index, row ->
                            row.first to (rows.getOrNull(index + 1)?.second ?: "")
                        }
                        excludedRows = excludedRows.map { it + 1 }.toSet()
                        reviewChanged = true
                        showShiftDialog = false
                    }) { Text("Answers upwards") }
                    TextButton(onClick = {
                        rows = rows.mapIndexed { index, row ->
                            row.first to (rows.getOrNull(index - 1)?.second ?: "")
                        } + listOf("" to rows.last().second)
                        reviewChanged = true
                        showShiftDialog = false
                    }) { Text("Answers downwards") }
                }
            },
            confirmButton = { TextButton(onClick = { showShiftDialog = false }) { Text("Cancel") } },
        )
    }
    if (showLeaveConfirmation) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmation = false },
            text = { Text("If you exit, your changes will be lost.") },
            confirmButton = { Button(onClick = { showLeaveConfirmation = false }) { Text("Stay") } },
            dismissButton = { TextButton(onClick = { showLeaveConfirmation = false; close() }) { Text("Leave anyway") } },
        )
    }
}
