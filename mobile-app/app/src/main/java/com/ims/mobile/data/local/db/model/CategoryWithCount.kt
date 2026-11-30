package com.ims.mobile.data.local.db.model

data class CategoryWithCount(
    val id: Long,
    val name: String,
    val description: String?,
    val displayOrder: Int,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val itemCount: Int
)
