package com.scamchickenwings.todoapp.di

import com.scamchickenwings.todoapp.data.plan.HttpPlanApi
import com.scamchickenwings.todoapp.data.plan.PlanApi
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface PlanModule {
    @Binds fun bindApi(http: HttpPlanApi): PlanApi
}
