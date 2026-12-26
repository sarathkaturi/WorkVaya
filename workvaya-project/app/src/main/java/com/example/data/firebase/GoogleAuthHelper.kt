package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Verified Google Sign-In payload containing both the FirebaseUser and raw Google ID token
 * so the app can exchange the verified ID token with the WORKVAYA backend (/api/v1/auth/google).
 */
data class GoogleSignInResult(
  val firebaseUser: FirebaseUser,
  val googleIdToken: String
)

/**
 * Unwraps ContextWrapper (e.g., Compose AlertDialog / ModalBottomSheet ContextThemeWrapper)
 * to locate the host Activity required by Jetpack Credential Manager.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

private fun formatGoogleAuthError(e: Exception): String = when (e) {
  is NoCredentialException ->
    "No Google account is available for sign-in on this device, or the app's SHA-1 certificate is not registered in Firebase Console."
  is GetCredentialProviderConfigurationException ->
    "Google Play Services Credential Manager is unavailable or outdated on this device."
  is FirebaseAuthException -> when (e.errorCode) {
    "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_ID_TOKEN" ->
      "Google token rejected by Firebase (${e.errorCode}). Verify Google Sign-In is enabled and SHA-1/Web Client ID match."
    "ERROR_OPERATION_NOT_ALLOWED" ->
      "Google Sign-In provider is disabled in Firebase Console. Enable it under Authentication > Sign-in method."
    "ERROR_USER_DISABLED" ->
      "This account has been disabled. Contact WORKVAYA Support."
    "ERROR_NETWORK_REQUEST_FAILED" ->
      "Network error while verifying Google Sign-In. Check your internet connection."
    else -> "Firebase sign-in failed (${e.errorCode}): ${e.localizedMessage ?: "Unknown error"}"
  }
  is GetCredentialException ->
    "Google Sign-In failed (${e.type}): ${e.errorMessage ?: e.localizedMessage ?: "Check OAuth SHA-1 configuration."}"
  else -> {
    val raw = e.localizedMessage ?: "Google Sign-In failed. Please try again."
    if (raw.contains("API key not valid", ignoreCase = true)) {
      "Firebase API key configuration error. Rebuild with the latest google-services.json and verify Identity Toolkit API is enabled on workvaya2028."
    } else {
      raw
    }
  }
}

/**
 * Silent Google auto sign-in on startup using a single GetGoogleIdOption per request.
 */
fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: (FirebaseUser) -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope,
) {
  val existing = Firebase.auth.currentUser
  if (existing != null) {
    onAuthSuccess(existing)
    return
  }
  // A fresh installation or signed-out user must choose Sign In explicitly.
  onUnauthenticated()
}

/**
 * Interactive Google Sign-In using a single GetSignInWithGoogleOption per request.
 * Never swallows credential configuration errors silently.
 */
fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: (GoogleSignInResult) -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {},
) {
  val activity = context.findActivity() ?: run {
    onAuthError("Unable to launch Google Sign-In without an Activity context.")
    return
  }
  val clientId = try {
    context.getString(R.string.default_web_client_id).trim()
  } catch (_: Exception) {
    ""
  }
  if (clientId.isBlank()) {
    onAuthError("Google Sign-In configuration missing: default_web_client_id is not set in google-services.json.")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        if (token.isBlank()) {
          onAuthError("Google Sign-In did not return a valid identity token.")
          return@launch
        }
        val result = Firebase.auth.signInWithCredential(
          GoogleAuthProvider.getCredential(token, null)
        ).await()
        val user = result.user
        if (user == null) {
          onAuthError("Google Sign-In completed without a user profile.")
        } else if (user.email.isNullOrBlank()) {
          Firebase.auth.signOut()
          onAuthError("Your Google account did not share a verified email address.")
        } else {
          onAuthSuccess(GoogleSignInResult(firebaseUser = user, googleIdToken = token))
        }
      } else {
        onAuthError("Unexpected credential type returned by Google Sign-In (${cred.type}).")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In cancelled or rejected by system: ${e.errorMessage ?: e.message}", e)
      val errText = e.errorMessage?.toString().orEmpty()
      if (errText.contains("developer", ignoreCase = true) || errText.contains("sha", ignoreCase = true) || errText.contains("10")) {
        onAuthError("Google Sign-In configuration error ($errText). Verify package name and signing SHA-1 in Firebase Console.")
      } else {
        onAuthCancelled()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(formatGoogleAuthError(e))
    }
  }
}

/**
 * Clears Credential Manager state and signs out from Firebase Auth inside NonCancellable
 * so UI unmount does not race listener teardown.
 */
fun signOutFromFirebase(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {},
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}
