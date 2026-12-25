package com.example.data.remote

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Constant-time HMAC-SHA256 signature verification helper mirroring the exact
 * server-side verification contract required for Razorpay / Stripe payment webhooks.
 *
 * SECURITY RULE: Production secret keys live strictly on the backend server — NEVER inside the APK.
 */
object WebhookSignatureVerifier {

  fun computeHmacSha256Hex(payload: String, secret: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun verifySignature(payload: String, providedSignatureHex: String, secret: String): Boolean {
    if (payload.isEmpty() || providedSignatureHex.isBlank() || secret.isBlank()) return false
    val expected = computeHmacSha256Hex(payload, secret)
    return MessageDigest.isEqual(
      expected.lowercase().toByteArray(Charsets.UTF_8),
      providedSignatureHex.trim().lowercase().toByteArray(Charsets.UTF_8)
    )
  }
}
