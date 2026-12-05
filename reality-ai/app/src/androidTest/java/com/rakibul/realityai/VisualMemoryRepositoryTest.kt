package com.rakibul.realityai

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rakibul.realityai.data.local.AppDatabase
import com.rakibul.realityai.data.memory.ImageStore
import com.rakibul.realityai.data.memory.VisualMemoryRepository
import com.rakibul.realityai.data.vision.DetectedLabel
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test: the visual-memory repository against a real
 * in-memory Room database. Needs an emulator or device (connectedAndroidTest);
 * it does not run as a plain JVM unit test.
 */
@RunWith(AndroidJUnit4::class)
class VisualMemoryRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: VisualMemoryRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = VisualMemoryRepository(db.visualMemoryDao(), ImageStore(context))
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun fakeResult() = VisionAnalysisResult(
        labels = listOf(DetectedLabel("chair", 0.92f, 0)),
        ocrText = "SALE",
        imageWidth = 20,
        imageHeight = 20,
    )

    @Test
    fun saveAnalysis_roundTripsLabelsOcrAndImage() = runTest {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        val id = repository.saveAnalysis(bitmap, fakeResult(), source = "scanner")
        val saved = repository.getById(id)
        assertNotNull(saved)
        assertEquals("chair", saved!!.labels.first())
        assertEquals("SALE", saved.ocrText)
        assertEquals("scanner", saved.source)
        assertEquals(0.92f, saved.confidence, 0.001f)
        assertNotNull(saved.imagePath)
        assertNotNull(saved.colorHistogram)
        assertEquals(1, repository.count())
    }

    @Test
    fun search_findsByLabelKeyword() = runTest {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        repository.saveAnalysis(bitmap, fakeResult(), source = "scanner")
        val found = repository.search("chair").first()
        assertEquals(1, found.size)
        val missing = repository.search("elephant").first()
        assertTrue(missing.isEmpty())
    }

    @Test
    fun updateNote_andDelete_work() = runTest {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        val id = repository.saveAnalysis(bitmap, fakeResult(), source = "scanner")
        repository.updateNote(id, "Buy a matching one")
        assertEquals("Buy a matching one", repository.getById(id)?.userNote)
        val saved = repository.getById(id)!!
        repository.delete(saved)
        assertNull(repository.getById(id))
        assertEquals(0, repository.count())
    }

    @Test
    fun saveDocument_storesOcrTextAsMemory() = runTest {
        val id = repository.saveDocument(null, "Invoice total: 500 taka")
        val saved = repository.getById(id)
        assertNotNull(saved)
        assertEquals("Invoice total: 500 taka", saved!!.ocrText)
        assertEquals("document", saved.source)
        assertTrue(saved.title.contains("Invoice"))
    }
}
