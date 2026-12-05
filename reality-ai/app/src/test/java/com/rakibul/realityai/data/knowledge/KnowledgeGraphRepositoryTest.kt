package com.rakibul.realityai.data.knowledge

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rakibul.realityai.data.ai.AiProvider
import com.rakibul.realityai.data.ai.AiProviderSource
import com.rakibul.realityai.data.local.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Knowledge-graph repository tests on an in-memory Room database.
 * The provider source is a fake returning null, so summaries must come
 * back as "unavailable" — never fabricated.
 */
@RunWith(RobolectricTestRunner::class)
class KnowledgeGraphRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: KnowledgeGraphRepository

    private val noProvider = object : AiProviderSource {
        override suspend fun currentProvider(): AiProvider? = null
        override suspend fun isConfigured(): Boolean = false
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = KnowledgeGraphRepository(db.knowledgeDao(), db.knowledgeEdgeDao(), noProvider)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `addNode and searchNodes find nodes by keyword`() = runBlocking {
        repository.addNode("Front door key", "object", "Hangs on the hook by the door.")
        repository.addNode("Blue notebook", "object", "On the desk.")
        val hits = repository.searchNodes("key")
        assertEquals(1, hits.size)
        assertEquals("Front door key", hits[0].label)
    }

    @Test
    fun `addEdge only accepts known relations and existing nodes`() = runBlocking {
        val a = repository.addNode("Key", "object")
        val b = repository.addNode("Hook", "place")
        assertTrue(repository.addEdge(a.id, b.id, "FOUND_WITH"))
        assertFalse(repository.addEdge(a.id, b.id, "MADE_OF"))
        assertFalse(repository.addEdge(a.id, "missing-node", "IS_A"))
        assertEquals(1, repository.getAllEdges().size)
    }

    @Test
    fun `deleteNode also deletes its edges`() = runBlocking {
        val a = repository.addNode("Key", "object")
        val b = repository.addNode("Hook", "place")
        repository.addEdge(a.id, b.id, "FOUND_WITH")
        repository.deleteNode(a)
        assertTrue(repository.getAllEdges().isEmpty())
        assertEquals(1, repository.getAllNodes().size)
    }

    @Test
    fun `generateSummary without a provider says unavailable, never invents one`() = runBlocking {
        val node = repository.addNode("Key", "object", "Hangs on the hook.")
        val summary = repository.generateSummary(node)
        assertTrue(summary.startsWith("Summary unavailable"))
    }
}
