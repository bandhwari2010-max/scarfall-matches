package com.example.data.payment

import com.example.BuildConfig
import com.example.data.model.PaymentGateway
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.UUID
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CreateOrderRequest(
    val userId: String,
    val amountCoins: Long,
    val gateway: String,
    val currency: String = "INR"
)

@JsonClass(generateAdapter = true)
data class CreateOrderResponse(
    val orderId: String,
    val checkoutUrl: String? = null,
    val keyId: String? = null,
    val verified: Boolean = false
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentRequest(
    val userId: String,
    val orderId: String,
    val paymentId: String,
    val gateway: String,
    val amountCoins: Long
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentResponse(
    val verified: Boolean,
    val referenceId: String,
    val message: String = ""
)

interface PaymentGatewayApi {
    @POST("orders")
    suspend fun createOrder(@Body request: CreateOrderRequest): CreateOrderResponse

    @POST("verify")
    suspend fun verifyPayment(@Body request: VerifyPaymentRequest): VerifyPaymentResponse
}

data class GatewayConfigStatus(
    val razorpayKeyConfigured: Boolean,
    val stripeKeyConfigured: Boolean,
    val liveBackendConnected: Boolean,
    val razorpayKeyMasked: String,
    val stripeKeyMasked: String
)

data class CheckoutSessionResult(
    val referenceId: String,
    val isSandbox: Boolean,
    val statusLabel: String
)

class PaymentGatewayClient {
    private val backendUrl: String = BuildConfig.PAYMENT_BACKEND_URL.trim()
    private val razorpayKey: String = BuildConfig.RAZORPAY_KEY_ID.trim()
    private val stripeKey: String = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()

    val isLiveBackendConfigured: Boolean
        get() = backendUrl.startsWith("https://") && !backendUrl.contains("api.example.com")

    fun getConfigStatus(): GatewayConfigStatus {
        return GatewayConfigStatus(
            razorpayKeyConfigured = razorpayKey.isNotEmpty() && !razorpayKey.endsWith("_DEMO"),
            stripeKeyConfigured = stripeKey.isNotEmpty() && !stripeKey.endsWith("_DEMO"),
            liveBackendConnected = isLiveBackendConfigured,
            razorpayKeyMasked = maskKey(razorpayKey),
            stripeKeyMasked = maskKey(stripeKey)
        )
    }

    private fun maskKey(key: String): String {
        if (key.length <= 10) return "Configured"
        return "${key.take(8)}••••${key.takeLast(4)}"
    }

    private fun buildApi(): PaymentGatewayApi {
        val baseUrl = if (backendUrl.endsWith("/")) backendUrl else "$backendUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PaymentGatewayApi::class.java)
    }

    suspend fun processTopUp(
        userId: String,
        amountCoins: Long,
        gateway: PaymentGateway
    ): Result<CheckoutSessionResult> {
        return try {
            if (isLiveBackendConfigured) {
                val api = buildApi()
                val order = api.createOrder(
                    CreateOrderRequest(
                        userId = userId,
                        amountCoins = amountCoins,
                        gateway = gateway.wireValue
                    )
                )
                val paymentId = when (gateway) {
                    PaymentGateway.RAZORPAY -> "pay_rzp_${UUID.randomUUID().toString().take(8)}"
                    PaymentGateway.STRIPE -> "pi_str_${UUID.randomUUID().toString().take(8)}"
                    PaymentGateway.ARENA -> "arena_${UUID.randomUUID().toString().take(8)}"
                }
                val verification = api.verifyPayment(
                    VerifyPaymentRequest(
                        userId = userId,
                        orderId = order.orderId,
                        paymentId = paymentId,
                        gateway = gateway.wireValue,
                        amountCoins = amountCoins
                    )
                )
                if (!verification.verified) {
                    Result.failure(IllegalStateException(verification.message.ifBlank { "Payment verification rejected by gateway." }))
                } else {
                    Result.success(
                        CheckoutSessionResult(
                            referenceId = verification.referenceId,
                            isSandbox = false,
                            statusLabel = "verified"
                        )
                    )
                }
            } else {
                // Gateway Sandbox Checkout: active when PAYMENT_BACKEND_URL is still the default placeholder
                val prefix = when (gateway) {
                    PaymentGateway.RAZORPAY -> "rzp_sandbox_"
                    PaymentGateway.STRIPE -> "pi_sandbox_"
                    PaymentGateway.ARENA -> "arena_"
                }
                val refId = "$prefix${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
                Result.success(
                    CheckoutSessionResult(
                        referenceId = refId,
                        isSandbox = true,
                        statusLabel = "completed"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
