package com.aurafit.app.ui.nutrition

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.aurafit.app.AppContainer
import com.aurafit.app.data.database.entities.MealSlot
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.domain.nutrition.NutritionLabelParser
import com.aurafit.app.domain.nutrition.ParsedNutritionLabel
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.AuraHeroCard
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSuccess
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun NutritionLabelScannerScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLogged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var isEnhancingAi by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var parsedLabel by remember { mutableStateOf<ParsedNutritionLabel?>(null) }
    var showRawOcr by remember { mutableStateOf(false) }

    // Editable fields populated from scan
    var productName by remember { mutableStateOf("") }
    var servingSize by remember { mutableStateOf("1 serving") }
    var kcalStr by remember { mutableStateOf("") }
    var proteinStr by remember { mutableStateOf("") }
    var carbsStr by remember { mutableStateOf("") }
    var fatStr by remember { mutableStateOf("") }
    var servingsMult by remember { mutableDoubleStateOf(1.0) }
    var selectedSlot by remember { mutableStateOf(MealSlot.SNACK) }

    fun applyParsed(label: ParsedNutritionLabel) {
        parsedLabel = label
        if (label.productName.isNotBlank()) productName = label.productName
        servingSize = label.servingSize.ifBlank { "1 serving" }
        kcalStr = if (label.caloriesKcal > 0) label.caloriesKcal.toString() else ""
        proteinStr = if (label.proteinG > 0.0) "%.1f".format(label.proteinG) else ""
        carbsStr = if (label.carbsG > 0.0) "%.1f".format(label.carbsG) else ""
        fatStr = if (label.fatG > 0.0) "%.1f".format(label.fatG) else ""
    }

    fun scanImageUri(uri: Uri) {
        scanError = null
        isScanning = true
        scope.launch {
            previewBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }

            runCatching {
                val inputImage = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        val parsed = NutritionLabelParser.parse(visionText.text)
                        applyParsed(parsed)
                        if (visionText.text.isBlank()) {
                            scanError = "No readable text found. Try a sharper, well-lit photo of the Nutrition Facts panel."
                        }
                        isScanning = false
                    }
                    .addOnFailureListener { err ->
                        scanError = "Could not scan image: ${err.localizedMessage ?: "unknown error"}"
                        isScanning = false
                    }
            }.onFailure { err ->
                scanError = "Failed to load image: ${err.localizedMessage ?: "unknown error"}"
                isScanning = false
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scanImageUri(uri)
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val photoFile = File(dir, "label_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            scanError = "Camera permission denied. You can still pick a Nutrition Facts photo from your gallery."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scanImageUri(uri)
        }
    }

    val perServingKcal = kcalStr.toIntOrNull() ?: 0
    val perServingP = proteinStr.toDoubleOrNull() ?: 0.0
    val perServingC = carbsStr.toDoubleOrNull() ?: 0.0
    val perServingF = fatStr.toDoubleOrNull() ?: 0.0

    val scaledKcal = (perServingKcal * servingsMult).roundToInt()
    val scaledP = ((perServingP * servingsMult) * 10.0).roundToInt() / 10.0
    val scaledC = ((perServingC * servingsMult) * 10.0).roundToInt() / 10.0
    val scaledF = ((perServingF * servingsMult) * 10.0).roundToInt() / 10.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Scan Nutrition Label", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "On-device offline OCR · Camera & Gallery",
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Capture Actions Card
            item {
                AuraHeroCard {
                    MuscleBadge("NUTRITION FACTS SCANNER")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Snap the Nutrition Facts table on the back of any package — AuraFit extracts Calories, Protein, Carbs, and Fat offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture()
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Take Photo", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }
                }
            }

            if (isScanning) {
                item {
                    AuraCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = AuraPrimary)
                            Text("Reading Nutrition Facts with on-device OCR…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (scanError != null) {
                item {
                    Surface(
                        color = AuraWarning.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = scanError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraWarning,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Photo preview + OCR status
            previewBitmap?.let { bmp ->
                item {
                    AuraCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Scanned label preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val lbl = parsedLabel
                                if (lbl != null) {
                                    MuscleBadge(
                                        text = if (lbl.enhancedByAi) "AI Cleaned · ${lbl.fieldsDetected}/4 macros"
                                        else "On-Device OCR · ${lbl.fieldsDetected}/4 macros",
                                        accent = if (lbl.fieldsDetected >= 3) AuraSuccess else AuraWarning
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isOnline && settings.isCloudAiConfigured && parsedLabel?.rawText?.isNotBlank() == true) {
                                        OutlinedButton(
                                            onClick = {
                                                val current = parsedLabel ?: return@OutlinedButton
                                                if (!isEnhancingAi) {
                                                    isEnhancingAi = true
                                                    scope.launch {
                                                        val improved = container.aiRepository.enhanceScannedLabelWithAi(current.rawText, current)
                                                        applyParsed(improved)
                                                        isEnhancingAi = false
                                                    }
                                                }
                                            },
                                            enabled = !isEnhancingAi,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            if (isEnhancingAi) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("AI Clean-Up", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    if (parsedLabel?.rawText?.isNotBlank() == true) {
                                        TextButton(
                                            onClick = { showRawOcr = !showRawOcr },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Text(if (showRawOcr) "Hide Raw" else "Raw OCR", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        if (showRawOcr && parsedLabel?.rawText?.isNotBlank() == true) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AuraSurfaceContainerHigh)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = parsedLabel!!.rawText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Editable Nutrition Facts Review & Servings Multiplier
            item {
                AuraCard {
                    Text("Review & Adjust Per Serving", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = productName,
                        onValueChange = { productName = it },
                        label = { Text("Product / Food Name") },
                        placeholder = { Text("e.g. Protein Bar, Greek Yogurt") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = servingSize,
                        onValueChange = { servingSize = it },
                        label = { Text("Serving Size") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = kcalStr,
                        onValueChange = { kcalStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Calories per serving (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = proteinStr,
                            onValueChange = { proteinStr = it },
                            label = { Text("Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = carbsStr,
                            onValueChange = { carbsStr = it },
                            label = { Text("Carbs (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fatStr,
                            onValueChange = { fatStr = it },
                            label = { Text("Fat (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Servings Multiplier", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.5, 1.0, 1.5, 2.0).forEach { mult ->
                            AuraFilterChip(
                                selected = servingsMult == mult,
                                onClick = { servingsMult = mult },
                                label = "${if (mult % 1.0 == 0.0) mult.toInt() else mult}×"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = AuraSurfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total to Log", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$scaledKcal kcal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AuraPrimary)
                            }
                            Text(
                                "P ${scaledP}g · C ${scaledC}g · F ${scaledF}g",
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraTertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Meal Slot", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MealSlot.entries.forEach { slot ->
                            AuraFilterChip(selected = selectedSlot == slot, onClick = { selectedSlot = slot }, label = slot.label)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        enabled = perServingKcal > 0 || perServingP > 0.0 || perServingC > 0.0 || perServingF > 0.0,
                        onClick = {
                            scope.launch {
                                container.nutritionRepository.logFood(
                                    epochDay = LocalDate.now().toEpochDay(),
                                    mealSlot = selectedSlot,
                                    foodName = productName.ifBlank { "Scanned Food" },
                                    servingDescription = servingSize,
                                    servings = servingsMult,
                                    caloriesPerServing = perServingKcal,
                                    proteinPerServing = perServingP,
                                    carbsPerServing = perServingC,
                                    fatPerServing = perServingF,
                                    fiberPerServing = parsedLabel?.fiberG ?: 0.0,
                                    sugarPerServing = parsedLabel?.sugarG ?: 0.0,
                                    sodiumPerServingMg = parsedLabel?.sodiumMg ?: 0,
                                    source = "SCAN",
                                    saveToQuickFoods = true
                                )
                                onLogged()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Today's Log", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
