package com.stative.mailbloom.discovery

import android.annotation.SuppressLint
import android.net.DnsResolver
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

interface MxResolver {
    /** MX records of [domain]; empty when there are none or they can't be looked up. */
    suspend fun mxRecords(domain: String): List<MxRecord>
}

/** Asks the device's own DNS resolver (Android 10+), so the domain goes nowhere new; older
 * devices, or a resolver that fails, use DNS-over-HTTPS. Only the domain is ever sent. */
class SystemMxResolver @Inject constructor(private val http: HttpsClient) : MxResolver {

    override suspend fun mxRecords(domain: String): List<MxRecord> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            withTimeoutOrNull(SYSTEM_TIMEOUT_MS) { systemLookup(domain) }?.let { return it }
        }
        for (endpoint in DOH_ENDPOINTS) {
            val response = http.get("$endpoint?name=$domain&type=MX", accept = "application/dns-json")
            if (response?.status != 200) continue
            DohMxParser.parse(response.body)?.let { return it }
        }
        return emptyList()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @SuppressLint("WrongConstant") // rawQuery accepts any record type; only A/AAAA have constants.
    private suspend fun systemLookup(domain: String): List<MxRecord>? =
        suspendCancellableCoroutine { continuation ->
            val cancel = CancellationSignal()
            continuation.invokeOnCancellation { cancel.cancel() }
            val callback = object : DnsResolver.Callback<ByteArray> {
                override fun onAnswer(answer: ByteArray, rcode: Int) {
                    if (continuation.isActive) continuation.resume(DnsMxParser.parse(answer))
                }

                override fun onError(error: DnsResolver.DnsException) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
            try {
                DnsResolver.getInstance().rawQuery(
                    null, domain, DnsResolver.CLASS_IN, TYPE_MX, DnsResolver.FLAG_EMPTY,
                    Executor { it.run() }, cancel, callback,
                )
            } catch (e: RuntimeException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }

    private companion object {
        const val TYPE_MX = 15
        const val SYSTEM_TIMEOUT_MS = 5_000L
        val DOH_ENDPOINTS = listOf("https://cloudflare-dns.com/dns-query", "https://dns.google/resolve")
    }
}
