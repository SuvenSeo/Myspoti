package com.music.spotui.data.api

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PagePrefetchTest {
    @Test fun firstResponseStopsTheRequestBeforeFurtherPages() = runBlocking {
        var paginated = false
        val pages = flow<Response<Int>> {
            emit(Response.Loading())
            emit(Response.Success(42))
            paginated = true
            emit(Response.Success(99))
        }
        assertEquals(42, pages.firstPrefetchPage())
        assertFalse(paginated)
    }

    @Test fun failedFirstPageIsNotCached() = runBlocking {
        assertNull(flowOf<Response<Int>>(Response.Loading(), Response.Error("Not found")).firstPrefetchPage())
    }
}
