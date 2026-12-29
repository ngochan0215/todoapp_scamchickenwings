package com.scamchickenwings.todoapp.di

import android.content.Context
import androidx.room.Room
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.CheckConstraints
import com.scamchickenwings.todoapp.data.local.migration.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addCallback(CheckConstraints)
            .addMigrations(*Migrations.ALL)
            .build()

    @Provides fun provideHabitDao(db: AppDatabase) = db.habitDao()
    @Provides fun provideHabitLogDao(db: AppDatabase) = db.habitLogDao()
    @Provides fun provideHabitScheduleDao(db: AppDatabase) = db.habitScheduleDao()
    @Provides fun provideHabitBreakDao(db: AppDatabase) = db.habitBreakDao()
    @Provides fun provideCategoryDao(db: AppDatabase) = db.categoryDao()
    @Provides fun provideTodoDao(db: AppDatabase) = db.todoDao()
    @Provides fun provideReminderDao(db: AppDatabase) = db.reminderDao()
    @Provides fun provideCalendarEventDao(db: AppDatabase) = db.calendarEventDao()
}
