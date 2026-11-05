package com.gearworks.idle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Gearworks.game.AuthResult
import com.Gearworks.game.AuthService
import com.Gearworks.game.R
import com.Gearworks.game.SupabaseCloud
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LoginDisplayFont = FontFamily(Font(R.font.press_start_2p))
private val LoginBodyFont = FontFamily(Font(R.font.pixeloid_sans))
private val LoginBodyBoldFont = FontFamily(Font(R.font.pixeloid_sans_bold))

private val EmberGold = Color(0xFFFFC24B)
private val EmberOrange = Color(0xFFFF7A18)
private val Parchment = Color(0xFFFFF3D6)
private val MutedParchment = Color(0xFFC9B79B)
private val PanelBrown = Color(0xFF1C120D)
private val BorderBrown = Color(0xFF6B4A2F)
private val ErrorRed = Color(0xFFFF6B5E)
private val SuccessGreen = Color(0xFF7ED98B)
private val Ink = Color(0xFF1A0E06)

/**
 * Halaman login sebelum loading screen.
 *
 * Logic sesi berada di [AuthService] dan `AuthSessionStore`; file ini hanya mengurus
 * state tampilan. Jangan ubah signature callback tanpa memperbarui `MainActivity`.
 */
@Composable
fun LoginScreen(
    onSignedIn: (SupabaseCloud.Session) -> Unit,
    onContinueAsGuest: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    val auth = remember { AuthService() }
    val scope = rememberCoroutineScope()

    fun submit(register: Boolean) {
        if (busy) return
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
                    message = "Akun dibuat. Cek email untuk verifikasi, lalu masuk."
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
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF090402), Color(0xFF1A0D06), Color(0xFF2A160C))
                )
            )
            .imePadding()
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmberOrange.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.18f),
                    radius = size.width
                ),
                radius = size.width,
                center = Offset(size.width * 0.5f, size.height * 0.18f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmberGold.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.92f),
                    radius = size.width * 0.8f
                ),
                radius = size.width * 0.8f,
                center = Offset(size.width * 0.5f, size.height * 0.92f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Image(
                painter = painterResource(id = R.drawable.logo_gearvorks),
                contentDescription = "GearWorks",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(0.82f)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "AKUN PEMAIN",
                color = EmberGold,
                fontFamily = LoginDisplayFont,
                fontSize = 18.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Masuk untuk menyimpan progres ke cloud, atau main sebagai guest.",
                color = MutedParchment,
                fontFamily = LoginBodyFont,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBrown, RoundedCornerShape(20.dp))
                    .border(1.dp, BorderBrown, RoundedCornerShape(20.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text("EMAIL", fontFamily = LoginBodyBoldFont, fontSize = 13.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Parchment,
                        fontFamily = LoginBodyFont,
                        fontSize = 17.sp
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = loginFieldColors()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text("PASSWORD", fontFamily = LoginBodyBoldFont, fontSize = 13.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Parchment,
                        fontFamily = LoginBodyFont,
                        fontSize = 17.sp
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
                        TextButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = !busy
                        ) {
                            Text(
                                text = if (passwordVisible) "SEMBUNYIKAN" else "LIHAT",
                                color = EmberGold,
                                fontFamily = LoginBodyBoldFont,
                                fontSize = 11.sp
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = loginFieldColors()
                )

                message?.let { text ->
                    Text(
                        text = text,
                        color = if (messageIsError) ErrorRed else SuccessGreen,
                        fontFamily = LoginBodyBoldFont,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = { submit(register = false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmberGold,
                        contentColor = Ink,
                        disabledContainerColor = EmberGold.copy(alpha = 0.45f),
                        disabledContentColor = Ink.copy(alpha = 0.65f)
                    )
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Ink,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("MASUK", fontFamily = LoginDisplayFont, fontSize = 15.sp)
                    }
                }

                OutlinedButton(
                    onClick = { submit(register = true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmberGold.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmberGold)
                ) {
                    Text("DAFTAR AKUN", fontFamily = LoginDisplayFont, fontSize = 13.sp)
                }

                TextButton(
                    onClick = onContinueAsGuest,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy
                ) {
                    Text(
                        text = "MAIN SEBAGAI GUEST",
                        color = Parchment,
                        fontFamily = LoginBodyBoldFont,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Progres guest tetap tersimpan di perangkat ini.",
                color = MutedParchment.copy(alpha = 0.75f),
                fontFamily = LoginBodyFont,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun loginFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = EmberGold,
    unfocusedBorderColor = BorderBrown,
    focusedLabelColor = EmberGold,
    unfocusedLabelColor = MutedParchment,
    cursorColor = EmberGold,
    focusedTextColor = Parchment,
    unfocusedTextColor = Parchment,
    focusedContainerColor = Color(0xFF140D09),
    unfocusedContainerColor = Color(0xFF140D09)
)
