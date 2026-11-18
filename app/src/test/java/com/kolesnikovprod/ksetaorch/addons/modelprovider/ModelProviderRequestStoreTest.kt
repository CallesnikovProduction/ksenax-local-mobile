package com.kolesnikovprod.ksetaorch.addons.modelprovider

import android.os.IBinder
import dev.openksenax.addons.contract.model.ModelFailureCode
import dev.openksenax.addons.contract.model.ModelProviderContract
import java.lang.reflect.Proxy
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ModelProviderRequestStoreTest {
    @Test
    fun limitsConcurrentRequestsByUidAndRejectsDuplicateIds() {
        val store = ModelProviderRequestStore()
        val firstKey = ModelProviderRequestKey(1001, "first")
        val first = Request().tracked
        assertNull(store.register(firstKey, first))
        assertEquals(
            ModelFailureCode.DUPLICATE_REQUEST_ID,
            store.register(firstKey, Request().tracked)?.code,
        )
        repeat(ModelProviderContract.MAX_CONCURRENT_REQUESTS_PER_UID - 1) { index ->
            assertNull(store.register(ModelProviderRequestKey(1001, "next-$index"), Request().tracked))
        }
        assertEquals(
            ModelFailureCode.TOO_MANY_REQUESTS,
            store.register(ModelProviderRequestKey(1001, "overflow"), Request().tracked)?.code,
        )
        assertNull(store.register(ModelProviderRequestKey(1002, "first"), Request().tracked))
        assertSame(first.job, store.jobFor(firstKey))
    }

    @Test
    fun staleCompletionCannotReleaseNextRequestWithSameKey() {
        val store = ModelProviderRequestStore()
        val key = ModelProviderRequestKey(1001, "first")
        val first = Request()
        val second = Request()
        store.register(key, first.tracked)
        store.complete(key, first.tracked)
        store.register(key, second.tracked)

        store.complete(key, first.tracked)

        assertEquals(1, first.unlinks)
        assertEquals(0, second.unlinks)
        assertSame(second.tracked.job, store.jobFor(key))
    }

    @Test
    fun closeRejectsLateRegistrationAndTakesOwnershipOfCleanup() {
        val store = ModelProviderRequestStore()
        val key = ModelProviderRequestKey(1001, "first")
        val request = Request()
        store.register(key, request.tracked)

        val remaining = store.close()
        store.complete(key, request.tracked)
        assertEquals(0, request.unlinks)
        assertEquals(listOf(request.tracked), remaining)
        assertNull(store.jobFor(key))
        assertEquals(
            ModelFailureCode.PROVIDER_NOT_READY,
            store.register(key, Request().tracked)?.code,
        )

        remaining.single().unlinkDeathRecipient()
        assertEquals(1, request.unlinks)
    }

    private class Request {
        var unlinks = 0
            private set
        val tracked = TrackedModelRequest(
            job = Job(),
            callbackBinder = Proxy.newProxyInstance(
                IBinder::class.java.classLoader,
                arrayOf(IBinder::class.java),
            ) { _, method, _ ->
                check(method.name == "unlinkToDeath")
                unlinks += 1
                true
            } as IBinder,
            deathRecipient = IBinder.DeathRecipient {},
        )
    }
}
