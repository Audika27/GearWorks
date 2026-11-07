package com.gearworks.idle

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Gearworks.game.AuthResult
import com.Gearworks.game.AuthService
import com.Gearworks.game.R
import com.Gearworks.game.SupabaseCloud
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

// Font family retro pixel art
private val LoginDisplayFont = FontFamily(Font(R.font.press_start_2p))
private val LoginBodyFont = FontFamily(Font(R.font.pixeloid_sans))
private val LoginBodyBoldFont = FontFamily(Font(R.font.pixeloid_sans_bold))

// Blacksmith Forge & Ember Color Palette
private val ForgeBgTop = Color(0xFF0C0603)
private val ForgeBgMid = Color(0xFF190C06)
private val ForgeBgBottom = Color(0xFF281106)

private val EmberGold = Color(0xFFFFD54F)
private val EmberGoldBright = Color(0xFFFFE082)
private val EmberOrange = Color(0xFFFF8F00)
private val EmberFlame = Color(0xFFFF5722)
private val DeepCharcoal = Color(0xFF140A05)

private val Parchment = Color(0xFFFFF4DE)
private val MutedParchment = Color(0xFFC7B39B)
private val DarkParchment = Color(0xFF8F7C66)

private val PanelDark = Color(0xFF160E0A)
private val PanelDarker = Color(0xFF100906)
private val PanelBorderOuter = Color(0xFF54341E)
private val PanelBorderInner = Color(0xFF8C5832)

private val ErrorPanelBg = Color(0xFF2D1010)
private val ErrorPanelBorder = Color(0xFFD32F2F)
private val ErrorText = Color(0xFFFF8A80)

private val SuccessPanelBg = Color(0xFF142918)
private val SuccessPanelBorder = Color(0xFF388E3C)
private val SuccessText = Color(0xFFA5D6A7)

private data class LoginEmberParticle(
    val xRatio: Float,
    val ySeed: Float,
    val size: Float,
    val speed: Float,
    val color: Color,
    val swayWidth: Float
)

/**
 * Formulir login bergaya Blacksmith Forge untuk GearWorks.
 *
 * Mendukung dua mode tampilan:
 * - [embedded] = true: Tampil sebagai overlay elegan di atas scene loading tempa pedang.
 *   Tidak menggambar background forge penuh, logo, atau partikel bara sendiri sehingga
 *   scene animasi di latar belakang tetap terlihat. Jarak vertikal dipadatkan agar pas di layar.
 * - [embedded] = false: Mode mandiri layar penuh dengan latar belakang tungku dan animasi bara api.
 */
