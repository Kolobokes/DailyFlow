package com.dailyflow.app.widget

import com.dailyflow.app.data.dao.CategoryDao
import com.dailyflow.app.data.dao.TaskDao
import com.dailyflow.app.data.repository.TaskRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun taskDao(): TaskDao
    fun categoryDao(): CategoryDao
    fun taskRepository(): TaskRepository
}
