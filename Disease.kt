package com.example.krishi_ai.features.planthealth.disease

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.krishi_ai.ThemeViewModel
import com.example.krishi_ai.features.planthealth.common.rememberPHColors
import com.example.krishi_ai.ui.theme.ProductSans
import com.example.krishi_ai.utils.TranslatedText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiseaseDetectionPage(
    themeViewModel: ThemeViewModel,
    onBack: () -> Unit
) {
    val colors = rememberPHColors(themeViewModel.darkMode)
    val languageCode = themeViewModel.currentLanguageCode
    val context = LocalContext.current
    
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var showResult by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    
    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }
    
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            result = ""
            showResult = false
            isAnalyzing = true
        }
    }

    LaunchedEffect(isAnalyzing) {
        if (isAnalyzing && selectedImageUri != null) {
            val res = performDiseaseDetection(selectedImageUri!!, httpClient, context)
            result = res
            isAnalyzing = false
            showResult = true
            saveToFirebase(res)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TranslatedText("Disease Detection", languageCode, fontWeight = FontWeight.Bold, fontFamily = ProductSans) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.CardWhite)
            )
        },
        containerColor = colors.BgSurface
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (selectedImageUri == null) {
                    Column(
                        modifier = Modifier.padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CapturePlaceholder(colors, languageCode) { galleryLauncher.launch("image/*") }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                    ) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = "Selected Crop",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        
                        if (isAnalyzing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = Color.White)
                                    Spacer(Modifier.height(12.dp))
                                    TranslatedText("AI is analyzing...", languageCode, color = Color.White)
                                }
                            }
                        }
                    }
                    
                    Spacer(Modifier.height(20.dp))
                    
                    if (showResult && result.isNotEmpty()) {
                        DetectionResultCard(result, colors, languageCode)
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = { 
                            selectedImageUri = null
                            result = ""
                            showResult = false 
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.GreenDark),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        TranslatedText("Scan Another", languageCode, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun CapturePlaceholder(colors: com.example.krishi_ai.features.planthealth.common.PHColors, languageCode: String, onPick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier
                .size(120.dp)
                .clickable { onPick() },
            shape = CircleShape,
            color = colors.GreenSoft,
            border = androidx.compose.foundation.BorderStroke(2.dp, colors.GreenLight)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(40.dp), tint = colors.GreenDark)
            }
        }
        Spacer(Modifier.height(24.dp))
        TranslatedText("Upload or Take Photo", languageCode, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        TranslatedText("Make sure the leaf is clearly visible", languageCode, color = Color.Gray, textAlign = TextAlign.Center)
        
        Spacer(Modifier.height(32.dp))
        
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = onPick, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                TranslatedText("Gallery", languageCode)
            }
            Button(onClick = onPick, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.GreenDark)) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                TranslatedText("Camera", languageCode)
            }
        }
    }
}

@Composable
fun DetectionResultCard(
    result: String,
    colors: com.example.krishi_ai.features.planthealth.common.PHColors,
    languageCode: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.CardWhite),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFFFFEBEE), shape = CircleShape) {
                    Text("⚠️", modifier = Modifier.padding(8.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    TranslatedText("Potential Disease Detected", languageCode, fontSize = 12.sp, color = Color.Gray)
                    TranslatedText("AI Diagnosis Results", languageCode, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
                }
            }
            
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
            Spacer(Modifier.height(16.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.GreenSoft, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                TranslatedText(
                    text = result,
                    targetLanguageCode = languageCode,
                    lineHeight = 22.sp,
                    color = Color.DarkGray,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            
            Spacer(Modifier.height(12.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { TranslatedText("Organic Fix", languageCode) })
                AssistChip(onClick = {}, label = { TranslatedText("Full Report", languageCode) })
            }
        }
    }
}

private suspend fun performDiseaseDetection(uri: Uri, client: OkHttpClient, context: android.content.Context): String = withContext(Dispatchers.IO) {
    try {
        val inputStream: InputStream = context.contentResolver.openInputStream(uri) ?: return@withContext "❌ Could not open selected image."
        val bytes = inputStream.readBytes()
        inputStream.close()

        val base64Image = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

        val contentTextObj = JSONObject().apply {
            put("type", "text")
            put("text", "You are an expert botanist and plant pathologist. Analyze this plant image carefully. First, identify the specific plant name or species. Closely examine the leaf shape, venation, margins, and texture to make your best educated guess (mention the most likely genus/species or candidate plants; do not simply say 'not identifiable'). Next, identify any diseases, pests, or nutrient deficiencies visible. Provide a clear breakdown: Plant Name, Identified Disease or Problem Name, Visible Symptoms, Confidence Level, and Actionable Organic/Chemical Treatments. If the plant is healthy, say so clearly. If it is not a plant or is completely unclear, say so plainly.")
        }
        val contentImageObj = JSONObject().apply {
            put("type", "image_url")
            put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Image"))
        }
        val contentArray = JSONArray().apply {
            put(contentTextObj)
            put(contentImageObj)
        }
        val messageObj = JSONObject().apply {
            put("role", "user")
            put("content", contentArray)
        }
        val messagesArray = JSONArray().apply {
            put(messageObj)
        }
        val jsonBody = JSONObject().apply {
            put("model", "google/gemini-2.5-flash")
            put("messages", messagesArray)
            put("max_tokens", 600)
        }

        val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaTypeOrNull())

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer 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")
            .header("Content-Type", "application/json")
            .header("User-Agent", "Mozilla/5.0")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            return@withContext "❌ Server returned error code: ${response.code}"
        }
        val bodyString = response.body?.string() ?: return@withContext "❌ Received empty response from server."
        val choices = JSONObject(bodyString).getJSONArray("choices")
        if (choices.length() > 0) {
            choices.getJSONObject(0).getJSONObject("message").getString("content")
        } else {
            "❌ No analysis results returned."
        }
    } catch (e: Exception) {
        Log.e("DiseaseID", "Error: ${e.message}", e)
        "❌ Error identifying disease: ${e.localizedMessage ?: "Unknown error"}"
    }
}

private fun saveToFirebase(res: String) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val data = hashMapOf(
        "result" to res,
        "timestamp" to FieldValue.serverTimestamp()
    )
    FirebaseFirestore.getInstance().collection("users").document(uid)
        .collection("activity_history").add(data)
}
