package com.scamchickenwings.todoapp.di

import com.scamchickenwings.todoapp.core.time.SystemClock
import com.scamchickenwings.todoapp.core.time.SystemTimeChanges
import com.scamchickenwings.todoapp.core.time.TimeChanges
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides fun provideClock(): Clock = SystemClock

    @Provides fun provideTimeChanges(system: SystemTimeChanges): TimeChanges = system
}
