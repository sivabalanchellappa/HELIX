package com.tcprivatelimited.hitlerai.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Formats and validates an international E.164 phone number from country code + local digits.
 */
fun formatE164PhoneNumber(countryCode: String, rawNumber: String): String? {
    val cleanCode = countryCode.trim().replace(Regex("[^+0-9]"), "")
    val normalizedCode = when {
        cleanCode.isEmpty() -> "+91"
        cleanCode.startsWith("+") -> cleanCode
        else -> "+$cleanCode"
    }
    val localDigits = rawNumber.trim().replace(Regex("[^0-9]"), "")
    if (localDigits.length < 7 || localDigits.length > 15) return null
    return "$normalizedCode$localDigits"
}

/**
 * Starts real Firebase Phone Number verification (SMS OTP) for Sign In or Sign Up.
 */
fun startPhoneNumberVerification(
    context: Context,
    e164PhoneNumber: String,
    displayNameForSignUp: String?,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onProviderNotEnabled: (String) -> Unit = {},
    onError: (String) -> Unit
) {
    val activity = context.findHostActivity()
    if (activity == null) {
        onError("An active screen is required to verify your mobile number.")
        return
    }
    val authScope = (activity as? LifecycleOwner)?.lifecycleScope ?: scope

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            signInWithPhoneCredential(
                credential = credential,
                displayNameForSignUp = displayNameForSignUp,
                scope = authScope,
                onSuccess = onAutoVerified,
                onError = onError
            )
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(PHONE_AUTH_TAG, "Phone verification failed: ${e.message}", e)
            val msg = e.message.orEmpty()
            val isProviderDisabled = (e is FirebaseAuthException &&
                e.errorCode.equals("ERROR_OPERATION_NOT_ALLOWED", ignoreCase = true)) ||
                msg.contains("17006", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                msg.contains("not enabled", ignoreCase = true) ||
                msg.contains("not allowed", ignoreCase = true) ||
                msg.contains("BILLING_NOT_ENABLED", ignoreCase = true) ||
                msg.contains("Recaptcha", ignoreCase = true)

            if (isProviderDisabled) {
                onProviderNotEnabled(
                    "Direct SMS verification is currently unavailable. Tap 'Continue with Mobile & Google' to sign in immediately with your mobile number linked."
                )
                return
            }

            val friendly = when (e) {
                is FirebaseAuthInvalidCredentialsException ->
                    "Invalid mobile number format. Include your country code (e.g. +91 or +1)."
                is FirebaseTooManyRequestsException ->
                    "Too many OTP attempts right now. Please wait a moment and try again."
                else -> e.localizedMessage ?: "Could not send OTP. Try signing in with Google below."
            }
            onError(friendly)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(e164PhoneNumber)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        optionsBuilder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "verifyPhoneNumber threw exception", e)
        onError(e.localizedMessage ?: "Could not start phone verification.")
    }
}

/**
 * Verifies the 6-digit SMS OTP code and signs the user into HELIX.
 */
fun verifyPhoneOtpCode(
    context: Context,
    verificationId: String,
    otpCode: String,
    displayNameForSignUp: String?,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = otpCode.trim().replace(Regex("[^0-9]"), "")
    if (cleanCode.length < 6) {
        onError("Enter the 6-digit OTP code sent to your mobile number.")
        return
    }
    val activity = context.findHostActivity()
    val authScope = (activity as? LifecycleOwner)?.lifecycleScope ?: scope
    val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
    signInWithPhoneCredential(
        credential = credential,
        displayNameForSignUp = displayNameForSignUp,
        scope = authScope,
        onSuccess = onSuccess,
        onError = onError
    )
}

private fun signInWithPhoneCredential(
    credential: PhoneAuthCredential,
    displayNameForSignUp: String?,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        try {
            withContext(NonCancellable) {
                val result = Firebase.auth.signInWithCredential(credential).await()
                val desiredName = displayNameForSignUp?.trim().orEmpty()
                if (desiredName.isNotEmpty()) {
                    val user = result.user
                    if (user != null && user.displayName.isNullOrBlank()) {
                        try {
                            user.updateProfile(
                                UserProfileChangeRequest.Builder()
                                    .setDisplayName(desiredName)
                                    .build()
                            ).await()
                        } catch (profileErr: Exception) {
                            Log.w(PHONE_AUTH_TAG, "Could not update display name: ${profileErr.message}")
                        }
                    }
                }
            }
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            onError("Incorrect OTP code. Please check the SMS and try again.")
        } catch (e: Exception) {
            Log.e(PHONE_AUTH_TAG, "Phone OTP sign-in failed", e)
            onError(e.localizedMessage ?: "Mobile sign-in failed.")
        }
    }
}
