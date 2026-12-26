package com.scamchickenwings.todoapp.di

import com.scamchickenwings.todoapp.data.calendar.CalendarAccess
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.calendar.GoogleCalendarAccess
import com.scamchickenwings.todoapp.data.calendar.GoogleCalendarApi
import com.scamchickenwings.todoapp.data.calendar.HttpGoogleCalendarApi
import com.scamchickenwings.todoapp.data.calendar.WorkManagerCalendarSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface CalendarModule {
    @Binds fun bindAccess(google: GoogleCalendarAccess): CalendarAccess

    @Binds fun bindApi(http: HttpGoogleCalendarApi): GoogleCalendarApi

    @Binds fun bindScheduler(workManager: WorkManagerCalendarSyncScheduler): CalendarSyncScheduler
}
