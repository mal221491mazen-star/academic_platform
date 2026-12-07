package com.example.domain.model

data class College(
    val id: String,
    val nameAr: String,
    val nameEn: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0
)

data class Department(
    val id: String,
    val collegeId: String,
    val nameAr: String,
    val nameEn: String = "",
    val code: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0
)

data class Major(
    val id: String,
    val collegeId: String,
    val departmentId: String,
    val nameAr: String,
    val nameEn: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0
)

data class StudyGroup(
    val id: String,
    val collegeId: String,
    val departmentId: String,
    val majorId: String = "",
    val nameAr: String,
    val code: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0
)
