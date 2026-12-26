package com.example.data.local

import android.content.Context
import com.example.data.model.Course
import com.example.data.model.LessonCard
import com.example.data.model.LocalizedList
import com.example.data.model.LocalizedText
import com.example.data.model.QuizQuestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class CourseRepository(private val context: Context) {

    @Volatile
    private var cachedCourses: List<Course>? = null

    suspend fun loadCourses(forceReload: Boolean = false): Result<List<Course>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!forceReload) {
                    cachedCourses?.let { return@runCatching it }
                }
                val rawJson = context.assets.open("courses.json").bufferedReader().use { it.readText() }
                val root = JSONObject(rawJson)
                val coursesJson = root.getJSONArray("courses")
                val parsed = buildList {
                    for (i in 0 until coursesJson.length()) {
                        add(parseCourse(coursesJson.getJSONObject(i)))
                    }
                }
                cachedCourses = parsed
                parsed
            }
        }

    suspend fun getCourseById(id: String): Course? =
        loadCourses().getOrNull()?.firstOrNull { it.id == id }

    private fun parseCourse(obj: JSONObject): Course = Course(
        id = obj.getString("id"),
        icon = obj.optString("icon", "shield"),
        durationMinutes = obj.optInt("durationMinutes", 5),
        isDraft = obj.optBoolean("isDraft", true),
        version = obj.optString("version", ""),
        reviewDate = obj.optString("reviewDate", ""),
        reviewerName = obj.optString("reviewerName", ""),
        draftNotice = parseLocalizedText(obj.getJSONObject("draftNotice")),
        title = parseLocalizedText(obj.getJSONObject("title")),
        summary = parseLocalizedText(obj.getJSONObject("summary")),
        cards = parseCards(obj.getJSONArray("cards")),
        questions = parseQuestions(obj.getJSONArray("questions")),
    )

    private fun parseCards(array: JSONArray): List<LessonCard> = buildList {
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val emergencyObj = item.optJSONObject("emergencyNote")
            add(
                LessonCard(
                    title = parseLocalizedText(item.getJSONObject("title")),
                    body = parseLocalizedText(item.getJSONObject("body")),
                    imageKey = item.optString("imageKey", "ill_fall_1_look"),
                    emergencyNote = emergencyObj?.let { parseLocalizedText(it) },
                ),
            )
        }
    }

    private fun parseQuestions(array: JSONArray): List<QuizQuestion> = buildList {
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            add(
                QuizQuestion(
                    prompt = parseLocalizedText(item.getJSONObject("prompt")),
                    options = parseLocalizedList(item.getJSONObject("options")),
                    correctIndex = item.getInt("correctIndex"),
                    explanation = parseLocalizedText(item.getJSONObject("explanation")),
                ),
            )
        }
    }

    private fun parseLocalizedText(obj: JSONObject): LocalizedText = LocalizedText(
        es = obj.optString("es", ""),
        en = obj.optString("en", ""),
    )

    private fun parseLocalizedList(obj: JSONObject): LocalizedList = LocalizedList(
        es = obj.getJSONArray("es").toStringList(),
        en = obj.getJSONArray("en").toStringList(),
    )

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) {
            add(getString(i))
        }
    }
}
