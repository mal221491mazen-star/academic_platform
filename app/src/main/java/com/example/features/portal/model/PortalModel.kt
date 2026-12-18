package com.example.features.portal.model

import com.example.core.catalog.CatalogModel
import com.example.core.identity.UserProfileModel
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface PortalModel {
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    fun observeColleges(): Flow<List<College>>
    fun observeDepartments(): Flow<List<Department>>
    fun observeMajors(): Flow<List<Major>>
    fun observeStudyGroups(): Flow<List<StudyGroup>>
}

class DefaultPortalModel(
    private val userProfileModel: UserProfileModel,
    private val catalogModel: CatalogModel
) : PortalModel {
    override fun observeUserProfile(uid: String): Flow<UserProfile?> =
        userProfileModel.observeUserProfile(uid)

    override fun observeColleges(): Flow<List<College>> =
        catalogModel.observeColleges(includeInactive = false)

    override fun observeDepartments(): Flow<List<Department>> =
        catalogModel.observeDepartments(includeInactive = false)

    override fun observeMajors(): Flow<List<Major>> =
        catalogModel.observeMajors(includeInactive = false)

    override fun observeStudyGroups(): Flow<List<StudyGroup>> =
        catalogModel.observeStudyGroups(includeInactive = false)
}
