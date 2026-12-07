package com.hfcypm.reader.core.network

import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.network.di.ReaderHttpClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderHttpClientTest {
    @Test
    fun successfulRequestReturnsBody() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("hello reader"))
        server.start()
        try {
            val result = ReaderHttpClient(OkHttpClient()).get(server.url("/").toString())
            assertTrue(result is AppResult.Success)
            assertEquals("hello reader", (result as AppResult.Success).data)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun nonSuccessfulResponseReturnsFailure() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(503))
        server.start()
        try {
            assertTrue(ReaderHttpClient(OkHttpClient()).get(server.url("/").toString()) is AppResult.Failure)
        } finally {
            server.shutdown()
        }
    }
}
