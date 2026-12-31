package com.scamchickenwings.todoapp.di

import com.scamchickenwings.todoapp.reminder.Alarms
import com.scamchickenwings.todoapp.reminder.FocusAlarm
import com.scamchickenwings.todoapp.reminder.FocusNotifier
import com.scamchickenwings.todoapp.reminder.ReminderNotifier
import com.scamchickenwings.todoapp.reminder.ReminderScheduler
import com.scamchickenwings.todoapp.reminder.ReminderSync
import com.scamchickenwings.todoapp.reminder.SystemAlarms
import com.scamchickenwings.todoapp.reminder.SystemFocusAlarm
import com.scamchickenwings.todoapp.reminder.SystemFocusNotifier
import com.scamchickenwings.todoapp.reminder.SystemReminderNotifier
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object ReminderModule {
    @Provides fun provideAlarms(system: SystemAlarms): Alarms = system

    @Provides fun provideNotifier(system: SystemReminderNotifier): ReminderNotifier = system

    @Provides fun provideFocusAlarm(system: SystemFocusAlarm): FocusAlarm = system

    @Provides fun provideFocusNotifier(system: SystemFocusNotifier): FocusNotifier = system

    @Provides fun provideReminderSync(scheduler: ReminderScheduler): ReminderSync = scheduler
}
