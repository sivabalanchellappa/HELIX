package com.tcprivatelimited.hitlerai.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.local.WorkspacePreferences
import com.tcprivatelimited.hitlerai.firebase.attemptAutoSignIn
import com.tcprivatelimited.hitlerai.firebase.formatE164PhoneNumber
import com.tcprivatelimited.hitlerai.firebase.onGoogleSignInClicked
import com.tcprivatelimited.hitlerai.firebase.startPhoneNumberVerification
import com.tcprivatelimited.hitlerai.firebase.verifyPhoneOtpCode
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.SerifGreetingFontFamily
import com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val AuthOutlineBorder = Color(0xFF3A4360)
private val AuthMutedText = Color(0xFFC5C9D6)
private val AuthFieldLabelMuted = Color(0xFFB5BCD0)

private enum class AuthInputMode {
    EMAIL,
    PHONE
}

private data class CountryDialOption(
    val countryName: String,
    val dialCode: String
) {
    val label: String get() = "$countryName ($dialCode)"
}

private val CountryDialOptions = listOf(
    CountryDialOption("India", "+91"),
    CountryDialOption("United States", "+1"),
    CountryDialOption("United Kingdom", "+44"),
    CountryDialOption("United Arab Emirates", "+971"),
    CountryDialOption("Canada", "+1"),
    CountryDialOption("Australia", "+61"),
    CountryDialOption("Singapore", "+65"),
    CountryDialOption("Germany", "+49")
)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val preferences = remember(context) { WorkspacePreferences(context) }
    val preset = LocalWorkspacePreset.current

    var isCheckingSession by remember { mutableStateOf(true) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isPhoneLoading by remember { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var showEmailPasswordDialog by remember { mutableStateOf(false) }
    var isEmailSignUp by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var emailDialogError by remember { mutableStateOf<String?>(null) }

    var authMode by remember { mutableStateOf(AuthInputMode.EMAIL) }
    var emailInput by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(CountryDialOptions.first()) }
    var showCountryMenu by remember { mutableStateOf(false) }
    var mobileNumber by remember { mutableStateOf("") }

    // Optional SMS OTP step
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var formattedPhoneDisplay by remember { mutableStateOf("") }
    var resendCountdown by remember { mutableIntStateOf(0) }
    var smsProviderUnavailable by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var legalDialogTopic by remember { mutableStateOf<String?>(null) }

    val anyBusy = isCheckingSession || isGoogleLoading || isPhoneLoading || isEmailLoading

    BackHandler(enabled = verificationId != null || authMode == AuthInputMode.PHONE) {
        if (verificationId != null) {
            verificationId = null
            otpCode = ""
            errorMessage = null
            infoMessage = null
        } else if (authMode == AuthInputMode.PHONE) {
            authMode = AuthInputMode.EMAIL
            errorMessage = null
            infoMessage = null
        }
    }

    LaunchedEffect(Unit) {
        delay(150L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    LaunchedEffect(resendCountdown) {
        if (resendCountdown > 0) {
            delay(1000L)
            resendCountdown -= 1
        }
    }

    fun launchGoogleAuth(linkedPhone: String? = null, emailHint: String? = null) {
        errorMessage = null
        infoMessage = null
        isGoogleLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isGoogleLoading = false
                val uid = Firebase.auth.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    if (!linkedPhone.isNullOrBlank()) {
                        preferences.saveUserMobileProfile(uid = uid, phoneNumber = linkedPhone, displayName = null)
                    }
                    if (!emailHint.isNullOrBlank()) {
                        preferences.saveUserEmailHint(uid = uid, email = emailHint)
                    }
                }
                onAuthSuccess()
            },
            onAuthError = { message ->
                isGoogleLoading = false
                errorMessage = message
            },
            scope = scope,
            onAuthCancelled = {
                isGoogleLoading = false
            }
        )
    }

    fun handlePrimaryContinue() {
        errorMessage = null
        infoMessage = null
        if (authMode == AuthInputMode.EMAIL) {
            val trimmed = emailInput.trim()
            if (trimmed.isNotEmpty() && (!trimmed.contains("@") || !trimmed.contains("."))) {
                errorMessage = "Please enter a valid email address."
                return
            }
            if (trimmed.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                errorMessage = "Enter a valid email address."
                return
            }
            passwordInput = ""
            emailDialogError = null
            isEmailSignUp = false
            showEmailPasswordDialog = true
        } else {
            val formatted = formatE164PhoneNumber(selectedCountry.dialCode, mobileNumber)
            if (formatted == null) {
                errorMessage = "Enter a valid phone number (7–15 digits)."
                return
            }
            launchGoogleAuth(linkedPhone = formatted)
        }
    }

    fun requestDirectSmsOtp(useResendToken: Boolean = false) {
        errorMessage = null
        infoMessage = null
        val formatted = formatE164PhoneNumber(selectedCountry.dialCode, mobileNumber)
        if (formatted == null) {
            errorMessage = "Enter a valid phone number (7–15 digits)."
            return
        }
        formattedPhoneDisplay = formatted
        isPhoneLoading = true
        startPhoneNumberVerification(
            context = context,
            e164PhoneNumber = formatted,
            displayNameForSignUp = null,
            resendToken = if (useResendToken) resendToken else null,
            scope = scope,
            onCodeSent = { verId, token ->
                isPhoneLoading = false
                smsProviderUnavailable = false
                verificationId = verId
                resendToken = token
                resendCountdown = 45
                infoMessage = "6-digit code sent to $formatted"
            },
            onAutoVerified = {
                isPhoneLoading = false
                val uid = Firebase.auth.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    preferences.saveUserMobileProfile(uid, formatted, null)
                }
                onAuthSuccess()
            },
            onProviderNotEnabled = { msg ->
                isPhoneLoading = false
                smsProviderUnavailable = true
                infoMessage = msg
            },
            onError = { msg ->
                isPhoneLoading = false
                errorMessage = msg
            }
        )
    }

    fun submitOtp() {
        val verId = verificationId ?: return
        errorMessage = null
        isPhoneLoading = true
        verifyPhoneOtpCode(
            context = context,
            verificationId = verId,
            otpCode = otpCode,
            displayNameForSignUp = null,
            scope = scope,
            onSuccess = {
                isPhoneLoading = false
                val uid = Firebase.auth.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    preferences.saveUserMobileProfile(uid, formattedPhoneDisplay, null)
                }
                onAuthSuccess()
            },
            onError = { msg ->
                isPhoneLoading = false
                errorMessage = msg
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WorkspaceBackgroundCanvas(
            preset = preset,
            ambientGlowEnabled = true
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 460.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar with circular back icon
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            when {
                                verificationId != null -> {
                                    verificationId = null
                                    otpCode = ""
                                    errorMessage = null
                                    infoMessage = null
                                }
                                authMode == AuthInputMode.PHONE -> {
                                    authMode = AuthInputMode.EMAIL
                                    errorMessage = null
                                    infoMessage = null
                                }
                                else -> {
                                    emailInput = ""
                                    errorMessage = null
                                    infoMessage = null
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("auth_back_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(preset.surfaceColor.copy(alpha = 0.85f))
                                .border(1.dp, preset.borderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Centered App Emblem + Brand Lockup
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(LogoViolet.copy(alpha = 0.6f), LogoCoral.copy(alpha = 0.6f))
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = SerifGreetingFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = stringResource(R.string.brand_byline),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = LogoCoral,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.auth_headline),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.auth_subheadline),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp
                    ),
                    color = AuthMutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(34.dp))

                if (verificationId != null) {
                    // 6-digit SMS OTP verification step
                    Text(
                        text = "Enter the 6-digit code sent to $formattedPhoneDisplay",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuthMutedText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { value ->
                            otpCode = value.filter { it.isDigit() }.take(6)
                        },
                        label = { Text(stringResource(R.string.auth_otp_label)) },
                        singleLine = true,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (!anyBusy && otpCode.length == 6) submitOtp() }
                        ),
                        colors = authFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = { submitOtp() },
                        enabled = !anyBusy && otpCode.length == 6,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                            disabledContainerColor = Color.White.copy(alpha = 0.45f),
                            disabledContentColor = Color.Black.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isPhoneLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Verifying…", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        } else {
                            Text("Continue", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                verificationId = null
                                otpCode = ""
                                errorMessage = null
                                infoMessage = null
                            },
                            enabled = !anyBusy
                        ) {
                            Text("Change number", color = AuthMutedText)
                        }
                        TextButton(
                            onClick = { requestDirectSmsOtp(useResendToken = true) },
                            enabled = !anyBusy && resendCountdown == 0
                        ) {
                            Text(
                                text = if (resendCountdown > 0) "Resend (${resendCountdown}s)" else "Resend code",
                                color = Color.White
                            )
                        }
                    }
                } else {
                    if (authMode == AuthInputMode.EMAIL) {
                        // Email mode (Screenshot 2)
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                errorMessage = null
                            },
                            label = { Text("Email") },
                            singleLine = true,
                            enabled = !anyBusy,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!anyBusy) handlePrimaryContinue() }
                            ),
                            colors = authFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_input")
                        )
                    } else {
                        // Phone mode: Country/Region dropdown + Phone number
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(preset.surfaceColor.copy(alpha = 0.78f))
                                    .border(1.dp, preset.borderColor, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !anyBusy) { showCountryMenu = true }
                                    .padding(horizontal = 16.dp, vertical = 17.dp)
                                    .testTag("auth_country_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = selectedCountry.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                        color = Color.White
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "Select country or region",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Country/Region",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = AuthFieldLabelMuted,
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(preset.surfaceColor)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )

                            DropdownMenu(
                                expanded = showCountryMenu,
                                onDismissRequest = { showCountryMenu = false },
                                modifier = Modifier.background(preset.surfaceColor)
                            ) {
                                CountryDialOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                color = Color.White
                                            )
                                        },
                                        onClick = {
                                            selectedCountry = option
                                            showCountryMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { value ->
                                mobileNumber = value.filter { it.isDigit() || it == ' ' || it == '-' }.take(16)
                                errorMessage = null
                            },
                            label = { Text("Phone number") },
                            singleLine = true,
                            enabled = !anyBusy,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!anyBusy) handlePrimaryContinue() }
                            ),
                            colors = authFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mobile_number_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Bright white "Continue" pill CTA
                    Button(
                        onClick = { handlePrimaryContinue() },
                        enabled = !anyBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                            disabledContainerColor = Color.White.copy(alpha = 0.6f),
                            disabledContentColor = Color.Black.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("auth_continue_button")
                    ) {
                        if (isGoogleLoading || isCheckingSession) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isCheckingSession) "Checking session…" else "Continuing…",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                            )
                        } else {
                            Text(
                                text = "Continue",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                            )
                        }
                    }

                    // Optional direct SMS OTP link in phone mode when user entered digits
                    if (authMode == AuthInputMode.PHONE && mobileNumber.any { it.isDigit() } && !smsProviderUnavailable) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { requestDirectSmsOtp(useResendToken = false) },
                            enabled = !anyBusy,
                            modifier = Modifier.testTag("send_otp_button")
                        ) {
                            if (isPhoneLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sending SMS code…", color = AuthMutedText)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sms,
                                    contentDescription = null,
                                    tint = AuthMutedText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Verify via SMS OTP",
                                    color = AuthMutedText,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // Status / Error banners
                    if (!infoMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1A1D24),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2B1416),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFF8A8A),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // "OR" Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = Color(0xFF24262B),
                            thickness = 1.dp
                        )
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp,
                                fontSize = 12.sp
                            ),
                            color = AuthMutedText
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = Color(0xFF24262B),
                            thickness = 1.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    // Outlined "Continue with Google" pill
                    OutlinedButton(
                        onClick = { launchGoogleAuth() },
                        enabled = !anyBusy,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, preset.borderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = preset.surfaceColor.copy(alpha = 0.82f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        GoogleColorMark(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            ),
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Outlined "Continue with phone" / "Continue with email" toggle pill
                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            authMode = if (authMode == AuthInputMode.EMAIL) {
                                AuthInputMode.PHONE
                            } else {
                                AuthInputMode.EMAIL
                            }
                        },
                        enabled = !anyBusy,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, preset.borderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = preset.surfaceColor.copy(alpha = 0.82f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag(
                                if (authMode == AuthInputMode.EMAIL) {
                                    "auth_switch_to_phone_button"
                                } else {
                                    "auth_switch_to_email_button"
                                }
                            )
                    ) {
                        Icon(
                            imageVector = if (authMode == AuthInputMode.EMAIL) {
                                Icons.Outlined.Phone
                            } else {
                                Icons.Outlined.MailOutline
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (authMode == AuthInputMode.EMAIL) {
                                "Continue with phone"
                            } else {
                                "Continue with email"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            ),
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom pinned Terms of Use · Privacy Policy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Terms of Use",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        textDecoration = TextDecoration.Underline
                    ),
                    color = AuthMutedText,
                    modifier = Modifier
                        .clickable { legalDialogTopic = "Terms of Use" }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("auth_terms_link")
                )
                Text(
                    text = " · ",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = AuthMutedText
                )
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        textDecoration = TextDecoration.Underline
                    ),
                    color = AuthMutedText,
                    modifier = Modifier
                        .clickable { legalDialogTopic = "Privacy Policy" }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("auth_privacy_link")
                )
            }
        }
    }
    }

    if (showEmailPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isEmailLoading) {
                    showEmailPasswordDialog = false
                    passwordInput = ""
                    emailDialogError = null
                }
            },
            containerColor = preset.surfaceColor,
            titleContentColor = Color.White,
            textContentColor = AuthMutedText,
            title = {
                Text(if (isEmailSignUp) "Create your HELIX account" else "Sign in to HELIX")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(emailInput.trim(), color = AuthMutedText)
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            emailDialogError = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        enabled = !isEmailLoading,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                    )
                    if (emailDialogError != null) {
                        Text(emailDialogError.orEmpty(), color = Color(0xFFFF8A80))
                    }
                    TextButton(
                        onClick = { isEmailSignUp = !isEmailSignUp; emailDialogError = null },
                        enabled = !isEmailLoading
                    ) {
                        Text(
                            if (isEmailSignUp) "Already have an account? Sign in"
                            else "New to HELIX? Create account",
                            color = Color.White
                        )
                    }
                    if (!isEmailSignUp) {
                        TextButton(
                            onClick = {
                                val address = emailInput.trim()
                                if (address.isNotBlank()) {
                                    isEmailLoading = true
                                    scope.launch {
                                        try {
                                            Firebase.auth.sendPasswordResetEmail(address).await()
                                            emailDialogError = "Password reset email sent. Check your inbox."
                                        } catch (e: Exception) {
                                            emailDialogError = e.localizedMessage ?: "Could not send password reset email."
                                        } finally {
                                            isEmailLoading = false
                                        }
                                    }
                                }
                            },
                            enabled = !isEmailLoading
                        ) {
                            Text("Forgot password?", color = AuthMutedText)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isEmailLoading && passwordInput.length >= 6,
                    onClick = {
                        isEmailLoading = true
                        emailDialogError = null
                        scope.launch {
                            try {
                                if (isEmailSignUp) {
                                    Firebase.auth.createUserWithEmailAndPassword(emailInput.trim(), passwordInput).await()
                                } else {
                                    Firebase.auth.signInWithEmailAndPassword(emailInput.trim(), passwordInput).await()
                                }
                                showEmailPasswordDialog = false
                                passwordInput = ""
                                onAuthSuccess()
                            } catch (e: Exception) {
                                emailDialogError = when {
                                    e.message.orEmpty().contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                                        e.message.orEmpty().contains("PASSWORD_LOGIN_DISABLED", ignoreCase = true) ->
                                        "Email/password sign-in is not enabled for this Firebase project yet."
                                    else -> e.localizedMessage ?: "Email sign-in failed. Please try again."
                                }
                            } finally {
                                isEmailLoading = false
                            }
                        }
                    }
                ) {
                    if (isEmailLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(if (isEmailSignUp) "Create account" else "Sign in")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEmailPasswordDialog = false
                        passwordInput = ""
                        emailDialogError = null
                    },
                    enabled = !isEmailLoading
                ) { Text("Cancel", color = AuthMutedText) }
            }
        )
    }

    if (legalDialogTopic != null) {
        val topic = legalDialogTopic.orEmpty()
        AlertDialog(
            onDismissRequest = { legalDialogTopic = null },
            containerColor = preset.surfaceColor,
            titleContentColor = Color.White,
            textContentColor = AuthMutedText,
            title = { Text(topic, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (topic == "Terms of Use") {
                        "HELIX by TC Private Limited provides your personal six-specialist workspace, voice assistant, Ad Blocker Shield, and Remote Desktop tools. You retain full ownership of your conversations, projects, and saved materials."
                    } else {
                        "Your conversations, projects, and Library items are synced privately to your authenticated account. Microphone access is used only when you activate dictation, Live Voice, or background wake-word listening."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { legalDialogTopic = null }) {
                    Text("Close", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color.White,
    unfocusedBorderColor = LocalWorkspacePreset.current.borderColor.copy(alpha = 0.95f),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color.White.copy(alpha = 0.85f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Color.White,
    focusedContainerColor = LocalWorkspacePreset.current.surfaceColor.copy(alpha = 0.78f),
    unfocusedContainerColor = LocalWorkspacePreset.current.surfaceColor.copy(alpha = 0.72f)
)

@Composable
private fun GoogleColorMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red top-left arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue right-bottom arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -8f,
            sweepAngle = 54f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar of 'G'
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.94f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
