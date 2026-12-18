package com.example.core.spreadsheet

import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import java.util.Locale

object AcademicLookupHelper {

    fun normalizeHeaderToken(raw: String): String {
        val token = ImportSecurityHasher.normalizeDigits(raw)
            .trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace(Regex("[_\\s]+"), " ")
            .trim()
            .replace(" ", "_")
        val spaced = ImportSecurityHasher.normalizeDigits(raw)
            .trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace(Regex("\\s+"), " ")
        return if (spaced.any { it in '\u0600'..'\u06FF' }) spaced.replace("إ", "ا") else token
    }

    fun normalizeLookup(raw: String): String {
        return ImportSecurityHasher.normalizeDigits(raw)
            .trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace(Regex("\\s+"), " ")
    }

    fun resolveDepartment(raw: String, departments: List<Department>): Department? {
        val norm = normalizeLookup(raw)
        if (norm.isEmpty()) return null
        return departments.firstOrNull { d ->
            normalizeLookup(d.id) == norm ||
                normalizeLookup(d.code) == norm ||
                normalizeLookup(d.nameAr) == norm ||
                (d.nameEn.isNotBlank() && normalizeLookup(d.nameEn) == norm)
        }
    }

    fun resolveMajor(raw: String, departmentId: String, majors: List<Major>): Major? {
        val norm = normalizeLookup(raw)
        if (norm.isEmpty()) return null
        return majors.filter { it.departmentId == departmentId }.firstOrNull { m ->
            normalizeLookup(m.id) == norm ||
                normalizeLookup(m.nameAr) == norm ||
                (m.nameEn.isNotBlank() && normalizeLookup(m.nameEn) == norm)
        }
    }

    fun resolveStudyGroup(
        raw: String,
        departmentId: String,
        majorId: String,
        groups: List<StudyGroup>
    ): StudyGroup? {
        val norm = normalizeLookup(raw)
            .removePrefix("مجموعه ")
            .removePrefix("مجموعة ")
            .removePrefix("شعبه ")
            .removePrefix("شعبة ")
            .removePrefix("group ")
            .trim()
        if (norm.isEmpty()) return null
        val scoped = groups.filter { g ->
            g.departmentId == departmentId && (g.majorId.isBlank() || majorId.isBlank() || g.majorId == majorId)
        }
        return scoped.firstOrNull { g ->
            normalizeLookup(g.id) == norm ||
                normalizeLookup(g.code) == norm ||
                normalizeLookup(g.nameAr) == norm ||
                normalizeLookup(g.nameAr).removePrefix("مجموعه ").removePrefix("مجموعة ").trim() == norm
        }
    }

    fun parseAcademicYear(raw: String): AcademicYear? {
        val norm = ImportSecurityHasher.normalizeDigits(raw)
            .trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("ة", "ه")
        return when {
            norm in setOf("1", "year_1", "year 1", "الاولى", "اولى", "السنه الاولى", "المستوى الاول", "سنه 1", "1st") -> AcademicYear.YEAR_1
            norm in setOf("2", "year_2", "year 2", "الثانيه", "ثانيه", "السنه الثانيه", "المستوى الثاني", "سنه 2", "2nd") -> AcademicYear.YEAR_2
            norm in setOf("3", "year_3", "year 3", "الثالثه", "ثالثه", "السنه الثالثه", "المستوى الثالث", "سنه 3", "3rd") -> AcademicYear.YEAR_3
            norm in setOf("4", "year_4", "year 4", "الرابعه", "رابعه", "السنه الرابعه", "المستوى الرابع", "سنه 4", "4th") -> AcademicYear.YEAR_4
            norm in setOf("5", "year_5", "year 5", "الخامسه", "خامسه", "السنه الخامسه", "المستوى الخامس", "سنه 5", "5th") -> AcademicYear.YEAR_5
            norm in setOf("all", "الكل", "جميع السنوات", "مشترك") -> AcademicYear.ALL
            else -> null
        }
    }
}