@Composable
fun LoginScreen(
    onSignedIn: (SupabaseCloud.Session) -> Unit,
    onContinueAsGuest: () -> Unit,
    embedded: Boolean = false,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }

    val auth = remember { AuthService() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 20 partikel bara melayang untuk mode non-embedded
    val embers = remember {
        listOf(
            LoginEmberParticle(0.08f, 0.20f, 3.5f, 0.9f, EmberGold, 0.02f),
            LoginEmberParticle(0.18f, 0.85f, 4.0f, 1.1f, EmberOrange, 0.03f),
            LoginEmberParticle(0.25f, 0.45f, 2.8f, 0.8f, EmberFlame, 0.025f),
            LoginEmberParticle(0.35f, 0.90f, 3.2f, 1.2f, EmberGoldBright, 0.02f),
            LoginEmberParticle(0.48f, 0.15f, 4.5f, 0.7f, EmberOrange, 0.035f),
            LoginEmberParticle(0.55f, 0.70f, 2.5f, 1.0f, EmberFlame, 0.02f),
            LoginEmberParticle(0.68f, 0.35f, 3.8f, 0.85f, EmberGold, 0.03f),
            LoginEmberParticle(0.78f, 0.95f, 4.2f, 1.15f, EmberOrange, 0.025f),
            LoginEmberParticle(0.88f, 0.50f, 3.0f, 0.95f, EmberGoldBright, 0.02f),
            LoginEmberParticle(0.94f, 0.10f, 2.6f, 0.75f, EmberFlame, 0.03f),
            LoginEmberParticle(0.12f, 0.60f, 3.0f, 1.05f, EmberOrange, 0.025f),
            LoginEmberParticle(0.30f, 0.05f, 4.0f, 0.8f, EmberGold, 0.03f),
            LoginEmberParticle(0.42f, 0.65f, 2.4f, 1.25f, EmberFlame, 0.02f),
            LoginEmberParticle(0.62f, 0.80f, 3.6f, 0.9f, EmberGoldBright, 0.035f),
            LoginEmberParticle(0.72f, 0.25f, 2.8f, 1.1f, EmberOrange, 0.025f),
            LoginEmberParticle(0.82f, 0.75f, 3.4f, 0.85f, EmberFlame, 0.03f),
            LoginEmberParticle(0.22f, 0.38f, 2.2f, 1.0f, EmberGold, 0.02f),
            LoginEmberParticle(0.52f, 0.42f, 4.8f, 0.7f, EmberOrange, 0.03f),
            LoginEmberParticle(0.85f, 0.02f, 2.5f, 1.3f, EmberFlame, 0.025f),
            LoginEmberParticle(0.96f, 0.68f, 3.2f, 0.95f, EmberGoldBright, 0.02f)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "EmberTransition")
    val emberProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "EmberProgress"
    )

    fun submit(register: Boolean) {
        if (busy) return
        if (!com.Gearworks.game.NetworkUtils.isOnline(context)) {
            message = "⚠️ Tidak ada koneksi internet. Sambungkan ke jaringan untuk masuk."
            messageIsError = true
            return
        }
        busy = true
        message = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (register) auth.signUp(email, password) else auth.signIn(email, password)
            }
            busy = false
            when (result) {
                is AuthResult.SignedIn -> onSignedIn(result.session)
                AuthResult.EmailVerificationRequired -> {
                    message = "Akun dibuat! Cek email verifikasi Anda, lalu masuk."
                    messageIsError = false
                }
                is AuthResult.Failed -> {
                    message = result.message
                    messageIsError = true
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (embedded) {
                    Modifier
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(ForgeBgTop, ForgeBgMid, ForgeBgBottom)
                        )
                    )
                }
            )
            .imePadding()
    ) {
        // Efek visual latar belakang hanya untuk mode layar penuh
        if (!embedded) {
            LoginForgeBackground(embers = embers, emberProgress = emberProgress)
        }

        // Konten formulir scrollable, terpusat rapi di layar
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .then(
                    if (embedded) {
                        Modifier
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    }
                )
                .padding(
                    horizontal = if (embedded) 20.dp else 24.dp,
                    vertical = if (embedded) 16.dp else 20.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (embedded) Arrangement.Center else Arrangement.Top
        ) {
            if (!embedded) {
                Spacer(Modifier.height(16.dp))

                // Logo GearWorks hanya di mode layar penuh
                Image(
                    painter = painterResource(id = R.drawable.logo_gearvorks),
                    contentDescription = "GearWorks",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .heightIn(max = 140.dp)
                )

                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(8.dp))
            }

            // Header Titel Bergaya Blacksmith RPG (Aman dari missing glyph)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                DiamondOrnament(color = EmberOrange)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "AKUN PEMAIN",
                    color = EmberGold,
                    fontFamily = LoginDisplayFont,
                    fontSize = if (embedded) 15.sp else 16.sp,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(8.dp))
                DiamondOrnament(color = EmberOrange)
            }

            Spacer(Modifier.height(if (embedded) 4.dp else 6.dp))

            // Garis ornamen lelehan emas di bawah judul
            Box(
                modifier = Modifier
                    .width(if (embedded) 120.dp else 140.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, EmberOrange, Color.Transparent)
                        )
                    )
            )

            Spacer(Modifier.height(if (embedded) 6.dp else 8.dp))

            Text(
                text = "Masuk untuk menyinkronkan progres ke cloud,\natau langsung main sebagai Guest.",
                color = MutedParchment,
                fontFamily = LoginBodyFont,
                fontSize = if (embedded) 12.sp else 13.sp,
                lineHeight = if (embedded) 16.sp else 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(Modifier.height(if (embedded) 12.dp else 20.dp))

            // Card Panel Besi Tempa (Blacksmith Slate)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .shadow(
                        elevation = if (embedded) 16.dp else 12.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = EmberOrange.copy(alpha = 0.4f)
                    )
                    .background(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color(0xF820140D),
                                Color(0xF8160E0A),
                                Color(0xF8110906)
                            )
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(BorderStroke(1.5.dp, PanelBorderOuter), RoundedCornerShape(16.dp))
                    .padding(2.dp)
            ) {
                // Bingkai dekoratif Canvas untuk aksen rivet di 4 sudut & garis highlight atas
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    val rivetSize = 5.dp.toPx()
                    val offsetMargin = 8.dp.toPx()
                    val rivetColor = PanelBorderInner

                    // Rivet 4 sudut
                    drawRect(rivetColor, Offset(offsetMargin, offsetMargin), Size(rivetSize, rivetSize))
                    drawRect(rivetColor, Offset(size.width - offsetMargin - rivetSize, offsetMargin), Size(rivetSize, rivetSize))
                    drawRect(rivetColor, Offset(offsetMargin, size.height - offsetMargin - rivetSize), Size(rivetSize, rivetSize))
                    drawRect(rivetColor, Offset(size.width - offsetMargin - rivetSize, size.height - offsetMargin - rivetSize), Size(rivetSize, rivetSize))

                    // Garis highlight lelehan emas di tepi atas
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, EmberGold.copy(alpha = 0.5f), Color.Transparent)
                        ),
                        start = Offset(24.dp.toPx(), 2.dp.toPx()),
                        end = Offset(size.width - 24.dp.toPx(), 2.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (embedded) 18.dp else 20.dp,
                            vertical = if (embedded) 16.dp else 22.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (embedded) 12.dp else 16.dp)
                ) {
                    // FIELD EMAIL
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "EMAIL",
                            color = EmberGold,
                            fontFamily = LoginBodyBoldFont,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "contoh@email.com",
                                    color = DarkParchment,
                                    fontFamily = LoginBodyFont,
                                    fontSize = 13.sp
                                )
                            },
                            textStyle = TextStyle(
                                color = Parchment,
                                fontFamily = LoginBodyFont,
                                fontSize = 14.sp
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(8.dp),
                            colors = loginFieldColors()
                        )
                    }

                    // FIELD PASSWORD
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "KATA SANDI",
                            color = EmberGold,
                            fontFamily = LoginBodyBoldFont,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Minimal 6 karakter",
                                    color = DarkParchment,
                                    fontFamily = LoginBodyFont,
                                    fontSize = 13.sp
                                )
                            },
                            textStyle = TextStyle(
                                color = Parchment,
                                fontFamily = LoginBodyFont,
                                fontSize = 14.sp
                            ),
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit(register = false) }),
                            trailingIcon = {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF24150D))
                                        .border(1.dp, PanelBorderInner, RoundedCornerShape(6.dp))
                                        .clickable(enabled = !busy) {
                                            passwordVisible = !passwordVisible
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (passwordVisible) "TUTUP" else "LIHAT",
                                        color = EmberGold,
                                        fontFamily = LoginDisplayFont,
                                        fontSize = 8.sp
                                    )
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = loginFieldColors()
                        )
                    }

                    // BANNER STATUS / PESAN (Error atau Verifikasi Sukses)
                    message?.let { text ->
                        val isErr = messageIsError
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isErr) ErrorPanelBg else SuccessPanelBg)
                                .border(1.dp, if (isErr) ErrorPanelBorder else SuccessPanelBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isErr) "[!]" else "[OK]",
                                    color = if (isErr) ErrorText else SuccessText,
                                    fontFamily = LoginBodyBoldFont,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = text,
                                    color = if (isErr) ErrorText else SuccessText,
                                    fontFamily = LoginBodyFont,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // TOMBOL MASUK (Primary Button - Lelehan Emas Tempa)
                    Button(
                        onClick = { submit(register = false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (embedded) 48.dp else 52.dp)
                            .shadow(
                                elevation = if (busy) 0.dp else 6.dp,
                                shape = RoundedCornerShape(8.dp),
                                spotColor = EmberOrange
                            ),
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmberGold,
                            contentColor = DeepCharcoal,
                            disabledContainerColor = EmberGold.copy(alpha = 0.45f),
                            disabledContentColor = DeepCharcoal.copy(alpha = 0.65f)
                        ),
                        border = BorderStroke(1.dp, Color(0xFF8C5815))
                    ) {
                        if (busy) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = DeepCharcoal,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "MEMERIKSA...",
                                    fontFamily = LoginDisplayFont,
                                    fontSize = 11.sp,
                                    color = DeepCharcoal
                                )
                            }
                        } else {
                            Text(
                                text = "MASUK",
                                fontFamily = LoginDisplayFont,
                                fontSize = if (embedded) 13.sp else 14.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // TOMBOL DAFTAR AKUN (Secondary Button - Bingkai Emas Tempa)
                    OutlinedButton(
                        onClick = { submit(register = true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (embedded) 42.dp else 48.dp),
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.2.dp, EmberGold.copy(alpha = 0.85f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF1B110B),
                            contentColor = EmberGold
                        )
                    ) {
                        Text(
                            text = "DAFTAR AKUN",
                            fontFamily = LoginDisplayFont,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // PEMBATAS ORNAMEN RETRO
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(PanelBorderOuter)
                        )
                        Text(
                            text = "  ATAU  ",
                            color = DarkParchment,
                            fontFamily = LoginBodyBoldFont,
                            fontSize = 10.sp
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(PanelBorderOuter)
                        )
                    }

                    // TOMBOL MAIN SEBAGAI GUEST
                    Button(
                        onClick = {
                                if (!com.Gearworks.game.NetworkUtils.isOnline(context)) {
                                    message = "⚠️ Tidak ada koneksi internet. GearWorks adalah game online."
                                    messageIsError = true
                                } else {
                                    onContinueAsGuest()
                                }
                            },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (embedded) 40.dp else 44.dp),
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF22160F),
                            contentColor = Parchment,
                            disabledContainerColor = Color(0xFF18100B),
                            disabledContentColor = DarkParchment
                        ),
                        border = BorderStroke(1.dp, Color(0xFF4A301D))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.sword),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "MAIN SEBAGAI GUEST",
                                fontFamily = LoginBodyBoldFont,
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (embedded) 10.dp else 14.dp))

            // Catatan info status Guest di bawah form
            Text(
                text = "Progres guest tetap tersimpan aman di perangkat ini.",
                color = DarkParchment,
                fontFamily = LoginBodyFont,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )

            if (!embedded) {
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun DiamondOrnament(color: Color) {
    Canvas(modifier = Modifier.size(7.dp)) {
        val diamond = Path().apply {
            moveTo(size.width * 0.5f, 0f)
            lineTo(size.width, size.height * 0.5f)
            lineTo(size.width * 0.5f, size.height)
            lineTo(0f, size.height * 0.5f)
            close()
        }
        drawPath(diamond, color)
    }
}

@Composable
private fun LoginForgeBackground(
    embers: List<LoginEmberParticle>,
    emberProgress: Float
) {
    // Efek visual latar belakang: tungku hangat & bara api mengambang.
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Glow tungku atas (di belakang logo)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(EmberOrange.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.16f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.5f, h * 0.16f)
        )

        // Glow tungku bawah (di bawah form)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(EmberFlame.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.95f),
                radius = w * 0.95f
            ),
            radius = w * 0.95f,
            center = Offset(w * 0.5f, h * 0.95f)
        )

        // Render partikel bara api
        embers.forEach { ember ->
            val currentY = ((ember.ySeed - (emberProgress * ember.speed)) % 1f + 1f) % 1f
            val sway = sin((emberProgress * 2f * PI.toFloat()) + (ember.ySeed * 10f)) * ember.swayWidth
            val currentX = (ember.xRatio + sway).coerceIn(0.02f, 0.98f)

            val alphaFactor = when {
                currentY < 0.15f -> (currentY / 0.15f).coerceIn(0f, 1f)
                currentY > 0.85f -> ((1f - currentY) / 0.15f).coerceIn(0f, 1f)
                else -> 1f
            }

            drawCircle(
                color = ember.color.copy(alpha = 0.85f * alphaFactor),
                radius = ember.size,
                center = Offset(currentX * w, currentY * h)
            )
        }
    }
}

@Composable
private fun loginFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = EmberGold,
    unfocusedBorderColor = PanelBorderOuter,
    focusedLabelColor = EmberGold,
    unfocusedLabelColor = MutedParchment,
    cursorColor = EmberGold,
    focusedTextColor = Parchment,
    unfocusedTextColor = Parchment,
    focusedContainerColor = PanelDarker,
    unfocusedContainerColor = PanelDarker
)

@Preview(showBackground = true, widthDp = 380, heightDp = 780)
@Composable
private fun LoginScreenFullPreview() {
    LoginScreen(
        onSignedIn = {},
        onContinueAsGuest = {},
        embedded = false
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF140A05, widthDp = 380, heightDp = 780)
@Composable
private fun LoginScreenEmbeddedPreview() {
    LoginScreen(
        onSignedIn = {},
        onContinueAsGuest = {},
        embedded = true
    )
}
